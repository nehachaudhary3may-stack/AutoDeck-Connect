package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.ui.dashboardstudio.DashboardStudioCodec
import com.example.ui.dashboardstudio.DashboardStudioConfig
import com.example.ui.dashboardstudio.DashboardStudioLiveSnapshot
import com.example.ui.dashboardstudio.DashboardStudioOperations
import com.example.ui.dashboardstudio.DashboardStudioPresetId
import com.example.ui.dashboardstudio.DashboardStudioPresets
import com.example.ui.dashboardstudio.DashboardStudioScreen
import com.example.ui.dashboardstudio.DashboardStudioWidgetType
import com.example.ui.dashboardstudio.DashboardWidgetSize
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.widgets.WidgetWeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DashboardStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codecRoundTripAndCorruptJsonFallback() {
        val original = DashboardStudioOperations.applyPreset(
            DashboardStudioOperations.defaultConfig().copy(isEnabled = true, showWidgetTitles = false),
            DashboardStudioPresetId.PREMIUM
        )
        val encoded = DashboardStudioCodec.encode(original)
        val decoded = DashboardStudioCodec.decode(encoded)

        assertTrue(decoded.isEnabled)
        assertFalse(decoded.showWidgetTitles)
        assertEquals(DashboardStudioPresetId.PREMIUM.key, decoded.presetId)
        assertEquals(original.widgets.map { it.type to it.size }, decoded.widgets.map { it.type to it.size })

        val corrupt = DashboardStudioCodec.decode("{invalid json")
        assertFalse(corrupt.isEnabled)
        assertEquals(DashboardStudioPresetId.CLASSIC.key, corrupt.presetId)
        assertEquals(DashboardStudioPresets.classicWidgets.size, corrupt.widgets.size)
    }

    @Test
    fun allFourRequiredPresetsProduceDistinctLayouts() {
        val ids = listOf(
            DashboardStudioPresetId.MINIMAL,
            DashboardStudioPresetId.CLASSIC,
            DashboardStudioPresetId.PREMIUM,
            DashboardStudioPresetId.INFORMATION
        )
        val signatures = ids.map { id ->
            val cfg = DashboardStudioOperations.applyPreset(DashboardStudioConfig(), id)
            assertEquals(id, DashboardStudioOperations.matchingPresetId(cfg.widgets))
            cfg.widgets.map { it.type to it.size }
        }.toSet()
        assertEquals(4, signatures.size)
    }

    @Test
    fun addRemoveReorderResizeOperationsEnforceInvariants() {
        var config = DashboardStudioOperations.applyPreset(DashboardStudioConfig(), DashboardStudioPresetId.MINIMAL)
        val initialCount = config.widgets.size
        assertEquals(3, initialCount)

        // Add widget
        config = DashboardStudioOperations.addWidget(config, DashboardStudioWidgetType.WEATHER, DashboardWidgetSize.SMALL)
        assertEquals(initialCount + 1, config.widgets.size)
        val addedId = config.widgets.last().id
        assertEquals(DashboardStudioPresetId.CUSTOM, DashboardStudioOperations.matchingPresetId(config.widgets))

        // Reorder widget earlier
        config = DashboardStudioOperations.moveWidget(config, addedId, -1)
        assertEquals(addedId, config.widgets[config.widgets.lastIndex - 1].id)

        // Resize widget
        config = DashboardStudioOperations.resizeWidget(config, addedId, DashboardWidgetSize.WIDE)
        assertEquals(DashboardWidgetSize.WIDE, config.widgets.first { it.id == addedId }.size)

        // Remove down to 1 widget — last remaining widget must not be removed
        config.widgets.dropLast(1).forEach { item ->
            config = DashboardStudioOperations.removeWidget(config, item.id)
        }
        assertEquals(1, config.widgets.size)
        val lastId = config.widgets.first().id
        config = DashboardStudioOperations.removeWidget(config, lastId)
        assertEquals(1, config.widgets.size)
    }

    @Test
    fun adaptiveGridPackerClampsColumnsAcrossResolutions() {
        val widgets = DashboardStudioPresets.premiumWidgets
        assertEquals(4, DashboardStudioOperations.columnsForWidthDp(1280f))
        assertEquals(4, DashboardStudioOperations.columnsForWidthDp(1024f))
        assertEquals(2, DashboardStudioOperations.columnsForWidthDp(640f))
        assertEquals(1, DashboardStudioOperations.columnsForWidthDp(380f))

        val rows4 = DashboardStudioOperations.packIntoRows(widgets, maxColumns = 4)
        assertTrue(rows4.all { r -> r.items.sumOf { it.effectiveColSpan } <= 4 })
        assertEquals(widgets.size, rows4.sumOf { it.items.size })

        val rows2 = DashboardStudioOperations.packIntoRows(widgets, maxColumns = 2)
        assertTrue(rows2.all { r -> r.items.sumOf { it.effectiveColSpan } <= 2 })
        assertEquals(widgets.size, rows2.sumOf { it.items.size })

        val rows1 = DashboardStudioOperations.packIntoRows(widgets, maxColumns = 1)
        assertEquals(widgets.size, rows1.size)
    }

    @Test
    fun studioUiSupportsPresetSwitchResetSaveAndRestoreDefault() {
        var saved by mutableStateOf(DashboardStudioOperations.defaultConfig())
        var restoreCalls = 0
        val snapshot = DashboardStudioLiveSnapshot(
            systemStatus = SystemStatusState(formattedTime = "09:42", formattedDate = "Mon, 28 Dec", isBluetoothConnected = true),
            mediaState = MediaUiState(trackTitle = "Highway Drive", artistName = "AutoDeck Audio", isPlaying = true),
            vehicleProfile = VehicleProfile(manufacturer = "Hyundai", model = "Creta", registrationNumber = "DL 01 AB 1234", odometerKm = 18500),
            weatherSnapshot = WidgetWeatherSnapshot(isOnline = false, temperatureC = null)
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DashboardStudioScreen(
                    savedConfig = saved,
                    liveSnapshot = snapshot,
                    onSaveConfig = { saved = it },
                    onRestoreDefault = {
                        restoreCalls += 1
                        saved = DashboardStudioOperations.restoreDefaultConfig(keepEnabled = true)
                    },
                    onBack = {}
                )
            }
        }

        // Initially clean -> Reset disabled
        composeRule.onNodeWithTag("dashboard_studio_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_studio_reset_button").assertIsNotEnabled()

        // Select Premium preset -> becomes dirty -> Reset enabled
        composeRule.onNodeWithTag("dashboard_studio_preset_premium").performClick()
        composeRule.onNodeWithTag("dashboard_studio_reset_button").assertIsEnabled()
        composeRule.onNodeWithText("Offline placeholder").assertIsDisplayed()

        // Reset discards unsaved draft
        composeRule.onNodeWithTag("dashboard_studio_reset_button").performClick()
        composeRule.onNodeWithTag("dashboard_studio_reset_button").assertIsNotEnabled()

        // Select Information preset & Save
        composeRule.onNodeWithTag("dashboard_studio_preset_information").performClick()
        composeRule.onNodeWithTag("dashboard_studio_save_button").performClick()
        assertEquals(DashboardStudioPresetId.INFORMATION.key, saved.presetId)
        assertTrue(saved.isEnabled)

        // Restore Default opens confirmation dialog and resets to Classic
        composeRule.onNodeWithTag("dashboard_studio_restore_button").performClick()
        composeRule.onNodeWithTag("dashboard_studio_restore_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_studio_restore_confirm_button").performClick()
        assertEquals(1, restoreCalls)
        assertEquals(DashboardStudioPresetId.CLASSIC.key, saved.presetId)
        assertTrue(saved.isEnabled)
    }

    @Test
    fun studioUiSupportsAddResizeReorderAndRemoveInTabs() {
        var saved by mutableStateOf(DashboardStudioOperations.applyPreset(DashboardStudioConfig(isEnabled = true), DashboardStudioPresetId.MINIMAL))
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DashboardStudioScreen(
                    savedConfig = saved,
                    liveSnapshot = DashboardStudioLiveSnapshot(
                        systemStatus = SystemStatusState(formattedTime = "14:15", formattedDate = "Mon, 28 Dec")
                    ),
                    onSaveConfig = { saved = it },
                    onRestoreDefault = {},
                    onBack = {}
                )
            }
        }

        // Add Weather widget from Add tab
        composeRule.onNodeWithTag("dashboard_studio_tab_add").performClick()
        composeRule.onNodeWithTag("dashboard_studio_add_weather").performClick()

        // Switch to Widgets tab and verify 4 widgets present, resize, reorder, then save
        composeRule.onNodeWithTag("dashboard_studio_tab_layout").performClick()
        composeRule.onNodeWithTag("dashboard_studio_resize_ds_min_music_wide").performClick()
        composeRule.onNodeWithTag("dashboard_studio_move_up_ds_min_music").performClick()
        composeRule.onNodeWithTag("dashboard_studio_save_button").performClick()

        assertEquals(4, saved.widgets.size)
        assertEquals(DashboardStudioWidgetType.MUSIC_PLAYER, saved.widgets.first().type)
        assertEquals(DashboardWidgetSize.WIDE, saved.widgets.first().size)
        assertTrue(saved.widgets.any { it.type == DashboardStudioWidgetType.WEATHER })
    }
}
