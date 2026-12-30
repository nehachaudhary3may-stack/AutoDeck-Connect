package com.example.ui.devices

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.devices.SmartDeviceDetailTarget
import com.example.devices.SmartDeviceSnapshot
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

private enum class DeviceManagerTab(val key: String, val labelRes: Int) {
    DEVICES("devices", R.string.device_manager_tab_devices),
    HISTORY("history", R.string.device_manager_tab_history),
    CAPABILITIES("limits", R.string.device_manager_tab_limits)
}

@Composable
fun SmartDeviceManagerScreen(
    snapshot: SmartDeviceSnapshot,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenConnectivityCentre: () -> Unit,
    onOpenUsbFileCentre: () -> Unit,
    onOpenParkingCentre: () -> Unit,
    onOpenSystemBluetoothSettings: () -> Unit,
    onOpenSystemWifiSettings: () -> Unit,
    onRequestBluetoothPermissions: () -> Unit,
    onToggleBluetooth: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectBluetooth: (String) -> Unit,
    onDisconnectBluetooth: (String) -> Unit,
    onPairBluetooth: (String) -> Unit,
    onForgetBluetooth: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenWearableManager: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val bt = snapshot.bluetoothState

    BackHandler(onBack = onBack)

    var activeTab by remember { mutableStateOf(DeviceManagerTab.DEVICES) }
    var detailTarget by remember { mutableStateOf<SmartDeviceDetailTarget?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("smart_device_manager_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = { playUiClick(); onBack() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("device_manager_back_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.arrowBack(), contentDescription = "Back", tint = palette.textPrimary)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.device_manager_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.device_manager_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = { playUiClick(); onOpenConnectivityCentre() },
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("device_manager_connectivity_button")
            ) {
                Text("Connectivity", color = palette.textPrimary, maxLines = 1)
            }

            IconButton(
                onClick = { playUiClick(); onRefresh() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("device_manager_refresh_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = "Refresh devices", tint = palette.textPrimary)
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DeviceManagerTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { playUiClick(); activeTab = tab },
                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("device_manager_tab_${tab.key}")
                )
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(top = 6.dp))

        when (activeTab) {
            DeviceManagerTab.DEVICES -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("device_manager_devices_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "summary") {
                        DeviceSummaryStrip(snapshot = snapshot)
                    }

                    // Supported Connection Management Shortcuts
                    item(key = "shortcuts") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { playUiClick(); onOpenSystemBluetoothSettings() },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("device_manager_shortcut_bt_settings")
                            ) { Text("BT Settings", color = palette.textPrimary, maxLines = 1) }

                            OutlinedButton(
                                onClick = { playUiClick(); onOpenSystemWifiSettings() },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("device_manager_shortcut_wifi_settings")
                            ) { Text("Wi-Fi Settings", color = palette.textPrimary, maxLines = 1) }

                            OutlinedButton(
                                onClick = { playUiClick(); onOpenUsbFileCentre() },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("device_manager_shortcut_usb_centre")
                            ) { Text("USB File Centre", color = palette.textPrimary, maxLines = 1) }

                            OutlinedButton(
                                onClick = { playUiClick(); onOpenParkingCentre() },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("device_manager_shortcut_camera")
                            ) { Text("Camera View", color = palette.textPrimary, maxLines = 1) }

                            if (onOpenWearableManager != null) {
                                OutlinedButton(
                                    onClick = { playUiClick(); onOpenWearableManager() },
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("device_manager_shortcut_wearables")
                                ) { Text("Wearables", color = palette.accent, maxLines = 1) }
                            }
                        }
                    }

                    // Bluetooth Section
                    item(key = "bt_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Bluetooth Devices",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            if (bt.isSupported && bt.hasBluetoothConnectPermission && bt.isEnabled) {
                                OutlinedButton(
                                    onClick = { playUiClick(); if (bt.isScanning) onStopScan() else onStartScan() },
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("device_manager_bt_scan_button")
                                ) {
                                    Text(if (bt.isScanning) "Stop Scan" else "Scan", color = palette.accent, maxLines = 1)
                                }
                            }
                        }
                    }

                    when {
                        !bt.isSupported -> item(key = "bt_unsupported") {
                            NoticeBanner(
                                text = stringResource(R.string.device_manager_bt_unavailable),
                                actionLabel = "BT Settings",
                                onAction = onOpenSystemBluetoothSettings,
                                testTag = "device_manager_bt_unavailable_banner"
                            )
                        }
                        !bt.hasBluetoothConnectPermission -> item(key = "bt_perm") {
                            NoticeBanner(
                                text = stringResource(R.string.device_manager_bt_permission_missing),
                                actionLabel = "Grant Permission",
                                onAction = onRequestBluetoothPermissions,
                                testTag = "device_manager_bt_permission_banner"
                            )
                        }
                        !bt.isEnabled -> item(key = "bt_off") {
                            NoticeBanner(
                                text = stringResource(R.string.device_manager_bt_off),
                                actionLabel = "Enable BT",
                                onAction = { onToggleBluetooth(true) },
                                testTag = "device_manager_bt_off_banner"
                            )
                        }
                        else -> {
                            val combinedBt = (listOfNotNull(bt.connectedDevice) + bt.pairedDevices)
                                .distinctBy { it.address }
                            if (combinedBt.isEmpty()) {
                                item(key = "bt_empty") {
                                    NoticeBanner(
                                        text = "No paired Bluetooth devices found yet. Pair a device in Android Bluetooth Settings or tap Scan.",
                                        actionLabel = "BT Settings",
                                        onAction = onOpenSystemBluetoothSettings,
                                        testTag = "device_manager_bt_empty_banner"
                                    )
                                }
                            } else {
                                items(combinedBt, key = { "bt_${it.address}" }) { dev ->
                                    BluetoothDeviceCard(
                                        device = dev,
                                        onInspect = { playUiClick(); detailTarget = SmartDeviceDetailTarget.Bluetooth(dev) },
                                        onConnect = { playUiClick(); onConnectBluetooth(dev.address) },
                                        onDisconnect = { playUiClick(); onDisconnectBluetooth(dev.address) },
                                        onPair = { playUiClick(); onPairBluetooth(dev.address) }
                                    )
                                }
                            }

                            if (bt.discoveredDevices.isNotEmpty()) {
                                item(key = "bt_discovered_hdr") {
                                    Text(
                                        text = "Nearby Discovered (${bt.discoveredDevices.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textSecondary
                                    )
                                }
                                items(bt.discoveredDevices, key = { "disc_${it.address}" }) { dev ->
                                    BluetoothDeviceCard(
                                        device = dev,
                                        onInspect = { playUiClick(); detailTarget = SmartDeviceDetailTarget.Bluetooth(dev) },
                                        onConnect = { playUiClick(); onConnectBluetooth(dev.address) },
                                        onDisconnect = { playUiClick(); onDisconnectBluetooth(dev.address) },
                                        onPair = { playUiClick(); onPairBluetooth(dev.address) }
                                    )
                                }
                            }
                        }
                    }

                    // USB Section
                    item(key = "usb_header") {
                        Text(
                            text = "Supported USB Devices",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }

                    if (snapshot.usbDevices.isEmpty()) {
                        item(key = "usb_empty") {
                            NoticeBanner(
                                text = stringResource(R.string.device_manager_usb_empty),
                                actionLabel = "USB File Centre",
                                onAction = onOpenUsbFileCentre,
                                testTag = "device_manager_usb_empty_banner"
                            )
                        }
                    } else {
                        items(snapshot.usbDevices, key = { "usb_${it.id}" }) { usbDev ->
                            UsbDeviceCard(
                                device = usbDev,
                                onInspect = { playUiClick(); detailTarget = SmartDeviceDetailTarget.Usb(usbDev) },
                                onOpenUsbFileCentre = { playUiClick(); onOpenUsbFileCentre() }
                            )
                        }
                    }
                }
            }

            DeviceManagerTab.HISTORY -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("device_manager_history_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "history_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Connection History (${snapshot.history.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            if (snapshot.history.isNotEmpty()) {
                                TextButton(
                                    onClick = { playUiClick(); showClearHistoryDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("device_manager_clear_history_button")
                                ) {
                                    Text(stringResource(R.string.device_manager_clear_history), color = palette.errorCoral)
                                }
                            }
                        }
                    }

                    if (snapshot.history.isEmpty()) {
                        item(key = "history_empty") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.panelMid,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("device_manager_history_empty")
                            ) {
                                Text(
                                    text = stringResource(R.string.device_manager_history_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(snapshot.history, key = { it.id }) { entry ->
                            DeviceHistoryRow(entry = entry)
                        }
                    }
                }
            }

            DeviceManagerTab.CAPABILITIES -> {
                val caps = bt.capabilities
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("device_manager_capabilities_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        CapabilityCard(
                            title = "Bluetooth Stack Capabilities",
                            lines = listOf(
                                "Hardware available: ${if (caps.hasBluetoothHardware) "Yes" else "No"}",
                                "Detected summary: ${caps.summaryLabel}",
                                "HFP Client profile: ${if (caps.supportsHfpClientProfile) "Exposed" else "Not exposed by Android"}",
                                "A2DP Sink profile: ${if (caps.supportsA2dpSinkProfile) "Exposed" else "Not exposed by Android"}",
                                "Vendor BT stack: ${caps.detectedVendorStack?.displayName ?: "Standard Android stack"}"
                            )
                        )
                    }
                    item {
                        CapabilityCard(
                            title = "Camera & USB Hardware (Read-only)",
                            lines = listOf(
                                "Camera feature present: ${if (snapshot.hasCameraHardware) "Yes" else "No"}",
                                "External (USB/UVC) cameras exposed: ${snapshot.externalCameraCount}",
                                "USB devices visible to Android: ${snapshot.usbDevices.size}"
                            )
                        )
                    }
                    item {
                        CapabilityCard(
                            title = "Android Platform Restrictions",
                            lines = listOf(
                                stringResource(R.string.device_manager_limits_note),
                                "AutoDeck never simulates connected devices or claims control over hidden hardware."
                            )
                        )
                    }
                }
            }
        }
    }

    detailTarget?.let { target ->
        DeviceDetailDialog(
            target = target,
            onDismiss = { detailTarget = null },
            onOpenSystemBluetooth = onOpenSystemBluetoothSettings,
            onForgetBluetooth = onForgetBluetooth,
            onOpenUsbFileCentre = onOpenUsbFileCentre
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = palette.panelTop,
            title = { Text(stringResource(R.string.device_manager_clear_history), color = palette.textPrimary) },
            text = { Text(stringResource(R.string.device_manager_clear_history_confirm), color = palette.textSecondary) },
            confirmButton = {
                Button(
                    onClick = { onClearHistory(); showClearHistoryDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.errorCoral)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun NoticeBanner(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onAction,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(actionLabel, color = palette.accent, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CapabilityCard(title: String, lines: List<String>) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
            lines.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }
    }
}
