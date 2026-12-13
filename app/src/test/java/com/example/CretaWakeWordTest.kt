package com.example

import com.example.data.LauncherPreferences
import com.example.system.UiSoundEngine
import com.example.voice.CretaWakeWordMatcher
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceParseResult
import com.example.voice.VoskModelManager
import com.example.voice.WakeWordCooldownGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CretaWakeWordTest {

    @Test
    fun cretaWakeWordMatchesExactAndPhoneticVariants() {
        val validInputs = listOf(
            "creta",
            "Creta",
            "kreta",
            "creeta",
            "greta",
            "crater",
            "hey creta",
            "ok creta",
            "okay creta",
            "[unk] creta"
        )
        for (input in validInputs) {
            assertNotNull("Expected wake match for '$input'", CretaWakeWordMatcher.matchWakeWord(input))
        }
    }

    @Test
    fun cretaWakeWordRejectsUnrelatedWordsAndUnk() {
        val rejectedInputs = listOf(
            "",
            "   ",
            "[unk]",
            "[unk] [unk]",
            "great",
            "create",
            "credit",
            "okay",
            "open music",
            "play radio",
            "volume up",
            "we should take the highway toward creta city today"
        )
        for (input in rejectedInputs) {
            assertNull("Expected NO wake match for '$input'", CretaWakeWordMatcher.matchWakeWord(input))
        }
    }

    @Test
    fun voskJsonExtractorHandlesTextAndPartialPayloads() {
        assertEquals(
            "creta",
            CretaWakeWordMatcher.extractTextFromVoskJson("""{"text" : "creta"}""")
        )
        assertEquals(
            "open music",
            CretaWakeWordMatcher.extractTextFromVoskJson("""{"partial" : "open music"}""")
        )
        assertEquals(
            "",
            CretaWakeWordMatcher.extractTextFromVoskJson("""{"partial" : ""}""")
        )
    }

    @Test
    fun cooldownGateSuppressesImmediateDoubleTriggers() {
        var fakeClockMs = 10_000L
        val gate = WakeWordCooldownGate(cooldownMs = 2_200L, nowProvider = { fakeClockMs })

        assertTrue(gate.tryAcquire())
        fakeClockMs += 500L
        assertFalse(gate.tryAcquire())
        fakeClockMs += 1_800L
        assertTrue(gate.tryAcquire())
    }

    @Test
    fun commandGrammarContainsAllSupportedWakeWordCommandsAndUnk() {
        val grammar = CretaWakeWordMatcher.buildCommandGrammarJson()
        val requiredPhrases = listOf(
            "open music",
            "open radio",
            "open phone",
            "open android auto",
            "open maps",
            "open app drawer",
            "open settings",
            "open ambient mode",
            "exit ambient mode",
            "go home",
            "play music",
            "pause music",
            "next track",
            "previous track",
            "volume up",
            "volume down",
            "mute",
            "unmute",
            "exit voice assistant",
            "[unk]"
        )
        for (phrase in requiredPhrases) {
            assertTrue(
                "Expected command grammar to include '$phrase'",
                grammar.contains("\"$phrase\"")
            )
        }
    }

    @Test
    fun parserSupportsExitVoiceAssistantAndStripsCretaPrefix() {
        val exitResult = VoiceCommandParser.parse(listOf("exit voice assistant"))
        assertTrue(exitResult is VoiceParseResult.Matched)
        assertEquals(VoiceCommand.ExitVoiceAssistant, (exitResult as VoiceParseResult.Matched).command)

        val prefixedResult = VoiceCommandParser.parse(listOf("Creta open music"))
        assertTrue(prefixedResult is VoiceParseResult.Matched)
        assertEquals(VoiceCommand.OpenMusic, (prefixedResult as VoiceParseResult.Matched).command)
    }

    @Test
    fun voskZipValidationBlocksZipSlipAndExecutables() {
        val destDir = File("/tmp/autodeck_vosk_test_root")
        assertNotNull(VoskModelManager.resolveSafeZipTarget(destDir, "vosk-model/am/final.mdl"))
        assertNull(VoskModelManager.resolveSafeZipTarget(destDir, "../../etc/passwd"))
        assertNull(VoskModelManager.resolveSafeZipTarget(destDir, "vosk-model/../../../escape.txt"))

        assertTrue(VoskModelManager.isForbiddenExecutableEntry("lib/arm64-v8a/libevil.so"))
        assertTrue(VoskModelManager.isForbiddenExecutableEntry("payload.dex"))
        assertTrue(VoskModelManager.isForbiddenExecutableEntry("plugin.jar"))
        assertTrue(VoskModelManager.isForbiddenExecutableEntry("installer.apk"))

        assertFalse(VoskModelManager.isForbiddenExecutableEntry("vosk-model/am/final.mdl"))
        assertFalse(VoskModelManager.isForbiddenExecutableEntry("vosk-model/conf/model.conf"))
        assertFalse(VoskModelManager.isForbiddenExecutableEntry("vosk-model/graph/Gr.fst"))
    }

    @Test
    fun wakeWordChimePcmAndPreferencesDefaultsAreValid() {
        val pcm = UiSoundEngine.generateWakeWordChimePcm()
        assertTrue(pcm.isNotEmpty())
        assertTrue(pcm.any { it.toInt() != 0 })

        val defaults = LauncherPreferences()
        assertFalse(defaults.wakeWordEnabled)
        assertTrue(defaults.voiceResponseEnabled)
        assertEquals(75, defaults.voiceResponseVolumePercent)
    }
}
