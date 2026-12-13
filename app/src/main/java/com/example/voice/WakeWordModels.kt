package com.example.voice

/**
 * State & metadata models for AutoDeck's 100% offline Vosk "Creta" wake-word subsystem.
 */
data class VoskModelInfo(
    val isInstalled: Boolean = false,
    val displayName: String = "",
    val modelDirPath: String = "",
    val sizeBytes: Long = 0L,
    val statusDetail: String = "No offline Vosk model imported yet."
) {
    val sizeMegabytesLabel: String
        get() {
            if (sizeBytes <= 0L) return ""
            val mb = sizeBytes / (1024.0 * 1024.0)
            return if (mb >= 10.0) {
                "${mb.toInt()} MB"
            } else {
                String.format(java.util.Locale.US, "%.1f MB", mb)
            }
        }
}

sealed interface VoskModelImportResult {
    data class Success(val info: VoskModelInfo) : VoskModelImportResult
    data class Error(val reason: String) : VoskModelImportResult
}

enum class WakeWordEngineStatus {
    OFF,
    MISSING_PERMISSION,
    MISSING_MODEL,
    LOADING_MODEL,
    LISTENING_FOR_WAKE_WORD,
    PAUSED_FOR_EXCLUSIVE_MIC,
    CAPTURING_COMMAND,
    TESTING_WAKE_WORD,
    ERROR
}

data class WakeWordUiState(
    val status: WakeWordEngineStatus = WakeWordEngineStatus.OFF,
    val statusMessage: String = "Wake word is turned off.",
    val wakeWordDisplay: String = CretaWakeWordMatcher.WAKE_WORD_DISPLAY,
    val modelInfo: VoskModelInfo = VoskModelInfo(),
    val isImportingModel: Boolean = false,
    val importProgressPercent: Int = 0,
    val liveAudioLevel: Float = 0f,
    val isTestingMic: Boolean = false,
    val micTestMessage: String = "",
    val isTestingWakeWord: Boolean = false,
    val wakeWordTestResult: String = "",
    val hasNotificationPermission: Boolean = true
) {
    val isActivelyArmed: Boolean
        get() = status == WakeWordEngineStatus.LISTENING_FOR_WAKE_WORD ||
            status == WakeWordEngineStatus.CAPTURING_COMMAND
}

/**
 * Events emitted by [WakeWordForegroundService] / [VoskWakeWordEngine] to [InfotainmentViewModel].
 */
sealed interface WakeWordEvent {
    data class WakeWordDetected(val matchedPhrase: String) : WakeWordEvent
    data class CommandListeningStarted(val wakeTriggered: Boolean) : WakeWordEvent
    data class CommandPartialResult(val partialText: String) : WakeWordEvent
    data class CommandRmsUpdated(val rmsDb: Float) : WakeWordEvent
    data class CommandFinalResult(
        val transcript: String,
        val wakeTriggered: Boolean
    ) : WakeWordEvent
    data class CommandTimeout(val wakeTriggered: Boolean) : WakeWordEvent
    data class WakeWordTestDetected(val matchedPhrase: String) : WakeWordEvent
    data class EngineError(val message: String) : WakeWordEvent
}
