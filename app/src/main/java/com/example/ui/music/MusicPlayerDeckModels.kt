package com.example.ui.music

import android.graphics.Bitmap
import com.example.connectivity.BluetoothConnectivityState
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaRepeatMode
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.MusicSourceOrigin
import com.example.music.UsbMusicPlaybackState

/**
 * Selects which audio deck the Now Playing console is currently presenting and controlling.
 */
enum class MusicDeckMode {
    LIBRARY,
    BLUETOOTH
}

/**
 * Specific active playback source shown by the OEM Playback Source Indicator.
 */
enum class PlaybackSourceKind {
    USB,
    LOCAL,
    BLUETOOTH,
    ANDROID_AUTO,
    APPLE_CARPLAY,
    DEMO,
    NONE
}

/**
 * Unified, immutable presentation snapshot for the redesigned OEM Music Player deck,
 * covering Local music, USB drives, and Bluetooth A2DP / Android Auto / Apple CarPlay streams.
 */
data class NowPlayingDeckPresentation(
    val deckMode: MusicDeckMode,
    val sourceKind: PlaybackSourceKind,
    val sourceBadgeLabel: String,
    val sourceDetailLabel: String,
    val isDemoTrack: Boolean,
    val hasActiveTrack: Boolean,
    val isBluetoothDisconnected: Boolean,
    val title: String,
    val artist: String,
    val album: String,
    val formatTag: String,
    val artwork: Bitmap?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val canSeek: Boolean,
    val shuffleEnabled: Boolean,
    val repeatMode: MediaRepeatMode,
    val canFavourite: Boolean,
    val isFavourite: Boolean
)

fun resolveFormatTag(mimeType: String, displayName: String): String {
    val ext = displayName.substringAfterLast('.', "").uppercase()
    if (ext in setOf("FLAC", "WAV", "MP3", "AAC", "M4A", "OGG", "OPUS", "ALAC")) {
        return ext
    }
    return when {
        mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        mimeType.contains("wav", ignoreCase = true) -> "WAV"
        mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
        mimeType.contains("aac", ignoreCase = true) -> "AAC"
        mimeType.contains("mp4", ignoreCase = true) -> "M4A"
        mimeType.contains("ogg", ignoreCase = true) -> "OGG"
        mimeType.contains("opus", ignoreCase = true) -> "OPUS"
        else -> ""
    }
}

fun resolveNowPlayingPresentation(
    deckMode: MusicDeckMode,
    playback: UsbMusicPlaybackState,
    isFavourite: Boolean,
    btState: BluetoothConnectivityState,
    externalMediaState: MediaUiState,
    usbPillLabel: String,
    localPillLabel: String,
    btPillLabel: String,
    demoPillLabel: String,
    readyPillLabel: String,
    noTrackTitle: String,
    selectSongHint: String,
    unknownAlbumLabel: String,
    btStreamAlbumLabel: String,
    btConnectedWaitingLabel: String,
    btDisconnectedTitle: String,
    btDisconnectedHint: String,
    androidAutoLabel: String,
    appleCarPlayLabel: String
): NowPlayingDeckPresentation {
    if (deckMode == MusicDeckMode.BLUETOOTH) {
        val extType = MediaSessionBridge.classifyExternalAudioSource(
            mediaState = externalMediaState,
            isBluetoothA2dpActive = btState.isA2dpActive,
            isBluetoothConnected = btState.connectedDevice != null
        )
        val hasAudioSource = extType != ExternalAudioSourceType.NONE
        val showLiveTrack = hasAudioSource && externalMediaState.isActiveSession && externalMediaState.hasTrackMetadata
        val deviceName = btState.connectedDevice?.displayName
            ?: externalMediaState.activeAppLabel

        val (sourceKind, badge) = when (extType) {
            ExternalAudioSourceType.ANDROID_AUTO -> PlaybackSourceKind.ANDROID_AUTO to androidAutoLabel
            ExternalAudioSourceType.APPLE_CARPLAY -> PlaybackSourceKind.APPLE_CARPLAY to appleCarPlayLabel
            ExternalAudioSourceType.BLUETOOTH_AUDIO -> PlaybackSourceKind.BLUETOOTH to btPillLabel
            ExternalAudioSourceType.NONE -> PlaybackSourceKind.NONE to btPillLabel
        }

        val detail = when (extType) {
            ExternalAudioSourceType.ANDROID_AUTO ->
                externalMediaState.activeAppLabel.ifBlank { androidAutoLabel }
            ExternalAudioSourceType.APPLE_CARPLAY ->
                externalMediaState.activeAppLabel.ifBlank { appleCarPlayLabel }
            ExternalAudioSourceType.BLUETOOTH_AUDIO ->
                deviceName.ifBlank { btPillLabel }
            ExternalAudioSourceType.NONE -> ""
        }

        return NowPlayingDeckPresentation(
            deckMode = MusicDeckMode.BLUETOOTH,
            sourceKind = sourceKind,
            sourceBadgeLabel = badge,
            sourceDetailLabel = detail,
            isDemoTrack = false,
            hasActiveTrack = showLiveTrack,
            isBluetoothDisconnected = !hasAudioSource,
            title = when {
                showLiveTrack -> externalMediaState.trackTitle.ifBlank { btConnectedWaitingLabel }
                hasAudioSource -> deviceName.ifBlank { btPillLabel }
                else -> btDisconnectedTitle
            },
            artist = when {
                showLiveTrack -> externalMediaState.artistName.ifBlank {
                    externalMediaState.activeAppLabel.ifBlank { btPillLabel }
                }
                hasAudioSource -> btConnectedWaitingLabel
                else -> btDisconnectedHint
            },
            album = when {
                showLiveTrack -> externalMediaState.albumName.ifBlank {
                    externalMediaState.activeAppLabel.ifBlank { btStreamAlbumLabel }
                }
                hasAudioSource -> btStreamAlbumLabel
                else -> ""
            },
            formatTag = if (hasAudioSource) "A2DP" else "",
            artwork = if (hasAudioSource) externalMediaState.albumArt else null,
            isPlaying = hasAudioSource && externalMediaState.isActiveSession && externalMediaState.isPlaying,
            positionMs = if (hasAudioSource) externalMediaState.positionMs else 0L,
            durationMs = if (hasAudioSource) externalMediaState.durationMs else 0L,
            canSeek = hasAudioSource && externalMediaState.isActiveSession && externalMediaState.durationMs > 0L,
            shuffleEnabled = externalMediaState.shuffleEnabled,
            repeatMode = externalMediaState.repeatMode,
            canFavourite = false,
            isFavourite = false
        )
    }

    val track = playback.currentTrack
    if (track == null) {
        return NowPlayingDeckPresentation(
            deckMode = MusicDeckMode.LIBRARY,
            sourceKind = PlaybackSourceKind.NONE,
            sourceBadgeLabel = readyPillLabel,
            sourceDetailLabel = "",
            isDemoTrack = false,
            hasActiveTrack = false,
            isBluetoothDisconnected = false,
            title = noTrackTitle,
            artist = selectSongHint,
            album = "",
            formatTag = "",
            artwork = null,
            isPlaying = false,
            positionMs = 0L,
            durationMs = 0L,
            canSeek = false,
            shuffleEnabled = playback.shuffleEnabled,
            repeatMode = playback.repeatMode,
            canFavourite = false,
            isFavourite = false
        )
    }

    val (sourceKind, badgeLabel) = when {
        track.isDemoTrack -> PlaybackSourceKind.DEMO to demoPillLabel
        track.origin == MusicSourceOrigin.INTERNAL_STORAGE ||
            track.origin == MusicSourceOrigin.SINGLE_FILE -> PlaybackSourceKind.LOCAL to localPillLabel
        else -> PlaybackSourceKind.USB to usbPillLabel
    }

    return NowPlayingDeckPresentation(
        deckMode = MusicDeckMode.LIBRARY,
        sourceKind = sourceKind,
        sourceBadgeLabel = badgeLabel,
        sourceDetailLabel = track.folderName,
        isDemoTrack = track.isDemoTrack,
        hasActiveTrack = true,
        isBluetoothDisconnected = false,
        title = track.title,
        artist = track.artist,
        album = track.album.ifBlank { unknownAlbumLabel },
        formatTag = resolveFormatTag(track.mimeType, track.displayName),
        artwork = playback.currentArtwork,
        isPlaying = playback.isPlaying,
        positionMs = playback.positionMs,
        durationMs = playback.durationMs,
        canSeek = playback.durationMs > 0L,
        shuffleEnabled = playback.shuffleEnabled,
        repeatMode = playback.repeatMode,
        canFavourite = true,
        isFavourite = isFavourite
    )
}
