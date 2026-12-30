package com.example.ui.dashboard

import com.example.media.MediaUiState
import com.example.music.MusicSourceOrigin
import com.example.music.UsbMusicPlaybackState

/**
 * Unifies external [MediaSessionBridge] state (Bluetooth A2DP / Android Auto / companion apps)
 * and native [UsbMusicPlaybackState] (internal / USB / demo audio) so the Home primary media
 * widget always reflects the actual active playback source without fabricating metadata.
 */
object HomeMediaSourceResolver {

    /**
     * Returns true when native AutoDeck USB/Internal/Demo playback should own the Home
     * live media card and its transport controls.
     */
    fun isNativeUsbSourceActive(
        externalMedia: MediaUiState,
        usbPlayback: UsbMusicPlaybackState
    ): Boolean {
        val usbHasTrack = usbPlayback.currentTrack != null
        if (!usbHasTrack) return false
        if (usbPlayback.isPlaying) return true
        if (externalMedia.isPlaying) return false
        // Neither is actively playing: prefer USB when external has no live track metadata
        val externalHasTrack = externalMedia.isActiveSession || externalMedia.trackTitle.isNotBlank()
        return !externalHasTrack
    }

    fun resolveEffectiveMediaState(
        externalMedia: MediaUiState,
        usbPlayback: UsbMusicPlaybackState
    ): MediaUiState {
        if (!isNativeUsbSourceActive(externalMedia, usbPlayback)) {
            return externalMedia
        }
        val track = usbPlayback.currentTrack ?: return externalMedia
        val sourceLabel = when (track.origin) {
            MusicSourceOrigin.USB_DRIVE -> "USB Music"
            MusicSourceOrigin.INTERNAL_STORAGE -> "Local Music"
            MusicSourceOrigin.SINGLE_FILE -> "Local File"
            MusicSourceOrigin.DEMO_TEST -> "Demo Music"
        }
        return MediaUiState(
            isActiveSession = true,
            isPlaying = usbPlayback.isPlaying,
            trackTitle = track.title,
            artistName = track.artist,
            albumName = track.album,
            activeAppLabel = sourceLabel,
            albumArt = usbPlayback.currentArtwork,
            positionMs = usbPlayback.positionMs,
            durationMs = usbPlayback.durationMs.takeIf { it > 0L } ?: track.durationMs,
            hasNotificationAccess = externalMedia.hasNotificationAccess
        )
    }
}
