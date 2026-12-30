package com.example.fuel

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.maps.OfflinePlacesRepository
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class FuelStationSource(val key: String, val badgeLabel: String) {
    LIVE_OVERPASS("live_overpass", "Live • OSM"),
    OFFLINE_MAP_PACKAGE("offline_map_pack", "Offline Pack"),
    CACHED_LAST_KNOWN("cached_last_known", "Cached");

    companion object {
        fun fromKey(key: String?): FuelStationSource =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CACHED_LAST_KNOWN
    }
}

enum class FuelViewMode(val label: String) {
    MAP("Map"),
    LIST("List")
}

data class FuelPriceInfo(
    val fuelType: String,
    val priceDisplay: String
)

data class FuelStation(
    val id: String,
    val name: String,
    val brand: String = "",
    val address: String = "",
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double? = null,
    val fuelTypes: List<String> = emptyList(),
    val prices: List<FuelPriceInfo> = emptyList(),
    val openingHours: String? = null,
    val source: FuelStationSource = FuelStationSource.LIVE_OVERPASS
) {
    val displayTitle: String
        get() = when {
            name.isNotBlank() -> name.trim()
            brand.isNotBlank() -> brand.trim()
            else -> "Petrol Station"
        }

    val displayAddress: String
        get() = address.trim().ifBlank { "Address not listed in map data" }

    val hasValidCoordinates: Boolean
        get() = FuelStationMath.areValidCoordinates(latitude, longitude)

    val hasReliablePrice: Boolean
        get() = prices.isNotEmpty()
}

data class FuelStationCachePayload(
    val stations: List<FuelStation> = emptyList(),
    val savedAtEpochMs: Long = 0L,
    val referenceLat: Double? = null,
    val referenceLon: Double? = null,
    val radiusMeters: Int = FuelStationMath.DEFAULT_RADIUS_METERS
)

sealed interface FuelLocationState {
    data object Checking : FuelLocationState
    data object PermissionRequired : FuelLocationState
    data object LocationDisabled : FuelLocationState
    data object Unavailable : FuelLocationState
    data class Available(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float? = null,
        val isLastKnown: Boolean = false
    ) : FuelLocationState
}

enum class FuelDataStatus {
    IDLE,
    LOADING,
    LIVE,
    OFFLINE_MAP_PACK,
    OFFLINE_CACHED,
    OFFLINE_NO_DATA,
    ERROR_WITH_CACHE,
    ERROR_NO_DATA
}

data class FuelFinderUiState(
    val status: FuelDataStatus = FuelDataStatus.IDLE,
    val locationState: FuelLocationState = FuelLocationState.Checking,
    val isInternetAvailable: Boolean = false,
    val isRefreshing: Boolean = false,
    val viewMode: FuelViewMode = FuelViewMode.LIST,
    val radiusMeters: Int = FuelStationMath.DEFAULT_RADIUS_METERS,
    val searchQuery: String = "",
    val stations: List<FuelStation> = emptyList(),
    val selectedStationId: String? = null,
    val lastUpdatedEpochMs: Long? = null,
    val statusMessage: String? = null,
    val hasNavigationApp: Boolean = false
)

object FuelStationMath {
    const val DEFAULT_RADIUS_METERS = 10_000
    val RADIUS_OPTIONS_METERS: List<Int> = listOf(5_000, 10_000, 20_000)

    fun areValidCoordinates(lat: Double?, lon: Double?): Boolean {
        if (lat == null || lon == null) return false
        if (!lat.isFinite() || !lon.isFinite()) return false
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        return !(lat == 0.0 && lon == 0.0)
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
        OfflinePlacesRepository.haversineMeters(lat1, lon1, lat2, lon2)

    fun formatDistance(meters: Double?): String {
        if (meters == null || !meters.isFinite() || meters < 0.0) return "—"
        return if (meters < 1_000.0) {
            val rounded = ((meters / 10.0).toInt() * 10).coerceAtLeast(10)
            "$rounded m"
        } else {
            val km = meters / 1_000.0
            if (km < 10.0) {
                String.format(Locale.US, "%.1f km", km)
            } else {
                String.format(Locale.US, "%.0f km", km)
            }
        }
    }

    fun formatRelativeTime(savedAtMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (savedAtMs == null || savedAtMs <= 0L) return "Not updated yet"
        val deltaMinutes = ((nowMs - savedAtMs).coerceAtLeast(0L)) / 60_000L
        return when {
            deltaMinutes < 1L -> "Just now"
            deltaMinutes < 60L -> "${deltaMinutes}m ago"
            deltaMinutes < 1_440L -> "${deltaMinutes / 60L}h ago"
            else -> "${deltaMinutes / 1_440L}d ago"
        }
    }

    fun filterAndSortStations(
        stations: List<FuelStation>,
        query: String,
        userLat: Double?,
        userLon: Double?
    ): List<FuelStation> {
        val norm = query.trim().lowercase(Locale.US)
        val hasUserPos = areValidCoordinates(userLat, userLon)

        return stations
            .asSequence()
            .filter { it.hasValidCoordinates }
            .map { station ->
                val computedDist = if (hasUserPos && userLat != null && userLon != null) {
                    haversineMeters(userLat, userLon, station.latitude, station.longitude)
                } else {
                    station.distanceMeters
                }
                station.copy(distanceMeters = computedDist)
            }
            .filter { station ->
                if (norm.isEmpty()) true
                else {
                    station.displayTitle.lowercase(Locale.US).contains(norm) ||
                        station.brand.lowercase(Locale.US).contains(norm) ||
                        station.address.lowercase(Locale.US).contains(norm) ||
                        station.fuelTypes.any { it.lowercase(Locale.US).contains(norm) }
                }
            }
            .sortedWith(
                compareBy<FuelStation>(
                    { it.distanceMeters ?: Double.MAX_VALUE },
                    { it.displayTitle.lowercase(Locale.US) }
                )
            )
            .toList()
    }

    fun buildGeoNavigationUri(station: FuelStation): String? {
        if (!station.hasValidCoordinates) return null
        val lat = String.format(Locale.US, "%.6f", station.latitude)
        val lon = String.format(Locale.US, "%.6f", station.longitude)
        val label = station.displayTitle.replace("(", " ").replace(")", " ").trim()
        val encoded = Uri.encode(label.ifEmpty { "Petrol Station" })
        return "geo:$lat,$lon?q=$lat,$lon($encoded)"
    }

    fun buildGenericFuelSearchGeoUri(
        query: String,
        userLat: Double?,
        userLon: Double?
    ): String {
        val searchTerm = query.trim().ifBlank { "petrol station" }
        val encoded = Uri.encode(searchTerm)
        return if (areValidCoordinates(userLat, userLon) && userLat != null && userLon != null) {
            val lat = String.format(Locale.US, "%.6f", userLat)
            val lon = String.format(Locale.US, "%.6f", userLon)
            "geo:$lat,$lon?q=$encoded"
        } else {
            "geo:0,0?q=$encoded"
        }
    }

    fun createNavigationIntent(station: FuelStation): Intent? {
        val uriString = buildGeoNavigationUri(station) ?: return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
    }

    fun createFuelSearchIntent(query: String, userLat: Double?, userLon: Double?): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(buildGenericFuelSearchGeoUri(query, userLat, userLon)))

    fun canHandleAnyGeoNavigationApp(context: Context): Boolean {
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=petrol+station"))
        return runCatching {
            probe.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }
}

object OverpassFuelParser {

    /**
     * Parses OpenStreetMap Overpass API JSON strictly from real tags.
     * Never fabricates names, addresses, prices, or opening hours when absent.
     */
    fun parse(
        jsonBody: String,
        userLat: Double?,
        userLon: Double?,
        source: FuelStationSource = FuelStationSource.LIVE_OVERPASS
    ): List<FuelStation> {
        if (jsonBody.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(jsonBody)
            val elements = root.optJSONArray("elements") ?: return emptyList()
            val hasUserPos = FuelStationMath.areValidCoordinates(userLat, userLon)
            val seenIds = mutableSetOf<String>()
            val result = mutableListOf<FuelStation>()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val type = el.optString("type", "node")
                val osmId = el.optLong("id", -1L)
                if (osmId <= 0L) continue
                val id = "$type:$osmId"
                if (!seenIds.add(id)) continue

                val centerObj = el.optJSONObject("center")
                val lat = when {
                    el.has("lat") && !el.isNull("lat") -> el.optDouble("lat", Double.NaN)
                    centerObj != null -> centerObj.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val lon = when {
                    el.has("lon") && !el.isNull("lon") -> el.optDouble("lon", Double.NaN)
                    centerObj != null -> centerObj.optDouble("lon", Double.NaN)
                    else -> Double.NaN
                }
                if (!FuelStationMath.areValidCoordinates(lat, lon)) continue

                val tags = el.optJSONObject("tags")
                val name = tags?.optString("name", "")?.trim().orEmpty()
                val brand = tags?.optString("brand", "")?.trim()
                    ?.ifBlank { tags.optString("operator", "").trim() }
                    .orEmpty()
                val address = buildAddress(tags)
                val fuelTypes = extractFuelTypes(tags)
                val prices = extractVerifiedPrices(tags)
                val openingHours = tags?.optString("opening_hours", "")?.trim()?.ifBlank { null }

                val dist = if (hasUserPos && userLat != null && userLon != null) {
                    FuelStationMath.haversineMeters(userLat, userLon, lat, lon)
                } else {
                    null
                }

                result.add(
                    FuelStation(
                        id = id,
                        name = name,
                        brand = brand,
                        address = address,
                        latitude = lat,
                        longitude = lon,
                        distanceMeters = dist,
                        fuelTypes = fuelTypes,
                        prices = prices,
                        openingHours = openingHours,
                        source = source
                    )
                )
            }

            result.sortedWith(
                compareBy<FuelStation>(
                    { it.distanceMeters ?: Double.MAX_VALUE },
                    { it.displayTitle.lowercase(Locale.US) }
                )
            )
        }.getOrElse { emptyList() }
    }

    private fun buildAddress(tags: JSONObject?): String {
        if (tags == null) return ""
        val full = tags.optString("addr:full", "").trim()
        if (full.isNotBlank()) return full

        val house = tags.optString("addr:housenumber", "").trim()
        val street = tags.optString("addr:street", "").trim()
        val suburb = tags.optString("addr:suburb", "").trim()
        val city = tags.optString("addr:city", "").trim()
        val state = tags.optString("addr:state", "").trim()
        val postcode = tags.optString("addr:postcode", "").trim()

        val streetLine = listOf(house, street).filter { it.isNotBlank() }.joinToString(" ")
        return listOf(streetLine, suburb, city, state, postcode)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
    }

    private fun extractFuelTypes(tags: JSONObject?): List<String> {
        if (tags == null) return emptyList()
        val candidates = listOf(
            "fuel:petrol" to "Petrol",
            "fuel:octane_95" to "Petrol 95",
            "fuel:octane_91" to "Petrol 91",
            "fuel:diesel" to "Diesel",
            "fuel:cng" to "CNG",
            "fuel:lpg" to "LPG",
            "fuel:electricity" to "EV"
        )
        return candidates.mapNotNull { (key, label) ->
            if (tags.optString(key, "").equals("yes", ignoreCase = true)) label else null
        }.distinct()
    }

    private fun extractVerifiedPrices(tags: JSONObject?): List<FuelPriceInfo> {
        if (tags == null) return emptyList()
        val candidates = listOf(
            "price:petrol" to "Petrol",
            "price:diesel" to "Diesel",
            "price:cng" to "CNG",
            "fuel:price:petrol" to "Petrol",
            "fuel:price:diesel" to "Diesel",
            "fuel:price:cng" to "CNG",
            "price" to "Fuel"
        )
        val out = mutableListOf<FuelPriceInfo>()
        val seen = mutableSetOf<String>()
        for ((key, label) in candidates) {
            val raw = tags.optString(key, "").trim()
            if (raw.isNotBlank() && raw.any { it.isDigit() } && seen.add(label)) {
                out.add(FuelPriceInfo(fuelType = label, priceDisplay = raw))
            }
        }
        return out
    }
}

object FuelStationCodec {
    private const val KEY_SAVED_AT = "savedAtEpochMs"
    private const val KEY_REF_LAT = "referenceLat"
    private const val KEY_REF_LON = "referenceLon"
    private const val KEY_RADIUS = "radiusMeters"
    private const val KEY_STATIONS = "stations"

    fun encode(payload: FuelStationCachePayload): String {
        val arr = JSONArray()
        payload.stations.take(80).forEach { s ->
            val fuelArr = JSONArray().apply { s.fuelTypes.forEach { put(it) } }
            val priceArr = JSONArray().apply {
                s.prices.forEach { p ->
                    put(JSONObject().apply {
                        put("fuelType", p.fuelType)
                        put("priceDisplay", p.priceDisplay)
                    })
                }
            }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("brand", s.brand)
                put("address", s.address)
                put("latitude", s.latitude)
                put("longitude", s.longitude)
                if (s.distanceMeters != null && s.distanceMeters.isFinite()) {
                    put("distanceMeters", s.distanceMeters)
                }
                put("fuelTypes", fuelArr)
                put("prices", priceArr)
                if (!s.openingHours.isNullOrBlank()) {
                    put("openingHours", s.openingHours)
                }
                put("source", s.source.key)
            })
        }
        return JSONObject().apply {
            put(KEY_SAVED_AT, payload.savedAtEpochMs)
            if (FuelStationMath.areValidCoordinates(payload.referenceLat, payload.referenceLon)) {
                put(KEY_REF_LAT, payload.referenceLat)
                put(KEY_REF_LON, payload.referenceLon)
            }
            put(KEY_RADIUS, payload.radiusMeters)
            put(KEY_STATIONS, arr)
        }.toString()
    }

    fun decode(raw: String?): FuelStationCachePayload {
        if (raw.isNullOrBlank()) return FuelStationCachePayload()
        return runCatching {
            val obj = JSONObject(raw)
            val savedAt = obj.optLong(KEY_SAVED_AT, 0L).coerceAtLeast(0L)
            val refLat = if (obj.has(KEY_REF_LAT) && !obj.isNull(KEY_REF_LAT)) {
                obj.optDouble(KEY_REF_LAT, Double.NaN).takeIf { it.isFinite() }
            } else null
            val refLon = if (obj.has(KEY_REF_LON) && !obj.isNull(KEY_REF_LON)) {
                obj.optDouble(KEY_REF_LON, Double.NaN).takeIf { it.isFinite() }
            } else null
            val radius = obj.optInt(KEY_RADIUS, FuelStationMath.DEFAULT_RADIUS_METERS)
                .coerceIn(1_000, 50_000)
            val arr = obj.optJSONArray(KEY_STATIONS) ?: JSONArray()
            val stations = mutableListOf<FuelStation>()
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val lat = s.optDouble("latitude", Double.NaN)
                val lon = s.optDouble("longitude", Double.NaN)
                if (!FuelStationMath.areValidCoordinates(lat, lon)) continue

                val fuelTypes = mutableListOf<String>()
                val fArr = s.optJSONArray("fuelTypes")
                if (fArr != null) {
                    for (j in 0 until fArr.length()) {
                        fArr.optString(j, "").trim().takeIf { it.isNotEmpty() }?.let { fuelTypes.add(it) }
                    }
                }
                val prices = mutableListOf<FuelPriceInfo>()
                val pArr = s.optJSONArray("prices")
                if (pArr != null) {
                    for (j in 0 until pArr.length()) {
                        val p = pArr.optJSONObject(j) ?: continue
                        val ft = p.optString("fuelType", "").trim()
                        val pd = p.optString("priceDisplay", "").trim()
                        if (ft.isNotEmpty() && pd.isNotEmpty()) {
                            prices.add(FuelPriceInfo(ft, pd))
                        }
                    }
                }
                val dist = if (s.has("distanceMeters") && !s.isNull("distanceMeters")) {
                    s.optDouble("distanceMeters", Double.NaN).takeIf { it.isFinite() }
                } else null
                val hours = s.optString("openingHours", "").trim().ifBlank { null }
                stations.add(
                    FuelStation(
                        id = s.optString("id", "cached_$i"),
                        name = s.optString("name", ""),
                        brand = s.optString("brand", ""),
                        address = s.optString("address", ""),
                        latitude = lat,
                        longitude = lon,
                        distanceMeters = dist,
                        fuelTypes = fuelTypes,
                        prices = prices,
                        openingHours = hours,
                        source = FuelStationSource.fromKey(s.optString("source", null))
                    )
                )
            }
            FuelStationCachePayload(
                stations = stations,
                savedAtEpochMs = savedAt,
                referenceLat = refLat,
                referenceLon = refLon,
                radiusMeters = radius
            )
        }.getOrElse { FuelStationCachePayload() }
    }
}
