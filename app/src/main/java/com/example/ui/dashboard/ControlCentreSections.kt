package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drivemode.DrivingModeId
import com.example.system.BrightnessUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemQuickControlHelper
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
internal fun ControlCentreBrightnessCard(
    brightnessState: BrightnessUiState,
    onBrightnessChange: (Int) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onOpenDisplaySettings: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.sun(filled = true),
                        contentDescription = "Screen Brightness",
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Brightness",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (brightnessState.isAutoBrightness) {
                        Text(
                            text = "AUTO",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                    Text(
                        text = "${brightnessState.percent}%",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.accent,
                        modifier = Modifier.testTag("control_centre_brightness_value")
                    )
                }
            }

            Slider(
                value = brightnessState.percent.toFloat(),
                onValueChange = { onBrightnessChange(it.toInt().coerceIn(5, 100)) },
                valueRange = 5f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.sliderInactive
                ),
                modifier = Modifier.testTag("quick_settings_brightness_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!brightnessState.canWriteSystemSettings) {
                    TextButton(
                        onClick = { playUiClick(); onRequestWriteSettings() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_settings_write_settings_button")
                    ) {
                        Text(
                            text = "Window only • Grant System Write",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "System brightness active",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (onOpenDisplaySettings != null) {
                    TextButton(
                        onClick = { playUiClick(); onOpenDisplaySettings() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("control_centre_display_settings_inline")
                    ) {
                        Text(
                            text = "Display",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ControlCentreVolumeCard(
    volumeState: VolumeUiState,
    onVolumePercentChange: ((Int) -> Unit)?,
    onToggleMute: () -> Unit,
    onOpenSoundSettings: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val canAdjust = onVolumePercentChange != null && !volumeState.isVolumeFixed

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("control_centre_volume_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = volumeState.isMuted),
                        contentDescription = "Media Volume",
                        tint = if (volumeState.isMuted || volumeState.isVolumeFixed) palette.textSecondary else palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (volumeState.isMuted) "Volume • Muted" else "Media Volume",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
                Text(
                    text = if (volumeState.isVolumeFixed) {
                        "Fixed"
                    } else {
                        "${volumeState.volumePercent}% (${volumeState.currentIndex}/${volumeState.maxIndex})"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (volumeState.isVolumeFixed || volumeState.isMuted) palette.textSecondary else palette.accent,
                    modifier = Modifier.testTag("control_centre_volume_value")
                )
            }

            Slider(
                value = volumeState.volumePercent.toFloat().coerceIn(0f, 100f),
                onValueChange = { if (canAdjust) onVolumePercentChange?.invoke(it.toInt().coerceIn(0, 100)) },
                valueRange = 0f..100f,
                enabled = canAdjust,
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.sliderInactive
                ),
                modifier = Modifier.testTag("quick_settings_volume_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (volumeState.isVolumeFixed) {
                    Text(
                        text = "Fixed audio output (hardware controlled)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    TextButton(
                        onClick = { playUiClick(); onToggleMute() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("control_centre_volume_mute_inline")
                    ) {
                        Text(
                            text = if (volumeState.isMuted) "Unmute Audio" else "Mute Audio",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                }

                if (onOpenSoundSettings != null) {
                    TextButton(
                        onClick = { playUiClick(); onOpenSoundSettings() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("control_centre_sound_settings_inline")
                    ) {
                        Text(
                            text = "Sound",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ControlCentreThemeStrip(
    currentThemeId: AutoDeckThemeId,
    onSelectObsidianTheme: () -> Unit,
    onSelectTheme: ((AutoDeckThemeId) -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val coreThemes = remember {
        listOf(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeId.WHITE_MODE,
            AutoDeckThemeId.VIOLET_MODE,
            AutoDeckThemeId.ORIGINAL_PURPLE,
            AutoDeckThemeId.GRAPHITE_BLACK,
            AutoDeckThemeId.MIDNIGHT_BLUE,
            AutoDeckThemeId.BURGUNDY,
            AutoDeckThemeId.BEIGE
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Theme",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = currentThemeId.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            coreThemes.forEach { themeId ->
                val selected = currentThemeId == themeId
                val swatchPalette = remember(themeId) { AutoDeckThemeEngine.resolvePalette(themeId) }
                val tag = if (themeId == AutoDeckThemeId.OBSIDIAN_COBALT) {
                    "quick_settings_obsidian_theme"
                } else {
                    "quick_settings_theme_${themeId.key}"
                }
                val isInteractive = themeId == AutoDeckThemeId.OBSIDIAN_COBALT || onSelectTheme != null

                Surface(
                    onClick = {
                        playUiClick()
                        if (onSelectTheme != null) {
                            onSelectTheme(themeId)
                        } else if (themeId == AutoDeckThemeId.OBSIDIAN_COBALT) {
                            onSelectObsidianTheme()
                        }
                    },
                    enabled = isInteractive,
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.accentContainer else palette.panelElevated,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) palette.accent else palette.borderSubtle
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .alpha(if (isInteractive) 1f else 0.5f)
                        .testTag(tag)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(swatchPalette.accent)
                        )
                        Text(
                            text = themeId.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) palette.accent else palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ControlCentreDrivingModeStrip(
    activeDrivingModeId: DrivingModeId,
    activeDrivingModeLabel: String,
    onSelectDrivingMode: ((DrivingModeId) -> Unit)?,
    onOpenDrivingModes: (() -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Driving Mode",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Launcher profiles only — does not control vehicle hardware.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onOpenDrivingModes != null) {
                TextButton(
                    onClick = { playUiClick(); onOpenDrivingModes() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("control_centre_manage_modes_button")
                ) {
                    Text(
                        text = "Customize",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
            }
        }

        if (onSelectDrivingMode != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrivingModeId.entries.forEach { mode ->
                    val selected = activeDrivingModeId == mode ||
                        (activeDrivingModeLabel.isNotBlank() && mode.title.equals(activeDrivingModeLabel, ignoreCase = true))
                    FilterChip(
                        selected = selected,
                        onClick = { playUiClick(); onSelectDrivingMode(mode) },
                        label = { Text(mode.title, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_settings_driving_mode_${mode.key}")
                    )
                }
            }
        }
    }
}

@Composable
internal fun ControlCentreQuickAppsRow(
    onOpenMaps: (() -> Unit)?,
    onOpenMusic: (() -> Unit)?,
    onOpenPhone: (() -> Unit)?,
    onOpenRadio: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Quick App Shortcuts",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickAppChip(
                label = "Maps",
                icon = AutoDeckKiaNavGlyphs.map(filled = true),
                available = onOpenMaps != null,
                testTag = "control_centre_shortcut_maps",
                onClick = { playUiClick(); onDismiss(); onOpenMaps?.invoke() },
                modifier = Modifier.weight(1f)
            )
            QuickAppChip(
                label = "Music",
                icon = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                available = onOpenMusic != null,
                testTag = "control_centre_shortcut_music",
                onClick = { playUiClick(); onDismiss(); onOpenMusic?.invoke() },
                modifier = Modifier.weight(1f)
            )
            QuickAppChip(
                label = "Phone",
                icon = AutoDeckKiaVehicleMediaGlyphs.phone(filled = true),
                available = onOpenPhone != null,
                testTag = "control_centre_shortcut_phone",
                onClick = { playUiClick(); onDismiss(); onOpenPhone?.invoke() },
                modifier = Modifier.weight(1f)
            )
            QuickAppChip(
                label = "Radio",
                icon = AutoDeckKiaVehicleMediaGlyphs.radio(filled = true),
                available = onOpenRadio != null,
                testTag = "control_centre_shortcut_radio",
                onClick = { playUiClick(); onDismiss(); onOpenRadio?.invoke() },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickAppChip(
    label: String,
    icon: ImageVector,
    available: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        enabled = available,
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (available) 1f else 0.45f)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (available) label else "$label unavailable",
                tint = if (available) palette.accent else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (available) label else "N/A",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (available) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ControlCentreStatusLimitsStrip(
    systemStatus: SystemStatusState,
    brightnessState: BrightnessUiState,
    volumeState: VolumeUiState
) {
    val palette = LocalAutoDeckTheme.current
    val notices = remember(systemStatus, brightnessState, volumeState) {
        buildList {
            if (!systemStatus.hasWifiHardware) {
                add("Wi-Fi hardware unavailable")
            } else if (!SystemQuickControlHelper.supportsDirectWifiToggle()) {
                add("Wi-Fi opens Android 10+ Panel")
            }
            if (!systemStatus.hasBluetoothAdapter) {
                add("Bluetooth hardware unavailable")
            } else if (!systemStatus.bluetoothPermissionGranted) {
                add("Bluetooth permission needed")
            }
            if (!brightnessState.canWriteSystemSettings) {
                add("Brightness is window-only")
            }
            if (volumeState.isVolumeFixed) {
                add("Fixed volume output")
            }
            if (systemStatus.connectedUsbDeviceCount > 0) {
                add("${systemStatus.connectedUsbDeviceCount} USB connected")
            }
        }
    }
    if (notices.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("control_centre_limits_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.info(),
                contentDescription = "Device and OS status",
                tint = palette.accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = notices.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

internal fun wifiStatusSubtitle(systemStatus: SystemStatusState): String = when {
    !systemStatus.hasWifiHardware -> "Unavailable"
    systemStatus.isWifiConnected && systemStatus.wifiSsid.isNotBlank() -> systemStatus.wifiSsid
    systemStatus.isWifiConnected -> "Connected"
    !SystemQuickControlHelper.supportsDirectWifiToggle() && systemStatus.isWifiEnabled -> "On • Panel"
    !SystemQuickControlHelper.supportsDirectWifiToggle() -> "Off • Panel"
    systemStatus.isWifiEnabled -> "On • Idle"
    else -> "Off"
}

internal fun bluetoothStatusSubtitle(systemStatus: SystemStatusState): String = when {
    !systemStatus.hasBluetoothAdapter -> "Unavailable"
    !systemStatus.bluetoothPermissionGranted -> "Permission"
    systemStatus.isBluetoothConnected -> "Connected"
    systemStatus.isBluetoothEnabled -> "On • Idle"
    else -> "Off"
}
