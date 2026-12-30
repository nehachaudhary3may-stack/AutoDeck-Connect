package com.example.usb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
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

/**
 * Lifecycle-aware controller for AutoDeck's USB File Centre.
 * Safely handles USB attach/removal mid-scan or mid-preview without crashing.
 */
class UsbFileCentreController(
    private val context: Context,
    private val repository: UsbFileCentreRepository = UsbFileCentreRepository(context)
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var scanJob: Job? = null
    private var previewJob: Job? = null
    private var metadataJob: Job? = null
    private var monitorReceiver: BroadcastReceiver? = null
    private var started = false
    private var preferences: UsbLibraryPreferences = UsbLibraryPreferences()

    private val _uiState = MutableStateFlow(UsbFileCentreUiState())
    val uiState: StateFlow<UsbFileCentreUiState> = _uiState.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    fun start() {
        if (started) return
        started = true
        preferences = repository.loadPreferences()
        val recent = repository.loadRecentMedia()
        _uiState.update { state ->
            state.copy(
                selectedCategory = preferences.lastSelectedCategory,
                sortOption = preferences.selectedSortOption,
                autoRefreshOnReconnect = preferences.autoRefreshOnReconnect,
                rememberLastFolder = preferences.rememberLastFolder,
                recentMedia = recent
            )
        }
        monitorReceiver = repository.registerStorageMonitor(
            onStorageMounted = {
                if (preferences.autoRefreshOnReconnect) {
                    refresh(noticeOnChange = "USB storage connected — library refreshed.")
                } else {
                    _uiState.update {
                        it.copy(noticeMessage = "USB storage connected. Tap Refresh to update library.")
                    }
                }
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
        repository.unregisterStorageMonitor(monitorReceiver)
        monitorReceiver = null
    }

    fun destroy() {
        stop()
        scanJob?.cancel()
        previewJob?.cancel()
        metadataJob?.cancel()
        _previewBitmap.value = null
        scope.cancel()
    }

    fun createVolumeAccessIntent(volumeId: String): Intent =
        repository.createVolumeAccessIntent(volumeId)

    fun createGenericFolderPickerIntent(): Intent =
        repository.createGenericFolderPickerIntent()

    fun refresh(noticeOnChange: String? = null) {
        val savedRoots = repository.loadLinkedRoots()
        val (devices, refreshedRoots) = repository.detectDevicesAndRefreshRoots(savedRoots)
        val currentActive = _uiState.value.activeRoot
        val preferredRoot = if (preferences.rememberLastFolder && preferences.lastRootTreeUri.isNotBlank()) {
            refreshedRoots.firstOrNull { it.treeUri == preferences.lastRootTreeUri && it.isAvailable }
        } else null
        val nextActive = when {
            currentActive != null -> refreshedRoots.firstOrNull { it.treeUri == currentActive.treeUri && it.isAvailable }
                ?: preferredRoot
                ?: refreshedRoots.firstOrNull { it.isAvailable }
            preferredRoot != null -> preferredRoot
            else -> refreshedRoots.firstOrNull { it.isRemovableUsb && it.isAvailable }
                ?: refreshedRoots.firstOrNull { it.isAvailable }
        }

        val (status, message) = resolveConnectionStatus(devices, refreshedRoots, nextActive)
        val activeChanged = nextActive?.treeUri != currentActive?.treeUri

        _uiState.update { state ->
            state.copy(
                connectionStatus = status,
                statusMessage = message,
                detectedDevices = devices,
                linkedRoots = refreshedRoots,
                activeRoot = nextActive,
                breadcrumbs = if (activeChanged) emptyList() else state.breadcrumbs,
                entries = if (nextActive == null || activeChanged) emptyList() else state.entries,
                errorMessage = if (nextActive == null && currentActive != null) {
                    "Previously opened USB folder is no longer accessible."
                } else {
                    null
                },
                noticeMessage = noticeOnChange ?: state.noticeMessage,
                lastRefreshedEpochMs = System.currentTimeMillis()
            )
        }

        if (nextActive != null) {
            val startDocId = if (!activeChanged && _uiState.value.breadcrumbs.isNotEmpty()) {
                _uiState.value.breadcrumbs.last().documentId
            } else {
                repository.getRootDocumentId(nextActive.treeUri)
            }
            if (startDocId != null) {
                val activeCat = _uiState.value.selectedCategory
                if (activeCat != UsbFileCategory.ALL && activeCat != UsbFileCategory.OTHER) {
                    _uiState.update { state ->
                        if (state.breadcrumbs.isEmpty()) {
                            state.copy(breadcrumbs = listOf(UsbFolderBreadcrumb(startDocId, nextActive.label)))
                        } else state
                    }
                    runCategoryScan(nextActive, startDocId, activeCat)
                } else {
                    loadActiveDirectory(nextActive, startDocId, resetBreadcrumbs = activeChanged || _uiState.value.breadcrumbs.isEmpty())
                }
            }
        }
    }

    fun onRootSelected(treeUri: Uri?) {
        if (treeUri == null) return
        runCatching {
            val root = repository.registerFolderTree(treeUri)
            val savedRoots = repository.loadLinkedRoots()
            val (devices, refreshedRoots) = repository.detectDevicesAndRefreshRoots(savedRoots)
            val matchedRoot = refreshedRoots.firstOrNull { it.treeUri == root.treeUri } ?: root
            val (status, message) = resolveConnectionStatus(devices, refreshedRoots, matchedRoot)
            _uiState.update {
                it.copy(
                    connectionStatus = status,
                    statusMessage = message,
                    detectedDevices = devices,
                    linkedRoots = refreshedRoots,
                    activeRoot = matchedRoot,
                    selectedCategory = UsbFileCategory.ALL,
                    searchQuery = "",
                    errorMessage = null,
                    noticeMessage = "Connected folder: ${matchedRoot.label}"
                )
            }
            val rootDocId = repository.getRootDocumentId(matchedRoot.treeUri)
            if (rootDocId != null) {
                loadActiveDirectory(matchedRoot, rootDocId, resetBreadcrumbs = true)
            }
        }.onFailure { ex ->
            _uiState.update {
                it.copy(
                    connectionStatus = UsbConnectionStatus.ERROR,
                    errorMessage = ex.message ?: "Unable to grant access to the selected USB folder."
                )
            }
        }
    }

    fun selectRoot(root: UsbLinkedRoot) {
        if (!root.isAvailable) {
            _uiState.update {
                it.copy(errorMessage = "\"${root.label}\" is currently disconnected or unavailable.")
            }
            return
        }
        val rootDocId = repository.getRootDocumentId(root.treeUri) ?: run {
            _uiState.update {
                it.copy(errorMessage = "Unable to open \"${root.label}\". Please reconnect or grant access again.")
            }
            return
        }
        _uiState.update {
            it.copy(
                activeRoot = root,
                selectedCategory = UsbFileCategory.ALL,
                searchQuery = "",
                errorMessage = null
            )
        }
        loadActiveDirectory(root, rootDocId, resetBreadcrumbs = true)
    }

    fun requestRemoveRoot(root: UsbLinkedRoot) {
        _uiState.update { it.copy(pendingRemoveRoot = root) }
    }

    fun cancelRemoveRoot() {
        _uiState.update { it.copy(pendingRemoveRoot = null) }
    }

    fun confirmRemoveRoot() {
        val target = _uiState.value.pendingRemoveRoot ?: return
        repository.removeFolderRoot(target.treeUri)
        _uiState.update { state ->
            state.copy(
                pendingRemoveRoot = null,
                activeRoot = if (state.activeRoot?.treeUri == target.treeUri) null else state.activeRoot,
                activePhotoPreview = if (state.activePhotoPreview?.rootTreeUri == target.treeUri) null else state.activePhotoPreview,
                activeDocumentPreview = if (state.activeDocumentPreview?.rootTreeUri == target.treeUri) null else state.activeDocumentPreview,
                noticeMessage = "Removed \"${target.label}\" from AutoDeck (no files were deleted)."
            )
        }
        refresh()
    }

    fun openFolder(folder: UsbFileEntry) {
        val activeRoot = _uiState.value.activeRoot ?: return
        if (!folder.isDirectory) return
        _uiState.update { state ->
            state.copy(
                selectedCategory = UsbFileCategory.ALL,
                breadcrumbs = state.breadcrumbs + UsbFolderBreadcrumb(folder.documentId, folder.name),
                errorMessage = null
            )
        }
        loadActiveDirectory(activeRoot, folder.documentId, resetBreadcrumbs = false)
    }

    fun navigateUp(): Boolean {
        val state = _uiState.value
        val activeRoot = state.activeRoot ?: return false
        if (state.breadcrumbs.size <= 1) return false
        val newCrumbs = state.breadcrumbs.dropLast(1)
        _uiState.update {
            it.copy(breadcrumbs = newCrumbs, selectedCategory = UsbFileCategory.ALL, errorMessage = null)
        }
        loadActiveDirectory(activeRoot, newCrumbs.last().documentId, resetBreadcrumbs = false)
        return true
    }

    fun navigateToBreadcrumb(index: Int) {
        val state = _uiState.value
        val activeRoot = state.activeRoot ?: return
        if (index !in state.breadcrumbs.indices) return
        val newCrumbs = state.breadcrumbs.take(index + 1)
        _uiState.update {
            it.copy(breadcrumbs = newCrumbs, selectedCategory = UsbFileCategory.ALL, errorMessage = null)
        }
        loadActiveDirectory(activeRoot, newCrumbs.last().documentId, resetBreadcrumbs = false)
    }

    fun selectCategory(category: UsbFileCategory) {
        val state = _uiState.value
        val activeRoot = state.activeRoot
        updatePreferences(preferences.copy(lastSelectedCategory = category))
        _uiState.update { it.copy(selectedCategory = category, errorMessage = null) }
        if (activeRoot == null) return
        val currentDocId = state.breadcrumbs.lastOrNull()?.documentId
            ?: repository.getRootDocumentId(activeRoot.treeUri)
            ?: return

        if (category == UsbFileCategory.ALL || category == UsbFileCategory.OTHER) {
            loadActiveDirectory(activeRoot, currentDocId, resetBreadcrumbs = false)
        } else {
            runCategoryScan(activeRoot, currentDocId, category)
        }
    }

    fun selectSortOption(option: UsbSortOption) {
        updatePreferences(preferences.copy(selectedSortOption = option))
        _uiState.update { it.copy(sortOption = option) }
    }

    fun toggleAutoRefreshOnReconnect(enabled: Boolean) {
        updatePreferences(preferences.copy(autoRefreshOnReconnect = enabled))
        _uiState.update { it.copy(autoRefreshOnReconnect = enabled) }
    }

    fun toggleRememberLastFolder(enabled: Boolean) {
        updatePreferences(preferences.copy(rememberLastFolder = enabled))
        _uiState.update { it.copy(rememberLastFolder = enabled) }
    }

    fun recordRecentPlayed(entry: UsbFileEntry, metadataSummary: String = "") {
        if (entry.isDirectory || entry.uriString.isBlank()) return
        val existing = _uiState.value.recentMedia
        val previousSummary = existing.firstOrNull { it.uriString == entry.uriString }?.metadataSummary.orEmpty()
        val item = UsbRecentMediaItem(
            uriString = entry.uriString,
            rootTreeUri = entry.rootTreeUri,
            name = entry.name,
            category = entry.category,
            extension = entry.extension,
            mimeType = entry.mimeType,
            sizeBytes = entry.sizeBytes,
            playedAtMs = System.currentTimeMillis(),
            metadataSummary = metadataSummary.ifBlank { previousSummary }
        )
        val updated = (listOf(item) + existing.filterNot { it.uriString == entry.uriString })
            .take(UsbFileCentreStore.MAX_RECENT_MEDIA_ITEMS)
        repository.saveRecentMedia(updated)
        _uiState.update { it.copy(recentMedia = updated) }

        if (metadataSummary.isBlank() &&
            (entry.category == UsbFileCategory.MUSIC || entry.category == UsbFileCategory.VIDEO)
        ) {
            scope.launch {
                val meta = repository.readMediaMetadata(entry.uriString, entry.category) ?: return@launch
                val summary = meta.toSummary()
                if (summary.isBlank()) return@launch
                val enriched = _uiState.value.recentMedia.map {
                    if (it.uriString == entry.uriString) it.copy(metadataSummary = summary) else it
                }
                repository.saveRecentMedia(enriched)
                _uiState.update { it.copy(recentMedia = enriched) }
            }
        }
    }

    fun clearRecentMedia() {
        repository.saveRecentMedia(emptyList())
        _uiState.update {
            it.copy(
                recentMedia = emptyList(),
                noticeMessage = "Cleared recently played history."
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query.take(80)) }
    }

    fun inspectSingleFile(uri: Uri?): UsbFileEntry? {
        if (uri == null) return null
        return repository.inspectSingleDocument(uri)
    }

    fun openPhotoPreview(entry: UsbFileEntry) {
        val photosInView = _uiState.value.visibleEntries.filter {
            !it.isDirectory && it.category == UsbFileCategory.PHOTOS
        }.ifEmpty { listOf(entry) }

        previewJob?.cancel()
        _previewBitmap.value = null
        _uiState.update {
            it.copy(
                activePhotoPreview = entry,
                photoPreviewList = photosInView,
                isPreviewLoading = true,
                previewError = null
            )
        }
        previewJob = scope.launch {
            val bitmap = repository.loadPhotoBitmap(entry.uriString)
            if (_uiState.value.activePhotoPreview?.uriString != entry.uriString) return@launch
            if (bitmap != null) {
                _previewBitmap.value = bitmap
                _uiState.update { it.copy(isPreviewLoading = false, previewError = null) }
            } else {
                _uiState.update {
                    it.copy(
                        isPreviewLoading = false,
                        previewError = "Unable to decode this photo. The file may be unsupported or the USB drive was removed."
                    )
                }
            }
        }
    }

    fun navigatePhotoPreview(delta: Int) {
        val state = _uiState.value
        val list = state.photoPreviewList
        val current = state.activePhotoPreview ?: return
        if (list.size <= 1) return
        val idx = list.indexOfFirst { it.uriString == current.uriString }
        if (idx < 0) return
        val nextIdx = (idx + delta + list.size) % list.size
        openPhotoPreview(list[nextIdx])
    }

    fun openDocumentPreview(entry: UsbFileEntry) {
        previewJob?.cancel()
        _uiState.update {
            it.copy(
                activeDocumentPreview = entry,
                activeDocumentTextPreview = null,
                activeDocumentTruncated = false,
                isPreviewLoading = UsbFileCentreClassifier.isTextPreviewable(entry),
                previewError = null
            )
        }
        if (UsbFileCentreClassifier.isTextPreviewable(entry)) {
            previewJob = scope.launch {
                val res = repository.readTextPreview(entry.uriString)
                if (_uiState.value.activeDocumentPreview?.uriString != entry.uriString) return@launch
                res.onSuccess { preview ->
                    _uiState.update {
                        it.copy(
                            activeDocumentTextPreview = preview.text,
                            activeDocumentTruncated = preview.truncated,
                            isPreviewLoading = false,
                            previewError = null
                        )
                    }
                }.onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isPreviewLoading = false,
                            previewError = ex.message ?: "Unable to read document. The USB drive may have been removed."
                        )
                    }
                }
            }
        }
    }

    fun openFileDetails(entry: UsbFileEntry) {
        metadataJob?.cancel()
        val canReadMetadata = !entry.isDirectory &&
            (entry.category == UsbFileCategory.MUSIC || entry.category == UsbFileCategory.VIDEO)
        _uiState.update {
            it.copy(
                activeFileDetails = entry,
                activeFileMetadata = null,
                isMetadataLoading = canReadMetadata
            )
        }
        if (canReadMetadata) {
            metadataJob = scope.launch {
                val meta = repository.readMediaMetadata(entry.uriString, entry.category)
                if (_uiState.value.activeFileDetails?.uriString != entry.uriString) return@launch
                _uiState.update {
                    it.copy(
                        activeFileMetadata = meta,
                        isMetadataLoading = false
                    )
                }
            }
        }
    }

    fun closePreview() {
        previewJob?.cancel()
        metadataJob?.cancel()
        _previewBitmap.value = null
        _uiState.update {
            it.copy(
                activePhotoPreview = null,
                photoPreviewList = emptyList(),
                activeDocumentPreview = null,
                activeDocumentTextPreview = null,
                activeDocumentTruncated = false,
                activeFileDetails = null,
                activeFileMetadata = null,
                isMetadataLoading = false,
                isPreviewLoading = false,
                previewError = null
            )
        }
    }

    fun openWithSystemViewer(activityContext: Context, entry: UsbFileEntry) {
        repository.openWithSystemViewer(activityContext, entry).onFailure { ex ->
            _uiState.update {
                it.copy(errorMessage = ex.message ?: "Unable to open \"${entry.name}\".")
            }
        }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    /**
     * Handles physical USB disconnect/eject safely without crashing or leaving stale previews.
     */
    internal fun handleUsbRemoved() {
        scanJob?.cancel()
        previewJob?.cancel()
        metadataJob?.cancel()
        _previewBitmap.value = null

        val savedRoots = repository.loadLinkedRoots()
        val (devices, refreshedRoots) = repository.detectDevicesAndRefreshRoots(savedRoots)
        val previousActive = _uiState.value.activeRoot
        val stillValidActive = previousActive?.let { prev ->
            refreshedRoots.firstOrNull { it.treeUri == prev.treeUri && it.isAvailable }
        }
        val activeWasRemoved = previousActive != null && stillValidActive == null

        _uiState.update { state ->
            state.copy(
                connectionStatus = UsbConnectionStatus.REMOVED,
                statusMessage = if (activeWasRemoved) {
                    "\"${previousActive?.label}\" was safely disconnected. Reconnect to continue browsing."
                } else {
                    "USB storage device was removed."
                },
                detectedDevices = devices,
                linkedRoots = refreshedRoots,
                activeRoot = stillValidActive,
                breadcrumbs = if (activeWasRemoved) emptyList() else state.breadcrumbs,
                entries = if (activeWasRemoved) emptyList() else state.entries,
                isLoading = false,
                isCategoryScanActive = false,
                activePhotoPreview = if (activeWasRemoved) null else state.activePhotoPreview,
                activeDocumentPreview = if (activeWasRemoved) null else state.activeDocumentPreview,
                activeFileDetails = if (activeWasRemoved) null else state.activeFileDetails,
                activeFileMetadata = if (activeWasRemoved) null else state.activeFileMetadata,
                isMetadataLoading = false,
                isPreviewLoading = false,
                previewError = if (activeWasRemoved) "USB drive disconnected." else state.previewError,
                noticeMessage = "USB drive removed safely."
            )
        }
    }

    private fun updatePreferences(next: UsbLibraryPreferences) {
        preferences = next
        repository.savePreferences(next)
    }

    private fun loadActiveDirectory(
        root: UsbLinkedRoot,
        documentId: String,
        resetBreadcrumbs: Boolean
    ) {
        scanJob?.cancel()
        _uiState.update { state ->
            state.copy(
                isLoading = true,
                isCategoryScanActive = false,
                errorMessage = null,
                breadcrumbs = if (resetBreadcrumbs) listOf(UsbFolderBreadcrumb(documentId, root.label)) else state.breadcrumbs
            )
        }
        scanJob = scope.launch {
            when (val res = repository.listDirectoryChildren(root.treeUri, documentId)) {
                is FolderListResult.Success -> {
                    if (preferences.rememberLastFolder) {
                        updatePreferences(
                            preferences.copy(
                                lastRootTreeUri = root.treeUri,
                                lastDocumentId = documentId
                            )
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            entries = res.entries,
                            isLoading = false,
                            isCategoryScanActive = false,
                            breadcrumbs = state.breadcrumbs.ifEmpty {
                                listOf(UsbFolderBreadcrumb(res.rootDocumentId, root.label))
                            },
                            lastRefreshedEpochMs = System.currentTimeMillis()
                        )
                    }
                }
                is FolderListResult.AccessLost -> {
                    _uiState.update { state ->
                        state.copy(
                            entries = emptyList(),
                            isLoading = false,
                            isCategoryScanActive = false,
                            connectionStatus = UsbConnectionStatus.REMOVED,
                            statusMessage = res.reason,
                            errorMessage = res.reason
                        )
                    }
                }
                is FolderListResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            entries = emptyList(),
                            isLoading = false,
                            isCategoryScanActive = false,
                            connectionStatus = UsbConnectionStatus.ERROR,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    private fun runCategoryScan(
        root: UsbLinkedRoot,
        startDocumentId: String,
        category: UsbFileCategory
    ) {
        scanJob?.cancel()
        _uiState.update { it.copy(isLoading = true, isCategoryScanActive = true, errorMessage = null) }
        scanJob = scope.launch {
            when (val res = repository.scanCategoryEntries(root.treeUri, startDocumentId, category)) {
                is FolderListResult.Success -> {
                    _uiState.update {
                        it.copy(
                            entries = res.entries,
                            isLoading = false,
                            isCategoryScanActive = true,
                            lastRefreshedEpochMs = System.currentTimeMillis()
                        )
                    }
                }
                is FolderListResult.AccessLost -> {
                    _uiState.update {
                        it.copy(
                            entries = emptyList(),
                            isLoading = false,
                            isCategoryScanActive = false,
                            connectionStatus = UsbConnectionStatus.REMOVED,
                            statusMessage = res.reason,
                            errorMessage = res.reason
                        )
                    }
                }
                is FolderListResult.Error -> {
                    _uiState.update {
                        it.copy(
                            entries = emptyList(),
                            isLoading = false,
                            isCategoryScanActive = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    private fun resolveConnectionStatus(
        devices: List<UsbDetectedDevice>,
        roots: List<UsbLinkedRoot>,
        activeRoot: UsbLinkedRoot?
    ): Pair<UsbConnectionStatus, String> {
        val removableDevices = devices.filter { it.isRemovableUsb }
        val mountedRemovable = removableDevices.filter { it.isMounted }
        val readyRoots = roots.filter { it.isAvailable }
        return when {
            activeRoot != null && activeRoot.isAvailable && activeRoot.isRemovableUsb ->
                UsbConnectionStatus.CONNECTED_READY to "Browsing USB storage: ${activeRoot.label}"
            mountedRemovable.isNotEmpty() && readyRoots.none { it.isRemovableUsb } ->
                UsbConnectionStatus.CONNECTED_AWAITING_ACCESS to
                    "${mountedRemovable.size} USB drive detected. Tap Grant Access to browse files."
            activeRoot != null && activeRoot.isAvailable ->
                UsbConnectionStatus.CONNECTED_READY to "Browsing folder: ${activeRoot.label}"
            removableDevices.any { it.isRawPeripheralOnly } ->
                UsbConnectionStatus.CONNECTED_AWAITING_ACCESS to
                    "USB device detected — waiting for Android to mount storage."
            else ->
                UsbConnectionStatus.NO_DEVICE to
                    "No USB drive detected. Insert a USB pen drive or choose a folder to browse."
        }
    }
}
