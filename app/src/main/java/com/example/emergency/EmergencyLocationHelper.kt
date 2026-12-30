package com.example.emergency

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import com.example.data.VehicleProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * API 29-compatible real [LocationManager] helper for AutoDeck Emergency Location Sharing.
 *
 * Safety & Honesty Rules:
 * - Never invents coordinates or reports a stale fix as current.
 * - Marks fixes older than [MAX_FRESH_AGE_MS] as [EmergencyLocationStatus.STALE].
 * - Never sends SMS silently in the background; hands off via ACTION_SENDTO / ACTION_SEND
 *   only after explicit user confirmation.
 * - Demo Mode previews the share message without launching external apps.
 */
object EmergencyLocationHelper {

    const val MAX_FRESH_AGE_MS: Long = 5L * 60L * 1000L

    @SuppressLint("MissingPermission")
    fun inspectCurrentSnapshot(
        context: Context,
        nowEpochMs: Long = System.currentTimeMillis()
    ): EmergencyLocationSnapshot {
        val isOnline = EmergencyCallHelper.hasNetworkConnectivity(context)
        if (!EmergencyCallHelper.hasLocationPermission(context)) {
            return EmergencyLocationSnapshot(
                status = EmergencyLocationStatus.PERMISSION_REQUIRED,
                isOnline = isOnline,
                statusDetail = "Location permission is not granted. Grant Location access to read current GPS coordinates."
            )
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return EmergencyLocationSnapshot(
                status = EmergencyLocationStatus.UNAVAILABLE,
                isOnline = isOnline,
                statusDetail = "Location service is unavailable on this device."
            )

        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val networkEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

        val bestLocation = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        if (bestLocation == null) {
            return if (!gpsEnabled && !networkEnabled) {
                EmergencyLocationSnapshot(
                    status = EmergencyLocationStatus.LOCATION_DISABLED,
                    isOnline = isOnline,
                    statusDetail = "Location / GPS is turned off in system settings. Enable Location to acquire coordinates."
                )
            } else {
                EmergencyLocationSnapshot(
                    status = EmergencyLocationStatus.UNAVAILABLE,
                    isOnline = isOnline,
                    statusDetail = "No recent GPS fix available yet. Tap Refresh GPS to request a fresh fix."
                )
            }
        }

        return classifyLocation(
            latitude = bestLocation.latitude,
            longitude = bestLocation.longitude,
            accuracyMeters = bestLocation.accuracy.takeIf { bestLocation.hasAccuracy() },
            provider = bestLocation.provider.orEmpty(),
            fixTimestampMs = bestLocation.time,
            nowEpochMs = nowEpochMs,
            isOnline = isOnline
        )
    }

    /**
     * Pure classifier allowing unit tests to verify fresh vs. stale location logic deterministically.
     */
    fun classifyLocation(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        provider: String,
        fixTimestampMs: Long,
        nowEpochMs: Long,
        isOnline: Boolean
    ): EmergencyLocationSnapshot {
        val ageMs = (nowEpochMs - fixTimestampMs).coerceAtLeast(0L)
        val isFresh = fixTimestampMs > 0L && ageMs <= MAX_FRESH_AGE_MS
        val status = if (isFresh) EmergencyLocationStatus.FRESH else EmergencyLocationStatus.STALE
        val ageMinutes = (ageMs / 60_000L).toInt()
        val providerLabel = provider.ifBlank { "gps" }.uppercase(Locale.US)
        val detail = if (isFresh) {
            "Current fix via $providerLabel" +
                (accuracyMeters?.let { " (±${it.toInt()} m)" }.orEmpty())
        } else {
            "Last known fix is outdated (${ageMinutes}m old via $providerLabel) — not treated as current location"
        }
        return EmergencyLocationSnapshot(
            status = status,
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            provider = providerLabel,
            fixTimestampMs = fixTimestampMs,
            isOnline = isOnline,
            statusDetail = detail
        )
    }

    /**
     * API 29-safe one-shot location request using [LocationManager.requestLocationUpdates].
     * Returns a cancel lambda that callers should invoke when disposing the screen.
     */
    @SuppressLint("MissingPermission")
    fun requestSingleFix(
        context: Context,
        onResult: (EmergencyLocationSnapshot) -> Unit
    ): () -> Unit {
        val isOnline = EmergencyCallHelper.hasNetworkConnectivity(context)
        if (!EmergencyCallHelper.hasLocationPermission(context)) {
            onResult(
                EmergencyLocationSnapshot(
                    status = EmergencyLocationStatus.PERMISSION_REQUIRED,
                    isOnline = isOnline,
                    statusDetail = "Location permission is required to request a GPS fix."
                )
            )
            return {}
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            onResult(
                EmergencyLocationSnapshot(
                    status = EmergencyLocationStatus.UNAVAILABLE,
                    isOnline = isOnline,
                    statusDetail = "Location service is unavailable on this device."
                )
            )
            return {}
        }

        val provider = when {
            runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            else -> null
        }

        if (provider == null) {
            onResult(
                EmergencyLocationSnapshot(
                    status = EmergencyLocationStatus.LOCATION_DISABLED,
                    isOnline = isOnline,
                    statusDetail = "GPS and Network location providers are turned off in system settings."
                )
            )
            return {}
        }

        var completed = false
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (completed) return
                completed = true
                runCatching { lm.removeUpdates(this) }
                onResult(
                    classifyLocation(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() },
                        provider = location.provider.orEmpty(),
                        fixTimestampMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
                        nowEpochMs = System.currentTimeMillis(),
                        isOnline = EmergencyCallHelper.hasNetworkConnectivity(context)
                    )
                )
            }

            @Deprecated("Required for API 29 compatibility")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) {
                if (completed) return
                completed = true
                runCatching { lm.removeUpdates(this) }
                onResult(
                    EmergencyLocationSnapshot(
                        status = EmergencyLocationStatus.LOCATION_DISABLED,
                        isOnline = EmergencyCallHelper.hasNetworkConnectivity(context),
                        statusDetail = "Location provider was disabled before a fix was obtained."
                    )
                )
            }
        }

        val started = runCatching {
            lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            true
        }.getOrDefault(false)

        if (!started) {
            onResult(
                EmergencyLocationSnapshot(
                    status = EmergencyLocationStatus.UNAVAILABLE,
                    isOnline = isOnline,
                    statusDetail = "Unable to start GPS listener on this head unit."
                )
            )
            return {}
        }

        return {
            completed = true
            runCatching { lm.removeUpdates(listener) }
        }
    }

    /**
     * Builds an honest share message. Coordinates are included ONLY when [snapshot.hasFreshCoordinates].
     * Never fabricates or presents stale coordinates as current.
     */
    fun formatShareMessage(
        snapshot: EmergencyLocationSnapshot,
        vehicleProfile: VehicleProfile,
        config: EmergencyConfig
    ): String {
        val parts = mutableListOf<String>()
        parts += "AutoDeck Emergency Assistance Request"

        val vehicleLine = listOfNotNull(
            vehicleProfile.displayVehicleTitle.takeIf { it.isNotBlank() && it != "Vehicle Profile" },
            vehicleProfile.registrationNumber.takeIf { it.isNotBlank() }
        ).joinToString(" | ")
        if (vehicleLine.isNotBlank()) {
            parts += "Vehicle: $vehicleLine"
        }
        if (vehicleProfile.driverName.isNotBlank()) {
            parts += "Driver: ${vehicleProfile.driverName}"
        }
        if (config.bloodGroup.isNotBlank()) {
            parts += "Blood Group: ${config.bloodGroup}"
        }

        if (snapshot.hasFreshCoordinates) {
            val lat = snapshot.latitude!!
            val lon = snapshot.longitude!!
            val formattedCoords = String.format(Locale.US, "%.6f, %.6f", lat, lon)
            val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)
            val timeStr = if (snapshot.fixTimestampMs > 0L) {
                SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(snapshot.fixTimestampMs))
            } else {
                ""
            }
            parts += "Current GPS Location: $formattedCoords" +
                (snapshot.accuracyMeters?.let { " (±${it.toInt()} m)" }.orEmpty()) +
                (timeStr.takeIf { it.isNotBlank() }?.let { " at $it" }.orEmpty())
            parts += "Map Link: $mapsUrl"
        } else {
            parts += "Current GPS Location: UNAVAILABLE (${snapshot.statusDetail})"
        }

        if (!snapshot.isOnline) {
            parts += "Note: Device reports offline / no internet connectivity."
        }
        return parts.joinToString("\n")
    }

    /**
     * Hands off the formatted emergency location message via SMS (`ACTION_SENDTO`) or system share sheet
     * (`ACTION_SEND`). NEVER claims the message was sent automatically.
     */
    fun dispatchLocationShare(
        context: Context,
        recipient: EmergencyContact?,
        message: String,
        demoMode: Boolean
    ): EmergencyShareOutcome {
        val recipientLabel = recipient?.let { "${it.name} (${it.phoneNumber})" } ?: "System Share Sheet"
        if (demoMode) {
            return EmergencyShareOutcome.DemoPreviewed(
                recipientLabel = recipientLabel,
                previewText = message
            )
        }

        return if (recipient != null) {
            val cleaned = EmergencySanitizer.sanitizePhoneNumber(recipient.phoneNumber)
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (smsIntent.resolveActivity(context.packageManager) != null) {
                runCatching { context.startActivity(smsIntent) }
                    .fold(
                        onSuccess = {
                            EmergencyShareOutcome.HandoffOpened(
                                "Opened messaging app for $recipientLabel. No message was sent automatically — review and tap Send."
                            )
                        },
                        onFailure = {
                            EmergencyShareOutcome.Unavailable(
                                "Android blocked opening the messaging app for $recipientLabel. Copy or share manually from your phone."
                            )
                        }
                    )
            } else {
                openSystemShareSheet(context, message)
            }
        } else {
            openSystemShareSheet(context, message)
        }
    }

    private fun openSystemShareSheet(context: Context, message: String): EmergencyShareOutcome {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "AutoDeck Emergency Location")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        return if (shareIntent.resolveActivity(context.packageManager) != null) {
            val chooser = Intent.createChooser(shareIntent, "Share Emergency Location").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(chooser) }
                .fold(
                    onSuccess = {
                        EmergencyShareOutcome.HandoffOpened(
                            "Opened Android share sheet. No message was sent automatically — choose an app and confirm sending."
                        )
                    },
                    onFailure = {
                        EmergencyShareOutcome.Unavailable(
                            "Unable to launch the Android share sheet on this head unit."
                        )
                    }
                )
        } else {
            EmergencyShareOutcome.Unavailable(
                "No messaging or sharing app is installed on this head unit. Pair your phone to share location manually."
            )
        }
    }
}
