package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.startup.StartupAnimationSpeed
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupDriverProfile
import com.example.startup.StartupDriverProfileOps
import com.example.startup.StartupExperienceCodec
import com.example.startup.StartupExperienceConfig
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.welcome.HyundaiWelcomeOverlay
import com.example.ui.welcome.StartupDriverProfilesCard
import com.example.ui.welcome.StartupSpeedAndSkipCard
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
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class SmartWelcomePersonalizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun driverProfileOps_upsertSelectDelete_andResolution() {
        val owner = StartupDriverProfile(
            id = "p_owner",
            displayName = "Rajesh Kumar",
            roleLabel = "Owner",
            welcomeMessage = "Good morning, {name}",
            subtitleMessage = "Creta Ready for Drive",
            welcomeSpeechTemplate = "Welcome back, {name}.",
            createdAtEpochMs = 100L
        )
        val guest = StartupDriverProfile(
            id = "p_guest",
            displayName = "Ananya",
            roleLabel = "Family",
            welcomeMessage = "Hi {name}!",
            subtitleMessage = "Enjoy your trip",
            welcomeSpeechTemplate = "Hello {name}, drive safely.",
            createdAtEpochMs = 200L
        )

        assertEquals("RK", owner.initials)
        assertEquals("AN", guest.initials)

        var cfg = StartupExperienceConfig()
        cfg = StartupDriverProfileOps.upsertProfile(cfg, owner)
        assertEquals("p_owner", cfg.activeDriverProfileId)
        assertEquals("Good morning, Rajesh Kumar", cfg.resolvedHeadline("Fallback"))
        assertEquals("Creta Ready for Drive", cfg.resolvedSubtitle())
        assertEquals("Welcome back, Rajesh Kumar.", cfg.resolvedSpeech("Fallback"))

        cfg = StartupDriverProfileOps.upsertProfile(cfg, guest)
        // Active stays owner because owner was already active
        assertEquals("p_owner", cfg.activeDriverProfileId)

        cfg = StartupDriverProfileOps.selectProfile(cfg, "p_guest")
        assertEquals("p_guest", cfg.activeDriverProfileId)
        assertEquals("Hi Ananya!", cfg.resolvedHeadline("Fallback"))
        assertEquals("Enjoy your trip", cfg.resolvedSubtitle())
        assertEquals("Hello Ananya, drive safely.", cfg.resolvedSpeech("Fallback"))

        // Switching to default clears active profile and falls back cleanly
        val defaultCfg = StartupDriverProfileOps.selectProfile(cfg, "")
        assertNull(defaultCfg.activeProfile())
        assertEquals("Welcome, Fallback", defaultCfg.resolvedHeadline("Fallback"))

        // Deleting active selects remaining profile
        val deletedGuest = StartupDriverProfileOps.deleteProfile(cfg, "p_guest")
        assertEquals(1, deletedGuest.driverProfiles.size)
        assertEquals("p_owner", deletedGuest.activeDriverProfileId)
    }

    @Test
    fun codec_roundTripsNewFields_andDecodesLegacyJson() {
        val original = StartupExperienceConfig(
            animationStyle = StartupAnimationStyle.RISE_REVEAL,
            driverProfiles = listOf(
                StartupDriverProfile(
                    id = "drv_1",
                    displayName = "Vikram",
                    roleLabel = "Owner",
                    welcomeMessage = "Drive well, {name}",
                    subtitleMessage = "Ready",
                    welcomeSpeechTemplate = "Welcome, {name}.",
                    createdAtEpochMs = 12345L
                )
            ),
            activeDriverProfileId = "drv_1",
            skipStartupEnabled = true,
            animationSpeed = StartupAnimationSpeed.QUICK
        )

        val encoded = StartupExperienceCodec.encode(original)
        val decoded = StartupExperienceCodec.decode(encoded)

        assertTrue(decoded.skipStartupEnabled)
        assertEquals(StartupAnimationSpeed.QUICK, decoded.animationSpeed)
        assertEquals("drv_1", decoded.activeDriverProfileId)
        assertEquals(1, decoded.driverProfiles.size)
        assertEquals("Vikram", decoded.driverProfiles.first().displayName)
        assertEquals("Owner", decoded.driverProfiles.first().roleLabel)
        assertEquals("Drive well, {name}", decoded.driverProfiles.first().welcomeMessage)
        assertEquals(720, decoded.effectiveAnimationDurationMs())

        // Legacy JSON missing new fields should decode safely with defaults
        val legacyJson = """{"activePresetId":"builtin_creta_classic","animationStyle":"cinematic_fade","showVehicleHero":true}"""
        val legacyDecoded = StartupExperienceCodec.decode(legacyJson)
        assertFalse(legacyDecoded.skipStartupEnabled)
        assertEquals(StartupAnimationSpeed.NORMAL, legacyDecoded.animationSpeed)
        assertTrue(legacyDecoded.driverProfiles.isEmpty())
        assertEquals("", legacyDecoded.activeDriverProfileId)
        assertEquals(StartupAnimationStyle.CINEMATIC_FADE.durationMs, legacyDecoded.effectiveAnimationDurationMs())
    }

    @Test
    fun hyundaiWelcomeOverlay_displaysProfileBadge_andSkipButtonInvokesCallback() {
        var skipped = false
        val profile = StartupDriverProfile(
            id = "drv_a",
            displayName = "Meera Nair",
            roleLabel = "Owner",
            welcomeMessage = "Welcome aboard, {name}",
            subtitleMessage = "Cabin ready"
        )
        val cfg = StartupExperienceConfig(
            driverProfiles = listOf(profile),
            activeDriverProfileId = profile.id,
            animationSpeed = StartupAnimationSpeed.QUICK
        )

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    HyundaiWelcomeOverlay(
                        driverName = "Fallback",
                        sequenceId = 7L,
                        onContinueEarly = {},
                        onSkipStartup = { skipped = true },
                        config = cfg
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(1200L)
        composeRule.onNodeWithTag("stage1_driver_profile_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_welcome_title", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Welcome aboard, Meera Nair")
        composeRule.onNodeWithTag("stage1_welcome_subtitle", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Cabin ready")

        composeRule.onNodeWithTag("stage1_skip_startup_button", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()

        assertTrue(skipped)
    }

    @Test
    fun profilesAndSpeedCards_addProfile_toggleSkip_andSelectQuickSpeed() {
        var savedProfile: StartupDriverProfile? = null
        val configState = androidx.compose.runtime.mutableStateOf(StartupExperienceConfig())

        composeRule.setContent {
            AutoDeckTheme {
                androidx.compose.foundation.layout.Column {
                    StartupDriverProfilesCard(
                        config = configState.value,
                        onSelectProfile = {},
                        onUpsertProfile = { savedProfile = it },
                        onDeleteProfile = {}
                    )
                    StartupSpeedAndSkipCard(
                        config = configState.value,
                        onConfigChange = { configState.value = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("startup_profiles_empty_text").assertIsDisplayed()
        composeRule.onNodeWithTag("startup_add_profile_button").performClick()
        composeRule.onNodeWithTag("startup_profile_name_input").performTextInput("Arjun")
        composeRule.onNodeWithTag("startup_profile_welcome_input").performTextInput("Hey {name}")
        composeRule.onNodeWithTag("startup_profile_save_button").performClick()

        assertNotNull(savedProfile)
        assertEquals("Arjun", savedProfile?.displayName)
        assertEquals("Hey {name}", savedProfile?.welcomeMessage)

        composeRule.onNodeWithTag("startup_skip_enabled_switch").performClick()
        assertTrue(configState.value.skipStartupEnabled)

        composeRule.onNodeWithTag("startup_speed_quick").performClick()
        assertEquals(StartupAnimationSpeed.QUICK, configState.value.animationSpeed)
        assertTrue(configState.value.skipStartupEnabled)
        composeRule.onNodeWithText("No background music plays during startup", substring = true)
            .assertIsDisplayed()
    }
}
