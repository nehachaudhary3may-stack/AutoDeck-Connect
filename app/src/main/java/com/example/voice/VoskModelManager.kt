package com.example.voice

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Manages locally imported offline Vosk language models inside app-private internal storage.
 *
 * Security & Google Play compliance:
 * - Zero internet/network access: imports strictly from user-selected local ZIP via SAF.
 * - Zip-Slip protection: verifies canonical destination path for every extracted entry.
 * - Zero Dynamic Code Loading (DCL): rejects executable/binary entries (.so, .dex, .jar, .apk, etc.)
 *   and allows only passive acoustic/graph model data files.
 */
class VoskModelManager(context: Context) {

    private val appContext = context.applicationContext
    private val modelRootDir: File get() = File(appContext.filesDir, MODEL_DIR_NAME)
    private val stagingDir: File get() = File(appContext.filesDir, STAGING_DIR_NAME)
    private val metaFile: File get() = File(appContext.filesDir, META_FILE_NAME)

    fun inspectInstalledModel(): VoskModelInfo {
        val root = modelRootDir
        if (!root.exists() || !root.isDirectory) {
            return VoskModelInfo(
                isInstalled = false,
                displayName = "",
                modelDirPath = "",
                sizeBytes = 0L,
                statusDetail = "No offline Vosk model imported yet. Import a Vosk English model (.zip) from local storage."
            )
        }

        val resolvedModelDir = resolveValidVoskModelDirectory(root)
        if (resolvedModelDir == null) {
            return VoskModelInfo(
                isInstalled = false,
                displayName = "",
                modelDirPath = "",
                sizeBytes = 0L,
                statusDetail = "Stored Vosk model files are incomplete. Please re-import a valid Vosk model (.zip)."
            )
        }

        val savedName = runCatching {
            if (metaFile.exists()) metaFile.readText().trim() else ""
        }.getOrDefault("")
        val displayName = savedName.ifBlank { resolvedModelDir.name }
        val totalBytes = computeDirectorySize(resolvedModelDir)

        return VoskModelInfo(
            isInstalled = true,
            displayName = displayName,
            modelDirPath = resolvedModelDir.absolutePath,
            sizeBytes = totalBytes,
            statusDetail = "Offline Vosk model ready ($displayName)."
        )
    }

    /**
     * Copies a pre-packaged offline Vosk acoustic model from APK `assets/vosk_model/`
     * (if present) into internal storage when no user-imported model is installed yet.
     * Safe no-op when the APK was built without embedded acoustic model weights.
     */
    suspend fun installBundledModelFromAssetsIfPresent(): Boolean = withContext(Dispatchers.IO) {
        if (inspectInstalledModel().isInstalled) return@withContext true
        val assetManager = appContext.assets
        val topEntries = runCatching { assetManager.list(BUNDLED_ASSET_DIR) }.getOrNull()
        if (topEntries.isNullOrEmpty()) return@withContext false

        val stage = stagingDir
        try {
            if (stage.exists()) stage.deleteRecursively()
            if (!stage.mkdirs()) return@withContext false
            copyAssetDirRecursively(assetManager, BUNDLED_ASSET_DIR, stage)
            val validDir = resolveValidVoskModelDirectory(stage) ?: run {
                stage.deleteRecursively()
                return@withContext false
            }
            val dest = modelRootDir
            if (dest.exists()) dest.deleteRecursively()
            if (!validDir.renameTo(dest)) {
                validDir.copyRecursively(dest, overwrite = true)
            }
            stage.deleteRecursively()
            runCatching { metaFile.writeText("Bundled Creta Offline Model") }
            inspectInstalledModel().isInstalled
        } catch (_: Throwable) {
            runCatching { stage.deleteRecursively() }
            false
        }
    }

    private fun copyAssetDirRecursively(
        assetManager: android.content.res.AssetManager,
        assetPath: String,
        targetDir: File
    ) {
        val children = assetManager.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            targetDir.parentFile?.mkdirs()
            assetManager.open(assetPath).use { input ->
                FileOutputStream(targetDir).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            }
        } else {
            targetDir.mkdirs()
            children.forEach { child ->
                val childAsset = "$assetPath/$child"
                val childFile = File(targetDir, child)
                val nested = assetManager.list(childAsset).orEmpty()
                if (nested.isEmpty()) {
                    copyAssetDirRecursively(assetManager, childAsset, childFile)
                } else {
                    copyAssetDirRecursively(assetManager, childAsset, childFile)
                }
            }
        }
    }

    suspend fun importModelFromZip(
        sourceUri: Uri,
        onProgress: (Int) -> Unit = {}
    ): VoskModelImportResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(sourceUri)
            ?.removeSuffix(".zip")
            ?.removeSuffix(".ZIP")
            ?.trim()
            ?.take(80)
            .orEmpty()
            .ifBlank { "Offline Vosk Model" }

        val stage = stagingDir
        try {
            if (stage.exists()) stage.deleteRecursively()
            if (!stage.mkdirs()) {
                return@withContext VoskModelImportResult.Error(
                    "Unable to prepare internal storage for the voice model."
                )
            }

            val inputStream = appContext.contentResolver.openInputStream(sourceUri)
                ?: return@withContext VoskModelImportResult.Error(
                    "Unable to read the selected ZIP file."
                )

            val totalCompressedSize = resolveFileSize(sourceUri)
            var entryCount = 0
            var totalExtractedBytes = 0L
            val buffer = ByteArray(32 * 1024)
            var lastReportedPercent = 0

            inputStream.use { rawStream ->
                ZipInputStream(rawStream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            return@withContext VoskModelImportResult.Error(
                                "ZIP archive contains too many files to be a standard Vosk model."
                            )
                        }

                        val entryName = entry.name
                        if (isForbiddenExecutableEntry(entryName)) {
                            return@withContext VoskModelImportResult.Error(
                                "Rejected unsafe binary entry in ZIP: $entryName. Import only official Vosk model data archives."
                            )
                        }

                        val targetFile = resolveSafeZipTarget(stage, entryName)
                            ?: return@withContext VoskModelImportResult.Error(
                                "Invalid ZIP entry path detected ($entryName)."
                            )

                        if (entry.isDirectory) {
                            targetFile.mkdirs()
                        } else {
                            targetFile.parentFile?.mkdirs()
                            FileOutputStream(targetFile).use { fos ->
                                while (true) {
                                    val read = zis.read(buffer)
                                    if (read <= 0) break
                                    totalExtractedBytes += read
                                    if (totalExtractedBytes > MAX_EXTRACTED_BYTES) {
                                        return@withContext VoskModelImportResult.Error(
                                            "Model archive exceeds the 512 MB offline safety limit."
                                        )
                                    }
                                    fos.write(buffer, 0, read)
                                }
                            }
                        }

                        if (totalCompressedSize > 0L) {
                            // Uncompressed Vosk models are ~1.6x–2.2x compressed zip size; estimate smoothly up to 95%
                            val approxTotal = (totalCompressedSize * 1.8).toLong().coerceAtLeast(1L)
                            val pct = ((totalExtractedBytes * 95L) / approxTotal).toInt().coerceIn(5, 95)
                            if (pct > lastReportedPercent) {
                                lastReportedPercent = pct
                                onProgress(pct)
                            }
                        }

                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            if (entryCount == 0 || totalExtractedBytes == 0L) {
                stage.deleteRecursively()
                return@withContext VoskModelImportResult.Error(
                    "Selected file is not a valid ZIP archive or is empty."
                )
            }

            val validExtractedDir = resolveValidVoskModelDirectory(stage)
            if (validExtractedDir == null) {
                stage.deleteRecursively()
                return@withContext VoskModelImportResult.Error(
                    "ZIP does not contain a valid Vosk model (missing conf/model.conf or am/final.mdl). Please import a Vosk model such as vosk-model-small-en-us-0.15.zip."
                )
            }

            val destination = modelRootDir
            if (destination.exists()) {
                destination.deleteRecursively()
            }

            val moved = validExtractedDir.renameTo(destination)
            if (!moved) {
                validExtractedDir.copyRecursively(destination, overwrite = true)
            }
            if (stage.exists()) {
                stage.deleteRecursively()
            }

            runCatching { metaFile.writeText(displayName) }
            onProgress(100)

            val installedInfo = inspectInstalledModel()
            if (installedInfo.isInstalled) {
                VoskModelImportResult.Success(installedInfo)
            } else {
                VoskModelImportResult.Error("Model extracted, but validation failed after saving.")
            }
        } catch (e: Exception) {
            runCatching { stage.deleteRecursively() }
            VoskModelImportResult.Error(
                e.localizedMessage ?: "Failed to import offline Vosk model ZIP."
            )
        }
    }

    suspend fun removeInstalledModel(): Boolean = withContext(Dispatchers.IO) {
        val deletedModel = if (modelRootDir.exists()) modelRootDir.deleteRecursively() else true
        if (metaFile.exists()) runCatching { metaFile.delete() }
        deletedModel
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveFileSize(uri: Uri): Long {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
                } else -1L
            } ?: -1L
        } catch (_: Throwable) {
            -1L
        }
    }

    companion object {
        private const val BUNDLED_ASSET_DIR = "vosk_model"
        private const val MODEL_DIR_NAME = "vosk_model"
        private const val STAGING_DIR_NAME = "vosk_model_staging"
        private const val META_FILE_NAME = "vosk_model_meta.txt"
        private const val MAX_ZIP_ENTRIES = 5_000
        private const val MAX_EXTRACTED_BYTES = 512L * 1024L * 1024L

        private val FORBIDDEN_EXTENSIONS = setOf(
            ".so", ".dex", ".jar", ".apk", ".odex", ".vdex", ".oat", ".sh", ".elf", ".exe", ".dll"
        )

        /**
         * Returns true if a ZIP entry name represents executable or native code (Play DCL safety).
         */
        fun isForbiddenExecutableEntry(entryName: String): Boolean {
            val lower = entryName.trim().lowercase(Locale.ROOT)
            return FORBIDDEN_EXTENSIONS.any { lower.endsWith(it) }
        }

        /**
         * Resolves a ZIP entry safely inside [destDir], returning null on any Zip-Slip traversal attempt.
         */
        fun resolveSafeZipTarget(destDir: File, entryName: String): File? {
            if (entryName.isBlank()) return null
            val destCanonical = destDir.canonicalPath
            val candidate = File(destDir, entryName)
            val candidateCanonical = candidate.canonicalPath
            val expectedPrefix = if (destCanonical.endsWith(File.separator)) {
                destCanonical
            } else {
                destCanonical + File.separator
            }
            return if (candidateCanonical == destCanonical || candidateCanonical.startsWith(expectedPrefix)) {
                candidate
            } else {
                null
            }
        }

        /**
         * Inspects [dir] (and one level of single-folder nesting, standard for Vosk model zips)
         * to locate the directory containing valid Vosk acoustic model files.
         */
        fun resolveValidVoskModelDirectory(dir: File): File? {
            if (isVoskModelDirectory(dir)) return dir
            val childDirs = dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith("__MACOSX") }
                ?: return null
            for (child in childDirs) {
                if (isVoskModelDirectory(child)) return child
            }
            return null
        }

        fun isVoskModelDirectory(dir: File): Boolean {
            if (!dir.exists() || !dir.isDirectory) return false
            val hasAmFinal = File(dir, "am/final.mdl").isFile
            val hasRootFinal = File(dir, "final.mdl").isFile
            val hasModelConf = File(dir, "conf/model.conf").isFile
            val hasMfccConf = File(dir, "conf/mfcc.conf").isFile
            return (hasAmFinal || hasRootFinal) && (hasModelConf || hasMfccConf)
        }

        private fun computeDirectorySize(dir: File): Long {
            var sum = 0L
            dir.walkTopDown().forEach { file ->
                if (file.isFile) sum += file.length()
            }
            return sum
        }
    }
}
