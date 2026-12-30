package com.example.usb

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SharedPreferences store persisting user-granted SAF folder tree URIs for USB File Centre.
 * Stores metadata only — never fabricates files or storage volumes.
 */
class UsbFileCentreStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadLinkedRoots(): List<UsbLinkedRoot> {
        val raw = prefs.getString(KEY_LINKED_ROOTS, null) ?: return emptyList()
        return decodeRoots(raw)
    }

    fun saveLinkedRoots(roots: List<UsbLinkedRoot>) {
        prefs.edit().putString(KEY_LINKED_ROOTS, encodeRoots(roots)).apply()
    }

    fun loadPreferences(): UsbLibraryPreferences {
        val raw = prefs.getString(KEY_PREFERENCES, null) ?: return UsbLibraryPreferences()
        return decodePreferences(raw)
    }

    fun savePreferences(preferences: UsbLibraryPreferences) {
        prefs.edit().putString(KEY_PREFERENCES, encodePreferences(preferences)).apply()
    }

    fun loadRecentMedia(): List<UsbRecentMediaItem> {
        val raw = prefs.getString(KEY_RECENT_MEDIA, null) ?: return emptyList()
        return decodeRecentMedia(raw)
    }

    fun saveRecentMedia(items: List<UsbRecentMediaItem>) {
        prefs.edit().putString(KEY_RECENT_MEDIA, encodeRecentMedia(items)).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_usb_file_centre"
        private const val KEY_LINKED_ROOTS = "linked_roots_json"
        private const val KEY_PREFERENCES = "smart_usb_preferences_json"
        private const val KEY_RECENT_MEDIA = "smart_usb_recent_media_json"
        const val MAX_RECENT_MEDIA_ITEMS = 15

        fun encodeRoots(roots: List<UsbLinkedRoot>): String {
            val arr = JSONArray()
            roots.forEach { root ->
                arr.put(
                    JSONObject().apply {
                        put("treeUri", root.treeUri)
                        put("label", root.label)
                        put("isRemovableUsb", root.isRemovableUsb)
                        put("volumeUuid", root.volumeUuid ?: "")
                        put("addedAtEpochMs", root.addedAtEpochMs)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeRoots(rawJson: String?): List<UsbLinkedRoot> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val uri = obj.optString("treeUri").takeIf { it.isNotBlank() } ?: continue
                        val label = obj.optString("label").ifBlank { "USB Storage" }
                        add(
                            UsbLinkedRoot(
                                treeUri = uri,
                                label = label,
                                isRemovableUsb = obj.optBoolean("isRemovableUsb", true),
                                isAvailable = true,
                                volumeUuid = obj.optString("volumeUuid").takeIf { it.isNotBlank() },
                                addedAtEpochMs = obj.optLong("addedAtEpochMs", 0L)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodePreferences(preferences: UsbLibraryPreferences): String {
            return JSONObject().apply {
                put("lastSelectedCategory", preferences.lastSelectedCategory.key)
                put("selectedSortOption", preferences.selectedSortOption.key)
                put("autoRefreshOnReconnect", preferences.autoRefreshOnReconnect)
                put("rememberLastFolder", preferences.rememberLastFolder)
                put("lastRootTreeUri", preferences.lastRootTreeUri)
                put("lastDocumentId", preferences.lastDocumentId)
            }.toString()
        }

        fun decodePreferences(rawJson: String?): UsbLibraryPreferences {
            if (rawJson.isNullOrBlank()) return UsbLibraryPreferences()
            return runCatching {
                val obj = JSONObject(rawJson)
                val catKey = obj.optString("lastSelectedCategory", UsbFileCategory.ALL.key)
                val sortKey = obj.optString("selectedSortOption", UsbSortOption.NAME_ASC.key)
                UsbLibraryPreferences(
                    lastSelectedCategory = UsbFileCategory.entries.firstOrNull { it.key == catKey } ?: UsbFileCategory.ALL,
                    selectedSortOption = UsbSortOption.entries.firstOrNull { it.key == sortKey } ?: UsbSortOption.NAME_ASC,
                    autoRefreshOnReconnect = obj.optBoolean("autoRefreshOnReconnect", true),
                    rememberLastFolder = obj.optBoolean("rememberLastFolder", true),
                    lastRootTreeUri = obj.optString("lastRootTreeUri", ""),
                    lastDocumentId = obj.optString("lastDocumentId", "")
                )
            }.getOrDefault(UsbLibraryPreferences())
        }

        fun encodeRecentMedia(items: List<UsbRecentMediaItem>): String {
            val arr = JSONArray()
            items.distinctBy { it.uriString }.take(MAX_RECENT_MEDIA_ITEMS).forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("uriString", item.uriString)
                        put("rootTreeUri", item.rootTreeUri)
                        put("name", item.name)
                        put("category", item.category.key)
                        put("extension", item.extension)
                        put("mimeType", item.mimeType)
                        put("sizeBytes", item.sizeBytes)
                        put("playedAtMs", item.playedAtMs)
                        put("metadataSummary", item.metadataSummary)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeRecentMedia(rawJson: String?): List<UsbRecentMediaItem> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val uri = obj.optString("uriString").takeIf { it.isNotBlank() } ?: continue
                        val catKey = obj.optString("category", UsbFileCategory.OTHER.key)
                        add(
                            UsbRecentMediaItem(
                                uriString = uri,
                                rootTreeUri = obj.optString("rootTreeUri", ""),
                                name = obj.optString("name").ifBlank { "Media file" },
                                category = UsbFileCategory.entries.firstOrNull { it.key == catKey } ?: UsbFileCategory.OTHER,
                                extension = obj.optString("extension", ""),
                                mimeType = obj.optString("mimeType", "*/*"),
                                sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L),
                                playedAtMs = obj.optLong("playedAtMs", 0L).coerceAtLeast(0L),
                                metadataSummary = obj.optString("metadataSummary", "")
                            )
                        )
                    }
                }.distinctBy { it.uriString }.take(MAX_RECENT_MEDIA_ITEMS)
            }.getOrDefault(emptyList())
        }
    }
}
