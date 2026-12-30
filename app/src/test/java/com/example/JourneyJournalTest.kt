package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.journey.JourneyEntry
import com.example.journey.JourneyJournalCodec
import com.example.journey.JourneyJournalMath
import com.example.journey.JourneyJournalRepository
import com.example.journey.JourneyRoutePoint
import com.example.journey.JourneySource
import com.example.journey.JourneySummaryRange
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.journey.JourneyJournalScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class JourneyJournalTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleGpsRoute(baseTs: Long = 1_700_000_000_000L): List<JourneyRoutePoint> = listOf(
        JourneyRoutePoint(28.6139, 77.2090, baseTs, speedKmh = 30f, altitudeMeters = 215.0),
        JourneyRoutePoint(28.6200, 77.2150, baseTs + 60_000L, speedKmh = 48f, altitudeMeters = 222.0),
        JourneyRoutePoint(28.6285, 77.2240, baseTs + 120_000L, speedKmh = 54f, altitudeMeters = 220.0),
        JourneyRoutePoint(28.6350, 77.2310, baseTs + 180_000L, speedKmh = 42f, altitudeMeters = 230.0)
    )

    @Test
    fun codecRoundTripPreservesRouteAndNullsAndHandlesCorruptJson() {
        val baseTs = 1_700_000_000_000L
        val gpsEntry = JourneyEntry(
            id = "gps-1",
            title = "Office Commute",
            dateEpochMs = baseTs,
            durationMs = 1_800_000L,
            distanceKm = 18.5,
            averageSpeedKmh = 37.0,
            maxSpeedKmh = 68.0,
            source = JourneySource.GPS_RECORDED,
            startLabel = "Home",
            endLabel = "Office",
            notes = "Clear traffic",
            routePoints = sampleGpsRoute(baseTs),
            elevationGainMeters = 17.0
        )
        val manualEntry = JourneyEntry(
            id = "manual-1",
            title = "Airport Drop",
            dateEpochMs = baseTs - 86_400_000L,
            durationMs = 2_400_000L,
            distanceKm = 24.0,
            averageSpeedKmh = 36.0,
            maxSpeedKmh = null,
            source = JourneySource.MANUAL_ENTRY,
            routePoints = emptyList(),
            elevationGainMeters = null
        )

        val encoded = JourneyJournalCodec.encodeEntries(listOf(manualEntry, gpsEntry))
        val decoded = JourneyJournalCodec.decodeEntries(encoded)

        assertEquals(2, decoded.size)
        // Sorted newest first
        assertEquals("gps-1", decoded[0].id)
        assertEquals(4, decoded[0].routePoints.size)
        assertEquals(68.0, decoded[0].maxSpeedKmh!!, 0.001)
        assertEquals(17.0, decoded[0].elevationGainMeters!!, 0.001)

        assertEquals("manual-1", decoded[1].id)
        assertNull(decoded[1].maxSpeedKmh)
        assertNull(decoded[1].elevationGainMeters)
        assertTrue(decoded[1].routePoints.isEmpty())

        // Corrupt JSON gracefully returns empty list
        assertTrue(JourneyJournalCodec.decodeEntries("{bad-json").isEmpty())
    }

    @Test
    fun mathComputesDecimationElevationSummariesAndTelemetryConversion() {
        val emptyStats = JourneyJournalMath.computeSummaryStats(emptyList())
        assertEquals(0, emptyStats.totalJourneys)
        assertEquals(0.0, emptyStats.totalDistanceKm, 0.001)
        assertNull(emptyStats.fastestMaxSpeedKmh)

        val pts = (0..99).map { i ->
            JourneyRoutePoint(28.6 + i * 0.001, 77.2 + i * 0.001, 1000L + i * 1000L)
        }
        val decimated = JourneyJournalMath.decimateRoutePoints(pts, maxPoints = 10)
        assertEquals(10, decimated.size)
        assertEquals(pts.first(), decimated.first())
        assertEquals(pts.last(), decimated.last())

        val routeWithAlt = sampleGpsRoute()
        // 215 -> 222 (+7), 222 -> 220 (ignored jitter <3m), 220 -> 230 (+8 from baseline 222) => +15m
        val gain = JourneyJournalMath.computeElevationGainMeters(routeWithAlt)
        assertNotNull(gain)
        assertEquals(15.0, gain!!, 0.1)

        val telemetry = TripTelemetryState(
            gpsStatus = TripGpsStatus.LIVE,
            hasGpsFix = true,
            distanceKm = 4.5f,
            elapsedMs = 600_000L,
            maxSpeedKmh = 62f,
            startedAtEpochMs = 1_700_000_000_000L,
            routePoints = routeWithAlt
        )
        val built = JourneyJournalMath.createFromTripTelemetry(telemetry, title = "Ring Road")
        assertNotNull(built)
        assertEquals("Ring Road", built!!.title)
        assertEquals(JourneySource.GPS_RECORDED, built.source)
        assertEquals(27.0, built.averageSpeedKmh, 0.1)
        assertEquals(4, built.routePoints.size)

        // Empty telemetry produces null instead of fake trip
        assertNull(JourneyJournalMath.createFromTripTelemetry(TripTelemetryState(), title = "Empty"))

        // Time range filtering
        val now = 1_700_100_000_000L
        val recent = built.copy(id = "r1", dateEpochMs = now - 3_600_000L)
        val old = built.copy(id = "r2", dateEpochMs = now - 40L * 86_400_000L)
        assertEquals(1, JourneyJournalMath.filterByRange(listOf(recent, old), JourneySummaryRange.TODAY, now).size)
        assertEquals(2, JourneyJournalMath.filterByRange(listOf(recent, old), JourneySummaryRange.ALL_TIME, now).size)
    }

    @Test
    fun repositoryPersistsReloadsDeletesAndClearsLocally() = runBlocking {
        val tempFile = File.createTempFile("journey_journal_test", ".json")
        tempFile.deleteOnExit()
        try {
            val repo1 = JourneyJournalRepository(tempFile)
            assertTrue(repo1.load().isEmpty())

            val j1 = JourneyEntry(
                id = "j1",
                title = "Trip 1",
                dateEpochMs = 1_700_000_000_000L,
                durationMs = 600_000L,
                distanceKm = 5.0,
                averageSpeedKmh = 30.0,
                source = JourneySource.GPS_RECORDED,
                routePoints = sampleGpsRoute()
            )
            val j2 = j1.copy(id = "j2", title = "Trip 2", dateEpochMs = 1_700_000_500_000L, source = JourneySource.MANUAL_ENTRY, routePoints = emptyList())

            repo1.saveJourney(j1)
            repo1.saveJourney(j2)

            // Reload from a brand-new repository instance to confirm persistence
            val repo2 = JourneyJournalRepository(tempFile)
            val reloaded = repo2.load()
            assertEquals(2, reloaded.size)
            assertEquals("j2", reloaded[0].id)

            repo2.deleteJourney("j2")
            assertEquals(1, repo2.journeys.value.size)

            repo2.clearAll()
            assertTrue(repo2.journeys.value.isEmpty())
            assertTrue(JourneyJournalRepository(tempFile).load().isEmpty())
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun journeyJournalScreenHandlesEmptyManualEntryRouteViewDeleteAndClear() {
        val entriesState = mutableStateOf<List<JourneyEntry>>(emptyList())
        var requestedPermission = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                JourneyJournalScreen(
                    journeys = entriesState.value,
                    telemetry = TripTelemetryState(gpsStatus = TripGpsStatus.PERMISSION_REQUIRED),
                    onToggleRecording = {},
                    onResetRecording = {},
                    onRequestLocationPermission = { requestedPermission = true },
                    onOpenLocationSettings = {},
                    onSaveJourney = { entry, _ ->
                        entriesState.value = (entriesState.value + entry).sortedByDescending { it.dateEpochMs }
                    },
                    onDeleteJourney = { id ->
                        entriesState.value = entriesState.value.filterNot { it.id == id }
                    },
                    onClearAllJourneys = {
                        entriesState.value = emptyList()
                    },
                    onBack = {}
                )
            }
        }

        // Honest empty state & permission action visible
        composeTestRule.onNodeWithTag("journey_history_list")
            .performScrollToNode(hasTestTag("journey_empty_state_card"))
        composeTestRule.onNodeWithTag("journey_empty_state_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("journey_history_list")
            .performScrollToNode(hasTestTag("journey_recorder_card"))
        composeTestRule.onNodeWithTag("journey_grant_permission_button").performClick()
        assertTrue(requestedPermission)

        // Add Manual Entry via dialog
        composeTestRule.onNodeWithTag("journey_add_manual_button").performClick()
        composeTestRule.onNodeWithTag("manual_journey_dialog").assertIsDisplayed()
        // Validation rejects empty values
        composeTestRule.onNodeWithTag("manual_journey_save_button").performClick()
        composeTestRule.onNodeWithTag("manual_journey_error_text").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("manual_journey_title_input").performTextInput("Evening Run")
        composeTestRule.onNodeWithTag("manual_journey_distance_input").performTextInput("12.5")
        composeTestRule.onNodeWithTag("manual_journey_duration_input").performTextInput("25")
        composeTestRule.onNodeWithTag("manual_journey_save_button").performClick()

        assertEquals(1, entriesState.value.size)
        assertEquals("Evening Run", entriesState.value.first().title)
        // Manual entry shows honest no-route card instead of fabricated path
        composeTestRule.onNodeWithTag("journey_route_unavailable_card").assertIsDisplayed()

        // Inject a real GPS journey and open it -> route canvas appears
        val gpsEntry = JourneyEntry(
            id = "gps-route-1",
            title = "Highway Drive",
            dateEpochMs = System.currentTimeMillis() + 1_000L,
            durationMs = 1_200_000L,
            distanceKm = 22.0,
            averageSpeedKmh = 66.0,
            maxSpeedKmh = 92.0,
            source = JourneySource.GPS_RECORDED,
            routePoints = sampleGpsRoute()
        )
        composeTestRule.runOnIdle {
            entriesState.value = (entriesState.value + gpsEntry).sortedByDescending { it.dateEpochMs }
        }
        composeTestRule.onNodeWithTag("journey_history_list")
            .performScrollToNode(hasTestTag("journey_item_gps-route-1"))
        composeTestRule.onNodeWithTag("journey_item_gps-route-1").performClick()
        composeTestRule.onNodeWithTag("journey_route_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("journey_detail_pane").assertIsDisplayed()

        // Delete with cancel then confirm
        composeTestRule.onNodeWithTag("journey_detail_delete_button").performClick()
        composeTestRule.onNodeWithTag("journey_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("journey_delete_cancel_button").performClick()
        assertEquals(2, entriesState.value.size)

        composeTestRule.onNodeWithTag("journey_detail_delete_button").performClick()
        composeTestRule.onNodeWithTag("journey_delete_confirm_button").performClick()
        assertEquals(1, entriesState.value.size)

        // Clear all history with confirmation
        composeTestRule.onNodeWithTag("journey_clear_history_button").performClick()
        composeTestRule.onNodeWithTag("journey_clear_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("journey_clear_confirm_button").performClick()
        assertFalse(entriesState.value.isNotEmpty())
        composeTestRule.onNodeWithTag("journey_history_list")
            .performScrollToNode(hasTestTag("journey_empty_state_card"))
        composeTestRule.onNodeWithTag("journey_empty_state_card").assertIsDisplayed()
    }

    @Test
    fun quickSettingsShowsJourneyJournalTile() {
        var openedJournal = false
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(),
                    volumeState = VolumeUiState(),
                    brightnessState = BrightnessUiState(percent = 70, canWriteSystemSettings = true),
                    currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                    onDismiss = {},
                    onToggleDayNightTheme = {},
                    onSelectObsidianTheme = {},
                    onBrightnessChange = {},
                    onRequestWriteSettings = {},
                    onToggleWifi = {},
                    onOpenBluetooth = {},
                    onOpenHotspot = {},
                    onToggleMute = {},
                    onOpenInstalledApps = {},
                    onOpenWidgets = {},
                    onTriggerVoice = {},
                    onOpenScreensaver = {},
                    onOpenAutoDeckSettings = {},
                    onOpenAndroidSettings = {},
                    onOpenSplitScreen = {},
                    onOpenWidgetStudio = {},
                    onOpenDrivingModes = {},
                    activeDrivingModeLabel = "Normal",
                    onOpenJourneyJournal = { openedJournal = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("quick_settings_journey_journal_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedJournal)
    }
}
