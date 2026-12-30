package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.system.SystemStatusState
import com.example.ui.ambient.AutoDeckClockDesign
import com.example.ui.ambient.ClockAppearanceStyle
import com.example.ui.ambient.ClockCollectionScreen
import com.example.ui.ambient.ClockTimeFormat
import com.example.ui.ambient.ClockTimeFormatter
import com.example.ui.ambient.ScreensaverAppearanceMode
import com.example.ui.ambient.ScreensaverBackgroundStyle
import com.example.ui.ambient.ScreensaverStudioCodec
import com.example.ui.ambient.ScreensaverStudioConfig
import com.example.ui.theme.AutoDeckTheme
import com.example.widgets.WidgetWeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class ClockCollectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allSixRequiredDesignsExistAndFormattersHandle12hAnd24h() {
        val names = AutoDeckClockDesign.entries.map { it.displayName }
        assertEquals(6, AutoDeckClockDesign.entries.size)
        assertTrue("Classic Analog" in names)
        assertTrue("Minimal Analog" in names)
        assertTrue("Premium Analog" in names)
        assertTrue("Digital" in names)
        assertTrue("Flip Clock" in names)
        assertTrue("Automotive Clock" in names)

        val midnight = LocalTime.of(0, 5, 9)
        assertEquals("00:05", ClockTimeFormatter.formatTime(midnight, ClockTimeFormat.FORMAT_24H))
        assertEquals("12:05", ClockTimeFormatter.formatTime(midnight, ClockTimeFormat.FORMAT_12H))
        assertEquals("AM", ClockTimeFormatter.formatAmPm(midnight, ClockTimeFormat.FORMAT_12H))
        assertEquals("09", ClockTimeFormatter.formatSecondsPart(midnight))

        val afternoon = LocalTime.of(15, 42, 30)
        assertEquals("15:42", ClockTimeFormatter.formatTime(afternoon, ClockTimeFormat.FORMAT_24H))
        assertEquals("03:42", ClockTimeFormatter.formatTime(afternoon, ClockTimeFormat.FORMAT_12H))
        assertEquals("PM", ClockTimeFormatter.formatAmPm(afternoon, ClockTimeFormat.FORMAT_12H))
    }

    @Test
    fun screensaverCodecRoundTripsClockCollectionAndSanitizesDayNightStyles() {
        val config = ScreensaverStudioConfig(
            clockCollectionEnabled = true,
            defaultClockDesign = AutoDeckClockDesign.FLIP_CLOCK,
            clockTimeFormat = ClockTimeFormat.FORMAT_12H,
            dayClockAppearance = ClockAppearanceStyle.CHAMPAGNE_SAND,
            nightClockAppearance = ClockAppearanceStyle.MIDNIGHT_AMBER,
            appearanceMode = ScreensaverAppearanceMode.NIGHT,
            backgroundStyle = ScreensaverBackgroundStyle.OBSIDIAN_VOID,
            showSeconds = false,
            showDate = true
        )

        val decoded = ScreensaverStudioCodec.decode(ScreensaverStudioCodec.encode(config))
        assertTrue(decoded.clockCollectionEnabled)
        assertEquals(AutoDeckClockDesign.FLIP_CLOCK, decoded.defaultClockDesign)
        assertEquals(ClockTimeFormat.FORMAT_12H, decoded.clockTimeFormat)
        assertEquals(ClockAppearanceStyle.CHAMPAGNE_SAND, decoded.dayClockAppearance)
        assertEquals(ClockAppearanceStyle.MIDNIGHT_AMBER, decoded.nightClockAppearance)

        // Swapped day/night values sanitize safely
        val sanitized = ScreensaverStudioConfig(
            dayClockAppearance = ClockAppearanceStyle.CARBON_STEALTH,
            nightClockAppearance = ClockAppearanceStyle.PURE_DAYLIGHT
        ).sanitized()
        assertEquals(ClockAppearanceStyle.WARM_IVORY, sanitized.dayClockAppearance)
        assertEquals(ClockAppearanceStyle.OBSIDIAN_BLUE, sanitized.nightClockAppearance)
    }

    @Test
    fun clockCollectionUiSelectsDesignsFormatDayNightAndOpensFullscreen() {
        var savedConfig by mutableStateOf(ScreensaverStudioConfig())
        var openedStudio = false

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    ClockCollectionScreen(
                        savedConfig = savedConfig,
                        systemStatus = SystemStatusState(
                            formattedTime = "18:45",
                            formattedDate = "Tue, 29 Dec 2026"
                        ),
                        vehicleLabel = "2020 Hyundai Creta E",
                        clockGalleryConfig = null,
                        weatherSnapshot = WidgetWeatherSnapshot(),
                        onSaveConfig = { savedConfig = it },
                        onImportPhoto = { _, _ -> },
                        onClearPhoto = {},
                        onOpenScreensaverStudio = { openedStudio = true },
                        onBack = {}
                    )
                }
            }
        }

        // Select Automotive Clock and mark it as default
        composeRule.onNodeWithTag("clock_set_default_automotive_clock")
            .performScrollTo()
            .performClick()
        assertTrue(savedConfig.clockCollectionEnabled)
        assertEquals(AutoDeckClockDesign.AUTOMOTIVE_CLOCK, savedConfig.defaultClockDesign)
        composeRule.onNodeWithTag("clock_collection_default_badge").assertTextContains("Automotive", substring = true)

        // Switch to 12-Hour format, pick Day & Night styles, save
        composeRule.onNodeWithTag("clock_format_12h")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("clock_day_style_pure_daylight")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("clock_night_style_midnight_amber")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("clock_collection_save_button").performClick()

        assertEquals(ClockTimeFormat.FORMAT_12H, savedConfig.clockTimeFormat)
        assertEquals(ClockAppearanceStyle.PURE_DAYLIGHT, savedConfig.dayClockAppearance)
        assertEquals(ClockAppearanceStyle.MIDNIGHT_AMBER, savedConfig.nightClockAppearance)

        // Open full-screen screensaver mode and exit
        composeRule.onNodeWithTag("clock_collection_fullscreen_button").performClick()
        composeRule.onNodeWithTag("ambient_mode_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("ambient_back_button").performClick()
        composeRule.onNodeWithTag("clock_collection_screen").assertIsDisplayed()

        // Navigate back to Screensaver Studio
        composeRule.onNodeWithTag("clock_collection_open_screensaver_studio").performClick()
        assertTrue(openedStudio)
    }
}
