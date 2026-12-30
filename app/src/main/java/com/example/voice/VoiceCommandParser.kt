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
        languageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG,
        customizerConfig: VoiceCommandCustomizerConfig = VoiceCommandCustomizerConfig()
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
        var disabledCandidate: Pair<VoiceCommand, String>? = null

        for ((index, rawText) in cleanedCandidates) {
            val confidence = confidences?.getOrNull(index) ?: UNKNOWN_CONFIDENCE
            val normalized = normalize(rawText)
            if (normalized.isEmpty()) continue

            val customDef = customizerConfig.findCommandForCustomPhrase(normalized)
            val matched = customDef?.command ?: grammar.matchPhrase(normalized) ?: continue

            val commandId = customDef?.id ?: VoiceCommandCatalog.idFor(matched)
            if (commandId != null && !customizerConfig.isEnabled(commandId)) {
                if (disabledCandidate == null) {
                    disabledCandidate = matched to rawText
                }
                continue
            }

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

        if (disabledCandidate != null) {
            return VoiceParseResult.Disabled(
                command = disabledCandidate.first,
                bestTranscript = disabledCandidate.second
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
        val withoutWake = stripped
            .removePrefix("please ")
            .removePrefix("hey creta ")
            .removePrefix("ok creta ")
            .removePrefix("okay creta ")
            .removePrefix("creta ")
            .removePrefix("hey autodeck ")
            .let { if (it == "autodeck settings") it else it.removePrefix("autodeck ") }
            .removePrefix("can you ")
            .removePrefix("could you ")
            .trim()
        return withoutWake
    }

    fun allGrammarPhrases(
        languageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG,
        customizerConfig: VoiceCommandCustomizerConfig = VoiceCommandCustomizerConfig()
    ): Set<String> {
        val resolvedLang = VoiceLanguageRegistry.resolve(languageTag)
        val grammar = grammars[resolvedLang.baseLanguageCode] ?: EnglishVoiceGrammar
        if (customizerConfig.entries.isEmpty()) {
            return grammar.allPhrases()
        }
        val active = linkedSetOf<String>()
        for (phrase in grammar.allPhrases()) {
            val matched = grammar.matchPhrase(normalize(phrase))
            val id = matched?.let { VoiceCommandCatalog.idFor(it) }
            if (id == null || customizerConfig.isEnabled(id)) {
                active.add(phrase)
            }
        }
        for (def in VoiceCommandCatalog.allDefinitions) {
            if (customizerConfig.isEnabled(def.id)) {
                customizerConfig.customPhrasesFor(def.id).forEach { custom ->
                    val cleaned = normalize(custom)
                    if (cleaned.isNotEmpty()) active.add(cleaned)
                }
            }
        }
        return active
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

        // APPLICATIONS — Bluetooth Audio
        "open bluetooth" to VoiceCommand.OpenBluetooth,
        "open bluetooth audio" to VoiceCommand.OpenBluetooth,
        "bluetooth audio" to VoiceCommand.OpenBluetooth,
        "bluetooth music" to VoiceCommand.OpenBluetooth,
        "bluetooth" to VoiceCommand.OpenBluetooth,

        // APPLICATIONS — Video Player
        "open video player" to VoiceCommand.OpenVideoPlayer,
        "open videos" to VoiceCommand.OpenVideoPlayer,
        "open video" to VoiceCommand.OpenVideoPlayer,
        "video player" to VoiceCommand.OpenVideoPlayer,
        "videos" to VoiceCommand.OpenVideoPlayer,

        // APPLICATIONS — Drive Mode
        "open drive mode" to VoiceCommand.OpenDriveMode,
        "start drive mode" to VoiceCommand.OpenDriveMode,
        "drive mode" to VoiceCommand.OpenDriveMode,
        "launch drive mode" to VoiceCommand.OpenDriveMode,

        // VEHICLE CARE, DOCUMENTS & REMINDERS (Prompt 13)
        "open vehicle care" to VoiceCommand.OpenVehicleCare,
        "vehicle care" to VoiceCommand.OpenVehicleCare,
        "open car care" to VoiceCommand.OpenVehicleCare,
        "car care" to VoiceCommand.OpenVehicleCare,
        "open document centre" to VoiceCommand.OpenVehicleCare,
        "open document center" to VoiceCommand.OpenVehicleCare,
        "check vehicle care" to VoiceCommand.OpenVehicleCare,

        "check document expiry" to VoiceCommand.CheckDocumentExpiry,
        "check document expiry dates" to VoiceCommand.CheckDocumentExpiry,
        "check documents" to VoiceCommand.CheckDocumentExpiry,
        "check expiry dates" to VoiceCommand.CheckDocumentExpiry,
        "document expiry" to VoiceCommand.CheckDocumentExpiry,
        "check puc" to VoiceCommand.CheckDocumentExpiry,
        "check insurance" to VoiceCommand.CheckDocumentExpiry,
        "puc expiry" to VoiceCommand.CheckDocumentExpiry,
        "insurance expiry" to VoiceCommand.CheckDocumentExpiry,
        "when does insurance expire" to VoiceCommand.CheckDocumentExpiry,
        "when does puc expire" to VoiceCommand.CheckDocumentExpiry,

        "read vehicle reminders" to VoiceCommand.ReadVehicleReminders,
        "read important vehicle reminders" to VoiceCommand.ReadVehicleReminders,
        "read reminders" to VoiceCommand.ReadVehicleReminders,
        "check reminders" to VoiceCommand.ReadVehicleReminders,
        "vehicle reminders" to VoiceCommand.ReadVehicleReminders,
        "what are my reminders" to VoiceCommand.ReadVehicleReminders,
        "maintenance reminders" to VoiceCommand.ReadVehicleReminders,

        // CONNECTIVITY, PARKING CENTRE & WIDGET DASHBOARD
        "open connectivity" to VoiceCommand.OpenConnectivity,
        "open connectivity settings" to VoiceCommand.OpenConnectivity,
        "connectivity settings" to VoiceCommand.OpenConnectivity,
        "connectivity centre" to VoiceCommand.OpenConnectivity,
        "connectivity center" to VoiceCommand.OpenConnectivity,
        "open wifi settings" to VoiceCommand.OpenConnectivity,
        "wifi settings" to VoiceCommand.OpenConnectivity,

        "open parking" to VoiceCommand.OpenParkingCentre,
        "open parking centre" to VoiceCommand.OpenParkingCentre,
        "open parking center" to VoiceCommand.OpenParkingCentre,
        "parking centre" to VoiceCommand.OpenParkingCentre,
        "parking center" to VoiceCommand.OpenParkingCentre,
        "reverse camera" to VoiceCommand.OpenParkingCentre,

        "open widgets" to VoiceCommand.OpenWidgetDashboard,
        "open widget dashboard" to VoiceCommand.OpenWidgetDashboard,
        "widget dashboard" to VoiceCommand.OpenWidgetDashboard,
        "widgets" to VoiceCommand.OpenWidgetDashboard,

        "open knowledge centre" to VoiceCommand.OpenKnowledgeCentre,
        "open knowledge center" to VoiceCommand.OpenKnowledgeCentre,
        "knowledge centre" to VoiceCommand.OpenKnowledgeCentre,
        "knowledge center" to VoiceCommand.OpenKnowledgeCentre,
        "open offline assistant" to VoiceCommand.OpenKnowledgeCentre,
        "offline assistant" to VoiceCommand.OpenKnowledgeCentre,
        "open help" to VoiceCommand.OpenKnowledgeCentre,
        "help guide" to VoiceCommand.OpenKnowledgeCentre,
        "car guide" to VoiceCommand.OpenKnowledgeCentre,
        "maintenance guide" to VoiceCommand.OpenKnowledgeCentre,
        "emergency help" to VoiceCommand.OpenKnowledgeCentre,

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

    private val DYNAMIC_APP_STOP_WORDS = setOf(
        "it", "that", "this", "up", "door", "window", "something", "app", "nothing", "anything"
    )

    override fun matchPhrase(normalizedPhrase: String): VoiceCommand? {
        exactPhraseMap[normalizedPhrase]?.let { return it }

        val withoutArticles = normalizedPhrase
            .replace(Regex("\\b(the|my|app)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        exactPhraseMap[withoutArticles]?.let { return it }

        // Dynamic installed application launch ("open <app name>", "launch <app name>")
        val launchPrefixes = listOf("open ", "launch ", "start ")
        for (prefix in launchPrefixes) {
            if (normalizedPhrase.startsWith(prefix)) {
                val targetName = normalizedPhrase
                    .removePrefix(prefix)
                    .replace(Regex("\\b(the|my|app)\\b"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (targetName.length >= 2 &&
                    targetName !in DYNAMIC_APP_STOP_WORDS &&
                    !targetName.startsWith("youtube")
                ) {
                    return VoiceCommand.OpenAppByName(targetName)
                }
            }
        }

        return null
    }

    override fun allPhrases(): Set<String> = exactPhraseMap.keys
}
