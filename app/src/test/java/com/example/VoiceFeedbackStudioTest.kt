package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.startup.TtsVoiceDescriptor
import com.example.startup.VoiceGenderHint
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.voice.VoiceFeedbackStudioScreenContent
import com.example.voice.TtsAvailabilityStatus
import com.example.voice.TtsEngineSnapshot
import com.example.voice.VoiceFeedbackCodec
import com.example.voice.VoiceFeedbackStudioConfig
import com.example.voice.VoiceFeedbackTemplates
import com.example.voice.VoiceGenderFilter
import org.junit.Assert.assertEquals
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
class VoiceFeedbackStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleVoices = listOf(
        TtsVoiceDescriptor("en-in-x-end-local", "en", "IN", 400, isNetworkRequired = false),
        TtsVoiceDescriptor("en-in-x-ena-local", "en", "IN", 400, isNetworkRequired = false),
        TtsVoiceDescriptor("en-us-x-sfg-network", "en", "US", 500, isNetworkRequired = true),
        TtsVoiceDescriptor("en-gb-x-gbb-local", "en", "GB", 300, isNetworkRequired = false, features = setOf("notInstalled"))
    )

    @Test
    fun codecRoundTripsAndClampsSpeechRate() {
        val original = VoiceFeedbackStudioConfig(
            preferredVoiceName = "en-in-x-ena-local",
            genderFilter = VoiceGenderFilter.FEMALE,
            speechRate = 1.25f,
            offlineOnly = true,
            commandConfirmationsEnabled = false,
            notificationAnnouncementsEnabled = true,
            greetingTemplate = "Hello {name}, Creta is ready.",
            confirmationTemplate = "Done. {action}.",
            notificationTemplate = "Alert from {app}: {title}."
        )
        val decoded = VoiceFeedbackCodec.decode(VoiceFeedbackCodec.encode(original))
        assertEquals(original, decoded)

        val outOfRange = VoiceFeedbackCodec.decode("""{"speechRate": 9.0, "genderFilter": "unknown"}""")
        assertEquals(VoiceFeedbackStudioConfig.MAX_SPEECH_RATE, outOfRange.speechRate, 0.001f)
        assertEquals(VoiceGenderFilter.MALE, outOfRange.genderFilter)

        val corrupt = VoiceFeedbackCodec.decode("{invalid-json")
        assertEquals(VoiceFeedbackStudioConfig.DEFAULT, corrupt)
    }

    @Test
    fun templatesResolveGreetingConfirmationAndPrivacySafeNotification() {
        assertEquals(
            "Hello Kapil, Creta is ready.",
            VoiceFeedbackTemplates.resolveGreeting("Hello {name}, Creta is ready.", "Kapil")
        )
        assertEquals(
            "Hello Creta is ready.",
            VoiceFeedbackTemplates.resolveGreeting("Hello, {name} Creta is ready.", "")
        )
        assertEquals(
            "Done. Opening Maps.",
            VoiceFeedbackTemplates.resolveConfirmation("Done. {action}.", "Opening Maps")
        )
        assertEquals(
            "New notification from Messages: On my way.",
            VoiceFeedbackTemplates.resolveNotification(
                "New notification from {app}: {title}.",
                "Messages",
                "On my way",
                hideSensitive = false
            )
        )
        assertEquals(
            "New notification from Messages.",
            VoiceFeedbackTemplates.resolveNotification(
                "New notification from {app}: {title}.",
                "Messages",
                "Secret OTP 1234",
                hideSensitive = true
            )
        )
    }

    @Test
    fun voiceSelectionExcludesNotInstalledAndRespectsOfflineOnlyAndGender() {
        val installed = VoiceFeedbackTemplates.classifyInstalledVoices(sampleVoices)
        assertEquals(3, installed.size)
        assertTrue(installed.none { it.name == "en-gb-x-gbb-local" })

        val pickedMale = VoiceFeedbackTemplates.selectBestVoice(
            sampleVoices,
            VoiceFeedbackStudioConfig(genderFilter = VoiceGenderFilter.MALE, offlineOnly = true)
        )
        assertNotNull(pickedMale)
        assertEquals("en-in-x-end-local", pickedMale?.name)

        val pickedFemale = VoiceFeedbackTemplates.selectBestVoice(
            sampleVoices,
            VoiceFeedbackStudioConfig(genderFilter = VoiceGenderFilter.FEMALE, offlineOnly = true)
        )
        assertEquals("en-in-x-ena-local", pickedFemale?.name)

        val onlyNetwork = listOf(
            TtsVoiceDescriptor("en-us-x-sfg-network", "en", "US", 500, isNetworkRequired = true)
        )
        assertNull(
            VoiceFeedbackTemplates.selectBestVoice(onlyNetwork, VoiceFeedbackStudioConfig(offlineOnly = true))
        )
        assertEquals(
            "en-us-x-sfg-network",
            VoiceFeedbackTemplates.selectBestVoice(onlyNetwork, VoiceFeedbackStudioConfig(offlineOnly = false))?.name
        )
    }

    @Test
    fun studioScreenDisplaysRealVoiceCountsFallbackNoticeAndPreviewsCustomMessages() {
        val maleOnlyVoices = VoiceFeedbackTemplates.classifyInstalledVoices(
            listOf(TtsVoiceDescriptor("en-in-x-end-local", "en", "IN", 400, isNetworkRequired = false))
        )
        val snapshot = TtsEngineSnapshot(
            status = TtsAvailabilityStatus.READY,
            engineLabel = "Google Speech Services",
            statusDetail = "1 offline voice ready (1 installed)",
            availableVoices = maleOnlyVoices,
            activeVoiceName = "en-in-x-end-local",
            activeVoiceLabel = "India Male (END)",
            activeVoiceIsOffline = true,
            activeVoiceGender = VoiceGenderHint.MALE,
            mediaStreamVolume = 9,
            mediaStreamMaxVolume = 15,
            lastFallbackMessage = "No installed female voice found."
        )
        var lastPreviewed = ""

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                val configState = remember {
                    mutableStateOf(
                        VoiceFeedbackStudioConfig(
                            greetingTemplate = "Welcome {name}, ready to roll.",
                            confirmationTemplate = "Confirmed: {action}"
                        )
                    )
                }
                VoiceFeedbackStudioScreenContent(
                    config = configState.value,
                    ttsSnapshot = snapshot,
                    speechEnabled = true,
                    welcomeAnnouncementEnabled = true,
                    volumePercent = 80,
                    driverName = "Kapil",
                    hideSensitiveNotifications = false,
                    onConfigChange = { configState.value = it },
                    onSpeechEnabledChange = {},
                    onWelcomeEnabledChange = {},
                    onVolumePercentChange = {},
                    onPreviewText = { lastPreviewed = it },
                    onStopPreview = {},
                    onRefreshVoices = {},
                    onOpenSystemTtsSettings = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("voice_feedback_studio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_studio_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_studio_fallback_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Male (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Female (0)").assertIsDisplayed()

        // Selecting Female (0) shows honest notice that no female voice is installed
        composeTestRule.onNodeWithTag("voice_studio_gender_female").performClick()
        composeTestRule.onNodeWithTag("voice_studio_no_voices_notice").assertIsDisplayed()

        // Preview custom greeting resolves {name}
        composeTestRule.onNodeWithTag("voice_studio_preview_greeting_button").performScrollTo().performClick()
        assertEquals("Welcome Kapil, ready to roll.", lastPreviewed)

        // Speed preset updates readout
        composeTestRule.onNodeWithTag("voice_studio_speed_preset_fast").performScrollTo().performClick()
        composeTestRule.onNodeWithText("1.28x").assertIsDisplayed()
    }
}
