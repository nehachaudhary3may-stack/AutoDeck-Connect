package com.example.ui.connectivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivityTransportSummary
import com.example.system.SystemStatusState
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Displays live genuine connection statuses and supported OS controls for:
 * Wi-Fi, Hotspot, USB Storage/Devices, Android Auto, Apple CarPlay, and Connected Phone Info.
 */
@Composable
fun ConnectivityTransportStrip(
    systemStatus: SystemStatusState,
    btState: BluetoothConnectivityState,
    transportSummary: ConnectivityTransportSummary,
    onToggleWifiClick: () -> Unit,
    onOpenHotspotClick: () -> Unit,
    onOpenAndroidAutoClick: () -> Unit,
    onOpenAppleCarPlayClick: () -> Unit,
    onOpenBluetoothTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    val wifiTitle = stringResource(R.string.connectivity_transport_wifi)
    val wifiStateText = when {
        systemStatus.isWifiConnected && systemStatus.wifiSsid.isNotBlank() -> systemStatus.wifiSsid
        systemStatus.isWifiConnected -> "Connected"
        systemStatus.isWifiEnabled -> "Disconnected"
        else -> "Off"
    }

    val hotspotTitle = stringResource(R.string.connectivity_transport_hotspot)
    val hotspotStateText = if (systemStatus.isHotspotEnabled) "Active" else "Off"

    val usbTitle = stringResource(R.string.connectivity_transport_usb)
    val usbStateText = when {
        transportSummary.usbDriveLabels.isNotEmpty() ->
            "Connected (${transportSummary.usbDriveLabels.first()})"
        transportSummary.usbDeviceNames.isNotEmpty() ->
            "Connected (${transportSummary.usbDeviceNames.first()})"
        else -> "Disconnected"
    }

    val aaTitle = stringResource(R.string.connectivity_transport_android_auto)
    val aaStateText = when {
        transportSummary.androidAutoActiveSession -> "Connected"
        transportSummary.androidAutoInstalled -> "Ready (Disconnected)"
        else -> "Not Installed"
    }

    val cpTitle = stringResource(R.string.connectivity_transport_carplay)
    val cpStateText = when {
        transportSummary.appleCarPlayActiveSession -> "Connected"
        transportSummary.appleCarPlayInstalled -> "Bridge Ready (Idle)"
        else -> "Not Configured"
    }

    val phone = btState.connectedDevice
    val phoneName = phone?.displayName ?: stringResource(R.string.connectivity_phone_not_connected)
    val phoneSub = if (phone != null) {
        buildList {
            if (phone.isHfpConnected) add("Calls")
            if (phone.isA2dpConnected) add("Audio")
            if (systemStatus.cellularNetworkConnected) add("Data")
        }.ifEmpty { listOf("Linked") }.joinToString(" • ")
    } else {
        "Tap to pair"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("connectivity_transport_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TransportPillCard(
            title = wifiTitle,
            status = wifiStateText,
            icon = AutoDeckKiaVehicleMediaGlyphs.wifi(connected = systemStatus.isWifiConnected),
            isActive = systemStatus.isWifiConnected,
            activeColor = Color(0xFF4CD97B),
            tag = "connectivity_transport_wifi",
            onClick = onToggleWifiClick
        )

        TransportPillCard(
            title = hotspotTitle,
            status = hotspotStateText,
            icon = AutoDeckKiaVehicleMediaGlyphs.hotspot(active = systemStatus.isHotspotEnabled),
            isActive = systemStatus.isHotspotEnabled,
            activeColor = palette.accent,
            tag = "connectivity_transport_hotspot",
            onClick = onOpenHotspotClick
        )

        TransportPillCard(
            title = usbTitle,
            status = usbStateText,
            icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
            isActive = transportSummary.usbConnected,
            activeColor = Color(0xFF4CD97B),
            tag = "connectivity_transport_usb",
            onClick = null
        )

        TransportPillCard(
            title = aaTitle,
            status = aaStateText,
            icon = AutoDeckKiaVehicleMediaGlyphs.car(),
            isActive = transportSummary.androidAutoActiveSession,
            activeColor = Color(0xFF4CD97B),
            tag = "connectivity_transport_android_auto",
            onClick = onOpenAndroidAutoClick
        )

        TransportPillCard(
            title = cpTitle,
            status = cpStateText,
            icon = AutoDeckKiaVehicleMediaGlyphs.projection(),
            isActive = transportSummary.appleCarPlayActiveSession,
            activeColor = Color(0xFF4CD97B),
            tag = "connectivity_transport_carplay",
            onClick = onOpenAppleCarPlayClick
        )

        TransportPillCard(
            title = stringResource(R.string.connectivity_phone_info_title),
            status = "$phoneName • $phoneSub",
            icon = AutoDeckKiaVehicleMediaGlyphs.smartphone(),
            isActive = phone != null,
            activeColor = Color(0xFF4CD97B),
            tag = "connectivity_transport_phone_info",
            onClick = onOpenBluetoothTab
        )
    }
}

@Composable
private fun TransportPillCard(
    title: String,
    status: String,
    icon: ImageVector,
    isActive: Boolean,
    activeColor: Color,
    tag: String,
    onClick: (() -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    val baseModifier = Modifier
        .widthIn(min = 165.dp, max = 235.dp)
        .clip(RoundedCornerShape(14.dp))
        .then(
            if (onClick != null) {
                Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onClick)
            } else {
                Modifier
            }
        )
        .testTag(tag)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) activeColor.copy(alpha = 0.12f) else palette.panelElevated.copy(alpha = 0.9f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) activeColor.copy(alpha = 0.55f) else palette.borderSubtle
        ),
        modifier = baseModifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background((if (isActive) activeColor else palette.iconSubtle).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isActive) activeColor else palette.iconSubtle,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isActive) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact Connected Phone details card shown beside Bluetooth A2DP Player on wide dashboards
 * or when a phone is connected, exposing verified BT profiles & connection status.
 */
@Composable
fun ConnectedPhoneSummaryCard(
    btState: BluetoothConnectivityState,
    systemStatus: SystemStatusState,
    onManageBluetooth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val phone = btState.connectedDevice
    OemPanelCard(
        modifier = modifier.testTag("connectivity_connected_phone_card"),
        cornerRadius = 18.dp,
        onClick = onManageBluetooth
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.smartphone(),
                    contentDescription = null,
                    tint = if (phone != null) Color(0xFF4CD97B) else palette.iconSubtle,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.connectivity_phone_info_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            if (phone != null) {
                Text(
                    text = phone.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = phone.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileStatusBadge(
                        icon = AutoDeckKiaVehicleMediaGlyphs.phone(),
                        label = if (phone.isHfpConnected) "HFP Ready" else "HFP Idle",
                        active = phone.isHfpConnected
                    )
                    ProfileStatusBadge(
                        icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = phone.isA2dpConnected),
                        label = if (phone.isA2dpConnected) "A2DP Ready" else "A2DP Idle",
                        active = phone.isA2dpConnected
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.connectivity_phone_not_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = if (systemStatus.isBluetoothEnabled) {
                        "Tap to connect a paired phone"
                    } else {
                        "Bluetooth is Off — tap to enable"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
private fun ProfileStatusBadge(
    icon: ImageVector,
    label: String,
    active: Boolean
) {
    val palette = LocalAutoDeckTheme.current
    val tint = if (active) Color(0xFF4CD97B) else palette.textSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}
