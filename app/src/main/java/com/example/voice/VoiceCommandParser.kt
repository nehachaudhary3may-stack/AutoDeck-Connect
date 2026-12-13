package com.example.voice

import java.util.Locale

/**
 * Language-extensible offline grammar interface.
 * English is implemented first; additional languages can register their own grammar table
 * keyed by ISO-639 base language code without changing the recognizer or UI.
 */
interface VoiceCommandGrammar {
    val baseLanguageCode: String
    fun matchPhrase(normalizedPhrase: String): VoiceCommand?
    fun allPhrases(): Set<String>
}

/**
 * Deterministic, 100% offline parser that maps on-device speech transcripts to AutoDeck commands.
 *
 * Safety guarantees:
 * - Rejects low-confidence (< [MIN_EXECUTABLE_CONFIDENCE]) transcripts so uncertain audio is
 *   never executed blindly.
 * - Flags medium-confidence ([MIN_EXECUTABLE_CONFIDENCE]..<[AUTO_EXECUTE_CONFIDENCE]) matches
 *   for explicit user confirmation before executing.
 * - Always requires parked-safety confirmation before opening YouTube.
 */
object VoiceCommandParser {

    const val MIN_EXECUTABLE_CONFIDENCE = 0.45f
    const val AUTO_EXECUTE_CONFIDENCE = 0.65f

    private val grammars: Map<String, VoiceCommandGrammar> = mapOf(
        EnglishVoiceGrammar.baseLanguageCode to EnglishVoiceGrammar
    )

    fun parse(
        candidates: List<String>,
        confidences: FloatArray? = null,
        languageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG
    ): VoiceParseResult {
        val cleanedCandidates = candidates
            .mapIndexedNotNull { idx, raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) null else idx to trimmed
            }

        if (cleanedCandidates.isEmpty()) {
            return VoiceParseResult.Unrecognized("")
        }

        val resolvedLang = VoiceLanguageRegistry.resolve(languageTag)
        val grammar = grammars[resolvedLang.baseLanguageCode] ?: EnglishVoiceGrammar
        val primaryTranscript = cleanedCandidates.first().second

        var lowConfidenceCandidate: Pair<String, Float>? = null

        for ((index, rawText) in cleanedCandidates) {
            val confidence = confidences?.getOrNull(index) ?: UNKNOWN_CONFIDENCE
            val normalized = normalize(rawText)
            if (normalized.isEmpty()) continue

            val matched = grammar.matchPhrase(normalized) ?: continue

            val hasExplicitConfidence = confidence >= 0f
            if (hasExplicitConfidence && confidence < MIN_EXECUTABLE_CONFIDENCE) {
                if (lowConfidenceCandidate == null) {
                    lowConfidenceCandidate = rawText to confidence
                }
                continue
            }

            val isSafetySensitive = matched.requiresSafetyConfirmation
            val isMediumConfidence = hasExplicitConfidence && confidence < AUTO_EXECUTE_CONFIDENCE

            return VoiceParseResult.Matched(
                command = matched,
                transcript = rawText,
                confidence = if (hasExplicitConfidence) confidence else 1.0f,
                requiresConfirmation = isSafetySensitive || isMediumConfidence,
                isSafetyConfirmation = isSafetySensitive
            )
        }

        if (lowConfidenceCandidate != null) {
            return VoiceParseResult.Uncertain(
                bestTranscript = lowConfidenceCandidate.first,
                confidence = lowConfidenceCandidate.second
            )
        }

        return VoiceParseResult.Unrecognized(primaryTranscript)
    }

    internal fun normalize(raw: String): String {
        val lower = raw.lowercase(Locale.ROOT)
        val stripped = lower
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return stripped
            .removePrefix("please ")
            .removePrefix("hey creta ")
            .removePrefix("ok creta ")
            .removePrefix("okay creta ")
            .removePrefix("creta ")
            .removePrefix("hey autodeck ")
            .removePrefix("autodeck ")
            .removePrefix("can you ")
            .removePrefix("could you ")
            .trim()
    }

    fun allGrammarPhrases(languageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG): Set<String> {
        val resolvedLang = VoiceLanguageRegistry.resolve(languageTag)
        val grammar = grammars[resolvedLang.baseLanguageCode] ?: EnglishVoiceGrammar
        return grammar.allPhrases()
    }

    private const val UNKNOWN_CONFIDENCE = -1f
}

private object EnglishVoiceGrammar : VoiceCommandGrammar {
    override val baseLanguageCode: String = "en"

    private val exactPhraseMap: Map<String, VoiceCommand> = mapOf(
        // APPLICATIONS — Maps
        "open maps" to VoiceCommand.OpenMaps,
        "open map" to VoiceCommand.OpenMaps,
        "open google maps" to VoiceCommand.OpenMaps,
        "launch maps" to VoiceCommand.OpenMaps,
        "start maps" to VoiceCommand.OpenMaps,
        "open navigation" to VoiceCommand.OpenMaps,
        "start navigation" to VoiceCommand.OpenMaps,
        "navigation" to VoiceCommand.OpenMaps,
        "maps" to VoiceCommand.OpenMaps,

        // APPLICATIONS — Android Auto
        "open android auto" to VoiceCommand.OpenAndroidAuto,
        "launch android auto" to VoiceCommand.OpenAndroidAuto,
        "start android auto" to VoiceCommand.OpenAndroidAuto,
        "android auto" to VoiceCommand.OpenAndroidAuto,
        "open carplay" to VoiceCommand.OpenAndroidAuto,
        "open zlink" to VoiceCommand.OpenAndroidAuto,
        "open tlink" to VoiceCommand.OpenAndroidAuto,
        "open carlink" to VoiceCommand.OpenAndroidAuto,

        // APPLICATIONS — Phone
        "open phone" to VoiceCommand.OpenPhone,
        "launch phone" to VoiceCommand.OpenPhone,
        "open dialer" to VoiceCommand.OpenPhone,
        "open bluetooth phone" to VoiceCommand.OpenPhone,
        "phone" to VoiceCommand.OpenPhone,
        "dialer" to VoiceCommand.OpenPhone,

        // APPLICATIONS — Radio
        "open radio" to VoiceCommand.OpenRadio,
        "launch radio" to VoiceCommand.OpenRadio,
        "start radio" to VoiceCommand.OpenRadio,
        "open fm radio" to VoiceCommand.OpenRadio,
        "play radio" to VoiceCommand.OpenRadio,
        "radio" to VoiceCommand.OpenRadio,

        // APPLICATIONS — Music
        "open music" to VoiceCommand.OpenMusic,
        "launch music" to VoiceCommand.OpenMusic,
        "open music player" to VoiceCommand.OpenMusic,
        "open spotify" to VoiceCommand.OpenMusic,
        "music app" to VoiceCommand.OpenMusic,

        // APPLICATIONS — YouTube (always gated by parked-safety confirmation)
        "open youtube" to VoiceCommand.OpenYouTube,
        "launch youtube" to VoiceCommand.OpenYouTube,
        "start youtube" to VoiceCommand.OpenYouTube,
        "youtube" to VoiceCommand.OpenYouTube,

        // APPLICATIONS — Settings
        "open settings" to VoiceCommand.OpenSettings,
        "launch settings" to VoiceCommand.OpenSettings,
        "open android settings" to VoiceCommand.OpenSettings,
        "open system settings" to VoiceCommand.OpenSettings,
        "settings" to VoiceCommand.OpenSettings,
        "open autodeck settings" to VoiceCommand.OpenAutoDeckSettings,
        "open launcher settings" to VoiceCommand.OpenAutoDeckSettings,
        "autodeck settings" to VoiceCommand.OpenAutoDeckSettings,
        "launcher settings" to VoiceCommand.OpenAutoDeckSettings,

        // APPLICATIONS — Applications / App Drawer
        "open applications" to VoiceCommand.OpenApplications,
        "show applications" to VoiceCommand.OpenApplications,
        "applications" to VoiceCommand.OpenApplications,
        "open apps" to VoiceCommand.OpenApplications,
        "show apps" to VoiceCommand.OpenApplications,
        "all apps" to VoiceCommand.OpenApplications,
        "all applications" to VoiceCommand.OpenApplications,

        // MUSIC TRANSPORT
        "play music" to VoiceCommand.PlayMusic,
        "play song" to VoiceCommand.PlayMusic,
        "resume music" to VoiceCommand.PlayMusic,
        "resume playback" to VoiceCommand.PlayMusic,
        "start music" to VoiceCommand.PlayMusic,
        "play" to VoiceCommand.PlayMusic,

        "pause music" to VoiceCommand.PauseMusic,
        "pause song" to VoiceCommand.PauseMusic,
        "stop music" to VoiceCommand.PauseMusic,
        "pause playback" to VoiceCommand.PauseMusic,
        "pause" to VoiceCommand.PauseMusic,

        "next song" to VoiceCommand.NextSong,
        "next track" to VoiceCommand.NextSong,
        "skip song" to VoiceCommand.NextSong,
        "skip track" to VoiceCommand.NextSong,
        "play next song" to VoiceCommand.NextSong,
        "next" to VoiceCommand.NextSong,

        "previous song" to VoiceCommand.PreviousSong,
        "previous track" to VoiceCommand.PreviousSong,
        "last song" to VoiceCommand.PreviousSong,
        "last track" to VoiceCommand.PreviousSong,
        "play previous song" to VoiceCommand.PreviousSong,
        "back song" to VoiceCommand.PreviousSong,
        "previous" to VoiceCommand.PreviousSong,

        // VOLUME
        "volume up" to VoiceCommand.VolumeUp,
        "turn up volume" to VoiceCommand.VolumeUp,
        "turn up the volume" to VoiceCommand.VolumeUp,
        "turn volume up" to VoiceCommand.VolumeUp,
        "increase volume" to VoiceCommand.VolumeUp,
        "raise volume" to VoiceCommand.VolumeUp,
        "louder" to VoiceCommand.VolumeUp,

        "volume down" to VoiceCommand.VolumeDown,
        "turn down volume" to VoiceCommand.VolumeDown,
        "turn down the volume" to VoiceCommand.VolumeDown,
        "turn volume down" to VoiceCommand.VolumeDown,
        "decrease volume" to VoiceCommand.VolumeDown,
        "lower volume" to VoiceCommand.VolumeDown,
        "quieter" to VoiceCommand.VolumeDown,

        "mute" to VoiceCommand.Mute,
        "mute volume" to VoiceCommand.Mute,
        "mute audio" to VoiceCommand.Mute,
        "mute sound" to VoiceCommand.Mute,
        "mute music" to VoiceCommand.Mute,
        "silence" to VoiceCommand.Mute,

        "unmute" to VoiceCommand.Unmute,
        "unmute volume" to VoiceCommand.Unmute,
        "unmute audio" to VoiceCommand.Unmute,
        "unmute sound" to VoiceCommand.Unmute,
        "unmute music" to VoiceCommand.Unmute,

        // NAVIGATION
        "go home" to VoiceCommand.GoHome,
        "home" to VoiceCommand.GoHome,
        "go to home" to VoiceCommand.GoHome,
        "go to home screen" to VoiceCommand.GoHome,
        "home screen" to VoiceCommand.GoHome,
        "back to home" to VoiceCommand.GoHome,
        "return home" to VoiceCommand.GoHome,

        "open ambient mode" to VoiceCommand.OpenAmbientMode,
        "enter ambient mode" to VoiceCommand.OpenAmbientMode,
        "start ambient mode" to VoiceCommand.OpenAmbientMode,
        "enable ambient mode" to VoiceCommand.OpenAmbientMode,
        "ambient mode" to VoiceCommand.OpenAmbientMode,
        "open screensaver" to VoiceCommand.OpenAmbientMode,

        "exit ambient mode" to VoiceCommand.ExitAmbientMode,
        "close ambient mode" to VoiceCommand.ExitAmbientMode,
        "leave ambient mode" to VoiceCommand.ExitAmbientMode,
        "stop ambient mode" to VoiceCommand.ExitAmbientMode,
        "disable ambient mode" to VoiceCommand.ExitAmbientMode,
        "exit screensaver" to VoiceCommand.ExitAmbientMode,

        "open app drawer" to VoiceCommand.OpenAppDrawer,
        "show app drawer" to VoiceCommand.OpenAppDrawer,
        "app drawer" to VoiceCommand.OpenAppDrawer,
        "open drawer" to VoiceCommand.OpenAppDrawer,

        // VOICE ASSISTANT CONTROL
        "exit voice assistant" to VoiceCommand.ExitVoiceAssistant,
        "close voice assistant" to VoiceCommand.ExitVoiceAssistant,
        "stop voice assistant" to VoiceCommand.ExitVoiceAssistant,
        "cancel voice assistant" to VoiceCommand.ExitVoiceAssistant,
        "dismiss voice assistant" to VoiceCommand.ExitVoiceAssistant,
        "exit assistant" to VoiceCommand.ExitVoiceAssistant,
        "close assistant" to VoiceCommand.ExitVoiceAssistant,
        "stop listening" to VoiceCommand.ExitVoiceAssistant,
        "cancel" to VoiceCommand.ExitVoiceAssistant,
        "never mind" to VoiceCommand.ExitVoiceAssistant,
        "nevermind" to VoiceCommand.ExitVoiceAssistant
    )

    override fun matchPhrase(normalizedPhrase: String): VoiceCommand? {
        exactPhraseMap[normalizedPhrase]?.let { return it }

        val withoutArticles = normalizedPhrase
            .replace(Regex("\\b(the|my|app)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        exactPhraseMap[withoutArticles]?.let { return it }

        return null
    }

    override fun allPhrases(): Set<String> = exactPhraseMap.keys
}
