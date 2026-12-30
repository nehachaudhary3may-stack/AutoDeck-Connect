package com.example.ui.media

import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState

/**
 * Automatic layout selection modes for AutoDeck Universal Media Centre.
 * Always selected automatically from the active projection/audio stack — users never need
 * to pick a mode manually.
 */
enum class InterfaceAdaptationMode(
    val key: String,
    val badgeLabel: String,
    val title: String,
    val description: String
) {
    /** Mode A — Android Auto owns projection/display; AutoDeck never draws over projected UI. */
    ANDROID_AUTO_CONNECTED(
        key = "mode_a_android_auto",
        badgeLabel = "Mode A • Android Auto",
        title = "Android Auto Connected",
        description = "Respecting Android Auto display ownership. Playback controls mirror the active MediaSession without drawing over the projected interface."
    ),

    /** Mode B — Compatible CarPlay receiver bridge detected (e.g., ZLink / TLink / Carlink / AutoKit). */
    APPLE_CARPLAY_CONNECTED(
        key = "mode_b_carplay_bridge",
        badgeLabel = "Mode B • CarPlay Bridge",
        title = "CarPlay Bridge Detected",
        description = "CarPlay-inspired layout active for the detected receiver bridge. This is not native Apple CarPlay certification."
    ),

    /** Mode C — Default AutoDeck Liquid Glass Media Centre when no projection controls display. */
    NATIVE_AUTODECK(
        key = "mode_c_native",
        badgeLabel = "Mode C • AutoDeck Glass",
        title = "Native AutoDeck Liquid Glass",
        description = "Full translucent Liquid Glass head-unit media centre."
    )
}

object UniversalMediaAdaptation {

    /**
     * Automatically resolves Mode A, B, or C from live MediaSession & Bluetooth signals.
     */
    fun resolveMode(
        externalMedia: MediaUiState,
        isBluetoothA2dpActive: Boolean = false,
        isBluetoothConnected: Boolean = false
    ): InterfaceAdaptationMode {
        val detected = MediaSessionBridge.classifyExternalAudioSource(
            mediaState = externalMedia,
            isBluetoothA2dpActive = isBluetoothA2dpActive,
            isBluetoothConnected = isBluetoothConnected
        )
        return when (detected) {
            ExternalAudioSourceType.ANDROID_AUTO -> InterfaceAdaptationMode.ANDROID_AUTO_CONNECTED
            ExternalAudioSourceType.APPLE_CARPLAY -> InterfaceAdaptationMode.APPLE_CARPLAY_CONNECTED
            ExternalAudioSourceType.BLUETOOTH_AUDIO,
            ExternalAudioSourceType.NONE -> InterfaceAdaptationMode.NATIVE_AUTODECK
        }
    }
}
