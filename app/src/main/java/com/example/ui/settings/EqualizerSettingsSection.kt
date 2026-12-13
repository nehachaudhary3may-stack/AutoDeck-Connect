package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.EqualizerConfig
import com.example.audio.SoundPreset
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Equalizer & 3D Sound Settings section inside AutoDeck Settings.
 * Includes Master ON/OFF, 3D Concert Mode ON/OFF, Bass Enhancement ON/OFF,
 * Selected Preset selector, Restore Defaults, and direct launch to the full 3D Equalizer screen.
 */
@Composable
fun EqualizerSettingsSection(
    config: EqualizerConfig,
    capabilities: AudioHardwareCapabilities,
    onMasterEnabledChange: (Boolean) -> Unit,
    onConcertModeEnabledChange: (Boolean) -> Unit,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onSelectPreset: (SoundPreset) -> Unit,
    onOpenEqualizerClick: () -> Unit,
    onRestoreDefaultsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_equalizer_section"),
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Header + Open Equalizer Studio CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.settings_section_equalizer),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = capabilities.statusDetail.ifBlank { "Offline Android AudioFX" },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        playUiClick()
                        onOpenEqualizerClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("settings_eq_open_studio_button")
                ) {
                    Text(
                        text = stringResource(R.string.settings_eq_open_studio),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Equalizer Master ON/OFF
            EqualizerSettingsToggleRow(
                title = stringResource(R.string.settings_eq_master_title),
                description = stringResource(R.string.settings_eq_master_desc),
                checked = config.masterEnabled,
                onCheckedChange = {
                    playUiClick()
                    onMasterEnabledChange(it)
                },
                testTag = "settings_eq_master_switch"
            )

            // 3D Concert Mode ON/OFF
            EqualizerSettingsToggleRow(
                title = stringResource(R.string.settings_eq_concert_title),
                description = stringResource(R.string.settings_eq_concert_desc),
                checked = config.concertModeEnabled,
                onCheckedChange = {
                    playUiClick()
                    onConcertModeEnabledChange(it)
                },
                testTag = "settings_eq_concert_switch"
            )

            // Bass Enhancement ON/OFF
            EqualizerSettingsToggleRow(
                title = stringResource(R.string.settings_eq_bass_title),
                description = stringResource(R.string.settings_eq_bass_desc),
                checked = config.bassBoostEnabled,
                onCheckedChange = {
                    playUiClick()
                    onBassBoostEnabledChange(it)
                },
                testTag = "settings_eq_bass_switch"
            )

            HorizontalDivider(color = palette.borderSubtle)

            // Selected Preset Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.eq_presets_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.accentContainer
                    ) {
                        Text(
                            text = config.selectedPreset.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoundPreset.entries.forEach { preset ->
                        val selected = config.selectedPreset == preset
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                onSelectPreset(preset)
                            },
                            label = {
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.buttonSurface,
                                labelColor = palette.textSecondary,
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier.testTag("settings_eq_preset_${preset.key}")
                        )
                    }
                }
            }

            // Restore Default Settings button
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onRestoreDefaultsClick()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_eq_restore_defaults_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.settings_eq_restore_defaults))
            }
        }
    }
}

@Composable
private fun EqualizerSettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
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
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.buttonSurface
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
