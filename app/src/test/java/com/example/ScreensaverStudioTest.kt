package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.ambient.AmbientModeOverlay
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverAppearanceMode
import com.example.ui.ambient.ScreensaverBackgroundStyle
import com.example.ui.ambient.ScreensaverInactivityTimeout
import com.example.ui.ambient.ScreensaverStudioCodec
import com.example.ui.ambient.ScreensaverStudioConfig
import com.example.ui.ambient.ScreensaverStudioScreen
import com.example.ui.ambient.ScreensaverVisualMode
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class ScreensaverStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStatus = SystemStatusState(
        formattedTime = "18:42",
        formattedDate = "Sat, 26/12"
    )

    @Test
    fun codecRoundTripsAndHandlesCorruptJsonAndBounds() {
        val original = ScreensaverStudioConfig(
            visualMode = ScreensaverVisualMode.ANALOG_CLOCK,
            digitalClockStyle = DynamicClockStyle.CHRONO_PRECISION,
            appearanceMode = ScreensaverAppearanceMode.DAY,
            backgroundStyle = ScreensaverBackgroundStyle.CRETA_SILHOUETTE,
            customPhotoPath = "/data/user/0/app/files/screensaver_custom_photo.jpg",
            photoDimPercent = 120,
            inactivityTimeout = ScreensaverInactivityTimeout.MIN_5,
            keepScreenAwakeInScreensaver = true,
            enableSubtleBurnInShift = false,
            showSeconds = false,
            showDate = true,
            tapToExitEnabled = false,
            analogShowNumerals = false,
            photoClockOverlay = false,
            useClockGalleryFace = false
        )

        val decoded = ScreensaverStudioCodec.decode(ScreensaverStudioCodec.encode(original))
        assertEquals(ScreensaverVisualMode.ANALOG_CLOCK, decoded.visualMode)
        assertEquals(DynamicClockStyle.CHRONO_PRECISION, decoded.digitalClockStyle)
        assertEquals(ScreensaverAppearanceMode.DAY, decoded.appearanceMode)
        assertEquals(ScreensaverBackgroundStyle.CRETA_SILHOUETTE, decoded.backgroundStyle)
        assertEquals(80, decoded.photoDimPercent)
        assertEquals(ScreensaverInactivityTimeout.MIN_5, decoded.inactivityTimeout)
        assertTrue(decoded.keepScreenAwakeInScreensaver)
        assertFalse(decoded.enableSubtleBurnInShift)
        assertFalse(decoded.showSeconds)
        assertFalse(decoded.tapToExitEnabled)
        assertFalse(decoded.analogShowNumerals)

        val fallback = ScreensaverStudioCodec.decode("{corrupt_json")
        assertEquals(ScreensaverStudioConfig(), fallback)
    }

    @Test
    fun studioScreenUpdatesDraftPreviewsFullscreenAndSaves() {
        var savedConfig by mutableStateOf(ScreensaverStudioConfig())
        var displaySettingsOpened = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                ScreensaverStudioScreen(
                    savedConfig = savedConfig,
                    systemStatus = sampleStatus,
                    vehicleLabel = "2020 Hyundai Creta E",
                    clockGalleryConfig = null,
                    weatherSnapshot = com.example.widgets.WidgetWeatherSnapshot(),
                    onSaveConfig = { savedConfig = it },
                    onImportPhoto = { _, _ -> },
                    onClearPhoto = {},
                    onOpenAndroidDisplaySettings = { displaySettingsOpened = true },
                    onBack = {}
                )
            }
        }

        // Switch to Analog Clock, Day appearance, Earth Horizon backdrop, and 2-min timeout
        composeTestRule.onNodeWithTag("studio_mode_${ScreensaverVisualMode.ANALOG_CLOCK.key}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("studio_appearance_${ScreensaverAppearanceMode.DAY.key}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("studio_bg_${ScreensaverBackgroundStyle.EARTH_HORIZON.key}")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("studio_timeout_${ScreensaverInactivityTimeout.MIN_2.key}")
            .performScrollTo()
            .performClick()

        // Unsaved badge visible before save
        composeTestRule.onNodeWithTag("screensaver_studio_unsaved_badge", useUnmergedTree = true)
            .assertIsDisplayed()

        // Preview fullscreen renders analog dial & quick exit returns cleanly
        composeTestRule.onNodeWithTag("screensaver_studio_preview_button").performClick()
        composeTestRule.onNodeWithTag("ambient_mode_overlay").assertIsDisplayed()
        composeTestRule.onNode(
            hasTestTag("screensaver_analog_dial") and hasAnyAncestor(hasTestTag("ambient_mode_overlay")),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_back_button").performClick()
        composeTestRule.onNodeWithTag("screensaver_studio_screen").assertIsDisplayed()

        // Save persists draft
        composeTestRule.onNodeWithTag("screensaver_studio_save_button").performClick()
        assertEquals(ScreensaverVisualMode.ANALOG_CLOCK, savedConfig.visualMode)
        assertEquals(ScreensaverAppearanceMode.DAY, savedConfig.appearanceMode)
        assertEquals(ScreensaverBackgroundStyle.EARTH_HORIZON, savedConfig.backgroundStyle)
        assertEquals(ScreensaverInactivityTimeout.MIN_2, savedConfig.inactivityTimeout)

        // Android Display Settings link works
        composeTestRule.onNodeWithTag("studio_display_settings_button").performClick()
        assertTrue(displaySettingsOpened)
    }

    @Test
    fun overlayRendersMinimalistAndPhotoModesWithStudioQuickButtonAndQuickExit() {
        var exitCount = 0
        var studioOpened = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AmbientModeOverlay(
                        systemStatus = sampleStatus,
                        onBackToHome = { exitCount++ },
                        vehicleLabel = "2020 Hyundai Creta E",
                        studioConfig = ScreensaverStudioConfig(
                            visualMode = ScreensaverVisualMode.PHOTO_SHOWCASE,
                            appearanceMode = ScreensaverAppearanceMode.NIGHT,
                            backgroundStyle = ScreensaverBackgroundStyle.CRETA_SILHOUETTE,
                            photoClockOverlay = true
                        ),
                        onOpenScreensaverStudio = { studioOpened = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("screensaver_photo_layout", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_open_studio_button").performClick()
        assertTrue(studioOpened)
        composeTestRule.onNodeWithTag("ambient_back_button").performClick()
        assertEquals(1, exitCount)
    }

    @Test
    fun controlCentreExposesScreensaverStudioEntryPoint() {
        var openedStudio = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = sampleStatus,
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
                    onOpenShortcutManager = {},
                    onOpenScreensaverStudio = { openedStudio = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_screensaver_studio_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedStudio)
    }
}
