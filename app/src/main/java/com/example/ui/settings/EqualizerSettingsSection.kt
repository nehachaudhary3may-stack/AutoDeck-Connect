package com.example.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerDspMath
import com.example.audio.SoundPreset
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.equalizer.LabeledAudioSlider
import com.example.ui.equalizer.UnavailableEffectNotice
import com.example.ui.equalizer.VerticalEqBandFader
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Graphic Equalizer & Audio Settings card inside AutoDeck Settings.
 * Includes:
 * - Live 10-band smooth frequency response curve driven by real [EqualizerDspMath]
 * - Interactive 10-band vertical graphic EQ sliders (auto-switches preset to Custom)
 * - Customizable presets (Rock, Pop, Classical, Custom, Normal, etc.)
 * - Custom Bass, Midrange, and Treble tone sliders (-6 dB to +6 dB)
 * - Master, 3D Concert Mode, and Deep Bass switches
 * - Anti-clipping headroom readout, Flat 0 dB button, Restore Defaults, and Sound Studio launcher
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
    modifier: Modifier = Modifier,
    onBandLevelChange: (Int, Float) -> Unit = { _, _ -> },
    onToneChange: (Float, Float, Float) -> Unit = { _, _, _ -> },
    onFlattenClick: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    // Order presets so requested hero presets (Rock, Pop, Classical, Custom) are immediately visible
    val orderedPresets = remember {
        val featured = listOf(
            SoundPreset.ROCK,
            SoundPreset.POP,
            SoundPreset.CLASSICAL,
            SoundPreset.CUSTOM,
            SoundPreset.NORMAL,
            SoundPreset.AUTODECK_ORIGINAL
        )
        featured + SoundPreset.entries.filterNot { it in featured }
    }

    val normalizedBands = remember(config.bandLevelsDb) {
        EqualizerDspMath.normalizeTenBands(config.bandLevelsDb)
    }
    val compositeBands = remember(config) {
        EqualizerDspMath.computeCompositeTenBandDb(config)
    }
    val bassStrength = remember(config) {
        EqualizerDspMath.computeSafeBassBoostStrength(config)
    }
    val antiClipDb = remember(compositeBands, bassStrength) {
        EqualizerDspMath.computeAntiClippingPreGainDb(compositeBands, bassStrength)
    }
    val hasCustomTone = abs(config.bassToneDb) > 0.05f ||
        abs(config.midToneDb) > 0.05f ||
        abs(config.trebleToneDb) > 0.05f

    val iconTint by animateColorAsState(
        targetValue = if (config.masterEnabled) palette.accent else palette.textSecondary,
        animationSpec = tween(220),
        label = "eq_header_icon_tint"
    )

    OemPanelCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_equalizer_section"),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Section Header + Open Sound Studio CTA ─────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (config.masterEnabled) palette.accentContainer else palette.buttonSurface
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    if (config.masterEnabled) palette.accent.copy(alpha = 0.6f) else palette.borderSubtle
                                ),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.settings_section_equalizer),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_eq_open_studio_button")
                ) {
                    Text(
                        text = stringResource(R.string.settings_eq_open_studio),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // ── Preset Selector (Rock, Pop, Classical, Custom first) ───────────────────
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.eq_presets_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accentContainer,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (hasCustomTone && config.selectedPreset != SoundPreset.CUSTOM) {
                                "${config.selectedPreset.displayName} • Custom Tone"
                            } else {
                                config.selectedPreset.displayName
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    orderedPresets.forEach { preset ->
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.buttonSurface,
                                labelColor = palette.textSecondary,
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_eq_preset_${preset.key}")
                        )
                    }
                }
            }

            // ── Recessed Graphic Equalizer Curve + 10-Band Console ─────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundBottom.copy(alpha = 0.72f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_eq_graphic_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_eq_graphic_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = if (config.masterEnabled && antiClipDb < -0.1f) {
                                stringResource(
                                    R.string.eq_anti_clipping_badge,
                                    String.format(Locale.US, "%.1f", antiClipDb)
                                )
                            } else if (config.masterEnabled) {
                                stringResource(R.string.eq_anti_clipping_ready)
                            } else {
                                stringResource(R.string.settings_eq_custom_active_hint)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = {
                            playUiClick()
                            if (onFlattenClick != null) {
                                onFlattenClick()
                            } else {
                                onSelectPreset(SoundPreset.NORMAL)
                                onToneChange(0f, 0f, 0f)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        color = palette.buttonSurface,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_eq_flatten_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_eq_flatten_button),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Live Smooth Frequency Response Curve
                GraphicEqResponseCurve(
                    bandValuesDb = compositeBands,
                    minDb = EqualizerConfig.MIN_SAFE_BAND_DB,
                    maxDb = EqualizerConfig.MAX_SAFE_BAND_DB,
                    isActive = config.masterEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .testTag("settings_eq_response_curve")
                )

                // Interactive 10-Band Vertical Graphic Sliders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until 10) {
                        val freqLabel = EqualizerConfig.CANONICAL_LABELS[i]
                        VerticalEqBandFader(
                            frequencyLabel = freqLabel,
                            valueDb = normalizedBands[i],
                            minDb = EqualizerConfig.MIN_SAFE_BAND_DB,
                            maxDb = EqualizerConfig.MAX_SAFE_BAND_DB,
                            enabled = true,
                            bandIndex = i,
                            testTagPrefix = "settings_eq_band_slider_",
                            onValueChange = { newDb ->
                                onBandLevelChange(i, newDb)
                            },
                            modifier = Modifier
                                .width(48.dp)
                                .height(122.dp)
                        )
                    }
                }
            }

            // ── Custom Bass / Midrange / Treble Tone Sliders ───────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.buttonSurface.copy(alpha = 0.35f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("settings_eq_tone_panel"),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_eq_tone_title),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    if (hasCustomTone) {
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                }

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_bass_tone),
                    valueLabel = formatSignedDb(config.bassToneDb),
                    value = config.bassToneDb,
                    valueRange = -6f..6f,
                    enabled = true,
                    onValueChange = { raw ->
                        onToneChange(snapHalfDb(raw), config.midToneDb, config.trebleToneDb)
                    },
                    testTag = "settings_eq_bass_tone_slider",
                    sliderHeight = 48.dp
                )

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_mid_tone),
                    valueLabel = formatSignedDb(config.midToneDb),
                    value = config.midToneDb,
                    valueRange = -6f..6f,
                    enabled = true,
                    onValueChange = { raw ->
                        onToneChange(config.bassToneDb, snapHalfDb(raw), config.trebleToneDb)
                    },
                    testTag = "settings_eq_mid_tone_slider",
                    sliderHeight = 48.dp
                )

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_treble_tone),
                    valueLabel = formatSignedDb(config.trebleToneDb),
                    value = config.trebleToneDb,
                    valueRange = -6f..6f,
                    enabled = true,
                    onValueChange = { raw ->
                        onToneChange(config.bassToneDb, config.midToneDb, snapHalfDb(raw))
                    },
                    testTag = "settings_eq_treble_tone_slider",
                    sliderHeight = 48.dp
                )
            }

            if (capabilities.probed && !capabilities.hasAnySupportedEffect) {
                UnavailableEffectNotice(
                    message = stringResource(R.string.eq_graphic_unavailable),
                    modifier = Modifier.testTag("settings_eq_hw_unavailable_notice")
                )
            }

            HorizontalDivider(color = palette.borderSubtle)

            // ── Master & Audio DSP Switches ────────────────────────────────────────────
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

            // ── Restore Default Settings button ────────────────────────────────────────
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onRestoreDefaultsClick()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_eq_restore_defaults_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.restore(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.settings_eq_restore_defaults))
            }
        }
    }
}

/**
 * Smooth cubic-Bezier 10-band frequency response curve rendered via Compose Canvas.
 */
@Composable
private fun GraphicEqResponseCurve(
    bandValuesDb: List<Float>,
    minDb: Float,
    maxDb: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val strokeColor = if (isActive) palette.accent else palette.accent.copy(alpha = 0.58f)
    val range = (maxDb - minDb).coerceAtLeast(1f)
    val cdText = remember(bandValuesDb, isActive) {
        val status = if (isActive) "active" else "standby"
        "Graphic equalizer frequency response curve ($status)"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panelBottom.copy(alpha = 0.55f))
            .border(BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.65f)), RoundedCornerShape(10.dp))
            .semantics { contentDescription = cdText }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 30.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f || bandValuesDb.isEmpty()) return@Canvas

            val zeroY = h * ((maxDb - 0f) / range)
            // Horizontal reference lines (+10, 0, -10 dB)
            drawLine(
                color = palette.borderSubtle.copy(alpha = 0.35f),
                start = Offset(0f, 0f),
                end = Offset(w, 0f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = palette.textSecondary.copy(alpha = 0.45f),
                start = Offset(0f, zeroY),
                end = Offset(w, zeroY),
                strokeWidth = 1.2.dp.toPx()
            )
            drawLine(
                color = palette.borderSubtle.copy(alpha = 0.35f),
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 1.dp.toPx()
            )

            val stepX = if (bandValuesDb.size > 1) w / (bandValuesDb.size - 1) else w
            val points = bandValuesDb.mapIndexed { idx, db ->
                val normY = ((maxDb - db.coerceIn(minDb, maxDb)) / range)
                Offset(idx * stepX, normY * h)
            }

            // Faint vertical band guide lines
            points.forEach { pt ->
                drawLine(
                    color = palette.borderSubtle.copy(alpha = 0.18f),
                    start = Offset(pt.x, 0f),
                    end = Offset(pt.x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val curvePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(curvePath)
                lineTo(points.last().x, zeroY)
                lineTo(points.first().x, zeroY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        strokeColor.copy(alpha = if (isActive) 0.34f else 0.18f),
                        strokeColor.copy(alpha = 0.04f)
                    )
                )
            )

            drawPath(
                path = curvePath,
                color = strokeColor,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            points.forEach { pt ->
                drawCircle(
                    color = strokeColor.copy(alpha = 0.28f),
                    radius = 6.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = if (isActive) palette.iconPrimary else palette.textSecondary,
                    radius = 3.dp.toPx(),
                    center = pt
                )
            }
        }

        // Left-side dB axis labels
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text("+10", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFeatureSettings = "tnum"), color = palette.textSecondary)
            Text("0dB", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFeatureSettings = "tnum"), color = palette.textSecondary)
            Text("-10", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFeatureSettings = "tnum"), color = palette.textSecondary)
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

private fun snapHalfDb(value: Float): Float = ((value * 2f).roundToInt() / 2f).coerceIn(-6f, 6f)

private fun formatSignedDb(value: Float): String {
    val snapped = snapHalfDb(value)
    return if (snapped > 0f) String.format(Locale.US, "+%.1f dB", snapped)
    else String.format(Locale.US, "%.1f dB", snapped)
}
