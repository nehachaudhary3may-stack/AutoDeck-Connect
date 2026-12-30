package com.example.journey

import androidx.compose.runtime.Immutable
import com.example.trip.TripTelemetryState
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class JourneySource(val key: String, val label: String) {
    GPS_RECORDED("gps", "GPS"),
    MANUAL_ENTRY("manual", "Manual");

    companion object {
        fun fromKey(key: String?): JourneySource =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: MANUAL_ENTRY
    }
}

enum class JourneySummaryRange(val key: String, val label: String, val windowMs: Long?) {
    ALL_TIME("all", "All Time", null),
    LAST_30_DAYS("30d", "30 Days", 30L * 24L * 60L * 60L * 1000L),
    LAST_7_DAYS("7d", "7 Days", 7L * 24L * 60L * 60L * 1000L),
    TODAY("today", "Today", 24L * 60L * 60L * 1000L)
}

@Immutable
data class JourneyRoutePoint(
    val latitude: Double,
    val longitude: Double,
    val timestampEpochMs: Long,
    val speedKmh: Float = 0f,
    val altitudeMeters: Double? = null
)

@Immutable
data class JourneyEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dateEpochMs: Long,
    val durationMs: Long,
    val distanceKm: Double,
    val averageSpeedKmh: Double,
    val maxSpeedKmh: Double? = null,
    val source: JourneySource,
    val startLabel: String = "",
    val endLabel: String = "",
    val notes: String = "",
    val routePoints: List<JourneyRoutePoint> = emptyList(),
    val elevationGainMeters: Double? = null
) {
    val hasRouteGeometry: Boolean
        get() = routePoints.size >= 2
}

@Immutable
data class JourneySummaryStats(
    val totalJourneys: Int = 0,
    val gpsRecordedCount: Int = 0,
    val manualEntryCount: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val totalDurationMs: Long = 0L,
    val averageDistanceKm: Double = 0.0,
    val averageSpeedKmh: Double = 0.0,
    val longestJourneyKm: Double = 0.0,
    val fastestMaxSpeedKmh: Double? = null,
    val routesCapturedCount: Int = 0
)

object JourneyJournalMath {
    private const val EARTH_RADIUS_KM = 6371.0
    const val MAX_STORED_ROUTE_POINTS = 250
    const val MIN_ELEVATION_DELTA_METERS = 3.0

    fun haversineDistanceKm(a: JourneyRoutePoint, b: JourneyRoutePoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val h = sin(dLat / 2.0).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2.0).pow(2)
        val c = 2.0 * asin(sqrt(h.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    fun computeAverageSpeedKmh(distanceKm: Double, durationMs: Long): Double {
        if (!distanceKm.isFinite() || distanceKm <= 0.0 || durationMs <= 0L) return 0.0
        val hours = durationMs / 3_600_000.0
        return if (hours > 0.0) (distanceKm / hours).coerceIn(0.0, 350.0) else 0.0
    }

    /**
     * Evenly decimates long GPS tracks while always preserving the exact first and last points.
     */
    fun decimateRoutePoints(
        points: List<JourneyRoutePoint>,
        maxPoints: Int = MAX_STORED_ROUTE_POINTS
    ): List<JourneyRoutePoint> {
        if (maxPoints < 2 || points.size <= maxPoints) return points
        val result = ArrayList<JourneyRoutePoint>(maxPoints)
        val step = (points.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = if (i == maxPoints - 1) points.lastIndex else (i * step).toInt().coerceIn(0, points.lastIndex)
            result.add(points[idx])
        }
        return result
    }

    /**
     * Computes positive elevation gain only from real altitude readings, filtering small jitter.
     */
    fun computeElevationGainMeters(points: List<JourneyRoutePoint>): Double? {
        val altitudes = points.mapNotNull { it.altitudeMeters }.filter { it.isFinite() }
        if (altitudes.size < 2) return null
        var gain = 0.0
        var baseline = altitudes.first()
        for (i in 1 until altitudes.size) {
            val delta = altitudes[i] - baseline
            if (delta >= MIN_ELEVATION_DELTA_METERS) {
                gain += delta
                baseline = altitudes[i]
            } else if (delta <= -MIN_ELEVATION_DELTA_METERS) {
                baseline = altitudes[i]
            }
        }
        return gain
    }

    fun filterByRange(
        entries: List<JourneyEntry>,
        range: JourneySummaryRange,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<JourneyEntry> {
        val window = range.windowMs ?: return entries
        val cutoff = nowEpochMs - window
        return entries.filter { it.dateEpochMs >= cutoff }
    }

    fun computeSummaryStats(entries: List<JourneyEntry>): JourneySummaryStats {
        if (entries.isEmpty()) return JourneySummaryStats()
        val totalDistance = entries.sumOf { it.distanceKm.coerceAtLeast(0.0) }
        val totalDuration = entries.sumOf { it.durationMs.coerceAtLeast(0L) }
        val gpsCount = entries.count { it.source == JourneySource.GPS_RECORDED }
        val manualCount = entries.size - gpsCount
        val longest = entries.maxOfOrNull { it.distanceKm.coerceAtLeast(0.0) } ?: 0.0
        val fastestMax = entries.mapNotNull { it.maxSpeedKmh }.filter { it.isFinite() && it > 0.0 }.maxOrNull()
        val routesCount = entries.count { it.hasRouteGeometry }
        val avgSpeed = computeAverageSpeedKmh(totalDistance, totalDuration)
        return JourneySummaryStats(
            totalJourneys = entries.size,
            gpsRecordedCount = gpsCount,
            manualEntryCount = manualCount,
            totalDistanceKm = totalDistance,
            totalDurationMs = totalDuration,
            averageDistanceKm = totalDistance / entries.size.toDouble(),
            averageSpeedKmh = avgSpeed,
            longestJourneyKm = longest,
            fastestMaxSpeedKmh = fastestMax,
            routesCapturedCount = routesCount
        )
    }

    fun createFromTripTelemetry(
        telemetry: TripTelemetryState,
        title: String,
        startLabel: String = "",
        endLabel: String = "",
        notes: String = "",
        nowEpochMs: Long = System.currentTimeMillis()
    ): JourneyEntry? {
        val cleanPoints = decimateRoutePoints(telemetry.routePoints)
        val hasRealData = telemetry.distanceKm > 0f || telemetry.elapsedMs >= 1_000L || cleanPoints.isNotEmpty()
        if (!hasRealData) return null

        val computedDistance = when {
            telemetry.distanceKm > 0f -> telemetry.distanceKm.toDouble()
            cleanPoints.size >= 2 -> cleanPoints.zipWithNext().sumOf { (a, b) -> haversineDistanceKm(a, b) }
            else -> 0.0
        }
        val startEpoch = telemetry.startedAtEpochMs
            ?: cleanPoints.firstOrNull()?.timestampEpochMs
            ?: (nowEpochMs - telemetry.elapsedMs.coerceAtLeast(0L))
        val cleanTitle = title.trim().ifBlank { defaultTitleForTimestamp(startEpoch) }
        val avgSpeed = computeAverageSpeedKmh(computedDistance, telemetry.elapsedMs)
        val maxSpeed = telemetry.maxSpeedKmh.toDouble().takeIf { it.isFinite() && it > 0.0 }

        return JourneyEntry(
            title = cleanTitle,
            dateEpochMs = startEpoch,
            durationMs = telemetry.elapsedMs.coerceAtLeast(0L),
            distanceKm = computedDistance.coerceAtLeast(0.0),
            averageSpeedKmh = avgSpeed,
            maxSpeedKmh = maxSpeed,
            source = JourneySource.GPS_RECORDED,
            startLabel = startLabel.trim(),
            endLabel = endLabel.trim(),
            notes = notes.trim(),
            routePoints = cleanPoints,
            elevationGainMeters = computeElevationGainMeters(cleanPoints)
        )
    }

    fun defaultTitleForTimestamp(epochMs: Long): String {
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        return "Journey • ${fmt.format(Date(epochMs))}"
    }

    fun formatDate(epochMs: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return fmt.format(Date(epochMs))
    }

    fun formatDateTime(epochMs: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault())
        return fmt.format(Date(epochMs))
    }

    fun formatDistanceKm(distanceKm: Double): String {
        val safe = if (distanceKm.isFinite() && distanceKm >= 0.0) distanceKm else 0.0
        return String.format(Locale.US, "%.2f km", safe)
    }

    fun formatDurationHuman(durationMs: Long): String {
        val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            totalMinutes > 0L -> "${totalMinutes}m"
            else -> "${seconds}s"
        }
    }

    fun formatCoordinate(value: Double): String = String.format(Locale.US, "%.4f", value)
}

object JourneyJournalCodec {

    fun encodeEntries(entries: List<JourneyEntry>): String {
        val arr = JSONArray()
        entries.sortedByDescending { it.dateEpochMs }.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("title", entry.title.trim())
                put("dateEpochMs", entry.dateEpochMs)
                put("durationMs", entry.durationMs.coerceAtLeast(0L))
                put("distanceKm", if (entry.distanceKm.isFinite()) entry.distanceKm.coerceAtLeast(0.0) else 0.0)
                put("averageSpeedKmh", if (entry.averageSpeedKmh.isFinite()) entry.averageSpeedKmh.coerceAtLeast(0.0) else 0.0)
                entry.maxSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 }?.let { put("maxSpeedKmh", it) }
                put("source", entry.source.key)
                put("startLabel", entry.startLabel)
                put("endLabel", entry.endLabel)
                put("notes", entry.notes)
                entry.elevationGainMeters?.takeIf { it.isFinite() && it >= 0.0 }?.let { put("elevationGainMeters", it) }
                val ptsArr = JSONArray()
                JourneyJournalMath.decimateRoutePoints(entry.routePoints).forEach { pt ->
                    if (pt.latitude.isFinite() && pt.longitude.isFinite()) {
                        ptsArr.put(
                            JSONObject().apply {
                                put("lat", pt.latitude)
                                put("lon", pt.longitude)
                                put("ts", pt.timestampEpochMs)
                                put("spd", if (pt.speedKmh.isFinite()) pt.speedKmh.toDouble() else 0.0)
                                pt.altitudeMeters?.takeIf { it.isFinite() }?.let { put("alt", it) }
                            }
                        )
                    }
                }
                put("routePoints", ptsArr)
            }
            arr.put(obj)
        }
        return JSONObject().apply {
            put("version", 1)
            put("entries", arr)
        }.toString()
    }

    fun decodeEntries(rawJson: String?): List<JourneyEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("entries") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val dateEpochMs = obj.optLong("dateEpochMs", 0L)
                    if (dateEpochMs <= 0L) continue
                    val durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L)
                    val distanceKm = obj.optDouble("distanceKm", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    val avgSpeed = if (obj.has("averageSpeedKmh")) {
                        obj.optDouble("averageSpeedKmh", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    } else {
                        JourneyJournalMath.computeAverageSpeedKmh(distanceKm, durationMs)
                    }
                    val maxSpeed = if (obj.has("maxSpeedKmh") && !obj.isNull("maxSpeedKmh")) {
                        obj.optDouble("maxSpeedKmh").takeIf { it.isFinite() && it >= 0.0 }
                    } else {
                        null
                    }
                    val elevation = if (obj.has("elevationGainMeters") && !obj.isNull("elevationGainMeters")) {
                        obj.optDouble("elevationGainMeters").takeIf { it.isFinite() && it >= 0.0 }
                    } else {
                        null
                    }
                    val ptsArr = obj.optJSONArray("routePoints")
                    val points = if (ptsArr != null) {
                        buildList {
                            for (j in 0 until ptsArr.length()) {
                                val ptObj = ptsArr.optJSONObject(j) ?: continue
                                val lat = ptObj.optDouble("lat", Double.NaN)
                                val lon = ptObj.optDouble("lon", Double.NaN)
                                if (!lat.isFinite() || !lon.isFinite()) continue
                                val alt = if (ptObj.has("alt") && !ptObj.isNull("alt")) {
                                    ptObj.optDouble("alt").takeIf { it.isFinite() }
                                } else {
                                    null
                                }
                                add(
                                    JourneyRoutePoint(
                                        latitude = lat,
                                        longitude = lon,
                                        timestampEpochMs = ptObj.optLong("ts", dateEpochMs),
                                        speedKmh = ptObj.optDouble("spd", 0.0).toFloat().takeIf { it.isFinite() } ?: 0f,
                                        altitudeMeters = alt
                                    )
                                )
                            }
                        }
                    } else {
                        emptyList()
                    }
                    add(
                        JourneyEntry(
                            id = id,
                            title = obj.optString("title").ifBlank { JourneyJournalMath.defaultTitleForTimestamp(dateEpochMs) },
                            dateEpochMs = dateEpochMs,
                            durationMs = durationMs,
                            distanceKm = distanceKm,
                            averageSpeedKmh = avgSpeed,
                            maxSpeedKmh = maxSpeed,
                            source = JourneySource.fromKey(obj.optString("source")),
                            startLabel = obj.optString("startLabel"),
                            endLabel = obj.optString("endLabel"),
                            notes = obj.optString("notes"),
                            routePoints = points,
                            elevationGainMeters = elevation
                        )
                    )
                }
            }.sortedByDescending { it.dateEpochMs }
        }.getOrDefault(emptyList())
    }
}
