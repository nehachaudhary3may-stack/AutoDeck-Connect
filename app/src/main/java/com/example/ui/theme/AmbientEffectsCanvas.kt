package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight, GPU-friendly procedural ambient layer built for Android 10 head units.
 *
 * Uses zero heavy RenderEffect blurs, zero per-frame bitmap allocations, and starts an
 * animation transition ONLY when [AmbientThemeStudioConfig.animationsEnabled] is true and
 * an ambient effect is active.
 */
@Composable
fun AmbientEffectsCanvas(
    palette: AutoDeckPalette,
    config: AmbientThemeStudioConfig,
    modifier: Modifier = Modifier,
    alphaScale: Float = 1f
) {
    val hasBackground = config.activeBackgroundStyle != AmbientBackgroundStyle.THEME_DEFAULT
    val hasEffect = config.activeEffectType != AmbientEffectType.NONE
    if (!hasBackground && !hasEffect) return

    val phase = if (hasEffect && config.animationsEnabled) {
        val durationMs = (11_000f / (config.glowSpeedPercent.coerceIn(25, 150) / 100f))
            .toInt()
            .coerceIn(4_500, 20_000)
        val transition = rememberInfiniteTransition(label = "ambient_studio_loop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambient_phase"
        ).value
    } else {
        0.25f
    }

    val intensityFactor = ((config.effectIntensityPercent.coerceIn(10, 100) / 100f) * alphaScale.coerceIn(0.3f, 1.2f))
    val accent = palette.accent
    val accentSoft = palette.accentSoft
    val isLight = palette.isLightTheme

    Canvas(modifier = modifier.fillMaxSize()) {
        drawAmbientBackgroundStyle(
            style = config.activeBackgroundStyle,
            accent = accent,
            accentSoft = accentSoft,
            intensity = intensityFactor,
            isLight = isLight
        )
        drawAmbientVisualEffect(
            effect = config.activeEffectType,
            accent = accent,
            accentSoft = accentSoft,
            intensity = intensityFactor,
            phase = phase,
            isLight = isLight
        )
    }
}

private fun DrawScope.drawAmbientBackgroundStyle(
    style: AmbientBackgroundStyle,
    accent: Color,
    accentSoft: Color,
    intensity: Float,
    isLight: Boolean
) {
    val w = size.width
    val h = size.height
    val baseAlpha = if (isLight) 0.14f else 0.22f

    when (style) {
        AmbientBackgroundStyle.THEME_DEFAULT -> Unit
        AmbientBackgroundStyle.OBSIDIAN_MESH -> {
            val lineColor = accent.copy(alpha = (0.06f * intensity).coerceIn(0.01f, 0.12f))
            val step = (size.minDimension / 10f).coerceIn(36f, 84f)
            var x = -h
            while (x < w + h) {
                drawLine(lineColor, Offset(x, 0f), Offset(x + h * 0.55f, h), strokeWidth = 1f)
                x += step
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = baseAlpha * intensity), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.15f),
                    radius = w * 0.45f
                ),
                radius = w * 0.45f,
                center = Offset(w * 0.85f, h * 0.15f)
            )
        }
        AmbientBackgroundStyle.AURORA_BANDS -> {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = baseAlpha * 0.8f * intensity),
                        Color.Transparent,
                        accentSoft.copy(alpha = baseAlpha * 0.65f * intensity),
                        Color.Transparent
                    ),
                    start = Offset(0f, h * 0.08f),
                    end = Offset(w, h * 0.88f)
                )
            )
        }
        AmbientBackgroundStyle.RADIAL_HALO -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = baseAlpha * intensity), Color.Transparent),
                    center = Offset(w * 0.10f, h * 0.12f),
                    radius = size.maxDimension * 0.46f
                ),
                radius = size.maxDimension * 0.46f,
                center = Offset(w * 0.10f, h * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentSoft.copy(alpha = baseAlpha * 0.78f * intensity), Color.Transparent),
                    center = Offset(w * 0.90f, h * 0.88f),
                    radius = size.maxDimension * 0.44f
                ),
                radius = size.maxDimension * 0.44f,
                center = Offset(w * 0.90f, h * 0.88f)
            )
        }
        AmbientBackgroundStyle.HORIZON_GLOW -> {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        accent.copy(alpha = baseAlpha * 0.95f * intensity)
                    ),
                    startY = h * 0.35f,
                    endY = h
                )
            )
        }
        AmbientBackgroundStyle.CARBON_GRAIN -> {
            val lineColor = accentSoft.copy(alpha = (0.045f * intensity).coerceIn(0.01f, 0.09f))
            val spacing = 18f
            var x = -h
            while (x < w + h) {
                drawLine(lineColor, Offset(x, 0f), Offset(x + h, h), strokeWidth = 1.2f)
                x += spacing
            }
        }
    }
}

private fun DrawScope.drawAmbientVisualEffect(
    effect: AmbientEffectType,
    accent: Color,
    accentSoft: Color,
    intensity: Float,
    phase: Float,
    isLight: Boolean
) {
    val w = size.width
    val h = size.height
    val pulse = (sin(phase * 2.0 * PI) * 0.5 + 0.5).toFloat()
    val scale = if (isLight) 0.55f else 1f

    when (effect) {
        AmbientEffectType.NONE -> Unit
        AmbientEffectType.BREATHING_GLOW -> {
            val alpha = (0.10f + 0.14f * pulse) * intensity * scale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = alpha), Color.Transparent),
                    center = Offset(w * 0.06f, h * 0.50f),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(w * 0.06f, h * 0.50f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentSoft.copy(alpha = alpha * 0.85f), Color.Transparent),
                    center = Offset(w * 0.94f, h * 0.50f),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(w * 0.94f, h * 0.50f)
            )
        }
        AmbientEffectType.EDGE_STRIP -> {
            val stripAlpha = (0.35f + 0.35f * pulse) * intensity.coerceAtMost(1f)
            val glowHeight = (h * 0.09f).coerceIn(18f, 52f)
            // Top ambient LED bar + soft falloff
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.24f * stripAlpha * scale), Color.Transparent),
                    startY = 0f,
                    endY = glowHeight
                ),
                size = androidx.compose.ui.geometry.Size(w, glowHeight)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, accent.copy(alpha = stripAlpha), accentSoft.copy(alpha = stripAlpha), Color.Transparent)
                ),
                start = Offset(0f, 2f),
                end = Offset(w, 2f),
                strokeWidth = 3.5f
            )
            // Bottom ambient LED bar + soft falloff
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, accentSoft.copy(alpha = 0.22f * stripAlpha * scale)),
                    startY = h - glowHeight,
                    endY = h
                ),
                topLeft = Offset(0f, h - glowHeight),
                size = androidx.compose.ui.geometry.Size(w, glowHeight)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, accentSoft.copy(alpha = stripAlpha), accent.copy(alpha = stripAlpha), Color.Transparent)
                ),
                start = Offset(0f, h - 2f),
                end = Offset(w, h - 2f),
                strokeWidth = 3.5f
            )
        }
        AmbientEffectType.DRIFTING_ORBS -> {
            val rad = phase * 2.0 * PI
            val c1 = Offset(w * (0.18f + 0.10f * sin(rad).toFloat()), h * (0.22f + 0.08f * kotlin.math.cos(rad).toFloat()))
            val c2 = Offset(w * (0.82f - 0.10f * sin(rad + 2.0).toFloat()), h * (0.76f + 0.08f * kotlin.math.cos(rad + 1.3).toFloat()))
            val c3 = Offset(w * (0.50f + 0.18f * sin(rad + 4.1).toFloat()), h * (0.12f + 0.06f * kotlin.math.cos(rad + 3.0).toFloat()))
            val orbAlpha = 0.18f * intensity * scale
            listOf(c1 to accent, c2 to accentSoft, c3 to accent).forEachIndexed { idx, (center, col) ->
                val radius = size.minDimension * if (idx == 2) 0.28f else 0.36f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(col.copy(alpha = orbAlpha), Color.Transparent),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
        AmbientEffectType.SUBTLE_PARTICLES -> {
            val particleAlpha = (0.20f + 0.14f * pulse) * intensity * scale
            for (i in 0 until 12) {
                val baseX = ((i * 73) % 97) / 100f + 0.02f
                val baseY = (((i * 41) % 89) / 100f + 0.05f - phase * 0.25f + 1f) % 1f
                val r = if (i % 3 == 0) 3.6f else 2.2f
                drawCircle(
                    color = (if (i % 2 == 0) accent else accentSoft).copy(alpha = particleAlpha),
                    radius = r,
                    center = Offset(w * baseX, h * baseY)
                )
            }
        }
    }
}
