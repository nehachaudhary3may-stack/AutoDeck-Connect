package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min

/**
 * All selectable AutoDeck themes: 6 permanent themes + 4 special edition themes.
 * Original Purple is always the default theme.
 */
enum class AutoDeckThemeId(
    val key: String,
    val displayName: String,
    val subtitle: String,
    val isSpecialEdition: Boolean
) {
    OBSIDIAN_COBALT(
        key = "obsidian_cobalt",
        displayName = "Obsidian Cobalt",
        subtitle = "OEM obsidian dark cockpit & cobalt-blue accents",
        isSpecialEdition = false
    ),
    WHITE_MODE(
        key = "white_mode",
        displayName = "White Mode",
        subtitle = "Clean daytime white & light grey cabin",
        isSpecialEdition = false
    ),
    VIOLET_MODE(
        key = "violet_mode",
        displayName = "Violet Mode",
        subtitle = "Deep violet nighttime cockpit & lavender glow",
        isSpecialEdition = false
    ),
    ORIGINAL_PURPLE(
        key = "original_purple",
        displayName = "Original Purple",
        subtitle = "Classic AutoDeck midnight-purple",
        isSpecialEdition = false
    ),
    GRAPHITE_BLACK(
        key = "graphite_black",
        displayName = "Graphite Black",
        subtitle = "Brushed dark titanium & slate",
        isSpecialEdition = false
    ),
    MIDNIGHT_BLUE(
        key = "midnight_blue",
        displayName = "Midnight Blue",
        subtitle = "Deep luxury sapphire cockpit",
        isSpecialEdition = false
    ),
    BURGUNDY(
        key = "burgundy",
        displayName = "Burgundy",
        subtitle = "Executive dark wine & rose gold",
        isSpecialEdition = false
    ),
    BEIGE(
        key = "beige",
        displayName = "Beige",
        subtitle = "Warm leatherette car interior",
        isSpecialEdition = false
    ),
    CUSTOM(
        key = "custom",
        displayName = "Custom Theme",
        subtitle = "Personalized color combination",
        isSpecialEdition = false
    ),
    DIWALI(
        key = "diwali",
        displayName = "Diwali Theme",
        subtitle = "Warm diya gold & festive lights",
        isSpecialEdition = true
    ),
    CHRISTMAS(
        key = "christmas",
        displayName = "Christmas Theme",
        subtitle = "Evergreen pine, crimson & gold",
        isSpecialEdition = true
    ),
    HALLOWEEN(
        key = "halloween",
        displayName = "Halloween Theme",
        subtitle = "Twilight violet & amber glow",
        isSpecialEdition = true
    ),
    SPIDER_MAN(
        key = "spider_man",
        displayName = "Spider-Man Theme",
        subtitle = "Crimson, cobalt & subtle web motif",
        isSpecialEdition = true
    );

    companion object {
        fun fromKey(key: String?): AutoDeckThemeId =
            entries.firstOrNull { it.key == key } ?: ORIGINAL_PURPLE

        val permanentThemes: List<AutoDeckThemeId>
            get() = entries.filter { !it.isSpecialEdition }

        val specialEditionThemes: List<AutoDeckThemeId>
            get() = entries.filter { it.isSpecialEdition }
    }
}

enum class ThemeDecorativeStyle {
    NONE,
    DIWALI_LIGHTS,
    CHRISTMAS_FESTIVE,
    HALLOWEEN_NIGHT,
    SPIDER_WEB
}

/**
 * 8 offline theme-based Application Icon Pack styles applied over real installed Android app icons.
 */
enum class AutoDeckIconStyle(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    ORIGINAL(
        key = "original",
        displayName = "Original Icons",
        subtitle = "Actual installed application icons preserved unmodified"
    ),
    MINIMAL_MONOCHROME(
        key = "minimal_monochrome",
        displayName = "Minimal Icons",
        subtitle = "Clean monochrome white icons for dark cabins"
    ),
    PREMIUM_GOLD_WHITE(
        key = "premium_gold_white",
        displayName = "Premium Gold",
        subtitle = "Champagne & subtle metallic gold automotive trim"
    ),
    MIDNIGHT_BLUE_WHITE(
        key = "midnight_blue_white",
        displayName = "Midnight Blue",
        subtitle = "Deep sapphire & crisp white cockpit finish"
    ),
    BEIGE_PREMIUM(
        key = "beige_premium",
        displayName = "Beige Premium",
        subtitle = "Warm beige, cream & brown tones for beige cabins"
    ),
    ROUNDED(
        key = "rounded",
        displayName = "Rounded Icons",
        subtitle = "Uniform rounded-square frames with clean spacing"
    ),
    FESTIVAL_THEMED(
        key = "festival_themed",
        displayName = "Festival Icons",
        subtitle = "Coordinates with Diwali, Christmas & Halloween themes"
    ),
    SPIDER_MAN(
        key = "spider_man",
        displayName = "Spider-Man-Inspired",
        subtitle = "Crimson & cobalt palette with subtle web geometry"
    ),
    OUTLINE_MINIMAL(
        key = "outline_minimal",
        displayName = "Minimal Outline",
        subtitle = "Refined automotive line icons with uniform stroke"
    ),
    FILLED_SOLID(
        key = "filled_solid",
        displayName = "Filled Icons",
        subtitle = "Bold filled automotive glyphs with crisp contrast"
    ),
    CUSTOM_UPLOADED(
        key = "custom_uploaded",
        displayName = "Custom Uploaded",
        subtitle = "Uses your uploaded shortcut images when assigned"
    );

    companion object {
        fun fromKey(key: String?): AutoDeckIconStyle =
            entries.firstOrNull { it.key == key } ?: ORIGINAL
    }
}

/**
 * Selectable icon sizing presets for the App Drawer.
 */
enum class IconSizePreset(
    val key: String,
    val displayName: String,
    val drawerIconDp: Int
) {
    COMPACT(key = "compact", displayName = "Compact", drawerIconDp = 46),
    STANDARD(key = "standard", displayName = "Standard", drawerIconDp = 54),
    LARGE(key = "large", displayName = "Large", drawerIconDp = 64);

    companion object {
        fun fromKey(key: String?): IconSizePreset =
            entries.firstOrNull { it.key == key } ?: STANDARD
    }
}

/**
 * Selectable background tile shape presets for styled icon packs.
 * Ignored when [AutoDeckIconStyle.ORIGINAL] is active so original icons stay untouched.
 */
enum class IconShapePreset(
    val key: String,
    val displayName: String
) {
    THEME_DEFAULT(key = "theme_default", displayName = "Pack Default"),
    ROUNDED_SQUARE(key = "rounded_square", displayName = "Rounded Square"),
    SOFT_ROUNDED(key = "soft_rounded", displayName = "Soft Rounded"),
    CIRCLE(key = "circle", displayName = "Circle");

    companion object {
        fun fromKey(key: String?): IconShapePreset =
            entries.firstOrNull { it.key == key } ?: THEME_DEFAULT
    }
}

/**
 * Combined icon pack configuration provided via [LocalAutoDeckIconPackConfig].
 */
data class AutoDeckIconPackConfig(
    val style: AutoDeckIconStyle = AutoDeckIconStyle.ORIGINAL,
    val sizePreset: IconSizePreset = IconSizePreset.STANDARD,
    val shapePreset: IconShapePreset = IconShapePreset.THEME_DEFAULT
) {
    val supportsCustomShape: Boolean
        get() = style != AutoDeckIconStyle.ORIGINAL
}

/**
 * User-customizable 7-slot color configuration stored locally in DataStore.
 */
data class CustomThemeColors(
    val backgroundArgb: Long = 0xFF0C0726L,
    val cardArgb: Long = 0xFF150D44L,
    val accentArgb: Long = 0xFFA994FFL,
    val buttonArgb: Long = 0xFF1E1552L,
    val textArgb: Long = 0xFFFFFFFFL,
    val iconArgb: Long = 0xFFFFFFFFL,
    val notificationPanelArgb: Long = 0xFF181048L
) {
    val backgroundColor: Color get() = Color(backgroundArgb.toInt())
    val cardColor: Color get() = Color(cardArgb.toInt())
    val accentColor: Color get() = Color(accentArgb.toInt())
    val buttonColor: Color get() = Color(buttonArgb.toInt())
    val textColor: Color get() = Color(textArgb.toInt())
    val iconColor: Color get() = Color(iconArgb.toInt())
    val notificationPanelColor: Color get() = Color(notificationPanelArgb.toInt())
}

/**
 * Complete resolved semantic color palette provided through [LocalAutoDeckTheme]
 * so every AutoDeck screen, card, popup, compass, and notification panel updates cohesively.
 */
data class AutoDeckPalette(
    val id: AutoDeckThemeId,
    val isLightTheme: Boolean,
    val decorativeStyle: ThemeDecorativeStyle,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val panelTop: Color,
    val panelMid: Color,
    val panelBottom: Color,
    val panelElevated: Color,
    val albumPlaceholderBg: Color,
    val bottomBarSurface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val iconPrimary: Color,
    val iconSubtle: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val buttonSurface: Color,
    val onButtonSurface: Color,
    val notificationPanelBg: Color,
    val notificationCardBg: Color,
    val notificationTextPrimary: Color,
    val notificationTextSecondary: Color,
    val borderSubtle: Color,
    val dividerMuted: Color,
    val dividerGlowCenter: Color,
    val sliderTrackBg: Color,
    val sliderInactive: Color,
    val statusGreen: Color,
    val warningAmber: Color,
    val errorCoral: Color,
    val decorativePrimary: Color,
    val decorativeSecondary: Color,
    val ambientTintOverlay: Color
)

object AutoDeckThemeEngine {

    fun defaultPalette(): AutoDeckPalette = resolvePalette(
        themeId = AutoDeckThemeId.ORIGINAL_PURPLE,
        customColors = CustomThemeColors()
    )

    /**
     * Recommends the most cohesive icon pack when switching themes or when
     * automatic icon coordination is active.
     */
    fun recommendedIconStyleForTheme(themeId: AutoDeckThemeId): AutoDeckIconStyle = when (themeId) {
        AutoDeckThemeId.OBSIDIAN_COBALT -> AutoDeckIconStyle.MINIMAL_MONOCHROME
        AutoDeckThemeId.WHITE_MODE -> AutoDeckIconStyle.OUTLINE_MINIMAL
        AutoDeckThemeId.VIOLET_MODE -> AutoDeckIconStyle.FILLED_SOLID
        AutoDeckThemeId.ORIGINAL_PURPLE -> AutoDeckIconStyle.ORIGINAL
        AutoDeckThemeId.GRAPHITE_BLACK -> AutoDeckIconStyle.MINIMAL_MONOCHROME
        AutoDeckThemeId.MIDNIGHT_BLUE -> AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE
        AutoDeckThemeId.BURGUNDY -> AutoDeckIconStyle.PREMIUM_GOLD_WHITE
        AutoDeckThemeId.BEIGE -> AutoDeckIconStyle.BEIGE_PREMIUM
        AutoDeckThemeId.CUSTOM -> AutoDeckIconStyle.ORIGINAL
        AutoDeckThemeId.DIWALI,
        AutoDeckThemeId.CHRISTMAS,
        AutoDeckThemeId.HALLOWEEN -> AutoDeckIconStyle.FESTIVAL_THEMED
        AutoDeckThemeId.SPIDER_MAN -> AutoDeckIconStyle.SPIDER_MAN
    }

    /**
     * One-tap Day/Night theme toggle between daytime White Mode and nighttime OEM Obsidian Cobalt
     * (or caller-supplied preferred dark theme).
     */
    fun toggleDayNightTheme(
        currentThemeId: AutoDeckThemeId,
        preferredNightTheme: AutoDeckThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
        preferredDayTheme: AutoDeckThemeId = AutoDeckThemeId.WHITE_MODE
    ): AutoDeckThemeId {
        val currentIsLight = resolvePalette(currentThemeId).isLightTheme
        return if (currentIsLight) {
            val safeNight = if (resolvePalette(preferredNightTheme).isLightTheme) {
                AutoDeckThemeId.OBSIDIAN_COBALT
            } else {
                preferredNightTheme
            }
            safeNight
        } else {
            val safeDay = if (resolvePalette(preferredDayTheme).isLightTheme) {
                preferredDayTheme
            } else {
                AutoDeckThemeId.WHITE_MODE
            }
            safeDay
        }
    }

    /**
     * Human-friendly label for the theme's matching icon pack shown in theme previews and settings.
     */
    fun suggestedIconPackLabel(themeId: AutoDeckThemeId): String = when (themeId) {
        AutoDeckThemeId.DIWALI -> "Festival Icons (Diwali)"
        AutoDeckThemeId.CHRISTMAS -> "Festival Icons (Christmas)"
        AutoDeckThemeId.HALLOWEEN -> "Festival Icons (Halloween)"
        else -> recommendedIconStyleForTheme(themeId).displayName
    }

    fun resolvePalette(
        themeId: AutoDeckThemeId,
        customColors: CustomThemeColors = CustomThemeColors()
    ): AutoDeckPalette = when (themeId) {
        AutoDeckThemeId.OBSIDIAN_COBALT -> obsidianCobaltPalette()
        AutoDeckThemeId.WHITE_MODE -> whiteModePalette()
        AutoDeckThemeId.VIOLET_MODE -> violetModePalette()
        AutoDeckThemeId.ORIGINAL_PURPLE -> originalPurplePalette()
        AutoDeckThemeId.GRAPHITE_BLACK -> graphiteBlackPalette()
        AutoDeckThemeId.MIDNIGHT_BLUE -> midnightBluePalette()
        AutoDeckThemeId.BURGUNDY -> burgundyPalette()
        AutoDeckThemeId.BEIGE -> beigePalette()
        AutoDeckThemeId.CUSTOM -> buildCustomPalette(customColors)
        AutoDeckThemeId.DIWALI -> diwaliPalette()
        AutoDeckThemeId.CHRISTMAS -> christmasPalette()
        AutoDeckThemeId.HALLOWEEN -> halloweenPalette()
        AutoDeckThemeId.SPIDER_MAN -> spiderManPalette()
    }

    /**
     * Premium OEM Hyundai/Kia-inspired Obsidian Dark theme with restrained cobalt-blue accents,
     * matte layered surfaces, and crisp readability in night-driving cabins.
     */
    private fun obsidianCobaltPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.OBSIDIAN_COBALT,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFF0B0E14),
        backgroundBottom = Color(0xFF07090D),
        panelTop = Color(0xFF141923),
        panelMid = Color(0xFF11161F),
        panelBottom = Color(0xFF0E121A),
        panelElevated = Color(0xFF1A2230),
        albumPlaceholderBg = Color(0xFF161D29),
        bottomBarSurface = Color(0xFF090C11),
        textPrimary = Color(0xFFF3F6FB),
        textSecondary = Color(0xFF98A6BD),
        iconPrimary = Color(0xFFEBF1FA),
        iconSubtle = Color(0xFFAAB8CE),
        accent = Color(0xFF3B82F6),
        accentSoft = Color(0xFF60A5FA),
        accentContainer = Color(0xFF15294A),
        onAccent = Color(0xFFFFFFFF),
        buttonSurface = Color(0xFF18202D),
        onButtonSurface = Color(0xFFF3F6FB),
        notificationPanelBg = Color(0xFF0E131B),
        notificationCardBg = Color(0xFF161D29),
        notificationTextPrimary = Color(0xFFF3F6FB),
        notificationTextSecondary = Color(0xFF98A6BD),
        borderSubtle = Color(0x22CBD5E1),
        dividerMuted = Color(0x2E60A5FA),
        dividerGlowCenter = Color(0x523B82F6),
        sliderTrackBg = Color(0xFF06080C),
        sliderInactive = Color(0x3D98A6BD),
        statusGreen = Color(0xFF34D399),
        warningAmber = Color(0xFFFBBF24),
        errorCoral = Color(0xFFF87171),
        decorativePrimary = Color(0xFF3B82F6),
        decorativeSecondary = Color(0xFF60A5FA),
        ambientTintOverlay = Color(0x18070B12)
    )

    /**
     * Minimal daytime White Mode: clean white backdrop, light grey elevated cards,
     * charcoal typography, subtle borders, and high WCAG contrast.
     */
    private fun whiteModePalette() = AutoDeckPalette(
        id = AutoDeckThemeId.WHITE_MODE,
        isLightTheme = true,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFFF8F9FB),
        backgroundBottom = Color(0xFFECEFF4),
        panelTop = Color(0xFFFFFFFF),
        panelMid = Color(0xFFF4F6F9),
        panelBottom = Color(0xFFECEFF4),
        panelElevated = Color(0xFFE5E9F0),
        albumPlaceholderBg = Color(0xFFE2E6ED),
        bottomBarSurface = Color(0xFFF1F3F7),
        textPrimary = Color(0xFF1A1D24),
        textSecondary = Color(0xFF525866),
        iconPrimary = Color(0xFF1F242D),
        iconSubtle = Color(0xFF4F5665),
        accent = Color(0xFF2E3440),
        accentSoft = Color(0xFF4C566A),
        accentContainer = Color(0xFFDDE3EC),
        onAccent = Color(0xFFFFFFFF),
        buttonSurface = Color(0xFFE7EBF1),
        onButtonSurface = Color(0xFF1A1D24),
        notificationPanelBg = Color(0xFFF4F6F9),
        notificationCardBg = Color(0xFFFFFFFF),
        notificationTextPrimary = Color(0xFF1A1D24),
        notificationTextSecondary = Color(0xFF525866),
        borderSubtle = Color(0x1F1A1D24),
        dividerMuted = Color(0x282E3440),
        dividerGlowCenter = Color(0x454C566A),
        sliderTrackBg = Color(0xFFD0D6E0),
        sliderInactive = Color(0x4D525866),
        statusGreen = Color(0xFF1E7E45),
        warningAmber = Color(0xFFB45E09),
        errorCoral = Color(0xFFC53030),
        decorativePrimary = Color(0xFF2E3440),
        decorativeSecondary = Color(0xFF6B7280),
        ambientTintOverlay = Color(0x14000000)
    )

    /**
     * Deep Violet Mode: dark violet nighttime canvas, rich purple cards,
     * lavender icons, soft violet highlights, and subtle glowing active states.
     */
    private fun violetModePalette() = AutoDeckPalette(
        id = AutoDeckThemeId.VIOLET_MODE,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFF0F0720),
        backgroundBottom = Color(0xFF090414),
        panelTop = Color(0xFF1E123B),
        panelMid = Color(0xFF1B1035),
        panelBottom = Color(0xFF140B29),
        panelElevated = Color(0xFF2A1A52),
        albumPlaceholderBg = Color(0xFF221442),
        bottomBarSurface = Color(0xFF0E061D),
        textPrimary = Color(0xFFF5F3FF),
        textSecondary = Color(0xFFBFAFE6),
        iconPrimary = Color(0xFFC4B5FD),
        iconSubtle = Color(0xFFA78BFA),
        accent = Color(0xFFA78BFA),
        accentSoft = Color(0xFFC4B5FD),
        accentContainer = Color(0xFF332061),
        onAccent = Color(0xFF140A2B),
        buttonSurface = Color(0xFF28184E),
        onButtonSurface = Color(0xFFF5F3FF),
        notificationPanelBg = Color(0xFF150C2B),
        notificationCardBg = Color(0xFF211340),
        notificationTextPrimary = Color(0xFFF5F3FF),
        notificationTextSecondary = Color(0xFFBFAFE6),
        borderSubtle = Color(0x30C4B5FD),
        dividerMuted = Color(0x40A78BFA),
        dividerGlowCenter = Color(0x78C4B5FD),
        sliderTrackBg = Color(0xFF090415),
        sliderInactive = Color(0x44BFAFE6),
        statusGreen = Color(0xFF5CE08B),
        warningAmber = Color(0xFFFFC145),
        errorCoral = Color(0xFFFF7A85),
        decorativePrimary = Color(0xFFA78BFA),
        decorativeSecondary = Color(0xFFC4B5FD),
        ambientTintOverlay = Color(0x281B0D3B)
    )

    private fun originalPurplePalette() = AutoDeckPalette(
        id = AutoDeckThemeId.ORIGINAL_PURPLE,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = OemNavyDeep,
        backgroundBottom = OemNavyCanvasBottom,
        panelTop = OemPanelTop,
        panelMid = OemPanelMid,
        panelBottom = OemPanelBottom,
        panelElevated = OemPanelElevated,
        albumPlaceholderBg = OemAlbumPlaceholderBg,
        bottomBarSurface = OemBottomBarSurface,
        textPrimary = OemPureWhite,
        textSecondary = OemMutedIce,
        iconPrimary = OemPureWhite,
        iconSubtle = OemSubtleIcon,
        accent = OemAccentBlue,
        accentSoft = OemAccentBlueSoft,
        accentContainer = OemAccentBlueContainer,
        onAccent = OemNavyDeep,
        buttonSurface = OemPanelElevated,
        onButtonSurface = OemPureWhite,
        notificationPanelBg = Color(0xFF140C38),
        notificationCardBg = Color(0xFF1C134B),
        notificationTextPrimary = OemPureWhite,
        notificationTextSecondary = OemMutedIce,
        borderSubtle = OemBorderSubtle,
        dividerMuted = OemDividerMuted,
        dividerGlowCenter = OemDividerGlowCenter,
        sliderTrackBg = OemSliderTrackBg,
        sliderInactive = OemSliderInactive,
        statusGreen = OemStatusGreen,
        warningAmber = OemWarningAmber,
        errorCoral = OemErrorCoral,
        decorativePrimary = OemAccentBlue,
        decorativeSecondary = OemAccentBlueSoft,
        ambientTintOverlay = Color.Transparent
    )

    private fun graphiteBlackPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.GRAPHITE_BLACK,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFF111317),
        backgroundBottom = Color(0xFF0A0C0F),
        panelTop = Color(0xFF1D2027),
        panelMid = Color(0xFF181B21),
        panelBottom = Color(0xFF14171C),
        panelElevated = Color(0xFF262B34),
        albumPlaceholderBg = Color(0xFF20242C),
        bottomBarSurface = Color(0xFF0E1014),
        textPrimary = Color(0xFFF5F7FA),
        textSecondary = Color(0xFFA8B0BC),
        iconPrimary = Color(0xFFF5F7FA),
        iconSubtle = Color(0xFFD0D6E0),
        accent = Color(0xFFB8C4D4),
        accentSoft = Color(0xFFD6DFEB),
        accentContainer = Color(0xFF2E3542),
        onAccent = Color(0xFF0D1014),
        buttonSurface = Color(0xFF272C36),
        onButtonSurface = Color(0xFFF5F7FA),
        notificationPanelBg = Color(0xFF15181E),
        notificationCardBg = Color(0xFF20252E),
        notificationTextPrimary = Color(0xFFF5F7FA),
        notificationTextSecondary = Color(0xFFA8B0BC),
        borderSubtle = Color(0x24FFFFFF),
        dividerMuted = Color(0x30B8C4D4),
        dividerGlowCenter = Color(0x55D6DFEB),
        sliderTrackBg = Color(0xFF090B0E),
        sliderInactive = Color(0x45A8B0BC),
        statusGreen = Color(0xFF4CD97B),
        warningAmber = Color(0xFFFFB74D),
        errorCoral = Color(0xFFFF6B6B),
        decorativePrimary = Color(0xFFB8C4D4),
        decorativeSecondary = Color(0xFF64748B),
        ambientTintOverlay = Color(0x26080A0D)
    )

    private fun midnightBluePalette() = AutoDeckPalette(
        id = AutoDeckThemeId.MIDNIGHT_BLUE,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFF071329),
        backgroundBottom = Color(0xFF040B1A),
        panelTop = Color(0xFF102447),
        panelMid = Color(0xFF0D1E3D),
        panelBottom = Color(0xFF0A1832),
        panelElevated = Color(0xFF17315E),
        albumPlaceholderBg = Color(0xFF12284E),
        bottomBarSurface = Color(0xFF061022),
        textPrimary = Color(0xFFF4F8FF),
        textSecondary = Color(0xFF9FB8DB),
        iconPrimary = Color(0xFFF4F8FF),
        iconSubtle = Color(0xFFCDE0F8),
        accent = Color(0xFF5EB5FF),
        accentSoft = Color(0xFF9AD2FF),
        accentContainer = Color(0xFF1A3B6E),
        onAccent = Color(0xFF041024),
        buttonSurface = Color(0xFF17325E),
        onButtonSurface = Color(0xFFF4F8FF),
        notificationPanelBg = Color(0xFF0B1A36),
        notificationCardBg = Color(0xFF13294F),
        notificationTextPrimary = Color(0xFFF4F8FF),
        notificationTextSecondary = Color(0xFF9FB8DB),
        borderSubtle = Color(0x26A8D1FF),
        dividerMuted = Color(0x345EB5FF),
        dividerGlowCenter = Color(0x609AD2FF),
        sliderTrackBg = Color(0xFF040915),
        sliderInactive = Color(0x409FB8DB),
        statusGreen = Color(0xFF4CD97B),
        warningAmber = Color(0xFFFFB74D),
        errorCoral = Color(0xFFFF6B6B),
        decorativePrimary = Color(0xFF5EB5FF),
        decorativeSecondary = Color(0xFF9AD2FF),
        ambientTintOverlay = Color(0x26061A3D)
    )

    private fun burgundyPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.BURGUNDY,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFF1F0912),
        backgroundBottom = Color(0xFF14050B),
        panelTop = Color(0xFF351120),
        panelMid = Color(0xFF2C0E1B),
        panelBottom = Color(0xFF230A15),
        panelElevated = Color(0xFF46182C),
        albumPlaceholderBg = Color(0xFF3A1324),
        bottomBarSurface = Color(0xFF19070E),
        textPrimary = Color(0xFFFFF5F8),
        textSecondary = Color(0xFFD4AAB9),
        iconPrimary = Color(0xFFFFF5F8),
        iconSubtle = Color(0xFFECD0DA),
        accent = Color(0xFFE691AC),
        accentSoft = Color(0xFFF4BACD),
        accentContainer = Color(0xFF5A1E37),
        onAccent = Color(0xFF1E0811),
        buttonSurface = Color(0xFF47192D),
        onButtonSurface = Color(0xFFFFF5F8),
        notificationPanelBg = Color(0xFF280C18),
        notificationCardBg = Color(0xFF3B1324),
        notificationTextPrimary = Color(0xFFFFF5F8),
        notificationTextSecondary = Color(0xFFD4AAB9),
        borderSubtle = Color(0x28FFD0E0),
        dividerMuted = Color(0x38E691AC),
        dividerGlowCenter = Color(0x60F4BACD),
        sliderTrackBg = Color(0xFF120409),
        sliderInactive = Color(0x45D4AAB9),
        statusGreen = Color(0xFF5CE08B),
        warningAmber = Color(0xFFFFBF66),
        errorCoral = Color(0xFFFF7A7A),
        decorativePrimary = Color(0xFFE691AC),
        decorativeSecondary = Color(0xFFD9A66C),
        ambientTintOverlay = Color(0x282A0816)
    )

    /**
     * Warm, refined automotive beige cabin theme with high-contrast dark espresso typography.
     */
    private fun beigePalette() = AutoDeckPalette(
        id = AutoDeckThemeId.BEIGE,
        isLightTheme = true,
        decorativeStyle = ThemeDecorativeStyle.NONE,
        backgroundTop = Color(0xFFEDE2D1),
        backgroundBottom = Color(0xFFE1D2BC),
        panelTop = Color(0xFFFAF5EC),
        panelMid = Color(0xFFF5EDE0),
        panelBottom = Color(0xFFECE0CE),
        panelElevated = Color(0xFFE3D3BC),
        albumPlaceholderBg = Color(0xFFE6D8C4),
        bottomBarSurface = Color(0xFFE4D6C1),
        textPrimary = Color(0xFF2A1F16),
        textSecondary = Color(0xFF635140),
        iconPrimary = Color(0xFF33251B),
        iconSubtle = Color(0xFF564435),
        accent = Color(0xFF9C6635),
        accentSoft = Color(0xFFB77E49),
        accentContainer = Color(0xFFDEC8AB),
        onAccent = Color(0xFFFFFAF3),
        buttonSurface = Color(0xFFE2D2BA),
        onButtonSurface = Color(0xFF2A1F16),
        notificationPanelBg = Color(0xFFF4EBDD),
        notificationCardBg = Color(0xFFFFFAF2),
        notificationTextPrimary = Color(0xFF2A1F16),
        notificationTextSecondary = Color(0xFF635140),
        borderSubtle = Color(0x3370563B),
        dividerMuted = Color(0x449C6635),
        dividerGlowCenter = Color(0x709C6635),
        sliderTrackBg = Color(0xFFCBB89D),
        sliderInactive = Color(0x55755E48),
        statusGreen = Color(0xFF1F7A46),
        warningAmber = Color(0xFFB26208),
        errorCoral = Color(0xFFC43B3B),
        decorativePrimary = Color(0xFF9C6635),
        decorativeSecondary = Color(0xFFC59B6D),
        ambientTintOverlay = Color(0x243B2B1C)
    )

    private fun diwaliPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.DIWALI,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.DIWALI_LIGHTS,
        backgroundTop = Color(0xFF1B0C22),
        backgroundBottom = Color(0xFF100616),
        panelTop = Color(0xFF2E1538),
        panelMid = Color(0xFF25102E),
        panelBottom = Color(0xFF1D0C24),
        panelElevated = Color(0xFF3D1D49),
        albumPlaceholderBg = Color(0xFF32163D),
        bottomBarSurface = Color(0xFF16091C),
        textPrimary = Color(0xFFFFF8EC),
        textSecondary = Color(0xFFD9C0A3),
        iconPrimary = Color(0xFFFFF2D6),
        iconSubtle = Color(0xFFF2D6A2),
        accent = Color(0xFFF6B93B),
        accentSoft = Color(0xFFFFDA79),
        accentContainer = Color(0xFF4F2B1A),
        onAccent = Color(0xFF1F1006),
        buttonSurface = Color(0xFF3E1E4A),
        onButtonSurface = Color(0xFFFFF5E1),
        notificationPanelBg = Color(0xFF230F2B),
        notificationCardBg = Color(0xFF34183F),
        notificationTextPrimary = Color(0xFFFFF8EC),
        notificationTextSecondary = Color(0xFFD9C0A3),
        borderSubtle = Color(0x36F6B93B),
        dividerMuted = Color(0x45F6B93B),
        dividerGlowCenter = Color(0x88FFDA79),
        sliderTrackBg = Color(0xFF110614),
        sliderInactive = Color(0x48D9C0A3),
        statusGreen = Color(0xFF56DF87),
        warningAmber = Color(0xFFFFC145),
        errorCoral = Color(0xFFFF6E6E),
        decorativePrimary = Color(0xFFF6B93B),
        decorativeSecondary = Color(0xFFFF7F50),
        ambientTintOverlay = Color(0x263B1908)
    )

    private fun christmasPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.CHRISTMAS,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.CHRISTMAS_FESTIVE,
        backgroundTop = Color(0xFF0A2018),
        backgroundBottom = Color(0xFF06140F),
        panelTop = Color(0xFF143528),
        panelMid = Color(0xFF102B20),
        panelBottom = Color(0xFF0C221A),
        panelElevated = Color(0xFF1D4636),
        albumPlaceholderBg = Color(0xFF163A2C),
        bottomBarSurface = Color(0xFF081A13),
        textPrimary = Color(0xFFF7FBF8),
        textSecondary = Color(0xFFB5D1C4),
        iconPrimary = Color(0xFFFFFAF0),
        iconSubtle = Color(0xFFEAD9A8),
        accent = Color(0xFFE04848),
        accentSoft = Color(0xFFE8C15A),
        accentContainer = Color(0xFF4A181C),
        onAccent = Color(0xFFFFFFFF),
        buttonSurface = Color(0xFF1D4435),
        onButtonSurface = Color(0xFFF7FBF8),
        notificationPanelBg = Color(0xFF0D261D),
        notificationCardBg = Color(0xFF173A2D),
        notificationTextPrimary = Color(0xFFF7FBF8),
        notificationTextSecondary = Color(0xFFB5D1C4),
        borderSubtle = Color(0x32E8C15A),
        dividerMuted = Color(0x42E8C15A),
        dividerGlowCenter = Color(0x7AE04848),
        sliderTrackBg = Color(0xFF05110C),
        sliderInactive = Color(0x44B5D1C4),
        statusGreen = Color(0xFF52E08A),
        warningAmber = Color(0xFFE8C15A),
        errorCoral = Color(0xFFFF6B6B),
        decorativePrimary = Color(0xFFE8C15A),
        decorativeSecondary = Color(0xFFE04848),
        ambientTintOverlay = Color(0x2407261A)
    )

    private fun halloweenPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.HALLOWEEN,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.HALLOWEEN_NIGHT,
        backgroundTop = Color(0xFF140A1D),
        backgroundBottom = Color(0xFF0B0510),
        panelTop = Color(0xFF241333),
        panelMid = Color(0xFF1D0F2A),
        panelBottom = Color(0xFF170B22),
        panelElevated = Color(0xFF301B44),
        albumPlaceholderBg = Color(0xFF281539),
        bottomBarSurface = Color(0xFF100718),
        textPrimary = Color(0xFFFFF6EE),
        textSecondary = Color(0xFFCBB7D9),
        iconPrimary = Color(0xFFFFF2E6),
        iconSubtle = Color(0xFFE5C8B0),
        accent = Color(0xFFFF832B),
        accentSoft = Color(0xFFFFAB66),
        accentContainer = Color(0xFF4D2411),
        onAccent = Color(0xFF1A0A03),
        buttonSurface = Color(0xFF311B45),
        onButtonSurface = Color(0xFFFFF6EE),
        notificationPanelBg = Color(0xFF1B0E27),
        notificationCardBg = Color(0xFF29163B),
        notificationTextPrimary = Color(0xFFFFF6EE),
        notificationTextSecondary = Color(0xFFCBB7D9),
        borderSubtle = Color(0x33FF832B),
        dividerMuted = Color(0x44FF832B),
        dividerGlowCenter = Color(0x78FFAB66),
        sliderTrackBg = Color(0xFF09040E),
        sliderInactive = Color(0x45CBB7D9),
        statusGreen = Color(0xFF56DF87),
        warningAmber = Color(0xFFFFB74D),
        errorCoral = Color(0xFFFF6B6B),
        decorativePrimary = Color(0xFFFF832B),
        decorativeSecondary = Color(0xFFB388FF),
        ambientTintOverlay = Color(0x26210D2E)
    )

    private fun spiderManPalette() = AutoDeckPalette(
        id = AutoDeckThemeId.SPIDER_MAN,
        isLightTheme = false,
        decorativeStyle = ThemeDecorativeStyle.SPIDER_WEB,
        backgroundTop = Color(0xFF0A142D),
        backgroundBottom = Color(0xFF060C1D),
        panelTop = Color(0xFF13244C),
        panelMid = Color(0xFF0F1D3F),
        panelBottom = Color(0xFF0C1733),
        panelElevated = Color(0xFF1A2F61),
        albumPlaceholderBg = Color(0xFF152752),
        bottomBarSurface = Color(0xFF081024),
        textPrimary = Color(0xFFF6F9FF),
        textSecondary = Color(0xFFA7BFE3),
        iconPrimary = Color(0xFFF6F9FF),
        iconSubtle = Color(0xFFD2E1FA),
        accent = Color(0xFFE63038),
        accentSoft = Color(0xFF52A1FF),
        accentContainer = Color(0xFF4A131F),
        onAccent = Color(0xFFFFFFFF),
        buttonSurface = Color(0xFF1B3166),
        onButtonSurface = Color(0xFFF6F9FF),
        notificationPanelBg = Color(0xFF0D1A38),
        notificationCardBg = Color(0xFF152852),
        notificationTextPrimary = Color(0xFFF6F9FF),
        notificationTextSecondary = Color(0xFFA7BFE3),
        borderSubtle = Color(0x3052A1FF),
        dividerMuted = Color(0x42E63038),
        dividerGlowCenter = Color(0x7852A1FF),
        sliderTrackBg = Color(0xFF050A17),
        sliderInactive = Color(0x44A7BFE3),
        statusGreen = Color(0xFF4CD97B),
        warningAmber = Color(0xFFFFB74D),
        errorCoral = Color(0xFFFF5E65),
        decorativePrimary = Color(0xFFE63038),
        decorativeSecondary = Color(0xFF52A1FF),
        ambientTintOverlay = Color(0x280D1B3E)
    )

    /**
     * Resolves a user's custom 7-color configuration into a cohesive automotive palette
     * while enforcing readable text/icon contrast so screens never become illegible.
     */
    fun buildCustomPalette(custom: CustomThemeColors): AutoDeckPalette {
        val bg = custom.backgroundColor
        val card = custom.cardColor
        val accent = custom.accentColor
        val button = custom.buttonColor
        val rawText = custom.textColor
        val rawIcon = custom.iconColor
        val notifBg = custom.notificationPanelColor

        val isLight = relativeLuminance(bg) > 0.45f
        val safeText = ensureReadableForeground(rawText, card, minRatio = 4.2f)
        val safeSecondary = blendColors(safeText, card, 0.34f)
        val safeIcon = ensureReadableForeground(rawIcon, card, minRatio = 3.5f)
        val safeOnAccent = bestOnColor(accent)
        val safeOnButton = ensureReadableForeground(safeText, button, minRatio = 4.2f)
        val safeNotifText = ensureReadableForeground(rawText, notifBg, minRatio = 4.2f)
        val safeNotifSecondary = blendColors(safeNotifText, notifBg, 0.34f)

        val bgBottom = if (isLight) darken(bg, 0.08f) else darken(bg, 0.22f)
        val panelTop = if (isLight) lighten(card, 0.05f) else lighten(card, 0.06f)
        val panelBottom = darken(card, 0.08f)
        val panelElevated = if (isLight) darken(card, 0.06f) else lighten(card, 0.12f)
        val notifCard = if (relativeLuminance(notifBg) > 0.45f) {
            lighten(notifBg, 0.08f)
        } else {
            lighten(notifBg, 0.08f)
        }
        val borderColor = if (isLight) {
            Color(0x30000000)
        } else {
            Color(0x26FFFFFF)
        }

        return AutoDeckPalette(
            id = AutoDeckThemeId.CUSTOM,
            isLightTheme = isLight,
            decorativeStyle = ThemeDecorativeStyle.NONE,
            backgroundTop = bg,
            backgroundBottom = bgBottom,
            panelTop = panelTop,
            panelMid = card,
            panelBottom = panelBottom,
            panelElevated = panelElevated,
            albumPlaceholderBg = blendColors(card, button, 0.5f),
            bottomBarSurface = bgBottom,
            textPrimary = safeText,
            textSecondary = safeSecondary,
            iconPrimary = safeIcon,
            iconSubtle = blendColors(safeIcon, card, 0.24f),
            accent = accent,
            accentSoft = lighten(accent, 0.18f),
            accentContainer = blendColors(accent, card, 0.72f),
            onAccent = safeOnAccent,
            buttonSurface = button,
            onButtonSurface = safeOnButton,
            notificationPanelBg = notifBg,
            notificationCardBg = notifCard,
            notificationTextPrimary = safeNotifText,
            notificationTextSecondary = safeNotifSecondary,
            borderSubtle = borderColor,
            dividerMuted = accent.copy(alpha = 0.26f),
            dividerGlowCenter = accent.copy(alpha = 0.52f),
            sliderTrackBg = if (isLight) darken(bg, 0.18f) else darken(bg, 0.45f),
            sliderInactive = safeSecondary.copy(alpha = 0.35f),
            statusGreen = if (isLight) Color(0xFF1F7A46) else Color(0xFF4CD97B),
            warningAmber = if (isLight) Color(0xFFB26208) else Color(0xFFFFB74D),
            errorCoral = if (isLight) Color(0xFFC43B3B) else Color(0xFFFF6B6B),
            decorativePrimary = accent,
            decorativeSecondary = lighten(accent, 0.18f),
            ambientTintOverlay = bg.copy(alpha = 0.22f)
        )
    }

    /**
     * WCAG relative luminance in [0, 1]. Pure math — safe on both Android and JVM unit tests.
     */
    fun relativeLuminance(color: Color): Float {
        fun linearize(channel: Float): Float =
            if (channel <= 0.03928f) channel / 12.92f
            else Math.pow(((channel + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        val r = linearize(color.red)
        val g = linearize(color.green)
        val b = linearize(color.blue)
        return (0.2126f * r) + (0.7152f * g) + (0.0722f * b)
    }

    /**
     * WCAG 2.1 contrast ratio in [1.0, 21.0].
     */
    fun contrastRatio(first: Color, second: Color): Float {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    fun bestOnColor(background: Color): Color {
        val white = Color(0xFFFFFFFF)
        val dark = Color(0xFF141218)
        return if (contrastRatio(white, background) >= contrastRatio(dark, background)) white else dark
    }

    fun ensureReadableForeground(
        preferred: Color,
        background: Color,
        minRatio: Float = 4.5f
    ): Color {
        if (contrastRatio(preferred, background) >= minRatio) {
            return preferred
        }
        val target = bestOnColor(background)
        // Blend preferred toward the best high-contrast pole until contrast meets minRatio
        for (step in 1..10) {
            val candidate = blendColors(preferred, target, step / 10f)
            if (contrastRatio(candidate, background) >= minRatio) {
                return candidate
            }
        }
        return target
    }

    fun blendColors(from: Color, to: Color, fraction: Float): Color {
        val f = fraction.coerceIn(0f, 1f)
        return Color(
            red = from.red + (to.red - from.red) * f,
            green = from.green + (to.green - from.green) * f,
            blue = from.blue + (to.blue - from.blue) * f,
            alpha = from.alpha + (to.alpha - from.alpha) * f
        )
    }

    fun lighten(color: Color, amount: Float): Color = blendColors(color, Color.White, amount)

    fun darken(color: Color, amount: Float): Color = blendColors(color, Color.Black, amount)

    /**
     * Produces a high-contrast fixed copy of [CustomThemeColors] if user text/icon contrast is weak.
     */
    fun autoFixCustomContrast(custom: CustomThemeColors): CustomThemeColors {
        val fixedText = ensureReadableForeground(custom.textColor, custom.cardColor, 5.0f)
        val fixedIcon = ensureReadableForeground(custom.iconColor, custom.cardColor, 4.5f)
        val fixedAccent = ensureReadableForeground(custom.accentColor, custom.cardColor, 3.2f)
        return custom.copy(
            textArgb = fixedText.toArgb().toLong() and 0xFFFFFFFFL,
            iconArgb = fixedIcon.toArgb().toLong() and 0xFFFFFFFFL,
            accentArgb = fixedAccent.toArgb().toLong() and 0xFFFFFFFFL
        )
    }
}
