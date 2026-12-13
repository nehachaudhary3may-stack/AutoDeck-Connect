package com.example.music

import android.content.Context
import android.content.SharedPreferences
import com.example.media.MediaRepeatMode
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Persisted playback restoration snapshot saved across launcher restarts.
 */
data class SavedPlaybackSnapshot(
    val trackUri: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queueUris: List<String> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val repeatMode: MediaRepeatMode = MediaRepeatMode.OFF,
    val savedTrackFallback: UsbAudioTrack? = null
)

/**
 * Persists USB Music Player SAF folder roots, cached audio metadata, favourites, recently played
 * history, and last playback state/position locally in private SharedPreferences.
 */
class UsbMusicStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadStorageRoots(): List<MusicStorageRoot> {
        val raw = prefs.getString(KEY_STORAGE_ROOTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri", "")
                    if (uri.isBlank()) continue
                    add(
                        MusicStorageRoot(
                            treeUri = uri,
                            label = obj.optString("label", "USB Drive"),
                            origin = MusicSourceOrigin.fromKey(obj.optString("origin", null)),
                            isAvailable = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveStorageRoots(roots: List<MusicStorageRoot>) {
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

    fun loadFavourites(): Set<String> {
        val raw = prefs.getString(KEY_FAVOURITES, null) ?: return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    val uri = array.optString(i, "")
                    if (uri.isNotBlank()) add(uri)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun saveFavourites(uris: Set<String>) {
        val array = JSONArray()
        uris.forEach { array.put(it) }
        prefs.edit().putString(KEY_FAVOURITES, array.toString()).apply()
    }

    fun toggleFavourite(uriString: String): Set<String> {
        val current = loadFavourites().toMutableSet()
        if (!current.add(uriString)) {
            current.remove(uriString)
        }
        saveFavourites(current)
        return current
    }

    fun loadRecentlyPlayed(): List<String> {
        val raw = prefs.getString(KEY_RECENTLY_PLAYED, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val uri = array.optString(i, "")
                    if (uri.isNotBlank()) add(uri)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun recordRecentlyPlayed(uriString: String): List<String> {
        if (uriString.isBlank()) return loadRecentlyPlayed()
        val updated = buildList {
            add(uriString)
            loadRecentlyPlayed()
                .filterNot { it == uriString }
                .take(MAX_RECENTLY_PLAYED - 1)
                .forEach { add(it) }
        }
        val array = JSONArray()
        updated.forEach { array.put(it) }
        prefs.edit().putString(KEY_RECENTLY_PLAYED, array.toString()).apply()
        return updated
    }

    fun loadSingleAudioFiles(): List<UsbAudioTrack> {
        val raw = prefs.getString(KEY_SINGLE_FILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    trackFromJson(obj)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSingleAudioFile(track: UsbAudioTrack) {
        val updated = buildList {
            add(track)
            loadSingleAudioFiles()
                .filterNot { it.uriString == track.uriString }
                .take(MAX_SINGLE_FILES - 1)
                .forEach { add(it) }
        }
        val array = JSONArray()
        updated.forEach { array.put(trackToJson(it)) }
        prefs.edit().putString(KEY_SINGLE_FILES, array.toString()).apply()
    }

    fun savePlaybackSnapshot(snapshot: SavedPlaybackSnapshot) {
        val json = JSONObject().apply {
            put("trackUri", snapshot.trackUri)
            put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            put("durationMs", snapshot.durationMs.coerceAtLeast(0L))
            put("shuffle", snapshot.shuffleEnabled)
            put("repeat", snapshot.repeatMode.name)
            put("queue", JSONArray().apply {
                snapshot.queueUris.take(MAX_SAVED_QUEUE).forEach { put(it) }
            })
            snapshot.savedTrackFallback?.let { put("trackFallback", trackToJson(it)) }
        }
        prefs.edit().putString(KEY_PLAYBACK_SNAPSHOT, json.toString()).apply()
    }

    fun loadPlaybackSnapshot(): SavedPlaybackSnapshot? {
        val raw = prefs.getString(KEY_PLAYBACK_SNAPSHOT, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val trackUri = json.optString("trackUri", "")
            val queueArray = json.optJSONArray("queue")
            val queueUris = buildList {
                if (queueArray != null) {
                    for (i in 0 until queueArray.length()) {
                        val u = queueArray.optString(i, "")
                        if (u.isNotBlank()) add(u)
                    }
                }
            }
            val repeatMode = runCatching {
                MediaRepeatMode.valueOf(json.optString("repeat", MediaRepeatMode.OFF.name))
            }.getOrDefault(MediaRepeatMode.OFF)
            val fallbackObj = json.optJSONObject("trackFallback")
            SavedPlaybackSnapshot(
                trackUri = trackUri,
                positionMs = json.optLong("positionMs", 0L).coerceAtLeast(0L),
                durationMs = json.optLong("durationMs", 0L).coerceAtLeast(0L),
                queueUris = queueUris,
                shuffleEnabled = json.optBoolean("shuffle", false),
                repeatMode = repeatMode,
                savedTrackFallback = fallbackObj?.let { trackFromJson(it) }
            )
        }.getOrNull()
    }

    private fun trackToJson(track: UsbAudioTrack): JSONObject = JSONObject().apply {
        put("uri", track.uriString)
        put("title", track.title)
        put("artist", track.artist)
        put("album", track.album)
        put("displayName", track.displayName)
        put("folderKey", track.folderKey)
        put("folderName", track.folderName)
        put("rootTreeUri", track.rootTreeUri ?: "")
        put("origin", track.origin.storageKey)
        put("mimeType", track.mimeType)
        put("durationMs", track.durationMs)
        put("sizeBytes", track.sizeBytes)
        put("trackNumber", track.trackNumber)
        put("lastModifiedMs", track.lastModifiedMs)
    }

    private fun trackFromJson(obj: JSONObject): UsbAudioTrack? {
        val uri = obj.optString("uri", "")
        if (uri.isBlank()) return null
        val rootUri = obj.optString("rootTreeUri", "").ifBlank { null }
        return UsbAudioTrack(
            uriString = uri,
            title = obj.optString("title", "Unknown Track"),
            artist = obj.optString("artist", "Unknown Artist"),
            album = obj.optString("album", "Unknown Album"),
            displayName = obj.optString("displayName", "Audio"),
            folderKey = obj.optString("folderKey", SINGLE_AUDIO_FOLDER_KEY),
            folderName = obj.optString("folderName", "Selected Music"),
            rootTreeUri = rootUri,
            origin = MusicSourceOrigin.fromKey(obj.optString("origin", null)),
            mimeType = obj.optString("mimeType", "audio/*"),
            durationMs = obj.optLong("durationMs", 0L),
            sizeBytes = obj.optLong("sizeBytes", 0L),
            trackNumber = obj.optInt("trackNumber", 0),
            lastModifiedMs = obj.optLong("lastModifiedMs", 0L)
        )
    }

    companion object {
        private const val PREFS_NAME = "autodeck_usb_music_store"
        private const val KEY_STORAGE_ROOTS = "music_saf_roots_json"
        private const val KEY_FAVOURITES = "music_favourites_json"
        private const val KEY_RECENTLY_PLAYED = "music_recently_played_json"
        private const val KEY_SINGLE_FILES = "music_single_files_json"
        private const val KEY_PLAYBACK_SNAPSHOT = "music_playback_snapshot_json"
        const val SINGLE_AUDIO_FOLDER_KEY = "__selected_audio__"
        private const val MAX_RECENTLY_PLAYED = 50
        private const val MAX_SINGLE_FILES = 40
        private const val MAX_SAVED_QUEUE = 250
        const val RESTORE_MIN_POSITION_MS = 2_000L
        const val RESTORE_MAX_RATIO = 0.96f

        fun shouldRestorePosition(positionMs: Long, durationMs: Long): Boolean {
            if (positionMs < RESTORE_MIN_POSITION_MS) return false
            if (durationMs > 0L && (positionMs.toFloat() / durationMs.toFloat()) >= RESTORE_MAX_RATIO) {
                return false
            }
            return true
        }

        fun cycleRepeatMode(current: MediaRepeatMode): MediaRepeatMode = when (current) {
            MediaRepeatMode.OFF -> MediaRepeatMode.ALL
            MediaRepeatMode.ALL -> MediaRepeatMode.ONE
            MediaRepeatMode.ONE -> MediaRepeatMode.OFF
        }

        /**
         * Computes the next track index in the active playback queue respecting shuffle & repeat modes.
         * Returns `-1` when reaching the end of the queue with Repeat OFF on automatic advance.
         */
        fun computeNextIndex(
            currentIndex: Int,
            queueSize: Int,
            repeatMode: MediaRepeatMode,
            shuffleEnabled: Boolean,
            userInitiated: Boolean,
            randomIndexProvider: (Int) -> Int = { size -> kotlin.random.Random.nextInt(size) }
        ): Int {
            if (queueSize <= 0) return -1
            if (!userInitiated && repeatMode == MediaRepeatMode.ONE) {
                return currentIndex.coerceIn(0, queueSize - 1)
            }
            if (shuffleEnabled && queueSize > 1) {
                var candidate = randomIndexProvider(queueSize).coerceIn(0, queueSize - 1)
                if (candidate == currentIndex) {
                    candidate = (currentIndex + 1) % queueSize
                }
                return candidate
            }
            val next = currentIndex + 1
            return when {
                next < queueSize -> next
                repeatMode == MediaRepeatMode.ALL || userInitiated -> 0
                else -> -1
            }
        }

        /**
         * Computes the previous track index (wraps around when Repeat All is active or stays at 0).
         */
        fun computePreviousIndex(
            currentIndex: Int,
            queueSize: Int,
            repeatMode: MediaRepeatMode
        ): Int {
            if (queueSize <= 0) return -1
            if (currentIndex > 0) return currentIndex - 1
            return if (repeatMode == MediaRepeatMode.ALL) queueSize - 1 else 0
        }

        fun formatDuration(durationMs: Long): String {
            if (durationMs <= 0L) return "0:00"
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
}
