package com.example.usb

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

sealed interface FolderListResult {
    data class Success(
        val entries: List<UsbFileEntry>,
        val rootDocumentId: String
    ) : FolderListResult

    data class AccessLost(val reason: String) : FolderListResult
    data class Error(val message: String) : FolderListResult
}

data class TextPreviewResult(
    val text: String,
    val truncated: Boolean
)

/**
 * Play-Policy-compliant USB & storage browser using Android's Storage Access Framework (SAF),
 * [StorageManager], and [UsbManager].
 *
 * Works on Android 9 (API 28) through Android 16 (API 36), including Android 10 head units,
 * without requesting broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`).
 */
open class UsbFileCentreRepository(
    context: Context,
    open val store: UsbFileCentreStore = UsbFileCentreStore(context)
) {

    protected val appContext: Context = context.applicationContext
    private val contentResolver = appContext.contentResolver

    open fun loadLinkedRoots(): List<UsbLinkedRoot> = store.loadLinkedRoots()

    open fun saveLinkedRoots(roots: List<UsbLinkedRoot>) = store.saveLinkedRoots(roots)

    open fun loadPreferences(): UsbLibraryPreferences = store.loadPreferences()

    open fun savePreferences(preferences: UsbLibraryPreferences) = store.savePreferences(preferences)

    open fun loadRecentMedia(): List<UsbRecentMediaItem> = store.loadRecentMedia()

    open fun saveRecentMedia(items: List<UsbRecentMediaItem>) = store.saveRecentMedia(items)

    open fun detectDevicesAndRefreshRoots(
        linkedRoots: List<UsbLinkedRoot> = store.loadLinkedRoots()
    ): Pair<List<UsbDetectedDevice>, List<UsbLinkedRoot>> {
        val storageManager = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val volumes = storageManager?.let {
            runCatching { it.storageVolumes }.getOrDefault(emptyList())
        }.orEmpty()

        val mountedVolumes = volumes.mapNotNull { volume ->
            val state = runCatching { volume.state }.getOrNull()
            if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                return@mapNotNull null
            }
            val uuid = runCatching { volume.uuid }.getOrNull()
            val label = runCatching { volume.getDescription(appContext) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: if (volume.isRemovable) "USB Storage Drive" else "Internal Storage"
            val id = uuid ?: if (volume.isPrimary) "primary" else label
            val storageInfo = readStorageInfoForVolume(volume)
            Triple(volume, Triple(id, label, uuid), storageInfo)
        }

        // Update linked roots availability & real storage info
        val updatedRoots = linkedRoots.map { root ->
            val matched = mountedVolumes.firstOrNull { (vol, meta, _) ->
                matchesVolume(root.treeUri, meta.third, vol.isPrimary)
            }
            val accessible = if (matched != null) {
                canQueryTreeRoot(root.treeUri)
            } else {
                // Non-volume SAF folder (e.g. Downloads/custom folder) — probe safely
                canQueryTreeRoot(root.treeUri)
            }
            root.copy(
                isAvailable = accessible,
                storageInfo = matched?.third ?: root.storageInfo.takeIf { accessible } ?: UsbStorageInfo()
            )
        }

        val devices = mountedVolumes.map { (volume, meta, storageInfo) ->
            val (id, label, uuid) = meta
            val linkedMatch = updatedRoots.firstOrNull { root ->
                root.isAvailable && matchesVolume(root.treeUri, uuid, volume.isPrimary)
            }
            val state = runCatching { volume.state }.getOrNull()
            val readOnlySuffix = if (state == Environment.MEDIA_MOUNTED_READ_ONLY) " • Read-only" else ""
            UsbDetectedDevice(
                id = id,
                label = label,
                isRemovableUsb = volume.isRemovable,
                isMounted = true,
                isLinked = linkedMatch != null,
                linkedTreeUri = linkedMatch?.treeUri,
                storageInfo = storageInfo,
                detailText = buildString {
                    append(if (volume.isRemovable) "Removable USB" else "Internal")
                    append(readOnlySuffix)
                }
            )
        }.toMutableList()

        // Also surface real attached USB mass-storage peripherals from UsbManager if not yet mounted
        val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager
        val rawUsbDevices = usbManager?.let {
            runCatching { it.deviceList.values.toList() }.getOrDefault(emptyList())
        }.orEmpty()
        val hasMountedRemovable = devices.any { it.isRemovableUsb && it.isMounted }
        rawUsbDevices.filter { isMassStorageDevice(it) }.forEach { usbDev ->
            if (!hasMountedRemovable) {
                val productName = runCatching { usbDev.productName }.getOrNull()?.takeIf { it.isNotBlank() }
                val manufacturer = runCatching { usbDev.manufacturerName }.getOrNull()?.takeIf { it.isNotBlank() }
                val label = productName ?: manufacturer ?: "USB Mass Storage"
                devices.add(
                    UsbDetectedDevice(
                        id = "usb_raw_${usbDev.vendorId}_${usbDev.productId}_${usbDev.deviceId}",
                        label = label,
                        isRemovableUsb = true,
                        isMounted = false,
                        isLinked = false,
                        isRawPeripheralOnly = true,
                        detailText = "Detected via USB • Waiting to mount or unsupported filesystem"
                    )
                )
            }
        }

        val sortedDevices = devices.sortedWith(
            compareByDescending<UsbDetectedDevice> { it.isRemovableUsb }
                .thenByDescending { it.isMounted }
                .thenBy { it.label.lowercase() }
        )
        return sortedDevices to updatedRoots
    }

    private fun isMassStorageDevice(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_MASS_STORAGE) return true
        for (i in 0 until device.interfaceCount) {
            val iface = runCatching { device.getInterface(i) }.getOrNull() ?: continue
            if (iface.interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE) return true
        }
        return false
    }

    private fun readStorageInfoForVolume(volume: StorageVolume): UsbStorageInfo {
        val dir: File? = runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> volume.directory
                else -> {
                    val getPathFile = volume.javaClass.getMethod("getPathFile")
                    getPathFile.invoke(volume) as? File
                }
            }
        }.getOrNull() ?: runCatching {
            if (volume.isPrimary) Environment.getDataDirectory() else null
        }.getOrNull()

        if (dir == null || !dir.exists()) return UsbStorageInfo()
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total <= 0L) return@runCatching UsbStorageInfo()
            UsbStorageInfo(
                totalBytes = total,
                freeBytes = free,
                usedBytes = (total - free).coerceAtLeast(0L)
            )
        }.getOrDefault(UsbStorageInfo())
    }

    @Suppress("DEPRECATION")
    open fun createVolumeAccessIntent(volumeId: String): Intent {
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
                runCatching { matched.createAccessIntent(null) }.getOrNull()
            }
            if (intent != null) return intent
        }
        return createGenericFolderPickerIntent()
    }

    open fun createGenericFolderPickerIntent(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }

    open fun registerFolderTree(treeUri: Uri): UsbLinkedRoot {
        runCatching {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        val beforeColon = docId.substringBefore(':').takeIf { it.isNotBlank() }
        val isPrimary = beforeColon.equals("primary", ignoreCase = true)
        val isRemovable = !isPrimary && beforeColon != null && !beforeColon.equals("home", ignoreCase = true)
        val uuid = beforeColon?.takeIf { isRemovable }
        val label = resolveTreeLabel(treeUri, docId, isPrimary)

        val storageManager = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val storageInfo = storageManager?.let { sm ->
            runCatching { sm.storageVolumes }.getOrDefault(emptyList())
                .firstOrNull { vol -> matchesVolume(treeUri.toString(), runCatching { vol.uuid }.getOrNull(), vol.isPrimary) }
                ?.let { readStorageInfoForVolume(it) }
        } ?: UsbStorageInfo()

        val root = UsbLinkedRoot(
            treeUri = treeUri.toString(),
            label = label,
            isRemovableUsb = isRemovable,
            isAvailable = true,
            volumeUuid = uuid,
            storageInfo = storageInfo
        )
        val existing = store.loadLinkedRoots().filterNot { it.treeUri == root.treeUri }
        store.saveLinkedRoots(listOf(root) + existing)
        return root
    }

    open fun removeFolderRoot(treeUriString: String): List<UsbLinkedRoot> {
        val updated = store.loadLinkedRoots().filterNot { it.treeUri == treeUriString }
        store.saveLinkedRoots(updated)
        runCatching {
            contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        return updated
    }

    open fun getRootDocumentId(treeUriString: String): String? =
        runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(treeUriString)) }.getOrNull()

    open suspend fun listDirectoryChildren(
        rootTreeUriString: String,
        parentDocumentId: String
    ): FolderListResult = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(rootTreeUriString) }.getOrNull()
            ?: return@withContext FolderListResult.Error("Invalid storage URI.")
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext FolderListResult.AccessLost("Storage folder access is no longer valid.")

        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        }.getOrNull() ?: return@withContext FolderListResult.AccessLost("Unable to access this folder.")

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val entries = mutableListOf<UsbFileEntry>()
        val result = runCatching {
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext() && entries.size < MAX_ENTRIES_PER_DIR) {
                    currentCoroutineContext().ensureActive()
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    if (docId.isNullOrBlank()) continue
                    val rawName = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val name = rawName?.takeIf { it.isNotBlank() } ?: docId.substringAfterLast('/')
                    if (name.startsWith(".")) continue // skip hidden OS dot-files like .DS_Store / .Trashes
                    val reportedMime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    val isDir = reportedMime == DocumentsContract.Document.MIME_TYPE_DIR
                    val resolvedMime = if (isDir) {
                        DocumentsContract.Document.MIME_TYPE_DIR
                    } else {
                        UsbFileCentreClassifier.inferMimeType(name, reportedMime)
                    }
                    val sizeBytes = if (!isDir && sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                        cursor.getLong(modIdx).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val category = UsbFileCentreClassifier.classify(resolvedMime, name, isDir)
                    entries.add(
                        UsbFileEntry(
                            uriString = docUri.toString(),
                            documentId = docId,
                            rootTreeUri = rootTreeUriString,
                            name = name,
                            mimeType = resolvedMime,
                            isDirectory = isDir,
                            sizeBytes = sizeBytes,
                            lastModifiedMs = lastMod,
                            category = category,
                            extension = if (isDir) "" else UsbFileCentreClassifier.extractExtension(name)
                        )
                    )
                }
            } ?: return@runCatching FolderListResult.AccessLost("Folder is unavailable. Check if the USB drive is still connected.")
            FolderListResult.Success(entries = entries, rootDocumentId = rootDocId)
        }

        return@withContext result.getOrElse { ex ->
            when (ex) {
                is kotlinx.coroutines.CancellationException -> throw ex
                is SecurityException -> FolderListResult.AccessLost("Permission to read this USB folder was revoked. Please grant access again.")
                is IllegalArgumentException,
                is IllegalStateException -> FolderListResult.AccessLost("The USB drive was removed or unmounted.")
                else -> FolderListResult.Error(ex.message ?: "Unable to read files from this folder.")
            }
        }
    }

    /**
     * Bounded recursive scan for category browsing (Music, Video, Photos, Documents).
     */
    open suspend fun scanCategoryEntries(
        rootTreeUriString: String,
        startDocumentId: String,
        category: UsbFileCategory
    ): FolderListResult = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(rootTreeUriString) }.getOrNull()
            ?: return@withContext FolderListResult.Error("Invalid storage URI.")
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext FolderListResult.AccessLost("Storage folder access is no longer valid.")

        val results = mutableListOf<UsbFileEntry>()
        val outcome = runCatching {
            scanCategoryRecursive(
                rootTreeUriString = rootTreeUriString,
                documentId = startDocumentId,
                relativePath = "",
                category = category,
                depth = 0,
                output = results
            )
            FolderListResult.Success(entries = results, rootDocumentId = rootDocId)
        }
        return@withContext outcome.getOrElse { ex ->
            when (ex) {
                is kotlinx.coroutines.CancellationException -> throw ex
                is SecurityException -> FolderListResult.AccessLost("Permission to read this USB drive was revoked.")
                is IllegalArgumentException,
                is IllegalStateException -> FolderListResult.AccessLost("The USB drive was disconnected during scanning.")
                else -> FolderListResult.Error(ex.message ?: "Unable to scan USB files.")
            }
        }
    }

    private suspend fun scanCategoryRecursive(
        rootTreeUriString: String,
        documentId: String,
        relativePath: String,
        category: UsbFileCategory,
        depth: Int,
        output: MutableList<UsbFileEntry>
    ) {
        if (depth > MAX_SCAN_DEPTH || output.size >= MAX_CATEGORY_RESULTS) return
        currentCoroutineContext().ensureActive()

        val direct = listDirectoryChildren(rootTreeUriString, documentId)
        when (direct) {
            is FolderListResult.AccessLost -> if (depth == 0) throw IllegalStateException(direct.reason) else return
            is FolderListResult.Error -> if (depth == 0) throw RuntimeException(direct.message) else return
            is FolderListResult.Success -> {
                val subDirs = mutableListOf<UsbFileEntry>()
                for (item in direct.entries) {
                    if (output.size >= MAX_CATEGORY_RESULTS) break
                    if (item.isDirectory) {
                        subDirs.add(item)
                    } else if (item.category == category) {
                        output.add(item.copy(relativeFolder = relativePath))
                    }
                }
                for (dir in subDirs.take(MAX_SUBDIRS_PER_LEVEL)) {
                    if (output.size >= MAX_CATEGORY_RESULTS) break
                    val nextRel = if (relativePath.isBlank()) dir.name else "$relativePath/${dir.name}"
                    scanCategoryRecursive(rootTreeUriString, dir.documentId, nextRel, category, depth + 1, output)
                }
            }
        }
    }

    /**
     * Loads a downsampled bitmap safely on IO thread for in-app photo preview.
     */
    open suspend fun loadPhotoBitmap(uriString: String, maxDimensionPx: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                while (
                    (bounds.outWidth / sampleSize) > maxDimensionPx ||
                    (bounds.outHeight / sampleSize) > maxDimensionPx
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }.getOrNull()
        }

    /**
     * Reads real embedded media tags (title, artist, album, duration, resolution, bitrate)
     * on IO thread using [MediaMetadataRetriever]. Returns null if unavailable or unsupported.
     */
    open suspend fun readMediaMetadata(
        uriString: String,
        category: UsbFileCategory
    ): UsbMediaMetadata? = withContext(Dispatchers.IO) {
        if (category != UsbFileCategory.MUSIC && category != UsbFileCategory.VIDEO) {
            return@withContext null
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotEmpty() }
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.takeIf { it > 0L }
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.takeIf { it > 0 }
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.takeIf { it > 0 }
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.takeIf { it > 0 }
            val meta = UsbMediaMetadata(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                width = width,
                height = height,
                bitrateKbps = bitrateBps?.let { (it / 1000).coerceAtLeast(1) }
            )
            meta.takeIf { it.hasAnyField }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Reads a capped UTF-8 text preview (up to 64 KB) for offline document inspection.
     */
    open suspend fun readTextPreview(uriString: String, maxBytes: Int = MAX_TEXT_PREVIEW_BYTES): Result<TextPreviewResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                val out = ByteArrayOutputStream()
                var truncated = false
                contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(4096)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        val allowed = (maxBytes - total).coerceAtLeast(0)
                        if (read > allowed) {
                            out.write(buffer, 0, allowed)
                            truncated = true
                            break
                        } else {
                            out.write(buffer, 0, read)
                            total += read
                        }
                    }
                } ?: error("Unable to open file stream. The USB drive may have been removed.")
                TextPreviewResult(
                    text = String(out.toByteArray(), StandardCharsets.UTF_8),
                    truncated = truncated
                )
            }
        }

    open fun inspectSingleDocument(uri: Uri): UsbFileEntry? {
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val projection = arrayOf(
            android.provider.OpenableColumns.DISPLAY_NAME,
            android.provider.OpenableColumns.SIZE
        )
        return runCatching {
            var name = uri.lastPathSegment?.substringAfterLast('/') ?: "File"
            var size = 0L
            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nIdx >= 0 && !cursor.isNull(nIdx)) name = cursor.getString(nIdx) ?: name
                    if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx).coerceAtLeast(0L)
                }
            }
            val mime = UsbFileCentreClassifier.inferMimeType(name, contentResolver.getType(uri))
            UsbFileEntry(
                uriString = uri.toString(),
                documentId = uri.toString(),
                rootTreeUri = "",
                name = name,
                mimeType = mime,
                isDirectory = false,
                sizeBytes = size,
                category = UsbFileCentreClassifier.classify(mime, name, false),
                extension = UsbFileCentreClassifier.extractExtension(name)
            )
        }.getOrNull()
    }

    open fun openWithSystemViewer(activityContext: Context, entry: UsbFileEntry): Result<Unit> = runCatching {
        val uri = Uri.parse(entry.uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entry.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activityContext.startActivity(intent)
    }.recoverCatching { ex ->
        when (ex) {
            is ActivityNotFoundException ->
                throw IllegalStateException("No compatible app is installed to open ${entry.name}.")
            is SecurityException ->
                throw IllegalStateException("File permission expired or USB drive was removed.")
            else -> throw ex
        }
    }

    private fun canQueryTreeRoot(treeUriString: String): Boolean {
        return runCatching {
            val treeUri = Uri.parse(treeUriString)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri) ?: return@runCatching false
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    private fun matchesVolume(treeUriString: String, uuid: String?, isPrimary: Boolean): Boolean {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(treeUriString)) }.getOrNull()
            ?: return false
        val beforeColon = docId.substringBefore(':')
        return if (isPrimary) {
            beforeColon.equals("primary", ignoreCase = true)
        } else {
            !uuid.isNullOrBlank() && beforeColon.equals(uuid, ignoreCase = true)
        }
    }

    private fun resolveTreeLabel(treeUri: Uri, docId: String, isPrimary: Boolean): String {
        val afterColon = docId.substringAfter(':', "").trim('/')
        if (afterColon.isNotBlank()) return afterColon.substringAfterLast('/')
        if (isPrimary) return "Internal Storage"
        val beforeColon = docId.substringBefore(':')
        val sm = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val matchedLabel = sm?.let {
            runCatching { it.storageVolumes }.getOrDefault(emptyList())
                .firstOrNull { vol -> runCatching { vol.uuid }.getOrNull().equals(beforeColon, ignoreCase = true) }
                ?.let { vol -> runCatching { vol.getDescription(appContext) }.getOrNull() }
        }
        return matchedLabel?.takeIf { it.isNotBlank() }
            ?: if (beforeColon.isNotBlank()) "USB Drive ($beforeColon)" else "USB Storage"
    }

    open fun registerStorageMonitor(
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
            ContextCompat.registerReceiver(appContext, receiver, mediaFilter, ContextCompat.RECEIVER_EXPORTED)
            ContextCompat.registerReceiver(appContext, receiver, usbFilter, ContextCompat.RECEIVER_EXPORTED)
        }
        return receiver
    }

    open fun unregisterStorageMonitor(receiver: BroadcastReceiver?) {
        if (receiver != null) {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    companion object {
        private const val MAX_ENTRIES_PER_DIR = 500
        private const val MAX_SCAN_DEPTH = 4
        private const val MAX_SUBDIRS_PER_LEVEL = 40
        private const val MAX_CATEGORY_RESULTS = 600
        const val MAX_TEXT_PREVIEW_BYTES = 64 * 1024
    }
}
