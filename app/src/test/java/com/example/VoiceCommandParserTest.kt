package com.example

import com.example.data.LauncherPreferences
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceLanguageRegistry
import com.example.voice.VoiceParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun allSupportedOfflineVoiceCommands_parseDeterministically() {
        val expectedMappings = listOf(
            // APPLICATIONS
            "Open Maps" to VoiceCommand.OpenMaps,
            "Open Android Auto" to VoiceCommand.OpenAndroidAuto,
            "Open Phone" to VoiceCommand.OpenPhone,
            "Open Radio" to VoiceCommand.OpenRadio,
            "Open Music" to VoiceCommand.OpenMusic,
            "Open Bluetooth" to VoiceCommand.OpenBluetooth,
            "Open Video Player" to VoiceCommand.OpenVideoPlayer,
            "Open Drive Mode" to VoiceCommand.OpenDriveMode,
            "Open YouTube" to VoiceCommand.OpenYouTube,
            "Open Settings" to VoiceCommand.OpenSettings,
            "Open Applications" to VoiceCommand.OpenApplications,
            // MUSIC
            "Play music" to VoiceCommand.PlayMusic,
            "Pause music" to VoiceCommand.PauseMusic,
            "Next song" to VoiceCommand.NextSong,
            "Previous song" to VoiceCommand.PreviousSong,
            // VOLUME
            "Volume up" to VoiceCommand.VolumeUp,
            "Volume down" to VoiceCommand.VolumeDown,
            "Mute" to VoiceCommand.Mute,
            "Unmute" to VoiceCommand.Unmute,
            // NAVIGATION
            "Go home" to VoiceCommand.GoHome,
            "Open Ambient Mode" to VoiceCommand.OpenAmbientMode,
            "Exit Ambient Mode" to VoiceCommand.ExitAmbientMode,
            "Open App Drawer" to VoiceCommand.OpenAppDrawer
        )

        expectedMappings.forEach { (spoken, expectedCommand) ->
            val result = VoiceCommandParser.parse(
                candidates = listOf(spoken),
                confidences = floatArrayOf(0.95f)
            )
            assertTrue("Expected Matched for '$spoken', got $result", result is VoiceParseResult.Matched)
            val matched = result as VoiceParseResult.Matched
            assertEquals("Wrong command for '$spoken'", expectedCommand, matched.command)
        }
    }

    @Test
    fun openYouTube_alwaysRequiresParkedSafetyConfirmation() {
        val result = VoiceCommandParser.parse(
            candidates = listOf("Open YouTube"),
            confidences = floatArrayOf(0.99f)
        )
        assertTrue(result is VoiceParseResult.Matched)
        val matched = result as VoiceParseResult.Matched
        assertEquals(VoiceCommand.OpenYouTube, matched.command)
        assertTrue(matched.requiresConfirmation)
        assertTrue(matched.isSafetyConfirmation)
    }

    @Test
    fun uncertainAndMediumConfidenceCommands_followSafetyThresholds() {
        // Low confidence (< 0.45) must NEVER execute
        val lowConfidence = VoiceCommandParser.parse(
            candidates = listOf("open maps"),
            confidences = floatArrayOf(0.32f)
        )
        assertTrue(lowConfidence is VoiceParseResult.Uncertain)

        // Medium confidence (0.45..0.64) asks for confirmation before executing
        val mediumConfidence = VoiceCommandParser.parse(
            candidates = listOf("open radio"),
            confidences = floatArrayOf(0.55f)
        )
        assertTrue(mediumConfidence is VoiceParseResult.Matched)
        val matchedMedium = mediumConfidence as VoiceParseResult.Matched
        assertEquals(VoiceCommand.OpenRadio, matchedMedium.command)
        assertTrue(matchedMedium.requiresConfirmation)
        assertFalse(matchedMedium.isSafetyConfirmation)

        // High confidence executes directly for non-distracting commands
        val highConfidence = VoiceCommandParser.parse(
            candidates = listOf("Please volume up!"),
            confidences = floatArrayOf(0.88f)
        )
        assertTrue(highConfidence is VoiceParseResult.Matched)
        val matchedHigh = highConfidence as VoiceParseResult.Matched
        assertEquals(VoiceCommand.VolumeUp, matchedHigh.command)
        assertFalse(matchedHigh.requiresConfirmation)
    }

    @Test
    fun unrecognizedSpeech_returnsUnrecognizedWithoutAccidentalExecution() {
        val result = VoiceCommandParser.parse(
            candidates = listOf("what is the weather outside today"),
            confidences = floatArrayOf(0.95f)
        )
        assertTrue(result is VoiceParseResult.Unrecognized)
    }

    @Test
    fun voiceLanguageRegistryAndPreferencesDefaults_areInitializedForEnglish() {
        val defaults = LauncherPreferences()
        assertTrue(defaults.voiceCommandsEnabled)
        assertEquals("en-US", defaults.voiceLanguageTag)

        assertEquals("en-IN", VoiceLanguageRegistry.resolve("en_IN").bcp47Tag)
        assertEquals("en-GB", VoiceLanguageRegistry.resolve("en-GB").bcp47Tag)
        assertEquals("en-US", VoiceLanguageRegistry.resolve("unknown-tag").bcp47Tag)
    }
}
