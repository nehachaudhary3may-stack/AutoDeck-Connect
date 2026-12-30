package com.example.ui.widgets

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone

/**
 * Categories inside the AutoDeck Clock Gallery.
 */
enum class ClockGalleryCategory(val key: String, val title: String) {
    ANALOG("analog", "Analog"),
    DIGITAL("digital", "Digital"),
    ADDITIONAL("additional", "Specialty");

    companion object {
        fun fromKey(key: String?): ClockGalleryCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ANALOG
    }
}

/**
 * All 21 professionally designed live clock faces in the AutoDeck Clock Gallery.
 * Every face renders strictly from accurate Android system time — zero static clock images.
 */
enum class ClockFaceId(
    val key: String,
    val title: String,
    val subtitle: String,
    val category: ClockGalleryCategory,
    val recommendedDark: Boolean = true,
    val defaultSupportsSeconds: Boolean = true
) {
    // ── Analog clocks (9) ───────────────────────────────────────────────────────
    CLASSIC_ANALOG(
        key = "classic_analog",
        title = "Classic Analog",
        subtitle = "Timeless automotive dial with crisp ticks and numerals",
        category = ClockGalleryCategory.ANALOG
    ),
    MINIMAL_ANALOG(
        key = "minimal_analog",
        title = "Minimal Analog",
        subtitle = "Calm baton markers with generous negative space",
        category = ClockGalleryCategory.ANALOG,
        defaultSupportsSeconds = false
    ),
    LUXURY_ANALOG(
        key = "luxury_analog",
        title = "Luxury Analog",
        subtitle = "Refined applied indices, dauphine hands and metallic bevel",
        category = ClockGalleryCategory.ANALOG
    ),
    CHRONOGRAPH(
        key = "chronograph",
        title = "Chronograph",
        subtitle = "Three live precision sub-dials with tachymeter scale",
        category = ClockGalleryCategory.ANALOG
    ),
    SKELETON_MECHANICAL(
        key = "skeleton_mechanical",
        title = "Skeleton Mechanical",
        subtitle = "Openwork bridges with animated balance wheel and gear train",
        category = ClockGalleryCategory.ANALOG
    ),
    ROMAN_NUMERAL(
        key = "roman_numeral",
        title = "Roman Numeral",
        subtitle = "Classical XII–I chapter ring with tapered cathedral hands",
        category = ClockGalleryCategory.ANALOG
    ),
    AUTOMOTIVE_INSTRUMENT(
        key = "automotive_instrument",
        title = "Automotive Instrument",
        subtitle = "Sport cockpit gauge arc, redline sector and bold needle",
        category = ClockGalleryCategory.ANALOG
    ),
    MODERN_BLUE_DIAL(
        key = "modern_blue_dial",
        title = "Modern Blue Dial",
        subtitle = "Sunburst deep cobalt dial with luminous steel indices",
        category = ClockGalleryCategory.ANALOG
    ),
    VINTAGE_ANALOG(
        key = "vintage_analog",
        title = "Vintage Analog",
        subtitle = "Railroad minute track on warm aged parchment dial",
        category = ClockGalleryCategory.ANALOG,
        recommendedDark = false
    ),

    // ── Digital clocks (6) ──────────────────────────────────────────────────────
    MINIMAL_DIGITAL(
        key = "minimal_digital",
        title = "Minimal Digital",
        subtitle = "Ultra-clean horizontal readout with balanced spacing",
        category = ClockGalleryCategory.DIGITAL
    ),
    LED_DIGITAL(
        key = "led_digital",
        title = "LED Digital",
        subtitle = "Crisp 7-segment instrument LED display with subtle glow",
        category = ClockGalleryCategory.DIGITAL
    ),
    FLIP_CLOCK(
        key = "flip_clock",
        title = "Flip Clock",
        subtitle = "Split mechanical flip-card numerals with central hinge",
        category = ClockGalleryCategory.DIGITAL
    ),
    AUTOMOTIVE_DIGITAL(
        key = "automotive_digital",
        title = "Automotive Digital",
        subtitle = "Wide cockpit cluster readout with sweeping seconds arc",
        category = ClockGalleryCategory.DIGITAL
    ),
    LARGE_TYPOGRAPHY(
        key = "large_typography",
        title = "Large Typography",
        subtitle = "Stacked oversized tabular numerals for effortless glances",
        category = ClockGalleryCategory.DIGITAL
    ),
    RETRO_DIGITAL(
        key = "retro_digital",
        title = "Retro Digital",
        subtitle = "Classic monospace dashboard CRT bezel and blinking colon",
        category = ClockGalleryCategory.DIGITAL
    ),

    // ── Additional / Specialty clock types (6) ──────────────────────────────────
    WORLD_CLOCK(
        key = "world_clock",
        title = "World Clock",
        subtitle = "Local time alongside live global city time zones",
        category = ClockGalleryCategory.ADDITIONAL
    ),
    DUAL_TIME(
        key = "dual_time",
        title = "Dual Time",
        subtitle = "Side-by-side home and secondary destination clocks",
        category = ClockGalleryCategory.ADDITIONAL
    ),
    HYBRID_ANALOG_DIGITAL(
        key = "hybrid_analog_digital",
        title = "Hybrid Analog-Digital",
        subtitle = "Live sweeping dial paired with precision digital readout",
        category = ClockGalleryCategory.ADDITIONAL
    ),
    WEATHER_CLOCK(
        key = "weather_clock",
        title = "Weather Clock",
        subtitle = "Live time combined with real cached or online weather",
        category = ClockGalleryCategory.ADDITIONAL
    ),
    DATE_AND_DAY(
        key = "date_and_day",
        title = "Date and Day",
        subtitle = "Hero weekday and full calendar date with compact clock",
        category = ClockGalleryCategory.ADDITIONAL
    ),
    TWELVE_TWENTY_FOUR_CLOCK(
        key = "twelve_twenty_four_clock",
        title = "12-Hour & 24-Hour",
        subtitle = "Simultaneous clear 12-hour AM/PM and 24-hour comparison",
        category = ClockGalleryCategory.ADDITIONAL
    );

    companion object {
        val analogFaces: List<ClockFaceId> = entries.filter { it.category == ClockGalleryCategory.ANALOG }
        val digitalFaces: List<ClockFaceId> = entries.filter { it.category == ClockGalleryCategory.DIGITAL }
        val additionalFaces: List<ClockFaceId> = entries.filter { it.category == ClockGalleryCategory.ADDITIONAL }

        fun fromKey(key: String?): ClockFaceId =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_ANALOG

        fun inCategory(category: ClockGalleryCategory): List<ClockFaceId> =
            entries.filter { it.category == category }
    }
}

enum class ClockDialColor(val key: String, val label: String, val swatchArgb: Long?) {
    THEME_DEFAULT("theme_default", "Theme", null),
    PURE_BLACK("pure_black", "Black", 0xFF07090DL),
    OBSIDIAN("obsidian", "Obsidian", 0xFF141822L),
    DEEP_NAVY("deep_navy", "Navy", 0xFF0E2340L),
    ROYAL_BLUE("royal_blue", "Blue", 0xFF143568L),
    CHARCOAL("charcoal", "Charcoal", 0xFF232730L),
    WARM_CREAM("warm_cream", "Cream", 0xFFF2ECE0L),
    VINTAGE_PARCHMENT("vintage_parchment", "Parchment", 0xFFE9DCC2L);

    fun toColorOrNull(): Color? = swatchArgb?.let { Color(it) }

    val isLightSurface: Boolean
        get() = this == WARM_CREAM || this == VINTAGE_PARCHMENT

    companion object {
        fun fromKey(key: String?): ClockDialColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: THEME_DEFAULT
    }
}

enum class ClockHandColor(val key: String, val label: String, val swatchArgb: Long?) {
    AUTO_CONTRAST("auto_contrast", "Auto", null),
    CRISP_WHITE("crisp_white", "White", 0xFFF5F7FAL),
    SILVER("silver", "Silver", 0xFFC7CDD6L),
    COBALT_BLUE("cobalt_blue", "Cobalt", 0xFF5FA8FFL),
    SPORT_RED("sport_red", "Red", 0xFFE95656L),
    CHAMPAGNE_GOLD("champagne_gold", "Gold", 0xFFD9AE55L),
    COPPER("copper", "Copper", 0xFFD48356L),
    EMERALD("emerald", "Emerald", 0xFF3CC995L);

    fun toColorOrNull(): Color? = swatchArgb?.let { Color(it) }

    companion object {
        fun fromKey(key: String?): ClockHandColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTO_CONTRAST
    }
}

enum class ClockBackgroundStyle(val key: String, val label: String, val swatchArgb: Long?) {
    THEME_SURFACE("theme_surface", "Theme", null),
    PURE_BLACK("pure_black", "OLED Black", 0xFF030406L),
    OBSIDIAN_GRADIENT("obsidian_gradient", "Obsidian", 0xFF101520L),
    CARBON_GRID("carbon_grid", "Carbon", 0xFF171A21L),
    DEEP_BLUE("deep_blue", "Deep Blue", 0xFF0C1D36L),
    WARM_BEIGE("warm_beige", "Beige", 0xFFECE2D0L),
    VINTAGE_PAPER("vintage_paper", "Vintage", 0xFFE4D5B7L);

    fun toColorOrNull(): Color? = swatchArgb?.let { Color(it) }

    val isLightBackground: Boolean
        get() = this == WARM_BEIGE || this == VINTAGE_PAPER

    companion object {
        fun fromKey(key: String?): ClockBackgroundStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: THEME_SURFACE
    }
}

@Immutable
data class WorldClockZoneOption(
    val zoneId: String,
    val shortLabel: String,
    val cityName: String
)

val WORLD_CLOCK_ZONES: List<WorldClockZoneOption> = listOf(
    WorldClockZoneOption("Asia/Kolkata", "IST", "New Delhi"),
    WorldClockZoneOption("UTC", "UTC", "Universal"),
    WorldClockZoneOption("Europe/London", "LON", "London"),
    WorldClockZoneOption("Asia/Dubai", "DXB", "Dubai"),
    WorldClockZoneOption("America/New_York", "NYC", "New York"),
    WorldClockZoneOption("Asia/Tokyo", "TYO", "Tokyo"),
    WorldClockZoneOption("Australia/Sydney", "SYD", "Sydney")
)

fun resolveSafeTimeZone(zoneId: String): TimeZone =
    runCatching {
        val candidate = TimeZone.getTimeZone(zoneId)
        if (candidate.id == "GMT" && !zoneId.equals("GMT", ignoreCase = true) && !zoneId.equals("UTC", ignoreCase = true)) {
            TimeZone.getTimeZone("UTC")
        } else {
            candidate
        }
    }.getOrDefault(TimeZone.getDefault())

@Immutable
data class ClockDisplayTargets(
    val showOnHome: Boolean = true,
    val showOnWidgetDashboard: Boolean = true,
    val useAsScreensaver: Boolean = false
)

@Immutable
data class ClockGalleryConfig(
    val selectedFaceId: ClockFaceId = ClockFaceId.CLASSIC_ANALOG,
    val dialColor: ClockDialColor = ClockDialColor.THEME_DEFAULT,
    val handColor: ClockHandColor = ClockHandColor.AUTO_CONTRAST,
    val accentColor: ClockAccentChoice = ClockAccentChoice.THEME_ACCENT,
    val backgroundStyle: ClockBackgroundStyle = ClockBackgroundStyle.THEME_SURFACE,
    val appearanceMode: ClockAppearanceMode = ClockAppearanceMode.FOLLOW_APP,
    val showDate: Boolean = true,
    val showDay: Boolean = true,
    val use24HourFormat: Boolean = false,
    val showSecondHand: Boolean = true,
    val showNumbers: Boolean = true,
    val worldClockZoneId: String = "Europe/London",
    val secondaryZoneId: String = "Asia/Dubai",
    val favoriteFaceIds: Set<ClockFaceId> = emptySet(),
    val displayTargets: ClockDisplayTargets = ClockDisplayTargets(),
    val clockSizePercent: Int = 100
) {
    fun sanitized(): ClockGalleryConfig = copy(
        clockSizePercent = clockSizePercent.coerceIn(75, 120),
        worldClockZoneId = WORLD_CLOCK_ZONES.firstOrNull { it.zoneId == worldClockZoneId }?.zoneId
            ?: "Europe/London",
        secondaryZoneId = WORLD_CLOCK_ZONES.firstOrNull { it.zoneId == secondaryZoneId }?.zoneId
            ?: "Asia/Dubai"
    )

    fun withFaceSelected(faceId: ClockFaceId): ClockGalleryConfig {
        val suggestedDial = when (faceId) {
            ClockFaceId.MODERN_BLUE_DIAL -> ClockDialColor.DEEP_NAVY
            ClockFaceId.VINTAGE_ANALOG -> ClockDialColor.VINTAGE_PARCHMENT
            ClockFaceId.LUXURY_ANALOG, ClockFaceId.CHRONOGRAPH -> ClockDialColor.PURE_BLACK
            ClockFaceId.AUTOMOTIVE_INSTRUMENT -> ClockDialColor.OBSIDIAN
            else -> ClockDialColor.THEME_DEFAULT
        }
        val suggestedBg = when (faceId) {
            ClockFaceId.VINTAGE_ANALOG -> ClockBackgroundStyle.VINTAGE_PAPER
            ClockFaceId.MODERN_BLUE_DIAL -> ClockBackgroundStyle.DEEP_BLUE
            ClockFaceId.LED_DIGITAL, ClockFaceId.RETRO_DIGITAL -> ClockBackgroundStyle.PURE_BLACK
            ClockFaceId.AUTOMOTIVE_DIGITAL, ClockFaceId.AUTOMOTIVE_INSTRUMENT -> ClockBackgroundStyle.CARBON_GRID
            else -> ClockBackgroundStyle.THEME_SURFACE
        }
        val suggestedHand = when (faceId) {
            ClockFaceId.LUXURY_ANALOG -> ClockHandColor.CHAMPAGNE_GOLD
            ClockFaceId.VINTAGE_ANALOG -> ClockHandColor.COPPER
            ClockFaceId.AUTOMOTIVE_INSTRUMENT -> ClockHandColor.SPORT_RED
            else -> ClockHandColor.AUTO_CONTRAST
        }
        val suggestedAccent = when (faceId) {
            ClockFaceId.LUXURY_ANALOG, ClockFaceId.CHRONOGRAPH -> ClockAccentChoice.GOLD
            ClockFaceId.MODERN_BLUE_DIAL, ClockFaceId.AUTOMOTIVE_DIGITAL -> ClockAccentChoice.ICE_BLUE
            ClockFaceId.AUTOMOTIVE_INSTRUMENT -> ClockAccentChoice.CORAL_RED
            ClockFaceId.RETRO_DIGITAL -> ClockAccentChoice.EMERALD
            else -> ClockAccentChoice.THEME_ACCENT
        }
        return copy(
            selectedFaceId = faceId,
            dialColor = suggestedDial,
            backgroundStyle = suggestedBg,
            handColor = suggestedHand,
            accentColor = suggestedAccent,
            showSecondHand = faceId.defaultSupportsSeconds
        )
    }

    fun toggleFavorite(faceId: ClockFaceId): ClockGalleryConfig {
        val next = favoriteFaceIds.toMutableSet()
        if (!next.add(faceId)) next.remove(faceId)
        return copy(favoriteFaceIds = next)
    }

    /**
     * Bridges any selected gallery face back to a sensible [AnalogClockStyleConfig]
     * so legacy callers remain strictly in sync without altering [AnalogClockPreset].
     */
    fun toLegacyAnalogStyleConfig(): AnalogClockStyleConfig {
        val preset = when (selectedFaceId) {
            ClockFaceId.MINIMAL_ANALOG -> AnalogClockPreset.PREMIUM_MINIMAL
            ClockFaceId.CHRONOGRAPH, ClockFaceId.LUXURY_ANALOG -> AnalogClockPreset.LUXURY_CHRONOGRAPH
            ClockFaceId.AUTOMOTIVE_INSTRUMENT, ClockFaceId.MODERN_BLUE_DIAL -> AnalogClockPreset.MODERN_AUTOMOTIVE
            ClockFaceId.VINTAGE_ANALOG -> AnalogClockPreset.BEIGE_CLASSIC
            else -> AnalogClockPreset.CLASSIC_ANALOG
        }
        val base = AnalogClockStyleConfig.forPreset(preset)
        return base.copy(
            showSecondHand = showSecondHand,
            accentColorChoice = accentColor,
            showNumbers = showNumbers,
            use24HourFormat = use24HourFormat,
            clockSizePercent = clockSizePercent,
            appearanceMode = appearanceMode
        ).sanitized()
    }

    companion object {
        fun defaultConfig(): ClockGalleryConfig = ClockGalleryConfig()
    }
}

object ClockGalleryCodec {

    fun encode(config: ClockGalleryConfig): String {
        val c = config.sanitized()
        return JSONObject().apply {
            put("faceId", c.selectedFaceId.key)
            put("dialColor", c.dialColor.key)
            put("handColor", c.handColor.key)
            put("accentColor", c.accentColor.key)
            put("bgStyle", c.backgroundStyle.key)
            put("appearance", c.appearanceMode.key)
            put("showDate", c.showDate)
            put("showDay", c.showDay)
            put("use24h", c.use24HourFormat)
            put("showSecond", c.showSecondHand)
            put("showNumbers", c.showNumbers)
            put("worldZone", c.worldClockZoneId)
            put("secondaryZone", c.secondaryZoneId)
            put("favorites", JSONArray(c.favoriteFaceIds.map { it.key }.sorted()))
            put("showOnHome", c.displayTargets.showOnHome)
            put("showOnWidgetDashboard", c.displayTargets.showOnWidgetDashboard)
            put("useAsScreensaver", c.displayTargets.useAsScreensaver)
            put("sizePct", c.clockSizePercent)
        }.toString()
    }

    fun decode(rawJson: String?): ClockGalleryConfig {
        if (rawJson.isNullOrBlank()) return ClockGalleryConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val favoritesArr = obj.optJSONArray("favorites")
            val favorites = buildSet {
                if (favoritesArr != null) {
                    for (i in 0 until favoritesArr.length()) {
                        val key = favoritesArr.optString(i)
                        if (key.isNotBlank()) {
                            ClockFaceId.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
                                ?.let { add(it) }
                        }
                    }
                }
            }
            ClockGalleryConfig(
                selectedFaceId = ClockFaceId.fromKey(obj.optString("faceId")),
                dialColor = ClockDialColor.fromKey(obj.optString("dialColor")),
                handColor = ClockHandColor.fromKey(obj.optString("handColor")),
                accentColor = ClockAccentChoice.fromKey(obj.optString("accentColor")),
                backgroundStyle = ClockBackgroundStyle.fromKey(obj.optString("bgStyle")),
                appearanceMode = ClockAppearanceMode.fromKey(obj.optString("appearance")),
                showDate = obj.optBoolean("showDate", true),
                showDay = obj.optBoolean("showDay", true),
                use24HourFormat = obj.optBoolean("use24h", false),
                showSecondHand = obj.optBoolean("showSecond", true),
                showNumbers = obj.optBoolean("showNumbers", true),
                worldClockZoneId = obj.optString("worldZone", "Europe/London"),
                secondaryZoneId = obj.optString("secondaryZone", "Asia/Dubai"),
                favoriteFaceIds = favorites,
                displayTargets = ClockDisplayTargets(
                    showOnHome = obj.optBoolean("showOnHome", true),
                    showOnWidgetDashboard = obj.optBoolean("showOnWidgetDashboard", true),
                    useAsScreensaver = obj.optBoolean("useAsScreensaver", false)
                ),
                clockSizePercent = obj.optInt("sizePct", 100)
            ).sanitized()
        }.getOrDefault(ClockGalleryConfig())
    }
}
