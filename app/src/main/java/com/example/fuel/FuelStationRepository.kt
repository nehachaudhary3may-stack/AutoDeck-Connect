package com.example.fuel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.maps.OfflineMapStorageManager
import com.example.maps.OfflinePlacesRepository
import com.example.maps.PlaceCategory
import com.example.maps.PlacesSearchOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface FuelFetchResult {
    data class LiveSuccess(
        val stations: List<FuelStation>,
        val updatedAtMs: Long
    ) : FuelFetchResult

    data class OfflinePackSuccess(
        val stations: List<FuelStation>
    ) : FuelFetchResult

    data class CachedFallback(
        val stations: List<FuelStation>,
        val savedAtMs: Long,
        val reason: String,
        val isNetworkError: Boolean
    ) : FuelFetchResult

    data class Empty(
        val reason: String,
        val isNetworkError: Boolean
    ) : FuelFetchResult
}

class FuelStationCacheStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): FuelStationCachePayload =
        FuelStationCodec.decode(prefs.getString(KEY_CACHE_JSON, null))

    fun write(payload: FuelStationCachePayload) {
        prefs.edit().putString(KEY_CACHE_JSON, FuelStationCodec.encode(payload)).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_fuel_station_cache"
        private const val KEY_CACHE_JSON = "last_known_stations_json"
    }
}

class FuelStationRepository(context: Context) {

    private val appContext = context.applicationContext
    private val cacheStore = FuelStationCacheStore(appContext)
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isInternetAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return runCatching {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun resolveCurrentLocation(): FuelLocationState {
        if (!hasLocationPermission()) {
            return FuelLocationState.PermissionRequired
        }
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return FuelLocationState.Unavailable

        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val networkEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

        val candidates = mutableListOf<Location>()
        for (provider in listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && FuelStationMath.areValidCoordinates(loc.latitude, loc.longitude)) {
                candidates.add(loc)
            }
        }

        val best = candidates.maxWithOrNull(
            compareBy<Location>(
                { it.time },
                { if (it.hasAccuracy()) -it.accuracy else -9999f }
            )
        )
        if (best != null) {
            val isStale = (System.currentTimeMillis() - best.time) > 15 * 60_000L
            return FuelLocationState.Available(
                latitude = best.latitude,
                longitude = best.longitude,
                accuracyMeters = if (best.hasAccuracy()) best.accuracy else null,
                isLastKnown = isStale || (!gpsEnabled && !networkEnabled)
            )
        }

        if (!gpsEnabled && !networkEnabled) {
            return FuelLocationState.LocationDisabled
        }
        return FuelLocationState.Unavailable
    }

    fun loadCachedPayload(): FuelStationCachePayload = cacheStore.read()

    suspend fun loadNearbyStations(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        searchQuery: String = ""
    ): FuelFetchResult = withContext(Dispatchers.IO) {
        val safeRadius = radiusMeters.coerceIn(1_000, 50_000)

        if (isInternetAvailable()) {
            val liveAttempt = runCatching {
                fetchFromOverpass(latitude, longitude, safeRadius)
            }
            val liveStations = liveAttempt.getOrNull()
            if (liveStations != null) {
                val now = System.currentTimeMillis()
                cacheStore.write(
                    FuelStationCachePayload(
                        stations = liveStations,
                        savedAtEpochMs = now,
                        referenceLat = latitude,
                        referenceLon = longitude,
                        radiusMeters = safeRadius
                    )
                )
                return@withContext FuelFetchResult.LiveSuccess(
                    stations = liveStations,
                    updatedAtMs = now
                )
            } else {
                val offlinePack = loadFromOfflineMapPackage(latitude, longitude, searchQuery)
                if (offlinePack.isNotEmpty()) {
                    return@withContext FuelFetchResult.OfflinePackSuccess(offlinePack)
                }
                val cached = cacheStore.read()
                if (cached.stations.isNotEmpty()) {
                    return@withContext FuelFetchResult.CachedFallback(
                        stations = cached.stations.map { it.copy(source = FuelStationSource.CACHED_LAST_KNOWN) },
                        savedAtMs = cached.savedAtEpochMs,
                        reason = "Live fuel station service could not be reached. Showing saved real stations.",
                        isNetworkError = true
                    )
                }
                return@withContext FuelFetchResult.Empty(
                    reason = "Could not reach OpenStreetMap right now. You can retry or search inside an installed navigation app.",
                    isNetworkError = true
                )
            }
        }

        // Offline path: prefer installed offline map package first, then cached real stations
        val offlinePack = loadFromOfflineMapPackage(latitude, longitude, searchQuery)
        if (offlinePack.isNotEmpty()) {
            return@withContext FuelFetchResult.OfflinePackSuccess(offlinePack)
        }

        val cached = cacheStore.read()
        if (cached.stations.isNotEmpty()) {
            return@withContext FuelFetchResult.CachedFallback(
                stations = cached.stations.map { it.copy(source = FuelStationSource.CACHED_LAST_KNOWN) },
                savedAtMs = cached.savedAtEpochMs,
                reason = "Offline mode — live updates require internet connectivity. Showing your last saved results.",
                isNetworkError = false
            )
        }

        FuelFetchResult.Empty(
            reason = "No internet connection and no offline petrol stations cached yet. Connect briefly to fetch nearby stations, or use your installed navigation app.",
            isNetworkError = false
        )
    }

    private fun fetchFromOverpass(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int
    ): List<FuelStation> {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lonStr = String.format(Locale.US, "%.6f", longitude)
        val query = """
            [out:json][timeout:12];
            (
              node["amenity"="fuel"](around:$radiusMeters,$latStr,$lonStr);
              way["amenity"="fuel"](around:$radiusMeters,$latStr,$lonStr);
            );
            out center tags 60;
        """.trimIndent()
        val formBody = "data=" + URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url(OVERPASS_ENDPOINT)
            .header("User-Agent", "AutoDeck-Infotainment/2.0 (Android automotive launcher)")
            .post(formBody.toRequestBody("application/x-www-form-urlencoded; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Overpass HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            return OverpassFuelParser.parse(body, latitude, longitude, FuelStationSource.LIVE_OVERPASS)
        }
    }

    private suspend fun loadFromOfflineMapPackage(
        latitude: Double,
        longitude: Double,
        searchQuery: String
    ): List<FuelStation> {
        return runCatching {
            val storage = OfflineMapStorageManager(appContext)
            val placesRepo = OfflinePlacesRepository(storage)
            when (
                val outcome = placesRepo.searchPlaces(
                    query = searchQuery,
                    category = PlaceCategory.PETROL_PUMP,
                    referenceLat = latitude,
                    referenceLon = longitude,
                    limit = 50
                )
            ) {
                is PlacesSearchOutcome.Success -> outcome.results.map { p ->
                    val addressParts = listOf(p.addressLine, p.cityOrTown, p.district, p.state)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .joinToString(", ")
                    FuelStation(
                        id = "offline:${p.id}",
                        name = p.name,
                        address = addressParts,
                        latitude = p.latitude,
                        longitude = p.longitude,
                        distanceMeters = p.distanceMeters,
                        source = FuelStationSource.OFFLINE_MAP_PACKAGE
                    )
                }
                else -> emptyList()
            }
        }.getOrElse { emptyList() }
    }

    companion object {
        private const val OVERPASS_ENDPOINT = "https://overpass-api.de/api/interpreter"
    }
}
