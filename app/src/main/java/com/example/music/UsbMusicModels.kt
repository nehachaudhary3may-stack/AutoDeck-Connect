package com.example.music

import android.graphics.Bitmap
import com.example.media.MediaRepeatMode

/**
 * Six library browsing sections inside the native AutoDeck USB Music Player.
 */
enum class MusicLibrarySection(val key: String) {
    ALL_SONGS("all_songs"),
    FOLDERS("folders"),
    ALBUMS("albums"),
    ARTISTS("artists"),
    RECENTLY_PLAYED("recently_played"),
    FAVOURITES("favourites");

    companion object {
        fun fromKey(key: String?): MusicLibrarySection =
            entries.firstOrNull { it.key == key } ?: ALL_SONGS
    }
}

/**
 * Origin of a music track or linked SAF storage root.
 */
enum class MusicSourceOrigin(val storageKey: String) {
    USB_DRIVE("usb"),
    INTERNAL_STORAGE("internal"),
    SINGLE_FILE("file"),
    DEMO_TEST("demo");

    companion object {
        fun fromKey(key: String?): MusicSourceOrigin =
            entries.firstOrNull { it.storageKey == key } ?: USB_DRIVE
    }
}

/**
 * A user-granted Storage Access Framework (SAF) tree URI (USB pen drive or folder)
 * whose read permission is persisted across restarts without broad storage permissions.
 */
data class MusicStorageRoot(
    val treeUri: String,
    val label: String,
    val origin: MusicSourceOrigin,
    val isAvailable: Boolean = true
)

/**
 * A mounted storage volume detected via Android's [android.os.storage.StorageManager].
 * Multiple removable USB pen drives can be listed simultaneously.
 */
data class DetectedUsbAudioVolume(
    val id: String,
    val label: String,
    val isRemovableUsb: Boolean,
    val isMounted: Boolean,
    val isAlreadyLinked: Boolean = false
)

/**
 * A single playable audio track discovered from USB storage or internal SAF folders.
 */
data class UsbAudioTrack(
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val displayName: String,
    val folderKey: String,
    val folderName: String,
    val rootTreeUri: String?,
    val origin: MusicSourceOrigin,
    val mimeType: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val trackNumber: Int = 0,
    val lastModifiedMs: Long = 0L
) {
    val isDemoTrack: Boolean
        get() = origin == MusicSourceOrigin.DEMO_TEST
}

data class MusicFolderGroup(
    val folderKey: String,
    val displayName: String,
    val origin: MusicSourceOrigin,
    val trackCount: Int
)

data class MusicAlbumGroup(
    val albumKey: String,
    val albumName: String,
    val artistName: String,
    val sampleTrackUri: String,
    val trackCount: Int
)

data class MusicArtistGroup(
    val artistKey: String,
    val artistName: String,
    val trackCount: Int,
    val albumCount: Int
)

data class UsbMusicPlaybackError(
    val title: String,
    val detail: String,
    val isStorageRemoved: Boolean = false
)

/**
 * Live playback snapshot published by [UsbMusicEngine] and shared across the full USB Music Player,
 * Page 1 Music Card, Now Playing Mini Player, Android Media Notification, and Advanced Sound Studio.
 */
data class UsbMusicPlaybackState(
    val currentTrack: UsbAudioTrack? = null,
    val currentArtwork: Bitmap? = null,
    val queue: List<UsbAudioTrack> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: MediaRepeatMode = MediaRepeatMode.OFF,
    val audioSessionId: Int = 0,
    val playbackError: UsbMusicPlaybackError? = null,
    val hasRestorableSession: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

enum class MusicSourceFilter(val key: String) {
    ALL("all"),
    USB_DRIVE("usb"),
    LOCAL_DEVICE("local");

    fun matches(origin: MusicSourceOrigin): Boolean = when (this) {
        ALL -> true
        USB_DRIVE -> origin == MusicSourceOrigin.USB_DRIVE || origin == MusicSourceOrigin.DEMO_TEST
        LOCAL_DEVICE -> origin == MusicSourceOrigin.INTERNAL_STORAGE || origin == MusicSourceOrigin.SINGLE_FILE
    }

    companion object {
        fun fromKey(key: String?): MusicSourceFilter =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ALL
    }
}

/**
 * Complete immutable UI state for the native AutoDeck USB Music Player.
 */
data class UsbMusicUiState(
    val storageRoots: List<MusicStorageRoot> = emptyList(),
    val detectedVolumes: List<DetectedUsbAudioVolume> = emptyList(),
    val allTracks: List<UsbAudioTrack> = emptyList(),
    val folders: List<MusicFolderGroup> = emptyList(),
    val albums: List<MusicAlbumGroup> = emptyList(),
    val artists: List<MusicArtistGroup> = emptyList(),
    val recentlyPlayedUris: List<String> = emptyList(),
    val favouriteUris: Set<String> = emptySet(),
    val selectedSection: MusicLibrarySection = MusicLibrarySection.ALL_SONGS,
    val selectedGroupKey: String? = null,
    val sourceFilter: MusicSourceFilter = MusicSourceFilter.ALL,
    val playback: UsbMusicPlaybackState = UsbMusicPlaybackState(),
    val isScanning: Boolean = false,
    val statusNotice: String? = null,
    val isEmulatorEnvironment: Boolean = false,
    val isDemoModeActive: Boolean = false
) {
    val filteredTracks: List<UsbAudioTrack>
        get() = if (sourceFilter == MusicSourceFilter.ALL) {
            allTracks
        } else {
            allTracks.filter { sourceFilter.matches(it.origin) }
        }

    val filteredFolders: List<MusicFolderGroup>
        get() = if (sourceFilter == MusicSourceFilter.ALL) {
            folders
        } else {
            UsbMusicLibraryRepository.buildFolderGroups(filteredTracks)
        }

    val filteredAlbums: List<MusicAlbumGroup>
        get() = if (sourceFilter == MusicSourceFilter.ALL) {
            albums
        } else {
            UsbMusicLibraryRepository.buildAlbumGroups(filteredTracks)
        }

    val filteredArtists: List<MusicArtistGroup>
        get() = if (sourceFilter == MusicSourceFilter.ALL) {
            artists
        } else {
            UsbMusicLibraryRepository.buildArtistGroups(filteredTracks)
        }

    val recentlyPlayedTracks: List<UsbAudioTrack>
        get() {
            if (recentlyPlayedUris.isEmpty()) return emptyList()
            val byUri = filteredTracks.associateBy { it.uriString }
            return recentlyPlayedUris.mapNotNull { byUri[it] }
        }

    val favouriteTracks: List<UsbAudioTrack>
        get() = filteredTracks.filter { it.uriString in favouriteUris }

    val localTrackCount: Int
        get() = allTracks.count { MusicSourceFilter.LOCAL_DEVICE.matches(it.origin) }
}

