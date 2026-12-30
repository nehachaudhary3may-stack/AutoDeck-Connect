package com.example.maps

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Resolves offline MapLibre JSON styles matching AutoDeck's Dark, Light, and Hyundai Creta
 * Warm Beige cockpit themes without making any remote network calls or drawing fake roads.
 */
object OfflineMapStyleResolver {

    fun resolveEffectiveTheme(
        preference: MapThemeMode,
        isLauncherLightTheme: Boolean,
        isBeigeLauncherTheme: Boolean
    ): MapThemeMode = when (preference) {
        MapThemeMode.AUTO -> when {
            isBeigeLauncherTheme -> MapThemeMode.BEIGE
            isLauncherLightTheme -> MapThemeMode.LIGHT
            else -> MapThemeMode.DARK
        }
        else -> preference
    }

    /**
     * Produces a valid local MapLibre style JSON for the active offline package (or an honest
     * empty background canvas when no offline map package is installed).
     */
    fun buildStyleJson(
        theme: MapThemeMode,
        activePackage: InstalledMapPackage?,
        localTileUrlTemplate: String?,
        mbtilesMetadata: MbtilesMetadata?
    ): String {
        val colors = paletteFor(theme)

        if (activePackage == null || !activePackage.integrity.isValid) {
            return buildEmptyCanvasStyleJson(colors)
        }

        val packageDir = File(activePackage.directoryPath)
        val stylesDir = MapPackageManifestParser.resolveSafeChild(
            packageDir,
            activePackage.manifest.stylesDir
        )

        val tileSourceUrl = when (activePackage.manifest.tileFormat) {
            MapTileFormat.PMTILES -> {
                val pmtilesFile = MapPackageManifestParser.resolveSafeChild(
                    packageDir,
                    activePackage.manifest.tileFile
                )
                "pmtiles://file://${pmtilesFile.absolutePath}"
            }
            MapTileFormat.MBTILES -> localTileUrlTemplate
        }

        // 1. Prefer packaged theme-specific MapLibre style JSON if supplied inside `styles/`.
        val candidateFileNames = when (theme) {
            MapThemeMode.BEIGE -> listOf("beige.json", "light.json", "style.json")
            MapThemeMode.LIGHT -> listOf("light.json", "style.json")
            MapThemeMode.DARK, MapThemeMode.AUTO -> listOf("dark.json", "style.json")
        }
        for (name in candidateFileNames) {
            val styleFile = File(stylesDir, name)
            if (styleFile.isFile) {
                val raw = runCatching { styleFile.readText() }.getOrNull()
                if (!raw.isNullOrBlank()) {
                    val rewritten = raw
                        .replace("__TILES_URL__", tileSourceUrl.orEmpty())
                        .replace("__PACKAGE_DIR__", "file://${packageDir.absolutePath}")
                    if (runCatching { JSONObject(rewritten) }.isSuccess) {
                        return rewritten
                    }
                }
            }
        }

        // 2. Otherwise synthesize an OpenMapTiles-compatible offline vector/raster style pointing
        //    strictly to the locally installed `.mbtiles` loopback server or `.pmtiles` archive.
        if (tileSourceUrl.isNullOrBlank()) {
            return buildEmptyCanvasStyleJson(colors)
        }

        val format = mbtilesMetadata?.format?.lowercase()
            ?: if (activePackage.manifest.tileFormat == MapTileFormat.PMTILES) "pbf" else "pbf"
        val isRaster = format in setOf("png", "jpg", "jpeg", "webp")
        val minZoom = mbtilesMetadata?.minZoom ?: 0
        val maxZoom = mbtilesMetadata?.maxZoom ?: 14
        val sourceId = "autodeck-offline-tiles"

        val root = JSONObject().apply {
            put("version", 8)
            put("name", "AutoDeck ${activePackage.manifest.regionName} (${theme.label})")
        }

        val sources = JSONObject().apply {
            val src = JSONObject().apply {
                if (activePackage.manifest.tileFormat == MapTileFormat.PMTILES) {
                    put("type", if (isRaster) "raster" else "vector")
                    put("url", tileSourceUrl)
                } else {
                    put("type", if (isRaster) "raster" else "vector")
                    put("tiles", JSONArray().put(tileSourceUrl))
                    put("minzoom", minZoom)
                    put("maxzoom", maxZoom)
                    put(
                        "bounds",
                        JSONArray().apply {
                            put(activePackage.manifest.bounds.west)
                            put(activePackage.manifest.bounds.south)
                            put(activePackage.manifest.bounds.east)
                            put(activePackage.manifest.bounds.north)
                        }
                    )
                }
            }
            put(sourceId, src)
        }
        root.put("sources", sources)

        val layers = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("id", "background")
                    put("type", "background")
                    put("paint", JSONObject().put("background-color", colors.land))
                }
            )
            if (isRaster) {
                put(
                    JSONObject().apply {
                        put("id", "offline-raster-tiles")
                        put("type", "raster")
                        put("source", sourceId)
                    }
                )
            } else {
                putAllVectorLayers(sourceId = sourceId, colors = colors)
            }
        }
        root.put("layers", layers)
        return root.toString()
    }

    private fun buildEmptyCanvasStyleJson(colors: StyleColors): String {
        val root = JSONObject().apply {
            put("version", 8)
            put("name", "AutoDeck Empty Canvas")
            put("sources", JSONObject())
            put(
                "layers",
                JSONArray().put(
                    JSONObject().apply {
                        put("id", "background")
                        put("type", "background")
                        put("paint", JSONObject().put("background-color", colors.land))
                    }
                )
            )
        }
        return root.toString()
    }

    private fun JSONArray.putAllVectorLayers(sourceId: String, colors: StyleColors) {
        put(
            JSONObject().apply {
                put("id", "water")
                put("type", "fill")
                put("source", sourceId)
                put("source-layer", "water")
                put("paint", JSONObject().put("fill-color", colors.water))
            }
        )
        put(
            JSONObject().apply {
                put("id", "landuse-park")
                put("type", "fill")
                put("source", sourceId)
                put("source-layer", "landuse")
                put("paint", JSONObject().put("fill-color", colors.park).put("fill-opacity", 0.55))
            }
        )
        put(
            JSONObject().apply {
                put("id", "road-minor")
                put("type", "line")
                put("source", sourceId)
                put("source-layer", "transportation")
                put(
                    "paint",
                    JSONObject()
                        .put("line-color", colors.minorRoad)
                        .put("line-width", 1.8)
                )
            }
        )
        put(
            JSONObject().apply {
                put("id", "road-highway")
                put("type", "line")
                put("source", sourceId)
                put("source-layer", "transportation")
                put(
                    "filter",
                    JSONArray().apply {
                        put("in")
                        put("class")
                        put("motorway")
                        put("trunk")
                        put("primary")
                        put("secondary")
                    }
                )
                put(
                    "paint",
                    JSONObject()
                        .put("line-color", colors.highway)
                        .put("line-width", 3.4)
                )
            }
        )
        put(
            JSONObject().apply {
                put("id", "boundaries")
                put("type", "line")
                put("source", sourceId)
                put("source-layer", "boundary")
                put(
                    "paint",
                    JSONObject()
                        .put("line-color", colors.boundary)
                        .put("line-width", 1.2)
                        .put("line-dasharray", JSONArray().put(4).put(2))
                )
            }
        )
    }

    private data class StyleColors(
        val land: String,
        val water: String,
        val park: String,
        val minorRoad: String,
        val highway: String,
        val boundary: String
    )

    private fun paletteFor(theme: MapThemeMode): StyleColors = when (theme) {
        MapThemeMode.BEIGE -> StyleColors(
            land = "#EAE0CF",
            water = "#AFC7D8",
            park = "#D6DFC4",
            minorRoad = "#FFFFFF",
            highway = "#D49B54",
            boundary = "#A68C6B"
        )
        MapThemeMode.LIGHT -> StyleColors(
            land = "#EDF0F4",
            water = "#B6D2EA",
            park = "#D5E5D0",
            minorRoad = "#FFFFFF",
            highway = "#E6A84C",
            boundary = "#9BA5B4"
        )
        MapThemeMode.DARK, MapThemeMode.AUTO -> StyleColors(
            land = "#101624",
            water = "#0B243B",
            park = "#142726",
            minorRoad = "#2A3752",
            highway = "#4A78B8",
            boundary = "#3D4C6E"
        )
    }
}
