package com.example.emergency

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivityActionResult

/**
 * Inspects real Android 10+ (API 29+) telephony, SIM, network, SMS, location, and
 * Bluetooth HFP capabilities and dispatches calls through the existing
 * [com.example.connectivity.PhoneCallEngine] ONLY after explicit user confirmation.
 *
 * Guarantees:
 * - Demo/Test Mode NEVER invokes telephony, Telecom, or dialer intents.
 * - Never claims a call was placed when Android hands off to the system dialer (ACTION_DIAL).
 * - Reports missing SIM, unavailable network, denied permissions, or missing dialer honestly.
 */
object EmergencyCallHelper {

    fun inspectCapability(
        context: Context,
        bluetoothState: BluetoothConnectivityState
    ): EmergencyCallCapability {
        val hasHfp = bluetoothState.isHfpActive
        val phoneName = bluetoothState.connectedDevice?.name.orEmpty()
        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        val hasTelephony = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        }.getOrDefault(false)
        val hasDialer = runCatching {
            val probe = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", "112", null))
            probe.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
        val hasSmsHandler = runCatching {
            val smsProbe = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
            smsProbe.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
        val hasLocationPerm = hasLocationPermission(context)
        val simState = inspectSimState(context, hasTelephony)
        val isOnline = hasNetworkConnectivity(context)

        return EmergencyCallCapability(
            hasHfpConnection = hasHfp,
            connectedPhoneName = phoneName,
            hasCallPhonePermission = hasCallPermission,
            hasTelephonyHardware = hasTelephony,
            hasDialerHandler = hasDialer,
            simState = simState,
            hasNetworkConnectivity = isOnline,
            hasSmsHandler = hasSmsHandler,
            hasLocationPermission = hasLocationPerm
        )
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasNetworkConnectivity(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH))
        }.getOrDefault(false)
    }

    private fun inspectSimState(context: Context, hasTelephony: Boolean): EmergencySimState {
        if (!hasTelephony) return EmergencySimState.NO_CELLULAR
        return runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return EmergencySimState.UNKNOWN
            when (tm.simState) {
                TelephonyManager.SIM_STATE_READY -> EmergencySimState.READY
                TelephonyManager.SIM_STATE_ABSENT -> EmergencySimState.ABSENT
                else -> EmergencySimState.UNKNOWN
            }
        }.getOrDefault(EmergencySimState.UNKNOWN)
    }

    /**
     * Pure dispatcher accepting a [placeCallFn] lambda so JVM unit tests can verify every
     * Demo, Success, SystemHandoff, PermissionNeeded, and Unavailable path safely without
     * ever invoking real emergency services.
     */
    fun dispatchConfirmedCall(
        rawNumber: String,
        displayLabel: String,
        demoMode: Boolean,
        isEmergencySos: Boolean,
        capability: EmergencyCallCapability,
        placeCallFn: (number: String, displayName: String?) -> ConnectivityActionResult
    ): EmergencyCallOutcome {
        val cleaned = EmergencySanitizer.sanitizePhoneNumber(rawNumber)
        if (!EmergencySanitizer.isValidPhoneNumber(cleaned)) {
            return EmergencyCallOutcome.Unavailable(
                "Please configure a valid telephone number before calling."
            )
        }

        if (demoMode) {
            return EmergencyCallOutcome.DemoSimulated(
                number = cleaned,
                label = displayLabel
            )
        }

        if (!capability.canPlaceOrHandOffCall) {
            return EmergencyCallOutcome.Unavailable(
                "No connected Bluetooth phone or system dialer is available on this head unit. " +
                    "Pair a phone in Connectivity Centre or dial $cleaned directly on your mobile phone."
            )
        }

        val result = placeCallFn(cleaned, displayLabel.takeIf { it.isNotBlank() })
        return mapActionResult(result, cleaned, isEmergencySos, capability.simState)
    }

    fun mapActionResult(
        result: ConnectivityActionResult,
        cleanedNumber: String,
        isEmergencySos: Boolean,
        simState: EmergencySimState = EmergencySimState.UNKNOWN
    ): EmergencyCallOutcome = when (result) {
        is ConnectivityActionResult.Success -> EmergencyCallOutcome.CallInitiated(
            message = if (isEmergencySos) {
                val simNote = if (simState == EmergencySimState.ABSENT) {
                    " Note: No SIM card was detected on this head unit; confirm network status on your phone."
                } else {
                    ""
                }
                "Android accepted the emergency call request for $cleanedNumber. Confirm on your phone or head-unit screen.$simNote"
            } else {
                result.message
            },
            number = cleanedNumber
        )

        is ConnectivityActionResult.SystemHandoff -> EmergencyCallOutcome.DialerHandoff(
            message = buildString {
                append("Opened system dialer with $cleanedNumber. No call was placed automatically — press Call in the dialer to confirm.")
                if (simState == EmergencySimState.ABSENT) {
                    append(" No SIM card detected on this head unit.")
                }
            },
            number = cleanedNumber
        )

        is ConnectivityActionResult.PermissionNeeded -> EmergencyCallOutcome.PermissionRequired(
            rationale = result.rationale
        )

        is ConnectivityActionResult.Unavailable -> EmergencyCallOutcome.Unavailable(
            message = result.message
        )
    }
}
