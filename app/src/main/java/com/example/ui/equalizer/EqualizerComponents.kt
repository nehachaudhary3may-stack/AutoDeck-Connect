package com.example.ui.equalizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerDspMath
import com.example.audio.VisualizerStatus
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Live concert-style audio frequency visualizer driven exclusively by real Android Visualizer FFT
 * frames. Never simulates fake bars when audio is paused, permission is missing, or hardware is unsupported.
 */
@Composable
fun ConcertSpectrumVisualizerCard(
    bars: List<Float>,
    peaks: List<Float>,
    status: VisualizerStatus,
    antiClippingReductionDb: Float,
    isMasterEnabled: Boolean,
    isCompactHeight: Boolean,
    onRequestVisualizerPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val chartHeight = if (isCompactHeight) 64.dp else 86.dp

    OemPanelCard(
        modifier = modifier.testTag("eq_visualizer_card"),
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (isCompactHeight) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.eq_visualizer_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (status == VisualizerStatus.ACTIVE_LIVE) {
                            palette.accentContainer
                        } else {
                            palette.buttonSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (status == VisualizerStatus.ACTIVE_LIVE) palette.accent else palette.borderSubtle
                        )
                    ) {
                        Text(
                            text = when (status) {
                                VisualizerStatus.ACTIVE_LIVE -> stringResource(R.string.eq_visualizer_live)
                                VisualizerStatus.WAITING_FOR_PLAYBACK -> "Idle"
                                VisualizerStatus.PERMISSION_REQUIRED -> "Permission Needed"
                                VisualizerStatus.UNSUPPORTED_ON_DEVICE -> "Unavailable"
                                VisualizerStatus.INACTIVE -> "Paused"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (status == VisualizerStatus.ACTIVE_LIVE) {
                                palette.accent
                            } else {
                                palette.textSecondary
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = if (isMasterEnabled && antiClippingReductionDb < -0.1f) {
                        stringResource(
                            R.string.eq_anti_clipping_badge,
                            String.format(Locale.US, "%.1f", antiClippingReductionDb)
                        )
                    } else {
                        stringResource(R.string.eq_anti_clipping_ready)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("eq_anticlip_label")
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.backgroundBottom.copy(alpha = 0.65f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
                    val count = bars.size.coerceAtLeast(1)
                    val gap = size.width * 0.012f
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)

                    // Subtle concert stage gridlines
                    val gridColor = palette.borderSubtle.copy(alpha = 0.35f)
                    listOf(0.25f, 0.55f, 0.85f).forEach { frac ->
                        val y = size.height * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                    }

                    val barBrush = Brush.verticalGradient(
                        colors = listOf(
                            palette.iconPrimary,
                            palette.accent,
                            palette.accent.copy(alpha = 0.40f)
                        )
                    )

                    for (i in 0 until count) {
                        val level = if (status == VisualizerStatus.ACTIVE_LIVE) {
                            bars[i].coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val peak = if (status == VisualizerStatus.ACTIVE_LIVE) {
                            peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val x = i * (barW + gap)
                        val minH = 3.dp.toPx()
                        val h = (size.height * level).coerceAtLeast(minH)
                        val topY = size.height - h

                        drawRoundRect(
                            brush = if (level > 0.02f) barBrush else Brush.verticalGradient(
                                listOf(
                                    palette.borderSubtle.copy(alpha = 0.5f),
                                    palette.borderSubtle.copy(alpha = 0.3f)
                                )
                            ),
                            topLeft = Offset(x, topY),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW * 0.45f, barW * 0.45f)
                        )

                        if (peak > 0.05f) {
                            val peakY = (size.height - size.height * peak).coerceIn(0f, size.height - 3f)
                            drawRoundRect(
                                color = palette.iconPrimary.copy(alpha = 0.88f),
                                topLeft = Offset(x, peakY),
                                size = Size(barW, 2.5.dp.toPx()),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }
                }

                when (status) {
                    VisualizerStatus.PERMISSION_REQUIRED -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.eq_visualizer_permission_needed),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onRequestVisualizerPermission()
                                },
                                border = BorderStroke(1.dp, palette.accent),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("eq_visualizer_permission_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.eq_visualizer_grant_permission), maxLines = 1)
                            }
                        }
                    }
                    VisualizerStatus.WAITING_FOR_PLAYBACK -> {
                        Text(
                            text = stringResource(R.string.eq_visualizer_waiting),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                    VisualizerStatus.UNSUPPORTED_ON_DEVICE -> {
                        Text(
                            text = stringResource(R.string.eq_visualizer_unsupported),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}

/**
 * Smooth vertical OEM console frequency fader for graphic EQ bands.
 */
@Composable
fun VerticalEqBandFader(
    frequencyLabel: String,
    valueDb: Float,
    minDb: Float,
    maxDb: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    bandIndex: Int,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "eq_band_slider_"
) {
    val palette = LocalAutoDeckTheme.current
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    val normalized = ((valueDb - minDb) / (maxDb - minDb).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val zeroFraction = ((0f - minDb) / (maxDb - minDb).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val dbFormatted = remember(valueDb) {
        val rounded = (valueDb * 2f).roundToInt() / 2f
        if (rounded > 0f) String.format(Locale.US, "+%.1f", rounded)
        else String.format(Locale.US, "%.1f", rounded)
    }

    Column(
        modifier = modifier
            .semantics { contentDescription = "$frequencyLabel equalizer band $dbFormatted dB" }
            .testTag("$testTagPrefix$bandIndex"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = dbFormatted,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            ),
            color = if (enabled) palette.accent else palette.textSecondary,
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .width(44.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled, minDb, maxDb) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val fractionFromBottom = (1f - (change.position.y / trackHeightPx)).coerceIn(0f, 1f)
                        val rawDb = minDb + fractionFromBottom * (maxDb - minDb)
                        val snapped = (rawDb * 2f).roundToInt() / 2f
                        onValueChange(snapped.coerceIn(minDb, maxDb))
                    }
                }
                .clickable(enabled = enabled) {
                    // Quick tap cycles tiny nudge toward 0 dB for effortless automotive centering
                    if (kotlin.math.abs(valueDb) > 0.25f) {
                        onValueChange(0f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val padV = 12.dp.toPx()
                val usableH = (size.height - padV * 2f).coerceAtLeast(12f)
                val topY = padV
                val bottomY = size.height - padV
                val zeroY = bottomY - usableH * zeroFraction
                val thumbY = bottomY - usableH * normalized

                // Background rail
                drawRoundRect(
                    color = palette.sliderTrackBg,
                    topLeft = Offset(cx - 2.5.dp.toPx(), topY),
                    size = Size(5.dp.toPx(), usableH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )

                // Zero tick mark
                drawLine(
                    color = palette.textSecondary.copy(alpha = 0.55f),
                    start = Offset(cx - 9.dp.toPx(), zeroY),
                    end = Offset(cx + 9.dp.toPx(), zeroY),
                    strokeWidth = 1.5.dp.toPx()
                )

                // Active gain fill between 0 dB and thumb
                val fillTop = minOf(zeroY, thumbY)
                val fillH = kotlin.math.abs(thumbY - zeroY)
                if (fillH > 1f) {
                    drawRoundRect(
                        color = if (enabled) palette.accent else palette.textSecondary.copy(alpha = 0.35f),
                        topLeft = Offset(cx - 2.5.dp.toPx(), fillTop),
                        size = Size(5.dp.toPx(), fillH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }

                // Metallic OEM fader knob
                val knobColor = if (enabled) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.5f)
                drawCircle(
                    color = if (enabled) palette.accent.copy(alpha = 0.28f) else Color.Transparent,
                    radius = 12.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = knobColor,
                    radius = 7.5.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
                drawCircle(
                    color = palette.panelElevated,
                    radius = 3.dp.toPx(),
                    center = Offset(cx, thumbY)
                )
            }
        }

        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun LabeledAudioSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    sliderHeight: androidx.compose.ui.unit.Dp = 34.dp
) {
    val palette = LocalAutoDeckTheme.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (enabled) palette.accent else palette.textSecondary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = palette.iconPrimary,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.sliderTrackBg,
                disabledThumbColor = palette.textSecondary.copy(alpha = 0.4f),
                disabledActiveTrackColor = palette.textSecondary.copy(alpha = 0.3f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(sliderHeight)
                .testTag(testTag)
        )
    }
}

@Composable
fun UnavailableEffectNotice(
    message: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = palette.buttonSurface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, palette.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.info(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardwareCapabilitiesCard(
    capabilities: AudioHardwareCapabilities,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val items = listOf(
        (when (capabilities.eqBackend) {
            EqBackendKind.DYNAMICS_PROCESSING_10_BAND -> "10-Band DSP"
            EqBackendKind.LEGACY_EQUALIZER -> "${capabilities.supportedBandCount}-Band EQ"
            EqBackendKind.UNAVAILABLE -> "Graphic EQ"
        }) to (capabilities.eqBackend != EqBackendKind.UNAVAILABLE),
        "Bass Boost" to capabilities.supportsBassBoost,
        "Stereo Virtualizer" to capabilities.supportsVirtualizer,
        "Concert Reverb" to capabilities.supportsReverb,
        "Loudness (+6dB)" to capabilities.supportsLoudnessEnhancer,
        "L/R Balance" to capabilities.supportsBalance,
        "Front/Rear Fader" to capabilities.supportsFader,
        "Live Spectrum" to capabilities.supportsVisualizer
    )

    OemPanelCard(
        modifier = modifier.testTag("eq_capabilities_card"),
        cornerRadius = 14.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.eq_hw_capabilities_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items.forEach { (label, supported) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (supported) palette.accentContainer else palette.buttonSurface,
                        border = BorderStroke(
                            1.dp,
                            if (supported) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (supported) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.warning(),
                                contentDescription = null,
                                tint = if (supported) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (supported) label else "$label (Unavailable)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (supported) palette.textPrimary else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SaveCustomProfileDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var nameText by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelElevated,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.eq_save_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = nameText,
                onValueChange = { if (it.length <= 28) nameText = it },
                singleLine = true,
                placeholder = { Text(text = stringResource(R.string.eq_save_dialog_hint)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eq_save_profile_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = nameText.trim()
                    if (trimmed.isNotEmpty()) {
                        onSave(trimmed)
                    }
                },
                enabled = nameText.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.testTag("eq_save_profile_confirm")
            ) {
                Text(text = stringResource(R.string.eq_save_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.theme_action_cancel), color = palette.textSecondary)
            }
        }
    )
}
