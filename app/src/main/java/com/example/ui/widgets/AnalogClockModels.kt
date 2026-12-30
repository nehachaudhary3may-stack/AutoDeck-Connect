package com.example.ui.widgets

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

/**
 * Six selectable OEM-inspired analog clock styles in Clock Studio.
 */
enum class AnalogClockPreset(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    CLASSIC_ANALOG(
        key = "classic_analog",
        displayName = "Classic Analog",
        subtitle = "Timeless automotive dial with crisp ticks & numerals"
    ),
    PREMIUM_MINIMAL(
        key = "premium_minimal",
        displayName = "Premium Minimal Analog",
        subtitle = "Clean distraction-free dial with baton markers"
    ),
    LUXURY_CHRONOGRAPH(
        key = "luxury_chronograph",
        displayName = "Luxury Chronograph",
        subtitle = "Sub-dial depth with precision tachymeter ring"
    ),
    MODERN_AUTOMOTIVE(
        key = "modern_automotive",
        displayName = "Modern Automotive",
        subtitle = "Bold cockpit sword hands & sport accent sweep"
    ),
    BEIGE_CLASSIC(
        key = "beige_classic",
        displayName = "Beige Classic Analog",
        subtitle = "Warm champagne dial tailored for light interiors"
    ),
    VIOLET_PREMIUM(
        key = "violet_premium",
        displayName = "Violet Premium Analog",
        subtitle = "Deep obsidian & violet glow matching dark cabin"
    );

    companion object {
        fun fromKey(key: String?): AnalogClockPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_ANALOG
    }
}

enum class ClockFaceStyle(val key: String, val label: String) {
    CLEAN("clean", "Clean"),
    SUNBURST("sunburst", "Sunburst"),
    CONCENTRIC_RINGS("concentric_rings", "Rings"),
    CHRONO_SUBDIALS("chrono_subdials", "Chrono"),
    SECTOR_DIAL("sector_dial", "Sector");

    companion object {
        fun fromKey(key: String?): ClockFaceStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLEAN
    }
}

enum class ClockHandStyle(val key: String, val label: String) {
    BATON("baton", "Baton"),
    NEEDLE("needle", "Needle"),
    DAUPHINE("dauphine", "Dauphine"),
    SWORD("sword", "Sword"),
    BOLD_AUTO("bold_auto", "Bold");

    companion object {
        fun fromKey(key: String?): ClockHandStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: BATON
    }
}

enum class ClockMarkerStyle(val key: String, val label: String) {
    TICKS("ticks", "Ticks"),
    DOTS("dots", "Dots"),
    BATONS("batons", "Batons"),
    MINIMAL_QUARTERS("minimal_quarters", "Quarters");

    companion object {
        fun fromKey(key: String?): ClockMarkerStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TICKS
    }
}

enum class ClockAppearanceMode(val key: String, val label: String) {
    FOLLOW_APP("follow_app", "Auto"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ClockAppearanceMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FOLLOW_APP
    }
}

enum class ClockColorChoice(val key: String, val label: String, val swatchArgb: Long?) {
    THEME_DEFAULT("theme_default", "Theme", null),
    PURE_BLACK("pure_black", "Black", 0xFF090B10L),
    OBSIDIAN("obsidian", "Obsidian", 0xFF151924L),
    WARM_BEIGE("warm_beige", "Beige", 0xFFF3EBDDL),
    DEEP_VIOLET("deep_violet", "Violet", 0xFF1F1634L),
    SLATE_BLUE("slate_blue", "Slate", 0xFF172233L);

    fun toColorOrNull(): Color? = swatchArgb?.let { Color(it) }

    companion object {
        fun fromKey(key: String?): ClockColorChoice =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: THEME_DEFAULT
    }
}

enum class ClockAccentChoice(val key: String, val label: String, val swatchArgb: Long?) {
    THEME_ACCENT("theme_accent", "Theme", null),
    VIOLET("violet", "Violet", 0xFF9B7BFFL),
    GOLD("gold", "Gold", 0xFFD4A24CL),
    ICE_BLUE("ice_blue", "Ice Blue", 0xFF56B4E9L),
    CORAL_RED("coral_red", "Sport Red", 0xFFE85D5DL),
    EMERALD("emerald", "Emerald", 0xFF3EC994L);

    fun toColorOrNull(): Color? = swatchArgb?.let { Color(it) }

    companion object {
        fun fromKey(key: String?): ClockAccentChoice =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: THEME_ACCENT
    }
}

@Immutable
data class AnalogClockStyleConfig(
    val preset: AnalogClockPreset = AnalogClockPreset.CLASSIC_ANALOG,
    val faceStyle: ClockFaceStyle = ClockFaceStyle.CONCENTRIC_RINGS,
    val hourHandStyle: ClockHandStyle = ClockHandStyle.BATON,
    val minuteHandStyle: ClockHandStyle = ClockHandStyle.BATON,
    val showSecondHand: Boolean = true,
    val backgroundColorChoice: ClockColorChoice = ClockColorChoice.THEME_DEFAULT,
    val accentColorChoice: ClockAccentChoice = ClockAccentChoice.THEME_ACCENT,
    val hourMarkersStyle: ClockMarkerStyle = ClockMarkerStyle.TICKS,
    val showNumbers: Boolean = true,
    val use24HourFormat: Boolean = false,
    val clockSizePercent: Int = 100,
    val appearanceMode: ClockAppearanceMode = ClockAppearanceMode.FOLLOW_APP
) {
    fun sanitized(): AnalogClockStyleConfig = copy(
        clockSizePercent = clockSizePercent.coerceIn(70, 120)
    )

    companion object {
        fun forPreset(preset: AnalogClockPreset): AnalogClockStyleConfig = when (preset) {
            AnalogClockPreset.CLASSIC_ANALOG -> AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.CONCENTRIC_RINGS,
                hourHandStyle = ClockHandStyle.BATON,
                minuteHandStyle = ClockHandStyle.BATON,
                showSecondHand = true,
                backgroundColorChoice = ClockColorChoice.THEME_DEFAULT,
                accentColorChoice = ClockAccentChoice.THEME_ACCENT,
                hourMarkersStyle = ClockMarkerStyle.TICKS,
                showNumbers = true,
                use24HourFormat = false,
                clockSizePercent = 100,
                appearanceMode = ClockAppearanceMode.FOLLOW_APP
            )
            AnalogClockPreset.PREMIUM_MINIMAL -> AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.CLEAN,
                hourHandStyle = ClockHandStyle.NEEDLE,
                minuteHandStyle = ClockHandStyle.NEEDLE,
                showSecondHand = false,
                backgroundColorChoice = ClockColorChoice.THEME_DEFAULT,
                accentColorChoice = ClockAccentChoice.THEME_ACCENT,
                hourMarkersStyle = ClockMarkerStyle.MINIMAL_QUARTERS,
                showNumbers = false,
                use24HourFormat = true,
                clockSizePercent = 104,
                appearanceMode = ClockAppearanceMode.FOLLOW_APP
            )
            AnalogClockPreset.LUXURY_CHRONOGRAPH -> AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.CHRONO_SUBDIALS,
                hourHandStyle = ClockHandStyle.DAUPHINE,
                minuteHandStyle = ClockHandStyle.DAUPHINE,
                showSecondHand = true,
                backgroundColorChoice = ClockColorChoice.PURE_BLACK,
                accentColorChoice = ClockAccentChoice.GOLD,
                hourMarkersStyle = ClockMarkerStyle.BATONS,
                showNumbers = true,
                use24HourFormat = true,
                clockSizePercent = 105,
                appearanceMode = ClockAppearanceMode.DARK
            )
            AnalogClockPreset.MODERN_AUTOMOTIVE -> AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.SECTOR_DIAL,
                hourHandStyle = ClockHandStyle.SWORD,
                minuteHandStyle = ClockHandStyle.SWORD,
                showSecondHand = true,
                backgroundColorChoice = ClockColorChoice.OBSIDIAN,
                accentColorChoice = ClockAccentChoice.ICE_BLUE,
                hourMarkersStyle = ClockMarkerStyle.TICKS,
                showNumbers = true,
                use24HourFormat = true,
                clockSizePercent = 102,
                appearanceMode = ClockAppearanceMode.DARK
            )
            AnalogClockPreset.BEIGE_CLASSIC -> AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.SUNBURST,
                hourHandStyle = ClockHandStyle.DAUPHINE,
                minuteHandStyle = ClockHandStyle.DAUPHINE,
                showSecondHand = true,
                backgroundColorChoice = ClockColorChoice.WARM_BEIGE,
                accentColorChoice = ClockAccentChoice.GOLD,
                hourMarkersStyle = ClockMarkerStyle.BATONS,
                showNumbers = true,
                use24HourFormat = false,
                clockSizePercent = 100,
                appearanceMode = ClockAppearanceMode.LIGHT
            )
            AnalogClockPreset.VIOLET_PREMIUM -> AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.SUNBURST,
                hourHandStyle = ClockHandStyle.BOLD_AUTO,
                minuteHandStyle = ClockHandStyle.SWORD,
                showSecondHand = true,
                backgroundColorChoice = ClockColorChoice.DEEP_VIOLET,
                accentColorChoice = ClockAccentChoice.VIOLET,
                hourMarkersStyle = ClockMarkerStyle.DOTS,
                showNumbers = true,
                use24HourFormat = true,
                clockSizePercent = 104,
                appearanceMode = ClockAppearanceMode.DARK
            )
        }
    }
}

object AnalogClockStyleCodec {

    fun encode(config: AnalogClockStyleConfig): String {
        val c = config.sanitized()
        return JSONObject().apply {
            put("preset", c.preset.key)
            put("face", c.faceStyle.key)
            put("hourHand", c.hourHandStyle.key)
            put("minuteHand", c.minuteHandStyle.key)
            put("showSecond", c.showSecondHand)
            put("bgColor", c.backgroundColorChoice.key)
            put("accentColor", c.accentColorChoice.key)
            put("markers", c.hourMarkersStyle.key)
            put("showNumbers", c.showNumbers)
            put("use24h", c.use24HourFormat)
            put("sizePct", c.clockSizePercent)
            put("appearance", c.appearanceMode.key)
        }.toString()
    }

    fun decode(rawJson: String?): AnalogClockStyleConfig {
        if (rawJson.isNullOrBlank()) return AnalogClockStyleConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val preset = AnalogClockPreset.fromKey(obj.optString("preset"))
            val defaults = AnalogClockStyleConfig.forPreset(preset)
            AnalogClockStyleConfig(
                preset = preset,
                faceStyle = ClockFaceStyle.fromKey(obj.optString("face", defaults.faceStyle.key)),
                hourHandStyle = ClockHandStyle.fromKey(obj.optString("hourHand", defaults.hourHandStyle.key)),
                minuteHandStyle = ClockHandStyle.fromKey(obj.optString("minuteHand", defaults.minuteHandStyle.key)),
                showSecondHand = obj.optBoolean("showSecond", defaults.showSecondHand),
                backgroundColorChoice = ClockColorChoice.fromKey(obj.optString("bgColor", defaults.backgroundColorChoice.key)),
                accentColorChoice = ClockAccentChoice.fromKey(obj.optString("accentColor", defaults.accentColorChoice.key)),
                hourMarkersStyle = ClockMarkerStyle.fromKey(obj.optString("markers", defaults.hourMarkersStyle.key)),
                showNumbers = obj.optBoolean("showNumbers", defaults.showNumbers),
                use24HourFormat = obj.optBoolean("use24h", defaults.use24HourFormat),
                clockSizePercent = obj.optInt("sizePct", defaults.clockSizePercent),
                appearanceMode = ClockAppearanceMode.fromKey(obj.optString("appearance", defaults.appearanceMode.key))
            ).sanitized()
        }.getOrDefault(AnalogClockStyleConfig())
    }
}
