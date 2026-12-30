package com.example.ui.wearables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.wearables.CompanionAppCatalog
import com.example.wearables.CompanionAppInfo
import com.example.wearables.WearableCompatibilityLevel
import com.example.wearables.WearableDeviceInfo
import com.example.wearables.WearableEnvironmentState

@Composable
fun WearableCompatibilityBanner(
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.accentContainer.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_compatibility_notice")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.info(),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.wearable_compat_notice_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = stringResource(R.string.wearable_compat_notice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WearableEnvironmentCard(
    environment: WearableEnvironmentState,
    detectedCount: Int,
    connectedCount: Int,
    nonWearablePairedCount: Int,
    onRequestPermissions: () -> Unit,
    onToggleScan: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_environment_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (environment.canQueryPairedDevices) {
                        palette.accent.copy(alpha = 0.16f)
                    } else {
                        palette.panelElevated
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.bluetooth(
                                connected = connectedCount > 0
                            ),
                            contentDescription = null,
                            tint = if (environment.canQueryPairedDevices) palette.accent else palette.textSecondary.copy(alpha = 0.82f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wearable_discovery_heading),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val summary = when {
                        !environment.isBluetoothSupported -> "Bluetooth hardware unavailable"
                        !environment.hasConnectPermission -> "Bluetooth permission required"
                        !environment.isBluetoothEnabled -> "Bluetooth is turned off"
                        environment.isScanning -> "Scanning nearby Bluetooth devices…"
                        else -> "$detectedCount wearable${if (detectedCount == 1) "" else "s"} detected • $connectedCount connected"
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (environment.canQueryPairedDevices && nonWearablePairedCount > 0) {
                Text(
                    text = "$nonWearablePairedCount other paired Bluetooth device${if (nonWearablePairedCount == 1) "" else "s"} (phones, stereos, etc.) excluded from wearables.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary.copy(alpha = 0.82f)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (environment.isBluetoothSupported && !environment.hasConnectPermission) {
                    Button(
                        onClick = { playUiClick(); onRequestPermissions() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wearable_grant_permission_button")
                    ) {
                        Text(stringResource(R.string.wearable_grant_bt_permission), maxLines = 1)
                    }
                } else if (environment.isBluetoothSupported && environment.isBluetoothEnabled) {
                    Button(
                        onClick = { playUiClick(); onToggleScan() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (environment.isScanning) palette.errorCoral else palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wearable_scan_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (environment.isScanning) R.string.wearable_stop_scan
                                else R.string.wearable_start_scan
                            ),
                            maxLines = 1
                        )
                    }
                }

                OutlinedButton(
                    onClick = { playUiClick(); onOpenBluetoothSettings() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wearable_open_bt_settings_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.wearable_open_bt_settings),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun WearableUnavailableStateCard(
    environment: WearableEnvironmentState,
    onRequestPermissions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val (title, body, primaryLabel, primaryAction) = when {
        !environment.isBluetoothSupported -> Quadruple(
            stringResource(R.string.wearable_unavailable_hw_title),
            stringResource(R.string.wearable_unavailable_hw_body),
            stringResource(R.string.wearable_open_bt_settings),
            onOpenBluetoothSettings
        )
        !environment.hasConnectPermission -> Quadruple(
            stringResource(R.string.wearable_unavailable_perm_title),
            stringResource(R.string.wearable_unavailable_perm_body),
            stringResource(R.string.wearable_grant_bt_permission),
            onRequestPermissions
        )
        !environment.isBluetoothEnabled -> Quadruple(
            stringResource(R.string.wearable_unavailable_off_title),
            stringResource(R.string.wearable_unavailable_off_body),
            stringResource(R.string.wearable_open_bt_settings),
            onOpenBluetoothSettings
        )
        else -> Quadruple(
            stringResource(R.string.wearable_unavailable_empty_title),
            stringResource(R.string.wearable_unavailable_empty_body),
            stringResource(R.string.wearable_start_scan),
            onStartScan
        )
    }

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_unavailable_state_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(filled = false),
                    contentDescription = null,
                    tint = palette.textSecondary.copy(alpha = 0.82f),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            OutlinedButton(
                onClick = { playUiClick(); primaryAction() },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wearable_unavailable_primary_action")
            ) {
                Text(primaryLabel, color = palette.accent, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WearableDeviceRowCard(
    device: WearableDeviceInfo,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val statusColor = when {
        device.isConnected -> palette.statusGreen
        device.isDiscoveredOnly -> palette.accent
        else -> palette.textSecondary.copy(alpha = 0.82f)
    }
    val statusLabel = when {
        device.isConnected -> "Connected"
        device.isDiscoveredOnly -> "Nearby"
        else -> device.bondStatus.label
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) palette.accentContainer.copy(alpha = 0.3f) else palette.panelMid,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button) { playUiClick(); onSelect() }
            .testTag("wearable_device_card_${device.address}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(filled = device.isConnected),
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${device.category.label} • ${device.compatibilityLevel.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(label = statusLabel, color = statusColor)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val exposedBattery = device.exposedBatteryPercent
                if (exposedBattery != null) {
                    StatusBadge(
                        label = "Battery $exposedBattery%",
                        color = if (exposedBattery <= 20) palette.errorCoral else palette.statusGreen
                    )
                } else {
                    StatusBadge(
                        label = "Battery: Not exposed",
                        color = palette.textSecondary.copy(alpha = 0.82f)
                    )
                }

                if (device.rssi != null) {
                    StatusBadge(
                        label = "Signal ${device.rssi} dBm",
                        color = palette.textSecondary
                    )
                }
            }

            if (device.supportsConnectDisconnect) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (device.isConnected) {
                        OutlinedButton(
                            onClick = { playUiClick(); onDisconnect() },
                            border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wearable_disconnect_button_${device.address}")
                        ) {
                            Text(
                                text = stringResource(R.string.wearable_disconnect),
                                color = palette.errorCoral,
                                maxLines = 1
                            )
                        }
                    } else {
                        Button(
                            onClick = { playUiClick(); onConnect() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wearable_connect_button_${device.address}")
                        ) {
                            Text(stringResource(R.string.wearable_connect), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WearableDeviceDetailCard(
    device: WearableDeviceInfo,
    matchedCompanion: CompanionAppInfo?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onLaunchCompanion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_device_detail_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.wearable_details_heading),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accent
            )
            Text(
                text = device.displayName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )

            OemHorizontalAccentDivider()

            DetailRow("Connection", if (device.isConnected) "Connected" else device.bondStatus.label)
            DetailRow("Battery", device.batteryStatusText)
            DetailRow("Address", device.address)
            DetailRow("Bluetooth Class", device.bluetoothClassLabel)
            DetailRow("Transport", device.transportType.label)
            DetailRow("Detection Basis", device.detectionBasis)
            DetailRow("Compatibility", device.compatibilityLevel.label)

            Text(
                text = device.compatibilitySummary,
                style = MaterialTheme.typography.bodySmall,
                color = when (device.compatibilityLevel) {
                    WearableCompatibilityLevel.UNAVAILABLE -> palette.errorCoral
                    WearableCompatibilityLevel.SUPPORTED_BASIC -> palette.statusGreen
                    else -> palette.textSecondary
                }
            )

            if (device.supportedProfiles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Exposed Bluetooth Profiles",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        device.supportedProfiles.forEach { profile ->
                            StatusBadge(label = profile, color = palette.accent)
                        }
                    }
                }
            } else {
                Text(
                    text = "No standard profile UUIDs reported by Android yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary.copy(alpha = 0.82f)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (device.supportsConnectDisconnect) {
                    if (device.isConnected) {
                        OutlinedButton(
                            onClick = { playUiClick(); onDisconnect() },
                            border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wearable_detail_disconnect_button")
                        ) {
                            Text(stringResource(R.string.wearable_disconnect), color = palette.errorCoral)
                        }
                    } else {
                        Button(
                            onClick = { playUiClick(); onConnect() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wearable_detail_connect_button")
                        ) {
                            Text(stringResource(R.string.wearable_connect))
                        }
                    }
                }

                if (matchedCompanion?.isInstalled == true) {
                    OutlinedButton(
                        onClick = { playUiClick(); onLaunchCompanion(matchedCompanion.packageName) },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wearable_detail_launch_companion_button")
                    ) {
                        Text("Open ${matchedCompanion.resolvedLabel}", color = palette.accent, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { playUiClick(); onOpenBluetoothSettings() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.wearable_open_bt_settings), color = palette.textPrimary, maxLines = 1)
                }
            }

            if (!device.supportsConnectDisconnect) {
                Text(
                    text = stringResource(R.string.wearable_connect_unsupported_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary.copy(alpha = 0.82f)
                )
            }
        }
    }
}

@Composable
fun WearableNotificationAccessCard(
    hasNotificationAccess: Boolean,
    notificationIntegrationEnabled: Boolean,
    onToggleIntegration: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_notification_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = !notificationIntegrationEnabled),
                    contentDescription = null,
                    tint = if (hasNotificationAccess && notificationIntegrationEnabled) palette.accent else palette.textSecondary.copy(alpha = 0.82f),
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wearable_notif_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (hasNotificationAccess) {
                            "Android Notification Access granted (opt-in required)"
                        } else {
                            "Authorization required before enabling"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasNotificationAccess) palette.statusGreen else palette.textSecondary
                    )
                }
                Switch(
                    checked = hasNotificationAccess && notificationIntegrationEnabled,
                    enabled = hasNotificationAccess,
                    onCheckedChange = { checked ->
                        playUiClick()
                        onToggleIntegration(checked)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wearable_notification_switch")
                )
            }

            Text(
                text = stringResource(R.string.wearable_notif_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            OutlinedButton(
                onClick = { playUiClick(); onOpenNotificationSettings() },
                border = BorderStroke(
                    1.dp,
                    if (hasNotificationAccess) palette.borderSubtle else palette.accent.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wearable_open_notification_settings_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.shield(filled = hasNotificationAccess),
                    contentDescription = null,
                    tint = if (hasNotificationAccess) palette.textPrimary else palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (hasNotificationAccess) R.string.wearable_notif_manage_cta
                        else R.string.wearable_notif_authorize_cta
                    ),
                    color = if (hasNotificationAccess) palette.textPrimary else palette.accent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun WearableCompanionAppsCard(
    companionApps: List<CompanionAppInfo>,
    onLaunchCompanion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val installed = companionApps.filter { it.isInstalled }
    val notInstalled = companionApps.filter { !it.isInstalled }

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_companion_apps_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.wearable_companions_heading),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = stringResource(R.string.wearable_companions_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            if (installed.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wearable_companions_none_installed")
                ) {
                    Text(
                        text = stringResource(R.string.wearable_companions_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary.copy(alpha = 0.82f),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                installed.forEach { app ->
                    CompanionAppRow(
                        app = app,
                        onLaunch = { playUiClick(); onLaunchCompanion(app.packageName) }
                    )
                }
            }

            if (notInstalled.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Other known companion apps (not installed on this head unit)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary.copy(alpha = 0.82f)
                )
                notInstalled.take(6).forEach { app ->
                    CompanionAppRow(app = app, onLaunch = null)
                }
            }

            OemHorizontalAccentDivider()

            Text(
                text = CompanionAppCatalog.APPLE_WATCH_HONESTY_NOTE,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
private fun CompanionAppRow(
    app: CompanionAppInfo,
    onLaunch: (() -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wearable_companion_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.resolvedLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (app.isInstalled) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.brandHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (app.isInstalled && onLaunch != null) {
                TextButton(
                    onClick = onLaunch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wearable_launch_companion_${app.packageName}")
                ) {
                    Text("Open", color = palette.accent, maxLines = 1)
                }
            } else {
                StatusBadge(label = "Not installed", color = palette.textSecondary.copy(alpha = 0.82f))
            }
        }
    }
}

@Composable
fun WearableAdvancedNoteCard(modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wearable_advanced_note_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.wearable_optional_scope_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = stringResource(R.string.wearable_optional_scope_body),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary.copy(alpha = 0.82f),
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusBadge(
    label: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
