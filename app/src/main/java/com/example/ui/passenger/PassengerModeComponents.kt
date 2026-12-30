package com.example.ui.passenger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.InstalledApp
import com.example.menu.PassengerModeConfig
import com.example.menu.PassengerSafetyPolicy
import com.example.menu.PassengerShortcutId
import com.example.menu.PassengerVideoAccessStatus
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.video.DrivingSafetyState
import java.util.Locale

data class PassengerMediaDisplayState(
    val title: String = "",
    val subtitle: String = "",
    val sourceLabel: String = "",
    val isPlaying: Boolean = false,
    val hasActiveTrack: Boolean = false,
    val progressFraction: Float = 0f,
    val volumePercent: Int = 50,
    val isMuted: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverAwarenessStrip(
    config: PassengerModeConfig,
    timeLabel: String,
    dateLabel: String,
    drivingSafety: DrivingSafetyState,
    essentialAlertHeadline: String?,
    onOpenMaps: () -> Unit,
    onOpenVehicleCare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelTop.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("passenger_driver_info_strip")
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (config.showClockAndDate) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelElevated.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.testTag("passenger_clock_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            if (config.showSpeedAndMovement) {
                val (speedText, speedAccent) = when {
                    drivingSafety.isVehicleMoving -> {
                        "Moving • ${String.format(Locale.US, "%.0f", drivingSafety.speedKmh)} km/h" to palette.warningAmber
                    }
                    drivingSafety.hasGpsSpeedLock -> {
                        "Parked • 0 km/h" to palette.statusGreen
                    }
                    !drivingSafety.hasLocationPermission -> {
                        "Speed: Permission off" to palette.textSecondary
                    }
                    else -> {
                        "Speed: Waiting for GPS" to palette.textSecondary
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = speedAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, speedAccent.copy(alpha = 0.48f)),
                    modifier = Modifier.testTag("passenger_speed_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (drivingSafety.isVehicleMoving) {
                                AutoDeckKiaNavGlyphs.shield(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
                            },
                            contentDescription = null,
                            tint = speedAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = speedText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = speedAccent
                        )
                    }
                }
            }

            if (config.showEssentialAlerts && !essentialAlertHeadline.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.warningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.55f)),
                    onClick = {
                        playUiClick()
                        onOpenVehicleCare()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("passenger_essential_alert_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.warning(),
                            contentDescription = null,
                            tint = palette.warningAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = essentialAlertHeadline,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.warningAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (config.showNavigationQuickLink) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenMaps()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("passenger_quick_maps_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.locationPin(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Maps",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PassengerNowPlayingCard(
    media: PassengerMediaDisplayState,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenMusicSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("passenger_media_card")
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelMid)))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.accentContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.passenger_mode_media_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentSoft
                    )
                    Text(
                        text = if (media.hasActiveTrack && media.title.isNotBlank()) {
                            media.title
                        } else {
                            stringResource(R.string.passenger_mode_no_media_title)
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (media.hasActiveTrack) {
                            listOf(media.subtitle, media.sourceLabel).filter { it.isNotBlank() }.joinToString(" • ")
                        } else {
                            stringResource(R.string.passenger_mode_no_media_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (media.hasActiveTrack) {
                LinearProgressIndicator(
                    progress = { media.progressFraction.coerceIn(0f, 1f) },
                    color = palette.accent,
                    trackColor = palette.sliderTrackBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            // Large passenger-friendly playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    onClick = {
                        playUiClick()
                        onPrevious()
                    },
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("passenger_media_prev_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                            contentDescription = "Previous track",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = palette.accent,
                    onClick = {
                        playUiClick()
                        if (media.hasActiveTrack) onPlayPause() else onOpenMusicSources()
                    },
                    modifier = Modifier
                        .size(66.dp)
                        .testTag("passenger_media_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (media.isPlaying) {
                                AutoDeckKiaVehicleMediaGlyphs.pause()
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.play()
                            },
                            contentDescription = if (media.isPlaying) "Pause" else "Play",
                            tint = palette.onAccent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    onClick = {
                        playUiClick()
                        onNext()
                    },
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("passenger_media_next_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                            contentDescription = "Next track",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))

            // Volume row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onToggleMute()
                    },
                    modifier = Modifier.testTag("passenger_volume_mute_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = media.isMuted || media.volumePercent == 0),
                        contentDescription = if (media.isMuted) "Unmute" else "Mute",
                        tint = if (media.isMuted) palette.warningAmber else palette.textPrimary
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onVolumeDown()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("passenger_volume_down_button")
                ) {
                    Text("Vol −", fontWeight = FontWeight.SemiBold)
                }

                Text(
                    text = if (media.isMuted) "Muted" else "${media.volumePercent}%",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onVolumeUp()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("passenger_volume_up_button")
                ) {
                    Text("Vol +", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun PassengerShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeLabel: String? = null,
    isLocked: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val accent = if (isLocked) palette.warningAmber else palette.accent

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isLocked) palette.panelMid.copy(alpha = 0.72f) else palette.panelTop,
        border = BorderStroke(
            1.dp,
            if (isLocked) palette.warningAmber.copy(alpha = 0.55f) else palette.borderSubtle
        ),
        onClick = {
            playUiClick()
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) AutoDeckKiaNavGlyphs.lock() else icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (!badgeLabel.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isLocked) palette.textSecondary else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PassengerCustomizeDialog(
    initialConfig: PassengerModeConfig,
    installedApps: List<InstalledApp>,
    onDismiss: () -> Unit,
    onSave: (PassengerModeConfig) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }
    var appFilter by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, appFilter) {
        val q = appFilter.trim().lowercase()
        installedApps
            .sortedBy { it.label.lowercase() }
            .filter { q.isEmpty() || it.label.lowercase().contains(q) }
            .take(40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Text(
                text = stringResource(R.string.passenger_mode_customize_title),
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.passenger_mode_customize_shortcuts),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accentSoft
                )
                PassengerShortcutId.entries.forEach { shortcut ->
                    val enabled = shortcut.key in draft.enabledShortcutKeys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = if (enabled) {
                                    draft.enabledShortcutKeys - shortcut.key
                                } else {
                                    draft.enabledShortcutKeys + shortcut.key
                                }
                                draft = draft.copy(enabledShortcutKeys = next)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(shortcut.title, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            Text(shortcut.subtitle, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                val next = if (checked) {
                                    draft.enabledShortcutKeys + shortcut.key
                                } else {
                                    draft.enabledShortcutKeys - shortcut.key
                                }
                                draft = draft.copy(enabledShortcutKeys = next)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.accent
                            ),
                            modifier = Modifier.testTag("passenger_cfg_shortcut_${shortcut.key}")
                        )
                    }
                }

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))

                Text(
                    text = stringResource(R.string.passenger_mode_customize_driver_info),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accentSoft
                )
                ConfigToggleRow(
                    label = "Show Clock & Date",
                    checked = draft.showClockAndDate,
                    onCheckedChange = { draft = draft.copy(showClockAndDate = it) },
                    testTag = "passenger_cfg_clock"
                )
                ConfigToggleRow(
                    label = "Show Speed & Movement Status",
                    checked = draft.showSpeedAndMovement,
                    onCheckedChange = { draft = draft.copy(showSpeedAndMovement = it) },
                    testTag = "passenger_cfg_speed"
                )
                ConfigToggleRow(
                    label = "Show Essential Vehicle Alerts",
                    checked = draft.showEssentialAlerts,
                    onCheckedChange = { draft = draft.copy(showEssentialAlerts = it) },
                    testTag = "passenger_cfg_alerts"
                )
                ConfigToggleRow(
                    label = "Quick Maps Link for Driver",
                    checked = draft.showNavigationQuickLink,
                    onCheckedChange = { draft = draft.copy(showNavigationQuickLink = it) },
                    testTag = "passenger_cfg_maps"
                )

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))

                Text(
                    text = stringResource(R.string.passenger_mode_customize_apps),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accentSoft
                )
                Text(
                    text = "Video apps stay automatically blocked while the vehicle is moving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                if (installedApps.isNotEmpty()) {
                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        singleLine = true,
                        placeholder = { Text("Filter installed apps…") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    filteredApps.forEach { app ->
                        val selected = app.packageName in draft.allowedAppPackages
                        val isVideo = PassengerSafetyPolicy.isLikelyVideoApp(app.label, app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = if (selected) {
                                        draft.allowedAppPackages - app.packageName
                                    } else {
                                        draft.allowedAppPackages + app.packageName
                                    }
                                    draft = draft.copy(allowedAppPackages = next)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = { checked ->
                                    val next = if (checked) {
                                        draft.allowedAppPackages + app.packageName
                                    } else {
                                        draft.allowedAppPackages - app.packageName
                                    }
                                    draft = draft.copy(allowedAppPackages = next)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = palette.textPrimary, style = MaterialTheme.typography.bodySmall)
                                if (isVideo) {
                                    Text(
                                        "Parked only — safety gated while moving",
                                        color = palette.warningAmber,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No extra installed apps detected on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(draft.sanitized())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("passenger_cfg_save_button")
            ) {
                Text(stringResource(R.string.passenger_mode_customize_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.theme_action_cancel))
            }
        }
    )
}

@Composable
private fun ConfigToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

fun passengerShortcutIcon(id: PassengerShortcutId): ImageVector = when (id) {
    PassengerShortcutId.MUSIC_SOURCES -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    PassengerShortcutId.USB_MUSIC -> AutoDeckKiaVehicleMediaGlyphs.usb()
    PassengerShortcutId.MEDIA_LIBRARY -> AutoDeckKiaNavGlyphs.layers(filled = true)
    PassengerShortcutId.PHOTO_GALLERY -> AutoDeckKiaNavGlyphs.image(filled = true)
    PassengerShortcutId.EQUALIZER -> AutoDeckKiaVehicleMediaGlyphs.equalizer()
    PassengerShortcutId.MAPS -> AutoDeckKiaNavGlyphs.locationPin(filled = true)
    PassengerShortcutId.WEATHER -> AutoDeckKiaVehicleMediaGlyphs.sun(filled = true)
    PassengerShortcutId.VIDEO_PLAYER -> AutoDeckKiaVehicleMediaGlyphs.video()
}

fun videoAccessSubtitleAndBadge(
    status: PassengerVideoAccessStatus,
    speedKmh: Float
): Pair<String, String> = when (status) {
    PassengerVideoAccessStatus.BLOCKED_MOVING -> {
        "Locked at ${String.format(Locale.US, "%.0f", speedKmh)} km/h — audio only" to "Locked"
    }
    PassengerVideoAccessStatus.PARKED_ONLY_CAUTION -> {
        "Parked only — verify vehicle is stopped" to "Parked Only"
    }
    PassengerVideoAccessStatus.ALLOWED_PARKED -> {
        "Stationary confirmed — safe for parked playback" to "Parked"
    }
}
