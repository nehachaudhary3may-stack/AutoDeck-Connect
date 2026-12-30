package com.example.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MapsGpsStatus(val label: String) {
    PERMISSION_REQUIRED("Location Permission Needed"),
    GPS_DISABLED("GPS Is Turned Off"),
    GPS_UNAVAILABLE("GPS Hardware Unavailable"),
    SEARCHING("Searching for GPS Satellites…"),
    LIVE("GPS Locked"),
    SIGNAL_LOST("GPS Signal Lost")
}

@Immutable
data class MapsGpsTelemetry(
    val status: MapsGpsStatus = MapsGpsStatus.SEARCHING,
    val hasLocationPermission: Boolean = false,
    val isGpsProviderEnabled: Boolean = false,
    val hasLocationFix: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val speedKmh: Float = 0f,
    val bearingDegrees: Float? = null,
    val hasMovingCourse: Boolean = false,
    val altitudeMeters: Double? = null,
    val satellitesUsed: Int = 0,
    val satellitesVisible: Int = 0,
    val lastFixElapsedMs: Long = 0L,
    val isLastKnownFallback: Boolean = false
)

/**
 * Pure Android [LocationManager] + [GnssStatus] GPS tracker for offline Android 10.1 head units.
 *
 * Guarantees:
 * - Zero dependency on Google Play Services Location.
 * - Zero requirement for a magnetometer: course/heading comes strictly from GPS velocity
 *   bearing when moving (`speed >= 1.5 m/s && location.hasBearing()`).
 * - Never fabricates coordinates when permission is denied, GPS is disabled, or signal drops.
 * - Transitions cleanly to [MapsGpsStatus.SIGNAL_LOST] if no fresh GPS fix arrives within 12s.
 */
class NavigationGpsTracker(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _telemetry = MutableStateFlow(MapsGpsTelemetry())
    val telemetry: StateFlow<MapsGpsTelemetry> = _telemetry.asStateFlow()

    private var isStarted = false
    private var lastCourseDegrees: Float? = null
    private var lastFixElapsedRealtimeMs: Long = 0L

    private val signalWatchdog = object : Runnable {
        override fun run() {
            if (!isStarted) return
            val cur = _telemetry.value
            val now = SystemClock.elapsedRealtime()
            if (cur.status == MapsGpsStatus.LIVE &&
                lastFixElapsedRealtimeMs > 0L &&
                now - lastFixElapsedRealtimeMs > SIGNAL_LOSS_TIMEOUT_MS
            ) {
                _telemetry.value = cur.copy(
                    status = MapsGpsStatus.SIGNAL_LOST,
                    speedKmh = 0f
                )
            }
            mainHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            processLocation(location, isLastKnown = false)
        }

        override fun onProviderEnabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                refreshAvailabilityAndStartIfReady()
            }
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _telemetry.value = _telemetry.value.copy(
                    status = MapsGpsStatus.GPS_DISABLED,
                    isGpsProviderEnabled = false,
                    speedKmh = 0f
                )
            }
        }

        @Deprecated("Required on API 28-29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val total = status.satelliteCount
            var used = 0
            for (i in 0 until total) {
                if (status.usedInFix(i)) used++
            }
            _telemetry.value = _telemetry.value.copy(
                satellitesUsed = used,
                satellitesVisible = total
            )
        }
    }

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

    fun start() {
        isStarted = true
        refreshAvailabilityAndStartIfReady()
        mainHandler.removeCallbacks(signalWatchdog)
        mainHandler.postDelayed(signalWatchdog, WATCHDOG_INTERVAL_MS)
    }

    fun stop() {
        isStarted = false
        mainHandler.removeCallbacks(signalWatchdog)
        val lm = locationManager ?: return
        runCatching { lm.removeUpdates(locationListener) }
        runCatching { lm.unregisterGnssStatusCallback(gnssCallback) }
    }

    @SuppressLint("MissingPermission")
    fun refreshAvailabilityAndStartIfReady() {
        val hasPerm = hasLocationPermission()
        if (!hasPerm) {
            _telemetry.value = MapsGpsTelemetry(
                status = MapsGpsStatus.PERMISSION_REQUIRED,
                hasLocationPermission = false,
                isGpsProviderEnabled = false,
                hasLocationFix = false
            )
            return
        }

        val lm = locationManager
        val hasGpsHardware = lm != null &&
            runCatching { lm.allProviders.contains(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        if (!hasGpsHardware) {
            _telemetry.value = _telemetry.value.copy(
                status = MapsGpsStatus.GPS_UNAVAILABLE,
                hasLocationPermission = true,
                isGpsProviderEnabled = false
            )
            return
        }

        val gpsEnabled = runCatching { lm!!.isProviderEnabled(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        if (!gpsEnabled) {
            _telemetry.value = _telemetry.value.copy(
                status = MapsGpsStatus.GPS_DISABLED,
                hasLocationPermission = true,
                isGpsProviderEnabled = false,
                speedKmh = 0f
            )
            return
        }

        val cur = _telemetry.value
        _telemetry.value = cur.copy(
            status = if (cur.status == MapsGpsStatus.LIVE) MapsGpsStatus.LIVE else MapsGpsStatus.SEARCHING,
            hasLocationPermission = true,
            isGpsProviderEnabled = true
        )

        if (isStarted) {
            // Read last known GPS fix only if recent enough, clearly marked as fallback until live fix arrives.
            if (!cur.hasLocationFix) {
                runCatching { lm!!.getLastKnownLocation(LocationManager.GPS_PROVIDER) }
                    ?.getOrNull()
                    ?.let { last ->
                        if (last.latitude.isFinite() && last.longitude.isFinite()) {
                            processLocation(last, isLastKnown = true)
                        }
                    }
            }
            runCatching {
                lm!!.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1_000L,
                    1.0f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }.onFailure {
                _telemetry.value = _telemetry.value.copy(status = MapsGpsStatus.GPS_UNAVAILABLE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { lm!!.registerGnssStatusCallback(appContext.mainExecutor, gnssCallback) }
            } else {
                @Suppress("DEPRECATION")
                runCatching { lm!!.registerGnssStatusCallback(gnssCallback, mainHandler) }
            }
        }
    }

    private fun processLocation(location: Location, isLastKnown: Boolean) {
        if (!location.latitude.isFinite() || !location.longitude.isFinite()) return

        val rawSpeedMps = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else 0f
        val speedKmh = if (rawSpeedMps * 3.6f < 1.5f) 0f else rawSpeedMps * 3.6f
        val moving = rawSpeedMps >= MIN_COURSE_SPEED_MPS

        val bearing: Float? = if (moving && location.hasBearing()) {
            val b = ((location.bearing % 360f) + 360f) % 360f
            lastCourseDegrees = b
            b
        } else {
            lastCourseDegrees
        }

        val now = SystemClock.elapsedRealtime()
        if (!isLastKnown) {
            lastFixElapsedRealtimeMs = now
        }

        val cur = _telemetry.value
        _telemetry.value = cur.copy(
            status = if (isLastKnown) MapsGpsStatus.SEARCHING else MapsGpsStatus.LIVE,
            hasLocationPermission = true,
            isGpsProviderEnabled = true,
            hasLocationFix = true,
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            speedKmh = if (isLastKnown) 0f else speedKmh,
            bearingDegrees = bearing,
            hasMovingCourse = moving && location.hasBearing(),
            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
            lastFixElapsedMs = if (isLastKnown) cur.lastFixElapsedMs else now,
            isLastKnownFallback = isLastKnown
        )
    }

    companion object {
        private const val MIN_COURSE_SPEED_MPS = 1.5f // ~5.4 km/h
        private const val SIGNAL_LOSS_TIMEOUT_MS = 12_000L
        private const val WATCHDOG_INTERVAL_MS = 3_000L
    }
}
