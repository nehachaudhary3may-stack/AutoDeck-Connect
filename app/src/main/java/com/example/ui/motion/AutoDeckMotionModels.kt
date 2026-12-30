package com.example.ui.motion

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Motion intensity profile tailored for Android 10+ automotive head units.
 *
 * - [IMMERSIVE_3D]: Lightweight GPU-only 3D-inspired depth transitions, subtle card rim bevel,
 *   spring press depth, and optional parallax shift.
 * - [BALANCED]: Smooth slide/fade transitions and gentle press scale without parallax or tilt.
 * - [REDUCED]: Minimal 90ms fade transitions, flat cards, zero rotation/parallax for low-power
 *   head units or users preferring reduced motion.
 */
enum class MotionProfile(
    val key: String,
    val label: String,
    val description: String
) {
    IMMERSIVE_3D(
        key = "immersive_3d",
        label = "3D Cockpit",
        description = "Smooth depth transitions, subtle card bevel & optional parallax"
    ),
    BALANCED(
        key = "balanced",
        label = "Balanced",
        description = "Clean slide transitions and gentle press depth with lower GPU load"
    ),
    REDUCED(
        key = "reduced",
        label = "Reduced Animation",
        description = "Minimal fades, flat cards & zero parallax for maximum smoothness"
    );

    companion object {
        fun fromKey(key: String?): MotionProfile =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: IMMERSIVE_3D
    }
}

@Immutable
data class AutoDeckMotionConfig(
    val profile: MotionProfile = MotionProfile.IMMERSIVE_3D,
    val cardDepthEnabled: Boolean = true,
    val screenTransitions3dEnabled: Boolean = true,
    val parallaxEnabled: Boolean = false
) {
    val isReducedMotion: Boolean
        get() = profile == MotionProfile.REDUCED

    val effectiveCardDepth: Boolean
        get() = cardDepthEnabled && !isReducedMotion

    val effectiveScreen3d: Boolean
        get() = screenTransitions3dEnabled && !isReducedMotion

    val effectiveParallax: Boolean
        get() = parallaxEnabled && profile == MotionProfile.IMMERSIVE_3D

    val transitionDurationMs: Int
        get() = when {
            isReducedMotion -> 90
            profile == MotionProfile.BALANCED -> 190
            else -> 260
        }

    val panelDurationMs: Int
        get() = when {
            isReducedMotion -> 80
            profile == MotionProfile.BALANCED -> 180
            else -> 230
        }
}

val LocalAutoDeckMotion = staticCompositionLocalOf { AutoDeckMotionConfig() }
val LocalParallaxOffset = compositionLocalOf { Offset.Zero }

object AutoDeckMotionMath {
    const val MAX_TILT_DEGREES = 2.2f
    const val MAX_PARALLAX_DP = 6.0f

    fun clampNormalized(value: Float): Float =
        if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f

    /**
     * Converts normalized offset (-1..1) into subtle perspective tilt degrees,
     * keeping cockpit typography sharp and readable.
     */
    fun computeDepthTiltDegrees(
        normalizedOffset: Float,
        config: AutoDeckMotionConfig,
        maxDegrees: Float = MAX_TILT_DEGREES
    ): Float {
        if (!config.effectiveCardDepth) return 0f
        val scale = if (config.profile == MotionProfile.IMMERSIVE_3D) 1f else 0.45f
        return clampNormalized(normalizedOffset) * maxDegrees * scale
    }

    /**
     * Computes lightweight pixel translation for optional parallax background/hero layers.
     */
    fun computeParallaxShiftPx(
        normalizedOffset: Float,
        density: Float,
        depthFactor: Float,
        config: AutoDeckMotionConfig
    ): Float {
        if (!config.effectiveParallax || density <= 0f || !depthFactor.isFinite()) return 0f
        val clampedDepth = depthFactor.coerceIn(0f, 1.5f)
        return clampNormalized(normalizedOffset) * MAX_PARALLAX_DP * density * clampedDepth
    }

    /**
     * Subtle top-edge specular rim alpha tuned for both Day (White Mode) and Night OEM themes.
     */
    fun resolveCardSpecularAlpha(isLightTheme: Boolean, config: AutoDeckMotionConfig): Float {
        if (!config.effectiveCardDepth) return 0f
        return when {
            config.profile == MotionProfile.IMMERSIVE_3D && isLightTheme -> 0.55f
            config.profile == MotionProfile.IMMERSIVE_3D -> 0.22f
            isLightTheme -> 0.32f
            else -> 0.12f
        }
    }

    fun resolvePressScale(isPressed: Boolean, config: AutoDeckMotionConfig): Float {
        if (!isPressed) return 1f
        return when {
            config.isReducedMotion -> 1f
            config.profile == MotionProfile.BALANCED -> 0.985f
            else -> 0.972f
        }
    }
}

object AutoDeckMotionCodec {
    fun encode(config: AutoDeckMotionConfig): String = JSONObject().apply {
        put("version", 1)
        put("profile", config.profile.key)
        put("cardDepthEnabled", config.cardDepthEnabled)
        put("screenTransitions3dEnabled", config.screenTransitions3dEnabled)
        put("parallaxEnabled", config.parallaxEnabled)
    }.toString()

    fun decode(rawJson: String?): AutoDeckMotionConfig {
        if (rawJson.isNullOrBlank()) return AutoDeckMotionConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            AutoDeckMotionConfig(
                profile = MotionProfile.fromKey(obj.optString("profile")),
                cardDepthEnabled = obj.optBoolean("cardDepthEnabled", true),
                screenTransitions3dEnabled = obj.optBoolean("screenTransitions3dEnabled", true),
                parallaxEnabled = obj.optBoolean("parallaxEnabled", false)
            )
        }.getOrDefault(AutoDeckMotionConfig())
    }
}

/**
 * Lightweight SharedPreferences-backed persistence for 3D Interface & Motion settings.
 * Reads synchronously on startup so the first frame already matches the user's preference.
 */
class AutoDeckMotionRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _config = MutableStateFlow(loadImmediate())
    val config: StateFlow<AutoDeckMotionConfig> = _config.asStateFlow()

    private fun loadImmediate(): AutoDeckMotionConfig =
        AutoDeckMotionCodec.decode(prefs.getString(KEY_CONFIG_JSON, null))

    fun update(newConfig: AutoDeckMotionConfig) {
        _config.value = newConfig
        prefs.edit().putString(KEY_CONFIG_JSON, AutoDeckMotionCodec.encode(newConfig)).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_motion_prefs"
        private const val KEY_CONFIG_JSON = "motion_config_json"
    }
}
