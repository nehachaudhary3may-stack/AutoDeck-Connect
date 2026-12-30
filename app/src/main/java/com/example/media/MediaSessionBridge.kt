package com.example.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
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
import java.util.concurrent.ConcurrentHashMap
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

/**
 * Known compatible music applications recognized automatically by package name or label.
 */
enum class KnownMediaApp(
    val key: String,
    val displayName: String,
    val packageHints: List<String>,
    val labelHints: List<String>
) {
    SPOTIFY(
        key = "spotify",
        displayName = "Spotify",
        packageHints = listOf("com.spotify.music", "com.spotify.lite"),
        labelHints = listOf("spotify")
    ),
    YOUTUBE_MUSIC(
        key = "youtube_music",
        displayName = "YouTube Music",
        packageHints = listOf("com.google.android.apps.youtube.music"),
        labelHints = listOf("youtube music", "yt music")
    ),
    AMAZON_MUSIC(
        key = "amazon_music",
        displayName = "Amazon Music",
        packageHints = listOf("com.amazon.mp3"),
        labelHints = listOf("amazon music")
    ),
    APPLE_MUSIC(
        key = "apple_music",
        displayName = "Apple Music",
        packageHints = listOf("com.apple.android.music"),
        labelHints = listOf("apple music")
    ),
    VLC(
        key = "vlc",
        displayName = "VLC",
        packageHints = listOf("org.videolan.vlc"),
        labelHints = listOf("vlc")
    ),
    AUTODECK_USB_LOCAL(
        key = "autodeck_native",
        displayName = "AutoDeck Music",
        packageHints = listOf("com.aistudio."),
        labelHints = listOf("usb music", "local music", "demo music", "autodeck music", "local file")
    ),
    OTHER_COMPATIBLE(
        key = "other",
        displayName = "Media App",
        packageHints = emptyList(),
        labelHints = emptyList()
    )
}

/**
 * Snapshot of a compatible active Android MediaSession detected on the head unit so users
 * can view and switch directly between Spotify, YouTube Music, VLC, local players, etc.
 */
data class DetectedMediaSession(
    val packageName: String,
    val appLabel: String,
    val knownApp: KnownMediaApp,
    val trackTitle: String,
    val artistName: String,
    val albumName: String,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val availableActions: Long,
    val hasArtwork: Boolean,
    val externalSourceType: ExternalAudioSourceType
)

data class MediaUiState(
    val hasNotificationAccess: Boolean = false,
    val isActiveSession: Boolean = false,
    val trackTitle: String = "",
    val artistName: String = "",
    val albumName: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: MediaRepeatMode = MediaRepeatMode.OFF,
    val activePackageName: String = "",
    val activeAppLabel: String = "",
    val availableActions: Long = 0L,
    val detectedSessions: List<DetectedMediaSession> = emptyList(),
    val isExplicit: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val hasTrackMetadata: Boolean
        get() = trackTitle.isNotBlank() || artistName.isNotBlank()

    val remainingMs: Long
        get() = (durationMs - positionMs).coerceAtLeast(0L)

    val supportsPlayPause: Boolean
        get() = availableActions == 0L ||
            (availableActions and (PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE)) != 0L

    val supportsSkipNext: Boolean
        get() = availableActions == 0L ||
            (availableActions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L

    val supportsSkipPrevious: Boolean
        get() = availableActions == 0L ||
            (availableActions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L

    val supportsSeek: Boolean
        get() = durationMs > 0L && (availableActions == 0L ||
            (availableActions and PlaybackState.ACTION_SEEK_TO) != 0L)

    val resolvedKnownApp: KnownMediaApp
        get() = MediaSessionBridge.resolveKnownMediaApp(activePackageName, activeAppLabel)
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
    private var preferredPackageName: String? = null
    private var cachedControllers: List<MediaController> = emptyList()
    private val appIconCache = ConcurrentHashMap<String, Drawable>()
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
        AutoDeckNotificationListenerService.onListenerConnectedCallback = {
            mainHandler.post { start() }
        }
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
        AutoDeckNotificationListenerService.onListenerConnectedCallback = null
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

    /**
     * Switches the focused external MediaController to the specified [packageName] if present.
     * Clears any manual override if [packageName] is null so automatic selection resumes.
     */
    fun selectSession(packageName: String?) {
        preferredPackageName = packageName?.takeIf { it.isNotBlank() }
        if (cachedControllers.isNotEmpty()) {
            bindBestController(cachedControllers)
        } else {
            refreshSessions()
        }
    }

    /** Loads and caches the launcher icon of a detected media application safely. */
    fun loadAppIcon(packageName: String): Drawable? {
        if (packageName.isBlank()) return null
        appIconCache[packageName]?.let { return it }
        return runCatching {
            val icon = context.packageManager.getApplicationIcon(packageName)
            appIconCache[packageName] = icon
            icon
        }.getOrNull()
    }

    private fun bindBestController(controllers: List<MediaController>) {
        // Never treat AutoDeck's own native USB Music MediaSession as an external Bluetooth/AA/CarPlay source
        val externalControllers = controllers.filter { it.packageName != context.packageName }
        cachedControllers = externalControllers

        // Respect manual session choice only while that app remains available
        val preferred = preferredPackageName?.let { target ->
            externalControllers.firstOrNull { it.packageName.equals(target, ignoreCase = true) }
        }
        if (preferredPackageName != null && preferred == null) {
            preferredPackageName = null
        }

        val chosen = preferred ?: externalControllers.maxByOrNull { controller ->
            val pbState = controller.playbackState?.state ?: PlaybackState.STATE_NONE
            val metadata = controller.metadata
            val pkg = controller.packageName.orEmpty()
            val rawTitle = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?: ""
            val rawArtist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                ?: ""
            val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            val hasArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) != null ||
                metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART) != null ||
                metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON) != null
            scoreControllerCandidate(
                isPlaying = pbState == PlaybackState.STATE_PLAYING,
                isPausedOrBuffering = pbState == PlaybackState.STATE_PAUSED ||
                    pbState == PlaybackState.STATE_BUFFERING,
                packageName = pkg,
                title = rawTitle,
                artist = rawArtist,
                durationMs = duration,
                hasArtwork = hasArt
            )
        }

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

    private fun buildDetectedSessionsSnapshot(): List<DetectedMediaSession> {
        return cachedControllers.mapNotNull { controller ->
            val pkg = controller.packageName ?: return@mapNotNull null
            val appLabel = resolveAppLabel(pkg)
            val metadata = controller.metadata
            val playbackState = controller.playbackState
            val title = listOf(
                metadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
                metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ).firstOrNull { !it.isNullOrBlank() && !isGenericPlaceholderTitle(it, appLabel) }.orEmpty().trim()
            val artist = listOf(
                metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
                metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
                metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ).firstOrNull { !it.isNullOrBlank() && !isGenericPlaceholderTitle(it, appLabel) }.orEmpty().trim()
            val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
            val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
            val position = playbackState?.position?.coerceAtLeast(0L) ?: 0L
            val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING ||
                playbackState?.state == PlaybackState.STATE_BUFFERING
            val hasArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) != null ||
                metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART) != null ||
                metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON) != null
            val stub = MediaUiState(
                isActiveSession = true,
                activePackageName = pkg,
                activeAppLabel = appLabel
            )
            DetectedMediaSession(
                packageName = pkg,
                appLabel = appLabel,
                knownApp = resolveKnownMediaApp(pkg, appLabel),
                trackTitle = title,
                artistName = artist,
                albumName = album,
                isPlaying = isPlaying,
                durationMs = duration,
                positionMs = position,
                availableActions = playbackState?.actions ?: 0L,
                hasArtwork = hasArt,
                externalSourceType = classifyExternalAudioSource(stub, false, false)
            )
        }.sortedWith(
            compareByDescending<DetectedMediaSession> { it.isPlaying }
                .thenByDescending { it.trackTitle.isNotBlank() }
                .thenBy { it.appLabel.lowercase() }
        )
    }

    private fun publishFromController(controller: MediaController?) {
        val granted = hasNotificationListenerAccess()
        val sessionsSnapshot = buildDetectedSessionsSnapshot()
        if (controller == null) {
            _state.value = MediaUiState(
                hasNotificationAccess = granted,
                shuffleEnabled = _state.value.shuffleEnabled,
                repeatMode = _state.value.repeatMode,
                detectedSessions = sessionsSnapshot
            )
            return
        }

        val metadata = controller.metadata
        val playbackState = controller.playbackState
        lastPlaybackState = playbackState

        val pkg = controller.packageName ?: ""
        val appLabel = resolveAppLabel(pkg)

        val metaTitle = listOf(
            metadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
            metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        ).firstOrNull { !it.isNullOrBlank() && !isGenericPlaceholderTitle(it, appLabel) }.orEmpty().trim()

        val metaArtist = listOf(
            metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
            metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION),
            metadata?.getString(MediaMetadata.METADATA_KEY_WRITER)
        ).firstOrNull { !it.isNullOrBlank() && !isGenericPlaceholderTitle(it, appLabel) }.orEmpty().trim()

        val metaAlbum = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()

        val notifFallback = if (metaTitle.isBlank() || metaArtist.isBlank()) {
            AutoDeckNotificationListenerService.findMediaNotificationFallback(pkg)
        } else {
            null
        }

        val resolvedTitle = metaTitle.ifBlank {
            notifFallback?.title?.takeUnless { isGenericPlaceholderTitle(it, appLabel) }.orEmpty()
        }
        val resolvedArtist = metaArtist.ifBlank {
            notifFallback?.artist?.takeUnless { isGenericPlaceholderTitle(it, appLabel) }.orEmpty()
        }
        val resolvedAlbum = metaAlbum.ifBlank {
            notifFallback?.album.orEmpty()
        }

        val art = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val rawPosition = playbackState?.position?.coerceAtLeast(0L) ?: 0L
        val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING ||
            playbackState?.state == PlaybackState.STATE_BUFFERING
        val isExplicit = runCatching {
            metadata?.getLong("android.media.metadata.EXPLICIT") == 1L
        }.getOrDefault(false)

        _state.value = MediaUiState(
            hasNotificationAccess = granted,
            isActiveSession = true,
            trackTitle = resolvedTitle,
            artistName = resolvedArtist,
            albumName = resolvedAlbum,
            albumArt = art,
            isPlaying = isPlaying,
            positionMs = rawPosition.coerceAtMost(duration.takeIf { it > 0L } ?: Long.MAX_VALUE),
            durationMs = duration,
            shuffleEnabled = _state.value.shuffleEnabled,
            repeatMode = _state.value.repeatMode,
            activePackageName = pkg,
            activeAppLabel = appLabel,
            availableActions = playbackState?.actions ?: 0L,
            detectedSessions = sessionsSnapshot,
            isExplicit = isExplicit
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

        private val GENERIC_PLACEHOLDER_TITLES = setOf(
            "android auto",
            "android auto playing",
            "apple carplay",
            "carplay",
            "carplay playing",
            "bluetooth",
            "bluetooth audio",
            "bluetooth music",
            "bt music",
            "playing",
            "paused",
            "music",
            "audio",
            "media",
            "unknown",
            "not provided",
            "zlink",
            "carlink",
            "tlink"
        )

        /**
         * Returns true when a title/subtitle is merely a generic projection/app placeholder
         * (e.g., "Android Auto Playing" or "Bluetooth Audio") rather than real song metadata.
         */
        fun isGenericPlaceholderTitle(raw: String?, appLabel: String = ""): Boolean {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            if (normalized.isEmpty()) return true
            if (normalized in GENERIC_PLACEHOLDER_TITLES) return true
            if (appLabel.isNotBlank() && normalized == appLabel.trim().lowercase()) return true
            if (normalized.startsWith("android auto") && normalized.contains("playing")) return true
            if (normalized.startsWith("carplay") && normalized.contains("playing")) return true
            if (normalized.startsWith("bluetooth") && normalized.contains("playing")) return true
            return false
        }

        /**
         * Ranks active external MediaControllers so a session carrying actual track metadata
         * (non-generic title, artist, duration, artwork) always beats a generic Android Auto
         * or projection bridge stub reporting only "Android Auto Playing".
         */
        fun scoreControllerCandidate(
            isPlaying: Boolean,
            isPausedOrBuffering: Boolean,
            packageName: String,
            title: String,
            artist: String,
            durationMs: Long,
            hasArtwork: Boolean
        ): Int {
            var score = when {
                isPlaying -> 100
                isPausedOrBuffering -> 50
                else -> 10
            }
            val pkg = packageName.lowercase()
            val isBridgeStub = ANDROID_AUTO_TOKENS.any { pkg.contains(it) } ||
                APPLE_CARPLAY_TOKENS.any { pkg.contains(it) }

            val hasRealTitle = !isGenericPlaceholderTitle(title)
            val hasRealArtist = !isGenericPlaceholderTitle(artist)
            if (hasRealTitle) score += 40
            if (hasRealArtist) score += 25
            if (durationMs > 0L) score += 15
            if (hasArtwork) score += 10
            // Slight penalty for bare projection bridges that expose no real track details
            if (isBridgeStub && !hasRealTitle && !hasRealArtist) {
                score -= 20
            }
            return score
        }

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

        /**
         * Resolves a package name and display label to a [KnownMediaApp] entry so the Universal
         * Media Centre can display accurate branding and graceful fallbacks.
         */
        fun resolveKnownMediaApp(packageName: String, appLabel: String = ""): KnownMediaApp {
            val pkg = packageName.lowercase()
            val lbl = appLabel.lowercase()
            return KnownMediaApp.entries.firstOrNull { app ->
                app != KnownMediaApp.OTHER_COMPATIBLE && (
                    app.packageHints.any { hint -> pkg.contains(hint) } ||
                        app.labelHints.any { hint -> lbl.contains(hint) }
                    )
            } ?: KnownMediaApp.OTHER_COMPATIBLE
        }

        /** Formats milliseconds as `m:ss` (e.g., `1:21`). */
        fun formatElapsed(ms: Long): String {
            val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return "$minutes:${seconds.toString().padStart(2, '0')}"
        }

        /** Formats remaining duration as `-m:ss` (e.g., `-3:15`). */
        fun formatRemaining(positionMs: Long, durationMs: Long): String {
            if (durationMs <= 0L) return "--:--"
            val rem = (durationMs - positionMs).coerceAtLeast(0L)
            return "-${formatElapsed(rem)}"
        }
    }
}
