package com.example.display

import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.AutoDeckPalette
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class DisplayProfileSlot(val key: String, val label: String) {
    DAY("day", "Day"),
    NIGHT("night", "Night");

    companion object {
        fun fromKey(key: String?): DisplayProfileSlot =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NIGHT
    }
}

enum class DisplayCalibrationModeBehavior(val key: String, val label: String, val summary: String) {
    FOLLOW_THEME("follow_theme", "Follow Theme", "Uses Day calibration on light themes and Night on dark themes."),
    ALWAYS_DAY("day", "Always Day", "Locks AutoDeck calibration to your Day display preferences."),
    ALWAYS_NIGHT("night", "Always Night", "Locks AutoDeck calibration to your Night display preferences.");

    companion object {
        fun fromKey(key: String?): DisplayCalibrationModeBehavior =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FOLLOW_THEME
    }
}

enum class DisplayDensityPreset(
    val key: String,
    val label: String,
    val uiScale: Float,
    val textScale: Float,
    val description: String
) {
    COMPACT("compact", "Compact", 0.92f, 0.92f, "More dashboard info while keeping 48dp touch targets."),
    STANDARD("standard", "Standard", 1.00f, 1.00f, "Balanced factory AutoDeck proportions."),
    SPACIOUS("spacious", "Spacious", 1.08f, 1.12f, "Larger labels and controls for quick glances on the road.");

    companion object {
        fun fromKey(key: String?): DisplayDensityPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: STANDARD
    }
}

@Immutable
data class DisplayCalibrationProfile(
    val brightnessPercent: Int = 80,
    val contrastMultiplier: Float = 1.00f,
    val warmthShift: Float = 0.00f,       // -1.0 (cool) to +1.0 (warm)
    val saturationMultiplier: Float = 1.00f,
    val softDimPercent: Int = 0,          // app-level glare-reduction overlay (0..35%)
    val uiScale: Float = 1.00f,           // 0.90..1.16
    val textScale: Float = 1.00f,         // 0.85..1.30
    val densityPreset: DisplayDensityPreset = DisplayDensityPreset.STANDARD
) {
    fun clamped(): DisplayCalibrationProfile = copy(
        brightnessPercent = brightnessPercent.coerceIn(MIN_BRIGHTNESS_PERCENT, MAX_BRIGHTNESS_PERCENT),
        contrastMultiplier = contrastMultiplier.coerceIn(MIN_CONTRAST, MAX_CONTRAST),
        warmthShift = warmthShift.coerceIn(MIN_WARMTH, MAX_WARMTH),
        saturationMultiplier = saturationMultiplier.coerceIn(MIN_SATURATION, MAX_SATURATION),
        softDimPercent = softDimPercent.coerceIn(MIN_SOFT_DIM_PERCENT, MAX_SOFT_DIM_PERCENT),
        uiScale = uiScale.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE),
        textScale = textScale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)
    )

    val isDefaultForDay: Boolean
        get() = this.clamped() == DEFAULT_DAY

    val isDefaultForNight: Boolean
        get() = this.clamped() == DEFAULT_NIGHT

    companion object {
        const val MIN_BRIGHTNESS_PERCENT = 5
        const val MAX_BRIGHTNESS_PERCENT = 100
        const val MIN_CONTRAST = 0.85f
        const val MAX_CONTRAST = 1.35f
        const val MIN_WARMTH = -1.00f
        const val MAX_WARMTH = 1.00f
        const val MIN_SATURATION = 0.60f
        const val MAX_SATURATION = 1.35f
        const val MIN_SOFT_DIM_PERCENT = 0
        const val MAX_SOFT_DIM_PERCENT = 35
        const val MIN_UI_SCALE = 0.90f
        const val MAX_UI_SCALE = 1.16f
        const val MIN_TEXT_SCALE = 0.85f
        const val MAX_TEXT_SCALE = 1.30f

        val DEFAULT_DAY = DisplayCalibrationProfile(
            brightnessPercent = 90,
            contrastMultiplier = 1.05f,
            warmthShift = 0.00f,
            saturationMultiplier = 1.05f,
            softDimPercent = 0,
            uiScale = 1.00f,
            textScale = 1.00f,
            densityPreset = DisplayDensityPreset.STANDARD
        )

        val DEFAULT_NIGHT = DisplayCalibrationProfile(
            brightnessPercent = 45,
            contrastMultiplier = 1.00f,
            warmthShift = 0.25f,
            saturationMultiplier = 0.95f,
            softDimPercent = 8,
            uiScale = 1.00f,
            textScale = 1.00f,
            densityPreset = DisplayDensityPreset.STANDARD
        )
    }
}

@Immutable
data class DisplayCalibrationConfig(
    val modeBehavior: DisplayCalibrationModeBehavior = DisplayCalibrationModeBehavior.FOLLOW_THEME,
    val dayProfile: DisplayCalibrationProfile = DisplayCalibrationProfile.DEFAULT_DAY,
    val nightProfile: DisplayCalibrationProfile = DisplayCalibrationProfile.DEFAULT_NIGHT,
    val calibrationEnabled: Boolean = false
) {
    fun resolveActiveSlot(isLightTheme: Boolean): DisplayProfileSlot = when (modeBehavior) {
        DisplayCalibrationModeBehavior.ALWAYS_DAY -> DisplayProfileSlot.DAY
        DisplayCalibrationModeBehavior.ALWAYS_NIGHT -> DisplayProfileSlot.NIGHT
        DisplayCalibrationModeBehavior.FOLLOW_THEME ->
            if (isLightTheme) DisplayProfileSlot.DAY else DisplayProfileSlot.NIGHT
    }

    fun resolveActiveProfile(isLightTheme: Boolean): DisplayCalibrationProfile =
        if (!calibrationEnabled) {
            DisplayCalibrationProfile(
                brightnessPercent = if (isLightTheme) 90 else 65,
                contrastMultiplier = 1.00f,
                warmthShift = 0.00f,
                saturationMultiplier = 1.00f,
                softDimPercent = 0,
                uiScale = 1.00f,
                textScale = 1.00f,
                densityPreset = DisplayDensityPreset.STANDARD
            )
        } else {
            when (resolveActiveSlot(isLightTheme)) {
                DisplayProfileSlot.DAY -> dayProfile.clamped()
                DisplayProfileSlot.NIGHT -> nightProfile.clamped()
            }
        }

    fun profileFor(slot: DisplayProfileSlot): DisplayCalibrationProfile =
        when (slot) {
            DisplayProfileSlot.DAY -> dayProfile
            DisplayProfileSlot.NIGHT -> nightProfile
        }

    fun updateSlot(slot: DisplayProfileSlot, profile: DisplayCalibrationProfile): DisplayCalibrationConfig {
        val clean = profile.clamped()
        return when (slot) {
            DisplayProfileSlot.DAY -> copy(dayProfile = clean, calibrationEnabled = true)
            DisplayProfileSlot.NIGHT -> copy(nightProfile = clean, calibrationEnabled = true)
        }
    }

    companion object {
        val DEFAULT = DisplayCalibrationConfig()
    }
}

@Immutable
data class DisplayHardwareInfo(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val refreshRateHz: Float
) {
    val resolutionLabel: String
        get() = "$widthPx × $heightPx"
}

object DisplayCalibrationEngine {

    fun readDisplayHardwareInfo(context: Context): DisplayHardwareInfo {
        val dm = context.resources.displayMetrics
        var width = dm.widthPixels
        var height = dm.heightPixels
        var dpi = dm.densityDpi
        var refresh = 60f

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        if (wm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val bounds = wm.currentWindowMetrics.bounds
                    if (bounds.width() > 0 && bounds.height() > 0) {
                        width = bounds.width()
                        height = bounds.height()
                    }
                }
            }
            @Suppress("DEPRECATION")
            runCatching {
                val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display
                } else {
                    wm.defaultDisplay
                }
                if (display != null) {
                    refresh = display.refreshRate.takeIf { it > 1f } ?: 60f
                }
            }
        }
        return DisplayHardwareInfo(
            widthPx = width.coerceAtLeast(1),
            heightPx = height.coerceAtLeast(1),
            densityDpi = dpi.coerceAtLeast(1),
            refreshRateHz = refresh
        )
    }

    fun isNeutral(profile: DisplayCalibrationProfile): Boolean {
        val p = profile.clamped()
        return abs(p.contrastMultiplier - 1.0f) < 0.01f &&
            abs(p.warmthShift) < 0.01f &&
            abs(p.saturationMultiplier - 1.0f) < 0.01f &&
            p.softDimPercent == 0
    }

    fun calibratePalette(
        base: AutoDeckPalette,
        profile: DisplayCalibrationProfile
    ): AutoDeckPalette {
        val p = profile.clamped()
        if (isNeutral(p)) return base

        fun tuneSurface(color: Color): Color {
            val contrasted = applyContrast(color, p.contrastMultiplier, base.isLightTheme)
            val warmed = applyWarmth(contrasted, p.warmthShift, base.isLightTheme)
            val saturated = applySaturation(warmed, p.saturationMultiplier)
            return applySoftDim(saturated, p.softDimPercent)
        }

        fun tuneAccent(color: Color): Color {
            val saturated = applySaturation(color, p.saturationMultiplier)
            val warmed = applyWarmth(saturated, p.warmthShift * 0.45f, base.isLightTheme)
            return applySoftDim(warmed, (p.softDimPercent * 0.5f).toInt())
        }

        val bgTop = tuneSurface(base.backgroundTop)
        val bgBottom = tuneSurface(base.backgroundBottom)
        val panelTop = tuneSurface(base.panelTop)
        val panelMid = tuneSurface(base.panelMid)
        val panelBottom = tuneSurface(base.panelBottom)
        val panelElevated = tuneSurface(base.panelElevated)
        val accent = tuneAccent(base.accent)
        val buttonSurface = tuneSurface(base.buttonSurface)
        val notifBg = tuneSurface(base.notificationPanelBg)
        val notifCard = tuneSurface(base.notificationCardBg)

        // Guarantee readable foreground text contrast (>= 4.5:1) regardless of sliders
        val textPrimary = ensureReadableForeground(
            candidate = applyWarmth(base.textPrimary, p.warmthShift * 0.25f, base.isLightTheme),
            background = panelMid,
            minRatio = 4.5f
        )
        val textSecondary = ensureReadableForeground(
            candidate = applyContrast(base.textSecondary, p.contrastMultiplier, base.isLightTheme),
            background = panelMid,
            minRatio = 3.2f
        )
        val onAccent = ensureReadableForeground(
            candidate = base.onAccent,
            background = accent,
            minRatio = 4.5f
        )
        val onButtonSurface = ensureReadableForeground(
            candidate = base.onButtonSurface,
            background = buttonSurface,
            minRatio = 4.5f
        )
        val notifTextPrimary = ensureReadableForeground(
            candidate = base.notificationTextPrimary,
            background = notifCard,
            minRatio = 4.5f
        )
        val notifTextSecondary = ensureReadableForeground(
            candidate = base.notificationTextSecondary,
            background = notifCard,
            minRatio = 3.2f
        )

        return base.copy(
            backgroundTop = bgTop,
            backgroundBottom = bgBottom,
            panelTop = panelTop,
            panelMid = panelMid,
            panelBottom = panelBottom,
            panelElevated = panelElevated,
            bottomBarSurface = tuneSurface(base.bottomBarSurface),
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            iconPrimary = textPrimary,
            iconSubtle = textSecondary,
            accent = accent,
            accentSoft = tuneAccent(base.accentSoft),
            accentContainer = tuneSurface(base.accentContainer),
            onAccent = onAccent,
            buttonSurface = buttonSurface,
            onButtonSurface = onButtonSurface,
            notificationPanelBg = notifBg,
            notificationCardBg = notifCard,
            notificationTextPrimary = notifTextPrimary,
            notificationTextSecondary = notifTextSecondary,
            borderSubtle = applyContrast(base.borderSubtle, p.contrastMultiplier, base.isLightTheme),
            dividerMuted = applyContrast(base.dividerMuted, p.contrastMultiplier, base.isLightTheme),
            sliderTrackBg = tuneSurface(base.sliderTrackBg),
            sliderInactive = tuneSurface(base.sliderInactive)
        )
    }

    fun applyContrast(color: Color, multiplier: Float, isLightTheme: Boolean): Color {
        val m = multiplier.coerceIn(DisplayCalibrationProfile.MIN_CONTRAST, DisplayCalibrationProfile.MAX_CONTRAST)
        if (abs(m - 1f) < 0.005f) return color
        val pivot = if (isLightTheme) 0.55f else 0.42f
        val r = ((color.red - pivot) * m + pivot).coerceIn(0f, 1f)
        val g = ((color.green - pivot) * m + pivot).coerceIn(0f, 1f)
        val b = ((color.blue - pivot) * m + pivot).coerceIn(0f, 1f)
        return Color(r, g, b, color.alpha)
    }

    fun applyWarmth(color: Color, warmth: Float, isLightTheme: Boolean): Color {
        val w = warmth.coerceIn(DisplayCalibrationProfile.MIN_WARMTH, DisplayCalibrationProfile.MAX_WARMTH)
        if (abs(w) < 0.005f) return color
        val tintTarget = if (w > 0f) {
            if (isLightTheme) Color(0xFFFFE5B8) else Color(0xFF3E2912)
        } else {
            if (isLightTheme) Color(0xFFCDE6FF) else Color(0xFF13263A)
        }
        val fraction = abs(w) * (if (isLightTheme) 0.22f else 0.28f)
        return lerp(color, tintTarget, fraction).copy(alpha = color.alpha)
    }

    fun applySaturation(color: Color, multiplier: Float): Color {
        val m = multiplier.coerceIn(DisplayCalibrationProfile.MIN_SATURATION, DisplayCalibrationProfile.MAX_SATURATION)
        if (abs(m - 1f) < 0.005f) return color
        val lum = (0.299f * color.red + 0.587f * color.green + 0.114f * color.blue)
        val r = (lum + (color.red - lum) * m).coerceIn(0f, 1f)
        val g = (lum + (color.green - lum) * m).coerceIn(0f, 1f)
        val b = (lum + (color.blue - lum) * m).coerceIn(0f, 1f)
        return Color(r, g, b, color.alpha)
    }

    fun applySoftDim(color: Color, dimPercent: Int): Color {
        val d = dimPercent.coerceIn(0, DisplayCalibrationProfile.MAX_SOFT_DIM_PERCENT) / 100f
        if (d <= 0f) return color
        return lerp(color, Color(0xFF06070A), d).copy(alpha = color.alpha)
    }

    fun computeContrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance()
        val l2 = background.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    fun ensureReadableForeground(
        candidate: Color,
        background: Color,
        minRatio: Float
    ): Color {
        if (computeContrastRatio(candidate, background) >= minRatio) return candidate
        val whiteContrast = computeContrastRatio(Color.White, background)
        val darkContrast = computeContrastRatio(Color.Black, background)
        val anchor = if (whiteContrast >= darkContrast) Color.White else Color.Black
        for (step in 1..10) {
            val blended = lerp(candidate, anchor, step / 10f).copy(alpha = candidate.alpha)
            if (computeContrastRatio(blended, background) >= minRatio) return blended
        }
        return anchor.copy(alpha = candidate.alpha)
    }

    fun readabilityLabel(ratio: Float): String = when {
        ratio >= 7.0f -> "Excellent"
        ratio >= 4.5f -> "Good (AA)"
        ratio >= 3.0f -> "Fair"
        else -> "Low"
    }
}

object DisplayCalibrationCodec {

    fun encode(config: DisplayCalibrationConfig): String = JSONObject().apply {
        put("calibrationEnabled", config.calibrationEnabled)
        put("modeBehavior", config.modeBehavior.key)
        put("dayProfile", encodeProfile(config.dayProfile.clamped()))
        put("nightProfile", encodeProfile(config.nightProfile.clamped()))
    }.toString()

    private fun encodeProfile(p: DisplayCalibrationProfile): JSONObject = JSONObject().apply {
        put("brightnessPercent", p.brightnessPercent)
        put("contrastMultiplier", p.contrastMultiplier.toDouble())
        put("warmthShift", p.warmthShift.toDouble())
        put("saturationMultiplier", p.saturationMultiplier.toDouble())
        put("softDimPercent", p.softDimPercent)
        put("uiScale", p.uiScale.toDouble())
        put("textScale", p.textScale.toDouble())
        put("densityPreset", p.densityPreset.key)
    }

    fun decode(rawJson: String?): DisplayCalibrationConfig {
        if (rawJson.isNullOrBlank()) return DisplayCalibrationConfig.DEFAULT
        return runCatching {
            val obj = JSONObject(rawJson)
            DisplayCalibrationConfig(
                calibrationEnabled = obj.optBoolean("calibrationEnabled", false),
                modeBehavior = DisplayCalibrationModeBehavior.fromKey(obj.optString("modeBehavior")),
                dayProfile = decodeProfile(obj.optJSONObject("dayProfile"), DisplayCalibrationProfile.DEFAULT_DAY),
                nightProfile = decodeProfile(obj.optJSONObject("nightProfile"), DisplayCalibrationProfile.DEFAULT_NIGHT)
            )
        }.getOrDefault(DisplayCalibrationConfig.DEFAULT)
    }

    private fun decodeProfile(obj: JSONObject?, fallback: DisplayCalibrationProfile): DisplayCalibrationProfile {
        if (obj == null) return fallback
        return DisplayCalibrationProfile(
            brightnessPercent = obj.optInt("brightnessPercent", fallback.brightnessPercent),
            contrastMultiplier = obj.optDouble("contrastMultiplier", fallback.contrastMultiplier.toDouble()).toFloat(),
            warmthShift = obj.optDouble("warmthShift", fallback.warmthShift.toDouble()).toFloat(),
            saturationMultiplier = obj.optDouble("saturationMultiplier", fallback.saturationMultiplier.toDouble()).toFloat(),
            softDimPercent = obj.optInt("softDimPercent", fallback.softDimPercent),
            uiScale = obj.optDouble("uiScale", fallback.uiScale.toDouble()).toFloat(),
            textScale = obj.optDouble("textScale", fallback.textScale.toDouble()).toFloat(),
            densityPreset = DisplayDensityPreset.fromKey(obj.optString("densityPreset", fallback.densityPreset.key))
        ).clamped()
    }
}
