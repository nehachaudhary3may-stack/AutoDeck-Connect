package com.example.medialibrary

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.example.music.DetectedUsbAudioVolume
import com.example.music.MusicAlbumGroup
import com.example.music.MusicArtistGroup
import com.example.music.MusicSourceOrigin
import com.example.music.MusicStorageRoot
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicLibraryRepository
import com.example.video.VideoLibraryItem
import com.example.video.VideoSourceOrigin
import com.example.video.VideoStorageRoot
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class MediaLibraryTab(val key: String, val label: String) {
    SONGS("songs", "Songs"),
    ARTISTS("artists", "Artists"),
    ALBUMS("albums", "Albums"),
    FOLDERS("folders", "Folders"),
    VIDEOS("videos", "Videos"),
    PLAYLISTS("playlists", "Playlists")
}

enum class MediaSortOption(val key: String, val label: String) {
    TITLE_ASC("title_asc", "Title A–Z"),
    TITLE_DESC("title_desc", "Title Z–A"),
    ARTIST("artist", "Artist"),
    ALBUM("album", "Album"),
    RECENT("recent", "Recent"),
    DURATION("duration", "Duration"),
    SIZE("size", "Size");

    companion object {
        fun fromKey(key: String?): MediaSortOption =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TITLE_ASC
    }
}

enum class MediaLibrarySourceFilter(val key: String, val label: String) {
    ALL("all", "All"),
    USB("usb", "USB"),
    LOCAL("local", "Local");

    fun matchesAudio(origin: MusicSourceOrigin): Boolean = when (this) {
        ALL -> true
        USB -> origin == MusicSourceOrigin.USB_DRIVE
        LOCAL -> origin == MusicSourceOrigin.INTERNAL_STORAGE || origin == MusicSourceOrigin.SINGLE_FILE
    }

    fun matchesVideo(origin: VideoSourceOrigin): Boolean = when (this) {
        ALL -> true
        USB -> origin == VideoSourceOrigin.USB_DRIVE
        LOCAL -> origin == VideoSourceOrigin.INTERNAL_STORAGE || origin == VideoSourceOrigin.SINGLE_FILE
    }
}

@Immutable
data class MediaPlaylist(
    val id: String,
    val name: String,
    val trackUris: List<String> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = createdAtMs
)

@Immutable
data class UnifiedMediaFolder(
    val folderKey: String,
    val displayName: String,
    val isUsb: Boolean,
    val audioCount: Int,
    val videoCount: Int
) {
    val totalCount: Int
        get() = audioCount + videoCount
}

@Immutable
data class MediaLibraryIndexSnapshot(
    val audioTracks: List<UsbAudioTrack> = emptyList(),
    val videos: List<VideoLibraryItem> = emptyList(),
    val lastScanEpochMs: Long = 0L,
    val duplicatesRemoved: Int = 0
)

@Immutable
data class MediaLibraryUiState(
    val audioTracks: List<UsbAudioTrack> = emptyList(),
    val videos: List<VideoLibraryItem> = emptyList(),
    val playlists: List<MediaPlaylist> = emptyList(),
    val favouriteUris: Set<String> = emptySet(),
    val audioRoots: List<MusicStorageRoot> = emptyList(),
    val videoRoots: List<VideoStorageRoot> = emptyList(),
    val detectedVolumes: List<DetectedUsbAudioVolume> = emptyList(),
    val activeTab: MediaLibraryTab = MediaLibraryTab.SONGS,
    val sourceFilter: MediaLibrarySourceFilter = MediaLibrarySourceFilter.ALL,
    val sortOption: MediaSortOption = MediaSortOption.TITLE_ASC,
    val searchQuery: String = "",
    val selectedArtistKey: String? = null,
    val selectedAlbumKey: String? = null,
    val selectedFolderKey: String? = null,
    val selectedPlaylistId: String? = null,
    val isScanning: Boolean = false,
    val lastScanEpochMs: Long = 0L,
    val duplicatesRemoved: Int = 0,
    val statusNotice: String? = null,
    val errorMessage: String? = null
) {
    val filteredSongs: List<UsbAudioTrack>
        get() = MediaLibraryFilterAndSorter.filterAndSortSongs(
            tracks = audioTracks,
            sourceFilter = sourceFilter,
            query = searchQuery,
            sortOption = sortOption
        )

    val filteredVideos: List<VideoLibraryItem>
        get() = MediaLibraryFilterAndSorter.filterAndSortVideos(
            videos = videos,
            sourceFilter = sourceFilter,
            query = searchQuery,
            sortOption = sortOption
        )

    val artists: List<MusicArtistGroup>
        get() = MediaLibraryFilterAndSorter.buildFilteredArtists(filteredSongs)

    val albums: List<MusicAlbumGroup>
        get() = MediaLibraryFilterAndSorter.buildFilteredAlbums(filteredSongs)

    val folders: List<UnifiedMediaFolder>
        get() = MediaLibraryFilterAndSorter.buildUnifiedFolders(filteredSongs, filteredVideos)

    val filteredPlaylists: List<MediaPlaylist>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            val base = if (q.isEmpty()) playlists else playlists.filter { it.name.lowercase(Locale.ROOT).contains(q) }
            return when (sortOption) {
                MediaSortOption.TITLE_DESC -> base.sortedByDescending { it.name.lowercase(Locale.ROOT) }
                MediaSortOption.RECENT -> base.sortedByDescending { it.updatedAtMs }
                else -> base.sortedBy { it.name.lowercase(Locale.ROOT) }
            }
        }

    val removableUsbMountedCount: Int
        get() = detectedVolumes.count { it.isRemovableUsb && it.isMounted }

    val availableUsbRootsCount: Int
        get() = audioRoots.count { it.isAvailable && it.origin == MusicSourceOrigin.USB_DRIVE } +
            videoRoots.count { it.isAvailable && it.origin == VideoSourceOrigin.USB_DRIVE }

    val activePlaylist: MediaPlaylist?
        get() = selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    fun tracksForPlaylist(playlist: MediaPlaylist): List<UsbAudioTrack> {
        val byUri = audioTracks.associateBy { it.uriString }
        return playlist.trackUris.mapNotNull { byUri[it] }
    }

    fun missingTrackCountForPlaylist(playlist: MediaPlaylist): Int {
        val byUri = audioTracks.associateBy { it.uriString }
        return playlist.trackUris.count { it !in byUri }
    }
}

data class DeduplicationResult<T>(
    val items: List<T>,
    val duplicatesRemoved: Int
)

/**
 * Eliminates duplicate music & video entries across SAF folder trees, single-file picks,
 * and scoped MediaStore queries while preserving the preferred copy (USB root / richer metadata).
 */
object MediaLibraryDeduplicator {

    fun deduplicateAudio(tracks: List<UsbAudioTrack>): DeduplicationResult<UsbAudioTrack> {
        val seenUris = HashSet<String>()
        val seenFingerprints = HashSet<String>()
        val unique = ArrayList<UsbAudioTrack>(tracks.size)
        var removed = 0

        // Prefer non-demo tracks, tracks with rootTreeUri (real SAF folder context), and richer tags.
        val prioritized = tracks
            .filterNot { it.isDemoTrack }
            .sortedWith(
                compareByDescending<UsbAudioTrack> { it.origin == MusicSourceOrigin.USB_DRIVE }
                    .thenByDescending { it.rootTreeUri != null }
                    .thenByDescending { it.durationMs > 0L }
                    .thenByDescending { !it.artist.equals("Unknown Artist", ignoreCase = true) }
            )

        for (track in prioritized) {
            val uriKey = track.uriString.trim()
            if (uriKey.isEmpty()) {
                removed++
                continue
            }
            val fingerprint = buildFingerprint(track.displayName, track.sizeBytes, track.durationMs)
            if (!seenUris.add(uriKey) || (fingerprint != null && !seenFingerprints.add(fingerprint))) {
                removed++
                continue
            }
            unique.add(track)
        }
        return DeduplicationResult(items = unique, duplicatesRemoved = removed)
    }

    fun deduplicateVideos(videos: List<VideoLibraryItem>): DeduplicationResult<VideoLibraryItem> {
        val seenUris = HashSet<String>()
        val seenFingerprints = HashSet<String>()
        val unique = ArrayList<VideoLibraryItem>(videos.size)
        var removed = 0

        val prioritized = videos.sortedWith(
            compareByDescending<VideoLibraryItem> { it.origin == VideoSourceOrigin.USB_DRIVE }
                .thenByDescending { it.rootTreeUri != null }
                .thenByDescending { it.durationMs > 0L }
                .thenByDescending { it.resumePositionMs > 0L }
        )

        for (video in prioritized) {
            val uriKey = video.uriString.trim()
            if (uriKey.isEmpty()) {
                removed++
                continue
            }
            val fingerprint = buildFingerprint(video.displayName, video.sizeBytes, video.durationMs)
            if (!seenUris.add(uriKey) || (fingerprint != null && !seenFingerprints.add(fingerprint))) {
                removed++
                continue
            }
            unique.add(video)
        }
        return DeduplicationResult(items = unique, duplicatesRemoved = removed)
    }

    private fun buildFingerprint(displayName: String, sizeBytes: Long, durationMs: Long): String? {
        val cleanName = displayName.trim().lowercase(Locale.ROOT)
        if (cleanName.isEmpty()) return null
        if (sizeBytes > 0L) return "name_size::$cleanName::$sizeBytes"
        if (durationMs > 0L) return "name_dur::$cleanName::${durationMs / 1000L}"
        return null
    }
}

object MediaLibraryFilterAndSorter {

    fun filterAndSortSongs(
        tracks: List<UsbAudioTrack>,
        sourceFilter: MediaLibrarySourceFilter,
        query: String,
        sortOption: MediaSortOption
    ): List<UsbAudioTrack> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = tracks.filter { track ->
            sourceFilter.matchesAudio(track.origin) && (
                q.isEmpty() ||
                    track.title.lowercase(Locale.ROOT).contains(q) ||
                    track.artist.lowercase(Locale.ROOT).contains(q) ||
                    track.album.lowercase(Locale.ROOT).contains(q) ||
                    track.folderName.lowercase(Locale.ROOT).contains(q) ||
                    track.displayName.lowercase(Locale.ROOT).contains(q)
                )
        }
        return when (sortOption) {
            MediaSortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase(Locale.ROOT) }
            MediaSortOption.TITLE_DESC -> filtered.sortedByDescending { it.title.lowercase(Locale.ROOT) }
            MediaSortOption.ARTIST -> filtered.sortedWith(
                compareBy<UsbAudioTrack> { it.artist.lowercase(Locale.ROOT) }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            MediaSortOption.ALBUM -> filtered.sortedWith(
                compareBy<UsbAudioTrack> { it.album.lowercase(Locale.ROOT) }
                    .thenBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            MediaSortOption.RECENT -> filtered.sortedWith(
                compareByDescending<UsbAudioTrack> { it.lastModifiedMs }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            MediaSortOption.DURATION -> filtered.sortedWith(
                compareByDescending<UsbAudioTrack> { it.durationMs }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            MediaSortOption.SIZE -> filtered.sortedWith(
                compareByDescending<UsbAudioTrack> { it.sizeBytes }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
        }
    }

    fun filterAndSortVideos(
        videos: List<VideoLibraryItem>,
        sourceFilter: MediaLibrarySourceFilter,
        query: String,
        sortOption: MediaSortOption
    ): List<VideoLibraryItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        val filtered = videos.filter { video ->
            sourceFilter.matchesVideo(video.origin) && (
                q.isEmpty() ||
                    video.displayName.lowercase(Locale.ROOT).contains(q) ||
                    video.folderName.lowercase(Locale.ROOT).contains(q)
                )
        }
        return when (sortOption) {
            MediaSortOption.TITLE_DESC -> filtered.sortedByDescending { it.displayName.lowercase(Locale.ROOT) }
            MediaSortOption.RECENT -> filtered.sortedWith(
                compareByDescending<VideoLibraryItem> { it.lastModifiedMs }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            MediaSortOption.DURATION -> filtered.sortedWith(
                compareByDescending<VideoLibraryItem> { it.durationMs }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            MediaSortOption.SIZE -> filtered.sortedWith(
                compareByDescending<VideoLibraryItem> { it.sizeBytes }
                    .thenBy { it.displayName.lowercase(Locale.ROOT) }
            )
            else -> filtered.sortedBy { it.displayName.lowercase(Locale.ROOT) }
        }
    }

    fun buildFilteredArtists(songs: List<UsbAudioTrack>): List<MusicArtistGroup> =
        UsbMusicLibraryRepository.buildArtistGroups(songs)

    fun buildFilteredAlbums(songs: List<UsbAudioTrack>): List<MusicAlbumGroup> =
        UsbMusicLibraryRepository.buildAlbumGroups(songs)

    fun buildUnifiedFolders(
        songs: List<UsbAudioTrack>,
        videos: List<VideoLibraryItem>
    ): List<UnifiedMediaFolder> {
        data class Acc(val key: String, val name: String, val isUsb: Boolean, var audio: Int, var video: Int)
        val map = LinkedHashMap<String, Acc>()

        for (song in songs) {
            val normKey = "${if (song.origin == MusicSourceOrigin.USB_DRIVE) "usb" else "local"}::${song.folderName.lowercase(Locale.ROOT)}"
            val existing = map[normKey]
            if (existing == null) {
                map[normKey] = Acc(normKey, song.folderName, song.origin == MusicSourceOrigin.USB_DRIVE, 1, 0)
            } else {
                existing.audio += 1
            }
        }
        for (video in videos) {
            val normKey = "${if (video.origin == VideoSourceOrigin.USB_DRIVE) "usb" else "local"}::${video.folderName.lowercase(Locale.ROOT)}"
            val existing = map[normKey]
            if (existing == null) {
                map[normKey] = Acc(normKey, video.folderName, video.origin == VideoSourceOrigin.USB_DRIVE, 0, 1)
            } else {
                existing.video += 1
            }
        }
        return map.values.map {
            UnifiedMediaFolder(
                folderKey = it.key,
                displayName = it.name,
                isUsb = it.isUsb,
                audioCount = it.audio,
                videoCount = it.video
            )
        }.sortedWith(
            compareByDescending<UnifiedMediaFolder> { it.isUsb }
                .thenBy { it.displayName.lowercase(Locale.ROOT) }
        )
    }

    fun songsInFolder(songs: List<UsbAudioTrack>, folderKey: String): List<UsbAudioTrack> =
        songs.filter { song ->
            val key = "${if (song.origin == MusicSourceOrigin.USB_DRIVE) "usb" else "local"}::${song.folderName.lowercase(Locale.ROOT)}"
            key == folderKey
        }

    fun videosInFolder(videos: List<VideoLibraryItem>, folderKey: String): List<VideoLibraryItem> =
        videos.filter { video ->
            val key = "${if (video.origin == VideoSourceOrigin.USB_DRIVE) "usb" else "local"}::${video.folderName.lowercase(Locale.ROOT)}"
            key == folderKey
        }
}

object MediaLibraryPlaylistOps {

    fun createPlaylist(
        playlists: List<MediaPlaylist>,
        name: String,
        initialTrackUris: List<String> = emptyList(),
        id: String = "pl_${UUID.randomUUID().toString().take(8)}",
        nowMs: Long = System.currentTimeMillis()
    ): List<MediaPlaylist> {
        val cleanName = name.trim().take(48)
        if (cleanName.isEmpty()) return playlists
        val dedupedUris = initialTrackUris.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val newPlaylist = MediaPlaylist(
            id = id,
            name = cleanName,
            trackUris = dedupedUris,
            createdAtMs = nowMs,
            updatedAtMs = nowMs
        )
        return listOf(newPlaylist) + playlists
    }

    fun renamePlaylist(
        playlists: List<MediaPlaylist>,
        playlistId: String,
        newName: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<MediaPlaylist> {
        val cleanName = newName.trim().take(48)
        if (cleanName.isEmpty()) return playlists
        return playlists.map {
            if (it.id == playlistId) it.copy(name = cleanName, updatedAtMs = nowMs) else it
        }
    }

    fun deletePlaylist(playlists: List<MediaPlaylist>, playlistId: String): List<MediaPlaylist> =
        playlists.filterNot { it.id == playlistId }

    fun addTracksToPlaylist(
        playlists: List<MediaPlaylist>,
        playlistId: String,
        trackUris: List<String>,
        nowMs: Long = System.currentTimeMillis()
    ): List<MediaPlaylist> {
        val incoming = trackUris.map { it.trim() }.filter { it.isNotEmpty() }
        if (incoming.isEmpty()) return playlists
        return playlists.map { pl ->
            if (pl.id == playlistId) {
                val merged = (pl.trackUris + incoming).distinct()
                if (merged.size == pl.trackUris.size) pl else pl.copy(trackUris = merged, updatedAtMs = nowMs)
            } else {
                pl
            }
        }
    }

    fun removeTrackFromPlaylist(
        playlists: List<MediaPlaylist>,
        playlistId: String,
        trackUri: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<MediaPlaylist> = playlists.map { pl ->
        if (pl.id == playlistId) {
            val next = pl.trackUris.filterNot { it == trackUri }
            if (next.size == pl.trackUris.size) pl else pl.copy(trackUris = next, updatedAtMs = nowMs)
        } else {
            pl
        }
    }

    fun moveTrack(
        playlists: List<MediaPlaylist>,
        playlistId: String,
        trackUri: String,
        delta: Int,
        nowMs: Long = System.currentTimeMillis()
    ): List<MediaPlaylist> = playlists.map { pl ->
        if (pl.id != playlistId) return@map pl
        val list = pl.trackUris.toMutableList()
        val idx = list.indexOf(trackUri)
        if (idx < 0) return@map pl
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return@map pl
        val moved = list.removeAt(idx)
        list.add(target, moved)
        pl.copy(trackUris = list, updatedAtMs = nowMs)
    }
}

/**
 * Local offline persistence for playlists, cached media metadata index, and sort preferences.
 * Never seeds fake songs, videos, or playlists.
 */
open class MediaLibraryStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    open fun loadPlaylists(): List<MediaPlaylist> {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val tracksArr = obj.optJSONArray("tracks")
                    val uris = buildList {
                        if (tracksArr != null) {
                            for (j in 0 until tracksArr.length()) {
                                val u = tracksArr.optString(j).trim()
                                if (u.isNotEmpty()) add(u)
                            }
                        }
                    }.distinct()
                    add(
                        MediaPlaylist(
                            id = id,
                            name = name,
                            trackUris = uris,
                            createdAtMs = obj.optLong("createdAt", 0L),
                            updatedAtMs = obj.optLong("updatedAt", 0L)
                        )
                    )
                }
            }.distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    open fun savePlaylists(playlists: List<MediaPlaylist>) {
        val arr = JSONArray()
        playlists.distinctBy { it.id }.take(MAX_PLAYLISTS).forEach { pl ->
            arr.put(
                JSONObject()
                    .put("id", pl.id)
                    .put("name", pl.name)
                    .put("createdAt", pl.createdAtMs)
                    .put("updatedAt", pl.updatedAtMs)
                    .put("tracks", JSONArray().apply {
                        pl.trackUris.distinct().take(MAX_TRACKS_PER_PLAYLIST).forEach { put(it) }
                    })
            )
        }
        prefs.edit().putString(KEY_PLAYLISTS, arr.toString()).apply()
    }

    open fun loadSortOption(): MediaSortOption =
        MediaSortOption.fromKey(prefs.getString(KEY_SORT_OPTION, null))

    open fun saveSortOption(option: MediaSortOption) {
        prefs.edit().putString(KEY_SORT_OPTION, option.key).apply()
    }

    open fun loadCachedIndex(): MediaLibraryIndexSnapshot {
        val raw = prefs.getString(KEY_INDEX_SNAPSHOT, null) ?: return MediaLibraryIndexSnapshot()
        return runCatching {
            val obj = JSONObject(raw)
            val audioArr = obj.optJSONArray("audio")
            val audio = buildList {
                if (audioArr != null) {
                    for (i in 0 until audioArr.length()) {
                        val t = audioArr.optJSONObject(i) ?: continue
                        val uri = t.optString("uri").trim()
                        if (uri.isEmpty()) continue
                        add(
                            UsbAudioTrack(
                                uriString = uri,
                                title = t.optString("title", "Unknown Track"),
                                artist = t.optString("artist", "Unknown Artist"),
                                album = t.optString("album", "Unknown Album"),
                                displayName = t.optString("displayName", "Audio"),
                                folderKey = t.optString("folderKey", ""),
                                folderName = t.optString("folderName", "Music"),
                                rootTreeUri = t.optString("rootTreeUri", "").ifBlank { null },
                                origin = MusicSourceOrigin.fromKey(t.optString("origin")),
                                mimeType = t.optString("mimeType", "audio/*"),
                                durationMs = t.optLong("durationMs", 0L),
                                sizeBytes = t.optLong("sizeBytes", 0L),
                                trackNumber = t.optInt("trackNumber", 0),
                                lastModifiedMs = t.optLong("lastModifiedMs", 0L)
                            )
                        )
                    }
                }
            }
            val videoArr = obj.optJSONArray("videos")
            val videos = buildList {
                if (videoArr != null) {
                    for (i in 0 until videoArr.length()) {
                        val v = videoArr.optJSONObject(i) ?: continue
                        val uri = v.optString("uri").trim()
                        if (uri.isEmpty()) continue
                        add(
                            VideoLibraryItem(
                                uriString = uri,
                                displayName = v.optString("name", "Video"),
                                folderKey = v.optString("folderKey", ""),
                                folderName = v.optString("folderName", "Videos"),
                                rootTreeUri = v.optString("rootTreeUri", "").ifBlank { null },
                                origin = VideoSourceOrigin.fromKey(v.optString("origin")),
                                mimeType = v.optString("mimeType", "video/*"),
                                sizeBytes = v.optLong("sizeBytes", 0L),
                                durationMs = v.optLong("durationMs", 0L),
                                resumePositionMs = v.optLong("resumePositionMs", 0L),
                                lastModifiedMs = v.optLong("lastModifiedMs", 0L)
                            )
                        )
                    }
                }
            }
            MediaLibraryIndexSnapshot(
                audioTracks = audio,
                videos = videos,
                lastScanEpochMs = obj.optLong("lastScanMs", 0L),
                duplicatesRemoved = obj.optInt("dupesRemoved", 0)
            )
        }.getOrDefault(MediaLibraryIndexSnapshot())
    }

    open fun saveCachedIndex(snapshot: MediaLibraryIndexSnapshot) {
        val obj = JSONObject()
            .put("lastScanMs", snapshot.lastScanEpochMs)
            .put("dupesRemoved", snapshot.duplicatesRemoved)
            .put("audio", JSONArray().apply {
                snapshot.audioTracks.take(MAX_CACHED_AUDIO).forEach { t ->
                    put(
                        JSONObject()
                            .put("uri", t.uriString)
                            .put("title", t.title)
                            .put("artist", t.artist)
                            .put("album", t.album)
                            .put("displayName", t.displayName)
                            .put("folderKey", t.folderKey)
                            .put("folderName", t.folderName)
                            .put("rootTreeUri", t.rootTreeUri ?: "")
                            .put("origin", t.origin.storageKey)
                            .put("mimeType", t.mimeType)
                            .put("durationMs", t.durationMs)
                            .put("sizeBytes", t.sizeBytes)
                            .put("trackNumber", t.trackNumber)
                            .put("lastModifiedMs", t.lastModifiedMs)
                    )
                }
            })
            .put("videos", JSONArray().apply {
                snapshot.videos.take(MAX_CACHED_VIDEOS).forEach { v ->
                    put(
                        JSONObject()
                            .put("uri", v.uriString)
                            .put("name", v.displayName)
                            .put("folderKey", v.folderKey)
                            .put("folderName", v.folderName)
                            .put("rootTreeUri", v.rootTreeUri ?: "")
                            .put("origin", v.origin.storageKey)
                            .put("mimeType", v.mimeType)
                            .put("sizeBytes", v.sizeBytes)
                            .put("durationMs", v.durationMs)
                            .put("resumePositionMs", v.resumePositionMs)
                            .put("lastModifiedMs", v.lastModifiedMs)
                    )
                }
            })
        prefs.edit().putString(KEY_INDEX_SNAPSHOT, obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_media_library_manager"
        private const val KEY_PLAYLISTS = "playlists_json"
        private const val KEY_SORT_OPTION = "sort_option"
        private const val KEY_INDEX_SNAPSHOT = "index_snapshot_json"
        private const val MAX_PLAYLISTS = 100
        private const val MAX_TRACKS_PER_PLAYLIST = 500
        private const val MAX_CACHED_AUDIO = 1500
        private const val MAX_CACHED_VIDEOS = 600
    }
}
