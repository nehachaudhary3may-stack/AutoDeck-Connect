package com.example.ui.visualizer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.visualizer.MusicVisualizerFrame
import com.example.visualizer.VisualizerCaptureState
import com.example.visualizer.VisualizerResolvedColors
import com.example.visualizer.VisualizerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class VisualizerParticleSeed(
    val angleRad: Float,
    val baseRadiusRatio: Float,
    val sizeDp: Float,
    val bandIndex: Int, // 0 = bass, 1 = mid, 2 = treble
    val orbitOffset: Float
)

/**
 * High-efficiency Compose Canvas renderer for all 5 AutoDeck Music Visualizer Studio styles.
 *
 * Strict honesty rule: when [captureState] is not [VisualizerCaptureState.LIVE] or
 * [frame.hasLiveSignal] is false, every style draws a clean static baseline with zero fake movement.
 */
@Composable
fun MusicVisualizerCanvas(
    style: VisualizerStyle,
    frame: MusicVisualizerFrame,
    captureState: VisualizerCaptureState,
    colors: VisualizerResolvedColors,
    effectsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val isLiveReactive = effectsEnabled &&
        captureState == VisualizerCaptureState.LIVE &&
        frame.hasLiveSignal

    val safeFrame = if (isLiveReactive) frame else MusicVisualizerFrame.ZERO

    val particleSeeds = remember {
        List(44) { idx ->
            val goldenAngle = (idx * 2.3999632f)
            val baseR = 0.22f + ((idx % 11) / 10f) * 0.52f
            val dotSize = 2.6f + (idx % 4) * 1.4f
            VisualizerParticleSeed(
                angleRad = goldenAngle,
                baseRadiusRatio = baseR,
                sizeDp = dotSize,
                bandIndex = idx % 3,
                orbitOffset = (idx % 7) * 0.14f
            )
        }
    }

    AnimatedContent(
        targetState = style,
        transitionSpec = {
            if (effectsEnabled) {
                (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith
                    fadeOut(tween(180))
            } else {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            }
        },
        label = "visualizer_style_transition",
        modifier = modifier
            .fillMaxSize()
            .testTag("visualizer_canvas_${style.key}")
    ) { activeStyle ->
        when (activeStyle) {
            VisualizerStyle.SPECTRUM_BARS -> SpectrumBarsCanvas(safeFrame, colors, isLiveReactive)
            VisualizerStyle.WAVEFORM -> WaveformCanvas(safeFrame, colors, isLiveReactive)
            VisualizerStyle.CIRCULAR_SPECTRUM -> CircularSpectrumCanvas(safeFrame, colors, isLiveReactive)
            VisualizerStyle.PARTICLES -> ParticlesCanvas(safeFrame, colors, particleSeeds, isLiveReactive)
            VisualizerStyle.MINIMAL -> MinimalVisualizerCanvas(safeFrame, colors, isLiveReactive)
        }
    }
}

@Composable
private fun SpectrumBarsCanvas(
    frame: MusicVisualizerFrame,
    colors: VisualizerResolvedColors,
    isLive: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val count = frame.bins.size.coerceAtLeast(1)
        val horizontalPad = w * 0.05f
        val usableW = w - horizontalPad * 2f
        val slotW = usableW / count
        val barW = (slotW * 0.64f).coerceAtLeast(3f)
        val baselineY = h * 0.78f
        val maxBarH = h * 0.56f
        val radius = CornerRadius(barW / 2f, barW / 2f)

        // Subtle baseline horizon
        drawLine(
            color = colors.secondary.copy(alpha = 0.24f),
            start = Offset(horizontalPad, baselineY + 4f),
            end = Offset(w - horizontalPad, baselineY + 4f),
            strokeWidth = 2f
        )

        val gradient = Brush.verticalGradient(
            colors = listOf(colors.peak, colors.primary, colors.secondary.copy(alpha = 0.65f)),
            startY = baselineY - maxBarH,
            endY = baselineY
        )

        for (i in 0 until count) {
            val level = if (isLive) frame.bins[i].coerceIn(0f, 1f) else 0f
            val peak = if (isLive) frame.peaks.getOrElse(i) { 0f }.coerceIn(0f, 1f) else 0f
            val barH = (level * maxBarH).coerceAtLeast(4f)
            val x = horizontalPad + i * slotW + (slotW - barW) / 2f
            val topY = baselineY - barH

            drawRoundRect(
                brush = if (isLive && level > 0.01f) gradient else Brush.verticalGradient(
                    listOf(colors.primary.copy(alpha = 0.28f), colors.primary.copy(alpha = 0.14f))
                ),
                topLeft = Offset(x, topY),
                size = Size(barW, barH),
                cornerRadius = radius
            )

            // Crisp reflection beneath baseline (only subtle when live)
            if (isLive && level > 0.02f) {
                val reflH = (barH * 0.20f).coerceAtMost(h - baselineY - 12f).coerceAtLeast(0f)
                if (reflH > 1f) {
                    drawRoundRect(
                        color = colors.primary.copy(alpha = 0.14f),
                        topLeft = Offset(x, baselineY + 8f),
                        size = Size(barW, reflH),
                        cornerRadius = radius
                    )
                }
            }

            // Floating peak-hold marker
            if (isLive && peak > 0.04f) {
                val peakY = (baselineY - peak * maxBarH - 6f).coerceAtLeast(h * 0.12f)
                drawRoundRect(
                    color = colors.peak.copy(alpha = 0.88f),
                    topLeft = Offset(x, peakY),
                    size = Size(barW, 3.5f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
    }
}

@Composable
private fun WaveformCanvas(
    frame: MusicVisualizerFrame,
    colors: VisualizerResolvedColors,
    isLive: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val samples = frame.waveform
        val count = samples.size
        val midY = h * 0.50f
        val padX = w * 0.04f
        val usableW = w - padX * 2f
        val amp = h * 0.34f

        // Center reference line
        drawLine(
            color = colors.secondary.copy(alpha = 0.20f),
            start = Offset(padX, midY),
            end = Offset(w - padX, midY),
            strokeWidth = 1.5f
        )

        if (!isLive || count < 2) {
            drawLine(
                color = colors.primary.copy(alpha = 0.42f),
                start = Offset(padX, midY),
                end = Offset(w - padX, midY),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val primaryPath = Path()
        val secondaryPath = Path()
        val stepX = usableW / (count - 1)

        for (i in 0 until count) {
            val x = padX + i * stepX
            val s = samples[i].coerceIn(-1f, 1f)
            val y1 = midY - s * amp
            val y2 = midY + s * amp * 0.55f
            if (i == 0) {
                primaryPath.moveTo(x, y1)
                secondaryPath.moveTo(x, y2)
            } else {
                val prevX = padX + (i - 1) * stepX
                val ctrlX = (prevX + x) * 0.5f
                val prevS = samples[i - 1].coerceIn(-1f, 1f)
                primaryPath.cubicTo(ctrlX, midY - prevS * amp, ctrlX, y1, x, y1)
                secondaryPath.cubicTo(ctrlX, midY + prevS * amp * 0.55f, ctrlX, y2, x, y2)
            }
        }

        drawPath(
            path = secondaryPath,
            color = colors.secondary.copy(alpha = 0.38f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )
        drawPath(
            path = primaryPath,
            brush = Brush.horizontalGradient(listOf(colors.secondary, colors.primary, colors.peak)),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun CircularSpectrumCanvas(
    frame: MusicVisualizerFrame,
    colors: VisualizerResolvedColors,
    isLive: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val minDim = min(w, h)
        if (minDim <= 0f) return@Canvas

        val center = Offset(w / 2f, h / 2f)
        val bassBoost = if (isLive) frame.bassEnergy * minDim * 0.04f else 0f
        val innerR = minDim * 0.22f + bassBoost
        val maxSpikeLen = minDim * 0.20f

        // Soft ambient ring glow (only scales with real bass)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.glow.copy(alpha = if (isLive) 0.24f + frame.bassEnergy * 0.2f else 0.08f), Color.Transparent),
                center = center,
                radius = innerR + maxSpikeLen * 0.9f
            ),
            radius = innerR + maxSpikeLen * 0.9f,
            center = center
        )

        // Precision OEM inner ring
        drawCircle(
            color = colors.primary.copy(alpha = if (isLive) 0.80f else 0.32f),
            radius = innerR,
            center = center,
            style = Stroke(width = 3.5f)
        )

        val count = frame.bins.size
        for (i in 0 until count) {
            val angle = (i.toDouble() / count.toDouble()) * 2.0 * PI - PI / 2.0
            val level = if (isLive) frame.bins[i].coerceIn(0f, 1f) else 0f
            val spikeLen = (level * maxSpikeLen).coerceAtLeast(if (isLive) 4f else 5f)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val start = Offset(center.x + cosA * (innerR + 6f), center.y + sinA * (innerR + 6f))
            val end = Offset(center.x + cosA * (innerR + 6f + spikeLen), center.y + sinA * (innerR + 6f + spikeLen))

            drawLine(
                color = if (level > 0.65f) colors.peak else if (i % 2 == 0) colors.primary else colors.secondary,
                start = start,
                end = end,
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                alpha = if (isLive) 0.55f + level * 0.45f else 0.25f
            )
        }
    }
}

@Composable
private fun ParticlesCanvas(
    frame: MusicVisualizerFrame,
    colors: VisualizerResolvedColors,
    seeds: List<VisualizerParticleSeed>,
    isLive: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val minDim = min(w, h)
        if (minDim <= 0f) return@Canvas

        val center = Offset(w / 2f, h / 2f)
        val bass = if (isLive) frame.bassEnergy else 0f
        val mid = if (isLive) frame.midEnergy else 0f
        val treble = if (isLive) frame.trebleEnergy else 0f

        drawCircle(
            color = colors.primary.copy(alpha = if (isLive) 0.16f + bass * 0.22f else 0.08f),
            radius = minDim * (0.11f + bass * 0.08f),
            center = center
        )

        seeds.forEach { seed ->
            val energy = when (seed.bandIndex) {
                0 -> bass
                1 -> mid
                else -> treble
            }
            val angle = seed.angleRad + if (isLive) energy * seed.orbitOffset else 0f
            val r = minDim * (seed.baseRadiusRatio * 0.48f + energy * 0.16f)
            val px = center.x + cos(angle) * r * (w / minDim).coerceAtMost(1.35f)
            val py = center.y + sin(angle) * r
            val radiusPx = (seed.sizeDp * density * (0.75f + energy * 0.95f)).coerceAtLeast(2.5f)
            val alpha = if (isLive) (0.28f + energy * 0.68f).coerceIn(0f, 1f) else 0.18f
            val dotColor = when (seed.bandIndex) {
                0 -> colors.primary
                1 -> colors.secondary
                else -> colors.peak
            }
            drawCircle(
                color = dotColor.copy(alpha = alpha),
                radius = radiusPx,
                center = Offset(px, py)
            )
        }
    }
}

@Composable
private fun MinimalVisualizerCanvas(
    frame: MusicVisualizerFrame,
    colors: VisualizerResolvedColors,
    isLive: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerY = h * 0.52f
        val maxSpan = w * 0.72f
        val leftBase = (w - maxSpan) / 2f

        val energy = if (isLive) frame.overallEnergy.coerceIn(0f, 1f) else 0f
        val bass = if (isLive) frame.bassEnergy.coerceIn(0f, 1f) else 0f

        // Subtle track baseline
        drawRoundRect(
            color = colors.secondary.copy(alpha = 0.22f),
            topLeft = Offset(leftBase, centerY - 3f),
            size = Size(maxSpan, 6f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // Centered stereo energy bar
        if (isLive && energy > 0.01f) {
            val activeW = (maxSpan * energy).coerceAtLeast(18f)
            val startX = (w - activeW) / 2f
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(colors.secondary, colors.peak, colors.primary)),
                topLeft = Offset(startX, centerY - 5f - bass * 6f),
                size = Size(activeW, 10f + bass * 12f),
                cornerRadius = CornerRadius(99f, 99f)
            )
        }

        // Minimalist side ticks for bass/mid/treble
        val labels = listOf(frame.bassEnergy, frame.midEnergy, frame.trebleEnergy)
        val dotSpacing = 28.dp.toPx()
        val dotsStartX = w / 2f - dotSpacing
        val dotsY = centerY + 34.dp.toPx()
        labels.forEachIndexed { idx, value ->
            val v = if (isLive) value.coerceIn(0f, 1f) else 0f
            drawCircle(
                color = if (idx == 0) colors.primary.copy(alpha = 0.3f + v * 0.7f)
                else if (idx == 1) colors.secondary.copy(alpha = 0.3f + v * 0.7f)
                else colors.peak.copy(alpha = 0.25f + v * 0.75f),
                radius = 4.dp.toPx() + v * 6.dp.toPx(),
                center = Offset(dotsStartX + idx * dotSpacing, dotsY)
            )
        }
    }
}
