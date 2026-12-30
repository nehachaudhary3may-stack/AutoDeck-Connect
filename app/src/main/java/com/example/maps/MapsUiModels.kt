package com.example.maps

import androidx.compose.runtime.Immutable

enum class MapThemeMode(val key: String, val label: String) {
    AUTO("auto", "Auto (Launcher)"),
    DARK("dark", "Cockpit Dark"),
    LIGHT("light", "Daylight Light"),
    BEIGE("beige", "Creta Beige");

    companion object {
        fun fromKey(key: String?): MapThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTO
    }
}

@Immutable
data class CameraCommand(
    val id: Long = 0L,
    val latitude: Double = MaharashtraRegionSpec.CENTER_LAT,
    val longitude: Double = MaharashtraRegionSpec.CENTER_LON,
    val zoom: Double = MaharashtraRegionSpec.DEFAULT_ZOOM,
    val tiltDegrees: Double = 0.0,
    val bearingDegrees: Double = 0.0,
    val animate: Boolean = true
)

@Immutable
data class AutoDeckMapsUiState(
    val gps: MapsGpsTelemetry = MapsGpsTelemetry(),
    val installedPackages: List<InstalledMapPackage> = emptyList(),
    val activePackage: InstalledMapPackage? = null,
    val regionalCatalog: List<RegionalCatalogEntry> = IndiaRegionCatalog.ENTRIES,
    val localTileUrlTemplate: String? = null,
    val mbtilesMetadata: MbtilesMetadata? = null,
    val styleRevision: Long = 0L,
    val themePreference: MapThemeMode = MapThemeMode.AUTO,
    val is3dPerspective: Boolean = false,
    val isHeadingUp: Boolean = true,
    val isFollowingGps: Boolean = true,
    val isVoiceMuted: Boolean = false,
    val currentZoom: Double = MaharashtraRegionSpec.DEFAULT_ZOOM,
    val cameraCommand: CameraCommand? = null,
    val searchQuery: String = "",
    val selectedCategory: PlaceCategory = PlaceCategory.ALL,
    val isSearchingPlaces: Boolean = false,
    val searchOutcome: PlacesSearchOutcome = PlacesSearchOutcome.NoPackageInstalled,
    val savedPlaces: List<OfflinePlaceResult> = emptyList(),
    val recentDestinations: List<OfflinePlaceResult> = emptyList(),
    val selectedDestination: OfflinePlaceResult? = null,
    val routeOptions: List<OfflineRouteOption> = emptyList(),
    val selectedRouteIndex: Int = 0,
    val isCalculatingRoute: Boolean = false,
    val routeStatusTitle: String? = null,
    val routeStatusMessage: String? = null,
    val isActiveNavigation: Boolean = false,
    val activeStepIndex: Int = 0,
    val usbVolumes: List<DetectedMapUsbVolume> = emptyList(),
    val installProgress: PackageInstallProgress? = null,
    val lastInstallOutcome: PackageInstallOutcome? = null,
    val resumableDownloadBytes: Map<String, Long> = emptyMap(),
    val isOnlineNetworkAvailable: Boolean = false,
    val availableStorageBytes: Long = 0L
) {
    val activeRoute: OfflineRouteOption?
        get() = routeOptions.getOrNull(selectedRouteIndex) ?: routeOptions.firstOrNull()

    val currentTurnStep: RouteTurnStep?
        get() = activeRoute?.steps?.getOrNull(activeStepIndex)
}
