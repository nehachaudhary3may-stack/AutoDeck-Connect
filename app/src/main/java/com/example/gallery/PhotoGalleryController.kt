package com.example.gallery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.example.usb.FolderListResult
import com.example.usb.UsbFileCategory
import com.example.usb.UsbFileCentreRepository
import com.example.usb.UsbFolderBreadcrumb
import com.example.usb.UsbLinkedRoot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lifecycle-aware controller for Photo Gallery Studio.
 * Reuses [UsbFileCentreRepository] for zero-broad-permission SAF folder/USB browsing and
 * live USB attach/detach handling, plus Android Photo Picker URIs stored locally.
 */
class PhotoGalleryController(
    private val context: Context,
    private val usbRepository: UsbFileCentreRepository = UsbFileCentreRepository(context),
    private val galleryStore: PhotoGalleryStore = PhotoGalleryStore(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var scanJob: Job? = null
    private var viewerJob: Job? = null
    private var monitorReceiver: BroadcastReceiver? = null
    private var started = false

    private val thumbnailCache = object : LruCache<String, Bitmap>(MAX_THUMB_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val _uiState = MutableStateFlow(PhotoGalleryUiState())
    val uiState: StateFlow<PhotoGalleryUiState> = _uiState.asStateFlow()

    private val _viewerBitmap = MutableStateFlow<Bitmap?>(null)
    val viewerBitmap: StateFlow<Bitmap?> = _viewerBitmap.asStateFlow()

    fun start() {
        if (started) return
        started = true
        monitorReceiver = usbRepository.registerStorageMonitor(
            onStorageMounted = {
                refresh(notice = "USB storage connected — refreshed available drives.")
            },
            onStorageRemoved = {
                handleUsbRemoved()
            }
        )
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        usbRepository.unregisterStorageMonitor(monitorReceiver)
        monitorReceiver = null
        pauseSlideshow()
    }

    fun destroy() {
        stop()
        scanJob?.cancel()
        viewerJob?.cancel()
        _viewerBitmap.value = null
        thumbnailCache.evictAll()
        scope.cancel()
    }

    fun createVolumeAccessIntent(volumeId: String): Intent =
        usbRepository.createVolumeAccessIntent(volumeId)

    fun createGenericFolderPickerIntent(): Intent =
        usbRepository.createGenericFolderPickerIntent()

    fun refresh(notice: String? = null) {
        scanJob?.cancel()
        val savedRoots = usbRepository.loadLinkedRoots()
        val (devices, refreshedRoots) = usbRepository.detectDevicesAndRefreshRoots(savedRoots)
        val picked = galleryStore.loadPickedPhotos()

        val currentSource = _uiState.value.activeSource
        val currentRoot = _uiState.value.activeRoot
        val nextRoot = when (currentSource) {
            GalleryActiveSource.FOLDER_ROOT -> refreshedRoots.firstOrNull {
                it.treeUri == currentRoot?.treeUri && it.isAvailable
            }
            else -> null
        }

        val resolvedSource = when {
            currentSource == GalleryActiveSource.FOLDER_ROOT && nextRoot == null -> GalleryActiveSource.ALL_LINKED
            else -> currentSource
        }

        _uiState.update { state ->
            state.copy(
                detectedDevices = devices,
                linkedRoots = refreshedRoots,
                activeSource = resolvedSource,
                activeRoot = nextRoot,
                pickedPhotos = picked,
                breadcrumbs = if (resolvedSource != GalleryActiveSource.FOLDER_ROOT) emptyList() else state.breadcrumbs,
                noticeMessage = notice ?: state.noticeMessage,
                errorMessage = if (currentSource == GalleryActiveSource.FOLDER_ROOT && nextRoot == null && currentRoot != null) {
                    "\"${currentRoot.label}\" is disconnected or unavailable."
                } else {
                    null
                },
                lastRefreshedEpochMs = System.currentTimeMillis()
            )
        }

        loadCurrentSource()
    }

    fun onFolderRootSelected(treeUri: Uri?) {
        if (treeUri == null) return
        runCatching {
            val root = usbRepository.registerFolderTree(treeUri)
            val (devices, refreshedRoots) = usbRepository.detectDevicesAndRefreshRoots(usbRepository.loadLinkedRoots())
            val matched = refreshedRoots.firstOrNull { it.treeUri == root.treeUri } ?: root
            _uiState.update {
                it.copy(
                    detectedDevices = devices,
                    linkedRoots = refreshedRoots,
                    activeSource = GalleryActiveSource.FOLDER_ROOT,
                    activeRoot = matched,
                    breadcrumbs = emptyList(),
                    errorMessage = null,
                    noticeMessage = "Connected folder: ${matched.label}"
                )
            }
            loadCurrentSource()
        }.onFailure { ex ->
            _uiState.update {
                it.copy(errorMessage = ex.message ?: "Unable to access the selected folder.")
            }
        }
    }

    fun onPickedPhotosSelected(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val existing = galleryStore.loadPickedPhotos().toMutableList()
        var addedCount = 0
        uris.forEach { uri ->
            val entry = usbRepository.inspectSingleDocument(uri) ?: return@forEach
            val item = PhotoGalleryItem(
                uriString = entry.uriString,
                documentId = entry.documentId,
                rootTreeUri = "",
                name = entry.name,
                mimeType = entry.mimeType.ifBlank { "image/*" },
                sizeBytes = entry.sizeBytes,
                lastModifiedMs = System.currentTimeMillis(),
                relativeFolder = "Picked Photos",
                isPickedPhoto = true,
                isAvailable = true
            )
            if (existing.none { it.uriString == item.uriString }) {
                existing.add(0, item)
                addedCount++
            }
        }
        galleryStore.savePickedPhotos(existing)
        _uiState.update {
            it.copy(
                pickedPhotos = existing,
                activeSource = if (it.activeSource == GalleryActiveSource.FOLDER_ROOT && it.photos.isEmpty()) {
                    GalleryActiveSource.PICKED_PHOTOS
                } else {
                    it.activeSource
                },
                errorMessage = null,
                noticeMessage = if (addedCount > 0) {
                    "Added $addedCount ${if (addedCount == 1) "photo" else "photos"} from Photo Picker."
                } else {
                    "Selected photos are already in the gallery."
                }
            )
        }
        loadCurrentSource()
    }

    fun removePickedPhoto(uriString: String) {
        val updated = galleryStore.loadPickedPhotos().filterNot { it.uriString == uriString }
        galleryStore.savePickedPhotos(updated)
        thumbnailCache.remove(uriString)
        _uiState.update {
            it.copy(
                pickedPhotos = updated,
                photos = it.photos.filterNot { p -> p.uriString == uriString },
                viewerIndex = null,
                isSlideshowPlaying = false,
                noticeMessage = "Removed photo reference from gallery (original file untouched)."
            )
        }
    }

    fun selectAllLinked() {
        _uiState.update {
            it.copy(
                activeSource = GalleryActiveSource.ALL_LINKED,
                activeRoot = null,
                breadcrumbs = emptyList(),
                viewMode = PhotoViewMode.ALL_PHOTOS,
                errorMessage = null
            )
        }
        loadCurrentSource()
    }

    fun selectPickedPhotosOnly() {
        _uiState.update {
            it.copy(
                activeSource = GalleryActiveSource.PICKED_PHOTOS,
                activeRoot = null,
                breadcrumbs = emptyList(),
                viewMode = PhotoViewMode.ALL_PHOTOS,
                errorMessage = null
            )
        }
        loadCurrentSource()
    }

    fun selectRoot(root: UsbLinkedRoot) {
        if (!root.isAvailable) {
            _uiState.update {
                it.copy(errorMessage = "\"${root.label}\" is currently disconnected or unavailable.")
            }
            return
        }
        _uiState.update {
            it.copy(
                activeSource = GalleryActiveSource.FOLDER_ROOT,
                activeRoot = root,
                breadcrumbs = emptyList(),
                errorMessage = null
            )
        }
        loadCurrentSource()
    }

    fun requestRemoveRoot(root: UsbLinkedRoot) {
        _uiState.update { it.copy(pendingRemoveRoot = root) }
    }

    fun cancelRemoveRoot() {
        _uiState.update { it.copy(pendingRemoveRoot = null) }
    }

    fun confirmRemoveRoot() {
        val target = _uiState.value.pendingRemoveRoot ?: return
        usbRepository.removeFolderRoot(target.treeUri)
        thumbnailCache.evictAll()
        _uiState.update { state ->
            state.copy(
                pendingRemoveRoot = null,
                activeRoot = if (state.activeRoot?.treeUri == target.treeUri) null else state.activeRoot,
                activeSource = if (state.activeRoot?.treeUri == target.treeUri) {
                    GalleryActiveSource.ALL_LINKED
                } else {
                    state.activeSource
                },
                viewerIndex = null,
                isSlideshowPlaying = false,
                noticeMessage = "Unlinked \"${target.label}\" (no files were deleted)."
            )
        }
        refresh()
    }

    fun setSortOrder(order: PhotoSortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun setViewMode(mode: PhotoViewMode) {
        val current = _uiState.value
        val nextSource = if (mode == PhotoViewMode.FOLDERS && current.activeSource != GalleryActiveSource.FOLDER_ROOT) {
            val firstRoot = current.linkedRoots.firstOrNull { it.isAvailable }
            if (firstRoot != null) GalleryActiveSource.FOLDER_ROOT else current.activeSource
        } else {
            current.activeSource
        }
        val nextRoot = if (nextSource == GalleryActiveSource.FOLDER_ROOT) {
            current.activeRoot ?: current.linkedRoots.firstOrNull { it.isAvailable }
        } else null
        _uiState.update {
            it.copy(
                viewMode = mode,
                activeSource = nextSource,
                activeRoot = nextRoot,
                breadcrumbs = emptyList()
            )
        }
        loadCurrentSource()
    }

    fun openSubfolder(folder: PhotoGalleryFolderCard) {
        val root = _uiState.value.activeRoot ?: return
        val nextCrumbs = _uiState.value.breadcrumbs + UsbFolderBreadcrumb(
            documentId = folder.documentId,
            label = folder.name
        )
        _uiState.update {
            it.copy(
                viewMode = PhotoViewMode.FOLDERS,
                breadcrumbs = nextCrumbs,
                errorMessage = null
            )
        }
        loadFolderLevel(root, folder.documentId)
    }

    fun navigateToBreadcrumb(index: Int) {
        val root = _uiState.value.activeRoot ?: return
        val target = _uiState.value.breadcrumbs.getOrNull(index) ?: return
        val nextCrumbs = _uiState.value.breadcrumbs.take(index + 1)
        _uiState.update { it.copy(breadcrumbs = nextCrumbs, errorMessage = null) }
        loadFolderLevel(root, target.documentId)
    }

    fun navigateFolderUp() {
        val crumbs = _uiState.value.breadcrumbs
        if (crumbs.size <= 1) return
        navigateToBreadcrumb(crumbs.lastIndex - 1)
    }

    fun openViewerAt(index: Int) {
        val list = _uiState.value.visiblePhotos
        val clamped = index.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        if (list.isEmpty()) return
        _uiState.update {
            it.copy(
                viewerIndex = clamped,
                isSlideshowPlaying = false,
                viewerIsMissing = false,
                viewerError = null
            )
        }
        loadViewerPhoto(list[clamped])
    }

    fun closeViewer() {
        viewerJob?.cancel()
        _viewerBitmap.value = null
        _uiState.update {
            it.copy(
                viewerIndex = null,
                isSlideshowPlaying = false,
                viewerIsMissing = false,
                viewerError = null,
                viewerDimensionsText = null
            )
        }
    }

    fun stepViewer(delta: Int) {
        val state = _uiState.value
        val list = state.visiblePhotos
        val currentIdx = state.viewerIndex ?: return
        if (list.isEmpty()) {
            closeViewer()
            return
        }
        val rawNext = currentIdx + delta
        val nextIdx = when {
            rawNext in list.indices -> rawNext
            state.slideshowLoop -> ((rawNext % list.size) + list.size) % list.size
            else -> {
                _uiState.update { it.copy(isSlideshowPlaying = false) }
                return
            }
        }
        _uiState.update {
            it.copy(
                viewerIndex = nextIdx,
                viewerIsMissing = false,
                viewerError = null
            )
        }
        loadViewerPhoto(list[nextIdx])
    }

    fun toggleSlideshow() {
        val state = _uiState.value
        if (state.visiblePhotos.isEmpty()) return
        if (state.viewerIndex == null) {
            _uiState.update { it.copy(viewerIndex = 0, isSlideshowPlaying = true) }
            loadViewerPhoto(state.visiblePhotos.first())
        } else {
            _uiState.update { it.copy(isSlideshowPlaying = !it.isSlideshowPlaying) }
        }
    }

    fun pauseSlideshow() {
        _uiState.update { it.copy(isSlideshowPlaying = false) }
    }

    fun setSlideshowInterval(interval: SlideshowInterval) {
        _uiState.update { it.copy(slideshowInterval = interval) }
    }

    fun toggleSlideshowLoop() {
        _uiState.update { it.copy(slideshowLoop = !it.slideshowLoop) }
    }

    fun openWithSystemViewer(activityContext: Context, item: PhotoGalleryItem) {
        val result = usbRepository.openWithSystemViewer(activityContext, item.toUsbFileEntry())
        result.onFailure { ex ->
            _uiState.update { it.copy(viewerError = ex.message ?: "Unable to open this photo externally.") }
        }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(noticeMessage = null, errorMessage = null) }
    }

    suspend fun loadThumbnail(item: PhotoGalleryItem): Bitmap? {
        thumbnailCache.get(item.uriString)?.let { return it }
        val bmp = usbRepository.loadPhotoBitmap(item.uriString, THUMB_MAX_DIM_PX)
        if (bmp != null) {
            thumbnailCache.put(item.uriString, bmp)
        } else {
            markItemMissing(item.uriString)
        }
        return bmp
    }

    private fun markItemMissing(uriString: String) {
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map {
                    if (it.uriString == uriString) it.copy(isAvailable = false) else it
                }
            )
        }
    }

    private fun loadCurrentSource() {
        scanJob?.cancel()
        val state = _uiState.value
        when (state.activeSource) {
            GalleryActiveSource.PICKED_PHOTOS -> {
                val verified = state.pickedPhotos
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        subfolders = emptyList(),
                        photos = verified
                    )
                }
                verifyPickedAvailability(verified)
            }
            GalleryActiveSource.FOLDER_ROOT -> {
                val root = state.activeRoot ?: run {
                    _uiState.update { it.copy(isLoading = false, photos = emptyList(), subfolders = emptyList()) }
                    return
                }
                if (state.viewMode == PhotoViewMode.FOLDERS) {
                    val docId = state.breadcrumbs.lastOrNull()?.documentId
                        ?: usbRepository.getRootDocumentId(root.treeUri)
                        ?: return
                    if (state.breadcrumbs.isEmpty()) {
                        _uiState.update {
                            it.copy(breadcrumbs = listOf(UsbFolderBreadcrumb(docId, root.label)))
                        }
                    }
                    loadFolderLevel(root, docId)
                } else {
                    loadRecursiveRoot(root)
                }
            }
            GalleryActiveSource.ALL_LINKED -> {
                loadAllLinkedAndPicked(state.linkedRoots.filter { it.isAvailable }, state.pickedPhotos)
            }
        }
    }

    private fun verifyPickedAvailability(items: List<PhotoGalleryItem>) {
        if (items.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val checked = items.map { item ->
                val ok = runCatching {
                    context.contentResolver.openInputStream(Uri.parse(item.uriString))?.use { true } ?: false
                }.getOrDefault(false)
                item.copy(isAvailable = ok)
            }
            _uiState.update { state ->
                if (state.activeSource == GalleryActiveSource.PICKED_PHOTOS) {
                    state.copy(pickedPhotos = checked, photos = checked)
                } else {
                    state.copy(
                        pickedPhotos = checked,
                        photos = state.photos.map { existing ->
                            checked.firstOrNull { it.uriString == existing.uriString } ?: existing
                        }
                    )
                }
            }
        }
    }

    private fun loadAllLinkedAndPicked(roots: List<UsbLinkedRoot>, picked: List<PhotoGalleryItem>) {
        scanJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, subfolders = emptyList(), errorMessage = null) }
            val combined = mutableListOf<PhotoGalleryItem>()
            combined.addAll(picked)
            var lastError: String? = null
            for (root in roots) {
                val rootDocId = usbRepository.getRootDocumentId(root.treeUri) ?: continue
                when (val result = usbRepository.scanCategoryEntries(root.treeUri, rootDocId, UsbFileCategory.PHOTOS)) {
                    is FolderListResult.Success -> {
                        result.entries.forEach { entry ->
                            combined.add(
                                PhotoGalleryItem(
                                    uriString = entry.uriString,
                                    documentId = entry.documentId,
                                    rootTreeUri = entry.rootTreeUri,
                                    name = entry.name,
                                    mimeType = entry.mimeType,
                                    sizeBytes = entry.sizeBytes,
                                    lastModifiedMs = entry.lastModifiedMs,
                                    relativeFolder = if (entry.relativeFolder.isBlank()) root.label else "${root.label}/${entry.relativeFolder}",
                                    isPickedPhoto = false,
                                    isAvailable = true
                                )
                            )
                        }
                    }
                    is FolderListResult.AccessLost -> lastError = result.reason
                    is FolderListResult.Error -> lastError = result.message
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    photos = combined.distinctBy { p -> p.uriString },
                    errorMessage = if (combined.isEmpty()) lastError else null
                )
            }
            verifyPickedAvailability(picked)
        }
    }

    private fun loadRecursiveRoot(root: UsbLinkedRoot) {
        val rootDocId = usbRepository.getRootDocumentId(root.treeUri) ?: run {
            _uiState.update { it.copy(errorMessage = "Folder access expired. Please reconnect \"${root.label}\".") }
            return
        }
        scanJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, subfolders = emptyList(), errorMessage = null) }
            when (val result = usbRepository.scanCategoryEntries(root.treeUri, rootDocId, UsbFileCategory.PHOTOS)) {
                is FolderListResult.Success -> {
                    val items = result.entries.map { entry ->
                        PhotoGalleryItem(
                            uriString = entry.uriString,
                            documentId = entry.documentId,
                            rootTreeUri = entry.rootTreeUri,
                            name = entry.name,
                            mimeType = entry.mimeType,
                            sizeBytes = entry.sizeBytes,
                            lastModifiedMs = entry.lastModifiedMs,
                            relativeFolder = if (entry.relativeFolder.isBlank()) root.label else "${root.label}/${entry.relativeFolder}"
                        )
                    }
                    _uiState.update { it.copy(isLoading = false, photos = items) }
                }
                is FolderListResult.AccessLost -> {
                    _uiState.update { it.copy(isLoading = false, photos = emptyList(), errorMessage = result.reason) }
                }
                is FolderListResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, photos = emptyList(), errorMessage = result.message) }
                }
            }
        }
    }

    private fun loadFolderLevel(root: UsbLinkedRoot, documentId: String) {
        scanJob?.cancel()
        scanJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = usbRepository.listDirectoryChildren(root.treeUri, documentId)) {
                is FolderListResult.Success -> {
                    val folders = result.entries
                        .filter { it.isDirectory }
                        .sortedBy { it.name.lowercase() }
                        .map { PhotoGalleryFolderCard(it.documentId, it.name, it.rootTreeUri) }
                    val relFolder = _uiState.value.breadcrumbs.joinToString("/") { it.label }
                    val photos = result.entries
                        .filter { !it.isDirectory && it.category == UsbFileCategory.PHOTOS }
                        .map { entry ->
                            PhotoGalleryItem(
                                uriString = entry.uriString,
                                documentId = entry.documentId,
                                rootTreeUri = entry.rootTreeUri,
                                name = entry.name,
                                mimeType = entry.mimeType,
                                sizeBytes = entry.sizeBytes,
                                lastModifiedMs = entry.lastModifiedMs,
                                relativeFolder = relFolder
                            )
                        }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            subfolders = folders,
                            photos = photos
                        )
                    }
                }
                is FolderListResult.AccessLost -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            subfolders = emptyList(),
                            photos = emptyList(),
                            errorMessage = result.reason
                        )
                    }
                }
                is FolderListResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            subfolders = emptyList(),
                            photos = emptyList(),
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun loadViewerPhoto(item: PhotoGalleryItem) {
        viewerJob?.cancel()
        _viewerBitmap.value = null
        viewerJob = scope.launch {
            try {
                val (bmp, dims) = withContext(Dispatchers.IO) {
                    val uri = Uri.parse(item.uriString)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    val openedBounds = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, bounds)
                            true
                        } ?: false
                    }.getOrDefault(false)
                    if (!openedBounds || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                        return@withContext null to null
                    }
                    val dimText = "${bounds.outWidth} × ${bounds.outHeight}"
                    val decoded = usbRepository.loadPhotoBitmap(item.uriString, VIEWER_MAX_DIM_PX)
                    decoded to dimText
                }
                if (bmp == null) {
                    markItemMissing(item.uriString)
                    _uiState.update {
                        it.copy(
                            viewerIsMissing = true,
                            viewerDimensionsText = null,
                            viewerError = "File is missing, unreadable, or the USB drive was removed."
                        )
                    }
                } else {
                    _viewerBitmap.value = bmp
                    _uiState.update {
                        it.copy(
                            viewerIsMissing = false,
                            viewerError = null,
                            viewerDimensionsText = dims
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        viewerIsMissing = true,
                        viewerError = t.message ?: "Unable to load this photo."
                    )
                }
            }
        }
    }

    private fun handleUsbRemoved() {
        scanJob?.cancel()
        viewerJob?.cancel()
        val (devices, refreshedRoots) = usbRepository.detectDevicesAndRefreshRoots(usbRepository.loadLinkedRoots())
        val disconnectedUris = refreshedRoots.filterNot { it.isAvailable }.map { it.treeUri }.toSet()

        val activeViewer = _uiState.value.activeViewerPhoto
        val viewerAffected = activeViewer != null &&
            activeViewer.rootTreeUri.isNotBlank() &&
            activeViewer.rootTreeUri in disconnectedUris

        if (viewerAffected) {
            _viewerBitmap.value = null
        }
        thumbnailCache.evictAll()

        _uiState.update { state ->
            val activeLost = state.activeRoot?.treeUri in disconnectedUris
            state.copy(
                detectedDevices = devices,
                linkedRoots = refreshedRoots,
                activeRoot = if (activeLost) null else state.activeRoot,
                activeSource = if (activeLost) GalleryActiveSource.ALL_LINKED else state.activeSource,
                breadcrumbs = if (activeLost) emptyList() else state.breadcrumbs,
                subfolders = if (activeLost) emptyList() else state.subfolders,
                photos = state.photos.filterNot { it.rootTreeUri.isNotBlank() && it.rootTreeUri in disconnectedUris },
                isLoading = false,
                isSlideshowPlaying = if (viewerAffected) false else state.isSlideshowPlaying,
                viewerIsMissing = if (viewerAffected) true else state.viewerIsMissing,
                viewerError = if (viewerAffected) "USB drive removed while viewing this photo." else state.viewerError,
                errorMessage = if (disconnectedUris.isNotEmpty()) {
                    "USB drive disconnected — disconnected photos were cleared safely."
                } else {
                    state.errorMessage
                },
                noticeMessage = "USB storage removed."
            )
        }
    }

    companion object {
        private const val THUMB_MAX_DIM_PX = 384
        private const val VIEWER_MAX_DIM_PX = 1600
        private const val MAX_THUMB_CACHE_KB = 16 * 1024
    }
}
