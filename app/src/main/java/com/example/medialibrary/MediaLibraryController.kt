package com.example.medialibrary

import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import com.example.music.UsbMusicLibraryRepository
import com.example.video.VideoLibraryItem
import com.example.video.VideoLibraryRepository
import com.example.video.VideoSourceOrigin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates offline music + video scanning across existing SAF roots and scoped MediaStore,
 * eliminates duplicates, persists local metadata & playlists, and automatically refreshes
 * when USB storage is mounted or removed. Zero internet connection or broad storage permissions needed.
 */
class MediaLibraryController(
    context: Context,
    private val audioRepo: UsbMusicLibraryRepository = UsbMusicLibraryRepository(context),
    private val videoRepo: VideoLibraryRepository = VideoLibraryRepository(context),
    private val store: MediaLibraryStore = MediaLibraryStore(context)
) {
    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(MediaLibraryUiState())
    val uiState: StateFlow<MediaLibraryUiState> = _uiState.asStateFlow()

    private var storageReceiver: BroadcastReceiver? = null
    private var scanJob: Job? = null
    private var delayedRefreshJob: Job? = null

    init {
        val cached = store.loadCachedIndex()
        val playlists = store.loadPlaylists()
        val sortOption = store.loadSortOption()
        val favourites = audioRepo.store.loadFavourites()
        _uiState.value = MediaLibraryUiState(
            audioTracks = cached.audioTracks,
            videos = cached.videos,
            playlists = playlists,
            favouriteUris = favourites,
            sortOption = sortOption,
            lastScanEpochMs = cached.lastScanEpochMs,
            duplicatesRemoved = cached.duplicatesRemoved,
            audioRoots = audioRepo.store.loadStorageRoots(),
            videoRoots = videoRepo.resumeStore.loadStorageRoots(),
            detectedVolumes = audioRepo.detectMountedVolumes()
        )
    }

    fun start() {
        if (storageReceiver == null) {
            storageReceiver = audioRepo.registerStorageMonitor(
                onStorageMounted = { scheduleUsbRefresh("USB storage connected — refreshing media library…") },
                onStorageRemoved = { scheduleUsbRefresh("USB storage removed — updating media library…") }
            )
        }
        refreshLibrary(userNotice = null)
    }

    fun stop() {
        storageReceiver?.let { audioRepo.unregisterStorageMonitor(it) }
        storageReceiver = null
        delayedRefreshJob?.cancel()
    }

    fun destroy() {
        stop()
        scanJob?.cancel()
        scope.cancel()
    }

    private fun scheduleUsbRefresh(notice: String) {
        _uiState.update { it.copy(statusNotice = notice, errorMessage = null) }
        delayedRefreshJob?.cancel()
        delayedRefreshJob = scope.launch {
            delay(USB_DEBOUNCE_MS)
            refreshLibrary(userNotice = null, isUsbEvent = true)
        }
    }

    fun createVolumeAccessIntent(volumeId: String): Intent =
        audioRepo.createVolumeAccessIntent(volumeId)

    fun createGenericFolderPickerIntent(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }

    /**
     * Links a selected SAF folder tree for BOTH audio & video scanning so users only grant
     * access once per USB pen drive or local folder.
     */
    fun onMediaFolderTreeSelected(treeUri: Uri?) {
        if (treeUri == null) return
        val audioRoot = audioRepo.registerFolderTree(treeUri)
        videoRepo.registerFolderTree(treeUri)
        refreshLibrary(userNotice = "Linked \"${audioRoot.label}\" for music & video scanning.")
    }

    fun onRemoveAudioAndVideoRoot(treeUri: String) {
        audioRepo.removeFolderRoot(treeUri)
        videoRepo.removeFolderRoot(treeUri)
        refreshLibrary(userNotice = "Folder unlinked from Media Library Manager.")
    }

    fun refreshLibrary(
        userNotice: String? = "Scanning local & USB media…",
        isUsbEvent: Boolean = false
    ) {
        scanJob?.cancel()
        _uiState.update {
            it.copy(
                isScanning = true,
                statusNotice = userNotice ?: it.statusNotice,
                errorMessage = null
            )
        }
        scanJob = scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val audioScan = audioRepo.scanLibrary()
                    val videoScan = videoRepo.scanLibrary()
                    val scopedVideos = queryLocalMediaStoreVideos()
                    val dedupedAudio = MediaLibraryDeduplicator.deduplicateAudio(audioScan.tracks)
                    val dedupedVideos = MediaLibraryDeduplicator.deduplicateVideos(
                        videoScan.videos + scopedVideos
                    )
                    ScanBundle(
                        audioScanRoots = audioScan.roots,
                        detectedVolumes = audioScan.detectedVolumes,
                        videoScanRoots = videoScan.roots,
                        audioTracks = dedupedAudio.items,
                        videos = dedupedVideos.items,
                        duplicatesRemoved = dedupedAudio.duplicatesRemoved + dedupedVideos.duplicatesRemoved,
                        scannedAtMs = System.currentTimeMillis()
                    )
                }
            }

            result.onSuccess { bundle ->
                val snapshot = MediaLibraryIndexSnapshot(
                    audioTracks = bundle.audioTracks,
                    videos = bundle.videos,
                    lastScanEpochMs = bundle.scannedAtMs,
                    duplicatesRemoved = bundle.duplicatesRemoved
                )
                store.saveCachedIndex(snapshot)

                val notice = buildString {
                    if (isUsbEvent) {
                        append("USB updated: ")
                    }
                    append("${bundle.audioTracks.size} songs, ${bundle.videos.size} videos")
                    if (bundle.duplicatesRemoved > 0) {
                        append(" (${bundle.duplicatesRemoved} duplicates skipped)")
                    }
                }

                _uiState.update { cur ->
                    val validFolderKeys = MediaLibraryFilterAndSorter.buildUnifiedFolders(
                        bundle.audioTracks,
                        bundle.videos
                    ).mapTo(HashSet()) { it.folderKey }
                    val validArtistKeys = bundle.audioTracks.mapTo(HashSet()) { it.artist.lowercase() }
                    val validAlbumKeys = bundle.audioTracks.mapTo(HashSet()) { it.album.lowercase() }
                    cur.copy(
                        audioTracks = bundle.audioTracks,
                        videos = bundle.videos,
                        favouriteUris = audioRepo.store.loadFavourites(),
                        audioRoots = bundle.audioScanRoots,
                        videoRoots = bundle.videoScanRoots,
                        detectedVolumes = bundle.detectedVolumes,
                        selectedFolderKey = cur.selectedFolderKey?.takeIf { it in validFolderKeys },
                        selectedArtistKey = cur.selectedArtistKey?.takeIf { it in validArtistKeys },
                        selectedAlbumKey = cur.selectedAlbumKey?.takeIf { it in validAlbumKeys },
                        isScanning = false,
                        lastScanEpochMs = bundle.scannedAtMs,
                        duplicatesRemoved = bundle.duplicatesRemoved,
                        statusNotice = notice,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        errorMessage = "Media scan interrupted: ${err.localizedMessage ?: "Storage unavailable"}"
                    )
                }
            }
        }
    }

    /**
     * Queries scoped [MediaStore.Video.Media] without requesting broad storage permissions.
     */
    private fun queryLocalMediaStoreVideos(): List<VideoLibraryItem> {
        val result = mutableListOf<VideoLibraryItem>()
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val resumeMap = videoRepo.resumeStore.loadResumePositions()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED
        )
        runCatching {
            contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val durIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)

                while (cursor.moveToNext() && result.size < 200) {
                    if (idIdx < 0) continue
                    val id = cursor.getLong(idIdx)
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    if (displayName.isBlank() || !VideoLibraryRepository.isSupportedVideo(displayName, mimeType)) {
                        continue
                    }
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    result.add(
                        VideoLibraryItem(
                            uriString = contentUri,
                            displayName = displayName,
                            folderKey = LOCAL_VIDEO_FOLDER_KEY,
                            folderName = "Local Device",
                            rootTreeUri = null,
                            origin = VideoSourceOrigin.INTERNAL_STORAGE,
                            mimeType = mimeType.ifBlank { VideoLibraryRepository.inferMimeTypeFromName(displayName) },
                            sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L,
                            durationMs = if (durIdx >= 0) cursor.getLong(durIdx).coerceAtLeast(0L) else 0L,
                            resumePositionMs = resumeMap[contentUri] ?: 0L,
                            lastModifiedMs = if (modIdx >= 0) cursor.getLong(modIdx).coerceAtLeast(0L) * 1000L else 0L
                        )
                    )
                }
            }
        }
        return result
    }

    fun selectTab(tab: MediaLibraryTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                selectedArtistKey = null,
                selectedAlbumKey = null,
                selectedFolderKey = null,
                selectedPlaylistId = null
            )
        }
    }

    fun setSourceFilter(filter: MediaLibrarySourceFilter) {
        _uiState.update { it.copy(sourceFilter = filter) }
    }

    fun setSortOption(option: MediaSortOption) {
        store.saveSortOption(option)
        _uiState.update { it.copy(sortOption = option) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectArtist(artistKey: String?) {
        _uiState.update { it.copy(selectedArtistKey = artistKey) }
    }

    fun selectAlbum(albumKey: String?) {
        _uiState.update { it.copy(selectedAlbumKey = albumKey) }
    }

    fun selectFolder(folderKey: String?) {
        _uiState.update { it.copy(selectedFolderKey = folderKey) }
    }

    fun selectPlaylist(playlistId: String?) {
        _uiState.update { it.copy(selectedPlaylistId = playlistId) }
    }

    fun toggleFavourite(uriString: String) {
        val updated = audioRepo.store.toggleFavourite(uriString)
        _uiState.update { it.copy(favouriteUris = updated) }
    }

    fun createPlaylist(name: String, initialTrackUris: List<String> = emptyList()) {
        val updated = MediaLibraryPlaylistOps.createPlaylist(_uiState.value.playlists, name, initialTrackUris)
        if (updated == _uiState.value.playlists) return
        store.savePlaylists(updated)
        _uiState.update {
            it.copy(
                playlists = updated,
                statusNotice = "Created playlist \"${name.trim()}\"."
            )
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val updated = MediaLibraryPlaylistOps.renamePlaylist(_uiState.value.playlists, playlistId, newName)
        if (updated == _uiState.value.playlists) return
        store.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated, statusNotice = "Playlist renamed.") }
    }

    fun deletePlaylist(playlistId: String) {
        val updated = MediaLibraryPlaylistOps.deletePlaylist(_uiState.value.playlists, playlistId)
        store.savePlaylists(updated)
        _uiState.update {
            it.copy(
                playlists = updated,
                selectedPlaylistId = if (it.selectedPlaylistId == playlistId) null else it.selectedPlaylistId,
                statusNotice = "Playlist deleted."
            )
        }
    }

    fun addTracksToPlaylist(playlistId: String, trackUris: List<String>) {
        val updated = MediaLibraryPlaylistOps.addTracksToPlaylist(_uiState.value.playlists, playlistId, trackUris)
        store.savePlaylists(updated)
        val count = trackUris.distinct().size
        _uiState.update {
            it.copy(
                playlists = updated,
                statusNotice = if (count == 1) "Added song to playlist." else "Added $count songs to playlist."
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackUri: String) {
        val updated = MediaLibraryPlaylistOps.removeTrackFromPlaylist(_uiState.value.playlists, playlistId, trackUri)
        store.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated) }
    }

    fun moveTrackInPlaylist(playlistId: String, trackUri: String, delta: Int) {
        val updated = MediaLibraryPlaylistOps.moveTrack(_uiState.value.playlists, playlistId, trackUri, delta)
        store.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(statusNotice = null, errorMessage = null) }
    }

    private data class ScanBundle(
        val audioScanRoots: List<com.example.music.MusicStorageRoot>,
        val detectedVolumes: List<com.example.music.DetectedUsbAudioVolume>,
        val videoScanRoots: List<com.example.video.VideoStorageRoot>,
        val audioTracks: List<com.example.music.UsbAudioTrack>,
        val videos: List<VideoLibraryItem>,
        val duplicatesRemoved: Int,
        val scannedAtMs: Long
    )

    companion object {
        private const val LOCAL_VIDEO_FOLDER_KEY = "autodeck::local_device_video_mediastore"
        private const val USB_DEBOUNCE_MS = 900L
    }
}
