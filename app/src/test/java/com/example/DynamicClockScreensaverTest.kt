package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.LauncherPreferences
import com.example.system.SystemStatusState
import com.example.ui.ambient.AmbientModeOverlay
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.DynamicClockThemeResolver
import com.example.ui.ambient.ResolvedScreensaverTheme
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.settings.ScreensaverSettingsSection
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.AutoDeckThemeEngine
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DynamicClockScreensaverTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "21:45",
        formattedDate = "Fri, 18/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    @Test
    fun themeResolver_mapsAutoFollowDarkAndBeigeModesAccurately() {
        val beigePalette = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.BEIGE)
        val darkPalette = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.ORIGINAL_PURPLE)

        assertEquals(
            ResolvedScreensaverTheme.BEIGE,
            DynamicClockThemeResolver.resolveMode(ScreensaverThemeMode.AUTO_FOLLOW, beigePalette)
        )
        assertEquals(
            ResolvedScreensaverTheme.DARK,
            DynamicClockThemeResolver.resolveMode(ScreensaverThemeMode.AUTO_FOLLOW, darkPalette)
        )
        assertEquals(
            ResolvedScreensaverTheme.DARK,
            DynamicClockThemeResolver.resolveMode(ScreensaverThemeMode.DARK, beigePalette)
        )
        assertEquals(
            ResolvedScreensaverTheme.BEIGE,
            DynamicClockThemeResolver.resolveMode(ScreensaverThemeMode.BEIGE, darkPalette)
        )
    }

    @Test
    fun ambientModeOverlay_rendersClockStylesAutoDeckBrandingAndRespectsTapToExitToggle() {
        var exitCount = 0
        var cycledToStyle: DynamicClockStyle? = null
        var toggledThemeCount = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AmbientModeOverlay(
                        systemStatus = sampleSystemStatus,
                        onBackToHome = { exitCount++ },
                        voiceCommandsEnabled = true,
                        onVoiceMicClick = {},
                        clockStyle = DynamicClockStyle.SPLIT_CABIN,
                        themeMode = ScreensaverThemeMode.BEIGE,
                        tapToExitEnabled = true,
                        showSeconds = true,
                        vehicleLabel = "2020 Hyundai Creta E",
                        onSelectClockStyle = { cycledToStyle = it },
                        onToggleThemeMode = { toggledThemeCount++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ambient_mode_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_autodeck_brand", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_clock_text", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("21:45").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_date_text", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Fri, 18/12").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_hyundai_logo", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_voice_mic_button").assertIsDisplayed()

        // Quick style & theme pills work without triggering root exit
        composeTestRule.onNodeWithTag("ambient_style_cycle_button").performClick()
        composeTestRule.onNodeWithTag("ambient_theme_toggle_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(DynamicClockStyle.HYUNDAI_HORIZON, cycledToStyle)
        assertEquals(1, toggledThemeCount)
        assertEquals(0, exitCount)

        // Tap-to-exit on root closes overlay
        composeTestRule.onNodeWithTag("ambient_mode_overlay").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, exitCount)
    }

    @Test
    fun ambientModeOverlay_tapOnRootDoesNotExitWhenTapToExitDisabled() {
        var exitCount = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AmbientModeOverlay(
                        systemStatus = sampleSystemStatus,
                        onBackToHome = { exitCount++ },
                        clockStyle = DynamicClockStyle.CHRONO_PRECISION,
                        themeMode = ScreensaverThemeMode.DARK,
                        tapToExitEnabled = false
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ambient_mode_overlay").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, exitCount)

        // Explicit top-right return button still exits cleanly
        composeTestRule.onNodeWithTag("ambient_back_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, exitCount)
    }

    @Test
    fun screensaverSettingsSection_dispatchesStyleThemeTapToExitSecondsAndPreview() {
        var selectedStyle: DynamicClockStyle? = null
        var selectedTheme: ScreensaverThemeMode? = null
        var tapExitVal: Boolean? = null
        var secondsVal: Boolean? = null
        var previewClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 640.dp, height = 640.dp)) {
                    ScreensaverSettingsSection(
                        preferences = LauncherPreferences(),
                        onSelectClockStyle = { selectedStyle = it },
                        onSelectThemeMode = { selectedTheme = it },
                        onTapToExitChange = { tapExitVal = it },
                        onShowSecondsChange = { secondsVal = it },
                        onPreviewScreensaverClick = { previewClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screensaver_style_chrono").performClick()
        composeTestRule.onNodeWithTag("settings_screensaver_theme_beige").performClick()
        composeTestRule.onNodeWithTag("settings_screensaver_tap_exit_switch").performClick()
        composeTestRule.onNodeWithTag("settings_screensaver_seconds_switch").performClick()
        composeTestRule.onNodeWithTag("settings_screensaver_preview_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(DynamicClockStyle.CHRONO_PRECISION, selectedStyle)
        assertEquals(ScreensaverThemeMode.BEIGE, selectedTheme)
        assertEquals(false, tapExitVal)
        assertEquals(false, secondsVal)
        assertEquals(1, previewClicks)
    }
}
