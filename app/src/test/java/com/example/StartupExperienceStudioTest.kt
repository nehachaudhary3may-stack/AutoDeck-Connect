package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.LauncherPreferences
import com.example.data.WelcomeVideoSource
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupBackgroundStyle
import com.example.startup.StartupExperienceCodec
import com.example.startup.StartupExperienceConfig
import com.example.startup.StartupExperiencePresetOps
import com.example.startup.StartupVoiceAnnouncer
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.welcome.HyundaiWelcomeOverlay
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
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class StartupExperienceStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codecRoundTripAndCorruptJsonFallback() {
        val base = StartupExperienceConfig(
            welcomeMessage = "Hello, {name}",
            subtitleMessage = "Ready for a smooth drive",
            welcomeSpeechTemplate = "Hello, {name}, enjoy your drive.",
            animationStyle = StartupAnimationStyle.ZOOM_HORIZON,
            backgroundStyle = StartupBackgroundStyle.OCEAN_AURORA,
            showVehicleHero = false,
            safetyReminderCustomNote = "Buckle rear seatbelts"
        )
        val withPreset = StartupExperiencePresetOps.saveAsCustomPreset(
            current = base,
            name = "Morning Commute",
            videoSource = WelcomeVideoSource.NONE,
            welcomeVoiceEnabled = false,
            safetyReminderEnabled = true,
            safetyReminderVoiceEnabled = false,
            nowMs = 12345L
        )
        val decoded = StartupExperienceCodec.decode(StartupExperienceCodec.encode(withPreset))
        assertEquals(withPreset.welcomeMessage, decoded.welcomeMessage)
        assertEquals(withPreset.subtitleMessage, decoded.subtitleMessage)
        assertEquals(withPreset.welcomeSpeechTemplate, decoded.welcomeSpeechTemplate)
        assertEquals(StartupAnimationStyle.ZOOM_HORIZON, decoded.animationStyle)
        assertEquals(StartupBackgroundStyle.OCEAN_AURORA, decoded.backgroundStyle)
        assertFalse(decoded.showVehicleHero)
        assertEquals("Buckle rear seatbelts", decoded.safetyReminderCustomNote)
        assertEquals(1, decoded.customPresets.size)
        assertEquals("Morning Commute", decoded.customPresets.first().name)
        assertEquals(WelcomeVideoSource.NONE, decoded.customPresets.first().videoSource)

        // Corrupt JSON gracefully returns default config
        val fallback = StartupExperienceCodec.decode("{invalid-json")
        assertEquals(StartupExperienceConfig(), fallback)
    }

    @Test
    fun presetOperationsApplySaveDeleteAndProtectBuiltIns() {
        val start = StartupExperienceConfig()
        val quickSilent = StartupExperienceConfig.builtInPresets
            .first { it.id == StartupExperienceConfig.BUILTIN_QUICK_SILENT_ID }
        val applied = StartupExperiencePresetOps.applyPreset(start, quickSilent)
        assertEquals(StartupExperienceConfig.BUILTIN_QUICK_SILENT_ID, applied.config.activePresetId)
        assertFalse(applied.welcomeVoiceEnabled)
        assertFalse(applied.safetyReminderEnabled)
        assertEquals(WelcomeVideoSource.NONE, applied.videoSource)
        assertFalse(applied.welcomeVideoEnabled)

        // Attempt deleting built-in preset should be a no-op
        val protected = StartupExperiencePresetOps.deleteCustomPreset(
            applied.config,
            StartupExperienceConfig.BUILTIN_CLASSIC_ID
        )
        assertEquals(applied.config, protected)

        // Save custom preset, then reset defaults while keeping custom presets
        val withCustom = StartupExperiencePresetOps.saveAsCustomPreset(
            current = applied.config,
            name = "Night Quiet",
            videoSource = WelcomeVideoSource.NONE,
            welcomeVoiceEnabled = false,
            safetyReminderEnabled = false,
            safetyReminderVoiceEnabled = false,
            nowMs = 999L
        )
        assertEquals(1, withCustom.customPresets.size)

        val reset = StartupExperiencePresetOps.resetToDefault(withCustom.customPresets)
        assertEquals(StartupAnimationStyle.CINEMATIC_FADE, reset.animationStyle)
        assertEquals(StartupBackgroundStyle.CRETA_MIDNIGHT, reset.backgroundStyle)
        assertEquals(1, reset.customPresets.size)

        val afterDelete = StartupExperiencePresetOps.deleteCustomPreset(reset, "custom_999")
        assertTrue(afterDelete.customPresets.isEmpty())
    }

    @Test
    fun welcomeHeadlineAndSpeechTemplateResolution() {
        val defaultCfg = StartupExperienceConfig()
        assertEquals("Welcome, Kapil Deol", defaultCfg.resolvedHeadline("Kapil Deol"))
        assertEquals("Welcome", defaultCfg.resolvedHeadline("   "))
        assertEquals("To The Hyundai Creta", defaultCfg.resolvedSubtitle())
        assertEquals(
            "Welcome, Kapil Deol, to the Hyundai Creta. Have a nice drive.",
            defaultCfg.resolvedSpeech("Kapil Deol")
        )

        val customCfg = StartupExperienceConfig(
            welcomeMessage = "Good evening, {name}",
            subtitleMessage = "Creta Cockpit Online",
            welcomeSpeechTemplate = "Good evening, {name}. Safe journey."
        )
        assertEquals("Good evening, Ananya", customCfg.resolvedHeadline("Ananya"))
        assertEquals("Good evening", customCfg.resolvedHeadline(""))
        assertEquals("Creta Cockpit Online", customCfg.resolvedSubtitle())
        assertEquals(
            "Good evening, Ananya. Safe journey.",
            StartupVoiceAnnouncer.buildDriverWelcomeSpeech("Ananya", customCfg.welcomeSpeechTemplate)
        )
        assertEquals(
            "Good evening. Safe journey.",
            StartupVoiceAnnouncer.buildDriverWelcomeSpeech("", customCfg.welcomeSpeechTemplate)
        )
    }

    @Test
    fun studioUiEditsPreviewsAndSavesConfiguration() {
        var savedConfig: StartupExperienceConfig? = null
        var savedDriverName: String? = null
        var savedWelcomeVoice: Boolean? = null
        var savedSafetyEnabled: Boolean? = null
        var savedSafetyVoice: Boolean? = null
        var savedVideoSource: WelcomeVideoSource? = null
        var previewTriggered = false

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    StartupExperienceStudioScreen(
                        preferences = LauncherPreferences(driverName = "Kapil Deol"),
                        onBack = {},
                        onSaveConfig = { cfg, name, wVoice, sEnabled, sVoice, video ->
                            savedConfig = cfg
                            savedDriverName = name
                            savedWelcomeVoice = wVoice
                            savedSafetyEnabled = sEnabled
                            savedSafetyVoice = sVoice
                            savedVideoSource = video
                        },
                        onPreviewFullStartup = { _, _, _, _, _, _ -> previewTriggered = true },
                        onPreviewVideoOnly = {},
                        onImportBackgroundPhoto = { _, _ -> },
                        onClearBackgroundPhoto = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("startup_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("startup_studio_preview_headline", useUnmergedTree = true)
            .assertTextContains("Welcome, Kapil Deol")

        composeRule.onNodeWithTag("startup_studio_driver_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("startup_studio_driver_name_input").performTextInput("Rohan")

        composeRule.onNodeWithTag("startup_studio_welcome_msg_input").performScrollTo().performTextInput("Hi, {name}")
        composeRule.onNodeWithTag("startup_anim_rise_reveal").performScrollTo().performClick()
        composeRule.onNodeWithTag("startup_bg_ocean_aurora").performScrollTo().performClick()
        composeRule.onNodeWithTag("startup_video_none").performScrollTo().performClick()
        composeRule.onNodeWithTag("startup_studio_welcome_voice_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("startup_studio_safety_toggle").performScrollTo().performClick()

        composeRule.onNodeWithTag("startup_studio_unsaved_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("startup_studio_preview_full_button").performScrollTo().performClick()
        assertTrue(previewTriggered)

        composeRule.onNodeWithTag("startup_studio_save_button").performClick()
        assertEquals("Rohan", savedDriverName)
        assertEquals("Hi, {name}", savedConfig?.welcomeMessage)
        assertEquals(StartupAnimationStyle.RISE_REVEAL, savedConfig?.animationStyle)
        assertEquals(StartupBackgroundStyle.OCEAN_AURORA, savedConfig?.backgroundStyle)
        assertEquals(WelcomeVideoSource.NONE, savedVideoSource)
        assertEquals(false, savedWelcomeVoice)
        assertEquals(false, savedSafetyEnabled)
        assertEquals(true, savedSafetyVoice)
    }

    @Test
    fun studioUiCreatesCustomPreset() {
        var savedConfig: StartupExperienceConfig? = null

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    StartupExperienceStudioScreen(
                        preferences = LauncherPreferences(driverName = "Kapil Deol"),
                        onBack = {},
                        onSaveConfig = { cfg, _, _, _, _, _ -> savedConfig = cfg },
                        onPreviewFullStartup = { _, _, _, _, _, _ -> },
                        onPreviewVideoOnly = {},
                        onImportBackgroundPhoto = { _, _ -> },
                        onClearBackgroundPhoto = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("startup_studio_new_preset_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("startup_studio_preset_name_input").performTextInput("Weekend Drive")
        composeRule.onNodeWithTag("startup_studio_preset_confirm_save").performClick()

        assertEquals(1, savedConfig?.customPresets?.size)
        assertEquals("Weekend Drive", savedConfig?.customPresets?.first()?.name)
    }

    @Test
    fun hyundaiWelcomeOverlayPreservesClassicDefaultRendering() {
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    HyundaiWelcomeOverlay(
                        driverName = "Kapil Deol",
                        sequenceId = 1L,
                        onContinueEarly = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1700L)
        composeRule.onNodeWithTag("stage1_hyundai_logo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_creta_image", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_welcome_title", useUnmergedTree = true)
            .assertTextContains("Welcome, Kapil Deol")
        composeRule.onNodeWithTag("stage1_welcome_subtitle", useUnmergedTree = true).assertIsDisplayed()
    }
}
