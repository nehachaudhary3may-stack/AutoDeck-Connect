package com.example.video

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.trip.TripComputerMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Live vehicle motion guard for the AutoDeck Video Player.
 *
 * Uses real Android [LocationManager.GPS_PROVIDER] speed telemetry when location permission is
 * granted (never simulates speeds) and enforces hysteresis to immediately pause and restrict
 * video playback while the vehicle is moving (>= 5.0 km/h) until stationary (< 2.0 km/h).
 */
class DrivingMotionGuard(private val context: Context) {

    private val locationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _state = MutableStateFlow(DrivingSafetyState())
    val state: StateFlow<DrivingSafetyState> = _state.asStateFlow()

    private var isListening = false

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) {
            refreshProviderState()
        }

        override fun onProviderDisabled(provider: String) {
            _state.value = _state.value.copy(
                isGpsProviderEnabled = false,
                hasGpsSpeedLock = false
            )
        }
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun confirmVehicleParked() {
        if (!_state.value.isVehicleMoving) {
            _state.value = _state.value.copy(isParkedConfirmed = true)
        }
    }

    @SuppressLint("MissingPermission")
    fun startMonitoring() {
        refreshProviderState()
        if (!hasLocationPermission()) return
        val lm = locationManager ?: return
        val hasGps = runCatching { lm.allProviders.contains(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        if (!hasGps || isListening) return

        val enabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }
            .getOrDefault(false)
        if (!enabled) return

        runCatching {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                GPS_POLL_INTERVAL_MS,
                0f,
                gpsListener,
                Looper.getMainLooper()
            )
            isListening = true
        }
    }

    fun stopMonitoring() {
        val lm = locationManager
        if (isListening && lm != null) {
            runCatching { lm.removeUpdates(gpsListener) }
        }
        isListening = false
    }

    private fun refreshProviderState() {
        val hasPerm = hasLocationPermission()
        val lm = locationManager
        val gpsEnabled = if (lm != null) {
            runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        } else {
            false
        }
        _state.value = _state.value.copy(
            hasLocationPermission = hasPerm,
            isGpsProviderEnabled = gpsEnabled
        )
    }

    private fun handleLocation(location: Location) {
        val rawSpeedKmh = if (location.hasSpeed()) {
            TripComputerMath.metersPerSecondToKmh(location.speed)
        } else {
            0f
        }
        val current = _state.value
        val nowMoving = evaluateMotionLock(
            currentlyMoving = current.isVehicleMoving,
            speedKmh = rawSpeedKmh
        )
        _state.value = current.copy(
            isVehicleMoving = nowMoving,
            speedKmh = rawSpeedKmh,
            hasGpsSpeedLock = true,
            hasLocationPermission = true,
            isGpsProviderEnabled = true,
            // Require fresh parked confirmation if vehicle moves and later loses GPS
            isParkedConfirmed = if (nowMoving) false else current.isParkedConfirmed
        )
    }

    companion object {
        const val DRIVING_LOCK_SPEED_KMH = 5.0f
        const val PARKED_UNLOCK_SPEED_KMH = 2.0f
        private const val GPS_POLL_INTERVAL_MS = 1_000L

        /**
         * Hysteresis motion-lock evaluation:
         * - Locks video playback as soon as vehicle reaches >= 5.0 km/h.
         * - Remains locked until vehicle slows below 2.0 km/h (prevents flicker in traffic).
         */
        fun evaluateMotionLock(currentlyMoving: Boolean, speedKmh: Float): Boolean {
            if (!speedKmh.isFinite() || speedKmh < 0f) return currentlyMoving
            return if (currentlyMoving) {
                speedKmh >= PARKED_UNLOCK_SPEED_KMH
            } else {
                speedKmh >= DRIVING_LOCK_SPEED_KMH
            }
        }
    }
}
