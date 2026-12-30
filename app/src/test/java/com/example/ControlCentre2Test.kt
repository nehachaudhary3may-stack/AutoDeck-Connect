package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.drivemode.DrivingModeId
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class ControlCentre2Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun rendersLiveDeviceStatesAndHonestRestrictionNotices() {
        var writeSettingsRequested = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(
                        formattedTime = "14:20",
                        hasWifiHardware = true,
                        isWifiEnabled = true,
                        isWifiConnected = true,
                        wifiSsid = "CretaHotspot",
                        hasBluetoothAdapter = true,
                        bluetoothPermissionGranted = false,
                        isBluetoothEnabled = true,
                        isBluetoothConnected = false,
                        connectedUsbDeviceCount = 2
                    ),
                    volumeState = VolumeUiState(
                        volumePercent = 60,
                        currentIndex = 9,
                        maxIndex = 15,
                        isMuted = false,
                        isVolumeFixed = false
                    ),
                    brightnessState = BrightnessUiState(
                        percent = 45,
                        canWriteSystemSettings = false,
                        isAutoBrightness = true,
                        isWindowFallbackOnly = true
                    ),
                    currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                    onDismiss = {},
                    onToggleDayNightTheme = {},
                    onSelectObsidianTheme = {},
                    onBrightnessChange = {},
                    onRequestWriteSettings = { writeSettingsRequested = true },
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
                    onVolumePercentChange = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("control_centre_brightness_value", useUnmergedTree = true)
            .assertTextContains("45%")
        composeTestRule.onNodeWithTag("control_centre_volume_value", useUnmergedTree = true)
            .assertTextContains("60% (9/15)")
        composeTestRule.onNodeWithTag("quick_settings_write_settings_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(writeSettingsRequested)

        composeTestRule.onNodeWithTag("control_centre_limits_strip", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun disablesUnavailableHardwareAndFixedVolumeControlsHonestly() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(
                        hasWifiHardware = false,
                        hasBluetoothAdapter = false,
                        bluetoothPermissionGranted = true
                    ),
                    volumeState = VolumeUiState(
                        volumePercent = 100,
                        currentIndex = 15,
                        maxIndex = 15,
                        isVolumeFixed = true
                    ),
                    brightnessState = BrightnessUiState(
                        percent = 80,
                        canWriteSystemSettings = true,
                        isWindowFallbackOnly = false
                    ),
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
                    onVolumePercentChange = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_wifi").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("quick_settings_hotspot").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("quick_settings_bluetooth").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("quick_settings_mute").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("quick_settings_volume_slider").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("control_centre_volume_value", useUnmergedTree = true).assertTextContains("Fixed")
    }

    @Test
    fun functionalControlsInvokeExpectedCallbacks() {
        var selectedTheme: AutoDeckThemeId? = null
        var selectedMode: DrivingModeId? = null
        var screensaverOpened = false
        var dayNightToggled = false
        var mapsOpened = false
        var musicOpened = false
        var phoneOpened = false
        var radioOpened = false
        var displaySettingsOpened = false
        var soundSettingsOpened = false
        var systemBtOpened = false
        var androidSettingsOpened = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(),
                    volumeState = VolumeUiState(),
                    brightnessState = BrightnessUiState(canWriteSystemSettings = true),
                    currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                    onDismiss = {},
                    onToggleDayNightTheme = { dayNightToggled = true },
                    onSelectObsidianTheme = { selectedTheme = AutoDeckThemeId.OBSIDIAN_COBALT },
                    onSelectTheme = { selectedTheme = it },
                    onBrightnessChange = {},
                    onRequestWriteSettings = {},
                    onToggleWifi = {},
                    onOpenBluetooth = {},
                    onOpenHotspot = {},
                    onToggleMute = {},
                    onOpenInstalledApps = {},
                    onOpenWidgets = {},
                    onTriggerVoice = {},
                    onOpenScreensaver = { screensaverOpened = true },
                    onOpenAutoDeckSettings = {},
                    onOpenAndroidSettings = { androidSettingsOpened = true },
                    onVolumePercentChange = {},
                    activeDrivingModeId = DrivingModeId.NORMAL,
                    onSelectDrivingMode = { selectedMode = it },
                    onOpenDrivingModes = {},
                    onOpenDisplaySettings = { displaySettingsOpened = true },
                    onOpenSoundSettings = { soundSettingsOpened = true },
                    onOpenSystemBluetoothSettings = { systemBtOpened = true },
                    onOpenMapsShortcut = { mapsOpened = true },
                    onOpenMusicShortcut = { musicOpened = true },
                    onOpenPhoneShortcut = { phoneOpened = true },
                    onOpenRadioShortcut = { radioOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_day_night_toggle").performScrollTo().performClick()
        assertTrue(dayNightToggled)

        composeTestRule.onNodeWithTag("quick_settings_screensaver_button").performScrollTo().performClick()
        assertTrue(screensaverOpened)

        composeTestRule.onNodeWithTag("quick_settings_theme_midnight_blue").performScrollTo().performClick()
        assertEquals(AutoDeckThemeId.MIDNIGHT_BLUE, selectedTheme)

        composeTestRule.onNodeWithTag("quick_settings_driving_mode_highway").performScrollTo().performClick()
        assertEquals(DrivingModeId.HIGHWAY, selectedMode)

        composeTestRule.onNodeWithTag("control_centre_shortcut_maps").performScrollTo().performClick()
        assertTrue(mapsOpened)

        composeTestRule.onNodeWithTag("control_centre_shortcut_music").performScrollTo().performClick()
        assertTrue(musicOpened)

        composeTestRule.onNodeWithTag("control_centre_shortcut_phone").performScrollTo().performClick()
        assertTrue(phoneOpened)

        composeTestRule.onNodeWithTag("control_centre_shortcut_radio").performScrollTo().performClick()
        assertTrue(radioOpened)

        composeTestRule.onNodeWithTag("quick_settings_display_settings").performScrollTo().performClick()
        assertTrue(displaySettingsOpened)

        composeTestRule.onNodeWithTag("quick_settings_sound_settings").performScrollTo().performClick()
        assertTrue(soundSettingsOpened)

        composeTestRule.onNodeWithTag("quick_settings_system_bt_settings").performScrollTo().performClick()
        assertTrue(systemBtOpened)

        composeTestRule.onNodeWithTag("quick_settings_android_settings").performScrollTo().performClick()
        assertTrue(androidSettingsOpened)
    }
}
