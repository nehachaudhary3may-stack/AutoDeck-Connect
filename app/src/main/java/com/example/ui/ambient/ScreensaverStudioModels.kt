package com.example.ui.ambient

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AutoDeckPalette
import org.json.JSONObject

enum class ScreensaverVisualMode(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    CLASSIC_DIGITAL(
        key = "classic_digital",
        displayName = "Classic Digital",
        subtitle = "AutoDeck signature digital cockpit clocks"
    ),
    ANALOG_CLOCK(
        key = "analog_clock",
        displayName = "Analog Clock",
        subtitle = "Crisp OEM dial with sweep hands & date"
    ),
    MINIMALIST_CLOCK(
        key = "minimalist",
        displayName = "Minimalist",
        subtitle = "Calm low-glare typography for night drives"
    ),
    PHOTO_SHOWCASE(
        key = "photo",
        displayName = "Photo Frame",
        subtitle = "Your chosen photo or cabin artwork with clock"
    );

    companion object {
        fun fromKey(key: String?): ScreensaverVisualMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CLASSIC_DIGITAL
    }
}

enum class ScreensaverBackgroundStyle(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    THEME_DEFAULT(
        key = "theme_default",
        displayName = "Match Style",
        subtitle = "Uses default backdrop for the selected appearance"
    ),
    OBSIDIAN_VOID(
        key = "obsidian_void",
        displayName = "Obsidian Black",
        subtitle = "Ultra-low-glare dark background"
    ),
    EARTH_HORIZON(
        key = "earth_horizon",
        displayName = "Earth Horizon",
        subtitle = "Deep horizon artwork"
    ),
    GOLDEN_WAVE(
        key = "golden_wave",
        displayName = "Golden Wave",
        subtitle = "Warm acoustic wave texture"
    ),
    CRETA_SILHOUETTE(
        key = "creta_studio",
        displayName = "Creta Backdrop",
        subtitle = "Built-in vehicle studio photo"
    ),
    CUSTOM_PHOTO(
        key = "custom_photo",
        displayName = "Custom Photo",
        subtitle = "Offline copy picked via Android Photo Picker"
    );

    companion object {
        fun fromKey(key: String?): ScreensaverBackgroundStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: THEME_DEFAULT
    }
}

enum class ScreensaverAppearanceMode(
    val key: String,
    val displayName: String
) {
    AUTO_FOLLOW("auto", "Auto"),
    DAY("day", "Day"),
    NIGHT("night", "Night");

    fun toLegacyThemeMode(): ScreensaverThemeMode = when (this) {
        AUTO_FOLLOW -> ScreensaverThemeMode.AUTO_FOLLOW
        DAY -> ScreensaverThemeMode.BEIGE
        NIGHT -> ScreensaverThemeMode.DARK
    }

    companion object {
        fun fromKey(key: String?): ScreensaverAppearanceMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: AUTO_FOLLOW

        fun fromLegacy(legacy: ScreensaverThemeMode): ScreensaverAppearanceMode = when (legacy) {
            ScreensaverThemeMode.AUTO_FOLLOW -> AUTO_FOLLOW
            ScreensaverThemeMode.BEIGE -> DAY
            ScreensaverThemeMode.DARK -> NIGHT
        }
    }
}

enum class ScreensaverInactivityTimeout(
    val key: String,
    val label: String,
    val seconds: Int
) {
    OFF("off", "Off (Manual)", 0),
    SEC_30("30s", "30 sec", 30),
    MIN_1("1m", "1 min", 60),
    MIN_2("2m", "2 min", 120),
    MIN_5("5m", "5 min", 300),
    MIN_10("10m", "10 min", 600),
    MIN_15("15m", "15 min", 900);

    companion object {
        fun fromKey(key: String?): ScreensaverInactivityTimeout =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: OFF
    }
}

@Immutable
data class ScreensaverStudioConfig(
    val visualMode: ScreensaverVisualMode = ScreensaverVisualMode.CLASSIC_DIGITAL,
    val digitalClockStyle: DynamicClockStyle = DynamicClockStyle.HYUNDAI_HORIZON,
    val appearanceMode: ScreensaverAppearanceMode = ScreensaverAppearanceMode.AUTO_FOLLOW,
    val backgroundStyle: ScreensaverBackgroundStyle = ScreensaverBackgroundStyle.THEME_DEFAULT,
    val customPhotoPath: String = "",
    val photoDimPercent: Int = 35,
    val inactivityTimeout: ScreensaverInactivityTimeout = ScreensaverInactivityTimeout.OFF,
    val keepScreenAwakeInScreensaver: Boolean = false,
    val enableSubtleBurnInShift: Boolean = true,
    val showSeconds: Boolean = true,
    val showDate: Boolean = true,
    val tapToExitEnabled: Boolean = true,
    val analogShowNumerals: Boolean = true,
    val photoClockOverlay: Boolean = true,
    val useClockGalleryFace: Boolean = false,
    val clockCollectionEnabled: Boolean = false,
    val defaultClockDesign: AutoDeckClockDesign = AutoDeckClockDesign.PREMIUM_ANALOG,
    val clockTimeFormat: ClockTimeFormat = ClockTimeFormat.FORMAT_24H,
    val dayClockAppearance: ClockAppearanceStyle = ClockAppearanceStyle.WARM_IVORY,
    val nightClockAppearance: ClockAppearanceStyle = ClockAppearanceStyle.OBSIDIAN_BLUE
) {
    fun sanitized(): ScreensaverStudioConfig = copy(
        customPhotoPath = customPhotoPath.trim(),
        photoDimPercent = photoDimPercent.coerceIn(0, 80),
        dayClockAppearance = if (dayClockAppearance.isDayStyle) dayClockAppearance else ClockAppearanceStyle.WARM_IVORY,
        nightClockAppearance = if (!nightClockAppearance.isDayStyle) nightClockAppearance else ClockAppearanceStyle.OBSIDIAN_BLUE
    )

    fun resolveClockAppearance(appPalette: AutoDeckPalette): ClockAppearanceStyle =
        resolveClockCollectionAppearance(
            appearanceMode = appearanceMode,
            appPalette = appPalette,
            dayStyle = dayClockAppearance,
            nightStyle = nightClockAppearance
        )

    fun resolveThemePalette(appPalette: AutoDeckPalette): ScreensaverThemePalette {
        val base = DynamicClockThemeResolver.resolvePalette(appearanceMode.toLegacyThemeMode(), appPalette)
        if (!clockCollectionEnabled) return base
        val style = resolveClockAppearance(appPalette)
        val p = style.toPalette()
        return base.copy(
            mode = if (style.isDayStyle) ResolvedScreensaverTheme.BEIGE else ResolvedScreensaverTheme.DARK,
            bgTop = p.bgTop,
            bgBottom = p.bgBottom,
            cardSurface = p.dialSurfaceTop.copy(alpha = 0.88f),
            cardBorder = p.dialBorder,
            clockColor = p.primaryInk,
            secondaryText = p.secondaryInk,
            accent = p.accent,
            accentGlow = p.accent.copy(alpha = if (style.isDayStyle) 0.18f else 0.24f),
            badgeBg = if (style.isDayStyle) p.dialSurfaceBottom.copy(alpha = 0.90f) else p.dialSurfaceTop.copy(alpha = 0.86f),
            badgeText = p.primaryInk,
            backButtonBg = if (style.isDayStyle) p.primaryInk else Color.White,
            backButtonIcon = if (style.isDayStyle) p.dialSurfaceTop else Color(0xFF0B1120),
            useLightLogoTint = !style.isDayStyle
        )
    }

    fun resolveEffectiveMode(appPalette: AutoDeckPalette): ResolvedScreensaverTheme =
        DynamicClockThemeResolver.resolveMode(appearanceMode.toLegacyThemeMode(), appPalette)
}

object ScreensaverStudioCodec {

    fun encode(config: ScreensaverStudioConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("visualMode", clean.visualMode.key)
            put("digitalClockStyle", clean.digitalClockStyle.key)
            put("appearanceMode", clean.appearanceMode.key)
            put("backgroundStyle", clean.backgroundStyle.key)
            put("customPhotoPath", clean.customPhotoPath)
            put("photoDimPercent", clean.photoDimPercent)
            put("inactivityTimeout", clean.inactivityTimeout.key)
            put("keepScreenAwake", clean.keepScreenAwakeInScreensaver)
            put("burnInShift", clean.enableSubtleBurnInShift)
            put("showSeconds", clean.showSeconds)
            put("showDate", clean.showDate)
            put("tapToExit", clean.tapToExitEnabled)
            put("analogShowNumerals", clean.analogShowNumerals)
            put("photoClockOverlay", clean.photoClockOverlay)
            put("useClockGalleryFace", clean.useClockGalleryFace)
            put("clockCollectionEnabled", clean.clockCollectionEnabled)
            put("defaultClockDesign", clean.defaultClockDesign.key)
            put("clockTimeFormat", clean.clockTimeFormat.key)
            put("dayClockAppearance", clean.dayClockAppearance.key)
            put("nightClockAppearance", clean.nightClockAppearance.key)
        }.toString()
    }

    fun decode(rawJson: String?): ScreensaverStudioConfig {
        if (rawJson.isNullOrBlank()) return ScreensaverStudioConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            ScreensaverStudioConfig(
                visualMode = ScreensaverVisualMode.fromKey(obj.optString("visualMode")),
                digitalClockStyle = DynamicClockStyle.fromKey(obj.optString("digitalClockStyle")),
                appearanceMode = ScreensaverAppearanceMode.fromKey(obj.optString("appearanceMode")),
                backgroundStyle = ScreensaverBackgroundStyle.fromKey(obj.optString("backgroundStyle")),
                customPhotoPath = obj.optString("customPhotoPath", ""),
                photoDimPercent = obj.optInt("photoDimPercent", 35),
                inactivityTimeout = ScreensaverInactivityTimeout.fromKey(obj.optString("inactivityTimeout")),
                keepScreenAwakeInScreensaver = obj.optBoolean("keepScreenAwake", false),
                enableSubtleBurnInShift = obj.optBoolean("burnInShift", true),
                showSeconds = obj.optBoolean("showSeconds", true),
                showDate = obj.optBoolean("showDate", true),
                tapToExitEnabled = obj.optBoolean("tapToExit", true),
                analogShowNumerals = obj.optBoolean("analogShowNumerals", true),
                photoClockOverlay = obj.optBoolean("photoClockOverlay", true),
                useClockGalleryFace = obj.optBoolean("useClockGalleryFace", false),
                clockCollectionEnabled = obj.optBoolean("clockCollectionEnabled", false),
                defaultClockDesign = AutoDeckClockDesign.fromKey(obj.optString("defaultClockDesign")),
                clockTimeFormat = ClockTimeFormat.fromKey(obj.optString("clockTimeFormat")),
                dayClockAppearance = ClockAppearanceStyle.fromKey(
                    obj.optString("dayClockAppearance"),
                    ClockAppearanceStyle.WARM_IVORY
                ),
                nightClockAppearance = ClockAppearanceStyle.fromKey(
                    obj.optString("nightClockAppearance"),
                    ClockAppearanceStyle.OBSIDIAN_BLUE
                )
            ).sanitized()
        }.getOrDefault(ScreensaverStudioConfig())
    }
}
