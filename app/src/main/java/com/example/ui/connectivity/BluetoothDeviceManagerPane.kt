package com.example.ui.connectivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.connectivity.BluetoothReconnectState
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Native Bluetooth Device Manager + integrated Bluetooth A2DP Music Player pane.
 */
@Composable
fun BluetoothDeviceManagerPane(
    btState: BluetoothConnectivityState,
    mediaState: MediaUiState,
    isWideLayout: Boolean,
    onToggleBluetooth: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onPairDevice: (String) -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnectDevice: (String) -> Unit,
    onForgetDevice: (String) -> Unit,
    onCancelReconnect: () -> Unit,
    onRequestBluetoothPermissions: () -> Unit,
    onOpenSystemBluetooth: () -> Unit,
    onOpenVendorBluetoothApp: (String) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onConfigureMediaAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var pendingForgetDevice by remember { mutableStateOf<BluetoothDeviceItem?>(null) }

    pendingForgetDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingForgetDevice = null },
            containerColor = palette.panelElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.connectivity_bt_forget_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.connectivity_bt_forget_body, target.displayName),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onForgetDevice(target.address)
                        pendingForgetDevice = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD93848),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("bt_confirm_forget_button")
                ) {
                    Text(stringResource(R.string.connectivity_bt_forget))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingForgetDevice = null }) {
                    Text(stringResource(R.string.connectivity_bt_cancel), color = palette.textSecondary)
                }
            }
        )
    }

    if (isWideLayout) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .testTag("connectivity_bluetooth_pane"),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BluetoothControlSummaryCard(
                    btState = btState,
                    onToggleBluetooth = onToggleBluetooth,
                    onStartScan = onStartScan,
                    onStopScan = onStopScan,
                    onOpenSystemBluetooth = onOpenSystemBluetooth,
                    onOpenVendorBluetoothApp = onOpenVendorBluetoothApp
                )

                ReconnectStatusBanner(
                    reconnectState = btState.reconnectState,
                    onReconnectNow = onConnectDevice,
                    onDismiss = onCancelReconnect
                )

                BluetoothA2dpMusicCard(
                    btState = btState,
                    mediaState = mediaState,
                    onPlayPause = onMediaPlayPause,
                    onPrevious = onMediaPrevious,
                    onNext = onMediaNext,
                    onConfigureMediaAccess = onConfigureMediaAccess,
                    modifier = Modifier.weight(1f)
                )
            }

            BluetoothDevicesListColumn(
                btState = btState,
                onRequestPermissions = onRequestBluetoothPermissions,
                onConnect = onConnectDevice,
                onDisconnect = onDisconnectDevice,
                onPair = onPairDevice,
                onRequestForget = { pendingForgetDevice = it },
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
            )
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("connectivity_bluetooth_pane"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                BluetoothControlSummaryCard(
                    btState = btState,
                    onToggleBluetooth = onToggleBluetooth,
                    onStartScan = onStartScan,
                    onStopScan = onStopScan,
                    onOpenSystemBluetooth = onOpenSystemBluetooth,
                    onOpenVendorBluetoothApp = onOpenVendorBluetoothApp
                )
            }
            item {
                ReconnectStatusBanner(
                    reconnectState = btState.reconnectState,
                    onReconnectNow = onConnectDevice,
                    onDismiss = onCancelReconnect
                )
            }
            item {
                BluetoothA2dpMusicCard(
                    btState = btState,
                    mediaState = mediaState,
                    onPlayPause = onMediaPlayPause,
                    onPrevious = onMediaPrevious,
                    onNext = onMediaNext,
                    onConfigureMediaAccess = onConfigureMediaAccess
                )
            }
            item {
                BluetoothDevicesListColumn(
                    btState = btState,
                    onRequestPermissions = onRequestBluetoothPermissions,
                    onConnect = onConnectDevice,
                    onDisconnect = onDisconnectDevice,
                    onPair = onPairDevice,
                    onRequestForget = { pendingForgetDevice = it },
                    modifier = Modifier.height(340.dp)
                )
            }
        }
    }
}

@Composable
private fun BluetoothControlSummaryCard(
    btState: BluetoothConnectivityState,
    onToggleBluetooth: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onOpenSystemBluetooth: () -> Unit,
    onOpenVendorBluetoothApp: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bt_power_summary_card"),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (btState.isEnabled) palette.accent.copy(alpha = 0.20f)
                                else palette.panelElevated
                            )
                            .border(
                                1.dp,
                                if (btState.isEnabled) palette.accent.copy(alpha = 0.55f)
                                else palette.borderSubtle,
                                RoundedCornerShape(13.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                !btState.isEnabled -> Icons.Rounded.BluetoothDisabled
                                btState.connectedDevice != null -> Icons.Rounded.BluetoothConnected
                                btState.isScanning -> Icons.Rounded.BluetoothSearching
                                else -> Icons.Rounded.Bluetooth
                            },
                            contentDescription = stringResource(R.string.cd_bluetooth_status),
                            tint = if (btState.isEnabled) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column {
                        Text(
                            text = btState.connectedDevice?.displayName
                                ?: if (btState.isEnabled) {
                                    btState.adapterName.ifBlank { stringResource(R.string.connectivity_bt_power) }
                                } else {
                                    stringResource(R.string.connectivity_status_bt_off)
                                },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = btState.capabilities.summaryLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = btState.isEnabled,
                    onCheckedChange = { enabled ->
                        playUiClick()
                        onToggleBluetooth(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("bt_power_switch")
                )
            }

            // Profile badges when a device is connected
            btState.connectedDevice?.let { dev ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileStatusPill(
                        label = stringResource(R.string.connectivity_profile_hfp),
                        active = dev.isHfpConnected,
                        icon = Icons.Rounded.Call
                    )
                    ProfileStatusPill(
                        label = stringResource(R.string.connectivity_profile_a2dp),
                        active = dev.isA2dpConnected,
                        icon = Icons.Rounded.BluetoothAudio
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        if (btState.isScanning) onStopScan() else onStartScan()
                    },
                    enabled = btState.isEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("bt_scan_button")
                ) {
                    if (btState.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.connectivity_bt_stop_scan), maxLines = 1)
                    } else {
                        Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.connectivity_bt_scan), maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenSystemBluetooth()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("bt_open_system_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsBluetooth,
                        contentDescription = stringResource(R.string.connectivity_bt_system),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.connectivity_bt_system),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }

                btState.capabilities.detectedVendorStack?.let { vendor ->
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenVendorBluetoothApp(vendor.packageName)
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bt_open_vendor_stack_button")
                    ) {
                        Text(
                            text = stringResource(R.string.connectivity_bt_vendor_app),
                            color = palette.accent,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReconnectStatusBanner(
    reconnectState: BluetoothReconnectState,
    onReconnectNow: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (reconnectState is BluetoothReconnectState.Idle) return
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bt_reconnect_banner"),
        cornerRadius = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x28FFB74D))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFFFB74D),
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.connectivity_bt_lost_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    val subtitle = when (reconnectState) {
                        is BluetoothReconnectState.ConnectionLost -> reconnectState.deviceName
                        is BluetoothReconnectState.Reconnecting -> stringResource(
                            R.string.connectivity_bt_reconnecting,
                            reconnectState.deviceName,
                            reconnectState.attempt,
                            reconnectState.maxAttempts
                        )
                        BluetoothReconnectState.Idle -> ""
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val targetAddr = when (reconnectState) {
                    is BluetoothReconnectState.ConnectionLost -> reconnectState.deviceAddress
                    is BluetoothReconnectState.Reconnecting -> reconnectState.deviceAddress
                    BluetoothReconnectState.Idle -> ""
                }
                if (targetAddr.isNotBlank()) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            onReconnectNow(targetAddr)
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.connectivity_bt_reconnect_now), color = palette.accent)
                    }
                }
                TextButton(onClick = {
                    playUiClick()
                    onDismiss()
                }) {
                    Text(stringResource(R.string.connectivity_bt_cancel), color = palette.textSecondary)
                }
            }
        }
    }
}

/**
 * Integrated Bluetooth A2DP Music Player card displaying live MediaSession metadata, album art,
 * Bluetooth A2DP / Android Auto / Apple CarPlay status, and large tactile AVRCP transport controls.
 * Never pretends Bluetooth playback is active when no Bluetooth/Android Auto/CarPlay audio source
 * is connected.
 */
@Composable
fun BluetoothA2dpMusicCard(
    btState: BluetoothConnectivityState,
    mediaState: MediaUiState,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onConfigureMediaAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val sourceType = MediaSessionBridge.classifyExternalAudioSource(
        mediaState = mediaState,
        isBluetoothA2dpActive = btState.isA2dpActive,
        isBluetoothConnected = btState.connectedDevice != null
    )
    val hasAudioSource = sourceType != ExternalAudioSourceType.NONE
    val showLiveTrack = hasAudioSource && mediaState.isActiveSession && mediaState.hasTrackMetadata
    val showPlayingIcon = hasAudioSource && mediaState.isActiveSession && mediaState.isPlaying

    OemPanelCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bt_music_player_card"),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val headerIcon = when (sourceType) {
                        ExternalAudioSourceType.ANDROID_AUTO -> Icons.Rounded.DirectionsCar
                        ExternalAudioSourceType.APPLE_CARPLAY -> Icons.Rounded.Smartphone
                        ExternalAudioSourceType.BLUETOOTH_AUDIO -> Icons.Rounded.BluetoothAudio
                        ExternalAudioSourceType.NONE -> Icons.Rounded.BluetoothAudio
                    }
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = if (hasAudioSource) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when (sourceType) {
                            ExternalAudioSourceType.ANDROID_AUTO ->
                                stringResource(R.string.bt_music_source_android_auto)
                            ExternalAudioSourceType.APPLE_CARPLAY ->
                                stringResource(R.string.bt_music_source_apple_carplay)
                            else -> stringResource(R.string.connectivity_bt_music_title)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                }

                val statusText = when (sourceType) {
                    ExternalAudioSourceType.ANDROID_AUTO ->
                        mediaState.activeAppLabel.ifBlank { stringResource(R.string.media_open_android_auto_badge) }
                    ExternalAudioSourceType.APPLE_CARPLAY ->
                        mediaState.activeAppLabel.ifBlank { stringResource(R.string.media_open_apple_carplay_badge) }
                    ExternalAudioSourceType.BLUETOOTH_AUDIO ->
                        btState.connectedDevice?.displayName
                            ?: stringResource(R.string.connectivity_status_connected)
                    ExternalAudioSourceType.NONE ->
                        if (btState.isEnabled) {
                            stringResource(R.string.connectivity_status_not_connected)
                        } else {
                            stringResource(R.string.connectivity_status_bt_off)
                        }
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (sourceType) {
                        ExternalAudioSourceType.BLUETOOTH_AUDIO -> Color(0xFF4CD97B)
                        ExternalAudioSourceType.ANDROID_AUTO,
                        ExternalAudioSourceType.APPLE_CARPLAY -> palette.accent
                        ExternalAudioSourceType.NONE -> palette.textSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("bt_music_connection_status")
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                ) {
                    if (hasAudioSource && mediaState.albumArt != null) {
                        Image(
                            bitmap = mediaState.albumArt.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        OemAlbumArtPlaceholder(modifier = Modifier.fillMaxSize())
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    val displayedTitle = when {
                        showLiveTrack -> mediaState.trackTitle.ifBlank {
                            stringResource(R.string.media_no_music)
                        }
                        hasAudioSource -> stringResource(R.string.media_no_music)
                        else -> stringResource(R.string.bt_music_no_source_title)
                    }
                    val displayedSubtitle = when {
                        showLiveTrack -> mediaState.artistName.ifBlank {
                            mediaState.activeAppLabel.ifBlank {
                                stringResource(R.string.connectivity_bt_music_idle)
                            }
                        }
                        hasAudioSource -> stringResource(R.string.bt_music_ready_hint)
                        else -> stringResource(R.string.bt_music_no_source_desc)
                    }

                    Text(
                        text = displayedTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (hasAudioSource) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("bt_music_track_title")
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = displayedSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("bt_music_artist_name")
                    )
                    if (hasAudioSource && !mediaState.hasNotificationAccess) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = {
                                playUiClick()
                                onConfigureMediaAccess()
                            },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.connectivity_bt_music_sync_hint),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onPrevious()
                    },
                    enabled = hasAudioSource,
                    modifier = Modifier
                        .size(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("bt_music_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = if (hasAudioSource) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.38f),
                        modifier = Modifier.size(32.dp)
                    )
                }

                Button(
                    onClick = {
                        playUiClick()
                        onPlayPause()
                    },
                    enabled = hasAudioSource,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White,
                        disabledContainerColor = palette.panelElevated,
                        disabledContentColor = palette.textSecondary.copy(alpha = 0.45f)
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(60.dp)
                        .testTag("bt_music_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (showPlayingIcon) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        modifier = Modifier.size(32.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onNext()
                    },
                    enabled = hasAudioSource,
                    modifier = Modifier
                        .size(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("bt_music_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = if (hasAudioSource) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.38f),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BluetoothDevicesListColumn(
    btState: BluetoothConnectivityState,
    onRequestPermissions: () -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onPair: (String) -> Unit,
    onRequestForget: (BluetoothDeviceItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 18.dp
    ) {
        if (!btState.hasBluetoothConnectPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.connectivity_bt_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.connectivity_bt_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        playUiClick()
                        onRequestPermissions()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("bt_grant_permission_button")
                ) {
                    Text(stringResource(R.string.connectivity_bt_grant))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.connectivity_bt_paired_header),
                        style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.6.sp),
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (btState.pairedDevices.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.connectivity_bt_no_paired),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    items(btState.pairedDevices, key = { "paired_${it.address}" }) { device ->
                        PairedDeviceRow(
                            device = device,
                            onConnect = { onConnect(device.address) },
                            onDisconnect = { onDisconnect(device.address) },
                            onForget = { onRequestForget(device) }
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.connectivity_bt_nearby_header),
                            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.6.sp),
                            color = palette.textSecondary
                        )
                        if (btState.isScanning) {
                            Text(
                                text = stringResource(R.string.connectivity_bt_scanning),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                        }
                    }
                }

                if (btState.discoveredDevices.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.connectivity_bt_no_nearby),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    items(btState.discoveredDevices, key = { "nearby_${it.address}" }) { device ->
                        DiscoveredDeviceRow(
                            device = device,
                            onPair = { onPair(device.address) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PairedDeviceRow(
    device: BluetoothDeviceItem,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onForget: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (device.isConnected) palette.accent.copy(alpha = 0.14f)
                else palette.panelElevated.copy(alpha = 0.72f)
            )
            .border(
                1.dp,
                if (device.isConnected) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bt_paired_device_${device.address}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = deviceIconFor(device.kind),
            contentDescription = null,
            tint = if (device.isConnected) palette.accent else palette.iconPrimary,
            modifier = Modifier.size(26.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.displayName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val statusSummary = buildList {
                if (device.isConnected) add(stringResource(R.string.connectivity_status_connected))
                if (device.isHfpConnected) add(stringResource(R.string.connectivity_profile_hfp))
                if (device.isA2dpConnected) add(stringResource(R.string.connectivity_profile_a2dp))
            }.joinToString(" • ").ifBlank { device.address }
            Text(
                text = statusSummary,
                style = MaterialTheme.typography.bodySmall,
                color = if (device.isConnected) Color(0xFF4CD97B) else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (device.isConnected) {
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onDisconnect()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("bt_disconnect_${device.address}")
            ) {
                Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = palette.iconPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.connectivity_bt_disconnect), color = palette.textPrimary)
            }
        } else {
            Button(
                onClick = {
                    playUiClick()
                    onConnect()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("bt_connect_${device.address}")
            ) {
                Text(stringResource(R.string.connectivity_bt_connect))
            }
        }

        IconButton(
            onClick = {
                playUiClick()
                onForget()
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("bt_forget_${device.address}")
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.connectivity_bt_forget),
                tint = palette.textSecondary
            )
        }
    }
}

@Composable
private fun DiscoveredDeviceRow(
    device: BluetoothDeviceItem,
    onPair: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelElevated.copy(alpha = 0.55f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("bt_nearby_device_${device.address}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = deviceIconFor(device.kind),
            contentDescription = null,
            tint = palette.iconSubtle,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = device.address,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Button(
            onClick = {
                playUiClick()
                onPair()
            },
            enabled = device.bondStatus != BluetoothDeviceBondStatus.BONDING,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("bt_pair_${device.address}")
        ) {
            Text(
                if (device.bondStatus == BluetoothDeviceBondStatus.BONDING) {
                    stringResource(R.string.connectivity_bt_pairing)
                } else {
                    stringResource(R.string.connectivity_bt_pair)
                }
            )
        }
    }
}

@Composable
private fun ProfileStatusPill(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val palette = LocalAutoDeckTheme.current
    val color = if (active) Color(0xFF4CD97B) else palette.textSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

private fun deviceIconFor(kind: BluetoothDeviceKind) = when (kind) {
    BluetoothDeviceKind.PHONE -> Icons.Rounded.Smartphone
    BluetoothDeviceKind.AUDIO -> Icons.Rounded.Headphones
    BluetoothDeviceKind.CAR_AUDIO -> Icons.Rounded.DirectionsCar
    BluetoothDeviceKind.OTHER -> Icons.Rounded.Bluetooth
}
