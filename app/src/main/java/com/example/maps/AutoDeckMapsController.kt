package com.example.maps

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates all AutoDeck Maps subsystems cleanly outside UI composables:
 * - Private offline map package storage & local MBTiles tile server lifecycle
 * - USB Pendrive & Resumable In-App Package installation
 * - Offline SQLite place/address search & saved locations
 * - Offline GraphHopper road routing & off-route recalculation
 * - Pure GPS LocationManager telemetry & offline Text-to-Speech turn prompts
 */
class AutoDeckMapsController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val mapPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val storageManager = OfflineMapStorageManager(appContext)
    private val tileServer = MbtilesLocalTileServer()
    private val placesRepository = OfflinePlacesRepository(storageManager)
    private val routingEngine = OfflineRoutingEngine()
    val usbImporter = MapPackageUsbImporter(appContext, storageManager)
    val downloader = OfflineMapDownloader(appContext, storageManager)
    val gpsTracker = NavigationGpsTracker(appContext)
    private val voiceGuidance = NavigationVoiceGuidanceEngine(appContext)

    private val cameraSeq = AtomicLong(1L)
    private var installJob: Job? = null
    private var searchJob: Job? = null
    private var routeJob: Job? = null
    private var isScreenVisible = false
    private var lastAutoRerouteAtMs = 0L

    private val _uiState = MutableStateFlow(
        AutoDeckMapsUiState(
            themePreference = MapThemeMode.fromKey(mapPrefs.getString(KEY_THEME_MODE, null)),
            is3dPerspective = mapPrefs.getBoolean(KEY_IS_3D, false),
            isVoiceMuted = mapPrefs.getBoolean(KEY_VOICE_MUTED, false),
            availableStorageBytes = storageManager.availablePrivateStorageBytes(),
            usbVolumes = usbImporter.detectMountedVolumes()
        )
    )
    val uiState: StateFlow<AutoDeckMapsUiState> = _uiState.asStateFlow()

    init {
        voiceGuidance.setMuted(_uiState.value.isVoiceMuted)
        scope.launch {
            gpsTracker.telemetry.collectLatest { gps ->
                val cur = _uiState.value
                _uiState.value = cur.copy(gps = gps)
                if (isScreenVisible && cur.isFollowingGps && gps.hasLocationFix &&
                    gps.latitude != null && gps.longitude != null &&
                    gps.status == MapsGpsStatus.LIVE
                ) {
                    val bearing = if (cur.isHeadingUp && gps.hasMovingCourse && gps.bearingDegrees != null) {
                        gps.bearingDegrees.toDouble()
                    } else 0.0
                    emitCameraCommand(
                        lat = gps.latitude,
                        lon = gps.longitude,
                        zoom = cur.currentZoom.coerceAtLeast(14.5),
                        tilt = if (cur.is3dPerspective) TILT_3D_DEGREES else 0.0,
                        bearing = bearing,
                        animate = true
                    )
                }
                if (cur.isActiveNavigation && gps.hasLocationFix &&
                    gps.latitude != null && gps.longitude != null
                ) {
                    handleNavigationProgress(gps.latitude, gps.longitude)
                }
            }
        }
        reloadInstalledPackages()
    }

    fun onScreenEntered() {
        isScreenVisible = true
        gpsTracker.start()
        refreshEnvironmentStatus()
        reloadInstalledPackages()
    }

    fun onScreenExited() {
        isScreenVisible = false
        gpsTracker.stop()
        voiceGuidance.stopSpeaking()
    }

    fun onPermissionResult() {
        gpsTracker.refreshAvailabilityAndStartIfReady()
    }

    fun refreshEnvironmentStatus() {
        val resumable = IndiaRegionCatalog.ENTRIES.associate { entry ->
            entry.packageId to downloader.hasPartialDownload(entry.packageId)
        }
        _uiState.value = _uiState.value.copy(
            usbVolumes = usbImporter.detectMountedVolumes(),
            isOnlineNetworkAvailable = downloader.hasNetworkConnection(),
            availableStorageBytes = storageManager.availablePrivateStorageBytes(),
            resumableDownloadBytes = resumable
        )
    }

    fun reloadInstalledPackages() {
        scope.launch(Dispatchers.IO) {
            val installed = storageManager.listInstalledPackages()
            val active = installed.firstOrNull { it.isActive && it.integrity.isValid }
                ?: installed.firstOrNull { it.integrity.isValid }

            var tileUrl: String? = null
            var mbtilesMeta: MbtilesMetadata? = null
            if (active != null && active.manifest.tileFormat == MapTileFormat.MBTILES) {
                val mbtilesFile = MapPackageManifestParser.resolveSafeChild(
                    File(active.directoryPath),
                    active.manifest.tileFile
                )
                tileServer.start(mbtilesFile).onSuccess { meta ->
                    mbtilesMeta = meta
                    tileUrl = tileServer.baseTileUrlTemplate
                }
            } else {
                tileServer.stop()
            }

            val saved = placesRepository.listSavedPlaces(
                _uiState.value.gps.latitude,
                _uiState.value.gps.longitude
            )
            val recents = placesRepository.listRecentDestinations(
                _uiState.value.gps.latitude,
                _uiState.value.gps.longitude
            )
            val prev = _uiState.value
            val nextZoom = if (active != null && prev.activePackage == null) {
                active.manifest.defaultZoom
            } else prev.currentZoom

            _uiState.value = prev.copy(
                installedPackages = installed,
                activePackage = active,
                localTileUrlTemplate = tileUrl,
                mbtilesMetadata = mbtilesMeta,
                styleRevision = prev.styleRevision + 1L,
                savedPlaces = saved,
                recentDestinations = recents,
                currentZoom = nextZoom,
                availableStorageBytes = storageManager.availablePrivateStorageBytes()
            )
            runPlacesSearch()
        }
    }

    fun activatePackage(packageId: String) {
        storageManager.setActivePackageId(packageId)
        reloadInstalledPackages()
    }

    fun deletePackage(packageId: String) {
        scope.launch(Dispatchers.IO) {
            if (_uiState.value.activePackage?.manifest?.packageId == packageId) {
                tileServer.stop()
                routingEngine.close()
            }
            storageManager.deletePackage(packageId)
            reloadInstalledPackages()
        }
    }

    fun setThemePreference(mode: MapThemeMode) {
        mapPrefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
        val cur = _uiState.value
        _uiState.value = cur.copy(
            themePreference = mode,
            styleRevision = cur.styleRevision + 1L
        )
    }

    fun toggle3dPerspective() {
        val cur = _uiState.value
        val next3d = !cur.is3dPerspective
        mapPrefs.edit().putBoolean(KEY_IS_3D, next3d).apply()
        val targetLat = cur.gps.latitude ?: cur.activePackage?.manifest?.centerLat
            ?: MaharashtraRegionSpec.CENTER_LAT
        val targetLon = cur.gps.longitude ?: cur.activePackage?.manifest?.centerLon
            ?: MaharashtraRegionSpec.CENTER_LON
        _uiState.value = cur.copy(is3dPerspective = next3d)
        emitCameraCommand(
            lat = targetLat,
            lon = targetLon,
            zoom = cur.currentZoom,
            tilt = if (next3d) TILT_3D_DEGREES else 0.0,
            bearing = if (cur.isHeadingUp && cur.gps.bearingDegrees != null) {
                cur.gps.bearingDegrees.toDouble()
            } else 0.0,
            animate = true
        )
    }

    fun toggleHeadingUp() {
        val cur = _uiState.value
        val nextHeadingUp = !cur.isHeadingUp
        val targetLat = cur.gps.latitude ?: cur.activePackage?.manifest?.centerLat
            ?: MaharashtraRegionSpec.CENTER_LAT
        val targetLon = cur.gps.longitude ?: cur.activePackage?.manifest?.centerLon
            ?: MaharashtraRegionSpec.CENTER_LON
        _uiState.value = cur.copy(isHeadingUp = nextHeadingUp)
        emitCameraCommand(
            lat = targetLat,
            lon = targetLon,
            zoom = cur.currentZoom,
            tilt = if (cur.is3dPerspective) TILT_3D_DEGREES else 0.0,
            bearing = if (nextHeadingUp && cur.gps.bearingDegrees != null) {
                cur.gps.bearingDegrees.toDouble()
            } else 0.0,
            animate = true
        )
    }

    fun toggleVoiceMuted() {
        val nextMuted = !_uiState.value.isVoiceMuted
        mapPrefs.edit().putBoolean(KEY_VOICE_MUTED, nextMuted).apply()
        voiceGuidance.setMuted(nextMuted)
        _uiState.value = _uiState.value.copy(isVoiceMuted = nextMuted)
    }

    fun recenterOnCurrentLocation() {
        val cur = _uiState.value
        val gps = cur.gps
        if (gps.hasLocationFix && gps.latitude != null && gps.longitude != null) {
            _uiState.value = cur.copy(isFollowingGps = true)
            emitCameraCommand(
                lat = gps.latitude,
                lon = gps.longitude,
                zoom = cur.currentZoom.coerceAtLeast(15.0),
                tilt = if (cur.is3dPerspective) TILT_3D_DEGREES else 0.0,
                bearing = if (cur.isHeadingUp && gps.hasMovingCourse && gps.bearingDegrees != null) {
                    gps.bearingDegrees.toDouble()
                } else 0.0,
                animate = true
            )
        } else {
            val fallbackLat = cur.activePackage?.manifest?.centerLat ?: MaharashtraRegionSpec.CENTER_LAT
            val fallbackLon = cur.activePackage?.manifest?.centerLon ?: MaharashtraRegionSpec.CENTER_LON
            val fallbackZoom = cur.activePackage?.manifest?.defaultZoom ?: MaharashtraRegionSpec.DEFAULT_ZOOM
            emitCameraCommand(
                lat = fallbackLat,
                lon = fallbackLon,
                zoom = fallbackZoom,
                tilt = 0.0,
                bearing = 0.0,
                animate = true
            )
        }
    }

    fun zoomIn() {
        val cur = _uiState.value
        val nextZoom = (cur.currentZoom + 1.2).coerceAtMost(19.0)
        val lat = cur.cameraCommand?.latitude ?: cur.gps.latitude ?: MaharashtraRegionSpec.CENTER_LAT
        val lon = cur.cameraCommand?.longitude ?: cur.gps.longitude ?: MaharashtraRegionSpec.CENTER_LON
        _uiState.value = cur.copy(currentZoom = nextZoom)
        emitCameraCommand(
            lat = lat,
            lon = lon,
            zoom = nextZoom,
            tilt = if (cur.is3dPerspective) TILT_3D_DEGREES else 0.0,
            bearing = if (cur.isHeadingUp && cur.gps.bearingDegrees != null) {
                cur.gps.bearingDegrees.toDouble()
            } else 0.0,
            animate = true
        )
    }

    fun zoomOut() {
        val cur = _uiState.value
        val nextZoom = (cur.currentZoom - 1.2).coerceAtLeast(4.0)
        val lat = cur.cameraCommand?.latitude ?: cur.gps.latitude ?: MaharashtraRegionSpec.CENTER_LAT
        val lon = cur.cameraCommand?.longitude ?: cur.gps.longitude ?: MaharashtraRegionSpec.CENTER_LON
        _uiState.value = cur.copy(currentZoom = nextZoom)
        emitCameraCommand(
            lat = lat,
            lon = lon,
            zoom = nextZoom,
            tilt = if (cur.is3dPerspective) TILT_3D_DEGREES else 0.0,
            bearing = if (cur.isHeadingUp && cur.gps.bearingDegrees != null) {
                cur.gps.bearingDegrees.toDouble()
            } else 0.0,
            animate = true
        )
    }

    fun onMapMovedManually(centerLat: Double, centerLon: Double, zoom: Double, byUserGesture: Boolean) {
        val cur = _uiState.value
        _uiState.value = cur.copy(
            currentZoom = zoom,
            isFollowingGps = if (byUserGesture) false else cur.isFollowingGps
        )
    }

    // --- Place Search & Saved Locations ---

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        runPlacesSearch()
    }

    fun selectCategory(category: PlaceCategory) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
        runPlacesSearch()
    }

    private fun runPlacesSearch() {
        searchJob?.cancel()
        searchJob = scope.launch {
            val cur = _uiState.value
            _uiState.value = cur.copy(isSearchingPlaces = true)
            val outcome = placesRepository.searchPlaces(
                query = cur.searchQuery,
                category = cur.selectedCategory,
                referenceLat = cur.gps.latitude,
                referenceLon = cur.gps.longitude
            )
            _uiState.value = _uiState.value.copy(
                isSearchingPlaces = false,
                searchOutcome = outcome
            )
        }
    }

    fun selectDestination(place: OfflinePlaceResult) {
        val cur = _uiState.value
        _uiState.value = cur.copy(
            selectedDestination = place,
            isFollowingGps = false,
            routeOptions = emptyList(),
            routeStatusTitle = null,
            routeStatusMessage = null
        )
        scope.launch {
            placesRepository.recordRecentDestination(place)
            val recents = placesRepository.listRecentDestinations(
                _uiState.value.gps.latitude,
                _uiState.value.gps.longitude
            )
            _uiState.value = _uiState.value.copy(recentDestinations = recents)
        }
        emitCameraCommand(
            lat = place.latitude,
            lon = place.longitude,
            zoom = 15.0,
            tilt = if (cur.is3dPerspective) TILT_3D_DEGREES else 0.0,
            bearing = 0.0,
            animate = true
        )
        calculateRouteTo(place)
    }

    fun clearRecentDestinations() {
        scope.launch {
            placesRepository.clearRecentDestinations()
            _uiState.value = _uiState.value.copy(recentDestinations = emptyList())
        }
    }

    fun toggleSavePlace(place: OfflinePlaceResult) {
        scope.launch {
            if (place.isSaved) {
                placesRepository.removeSavedPlace(place.id)
            } else {
                placesRepository.savePlace(place)
            }
            val saved = placesRepository.listSavedPlaces(
                _uiState.value.gps.latitude,
                _uiState.value.gps.longitude
            )
            val recents = placesRepository.listRecentDestinations(
                _uiState.value.gps.latitude,
                _uiState.value.gps.longitude
            )
            val updatedSel = _uiState.value.selectedDestination?.let { sel ->
                if (sel.id == place.id) sel.copy(isSaved = !place.isSaved) else sel
            }
            _uiState.value = _uiState.value.copy(
                savedPlaces = saved,
                recentDestinations = recents,
                selectedDestination = updatedSel
            )
            runPlacesSearch()
        }
    }

    fun calculateRouteTo(destination: OfflinePlaceResult) {
        routeJob?.cancel()
        routeJob = scope.launch {
            val cur = _uiState.value
            val gps = cur.gps
            if (!gps.hasLocationFix || gps.latitude == null || gps.longitude == null) {
                _uiState.value = cur.copy(
                    isCalculatingRoute = false,
                    routeStatusTitle = "Waiting for GPS Fix",
                    routeStatusMessage = "Offline routing requires a current GPS position. Ensure GPS is enabled outdoors."
                )
                return@launch
            }
            _uiState.value = cur.copy(
                isCalculatingRoute = true,
                routeStatusTitle = null,
                routeStatusMessage = null
            )
            val result = routingEngine.calculateRoute(
                packageDirPath = cur.activePackage?.directoryPath,
                routingSubDir = cur.activePackage?.manifest?.routingDir ?: MapPackageSpec.DIR_ROUTING,
                originLat = gps.latitude,
                originLon = gps.longitude,
                destLat = destination.latitude,
                destLon = destination.longitude
            )
            when (result) {
                is RouteCalculationResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isCalculatingRoute = false,
                        routeOptions = result.routes,
                        selectedRouteIndex = 0,
                        routeStatusTitle = null,
                        routeStatusMessage = null
                    )
                }
                is RouteCalculationResult.Unavailable -> {
                    _uiState.value = _uiState.value.copy(
                        isCalculatingRoute = false,
                        routeOptions = emptyList(),
                        routeStatusTitle = result.title,
                        routeStatusMessage = result.reason
                    )
                }
            }
        }
    }

    fun selectRouteOption(index: Int) {
        val cur = _uiState.value
        if (index in cur.routeOptions.indices) {
            _uiState.value = cur.copy(selectedRouteIndex = index, activeStepIndex = 0)
        }
    }

    fun startNavigation() {
        val cur = _uiState.value
        val route = cur.activeRoute ?: return
        cur.selectedDestination?.let { dest ->
            scope.launch {
                placesRepository.recordRecentDestination(dest)
                val recents = placesRepository.listRecentDestinations(
                    _uiState.value.gps.latitude,
                    _uiState.value.gps.longitude
                )
                _uiState.value = _uiState.value.copy(recentDestinations = recents)
            }
        }
        _uiState.value = cur.copy(
            isActiveNavigation = true,
            activeStepIndex = 0,
            isFollowingGps = true
        )
        route.steps.firstOrNull()?.let { firstStep ->
            voiceGuidance.speakInstruction(firstStep.instructionText)
        }
        recenterOnCurrentLocation()
    }

    fun stopNavigation() {
        voiceGuidance.stopSpeaking()
        _uiState.value = _uiState.value.copy(
            isActiveNavigation = false,
            activeStepIndex = 0,
            routeOptions = emptyList(),
            selectedDestination = null,
            routeStatusTitle = null,
            routeStatusMessage = null
        )
    }

    private fun handleNavigationProgress(lat: Double, lon: Double) {
        val cur = _uiState.value
        val route = cur.activeRoute ?: return
        if (route.polyline.isEmpty()) return

        // Advance active turn step when approaching next turn anchor
        val nextStepIdx = (cur.activeStepIndex + 1).coerceAtMost(route.steps.lastIndex)
        if (nextStepIdx > cur.activeStepIndex) {
            val nextStep = route.steps[nextStepIdx]
            val distToNext = OfflinePlacesRepository.haversineMeters(
                lat, lon, nextStep.anchor.latitude, nextStep.anchor.longitude
            )
            if (distToNext < 40.0) {
                _uiState.value = _uiState.value.copy(activeStepIndex = nextStepIdx)
                voiceGuidance.speakInstruction(nextStep.instructionText)
                return
            }
        }

        // Offline rerouting when driver moves > 75m off every sampled point on active route
        val minDist = route.polyline.minOfOrNull { pt ->
            OfflinePlacesRepository.haversineMeters(lat, lon, pt.latitude, pt.longitude)
        } ?: 0.0
        val now = System.currentTimeMillis()
        val dest = cur.selectedDestination
        if (minDist > 75.0 && dest != null && !cur.isCalculatingRoute && now - lastAutoRerouteAtMs > 12_000L) {
            lastAutoRerouteAtMs = now
            voiceGuidance.speakInstruction("Recalculating route.")
            calculateRouteTo(dest)
        }
    }

    // --- Package Installation (USB Pendrive & In-App Download) ---

    fun createUsbTreeAccessIntent(volumeId: String?): Intent =
        usbImporter.createVolumeTreeAccessIntent(volumeId)

    fun importPackageArchiveFromUsb(uri: Uri) {
        installJob?.cancel()
        installJob = scope.launch {
            _uiState.value = _uiState.value.copy(lastInstallOutcome = null)
            val outcome = usbImporter.importFromArchiveUri(uri) { progress ->
                _uiState.value = _uiState.value.copy(installProgress = progress)
            }
            finishInstallOutcome(outcome)
        }
    }

    fun importPackageFolderFromUsb(treeUri: Uri) {
        installJob?.cancel()
        installJob = scope.launch {
            _uiState.value = _uiState.value.copy(lastInstallOutcome = null)
            val outcome = usbImporter.importFromFolderTreeUri(treeUri) { progress ->
                _uiState.value = _uiState.value.copy(installProgress = progress)
            }
            finishInstallOutcome(outcome)
        }
    }

    fun startRegionalDownload(entry: RegionalCatalogEntry, customUrl: String) {
        val url = customUrl.trim().ifBlank { entry.expectedArchiveUrl.orEmpty() }
        installJob?.cancel()
        installJob = scope.launch {
            _uiState.value = _uiState.value.copy(lastInstallOutcome = null)
            val outcome = downloader.downloadAndInstallPackage(
                packageId = entry.packageId,
                regionLabel = entry.regionName,
                archiveUrl = url,
                expectedArchiveSha256 = entry.expectedSha256
            ) { progress ->
                _uiState.value = _uiState.value.copy(installProgress = progress)
            }
            finishInstallOutcome(outcome)
        }
    }

    fun cancelActiveInstallOrDownload() {
        downloader.cancelActiveDownload()
        installJob?.cancel()
        val resumable = IndiaRegionCatalog.ENTRIES.associate { entry ->
            entry.packageId to downloader.hasPartialDownload(entry.packageId)
        }
        _uiState.value = _uiState.value.copy(
            installProgress = null,
            lastInstallOutcome = PackageInstallOutcome.Cancelled("Operation cancelled."),
            resumableDownloadBytes = resumable
        )
    }

    fun clearDownloadResumeState(packageId: String) {
        downloader.clearPartialDownload(packageId)
        refreshEnvironmentStatus()
    }

    fun dismissInstallOutcome() {
        _uiState.value = _uiState.value.copy(lastInstallOutcome = null)
    }

    private fun finishInstallOutcome(outcome: PackageInstallOutcome) {
        _uiState.value = _uiState.value.copy(
            installProgress = null,
            lastInstallOutcome = outcome
        )
        refreshEnvironmentStatus()
        if (outcome is PackageInstallOutcome.Success) {
            reloadInstalledPackages()
            emitCameraCommand(
                lat = outcome.installedPackage.manifest.centerLat,
                lon = outcome.installedPackage.manifest.centerLon,
                zoom = outcome.installedPackage.manifest.defaultZoom,
                tilt = 0.0,
                bearing = 0.0,
                animate = true
            )
        }
    }

    private fun emitCameraCommand(
        lat: Double,
        lon: Double,
        zoom: Double,
        tilt: Double,
        bearing: Double,
        animate: Boolean
    ) {
        _uiState.value = _uiState.value.copy(
            cameraCommand = CameraCommand(
                id = cameraSeq.incrementAndGet(),
                latitude = lat,
                longitude = lon,
                zoom = zoom,
                tiltDegrees = tilt,
                bearingDegrees = bearing,
                animate = animate
            )
        )
    }

    fun onDestroy() {
        gpsTracker.stop()
        tileServer.stop()
        voiceGuidance.shutdown()
        scope.launch { routingEngine.close() }
    }

    companion object {
        private const val PREFS_NAME = "autodeck_maps_ui_prefs"
        private const val KEY_THEME_MODE = "map_theme_mode"
        private const val KEY_IS_3D = "map_is_3d"
        private const val KEY_VOICE_MUTED = "map_voice_muted"
        private const val TILT_3D_DEGREES = 45.0
    }
}
