package com.example.voice

import java.util.Locale

/**
 * Supported offline voice command language definition.
 *
 * English variants are enabled now, while [baseLanguageCode] keeps the grammar registry
 * extensible for additional languages in future updates without redesigning settings or UI.
 */
data class VoiceLanguageOption(
    val bcp47Tag: String,
    val baseLanguageCode: String,
    val displayName: String,
    val shortLabel: String
)

object VoiceLanguageRegistry {
    const val DEFAULT_LANGUAGE_TAG = "en-US"

    val supportedLanguages: List<VoiceLanguageOption> = listOf(
        VoiceLanguageOption(
            bcp47Tag = "en-US",
            baseLanguageCode = "en",
            displayName = "English (US)",
            shortLabel = "English (US)"
        ),
        VoiceLanguageOption(
            bcp47Tag = "en-IN",
            baseLanguageCode = "en",
            displayName = "English (India)",
            shortLabel = "English (IN)"
        ),
        VoiceLanguageOption(
            bcp47Tag = "en-GB",
            baseLanguageCode = "en",
            displayName = "English (UK)",
            shortLabel = "English (UK)"
        )
    )

    fun resolve(tag: String?): VoiceLanguageOption {
        val normalized = normalizeTag(tag)
        return supportedLanguages.firstOrNull { normalizeTag(it.bcp47Tag) == normalized }
            ?: supportedLanguages.first()
    }

    fun normalizeTag(tag: String?): String =
        tag.orEmpty().trim().replace('_', '-').lowercase(Locale.ROOT)
}

/**
 * All supported offline AutoDeck launcher voice commands.
 */
sealed interface VoiceCommand {
    val canonicalLabel: String
    val requiresSafetyConfirmation: Boolean get() = false

    // APPLICATIONS
    data object OpenMaps : VoiceCommand {
        override val canonicalLabel = "Open Maps"
    }
    data object OpenAndroidAuto : VoiceCommand {
        override val canonicalLabel = "Open Android Auto"
    }
    data object OpenPhone : VoiceCommand {
        override val canonicalLabel = "Open Phone"
    }
    data object OpenRadio : VoiceCommand {
        override val canonicalLabel = "Open Radio"
    }
    data object OpenMusic : VoiceCommand {
        override val canonicalLabel = "Open Music"
    }
    data object OpenYouTube : VoiceCommand {
        override val canonicalLabel = "Open YouTube"
        override val requiresSafetyConfirmation = true
    }
    data object OpenSettings : VoiceCommand {
        override val canonicalLabel = "Open Settings"
    }
    data object OpenAutoDeckSettings : VoiceCommand {
        override val canonicalLabel = "Open AutoDeck Settings"
    }
    data object OpenApplications : VoiceCommand {
        override val canonicalLabel = "Open Applications"
    }
    data object OpenBluetooth : VoiceCommand {
        override val canonicalLabel = "Open Bluetooth"
    }
    data object OpenVideoPlayer : VoiceCommand {
        override val canonicalLabel = "Open Video Player"
    }
    data object OpenDriveMode : VoiceCommand {
        override val canonicalLabel = "Open Drive Mode"
    }
    data object OpenVehicleCare : VoiceCommand {
        override val canonicalLabel = "Open Vehicle Care"
    }
    data object CheckDocumentExpiry : VoiceCommand {
        override val canonicalLabel = "Check Document Expiry"
    }
    data object ReadVehicleReminders : VoiceCommand {
        override val canonicalLabel = "Read Vehicle Reminders"
    }
    data object OpenConnectivity : VoiceCommand {
        override val canonicalLabel = "Open Connectivity Settings"
    }
    data object OpenParkingCentre : VoiceCommand {
        override val canonicalLabel = "Open Parking Centre"
    }
    data object OpenWidgetDashboard : VoiceCommand {
        override val canonicalLabel = "Open Widget Dashboard"
    }
    data object OpenKnowledgeCentre : VoiceCommand {
        override val canonicalLabel = "Open Knowledge Centre"
    }
    data class OpenAppByName(val spokenAppName: String) : VoiceCommand {
        override val canonicalLabel = "Open $spokenAppName"
    }

    // MUSIC
    data object PlayMusic : VoiceCommand {
        override val canonicalLabel = "Play Music"
    }
    data object PauseMusic : VoiceCommand {
        override val canonicalLabel = "Pause Music"
    }
    data object NextSong : VoiceCommand {
        override val canonicalLabel = "Next Song"
    }
    data object PreviousSong : VoiceCommand {
        override val canonicalLabel = "Previous Song"
    }

    // VOLUME
    data object VolumeUp : VoiceCommand {
        override val canonicalLabel = "Volume Up"
    }
    data object VolumeDown : VoiceCommand {
        override val canonicalLabel = "Volume Down"
    }
    data object Mute : VoiceCommand {
        override val canonicalLabel = "Mute"
    }
    data object Unmute : VoiceCommand {
        override val canonicalLabel = "Unmute"
    }

    // NAVIGATION
    data object GoHome : VoiceCommand {
        override val canonicalLabel = "Go Home"
    }
    data object OpenAmbientMode : VoiceCommand {
        override val canonicalLabel = "Open Ambient Mode"
    }
    data object ExitAmbientMode : VoiceCommand {
        override val canonicalLabel = "Exit Ambient Mode"
    }
    data object OpenAppDrawer : VoiceCommand {
        override val canonicalLabel = "Open App Drawer"
    }
    data object ExitVoiceAssistant : VoiceCommand {
        override val canonicalLabel = "Exit Voice Assistant"
    }
}

sealed interface VoiceParseResult {
    data class Matched(
        val command: VoiceCommand,
        val transcript: String,
        val confidence: Float,
        val requiresConfirmation: Boolean,
        val isSafetyConfirmation: Boolean
    ) : VoiceParseResult

    data class Disabled(
        val command: VoiceCommand,
        val bestTranscript: String
    ) : VoiceParseResult

    data class Uncertain(
        val bestTranscript: String,
        val confidence: Float
    ) : VoiceParseResult

    data class Unrecognized(
        val bestTranscript: String
    ) : VoiceParseResult
}

enum class OfflineRecognitionStatus {
    CHECKING,
    READY_ON_DEVICE,
    READY_OFFLINE_PREFERRED,
    LANGUAGE_PACK_MISSING,
    ENGINE_UNAVAILABLE
}

data class OfflineVoiceAvailability(
    val status: OfflineRecognitionStatus = OfflineRecognitionStatus.CHECKING,
    val hasMicPermission: Boolean = false,
    val selectedLanguageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG,
    val installedOfflineLanguages: List<String> = emptyList(),
    val statusMessage: String = "",
    val canListenOffline: Boolean = false
)

sealed interface VoiceSessionState {
    data object Idle : VoiceSessionState

    data class Listening(
        val partialTranscript: String = "",
        val rmsDb: Float = 0f,
        val isTestMode: Boolean = false,
        val isWakeWordTriggered: Boolean = false
    ) : VoiceSessionState

    data class Processing(
        val transcript: String = "",
        val isTestMode: Boolean = false
    ) : VoiceSessionState

    data class NeedsConfirmation(
        val command: VoiceCommand,
        val recognizedTranscript: String,
        val title: String,
        val message: String,
        val isSafetyWarning: Boolean
    ) : VoiceSessionState

    data class Success(
        val recognizedTranscript: String,
        val confirmationMessage: String,
        val isTestMode: Boolean = false
    ) : VoiceSessionState

    data class Failure(
        val recognizedTranscript: String? = null,
        val title: String,
        val detailMessage: String,
        val showVoiceSettingsAction: Boolean = false,
        val showRetryAction: Boolean = true,
        val isTestMode: Boolean = false
    ) : VoiceSessionState
}
