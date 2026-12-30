package com.example.wearables

import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.os.ParcelUuid
import java.util.UUID

/**
 * High-level wearable classification used for honest compatibility messaging.
 * Note: Android Bluetooth class and name signals cannot guarantee full smartwatch management.
 */
enum class WearableCategory(val label: String) {
    SMARTWATCH("Smartwatch"),
    FITNESS_BAND("Fitness Band"),
    WEARABLE_ACCESSORY("Wearable Accessory"),
    WEARABLE_AUDIO("Wearable Audio"),
    POSSIBLE_WEARABLE("Possible Wearable")
}

/**
 * Honest compatibility tiers exposed by AutoDeck Wearable Manager.
 * AutoDeck intentionally avoids claiming universal smartwatch support.
 */
enum class WearableCompatibilityLevel(val label: String) {
    SUPPORTED_BASIC("Basic BT Info"),
    LIMITED_COMPANION_REQUIRED("Companion App Required"),
    INFO_ONLY("Discovery / Info Only"),
    UNAVAILABLE("Limited / Proprietary")
}

enum class WearableBondStatus(val label: String) {
    NONE("Not paired"),
    BONDING("Pairing…"),
    BONDED("Paired")
}

enum class WearableTransportType(val label: String) {
    CLASSIC("Bluetooth Classic"),
    LE("Bluetooth LE"),
    DUAL("Dual (Classic + LE)"),
    UNKNOWN("Unknown")
}

/**
 * Real Bluetooth device information observed for a detected or paired wearable.
 * [batteryPercent] MUST remain null unless Android or the device exposes a valid 0..100 value.
 */
data class WearableDeviceInfo(
    val address: String,
    val name: String,
    val category: WearableCategory,
    val bondStatus: WearableBondStatus = WearableBondStatus.NONE,
    val isConnected: Boolean = false,
    val isDiscoveredOnly: Boolean = false,
    val batteryPercent: Int? = null,
    val rssi: Short? = null,
    val bluetoothClassLabel: String = "Unspecified",
    val transportType: WearableTransportType = WearableTransportType.UNKNOWN,
    val supportedProfiles: List<String> = emptyList(),
    val supportsConnectDisconnect: Boolean = false,
    val compatibilityLevel: WearableCompatibilityLevel = WearableCompatibilityLevel.LIMITED_COMPANION_REQUIRED,
    val compatibilitySummary: String = "",
    val detectionBasis: String = "",
    val matchedCompanionPackage: String? = null
) {
    val displayName: String
        get() = name.ifBlank { address }

    val exposedBatteryPercent: Int?
        get() = batteryPercent?.takeIf { it in 0..100 }

    val batteryStatusText: String
        get() = exposedBatteryPercent?.let { "$it%" } ?: "Not exposed by device"
}

/**
 * Metadata describing a known wearable companion application.
 * Installed state is queried strictly from launcher-visible packages without QUERY_ALL_PACKAGES.
 */
data class CompanionAppInfo(
    val packageName: String,
    val defaultLabel: String,
    val resolvedLabel: String = defaultLabel,
    val brandHint: String,
    val purposeNote: String,
    val isInstalled: Boolean = false
)

data class WearableEnvironmentState(
    val isBluetoothSupported: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val adapterName: String = "",
    val hasConnectPermission: Boolean = false,
    val hasScanPermission: Boolean = false,
    val isScanning: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val notificationIntegrationEnabled: Boolean = false,
    val lastRefreshedAtMs: Long = 0L
) {
    val canQueryPairedDevices: Boolean
        get() = isBluetoothSupported && isBluetoothEnabled && hasConnectPermission

    val canScanNearby: Boolean
        get() = canQueryPairedDevices && hasScanPermission

    val isNotificationIntegrationActive: Boolean
        get() = hasNotificationAccess && notificationIntegrationEnabled
}

data class WearableManagerUiState(
    val environment: WearableEnvironmentState = WearableEnvironmentState(),
    val pairedWearables: List<WearableDeviceInfo> = emptyList(),
    val discoveredWearables: List<WearableDeviceInfo> = emptyList(),
    val companionApps: List<CompanionAppInfo> = emptyList(),
    val selectedDeviceAddress: String? = null,
    val nonWearablePairedCount: Int = 0,
    val statusMessage: String? = null,
    val isErrorNotice: Boolean = false,
    val isLoading: Boolean = false
) {
    val allWearables: List<WearableDeviceInfo>
        get() = (pairedWearables + discoveredWearables).distinctBy { it.address }

    val connectedWearablesCount: Int
        get() = pairedWearables.count { it.isConnected }

    val selectedDevice: WearableDeviceInfo?
        get() {
            val all = allWearables
            if (all.isEmpty()) return null
            return selectedDeviceAddress?.let { addr -> all.firstOrNull { it.address == addr } }
                ?: all.firstOrNull { it.isConnected }
                ?: all.first()
        }

    val installedCompanionApps: List<CompanionAppInfo>
        get() = companionApps.filter { it.isInstalled }
}

/**
 * Pure classification result returned by [WearableCompatibilityClassifier].
 */
data class WearableClassification(
    val isWearableCandidate: Boolean,
    val category: WearableCategory,
    val bluetoothClassLabel: String,
    val compatibilityLevel: WearableCompatibilityLevel,
    val compatibilitySummary: String,
    val detectionBasis: String,
    val matchedCompanionPackage: String?
)

/**
 * Curated list of real wearable companion applications on Android.
 * Notice: Apple Watch is intentionally NOT listed as an Android companion app because watchOS
 * requires an iPhone and cannot be managed directly by an Android car head unit.
 */
object CompanionAppCatalog {
    val entries: List<CompanionAppInfo> = listOf(
        CompanionAppInfo(
            packageName = "com.google.android.wearable.app",
            defaultLabel = "Wear OS by Google",
            brandHint = "Wear OS / Fossil / Mobvoi",
            purposeNote = "Phone companion required for initial setup, tiles, and watch sync."
        ),
        CompanionAppInfo(
            packageName = "com.google.android.apps.wear.companion",
            defaultLabel = "Google Pixel Watch",
            brandHint = "Pixel Watch",
            purposeNote = "Proprietary setup and health/notification management on Android phones."
        ),
        CompanionAppInfo(
            packageName = "com.samsung.android.app.watchmanager",
            defaultLabel = "Galaxy Wearable",
            brandHint = "Samsung Galaxy Watch / Fit",
            purposeNote = "Required by Samsung watches for pairing, watch faces, and notifications."
        ),
        CompanionAppInfo(
            packageName = "com.garmin.android.apps.connectmobile",
            defaultLabel = "Garmin Connect",
            brandHint = "Garmin",
            purposeNote = "Handles proprietary Garmin sync, firmware, and activity data."
        ),
        CompanionAppInfo(
            packageName = "com.huami.watch.hmwatchmanager",
            defaultLabel = "Zepp",
            brandHint = "Amazfit / Zepp",
            purposeNote = "Manages Amazfit watches and bands over vendor BLE protocols."
        ),
        CompanionAppInfo(
            packageName = "com.fitbit.FitbitMobile",
            defaultLabel = "Fitbit",
            brandHint = "Fitbit",
            purposeNote = "Required for Fitbit tracker setup, sync, and battery alerts."
        ),
        CompanionAppInfo(
            packageName = "com.xiaomi.wearable",
            defaultLabel = "Mi Fitness",
            brandHint = "Xiaomi Watch / Smart Band",
            purposeNote = "Manages Xiaomi wearables via proprietary companion services."
        ),
        CompanionAppInfo(
            packageName = "com.huawei.health",
            defaultLabel = "Huawei Health",
            brandHint = "Huawei Watch / Band",
            purposeNote = "Required for Huawei watch sync and notification forwarding."
        ),
        CompanionAppInfo(
            packageName = "com.oneplus.health.international",
            defaultLabel = "OHealth / HeyTap",
            brandHint = "OnePlus / OPPO Watch",
            purposeNote = "Companion app for supported OnePlus and OPPO wearables."
        ),
        CompanionAppInfo(
            packageName = "com.noisefit",
            defaultLabel = "NoiseFit",
            brandHint = "Noise",
            purposeNote = "Vendor companion app for Noise smartwatches and fitness bands."
        ),
        CompanionAppInfo(
            packageName = "com.boat.crest",
            defaultLabel = "boAt Crest",
            brandHint = "boAt",
            purposeNote = "Vendor companion app for boAt smartwatches."
        )
    )

    const val APPLE_WATCH_HONESTY_NOTE: String =
        "Apple Watch (watchOS) requires an iPhone and proprietary Apple pairing. It cannot be directly managed by an Android car head unit."
}

/**
 * Pure, deterministic Bluetooth wearable detector and compatibility assessor.
 * Never claims universal compatibility and explicitly flags heuristic vs class-based detection.
 */
object WearableCompatibilityClassifier {

    private val UUID_PROFILE_LABELS: Map<UUID, String> = mapOf(
        UUID.fromString("0000110B-0000-1000-8000-00805F9B34FB") to "A2DP Audio Sink",
        UUID.fromString("0000110A-0000-1000-8000-00805F9B34FB") to "A2DP Audio Source",
        UUID.fromString("0000110C-0000-1000-8000-00805F9B34FB") to "AVRCP Target",
        UUID.fromString("0000110E-0000-1000-8000-00805F9B34FB") to "AVRCP Controller",
        UUID.fromString("0000111E-0000-1000-8000-00805F9B34FB") to "Hands-Free (HFP)",
        UUID.fromString("00001108-0000-1000-8000-00805F9B34FB") to "Headset (HSP)",
        UUID.fromString("00001124-0000-1000-8000-00805F9B34FB") to "HID Input",
        UUID.fromString("00001115-0000-1000-8000-00805F9B34FB") to "PAN Networking",
        UUID.fromString("00001116-0000-1000-8000-00805F9B34FB") to "PAN NAP",
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB") to "Serial Port (SPP)",
        UUID.fromString("00001800-0000-1000-8000-00805F9B34FB") to "BLE Generic Access",
        UUID.fromString("00001801-0000-1000-8000-00805F9B34FB") to "BLE Generic Attribute",
        UUID.fromString("0000180A-0000-1000-8000-00805F9B34FB") to "BLE Device Info",
        UUID.fromString("0000180F-0000-1000-8000-00805F9B34FB") to "BLE Battery Service",
        UUID.fromString("0000180D-0000-1000-8000-00805F9B34FB") to "BLE Heart Rate",
        UUID.fromString("00001812-0000-1000-8000-00805F9B34FB") to "BLE HID",
        UUID.fromString("00001811-0000-1000-8000-00805F9B34FB") to "BLE Alert Notification"
    )

    private val WATCH_KEYWORDS = listOf(
        "watch", "wear os", "wearos", "galaxy watch", "pixel watch", "apple watch",
        "garmin", "forerunner", "fenix", "venu", "amazfit", "bip", "gtr", "gts",
        "huawei watch", "gt 2", "gt 3", "gt 4", "ticwatch", "fossil", "suunto",
        "polar", "coros", "oneplus watch", "colorfit", "noisefit", "boat wave",
        "fire-boltt", "fireboltt", "smartwatch"
    )

    private val BAND_KEYWORDS = listOf(
        "band", "fitbit", "mi band", "smart band", "galaxy fit", "inspire",
        "charge ", "versa", "whoop", "vivosmart", "tracker", "fitness", "ring"
    )

    private val ACCESSORY_KEYWORDS = listOf(
        "glasses", "ray-ban", "meta ", "helmet", "sena", "cardo", "pager"
    )

    /**
     * Classifies a Bluetooth device using standard Android class constants and explicit name
     * heuristics (always disclosed via [WearableClassification.detectionBasis]).
     */
    fun classify(
        deviceName: String?,
        majorDeviceClass: Int?,
        deviceClass: Int?,
        profileLabels: List<String> = emptyList()
    ): WearableClassification {
        val cleanName = deviceName.orEmpty().trim()
        val lower = cleanName.lowercase()
        val classLabel = describeBluetoothClass(majorDeviceClass, deviceClass)

        // Exclude obvious phones and car stereos even if names contain words like "watch"
        if (majorDeviceClass == BluetoothClass.Device.Major.PHONE) {
            return WearableClassification(
                isWearableCandidate = false,
                category = WearableCategory.POSSIBLE_WEARABLE,
                bluetoothClassLabel = classLabel,
                compatibilityLevel = WearableCompatibilityLevel.INFO_ONLY,
                compatibilitySummary = "Detected as a phone, not a wearable.",
                detectionBasis = "Bluetooth Major Class: Phone",
                matchedCompanionPackage = null
            )
        }

        if (deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO) {
            return WearableClassification(
                isWearableCandidate = false,
                category = WearableCategory.POSSIBLE_WEARABLE,
                bluetoothClassLabel = classLabel,
                compatibilityLevel = WearableCompatibilityLevel.INFO_ONLY,
                compatibilitySummary = "Detected as a car audio system.",
                detectionBasis = "Bluetooth Class: Car Audio",
                matchedCompanionPackage = null
            )
        }

        val matchedPackage = matchCompanionPackage(lower)

        // 1. Authoritative Bluetooth Wearable Major Class
        if (majorDeviceClass == BluetoothClass.Device.Major.WEARABLE) {
            val category = when (deviceClass) {
                BluetoothClass.Device.WEARABLE_WRIST_WATCH -> WearableCategory.SMARTWATCH
                BluetoothClass.Device.WEARABLE_GLASSES,
                BluetoothClass.Device.WEARABLE_HELMET,
                BluetoothClass.Device.WEARABLE_JACKET,
                BluetoothClass.Device.WEARABLE_PAGER -> WearableCategory.WEARABLE_ACCESSORY
                else -> if (BAND_KEYWORDS.any { it in lower }) WearableCategory.FITNESS_BAND
                else WearableCategory.SMARTWATCH
            }
            return buildWearableResult(
                category = category,
                lowerName = lower,
                classLabel = classLabel,
                profileLabels = profileLabels,
                detectionBasis = "Bluetooth Major Class: Wearable",
                matchedPackage = matchedPackage
            )
        }

        // 2. Heuristic match on wearable names (clearly labeled as heuristic)
        val isWatchName = WATCH_KEYWORDS.any { it in lower }
        val isBandName = BAND_KEYWORDS.any { it in lower }
        val isAccessoryName = ACCESSORY_KEYWORDS.any { it in lower }

        if (isWatchName || isBandName || isAccessoryName) {
            val category = when {
                isBandName && !isWatchName -> WearableCategory.FITNESS_BAND
                isAccessoryName && !isWatchName -> {
                    if (majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO) {
                        WearableCategory.WEARABLE_AUDIO
                    } else {
                        WearableCategory.WEARABLE_ACCESSORY
                    }
                }
                else -> WearableCategory.SMARTWATCH
            }
            return buildWearableResult(
                category = category,
                lowerName = lower,
                classLabel = classLabel,
                profileLabels = profileLabels,
                detectionBasis = "Device name heuristic (verify in Bluetooth Settings)",
                matchedPackage = matchedPackage
            )
        }

        // 3. Wearable audio devices explicitly advertising Heart Rate / Alert Notification BLE profiles
        val hasHealthOrAlertProfile = profileLabels.any {
            it == "BLE Heart Rate" || it == "BLE Alert Notification"
        }
        if (hasHealthOrAlertProfile) {
            return buildWearableResult(
                category = WearableCategory.POSSIBLE_WEARABLE,
                lowerName = lower,
                classLabel = classLabel,
                profileLabels = profileLabels,
                detectionBasis = "BLE wearable profile advertised",
                matchedPackage = matchedPackage
            )
        }

        return WearableClassification(
            isWearableCandidate = false,
            category = WearableCategory.POSSIBLE_WEARABLE,
            bluetoothClassLabel = classLabel,
            compatibilityLevel = WearableCompatibilityLevel.INFO_ONLY,
            compatibilitySummary = "Not identified as a wearable device.",
            detectionBasis = "No wearable class or identifier reported",
            matchedCompanionPackage = null
        )
    }

    private fun buildWearableResult(
        category: WearableCategory,
        lowerName: String,
        classLabel: String,
        profileLabels: List<String>,
        detectionBasis: String,
        matchedPackage: String?
    ): WearableClassification {
        val isAppleWatch = "apple watch" in lowerName || "watchos" in lowerName
        val hasStandardAudioOrCall = profileLabels.any {
            it.startsWith("A2DP") || it.startsWith("Hands-Free") || it.startsWith("Headset")
        }

        val (level, summary) = when {
            isAppleWatch -> WearableCompatibilityLevel.UNAVAILABLE to
                CompanionAppCatalog.APPLE_WATCH_HONESTY_NOTE

            matchedPackage != null -> WearableCompatibilityLevel.LIMITED_COMPANION_REQUIRED to
                "Basic Bluetooth discovery only. Full sync, watch faces, and battery telemetry typically require its proprietary phone companion app."

            category == WearableCategory.SMARTWATCH || category == WearableCategory.FITNESS_BAND ->
                WearableCompatibilityLevel.LIMITED_COMPANION_REQUIRED to
                    "AutoDeck shows only Bluetooth details exposed by Android. Most smartwatches and bands require a proprietary phone companion app."

            hasStandardAudioOrCall -> WearableCompatibilityLevel.SUPPORTED_BASIC to
                "Standard Bluetooth audio/hands-free profile detected. Connect/disconnect depends on head-unit OS restrictions."

            else -> WearableCompatibilityLevel.INFO_ONLY to
                "Discovery and status only. Advanced wearable control is not guaranteed on an Android head unit."
        }

        return WearableClassification(
            isWearableCandidate = true,
            category = category,
            bluetoothClassLabel = classLabel,
            compatibilityLevel = level,
            compatibilitySummary = summary,
            detectionBasis = detectionBasis,
            matchedCompanionPackage = if (isAppleWatch) null else matchedPackage
        )
    }

    fun matchCompanionPackage(lowerDeviceName: String): String? = when {
        "pixel watch" in lowerDeviceName -> "com.google.android.apps.wear.companion"
        "galaxy watch" in lowerDeviceName || "galaxy fit" in lowerDeviceName || "gear s" in lowerDeviceName ->
            "com.samsung.android.app.watchmanager"
        "garmin" in lowerDeviceName || "forerunner" in lowerDeviceName || "fenix" in lowerDeviceName || "venu" in lowerDeviceName ->
            "com.garmin.android.apps.connectmobile"
        "amazfit" in lowerDeviceName || "zepp" in lowerDeviceName -> "com.huami.watch.hmwatchmanager"
        "fitbit" in lowerDeviceName || "inspire" in lowerDeviceName || "versa" in lowerDeviceName ->
            "com.fitbit.FitbitMobile"
        "mi band" in lowerDeviceName || "xiaomi" in lowerDeviceName || "redmi watch" in lowerDeviceName ->
            "com.xiaomi.wearable"
        "huawei" in lowerDeviceName || "honor band" in lowerDeviceName -> "com.huawei.health"
        "oneplus watch" in lowerDeviceName || "oppo watch" in lowerDeviceName ->
            "com.oneplus.health.international"
        "noisefit" in lowerDeviceName || "colorfit" in lowerDeviceName || "noise " in lowerDeviceName ->
            "com.noisefit"
        "boat " in lowerDeviceName -> "com.boat.crest"
        "wear os" in lowerDeviceName || "ticwatch" in lowerDeviceName || "fossil" in lowerDeviceName ->
            "com.google.android.wearable.app"
        else -> null
    }

    fun describeBluetoothClass(majorDeviceClass: Int?, deviceClass: Int?): String {
        if (majorDeviceClass == null) return "Unspecified"
        return when (majorDeviceClass) {
            BluetoothClass.Device.Major.WEARABLE -> when (deviceClass) {
                BluetoothClass.Device.WEARABLE_WRIST_WATCH -> "Wearable • Wrist Watch"
                BluetoothClass.Device.WEARABLE_GLASSES -> "Wearable • Glasses"
                BluetoothClass.Device.WEARABLE_HELMET -> "Wearable • Helmet"
                BluetoothClass.Device.WEARABLE_JACKET -> "Wearable • Jacket"
                BluetoothClass.Device.WEARABLE_PAGER -> "Wearable • Pager"
                else -> "Wearable • General"
            }
            BluetoothClass.Device.Major.AUDIO_VIDEO -> when (deviceClass) {
                BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET -> "Audio • Wearable Headset"
                BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES -> "Audio • Headphones"
                BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE -> "Audio • Hands-Free"
                BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO -> "Audio • Car Stereo"
                else -> "Audio / Video"
            }
            BluetoothClass.Device.Major.PHONE -> "Phone"
            BluetoothClass.Device.Major.COMPUTER -> "Computer"
            BluetoothClass.Device.Major.PERIPHERAL -> "Peripheral"
            BluetoothClass.Device.Major.HEALTH -> "Health Device"
            BluetoothClass.Device.Major.UNCATEGORIZED -> "Uncategorized"
            else -> "Other ($majorDeviceClass)"
        }
    }

    fun describeTransportType(deviceType: Int?): WearableTransportType = when (deviceType) {
        BluetoothDevice.DEVICE_TYPE_CLASSIC -> WearableTransportType.CLASSIC
        BluetoothDevice.DEVICE_TYPE_LE -> WearableTransportType.LE
        BluetoothDevice.DEVICE_TYPE_DUAL -> WearableTransportType.DUAL
        else -> WearableTransportType.UNKNOWN
    }

    fun mapProfileLabels(parcelUuids: Array<ParcelUuid>?): List<String> {
        if (parcelUuids.isNullOrEmpty()) return emptyList()
        return parcelUuids.mapNotNull { entry ->
            val uuid = entry.uuid ?: return@mapNotNull null
            UUID_PROFILE_LABELS[uuid] ?: run {
                val shortHex = uuid.toString().substring(4, 8).uppercase()
                if (uuid.toString().endsWith("-0000-1000-8000-00805f9b34fb", ignoreCase = true)) {
                    "BT Service (0x$shortHex)"
                } else {
                    "Vendor Profile"
                }
            }
        }.distinct()
    }

    fun sanitizeBatteryPercent(rawLevel: Int?): Int? =
        rawLevel?.takeIf { it in 0..100 }
}
