package com.example.ui.profiles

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.SoundPreset
import com.example.dock.SmartAppDockPosition
import com.example.profiles.DriverProfile
import com.example.profiles.DriverProfileSnapshot
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun DriverProfileHonestyBanner(
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driver_profile_manual_notice")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.info(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.driver_profile_manual_notice),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverProfileListCard(
    profile: DriverProfile,
    isActive: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onSwitchTo: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val accent = DriverProfileVisuals.accentColor(profile.accent)
    val borderColor = when {
        isActive -> palette.statusGreen.copy(alpha = 0.78f)
        isSelected -> accent.copy(alpha = 0.85f)
        else -> palette.borderSubtle
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) palette.panelElevated else palette.panelMid,
        border = BorderStroke(if (isActive || isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSelect() }
            .testTag("driver_profile_card_${profile.id}")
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
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = DriverProfileVisuals.iconVector(profile.icon, filled = isActive || isSelected),
                        contentDescription = "${profile.name} icon",
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isActive) {
                            DriverMiniBadge(
                                label = stringResource(R.string.driver_profile_badge_active),
                                color = palette.statusGreen
                            )
                        }
                        if (profile.isDefault) {
                            DriverMiniBadge(
                                label = stringResource(R.string.driver_profile_badge_default),
                                color = palette.accent
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("driver_profile_edit_${profile.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = "Edit ${profile.name}",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (!profile.isDefault) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driver_profile_delete_${profile.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = "Delete ${profile.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                profile.summaryLabels().forEach { label ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.backgroundTop.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, palette.borderSubtle)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (!isActive) {
                Button(
                    onClick = onSwitchTo,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("driver_profile_switch_${profile.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.driver_profile_switch_action, profile.name))
                }
            }
        }
    }
}

@Composable
private fun DriverMiniBadge(
    label: String,
    color: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverProfileInspectorPane(
    profile: DriverProfile,
    isActive: Boolean,
    autoSaveOnSwitch: Boolean,
    onToggleAutoSave: (Boolean) -> Unit,
    onSnapshotChange: (DriverProfileSnapshot) -> Unit,
    onSaveCurrentSetupHere: () -> Unit,
    onSwitchToProfile: () -> Unit,
    onOpenBackupCentre: () -> Unit,
    onOpenDashboardStudio: () -> Unit,
    onOpenWallpaperStudio: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val snap = profile.snapshot
    val accent = DriverProfileVisuals.accentColor(profile.accent)
    val dockConfig = snap.decodedSmartAppDock
    val home1Layout = snap.decodedHomePage1Layout

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Profile Overview + Primary Actions
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelMid,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = DriverProfileVisuals.iconVector(profile.icon, filled = true),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isActive) {
                                stringResource(R.string.driver_profile_inspector_active_subtitle)
                            } else {
                                stringResource(R.string.driver_profile_inspector_inactive_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isActive) {
                        Button(
                            onClick = onSwitchToProfile,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("driver_profile_inspector_switch_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.driver_profile_apply_button))
                        }
                    }

                    OutlinedButton(
                        onClick = onSaveCurrentSetupHere,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driver_profile_capture_current_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.download(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.driver_profile_save_current_cta))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.driver_profile_autosave_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.driver_profile_autosave_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = autoSaveOnSwitch,
                        onCheckedChange = onToggleAutoSave,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("driver_profile_autosave_switch")
                    )
                }
            }
        }

        // 1. Theme & Icons
        InspectorSectionCard(
            title = stringResource(R.string.driver_profile_sec_theme),
            icon = { Icon(AutoDeckKiaNavGlyphs.palette(filled = true), null, tint = palette.accent, modifier = Modifier.size(20.dp)) }
        ) {
            Text(
                text = "Active theme: ${snap.resolvedThemeId.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoDeckThemeId.permanentThemes.forEach { theme ->
                    val selected = snap.resolvedThemeId == theme
                    FilterChip(
                        selected = selected,
                        onClick = { onSnapshotChange(snap.withTheme(theme)) },
                        label = { Text(theme.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driver_profile_theme_${theme.key}")
                    )
                }
            }
            Text(
                text = "Icon pack: ${snap.resolvedIconStyle.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoDeckIconStyle.entries.take(5).forEach { style ->
                    val selected = snap.resolvedIconStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onSnapshotChange(snap.withIconStyle(style)) },
                        label = { Text(style.displayName, maxLines = 1) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        // 2. Dashboard Layout
        InspectorSectionCard(
            title = stringResource(R.string.driver_profile_sec_layout),
            icon = { Icon(AutoDeckKiaNavGlyphs.layers(filled = true), null, tint = palette.accent, modifier = Modifier.size(20.dp)) },
            actionLabel = "Studio",
            onActionClick = onOpenDashboardStudio
        ) {
            Text(
                text = "Primary widget mode on Home Page 1 (${home1Layout.visibleCards().size} cards visible, ${snap.decodedDashboardStudio.widgets.size} Studio widgets saved)",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HomePrimaryWidgetMode.entries.forEach { mode ->
                    val selected = home1Layout.primaryWidgetMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onSnapshotChange(
                                snap.withHomePage1Layout(home1Layout.copy(primaryWidgetMode = mode))
                            )
                        },
                        label = { Text(mode.label, maxLines = 1) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        // 3. Wallpaper Preferences
        InspectorSectionCard(
            title = stringResource(R.string.driver_profile_sec_wallpaper),
            icon = { Icon(AutoDeckKiaNavGlyphs.sparkles(), null, tint = palette.accent, modifier = Modifier.size(20.dp)) },
            actionLabel = "Wallpaper Studio",
            onActionClick = onOpenWallpaperStudio
        ) {
            val dim = snap.wallpaperDimPercent
            val wpConfig = snap.decodedWallpaperStudio
            Text(
                text = "Backdrop dimming: $dim% • Day: ${wpConfig.daySlot.kind.name.lowercase().replace('_', ' ')} • Night: ${wpConfig.nightSlot.kind.name.lowercase().replace('_', ' ')}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Slider(
                value = dim.toFloat(),
                onValueChange = { onSnapshotChange(snap.withWallpaperDim(it.toInt())) },
                valueRange = 0f..85f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("driver_profile_wallpaper_dim_slider")
            )
        }

        // 4. Audio Profile
        InspectorSectionCard(
            title = stringResource(R.string.driver_profile_sec_audio),
            icon = { Icon(AutoDeckKiaVehicleMediaGlyphs.equalizer(), null, tint = palette.accent, modifier = Modifier.size(20.dp)) },
            actionLabel = "Sound Studio",
            onActionClick = onOpenSoundStudio
        ) {
            Text(
                text = "EQ preset: ${snap.resolvedAudioPreset.displayName} • Loudness: ${if (snap.eqLoudnessEnabled) "${snap.eqLoudnessPercent}%" else "Off"} • Concert: ${if (snap.eqConcertEnabled) "On" else "Off"}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    SoundPreset.AUTODECK_ORIGINAL,
                    SoundPreset.BALANCED,
                    SoundPreset.DEEP_BASS,
                    SoundPreset.VOCAL_CLARITY,
                    SoundPreset.CONCERT_3D,
                    SoundPreset.ROCK,
                    SoundPreset.ACOUSTIC
                ).forEach { preset ->
                    val selected = snap.resolvedAudioPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSnapshotChange(snap.withAudioPreset(preset)) },
                        label = { Text(preset.displayName, maxLines = 1) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driver_profile_audio_${preset.key}")
                    )
                }
            }
        }

        // 5. Clock Preferences
        InspectorSectionCard(
            title = stringResource(R.string.driver_profile_sec_clock),
            icon = { Icon(AutoDeckKiaVehicleMediaGlyphs.clock(filled = true), null, tint = palette.accent, modifier = Modifier.size(20.dp)) }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DynamicClockStyle.entries.forEach { style ->
                    val selected = snap.resolvedClockStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onSnapshotChange(snap.withClockStyle(style)) },
                        label = { Text(style.displayName, maxLines = 1) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driver_profile_clock_${style.key}")
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScreensaverThemeMode.entries.forEach { mode ->
                    val selected = snap.resolvedClockThemeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSnapshotChange(snap.withClockThemeMode(mode)) },
                        label = { Text(mode.displayName, maxLines = 1) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.driver_profile_show_seconds),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                Switch(
                    checked = snap.screensaverShowSeconds,
                    onCheckedChange = { onSnapshotChange(snap.withShowSeconds(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent
                    ),
                    modifier = Modifier.testTag("driver_profile_clock_seconds_switch")
                )
            }
        }

        // 6. App Dock Configuration
        InspectorSectionCard(
            title = stringResource(R.string.driver_profile_sec_dock),
            icon = { Icon(AutoDeckKiaNavGlyphs.gridApps(filled = true), null, tint = palette.accent, modifier = Modifier.size(20.dp)) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.driver_profile_dock_visible),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${dockConfig.pinnedApps.size} pinned apps • ${dockConfig.position.label} edge",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Switch(
                    checked = dockConfig.isVisible,
                    onCheckedChange = {
                        onSnapshotChange(snap.withSmartAppDock(dockConfig.copy(isVisible = it)))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent
                    ),
                    modifier = Modifier.testTag("driver_profile_dock_visible_switch")
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmartAppDockPosition.entries.forEach { position ->
                    val selected = dockConfig.position == position
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onSnapshotChange(
                                snap.withSmartAppDock(
                                    dockConfig.copy(
                                        position = position,
                                        hasManualPositionOverride = true
                                    )
                                )
                            )
                        },
                        label = { Text(position.label, maxLines = 1) },
                        colors = profileChipColors(selected),
                        border = profileChipBorder(selected),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driver_profile_dock_pos_${position.key}")
                    )
                }
            }
        }

        // Export / Import via Device Backup Centre
        DriverProfileBackupCard(onOpenBackupCentre = onOpenBackupCentre)
    }
}

@Composable
private fun InspectorSectionCard(
    title: String,
    icon: @Composable () -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    icon()
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                }
                if (actionLabel != null && onActionClick != null) {
                    OutlinedButton(
                        onClick = onActionClick,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(actionLabel, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun DriverProfileBackupCard(
    onOpenBackupCentre: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driver_profile_backup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.driver_profile_backup_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.driver_profile_backup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenBackupCentre,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("driver_profile_open_backup_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.upload(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.driver_profile_open_backup_cta))
            }
        }
    }
}

@Composable
private fun profileChipColors(selected: Boolean) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LocalAutoDeckTheme.current.accentContainer,
    selectedLabelColor = LocalAutoDeckTheme.current.textPrimary,
    containerColor = LocalAutoDeckTheme.current.panelElevated,
    labelColor = LocalAutoDeckTheme.current.textSecondary
)

@Composable
private fun profileChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = LocalAutoDeckTheme.current.borderSubtle,
    selectedBorderColor = LocalAutoDeckTheme.current.accent.copy(alpha = 0.75f)
)
