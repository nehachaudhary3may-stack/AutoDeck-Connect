package com.example.gallery

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.usb.UsbDetectedDevice
import com.example.usb.UsbFileEntry
import com.example.usb.UsbFolderBreadcrumb
import com.example.usb.UsbLinkedRoot
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PhotoSortOrder(val key: String, val label: String) {
    NEWEST("newest", "Newest"),
    OLDEST("oldest", "Oldest"),
    NAME_ASC("name_asc", "Name A–Z"),
    NAME_DESC("name_desc", "Name Z–A"),
    LARGEST("largest", "Largest")
}

enum class PhotoViewMode(val label: String) {
    ALL_PHOTOS("All Photos"),
    FOLDERS("Folders")
}

enum class SlideshowInterval(val seconds: Int, val label: String) {
    FAST(3, "3s"),
    MEDIUM(5, "5s"),
    RELAXED(8, "8s"),
    SLOW(12, "12s")
}

@Immutable
data class PhotoGalleryItem(
    val uriString: String,
    val documentId: String,
    val rootTreeUri: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val relativeFolder: String = "",
    val isPickedPhoto: Boolean = false,
    val isAvailable: Boolean = true
) {
    fun toUsbFileEntry(): UsbFileEntry = UsbFileEntry(
        uriString = uriString,
        documentId = documentId,
        rootTreeUri = rootTreeUri,
        name = name,
        mimeType = mimeType,
        isDirectory = false,
        sizeBytes = sizeBytes,
        lastModifiedMs = lastModifiedMs,
        relativeFolder = relativeFolder
    )
}

@Immutable
data class PhotoGalleryFolderCard(
    val documentId: String,
    val name: String,
    val rootTreeUri: String
)

enum class GalleryActiveSource {
    ALL_LINKED,
    PICKED_PHOTOS,
    FOLDER_ROOT
}

@Immutable
data class PhotoGalleryUiState(
    val detectedDevices: List<UsbDetectedDevice> = emptyList(),
    val linkedRoots: List<UsbLinkedRoot> = emptyList(),
    val activeSource: GalleryActiveSource = GalleryActiveSource.ALL_LINKED,
    val activeRoot: UsbLinkedRoot? = null,
    val viewMode: PhotoViewMode = PhotoViewMode.ALL_PHOTOS,
    val breadcrumbs: List<UsbFolderBreadcrumb> = emptyList(),
    val subfolders: List<PhotoGalleryFolderCard> = emptyList(),
    val photos: List<PhotoGalleryItem> = emptyList(),
    val pickedPhotos: List<PhotoGalleryItem> = emptyList(),
    val sortOrder: PhotoSortOrder = PhotoSortOrder.NEWEST,
    val isLoading: Boolean = false,
    val noticeMessage: String? = null,
    val errorMessage: String? = null,
    val viewerIndex: Int? = null,
    val isSlideshowPlaying: Boolean = false,
    val slideshowInterval: SlideshowInterval = SlideshowInterval.MEDIUM,
    val slideshowLoop: Boolean = true,
    val viewerIsMissing: Boolean = false,
    val viewerError: String? = null,
    val viewerDimensionsText: String? = null,
    val pendingRemoveRoot: UsbLinkedRoot? = null,
    val lastRefreshedEpochMs: Long = 0L
) {
    val visiblePhotos: List<PhotoGalleryItem>
        get() = PhotoGallerySorter.sort(photos, sortOrder)

    val activeViewerPhoto: PhotoGalleryItem?
        get() = viewerIndex?.let { visiblePhotos.getOrNull(it) }

    val removableUsbCount: Int
        get() = detectedDevices.count { it.isRemovableUsb }
}

object PhotoGallerySorter {
    fun sort(items: List<PhotoGalleryItem>, order: PhotoSortOrder): List<PhotoGalleryItem> =
        when (order) {
            PhotoSortOrder.NEWEST -> items.sortedWith(
                compareByDescending<PhotoGalleryItem> { it.lastModifiedMs }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
            PhotoSortOrder.OLDEST -> items.sortedWith(
                compareBy<PhotoGalleryItem> { if (it.lastModifiedMs > 0L) it.lastModifiedMs else Long.MAX_VALUE }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
            PhotoSortOrder.NAME_ASC -> items.sortedBy { it.name.lowercase(Locale.ROOT) }
            PhotoSortOrder.NAME_DESC -> items.sortedByDescending { it.name.lowercase(Locale.ROOT) }
            PhotoSortOrder.LARGEST -> items.sortedWith(
                compareByDescending<PhotoGalleryItem> { it.sizeBytes }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        }
}

object PhotoGalleryFormatter {
    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    fun formatDate(epochMs: Long): String {
        if (epochMs <= 0L) return "Date unavailable"
        return SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date(epochMs))
    }
}

/**
 * Lightweight local persistence for individual photos chosen via Android's zero-permission
 * Photo Picker. Never seeds fake images.
 */
open class PhotoGalleryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    open fun loadPickedPhotos(): List<PhotoGalleryItem> {
        val raw = prefs.getString(KEY_PICKED_PHOTOS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri").trim()
                    if (uri.isEmpty()) continue
                    add(
                        PhotoGalleryItem(
                            uriString = uri,
                            documentId = uri,
                            rootTreeUri = "",
                            name = obj.optString("name").ifBlank { "Photo" },
                            mimeType = obj.optString("mime").ifBlank { "image/*" },
                            sizeBytes = obj.optLong("size", 0L).coerceAtLeast(0L),
                            lastModifiedMs = obj.optLong("modified", 0L).coerceAtLeast(0L),
                            relativeFolder = "Picked Photos",
                            isPickedPhoto = true,
                            isAvailable = true
                        )
                    )
                }
            }.distinctBy { it.uriString }
        }.getOrDefault(emptyList())
    }

    open fun savePickedPhotos(items: List<PhotoGalleryItem>) {
        val arr = JSONArray()
        items.distinctBy { it.uriString }.take(MAX_PICKED_PHOTOS).forEach { item ->
            arr.put(
                JSONObject()
                    .put("uri", item.uriString)
                    .put("name", item.name)
                    .put("mime", item.mimeType)
                    .put("size", item.sizeBytes)
                    .put("modified", item.lastModifiedMs)
            )
        }
        prefs.edit().putString(KEY_PICKED_PHOTOS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_photo_gallery_store"
        private const val KEY_PICKED_PHOTOS = "picked_photos_json"
        private const val MAX_PICKED_PHOTOS = 300
    }
}
