package com.example.ui.devices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.devices.DeviceConnectionEventType
import com.example.devices.DeviceConnectionHistoryEntry
import com.example.devices.ManagedDeviceTransport
import com.example.devices.SmartDeviceDetailTarget
import com.example.devices.SmartDeviceSnapshot
import com.example.devices.SmartUsbDeviceInfo
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun DeviceSummaryStrip(snapshot: SmartDeviceSnapshot) {
    val btValue = when {
        !snapshot.bluetoothState.isSupported -> "Unavailable"
        !snapshot.bluetoothState.hasBluetoothConnectPermission -> "Permission"
        !snapshot.bluetoothState.isEnabled -> "Off"
        snapshot.bluetoothState.connectedDevice != null -> snapshot.bluetoothState.connectedDevice.displayName
        else -> "${snapshot.bluetoothState.pairedDevices.size} Paired"
    }
    val usbValue = if (snapshot.usbDevices.isEmpty()) "None" else "${snapshot.usbDevices.size} Attached"
    val camValue = when {
        snapshot.externalCameraCount > 0 -> "${snapshot.externalCameraCount} External"
        snapshot.hasCameraHardware -> "Built-in"
        else -> "None Exposed"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_manager_summary_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DeviceMetricTile("Bluetooth", btValue, Modifier.weight(1.2f))
        DeviceMetricTile("USB Devices", usbValue, Modifier.weight(1f))
        DeviceMetricTile("Cameras (Read-only)", camValue, Modifier.weight(1f))
    }
}

@Composable
private fun DeviceMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun BluetoothDeviceCard(
    device: BluetoothDeviceItem,
    onInspect: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onPair: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val statusText = buildList {
        add(
            when {
                device.isConnected -> "Connected"
                device.bondStatus == BluetoothDeviceBondStatus.BONDING -> "Pairing…"
                device.bondStatus == BluetoothDeviceBondStatus.BONDED -> "Paired • Disconnected"
                else -> "Available"
            }
        )
        if (device.isA2dpConnected) add("A2DP")
        if (device.isHfpConnected) add("HFP")
        device.rssi?.let { add("${it} dBm") }
    }.joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (device.isConnected) palette.accent.copy(alpha = 0.6f) else palette.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("device_manager_bt_${device.address}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (device.isConnected) palette.accent.copy(alpha = 0.18f) else palette.panelElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = device.isConnected),
                    contentDescription = null,
                    tint = if (device.isConnected) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (device.isConnected) palette.accentSoft else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when {
                device.isConnected -> OutlinedButton(
                    onClick = onDisconnect,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("device_manager_bt_disconnect_${device.address}")
                ) {
                    Text("Disconnect", color = palette.textPrimary, maxLines = 1)
                }
                device.bondStatus == BluetoothDeviceBondStatus.BONDED -> OutlinedButton(
                    onClick = onConnect,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("device_manager_bt_connect_${device.address}")
                ) {
                    Text("Connect", color = palette.accent, maxLines = 1)
                }
                else -> OutlinedButton(
                    onClick = onPair,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("device_manager_bt_pair_${device.address}")
                ) {
                    Text("Pair", color = palette.accent, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun UsbDeviceCard(
    device: SmartUsbDeviceInfo,
    onInspect: () -> Unit,
    onOpenUsbFileCentre: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val storageLine = if (device.storageInfo.isAvailable) {
        val totalGb = device.storageInfo.totalBytes!! / (1024.0 * 1024.0 * 1024.0)
        val freeGb = device.storageInfo.freeBytes!! / (1024.0 * 1024.0 * 1024.0)
        String.format(Locale.US, "%.1f GB free of %.1f GB", freeGb, totalGb)
    } else {
        device.detailText
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, if (device.isMounted) palette.accent.copy(alpha = 0.4f) else palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("device_manager_usb_${device.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = if (device.isMounted) 0.18f else 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                        contentDescription = null,
                        tint = if (device.isMounted) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = device.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(device.usbClassLabel, device.vendorProductLabel, storageLine.takeIf { it.isNotBlank() }).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (device.isMounted) {
                    OutlinedButton(
                        onClick = onOpenUsbFileCentre,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("device_manager_usb_browse_${device.id}")
                    ) {
                        Text("Browse", color = palette.textPrimary, maxLines = 1)
                    }
                }
            }

            device.storageInfo.usedFraction?.let { usedFraction ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.panelElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(usedFraction.coerceIn(0.03f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.accent)
                    )
                }
            }
        }
    }
}

@Composable
internal fun DeviceHistoryRow(entry: DeviceConnectionHistoryEntry) {
    val palette = LocalAutoDeckTheme.current
    val timeText = if (entry.timestampMs > 0L) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(entry.timestampMs))
    } else {
        "Recorded"
    }
    val icon: ImageVector = when (entry.transport) {
        ManagedDeviceTransport.BLUETOOTH -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = entry.eventType == DeviceConnectionEventType.CONNECTED)
        ManagedDeviceTransport.USB -> AutoDeckKiaVehicleMediaGlyphs.usb()
        ManagedDeviceTransport.CAMERA -> AutoDeckKiaNavGlyphs.image()
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_manager_history_${entry.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.deviceName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(entry.transport.label, entry.eventType.label, entry.detail.takeIf { it.isNotBlank() }).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
internal fun DeviceDetailDialog(
    target: SmartDeviceDetailTarget,
    onDismiss: () -> Unit,
    onOpenSystemBluetooth: () -> Unit,
    onForgetBluetooth: (String) -> Unit,
    onOpenUsbFileCentre: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Text(
                text = when (target) {
                    is SmartDeviceDetailTarget.Bluetooth -> target.device.displayName
                    is SmartDeviceDetailTarget.Usb -> target.device.label
                },
                color = palette.textPrimary,
                modifier = Modifier.testTag("device_manager_detail_dialog")
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (target) {
                    is SmartDeviceDetailTarget.Bluetooth -> {
                        val d = target.device
                        DetailLine("Address", d.address)
                        DetailLine("Type", d.kind.name.replace('_', ' '))
                        DetailLine("Bond Status", d.bondStatus.name)
                        DetailLine("Connected", if (d.isConnected) "Yes" else "No")
                        DetailLine("A2DP Audio", if (d.isA2dpConnected) "Active" else "Not active / restricted")
                        DetailLine("HFP Calling", if (d.isHfpConnected) "Active" else "Not active / restricted")
                        d.rssi?.let { DetailLine("Signal (RSSI)", "$it dBm") }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Profile switching and bond removal may require Android Bluetooth Settings on some head units.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    is SmartDeviceDetailTarget.Usb -> {
                        val u = target.device
                        DetailLine("Class", u.usbClassLabel)
                        u.vendorProductLabel?.let { DetailLine("Identifiers", it) }
                        DetailLine("Mounted", if (u.isMounted) "Yes" else "No (Peripheral / Unmounted)")
                        DetailLine("Folder Linked", if (u.isLinked) "Yes" else "No")
                        if (u.storageInfo.isAvailable) {
                            val totalGb = u.storageInfo.totalBytes!! / (1024.0 * 1024.0 * 1024.0)
                            val freeGb = u.storageInfo.freeBytes!! / (1024.0 * 1024.0 * 1024.0)
                            DetailLine("Storage", String.format(Locale.US, "%.1f GB free / %.1f GB total", freeGb, totalGb))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Android does not allow third-party apps to safely eject USB storage. Use Android Settings → Storage to unmount.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (target) {
                is SmartDeviceDetailTarget.Bluetooth -> Button(
                    onClick = { onDismiss(); onOpenSystemBluetooth() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) {
                    Text("BT Settings")
                }
                is SmartDeviceDetailTarget.Usb -> Button(
                    onClick = { onDismiss(); onOpenUsbFileCentre() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) {
                    Text("USB File Centre")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (target is SmartDeviceDetailTarget.Bluetooth && target.device.bondStatus == BluetoothDeviceBondStatus.BONDED) {
                    TextButton(onClick = { onForgetBluetooth(target.device.address); onDismiss() }) {
                        Text("Forget", color = palette.errorCoral)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = palette.textSecondary)
                }
            }
        }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
    }
}
