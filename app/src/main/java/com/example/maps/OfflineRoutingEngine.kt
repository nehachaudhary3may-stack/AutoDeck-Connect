package com.example.maps

import androidx.compose.runtime.Immutable
import com.graphhopper.GHRequest
import com.graphhopper.GraphHopper
import com.graphhopper.config.Profile
import com.graphhopper.util.Parameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Immutable
data class LatLonPoint(
    val latitude: Double,
    val longitude: Double
)

@Immutable
data class RouteTurnStep(
    val instructionText: String,
    val streetName: String,
    val distanceMeters: Double,
    val timeMs: Long,
    val signCode: Int,
    val anchor: LatLonPoint
)

@Immutable
data class OfflineRouteOption(
    val index: Int,
    val label: String,
    val distanceMeters: Double,
    val etaMs: Long,
    val polyline: List<LatLonPoint>,
    val steps: List<RouteTurnStep>
)

sealed interface RouteCalculationResult {
    data class Success(val routes: List<OfflineRouteOption>) : RouteCalculationResult
    data class Unavailable(val title: String, val reason: String) : RouteCalculationResult
}

/**
 * Offline road routing engine backed by GraphHopper Core (`8.0`).
 *
 * Important Android 10 compatibility design:
 * - Loads pre-compiled read-only GraphHopper graph caches (`<packageDir>/routing/`) rather than
 *   importing raw `.osm.pbf` files on device (which would exceed head-unit RAM).
 * - Uses standard compiled profile (`car` / `fastest`) without runtime Janino expression
 *   compilation, because Android ART does not compile JVM bytecode dynamically at runtime.
 * - Computes primary + alternative routes (`alt_route`), ETA estimation, and spoken-ready
 *   turn-by-turn instructions cleanly off the main thread.
 */
class OfflineRoutingEngine {

    private val lock = Mutex()
    private var loadedRoutingPath: String? = null
    private var hopper: GraphHopper? = null

    suspend fun calculateRoute(
        packageDirPath: String?,
        routingSubDir: String,
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profileName: String = "car",
        includeAlternatives: Boolean = true
    ): RouteCalculationResult = withContext(Dispatchers.IO) {
        if (packageDirPath.isNullOrBlank()) {
            return@withContext RouteCalculationResult.Unavailable(
                title = "No Offline Map Installed",
                reason = "Install the Maharashtra offline map package before calculating offline routes."
            )
        }

        val routingDir = runCatching {
            MapPackageManifestParser.resolveSafeChild(File(packageDirPath), routingSubDir)
        }.getOrNull()

        if (routingDir == null || !hasGraphFiles(routingDir)) {
            return@withContext RouteCalculationResult.Unavailable(
                title = "Offline Routing Graph Missing",
                reason = "This map package does not contain pre-built GraphHopper routing files ('routing/nodes' and 'routing/edges')."
            )
        }

        lock.withLock {
            val graph = ensureLoaded(routingDir, profileName).getOrElse { err ->
                return@withLock RouteCalculationResult.Unavailable(
                    title = "Routing Graph Unavailable",
                    reason = err.message ?: "Unable to initialize offline GraphHopper routing graph."
                )
            }

            runCatching {
                val request = GHRequest(originLat, originLon, destLat, destLon).apply {
                    profile = profileName
                    locale = Locale.ENGLISH
                    if (includeAlternatives) {
                        algorithm = Parameters.Algorithms.ALT_ROUTE
                        putHint(Parameters.Algorithms.AltRoute.MAX_PATHS, 2)
                    }
                }
                val response = graph.route(request)
                if (response.hasErrors() || response.all.isEmpty()) {
                    val detail = response.errors.joinToString("; ") { it.message ?: it.toString() }
                        .ifBlank { "No drivable offline road route found between these coordinates." }
                    return@withLock RouteCalculationResult.Unavailable(
                        title = "Route Not Found",
                        reason = detail
                    )
                }

                val translation = graph.translationMap.getWithFallBack(Locale.ENGLISH)
                val options = response.all.mapIndexed { idx, path ->
                    val points = path.points
                    val poly = ArrayList<LatLonPoint>(points.size())
                    for (i in 0 until points.size()) {
                        poly.add(LatLonPoint(points.getLat(i), points.getLon(i)))
                    }
                    val steps = path.instructions.mapIndexed { stepIdx, instr ->
                        val iPts = instr.points
                        val anchor = if (iPts.size() > 0) {
                            LatLonPoint(iPts.getLat(0), iPts.getLon(0))
                        } else {
                            poly.getOrElse(stepIdx.coerceAtMost(poly.lastIndex)) {
                                LatLonPoint(originLat, originLon)
                            }
                        }
                        RouteTurnStep(
                            instructionText = instr.getTurnDescription(translation),
                            streetName = instr.name.orEmpty(),
                            distanceMeters = instr.distance,
                            timeMs = instr.time,
                            signCode = instr.sign,
                            anchor = anchor
                        )
                    }
                    OfflineRouteOption(
                        index = idx,
                        label = if (idx == 0) "Recommended Route" else "Alternative ${idx}",
                        distanceMeters = path.distance,
                        etaMs = path.time,
                        polyline = poly,
                        steps = steps
                    )
                }
                RouteCalculationResult.Success(options)
            }.getOrElse { err ->
                RouteCalculationResult.Unavailable(
                    title = "Routing Error",
                    reason = err.message ?: "Offline route calculation failed."
                )
            }
        }
    }

    suspend fun close() = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching { hopper?.close() }
            hopper = null
            loadedRoutingPath = null
        }
    }

    private fun hasGraphFiles(dir: File): Boolean =
        dir.isDirectory && File(dir, "nodes").isFile && File(dir, "edges").isFile

    private fun ensureLoaded(routingDir: File, profileName: String): Result<GraphHopper> = runCatching {
        val canonical = routingDir.canonicalPath
        val existing = hopper
        if (existing != null && loadedRoutingPath == canonical) {
            return@runCatching existing
        }
        runCatching { existing?.close() }
        hopper = null
        loadedRoutingPath = null

        val instance = GraphHopper().apply {
            graphHopperLocation = canonical
            isAllowWrites = false
            setProfiles(Profile(profileName).setVehicle("car").setWeighting("fastest"))
        }
        check(instance.load()) {
            "GraphHopper graph at $canonical could not be loaded (incompatible graph version or incomplete cache)."
        }
        hopper = instance
        loadedRoutingPath = canonical
        instance
    }
}
