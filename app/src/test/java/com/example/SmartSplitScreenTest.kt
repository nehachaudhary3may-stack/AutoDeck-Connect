package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.VehicleProfile
import com.example.launcher.InstalledApp
import com.example.media.MediaUiState
import com.example.splitscreen.AppSplitSupportStatus
import com.example.splitscreen.InstalledAppSplitCapability
import com.example.splitscreen.SmartSplitScreenCodec
import com.example.splitscreen.SmartSplitScreenConfig
import com.example.splitscreen.SmartSplitScreenController
import com.example.splitscreen.SplitLaunchOutcome
import com.example.splitscreen.SplitPaneModule
import com.example.splitscreen.SplitRatioPreset
import com.example.splitscreen.SplitScreenMode
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.splitscreen.SmartSplitScreen
import com.example.ui.splitscreen.SplitPaneActions
import com.example.ui.splitscreen.SplitPaneLiveData
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.ClockGalleryConfig
import com.example.widgets.WidgetWeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartSplitScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleApp(pkg: String, label: String) = InstalledApp(
        packageName = pkg,
        activityName = "$pkg.MainActivity",
        label = label,
        icon = null
    )

    private fun sampleLiveData() = SplitPaneLiveData(
        systemStatus = SystemStatusState(
            formattedTime = "10:15",
            formattedDate = "Sat, 26/12",
            isWifiConnected = true,
            wifiSsid = "CarHotspot",
            isBluetoothConnected = true
        ),
        volumeState = VolumeUiState(volumePercent = 60, isMuted = false),
        mediaState = MediaUiState(
            isActiveSession = true,
            trackTitle = "Highway Horizon",
            artistName = "AutoDeck FM",
            isPlaying = true,
            positionMs = 45_000L,
            durationMs = 180_000L
        ),
        tripTelemetry = TripTelemetryState(
            gpsStatus = TripGpsStatus.GPS_DISABLED,
            hasGpsFix = false
        ),
        weather = WidgetWeatherSnapshot(
            locationLabel = "Bengaluru",
            temperatureC = 24.0,
            conditionLabel = "Partly Cloudy",
            isCachedOffline = true,
            updatedAtEpochMs = 1_700_000_000_000L
        ),
        vehicleProfile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            odometerKm = 18500
        ),
        clockGalleryConfig = ClockGalleryConfig(),
        installedApps = listOf(
            sampleApp("com.example.maps", "Maps"),
            sampleApp("com.example.legacy", "Legacy App")
        )
    )

    @Test
    fun codec_roundTripsAndSanitizesDuplicatePanesAndInvalidJson() {
        val original = SmartSplitScreenConfig(
            leftPane = SplitPaneModule.TRIP,
            rightPane = SplitPaneModule.WEATHER,
            ratioPreset = SplitRatioPreset.LEFT_WIDE_60_40,
            preferredMode = SplitScreenMode.ANDROID_OS_SPLIT,
            lastPairedAppA = "com.example.maps",
            lastPairedAppB = "com.example.music"
        )
        val decoded = SmartSplitScreenCodec.decode(SmartSplitScreenCodec.encode(original))
        assertEquals(original, decoded)

        val fallback = SmartSplitScreenCodec.decode("{invalid json")
        assertEquals(SmartSplitScreenConfig(), fallback)

        val swapped = original.swapped()
        assertEquals(SplitPaneModule.WEATHER, swapped.leftPane)
        assertEquals(SplitPaneModule.TRIP, swapped.rightPane)
        assertEquals(SplitRatioPreset.RIGHT_WIDE_40_60, swapped.ratioPreset)

        val duplicate = SmartSplitScreenConfig(
            leftPane = SplitPaneModule.MUSIC,
            rightPane = SplitPaneModule.MUSIC
        ).sanitized()
        assertTrue(duplicate.leftPane != duplicate.rightPane)
    }

    @Test
    fun classifyResizeMode_reportsExpectedSupportStatuses() {
        val app = sampleApp("com.test.app", "Test")
        assertEquals(
            AppSplitSupportStatus.RESIZEABLE,
            SmartSplitScreenController.classifyResizeMode(app, 2, 34).supportStatus
        )
        assertEquals(
            AppSplitSupportStatus.RESIZEABLE_VIA_SDK,
            SmartSplitScreenController.classifyResizeMode(app, 1, 29).supportStatus
        )
        assertEquals(
            AppSplitSupportStatus.UNRESIZEABLE,
            SmartSplitScreenController.classifyResizeMode(app, 0, 34).supportStatus
        )
        assertEquals(
            AppSplitSupportStatus.RESIZEABLE_VIA_SDK,
            SmartSplitScreenController.classifyResizeMode(app, null, 29).supportStatus
        )
        assertEquals(
            AppSplitSupportStatus.UNRESIZEABLE,
            SmartSplitScreenController.classifyResizeMode(app, null, 22).supportStatus
        )
        assertEquals(
            AppSplitSupportStatus.UNKNOWN,
            SmartSplitScreenController.classifyResizeMode(app, null, 0).supportStatus
        )
    }

    @Test
    fun launchAppAdjacent_handlesUnsupportedAndNonMultiWindowHonestly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val restrictedCap = InstalledAppSplitCapability(
            app = sampleApp("com.legacy.app", "Legacy App"),
            supportStatus = AppSplitSupportStatus.UNRESIZEABLE,
            reason = "resizeableActivity=false",
            targetSdkVersion = 33
        )
        assertTrue(
            SmartSplitScreenController.launchAppAdjacent(
                context = context,
                capability = restrictedCap,
                isCurrentlyInMultiWindow = true
            ) is SplitLaunchOutcome.UnsupportedApp
        )

        val readyCap = InstalledAppSplitCapability(
            app = sampleApp("com.ready.app", "Ready App"),
            supportStatus = AppSplitSupportStatus.RESIZEABLE,
            reason = "Declares multi-window resizeable support.",
            targetSdkVersion = 34
        )
        assertTrue(
            SmartSplitScreenController.launchAppAdjacent(
                context = context,
                capability = readyCap,
                isCurrentlyInMultiWindow = false
            ) is SplitLaunchOutcome.RequiresSystemSplitMode
        )
    }

    @Test
    fun cockpitUi_rendersBothPanesChangesRatioSwapsAndPicksModule() {
        val configState = androidx.compose.runtime.mutableStateOf(SmartSplitScreenConfig())
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    SmartSplitScreen(
                        config = configState.value,
                        liveData = sampleLiveData(),
                        actions = SplitPaneActions(),
                        isInMultiWindowMode = false,
                        onUpdateConfig = { configState.value = it },
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("split_left_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("split_right_pane").assertIsDisplayed()
        composeTestRule.onNodeWithText("Highway Horizon").assertIsDisplayed()

        composeTestRule.onNodeWithTag("split_ratio_60_40").performScrollTo().performClick()
        assertEquals(SplitRatioPreset.LEFT_WIDE_60_40, configState.value.ratioPreset)

        composeTestRule.onNodeWithTag("split_screen_swap_button").performScrollTo().performClick()
        assertEquals(SplitPaneModule.MUSIC, configState.value.leftPane)
        assertEquals(SplitPaneModule.CLOCK, configState.value.rightPane)
        assertEquals(SplitRatioPreset.RIGHT_WIDE_40_60, configState.value.ratioPreset)

        composeTestRule.onNodeWithTag("split_screen_change_left").performClick()
        composeTestRule.onNodeWithTag("split_picker_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("split_picker_item_vehicle_care").performScrollTo().performClick()
        assertEquals(SplitPaneModule.VEHICLE_CARE, configState.value.leftPane)
    }

    @Test
    fun androidOsSplitMode_showsLimitationFiltersAndHonestDialog() {
        val readyApp = sampleApp("com.example.maps", "Maps")
        val restrictedApp = sampleApp("com.example.legacy", "Legacy App")
        val caps = listOf(
            InstalledAppSplitCapability(
                app = readyApp,
                supportStatus = AppSplitSupportStatus.RESIZEABLE,
                reason = "Declares multi-window resizeable support.",
                targetSdkVersion = 34
            ),
            InstalledAppSplitCapability(
                app = restrictedApp,
                supportStatus = AppSplitSupportStatus.UNRESIZEABLE,
                reason = "resizeableActivity=false",
                targetSdkVersion = 33
            )
        )
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    SmartSplitScreen(
                        config = SmartSplitScreenConfig(preferredMode = SplitScreenMode.ANDROID_OS_SPLIT),
                        liveData = sampleLiveData(),
                        actions = SplitPaneActions(),
                        isInMultiWindowMode = false,
                        onUpdateConfig = {},
                        onBack = {},
                        capabilitiesOverride = caps
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("split_os_limitation_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Not Supported").assertIsDisplayed()

        composeTestRule.onNodeWithTag("split_filter_ready").performClick()
        composeTestRule.onNodeWithTag("split_app_row_com.example.maps").assertIsDisplayed()
        composeTestRule.onNodeWithTag("split_app_row_com.example.legacy").assertDoesNotExist()

        composeTestRule.onNodeWithTag("split_filter_restricted").performClick()
        composeTestRule.onNodeWithTag("split_app_row_com.example.legacy").assertIsDisplayed()

        composeTestRule.onNodeWithTag("split_launch_btn_com.example.legacy").performClick()
        composeTestRule.onNodeWithTag("split_launch_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("split_dialog_open_normal").assertIsDisplayed()
    }

    @Test
    fun quickSettingsPanel_exposesSmartSplitScreenShortcut() {
        var opened = false
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    QuickSettingsPanelOverlay(
                        visible = true,
                        systemStatus = SystemStatusState(),
                        volumeState = VolumeUiState(),
                        brightnessState = BrightnessUiState(),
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
                        onOpenSplitScreen = { opened = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_split_screen_button").performScrollTo().performClick()
        assertTrue(opened)
    }
}
