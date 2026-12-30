package com.example.ui.ambient

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AutoDeckPalette
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AutoDeckClockDesign(
    val key: String,
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val isAnalog: Boolean
) {
    CLASSIC_ANALOG(
        key = "classic_analog",
        displayName = "Classic Analog",
        shortLabel = "Classic",
        subtitle = "Dress watch dial with railroad chapter ring & sword hands",
        isAnalog = true
    ),
    MINIMAL_ANALOG(
        key = "minimal_analog",
        displayName = "Minimal Analog",
        shortLabel = "Minimal",
        subtitle = "Sculpted gallery dial with ultra-slender legible hands",
        isAnalog = true
    ),
    PREMIUM_ANALOG(
        key = "premium_analog",
        displayName = "Premium Analog",
        shortLabel = "Premium",
        subtitle = "Grand-touring chronometer with faceted Dauphine hands",
        isAnalog = true
    ),
    DIGITAL(
        key = "digital",
        displayName = "Digital",
        shortLabel = "Digital",
        subtitle = "Bold tabular cockpit numerals with date & seconds",
        isAnalog = false
    ),
    FLIP_CLOCK(
        key = "flip_clock",
        displayName = "Flip Clock",
        shortLabel = "Flip",
        subtitle = "Mechanical split-flap tiles with hinge & pivot detail",
        isAnalog = false
    ),
    AUTOMOTIVE_CLOCK(
        key = "automotive_clock",
        displayName = "Automotive Clock",
        shortLabel = "Automotive",
        subtitle = "Instrument-cluster chronometer ring with digital core",
        isAnalog = false
    );

    companion object {
        fun fromKey(key: String?): AutoDeckClockDesign =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: PREMIUM_ANALOG
    }
}

enum class ClockTimeFormat(
    val key: String,
    val label: String
) {
    FORMAT_24H("24h", "24-Hour"),
    FORMAT_12H("12h", "12-Hour");

    companion object {
        fun fromKey(key: String?): ClockTimeFormat =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: FORMAT_24H
    }
}

@Immutable
data class ClockAppearancePalette(
    val bgTop: Color,
    val bgBottom: Color,
    val dialSurfaceTop: Color,
    val dialSurfaceBottom: Color,
    val dialBorder: Color,
    val dialInnerRing: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val accent: Color,
    val secondHand: Color,
    val tileTop: Color,
    val tileBottom: Color,
    val tileHinge: Color
)

enum class ClockAppearanceStyle(
    val key: String,
    val displayName: String,
    val isDayStyle: Boolean,
    val swatchHex: Long,
    val accentHex: Long
) {
    // Separate Day appearances
    WARM_IVORY(
        key = "warm_ivory",
        displayName = "Warm Ivory",
        isDayStyle = true,
        swatchHex = 0xFFF2E9DA,
        accentHex = 0xFF9E6B24
    ),
    PURE_DAYLIGHT(
        key = "pure_daylight",
        displayName = "Pure Daylight",
        isDayStyle = true,
        swatchHex = 0xFFF4F6FA,
        accentHex = 0xFF1E5ED8
    ),
    CHAMPAGNE_SAND(
        key = "champagne_sand",
        displayName = "Champagne Sand",
        isDayStyle = true,
        swatchHex = 0xFFEBDFCE,
        accentHex = 0xFF8C5C2E
    ),

    // Separate Night appearances
    OBSIDIAN_BLUE(
        key = "obsidian_blue",
        displayName = "Obsidian Blue",
        isDayStyle = false,
        swatchHex = 0xFF0A101D,
        accentHex = 0xFF4A90FF
    ),
    MIDNIGHT_AMBER(
        key = "midnight_amber",
        displayName = "Midnight Amber",
        isDayStyle = false,
        swatchHex = 0xFF110E0B,
        accentHex = 0xFFF2A444
    ),
    EMERALD_CABIN(
        key = "emerald_cabin",
        displayName = "Emerald Cabin",
        isDayStyle = false,
        swatchHex = 0xFF091412,
        accentHex = 0xFF39C98E
    ),
    CARBON_STEALTH(
        key = "carbon_stealth",
        displayName = "Carbon Stealth",
        isDayStyle = false,
        swatchHex = 0xFF07080B,
        accentHex = 0xFFEB5757
    );

    fun toPalette(): ClockAppearancePalette = when (this) {
        WARM_IVORY -> ClockAppearancePalette(
            bgTop = Color(0xFFF5ECE0),
            bgBottom = Color(0xFFE4D5BF),
            dialSurfaceTop = Color(0xFFFCF7F0),
            dialSurfaceBottom = Color(0xFFECE0CE),
            dialBorder = Color(0xFFBFA581),
            dialInnerRing = Color(0xFF9E6B24).copy(alpha = 0.28f),
            primaryInk = Color(0xFF211B14),
            secondaryInk = Color(0xFF63523E),
            accent = Color(0xFF9E6B24),
            secondHand = Color(0xFFB53B2F),
            tileTop = Color(0xFFF8F1E7),
            tileBottom = Color(0xFFE7D9C5),
            tileHinge = Color(0xFFC2AC8D)
        )
        PURE_DAYLIGHT -> ClockAppearancePalette(
            bgTop = Color(0xFFF4F7FC),
            bgBottom = Color(0xFFE3E9F3),
            dialSurfaceTop = Color(0xFFFFFFFF),
            dialSurfaceBottom = Color(0xFFEFF3F9),
            dialBorder = Color(0xFFC4CEDE),
            dialInnerRing = Color(0xFF1E5ED8).copy(alpha = 0.24f),
            primaryInk = Color(0xFF111827),
            secondaryInk = Color(0xFF4B5870),
            accent = Color(0xFF1E5ED8),
            secondHand = Color(0xFFDC3B2E),
            tileTop = Color(0xFFFFFFFF),
            tileBottom = Color(0xFFE6ECF6),
            tileHinge = Color(0xFFBAC5D6)
        )
        CHAMPAGNE_SAND -> ClockAppearancePalette(
            bgTop = Color(0xFFEDE2D1),
            bgBottom = Color(0xFFD8C5AA),
            dialSurfaceTop = Color(0xFFF7EFE3),
            dialSurfaceBottom = Color(0xFFE4D4BD),
            dialBorder = Color(0xFFB0936C),
            dialInnerRing = Color(0xFF8C5C2E).copy(alpha = 0.30f),
            primaryInk = Color(0xFF241B12),
            secondaryInk = Color(0xFF614D39),
            accent = Color(0xFF8C5C2E),
            secondHand = Color(0xFF9B3E2B),
            tileTop = Color(0xFFF5EBDC),
            tileBottom = Color(0xFFDECBAE),
            tileHinge = Color(0xFFB0936C)
        )
        OBSIDIAN_BLUE -> ClockAppearancePalette(
            bgTop = Color(0xFF070B14),
            bgBottom = Color(0xFF11182B),
            dialSurfaceTop = Color(0xFF141C2E),
            dialSurfaceBottom = Color(0xFF0B101C),
            dialBorder = Color(0xFF3A4F78),
            dialInnerRing = Color(0xFF4A90FF).copy(alpha = 0.35f),
            primaryInk = Color(0xFFF5F8FF),
            secondaryInk = Color(0xFFAAB8D3),
            accent = Color(0xFF4A90FF),
            secondHand = Color(0xFF5FA8FF),
            tileTop = Color(0xFF1A2336),
            tileBottom = Color(0xFF101625),
            tileHinge = Color(0xFF05080F)
        )
        MIDNIGHT_AMBER -> ClockAppearancePalette(
            bgTop = Color(0xFF0D0A07),
            bgBottom = Color(0xFF1A140F),
            dialSurfaceTop = Color(0xFF1E1711),
            dialSurfaceBottom = Color(0xFF0F0B08),
            dialBorder = Color(0xFF6F5330),
            dialInnerRing = Color(0xFFF2A444).copy(alpha = 0.34f),
            primaryInk = Color(0xFFFBF3E6),
            secondaryInk = Color(0xFFCBB293),
            accent = Color(0xFFF2A444),
            secondHand = Color(0xFFFFB454),
            tileTop = Color(0xFF231B14),
            tileBottom = Color(0xFF140F0B),
            tileHinge = Color(0xFF090604)
        )
        EMERALD_CABIN -> ClockAppearancePalette(
            bgTop = Color(0xFF060F0D),
            bgBottom = Color(0xFF0D1D1A),
            dialSurfaceTop = Color(0xFF10221F),
            dialSurfaceBottom = Color(0xFF081210),
            dialBorder = Color(0xFF2B6056),
            dialInnerRing = Color(0xFF39C98E).copy(alpha = 0.32f),
            primaryInk = Color(0xFFF2FBF7),
            secondaryInk = Color(0xFF9AC5B7),
            accent = Color(0xFF39C98E),
            secondHand = Color(0xFF4BE3A4),
            tileTop = Color(0xFF142925),
            tileBottom = Color(0xFF0A1715),
            tileHinge = Color(0xFF030A08)
        )
        CARBON_STEALTH -> ClockAppearancePalette(
            bgTop = Color(0xFF040507),
            bgBottom = Color(0xFF0C0E13),
            dialSurfaceTop = Color(0xFF12141A),
            dialSurfaceBottom = Color(0xFF08090C),
            dialBorder = Color(0xFF323642),
            dialInnerRing = Color(0xFFEB5757).copy(alpha = 0.28f),
            primaryInk = Color(0xFFEAECEF),
            secondaryInk = Color(0xFF98A0B0),
            accent = Color(0xFFEB5757),
            secondHand = Color(0xFFEB5757),
            tileTop = Color(0xFF171A21),
            tileBottom = Color(0xFF0C0E12),
            tileHinge = Color(0xFF030406)
        )
    }

    companion object {
        val dayStyles: List<ClockAppearanceStyle>
            get() = entries.filter { it.isDayStyle }

        val nightStyles: List<ClockAppearanceStyle>
            get() = entries.filter { !it.isDayStyle }

        fun fromKey(key: String?, fallback: ClockAppearanceStyle): ClockAppearanceStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: fallback
    }
}

object ClockTimeFormatter {
    private val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale.getDefault())

    fun formatHourPart(time: LocalTime, format: ClockTimeFormat): String {
        val h = when (format) {
            ClockTimeFormat.FORMAT_24H -> time.hour
            ClockTimeFormat.FORMAT_12H -> {
                val mod = time.hour % 12
                if (mod == 0) 12 else mod
            }
        }
        return String.format(Locale.US, "%02d", h)
    }

    fun formatMinutePart(time: LocalTime): String =
        String.format(Locale.US, "%02d", time.minute)

    fun formatSecondsPart(time: LocalTime): String =
        String.format(Locale.US, "%02d", time.second)

    fun formatAmPm(time: LocalTime, format: ClockTimeFormat): String? =
        if (format == ClockTimeFormat.FORMAT_12H) {
            if (time.hour < 12) "AM" else "PM"
        } else {
            null
        }

    fun formatTime(time: LocalTime, format: ClockTimeFormat): String =
        "${formatHourPart(time, format)}:${formatMinutePart(time)}"

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)
}

fun resolveClockCollectionAppearance(
    appearanceMode: ScreensaverAppearanceMode,
    appPalette: AutoDeckPalette,
    dayStyle: ClockAppearanceStyle,
    nightStyle: ClockAppearanceStyle
): ClockAppearanceStyle {
    return when (appearanceMode) {
        ScreensaverAppearanceMode.DAY -> if (dayStyle.isDayStyle) dayStyle else ClockAppearanceStyle.WARM_IVORY
        ScreensaverAppearanceMode.NIGHT -> if (!nightStyle.isDayStyle) nightStyle else ClockAppearanceStyle.OBSIDIAN_BLUE
        ScreensaverAppearanceMode.AUTO_FOLLOW -> {
            if (appPalette.isLightTheme) {
                if (dayStyle.isDayStyle) dayStyle else ClockAppearanceStyle.WARM_IVORY
            } else {
                if (!nightStyle.isDayStyle) nightStyle else ClockAppearanceStyle.OBSIDIAN_BLUE
            }
        }
    }
}
