package com.example.ui.splitscreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleCareOverallStatus
import com.example.data.VehicleProfile
import com.example.launcher.InstalledApp
import com.example.media.MediaUiState
import com.example.splitscreen.SplitPaneModule
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripComputerMath
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.widgets.ClockGalleryConfig
import com.example.ui.widgets.ClockGalleryFace
import com.example.widgets.WidgetWeatherSnapshot
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SplitPaneLiveData(
    val systemStatus: SystemStatusState,
    val volumeState: VolumeUiState,
    val mediaState: MediaUiState,
    val tripTelemetry: TripTelemetryState,
    val weather: WidgetWeatherSnapshot,
    val vehicleProfile: VehicleProfile,
    val clockGalleryConfig: ClockGalleryConfig,
    val installedApps: List<InstalledApp>
)

data class SplitPaneActions(
    val onMediaPrevious: () -> Unit = {},
    val onMediaPlayPause: () -> Unit = {},
    val onMediaNext: () -> Unit = {},
    val onToggleMute: () -> Unit = {},
    val onToggleDayNightTheme: () -> Unit = {},
    val onTriggerVoice: () -> Unit = {},
    val onOpenScreensaver: () -> Unit = {},
    val onLaunchApp: (InstalledApp) -> Unit = {},
    val onOpenLocationSettings: () -> Unit = {},
    val onRefreshWeather: () -> Unit = {},
    val onOpenFullModule: (SplitPaneModule) -> Unit = {}
)

@Composable
fun splitPaneModuleIcon(module: SplitPaneModule): ImageVector = when (module) {
    SplitPaneModule.CLOCK -> AutoDeckKiaVehicleMediaGlyphs.clock()
    SplitPaneModule.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    SplitPaneModule.TRIP -> AutoDeckKiaNavGlyphs.trip()
    SplitPaneModule.WEATHER -> AutoDeckKiaVehicleMediaGlyphs.cloud()
    SplitPaneModule.VEHICLE_CARE -> AutoDeckKiaVehicleMediaGlyphs.wrench()
    SplitPaneModule.CONNECTIVITY -> AutoDeckKiaVehicleMediaGlyphs.wifi(connected = true)
    SplitPaneModule.QUICK_CONTROLS -> AutoDeckKiaNavGlyphs.tune()
    SplitPaneModule.APP_SHORTCUTS -> AutoDeckKiaNavGlyphs.gridApps()
}

@Composable
fun SplitPaneBodyContent(
    module: SplitPaneModule,
    data: SplitPaneLiveData,
    actions: SplitPaneActions,
    modifier: Modifier = Modifier
) {
    when (module) {
        SplitPaneModule.CLOCK -> ClockPane(data.clockGalleryConfig, data.weather, modifier)
        SplitPaneModule.MUSIC -> MusicPane(data.mediaState, actions, modifier)
        SplitPaneModule.TRIP -> TripPane(data.tripTelemetry, actions.onOpenLocationSettings, modifier)
        SplitPaneModule.WEATHER -> WeatherPane(data.weather, actions.onRefreshWeather, modifier)
        SplitPaneModule.VEHICLE_CARE -> VehicleCarePane(data.vehicleProfile, modifier)
        SplitPaneModule.CONNECTIVITY -> ConnectivityPane(data.systemStatus, modifier)
        SplitPaneModule.QUICK_CONTROLS -> QuickControlsPane(data.volumeState, actions, modifier)
        SplitPaneModule.APP_SHORTCUTS -> AppShortcutsPane(data.installedApps, actions.onLaunchApp, modifier)
    }
}

@Composable
private fun ClockPane(
    clockConfig: ClockGalleryConfig,
    weather: WidgetWeatherSnapshot,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        ClockGalleryFace(
            config = clockConfig,
            weatherSnapshot = weather,
            heroLayout = false,
            compactMode = false,
            enableSmoothSweep = true,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun MusicPane(
    mediaState: MediaUiState,
    actions: SplitPaneActions,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val albumBitmap = remember(mediaState.albumArt) { mediaState.albumArt?.asImageBitmap() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.albumPlaceholderBg,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.size(60.dp)
            ) {
                if (albumBitmap != null) {
                    Image(
                        bitmap = albumBitmap,
                        contentDescription = mediaState.albumName.ifBlank { "Album art" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = mediaState.trackTitle.ifBlank { "No Active Track" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mediaState.artistName.ifBlank {
                        if (mediaState.activeAppLabel.isNotBlank()) mediaState.activeAppLabel
                        else "Play Bluetooth, USB, or a media app"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (mediaState.isPlaying) "Playing live" else if (mediaState.isActiveSession) "Paused" else "Idle",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (mediaState.isPlaying) palette.statusGreen else palette.textSecondary
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { mediaState.progressFraction },
                color = palette.accent,
                trackColor = palette.sliderInactive,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
            if (mediaState.durationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = TripComputerMath.formatDurationHms(mediaState.positionMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                    Text(
                        text = TripComputerMath.formatDurationHms(mediaState.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { playUiClick(); actions.onMediaPrevious() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("split_music_previous")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                    contentDescription = "Previous track",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Surface(
                onClick = { playUiClick(); actions.onMediaPlayPause() },
                shape = CircleShape,
                color = palette.accent,
                modifier = Modifier
                    .size(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("split_music_play_pause")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) {
                            AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                        },
                        contentDescription = if (mediaState.isPlaying) "Pause" else "Play",
                        tint = palette.onAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            IconButton(
                onClick = { playUiClick(); actions.onMediaNext() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("split_music_next")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                    contentDescription = "Next track",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun TripPane(
    telemetry: TripTelemetryState,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val statusText = when (telemetry.gpsStatus) {
        TripGpsStatus.LIVE -> "GPS Live"
        TripGpsStatus.SEARCHING -> "Searching for GPS signal"
        TripGpsStatus.GPS_DISABLED -> "Location / GPS turned off"
        TripGpsStatus.PERMISSION_REQUIRED -> "Location permission required"
        TripGpsStatus.GPS_UNAVAILABLE -> "GPS hardware unavailable"
    }
    val statusColor = when (telemetry.gpsStatus) {
        TripGpsStatus.LIVE -> palette.statusGreen
        TripGpsStatus.SEARCHING -> palette.warningAmber
        else -> palette.errorCoral
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (telemetry.hasGpsFix) String.format(Locale.US, "%.0f", telemetry.currentSpeedKmh) else "--",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 44.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            Text(
                text = "km/h",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaneStatTile(
                label = "Distance",
                value = if (telemetry.distanceKm > 0f) String.format(Locale.US, "%.2f km", telemetry.distanceKm) else "0.00 km",
                modifier = Modifier.weight(1f)
            )
            PaneStatTile(
                label = "Avg Speed",
                value = if (telemetry.averageSpeedKmh > 0f) String.format(Locale.US, "%.0f km/h", telemetry.averageSpeedKmh) else "--",
                modifier = Modifier.weight(1f)
            )
        }

        if (telemetry.gpsStatus == TripGpsStatus.GPS_DISABLED || telemetry.gpsStatus == TripGpsStatus.PERMISSION_REQUIRED) {
            OutlinedButton(
                onClick = { playUiClick(); onOpenLocationSettings() },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("split_trip_location_settings")
            ) {
                Text("Open Location Settings", maxLines = 1)
            }
        } else {
            Text(
                text = "Elapsed ${TripComputerMath.formatDurationHms(telemetry.elapsedMs)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun WeatherPane(
    weather: WidgetWeatherSnapshot,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val updatedLabel = remember(weather.updatedAtEpochMs) {
        if (weather.updatedAtEpochMs > 0L) {
            "Updated " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(weather.updatedAtEpochMs))
        } else {
            "No cached forecast yet"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = weather.locationLabel.ifBlank { "Location Unavailable" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        weather.isCachedOffline -> "Offline cached • $updatedLabel"
                        weather.isRefreshing -> "Refreshing..."
                        weather.hasFix -> updatedLabel
                        else -> weather.statusDetail.ifBlank { "Connect to refresh weather" }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (weather.isCachedOffline) palette.warningAmber else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { playUiClick(); onRefresh() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("split_weather_refresh")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = "Refresh weather",
                    tint = palette.accent
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.cloud(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = weather.temperatureC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "--°C",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = weather.conditionLabel.ifBlank { "Offline / No reading" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                weather.windKmh?.let { wind ->
                    Text(
                        text = String.format(Locale.US, "Wind %.0f km/h", wind),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleCarePane(
    vehicleProfile: VehicleProfile,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val summary = remember(vehicleProfile) {
        VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
    }
    val statusColor = when (summary.overallStatus) {
        VehicleCareOverallStatus.HEALTHY -> palette.statusGreen
        VehicleCareOverallStatus.EXPIRING_SOON -> palette.warningAmber
        VehicleCareOverallStatus.EXPIRED -> palette.errorCoral
        else -> palette.textSecondary
    }
    val odoText = if (vehicleProfile.odometerKm > 0) {
        "${NumberFormat.getIntegerInstance().format(vehicleProfile.odometerKm)} km"
    } else {
        "Not set"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = summary.vehicleName.ifBlank { "Vehicle Care" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = summary.overallStatus.name.replace('_', ' '),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaneStatTile("Odometer", odoText, Modifier.weight(1f))
            PaneStatTile("Attention", "${summary.attentionCount} item${if (summary.attentionCount == 1) "" else "s"}", Modifier.weight(1f))
        }

        summary.mostImportantUpcomingExpiry?.let { doc ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = doc.expiryDate.ifBlank { "No expiry date recorded" },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        } ?: Text(
            text = "Open Full View to manage PUC, Insurance, RC & service logs.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun ConnectivityPane(
    systemStatus: SystemStatusState,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ConnectivityStatusRow(
            label = "Wi-Fi",
            value = if (systemStatus.isWifiConnected) systemStatus.wifiSsid.ifBlank { "Connected" } else if (systemStatus.isWifiEnabled) "On • Not connected" else "Off",
            active = systemStatus.isWifiConnected,
            icon = AutoDeckKiaVehicleMediaGlyphs.wifi(connected = systemStatus.isWifiConnected)
        )
        ConnectivityStatusRow(
            label = "Bluetooth",
            value = if (systemStatus.isBluetoothConnected) "Connected" else if (systemStatus.isBluetoothEnabled) "Enabled" else "Off",
            active = systemStatus.isBluetoothConnected,
            icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = systemStatus.isBluetoothConnected)
        )
        ConnectivityStatusRow(
            label = "Mobile / Phone",
            value = when {
                systemStatus.isPhoneConnected -> "Phone linked"
                systemStatus.cellularNetworkConnected -> "Cellular active"
                else -> "Offline / Disconnected"
            },
            active = systemStatus.isPhoneConnected || systemStatus.cellularNetworkConnected,
            icon = AutoDeckKiaVehicleMediaGlyphs.phone(filled = systemStatus.isPhoneConnected)
        )
        ConnectivityStatusRow(
            label = "USB Storage",
            value = if (systemStatus.connectedUsbDeviceCount > 0) "${systemStatus.connectedUsbDeviceCount} mounted" else "None detected",
            active = systemStatus.connectedUsbDeviceCount > 0,
            icon = AutoDeckKiaVehicleMediaGlyphs.usb()
        )
        if (systemStatus.isBatteryPresent) {
            Text(
                text = "Power ${systemStatus.batteryPercent}%${if (systemStatus.isBatteryCharging) " • Charging" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun ConnectivityStatusRow(
    label: String,
    value: String,
    active: Boolean,
    icon: ImageVector
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, if (active) palette.accent.copy(alpha = 0.5f) else palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) palette.accent else palette.iconSubtle,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) palette.statusGreen else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickControlsPane(
    volumeState: VolumeUiState,
    actions: SplitPaneActions,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickControlTile(
                label = if (volumeState.isMuted) "Unmute" else "Mute",
                subtitle = "${volumeState.volumePercent}%",
                icon = AutoDeckKiaVehicleMediaGlyphs.volume(muted = volumeState.isMuted),
                active = !volumeState.isMuted,
                onClick = { playUiClick(); actions.onToggleMute() },
                testTag = "split_qc_mute",
                modifier = Modifier.weight(1f)
            )
            QuickControlTile(
                label = if (palette.isLightTheme) "Night Mode" else "Day Mode",
                subtitle = "Switch theme",
                icon = if (palette.isLightTheme) AutoDeckKiaVehicleMediaGlyphs.moon() else AutoDeckKiaVehicleMediaGlyphs.sun(),
                active = false,
                onClick = { playUiClick(); actions.onToggleDayNightTheme() },
                testTag = "split_qc_theme",
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickControlTile(
                label = "Voice",
                subtitle = "Assistant",
                icon = AutoDeckKiaVehicleMediaGlyphs.mic(),
                active = false,
                onClick = { playUiClick(); actions.onTriggerVoice() },
                testTag = "split_qc_voice",
                modifier = Modifier.weight(1f)
            )
            QuickControlTile(
                label = "Ambient",
                subtitle = "Screensaver",
                icon = AutoDeckKiaNavGlyphs.power(),
                active = false,
                onClick = { playUiClick(); actions.onOpenScreensaver() },
                testTag = "split_qc_ambient",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickControlTile(
    label: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(1.dp, if (active) palette.accent.copy(alpha = 0.6f) else palette.borderSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) palette.accent else palette.textPrimary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppShortcutsPane(
    installedApps: List<InstalledApp>,
    onLaunchApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val shortcuts = remember(installedApps) { installedApps.take(8) }
    if (shortcuts.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No installed apps detected yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        items(shortcuts, key = { "${it.packageName}/${it.activityName}" }) { app ->
            Surface(
                onClick = { playUiClick(); onLaunchApp(app) },
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StyledAppIcon(
                        drawable = app.icon,
                        contentDescription = app.label,
                        cacheKey = app.packageName,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun PaneStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
