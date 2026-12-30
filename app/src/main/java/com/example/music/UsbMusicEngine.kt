package com.example.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.audiofx.AudioEffect
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.example.media.MediaRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Process-scoped native USB Music Player engine backed by Media3 [ExoPlayer] and Android's
 * platform [MediaSession].
 *
 * - Runs independently of Activity lifecycle so music continues seamlessly when returning to
 *   AutoDeck Home or opening another app (paired with [UsbMusicPlaybackService]).
 * - Exposes the exact [ExoPlayer.audioSessionId] and broadcasts standard Android AudioEffect
 *   control session intents for AutoDeck Advanced Sound Studio & head-unit DSP integration.
 * - Persists and restores last track, queue, shuffle/repeat settings, and playback position.
 * - Handles USB hot-plug, multi-USB storage, and unexpected USB removal gracefully.
 */
@OptIn(UnstableApi::class)
class UsbMusicEngine private constructor(
    context: Context,
    private val isEmulatorEnvironment: Boolean = EmulatorEnvironmentDetector.isRunningOnEmulator()
) {

    private val appContext = context.applicationContext
    val repository = UsbMusicLibraryRepository(appContext)
    private val store = repository.store
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(
        UsbMusicUiState(
            storageRoots = store.loadStorageRoots(),
            recentlyPlayedUris = store.loadRecentlyPlayed(),
            favouriteUris = store.loadFavourites(),
            isEmulatorEnvironment = isEmulatorEnvironment,
            isDemoModeActive = false
        )
    )
    val uiState: StateFlow<UsbMusicUiState> = _uiState.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var storageReceiver: BroadcastReceiver? = null
    private var progressJob: Job? = null
    private var openedEffectSessionId: Int = AudioManager.AUDIO_SESSION_ID_GENERATE
    private var hasInitializedOnce = false
    private var pendingRestorePositionMs: Long = 0L

    val mediaSessionToken: MediaSession.Token?
        get() = mediaSession?.sessionToken

    fun initializeIfNeeded() {
        if (hasInitializedOnce) {
            refreshDetectedVolumesOnly()
            return
        }
        hasInitializedOnce = true
        ensureMediaSession()
        registerUsbMonitor()
        restoreSavedSessionPreview()
        refreshLibrary()
    }

    private fun ensureMediaSession() {
        if (mediaSession != null) return
        runCatching {
            val session = MediaSession(appContext, MEDIA_SESSION_TAG)
            session.setCallback(object : MediaSession.Callback() {
                override fun onPlay() = play()
                override fun onPause() = pause()
                override fun onSkipToNext() { skipNext(userInitiated = true) }
                override fun onSkipToPrevious() { skipPrevious() }
                override fun onSeekTo(pos: Long) = seekTo(pos)
                override fun onStop() = stopPlayback()
            })
            session.isActive = true
            mediaSession = session
        }
    }

    private fun ensureExoPlayer(): ExoPlayer? {
        exoPlayer?.let { return it }
        val player = runCatching {
            val renderersFactory = DefaultRenderersFactory(appContext)
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
            ExoPlayer.Builder(appContext, renderersFactory)
                .setAudioAttributes(audioAttrs, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
        }.getOrNull() ?: return null

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val dur = player.duration.coerceAtLeast(0L)
                val pos = player.currentPosition.coerceAtLeast(0L)
                _uiState.update { state ->
                    state.copy(
                        playback = state.playback.copy(
                            isPlaying = isPlaying,
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else state.playback.durationMs,
                            audioSessionId = player.audioSessionId.coerceAtLeast(0)
                        )
                    )
                }
                syncAudioEffectSession(player.audioSessionId)
                publishMediaSessionState()
                if (isPlaying) {
                    startProgressPolling()
                    UsbMusicPlaybackService.startOrUpdate(appContext)
                } else {
                    saveCurrentPlaybackSnapshot()
                    UsbMusicPlaybackService.updateNotificationIfRunning(appContext)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = player.duration.coerceAtLeast(0L)
                val isBuffering = playbackState == Player.STATE_BUFFERING
                _uiState.update { state ->
                    state.copy(
                        playback = state.playback.copy(
                            isBuffering = isBuffering,
                            durationMs = if (dur > 0L) dur else state.playback.durationMs,
                            audioSessionId = player.audioSessionId.coerceAtLeast(0)
                        )
                    )
                }
                if (playbackState == Player.STATE_READY) {
                    syncAudioEffectSession(player.audioSessionId)
                    publishMediaSessionMetadata()
                    publishMediaSessionState()
                } else if (playbackState == Player.STATE_ENDED) {
                    handleTrackEnded()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                _uiState.update { state ->
                    state.copy(
                        playback = state.playback.copy(audioSessionId = audioSessionId.coerceAtLeast(0))
                    )
                }
                syncAudioEffectSession(audioSessionId)
            }

            override fun onPlayerError(error: PlaybackException) {
                val active = _uiState.value.playback.currentTrack
                val readable = active != null && (active.isDemoTrack || repository.isUriReadable(Uri.parse(active.uriString)))
                val mapped = classifyPlaybackError(error, readable)
                _uiState.update { state ->
                    state.copy(
                        playback = state.playback.copy(
                            isPlaying = false,
                            isBuffering = false,
                            playbackError = mapped
                        ),
                        statusNotice = mapped.title
                    )
                }
                publishMediaSessionState()
                if (mapped.isStorageRemoved) {
                    UsbMusicPlaybackService.stop(appContext)
                    refreshLibrary()
                }
            }
        })

        exoPlayer = player
        return player
    }

    private fun restoreSavedSessionPreview() {
        val saved = store.loadPlaybackSnapshot() ?: return
        val fallbackTrack = saved.savedTrackFallback
        val restorePos = if (UsbMusicStore.shouldRestorePosition(saved.positionMs, saved.durationMs)) {
            saved.positionMs
        } else {
            0L
        }
        pendingRestorePositionMs = restorePos
        _uiState.update { state ->
            state.copy(
                playback = state.playback.copy(
                    currentTrack = fallbackTrack,
                    queue = listOfNotNull(fallbackTrack),
                    queueIndex = if (fallbackTrack != null) 0 else -1,
                    positionMs = restorePos,
                    durationMs = saved.durationMs.coerceAtLeast(fallbackTrack?.durationMs ?: 0L),
                    shuffleEnabled = saved.shuffleEnabled,
                    repeatMode = saved.repeatMode,
                    hasRestorableSession = fallbackTrack != null
                )
            )
        }
        if (fallbackTrack != null) {
            loadArtworkForCurrentTrack(fallbackTrack.uriString)
        }
    }

    fun refreshDetectedVolumesOnly() {
        val detected = repository.detectMountedVolumes(_uiState.value.storageRoots)
        _uiState.update { it.copy(detectedVolumes = detected) }
    }

    fun refreshUsbDevices() {
        refreshLibrary(userInitiatedRefresh = true)
    }

    /**
     * Enables the emulator-only Demo Music Library so all USB Music Player controls can be tested
     * when no physical USB pen drive can be mounted in the Android emulator.
     *
     * Never activates on physical Android head units so real USB storage access is always used.
     */
    fun enableDemoMusicLibrary(): Boolean {
        if (!isEmulatorEnvironment) return false
        val demoTracks = DemoMusicCatalog.demoTracks
        val demoFolders = UsbMusicLibraryRepository.buildFolderGroups(demoTracks)
        val demoAlbums = UsbMusicLibraryRepository.buildAlbumGroups(demoTracks)
        val demoArtists = UsbMusicLibraryRepository.buildArtistGroups(demoTracks)

        // If a non-demo track was playing, stop it cleanly before switching to demo library
        val currentTrack = _uiState.value.playback.currentTrack
        if (currentTrack != null && !currentTrack.isDemoTrack) {
            stopPlayback()
        }

        _uiState.update { state ->
            state.copy(
                isDemoModeActive = true,
                allTracks = demoTracks,
                folders = demoFolders,
                albums = demoAlbums,
                artists = demoArtists,
                selectedSection = MusicLibrarySection.ALL_SONGS,
                selectedGroupKey = null,
                statusNotice = "Demo Music Library enabled for emulator testing (${demoTracks.size} sample tracks)"
            )
        }
        return true
    }

    /**
     * Exits emulator Demo Music Library mode, stops any active demo audio, clears temporary
     * synthesized demo WAV files, and restores real USB storage scanning.
     */
    fun disableDemoMusicLibrary() {
        if (!_uiState.value.isDemoModeActive) return
        if (_uiState.value.playback.currentTrack?.isDemoTrack == true) {
            stopPlayback()
            _uiState.update { state ->
                state.copy(
                    playback = state.playback.copy(
                        currentTrack = null,
                        currentArtwork = null,
                        queue = emptyList(),
                        queueIndex = -1,
                        positionMs = 0L,
                        durationMs = 0L,
                        playbackError = null
                    )
                )
            }
        }
        DemoMusicCatalog.clearDemoAudioCache(appContext)
        _uiState.update { state ->
            state.copy(
                isDemoModeActive = false,
                selectedSection = MusicLibrarySection.ALL_SONGS,
                selectedGroupKey = null,
                statusNotice = "Switched back to Real USB Storage mode"
            )
        }
        refreshLibrary(userInitiatedRefresh = false)
    }

    fun refreshLibrary(userInitiatedRefresh: Boolean = false) {
        scope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val result = repository.scanLibrary()
            val savedSnapshot = store.loadPlaybackSnapshot()
            val removableUsbCount = result.detectedVolumes.count { it.isRemovableUsb }

            _uiState.update { current ->
                // If a real USB pen drive is detected while in demo mode, keep real detection visible
                val stayInDemo = current.isDemoModeActive && isEmulatorEnvironment && removableUsbCount == 0 && result.tracks.isEmpty()

                val refreshNotice = if (userInitiatedRefresh) {
                    when {
                        removableUsbCount > 0 ->
                            "Detected $removableUsbCount USB storage device(s). Tap a drive to browse music."
                        result.tracks.isNotEmpty() ->
                            "USB library refreshed • ${result.tracks.size} audio tracks ready."
                        isEmulatorEnvironment && stayInDemo ->
                            "No physical USB drive found in emulator — Demo Music Library remains active."
                        isEmulatorEnvironment ->
                            "No USB pen drive detected in this emulator. Tap Demo Music Library to test playback, or add a folder."
                        else ->
                            "No USB pen drive detected. Insert a FAT32/exFAT USB drive and tap Refresh USB Devices."
                    }
                } else {
                    current.statusNotice
                }

                if (stayInDemo) {
                    return@update current.copy(
                        storageRoots = result.roots,
                        detectedVolumes = result.detectedVolumes,
                        isScanning = false,
                        statusNotice = refreshNotice
                    )
                }

                var playback = current.playback
                // Reconcile restored queue and track metadata once real library finishes scanning
                if (result.tracks.isNotEmpty()) {
                    val byUri = result.tracks.associateBy { it.uriString }
                    if (playback.currentTrack == null && savedSnapshot != null && savedSnapshot.trackUri.isNotBlank()) {
                        val matched = byUri[savedSnapshot.trackUri] ?: savedSnapshot.savedTrackFallback
                        if (matched != null && !matched.isDemoTrack) {
                            val restoredQueue = savedSnapshot.queueUris
                                .mapNotNull { byUri[it] }
                                .ifEmpty { result.tracks }
                            val idx = restoredQueue.indexOfFirst { it.uriString == matched.uriString }
                                .takeIf { it >= 0 } ?: 0
                            val pos = if (UsbMusicStore.shouldRestorePosition(savedSnapshot.positionMs, savedSnapshot.durationMs)) {
                                savedSnapshot.positionMs
                            } else {
                                0L
                            }
                            pendingRestorePositionMs = pos
                            playback = playback.copy(
                                currentTrack = matched,
                                queue = restoredQueue,
                                queueIndex = idx,
                                positionMs = pos,
                                durationMs = matched.durationMs.coerceAtLeast(savedSnapshot.durationMs),
                                shuffleEnabled = savedSnapshot.shuffleEnabled,
                                repeatMode = savedSnapshot.repeatMode,
                                hasRestorableSession = true
                            )
                        }
                    } else if (playback.currentTrack != null && !playback.currentTrack!!.isDemoTrack && playback.queue.size <= 1 && savedSnapshot != null) {
                        val activeUri = playback.currentTrack!!.uriString
                        val rebuiltQueue = savedSnapshot.queueUris
                            .mapNotNull { byUri[it] }
                            .ifEmpty { result.tracks }
                        val idx = rebuiltQueue.indexOfFirst { it.uriString == activeUri }
                        if (idx >= 0) {
                            playback = playback.copy(
                                currentTrack = rebuiltQueue[idx],
                                queue = rebuiltQueue,
                                queueIndex = idx
                            )
                        }
                    }
                }
                current.copy(
                    isDemoModeActive = false,
                    storageRoots = result.roots,
                    detectedVolumes = result.detectedVolumes,
                    allTracks = result.tracks,
                    folders = result.folders,
                    albums = result.albums,
                    artists = result.artists,
                    recentlyPlayedUris = store.loadRecentlyPlayed(),
                    favouriteUris = store.loadFavourites(),
                    playback = playback,
                    isScanning = false,
                    statusNotice = refreshNotice
                )
            }
            _uiState.value.playback.currentTrack?.let { track ->
                if (_uiState.value.playback.currentArtwork == null) {
                    loadArtworkForCurrentTrack(track.uriString)
                }
            }
        }
    }

    fun onFolderTreeSelected(treeUri: Uri?) {
        if (treeUri == null) return
        val root = repository.registerFolderTree(treeUri)
        if (_uiState.value.isDemoModeActive) {
            if (_uiState.value.playback.currentTrack?.isDemoTrack == true) {
                stopPlayback()
            }
            DemoMusicCatalog.clearDemoAudioCache(appContext)
        }
        _uiState.update {
            it.copy(
                isDemoModeActive = false,
                statusNotice = "Added ${root.label}"
            )
        }
        refreshLibrary()
    }

    fun onRemoveStorageRoot(treeUriString: String) {
        val playingRoot = _uiState.value.playback.currentTrack?.rootTreeUri
        repository.removeFolderRoot(treeUriString)
        if (playingRoot == treeUriString) {
            stopPlayback()
        }
        refreshLibrary()
    }

    fun onSingleAudioSelected(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val track = repository.registerSingleAudioDocument(uri)
            if (track == null) {
                _uiState.update {
                    it.copy(
                        statusNotice = "Unsupported audio format",
                        playback = it.playback.copy(
                            playbackError = UsbMusicPlaybackError(
                                title = "Unsupported Audio Format",
                                detail = "This file is not a supported audio format on this head unit."
                            )
                        )
                    )
                }
                return@launch
            }
            if (_uiState.value.isDemoModeActive) {
                DemoMusicCatalog.clearDemoAudioCache(appContext)
                _uiState.update { it.copy(isDemoModeActive = false) }
            }
            refreshLibrary()
            val queue = (_uiState.value.allTracks + track).distinctBy { it.uriString }
            playTrack(track, queue)
        }
    }

    fun selectSection(section: MusicLibrarySection) {
        _uiState.update {
            it.copy(selectedSection = section, selectedGroupKey = null)
        }
    }

    fun selectGroup(groupKey: String?) {
        _uiState.update { it.copy(selectedGroupKey = groupKey) }
    }

    fun selectSourceFilter(filter: MusicSourceFilter) {
        _uiState.update {
            it.copy(
                sourceFilter = filter,
                selectedGroupKey = null
            )
        }
    }

    fun applySourceFilterFromKey(sourceKey: String?) {
        val target = MusicSourceFilter.fromKey(sourceKey)
        _uiState.update {
            it.copy(
                sourceFilter = target,
                selectedGroupKey = null
            )
        }
    }

    fun dismissStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun toggleFavourite(uriString: String) {
        val updated = store.toggleFavourite(uriString)
        _uiState.update { it.copy(favouriteUris = updated) }
    }

    fun playTrack(
        track: UsbAudioTrack,
        queue: List<UsbAudioTrack> = _uiState.value.allTracks.ifEmpty { listOf(track) },
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        val effectiveQueue = queue.ifEmpty { listOf(track) }
        val index = effectiveQueue.indexOfFirst { it.uriString == track.uriString }
            .takeIf { it >= 0 } ?: 0
        val player = ensureExoPlayer() ?: return

        pendingRestorePositionMs = 0L
        val updatedRecents = store.recordRecentlyPlayed(track.uriString)
        val immediateArt = if (track.isDemoTrack) {
            DemoMusicCatalog.getOrCreateDemoArtwork(track.uriString)
        } else {
            null
        }

        _uiState.update { state ->
            state.copy(
                recentlyPlayedUris = updatedRecents,
                playback = state.playback.copy(
                    currentTrack = track,
                    currentArtwork = immediateArt,
                    queue = effectiveQueue,
                    queueIndex = index,
                    positionMs = startPositionMs,
                    durationMs = track.durationMs,
                    isBuffering = track.isDemoTrack,
                    playbackError = null,
                    hasRestorableSession = !track.isDemoTrack
                )
            )
        }

        if (track.isDemoTrack) {
            scope.launch {
                val demoFile = runCatching {
                    DemoMusicCatalog.ensurePlayableDemoFile(appContext, track)
                }.getOrNull()
                // Bail out if user already switched to another track while synthesizing
                if (_uiState.value.playback.currentTrack?.uriString != track.uriString) return@launch
                if (demoFile == null) {
                    _uiState.update { state ->
                        state.copy(
                            playback = state.playback.copy(
                                isPlaying = false,
                                isBuffering = false,
                                playbackError = UsbMusicPlaybackError(
                                    title = "Demo Audio Unavailable",
                                    detail = "Could not prepare demo sample audio for ${track.title}."
                                )
                            )
                        )
                    }
                    return@launch
                }
                preparePlayerMediaItem(player, Uri.fromFile(demoFile), track, startPositionMs, autoPlay)
            }
            publishMediaSessionMetadata()
            publishMediaSessionState()
            return
        }

        preparePlayerMediaItem(player, Uri.parse(track.uriString), track, startPositionMs, autoPlay)
        loadArtworkForCurrentTrack(track.uriString)
        saveCurrentPlaybackSnapshot()
        publishMediaSessionMetadata()
        publishMediaSessionState()
    }

    private fun preparePlayerMediaItem(
        player: ExoPlayer,
        mediaUri: Uri,
        track: UsbAudioTrack,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        runCatching {
            player.setMediaItem(MediaItem.fromUri(mediaUri))
            if (startPositionMs > 0L) {
                player.seekTo(startPositionMs)
            }
            player.playWhenReady = autoPlay
            player.prepare()
        }.onFailure { t ->
            _uiState.update { state ->
                state.copy(
                    playback = state.playback.copy(
                        isPlaying = false,
                        isBuffering = false,
                        playbackError = UsbMusicPlaybackError(
                            title = "Unable to Play Track",
                            detail = t.message ?: "Could not open ${track.title}"
                        )
                    )
                )
            }
            return
        }
        if (autoPlay) {
            UsbMusicPlaybackService.startOrUpdate(appContext)
        }
    }

    fun play() {
        val playback = _uiState.value.playback
        val player = ensureExoPlayer()
        if (player != null && player.mediaItemCount > 0) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
            UsbMusicPlaybackService.startOrUpdate(appContext)
            return
        }
        // Restored session not yet loaded into ExoPlayer -> prepare and resume at saved position
        val targetTrack = playback.currentTrack ?: _uiState.value.allTracks.firstOrNull() ?: return
        if (!targetTrack.isDemoTrack && !repository.isUriReadable(Uri.parse(targetTrack.uriString))) {
            _uiState.update { state ->
                state.copy(
                    playback = state.playback.copy(
                        isPlaying = false,
                        playbackError = UsbMusicPlaybackError(
                            title = "USB Drive Disconnected",
                            detail = "Reconnect the USB pen drive containing \"${targetTrack.title}\" to resume playback.",
                            isStorageRemoved = true
                        )
                    )
                )
            }
            return
        }
        val queue = playback.queue.ifEmpty { _uiState.value.allTracks.ifEmpty { listOf(targetTrack) } }
        playTrack(
            track = targetTrack,
            queue = queue,
            startPositionMs = pendingRestorePositionMs.coerceAtLeast(playback.positionMs),
            autoPlay = true
        )
    }

    fun pause() {
        exoPlayer?.pause()
        saveCurrentPlaybackSnapshot()
        publishMediaSessionState()
        UsbMusicPlaybackService.updateNotificationIfRunning(appContext)
    }

    fun togglePlayPause() {
        if (_uiState.value.playback.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun stopPlayback() {
        saveCurrentPlaybackSnapshot()
        exoPlayer?.let { player ->
            runCatching {
                player.stop()
                player.clearMediaItems()
            }
        }
        closeAudioEffectSession()
        _uiState.update { state ->
            state.copy(
                playback = state.playback.copy(
                    isPlaying = false,
                    isBuffering = false
                )
            )
        }
        progressJob?.cancel()
        publishMediaSessionState()
        UsbMusicPlaybackService.stop(appContext)
    }

    fun seekTo(positionMs: Long) {
        val dur = _uiState.value.playback.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        exoPlayer?.seekTo(clamped)
        pendingRestorePositionMs = clamped
        _uiState.update { state ->
            state.copy(playback = state.playback.copy(positionMs = clamped))
        }
        saveCurrentPlaybackSnapshot()
        publishMediaSessionState()
    }

    fun skipNext(userInitiated: Boolean = true): Boolean {
        val pb = _uiState.value.playback
        val queue = pb.queue.ifEmpty { _uiState.value.allTracks }
        if (queue.isEmpty()) return false
        val nextIndex = UsbMusicStore.computeNextIndex(
            currentIndex = pb.queueIndex,
            queueSize = queue.size,
            repeatMode = pb.repeatMode,
            shuffleEnabled = pb.shuffleEnabled,
            userInitiated = userInitiated
        )
        if (nextIndex < 0) {
            pause()
            seekTo(0L)
            return false
        }
        playTrack(queue[nextIndex], queue, startPositionMs = 0L, autoPlay = true)
        return true
    }

    fun skipPrevious(): Boolean {
        val pb = _uiState.value.playback
        // Standard automotive UX: if more than 4 seconds into song, restart current track first
        if (pb.positionMs > 4_000L && exoPlayer?.mediaItemCount ?: 0 > 0) {
            seekTo(0L)
            return true
        }
        val queue = pb.queue.ifEmpty { _uiState.value.allTracks }
        if (queue.isEmpty()) return false
        val prevIndex = UsbMusicStore.computePreviousIndex(
            currentIndex = pb.queueIndex,
            queueSize = queue.size,
            repeatMode = pb.repeatMode
        )
        if (prevIndex < 0) return false
        playTrack(queue[prevIndex], queue, startPositionMs = 0L, autoPlay = true)
        return true
    }

    fun toggleShuffle() {
        _uiState.update { state ->
            state.copy(
                playback = state.playback.copy(shuffleEnabled = !state.playback.shuffleEnabled)
            )
        }
        saveCurrentPlaybackSnapshot()
    }

    fun cycleRepeatMode() {
        _uiState.update { state ->
            state.copy(
                playback = state.playback.copy(
                    repeatMode = UsbMusicStore.cycleRepeatMode(state.playback.repeatMode)
                )
            )
        }
        saveCurrentPlaybackSnapshot()
    }

    private fun handleTrackEnded() {
        val pb = _uiState.value.playback
        if (pb.repeatMode == MediaRepeatMode.ONE && pb.currentTrack != null) {
            exoPlayer?.seekTo(0L)
            exoPlayer?.play()
            return
        }
        val advanced = skipNext(userInitiated = false)
        if (!advanced) {
            saveCurrentPlaybackSnapshot(overridePosMs = 0L)
        }
    }

    private fun startProgressPolling() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            var tick = 0
            while (isActive) {
                delay(500L)
                val player = exoPlayer ?: break
                if (!player.isPlaying) break
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.coerceAtLeast(0L)
                _uiState.update { state ->
                    state.copy(
                        playback = state.playback.copy(
                            positionMs = pos,
                            durationMs = if (dur > 0L) dur else state.playback.durationMs
                        )
                    )
                }
                tick++
                if (tick % 6 == 0) {
                    saveCurrentPlaybackSnapshot()
                    publishMediaSessionState()
                }
            }
        }
    }

    private fun loadArtworkForCurrentTrack(uriString: String) {
        scope.launch {
            val art = repository.loadAlbumArt(uriString)
            if (_uiState.value.playback.currentTrack?.uriString == uriString) {
                _uiState.update { state ->
                    state.copy(playback = state.playback.copy(currentArtwork = art))
                }
                publishMediaSessionMetadata()
                UsbMusicPlaybackService.updateNotificationIfRunning(appContext)
            }
        }
    }

    suspend fun loadTrackArtwork(uriString: String): Bitmap? =
        repository.loadAlbumArt(uriString)

    private fun saveCurrentPlaybackSnapshot(overridePosMs: Long? = null) {
        val pb = _uiState.value.playback
        val track = pb.currentTrack ?: return
        // Never overwrite real USB playback restoration history with emulator demo tracks
        if (track.isDemoTrack) return
        val pos = overridePosMs ?: pb.positionMs
        store.savePlaybackSnapshot(
            SavedPlaybackSnapshot(
                trackUri = track.uriString,
                positionMs = pos,
                durationMs = pb.durationMs.coerceAtLeast(track.durationMs),
                queueUris = pb.queue.filterNot { it.isDemoTrack }.map { it.uriString },
                shuffleEnabled = pb.shuffleEnabled,
                repeatMode = pb.repeatMode,
                savedTrackFallback = track
            )
        )
    }

    private fun registerUsbMonitor() {
        if (storageReceiver != null) return
        storageReceiver = repository.registerStorageMonitor(
            onStorageMounted = {
                if (_uiState.value.isDemoModeActive) {
                    if (_uiState.value.playback.currentTrack?.isDemoTrack == true) {
                        stopPlayback()
                    }
                    DemoMusicCatalog.clearDemoAudioCache(appContext)
                    _uiState.update {
                        it.copy(
                            isDemoModeActive = false,
                            statusNotice = "Real USB storage connected — switched from Demo Mode to USB drive"
                        )
                    }
                } else {
                    _uiState.update { it.copy(statusNotice = "USB storage connected — refreshing music library") }
                }
                refreshLibrary()
            },
            onStorageRemoved = {
                handleUsbRemoved()
            }
        )
    }

    private fun handleUsbRemoved() {
        val active = _uiState.value.playback.currentTrack
        if (active != null && !active.isDemoTrack && !repository.isUriReadable(Uri.parse(active.uriString))) {
            saveCurrentPlaybackSnapshot()
            exoPlayer?.let { player ->
                runCatching {
                    player.stop()
                    player.clearMediaItems()
                }
            }
            closeAudioEffectSession()
            _uiState.update { state ->
                state.copy(
                    playback = state.playback.copy(
                        isPlaying = false,
                        isBuffering = false,
                        playbackError = UsbMusicPlaybackError(
                            title = "USB Drive Removed",
                            detail = "The USB pen drive containing \"${active.title}\" was disconnected. Reconnect it to resume.",
                            isStorageRemoved = true
                        )
                    ),
                    statusNotice = "USB drive disconnected"
                )
            }
            publishMediaSessionState()
            UsbMusicPlaybackService.stop(appContext)
        } else {
            _uiState.update { it.copy(statusNotice = "USB storage disconnected") }
        }
        refreshLibrary()
    }

    private fun syncAudioEffectSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == openedEffectSessionId) return
        closeAudioEffectSession()
        openedEffectSessionId = sessionId
        runCatching {
            val intent = Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, appContext.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
            appContext.sendBroadcast(intent)
        }
    }

    private fun closeAudioEffectSession() {
        if (openedEffectSessionId <= 0) return
        val closingId = openedEffectSessionId
        openedEffectSessionId = AudioManager.AUDIO_SESSION_ID_GENERATE
        runCatching {
            val intent = Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, closingId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, appContext.packageName)
            }
            appContext.sendBroadcast(intent)
        }
    }

    private fun publishMediaSessionMetadata() {
        val session = mediaSession ?: return
        val pb = _uiState.value.playback
        val track = pb.currentTrack ?: return
        runCatching {
            val builder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, pb.durationMs.coerceAtLeast(track.durationMs))
            pb.currentArtwork?.let { art ->
                builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
            }
            session.setMetadata(builder.build())
        }
    }

    private fun publishMediaSessionState() {
        val session = mediaSession ?: return
        val pb = _uiState.value.playback
        val stateCode = when {
            pb.isBuffering -> PlaybackState.STATE_BUFFERING
            pb.isPlaying -> PlaybackState.STATE_PLAYING
            pb.currentTrack != null -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP
        runCatching {
            val playbackState = PlaybackState.Builder()
                .setActions(actions)
                .setState(
                    stateCode,
                    pb.positionMs,
                    if (pb.isPlaying) 1f else 0f,
                    SystemClock.elapsedRealtime()
                )
                .build()
            session.setPlaybackState(playbackState)
        }
    }

    companion object {
        private const val MEDIA_SESSION_TAG = "AutoDeckUsbMusic"

        @Volatile
        private var instance: UsbMusicEngine? = null

        fun getInstance(context: Context): UsbMusicEngine {
            return instance ?: synchronized(this) {
                instance ?: UsbMusicEngine(context.applicationContext).also { instance = it }
            }
        }

        internal fun createForTesting(context: Context, isEmulator: Boolean): UsbMusicEngine =
            UsbMusicEngine(context.applicationContext, isEmulatorEnvironment = isEmulator)

        fun classifyPlaybackError(
            error: PlaybackException,
            sourceStillReadable: Boolean
        ): UsbMusicPlaybackError {
            if (!sourceStillReadable) {
                return UsbMusicPlaybackError(
                    title = "USB Storage Disconnected",
                    detail = "The audio file could no longer be read. Reconnect your USB pen drive and refresh the library.",
                    isStorageRemoved = true
                )
            }
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> UsbMusicPlaybackError(
                    title = "Unable to Read Audio File",
                    detail = "The storage device became unavailable (${error.errorCodeName}).",
                    isStorageRemoved = true
                )
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> UsbMusicPlaybackError(
                    title = "Unsupported Audio Format",
                    detail = "This head unit's Android codecs cannot decode this track (${error.errorCodeName}).",
                    isStorageRemoved = false
                )
                else -> UsbMusicPlaybackError(
                    title = "Playback Interrupted",
                    detail = "AutoDeck could not play this audio track (${error.errorCodeName}).",
                    isStorageRemoved = false
                )
            }
        }
    }
}
