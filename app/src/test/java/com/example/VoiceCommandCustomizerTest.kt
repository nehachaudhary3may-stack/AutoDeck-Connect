package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.voice.VoiceCommandCustomizerScreen
import com.example.voice.CretaWakeWordMatcher
import com.example.voice.OfflineRecognitionStatus
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.PhraseValidationResult
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandCatalog
import com.example.voice.VoiceCommandCustomizerCodec
import com.example.voice.VoiceCommandCustomizerConfig
import com.example.voice.VoiceCommandCustomizerValidator
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceCommandTestEvaluator
import com.example.voice.VoiceCommandTestResult
import com.example.voice.VoiceParseResult
import com.example.voice.VoskModelInfo
import com.example.voice.WakeWordUiState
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
class VoiceCommandCustomizerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogCoversEveryDefaultGrammarPhraseAccurately() {
        assertEquals(31, VoiceCommandCatalog.allDefinitions.size)
        val defaultPhrasesFromParser = VoiceCommandParser.allGrammarPhrases()
        val defaultPhrasesFromCatalog = VoiceCommandCatalog.allDefinitions
            .flatMap { it.defaultPhrases }
            .toSet()

        assertEquals(defaultPhrasesFromParser, defaultPhrasesFromCatalog)

        for (def in VoiceCommandCatalog.allDefinitions) {
            assertEquals(def.id, VoiceCommandCatalog.idFor(def.command))
            for (phrase in def.defaultPhrases) {
                val parsed = VoiceCommandParser.parse(listOf(phrase))
                assertTrue("Expected $phrase to match ${def.title}, got $parsed", parsed is VoiceParseResult.Matched)
                assertEquals(def.command, (parsed as VoiceParseResult.Matched).command)
            }
        }
    }

    @Test
    fun validatorAcceptsCleanPhrasesAndBlocksWakeWordsConflictsAndLimits() {
        val base = VoiceCommandCustomizerConfig()

        val valid = VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "  Show Route! ", base)
        assertEquals(PhraseValidationResult.Valid("show route"), valid)

        assertTrue(VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", " ", base) is PhraseValidationResult.Invalid)
        assertTrue(VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "a", base) is PhraseValidationResult.Invalid)
        assertTrue(
            VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "one two three four five six seven", base)
                is PhraseValidationResult.Invalid
        )
        assertTrue(VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "creta", base) is PhraseValidationResult.Invalid)
        assertTrue(VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "hey creta", base) is PhraseValidationResult.Invalid)
        assertTrue(VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "open maps", base) is PhraseValidationResult.Invalid)

        val conflictDefault = VoiceCommandCustomizerValidator.validateNewPhrase("open_maps", "pause music", base)
        assertTrue(conflictDefault is PhraseValidationResult.Invalid)
        assertTrue((conflictDefault as PhraseValidationResult.Invalid).reason.contains("Pause Music"))

        val withCustom = base.withAddedCustomPhrase("mute", "cabin quiet")
        val conflictCustom = VoiceCommandCustomizerValidator.validateNewPhrase("volume_down", "cabin quiet", withCustom)
        assertTrue(conflictCustom is PhraseValidationResult.Invalid)
        assertTrue((conflictCustom as PhraseValidationResult.Invalid).reason.contains("Mute"))
    }

    @Test
    fun parserHonorsCustomPhrasesDisabledCommandsAndSafetyConfirmation() {
        val config = VoiceCommandCustomizerConfig()
            .withAddedCustomPhrase("open_maps", "start road map")
            .withAddedCustomPhrase("open_youtube", "watch video app")
            .withCommandEnabled("open_radio", false)

        val customMaps = VoiceCommandParser.parse(listOf("start road map"), customizerConfig = config)
        assertTrue(customMaps is VoiceParseResult.Matched)
        assertEquals(VoiceCommand.OpenMaps, (customMaps as VoiceParseResult.Matched).command)

        // YouTube must remain safety-gated even when invoked via a custom phrase
        val customYoutube = VoiceCommandParser.parse(listOf("watch video app"), customizerConfig = config)
        assertTrue(customYoutube is VoiceParseResult.Matched)
        assertTrue((customYoutube as VoiceParseResult.Matched).isSafetyConfirmation)
        assertTrue(customYoutube.requiresConfirmation)

        // Disabled command must NOT execute — reports Disabled clearly
        val disabledRadio = VoiceCommandParser.parse(listOf("open radio"), customizerConfig = config)
        assertTrue(disabledRadio is VoiceParseResult.Disabled)
        assertEquals(VoiceCommand.OpenRadio, (disabledRadio as VoiceParseResult.Disabled).command)

        // Grammar JSON includes custom phrase and omits disabled command defaults
        val activePhrases = VoiceCommandParser.allGrammarPhrases(customizerConfig = config)
        assertTrue("start road map" in activePhrases)
        assertFalse("open radio" in activePhrases)

        // Unsupported command stays unrecognized
        val unsupported = VoiceCommandTestEvaluator.evaluateDryRun("turn on ac", config)
        assertTrue(unsupported is VoiceCommandTestResult.Unrecognized)
    }

    @Test
    fun codecRoundTripsAndSanitizesCorruptJson() {
        val original = VoiceCommandCustomizerConfig()
            .withAddedCustomPhrase("open_maps", "nav mode")
            .withAddedCustomPhrase("mute", "quiet cabin")
            .withCommandEnabled("open_youtube", false)

        val encoded = VoiceCommandCustomizerCodec.encode(original)
        val decoded = VoiceCommandCustomizerCodec.decode(encoded)
        assertEquals(original, decoded)

        assertEquals(VoiceCommandCustomizerConfig(), VoiceCommandCustomizerCodec.decode("{invalid json"))
        assertEquals(VoiceCommandCustomizerConfig(), VoiceCommandCustomizerCodec.decode(null))
    }

    @Test
    fun voskCommandGrammarIncludesCustomPhrasesAndPreservesWakeWord() {
        val config = VoiceCommandCustomizerConfig()
            .withAddedCustomPhrase("play_music", "drop the beat")
            .withCommandEnabled("open_radio", false)

        val grammarJson = CretaWakeWordMatcher.buildCommandGrammarJson(
            extraCommandPhrases = listOf("open spotify"),
            customizerConfig = config
        )
        assertTrue(grammarJson.contains("\"drop the beat\""))
        assertTrue(grammarJson.contains("\"open spotify\""))
        assertTrue(grammarJson.contains("\"[unk]\""))
        assertFalse(grammarJson.contains("\"open radio\""))

        // Wake word grammar stays completely intact
        assertTrue(CretaWakeWordMatcher.acceptedWakePhrases.contains("creta"))
        assertTrue(CretaWakeWordMatcher.wakeWordGrammarJson.contains("\"creta\""))
        assertFalse(CretaWakeWordMatcher.wakeWordGrammarJson.contains("drop the beat"))
    }

    @Test
    fun customizerUiSupportsToggleAddPhraseDryRunAndHonestStatus() {
        var liveMicTestClicks = 0

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                var config by remember { mutableStateOf(VoiceCommandCustomizerConfig()) }
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    VoiceCommandCustomizerScreen(
                        config = config,
                        wakeWordEnabled = true,
                        voiceLanguageTag = "en-US",
                        wakeWordState = WakeWordUiState(
                            modelInfo = VoskModelInfo(isInstalled = true, displayName = "vosk-small-en-in")
                        ),
                        voiceAvailability = OfflineVoiceAvailability(
                            status = OfflineRecognitionStatus.READY_ON_DEVICE,
                            hasMicPermission = true,
                            canListenOffline = true
                        ),
                        onBack = {},
                        onToggleCommandEnabled = { id, enabled ->
                            config = config.withCommandEnabled(id, enabled)
                        },
                        onAddCustomPhrase = { id, raw ->
                            val result = VoiceCommandCustomizerValidator.validateNewPhrase(id, raw, config)
                            if (result is PhraseValidationResult.Valid) {
                                config = config.withAddedCustomPhrase(id, result.normalizedPhrase)
                            }
                            result
                        },
                        onRemoveCustomPhrase = { id, phrase ->
                            config = config.withRemovedCustomPhrase(id, phrase)
                        },
                        onResetCommand = { id ->
                            config = config.withResetCommand(id)
                        },
                        onResetAllCommands = {
                            config = config.withResetAll()
                        },
                        onStartLiveMicTest = { liveMicTestClicks++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Wake word preserved & Vosk model ready pills visible
        composeRule.onNodeWithTag("voice_customizer_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_customizer_wake_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_customizer_vosk_badge").assertIsDisplayed()

        // Add custom phrase to Open Maps
        composeRule.onNodeWithTag("voice_cmd_add_phrase_open_maps").performClick()
        composeRule.onNodeWithTag("voice_add_phrase_input").performTextInput("drive map")
        composeRule.onNodeWithTag("voice_add_phrase_save_button").performClick()
        // Wait for newly added custom phrase chip (also automatically surfaced in examples)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_example_chip_drive map").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_cmd_remove_open_maps_drive map").assertIsDisplayed()

        // Test newly added phrase via dry-run checker
        composeRule.onNodeWithTag("voice_customizer_dry_run_input").performTextInput("drive map")
        composeRule.onNodeWithTag("voice_customizer_dry_run_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_customizer_test_result_matched").assertIsDisplayed()

        // Disable Open Maps and verify dry-run reports Disabled honestly
        composeRule.onNodeWithTag("voice_cmd_toggle_open_maps").performClick()
        composeRule.onNodeWithTag("voice_customizer_dry_run_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_customizer_test_result_disabled").assertIsDisplayed()

        // Verify unsupported phrase is clearly reported as unrecognized
        composeRule.onNodeWithTag("voice_customizer_dry_run_input").performTextClearance()
        composeRule.onNodeWithTag("voice_customizer_dry_run_input").performTextInput("turn on ac")
        composeRule.onNodeWithTag("voice_customizer_dry_run_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_customizer_test_result_unrecognized").assertIsDisplayed()

        // Trigger live mic test button
        composeRule.onNodeWithTag("voice_customizer_live_test_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, liveMicTestClicks)
    }
}
