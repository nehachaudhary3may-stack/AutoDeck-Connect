package com.example.fuel

import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FuelStationFinderController(
    context: Context,
    private val repository: FuelStationRepository = FuelStationRepository(context)
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var fetchJob: Job? = null

    private var allLoadedStations: List<FuelStation> = emptyList()

    private val _uiState = MutableStateFlow(
        FuelFinderUiState(
            isInternetAvailable = repository.isInternetAvailable(),
            locationState = repository.resolveCurrentLocation(),
            hasNavigationApp = FuelStationMath.canHandleAnyGeoNavigationApp(appContext)
        )
    )
    val uiState: StateFlow<FuelFinderUiState> = _uiState.asStateFlow()

    fun refresh() {
        fetchJob?.cancel()
        val online = repository.isInternetAvailable()
        val location = repository.resolveCurrentLocation()
        val navAvailable = FuelStationMath.canHandleAnyGeoNavigationApp(appContext)

        _uiState.update {
            it.copy(
                isInternetAvailable = online,
                locationState = location,
                hasNavigationApp = navAvailable
            )
        }

        when (location) {
            is FuelLocationState.Available -> {
                fetchForLocation(
                    lat = location.latitude,
                    lon = location.longitude,
                    radiusMeters = _uiState.value.radiusMeters,
                    online = online
                )
            }
            FuelLocationState.PermissionRequired,
            FuelLocationState.LocationDisabled,
            FuelLocationState.Unavailable,
            FuelLocationState.Checking -> {
                val cached = repository.loadCachedPayload()
                allLoadedStations = cached.stations.map {
                    it.copy(source = FuelStationSource.CACHED_LAST_KNOWN)
                }
                val visible = FuelStationMath.filterAndSortStations(
                    stations = allLoadedStations,
                    query = _uiState.value.searchQuery,
                    userLat = cached.referenceLat,
                    userLon = cached.referenceLon
                )
                val status = if (visible.isNotEmpty()) {
                    FuelDataStatus.OFFLINE_CACHED
                } else {
                    FuelDataStatus.OFFLINE_NO_DATA
                }
                val msg = when (location) {
                    FuelLocationState.PermissionRequired ->
                        "Location permission is needed to find nearby petrol stations."
                    FuelLocationState.LocationDisabled ->
                        "Location services are disabled. Turn on GPS to detect nearby stations."
                    else ->
                        "Waiting for a valid GPS location fix on this head unit."
                }
                _uiState.update {
                    it.copy(
                        status = status,
                        isRefreshing = false,
                        stations = visible,
                        selectedStationId = pickSelection(it.selectedStationId, visible),
                        lastUpdatedEpochMs = cached.savedAtEpochMs.takeIf { ts -> ts > 0L },
                        statusMessage = if (visible.isNotEmpty()) {
                            "$msg Showing last saved stations."
                        } else {
                            msg
                        }
                    )
                }
            }
        }
    }

    private fun fetchForLocation(
        lat: Double,
        lon: Double,
        radiusMeters: Int,
        online: Boolean
    ) {
        _uiState.update {
            it.copy(
                isRefreshing = true,
                status = if (allLoadedStations.isEmpty()) FuelDataStatus.LOADING else it.status,
                statusMessage = if (online) "Searching nearby petrol stations…" else null
            )
        }
        fetchJob = scope.launch {
            when (
                val result = repository.loadNearbyStations(
                    latitude = lat,
                    longitude = lon,
                    radiusMeters = radiusMeters,
                    searchQuery = _uiState.value.searchQuery
                )
            ) {
                is FuelFetchResult.LiveSuccess -> {
                    allLoadedStations = result.stations
                    val filtered = FuelStationMath.filterAndSortStations(
                        stations = allLoadedStations,
                        query = _uiState.value.searchQuery,
                        userLat = lat,
                        userLon = lon
                    )
                    _uiState.update {
                        it.copy(
                            status = FuelDataStatus.LIVE,
                            isRefreshing = false,
                            isInternetAvailable = true,
                            stations = filtered,
                            selectedStationId = pickSelection(it.selectedStationId, filtered),
                            lastUpdatedEpochMs = result.updatedAtMs,
                            statusMessage = if (result.stations.isEmpty()) {
                                "No petrol stations found within ${radiusMeters / 1000} km on OpenStreetMap."
                            } else {
                                "Live stations from OpenStreetMap • prices omitted when not reported"
                            }
                        )
                    }
                }
                is FuelFetchResult.OfflinePackSuccess -> {
                    allLoadedStations = result.stations
                    val filtered = FuelStationMath.filterAndSortStations(
                        stations = allLoadedStations,
                        query = _uiState.value.searchQuery,
                        userLat = lat,
                        userLon = lon
                    )
                    _uiState.update {
                        it.copy(
                            status = FuelDataStatus.OFFLINE_MAP_PACK,
                            isRefreshing = false,
                            isInternetAvailable = online,
                            stations = filtered,
                            selectedStationId = pickSelection(it.selectedStationId, filtered),
                            statusMessage = "Showing petrol stations from your installed offline map package. Live updates & prices require internet."
                        )
                    }
                }
                is FuelFetchResult.CachedFallback -> {
                    allLoadedStations = result.stations
                    val filtered = FuelStationMath.filterAndSortStations(
                        stations = allLoadedStations,
                        query = _uiState.value.searchQuery,
                        userLat = lat,
                        userLon = lon
                    )
                    _uiState.update {
                        it.copy(
                            status = if (result.isNetworkError) FuelDataStatus.ERROR_WITH_CACHE else FuelDataStatus.OFFLINE_CACHED,
                            isRefreshing = false,
                            isInternetAvailable = online,
                            stations = filtered,
                            selectedStationId = pickSelection(it.selectedStationId, filtered),
                            lastUpdatedEpochMs = result.savedAtMs.takeIf { ts -> ts > 0L },
                            statusMessage = result.reason
                        )
                    }
                }
                is FuelFetchResult.Empty -> {
                    allLoadedStations = emptyList()
                    _uiState.update {
                        it.copy(
                            status = if (result.isNetworkError) FuelDataStatus.ERROR_NO_DATA else FuelDataStatus.OFFLINE_NO_DATA,
                            isRefreshing = false,
                            isInternetAvailable = online,
                            stations = emptyList(),
                            selectedStationId = null,
                            statusMessage = result.reason
                        )
                    }
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        val loc = _uiState.value.locationState as? FuelLocationState.Available
        val filtered = FuelStationMath.filterAndSortStations(
            stations = allLoadedStations,
            query = query,
            userLat = loc?.latitude,
            userLon = loc?.longitude
        )
        _uiState.update {
            it.copy(
                searchQuery = query,
                stations = filtered,
                selectedStationId = pickSelection(it.selectedStationId, filtered)
            )
        }
    }

    fun selectViewMode(mode: FuelViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun selectRadius(radiusMeters: Int) {
        val clamped = radiusMeters.coerceIn(1_000, 50_000)
        if (clamped == _uiState.value.radiusMeters) return
        _uiState.update { it.copy(radiusMeters = clamped) }
        refresh()
    }

    fun selectStation(stationId: String?) {
        _uiState.update { it.copy(selectedStationId = stationId) }
    }

    fun openStationNavigation(station: FuelStation): Boolean {
        val intent = FuelStationMath.createNavigationIntent(station) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openGenericFuelSearchInNavApp(): Boolean {
        val loc = _uiState.value.locationState as? FuelLocationState.Available
        val intent = FuelStationMath.createFuelSearchIntent(
            query = _uiState.value.searchQuery,
            userLat = loc?.latitude,
            userLon = loc?.longitude
        )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openLocationSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }
    }

    fun close() {
        fetchJob?.cancel()
        scope.cancel()
    }

    private fun pickSelection(currentId: String?, visible: List<FuelStation>): String? {
        if (visible.isEmpty()) return null
        return if (currentId != null && visible.any { it.id == currentId }) currentId
        else visible.first().id
    }
}
