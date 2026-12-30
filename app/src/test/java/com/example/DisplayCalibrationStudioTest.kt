package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.display.DisplayCalibrationCodec
import com.example.display.DisplayCalibrationConfig
import com.example.display.DisplayCalibrationEngine
import com.example.display.DisplayCalibrationModeBehavior
import com.example.display.DisplayCalibrationProfile
import com.example.display.DisplayDensityPreset
import com.example.display.DisplayHardwareInfo
import com.example.display.DisplayProfileSlot
import com.example.system.BrightnessUiState
import com.example.ui.display.DisplayCalibrationStudioScreenContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DisplayCalibrationStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun codecRoundTripsAndClampsOutOfRangeValues() {
        val original = DisplayCalibrationConfig(
            calibrationEnabled = true,
            modeBehavior = DisplayCalibrationModeBehavior.FOLLOW_THEME,
            dayProfile = DisplayCalibrationProfile(
                brightnessPercent = 95,
                contrastMultiplier = 1.15f,
                warmthShift = -0.25f,
                saturationMultiplier = 1.10f,
                softDimPercent = 0,
                uiScale = 1.04f,
                textScale = 1.10f,
                densityPreset = DisplayDensityPreset.SPACIOUS
            ),
            nightProfile = DisplayCalibrationProfile(
                brightnessPercent = 35,
                contrastMultiplier = 1.05f,
                warmthShift = 0.60f,
                saturationMultiplier = 0.85f,
                softDimPercent = 18,
                uiScale = 0.96f,
                textScale = 1.00f,
                densityPreset = DisplayDensityPreset.STANDARD
            )
        )
        val decoded = DisplayCalibrationCodec.decode(DisplayCalibrationCodec.encode(original))
        assertEquals(original, decoded)

        val clamped = DisplayCalibrationCodec.decode(
            """{"calibrationEnabled":true,"dayProfile":{"brightnessPercent":200,"contrastMultiplier":5.0,"softDimPercent":99,"uiScale":3.0,"textScale":4.0}}"""
        )
        assertEquals(DisplayCalibrationProfile.MAX_BRIGHTNESS_PERCENT, clamped.dayProfile.brightnessPercent)
        assertEquals(DisplayCalibrationProfile.MAX_CONTRAST, clamped.dayProfile.contrastMultiplier, 0.001f)
        assertEquals(DisplayCalibrationProfile.MAX_SOFT_DIM_PERCENT, clamped.dayProfile.softDimPercent)
        assertEquals(DisplayCalibrationProfile.MAX_UI_SCALE, clamped.dayProfile.uiScale, 0.001f)
        assertEquals(DisplayCalibrationProfile.MAX_TEXT_SCALE, clamped.dayProfile.textScale, 0.001f)

        assertEquals(DisplayCalibrationConfig.DEFAULT, DisplayCalibrationCodec.decode("{bad"))
    }

    @Test
    fun calibrationEngineGuaranteesReadabilityAndDayNightResolution() {
        val darkBase = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.ORIGINAL_PURPLE)
        val lightBase = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.BEIGE)

        val extremeProfile = DisplayCalibrationProfile(
            brightnessPercent = 10,
            contrastMultiplier = 1.35f,
            warmthShift = 1.0f,
            saturationMultiplier = 1.35f,
            softDimPercent = 35
        )
        val calibratedDark = DisplayCalibrationEngine.calibratePalette(darkBase, extremeProfile)
        val calibratedLight = DisplayCalibrationEngine.calibratePalette(lightBase, extremeProfile)

        assertTrue(
            DisplayCalibrationEngine.computeContrastRatio(
                calibratedDark.textPrimary,
                calibratedDark.panelMid
            ) >= 4.5f
        )
        assertTrue(
            DisplayCalibrationEngine.computeContrastRatio(
                calibratedLight.textPrimary,
                calibratedLight.panelMid
            ) >= 4.5f
        )
        assertTrue(
            DisplayCalibrationEngine.computeContrastRatio(
                calibratedDark.onAccent,
                calibratedDark.accent
            ) >= 4.5f
        )

        val cfg = DisplayCalibrationConfig(
            calibrationEnabled = true,
            modeBehavior = DisplayCalibrationModeBehavior.FOLLOW_THEME
        )
        assertEquals(DisplayProfileSlot.DAY, cfg.resolveActiveSlot(isLightTheme = true))
        assertEquals(DisplayProfileSlot.NIGHT, cfg.resolveActiveSlot(isLightTheme = false))
        assertEquals(
            DisplayProfileSlot.NIGHT,
            cfg.copy(modeBehavior = DisplayCalibrationModeBehavior.ALWAYS_NIGHT).resolveActiveSlot(isLightTheme = true)
        )
        assertEquals(
            DisplayProfileSlot.DAY,
            cfg.copy(modeBehavior = DisplayCalibrationModeBehavior.ALWAYS_DAY).resolveActiveSlot(isLightTheme = false)
        )
    }

    @Test
    fun studioScreenShowsLivePreviewResolutionAndAppliesDensityAndRestoreDefaults() {
        var openedSystemDisplay = false
        var openedWritePermission = false
        val hardwareInfo = DisplayHardwareInfo(widthPx = 1280, heightPx = 720, densityDpi = 160, refreshRateHz = 60f)

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                val cfgState = remember {
                    mutableStateOf(
                        DisplayCalibrationConfig(
                            calibrationEnabled = true,
                            nightProfile = DisplayCalibrationProfile.DEFAULT_NIGHT.copy(
                                brightnessPercent = 40,
                                uiScale = 1.00f
                            )
                        )
                    )
                }
                DisplayCalibrationStudioScreenContent(
                    config = cfgState.value,
                    isCurrentThemeLight = false,
                    hardwareInfo = hardwareInfo,
                    brightnessState = BrightnessUiState(percent = 40, canWriteSystemSettings = false),
                    onConfigChange = { cfgState.value = it },
                    onApplyBrightness = {},
                    onRequestWriteSettings = { openedWritePermission = true },
                    onOpenAndroidDisplaySettings = { openedSystemDisplay = true },
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("display_calibration_studio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("display_cal_live_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("display_cal_contrast_ratio_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("display_cal_resolution_info").assertIsDisplayed()
        composeTestRule.onNodeWithTag("display_cal_honesty_notice").assertIsDisplayed()

        composeTestRule.onNodeWithTag("display_cal_open_android_display_settings").performScrollTo().performClick()
        assertTrue(openedSystemDisplay)

        composeTestRule.onNodeWithTag("display_cal_grant_write_settings_button").performScrollTo().performClick()
        assertTrue(openedWritePermission)

        composeTestRule.onNodeWithTag("display_cal_density_spacious").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("display_cal_ui_scale_slider_value").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("108%").assertIsDisplayed()

        composeTestRule.onNodeWithTag("display_cal_slot_day").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Live Preview • Day").assertIsDisplayed()

        composeTestRule.onNodeWithTag("display_cal_restore_default_button").performClick()
        composeTestRule.onNodeWithTag("display_cal_brightness_slider_value").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("90%").assertIsDisplayed()
    }
}
