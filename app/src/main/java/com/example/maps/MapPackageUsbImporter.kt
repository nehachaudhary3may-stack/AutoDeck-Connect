package com.example.maps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

@Immutable
data class DetectedMapUsbVolume(
    val id: String,
    val label: String,
    val isRemovableUsb: Boolean
)

/**
 * Play-Policy-compliant USB Pendrive & SAF Offline Map Package importer.
 *
 * Supports:
 * 1. Importing a `.zip` / `.autodeckmap` package archive picked via `ACTION_OPEN_DOCUMENT`.
 * 2. Importing an extracted map package folder containing `manifest.json` picked via
 *    `ACTION_OPEN_DOCUMENT_TREE` or USB volume SAF shortcut.
 *
 * Guarantees:
 * - Copies all files completely into AutoDeck's private storage so the USB pendrive can be
 *   safely removed right after installation.
 * - Verifies available internal space, `manifest.json`, file lengths, SHA-256 checksums,
 *   and tile/SQLite structure before activating.
 */
class MapPackageUsbImporter(
    context: Context,
    private val storageManager: OfflineMapStorageManager
) {
    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    fun detectMountedVolumes(): List<DetectedMapUsbVolume> {
        val sm = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            ?: return emptyList()
        return runCatching { sm.storageVolumes }.getOrDefault(emptyList())
            .mapNotNull { vol ->
                val state = runCatching { vol.state }.getOrNull()
                if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    return@mapNotNull null
                }
                val uuid = runCatching { vol.uuid }.getOrNull()
                val label = runCatching { vol.getDescription(appContext) }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: if (vol.isRemovable) "USB Pen Drive" else "Internal Storage"
                val id = uuid ?: if (vol.isPrimary) "primary" else label
                DetectedMapUsbVolume(
                    id = id,
                    label = label,
                    isRemovableUsb = vol.isRemovable
                )
            }
            .sortedByDescending { it.isRemovableUsb }
    }

    @Suppress("DEPRECATION")
    fun createVolumeTreeAccessIntent(volumeId: String?): Intent {
        if (!volumeId.isNullOrBlank()) {
            val sm = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            val matched: StorageVolume? = sm?.let {
                runCatching { it.storageVolumes }.getOrDefault(emptyList()).firstOrNull { vol ->
                    val id = runCatching { vol.uuid }.getOrNull()
                        ?: if (vol.isPrimary) "primary"
                        else runCatching { vol.getDescription(appContext) }.getOrNull()
                    id == volumeId
                }
            }
            if (matched != null) {
                val volIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { matched.createOpenDocumentTreeIntent() }.getOrNull()
                } else {
                    runCatching { matched.createAccessIntent(null) }.getOrNull()
                }
                if (volIntent != null) return volIntent
            }
        }
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun importFromArchiveUri(
        uri: Uri,
        onProgress: (PackageInstallProgress) -> Unit
    ): PackageInstallOutcome = withContext(Dispatchers.IO) {
        val (displayName, sizeBytes) = queryUriMetadata(uri)
        onProgress(
            PackageInstallProgress(
                packageLabel = displayName,
                stage = PackageInstallStage.PREPARING,
                totalBytes = sizeBytes,
                detail = "Reading $displayName from storage…",
                canCancel = true
            )
        )
        val input = runCatching { contentResolver.openInputStream(uri) }.getOrNull()
            ?: return@withContext PackageInstallOutcome.Failed(
                title = "Cannot Open File",
                reason = "Selected file could not be read. Reinsert USB pendrive or choose the file again."
            )
        input.use { stream ->
            storageManager.installPackageFromZipStream(
                zipInputStream = stream,
                sourceType = PackageInstallSource.USB_PENDRIVE,
                displayLabel = displayName,
                expectedArchiveBytes = sizeBytes,
                onProgress = onProgress
            )
        }
    }

    suspend fun importFromFolderTreeUri(
        treeUri: Uri,
        onProgress: (PackageInstallProgress) -> Unit
    ): PackageInstallOutcome = withContext(Dispatchers.IO) {
        val txDir = storageManager.createStagingTransactionDir()
        try {
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return@withContext PackageInstallOutcome.Failed(
                    title = "Invalid Folder",
                    reason = "Could not resolve selected folder tree."
                )

            onProgress(
                PackageInstallProgress(
                    packageLabel = "USB Map Folder",
                    stage = PackageInstallStage.PREPARING,
                    detail = "Checking manifest.json in selected folder…",
                    canCancel = true
                )
            )

            // Collect file descriptors from SAF tree first so we know total size & validate manifest early.
            val entries = collectSafFiles(treeUri, rootDocId, prefix = "")
            val manifestEntry = entries.firstOrNull {
                !it.isDirectory && it.relativePath.equals(MapPackageSpec.FILE_MANIFEST, ignoreCase = true)
            } ?: return@withContext PackageInstallOutcome.Failed(
                title = "Not a Map Package",
                reason = "Selected folder does not contain manifest.json at its root."
            )

            val manifestText = contentResolver.openInputStream(manifestEntry.docUri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: return@withContext PackageInstallOutcome.Failed(
                title = "Manifest Unreadable",
                reason = "Could not read manifest.json from selected folder."
            )

            val manifest = MapPackageManifestParser.parse(manifestText).getOrElse { err ->
                return@withContext PackageInstallOutcome.Failed(
                    title = "Invalid Manifest",
                    reason = err.message ?: "manifest.json is invalid."
                )
            }

            val needed = manifest.totalSizeBytes + MapPackageSpec.MIN_FREE_HEADROOM_BYTES
            val avail = storageManager.availablePrivateStorageBytes()
            if (avail < needed) {
                return@withContext PackageInstallOutcome.Failed(
                    title = "Insufficient Storage",
                    reason = "Requires ${MapPackageManifestParser.formatBytes(needed)}, " +
                        "but only ${MapPackageManifestParser.formatBytes(avail)} free on head unit."
                )
            }

            // Copy all files from USB/SAF into private staging directory.
            val fileEntries = entries.filter { !it.isDirectory }
            val totalCopyBytes = fileEntries.sumOf { it.sizeBytes.coerceAtLeast(0L) }.coerceAtLeast(1L)
            var copiedBytes = 0L
            val buffer = ByteArray(64 * 1024)

            for (item in fileEntries) {
                coroutineContext.ensureActive()
                val targetFile = MapPackageManifestParser.resolveSafeChild(txDir, item.relativePath)
                targetFile.parentFile?.mkdirs()
                val input = contentResolver.openInputStream(item.docUri)
                    ?: return@withContext PackageInstallOutcome.Failed(
                        title = "USB Read Error",
                        reason = "Lost access to ${item.relativePath} during copy."
                    )
                input.use { stream ->
                    FileOutputStream(targetFile).use { out ->
                        var read: Int
                        while (stream.read(buffer).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            out.write(buffer, 0, read)
                            copiedBytes += read
                        }
                    }
                }
                onProgress(
                    PackageInstallProgress(
                        packageLabel = manifest.regionName,
                        stage = PackageInstallStage.COPYING,
                        bytesProcessed = copiedBytes,
                        totalBytes = totalCopyBytes,
                        progressFraction = (copiedBytes.toFloat() / totalCopyBytes.toFloat()).coerceIn(0f, 0.55f),
                        detail = "Copying ${item.relativePath}",
                        canCancel = true
                    )
                )
            }

            storageManager.verifyAndPromoteStagingDirectory(
                stagingPackageDir = txDir,
                sourceType = PackageInstallSource.USB_PENDRIVE,
                displayLabel = manifest.regionName,
                onProgress = onProgress
            )
        } catch (ce: CancellationException) {
            PackageInstallOutcome.Cancelled("USB map import cancelled.")
        } catch (t: Throwable) {
            PackageInstallOutcome.Failed(
                title = "USB Import Failed",
                reason = t.message ?: "Unable to copy map package from selected folder."
            )
        } finally {
            runCatching { txDir.deleteRecursively() }
        }
    }

    private data class SafTreeEntry(
        val relativePath: String,
        val docUri: Uri,
        val isDirectory: Boolean,
        val sizeBytes: Long
    )

    private fun collectSafFiles(
        treeUri: Uri,
        parentDocId: String,
        prefix: String,
        depth: Int = 0
    ): List<SafTreeEntry> {
        if (depth > 8) return emptyList()
        val results = mutableListOf<SafTreeEntry>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: continue
                val mime = cursor.getString(mimeIdx).orEmpty()
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                results.add(SafTreeEntry(rel, docUri, isDir, size))
                if (isDir) {
                    results.addAll(collectSafFiles(treeUri, docId, rel, depth + 1))
                }
            }
        }
        return results
    }

    private fun queryUriMetadata(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "map-package.zip"
        var size = -1L
        runCatching {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0 && !c.isNull(nIdx)) name = c.getString(nIdx)
                    if (sIdx >= 0 && !c.isNull(sIdx)) size = c.getLong(sIdx)
                }
            }
        }
        return name to size
    }
}
