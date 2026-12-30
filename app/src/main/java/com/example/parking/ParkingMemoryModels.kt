package com.example.parking

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class ParkingRecordSource(val key: String, val label: String) {
    GPS_FIX("gps_fix", "GPS Recorded"),
    GPS_LAST_KNOWN("gps_last_known", "Last Known GPS"),
    MANUAL_NOTES("manual_notes", "Manual Entry");

    companion object {
        fun fromKey(key: String?): ParkingRecordSource =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: MANUAL_NOTES
    }
}

@Immutable
data class ParkingSpotRecord(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val address: String = "",
    val floorLevel: String = "",
    val bayOrPillar: String = "",
    val notes: String = "",
    val savedAtEpochMs: Long = System.currentTimeMillis(),
    val source: ParkingRecordSource = ParkingRecordSource.MANUAL_NOTES,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null
) {
    val hasValidCoordinates: Boolean
        get() = ParkingMemoryMath.areValidCoordinates(latitude, longitude)

    val canNavigate: Boolean
        get() = hasValidCoordinates || address.trim().isNotEmpty()

    val isManuallyEntered: Boolean
        get() = source == ParkingRecordSource.MANUAL_NOTES

    val summaryLocationLine: String
        get() = listOf(
            floorLevel.trim().takeIf { it.isNotEmpty() }?.let { "Level $it" },
            bayOrPillar.trim().takeIf { it.isNotEmpty() }?.let { "Bay $it" }
        ).joinToString(" • ")

    val displayTitle: String
        get() = label.trim().ifEmpty {
            if (summaryLocationLine.isNotEmpty()) {
                "Parked ($summaryLocationLine)"
            } else if (address.trim().isNotEmpty()) {
                address.trim()
            } else {
                "Parked Spot"
            }
        }
}

enum class ParkingRecordFilter(val label: String) {
    ALL("All"),
    WITH_GPS("With GPS"),
    NOTES_ONLY("Notes Only")
}

object ParkingMemoryMath {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private val CARDINALS = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    fun areValidCoordinates(latitude: Double?, longitude: Double?): Boolean {
        if (latitude == null || longitude == null) return false
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        return latitude in -90.0..90.0 && longitude in -180.0..180.0
    }

    fun distanceMeters(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        if (!areValidCoordinates(fromLat, fromLon) || !areValidCoordinates(toLat, toLon)) return 0.0
        val dLat = Math.toRadians(toLat - fromLat)
        val dLon = Math.toRadians(toLon - fromLon)
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(lat1) * cos(lat2) * sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a.coerceIn(0.0, 1.0)), sqrt((1.0 - a).coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun bearingDegrees(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double
    ): Double {
        if (!areValidCoordinates(fromLat, fromLon) || !areValidCoordinates(toLat, toLon)) return 0.0
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val dLon = Math.toRadians(toLon - fromLon)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x))
        return (deg + 360.0) % 360.0
    }

    fun cardinalDirection(bearingDeg: Double): String {
        val normalized = ((bearingDeg % 360.0) + 360.0) % 360.0
        val index = ((normalized + 22.5) / 45.0).toInt() % CARDINALS.size
        return CARDINALS[index]
    }

    fun formatDistance(meters: Double): String {
        if (!meters.isFinite() || meters < 0.0) return "—"
        return if (meters < 1000.0) {
            String.format(Locale.US, "%.0f m", meters)
        } else {
            String.format(Locale.US, "%.2f km", meters / 1000.0)
        }
    }

    fun formatCoordinate(value: Double): String =
        String.format(Locale.US, "%.5f", value)

    fun formatCoordinatePair(lat: Double, lon: Double): String =
        "${formatCoordinate(lat)}, ${formatCoordinate(lon)}"

    fun formatDateTime(epochMs: Long, locale: Locale = Locale.getDefault()): String {
        if (epochMs <= 0L) return "Unknown time"
        return SimpleDateFormat("dd MMM yyyy • hh:mm a", locale).format(Date(epochMs))
    }

    fun formatRelativeAge(savedAtEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        val deltaMs = (nowEpochMs - savedAtEpochMs).coerceAtLeast(0L)
        val minutes = deltaMs / 60_000L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            minutes < 1440L -> {
                val hours = minutes / 60L
                val remMin = minutes % 60L
                if (remMin > 0L) "${hours}h ${remMin}m ago" else "${hours}h ago"
            }
            else -> {
                val days = minutes / 1440L
                if (days == 1L) "1 day ago" else "$days days ago"
            }
        }
    }

    fun parseManualCoordinates(latText: String, lonText: String): Pair<Double, Double>? {
        val latTrim = latText.trim()
        val lonTrim = lonText.trim()
        if (latTrim.isEmpty() || lonTrim.isEmpty()) return null
        val lat = latTrim.toDoubleOrNull() ?: return null
        val lon = lonTrim.toDoubleOrNull() ?: return null
        return if (areValidCoordinates(lat, lon)) lat to lon else null
    }

    fun hasPartialOrInvalidCoordinates(latText: String, lonText: String): Boolean {
        val latTrim = latText.trim()
        val lonTrim = lonText.trim()
        if (latTrim.isEmpty() && lonTrim.isEmpty()) return false
        return parseManualCoordinates(latTrim, lonTrim) == null
    }

    fun resolveAddressBestEffort(context: Context, latitude: Double, longitude: Double): String {
        if (!areValidCoordinates(latitude, longitude)) return ""
        return runCatching {
            if (!android.location.Geocoder.isPresent()) return ""
            val geocoder = android.location.Geocoder(context.applicationContext, Locale.getDefault())
            @Suppress("DEPRECATION")
            val results = geocoder.getFromLocation(latitude, longitude, 1)
            val first = results?.firstOrNull() ?: return ""
            val line = first.getAddressLine(0)?.trim().orEmpty()
            if (line.isNotBlank()) line
            else listOfNotNull(first.thoroughfare, first.subLocality, first.locality, first.adminArea)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(", ")
        }.getOrDefault("")
    }

    fun buildGeoNavigationUriString(record: ParkingSpotRecord): String? {
        val lat = record.latitude
        val lon = record.longitude
        if (areValidCoordinates(lat, lon) && lat != null && lon != null) {
            val safeLat = String.format(Locale.US, "%.6f", lat)
            val safeLon = String.format(Locale.US, "%.6f", lon)
            val label = record.displayTitle.replace("(", " ").replace(")", " ").trim()
            val encodedLabel = Uri.encode(label.ifEmpty { "Parked Car" })
            return "geo:$safeLat,$safeLon?q=$safeLat,$safeLon($encodedLabel)"
        }
        val cleanAddress = record.address.trim()
        if (cleanAddress.isNotEmpty()) {
            val encodedAddress = Uri.encode(cleanAddress)
            return "geo:0,0?q=$encodedAddress"
        }
        return null
    }

    fun createNavigateIntent(record: ParkingSpotRecord): Intent? {
        val uriString = buildGeoNavigationUriString(record) ?: return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
    }

    fun canHandleNavigationIntent(context: Context, record: ParkingSpotRecord): Boolean {
        val intent = createNavigateIntent(record) ?: return false
        return runCatching {
            intent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }

    fun canHandleAnyGeoNavigationApp(context: Context): Boolean {
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=0,0(Test)"))
        return runCatching {
            probe.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }
}

object ParkingMemoryCodec {
    private const val MAX_RECORDS = 100
    private const val MAX_LABEL_LEN = 80
    private const val MAX_ADDRESS_LEN = 160
    private const val MAX_SHORT_FIELD_LEN = 32
    private const val MAX_NOTES_LEN = 300

    fun encodeRecords(records: List<ParkingSpotRecord>): String {
        val array = JSONArray()
        records
            .sortedByDescending { it.savedAtEpochMs }
            .take(MAX_RECORDS)
            .forEach { rec ->
                val obj = JSONObject().apply {
                    put("id", rec.id)
                    put("label", rec.label.trim().take(MAX_LABEL_LEN))
                    put("address", rec.address.trim().take(MAX_ADDRESS_LEN))
                    put("floorLevel", rec.floorLevel.trim().take(MAX_SHORT_FIELD_LEN))
                    put("bayOrPillar", rec.bayOrPillar.trim().take(MAX_SHORT_FIELD_LEN))
                    put("notes", rec.notes.trim().take(MAX_NOTES_LEN))
                    put("savedAtEpochMs", rec.savedAtEpochMs)
                    put("source", rec.source.key)
                    if (rec.hasValidCoordinates) {
                        put("latitude", rec.latitude)
                        put("longitude", rec.longitude)
                    }
                    if (rec.accuracyMeters != null && rec.accuracyMeters.isFinite()) {
                        put("accuracyMeters", rec.accuracyMeters.toDouble())
                    }
                    if (rec.altitudeMeters != null && rec.altitudeMeters.isFinite()) {
                        put("altitudeMeters", rec.altitudeMeters)
                    }
                }
                array.put(obj)
            }
        return JSONObject()
            .put("version", 2)
            .put("records", array)
            .toString()
    }

    fun decodeRecords(rawJson: String?): List<ParkingSpotRecord> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("records") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
                    val lat = if (obj.has("latitude") && !obj.isNull("latitude")) obj.optDouble("latitude") else null
                    val lon = if (obj.has("longitude") && !obj.isNull("longitude")) obj.optDouble("longitude") else null
                    val hasCoords = ParkingMemoryMath.areValidCoordinates(lat, lon)
                    val parsedSource = ParkingRecordSource.fromKey(obj.optString("source"))
                    val normalizedSource = if (!hasCoords && parsedSource != ParkingRecordSource.MANUAL_NOTES) {
                        ParkingRecordSource.MANUAL_NOTES
                    } else {
                        parsedSource
                    }
                    val accRaw = if (obj.has("accuracyMeters") && !obj.isNull("accuracyMeters")) {
                        obj.optDouble("accuracyMeters").toFloat().takeIf { it.isFinite() && it >= 0f }
                    } else null
                    val altRaw = if (obj.has("altitudeMeters") && !obj.isNull("altitudeMeters")) {
                        obj.optDouble("altitudeMeters").takeIf { it.isFinite() }
                    } else null

                    add(
                        ParkingSpotRecord(
                            id = id,
                            label = obj.optString("label").trim().take(MAX_LABEL_LEN),
                            address = obj.optString("address").trim().take(MAX_ADDRESS_LEN),
                            floorLevel = obj.optString("floorLevel").trim().take(MAX_SHORT_FIELD_LEN),
                            bayOrPillar = obj.optString("bayOrPillar").trim().take(MAX_SHORT_FIELD_LEN),
                            notes = obj.optString("notes").trim().take(MAX_NOTES_LEN),
                            savedAtEpochMs = obj.optLong("savedAtEpochMs", 0L).coerceAtLeast(0L),
                            source = normalizedSource,
                            latitude = if (hasCoords) lat else null,
                            longitude = if (hasCoords) lon else null,
                            accuracyMeters = if (hasCoords) accRaw else null,
                            altitudeMeters = if (hasCoords) altRaw else null
                        )
                    )
                }
            }.sortedByDescending { it.savedAtEpochMs }.take(MAX_RECORDS)
        }.getOrDefault(emptyList())
    }
}
