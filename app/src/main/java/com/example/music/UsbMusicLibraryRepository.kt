package com.example.music

import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.usb.UsbManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.example.reminders.SmartReminderCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class MusicLibraryScanResult(
    val roots: List<MusicStorageRoot>,
    val detectedVolumes: List<DetectedUsbAudioVolume>,
    val tracks: List<UsbAudioTrack>,
    val folders: List<MusicFolderGroup>,
    val albums: List<MusicAlbumGroup>,
    val artists: List<MusicArtistGroup>
)

/**
 * Play-Policy-compliant USB & internal audio scanner using Android's Storage Access Framework (SAF)
 * and [StorageManager] multi-USB volume detection.
 *
 * Supports Android 9 (API 28) through Android 16 (API 36) without requesting broad storage
 * permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_AUDIO`). Reads MP3, WAV, FLAC, AAC, M4A,
 * OGG, OPUS, and all codec-supported audio files directly from USB pen drives and SAF folders.
 */
class UsbMusicLibraryRepository(
    private val context: Context,
    val store: UsbMusicStore = UsbMusicStore(context)
) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    private val artworkCache = object : LruCache<String, Bitmap>(MAX_ARTWORK_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Detects all mounted removable USB pen drives (supports multiple USB devices simultaneously)
     * plus internal storage via Android's [StorageManager].
     */
    fun detectMountedVolumes(
        linkedRoots: List<MusicStorageRoot> = store.loadStorageRoots()
    ): List<DetectedUsbAudioVolume> {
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
            DetectedUsbAudioVolume(
                id = id,
                label = label,
                isRemovableUsb = volume.isRemovable,
                isMounted = true,
                isAlreadyLinked = alreadyLinked
            )
        }.sortedByDescending { it.isRemovableUsb }
    }

    /**
     * Builds an Android 9+ SAF intent targeting a specific USB drive or storage volume.
     */
    @Suppress("DEPRECATION")
    fun createVolumeAccessIntent(volumeId: String): Intent {
        val storageManager = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val matched: StorageVolume? = storageManager?.let { sm ->
            runCatching { sm.storageVolumes }.getOrDefault(emptyList()).firstOrNull { vol ->
                val id = runCatching { vol.uuid }.getOrNull()
                    ?: if (vol.isPrimary) "primary" else runCatching { vol.getDescription(appContext) }.getOrNull()
                id == volumeId
            }
        }
        if (matched != null) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { matched.createOpenDocumentTreeIntent() }.getOrNull()
            } else {
                // Android 9 (API 28) scoped USB volume access
                runCatching { matched.createAccessIntent(null) }.getOrNull()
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

    fun registerFolderTree(treeUri: Uri): MusicStorageRoot {
        runCatching {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val origin = inferOriginFromUri(treeUri)
        val label = resolveTreeLabel(treeUri, origin)
        val root = MusicStorageRoot(
            treeUri = treeUri.toString(),
            label = label,
            origin = origin,
            isAvailable = true
        )
        val existing = store.loadStorageRoots().filterNot { it.treeUri == root.treeUri }
        store.saveStorageRoots(listOf(root) + existing)
        return root
    }

    fun removeFolderRoot(treeUriString: String) {
        val updated = store.loadStorageRoots().filterNot { it.treeUri == treeUriString }
        store.saveStorageRoots(updated)
        runCatching {
            contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    suspend fun registerSingleAudioDocument(uri: Uri): UsbAudioTrack? = withContext(Dispatchers.IO) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val track = inspectSingleAudioUri(uri) ?: return@withContext null
        store.saveSingleAudioFile(track)
        track
    }

    /**
     * Scans all persisted SAF roots (multiple USB drives + internal music folders) + valid single
     * audio files off the main thread. Gracefully marks unplugged USB drives unavailable.
     */
    suspend fun scanLibrary(): MusicLibraryScanResult = withContext(Dispatchers.IO) {
        val storedRoots = store.loadStorageRoots()
        val checkedRoots = mutableListOf<MusicStorageRoot>()
        val tracks = mutableListOf<UsbAudioTrack>()

        for (root in storedRoots) {
            val treeUri = Uri.parse(root.treeUri)
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            if (rootDocId == null) {
                checkedRoots.add(root.copy(isAvailable = false))
                continue
            }
            val outcome = scanTreeRecursively(
                treeUri = treeUri,
                rootTreeUriString = root.treeUri,
                documentId = rootDocId,
                folderName = root.label,
                origin = root.origin,
                depth = 0
            )
            checkedRoots.add(root.copy(isAvailable = outcome.rootAccessible))
            tracks.addAll(outcome.tracks)
        }

        val seenUris = tracks.mapTo(HashSet()) { it.uriString }
        val seenNameKeys = tracks.mapTo(HashSet()) {
            "${it.displayName.lowercase(Locale.US)}::${it.sizeBytes}"
        }
        for (single in store.loadSingleAudioFiles()) {
            if (single.uriString in seenUris) continue
            if (isUriReadable(Uri.parse(single.uriString))) {
                tracks.add(single)
                seenUris.add(single.uriString)
                seenNameKeys.add("${single.displayName.lowercase(Locale.US)}::${single.sizeBytes}")
            }
        }

        for (localTrack in queryLocalMediaStoreAudio()) {
            val nameKey = "${localTrack.displayName.lowercase(Locale.US)}::${localTrack.sizeBytes}"
            if (localTrack.uriString in seenUris || nameKey in seenNameKeys) continue
            tracks.add(localTrack)
            seenUris.add(localTrack.uriString)
            seenNameKeys.add(nameKey)
        }

        val sortedTracks = tracks.sortedWith(
            compareBy<UsbAudioTrack> { it.origin != MusicSourceOrigin.USB_DRIVE }
                .thenBy { it.title.lowercase(Locale.US) }
        )

        MusicLibraryScanResult(
            roots = checkedRoots,
            detectedVolumes = detectMountedVolumes(checkedRoots),
            tracks = sortedTracks,
            folders = buildFolderGroups(sortedTracks),
            albums = buildAlbumGroups(sortedTracks),
            artists = buildArtistGroups(sortedTracks)
        )
    }

    /**
     * Queries readable audio items exposed via Android's scoped [MediaStore.Audio.Media]
     * without requesting legacy/broad storage permissions (Play-Policy compliant).
     */
    private fun queryLocalMediaStoreAudio(): List<UsbAudioTrack> {
        val result = mutableListOf<UsbAudioTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        runCatching {
            contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val nameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val durIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)

                while (cursor.moveToNext() && result.size < 250) {
                    if (idIdx < 0) continue
                    val id = cursor.getLong(idIdx)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    if (displayName.isBlank() || !isSupportedAudio(displayName, mimeType)) continue

                    val (fallbackArtist, fallbackTitle) = parseFilenameTitleArtist(displayName)
                    val rawTitle = if (titleIdx >= 0) cursor.getString(titleIdx)?.trim().orEmpty() else ""
                    val rawArtist = if (artistIdx >= 0) cursor.getString(artistIdx)?.trim().orEmpty() else ""
                    val rawAlbum = if (albumIdx >= 0) cursor.getString(albumIdx)?.trim().orEmpty() else ""

                    val title = rawTitle.takeIf { it.isNotBlank() } ?: fallbackTitle
                    val artist = rawArtist.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) } ?: fallbackArtist
                    val album = rawAlbum.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) } ?: "Local Device"
                    val durationMs = if (durIdx >= 0) cursor.getLong(durIdx).coerceAtLeast(0L) else 0L
                    val sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                    val modMs = if (modIdx >= 0) cursor.getLong(modIdx).coerceAtLeast(0L) * 1000L else 0L

                    result.add(
                        UsbAudioTrack(
                            uriString = contentUri.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            displayName = displayName,
                            folderKey = LOCAL_DEVICE_FOLDER_KEY,
                            folderName = "Local Device",
                            rootTreeUri = null,
                            origin = MusicSourceOrigin.INTERNAL_STORAGE,
                            mimeType = mimeType.ifBlank { inferMimeTypeFromName(displayName) },
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            lastModifiedMs = modMs
                        )
                    )
                }
            }
        }
        return result
    }

    fun isUriReadable(uri: Uri): Boolean {
        return runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    /**
     * Loads and caches embedded album artwork off the main thread with automatic downsampling
     * to keep memory & CPU low on Android 9 head units.
     */
    suspend fun loadAlbumArt(uriString: String): Bitmap? = withContext(Dispatchers.IO) {
        if (DemoMusicCatalog.isDemoUri(uriString)) {
            return@withContext DemoMusicCatalog.getOrCreateDemoArtwork(uriString)
        }
        artworkCache.get(uriString)?.let { return@withContext it }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
        val retriever = MediaMetadataRetriever()
        val bitmap = try {
            retriever.setDataSource(appContext, uri)
            val bytes = retriever.embeddedPicture ?: return@withContext null
            decodeScaledBitmap(bytes, ARTWORK_MAX_DIM)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        if (bitmap != null) {
            artworkCache.put(uriString, bitmap)
        }
        bitmap
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while ((bounds.outWidth / sample) > maxDim * 2 || (bounds.outHeight / sample) > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun extractAudioMetadata(
        uri: Uri,
        displayName: String,
        folderName: String
    ): AudioTagMetadata {
        val (fallbackArtist, fallbackTitle) = parseFilenameTitleArtist(displayName)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() }
                ?: fallbackArtist
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotBlank() } ?: folderName
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val trackNum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
            AudioTagMetadata(title, artist, album, durationMs, trackNum)
        } catch (_: Throwable) {
            AudioTagMetadata(fallbackTitle, fallbackArtist, folderName, 0L, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class AudioTagMetadata(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val trackNumber: Int
    )

    private fun inspectSingleAudioUri(uri: Uri): UsbAudioTrack? {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
        var sizeBytes = 0L
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull() ?: "audio/*"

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

        if (!isSupportedAudio(displayName, mimeType)) return null

        val origin = inferOriginFromUri(uri)
        val folderName = if (origin == MusicSourceOrigin.USB_DRIVE) "USB Music" else "Selected Music"
        val tags = extractAudioMetadata(uri, displayName, folderName)

        return UsbAudioTrack(
            uriString = uri.toString(),
            title = tags.title,
            artist = tags.artist,
            album = tags.album,
            displayName = displayName,
            folderKey = UsbMusicStore.SINGLE_AUDIO_FOLDER_KEY,
            folderName = folderName,
            rootTreeUri = null,
            origin = origin,
            mimeType = mimeType.ifBlank { inferMimeTypeFromName(displayName) },
            durationMs = tags.durationMs,
            sizeBytes = sizeBytes,
            trackNumber = tags.trackNumber
        )
    }

    private data class TreeScanOutcome(
        val rootAccessible: Boolean,
        val tracks: List<UsbAudioTrack>
    )

    private fun scanTreeRecursively(
        treeUri: Uri,
        rootTreeUriString: String,
        documentId: String,
        folderName: String,
        origin: MusicSourceOrigin,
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

        val tracks = mutableListOf<UsbAudioTrack>()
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

                    if (childName.startsWith(".")) continue

                    if (childMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (subFolders.size < MAX_SUBFOLDERS_PER_DIR) {
                            subFolders.add(childId to childName)
                        }
                    } else if (isSupportedAudio(childName, childMime)) {
                        if (tracks.size >= MAX_TRACKS_PER_ROOT) continue
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        val tags = extractAudioMetadata(docUri, childName, folderName)
                        tracks.add(
                            UsbAudioTrack(
                                uriString = docUri.toString(),
                                title = tags.title,
                                artist = tags.artist,
                                album = tags.album,
                                displayName = childName,
                                folderKey = "$rootTreeUriString::$folderName",
                                folderName = folderName,
                                rootTreeUri = rootTreeUriString,
                                origin = origin,
                                mimeType = childMime.ifBlank { inferMimeTypeFromName(childName) },
                                durationMs = tags.durationMs,
                                sizeBytes = childSize,
                                trackNumber = tags.trackNumber,
                                lastModifiedMs = childMod
                            )
                        )
                    }
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!querySucceeded && depth == 0) {
            return TreeScanOutcome(rootAccessible = false, tracks = emptyList())
        }

        for ((subId, subName) in subFolders) {
            if (tracks.size >= MAX_TRACKS_PER_ROOT) break
            val subOutcome = scanTreeRecursively(
                treeUri = treeUri,
                rootTreeUriString = rootTreeUriString,
                documentId = subId,
                folderName = subName,
                origin = origin,
                depth = depth + 1
            )
            tracks.addAll(subOutcome.tracks)
        }

        return TreeScanOutcome(rootAccessible = true, tracks = tracks)
    }

    private fun resolveTreeLabel(treeUri: Uri, origin: MusicSourceOrigin): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (!docId.isNullOrBlank()) {
            val afterColon = docId.substringAfter(':', "").trim('/')
            if (afterColon.isNotBlank()) return afterColon.substringAfterLast('/')
            val beforeColon = docId.substringBefore(':')
            if (beforeColon.equals("primary", ignoreCase = true)) return "Internal Storage"
            if (beforeColon.isNotBlank()) {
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
        return if (origin == MusicSourceOrigin.USB_DRIVE) "USB Pen Drive" else "Music Folder"
    }

    fun registerStorageMonitor(
        onStorageMounted: () -> Unit,
        onStorageRemoved: () -> Unit
    ): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_MEDIA_MOUNTED,
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                        SmartReminderCoordinator.onVehicleConnectionEventAsync(
                            context = appContext,
                            connectionDetail = "USB device attached"
                        )
                        onStorageMounted()
                    }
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
            ContextCompat.registerReceiver(appContext, receiver, mediaFilter, ContextCompat.RECEIVER_EXPORTED)
            ContextCompat.registerReceiver(appContext, receiver, usbFilter, ContextCompat.RECEIVER_EXPORTED)
        }
        return receiver
    }

    fun unregisterStorageMonitor(receiver: BroadcastReceiver?) {
        if (receiver != null) {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    companion object {
        private const val LOCAL_DEVICE_FOLDER_KEY = "autodeck::local_device_mediastore"
        private const val MAX_FOLDER_DEPTH = 5
        private const val MAX_SUBFOLDERS_PER_DIR = 60
        private const val MAX_TRACKS_PER_ROOT = 1200
        private const val ARTWORK_MAX_DIM = 420
        private const val MAX_ARTWORK_CACHE_KB = 10 * 1024

        private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
            "mp3", "wav", "flac", "aac", "m4a", "ogg", "oga", "opus", "wma", "amr", "3gp", "aiff", "aif", "alac", "mp2", "mid"
        )

        fun isSupportedAudio(displayName: String, mimeType: String): Boolean {
            if (mimeType.startsWith("audio/", ignoreCase = true)) return true
            if (mimeType.equals("application/ogg", ignoreCase = true)) return true
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
            return ext in SUPPORTED_AUDIO_EXTENSIONS
        }

        fun inferMimeTypeFromName(displayName: String): String =
            when (displayName.substringAfterLast('.', "").lowercase(Locale.US)) {
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "flac" -> "audio/flac"
                "aac" -> "audio/aac"
                "m4a" -> "audio/mp4"
                "ogg", "oga" -> "audio/ogg"
                "opus" -> "audio/opus"
                else -> "audio/*"
            }

        /**
         * Parses filenames such as `"01 - Arijit Singh - Kesariya.mp3"` or `"Artist - Song.flac"`
         * cleanly when ID3 tags are missing.
         */
        fun parseFilenameTitleArtist(displayName: String): Pair<String, String> {
            val base = displayName.substringBeforeLast('.').trim().ifBlank { displayName }
            val withoutTrackPrefix = base.replace(Regex("^\\d{1,3}[.\\s_-]+"), "").trim().ifBlank { base }
            val parts = withoutTrackPrefix.split(" - ", limit = 2)
            return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                parts[0].trim() to parts[1].trim()
            } else {
                "Unknown Artist" to withoutTrackPrefix
            }
        }

        fun inferOriginFromUri(uri: Uri): MusicSourceOrigin {
            val raw = Uri.decode(uri.toString()).lowercase(Locale.US)
            val docId = runCatching {
                if (DocumentsContract.isTreeUri(uri)) DocumentsContract.getTreeDocumentId(uri) else null
            }.getOrNull()?.lowercase(Locale.US) ?: ""
            val volumePrefix = docId.substringBefore(':', "")
            if (volumePrefix.isNotBlank() &&
                volumePrefix != "primary" &&
                volumePrefix != "home" &&
                !volumePrefix.startsWith("raw")
            ) {
                return MusicSourceOrigin.USB_DRIVE
            }
            if (raw.contains("usb") || raw.contains("otg") || raw.contains("udisk")) {
                return MusicSourceOrigin.USB_DRIVE
            }
            return MusicSourceOrigin.INTERNAL_STORAGE
        }

        fun matchesVolume(treeUriString: String, uuid: String?, isPrimary: Boolean): Boolean {
            val decoded = Uri.decode(treeUriString).lowercase(Locale.US)
            if (isPrimary && (decoded.contains("primary:") || decoded.contains("primary%3a"))) return true
            if (!uuid.isNullOrBlank() && decoded.contains(uuid.lowercase(Locale.US))) return true
            return false
        }

        fun buildFolderGroups(tracks: List<UsbAudioTrack>): List<MusicFolderGroup> =
            tracks.groupBy { it.folderKey }.mapNotNull { (key, list) ->
                val first = list.firstOrNull() ?: return@mapNotNull null
                MusicFolderGroup(
                    folderKey = key,
                    displayName = first.folderName,
                    origin = first.origin,
                    trackCount = list.size
                )
            }.sortedWith(
                compareBy<MusicFolderGroup> { it.origin != MusicSourceOrigin.USB_DRIVE }
                    .thenBy { it.displayName.lowercase(Locale.US) }
            )

        fun buildAlbumGroups(tracks: List<UsbAudioTrack>): List<MusicAlbumGroup> =
            tracks.groupBy { it.album.lowercase(Locale.US) }.mapNotNull { (key, list) ->
                val first = list.firstOrNull() ?: return@mapNotNull null
                MusicAlbumGroup(
                    albumKey = key,
                    albumName = first.album,
                    artistName = first.artist,
                    sampleTrackUri = first.uriString,
                    trackCount = list.size
                )
            }.sortedBy { it.albumName.lowercase(Locale.US) }

        fun buildArtistGroups(tracks: List<UsbAudioTrack>): List<MusicArtistGroup> =
            tracks.groupBy { it.artist.lowercase(Locale.US) }.mapNotNull { (key, list) ->
                val first = list.firstOrNull() ?: return@mapNotNull null
                MusicArtistGroup(
                    artistKey = key,
                    artistName = first.artist,
                    trackCount = list.size,
                    albumCount = list.map { it.album.lowercase(Locale.US) }.distinct().size
                )
            }.sortedBy { it.artistName.lowercase(Locale.US) }
    }
}
