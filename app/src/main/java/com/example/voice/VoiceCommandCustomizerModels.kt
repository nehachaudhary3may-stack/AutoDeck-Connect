package com.example.voice

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class VoiceCommandCategory(val key: String, val displayName: String) {
    APPLICATIONS("applications", "Apps"),
    VEHICLE_CARE("vehicle_care", "Vehicle Care"),
    MEDIA_VOLUME("media_volume", "Media & Volume"),
    NAVIGATION("navigation", "Navigation"),
    ASSISTANT("assistant", "Assistant")
}

data class VoiceCommandDefinition(
    val id: String,
    val command: VoiceCommand,
    val title: String,
    val description: String,
    val category: VoiceCommandCategory,
    val defaultPhrases: List<String>,
    val examplePhrases: List<String>,
    val requiresSafetyConfirmation: Boolean = false
)

data class VoiceCommandEntryConfig(
    val enabled: Boolean = true,
    val customPhrases: List<String> = emptyList()
)

data class VoiceCommandCustomizerConfig(
    val entries: Map<String, VoiceCommandEntryConfig> = emptyMap()
) {
    fun isEnabled(commandId: String): Boolean = entries[commandId]?.enabled ?: true

    fun customPhrasesFor(commandId: String): List<String> =
        entries[commandId]?.customPhrases.orEmpty()

    fun activePhrasesFor(definition: VoiceCommandDefinition): List<String> {
        if (!isEnabled(definition.id)) return emptyList()
        return (definition.defaultPhrases + customPhrasesFor(definition.id))
            .map { VoiceCommandParser.normalize(it) }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun enabledCount(): Int = VoiceCommandCatalog.allDefinitions.count { isEnabled(it.id) }

    fun totalCustomPhraseCount(): Int = entries.values.sumOf { it.customPhrases.size }

    fun findCommandForCustomPhrase(normalizedPhrase: String): VoiceCommandDefinition? {
        if (normalizedPhrase.isBlank()) return null
        for (def in VoiceCommandCatalog.allDefinitions) {
            val phrases = entries[def.id]?.customPhrases.orEmpty()
            if (phrases.any { VoiceCommandParser.normalize(it) == normalizedPhrase }) {
                return def
            }
        }
        return null
    }

    fun withCommandEnabled(commandId: String, enabled: Boolean): VoiceCommandCustomizerConfig {
        val current = entries[commandId] ?: VoiceCommandEntryConfig()
        val updated = entries.toMutableMap()
        val next = current.copy(enabled = enabled)
        if (next.enabled && next.customPhrases.isEmpty()) {
            updated.remove(commandId)
        } else {
            updated[commandId] = next
        }
        return copy(entries = updated)
    }

    fun withAddedCustomPhrase(commandId: String, normalizedPhrase: String): VoiceCommandCustomizerConfig {
        val current = entries[commandId] ?: VoiceCommandEntryConfig()
        val nextPhrases = (current.customPhrases + normalizedPhrase)
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_CUSTOM_PHRASES_PER_COMMAND)
        val updated = entries.toMutableMap()
        updated[commandId] = current.copy(customPhrases = nextPhrases)
        return copy(entries = updated)
    }

    fun withRemovedCustomPhrase(commandId: String, phrase: String): VoiceCommandCustomizerConfig {
        val current = entries[commandId] ?: return this
        val target = phrase.trim().lowercase(Locale.ROOT)
        val remaining = current.customPhrases.filterNot { it.trim().lowercase(Locale.ROOT) == target }
        val updated = entries.toMutableMap()
        val next = current.copy(customPhrases = remaining)
        if (next.enabled && next.customPhrases.isEmpty()) {
            updated.remove(commandId)
        } else {
            updated[commandId] = next
        }
        return copy(entries = updated)
    }

    fun withResetCommand(commandId: String): VoiceCommandCustomizerConfig {
        if (commandId !in entries) return this
        val updated = entries.toMutableMap()
        updated.remove(commandId)
        return copy(entries = updated)
    }

    fun withResetAll(): VoiceCommandCustomizerConfig = VoiceCommandCustomizerConfig()

    fun sanitized(): VoiceCommandCustomizerConfig {
        val validIds = VoiceCommandCatalog.byId.keys
        val usedCustom = mutableSetOf<String>()
        val cleanMap = linkedMapOf<String, VoiceCommandEntryConfig>()

        for ((id, entry) in entries) {
            if (id !in validIds) continue
            val cleanPhrases = entry.customPhrases
                .asSequence()
                .map { VoiceCommandCustomizerValidator.sanitizeRawPhrase(it) }
                .filter { phrase ->
                    phrase.length in MIN_PHRASE_LENGTH..MAX_PHRASE_LENGTH &&
                        phrase !in CretaWakeWordMatcher.acceptedWakePhrases &&
                        usedCustom.add(phrase)
                }
                .take(MAX_CUSTOM_PHRASES_PER_COMMAND)
                .toList()
            if (!entry.enabled || cleanPhrases.isNotEmpty()) {
                cleanMap[id] = VoiceCommandEntryConfig(
                    enabled = entry.enabled,
                    customPhrases = cleanPhrases
                )
            }
        }
        return VoiceCommandCustomizerConfig(entries = cleanMap)
    }

    companion object {
        const val MIN_PHRASE_LENGTH = 2
        const val MAX_PHRASE_LENGTH = 42
        const val MAX_CUSTOM_PHRASES_PER_COMMAND = 8
    }
}

sealed interface PhraseValidationResult {
    data class Valid(val normalizedPhrase: String) : PhraseValidationResult
    data class Invalid(val reason: String) : PhraseValidationResult
}

object VoiceCommandCustomizerValidator {

    fun sanitizeRawPhrase(raw: String): String {
        val stripped = raw
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return stripped
    }

    fun validateNewPhrase(
        commandId: String,
        rawInput: String,
        config: VoiceCommandCustomizerConfig
    ): PhraseValidationResult {
        val definition = VoiceCommandCatalog.byId[commandId]
            ?: return PhraseValidationResult.Invalid("Unknown voice command.")

        val sanitized = sanitizeRawPhrase(rawInput)
        if (sanitized.isEmpty()) {
            return PhraseValidationResult.Invalid("Enter a spoken phrase using letters or numbers.")
        }

        val normalized = VoiceCommandParser.normalize(sanitized)
        if (normalized.length < VoiceCommandCustomizerConfig.MIN_PHRASE_LENGTH) {
            return PhraseValidationResult.Invalid("Phrase must be at least 2 characters long.")
        }
        if (normalized.length > VoiceCommandCustomizerConfig.MAX_PHRASE_LENGTH) {
            return PhraseValidationResult.Invalid("Keep custom phrases under 42 characters for reliable offline recognition.")
        }
        val wordCount = normalized.split(" ").count { it.isNotBlank() }
        if (wordCount > 6) {
            return PhraseValidationResult.Invalid("Use 1 to 6 short words so Vosk can match it reliably.")
        }

        if (sanitized in CretaWakeWordMatcher.acceptedWakePhrases ||
            normalized in CretaWakeWordMatcher.acceptedWakePhrases
        ) {
            return PhraseValidationResult.Invalid("This phrase is reserved for the \"Creta\" wake word.")
        }

        val currentCustom = config.customPhrasesFor(commandId)
        if (currentCustom.size >= VoiceCommandCustomizerConfig.MAX_CUSTOM_PHRASES_PER_COMMAND) {
            return PhraseValidationResult.Invalid(
                "Maximum of ${VoiceCommandCustomizerConfig.MAX_CUSTOM_PHRASES_PER_COMMAND} custom phrases per command."
            )
        }

        if (definition.defaultPhrases.any { VoiceCommandParser.normalize(it) == normalized } ||
            currentCustom.any { VoiceCommandParser.normalize(it) == normalized }
        ) {
            return PhraseValidationResult.Invalid("\"$normalized\" is already assigned to ${definition.title}.")
        }

        val conflictingDefault = VoiceCommandCatalog.allDefinitions.firstOrNull { other ->
            other.id != commandId && other.defaultPhrases.any { VoiceCommandParser.normalize(it) == normalized }
        }
        if (conflictingDefault != null) {
            return PhraseValidationResult.Invalid(
                "\"$normalized\" is already a default phrase for ${conflictingDefault.title}."
            )
        }

        val conflictingCustom = config.findCommandForCustomPhrase(normalized)
        if (conflictingCustom != null && conflictingCustom.id != commandId) {
            return PhraseValidationResult.Invalid(
                "\"$normalized\" is already used by ${conflictingCustom.title}."
            )
        }

        return PhraseValidationResult.Valid(normalized)
    }
}

object VoiceCommandCustomizerCodec {
    private const val KEY_ENTRIES = "entries"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_CUSTOM_PHRASES = "customPhrases"

    fun encode(config: VoiceCommandCustomizerConfig): String {
        val clean = config.sanitized()
        val entriesObj = JSONObject()
        for ((id, entry) in clean.entries) {
            val item = JSONObject().apply {
                put(KEY_ENABLED, entry.enabled)
                put(KEY_CUSTOM_PHRASES, JSONArray(entry.customPhrases))
            }
            entriesObj.put(id, item)
        }
        return JSONObject().apply {
            put(KEY_ENTRIES, entriesObj)
        }.toString()
    }

    fun decode(rawJson: String?): VoiceCommandCustomizerConfig {
        if (rawJson.isNullOrBlank()) return VoiceCommandCustomizerConfig()
        return runCatching {
            val root = JSONObject(rawJson)
            val entriesObj = root.optJSONObject(KEY_ENTRIES) ?: return VoiceCommandCustomizerConfig()
            val map = linkedMapOf<String, VoiceCommandEntryConfig>()
            val keys = entriesObj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val item = entriesObj.optJSONObject(id) ?: continue
                val enabled = item.optBoolean(KEY_ENABLED, true)
                val arr = item.optJSONArray(KEY_CUSTOM_PHRASES)
                val phrases = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val value = arr.optString(i).trim()
                            if (value.isNotEmpty()) add(value)
                        }
                    }
                }
                map[id] = VoiceCommandEntryConfig(
                    enabled = enabled,
                    customPhrases = phrases
                )
            }
            VoiceCommandCustomizerConfig(entries = map).sanitized()
        }.getOrElse { VoiceCommandCustomizerConfig() }
    }
}

object VoiceCommandCatalog {
    val allDefinitions: List<VoiceCommandDefinition> = listOf(
        // APPLICATIONS
        VoiceCommandDefinition(
            id = "open_maps",
            command = VoiceCommand.OpenMaps,
            title = "Open Maps",
            description = "Opens AutoDeck Maps navigation.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open maps", "open map", "open google maps", "launch maps",
                "start maps", "open navigation", "start navigation", "navigation", "maps"
            ),
            examplePhrases = listOf("open maps", "start navigation")
        ),
        VoiceCommandDefinition(
            id = "open_android_auto",
            command = VoiceCommand.OpenAndroidAuto,
            title = "Open Android Auto",
            description = "Launches your configured Android Auto / CarPlay bridge app.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open android auto", "launch android auto", "start android auto", "android auto",
                "open carplay", "open zlink", "open tlink", "open carlink"
            ),
            examplePhrases = listOf("open android auto", "open zlink")
        ),
        VoiceCommandDefinition(
            id = "open_phone",
            command = VoiceCommand.OpenPhone,
            title = "Open Phone",
            description = "Opens the Bluetooth dialer / phone app.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open phone", "launch phone", "open dialer", "open bluetooth phone", "phone", "dialer"
            ),
            examplePhrases = listOf("open phone", "open dialer")
        ),
        VoiceCommandDefinition(
            id = "open_radio",
            command = VoiceCommand.OpenRadio,
            title = "Open Radio",
            description = "Launches the head unit's configured FM radio app.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open radio", "launch radio", "start radio", "open fm radio", "play radio", "radio"
            ),
            examplePhrases = listOf("open radio", "play radio")
        ),
        VoiceCommandDefinition(
            id = "open_music",
            command = VoiceCommand.OpenMusic,
            title = "Open Music Sources",
            description = "Opens the AutoDeck Music Sources chooser.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open music", "launch music", "open music player", "open spotify", "music app"
            ),
            examplePhrases = listOf("open music", "open music player")
        ),
        VoiceCommandDefinition(
            id = "open_bluetooth",
            command = VoiceCommand.OpenBluetooth,
            title = "Open Bluetooth",
            description = "Opens Bluetooth Audio and paired devices.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open bluetooth", "open bluetooth audio", "bluetooth audio", "bluetooth music", "bluetooth"
            ),
            examplePhrases = listOf("open bluetooth", "bluetooth audio")
        ),
        VoiceCommandDefinition(
            id = "open_video_player",
            command = VoiceCommand.OpenVideoPlayer,
            title = "Open Video Player",
            description = "Opens the parked offline Video Player.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open video player", "open videos", "open video", "video player", "videos"
            ),
            examplePhrases = listOf("open video player", "videos")
        ),
        VoiceCommandDefinition(
            id = "open_youtube",
            command = VoiceCommand.OpenYouTube,
            title = "Open YouTube",
            description = "Always asks for parked-safety confirmation before launching.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf("open youtube", "launch youtube", "start youtube", "youtube"),
            examplePhrases = listOf("open youtube"),
            requiresSafetyConfirmation = true
        ),
        VoiceCommandDefinition(
            id = "open_settings",
            command = VoiceCommand.OpenSettings,
            title = "Open Android Settings",
            description = "Opens system Android Settings.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open settings", "launch settings", "open android settings", "open system settings", "settings"
            ),
            examplePhrases = listOf("open settings", "system settings")
        ),
        VoiceCommandDefinition(
            id = "open_autodeck_settings",
            command = VoiceCommand.OpenAutoDeckSettings,
            title = "Open AutoDeck Settings",
            description = "Opens launcher preferences and studios.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open autodeck settings", "open launcher settings", "autodeck settings", "launcher settings"
            ),
            examplePhrases = listOf("autodeck settings", "open launcher settings")
        ),
        VoiceCommandDefinition(
            id = "open_applications",
            command = VoiceCommand.OpenApplications,
            title = "Open Applications",
            description = "Shows the full installed applications list.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open applications", "show applications", "applications",
                "open apps", "show apps", "all apps", "all applications"
            ),
            examplePhrases = listOf("open apps", "all applications")
        ),
        VoiceCommandDefinition(
            id = "open_drive_mode",
            command = VoiceCommand.OpenDriveMode,
            title = "Open Drive Mode",
            description = "Opens AutoDeck Drive Mode cockpit.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open drive mode", "start drive mode", "drive mode", "launch drive mode"
            ),
            examplePhrases = listOf("open drive mode", "drive mode")
        ),
        VoiceCommandDefinition(
            id = "open_connectivity",
            command = VoiceCommand.OpenConnectivity,
            title = "Open Connectivity Centre",
            description = "Opens Wi-Fi, Bluetooth & hotspot controls.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open connectivity", "open connectivity settings", "connectivity settings",
                "connectivity centre", "connectivity center", "open wifi settings", "wifi settings"
            ),
            examplePhrases = listOf("open connectivity", "wifi settings")
        ),
        VoiceCommandDefinition(
            id = "open_parking_centre",
            command = VoiceCommand.OpenParkingCentre,
            title = "Open Parking Centre",
            description = "Opens parking tools and reverse camera view.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open parking", "open parking centre", "open parking center",
                "parking centre", "parking center", "reverse camera"
            ),
            examplePhrases = listOf("open parking", "reverse camera")
        ),
        VoiceCommandDefinition(
            id = "open_widget_dashboard",
            command = VoiceCommand.OpenWidgetDashboard,
            title = "Open Widget Dashboard",
            description = "Opens the customizable widget dashboard.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open widgets", "open widget dashboard", "widget dashboard", "widgets"
            ),
            examplePhrases = listOf("open widgets", "widget dashboard")
        ),
        VoiceCommandDefinition(
            id = "open_knowledge_centre",
            command = VoiceCommand.OpenKnowledgeCentre,
            title = "Open Knowledge Centre",
            description = "Opens the offline assistant library with guides, maintenance & emergency help.",
            category = VoiceCommandCategory.APPLICATIONS,
            defaultPhrases = listOf(
                "open knowledge centre", "open knowledge center", "knowledge centre",
                "offline assistant", "open help", "help guide", "car guide",
                "maintenance guide", "emergency help"
            ),
            examplePhrases = listOf("open knowledge centre", "open help", "car guide")
        ),

        // VEHICLE CARE
        VoiceCommandDefinition(
            id = "open_vehicle_care",
            command = VoiceCommand.OpenVehicleCare,
            title = "Open Vehicle Care",
            description = "Opens maintenance records, health summary & reminders.",
            category = VoiceCommandCategory.VEHICLE_CARE,
            defaultPhrases = listOf(
                "open vehicle care", "vehicle care", "open car care", "car care",
                "open document centre", "open document center", "check vehicle care"
            ),
            examplePhrases = listOf("open vehicle care", "car care")
        ),
        VoiceCommandDefinition(
            id = "check_document_expiry",
            command = VoiceCommand.CheckDocumentExpiry,
            title = "Check Document Expiry",
            description = "Reads upcoming or overdue PUC, insurance & RC expiry dates.",
            category = VoiceCommandCategory.VEHICLE_CARE,
            defaultPhrases = listOf(
                "check document expiry", "check document expiry dates", "check documents",
                "check expiry dates", "document expiry", "check puc", "check insurance",
                "puc expiry", "insurance expiry", "when does insurance expire", "when does puc expire"
            ),
            examplePhrases = listOf("check insurance", "check puc")
        ),
        VoiceCommandDefinition(
            id = "read_vehicle_reminders",
            command = VoiceCommand.ReadVehicleReminders,
            title = "Read Vehicle Reminders",
            description = "Reads active maintenance and document reminders aloud.",
            category = VoiceCommandCategory.VEHICLE_CARE,
            defaultPhrases = listOf(
                "read vehicle reminders", "read important vehicle reminders", "read reminders",
                "check reminders", "vehicle reminders", "what are my reminders", "maintenance reminders"
            ),
            examplePhrases = listOf("read reminders", "maintenance reminders")
        ),

        // MEDIA & VOLUME
        VoiceCommandDefinition(
            id = "play_music",
            command = VoiceCommand.PlayMusic,
            title = "Play Music",
            description = "Resumes USB Music Player or active media session.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "play music", "play song", "resume music", "resume playback", "start music", "play"
            ),
            examplePhrases = listOf("play music", "resume music")
        ),
        VoiceCommandDefinition(
            id = "pause_music",
            command = VoiceCommand.PauseMusic,
            title = "Pause Music",
            description = "Pauses USB Music Player or active media session.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "pause music", "pause song", "stop music", "pause playback", "pause"
            ),
            examplePhrases = listOf("pause music", "stop music")
        ),
        VoiceCommandDefinition(
            id = "next_song",
            command = VoiceCommand.NextSong,
            title = "Next Song",
            description = "Skips to the next track.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "next song", "next track", "skip song", "skip track", "play next song", "next"
            ),
            examplePhrases = listOf("next song", "skip track")
        ),
        VoiceCommandDefinition(
            id = "previous_song",
            command = VoiceCommand.PreviousSong,
            title = "Previous Song",
            description = "Returns to the previous track.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "previous song", "previous track", "last song", "last track",
                "play previous song", "back song", "previous"
            ),
            examplePhrases = listOf("previous song", "last track")
        ),
        VoiceCommandDefinition(
            id = "volume_up",
            command = VoiceCommand.VolumeUp,
            title = "Volume Up",
            description = "Increases Android media volume by one step.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "volume up", "turn up volume", "turn up the volume", "turn volume up",
                "increase volume", "raise volume", "louder"
            ),
            examplePhrases = listOf("volume up", "louder")
        ),
        VoiceCommandDefinition(
            id = "volume_down",
            command = VoiceCommand.VolumeDown,
            title = "Volume Down",
            description = "Decreases Android media volume by one step.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "volume down", "turn down volume", "turn down the volume", "turn volume down",
                "decrease volume", "lower volume", "quieter"
            ),
            examplePhrases = listOf("volume down", "quieter")
        ),
        VoiceCommandDefinition(
            id = "mute",
            command = VoiceCommand.Mute,
            title = "Mute",
            description = "Mutes media audio silently (skips TTS reply).",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "mute", "mute volume", "mute audio", "mute sound", "mute music", "silence"
            ),
            examplePhrases = listOf("mute", "silence")
        ),
        VoiceCommandDefinition(
            id = "unmute",
            command = VoiceCommand.Unmute,
            title = "Unmute",
            description = "Restores Android media audio volume.",
            category = VoiceCommandCategory.MEDIA_VOLUME,
            defaultPhrases = listOf(
                "unmute", "unmute volume", "unmute audio", "unmute sound", "unmute music"
            ),
            examplePhrases = listOf("unmute", "unmute audio")
        ),

        // NAVIGATION
        VoiceCommandDefinition(
            id = "go_home",
            command = VoiceCommand.GoHome,
            title = "Go Home",
            description = "Returns to the AutoDeck home screen.",
            category = VoiceCommandCategory.NAVIGATION,
            defaultPhrases = listOf(
                "go home", "home", "go to home", "go to home screen",
                "home screen", "back to home", "return home"
            ),
            examplePhrases = listOf("go home", "home screen")
        ),
        VoiceCommandDefinition(
            id = "open_ambient_mode",
            command = VoiceCommand.OpenAmbientMode,
            title = "Open Screensaver / Ambient Mode",
            description = "Enters AutoDeck Ambient Mode / Screensaver.",
            category = VoiceCommandCategory.NAVIGATION,
            defaultPhrases = listOf(
                "open ambient mode", "enter ambient mode", "start ambient mode",
                "enable ambient mode", "ambient mode", "open screensaver"
            ),
            examplePhrases = listOf("open screensaver", "ambient mode")
        ),
        VoiceCommandDefinition(
            id = "exit_ambient_mode",
            command = VoiceCommand.ExitAmbientMode,
            title = "Exit Screensaver / Ambient Mode",
            description = "Exits Ambient Mode back to AutoDeck.",
            category = VoiceCommandCategory.NAVIGATION,
            defaultPhrases = listOf(
                "exit ambient mode", "close ambient mode", "leave ambient mode",
                "stop ambient mode", "disable ambient mode", "exit screensaver"
            ),
            examplePhrases = listOf("exit screensaver", "exit ambient mode")
        ),
        VoiceCommandDefinition(
            id = "open_app_drawer",
            command = VoiceCommand.OpenAppDrawer,
            title = "Open App Drawer",
            description = "Opens the installed app drawer.",
            category = VoiceCommandCategory.NAVIGATION,
            defaultPhrases = listOf(
                "open app drawer", "show app drawer", "app drawer", "open drawer"
            ),
            examplePhrases = listOf("open app drawer", "app drawer")
        ),

        // ASSISTANT
        VoiceCommandDefinition(
            id = "exit_voice_assistant",
            command = VoiceCommand.ExitVoiceAssistant,
            title = "Exit Voice Assistant",
            description = "Dismisses the listening overlay without running an action.",
            category = VoiceCommandCategory.ASSISTANT,
            defaultPhrases = listOf(
                "exit voice assistant", "close voice assistant", "stop voice assistant",
                "cancel voice assistant", "dismiss voice assistant", "exit assistant",
                "close assistant", "stop listening", "cancel", "never mind", "nevermind"
            ),
            examplePhrases = listOf("cancel", "stop listening")
        )
    )

    val byId: Map<String, VoiceCommandDefinition> = allDefinitions.associateBy { it.id }

    fun idFor(command: VoiceCommand): String? = when (command) {
        VoiceCommand.OpenMaps -> "open_maps"
        VoiceCommand.OpenAndroidAuto -> "open_android_auto"
        VoiceCommand.OpenPhone -> "open_phone"
        VoiceCommand.OpenRadio -> "open_radio"
        VoiceCommand.OpenMusic -> "open_music"
        VoiceCommand.OpenYouTube -> "open_youtube"
        VoiceCommand.OpenSettings -> "open_settings"
        VoiceCommand.OpenAutoDeckSettings -> "open_autodeck_settings"
        VoiceCommand.OpenApplications -> "open_applications"
        VoiceCommand.OpenBluetooth -> "open_bluetooth"
        VoiceCommand.OpenVideoPlayer -> "open_video_player"
        VoiceCommand.OpenDriveMode -> "open_drive_mode"
        VoiceCommand.OpenVehicleCare -> "open_vehicle_care"
        VoiceCommand.CheckDocumentExpiry -> "check_document_expiry"
        VoiceCommand.ReadVehicleReminders -> "read_vehicle_reminders"
        VoiceCommand.OpenConnectivity -> "open_connectivity"
        VoiceCommand.OpenParkingCentre -> "open_parking_centre"
        VoiceCommand.OpenWidgetDashboard -> "open_widget_dashboard"
        VoiceCommand.OpenKnowledgeCentre -> "open_knowledge_centre"
        VoiceCommand.PlayMusic -> "play_music"
        VoiceCommand.PauseMusic -> "pause_music"
        VoiceCommand.NextSong -> "next_song"
        VoiceCommand.PreviousSong -> "previous_song"
        VoiceCommand.VolumeUp -> "volume_up"
        VoiceCommand.VolumeDown -> "volume_down"
        VoiceCommand.Mute -> "mute"
        VoiceCommand.Unmute -> "unmute"
        VoiceCommand.GoHome -> "go_home"
        VoiceCommand.OpenAmbientMode -> "open_ambient_mode"
        VoiceCommand.ExitAmbientMode -> "exit_ambient_mode"
        VoiceCommand.OpenAppDrawer -> "open_app_drawer"
        VoiceCommand.ExitVoiceAssistant -> "exit_voice_assistant"
        is VoiceCommand.OpenAppByName -> null
    }
}

sealed interface VoiceCommandTestResult {
    data object Empty : VoiceCommandTestResult
    data class Matched(
        val input: String,
        val command: VoiceCommand,
        val matchedViaCustomPhrase: Boolean,
        val requiresSafetyConfirmation: Boolean
    ) : VoiceCommandTestResult
    data class Disabled(
        val input: String,
        val command: VoiceCommand
    ) : VoiceCommandTestResult
    data class Unrecognized(
        val input: String
    ) : VoiceCommandTestResult
}

object VoiceCommandTestEvaluator {
    fun evaluateDryRun(
        rawPhrase: String,
        config: VoiceCommandCustomizerConfig,
        languageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG
    ): VoiceCommandTestResult {
        val trimmed = rawPhrase.trim()
        if (trimmed.isEmpty()) return VoiceCommandTestResult.Empty
        val normalized = VoiceCommandParser.normalize(trimmed)
        val viaCustom = config.findCommandForCustomPhrase(normalized) != null
        return when (
            val parsed = VoiceCommandParser.parse(
                candidates = listOf(trimmed),
                confidences = null,
                languageTag = languageTag,
                customizerConfig = config
            )
        ) {
            is VoiceParseResult.Matched -> VoiceCommandTestResult.Matched(
                input = trimmed,
                command = parsed.command,
                matchedViaCustomPhrase = viaCustom,
                requiresSafetyConfirmation = parsed.isSafetyConfirmation
            )
            is VoiceParseResult.Disabled -> VoiceCommandTestResult.Disabled(
                input = trimmed,
                command = parsed.command
            )
            is VoiceParseResult.Uncertain,
            is VoiceParseResult.Unrecognized -> VoiceCommandTestResult.Unrecognized(trimmed)
        }
    }
}
