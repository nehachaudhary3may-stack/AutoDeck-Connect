package com.example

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
import com.example.data.LauncherPreferences
import com.example.data.WelcomeVideoSource
import com.example.startup.StartupAnimationPlaybackMode
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupBackgroundStyle
import com.example.startup.StartupDashboardTransitionStyle
import com.example.startup.StartupExperienceCodec
import com.example.startup.StartupExperienceConfig
import com.example.startup.StartupThemeExperienceProfile
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.welcome.StartupExperienceStudioScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
class ExperienceModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codec_roundTripsDayNightPlaybackAndTransitionFields() {
        val original = StartupExperienceConfig(
            animationPlaybackMode = StartupAnimationPlaybackMode.REDUCED,
            dashboardTransitionStyle = StartupDashboardTransitionStyle.SCALE_SETTLE,
            dayNightExperienceEnabled = true,
            dayProfile = StartupThemeExperienceProfile(
                animationStyle = StartupAnimationStyle.RISE_REVEAL,
                backgroundStyle = StartupBackgroundStyle.DAYLIGHT_TITANIUM,
                welcomeMessage = "Bright Morning, {name}",
                subtitleMessage = "Day Cockpit",
                welcomeSpeechTemplate = "Good morning, {name}.",
                showVehicleHero = true,
                playWelcomeVideo = false
            ),
            nightProfile = StartupThemeExperienceProfile(
                animationStyle = StartupAnimationStyle.PULSE_GLOW,
                backgroundStyle = StartupBackgroundStyle.OCEAN_AURORA,
                welcomeMessage = "Quiet Night, {name}",
                subtitleMessage = "Night Cockpit",
                welcomeSpeechTemplate = "Good night, {name}.",
                showVehicleHero = false,
                playWelcomeVideo = true
            )
        )

        val decoded = StartupExperienceCodec.decode(StartupExperienceCodec.encode(original))
        assertEquals(StartupAnimationPlaybackMode.REDUCED, decoded.animationPlaybackMode)
        assertEquals(StartupDashboardTransitionStyle.SCALE_SETTLE, decoded.dashboardTransitionStyle)
        assertTrue(decoded.dayNightExperienceEnabled)
        assertEquals(StartupBackgroundStyle.DAYLIGHT_TITANIUM, decoded.dayProfile.backgroundStyle)
        assertEquals("Bright Morning, {name}", decoded.dayProfile.welcomeMessage)
        assertFalse(decoded.dayProfile.playWelcomeVideo)
        assertEquals(StartupAnimationStyle.PULSE_GLOW, decoded.nightProfile.animationStyle)
        assertEquals("Quiet Night, {name}", decoded.nightProfile.welcomeMessage)
        assertFalse(decoded.nightProfile.showVehicleHero)
        assertTrue(decoded.nightProfile.playWelcomeVideo)
    }

    @Test
    fun config_resolvesDayNightProfilesAndVideoEligibilityCorrectly() {
        val cfg = StartupExperienceConfig(
            dayNightExperienceEnabled = true,
            dayProfile = StartupThemeExperienceProfile.defaultDay().copy(
                playWelcomeVideo = false
            ),
            nightProfile = StartupThemeExperienceProfile.defaultNight().copy(
                playWelcomeVideo = true
            )
        )

        val dayResolved = cfg.resolvedForTheme(isDayTheme = true)
        assertEquals(StartupBackgroundStyle.DAYLIGHT_TITANIUM, dayResolved.backgroundStyle)
        assertEquals("Good Day, Arjun", dayResolved.resolvedHeadline("Arjun"))
        assertFalse(cfg.shouldPlayWelcomeVideoForTheme(isDayTheme = true, globalVideoEnabled = true))

        val nightResolved = cfg.resolvedForTheme(isDayTheme = false)
        assertEquals(StartupBackgroundStyle.CRETA_MIDNIGHT, nightResolved.backgroundStyle)
        assertEquals("Good Evening, Arjun", nightResolved.resolvedHeadline("Arjun"))
        assertTrue(cfg.shouldPlayWelcomeVideoForTheme(isDayTheme = false, globalVideoEnabled = true))

        // Disabled mode forces zero animation duration and skips video for fast startup
        val disabled = cfg.copy(animationPlaybackMode = StartupAnimationPlaybackMode.DISABLED)
        assertEquals(0, disabled.effectiveAnimationDurationMs())
        assertFalse(disabled.shouldPlayWelcomeVideoForTheme(isDayTheme = false, globalVideoEnabled = true))

        // Legacy skipStartupEnabled flag stays synced with SKIP playback mode and skips video
        val legacySkip = StartupExperienceConfig(skipStartupEnabled = true).sanitized()
        assertEquals(StartupAnimationPlaybackMode.SKIP, legacySkip.effectivePlaybackMode)
        assertFalse(legacySkip.shouldPlayWelcomeVideoForTheme(isDayTheme = false, globalVideoEnabled = true))
    }

    @Test
    fun codec_legacyJsonWithoutExperienceFieldsDecodesSafely() {
        val legacy = """
            {
              "activePresetId": "builtin_creta_classic",
              "welcomeMessage": "Hello, {name}",
              "skipStartupEnabled": true
            }
        """.trimIndent()
        val decoded = StartupExperienceCodec.decode(legacy)
        assertEquals("Hello, {name}", decoded.welcomeMessage)
        assertEquals(StartupAnimationPlaybackMode.SKIP, decoded.effectivePlaybackMode)
        assertFalse(decoded.dayNightExperienceEnabled)
        assertEquals(StartupDashboardTransitionStyle.SMOOTH_FADE, decoded.dashboardTransitionStyle)
    }

    @Test
    fun screen_configuresPlaybackTransitionDayNightPreviewAndSaves() {
        var savedConfig: StartupExperienceConfig? = null
        var previewedConfig: StartupExperienceConfig? = null

        val prefs = LauncherPreferences(
            driverName = "Arjun",
            welcomeAnnouncementEnabled = true,
            safetyReminderEnabled = true,
            safetyReminderVoiceEnabled = true,
            welcomeVideoEnabled = true,
            videoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
            startupExperienceConfig = StartupExperienceConfig()
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    StartupExperienceStudioScreen(
                        preferences = prefs,
                        onBack = {},
                        onSaveConfig = { cfg, _, _, _, _, _ -> savedConfig = cfg },
                        onPreviewFullStartup = { cfg, _, _, _, _, _ -> previewedConfig = cfg },
                        onPreviewVideoOnly = {},
                        onImportBackgroundPhoto = { _, _ -> },
                        onClearBackgroundPhoto = {},
                        currentThemeIsDay = false
                    )
                }
            }
        }

        // Switch animation mode to Disabled (fast startup) & dashboard transition to Soft Lift
        composeRule.onNodeWithTag("experience_playback_mode_disabled")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("experience_transition_slide_up")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("experience_timing_badge", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Enable Day & Night experiences and preview Day theme
        composeRule.onNodeWithTag("experience_day_night_toggle")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("experience_preview_day_button")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("startup_studio_preview_headline", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Good Day, Arjun").assertIsDisplayed()

        // Trigger full preview of Day draft
        composeRule.onNodeWithTag("startup_studio_preview_full_button")
            .performScrollTo()
            .performClick()
        assertEquals(StartupBackgroundStyle.DAYLIGHT_TITANIUM, previewedConfig?.backgroundStyle)
        assertEquals(false, previewedConfig?.dayNightExperienceEnabled)

        // Save preserves both Day/Night flag, disabled animation mode, and transition style
        composeRule.onNodeWithTag("startup_studio_save_button").performClick()
        assertEquals(StartupAnimationPlaybackMode.DISABLED, savedConfig?.animationPlaybackMode)
        assertEquals(StartupDashboardTransitionStyle.SLIDE_UP, savedConfig?.dashboardTransitionStyle)
        assertEquals(true, savedConfig?.dayNightExperienceEnabled)
    }
}
