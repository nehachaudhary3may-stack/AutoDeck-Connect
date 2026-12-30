package com.example.ui.drivemode

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.SoundPreset
import com.example.drivemode.DrivingModeId
import com.example.drivemode.DrivingModeProfile
import com.example.drivemode.DrivingModeShortcut
import com.example.drivemode.SmartDrivingModesDefaults
import com.example.profiles.DriverProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.dashboard.HomePrimaryWidgetSize
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.WidgetThemeMode

@Composable
fun DrivingModeEditorDialog(
    initialProfile: DrivingModeProfile,
    canWriteSystemSettings: Boolean,
    onSave: (DrivingModeProfile) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit,
    driverProfiles: List<DriverProfile> = emptyList(),
    isVehicleMoving: Boolean = false
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var draft by remember(initialProfile) { mutableStateOf(initialProfile.sanitized()) }

    val coreThemes = remember {
        listOf(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeId.WHITE_MODE,
            AutoDeckThemeId.ORIGINAL_PURPLE,
            AutoDeckThemeId.GRAPHITE_BLACK,
            AutoDeckThemeId.MIDNIGHT_BLUE,
            AutoDeckThemeId.VIOLET_MODE,
            AutoDeckThemeId.BEIGE,
            AutoDeckThemeId.BURGUNDY
        )
    }
    val eqChoices = remember {
        listOf(
            null,
            SoundPreset.NORMAL,
            SoundPreset.AUTODECK_ORIGINAL,
            SoundPreset.VOCAL_CLARITY,
            SoundPreset.POP,
            SoundPreset.ROCK,
            SoundPreset.ACOUSTIC,
            SoundPreset.CLASSICAL,
            SoundPreset.DEEP_BASS
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("driving_mode_editor_dialog"),
        title = {
            Text(
                text = "Customize ${draft.modeId.title} Mode",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Brightness Section
                EditorSectionCard(
                    title = "Display Brightness",
                    enabled = draft.applyBrightness,
                    onToggle = { draft = draft.copy(applyBrightness = it) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Target level", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text(
                            "${draft.brightnessPercent}%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent
                        )
                    }
                    Slider(
                        value = draft.brightnessPercent.toFloat(),
                        onValueChange = { draft = draft.copy(brightnessPercent = it.toInt().coerceIn(5, 100)) },
                        valueRange = 5f..100f,
                        enabled = draft.applyBrightness,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.sliderInactive
                        ),
                        modifier = Modifier.testTag("dm_editor_brightness_slider")
                    )
                    if (!canWriteSystemSettings) {
                        Text(
                            text = "Note: System brightness permission is not granted yet; only in-app window brightness applies until enabled.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAmber
                        )
                    }
                }

                // Launcher Theme Section
                EditorSectionCard(
                    title = "Launcher Theme",
                    enabled = draft.applyTheme,
                    onToggle = { draft = draft.copy(applyTheme = it) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        coreThemes.forEach { theme ->
                            FilterChip(
                                selected = draft.themeId == theme,
                                onClick = { playUiClick(); draft = draft.copy(themeId = theme) },
                                enabled = draft.applyTheme,
                                label = { Text(theme.displayName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accentContainer,
                                    selectedLabelColor = palette.accent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dm_editor_theme_${theme.key}")
                            )
                        }
                    }
                }

                // Dashboard Layout & Widget Theme Section
                EditorSectionCard(
                    title = "Home Layout & Widget Theme",
                    enabled = draft.applyDashboardLayout,
                    onToggle = { draft = draft.copy(applyDashboardLayout = it) }
                ) {
                    Text("Primary Widget Mode", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HomePrimaryWidgetMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draft.primaryWidgetMode == mode,
                                onClick = { playUiClick(); draft = draft.copy(primaryWidgetMode = mode) },
                                enabled = draft.applyDashboardLayout,
                                label = { Text(mode.label, maxLines = 1) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    Text("Primary Widget Size", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HomePrimaryWidgetSize.entries.forEach { size ->
                            FilterChip(
                                selected = draft.primaryWidgetSize == size,
                                onClick = { playUiClick(); draft = draft.copy(primaryWidgetSize = size) },
                                enabled = draft.applyDashboardLayout,
                                label = { Text(size.label, maxLines = 1) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Apply widget theme", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(
                            checked = draft.applyWidgetTheme,
                            onCheckedChange = { draft = draft.copy(applyWidgetTheme = it) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidgetThemeMode.entries.forEach { wt ->
                            FilterChip(
                                selected = draft.widgetThemeMode == wt,
                                onClick = { playUiClick(); draft = draft.copy(widgetThemeMode = wt) },
                                enabled = draft.applyWidgetTheme,
                                label = {
                                    Text(
                                        when (wt) {
                                            WidgetThemeMode.FOLLOW_APP -> "Follow App"
                                            WidgetThemeMode.DARK -> "Dark"
                                            WidgetThemeMode.BEIGE -> "Beige"
                                        },
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Minimal dashboard mode", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Text(
                                text = "Keeps layout uncluttered for low-glare night driving.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = draft.minimalDashboard,
                            onCheckedChange = { draft = draft.copy(minimalDashboard = it) },
                            modifier = Modifier.testTag("dm_editor_minimal_dashboard_switch")
                        )
                    }
                }

                // Clock Appearance Section (ideal for Night Mode & Long Journey)
                EditorSectionCard(
                    title = "Clock Appearance",
                    enabled = draft.applyClockStyle,
                    onToggle = { draft = draft.copy(applyClockStyle = it) }
                ) {
                    Text("Clock style", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DynamicClockStyle.entries.forEach { style ->
                            FilterChip(
                                selected = draft.clockStyle == style,
                                onClick = { playUiClick(); draft = draft.copy(clockStyle = style) },
                                enabled = draft.applyClockStyle,
                                label = { Text(style.displayName, maxLines = 1) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dm_editor_clock_${style.key}")
                            )
                        }
                    }
                    Text("Clock theme", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScreensaverThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draft.clockThemeMode == mode,
                                onClick = { playUiClick(); draft = draft.copy(clockThemeMode = mode) },
                                enabled = draft.applyClockStyle,
                                label = { Text(mode.displayName, maxLines = 1) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }

                if (draft.modeId == DrivingModeId.PASSENGER) {
                    EditorSectionCard(
                        title = "Passenger Experience",
                        enabled = draft.ambientSoundEnabled,
                        onToggle = { draft = draft.copy(ambientSoundEnabled = it) }
                    ) {
                        Text(
                            text = if (draft.ambientSoundEnabled) {
                                "Highlights Ambient Sound Studio in Passenger Mode."
                            } else {
                                "Ambient Sound Studio stays optional."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = if (isVehicleMoving) {
                                "Motion Safety Active: Vehicle is moving, so video and distracting media browsing remain restricted until parked."
                            } else {
                                "Safety Policy: Passenger Mode never auto-activates while moving, and distracting media controls stay restricted in motion."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAmber
                        )
                    }
                }

                if (driverProfiles.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelElevated,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Linked Driver Profile (Optional)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Associates this experience with a profile from Driver Profile Studio without overwriting its snapshot.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = draft.preferredDriverProfileId.isBlank(),
                                    onClick = {
                                        playUiClick()
                                        draft = draft.copy(preferredDriverProfileId = "")
                                    },
                                    label = { Text("Keep Current Driver", maxLines = 1) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                                driverProfiles.forEach { dp ->
                                    FilterChip(
                                        selected = draft.preferredDriverProfileId == dp.id,
                                        onClick = {
                                            playUiClick()
                                            draft = draft.copy(preferredDriverProfileId = dp.id)
                                        },
                                        label = { Text(dp.name, maxLines = 1) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("dm_editor_driver_${dp.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Preferred Widgets Section
                EditorSectionCard(
                    title = "Replace Widget Dashboard Layout",
                    enabled = draft.applyPreferredWidgets,
                    onToggle = { draft = draft.copy(applyPreferredWidgets = it) }
                ) {
                    Text(
                        text = "Optional: When enabled, activating ${draft.modeId.title} replaces Widget Dashboard cards with your selected widgets below (${draft.preferredWidgetTypes.size}/12).",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AutoDeckWidgetType.entries.forEach { wt ->
                            val selected = wt in draft.preferredWidgetTypes
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    playUiClick()
                                    val next = if (selected) {
                                        draft.preferredWidgetTypes - wt
                                    } else {
                                        (draft.preferredWidgetTypes + wt).take(12)
                                    }
                                    draft = draft.copy(preferredWidgetTypes = next)
                                },
                                enabled = draft.applyPreferredWidgets,
                                label = { Text(wt.title, maxLines = 1) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }

                // Sound Preferences Section
                EditorSectionCard(
                    title = "Sound & Equalizer Preferences",
                    enabled = draft.applySoundPreferences,
                    onToggle = { draft = draft.copy(applySoundPreferences = it) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Touch UI sounds", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(
                            checked = draft.uiSoundsEnabled,
                            enabled = draft.applySoundPreferences,
                            onCheckedChange = { draft = draft.copy(uiSoundsEnabled = it) },
                            modifier = Modifier.testTag("dm_editor_ui_sounds_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("UI sound volume", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text(
                            "${draft.uiSoundVolumePercent}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = palette.accent
                        )
                    }
                    Slider(
                        value = draft.uiSoundVolumePercent.toFloat(),
                        onValueChange = { draft = draft.copy(uiSoundVolumePercent = it.toInt().coerceIn(0, 100)) },
                        valueRange = 0f..100f,
                        enabled = draft.applySoundPreferences && draft.uiSoundsEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.sliderInactive
                        )
                    )
                    Text("Equalizer preset", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        eqChoices.forEach { preset ->
                            FilterChip(
                                selected = draft.soundPreset == preset,
                                onClick = { playUiClick(); draft = draft.copy(soundPreset = preset) },
                                enabled = draft.applySoundPreferences,
                                label = { Text(preset?.displayName ?: "Keep Current", maxLines = 1) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }

                // Shortcuts Section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Pinned Shortcuts (${draft.preferredShortcuts.size}/4)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DrivingModeShortcut.entries.forEach { sc ->
                                val selected = sc in draft.preferredShortcuts
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        playUiClick()
                                        val next = if (selected) {
                                            draft.preferredShortcuts - sc
                                        } else if (draft.preferredShortcuts.size < 4) {
                                            draft.preferredShortcuts + sc
                                        } else {
                                            draft.preferredShortcuts
                                        }
                                        draft = draft.copy(preferredShortcuts = next)
                                    },
                                    label = { Text(sc.label, maxLines = 1) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dm_editor_shortcut_${sc.key}")
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onSave(draft.sanitized())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.testTag("dm_editor_save_button")
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        playUiClick()
                        draft = SmartDrivingModesDefaults.defaultProfile(draft.modeId)
                        onResetToDefault()
                    },
                    modifier = Modifier.testTag("dm_editor_reset_button")
                ) {
                    Text("Defaults")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun EditorSectionCard(
    title: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, if (enabled) palette.accent.copy(alpha = 0.45f) else palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle
                )
            }
            content()
        }
    }
}
