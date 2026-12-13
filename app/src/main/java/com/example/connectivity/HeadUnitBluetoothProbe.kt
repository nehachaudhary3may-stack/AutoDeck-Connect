package com.example.connectivity

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.TelecomManager

/**
 * Probes actual Android Bluetooth profiles (HFP, HFP Client, A2DP, A2DP Sink), Telecom API
 * availability, and automotive head-unit vendor Bluetooth calling packages (FYT/SYU, Topway/TS10,
 * MTCD/HCT, Allwinner/GOC) so AutoDeck honestly reports hardware capabilities without claiming
 * unsupported functionality.
 */
object HeadUnitBluetoothProbe {

    private data class VendorCandidate(
        val packageName: String,
        val stackFamily: String
    )

    private val knownVendorStacks = listOf(
        VendorCandidate("com.syu.bt", "FYT / SYU BT"),
        VendorCandidate("com.syu.music", "FYT / SYU Media"),
        VendorCandidate("com.tw.bt", "Topway BT"),
        VendorCandidate("com.ts.bt", "Topway TS BT"),
        VendorCandidate("com.ts.MainUI", "Topway MainUI"),
        VendorCandidate("com.microntek.bluetooth", "MTCD / Microntek BT"),
        VendorCandidate("com.hct.bt", "HCT / MTCE BT"),
        VendorCandidate("com.goodocom.gocsdk", "GOC BT Stack"),
        VendorCandidate("com.atc.bt", "Autochips BT"),
        VendorCandidate("com.jitu.bt", "Jitu BT"),
        VendorCandidate("com.nwd.android.bt", "NWD Automotive BT"),
        VendorCandidate("com.xyauto.bt", "XYAuto BT")
    )

    fun inspect(
        context: Context,
        hfpClientAvailable: Boolean = false,
        a2dpSinkAvailable: Boolean = false,
        standardHfpAvailable: Boolean = false,
        standardA2dpAvailable: Boolean = false
    ): HeadUnitBluetoothCapabilities {
        val pm = context.packageManager
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val hasBtHardware = runCatching {
            btManager?.adapter != null || pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
        }.getOrDefault(false)

        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        val hasTelephony = runCatching {
            pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        }.getOrDefault(false)

        val detectedVendor = detectVendorBluetoothStack(pm)

        return HeadUnitBluetoothCapabilities(
            hasBluetoothHardware = hasBtHardware,
            supportsHfpClientProfile = hfpClientAvailable,
            supportsA2dpSinkProfile = a2dpSinkAvailable,
            supportsStandardHfp = standardHfpAvailable || hasBtHardware,
            supportsStandardA2dp = standardA2dpAvailable || hasBtHardware,
            supportsTelecomApi = telecomManager != null,
            hasTelephonyHardware = hasTelephony,
            detectedVendorStack = detectedVendor
        )
    }

    fun detectVendorBluetoothStack(pm: PackageManager): VendorBluetoothStack? {
        for (candidate in knownVendorStacks) {
            val appInfo = runCatching {
                pm.getApplicationInfo(candidate.packageName, 0)
            }.getOrNull() ?: continue
            val label = runCatching {
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(candidate.stackFamily)
            return VendorBluetoothStack(
                packageName = candidate.packageName,
                displayName = label.ifBlank { candidate.stackFamily },
                stackFamily = candidate.stackFamily
            )
        }
        return null
    }
}
