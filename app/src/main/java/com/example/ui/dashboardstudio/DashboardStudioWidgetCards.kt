package com.example.ui.dashboardstudio

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FuelMileageRecord
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.WidgetWeatherSnapshot
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Live AutoDeck data snapshot consumed by both the Dashboard Studio Live Preview
 * and the Main Dashboard when a custom Dashboard Studio layout is active.
 */
@Immutable
data class DashboardStudioLiveSnapshot(
    val systemStatus: SystemStatusState = SystemStatusState(),
    val volumeState: VolumeUiState = VolumeUiState(),
    val mediaState: MediaUiState = MediaUiState(),
    val vehicleProfile: VehicleProfile = VehicleProfile(),
    val weatherSnapshot: WidgetWeatherSnapshot = WidgetWeatherSnapshot(),
    val mileageRecords: List<FuelMileageRecord> = emptyList(),
    val isDarkTheme: Boolean = true
)

@Immutable
data class DashboardStudioWidgetActions(
    val onOpenClockGallery: () -> Unit = {},
    val onOpenMusic: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onPreviousTrack: () -> Unit = {},
    val onNextTrack: () -> Unit = {},
    val onOpenVehicleCare: () -> Unit = {},
    val onOpenConnectivity: () -> Unit = {},
    val onOpenWeather: () -> Unit = {},
    val onAndroidAuto: () -> Unit = {},
    val onAppleCarPlay: () -> Unit = {},
    val onRadio: () -> Unit = {},
    val onPhone: () -> Unit = {},
    val onMaps: () -> Unit = {},
    val onApps: () -> Unit = {},
    val onToggleWifi: () -> Unit = {},
    val onToggleMute: () -> Unit = {},
    val onToggleDayNight: () -> Unit = {},
    val onOpenMileage: () -> Unit = {},
    val onOpenReminders: () -> Unit = {}
)

@Composable
fun DashboardStudioWidgetCard(
    item: DashboardStudioItem,
    snapshot: DashboardStudioLiveSnapshot,
    actions: DashboardStudioWidgetActions,
    compactDensity: Boolean,
    showTitle: Boolean,
    isPreview: Boolean,
    isSelected: Boolean,
    onPreviewSelect: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val pad = if (isPreview) 10.dp else if (compactDensity) 12.dp else 16.dp
    val corner = if (isPreview) 14.dp else 20.dp

    val borderStroke = when {
        isSelected -> BorderStroke(2.2.dp, palette.accent)
        item.type == DashboardStudioWidgetType.CLOCK -> BorderStroke(1.2.dp, palette.accent.copy(alpha = 0.48f))
        else -> BorderStroke(1.dp, palette.borderSubtle)
    }

    val cardBg = if (item.type == DashboardStudioWidgetType.CLOCK) {
        Brush.linearGradient(
            listOf(palette.accentContainer.copy(alpha = 0.72f), palette.panelElevated)
        )
    } else {
        Brush.linearGradient(
            listOf(palette.panelElevated, palette.panelMid)
        )
    }

    Surface(
        shape = RoundedCornerShape(corner),
        color = palette.panelElevated,
        border = borderStroke,
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(cardBg)
            .animateContentSize()
            .then(
                if (isPreview && onPreviewSelect != null) {
                    Modifier.clickable {
                        playUiClick()
                        onPreviewSelect()
                    }
                } else {
                    Modifier
                }
            )
            .testTag(if (isPreview) "studio_preview_widget_${item.id}" else "home_studio_widget_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cardBg)
                .padding(pad)
        ) {
            when (item.type) {
                DashboardStudioWidgetType.CLOCK -> ClockStudioWidget(
                    systemStatus = snapshot.systemStatus,
                    isPreview = isPreview,
                    isLarge = item.size == DashboardWidgetSize.LARGE || item.size == DashboardWidgetSize.WIDE || item.size == DashboardWidgetSize.FULL,
                    showTitle = showTitle,
                    onClick = { if (!isPreview) { playUiClick(); actions.onOpenClockGallery() } }
                )
                DashboardStudioWidgetType.MUSIC_PLAYER -> MusicStudioWidget(
                    media = snapshot.mediaState,
                    isPreview = isPreview,
                    isCompact = item.size == DashboardWidgetSize.SMALL || compactDensity,
                    showTitle = showTitle,
                    actions = actions
                )
                DashboardStudioWidgetType.VEHICLE_INFO -> VehicleInfoStudioWidget(
                    profile = snapshot.vehicleProfile,
                    isPreview = isPreview,
                    showTitle = showTitle,
                    onClick = { if (!isPreview) { playUiClick(); actions.onOpenVehicleCare() } }
                )
                DashboardStudioWidgetType.CONNECTIVITY -> ConnectivityStudioWidget(
                    status = snapshot.systemStatus,
                    isPreview = isPreview,
                    showTitle = showTitle,
                    onClick = { if (!isPreview) { playUiClick(); actions.onOpenConnectivity() } }
                )
                DashboardStudioWidgetType.WEATHER -> WeatherStudioWidget(
                    weather = snapshot.weatherSnapshot,
                    isPreview = isPreview,
                    showTitle = showTitle,
                    onClick = { if (!isPreview) { playUiClick(); actions.onOpenWeather() } }
                )
                DashboardStudioWidgetType.SHORTCUTS -> ShortcutsStudioWidget(
                    isPreview = isPreview,
                    isCompact = item.size == DashboardWidgetSize.SMALL || isPreview,
                    showTitle = showTitle,
                    actions = actions
                )
                DashboardStudioWidgetType.QUICK_CONTROLS -> QuickControlsStudioWidget(
                    status = snapshot.systemStatus,
                    volume = snapshot.volumeState,
                    isDarkTheme = snapshot.isDarkTheme,
                    isPreview = isPreview,
                    showTitle = showTitle,
                    actions = actions
                )
                DashboardStudioWidgetType.TRIP_MILEAGE -> TripMileageStudioWidget(
                    records = snapshot.mileageRecords,
                    isPreview = isPreview,
                    showTitle = showTitle,
                    onClick = { if (!isPreview) { playUiClick(); actions.onOpenMileage() } }
                )
                DashboardStudioWidgetType.REMINDERS -> RemindersStudioWidget(
                    profile = snapshot.vehicleProfile,
                    isPreview = isPreview,
                    showTitle = showTitle,
                    onClick = { if (!isPreview) { playUiClick(); actions.onOpenReminders() } }
                )
            }

            if (isPreview && isSelected) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = palette.accent,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = item.size.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = palette.onAccent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetEyebrowHeader(
    icon: ImageVector,
    label: String,
    isPreview: Boolean,
    trailing: String? = null
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(if (isPreview) 13.dp else 16.dp)
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (isPreview) 9.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            ),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isPreview) 9.sp else 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = palette.accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ClockStudioWidget(
    systemStatus: SystemStatusState,
    isPreview: Boolean,
    isLarge: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val timeText = remember(systemStatus.formattedTime, nowMs) {
        systemStatus.formattedTime.ifBlank {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMs))
        }
    }
    val dateText = remember(systemStatus.formattedDate, nowMs) {
        systemStatus.formattedDate.ifBlank {
            SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(nowMs))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.clock(filled = true),
                label = "Clock",
                isPreview = isPreview
            )
        } else {
            Spacer(Modifier.height(1.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = when {
                        isPreview && isLarge -> 26.sp
                        isPreview -> 20.sp
                        isLarge -> 44.sp
                        else -> 32.sp
                    },
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = palette.textPrimary,
                maxLines = 1
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = if (isPreview) 10.sp else 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun MusicStudioWidget(
    media: MediaUiState,
    isPreview: Boolean,
    isCompact: Boolean,
    showTitle: Boolean,
    actions: DashboardStudioWidgetActions
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val hasTrack = media.trackTitle.isNotBlank()
    val title = if (hasTrack) media.trackTitle else "Ready to play"
    val subtitle = when {
        media.artistName.isNotBlank() -> media.artistName
        media.activeAppLabel.isNotBlank() -> media.activeAppLabel
        else -> "Open USB or Bluetooth Music"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable { playUiClick(); actions.onOpenMusic() } else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                label = "Music Player",
                isPreview = isPreview,
                trailing = if (media.isPlaying) "PLAYING" else media.activeAppLabel.ifBlank { null }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isPreview) 8.dp else 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isPreview) 30.dp else 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                    contentDescription = "Music artwork",
                    tint = palette.accent,
                    modifier = Modifier.size(if (isPreview) 16.dp else 22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = if (isPreview) 11.sp else 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isPreview) 9.sp else 12.sp),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!isPreview && !isCompact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { playUiClick(); actions.onPreviousTrack() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                        contentDescription = "Previous track",
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    onClick = { playUiClick(); actions.onPlayPause() },
                    shape = CircleShape,
                    color = palette.accent,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (media.isPlaying) {
                                AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                            },
                            contentDescription = if (media.isPlaying) "Pause" else "Play",
                            tint = palette.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { playUiClick(); actions.onNextTrack() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                        contentDescription = "Next track",
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else if (isPreview) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (media.isPlaying) {
                            AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                        },
                        contentDescription = null,
                        tint = palette.onAccent,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleInfoStudioWidget(
    profile: VehicleProfile,
    isPreview: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val summary = remember(profile) { VehicleCareHealthCalculator.computeLocalSummary(profile) }
    val title = listOf(profile.manufacturer, profile.model).filter { it.isNotBlank() }.joinToString(" ")
        .ifBlank { "Hyundai Creta" }
    val odometerLabel = if (profile.odometerKm > 0) "${profile.odometerKm} km" else "Set odometer"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                label = "Vehicle",
                isPreview = isPreview,
                trailing = if (summary.attentionCount > 0) "${summary.attentionCount} due" else "OK"
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = if (isPreview) 11.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = profile.registrationNumber.ifBlank { "Tap to configure profile" },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isPreview) 9.sp else 12.sp),
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = odometerLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isPreview) 9.sp else 12.sp),
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ConnectivityStudioWidget(
    status: SystemStatusState,
    isPreview: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val btText = when {
        !status.hasBluetoothAdapter -> "BT N/A"
        status.isBluetoothConnected -> "BT Connected"
        status.isBluetoothEnabled -> "BT On"
        else -> "BT Off"
    }
    val wifiText = when {
        status.isWifiConnected -> status.wifiSsid.ifBlank { "Wi-Fi On" }
        status.isWifiEnabled -> "Wi-Fi Ready"
        else -> "Wi-Fi Off"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = status.isBluetoothConnected),
                label = "Connectivity",
                isPreview = isPreview
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(if (isPreview) 3.dp else 6.dp)) {
            StatusPillLine(
                icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = status.isBluetoothConnected),
                text = btText,
                active = status.isBluetoothConnected || status.isBluetoothEnabled,
                isPreview = isPreview
            )
            StatusPillLine(
                icon = AutoDeckKiaVehicleMediaGlyphs.wifi(connected = status.isWifiConnected),
                text = wifiText,
                active = status.isWifiConnected,
                isPreview = isPreview
            )
            if (status.isHotspotEnabled || status.connectedUsbDeviceCount > 0) {
                StatusPillLine(
                    icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                    text = if (status.connectedUsbDeviceCount > 0) {
                        "${status.connectedUsbDeviceCount} USB"
                    } else {
                        "Hotspot On"
                    },
                    active = true,
                    isPreview = isPreview
                )
            }
        }
        Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun StatusPillLine(
    icon: ImageVector,
    text: String,
    active: Boolean,
    isPreview: Boolean
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) palette.accent else palette.textSecondary,
            modifier = Modifier.size(if (isPreview) 11.dp else 15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (isPreview) 9.sp else 12.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (active) palette.textPrimary else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WeatherStudioWidget(
    weather: WidgetWeatherSnapshot,
    isPreview: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val hasReading = weather.temperatureC != null
    val tempLabel = weather.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°"
    val condition = when {
        hasReading && weather.conditionLabel.isNotBlank() -> weather.conditionLabel
        hasReading && weather.isCachedOffline -> "Cached reading"
        weather.isOnline -> "Tap to fetch forecast"
        else -> "Offline placeholder"
    }
    val subLabel = when {
        weather.locationLabel.isNotBlank() -> weather.locationLabel
        hasReading && weather.isCachedOffline -> "Saved offline"
        else -> "Weather Centre"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.cloud(filled = true),
                label = "Weather",
                isPreview = isPreview,
                trailing = if (weather.isCachedOffline) "CACHED" else if (!hasReading) "OFFLINE" else null
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tempLabel,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (isPreview) 18.sp else 28.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (hasReading) palette.textPrimary else palette.textSecondary,
                maxLines = 1
            )
            Text(
                text = condition,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isPreview) 9.sp else 12.sp),
                color = if (hasReading) palette.accent else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = subLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isPreview) 9.sp else 11.sp),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class StudioShortcutSpec(
    val key: String,
    val label: String,
    val icon: @Composable () -> ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun ShortcutsStudioWidget(
    isPreview: Boolean,
    isCompact: Boolean,
    showTitle: Boolean,
    actions: DashboardStudioWidgetActions
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val shortcuts = remember(actions, isCompact) {
        val all = listOf(
            StudioShortcutSpec("aa", "Auto", { AutoDeckKiaVehicleMediaGlyphs.projection(filled = true) }, actions.onAndroidAuto),
            StudioShortcutSpec("cp", "CarPlay", { AutoDeckKiaVehicleMediaGlyphs.smartphone(filled = true) }, actions.onAppleCarPlay),
            StudioShortcutSpec("radio", "Radio", { AutoDeckKiaVehicleMediaGlyphs.radio(filled = true) }, actions.onRadio),
            StudioShortcutSpec("phone", "Phone", { AutoDeckKiaVehicleMediaGlyphs.phone(filled = true) }, actions.onPhone),
            StudioShortcutSpec("maps", "Maps", { AutoDeckKiaNavGlyphs.navigation(filled = true) }, actions.onMaps),
            StudioShortcutSpec("apps", "Apps", { AutoDeckKiaNavGlyphs.gridApps() }, actions.onApps)
        )
        if (isCompact) all.take(4) else all
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaNavGlyphs.gridApps(),
                label = "Shortcuts",
                isPreview = isPreview
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isPreview) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            shortcuts.forEach { spec ->
                Surface(
                    onClick = {
                        if (!isPreview) {
                            playUiClick()
                            spec.onClick()
                        }
                    },
                    shape = RoundedCornerShape(if (isPreview) 8.dp else 14.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .then(if (!isPreview) Modifier.minimumInteractiveComponentSize() else Modifier)
                        .testTag(if (isPreview) "studio_preview_shortcut_${spec.key}" else "home_studio_shortcut_${spec.key}")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = if (isPreview) 5.dp else 10.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isPreview) 2.dp else 4.dp)
                    ) {
                        Icon(
                            imageVector = spec.icon(),
                            contentDescription = spec.label,
                            tint = palette.accent,
                            modifier = Modifier.size(if (isPreview) 13.dp else 20.dp)
                        )
                        Text(
                            text = spec.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isPreview) 8.sp else 11.sp),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickControlsStudioWidget(
    status: SystemStatusState,
    volume: VolumeUiState,
    isDarkTheme: Boolean,
    isPreview: Boolean,
    showTitle: Boolean,
    actions: DashboardStudioWidgetActions
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val muted = volume.isMuted || volume.volumePercent == 0

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaNavGlyphs.layers(filled = true),
                label = "Quick Controls",
                isPreview = isPreview
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isPreview) 4.dp else 8.dp)
        ) {
            listOf(
                Triple("Wi-Fi", AutoDeckKiaVehicleMediaGlyphs.wifi(connected = status.isWifiConnected), Pair(status.isWifiConnected, actions.onToggleWifi)),
                Triple("BT", AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = status.isBluetoothConnected), Pair(status.isBluetoothConnected, actions.onOpenConnectivity)),
                Triple(if (muted) "Muted" else "Sound", AutoDeckKiaVehicleMediaGlyphs.volume(muted = muted), Pair(!muted, actions.onToggleMute)),
                Triple(if (isDarkTheme) "Night" else "Day", if (isDarkTheme) AutoDeckKiaVehicleMediaGlyphs.moon(filled = true) else AutoDeckKiaVehicleMediaGlyphs.sun(filled = true), Pair(isDarkTheme, actions.onToggleDayNight))
            ).forEach { (label, icon, pair) ->
                val (active, onTap) = pair
                Surface(
                    onClick = { if (!isPreview) { playUiClick(); onTap() } },
                    shape = RoundedCornerShape(if (isPreview) 8.dp else 12.dp),
                    color = if (active) palette.accentContainer else palette.panelMid,
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .then(if (!isPreview) Modifier.minimumInteractiveComponentSize() else Modifier)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = if (isPreview) 5.dp else 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (active) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(if (isPreview) 13.dp else 18.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isPreview) 8.sp else 11.sp),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TripMileageStudioWidget(
    records: List<FuelMileageRecord>,
    isPreview: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val analytics = remember(records) { VehicleFinanceEngine.computeMileageAnalytics(records) }
    val avgLabel = analytics.averageKmPerLitre?.let { String.format(Locale.US, "%.1f", it) } ?: "--"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                label = "Mileage",
                isPreview = isPreview
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (analytics.averageKmPerLitre != null) "$avgLabel km/L" else "No logs yet",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (isPreview) 12.sp else 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (analytics.averageKmPerLitre != null) palette.textPrimary else palette.textSecondary,
                maxLines = 1
            )
            Text(
                text = if (records.isEmpty()) "Open Mileage Logbook" else "${records.size} fuel entries",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isPreview) 9.sp else 11.sp),
                color = palette.textSecondary,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun RemindersStudioWidget(
    profile: VehicleProfile,
    isPreview: Boolean,
    showTitle: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val summary = remember(profile) { VehicleCareHealthCalculator.computeLocalSummary(profile) }
    val pendingReminders = remember(profile.reminders) { profile.reminders.count { !it.isCompleted } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!isPreview) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (showTitle) {
            WidgetEyebrowHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.bell(),
                label = "Reminders",
                isPreview = isPreview,
                trailing = if (summary.attentionCount > 0) "${summary.attentionCount} alerts" else "Clear"
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    summary.attentionCount > 0 -> "${summary.attentionCount} item(s) need attention"
                    pendingReminders > 0 -> "$pendingReminders upcoming reminder(s)"
                    else -> "All vehicle checks up to date"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = if (isPreview) 11.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (profile.nextServiceDate.isNotBlank()) {
                    "Next service: ${profile.nextServiceDate}"
                } else {
                    "Tap to manage Driving Reminders"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isPreview) 9.sp else 12.sp),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(1.dp))
    }
}
