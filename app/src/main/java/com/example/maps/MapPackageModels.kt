package com.example.maps

import androidx.compose.runtime.Immutable

/**
 * Versioned AutoDeck Offline Map Package models.
 *
 * All map packages installed via USB pendrive or temporary in-app download produce the exact
 * same directory layout inside private app storage:
 *
 * ```
 * filesDir/autodeck_maps/packages/<packageId>/
 * ├── manifest.json
 * ├── map.mbtiles | map.pmtiles
 * ├── places.sqlite
 * ├── attribution.txt
 * ├── routing/
 * │   ├── nodes
 * │   ├── edges
 * │   ├── geometry
 * │   └── properties
 * └── styles/
 *     ├── dark.json
 *     ├── light.json
 *     └── beige.json
 * ```
 */
object MapPackageSpec {
    const val CURRENT_SCHEMA_VERSION = 1
    const val CURRENT_PLACES_SCHEMA_VERSION = 1
    const val MIN_FREE_HEADROOM_BYTES = 64L * 1024L * 1024L // 64 MB safety buffer on head unit

    const val FILE_MANIFEST = "manifest.json"
    const val FILE_MBTILES = "map.mbtiles"
    const val FILE_PMTILES = "map.pmtiles"
    const val FILE_PLACES_SQLITE = "places.sqlite"
    const val FILE_ATTRIBUTION = "attribution.txt"
    const val DIR_ROUTING = "routing"
    const val DIR_STYLES = "styles"
}

enum class MapTileFormat(val key: String, val defaultFileName: String) {
    MBTILES("mbtiles", MapPackageSpec.FILE_MBTILES),
    PMTILES("pmtiles", MapPackageSpec.FILE_PMTILES);

    companion object {
        fun fromKey(key: String?): MapTileFormat? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class GeoBounds(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double
) {
    fun isValid(): Boolean =
        west.isFinite() && south.isFinite() && east.isFinite() && north.isFinite() &&
            west in -180.0..180.0 && east in -180.0..180.0 &&
            south in -90.0..90.0 && north in -90.0..90.0 &&
            west < east && south < north

    fun contains(lat: Double, lon: Double): Boolean =
        lat in south..north && lon in west..east
}

@Immutable
data class MapPackageFileEntry(
    val relativePath: String,
    val sha256: String,
    val sizeBytes: Long,
    val required: Boolean = true
)

@Immutable
data class MapPackageManifest(
    val schemaVersion: Int,
    val packageId: String,
    val regionName: String,
    val regionCode: String,
    val country: String,
    val version: String,
    val createdAtIso: String,
    val bounds: GeoBounds,
    val centerLat: Double,
    val centerLon: Double,
    val defaultZoom: Double,
    val tileFormat: MapTileFormat,
    val tileFile: String,
    val routingDir: String = MapPackageSpec.DIR_ROUTING,
    val placesFile: String = MapPackageSpec.FILE_PLACES_SQLITE,
    val stylesDir: String = MapPackageSpec.DIR_STYLES,
    val attributionFile: String = MapPackageSpec.FILE_ATTRIBUTION,
    val attributionText: String = "",
    val routingEngine: String = "graphhopper",
    val routingGraphVersion: String = "8.0",
    val routingProfiles: List<String> = listOf("car"),
    val placesSchemaVersion: Int = MapPackageSpec.CURRENT_PLACES_SCHEMA_VERSION,
    val minAppSchemaVersion: Int = MapPackageSpec.CURRENT_SCHEMA_VERSION,
    val totalSizeBytes: Long = 0L,
    val files: List<MapPackageFileEntry> = emptyList()
)

@Immutable
data class PackageIntegrityReport(
    val isValid: Boolean,
    val hasTiles: Boolean,
    val hasPlacesDatabase: Boolean,
    val hasRoutingGraph: Boolean,
    val hasLocalStyles: Boolean,
    val hasAttribution: Boolean,
    val issues: List<String> = emptyList()
)

@Immutable
data class InstalledMapPackage(
    val manifest: MapPackageManifest,
    val directoryPath: String,
    val installedSizeBytes: Long,
    val installedAtEpochMs: Long,
    val sourceType: PackageInstallSource,
    val isActive: Boolean,
    val integrity: PackageIntegrityReport
)

enum class PackageInstallSource(val label: String) {
    USB_PENDRIVE("USB Pendrive"),
    IN_APP_DOWNLOAD("In-App Download")
}

@Immutable
data class RegionalCatalogEntry(
    val packageId: String,
    val regionName: String,
    val country: String,
    val description: String,
    val coverageHighlights: List<String>,
    val expectedArchiveUrl: String?,
    val expectedSha256: String?,
    val estimatedSizeLabel: String,
    val bounds: GeoBounds,
    val centerLat: Double,
    val centerLon: Double,
    val defaultZoom: Double
)

enum class PackageInstallStage(val label: String) {
    PREPARING("Checking storage & package…"),
    COPYING("Copying map package to AutoDeck storage…"),
    DOWNLOADING("Downloading offline map package…"),
    EXTRACTING("Extracting package files…"),
    VERIFYING("Verifying manifest & SHA-256 checksums…"),
    VALIDATING_DATA("Validating tiles, places SQLite & routing graph…"),
    ACTIVATING("Activating offline map package…"),
    COMPLETED("Offline map package ready"),
    CANCELLED("Cancelled"),
    FAILED("Installation failed")
}

@Immutable
data class PackageInstallProgress(
    val packageLabel: String = "",
    val stage: PackageInstallStage = PackageInstallStage.PREPARING,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = -1L,
    val progressFraction: Float = 0f,
    val detail: String = "",
    val canCancel: Boolean = false
)

sealed interface PackageInstallOutcome {
    data class Success(val installedPackage: InstalledMapPackage) : PackageInstallOutcome
    data class Cancelled(val reason: String) : PackageInstallOutcome
    data class Failed(val title: String, val reason: String) : PackageInstallOutcome
}

object MaharashtraRegionSpec {
    const val PACKAGE_ID = "in-mh-maharashtra"
    const val REGION_NAME = "Maharashtra"
    const val REGION_CODE = "IN-MH"
    const val COUNTRY = "India"

    // Real geographic bounding box covering Maharashtra, India.
    val BOUNDS = GeoBounds(
        west = 72.60,
        south = 15.60,
        east = 80.95,
        north = 22.10
    )

    // Geographic focus near central/western Maharashtra (Pune-Mumbai-Nashik-Nagpur corridor).
    const val CENTER_LAT = 19.25
    const val CENTER_LON = 75.55
    const val DEFAULT_ZOOM = 6.2

    val CATALOG_ENTRY = RegionalCatalogEntry(
        packageId = PACKAGE_ID,
        regionName = "Maharashtra, India",
        country = COUNTRY,
        description = "OpenStreetMap vector tiles, GraphHopper road routing graph, and SQLite POI/address index (cities, towns, villages, petrol pumps, hospitals, restaurants, parking).",
        coverageHighlights = listOf(
            "Maharashtra state highway & city road network",
            "Cities, towns, streets & villages",
            "Petrol pumps, hospitals, restaurants & parking POIs"
        ),
        // No remote server is hardcoded; user imports from USB pendrive or enters a hosted URL.
        expectedArchiveUrl = null,
        expectedSha256 = null,
        estimatedSizeLabel = "~350–650 MB (OSM + GraphHopper + Places SQLite)",
        bounds = BOUNDS,
        centerLat = CENTER_LAT,
        centerLon = CENTER_LON,
        defaultZoom = DEFAULT_ZOOM
    )
}

/**
 * Extensible pan-India regional package catalog so additional states and corridors can be
 * installed via USB pendrive or hosted HTTPS zip archives without modifying app code.
 */
object IndiaRegionCatalog {
    val ENTRIES: List<RegionalCatalogEntry> = listOf(
        MaharashtraRegionSpec.CATALOG_ENTRY,
        RegionalCatalogEntry(
            packageId = "in-ga-goa",
            regionName = "Goa, India",
            country = "India",
            description = "Coastal Konkan & Goa offline road graph, NH-66 highway corridor, and POI index.",
            coverageHighlights = listOf("North & South Goa roads", "NH-66 coastal connector", "Beaches, fuel & hospital POIs"),
            expectedArchiveUrl = null,
            expectedSha256 = null,
            estimatedSizeLabel = "~45–80 MB",
            bounds = GeoBounds(west = 73.65, south = 14.88, east = 74.36, north = 15.81),
            centerLat = 15.40,
            centerLon = 74.02,
            defaultZoom = 8.4
        ),
        RegionalCatalogEntry(
            packageId = "in-gj-gujarat",
            regionName = "Gujarat, India",
            country = "India",
            description = "Gujarat highways, Ahmedabad-Vadodara-Surat expressway corridor, and offline POI database.",
            coverageHighlights = listOf("State & National Highways", "Major cities & towns", "CNG, petrol & service POIs"),
            expectedArchiveUrl = null,
            expectedSha256 = null,
            estimatedSizeLabel = "~280–480 MB",
            bounds = GeoBounds(west = 68.10, south = 20.10, east = 74.50, north = 24.75),
            centerLat = 22.30,
            centerLon = 71.80,
            defaultZoom = 6.2
        ),
        RegionalCatalogEntry(
            packageId = "in-ka-karnataka",
            regionName = "Karnataka, India",
            country = "India",
            description = "Karnataka state & NH-48 Pune-Bengaluru corridor offline tiles, addresses, and GraphHopper routing.",
            coverageHighlights = listOf("Bengaluru, Mysuru, Hubballi, Belagavi", "NH-48 Mumbai-Bengaluru corridor", "EV, fuel & emergency POIs"),
            expectedArchiveUrl = null,
            expectedSha256 = null,
            estimatedSizeLabel = "~320–560 MB",
            bounds = GeoBounds(west = 74.05, south = 11.55, east = 78.60, north = 18.48),
            centerLat = 14.80,
            centerLon = 75.95,
            defaultZoom = 6.1
        ),
        RegionalCatalogEntry(
            packageId = "in-dl-ncr",
            regionName = "Delhi NCR, India",
            country = "India",
            description = "Delhi, Gurugram, Noida & Faridabad offline street tiles and GraphHopper turn routing.",
            coverageHighlights = listOf("Delhi NCR expressways & ring roads", "Detailed street & sector search", "Parking & fuel POIs"),
            expectedArchiveUrl = null,
            expectedSha256 = null,
            estimatedSizeLabel = "~95–160 MB",
            bounds = GeoBounds(west = 76.80, south = 28.32, east = 77.55, north = 28.92),
            centerLat = 28.61,
            centerLon = 77.21,
            defaultZoom = 9.0
        ),
        RegionalCatalogEntry(
            packageId = "in-tn-tamil-nadu",
            regionName = "Tamil Nadu, India",
            country = "India",
            description = "Tamil Nadu highway & district road network with offline SQLite town/POI search.",
            coverageHighlights = listOf("Chennai, Coimbatore, Madurai, Trichy", "NH-44 & NH-48 corridors", "Fuel & highway service POIs"),
            expectedArchiveUrl = null,
            expectedSha256 = null,
            estimatedSizeLabel = "~310–520 MB",
            bounds = GeoBounds(west = 76.22, south = 8.06, east = 80.36, north = 13.56),
            centerLat = 11.05,
            centerLon = 78.38,
            defaultZoom = 6.2
        )
    )
}

