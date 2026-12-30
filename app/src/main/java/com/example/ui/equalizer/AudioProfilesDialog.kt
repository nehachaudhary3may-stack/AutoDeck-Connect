package com.example.ui.equalizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.audio.AudioConflictReason
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerDspMath
import com.example.audio.EqualizerUiState
import com.example.audio.SoundPreset
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Full-featured Audio Profiles manager dialog integrated into Advanced Sound Studio 2.0.
 * Shows honest hardware DSP status, featured & full presets with live EQ curve previews,
 * saved custom profiles, instant switching, and Restore Default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioProfilesManagerDialog(
    uiState: EqualizerUiState,
    onSelectPreset: (SoundPreset) -> Unit,
    onLoadCustomProfile: (CustomEqualizerProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onSaveCustomClick: () -> Unit,
    onResetToDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val caps = uiState.capabilities
    val activeName = uiState.activeProfileDisplayName

    val statusColor = when {
        uiState.conflictReason != AudioConflictReason.NONE -> palette.warningAmber
        caps.probed && !caps.hasAnySupportedEffect -> palette.errorCoral
        uiState.isEngineAttached && uiState.config.masterEnabled -> palette.statusGreen
        uiState.config.masterEnabled -> palette.accent
        else -> palette.textSecondary
    }
    val statusText = when {
        uiState.conflictReason != AudioConflictReason.NONE -> uiState.conflictReason.label
        caps.probed && !caps.hasAnySupportedEffect ->
            stringResource(R.string.audio_profiles_status_restricted)
        uiState.isEngineAttached && uiState.config.masterEnabled -> {
            val bands = if (caps.eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND) 10 else caps.supportedBandCount
            if (bands > 0) {
                stringResource(R.string.audio_profiles_status_active_bands, bands, uiState.activePlaybackSource.displayName)
            } else {
                stringResource(R.string.audio_profiles_status_active_source, uiState.activePlaybackSource.displayName)
            }
        }
        uiState.config.masterEnabled ->
            stringResource(R.string.audio_profiles_status_ready, uiState.activePlaybackSource.displayName)
        else -> stringResource(R.string.audio_profiles_status_off)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.panelTop,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .heightIn(max = 620.dp)
                .testTag("audio_profiles_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.audio_profiles_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.audio_profiles_active_label, activeName),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.accent
                        )
                    }
                    IconButton(
                        onClick = {
                            playUiClick()
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("audio_profiles_close_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.textPrimary
                        )
                    }
                }

                // Honest DSP Hardware Status Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Saved Custom Profiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.audio_profiles_custom_header),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onSaveCustomClick()
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("audio_profiles_save_custom_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.add(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.eq_save_custom), color = palette.accent)
                        }
                    }

                    if (uiState.customProfiles.isEmpty()) {
                        Text(
                            text = stringResource(R.string.audio_profiles_custom_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.customProfiles.forEach { profile ->
                                val selected = uiState.config.selectedPreset == SoundPreset.CUSTOM &&
                                    uiState.config.activeCustomProfileId == profile.id
                                AudioProfileCard(
                                    title = profile.name,
                                    subtitle = stringResource(R.string.audio_profiles_custom_badge),
                                    bands = profile.bandLevelsDb,
                                    selected = selected,
                                    onClick = {
                                        playUiClick()
                                        onLoadCustomProfile(profile)
                                    },
                                    onDelete = {
                                        playUiClick()
                                        onDeleteCustomProfile(profile.id)
                                    },
                                    testTag = "audio_profile_item_custom_${profile.id}"
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

                    // Built-in Preset Profiles
                    Text(
                        text = stringResource(R.string.audio_profiles_presets_header),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )

                    val orderedPresets = listOf(
                        SoundPreset.BALANCED,
                        SoundPreset.VOCAL_CLARITY,
                        SoundPreset.DEEP_BASS,
                        SoundPreset.CLASSICAL,
                        SoundPreset.ROCK,
                        SoundPreset.CUSTOM
                    ) + SoundPreset.entries.filterNot {
                        it in listOf(
                            SoundPreset.BALANCED,
                            SoundPreset.VOCAL_CLARITY,
                            SoundPreset.DEEP_BASS,
                            SoundPreset.CLASSICAL,
                            SoundPreset.ROCK,
                            SoundPreset.CUSTOM
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        orderedPresets.forEach { preset ->
                            val selected = uiState.config.selectedPreset == preset &&
                                uiState.config.activeCustomProfileId.isBlank()
                            AudioProfileCard(
                                title = preset.displayName,
                                subtitle = preset.summary,
                                bands = preset.tenBandDb,
                                selected = selected,
                                onClick = {
                                    playUiClick()
                                    onSelectPreset(preset)
                                },
                                onDelete = null,
                                modifier = Modifier.width(230.dp),
                                testTag = "audio_profile_item_${preset.key}"
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onResetToDefaults()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("audio_profiles_restore_default_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.restore(),
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.audio_profiles_restore_default), color = palette.textPrimary)
                    }

                    Button(
                        onClick = {
                            playUiClick()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.audio_profiles_done))
                    }
                }
            }
        }
    }
}

/**
 * Compact quick-switch profile picker dialog launched directly from the Music Player.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioProfileQuickPickerDialog(
    uiState: EqualizerUiState,
    onSelectPreset: (SoundPreset) -> Unit,
    onLoadCustomProfile: (CustomEqualizerProfile) -> Unit,
    onOpenSoundStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val quickPresets = listOf(
        SoundPreset.BALANCED,
        SoundPreset.VOCAL_CLARITY,
        SoundPreset.DEEP_BASS,
        SoundPreset.CLASSICAL,
        SoundPreset.ROCK,
        SoundPreset.CUSTOM
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.panelTop,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("music_audio_profile_quick_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.audio_profiles_quick_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.audio_profiles_active_label, uiState.activeProfileDisplayName),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.accent
                        )
                    }
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        contentDescription = null,
                        tint = palette.accent
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPresets.forEach { preset ->
                        val selected = uiState.config.selectedPreset == preset &&
                            uiState.config.activeCustomProfileId.isBlank()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.accent else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    playUiClick()
                                    onSelectPreset(preset)
                                    onDismiss()
                                }
                                .testTag("quick_profile_${preset.key}")
                        ) {
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.onAccent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    uiState.customProfiles.forEach { profile ->
                        val selected = uiState.config.selectedPreset == SoundPreset.CUSTOM &&
                            uiState.config.activeCustomProfileId == profile.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.accent else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    playUiClick()
                                    onLoadCustomProfile(profile)
                                    onDismiss()
                                }
                                .testTag("quick_profile_custom_${profile.id}")
                        ) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.onAccent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onDismiss()
                            onOpenSoundStudio()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                    ) {
                        Text(stringResource(R.string.audio_profiles_open_studio), color = palette.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioProfileCard(
    title: String,
    subtitle: String,
    bands: List<Float>,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.accentContainer.copy(alpha = 0.78f) else palette.panelElevated.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) palette.accent else palette.textPrimary,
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
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTag}_delete")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = "Delete $title",
                            tint = palette.errorCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AudioProfileMiniCurve(
                bands = bands,
                lineColor = if (selected) palette.accent else palette.textSecondary.copy(alpha = 0.7f),
                zeroLineColor = palette.borderSubtle
            )
        }
    }
}

@Composable
private fun AudioProfileMiniCurve(
    bands: List<Float>,
    lineColor: Color,
    zeroLineColor: Color,
    modifier: Modifier = Modifier
) {
    val safeBands = EqualizerDspMath.normalizeTenBands(bands)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        drawLine(
            color = zeroLineColor.copy(alpha = 0.55f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1f
        )
        val path = Path()
        val stepX = w / (safeBands.size - 1).coerceAtLeast(1)
        safeBands.forEachIndexed { idx, db ->
            val x = idx * stepX
            val normalized = (db / 8f).coerceIn(-1f, 1f)
            val y = midY - normalized * (h * 0.42f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
        )
    }
}
