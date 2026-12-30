package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

sealed interface DocumentAttachmentImportResult {
    data class Success(
        val displayName: String,
        val localPath: String,
        val mimeType: String,
        val byteCount: Long
    ) : DocumentAttachmentImportResult

    data class Error(val message: String) : DocumentAttachmentImportResult
}

enum class DocumentFileAvailability {
    NO_ATTACHMENT,
    AVAILABLE,
    MISSING_OR_MOVED,
    UNREADABLE,
    INVALID_PATH
}

data class DocumentFileInspection(
    val availability: DocumentFileAvailability,
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val detailMessage: String = ""
) {
    val isAvailable: Boolean get() = availability == DocumentFileAvailability.AVAILABLE
    val isImage: Boolean get() = mimeType.startsWith("image/", ignoreCase = true)
    val isPdf: Boolean get() = mimeType.equals("application/pdf", ignoreCase = true)
}

/**
 * Copies user-selected SAF/Photo Picker vehicle documents (PDF, JPEG, PNG, WEBP)
 * into app-private offline storage (`filesDir/vehicle_documents/`) so they remain
 * viewable in the car even without external USB storage or internet connectivity.
 */
class VehicleDocumentAttachmentStore(private val context: Context) {

    suspend fun importDocument(sourceUri: Uri): DocumentAttachmentImportResult =
        withContext(Dispatchers.IO) {
            val docsDir = File(context.filesDir, DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            var stagingFile: File? = null
            try {
                val rawDisplayName = resolveDisplayName(sourceUri) ?: "vehicle_document"
                val mimeType = context.contentResolver.getType(sourceUri)
                    ?.trim()
                    ?.lowercase(Locale.US)
                    ?.ifBlank { guessMimeFromName(rawDisplayName) }
                    ?: guessMimeFromName(rawDisplayName)

                val safeExt = resolveExtension(rawDisplayName, mimeType)
                if (mimeType !in SUPPORTED_MIME_TYPES && safeExt !in SUPPORTED_EXTENSIONS) {
                    return@withContext DocumentAttachmentImportResult.Error(
                        "Unsupported file type. Choose a PDF, JPG, PNG, or WEBP file."
                    )
                }
                val normalizedMime = if (mimeType in SUPPORTED_MIME_TYPES) {
                    mimeType
                } else {
                    guessMimeFromName("file.$safeExt")
                }

                val targetName = "doc_${UUID.randomUUID().toString().take(8)}_${sanitizeFilename(rawDisplayName, safeExt)}"
                val temp = File(docsDir, "$targetName.tmp")
                stagingFile = temp

                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: return@withContext DocumentAttachmentImportResult.Error("Unable to open selected document.")

                var totalBytes = 0L
                inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > MAX_ATTACHMENT_BYTES) {
                                temp.delete()
                                return@withContext DocumentAttachmentImportResult.Error(
                                    "Document exceeds 15 MB limit for head-unit storage."
                                )
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }

                if (!temp.exists() || totalBytes <= 0L) {
                    temp.delete()
                    return@withContext DocumentAttachmentImportResult.Error("Selected file is empty.")
                }

                val finalFile = File(docsDir, targetName)
                if (!temp.renameTo(finalFile)) {
                    temp.copyTo(finalFile, overwrite = true)
                    temp.delete()
                }

                DocumentAttachmentImportResult.Success(
                    displayName = rawDisplayName.take(96),
                    localPath = finalFile.absolutePath,
                    mimeType = normalizedMime,
                    byteCount = totalBytes
                )
            } catch (_: SecurityException) {
                stagingFile?.delete()
                DocumentAttachmentImportResult.Error("Permission denied for the selected file.")
            } catch (t: Throwable) {
                stagingFile?.delete()
                DocumentAttachmentImportResult.Error(
                    t.localizedMessage ?: "Failed to attach document."
                )
            }
        }

    fun inspectAttachment(localPath: String?, storedMimeType: String = ""): DocumentFileInspection {
        val rawPath = localPath?.trim().orEmpty()
        if (rawPath.isBlank()) {
            return DocumentFileInspection(DocumentFileAvailability.NO_ATTACHMENT)
        }
        return runCatching {
            val docsDir = File(context.filesDir, DIR_NAME).canonicalFile
            val target = File(rawPath).canonicalFile
            val isOwned = target.path.startsWith(docsDir.path + File.separator)
            if (!isOwned) {
                return@runCatching DocumentFileInspection(
                    availability = DocumentFileAvailability.INVALID_PATH,
                    mimeType = storedMimeType.ifBlank { guessMimeFromName(target.name) },
                    detailMessage = "Stored file reference is outside app-private glovebox storage."
                )
            }
            if (!target.exists() || !target.isFile || target.length() <= 0L) {
                return@runCatching DocumentFileInspection(
                    availability = DocumentFileAvailability.MISSING_OR_MOVED,
                    mimeType = storedMimeType.ifBlank { guessMimeFromName(target.name) },
                    detailMessage = "File unavailable — it may have been moved or cleared."
                )
            }
            if (!target.canRead()) {
                return@runCatching DocumentFileInspection(
                    availability = DocumentFileAvailability.UNREADABLE,
                    sizeBytes = target.length(),
                    mimeType = storedMimeType.ifBlank { guessMimeFromName(target.name) },
                    detailMessage = "File exists but cannot be read."
                )
            }
            DocumentFileInspection(
                availability = DocumentFileAvailability.AVAILABLE,
                sizeBytes = target.length(),
                mimeType = storedMimeType.ifBlank { guessMimeFromName(target.name) }
            )
        }.getOrElse {
            DocumentFileInspection(
                availability = DocumentFileAvailability.INVALID_PATH,
                mimeType = storedMimeType,
                detailMessage = "Unable to verify stored file reference."
            )
        }
    }

    fun deleteAttachmentIfOwned(localPath: String?) {
        if (localPath.isNullOrBlank()) return
        runCatching {
            val docsDir = File(context.filesDir, DIR_NAME).canonicalFile
            val target = File(localPath).canonicalFile
            if (target.path.startsWith(docsDir.path + File.separator) && target.exists()) {
                target.delete()
            }
        }
    }

    fun createOpenAttachmentIntent(localPath: String, mimeType: String): Intent? {
        val inspection = inspectAttachment(localPath, mimeType)
        if (!inspection.isAvailable) return null
        val file = File(localPath)
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, file)
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, inspection.mimeType.ifBlank { guessMimeFromName(file.name) })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    private fun resolveExtension(displayName: String, mimeType: String): String {
        val existing = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        if (existing in SUPPORTED_EXTENSIONS) {
            return existing
        }
        return when (mimeType.lowercase(Locale.US)) {
            "application/pdf" -> "pdf"
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> existing.takeIf { it.isNotEmpty() && it.length <= 5 && it.all(Char::isLetterOrDigit) } ?: "dat"
        }
    }

    private fun sanitizeFilename(rawName: String, ext: String): String {
        val base = rawName.substringBeforeLast('.', rawName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "document" }
        return "$base.$ext"
    }

    companion object {
        private const val DIR_NAME = "vehicle_documents"
        private const val MAX_ATTACHMENT_BYTES = 15L * 1024L * 1024L
        val SUPPORTED_MIME_TYPES = setOf(
            "application/pdf",
            "image/jpeg",
            "image/png",
            "image/webp"
        )
        val SUPPORTED_EXTENSIONS = setOf("pdf", "jpg", "jpeg", "png", "webp")
    }
}
