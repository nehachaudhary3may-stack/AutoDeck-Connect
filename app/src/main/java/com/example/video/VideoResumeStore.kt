package com.example.video

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Persists per-video playback resume positions and granted SAF folder roots locally in
 * private SharedPreferences so AutoDeck remembers playback progress and linked USB / internal
 * folders across restarts.
 */
class VideoResumeStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadResumePositions(): Map<String, Long> {
        val raw = prefs.getString(KEY_RESUME_MAP, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = LinkedHashMap<String, Long>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val uri = keys.next()
                val pos = json.optLong(uri, 0L)
                if (pos > 0L) {
                    result[uri] = pos
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun getResumePosition(uriString: String): Long {
        if (uriString.isBlank()) return 0L
        return loadResumePositions()[uriString] ?: 0L
    }

    fun saveResumePosition(uriString: String, positionMs: Long, durationMs: Long) {
        if (uriString.isBlank()) return
        val current = loadResumePositions().toMutableMap()
        if (shouldSaveResumePosition(positionMs, durationMs)) {
            // Re-insert so LinkedHashMap keeps most recently played items at the end
            current.remove(uriString)
            current[uriString] = positionMs
            while (current.size > MAX_RESUME_ENTRIES) {
                val oldestKey = current.keys.firstOrNull() ?: break
                current.remove(oldestKey)
            }
        } else {
            current.remove(uriString)
        }
        persistResumeMap(current)
    }

    fun clearResumePosition(uriString: String) {
        if (uriString.isBlank()) return
        val current = loadResumePositions().toMutableMap()
        if (current.remove(uriString) != null) {
            persistResumeMap(current)
        }
    }

    private fun persistResumeMap(map: Map<String, Long>) {
        val json = JSONObject()
        map.forEach { (uri, pos) -> json.put(uri, pos) }
        prefs.edit().putString(KEY_RESUME_MAP, json.toString()).apply()
    }

    fun loadStorageRoots(): List<VideoStorageRoot> {
        val raw = prefs.getString(KEY_STORAGE_ROOTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val list = mutableListOf<VideoStorageRoot>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val uri = obj.optString("uri", "")
                if (uri.isBlank()) continue
                list.add(
                    VideoStorageRoot(
                        treeUri = uri,
                        label = obj.optString("label", "Folder"),
                        origin = VideoSourceOrigin.fromKey(obj.optString("origin", null)),
                        isAvailable = true
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveStorageRoots(roots: List<VideoStorageRoot>) {
        val array = JSONArray()
        roots.distinctBy { it.treeUri }.forEach { root ->
            array.put(
                JSONObject().apply {
                    put("uri", root.treeUri)
                    put("label", root.label)
                    put("origin", root.origin.storageKey)
                }
            )
        }
        prefs.edit().putString(KEY_STORAGE_ROOTS, array.toString()).apply()
    }

    fun loadRecentSingleVideos(): List<VideoLibraryItem> {
        val raw = prefs.getString(KEY_RECENT_SINGLE_FILES, null) ?: return emptyList()
        val resumeMap = loadResumePositions()
        return runCatching {
            val array = JSONArray(raw)
            val list = mutableListOf<VideoLibraryItem>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val uri = obj.optString("uri", "")
                if (uri.isBlank()) continue
                list.add(
                    VideoLibraryItem(
                        uriString = uri,
                        displayName = obj.optString("name", "Video"),
                        folderKey = SINGLE_FILES_FOLDER_KEY,
                        folderName = obj.optString("folder", "Selected Videos"),
                        rootTreeUri = null,
                        origin = VideoSourceOrigin.fromKey(obj.optString("origin", VideoSourceOrigin.SINGLE_FILE.storageKey)),
                        mimeType = obj.optString("mime", "video/*"),
                        sizeBytes = obj.optLong("size", 0L),
                        durationMs = obj.optLong("duration", 0L),
                        resumePositionMs = resumeMap[uri] ?: 0L,
                        lastModifiedMs = obj.optLong("modified", 0L)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveRecentSingleVideo(item: VideoLibraryItem) {
        val updated = buildList {
            add(item)
            loadRecentSingleVideos()
                .filterNot { it.uriString == item.uriString }
                .take(MAX_SINGLE_VIDEOS - 1)
                .forEach { add(it) }
        }
        persistSingleVideos(updated)
    }

    fun removeRecentSingleVideo(uriString: String) {
        val filtered = loadRecentSingleVideos().filterNot { it.uriString == uriString }
        persistSingleVideos(filtered)
    }

    private fun persistSingleVideos(items: List<VideoLibraryItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("uri", item.uriString)
                    put("name", item.displayName)
                    put("folder", item.folderName)
                    put("origin", item.origin.storageKey)
                    put("mime", item.mimeType)
                    put("size", item.sizeBytes)
                    put("duration", item.durationMs)
                    put("modified", item.lastModifiedMs)
                }
            )
        }
        prefs.edit().putString(KEY_RECENT_SINGLE_FILES, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_video_library"
        private const val KEY_RESUME_MAP = "resume_positions_json"
        private const val KEY_STORAGE_ROOTS = "saf_storage_roots_json"
        private const val KEY_RECENT_SINGLE_FILES = "recent_single_videos_json"
        const val SINGLE_FILES_FOLDER_KEY = "__selected_files__"
        private const val MAX_RESUME_ENTRIES = 150
        private const val MAX_SINGLE_VIDEOS = 25
        const val MIN_RESUME_SAVE_MS = 3_000L
        const val RESUME_COMPLETE_RATIO = 0.95f

        /**
         * Saves position only when playback has progressed past 3 seconds and has not reached
         * the final 5% of the video (so finished videos restart cleanly from 0:00).
         */
        fun shouldSaveResumePosition(positionMs: Long, durationMs: Long): Boolean {
            if (positionMs < MIN_RESUME_SAVE_MS) return false
            if (durationMs > 0L) {
                val ratio = positionMs.toFloat() / durationMs.toFloat()
                if (ratio >= RESUME_COMPLETE_RATIO) return false
            }
            return true
        }

        fun computeProgressFraction(positionMs: Long, durationMs: Long): Float {
            if (positionMs <= 0L || durationMs <= 0L) return 0f
            return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }

        fun formatVideoDuration(durationMs: Long): String {
            if (durationMs <= 0L) return "0:00"
            val totalSeconds = durationMs / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return ""
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
                mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
                else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
            }
        }
    }
}
