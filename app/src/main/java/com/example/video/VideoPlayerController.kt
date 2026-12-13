package com.example.video

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.PlaybackException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Stateful coordinator for the native AutoDeck Video Player screen.
 *
 * Manages SAF folder scanning, USB hot-plug / hot-unplug events, per-video resume memory,
 * playlist next/previous navigation, driving safety speed monitoring, and graceful playback
 * error classification.
 */
class VideoPlayerController(
    context: Context,
    private val repository: VideoLibraryRepository = VideoLibraryRepository(context),
    private val motionGuard: DrivingMotionGuard = DrivingMotionGuard(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(VideoPlayerUiState())
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private var storageReceiver: BroadcastReceiver? = null

    init {
        scope.launch {
            motionGuard.state.collectLatest { safety ->
                _uiState.update { current ->
                    current.copy(
                        drivingSafety = safety,
                        isFullscreen = if (safety.isVehicleMoving) false else current.isFullscreen
                    )
                }
            }
        }
    }

    fun start() {
        motionGuard.startMonitoring()
        if (storageReceiver == null) {
            storageReceiver = repository.registerStorageMonitor(
                onStorageMounted = {
                    _uiState.update { it.copy(statusNotice = "USB storage connected — refreshing video library") }
                    refreshLibrary()
                },
                onStorageRemoved = {
                    handleStorageRemoved()
                }
            )
        }
        refreshLibrary()
    }

    fun stop() {
        motionGuard.stopMonitoring()
        repository.unregisterStorageMonitor(storageReceiver)
        storageReceiver = null
    }

    fun destroy() {
        stop()
        scope.cancel()
    }

    fun onLocationPermissionUpdated() {
        motionGuard.startMonitoring()
    }

    fun confirmVehicleParked() {
        motionGuard.confirmVehicleParked()
    }

    fun createVolumeAccessIntent(volumeId: String): Intent =
        repository.createVolumeAccessIntent(volumeId)

    fun refreshLibrary() {
        scope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val result = repository.scanLibrary()
            _uiState.update { current ->
                val selectedFolder = if (isValidFolderSelection(current.selectedFolderKey, result.folders)) {
                    current.selectedFolderKey
                } else {
                    VideoFolderFilter.ALL
                }
                val filtered = filterVideos(result.videos, selectedFolder)
                val updatedActive = current.activeVideo?.let { active ->
                    result.videos.firstOrNull { it.uriString == active.uriString } ?: active
                }
                current.copy(
                    storageRoots = result.roots,
                    detectedVolumes = result.detectedVolumes,
                    folders = result.folders,
                    selectedFolderKey = selectedFolder,
                    allVideos = result.videos,
                    filteredVideos = filtered,
                    activeVideo = updatedActive,
                    isScanning = false
                )
            }
        }
    }

    fun onFolderTreeSelected(treeUri: Uri?) {
        if (treeUri == null) return
        val root = repository.registerFolderTree(treeUri)
        _uiState.update {
            it.copy(
                selectedFolderKey = VideoFolderFilter.ALL,
                statusNotice = "Added ${root.label}"
            )
        }
        refreshLibrary()
    }

    fun onRemoveStorageRoot(treeUriString: String) {
        val activeRootUri = _uiState.value.activeVideo?.rootTreeUri
        repository.removeFolderRoot(treeUriString)
        if (activeRootUri == treeUriString) {
            closePlayer()
        }
        refreshLibrary()
    }

    fun onSingleVideoSelected(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val item = repository.registerSingleDocumentVideo(uri)
            if (item == null) {
                _uiState.update {
                    it.copy(
                        playbackError = VideoPlaybackError(
                            title = "Unsupported Video Format",
                            detail = "This file is not a supported video format for this head unit."
                        )
                    )
                }
                return@launch
            }
            refreshLibrary()
            selectVideoForPlayback(item)
        }
    }

    fun selectFolder(folderKey: String) {
        _uiState.update { current ->
            current.copy(
                selectedFolderKey = folderKey,
                filteredVideos = filterVideos(current.allVideos, folderKey)
            )
        }
    }

    fun selectVideoForPlayback(item: VideoLibraryItem) {
        val resumeMs = repository.resumeStore.getResumePosition(item.uriString)
        _uiState.update { current ->
            current.copy(
                activeVideo = item.copy(resumePositionMs = resumeMs),
                playbackError = null,
                statusNotice = null
            )
        }
    }

    fun closePlayer() {
        _uiState.update { current ->
            current.copy(
                activeVideo = null,
                isFullscreen = false,
                playbackError = null
            )
        }
        // Sync updated resume badges in the library grid
        syncResumePositionsIntoState()
    }

    fun setFullscreen(fullscreen: Boolean) {
        _uiState.update { current ->
            val allowed = fullscreen && !current.drivingSafety.isVehicleMoving
            current.copy(isFullscreen = allowed)
        }
    }

    fun toggleAspectMode() {
        _uiState.update { current ->
            val next = if (current.aspectMode == VideoAspectMode.FIT) {
                VideoAspectMode.FILL
            } else {
                VideoAspectMode.FIT
            }
            current.copy(aspectMode = next)
        }
    }

    fun playNextVideo(): Boolean {
        val current = _uiState.value
        val list = current.filteredVideos.ifEmpty { current.allVideos }
        val active = current.activeVideo ?: return false
        val index = list.indexOfFirst { it.uriString == active.uriString }
        if (index < 0 || list.size <= 1) return false
        val nextItem = list[(index + 1) % list.size]
        selectVideoForPlayback(nextItem)
        return true
    }

    fun playPreviousVideo(): Boolean {
        val current = _uiState.value
        val list = current.filteredVideos.ifEmpty { current.allVideos }
        val active = current.activeVideo ?: return false
        val index = list.indexOfFirst { it.uriString == active.uriString }
        if (index < 0 || list.size <= 1) return false
        val prevItem = list[(index - 1 + list.size) % list.size]
        selectVideoForPlayback(prevItem)
        return true
    }

    fun savePlaybackProgress(uriString: String, positionMs: Long, durationMs: Long) {
        repository.resumeStore.saveResumePosition(uriString, positionMs, durationMs)
        if (durationMs > 0L) {
            _uiState.update { current ->
                val updatedAll = current.allVideos.map { item ->
                    if (item.uriString == uriString) {
                        item.copy(
                            durationMs = durationMs,
                            resumePositionMs = if (VideoResumeStore.shouldSaveResumePosition(positionMs, durationMs)) {
                                positionMs
                            } else {
                                0L
                            }
                        )
                    } else {
                        item
                    }
                }
                current.copy(
                    allVideos = updatedAll,
                    filteredVideos = filterVideos(updatedAll, current.selectedFolderKey)
                )
            }
        }
    }

    fun onVideoCompleted(uriString: String) {
        repository.resumeStore.clearResumePosition(uriString)
        syncResumePositionsIntoState()
    }

    fun onPlaybackException(error: PlaybackException) {
        val active = _uiState.value.activeVideo
        val sourceStillReadable = active != null && repository.isUriReadable(Uri.parse(active.uriString))
        val mapped = classifyPlaybackError(error, sourceStillReadable)
        _uiState.update { current ->
            current.copy(
                playbackError = mapped,
                isFullscreen = false
            )
        }
        if (mapped.isStorageRemoved) {
            refreshLibrary()
        }
    }

    fun dismissStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    suspend fun loadThumbnail(uriString: String): Bitmap? =
        repository.loadVideoThumbnail(uriString)

    suspend fun loadDurationMs(uriString: String): Long =
        repository.loadVideoDurationMs(uriString)

    private fun handleStorageRemoved() {
        val active = _uiState.value.activeVideo
        if (active != null && !repository.isUriReadable(Uri.parse(active.uriString))) {
            _uiState.update { current ->
                current.copy(
                    isFullscreen = false,
                    playbackError = VideoPlaybackError(
                        title = "USB Storage Removed",
                        detail = "The USB drive containing \"${active.displayName}\" was disconnected. Reconnect the drive or select another video.",
                        isStorageRemoved = true
                    ),
                    statusNotice = "USB storage disconnected"
                )
            }
        } else {
            _uiState.update { it.copy(statusNotice = "USB storage disconnected") }
        }
        refreshLibrary()
    }

    private fun syncResumePositionsIntoState() {
        val map = repository.resumeStore.loadResumePositions()
        _uiState.update { current ->
            val updatedAll = current.allVideos.map { item ->
                item.copy(resumePositionMs = map[item.uriString] ?: 0L)
            }
            current.copy(
                allVideos = updatedAll,
                filteredVideos = filterVideos(updatedAll, current.selectedFolderKey)
            )
        }
    }

    companion object {
        fun filterVideos(
            videos: List<VideoLibraryItem>,
            selectedFolderKey: String
        ): List<VideoLibraryItem> = when (selectedFolderKey) {
            VideoFolderFilter.ALL -> videos
            VideoFolderFilter.USB_ONLY -> videos.filter { it.origin == VideoSourceOrigin.USB_DRIVE }
            VideoFolderFilter.INTERNAL_ONLY -> videos.filter { it.origin != VideoSourceOrigin.USB_DRIVE }
            else -> videos.filter { it.folderKey == selectedFolderKey }
        }

        private fun isValidFolderSelection(
            key: String,
            folders: List<VideoFolderItem>
        ): Boolean {
            if (key == VideoFolderFilter.ALL ||
                key == VideoFolderFilter.USB_ONLY ||
                key == VideoFolderFilter.INTERNAL_ONLY
            ) {
                return true
            }
            return folders.any { it.folderKey == key }
        }

        fun classifyPlaybackError(
            error: PlaybackException,
            sourceStillReadable: Boolean
        ): VideoPlaybackError {
            if (!sourceStillReadable) {
                return VideoPlaybackError(
                    title = "Storage Disconnected",
                    detail = "The video file could no longer be read. If it was on a USB pen drive, reconnect the drive and refresh your library.",
                    isStorageRemoved = true
                )
            }
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> VideoPlaybackError(
                    title = "Unable to Read Video",
                    detail = "The storage device or file became unavailable (${error.errorCodeName}).",
                    isStorageRemoved = true
                )
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> VideoPlaybackError(
                    title = "Unsupported Video Format",
                    detail = "This head unit's hardware/software codecs cannot decode this video format (${error.errorCodeName}). Try MP4 (H.264/AAC) or another compatible file.",
                    isStorageRemoved = false
                )
                else -> VideoPlaybackError(
                    title = "Playback Interrupted",
                    detail = "AutoDeck could not play this video (${error.errorCodeName}).",
                    isStorageRemoved = false
                )
            }
        }
    }
}
