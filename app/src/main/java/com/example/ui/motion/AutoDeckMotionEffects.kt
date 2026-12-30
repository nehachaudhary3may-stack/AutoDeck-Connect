package com.example.ui.motion

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * GPU-lightweight 3D-inspired screen transitions for NavHost.
 * Uses only transform/alpha properties (no blur or offscreen shadow passes) so
 * Android 10 head units remain smooth at 60fps. Automatically falls back to
 * minimal 90ms fades when Reduced Animation mode is active.
 */
object AutoDeckScreenTransitions {

    fun enter(config: AutoDeckMotionConfig): EnterTransition {
        val duration = config.transitionDurationMs
        if (!config.effectiveScreen3d) {
            return fadeIn(animationSpec = tween(durationMillis = duration))
        }
        val slideFraction = if (config.profile == MotionProfile.IMMERSIVE_3D) 14 else 20
        val initialScale = if (config.profile == MotionProfile.IMMERSIVE_3D) 0.96f else 0.985f
        return fadeIn(animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)) +
            slideInHorizontally(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> fullWidth / slideFraction }
            ) +
            scaleIn(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                initialScale = initialScale,
                transformOrigin = TransformOrigin(0.55f, 0.5f)
            )
    }

    fun exit(config: AutoDeckMotionConfig): ExitTransition {
        val duration = (config.transitionDurationMs * 0.85f).toInt().coerceAtLeast(70)
        if (!config.effectiveScreen3d) {
            return fadeOut(animationSpec = tween(durationMillis = duration))
        }
        val slideFraction = if (config.profile == MotionProfile.IMMERSIVE_3D) 22 else 30
        val targetScale = if (config.profile == MotionProfile.IMMERSIVE_3D) 0.975f else 0.99f
        return fadeOut(animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)) +
            slideOutHorizontally(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                targetOffsetX = { fullWidth -> -fullWidth / slideFraction }
            ) +
            scaleOut(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                targetScale = targetScale,
                transformOrigin = TransformOrigin(0.45f, 0.5f)
            )
    }

    fun popEnter(config: AutoDeckMotionConfig): EnterTransition {
        val duration = config.transitionDurationMs
        if (!config.effectiveScreen3d) {
            return fadeIn(animationSpec = tween(durationMillis = duration))
        }
        val slideFraction = if (config.profile == MotionProfile.IMMERSIVE_3D) 20 else 28
        val initialScale = if (config.profile == MotionProfile.IMMERSIVE_3D) 0.975f else 0.99f
        return fadeIn(animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)) +
            slideInHorizontally(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> -fullWidth / slideFraction }
            ) +
            scaleIn(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                initialScale = initialScale,
                transformOrigin = TransformOrigin(0.45f, 0.5f)
            )
    }

    fun popExit(config: AutoDeckMotionConfig): ExitTransition {
        val duration = (config.transitionDurationMs * 0.9f).toInt().coerceAtLeast(70)
        if (!config.effectiveScreen3d) {
            return fadeOut(animationSpec = tween(durationMillis = duration))
        }
        val slideFraction = if (config.profile == MotionProfile.IMMERSIVE_3D) 14 else 20
        val targetScale = if (config.profile == MotionProfile.IMMERSIVE_3D) 0.96f else 0.985f
        return fadeOut(animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)) +
            slideOutHorizontally(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                targetOffsetX = { fullWidth -> fullWidth / slideFraction }
            ) +
            scaleOut(
                animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing),
                targetScale = targetScale,
                transformOrigin = TransformOrigin(0.55f, 0.5f)
            )
    }
}

/**
 * Reusable animated feature panel wrapper with subtle depth scale & slide.
 * Automatically falls back to a minimal fade when Reduced Animation mode is active.
 */
@Composable
fun AutoDeckAnimatedPanel(
    visible: Boolean,
    modifier: Modifier = Modifier,
    fromBottom: Boolean = true,
    content: @Composable () -> Unit
) {
    val config = LocalAutoDeckMotion.current
    val duration = config.panelDurationMs
    val enter = if (config.effectiveScreen3d) {
        fadeIn(tween(duration, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(duration, easing = FastOutSlowInEasing)) { h ->
                if (fromBottom) h / 10 else -h / 10
            } +
            scaleIn(tween(duration, easing = FastOutSlowInEasing), initialScale = 0.96f)
    } else {
        fadeIn(tween(duration))
    }
    val exit = if (config.effectiveScreen3d) {
        fadeOut(tween((duration * 0.85f).toInt().coerceAtLeast(60))) +
            slideOutVertically(tween((duration * 0.85f).toInt().coerceAtLeast(60))) { h ->
                if (fromBottom) h / 12 else -h / 12
            } +
            scaleOut(tween((duration * 0.85f).toInt().coerceAtLeast(60)), targetScale = 0.97f)
    } else {
        fadeOut(tween(duration))
    }
    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit,
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Single-pass lightweight top-edge specular rim bevel to give OEM cards crisp
 * glass/aluminum depth without blur or expensive multi-pass shadows.
 */
fun Modifier.autoDeckCardSpecularBevel(
    cornerRadius: Dp,
    isLightTheme: Boolean,
    config: AutoDeckMotionConfig
): Modifier {
    val rimAlpha = AutoDeckMotionMath.resolveCardSpecularAlpha(isLightTheme, config)
    if (rimAlpha <= 0f) return this
    return this.drawWithContent {
        drawContent()
        val strokePx = 1.dp.toPx()
        val radiusPx = cornerRadius.toPx().coerceAtLeast(0f)
        val topHighlight = if (isLightTheme) Color.White.copy(alpha = rimAlpha) else Color.White.copy(alpha = rimAlpha)
        val midFade = Color.Transparent
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to topHighlight,
                0.28f to midFade,
                1f to Color.Black.copy(alpha = if (isLightTheme) 0.04f else 0.16f)
            ),
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(
                width = (size.width - strokePx).coerceAtLeast(0f),
                height = (size.height - strokePx).coerceAtLeast(0f)
            ),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = strokePx)
        )
    }
}

/**
 * Lightweight GPU-only parallax translation modifier driven by [LocalParallaxOffset].
 * Completely inert (zero translation) when parallax is disabled or Reduced Animation is active.
 */
fun Modifier.autoDeckParallaxLayer(
    parallaxOffset: Offset,
    config: AutoDeckMotionConfig,
    depthFactor: Float = 1f
): Modifier {
    if (!config.effectiveParallax) return this
    return this.graphicsLayer {
        translationX = AutoDeckMotionMath.computeParallaxShiftPx(parallaxOffset.x, density, depthFactor, config)
        translationY = AutoDeckMotionMath.computeParallaxShiftPx(parallaxOffset.y, density, depthFactor * 0.7f, config)
    }
}

/**
 * Observes optional device gravity/accelerometer sensor ONLY when parallax is explicitly
 * enabled and hardware is present. Applies deadzone + low-pass filtering for rock-steady,
 * battery-friendly infotainment behavior.
 */
@Composable
fun rememberAutoDeckParallaxOffset(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val offsetState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            offsetState.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            offsetState.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }

        var smoothX = 0f
        var smoothY = 0f
        var baselineX = Float.NaN
        var baselineY = Float.NaN

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values.getOrNull(0) ?: return
                val rawY = event.values.getOrNull(1) ?: return
                if (baselineX.isNaN()) {
                    baselineX = rawX
                    baselineY = rawY
                }
                val normX = AutoDeckMotionMath.clampNormalized((rawX - baselineX) / 4.0f)
                val normY = AutoDeckMotionMath.clampNormalized((rawY - baselineY) / 4.0f)
                // Low-pass filter to keep subtle motion silky smooth on head units
                smoothX = smoothX * 0.85f + normX * 0.15f
                smoothY = smoothY * 0.85f + normY * 0.15f
                val prev = offsetState.value
                if (abs(smoothX - prev.x) > 0.02f || abs(smoothY - prev.y) > 0.02f) {
                    offsetState.value = Offset(smoothX, smoothY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = runCatching {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }.getOrDefault(false)

        onDispose {
            if (registered) {
                runCatching { sensorManager.unregisterListener(listener) }
            }
            offsetState.value = Offset.Zero
        }
    }

    return offsetState
}
