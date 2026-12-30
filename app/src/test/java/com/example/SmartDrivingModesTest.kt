package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.audio.SoundPreset
import com.example.drivemode.DrivingModeAutomationConfig
import com.example.drivemode.DrivingModeId
import com.example.drivemode.DrivingModeProfile
import com.example.drivemode.DrivingModeShortcut
import com.example.drivemode.SmartDrivingModesCodec
import com.example.drivemode.SmartDrivingModesConfig
import com.example.drivemode.SmartDrivingModesDefaults
import com.example.drivemode.SmartDrivingModesEngine
import com.example.profiles.DriverProfile
import com.example.profiles.DriverProfilesStoreState
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.dashboard.HomePrimaryWidgetSize
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.drivemode.SmartDrivingModesScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.widgets.AutoDeckWidgetType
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class SmartDrivingModesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun codecRoundTripAndInvalidFallback() {
        val customCity = SmartDrivingModesDefaults.defaultProfile(DrivingModeId.CITY).copy(
            brightnessPercent = 140, // clamped to 100
            themeId = AutoDeckThemeId.BURGUNDY,
            primaryWidgetMode = HomePrimaryWidgetMode.MUSIC_ONLY,
            primaryWidgetSize = HomePrimaryWidgetSize.WIDE,
            applyPreferredWidgets = true,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.TRIP_COMPUTER,
                AutoDeckWidgetType.MILEAGE_SUMMARY,
                AutoDeckWidgetType.TRIP_COMPUTER
            ),
            uiSoundsEnabled = false,
            uiSoundVolumePercent = -20, // clamped to 0
            soundPreset = SoundPreset.ROCK,
            preferredShortcuts = listOf(
                DrivingModeShortcut.MAPS,
                DrivingModeShortcut.MUSIC,
                DrivingModeShortcut.PHONE,
                DrivingModeShortcut.SPLIT_SCREEN,
                DrivingModeShortcut.WEATHER // truncated to max 4
            )
        )
        val original = SmartDrivingModesConfig(
            activeMode = DrivingModeId.HIGHWAY,
            automation = DrivingModeAutomationConfig(
                nightScheduleEnabled = true,
                nightStartHour = 20,
                nightEndHour = 5,
                gpsSpeedSuggestionEnabled = true,
                highwayThresholdKmh = 80,
                cityMaxThresholdKmh = 55,
                parkingSpeedThresholdKmh = 3
            ),
            lastSwitchSource = "Manual",
            lastSwitchedAtEpochMs = 1_700_000_000_000L
        ).withProfile(customCity)

        val encoded = SmartDrivingModesCodec.encode(original)
        val decoded = SmartDrivingModesCodec.decode(encoded)

        assertEquals(DrivingModeId.HIGHWAY, decoded.activeMode)
        assertEquals("Manual", decoded.lastSwitchSource)
        assertEquals(1_700_000_000_000L, decoded.lastSwitchedAtEpochMs)
        assertTrue(decoded.automation.nightScheduleEnabled)
        assertEquals(20, decoded.automation.nightStartHour)
        assertEquals(5, decoded.automation.nightEndHour)
        assertTrue(decoded.automation.gpsSpeedSuggestionEnabled)

        val decodedCity = decoded.profileFor(DrivingModeId.CITY)
        assertEquals(100, decodedCity.brightnessPercent)
        assertEquals(0, decodedCity.uiSoundVolumePercent)
        assertEquals(AutoDeckThemeId.BURGUNDY, decodedCity.themeId)
        assertEquals(HomePrimaryWidgetMode.MUSIC_ONLY, decodedCity.primaryWidgetMode)
        assertEquals(HomePrimaryWidgetSize.WIDE, decodedCity.primaryWidgetSize)
        assertTrue(decodedCity.applyPreferredWidgets)
        assertEquals(
            listOf(AutoDeckWidgetType.TRIP_COMPUTER, AutoDeckWidgetType.MILEAGE_SUMMARY),
            decodedCity.preferredWidgetTypes
        )
        assertFalse(decodedCity.uiSoundsEnabled)
        assertEquals(SoundPreset.ROCK, decodedCity.soundPreset)
        assertEquals(4, decodedCity.preferredShortcuts.size)

        // Corrupt JSON gracefully falls back to default config with all 7 profiles
        val fallback = SmartDrivingModesCodec.decode("{invalid-json")
        assertEquals(DrivingModeId.NORMAL, fallback.activeMode)
        assertEquals(7, fallback.profiles.size)
        assertEquals(4, DrivingModeId.featuredExperiences.size)
    }

    @Test
    fun driveExperienceProfilesRoundTripAndMotionSafetyPolicy() {
        val customNight = SmartDrivingModesDefaults.defaultProfile(DrivingModeId.NIGHT).copy(
            applyClockStyle = true,
            clockStyle = DynamicClockStyle.OLED_MINIMAL,
            clockThemeMode = ScreensaverThemeMode.DARK,
            minimalDashboard = true,
            preferredDriverProfileId = "driver_night_owl"
        )
        val customPassenger = SmartDrivingModesDefaults.defaultProfile(DrivingModeId.PASSENGER).copy(
            ambientSoundEnabled = true,
            preferredDriverProfileId = "driver_family"
        )
        val encoded = SmartDrivingModesCodec.encode(
            SmartDrivingModesConfig(activeMode = DrivingModeId.LONG_JOURNEY)
                .withProfile(customNight)
                .withProfile(customPassenger)
        )
        val decoded = SmartDrivingModesCodec.decode(encoded)

        assertEquals(DrivingModeId.LONG_JOURNEY, decoded.activeMode)
        val night = decoded.profileFor(DrivingModeId.NIGHT)
        assertTrue(night.applyClockStyle)
        assertEquals(DynamicClockStyle.OLED_MINIMAL, night.clockStyle)
        assertEquals(ScreensaverThemeMode.DARK, night.clockThemeMode)
        assertTrue(night.minimalDashboard)
        assertEquals("driver_night_owl", night.preferredDriverProfileId)

        val longJourney = decoded.profileFor(DrivingModeId.LONG_JOURNEY)
        assertTrue(DrivingModeShortcut.FUEL_FINDER in longJourney.preferredShortcuts)
        assertTrue(DrivingModeShortcut.VEHICLE_CARE in longJourney.preferredShortcuts)
        assertTrue(DrivingModeShortcut.PARKING in longJourney.preferredShortcuts)
        assertTrue(DrivingModeShortcut.MUSIC in longJourney.preferredShortcuts)

        val passenger = decoded.profileFor(DrivingModeId.PASSENGER)
        assertTrue(passenger.ambientSoundEnabled)
        assertEquals("driver_family", passenger.preferredDriverProfileId)
        assertTrue(DrivingModeShortcut.MEDIA_LIBRARY in passenger.preferredShortcuts)
        assertTrue(DrivingModeShortcut.AMBIENT_SOUND in passenger.preferredShortcuts)
        assertTrue(DrivingModeShortcut.PASSENGER_DASHBOARD in passenger.preferredShortcuts)

        // Motion safety policy blocks distracting media while moving
        assertTrue(SmartDrivingModesEngine.isDistractingMediaBlocked(DrivingModeId.PASSENGER, isVehicleMoving = true))
        assertFalse(SmartDrivingModesEngine.isDistractingMediaBlocked(DrivingModeId.PASSENGER, isVehicleMoving = false))
        assertFalse(SmartDrivingModesEngine.isDistractingMediaBlocked(DrivingModeId.LONG_JOURNEY, isVehicleMoving = true))
        assertTrue(SmartDrivingModesEngine.shouldBlockAutoSwitch(DrivingModeId.PASSENGER, isVehicleMoving = true))
        assertTrue(SmartDrivingModesEngine.isShortcutRestrictedWhileMoving(DrivingModeShortcut.MEDIA_LIBRARY, isVehicleMoving = true))
        assertTrue(SmartDrivingModesEngine.isShortcutRestrictedWhileMoving(DrivingModeShortcut.PASSENGER_DASHBOARD, isVehicleMoving = true))
        assertFalse(SmartDrivingModesEngine.isShortcutRestrictedWhileMoving(DrivingModeShortcut.AMBIENT_SOUND, isVehicleMoving = true))
    }

    @Test
    fun nightScheduleHandlesOvernightDaytimeAndEqualHours() {
        // Overnight 19:00 -> 06:00
        assertTrue(SmartDrivingModesEngine.isNightScheduleActive(22, 19, 6))
        assertTrue(SmartDrivingModesEngine.isNightScheduleActive(3, 19, 6))
        assertTrue(SmartDrivingModesEngine.isNightScheduleActive(19, 19, 6))
        assertFalse(SmartDrivingModesEngine.isNightScheduleActive(6, 19, 6))
        assertFalse(SmartDrivingModesEngine.isNightScheduleActive(12, 19, 6))

        // Same-day window 08:00 -> 17:00
        assertTrue(SmartDrivingModesEngine.isNightScheduleActive(10, 8, 17))
        assertFalse(SmartDrivingModesEngine.isNightScheduleActive(18, 8, 17))

        // Equal start/end means disabled/empty window
        assertFalse(SmartDrivingModesEngine.isNightScheduleActive(19, 19, 19))
    }

    @Test
    fun suggestionEngineUsesOnlyEnabledSupportedTriggers() {
        val noFixTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.SEARCHING, hasGpsFix = false, currentSpeedKmh = 95f)
        val liveHighwayTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.LIVE, hasGpsFix = true, currentSpeedKmh = 92f)
        val liveCityTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.LIVE, hasGpsFix = true, currentSpeedKmh = 35f)
        val liveParkingTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.LIVE, hasGpsFix = true, currentSpeedKmh = 0f)

        // Disabled triggers return null
        val disabledCfg = SmartDrivingModesConfig(activeMode = DrivingModeId.NORMAL)
        assertNull(SmartDrivingModesEngine.evaluateSuggestedMode(disabledCfg, localHour = 22, tripTelemetry = liveHighwayTelemetry))

        // Night schedule enabled triggers Night when active mode != NIGHT
        val nightCfg = SmartDrivingModesConfig(
            activeMode = DrivingModeId.NORMAL,
            automation = DrivingModeAutomationConfig(nightScheduleEnabled = true, nightStartHour = 19, nightEndHour = 6)
        )
        val nightSuggestion = SmartDrivingModesEngine.evaluateSuggestedMode(nightCfg, localHour = 21, tripTelemetry = noFixTelemetry)
        assertNotNull(nightSuggestion)
        assertEquals(DrivingModeId.NIGHT, nightSuggestion!!.modeId)
        assertEquals("Night Schedule", nightSuggestion.triggerLabel)

        // Already in Night -> no suggestion
        assertNull(
            SmartDrivingModesEngine.evaluateSuggestedMode(
                nightCfg.copy(activeMode = DrivingModeId.NIGHT),
                localHour = 21,
                tripTelemetry = noFixTelemetry
            )
        )

        // GPS speed trigger ignores searching/no-fix telemetry
        val gpsCfg = SmartDrivingModesConfig(
            activeMode = DrivingModeId.NORMAL,
            automation = DrivingModeAutomationConfig(gpsSpeedSuggestionEnabled = true)
        )
        assertNull(SmartDrivingModesEngine.evaluateSuggestedMode(gpsCfg, localHour = 12, tripTelemetry = noFixTelemetry))

        // Live GPS fix suggests HIGHWAY / CITY / PARKING accurately
        assertEquals(
            DrivingModeId.HIGHWAY,
            SmartDrivingModesEngine.evaluateSuggestedMode(gpsCfg, localHour = 12, tripTelemetry = liveHighwayTelemetry)?.modeId
        )
        assertEquals(
            DrivingModeId.CITY,
            SmartDrivingModesEngine.evaluateSuggestedMode(gpsCfg, localHour = 12, tripTelemetry = liveCityTelemetry)?.modeId
        )
        assertEquals(
            DrivingModeId.PARKING,
            SmartDrivingModesEngine.evaluateSuggestedMode(gpsCfg, localHour = 12, tripTelemetry = liveParkingTelemetry)?.modeId
        )
    }

    @Test
    fun smartDrivingModesScreenDisplaysProfilesActivatesCustomizesAndAppliesSuggestion() {
        val configState = mutableStateOf(
            SmartDrivingModesConfig(
                activeMode = DrivingModeId.NORMAL,
                automation = DrivingModeAutomationConfig(
                    nightScheduleEnabled = true,
                    nightStartHour = 19,
                    nightEndHour = 6
                )
            )
        )
        var activatedPair: Pair<DrivingModeId, String>? = null
        var savedProfile: DrivingModeProfile? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                SmartDrivingModesScreen(
                    config = configState.value,
                    brightnessState = BrightnessUiState(percent = 70, canWriteSystemSettings = false),
                    tripTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.SEARCHING),
                    onActivateMode = { mode, source ->
                        activatedPair = mode to source
                        configState.value = configState.value.copy(activeMode = mode, lastSwitchSource = source)
                    },
                    onSaveProfile = { profile ->
                        savedProfile = profile
                        configState.value = configState.value.withProfile(profile)
                    },
                    onResetProfile = {},
                    onUpdateAutomation = { auto ->
                        configState.value = configState.value.copy(automation = auto)
                    },
                    onShortcutClick = {},
                    onRequestWriteSettings = {},
                    onOpenDriveModeCockpit = {},
                    onBack = {},
                    currentHourOverride = 22
                )
            }
        }

        // Honest disclaimer & suggestion card visible
        composeTestRule.onNodeWithTag("driving_modes_disclaimer_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driving_mode_suggestion_card").assertIsDisplayed()

        // All 7 profile cards present (scroll LazyVerticalGrid for off-screen cards)
        DrivingModeId.entries.forEach { modeId ->
            composeTestRule.onNodeWithTag("driving_modes_grid")
                .performScrollToNode(hasTestTag("driving_mode_card_${modeId.key}"))
            composeTestRule.onNodeWithTag("driving_mode_card_${modeId.key}").assertIsDisplayed()
        }

        // Apply Night suggestion via button
        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_mode_suggestion_card"))
        composeTestRule.onNodeWithTag("driving_mode_apply_suggestion").performClick()
        assertEquals(DrivingModeId.NIGHT to "Night Schedule", activatedPair)

        // Manual activation on Highway
        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_mode_card_highway"))
        composeTestRule.onNodeWithTag("driving_mode_activate_highway").performClick()
        assertEquals(DrivingModeId.HIGHWAY to "Manual", activatedPair)

        // Manual activation on Night
        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_mode_card_night"))
        composeTestRule.onNodeWithTag("driving_mode_activate_night").performClick()
        assertEquals(DrivingModeId.NIGHT to "Manual", activatedPair)

        // Customize City opens editor dialog and saves updated profile
        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_mode_card_city"))
        composeTestRule.onNodeWithTag("driving_mode_customize_city").performClick()
        composeTestRule.onNodeWithTag("driving_mode_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dm_editor_theme_${AutoDeckThemeId.MIDNIGHT_BLUE.key}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("dm_editor_save_button").performClick()

        val saved = savedProfile
        assertNotNull(saved)
        assertEquals(DrivingModeId.CITY, saved!!.modeId)
        assertEquals(AutoDeckThemeId.MIDNIGHT_BLUE, saved.themeId)
    }

    @Test
    fun motionSafetyBannerAndDriverProfileLinkWorkOnDriveExperienceScreen() {
        val secondaryDriver = DriverProfile(id = "drv_alex", name = "Alex")
        val storeState = DriverProfilesStoreState(
            profiles = listOf(DriverProfilesStoreState.defaultProfile(), secondaryDriver),
            activeProfileId = DriverProfilesStoreState.DEFAULT_PROFILE_ID
        )
        val config = SmartDrivingModesConfig(
            activeMode = DrivingModeId.NIGHT
        ).withProfile(
            SmartDrivingModesDefaults.defaultProfile(DrivingModeId.NIGHT).copy(
                preferredDriverProfileId = secondaryDriver.id
            )
        )
        var linkedDriverSwitched: String? = null
        var openedDriverStudio = false
        var openedPassenger = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                SmartDrivingModesScreen(
                    config = config,
                    brightnessState = BrightnessUiState(percent = 30, canWriteSystemSettings = true),
                    tripTelemetry = TripTelemetryState(gpsStatus = TripGpsStatus.LIVE, hasGpsFix = true, currentSpeedKmh = 62f),
                    driverProfilesState = storeState,
                    isVehicleMoving = true,
                    onActivateMode = { _, _ -> },
                    onSaveProfile = {},
                    onResetProfile = {},
                    onUpdateAutomation = {},
                    onShortcutClick = {},
                    onRequestWriteSettings = {},
                    onOpenDriveModeCockpit = {},
                    onOpenDriverProfiles = { openedDriverStudio = true },
                    onOpenPassengerDashboard = { openedPassenger = true },
                    onApplyDriverProfileLink = { linkedDriverSwitched = it },
                    onBack = {},
                    currentHourOverride = 21
                )
            }
        }

        composeTestRule.onNodeWithTag("driving_modes_motion_safety_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_mode_card_long_journey"))
        composeTestRule.onNodeWithTag("driving_mode_card_long_journey").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_mode_card_passenger"))
        composeTestRule.onNodeWithTag("driving_mode_card_passenger").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driving_mode_open_passenger_dashboard").performClick()
        assertTrue(openedPassenger)

        composeTestRule.onNodeWithTag("driving_modes_grid")
            .performScrollToNode(hasTestTag("driving_modes_driver_profile_card"))
        composeTestRule.onNodeWithTag("driving_modes_switch_linked_driver").performClick()
        assertEquals(secondaryDriver.id, linkedDriverSwitched)

        composeTestRule.onNodeWithTag("driving_modes_open_driver_profiles_button").performClick()
        assertTrue(openedDriverStudio)
    }

    @Test
    fun quickSettingsPanelShowsVisibleDrivingModesTile() {
        var openedDrivingModes = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(),
                    volumeState = VolumeUiState(),
                    brightnessState = BrightnessUiState(percent = 75, canWriteSystemSettings = true),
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
                    onOpenDrivingModes = { openedDrivingModes = true },
                    activeDrivingModeLabel = "Night"
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_driving_modes_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedDrivingModes)
    }
}
