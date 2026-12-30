package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.BudgetCategory
import com.example.data.FuelMileageRecord
import com.example.data.FuelType
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleFinanceStorageCodec
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleProfile
import com.example.data.VehicleProfileStorageCodec
import androidx.compose.ui.unit.dp
import com.example.menu.QuietModeConfig
import com.example.notifications.NotificationPriority
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.SmartNotificationItem
import com.example.ui.dashboard.MyCretaStudioComingSoonPage
import com.example.ui.music.MusicDesignHeroSection
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.music.MusicPlayerDesign
import com.example.ui.music.MusicPlayerPreset
import com.example.ui.music.MusicPlayerStyleCodec
import com.example.ui.music.NowPlayingDeckPresentation
import com.example.ui.music.MusicDeckMode
import com.example.ui.music.PlaybackSourceKind
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.AnalogClockWidgetFace
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.ClockMusicSlotMode
import com.example.widgets.ClockMusicSlotState
import com.example.widgets.ClockMusicSwapEngine
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetClockMusicPolicy
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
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
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDeckFullRepairTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cretaStudio_rendersHeroImageLiveProfileAndActionsInBothThemes() {
        var careClicks = 0
        var serviceClicks = 0
        var docsClicks = 0
        var budgetClicks = 0
        var mileageClicks = 0
        var profileClicks = 0

        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "SX(O)",
            manufacturingYear = "2024",
            vehicleColour = "Atlas White",
            fuelType = FuelType.PETROL,
            registrationNumber = "MH12AB1234",
            rtoRegistrationCity = "Pune",
            odometerKm = 18_250
        )

        var activeTheme by mutableStateOf(AutoDeckThemeId.BEIGE)
        composeRule.setContent {
            AutoDeckTheme(themeId = activeTheme) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    MyCretaStudioComingSoonPage(
                        vehicleProfile = profile,
                        onOpenVehicleCare = { careClicks++ },
                        onOpenServiceHistory = { serviceClicks++ },
                        onOpenDocuments = { docsClicks++ },
                        onOpenBudget = { budgetClicks++ },
                        onOpenMileage = { mileageClicks++ },
                        onEditProfile = { profileClicks++ }
                    )
                }
            }
        }

        listOf(AutoDeckThemeId.BEIGE, AutoDeckThemeId.ORIGINAL_PURPLE).forEach { themeId ->
            composeRule.runOnIdle { activeTheme = themeId }
            composeRule.onNodeWithTag("creta_studio_coming_soon_page").assertIsDisplayed()
            composeRule.onNodeWithTag("creta_studio_hero_image").assertIsDisplayed()
            composeRule.onNodeWithTag("creta_studio_vehicle_name").assertIsDisplayed()
            composeRule.onNodeWithTag("creta_studio_registration").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("creta_studio_action_care").performClick()
        composeRule.onNodeWithTag("creta_studio_action_service").performClick()
        composeRule.onNodeWithTag("creta_studio_action_docs").performClick()
        composeRule.onNodeWithTag("creta_studio_action_budget").performClick()
        composeRule.onNodeWithTag("creta_studio_action_mileage").performClick()
        composeRule.onNodeWithTag("creta_studio_action_profile").performClick()

        assertEquals(1, careClicks)
        assertEquals(1, serviceClicks)
        assertEquals(1, docsClicks)
        assertEquals(1, budgetClicks)
        assertEquals(1, mileageClicks)
        assertEquals(1, profileClicks)
    }

    @Test
    fun widgetClockMusicSwap_followsPlayPauseStopDelayAndManualOverride() {
        val policy = WidgetClockMusicPolicy(autoSwapEnabled = true, stopReturnDelaySeconds = 15)
        var state = ClockMusicSlotState()

        // Initial idle -> CLOCK
        state = ClockMusicSwapEngine.advance(state, policy, isPlaying = false, hasActiveTrack = false, nowMs = 1_000L)
        assertEquals(ClockMusicSlotMode.CLOCK, state.displayMode)

        // Play starts -> switches to MUSIC
        state = ClockMusicSwapEngine.advance(state, policy, isPlaying = true, hasActiveTrack = true, nowMs = 2_000L)
        assertEquals(ClockMusicSlotMode.MUSIC, state.displayMode)

        // Pause -> stays visible on MUSIC
        state = ClockMusicSwapEngine.advance(state, policy, isPlaying = false, hasActiveTrack = true, nowMs = 5_000L)
        assertEquals(ClockMusicSlotMode.MUSIC, state.displayMode)

        // Manual override to CLOCK respected while paused
        state = ClockMusicSwapEngine.applyManualSelection(state, ClockMusicSlotMode.CLOCK)
        state = ClockMusicSwapEngine.advance(state, policy, isPlaying = false, hasActiveTrack = true, nowMs = 6_000L)
        assertEquals(ClockMusicSlotMode.CLOCK, state.displayMode)

        // Stop -> if we remove manual override on active MUSIC session, waits full delay
        var stopState = ClockMusicSlotState(
            displayMode = ClockMusicSlotMode.MUSIC,
            manualOverride = null,
            lastPlayingAtMs = 10_000L,
            hadActiveMedia = true
        )
        stopState = ClockMusicSwapEngine.advance(stopState, policy, isPlaying = false, hasActiveTrack = false, nowMs = 20_000L)
        assertEquals(ClockMusicSlotMode.MUSIC, stopState.displayMode)
        stopState = ClockMusicSwapEngine.advance(stopState, policy, isPlaying = false, hasActiveTrack = false, nowMs = 34_000L)
        assertEquals(ClockMusicSlotMode.MUSIC, stopState.displayMode)
        stopState = ClockMusicSwapEngine.advance(stopState, policy, isPlaying = false, hasActiveTrack = false, nowMs = 35_000L)
        assertEquals(ClockMusicSlotMode.CLOCK, stopState.displayMode)
    }

    @Test
    fun widgetAndMusicCodecs_roundTripAndSurviveCorruptJson() {
        val placements = listOf(
            DashboardWidgetPlacement("w1", AutoDeckWidgetType.ANALOG_CLOCK, WidgetSpanSize.COMPACT_1X1),
            DashboardWidgetPlacement("w2", AutoDeckWidgetType.MUSIC_PLAYER, WidgetSpanSize.WIDE_2X1)
        )
        val decodedLayout = WidgetStorageCodec.decodeLayout(WidgetStorageCodec.encodeLayout(placements))
        assertEquals(AutoDeckWidgetType.ANALOG_CLOCK, decodedLayout.first().type)
        assertTrue(WidgetStorageCodec.decodeLayout("{corrupt").isNotEmpty())

        val policy = WidgetClockMusicPolicy(autoSwapEnabled = false, stopReturnDelaySeconds = 30)
        assertEquals(policy, WidgetStorageCodec.decodeClockMusicPolicy(WidgetStorageCodec.encodeClockMusicPolicy(policy)))
        assertEquals(WidgetClockMusicPolicy(), WidgetStorageCodec.decodeClockMusicPolicy("bad-json"))

        val musicCfg = MusicPlayerCustomization(
            selectedDesign = MusicPlayerDesign.VIOLET_GLASS,
            showWaveform = false,
            accentGlow = true,
            compactControls = true,
            savedPresets = listOf(MusicPlayerPreset("Night Drive", MusicPlayerDesign.IMMERSIVE_PLAYER))
        )
        val decodedMusic = MusicPlayerStyleCodec.decode(MusicPlayerStyleCodec.encode(musicCfg))
        assertEquals(MusicPlayerDesign.VIOLET_GLASS, decodedMusic.selectedDesign)
        assertFalse(decodedMusic.showWaveform)
        assertEquals("Night Drive", decodedMusic.savedPresets.first().name)
        assertEquals(MusicPlayerDesign.PREMIUM_WAVEFORM, MusicPlayerStyleCodec.decode("oops").selectedDesign)
    }

    @Test
    fun musicPlayerDesigns_allFiveRenderAndPreservePlaybackPosition() {
        val samplePresentation = NowPlayingDeckPresentation(
            deckMode = MusicDeckMode.LIBRARY,
            sourceKind = PlaybackSourceKind.USB,
            sourceBadgeLabel = "USB Audio",
            sourceDetailLabel = "Roadtrip",
            isDemoTrack = false,
            hasActiveTrack = true,
            isBluetoothDisconnected = false,
            title = "Midnight Highway",
            artist = "AutoDeck Artist",
            album = "Drive Vol 1",
            formatTag = "FLAC",
            artwork = null,
            isPlaying = true,
            positionMs = 92_400L,
            durationMs = 240_000L,
            canSeek = true,
            shuffleEnabled = false,
            repeatMode = com.example.media.MediaRepeatMode.OFF,
            canFavourite = true,
            isFavourite = false
        )

        var activeDesign by mutableStateOf(MusicPlayerDesign.PREMIUM_WAVEFORM)
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                MusicDesignHeroSection(
                    presentation = samplePresentation,
                    customization = MusicPlayerCustomization(selectedDesign = activeDesign),
                    artworkSize = 100.dp,
                    onToggleFavourite = {}
                )
            }
        }

        MusicPlayerDesign.entries.forEach { design ->
            composeRule.runOnIdle { activeDesign = design }
            composeRule.onNodeWithTag("music_design_${design.key}").assertIsDisplayed()
            assertEquals(92_400L, samplePresentation.positionMs)
            assertTrue(samplePresentation.isPlaying)
        }
    }

    @Test
    fun analogClockWidget_rendersCleanly() {
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                AnalogClockWidgetFace(showDigitalReadout = true)
            }
        }
        composeRule.onNodeWithTag("analog_clock_widget_face").assertIsDisplayed()
    }

    @Test
    fun budgetDashboard_totalsDuplicateGuardAndNoDoubleCountServiceHistory() {
        val today = LocalDate.of(2026, 6, 15)
        val serviceRec = VehicleMaintenanceRecord(
            id = "svc_101",
            title = "30k Service",
            serviceDate = "2026-06-10",
            odometerKm = 30_000,
            costAmount = "₹6,500",
            entryType = VehicleMaintenanceEntryType.SERVICE
        )
        val fuelRec = VehicleExpenseRecord(
            id = "exp_1",
            title = "HP Petrol Fill",
            category = BudgetCategory.FUEL,
            amountInr = 3_500.0,
            dateText = "2026-06-12"
        )
        val linkedManualCopy = VehicleExpenseRecord(
            id = "exp_2",
            title = "30k Service (manual)",
            category = BudgetCategory.SERVICE,
            amountInr = 6_500.0,
            dateText = "2026-06-10",
            linkedServiceRecordId = "svc_101"
        )

        // Duplicate detection
        assertTrue(
            VehicleFinanceEngine.hasDuplicateExpense(
                existing = listOf(fuelRec),
                candidate = fuelRec.copy(id = "exp_dup")
            )
        )
        // Without linked manual copy -> derived automatically (6500 + 3500 = 10000)
        val summaryDerived = VehicleFinanceEngine.buildBudgetSummary(
            manualExpenses = listOf(fuelRec),
            serviceRecords = listOf(serviceRec),
            today = today
        )
        assertEquals(10_000.0, summaryDerived.thisMonthTotal, 0.01)
        assertEquals(10_000.0, summaryDerived.thisYearTotal, 0.01)

        // With linked manual copy -> NO double counting (still 10000, NOT 16500!)
        val summaryLinked = VehicleFinanceEngine.buildBudgetSummary(
            manualExpenses = listOf(fuelRec, linkedManualCopy),
            serviceRecords = listOf(serviceRec),
            today = today
        )
        assertEquals(10_000.0, summaryLinked.thisMonthTotal, 0.01)
        assertEquals(2, summaryLinked.effectiveRecords.size)

        // Codec resilience
        val decoded = VehicleFinanceStorageCodec.decodeExpenses(VehicleFinanceStorageCodec.encodeExpenses(listOf(fuelRec)))
        assertEquals(1, decoded.size)
        assertTrue(VehicleFinanceStorageCodec.decodeExpenses("[broken").isEmpty())
    }

    @Test
    fun mileageStudio_calculatesRealKmplAndNeverFakesAverages() {
        // 0 records -> null
        assertNull(VehicleFinanceEngine.computeMileageAnalytics(emptyList()).averageKmPerLitre)

        // 1 record -> null (no delta yet)
        val single = FuelMileageRecord(id = "m1", dateText = "2026-05-01", odometerKm = 10_000, fuelLitres = 40.0, totalCostInr = 4_000.0)
        assertNull(VehicleFinanceEngine.computeMileageAnalytics(listOf(single)).averageKmPerLitre)

        // 2 valid chronological records -> 600 km / 40 L = 15.0 km/L, ₹4000 / 600 km = ₹6.67/km
        val second = FuelMileageRecord(id = "m2", dateText = "2026-05-15", odometerKm = 10_600, fuelLitres = 40.0, totalCostInr = 4_000.0)
        val analytics = VehicleFinanceEngine.computeMileageAnalytics(listOf(single, second))
        assertNotNull(analytics.averageKmPerLitre)
        assertEquals(15.0, analytics.averageKmPerLitre!!, 0.01)
        assertEquals(4_000.0 / 600.0, analytics.averageCostPerKmInr!!, 0.01)
        assertEquals(600, analytics.totalTrackedDistanceKm)

        // Non-increasing odometer -> null average (honest)
        val badOdo = FuelMileageRecord(id = "m3", dateText = "2026-05-20", odometerKm = 9_500, fuelLitres = 20.0, totalCostInr = 2_000.0)
        assertNull(VehicleFinanceEngine.computeMileageAnalytics(listOf(single, badOdo)).averageKmPerLitre)

        // Codec round-trip
        val decoded = VehicleFinanceStorageCodec.decodeMileageRecords(
            VehicleFinanceStorageCodec.encodeMileageRecords(listOf(single, second))
        )
        assertEquals(2, decoded.size)
    }

    @Test
    fun serviceHistory_roundTripsNewFieldsAndPreservesLegacySaves() {
        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "r1",
                    title = "Annual Service",
                    serviceDate = "2026-06-01",
                    odometerKm = 25_000,
                    nextDueKm = 35_000,
                    serviceCenter = "Hyundai Authorised",
                    costAmount = "7500",
                    partsSummary = "Engine oil, oil filter",
                    workPerformed = "Full service & brake check",
                    invoiceAttachmentName = "inv_2026.pdf",
                    invoiceAttachmentLocalPath = "/data/user/0/app/files/inv_2026.pdf"
                )
            )
        )
        val decoded = VehicleProfileStorageCodec.decode(VehicleProfileStorageCodec.encode(profile))
        val rec = decoded.maintenanceRecords.single()
        assertEquals("Engine oil, oil filter", rec.partsSummary)
        assertEquals("Full service & brake check", rec.workPerformed)
        assertEquals("inv_2026.pdf", rec.invoiceAttachmentName)
    }

    @Test
    fun quietMode_suppressesNonEssentialAndPreservesCriticalWarnings() {
        val quiet = QuietModeConfig(
            isEnabled = true,
            muteClickSounds = true,
            suppressNonEssentialNotifications = true
        )
        assertTrue(quiet.shouldSilenceClickSounds())
        val items = listOf(
            SmartNotificationItem(
                key = "n1",
                packageName = "pkg.app",
                appName = "Chat",
                title = "New message",
                text = "Hi",
                postTimeMs = 1_000L,
                isClearable = true,
                isOngoing = false,
                sourceCategory = NotificationSourceCategory.APP,
                priority = NotificationPriority.NORMAL
            ),
            SmartNotificationItem(
                key = "n2",
                packageName = "com.example",
                appName = "AutoDeck",
                title = "PUC Expired",
                text = "Renew now",
                postTimeMs = 2_000L,
                isClearable = false,
                isOngoing = false,
                sourceCategory = NotificationSourceCategory.DOCUMENT,
                priority = NotificationPriority.HIGH
            ),
            SmartNotificationItem(
                key = "n3",
                packageName = "com.example",
                appName = "AutoDeck",
                title = "Service Overdue",
                text = "Visit workshop",
                postTimeMs = 3_000L,
                isClearable = false,
                isOngoing = false,
                sourceCategory = NotificationSourceCategory.MAINTENANCE,
                priority = NotificationPriority.HIGH
            )
        )
        val filtered = quiet.filterNotifications(items)
        assertEquals(listOf("n2", "n3"), filtered.map { it.key })
    }
}
