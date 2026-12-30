package com.example.usb

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class UsbFileCategory(val key: String, val label: String) {
    ALL("all", "All"),
    MUSIC("music", "Music"),
    VIDEO("video", "Video"),
    PHOTOS("photos", "Photos"),
    DOCUMENTS("documents", "Documents"),
    OTHER("other", "Other")
}

enum class UsbConnectionStatus(val label: String) {
    NO_DEVICE("No USB Drive Connected"),
    CONNECTED_AWAITING_ACCESS("USB Detected — Grant Access"),
    CONNECTED_READY("USB Connected & Ready"),
    REMOVED("USB Drive Disconnected"),
    ERROR("USB Storage Error")
}

@Immutable
data class UsbStorageInfo(
    val totalBytes: Long? = null,
    val freeBytes: Long? = null,
    val usedBytes: Long? = null
) {
    val isAvailable: Boolean
        get() = totalBytes != null && totalBytes > 0L && freeBytes != null && freeBytes >= 0L

    val usedFraction: Float?
        get() {
            val total = totalBytes ?: return null
            val used = usedBytes ?: return null
            if (total <= 0L) return null
            return (used.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

@Immutable
data class UsbDetectedDevice(
    val id: String,
    val label: String,
    val isRemovableUsb: Boolean,
    val isMounted: Boolean,
    val isLinked: Boolean = false,
    val linkedTreeUri: String? = null,
    val storageInfo: UsbStorageInfo = UsbStorageInfo(),
    val isRawPeripheralOnly: Boolean = false,
    val detailText: String = ""
)

@Immutable
data class UsbLinkedRoot(
    val treeUri: String,
    val label: String,
    val isRemovableUsb: Boolean,
    val isAvailable: Boolean = true,
    val volumeUuid: String? = null,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
    val storageInfo: UsbStorageInfo = UsbStorageInfo()
)

@Immutable
data class UsbFolderBreadcrumb(
    val documentId: String,
    val label: String
)

@Immutable
data class UsbFileEntry(
    val uriString: String,
    val documentId: String,
    val rootTreeUri: String,
    val name: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val category: UsbFileCategory = UsbFileCategory.OTHER,
    val extension: String = "",
    val relativeFolder: String = ""
)

enum class UsbSortOption(val key: String, val label: String) {
    NAME_ASC("name_asc", "Name A–Z"),
    NAME_DESC("name_desc", "Name Z–A"),
    DATE_NEWEST("date_newest", "Newest"),
    SIZE_LARGEST("size_largest", "Largest"),
    FORMAT_ASC("format_asc", "Format")
}

@Immutable
data class UsbMediaMetadata(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val bitrateKbps: Int? = null
) {
    val hasAnyField: Boolean
        get() = !title.isNullOrBlank() ||
            !artist.isNullOrBlank() ||
            !album.isNullOrBlank() ||
            (durationMs != null && durationMs > 0L) ||
            (width != null && height != null && width > 0 && height > 0) ||
            (bitrateKbps != null && bitrateKbps > 0)

    fun toSummary(): String = buildList {
        artist?.takeIf { it.isNotBlank() }?.let { add(it) }
        durationMs?.takeIf { it > 0L }?.let { add(UsbFileCentreClassifier.formatDurationMs(it)) }
        if (width != null && height != null && width > 0 && height > 0) {
            add("${width}×${height}")
        }
        bitrateKbps?.takeIf { it > 0 }?.let { add("$it kbps") }
    }.joinToString(" • ")
}

@Immutable
data class UsbRecentMediaItem(
    val uriString: String,
    val rootTreeUri: String,
    val name: String,
    val category: UsbFileCategory,
    val extension: String = "",
    val mimeType: String = "*/*",
    val sizeBytes: Long = 0L,
    val playedAtMs: Long = 0L,
    val metadataSummary: String = ""
) {
    fun toFileEntry(): UsbFileEntry = UsbFileEntry(
        uriString = uriString,
        documentId = uriString,
        rootTreeUri = rootTreeUri,
        name = name,
        mimeType = mimeType,
        isDirectory = false,
        sizeBytes = sizeBytes,
        lastModifiedMs = playedAtMs,
        category = category,
        extension = extension
    )
}

@Immutable
data class UsbLibraryPreferences(
    val lastSelectedCategory: UsbFileCategory = UsbFileCategory.ALL,
    val selectedSortOption: UsbSortOption = UsbSortOption.NAME_ASC,
    val autoRefreshOnReconnect: Boolean = true,
    val rememberLastFolder: Boolean = true,
    val lastRootTreeUri: String = "",
    val lastDocumentId: String = ""
)

@Immutable
data class UsbFileCentreUiState(
    val connectionStatus: UsbConnectionStatus = UsbConnectionStatus.NO_DEVICE,
    val statusMessage: String = "Connect a USB pen drive or grant access to a folder to browse real files.",
    val detectedDevices: List<UsbDetectedDevice> = emptyList(),
    val linkedRoots: List<UsbLinkedRoot> = emptyList(),
    val activeRoot: UsbLinkedRoot? = null,
    val breadcrumbs: List<UsbFolderBreadcrumb> = emptyList(),
    val entries: List<UsbFileEntry> = emptyList(),
    val selectedCategory: UsbFileCategory = UsbFileCategory.ALL,
    val sortOption: UsbSortOption = UsbSortOption.NAME_ASC,
    val autoRefreshOnReconnect: Boolean = true,
    val rememberLastFolder: Boolean = true,
    val recentMedia: List<UsbRecentMediaItem> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val isCategoryScanActive: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val activePhotoPreview: UsbFileEntry? = null,
    val photoPreviewList: List<UsbFileEntry> = emptyList(),
    val activeDocumentPreview: UsbFileEntry? = null,
    val activeDocumentTextPreview: String? = null,
    val activeDocumentTruncated: Boolean = false,
    val isPreviewLoading: Boolean = false,
    val previewError: String? = null,
    val activeFileDetails: UsbFileEntry? = null,
    val activeFileMetadata: UsbMediaMetadata? = null,
    val isMetadataLoading: Boolean = false,
    val pendingRemoveRoot: UsbLinkedRoot? = null,
    val lastRefreshedEpochMs: Long = 0L
) {
    val visibleEntries: List<UsbFileEntry>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            val categoryFiltered = when (selectedCategory) {
                UsbFileCategory.ALL -> entries
                else -> entries.filter { it.isDirectory || it.category == selectedCategory }
            }
            val queryFiltered = if (q.isEmpty()) {
                categoryFiltered
            } else {
                categoryFiltered.filter {
                    it.name.lowercase(Locale.ROOT).contains(q) ||
                        it.relativeFolder.lowercase(Locale.ROOT).contains(q) ||
                        it.extension.lowercase(Locale.ROOT).contains(q) ||
                        it.mimeType.lowercase(Locale.ROOT).contains(q)
                }
            }
            val comparator: Comparator<UsbFileEntry> = when (sortOption) {
                UsbSortOption.NAME_ASC ->
                    compareByDescending<UsbFileEntry> { it.isDirectory }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                UsbSortOption.NAME_DESC ->
                    compareByDescending<UsbFileEntry> { it.isDirectory }
                        .thenByDescending { it.name.lowercase(Locale.ROOT) }
                UsbSortOption.DATE_NEWEST ->
                    compareByDescending<UsbFileEntry> { it.isDirectory }
                        .thenByDescending { it.lastModifiedMs }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                UsbSortOption.SIZE_LARGEST ->
                    compareByDescending<UsbFileEntry> { it.isDirectory }
                        .thenByDescending { it.sizeBytes }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                UsbSortOption.FORMAT_ASC ->
                    compareByDescending<UsbFileEntry> { it.isDirectory }
                        .thenBy { it.extension.ifBlank { "zzz" }.lowercase(Locale.ROOT) }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
            }
            return queryFiltered.sortedWith(comparator)
        }

    fun isRecentItemAvailable(item: UsbRecentMediaItem): Boolean {
        if (item.rootTreeUri.isBlank()) return true
        return linkedRoots.any { it.treeUri == item.rootTreeUri && it.isAvailable }
    }

    val removableUsbCount: Int
        get() = detectedDevices.count { it.isRemovableUsb }
}

object UsbFileCentreClassifier {

    private val audioExtensions = setOf(
        "mp3", "wav", "flac", "aac", "m4a", "ogg", "opus", "wma", "amr", "mid", "midi", "aiff"
    )
    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "wmv", "flv", "ts", "mpg", "mpeg"
    )
    private val imageExtensions = setOf(
        "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif"
    )
    private val documentExtensions = setOf(
        "pdf", "txt", "md", "csv", "json", "xml", "log",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "rtf", "odt", "ods"
    )
    private val textPreviewExtensions = setOf(
        "txt", "md", "csv", "json", "xml", "log", "ini", "cfg"
    )

    fun extractExtension(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return ""
        return name.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun classify(mimeType: String?, fileName: String, isDirectory: Boolean): UsbFileCategory {
        if (isDirectory) return UsbFileCategory.ALL
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        val ext = extractExtension(fileName)
        return when {
            mime.startsWith("audio/") || ext in audioExtensions -> UsbFileCategory.MUSIC
            mime.startsWith("video/") || ext in videoExtensions -> UsbFileCategory.VIDEO
            mime.startsWith("image/") || ext in imageExtensions -> UsbFileCategory.PHOTOS
            mime == "application/pdf" ||
                mime.startsWith("text/") ||
                mime.contains("word") ||
                mime.contains("spreadsheet") ||
                mime.contains("excel") ||
                mime.contains("presentation") ||
                mime.contains("powerpoint") ||
                mime == "application/json" ||
                mime == "application/xml" ||
                mime == "application/rtf" ||
                ext in documentExtensions -> UsbFileCategory.DOCUMENTS
            else -> UsbFileCategory.OTHER
        }
    }

    fun isTextPreviewable(entry: UsbFileEntry): Boolean {
        if (entry.isDirectory) return false
        val mime = entry.mimeType.lowercase(Locale.ROOT)
        return entry.extension in textPreviewExtensions ||
            mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml"
    }

    fun inferMimeType(fileName: String, reportedMime: String?): String {
        if (!reportedMime.isNullOrBlank() && reportedMime != "application/octet-stream") {
            return reportedMime
        }
        return when (extractExtension(fileName)) {
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "aac" -> "audio/aac"
            "m4a" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "gif" -> "image/gif"
            "heic", "heif" -> "image/heic"
            "pdf" -> "application/pdf"
            "txt", "log", "md", "ini", "cfg" -> "text/plain"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            else -> reportedMime?.takeIf { it.isNotBlank() } ?: "*/*"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatModifiedDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return runCatching {
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(epochMs))
        }.getOrDefault("")
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return ""
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
