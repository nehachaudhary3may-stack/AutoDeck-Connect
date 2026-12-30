package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs

@Composable
fun AutoDayNightSettingsDialog(
    config: AutoDayNightConfig,
    resolution: AutoDayNightResolution,
    headlightFlagState: VehicleNightFlagState,
    dayThemeId: AutoDeckThemeId,
    nightThemeId: AutoDeckThemeId,
    onUpdateConfig: (AutoDayNightConfig) -> Unit,
    onRefreshLocation: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val supportsSchedule = config.mode == AutoDayNightMode.AUTO_SMART ||
        config.mode == AutoDayNightMode.SUNRISE_SUNSET ||
        config.mode == AutoDayNightMode.CAR_HEADLIGHT_FLAG ||
        config.mode == AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (palette.isLightTheme) {
                        AutoDeckKiaVehicleMediaGlyphs.sun(filled = true)
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.moon(filled = true)
                    },
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.auto_day_night_title),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("auto_day_night_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.auto_day_night_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                // Primary Modes: Automatic / Always Day / Always Night / Off
                Text(
                    text = "Mode",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoDayNightMode.primaryModes.forEach { mode ->
                        FilterChip(
                            selected = config.mode == mode,
                            onClick = { onUpdateConfig(config.copy(mode = mode)) },
                            label = { Text(mode.label.replace(" (Manual)", ""), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("auto_day_night_mode_${mode.key}")
                        )
                    }
                }

                // Advanced modes row (preserves Sunrise/Sunset, Headlight Flag, Headlight Priority + Sun)
                Text(
                    text = "Trigger Presets",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoDayNightMode.advancedModes.forEach { mode ->
                        FilterChip(
                            selected = config.mode == mode,
                            onClick = { onUpdateConfig(config.copy(mode = mode)) },
                            label = { Text(mode.shortLabel, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("auto_day_night_mode_${mode.key}")
                        )
                    }
                }

                // Live diagnostics & resolution status card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_day_night_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = config.mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = config.mode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        HorizontalDivider(
                            color = palette.borderSubtle.copy(alpha = 0.5f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        StatusKV(
                            "Active decision",
                            when (resolution.target) {
                                AutoDayNightTarget.DAY -> "Day (${dayThemeId.displayName})"
                                AutoDayNightTarget.NIGHT -> "Night (${nightThemeId.displayName})"
                                AutoDayNightTarget.NO_CHANGE -> "Manual / unchanged"
                            }
                        )
                        StatusKV("Source", resolution.sourceLabel)
                        StatusKV("Ambient light sensor", headlightFlagState.lightSensorStatus)
                        StatusKV("System brightness", headlightFlagState.systemBrightnessStatus)
                        StatusKV("Headlight / night flag", headlightFlagState.signalSource)
                        if (resolution.sunriseMinutes != null && resolution.sunsetMinutes != null) {
                            StatusKV(
                                "Day / Night hours",
                                "${AutoDayNightEngine.formatMinutes(resolution.sunriseMinutes)} / ${AutoDayNightEngine.formatMinutes(resolution.sunsetMinutes)}"
                            )
                        }
                    }
                }

                // Light Sensor & System Brightness triggers (honest hardware gating)
                if (config.mode == AutoDayNightMode.AUTO_SMART) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToggleRow(
                                title = "Use Ambient Light Sensor",
                                subtitle = if (headlightFlagState.hasLightSensor) {
                                    "Switch below ${config.lightSensorThresholdLux.toInt()} lx (+15 lx hysteresis)"
                                } else {
                                    "Not detected on this head unit — schedule will be used"
                                },
                                checked = config.useLightSensor && headlightFlagState.hasLightSensor,
                                enabled = headlightFlagState.hasLightSensor,
                                testTag = "auto_day_night_light_sensor_switch",
                                onCheckedChange = { enabled ->
                                    onUpdateConfig(config.copy(useLightSensor = enabled))
                                }
                            )
                            if (config.useLightSensor && headlightFlagState.hasLightSensor) {
                                ValueStepperRow(
                                    label = "Light Threshold",
                                    valueText = "${config.lightSensorThresholdLux.toInt()} lx",
                                    testTagPrefix = "auto_day_night_lux",
                                    onMinus = {
                                        onUpdateConfig(
                                            config.copy(
                                                lightSensorThresholdLux = (config.lightSensorThresholdLux - 10f).coerceIn(5f, 300f)
                                            )
                                        )
                                    },
                                    onPlus = {
                                        onUpdateConfig(
                                            config.copy(
                                                lightSensorThresholdLux = (config.lightSensorThresholdLux + 10f).coerceIn(5f, 300f)
                                            )
                                        )
                                    }
                                )
                            }

                            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))

                            ToggleRow(
                                title = "Use Android System Brightness",
                                subtitle = if (headlightFlagState.systemBrightnessPercent != null) {
                                    "Switch to Night at or below ${config.brightnessThresholdPercent}% brightness"
                                } else {
                                    "System brightness unavailable on this device"
                                },
                                checked = config.useSystemBrightness && headlightFlagState.systemBrightnessPercent != null,
                                enabled = headlightFlagState.systemBrightnessPercent != null,
                                testTag = "auto_day_night_brightness_switch",
                                onCheckedChange = { enabled ->
                                    onUpdateConfig(config.copy(useSystemBrightness = enabled))
                                }
                            )
                            if (config.useSystemBrightness && headlightFlagState.systemBrightnessPercent != null) {
                                ValueStepperRow(
                                    label = "Brightness Threshold",
                                    valueText = "${config.brightnessThresholdPercent}%",
                                    testTagPrefix = "auto_day_night_brightness_threshold",
                                    onMinus = {
                                        onUpdateConfig(
                                            config.copy(brightnessThresholdPercent = (config.brightnessThresholdPercent - 5).coerceIn(5, 90))
                                        )
                                    },
                                    onPlus = {
                                        onUpdateConfig(
                                            config.copy(brightnessThresholdPercent = (config.brightnessThresholdPercent + 5).coerceIn(5, 90))
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // GPS location refresh for accurate solar calculation
                if (supportsSchedule && !config.preferCustomSchedule) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Solar location",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (config.hasSavedCoordinates) {
                                    config.lastKnownLocationLabel.ifBlank { "Saved GPS coordinates" }
                                } else {
                                    "No GPS fix saved yet"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onRefreshLocation,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("auto_day_night_refresh_location_button")
                        ) {
                            Icon(
                                AutoDeckKiaNavGlyphs.locationPin(filled = true),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = palette.accent
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh", color = palette.accent, maxLines = 1)
                        }
                    }
                }

                // Custom switching times & fallback schedule controls
                if (supportsSchedule) {
                    ToggleRow(
                        title = "Use Custom Switching Times",
                        subtitle = "Override solar sunrise/sunset with your exact times",
                        checked = config.preferCustomSchedule,
                        enabled = true,
                        testTag = "auto_day_night_custom_schedule_switch",
                        onCheckedChange = { enabled ->
                            onUpdateConfig(config.copy(preferCustomSchedule = enabled, manualFallbackEnabled = true))
                        }
                    )

                    ToggleRow(
                        title = stringResource(R.string.auto_day_night_fallback_label),
                        subtitle = "Used when sensors, GPS, or headlight flags are unavailable",
                        checked = config.manualFallbackEnabled || config.preferCustomSchedule,
                        enabled = !config.preferCustomSchedule,
                        testTag = "auto_day_night_fallback_switch",
                        onCheckedChange = { enabled ->
                            onUpdateConfig(config.copy(manualFallbackEnabled = enabled))
                        }
                    )

                    if (config.manualFallbackEnabled || config.preferCustomSchedule) {
                        TimeStepperRow(
                            label = "Day Start Time",
                            minutes = config.fallbackSunriseMinutes,
                            testTagPrefix = "auto_day_night_sunrise",
                            onChange = { next ->
                                onUpdateConfig(config.copy(fallbackSunriseMinutes = next.coerceIn(0, 1425)))
                            }
                        )
                        TimeStepperRow(
                            label = "Night Start Time",
                            minutes = config.fallbackSunsetMinutes,
                            testTagPrefix = "auto_day_night_sunset",
                            onChange = { next ->
                                onUpdateConfig(config.copy(fallbackSunsetMinutes = next.coerceIn(0, 1425)))
                            }
                        )
                    }
                }

                // Smooth Theme Transition toggle
                ToggleRow(
                    title = "Smooth Theme Transitions",
                    subtitle = "Animate backgrounds, cards, text, icons and accents when switching",
                    checked = config.smoothTransitionEnabled,
                    enabled = true,
                    testTag = "auto_day_night_smooth_transition_switch",
                    onCheckedChange = { enabled ->
                        onUpdateConfig(config.copy(smoothTransitionEnabled = enabled))
                    }
                )

                // Honest hardware & manual override note
                Text(
                    text = "${stringResource(R.string.auto_day_night_honest_note)} Selecting a theme manually always works and pauses automatic overrides.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("auto_day_night_done_button")
            ) {
                Text("Done", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StatusKV(label: String, value: String) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimeStepperRow(
    label: String,
    minutes: Int,
    testTagPrefix: String,
    onChange: (Int) -> Unit
) {
    ValueStepperRow(
        label = label,
        valueText = AutoDayNightEngine.formatMinutes(minutes),
        testTagPrefix = testTagPrefix,
        minusLabel = "-15m",
        plusLabel = "+15m",
        onMinus = { onChange(minutes - 15) },
        onPlus = { onChange(minutes + 15) }
    )
}

@Composable
private fun ValueStepperRow(
    label: String,
    valueText: String,
    testTagPrefix: String,
    minusLabel: String = "-",
    plusLabel: String = "+",
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onMinus,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_minus")
            ) { Text(minusLabel, color = palette.textPrimary) }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.panelElevated)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent
                )
            }

            OutlinedButton(
                onClick = onPlus,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTagPrefix}_plus")
            ) { Text(plusLabel, color = palette.textPrimary) }
        }
    }
}
