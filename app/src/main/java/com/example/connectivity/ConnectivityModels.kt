package com.example.connectivity

/**
 * Top-level sections inside AutoDeck's native Connectivity Center.
 */
enum class ConnectivitySection(val routeKey: String) {
    DASHBOARD("dashboard"),
    BLUETOOTH("bluetooth"),
    PHONE("phone"),
    CONTACTS("contacts"),
    RECENT_CALLS("recent_calls");

    companion object {
        fun fromKey(key: String?): ConnectivitySection =
            entries.firstOrNull { it.routeKey.equals(key, ignoreCase = true) } ?: DASHBOARD
    }
}

enum class BluetoothDeviceKind {
    PHONE,
    AUDIO,
    CAR_AUDIO,
    OTHER
}

enum class BluetoothDeviceBondStatus {
    NONE,
    BONDING,
    BONDED
}

data class BluetoothDeviceItem(
    val address: String,
    val name: String,
    val kind: BluetoothDeviceKind = BluetoothDeviceKind.OTHER,
    val bondStatus: BluetoothDeviceBondStatus = BluetoothDeviceBondStatus.NONE,
    val isConnected: Boolean = false,
    val isA2dpConnected: Boolean = false,
    val isHfpConnected: Boolean = false,
    val rssi: Short? = null,
    val batteryPercent: Int? = null
) {
    val displayName: String
        get() = name.ifBlank { address }
}

data class VendorBluetoothStack(
    val packageName: String,
    val displayName: String,
    val stackFamily: String
)

data class HeadUnitBluetoothCapabilities(
    val hasBluetoothHardware: Boolean = false,
    val supportsHfpClientProfile: Boolean = false,
    val supportsA2dpSinkProfile: Boolean = false,
    val supportsStandardHfp: Boolean = false,
    val supportsStandardA2dp: Boolean = false,
    val supportsTelecomApi: Boolean = false,
    val hasTelephonyHardware: Boolean = false,
    val detectedVendorStack: VendorBluetoothStack? = null
) {
    val summaryLabel: String
        get() = buildString {
            if (!hasBluetoothHardware) {
                append("Bluetooth hardware unavailable")
                return@buildString
            }
            val tags = mutableListOf<String>()
            if (supportsHfpClientProfile) tags.add("HFP Client")
            else if (supportsStandardHfp) tags.add("HFP")
            if (supportsA2dpSinkProfile) tags.add("A2DP Sink")
            else if (supportsStandardA2dp) tags.add("A2DP")
            if (detectedVendorStack != null) tags.add(detectedVendorStack.stackFamily)
            if (tags.isEmpty()) {
                append("Standard Android Bluetooth")
            } else {
                append(tags.joinToString(" • "))
            }
        }
}

sealed interface BluetoothReconnectState {
    data object Idle : BluetoothReconnectState
    data class ConnectionLost(val deviceName: String, val deviceAddress: String) : BluetoothReconnectState
    data class Reconnecting(
        val deviceName: String,
        val deviceAddress: String,
        val attempt: Int,
        val maxAttempts: Int
    ) : BluetoothReconnectState
}

data class BluetoothConnectivityState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val adapterName: String = "",
    val hasBluetoothConnectPermission: Boolean = false,
    val hasBluetoothScanPermission: Boolean = false,
    val isScanning: Boolean = false,
    val connectedDevice: BluetoothDeviceItem? = null,
    val pairedDevices: List<BluetoothDeviceItem> = emptyList(),
    val discoveredDevices: List<BluetoothDeviceItem> = emptyList(),
    val reconnectState: BluetoothReconnectState = BluetoothReconnectState.Idle,
    val capabilities: HeadUnitBluetoothCapabilities = HeadUnitBluetoothCapabilities(),
    val statusNotice: String? = null
) {
    val isA2dpActive: Boolean
        get() = connectedDevice?.isA2dpConnected == true ||
            pairedDevices.any { it.isA2dpConnected }

    val isHfpActive: Boolean
        get() = connectedDevice?.isHfpConnected == true ||
            pairedDevices.any { it.isHfpConnected }

    /** Real phone battery percentage (0..100) only when reported by Android Bluetooth; null otherwise. */
    val connectedPhoneBatteryPercent: Int?
        get() = connectedDevice?.batteryPercent?.takeIf { it in 0..100 }
}

data class PhoneContact(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val phoneTypeLabel: String = "",
    val isFavorite: Boolean = false,
    val photoUri: String? = null
)

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    UNKNOWN
}

data class RecentCallEntry(
    val id: String,
    val callerName: String,
    val phoneNumber: String,
    val direction: CallDirection,
    val timestampMs: Long,
    val durationSeconds: Long
) {
    val displayTitle: String
        get() = callerName.ifBlank { phoneNumber.ifBlank { "Unknown" } }
}

enum class CallPhase {
    IDLE,
    RINGING_INCOMING,
    DIALING,
    ACTIVE
}

enum class CallSource {
    NONE,
    TELECOM,
    HFP_CLIENT
}

data class ActiveCallState(
    val phase: CallPhase = CallPhase.IDLE,
    val source: CallSource = CallSource.NONE,
    val callerName: String = "",
    val phoneNumber: String = "",
    val startedAtElapsedMs: Long = 0L,
    val durationSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isBluetoothAudioActive: Boolean = false,
    val canControlCallProgrammatically: Boolean = false,
    val isMinimized: Boolean = false
) {
    val isInCall: Boolean get() = phase != CallPhase.IDLE
    val displayCaller: String
        get() = callerName.ifBlank { phoneNumber.ifBlank { "Incoming Call" } }
}

data class ContactsUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val contacts: List<PhoneContact> = emptyList(),
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false
) {
    val filteredContacts: List<PhoneContact>
        get() {
            val base = if (favoritesOnly) contacts.filter { it.isFavorite } else contacts
            val q = searchQuery.trim()
            if (q.isEmpty()) return base
            val qDigits = q.filter { it.isDigit() }
            return base.filter { c ->
                c.displayName.contains(q, ignoreCase = true) ||
                    c.phoneNumber.contains(q, ignoreCase = true) ||
                    (qDigits.isNotEmpty() && c.normalizedNumber.contains(qDigits))
            }
        }

    val favoriteContacts: List<PhoneContact>
        get() = contacts.filter { it.isFavorite }
}

data class RecentCallsUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val entries: List<RecentCallEntry> = emptyList(),
    val missedOnly: Boolean = false
) {
    val filteredEntries: List<RecentCallEntry>
        get() = if (missedOnly) {
            entries.filter { it.direction == CallDirection.MISSED || it.direction == CallDirection.REJECTED }
        } else {
            entries
        }
}

sealed interface ConnectivityActionResult {
    data class Success(val message: String) : ConnectivityActionResult
    data class SystemHandoff(val message: String) : ConnectivityActionResult
    data class PermissionNeeded(val permissions: List<String>, val rationale: String) : ConnectivityActionResult
    data class Unavailable(val message: String) : ConnectivityActionResult
}

/**
 * Genuine real-time summary of non-Bluetooth vehicle connectivity transports and phone projection
 * bridges displayed in the Smart Connectivity Centre.
 */
data class ConnectivityTransportSummary(
    val usbDriveLabels: List<String> = emptyList(),
    val usbDeviceNames: List<String> = emptyList(),
    val androidAutoInstalled: Boolean = false,
    val androidAutoAppLabel: String? = null,
    val androidAutoActiveSession: Boolean = false,
    val appleCarPlayInstalled: Boolean = false,
    val appleCarPlayAppLabel: String? = null,
    val appleCarPlayActiveSession: Boolean = false
) {
    val totalUsbConnectedCount: Int
        get() = maxOf(usbDriveLabels.size, usbDeviceNames.size)

    val usbConnected: Boolean
        get() = totalUsbConnectedCount > 0
}

