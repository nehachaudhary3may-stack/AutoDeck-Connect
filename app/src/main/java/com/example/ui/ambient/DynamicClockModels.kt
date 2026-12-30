package com.example.ui.ambient

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AutoDeckPalette

enum class DynamicClockStyle(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    HYUNDAI_HORIZON(
        key = "horizon",
        displayName = "Horizon Classic",
        subtitle = "Bold digital readout with ambient horizon glow"
    ),
    CHRONO_PRECISION(
        key = "chrono",
        displayName = "Chrono Precision",
        subtitle = "Tabular cockpit dial with animated second ring"
    ),
    OLED_MINIMAL(
        key = "oled_minimal",
        displayName = "Minimal Cockpit",
        subtitle = "Clean low-glare typography for night driving"
    ),
    SPLIT_CABIN(
        key = "split_cabin",
        displayName = "Executive Dual",
        subtitle = "Widescreen clock paired with date & AutoDeck badge"
    );

    companion object {
        fun fromKey(key: String?): DynamicClockStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: HYUNDAI_HORIZON
    }
}

enum class ScreensaverThemeMode(
    val key: String,
    val displayName: String
) {
    AUTO_FOLLOW("auto", "Match Theme"),
    DARK("dark", "Dark Cockpit"),
    BEIGE("beige", "Warm Beige");

    companion object {
        fun fromKey(key: String?): ScreensaverThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTO_FOLLOW
    }
}

enum class ResolvedScreensaverTheme {
    DARK,
    BEIGE
}

data class ScreensaverThemePalette(
    val mode: ResolvedScreensaverTheme,
    val bgTop: Color,
    val bgBottom: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val clockColor: Color,
    val secondaryText: Color,
    val accent: Color,
    val accentGlow: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val backButtonBg: Color,
    val backButtonIcon: Color,
    val useLightLogoTint: Boolean
)

object DynamicClockThemeResolver {

    fun resolveMode(
        preference: ScreensaverThemeMode,
        appPalette: AutoDeckPalette
    ): ResolvedScreensaverTheme = when (preference) {
        ScreensaverThemeMode.DARK -> ResolvedScreensaverTheme.DARK
        ScreensaverThemeMode.BEIGE -> ResolvedScreensaverTheme.BEIGE
        ScreensaverThemeMode.AUTO_FOLLOW ->
            if (appPalette.isLightTheme) ResolvedScreensaverTheme.BEIGE else ResolvedScreensaverTheme.DARK
    }

    fun resolvePalette(
        preference: ScreensaverThemeMode,
        appPalette: AutoDeckPalette
    ): ScreensaverThemePalette {
        return when (resolveMode(preference, appPalette)) {
            ResolvedScreensaverTheme.BEIGE -> ScreensaverThemePalette(
                mode = ResolvedScreensaverTheme.BEIGE,
                bgTop = Color(0xFFF3EBDE),
                bgBottom = Color(0xFFE3D5BF),
                cardSurface = Color(0xFFFAF4EB).copy(alpha = 0.86f),
                cardBorder = Color(0xFFC2AC8D).copy(alpha = 0.72f),
                clockColor = Color(0xFF211B15),
                secondaryText = Color(0xFF5D4E3D),
                accent = Color(0xFF9F6E2A),
                accentGlow = Color(0xFFB98537).copy(alpha = 0.24f),
                badgeBg = Color(0xFFEADBC4),
                badgeText = Color(0xFF34281B),
                backButtonBg = Color(0xFF2B231B),
                backButtonIcon = Color(0xFFFAF4EB),
                useLightLogoTint = false
            )
            ResolvedScreensaverTheme.DARK -> ScreensaverThemePalette(
                mode = ResolvedScreensaverTheme.DARK,
                bgTop = Color(0xFF070A12),
                bgBottom = Color(0xFF101424),
                cardSurface = Color(0xFF141A2C).copy(alpha = 0.72f),
                cardBorder = appPalette.accent.copy(alpha = 0.42f),
                clockColor = Color(0xFFF8FAFF),
                secondaryText = Color(0xFFD0D7E8),
                accent = appPalette.accent,
                accentGlow = appPalette.accent.copy(alpha = 0.28f),
                badgeBg = Color(0xFF1A2238).copy(alpha = 0.86f),
                badgeText = Color(0xFFF5F7FC),
                backButtonBg = Color(0xFFFFFFFF),
                backButtonIcon = Color(0xFF0B1120),
                useLightLogoTint = true
            )
        }
    }
}
