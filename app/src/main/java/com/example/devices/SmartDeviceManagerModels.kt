package com.example.devices

import androidx.compose.runtime.Immutable
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceItem
import com.example.usb.UsbStorageInfo

enum class ManagedDeviceTransport(val key: String, val label: String) {
    BLUETOOTH("bluetooth", "Bluetooth"),
    USB("usb", "USB"),
    CAMERA("camera", "Camera")
}

enum class DeviceConnectionEventType(val key: String, val label: String) {
    CONNECTED("connected", "Connected"),
    DISCONNECTED("disconnected", "Disconnected"),
    PAIRED("paired", "Paired"),
    DETECTED("detected", "Detected"),
    UNAVAILABLE("unavailable", "Unavailable");

    companion object {
        fun fromKey(key: String?): DeviceConnectionEventType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DETECTED
    }
}

@Immutable
data class DeviceConnectionHistoryEntry(
    val id: String,
    val deviceKey: String,
    val deviceName: String,
    val transport: ManagedDeviceTransport,
    val eventType: DeviceConnectionEventType,
    val timestampMs: Long,
    val detail: String = ""
)

@Immutable
data class SmartUsbDeviceInfo(
    val id: String,
    val label: String,
    val isMounted: Boolean,
    val isLinked: Boolean,
    val isRawPeripheralOnly: Boolean,
    val detailText: String,
    val usbClassLabel: String = "Storage",
    val vendorProductLabel: String? = null,
    val storageInfo: UsbStorageInfo = UsbStorageInfo()
)

sealed interface SmartDeviceDetailTarget {
    data class Bluetooth(val device: BluetoothDeviceItem) : SmartDeviceDetailTarget
    data class Usb(val device: SmartUsbDeviceInfo) : SmartDeviceDetailTarget
}

@Immutable
data class SmartDeviceSnapshot(
    val bluetoothState: BluetoothConnectivityState = BluetoothConnectivityState(),
    val usbDevices: List<SmartUsbDeviceInfo> = emptyList(),
    val hasCameraHardware: Boolean = false,
    val externalCameraCount: Int = 0,
    val history: List<DeviceConnectionHistoryEntry> = emptyList(),
    val refreshedAtMs: Long = 0L
) {
    val activeBluetoothCount: Int
        get() = if (bluetoothState.connectedDevice != null) 1 else 0

    val connectedUsbCount: Int
        get() = usbDevices.size

    val totalConnectedCount: Int
        get() = activeBluetoothCount + connectedUsbCount
}

/**
 * Computes real connect/disconnect transitions between consecutive device snapshots.
 * Never fabricates past history.
 */
object DeviceTransitionDetector {

    fun detectTransitions(
        previousBtAddress: String?,
        previousBtName: String?,
        currentBt: BluetoothConnectivityState,
        previousUsbIds: Set<String>,
        previousUsbLabels: Map<String, String>,
        currentUsb: List<SmartUsbDeviceInfo>,
        nowMs: Long
    ): List<DeviceConnectionHistoryEntry> {
        val events = mutableListOf<DeviceConnectionHistoryEntry>()

        val currentBtDev = currentBt.connectedDevice
        val currentBtAddr = currentBtDev?.address
        if (currentBtAddr != previousBtAddress) {
            if (!previousBtAddress.isNullOrBlank()) {
                events.add(
                    DeviceConnectionHistoryEntry(
                        id = "bt_disc_${previousBtAddress}_$nowMs",
                        deviceKey = "bt:$previousBtAddress",
                        deviceName = previousBtName?.ifBlank { previousBtAddress } ?: previousBtAddress,
                        transport = ManagedDeviceTransport.BLUETOOTH,
                        eventType = DeviceConnectionEventType.DISCONNECTED,
                        timestampMs = nowMs,
                        detail = "Bluetooth link ended"
                    )
                )
            }
            if (currentBtDev != null) {
                val profiles = buildList {
                    if (currentBtDev.isA2dpConnected) add("A2DP")
                    if (currentBtDev.isHfpConnected) add("HFP")
                }.joinToString(" • ").ifBlank { "Connected" }
                events.add(
                    DeviceConnectionHistoryEntry(
                        id = "bt_conn_${currentBtDev.address}_$nowMs",
                        deviceKey = "bt:${currentBtDev.address}",
                        deviceName = currentBtDev.displayName,
                        transport = ManagedDeviceTransport.BLUETOOTH,
                        eventType = DeviceConnectionEventType.CONNECTED,
                        timestampMs = nowMs,
                        detail = profiles
                    )
                )
            }
        }

        val currentUsbById = currentUsb.associateBy { it.id }
        for (oldId in previousUsbIds) {
            if (oldId !in currentUsbById) {
                val oldName = previousUsbLabels[oldId] ?: "USB Device"
                events.add(
                    DeviceConnectionHistoryEntry(
                        id = "usb_disc_${oldId}_$nowMs",
                        deviceKey = "usb:$oldId",
                        deviceName = oldName,
                        transport = ManagedDeviceTransport.USB,
                        eventType = DeviceConnectionEventType.DISCONNECTED,
                        timestampMs = nowMs,
                        detail = "Removed or unmounted"
                    )
                )
            }
        }
        for (dev in currentUsb) {
            if (dev.id !in previousUsbIds) {
                events.add(
                    DeviceConnectionHistoryEntry(
                        id = "usb_conn_${dev.id}_$nowMs",
                        deviceKey = "usb:${dev.id}",
                        deviceName = dev.label,
                        transport = ManagedDeviceTransport.USB,
                        eventType = if (dev.isMounted) DeviceConnectionEventType.CONNECTED else DeviceConnectionEventType.DETECTED,
                        timestampMs = nowMs,
                        detail = dev.usbClassLabel
                    )
                )
            }
        }

        return events
    }
}
