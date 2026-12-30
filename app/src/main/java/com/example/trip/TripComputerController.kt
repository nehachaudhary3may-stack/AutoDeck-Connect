package com.example.trip

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.journey.JourneyJournalMath
import com.example.journey.JourneyRoutePoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class TripGpsStatus {
    PERMISSION_REQUIRED,
    GPS_UNAVAILABLE,
    GPS_DISABLED,
    SEARCHING,
    LIVE
}

data class TripTelemetryState(
    val gpsStatus: TripGpsStatus = TripGpsStatus.SEARCHING,
    val isTracking: Boolean = true,
    val currentSpeedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val averageSpeedKmh: Float = 0f,
    val distanceKm: Float = 0f,
    val elapsedMs: Long = 0L,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val hasGpsFix: Boolean = false,
    val startedAtEpochMs: Long? = null,
    val routePoints: List<JourneyRoutePoint> = emptyList()
)

object TripComputerMath {
    const val MIN_MOVING_SPEED_KMH = 1.5f
    const val MAX_TRUSTED_ACCURACY_METERS = 35f
    const val MIN_SEGMENT_DISTANCE_METERS = 3f
    const val MAX_SEGMENT_DISTANCE_METERS = 500f
    const val MIN_ROUTE_POINT_SPACING_METERS = 10f
    const val MAX_LIVE_ROUTE_POINTS = 500

    fun metersPerSecondToKmh(speedMps: Float): Float {
        if (!speedMps.isFinite() || speedMps <= 0f) return 0f
        val kmh = speedMps * 3.6f
        return if (kmh < MIN_MOVING_SPEED_KMH) 0f else kmh
    }

    fun shouldAccumulateSegment(
        distanceMeters: Float,
        accuracyMeters: Float
    ): Boolean {
        if (!distanceMeters.isFinite() || !accuracyMeters.isFinite()) return false
        if (accuracyMeters <= 0f || accuracyMeters > MAX_TRUSTED_ACCURACY_METERS) return false
        return distanceMeters in MIN_SEGMENT_DISTANCE_METERS..MAX_SEGMENT_DISTANCE_METERS
    }

    fun computeAverageSpeedKmh(distanceKm: Float, elapsedMs: Long): Float {
        if (distanceKm < 0.02f || elapsedMs < 5_000L) return 0f
        val hours = elapsedMs / 3_600_000f
        return if (hours > 0f) (distanceKm / hours).coerceIn(0f, 350f) else 0f
    }

    fun formatDurationHms(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

/**
 * Real Android LocationManager-backed Trip Computer controller.
 * Reads live GPS speed, distance, altitude, and accuracy strictly while active;
 * never simulates fake speeds or odometer distance when GPS is unavailable or denied.
 */
class TripComputerController(
    private val context: Context
) {
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _state = MutableStateFlow(TripTelemetryState())
    val state: StateFlow<TripTelemetryState> = _state.asStateFlow()

    private var isRegistered = false
    private var lastFixLocation: Location? = null
    private var lastRoutePointLocation: Location? = null
    private var accumulatedElapsedMs = 0L
    private var activeSegmentStartElapsedMs: Long? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            processRealLocationFix(location)
        }

        override fun onProviderEnabled(provider: String) {
            refreshStatus()
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                lastFixLocation = null
                _state.value = _state.value.copy(
                    gpsStatus = TripGpsStatus.GPS_DISABLED,
                    currentSpeedKmh = 0f,
                    hasGpsFix = false
                )
            }
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        refreshStatus()
        if (!hasLocationPermission()) return
        val lm = locationManager ?: return
        val hasGpsHardware = runCatching { lm.allProviders.contains(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        if (!hasGpsHardware) {
            _state.value = _state.value.copy(gpsStatus = TripGpsStatus.GPS_UNAVAILABLE)
            return
        }
        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        if (!gpsEnabled) {
            _state.value = _state.value.copy(gpsStatus = TripGpsStatus.GPS_DISABLED)
            return
        }
        if (_state.value.isTracking && activeSegmentStartElapsedMs == null) {
            activeSegmentStartElapsedMs = SystemClock.elapsedRealtime()
        }
        registerLocationUpdates(lm)
    }

    fun stop() {
        val lm = locationManager
        if (isRegistered && lm != null) {
            runCatching { lm.removeUpdates(locationListener) }
            isRegistered = false
        }
        freezeElapsedSegment()
    }

    fun tickElapsed() {
        val start = activeSegmentStartElapsedMs ?: return
        if (!_state.value.isTracking) return
        val totalElapsed = accumulatedElapsedMs + (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L)
        val cur = _state.value
        _state.value = cur.copy(
            elapsedMs = totalElapsed,
            averageSpeedKmh = TripComputerMath.computeAverageSpeedKmh(cur.distanceKm, totalElapsed)
        )
    }

    fun toggleTracking() {
        val cur = _state.value
        if (cur.isTracking) {
            freezeElapsedSegment()
            lastFixLocation = null
            _state.value = cur.copy(
                isTracking = false,
                currentSpeedKmh = 0f
            )
        } else {
            activeSegmentStartElapsedMs = SystemClock.elapsedRealtime()
            _state.value = cur.copy(isTracking = true)
            start()
        }
    }

    fun resetTrip() {
        accumulatedElapsedMs = 0L
        lastFixLocation = null
        lastRoutePointLocation = null
        activeSegmentStartElapsedMs = if (_state.value.isTracking) SystemClock.elapsedRealtime() else null
        _state.value = _state.value.copy(
            currentSpeedKmh = 0f,
            maxSpeedKmh = 0f,
            averageSpeedKmh = 0f,
            distanceKm = 0f,
            elapsedMs = 0L,
            startedAtEpochMs = null,
            routePoints = emptyList()
        )
    }

    fun refreshStatus() {
        val cur = _state.value
        if (!hasLocationPermission()) {
            _state.value = cur.copy(
                gpsStatus = TripGpsStatus.PERMISSION_REQUIRED,
                hasGpsFix = false,
                currentSpeedKmh = 0f
            )
            return
        }
        val lm = locationManager
        val hasGpsHardware = lm != null &&
            runCatching { lm.allProviders.contains(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        if (!hasGpsHardware) {
            _state.value = cur.copy(
                gpsStatus = TripGpsStatus.GPS_UNAVAILABLE,
                hasGpsFix = false,
                currentSpeedKmh = 0f
            )
            return
        }
        val gpsEnabled = runCatching { lm!!.isProviderEnabled(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        if (!gpsEnabled) {
            _state.value = cur.copy(
                gpsStatus = TripGpsStatus.GPS_DISABLED,
                hasGpsFix = false,
                currentSpeedKmh = 0f
            )
            return
        }
        if (cur.gpsStatus != TripGpsStatus.LIVE) {
            _state.value = cur.copy(gpsStatus = TripGpsStatus.SEARCHING)
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationUpdates(lm: LocationManager) {
        if (isRegistered) return
        runCatching {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                1000L,
                1f,
                locationListener,
                Looper.getMainLooper()
            )
            isRegistered = true
        }.onFailure {
            _state.value = _state.value.copy(gpsStatus = TripGpsStatus.GPS_UNAVAILABLE)
        }
    }

    private fun freezeElapsedSegment() {
        val start = activeSegmentStartElapsedMs ?: return
        accumulatedElapsedMs += (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L)
        activeSegmentStartElapsedMs = null
    }

    private fun processRealLocationFix(location: Location) {
        val cur = _state.value
        val speedKmh = if (location.hasSpeed()) {
            TripComputerMath.metersPerSecondToKmh(location.speed)
        } else {
            0f
        }
        val accuracy = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE
        val altitude = if (location.hasAltitude()) location.altitude else cur.altitudeMeters

        var updatedDistanceKm = cur.distanceKm
        var updatedMaxSpeed = cur.maxSpeedKmh
        var updatedStartedAt = cur.startedAtEpochMs
        var updatedRoutePoints = cur.routePoints

        if (cur.isTracking) {
            if (updatedStartedAt == null) {
                updatedStartedAt = System.currentTimeMillis()
            }
            val prev = lastFixLocation
            if (prev != null) {
                val segmentMeters = prev.distanceTo(location)
                if (TripComputerMath.shouldAccumulateSegment(segmentMeters, accuracy)) {
                    updatedDistanceKm += segmentMeters / 1000f
                }
            }
            if (accuracy <= TripComputerMath.MAX_TRUSTED_ACCURACY_METERS) {
                lastFixLocation = location
                val prevRouteLoc = lastRoutePointLocation
                val shouldAppendPoint = prevRouteLoc == null ||
                    prevRouteLoc.distanceTo(location) >= TripComputerMath.MIN_ROUTE_POINT_SPACING_METERS
                if (shouldAppendPoint) {
                    val point = JourneyRoutePoint(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        timestampEpochMs = if (location.time > 0L) location.time else System.currentTimeMillis(),
                        speedKmh = speedKmh,
                        altitudeMeters = if (location.hasAltitude()) location.altitude else null
                    )
                    val appended = updatedRoutePoints + point
                    updatedRoutePoints = if (appended.size > TripComputerMath.MAX_LIVE_ROUTE_POINTS) {
                        JourneyJournalMath.decimateRoutePoints(appended, TripComputerMath.MAX_LIVE_ROUTE_POINTS)
                    } else {
                        appended
                    }
                    lastRoutePointLocation = location
                }
            }
            if (speedKmh > updatedMaxSpeed) {
                updatedMaxSpeed = speedKmh
            }
        }

        val totalElapsed = accumulatedElapsedMs + (
            activeSegmentStartElapsedMs?.let { (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L) } ?: 0L
        )
        val avgSpeed = TripComputerMath.computeAverageSpeedKmh(updatedDistanceKm, totalElapsed)

        _state.value = cur.copy(
            gpsStatus = TripGpsStatus.LIVE,
            currentSpeedKmh = if (cur.isTracking) speedKmh else 0f,
            maxSpeedKmh = updatedMaxSpeed,
            averageSpeedKmh = avgSpeed,
            distanceKm = updatedDistanceKm,
            elapsedMs = totalElapsed,
            altitudeMeters = altitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            hasGpsFix = true,
            startedAtEpochMs = updatedStartedAt,
            routePoints = updatedRoutePoints
        )
    }
}
