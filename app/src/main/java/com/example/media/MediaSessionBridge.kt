package com.example.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MediaRepeatMode {
    OFF,
    ALL,
    ONE
}

/**
 * Classifies an active external audio source exposed by Android's MediaSession / Bluetooth stack.
 */
enum class ExternalAudioSourceType {
    NONE,
    BLUETOOTH_AUDIO,
    ANDROID_AUTO,
    APPLE_CARPLAY
}

data class MediaUiState(
    val hasNotificationAccess: Boolean = false,
    val isActiveSession: Boolean = false,
    val trackTitle: String = "",
    val artistName: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: MediaRepeatMode = MediaRepeatMode.OFF,
    val activePackageName: String = "",
    val activeAppLabel: String = ""
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val hasTrackMetadata: Boolean
        get() = trackTitle.isNotBlank() || artistName.isNotBlank()
}

/**
 * Connects to Android's system MediaSessionManager to observe and control whichever media app
 * is currently active on the head unit, with hardware AudioManager media-key fallback.
 */
class MediaSessionBridge(private val context: Context) {

    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val listenerComponent =
        ComponentName(context, AutoDeckNotificationListenerService::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeController: MediaController? = null
    private var isListening = false
    private var lastPlaybackState: PlaybackState? = null

    private val _state = MutableStateFlow(MediaUiState())
    val state: StateFlow<MediaUiState> = _state.asStateFlow()

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            lastPlaybackState = state
            publishFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishFromController(activeController)
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    fun start() {
        val granted = hasNotificationListenerAccess()
        _state.value = _state.value.copy(hasNotificationAccess = granted)
        if (!granted || mediaSessionManager == null) {
            detachController()
            return
        }
        if (!isListening) {
            try {
                mediaSessionManager.addOnActiveSessionsChangedListener(
                    sessionsChangedListener,
                    listenerComponent,
                    mainHandler
                )
                isListening = true
            } catch (_: SecurityException) {
                _state.value = _state.value.copy(hasNotificationAccess = false)
                return
            }
        }
        refreshSessions()
    }

    fun stop() {
        if (isListening && mediaSessionManager != null) {
            runCatching {
                mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            }
            isListening = false
        }
        detachController()
    }

    fun refreshSessions() {
        val granted = hasNotificationListenerAccess()
        _state.value = _state.value.copy(hasNotificationAccess = granted)
        if (!granted || mediaSessionManager == null) {
            detachController()
            return
        }
        try {
            val controllers = mediaSessionManager.getActiveSessions(listenerComponent)
            bindBestController(controllers)
        } catch (_: SecurityException) {
            _state.value = _state.value.copy(hasNotificationAccess = false)
            detachController()
        }
    }

    /** Advances estimated playback position smoothly while a track is playing. */
    fun tickPosition() {
        val current = _state.value
        val pb = lastPlaybackState ?: return
        if (!current.isPlaying || current.durationMs <= 0L) return
        val elapsedSinceUpdate = (SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime)
            .coerceAtLeast(0L)
        val estimated = (pb.position + (elapsedSinceUpdate * pb.playbackSpeed).toLong())
            .coerceIn(0L, current.durationMs)
        if (estimated != current.positionMs) {
            _state.value = current.copy(positionMs = estimated)
        }
    }

    fun playPause() {
        val controller = activeController
        if (controller != null) {
            val isCurrentlyPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (isCurrentlyPlaying) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun play() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.play()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
    }

    fun pause() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.pause()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        }
    }

    fun next() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun previous() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = activeController ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        controller.transportControls.seekTo(clamped)
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun toggleShuffle() {
        val controller = activeController
        val nextShuffle = !_state.value.shuffleEnabled
        val customAction = controller?.playbackState?.customActions?.firstOrNull {
            it.action.contains("shuffle", ignoreCase = true) ||
                it.name.toString().contains("shuffle", ignoreCase = true)
        }
        if (controller != null && customAction != null) {
            controller.transportControls.sendCustomAction(customAction, null)
        }
        _state.value = _state.value.copy(shuffleEnabled = nextShuffle)
    }

    fun cycleRepeat() {
        val controller = activeController
        val nextMode = when (_state.value.repeatMode) {
            MediaRepeatMode.OFF -> MediaRepeatMode.ALL
            MediaRepeatMode.ALL -> MediaRepeatMode.ONE
            MediaRepeatMode.ONE -> MediaRepeatMode.OFF
        }
        val customAction = controller?.playbackState?.customActions?.firstOrNull {
            it.action.contains("repeat", ignoreCase = true) ||
                it.name.toString().contains("repeat", ignoreCase = true)
        }
        if (controller != null && customAction != null) {
            controller.transportControls.sendCustomAction(customAction, null)
        }
        _state.value = _state.value.copy(repeatMode = nextMode)
    }

    fun hasNotificationListenerAccess(): Boolean {
        return try {
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        } catch (_: Throwable) {
            false
        }
    }

    private fun bindBestController(controllers: List<MediaController>) {
        // Never treat AutoDeck's own native USB Music MediaSession as an external Bluetooth/AA/CarPlay source
        val externalControllers = controllers.filter { it.packageName != context.packageName }
        val chosen = externalControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: externalControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED ||
                it.playbackState?.state == PlaybackState.STATE_BUFFERING
        } ?: externalControllers.firstOrNull()

        if (chosen?.sessionToken == activeController?.sessionToken && chosen != null) {
            publishFromController(chosen)
            return
        }

        detachController()
        activeController = chosen
        chosen?.registerCallback(controllerCallback, mainHandler)
        publishFromController(chosen)
    }

    private fun detachController() {
        activeController?.let { controller ->
            runCatching { controller.unregisterCallback(controllerCallback) }
        }
        activeController = null
        lastPlaybackState = null
    }

    private fun publishFromController(controller: MediaController?) {
        val granted = hasNotificationListenerAccess()
        if (controller == null) {
            _state.value = MediaUiState(
                hasNotificationAccess = granted,
                shuffleEnabled = _state.value.shuffleEnabled,
                repeatMode = _state.value.repeatMode
            )
            return
        }

        val metadata = controller.metadata
        val playbackState = controller.playbackState
        lastPlaybackState = playbackState

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val rawPosition = playbackState?.position?.coerceAtLeast(0L) ?: 0L
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING ||
            playbackState?.state == PlaybackState.STATE_BUFFERING

        val pkg = controller.packageName ?: ""
        val appLabel = resolveAppLabel(pkg)

        _state.value = MediaUiState(
            hasNotificationAccess = granted,
            isActiveSession = true,
            trackTitle = title,
            artistName = artist,
            albumArt = art,
            isPlaying = isPlaying,
            positionMs = rawPosition.coerceAtMost(duration.takeIf { it > 0L } ?: Long.MAX_VALUE),
            durationMs = duration,
            shuffleEnabled = _state.value.shuffleEnabled,
            repeatMode = _state.value.repeatMode,
            activePackageName = pkg,
            activeAppLabel = appLabel
        )
    }

    private fun resolveAppLabel(packageName: String): String {
        if (packageName.isBlank()) return ""
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Throwable) {
            packageName
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val manager = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        runCatching {
            manager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            manager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    companion object {
        private val ANDROID_AUTO_TOKENS = listOf(
            "com.google.android.projection.gearhead",
            "android.auto",
            "gearhead",
            "hur.headunit"
        )

        private val APPLE_CARPLAY_TOKENS = listOf(
            "carplay",
            "zlink",
            "tlink",
            "carlink",
            "autokit",
            "carbit",
            "speedplay",
            "suding",
            "cp2",
            "qlink"
        )

        private val BLUETOOTH_AUDIO_PACKAGE_TOKENS = listOf(
            "com.android.bluetooth",
            "bluetooth",
            "avrcp",
            "a2dp",
            "com.syu.bt",
            "com.tw.bt",
            "com.qf.bt",
            "com.ts.bt",
            "com.xyauto.bt",
            "com.nwd.bt",
            "btmusic"
        )

        /**
         * Honestly classifies the active external audio session for Bluetooth Music, Android Auto,
         * and Apple CarPlay head-unit bridge apps. Returns [ExternalAudioSourceType.NONE] when no
         * real Bluetooth audio, Android Auto, or Apple CarPlay audio source is connected.
         */
        fun classifyExternalAudioSource(
            mediaState: MediaUiState,
            isBluetoothA2dpActive: Boolean,
            isBluetoothConnected: Boolean
        ): ExternalAudioSourceType {
            val pkg = mediaState.activePackageName.lowercase()
            val label = mediaState.activeAppLabel.lowercase()

            if (mediaState.isActiveSession) {
                if (ANDROID_AUTO_TOKENS.any { pkg.contains(it) } ||
                    label.contains("android auto")
                ) {
                    return ExternalAudioSourceType.ANDROID_AUTO
                }
                if (APPLE_CARPLAY_TOKENS.any { pkg.contains(it) } ||
                    label.contains("carplay") ||
                    label.contains("zlink") ||
                    label.contains("carlink") ||
                    label.contains("tlink")
                ) {
                    return ExternalAudioSourceType.APPLE_CARPLAY
                }
                if (BLUETOOTH_AUDIO_PACKAGE_TOKENS.any { pkg.contains(it) } ||
                    label.contains("bluetooth")
                ) {
                    return ExternalAudioSourceType.BLUETOOTH_AUDIO
                }
            }

            if (isBluetoothA2dpActive || isBluetoothConnected) {
                return ExternalAudioSourceType.BLUETOOTH_AUDIO
            }

            return ExternalAudioSourceType.NONE
        }
    }
}
