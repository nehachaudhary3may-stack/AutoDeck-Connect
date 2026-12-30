package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.FuelMileageRecord
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.WidgetDashboardActions
import com.example.ui.widgets.WidgetDashboardDataSnapshot
import com.example.ui.widgets.WidgetDashboardScreen
import com.example.ui.widgets.WidgetStudioScreen
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class WidgetStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleRealData(
        withMileage: Boolean = true,
        tripTelemetry: TripTelemetryState = TripTelemetryState(
            gpsStatus = TripGpsStatus.LIVE,
            hasGpsFix = true,
            currentSpeedKmh = 64f,
            distanceKm = 12.5f,
            averageSpeedKmh = 48f,
            elapsedMs = 900_000L
        )
    ) = WidgetDashboardDataSnapshot(
        systemStatus = SystemStatusState(
            formattedTime = "14:20",
            formattedDate = "Sat, 26/12",
            isWifiConnected = true,
            isBluetoothConnected = true,
            isBatteryPresent = true,
            batteryPercent = 84
        ),
        volumeState = VolumeUiState(volumePercent = 55),
        mediaState = MediaUiState(
            isActiveSession = true,
            trackTitle = "Night Drive",
            artistName = "AutoDeck Audio",
            isPlaying = true
        ),
        vehicleProfile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            odometerKm = 21400
        ),
        mileageRecords = if (withMileage) {
            listOf(
                FuelMileageRecord(
                    id = "m1",
                    dateText = "2026-12-01",
                    odometerKm = 20000,
                    fuelLitres = 30.0,
                    totalCostInr = 3000.0
                ),
                FuelMileageRecord(
                    id = "m2",
                    dateText = "2026-12-15",
                    odometerKm = 20450,
                    fuelLitres = 30.0,
                    totalCostInr = 3150.0
                )
            )
        } else {
            emptyList()
        },
        tripTelemetry = tripTelemetry
    )

    @Test
    fun storageCodec_persistsMileageAndTripWidgets() {
        val layout = listOf(
            DashboardWidgetPlacement("m1", AutoDeckWidgetType.MILEAGE_SUMMARY, WidgetSpanSize.WIDE_2X1),
            DashboardWidgetPlacement("t1", AutoDeckWidgetType.TRIP_COMPUTER, WidgetSpanSize.LARGE_2X2)
        )
        val decoded = WidgetStorageCodec.decodeLayout(WidgetStorageCodec.encodeLayout(layout))
        assertEquals(layout, decoded)
    }

    @Test
    fun widgetStudio_browsesAddsResizesReordersRemovesSavesAndRestoresDefault() {
        var savedLayout: List<DashboardWidgetPlacement>? = null
        var resetCalled = false
        val currentPlacements = mutableStateOf(
            listOf(
                DashboardWidgetPlacement("w_clk", AutoDeckWidgetType.ANALOG_CLOCK, WidgetSpanSize.COMPACT_1X1),
                DashboardWidgetPlacement("w_mus", AutoDeckWidgetType.MUSIC_PLAYER, WidgetSpanSize.WIDE_2X1)
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1200.dp, height = 720.dp)) {
                    WidgetStudioScreen(
                        placements = currentPlacements.value,
                        themeMode = WidgetThemeMode.FOLLOW_APP,
                        data = sampleRealData(),
                        actions = WidgetDashboardActions(),
                        onSaveLayout = {
                            savedLayout = it
                            currentPlacements.value = it
                        },
                        onResetLayout = {
                            resetCalled = true
                            currentPlacements.value = WidgetStorageCodec.defaultLayout()
                        },
                        onSelectThemeMode = {},
                        onBack = {}
                    )
                }
            }
        }

        // Verify live previews render real mileage & trip values
        composeTestRule.onNodeWithTag("widget_studio_search_input").performTextInput("Mileage")
        composeTestRule.onNodeWithTag("widget_studio_catalog_mileage_summary").assertIsDisplayed()
        composeTestRule.onNodeWithText("15.0 km/L").assertIsDisplayed()

        // Resize catalog preview to 2x2 and add
        composeTestRule.onNodeWithTag("widget_studio_cat_size_mileage_summary_2x2").performClick()
        composeTestRule.onNodeWithTag("widget_studio_add_mileage_summary").performClick()

        // Inspector shows newly added Mileage widget and allows resizing + moving earlier
        composeTestRule.onNodeWithTag("widget_studio_inspector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_studio_resize_2x1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("widget_studio_move_up").performScrollTo().performClick()

        // Save layout persists order & size
        composeTestRule.onNodeWithTag("widget_studio_save_button").performClick()
        val persisted = savedLayout!!
        assertEquals(3, persisted.size)
        assertEquals(AutoDeckWidgetType.MILEAGE_SUMMARY, persisted[1].type)
        assertEquals(WidgetSpanSize.WIDE_2X1, persisted[1].spanSize)

        // Remove selected widget and verify save
        composeTestRule.onNodeWithTag("widget_studio_remove_selected").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("widget_studio_save_button").performClick()
        assertEquals(2, savedLayout?.size)

        // Restore default via confirmation dialog
        composeTestRule.onNodeWithTag("widget_studio_reset_button").performClick()
        composeTestRule.onNodeWithTag("widget_studio_reset_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_studio_reset_confirm_button").performClick()
        assertTrue(resetCalled)
        assertEquals(WidgetStorageCodec.defaultLayout(), currentPlacements.value)
    }

    @Test
    fun widgetStudio_tripWidgetShowsRealGpsStateAndDashboardExposesStudioButton() {
        var studioOpened = false
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1200.dp, height = 720.dp)) {
                    WidgetDashboardScreen(
                        placements = listOf(
                            DashboardWidgetPlacement("t1", AutoDeckWidgetType.TRIP_COMPUTER, WidgetSpanSize.WIDE_2X1),
                            DashboardWidgetPlacement("m1", AutoDeckWidgetType.MILEAGE_SUMMARY, WidgetSpanSize.WIDE_2X1)
                        ),
                        themeMode = WidgetThemeMode.FOLLOW_APP,
                        data = sampleRealData(
                            withMileage = false,
                            tripTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.GPS_DISABLED, hasGpsFix = false)
                        ),
                        actions = WidgetDashboardActions(),
                        onBack = {},
                        onAddWidget = {},
                        onRemoveWidget = {},
                        onMoveWidget = { _, _ -> },
                        onCycleWidgetSize = {},
                        onSelectThemeMode = {},
                        onResetLayout = {},
                        onOpenWidgetStudio = { studioOpened = true }
                    )
                }
            }
        }

        // Honest empty / GPS-off states
        composeTestRule.onNodeWithText("Location off").assertIsDisplayed()
        composeTestRule.onNodeWithText("No logs yet").assertIsDisplayed()

        // Studio entry point works
        composeTestRule.onNodeWithTag("widgets_open_studio_button").performClick()
        assertTrue(studioOpened)
    }
}
