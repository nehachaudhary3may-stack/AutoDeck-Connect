package com.example.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CoreDocumentKind
import com.example.data.DocumentExpiryStatus
import com.example.data.FuelMileageRecord
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleMaintenanceTracker
import com.example.data.VehicleProfile
import com.example.maps.AutoDeckMapsUiState
import com.example.media.MediaUiState
import com.example.notifications.SmartNotificationUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripComputerMath
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voice.WakeWordUiState
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.ClockMusicSlotMode
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.SmartStackConfig
import com.example.widgets.WidgetCalendarSnapshot
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetWeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WidgetDashboardDataSnapshot(
    val systemStatus: SystemStatusState = SystemStatusState(),
    val volumeState: VolumeUiState = VolumeUiState(),
    val mediaState: MediaUiState = MediaUiState(),
    val usbStorageCount: Int = 0,
    val vehicleProfile: VehicleProfile = VehicleProfile(),
    val mapsState: AutoDeckMapsUiState = AutoDeckMapsUiState(),
    val wakeWordState: WakeWordUiState = WakeWordUiState(),
    val weather: WidgetWeatherSnapshot = WidgetWeatherSnapshot(),
    val calendar: WidgetCalendarSnapshot = WidgetCalendarSnapshot(),
    val notificationsState: SmartNotificationUiState = SmartNotificationUiState(),
    val smartStackConfig: SmartStackConfig = SmartStackConfig(),
    val clockGalleryConfig: ClockGalleryConfig = ClockGalleryConfig(),
    val mileageRecords: List<FuelMileageRecord> = emptyList(),
    val tripTelemetry: TripTelemetryState = TripTelemetryState()
)

data class WidgetDashboardActions(
    val onOpenVehicleCare: () -> Unit = {},
    val onOpenDocumentCentre: () -> Unit = {},
    val onOpenInfoMaintenance: () -> Unit = {},
    val onOpenMusic: () -> Unit = {},
    val onPlayPauseMusic: () -> Unit = {},
    val onNextTrack: () -> Unit = {},
    val onOpenConnectivity: () -> Unit = {},
    val onToggleWifi: () -> Unit = {},
    val onOpenHotspot: () -> Unit = {},
    val onToggleMute: () -> Unit = {},
    val onOpenMaps: () -> Unit = {},
    val onTriggerVoice: () -> Unit = {},
    val onRefreshWeather: () -> Unit = {},
    val onRequestCalendarPermission: () -> Unit = {},
    val onRequestLocationPermission: () -> Unit = {},
    val onOpenNotifications: () -> Unit = {},
    val onOpenMileageStudio: () -> Unit = {},
    val onOpenTripComputer: () -> Unit = {}
)

fun widgetTypeIcon(type: AutoDeckWidgetType): ImageVector = when (type) {
    AutoDeckWidgetType.WEATHER -> AutoDeckKiaVehicleMediaGlyphs.cloud()
    AutoDeckWidgetType.ANALOG_CLOCK -> AutoDeckKiaVehicleMediaGlyphs.clock(filled = true)
    AutoDeckWidgetType.DIGITAL_CLOCK -> AutoDeckKiaVehicleMediaGlyphs.clock()
    AutoDeckWidgetType.DATE_DAY -> AutoDeckKiaNavGlyphs.calendar()
    AutoDeckWidgetType.VEHICLE_INFO -> AutoDeckKiaVehicleMediaGlyphs.car()
    AutoDeckWidgetType.PUC_STATUS -> AutoDeckKiaNavGlyphs.shield(filled = true)
    AutoDeckWidgetType.INSURANCE_STATUS -> AutoDeckKiaNavGlyphs.shield()
    AutoDeckWidgetType.RC_FITNESS_STATUS -> AutoDeckKiaVehicleMediaGlyphs.document()
    AutoDeckWidgetType.MUSIC_PLAYER -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    AutoDeckWidgetType.CONNECTIVITY -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true)
    AutoDeckWidgetType.NAVIGATION_PREVIEW -> AutoDeckKiaNavGlyphs.navigation()
    AutoDeckWidgetType.ETA -> AutoDeckKiaNavGlyphs.locationPin(filled = true)
    AutoDeckWidgetType.DEVICE_BATTERY -> AutoDeckKiaVehicleMediaGlyphs.battery()
    AutoDeckWidgetType.CALENDAR -> AutoDeckKiaNavGlyphs.calendar()
    AutoDeckWidgetType.QUICK_CONTROLS -> AutoDeckKiaNavGlyphs.tune()
    AutoDeckWidgetType.CRETA_VOICE -> AutoDeckKiaVehicleMediaGlyphs.voiceWave()
    AutoDeckWidgetType.MAINTENANCE_REMINDERS -> AutoDeckKiaVehicleMediaGlyphs.wrench()
    AutoDeckWidgetType.NOTIFICATIONS -> AutoDeckKiaVehicleMediaGlyphs.bell(muted = false)
    AutoDeckWidgetType.SMART_STACK -> AutoDeckKiaNavGlyphs.layers(filled = true)
    AutoDeckWidgetType.MILEAGE_SUMMARY -> AutoDeckKiaVehicleMediaGlyphs.fuel()
    AutoDeckWidgetType.TRIP_COMPUTER -> AutoDeckKiaNavGlyphs.trip()
}

@Composable
fun AutoDeckWidgetTile(
    placement: DashboardWidgetPlacement,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    isEditMode: Boolean,
    onMove: (Int) -> Unit,
    onCycleSize: () -> Unit,
    onRemove: () -> Unit,
    onReplace: () -> Unit = {},
    onConfigureSmartStack: () -> Unit = {},
    clockMusicSlotMode: ClockMusicSlotMode = ClockMusicSlotMode.CLOCK,
    onManualClockMusicToggle: (ClockMusicSlotMode) -> Unit = {},
    analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val cardShape = RoundedCornerShape(18.dp)
    val isSwappedToMusic = placement.type.isClockWidget && clockMusicSlotMode == ClockMusicSlotMode.MUSIC
    val hasMediaLoaded = data.mediaState.isActiveSession || data.mediaState.trackTitle.isNotBlank()

    val onPrimaryClick: () -> Unit = when {
        isSwappedToMusic -> actions.onOpenMusic
        placement.type == AutoDeckWidgetType.WEATHER -> actions.onRefreshWeather
        placement.type.isClockWidget || placement.type == AutoDeckWidgetType.DATE_DAY -> { {} }
        placement.type == AutoDeckWidgetType.VEHICLE_INFO -> actions.onOpenInfoMaintenance
        placement.type == AutoDeckWidgetType.PUC_STATUS ||
            placement.type == AutoDeckWidgetType.INSURANCE_STATUS ||
            placement.type == AutoDeckWidgetType.RC_FITNESS_STATUS -> actions.onOpenDocumentCentre
        placement.type == AutoDeckWidgetType.MUSIC_PLAYER -> actions.onOpenMusic
        placement.type == AutoDeckWidgetType.CONNECTIVITY -> actions.onOpenConnectivity
        placement.type == AutoDeckWidgetType.NAVIGATION_PREVIEW ||
            placement.type == AutoDeckWidgetType.ETA -> actions.onOpenMaps
        placement.type == AutoDeckWidgetType.DEVICE_BATTERY ||
            placement.type == AutoDeckWidgetType.QUICK_CONTROLS -> actions.onOpenConnectivity
        placement.type == AutoDeckWidgetType.CALENDAR -> {
            if (!data.calendar.hasPermission) actions.onRequestCalendarPermission else ({})
        }
        placement.type == AutoDeckWidgetType.CRETA_VOICE -> actions.onTriggerVoice
        placement.type == AutoDeckWidgetType.NOTIFICATIONS -> actions.onOpenNotifications
        placement.type == AutoDeckWidgetType.SMART_STACK -> onConfigureSmartStack
        placement.type == AutoDeckWidgetType.MILEAGE_SUMMARY -> actions.onOpenMileageStudio
        placement.type == AutoDeckWidgetType.TRIP_COMPUTER -> actions.onOpenTripComputer
        else -> actions.onOpenInfoMaintenance
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(placement.spanSize.minHeightDp.dp)
            .clip(cardShape)
            .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
            .border(
                BorderStroke(
                    width = when {
                        isSelected -> 2.4.dp
                        isEditMode -> 1.5.dp
                        else -> 1.dp
                    },
                    color = when {
                        isSelected -> palette.accent
                        isEditMode -> palette.accent.copy(alpha = 0.72f)
                        else -> palette.borderSubtle
                    }
                ),
                cardShape
            )
            .clickable(enabled = !isEditMode) {
                playUiClick()
                onPrimaryClick()
            }
            .padding(14.dp)
            .testTag("widget_card_${placement.type.key}"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Card header row + optional edit controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isSwappedToMusic) AutoDeckKiaVehicleMediaGlyphs.musicNote() else widgetTypeIcon(placement.type),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isSwappedToMusic) AutoDeckWidgetType.MUSIC_PLAYER.title else placement.type.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isEditMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { playUiClick(); onMove(-1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_move_left_${placement.id}")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.chevronLeft(), contentDescription = "Move earlier", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { playUiClick(); onReplace() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_replace_${placement.id}")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = "Replace widget", tint = palette.accent, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = { playUiClick(); onCycleSize() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_resize_${placement.id}")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.expand(), contentDescription = "Resize ${placement.spanSize.shortLabel}", tint = palette.accent, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = { playUiClick(); onMove(1) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_move_right_${placement.id}")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.chevronRight(), contentDescription = "Move later", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { playUiClick(); onRemove() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_remove_${placement.id}")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Remove", tint = palette.errorCoral, modifier = Modifier.size(18.dp))
                    }
                }
            } else if (placement.type.isClockWidget && (isSwappedToMusic || hasMediaLoaded)) {
                val targetMode = if (isSwappedToMusic) ClockMusicSlotMode.CLOCK else ClockMusicSlotMode.MUSIC
                Surface(
                    onClick = { playUiClick(); onManualClockMusicToggle(targetMode) },
                    shape = RoundedCornerShape(50),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_swap_toggle_${placement.id}")
                ) {
                    Text(
                        text = stringResource(
                            if (isSwappedToMusic) R.string.widgets_swap_show_clock else R.string.widgets_swap_show_music
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Widget specific body
        WidgetTileBody(
            placement = placement,
            data = data,
            actions = actions,
            isSwappedToMusic = isSwappedToMusic,
            analogClockStyleConfig = analogClockStyleConfig,
            isEditMode = isEditMode,
            onConfigureSmartStack = onConfigureSmartStack,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun WidgetTileBody(
    placement: DashboardWidgetPlacement,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    isSwappedToMusic: Boolean = false,
    analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    isEditMode: Boolean = false,
    onConfigureSmartStack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
        if (isSwappedToMusic) {
            val m = data.mediaState
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("widget_clock_swapped_to_music"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = m.trackTitle.ifBlank { stringResource(R.string.music_no_track_selected) },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(m.artistName, m.activeAppLabel).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { if (m.isPlaying) "Playing" else "Paused" },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { playUiClick(); actions.onPlayPauseMusic() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (m.isPlaying) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = palette.accent
                    )
                }
                IconButton(
                    onClick = { playUiClick(); actions.onNextTrack() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = palette.textPrimary
                    )
                }
            }
            return@Box
        }

        if (placement.type == AutoDeckWidgetType.SMART_STACK) {
            SmartStackWidgetBody(
                config = data.smartStackConfig,
                spanSize = placement.spanSize,
                data = data,
                actions = actions,
                analogClockStyleConfig = analogClockStyleConfig,
                isEditMode = isEditMode,
                onOpenConfigure = onConfigureSmartStack
            )
            return@Box
        }

        WidgetTileBodyContent(
            type = placement.type,
            spanSize = placement.spanSize,
            data = data,
            actions = actions,
            analogClockStyleConfig = analogClockStyleConfig,
            isPreviewOnly = false
        )
    }
}

@Composable
internal fun WidgetTileBodyContent(
    type: AutoDeckWidgetType,
    spanSize: WidgetSpanSize,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    isPreviewOnly: Boolean = false
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val docs = VehicleCareHealthCalculator.computeLocalSummary(data.vehicleProfile).trackedDocuments

    when (type) {
            AutoDeckWidgetType.ANALOG_CLOCK -> {
                if (data.clockGalleryConfig.displayTargets.showOnWidgetDashboard) {
                    ClockGalleryFace(
                        config = data.clockGalleryConfig,
                        weatherSnapshot = data.weather,
                        compactMode = spanSize == WidgetSpanSize.COMPACT_1X1,
                        isPreview = isPreviewOnly,
                        enableSmoothSweep = !isPreviewOnly
                    )
                } else {
                    AnalogClockWidgetFace(
                        showDigitalReadout = spanSize != WidgetSpanSize.COMPACT_1X1,
                        styleConfig = analogClockStyleConfig
                    )
                }
            }
            AutoDeckWidgetType.WEATHER -> {
                val w = data.weather
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = w.temperatureC?.let { "${it.toInt()}°C • ${w.conditionLabel}" } ?: "--°C",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = w.locationLabel.ifBlank {
                                if (!w.hasLocationPermission) stringResource(R.string.widgets_weather_need_location)
                                else w.statusDetail
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = w.statusDetail.ifBlank { stringResource(R.string.widgets_weather_no_cache) },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (w.isCachedOffline) palette.warningAmber else palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!w.hasLocationPermission && w.isOnline) {
                            OutlinedButton(
                                onClick = { playUiClick(); actions.onRequestLocationPermission() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(stringResource(R.string.quick_brightness_allow), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(
                            onClick = { playUiClick(); actions.onRefreshWeather() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = "Refresh weather", tint = palette.accent)
                        }
                    }
                }
            }

            AutoDeckWidgetType.DIGITAL_CLOCK -> {
                val galleryCfg = data.clockGalleryConfig
                if (galleryCfg.displayTargets.showOnWidgetDashboard &&
                    galleryCfg.selectedFaceId.category != ClockGalleryCategory.ANALOG
                ) {
                    ClockGalleryFace(
                        config = galleryCfg,
                        weatherSnapshot = data.weather,
                        compactMode = spanSize == WidgetSpanSize.COMPACT_1X1,
                        isPreview = isPreviewOnly,
                        enableSmoothSweep = false
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = data.systemStatus.formattedTime.ifBlank { "--:--" },
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.brand_autodeck_2),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }
            }

            AutoDeckWidgetType.DATE_DAY -> {
                val now = System.currentTimeMillis()
                val dayName = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(now))
                val fullDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(now))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent,
                        maxLines = 1
                    )
                    Text(
                        text = fullDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }

            AutoDeckWidgetType.VEHICLE_INFO -> {
                val vp = data.vehicleProfile
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "${vp.manufacturingYear} ${vp.manufacturer} ${vp.model} ${vp.variant}".trim(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${vp.registrationNumber.ifBlank { "Reg Pending" }} • ${vp.vehicleColour} • ${vp.fuelType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Odometer: ${vp.odometerKm} km",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.accent
                    )
                }
            }

            AutoDeckWidgetType.PUC_STATUS -> DocumentStatusWidgetBody(docs.firstOrNull { it.coreKind == CoreDocumentKind.PUC })
            AutoDeckWidgetType.INSURANCE_STATUS -> DocumentStatusWidgetBody(docs.firstOrNull { it.coreKind == CoreDocumentKind.INSURANCE })
            AutoDeckWidgetType.RC_FITNESS_STATUS -> DocumentStatusWidgetBody(docs.firstOrNull { it.coreKind == CoreDocumentKind.RC_FITNESS })

            AutoDeckWidgetType.MUSIC_PLAYER -> {
                val m = data.mediaState
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = m.trackTitle.ifBlank { stringResource(R.string.music_no_track_selected) },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(m.artistName, m.activeAppLabel).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Tap to open media" },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { playUiClick(); actions.onPlayPauseMusic() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (m.isPlaying) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = palette.accent
                            )
                        }
                        IconButton(
                            onClick = { playUiClick(); actions.onNextTrack() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = palette.textPrimary
                            )
                        }
                    }
                }
            }

            AutoDeckWidgetType.CONNECTIVITY -> {
                val s = data.systemStatus
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = when {
                            s.isBluetoothConnected && s.isPhoneConnected -> "Bluetooth: Phone Connected"
                            s.isBluetoothConnected -> "Bluetooth: Connected"
                            else -> "Bluetooth: Disconnected"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (s.isBluetoothConnected) palette.accent else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Wi-Fi: ${if (s.isWifiConnected) s.wifiSsid.ifBlank { "Connected" } else if (s.isWifiEnabled) "On" else "Off"} • USB: ${data.usbStorageCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AutoDeckWidgetType.NAVIGATION_PREVIEW -> {
                val ms = data.mapsState
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = ms.selectedDestination?.name ?: ms.activePackage?.manifest?.regionName ?: "AutoDeck Maps (Maharashtra)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (ms.isActiveNavigation) {
                            ms.currentTurnStep?.instructionText?.takeIf { it.isNotBlank() } ?: "Turn-by-turn guidance active"
                        } else if (ms.activePackage != null) {
                            "Offline map ready • ${ms.installedPackages.size} region(s)"
                        } else {
                            "Open AutoDeck Maps to install or search offline map"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AutoDeckWidgetType.ETA -> {
                val route = data.mapsState.activeRoute
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (route != null && route.etaMs > 0L) {
                        val mins = (route.etaMs / 60_000L).coerceAtLeast(1L)
                        val km = route.distanceMeters / 1000.0
                        Text(
                            text = "$mins min",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f km total", km),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else {
                        Text(
                            text = "No Active Route",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Tap to plan route",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            AutoDeckWidgetType.DEVICE_BATTERY -> {
                val s = data.systemStatus
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when {
                            !s.isBatteryPresent -> AutoDeckKiaNavGlyphs.power()
                            s.isBatteryCharging -> AutoDeckKiaVehicleMediaGlyphs.battery()
                            else -> AutoDeckKiaVehicleMediaGlyphs.battery()
                        },
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(
                            text = if (s.isBatteryPresent) "${s.batteryPercent}%" else "AC Power",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = when {
                                !s.isBatteryPresent -> stringResource(R.string.widgets_battery_ac_power)
                                s.isBatteryCharging -> "Charging"
                                else -> "Discharging"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            AutoDeckWidgetType.CALENDAR -> {
                val cal = data.calendar
                when {
                    !cal.hasPermission -> {
                        OutlinedButton(
                            onClick = { playUiClick(); actions.onRequestCalendarPermission() },
                            border = BorderStroke(1.dp, palette.accent),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.widgets_calendar_grant_perm), color = palette.accent)
                        }
                    }
                    !cal.isConfigured -> {
                        Text(
                            text = stringResource(R.string.widgets_calendar_not_configured),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    cal.upcomingEvents.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.widgets_calendar_no_events),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    else -> {
                        val first = cal.upcomingEvents.first()
                        val timeText = SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(first.startEpochMs))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = first.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(timeText, first.location).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AutoDeckWidgetType.QUICK_CONTROLS -> {
                val s = data.systemStatus
                val muted = data.volumeState.isMuted
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickWidgetChip(AutoDeckKiaVehicleMediaGlyphs.wifi(connected = s.isWifiConnected || s.isWifiEnabled), "Wi-Fi", s.isWifiConnected || s.isWifiEnabled, actions.onToggleWifi, Modifier.weight(1f))
                    QuickWidgetChip(AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = s.isBluetoothConnected || s.isBluetoothEnabled), "BT", s.isBluetoothConnected || s.isBluetoothEnabled, actions.onOpenConnectivity, Modifier.weight(1f))
                    QuickWidgetChip(AutoDeckKiaVehicleMediaGlyphs.hotspot(active = s.isHotspotEnabled), "Hotspot", s.isHotspotEnabled, actions.onOpenHotspot, Modifier.weight(1f))
                    QuickWidgetChip(
                        AutoDeckKiaVehicleMediaGlyphs.volume(muted = muted),
                        if (muted) "Muted" else "${data.volumeState.volumePercent}%",
                        !muted,
                        actions.onToggleMute,
                        Modifier.weight(1f)
                    )
                }
            }

            AutoDeckWidgetType.CRETA_VOICE -> {
                val ww = data.wakeWordState
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Say \"Creta\"",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                    Text(
                        text = if (ww.modelInfo.isInstalled) "Offline voice ready" else "Tap for voice assistant",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
            }

            AutoDeckWidgetType.MAINTENANCE_REMINDERS -> {
                val snap = VehicleMaintenanceTracker.buildSnapshot(data.vehicleProfile)
                val limit = if (spanSize == WidgetSpanSize.LARGE_2X2) 4 else 2
                val pending = snap.allReminders.filterNot { it.isCompleted }.take(limit)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Next Service: ${data.vehicleProfile.nextServiceDate.ifBlank { "Update date" }}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    if (pending.isEmpty()) {
                        Text(
                            text = "All maintenance inspections clear",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.accent
                        )
                    } else {
                        pending.forEach { rem ->
                            Text(
                                text = "• ${rem.title} (${rem.dueDate})",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            AutoDeckWidgetType.NOTIFICATIONS -> {
                val notif = data.notificationsState
                val visible = notif.visibleNotifications
                val latest = visible.firstOrNull()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (visible.isEmpty()) "Clear" else "${visible.size} active",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (visible.isNotEmpty()) palette.accent else palette.textPrimary,
                            maxLines = 1
                        )
                        if (notif.count > 0 && !isPreviewOnly) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.accentContainer
                            ) {
                                Text(
                                    text = "${notif.count}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (latest != null) {
                        Text(
                            text = latest.title.ifBlank { latest.appName },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (spanSize != WidgetSpanSize.COMPACT_1X1 && latest.text.isNotBlank()) {
                            Text(
                                text = latest.text,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = if (spanSize == WidgetSpanSize.LARGE_2X2) 3 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = if (notif.hasNotificationAccess) {
                                stringResource(R.string.widgets_notifications_empty)
                            } else {
                                "Tap to open Notification Centre"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AutoDeckWidgetType.SMART_STACK -> {
                Text(
                    text = "Smart Stack",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            AutoDeckWidgetType.MILEAGE_SUMMARY -> {
                val analytics = VehicleFinanceEngine.computeMileageAnalytics(data.mileageRecords)
                val avgText = analytics.averageKmPerLitre?.let {
                    String.format(Locale.US, "%.1f km/L", it)
                }
                val costText = analytics.averageCostPerKmInr?.let {
                    String.format(Locale.US, "₹%.2f/km", it)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = avgText ?: if (data.mileageRecords.isEmpty()) "No logs yet" else "Need 2+ logs",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (avgText != null) palette.accent else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            costText != null && analytics.totalTrackedDistanceKm > 0 ->
                                "$costText • ${analytics.totalTrackedDistanceKm} km"
                            data.mileageRecords.isEmpty() ->
                                "Tap to add real fuel fill-ups"
                            else ->
                                "${data.mileageRecords.size} fill-up recorded"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (spanSize == WidgetSpanSize.LARGE_2X2 && data.mileageRecords.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "Fuel logged: %.1f L • ₹%.0f • %d interval(s)",
                                analytics.totalFuelLitres,
                                analytics.totalFuelCostInr,
                                analytics.validIntervalCount
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AutoDeckWidgetType.TRIP_COMPUTER -> {
                val trip = data.tripTelemetry
                val statusLabel = when (trip.gpsStatus) {
                    TripGpsStatus.LIVE -> "GPS Live"
                    TripGpsStatus.SEARCHING -> "Searching GPS"
                    TripGpsStatus.GPS_DISABLED -> "Location off"
                    TripGpsStatus.PERMISSION_REQUIRED -> "Permission needed"
                    TripGpsStatus.GPS_UNAVAILABLE -> "No GPS hardware"
                }
                val statusColor = when (trip.gpsStatus) {
                    TripGpsStatus.LIVE -> palette.statusGreen
                    TripGpsStatus.SEARCHING -> palette.warningAmber
                    else -> palette.errorCoral
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (trip.hasGpsFix) String.format(Locale.US, "%.0f", trip.currentSpeedKmh) else "--",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "km/h",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = if (trip.distanceKm > 0f) {
                            String.format(Locale.US, "%.2f km • %s", trip.distanceKm, statusLabel)
                        } else {
                            statusLabel
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (spanSize == WidgetSpanSize.LARGE_2X2) {
                        Text(
                            text = "Elapsed ${TripComputerMath.formatDurationHms(trip.elapsedMs)} • Avg " +
                                if (trip.averageSpeedKmh > 0f) String.format(Locale.US, "%.0f km/h", trip.averageSpeedKmh) else "--",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
}

@Composable
private fun DocumentStatusWidgetBody(doc: com.example.data.TrackedVehicleDocument?) {
    val palette = LocalAutoDeckTheme.current
    if (doc == null) {
        Text("Tap to configure", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        return
    }
    val statusColor = when (doc.status) {
        DocumentExpiryStatus.VALID -> palette.accent
        DocumentExpiryStatus.EXPIRING_SOON -> palette.warningAmber
        DocumentExpiryStatus.EXPIRES_TODAY -> palette.errorCoral
        DocumentExpiryStatus.EXPIRED -> palette.errorCoral
        DocumentExpiryStatus.NONE -> palette.textSecondary
    }
    val statusLabel = when (doc.status) {
        DocumentExpiryStatus.VALID -> "Valid"
        DocumentExpiryStatus.EXPIRING_SOON -> "Expiring Soon"
        DocumentExpiryStatus.EXPIRES_TODAY -> "Expires Today"
        DocumentExpiryStatus.EXPIRED -> "Expired"
        DocumentExpiryStatus.NONE -> "Not Set"
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = statusColor,
            maxLines = 1
        )
        Text(
            text = doc.daysRemaining?.let { d ->
                when {
                    d < 0 -> "${-d}d overdue"
                    d == 0L -> "Expires today"
                    else -> "$d days left"
                }
            } ?: "Expiry not set",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickWidgetChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Surface(
        onClick = { playUiClick(); onClick() },
        shape = RoundedCornerShape(10.dp),
        color = if (active) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) palette.accent else palette.textSecondary, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = palette.textPrimary, maxLines = 1)
        }
    }
}
