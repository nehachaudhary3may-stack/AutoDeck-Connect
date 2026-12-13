package com.example.video

/**
 * Origin of a video item or persisted folder root in the AutoDeck Video Player.
 */
enum class VideoSourceOrigin(val storageKey: String) {
    USB_DRIVE("usb"),
    INTERNAL_STORAGE("internal"),
    SINGLE_FILE("file");

    companion object {
        fun fromKey(key: String?): VideoSourceOrigin =
            entries.firstOrNull { it.storageKey == key } ?: INTERNAL_STORAGE
    }
}

/**
 * A user-granted Storage Access Framework (SAF) folder root (USB pen drive or internal folder)
 * whose read permission is persisted across reboots without broad storage permissions.
 */
data class VideoStorageRoot(
    val treeUri: String,
    val label: String,
    val origin: VideoSourceOrigin,
    val isAvailable: Boolean = true
)

/**
 * Live storage volume detected via Android's StorageManager (e.g. a plugged-in USB pen drive
 * or internal shared storage).
 */
data class DetectedStorageVolume(
    val id: String,
    val label: String,
    val isRemovableUsb: Boolean,
    val isMounted: Boolean,
    val isAlreadyLinked: Boolean = false
)

/**
 * Logical folder group shown in the Video Player's folder filter strip.
 */
data class VideoFolderItem(
    val folderKey: String,
    val displayName: String,
    val origin: VideoSourceOrigin,
    val videoCount: Int
)

/**
 * Single playable video discovered via SAF folder tree or direct document picker.
 */
data class VideoLibraryItem(
    val uriString: String,
    val displayName: String,
    val folderKey: String,
    val folderName: String,
    val rootTreeUri: String?,
    val origin: VideoSourceOrigin,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val resumePositionMs: Long = 0L,
    val lastModifiedMs: Long = 0L
)

/**
 * Driving safety lock status for video playback restriction while the vehicle is moving.
 */
data class DrivingSafetyState(
    val isVehicleMoving: Boolean = false,
    val speedKmh: Float = 0f,
    val hasGpsSpeedLock: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isGpsProviderEnabled: Boolean = false,
    val isParkedConfirmed: Boolean = false
) {
    /**
     * Video playback is only permitted when the vehicle is NOT detected in motion AND
     * either live GPS confirms stationary (< 5 km/h) or the driver has explicitly confirmed parked.
     */
    val isPlaybackAllowed: Boolean
        get() = !isVehicleMoving && (hasGpsSpeedLock || isParkedConfirmed)
}

/**
 * Graceful error model for unsupported formats, decoder issues, or unexpected USB removal.
 */
data class VideoPlaybackError(
    val title: String,
    val detail: String,
    val isStorageRemoved: Boolean = false
)

/**
 * Aspect scaling modes supported by the native AutoDeck Video Player.
 */
enum class VideoAspectMode {
    FIT,
    FILL
}

/**
 * Filter keys for the library folder bar.
 */
object VideoFolderFilter {
    const val ALL = "__all__"
    const val USB_ONLY = "__usb__"
    const val INTERNAL_ONLY = "__internal__"
}

/**
 * Complete UI state for the native AutoDeck Video Player screen.
 */
data class VideoPlayerUiState(
    val storageRoots: List<VideoStorageRoot> = emptyList(),
    val detectedVolumes: List<DetectedStorageVolume> = emptyList(),
    val folders: List<VideoFolderItem> = emptyList(),
    val selectedFolderKey: String = VideoFolderFilter.ALL,
    val allVideos: List<VideoLibraryItem> = emptyList(),
    val filteredVideos: List<VideoLibraryItem> = emptyList(),
    val activeVideo: VideoLibraryItem? = null,
    val aspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val isFullscreen: Boolean = false,
    val isScanning: Boolean = false,
    val statusNotice: String? = null,
    val playbackError: VideoPlaybackError? = null,
    val drivingSafety: DrivingSafetyState = DrivingSafetyState()
)
