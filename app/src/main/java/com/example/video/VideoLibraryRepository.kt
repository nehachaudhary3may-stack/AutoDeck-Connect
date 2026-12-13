package com.example.video

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Point
import android.hardware.usb.UsbManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Play-Policy-compliant media browser for USB pen drives and internal storage using Android's
 * Storage Access Framework (SAF) + [StorageManager] volume detection.
 *
 * Works natively from Android 9 (API 28) through Android 16 (API 36) without requesting
 * prohibited broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_VIDEO`).
 */
class VideoLibraryRepository(
    private val context: Context,
    val resumeStore: VideoResumeStore = VideoResumeStore(context)
) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    private val thumbnailCache = object : LruCache<String, Bitmap>(MAX_THUMBNAIL_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Detects currently mounted removable USB pen drives and internal storage via [StorageManager].
     */
    fun detectMountedVolumes(linkedRoots: List<VideoStorageRoot> = resumeStore.loadStorageRoots()): List<DetectedStorageVolume> {
        val storageManager = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            ?: return emptyList()
        val volumes = runCatching { storageManager.storageVolumes }.getOrDefault(emptyList())
        return volumes.mapNotNull { volume ->
            val state = runCatching { volume.state }.getOrNull()
            if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                return@mapNotNull null
            }
            val uuid = runCatching { volume.uuid }.getOrNull()
            val label = runCatching { volume.getDescription(appContext) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: if (volume.isRemovable) "USB Pen Drive" else "Internal Storage"
            val id = uuid ?: if (volume.isPrimary) "primary" else label
            val alreadyLinked = linkedRoots.any { root ->
                root.isAvailable && matchesVolume(root.treeUri, uuid, volume.isPrimary)
            }
            DetectedStorageVolume(
                id = id,
                label = label,
                isRemovableUsb = volume.isRemovable,
                isMounted = true,
                isAlreadyLinked = alreadyLinked
            )
        }.sortedByDescending { it.isRemovableUsb }
    }

    /**
     * Builds a system intent to request SAF read access directly to a specific detected storage
     * volume (e.g. a plugged-in USB pen drive). Works on Android 9 (API 28) and Android 10+.
     */
    @Suppress("DEPRECATION")
    fun createVolumeAccessIntent(volumeId: String): Intent {
        val storageManager = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val matchedVolume: StorageVolume? = storageManager?.let { sm ->
            runCatching { sm.storageVolumes }.getOrDefault(emptyList()).firstOrNull { vol ->
                val volId = runCatching { vol.uuid }.getOrNull()
                    ?: if (vol.isPrimary) "primary" else runCatching { vol.getDescription(appContext) }.getOrNull()
                volId == volumeId
            }
        }
        if (matchedVolume != null) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { matchedVolume.createOpenDocumentTreeIntent() }.getOrNull()
            } else {
                // Android 9 (API 28) scoped volume access / fallback to OpenDocumentTree
                runCatching { matchedVolume.createAccessIntent(null) }.getOrNull()
            }
            if (intent != null) return intent
        }
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }
    }

    /**
     * Registers a user-selected SAF folder tree (USB pen drive or internal folder) and takes
     * persistent read permission so AutoDeck can automatically scan it on future launches.
     */
    fun registerFolderTree(treeUri: Uri): VideoStorageRoot {
        runCatching {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val origin = inferOriginFromUri(treeUri)
        val label = resolveTreeDisplayLabel(treeUri, origin)
        val newRoot = VideoStorageRoot(
            treeUri = treeUri.toString(),
            label = label,
            origin = origin,
            isAvailable = true
        )
        val existing = resumeStore.loadStorageRoots().filterNot { it.treeUri == newRoot.treeUri }
        resumeStore.saveStorageRoots(listOf(newRoot) + existing)
        return newRoot
    }

    fun removeFolderRoot(treeUriString: String) {
        val updated = resumeStore.loadStorageRoots().filterNot { it.treeUri == treeUriString }
        resumeStore.saveStorageRoots(updated)
        runCatching {
            contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    /**
     * Resolves a single video chosen via [Intent.ACTION_OPEN_DOCUMENT] or Photo Picker, taking
     * persistable read permission when supported and storing it in recent videos.
     */
    suspend fun registerSingleDocumentVideo(uri: Uri): VideoLibraryItem? = withContext(Dispatchers.IO) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val item = inspectSingleVideoUri(uri) ?: return@withContext null
        resumeStore.saveRecentSingleVideo(item)
        item
    }

    /**
     * Scans all persisted SAF roots + valid recent single videos off the main thread.
     * Gracefully marks unplugged USB roots as unavailable without throwing.
     */
    suspend fun scanLibrary(): LibraryScanResult = withContext(Dispatchers.IO) {
        val resumePositions = resumeStore.loadResumePositions()
        val storedRoots = resumeStore.loadStorageRoots()
        val checkedRoots = mutableListOf<VideoStorageRoot>()
        val discoveredVideos = mutableListOf<VideoLibraryItem>()

        for (root in storedRoots) {
            val treeUri = Uri.parse(root.treeUri)
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            if (rootDocId == null) {
                checkedRoots.add(root.copy(isAvailable = false))
                continue
            }
            val scanOutcome = scanTreeRecursively(
                treeUri = treeUri,
                rootTreeUriString = root.treeUri,
                documentId = rootDocId,
                folderName = root.label,
                origin = root.origin,
                resumePositions = resumePositions,
                depth = 0
            )
            checkedRoots.add(root.copy(isAvailable = scanOutcome.rootAccessible))
            discoveredVideos.addAll(scanOutcome.videos)
        }

        // Include persisted single-file selections that are still readable
        val seenUris = discoveredVideos.mapTo(HashSet()) { it.uriString }
        for (single in resumeStore.loadRecentSingleVideos()) {
            if (single.uriString in seenUris) continue
            if (isUriReadable(Uri.parse(single.uriString))) {
                val updated = single.copy(
                    resumePositionMs = resumePositions[single.uriString] ?: 0L
                )
                discoveredVideos.add(updated)
                seenUris.add(updated.uriString)
            }
        }

        val sortedVideos = discoveredVideos.sortedWith(
            compareBy<VideoLibraryItem> { it.origin != VideoSourceOrigin.USB_DRIVE }
                .thenBy { it.folderName.lowercase(Locale.US) }
                .thenBy { it.displayName.lowercase(Locale.US) }
        )
        val folders = buildFolderList(sortedVideos)
        val detectedVolumes = detectMountedVolumes(checkedRoots)

        LibraryScanResult(
            roots = checkedRoots,
            detectedVolumes = detectedVolumes,
            folders = folders,
            videos = sortedVideos
        )
    }

    /**
     * Verifies whether a video URI is still readable (e.g. to detect mid-playback USB unplug).
     */
    fun isUriReadable(uri: Uri): Boolean {
        return runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    /**
     * Loads and caches a crisp video thumbnail off the main thread using DocumentsContract first
     * and falling back to [MediaMetadataRetriever] for universal codec/USB support.
     */
    suspend fun loadVideoThumbnail(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        thumbnailCache.get(uriString)?.let { return@withContext it }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null

        // 1. Fast path via SAF DocumentsContract thumbnail provider
        val docThumb = runCatching {
            DocumentsContract.getDocumentThumbnail(
                contentResolver,
                uri,
                Point(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT),
                null
            )
        }.getOrNull()

        val bitmap = docThumb ?: extractFrameWithRetriever(uri)
        if (bitmap != null) {
            thumbnailCache.put(uriString, bitmap)
        }
        bitmap
    }

    /**
     * Loads real duration metadata lazily if the SAF provider did not supply duration.
     */
    suspend fun loadVideoDurationMs(uriString: String): Long = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractFrameWithRetriever(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    1_500_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    THUMBNAIL_WIDTH,
                    THUMBNAIL_HEIGHT
                )
            } else {
                retriever.getFrameAtTime(
                    1_500_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            }
            frame ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun inspectSingleVideoUri(uri: Uri): VideoLibraryItem? {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
        var sizeBytes = 0L
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull() ?: "video/*"

        runCatching {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    if (sizeIdx >= 0) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (!isSupportedVideo(displayName, mimeType)) return null

        val durationMs = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)

        val origin = inferOriginFromUri(uri)
        val uriString = uri.toString()
        return VideoLibraryItem(
            uriString = uriString,
            displayName = displayName,
            folderKey = VideoResumeStore.SINGLE_FILES_FOLDER_KEY,
            folderName = if (origin == VideoSourceOrigin.USB_DRIVE) "USB Video" else "Selected Videos",
            rootTreeUri = null,
            origin = origin,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            durationMs = durationMs,
            resumePositionMs = resumeStore.getResumePosition(uriString)
        )
    }

    private data class TreeScanOutcome(
        val rootAccessible: Boolean,
        val videos: List<VideoLibraryItem>
    )

    private fun scanTreeRecursively(
        treeUri: Uri,
        rootTreeUriString: String,
        documentId: String,
        folderName: String,
        origin: VideoSourceOrigin,
        resumePositions: Map<String, Long>,
        depth: Int
    ): TreeScanOutcome {
        if (depth > MAX_FOLDER_DEPTH) return TreeScanOutcome(true, emptyList())
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val videos = mutableListOf<VideoLibraryItem>()
        val subFolders = mutableListOf<Pair<String, String>>()

        val querySucceeded = runCatching {
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val childId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val childName = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
                    val childMime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    val childSize = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val childMod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L

                    if (childName.startsWith(".")) continue // Skip hidden/system folders like .Trash

                    if (childMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (subFolders.size < MAX_SUBFOLDERS_PER_DIR) {
                            subFolders.add(childId to childName)
                        }
                    } else if (isSupportedVideo(childName, childMime)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        val uriStr = docUri.toString()
                        val folderKey = "$rootTreeUriString::$folderName"
                        videos.add(
                            VideoLibraryItem(
                                uriString = uriStr,
                                displayName = childName,
                                folderKey = folderKey,
                                folderName = folderName,
                                rootTreeUri = rootTreeUriString,
                                origin = origin,
                                mimeType = childMime.ifBlank { inferMimeTypeFromName(childName) },
                                sizeBytes = childSize,
                                durationMs = 0L,
                                resumePositionMs = resumePositions[uriStr] ?: 0L,
                                lastModifiedMs = childMod
                            )
                        )
                    }
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!querySucceeded && depth == 0) {
            return TreeScanOutcome(rootAccessible = false, videos = emptyList())
        }

        for ((subId, subName) in subFolders) {
            if (videos.size >= MAX_VIDEOS_PER_ROOT) break
            val subOutcome = scanTreeRecursively(
                treeUri = treeUri,
                rootTreeUriString = rootTreeUriString,
                documentId = subId,
                folderName = subName,
                origin = origin,
                resumePositions = resumePositions,
                depth = depth + 1
            )
            videos.addAll(subOutcome.videos)
        }

        return TreeScanOutcome(rootAccessible = true, videos = videos)
    }

    private fun resolveTreeDisplayLabel(treeUri: Uri, origin: VideoSourceOrigin): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (!docId.isNullOrBlank()) {
            val afterColon = docId.substringAfter(':', "").trim('/')
            if (afterColon.isNotBlank()) {
                return afterColon.substringAfterLast('/')
            }
            val beforeColon = docId.substringBefore(':')
            if (beforeColon.equals("primary", ignoreCase = true)) {
                return "Internal Storage"
            }
            if (beforeColon.isNotBlank()) {
                // Match against detected StorageManager description if available
                val sm = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
                val matchedLabel = sm?.let {
                    runCatching { it.storageVolumes }.getOrDefault(emptyList())
                        .firstOrNull { vol -> runCatching { vol.uuid }.getOrNull().equals(beforeColon, ignoreCase = true) }
                        ?.let { vol -> runCatching { vol.getDescription(appContext) }.getOrNull() }
                }
                if (!matchedLabel.isNullOrBlank()) return matchedLabel
                return "USB Drive ($beforeColon)"
            }
        }
        return if (origin == VideoSourceOrigin.USB_DRIVE) "USB Pen Drive" else "Internal Folder"
    }

    /**
     * Registers a live broadcast receiver that listens for USB pen drive attach/detach and
     * media mount/eject events so the player refreshes or stops cleanly when USB is removed.
     */
    fun registerStorageMonitor(
        onStorageMounted: () -> Unit,
        onStorageRemoved: () -> Unit
    ): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_MEDIA_MOUNTED,
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> onStorageMounted()
                    Intent.ACTION_MEDIA_EJECT,
                    Intent.ACTION_MEDIA_UNMOUNTED,
                    Intent.ACTION_MEDIA_REMOVED,
                    Intent.ACTION_MEDIA_BAD_REMOVAL,
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> onStorageRemoved()
                }
            }
        }
        val mediaFilter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        }
        val usbFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                mediaFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                usbFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
        return receiver
    }

    fun unregisterStorageMonitor(receiver: BroadcastReceiver?) {
        if (receiver != null) {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    companion object {
        private const val MAX_FOLDER_DEPTH = 4
        private const val MAX_SUBFOLDERS_PER_DIR = 40
        private const val MAX_VIDEOS_PER_ROOT = 400
        private const val THUMBNAIL_WIDTH = 360
        private const val THUMBNAIL_HEIGHT = 204
        private const val MAX_THUMBNAIL_CACHE_KB = 12 * 1024 // 12 MB bounded cache

        private val SUPPORTED_VIDEO_EXTENSIONS = setOf(
            "mp4", "m4v", "mkv", "webm", "3gp", "3gpp", "mov", "avi", "ts", "mts", "m2ts", "mpeg", "mpg"
        )

        fun isSupportedVideo(displayName: String, mimeType: String): Boolean {
            if (mimeType.startsWith("video/", ignoreCase = true)) return true
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
            return ext in SUPPORTED_VIDEO_EXTENSIONS
        }

        fun inferMimeTypeFromName(displayName: String): String {
            return when (displayName.substringAfterLast('.', "").lowercase(Locale.US)) {
                "mp4", "m4v" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                "3gp", "3gpp" -> "video/3gpp"
                "mov" -> "video/quicktime"
                "avi" -> "video/x-msvideo"
                "ts", "mts", "m2ts" -> "video/mp2t"
                else -> "video/*"
            }
        }

        fun inferOriginFromUri(uri: Uri): VideoSourceOrigin {
            val raw = Uri.decode(uri.toString()).lowercase(Locale.US)
            val docId = runCatching {
                when {
                    DocumentsContract.isTreeUri(uri) -> DocumentsContract.getTreeDocumentId(uri)
                    else -> null
                }
            }.getOrNull()?.lowercase(Locale.US) ?: ""

            val volumePrefix = docId.substringBefore(':', "")
            if (volumePrefix.isNotBlank() &&
                volumePrefix != "primary" &&
                volumePrefix != "home" &&
                !volumePrefix.startsWith("raw")
            ) {
                return VideoSourceOrigin.USB_DRIVE
            }
            if (raw.contains("usb") || raw.contains("otg") || raw.contains("udisk")) {
                return VideoSourceOrigin.USB_DRIVE
            }
            return VideoSourceOrigin.INTERNAL_STORAGE
        }

        fun matchesVolume(treeUriString: String, uuid: String?, isPrimary: Boolean): Boolean {
            val decoded = Uri.decode(treeUriString).lowercase(Locale.US)
            if (isPrimary && (decoded.contains("primary:") || decoded.contains("primary%3a"))) {
                return true
            }
            if (!uuid.isNullOrBlank() && decoded.contains(uuid.lowercase(Locale.US))) {
                return true
            }
            return false
        }

        fun buildFolderList(videos: List<VideoLibraryItem>): List<VideoFolderItem> {
            return videos
                .groupBy { it.folderKey }
                .mapNotNull { (key, list) ->
                    val first = list.firstOrNull() ?: return@mapNotNull null
                    VideoFolderItem(
                        folderKey = key,
                        displayName = first.folderName,
                        origin = first.origin,
                        videoCount = list.size
                    )
                }
                .sortedWith(
                    compareBy<VideoFolderItem> { it.origin != VideoSourceOrigin.USB_DRIVE }
                        .thenBy { it.displayName.lowercase(Locale.US) }
                )
        }
    }
}

data class LibraryScanResult(
    val roots: List<VideoStorageRoot>,
    val detectedVolumes: List<DetectedStorageVolume>,
    val folders: List<VideoFolderItem>,
    val videos: List<VideoLibraryItem>
)
