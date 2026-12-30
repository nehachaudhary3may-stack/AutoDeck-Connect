package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

val LocalAutoDeckTheme = staticCompositionLocalOf {
    AutoDeckThemeEngine.defaultPalette()
}

val LocalAutoDeckIconStyle = staticCompositionLocalOf {
    AutoDeckIconStyle.ORIGINAL
}

val LocalAutoDeckIconPackConfig = staticCompositionLocalOf {
    AutoDeckIconPackConfig()
}

data class AutoDeckWallpaperConfig(
    val filePath: String = "",
    val dimPercent: Int = 55,
    val slotConfig: com.example.wallpaper.WallpaperSlotConfig =
        com.example.wallpaper.WallpaperSlotConfig(),
    val applyToCurrentScreen: Boolean = true
)

val LocalAutoDeckWallpaper = staticCompositionLocalOf {
    AutoDeckWallpaperConfig()
}

val LocalAmbientThemeStudio = staticCompositionLocalOf {
    AmbientThemeStudioConfig()
}

val LocalDisplayCalibrationConfig = staticCompositionLocalOf {
    com.example.display.DisplayCalibrationConfig.DEFAULT
}

private val AutoDeckShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

fun AutoDeckPalette.toMaterialColorScheme(): ColorScheme {
    return if (isLightTheme) {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = textPrimary,
            secondary = accentSoft,
            onSecondary = onAccent,
            secondaryContainer = panelElevated,
            onSecondaryContainer = textPrimary,
            background = backgroundTop,
            onBackground = textPrimary,
            surface = panelMid,
            onSurface = textPrimary,
            surfaceVariant = panelElevated,
            onSurfaceVariant = textSecondary,
            surfaceContainer = panelMid,
            surfaceContainerHigh = panelElevated,
            surfaceContainerLow = bottomBarSurface,
            outline = dividerMuted,
            outlineVariant = borderSubtle,
            error = errorCoral,
            onError = onAccent
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = textPrimary,
            secondary = accentSoft,
            onSecondary = onAccent,
            secondaryContainer = panelElevated,
            onSecondaryContainer = textPrimary,
            background = backgroundTop,
            onBackground = textPrimary,
            surface = panelMid,
            onSurface = textPrimary,
            surfaceVariant = panelElevated,
            onSurfaceVariant = textSecondary,
            surfaceContainer = panelMid,
            surfaceContainerHigh = panelElevated,
            surfaceContainerLow = bottomBarSurface,
            outline = dividerMuted,
            outlineVariant = borderSubtle,
            error = errorCoral,
            onError = onAccent
        )
    }
}

@Composable
private fun rememberAnimatedPalette(
    target: AutoDeckPalette,
    animate: Boolean,
    durationMs: Int
): AutoDeckPalette {
    if (!animate) return target
    val spec = remember(durationMs) {
        tween<Color>(durationMillis = durationMs.coerceIn(150, 1200), easing = FastOutSlowInEasing)
    }
    val backgroundTop by animateColorAsState(target.backgroundTop, spec, label = "bg_top")
    val backgroundBottom by animateColorAsState(target.backgroundBottom, spec, label = "bg_bottom")
    val panelTop by animateColorAsState(target.panelTop, spec, label = "panel_top")
    val panelMid by animateColorAsState(target.panelMid, spec, label = "panel_mid")
    val panelBottom by animateColorAsState(target.panelBottom, spec, label = "panel_bottom")
    val panelElevated by animateColorAsState(target.panelElevated, spec, label = "panel_elevated")
    val albumPlaceholderBg by animateColorAsState(target.albumPlaceholderBg, spec, label = "album_bg")
    val bottomBarSurface by animateColorAsState(target.bottomBarSurface, spec, label = "bottom_bar")
    val textPrimary by animateColorAsState(target.textPrimary, spec, label = "text_primary")
    val textSecondary by animateColorAsState(target.textSecondary, spec, label = "text_secondary")
    val iconPrimary by animateColorAsState(target.iconPrimary, spec, label = "icon_primary")
    val iconSubtle by animateColorAsState(target.iconSubtle, spec, label = "icon_subtle")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val accentSoft by animateColorAsState(target.accentSoft, spec, label = "accent_soft")
    val accentContainer by animateColorAsState(target.accentContainer, spec, label = "accent_container")
    val onAccent by animateColorAsState(target.onAccent, spec, label = "on_accent")
    val buttonSurface by animateColorAsState(target.buttonSurface, spec, label = "button_surface")
    val onButtonSurface by animateColorAsState(target.onButtonSurface, spec, label = "on_button_surface")
    val notificationPanelBg by animateColorAsState(target.notificationPanelBg, spec, label = "notif_panel")
    val notificationCardBg by animateColorAsState(target.notificationCardBg, spec, label = "notif_card")
    val notificationTextPrimary by animateColorAsState(target.notificationTextPrimary, spec, label = "notif_text_p")
    val notificationTextSecondary by animateColorAsState(target.notificationTextSecondary, spec, label = "notif_text_s")
    val borderSubtle by animateColorAsState(target.borderSubtle, spec, label = "border_subtle")
    val dividerMuted by animateColorAsState(target.dividerMuted, spec, label = "divider_muted")
    val dividerGlowCenter by animateColorAsState(target.dividerGlowCenter, spec, label = "divider_glow")
    val sliderTrackBg by animateColorAsState(target.sliderTrackBg, spec, label = "slider_track")
    val sliderInactive by animateColorAsState(target.sliderInactive, spec, label = "slider_inactive")
    val ambientTintOverlay by animateColorAsState(target.ambientTintOverlay, spec, label = "ambient_tint")

    return target.copy(
        backgroundTop = backgroundTop,
        backgroundBottom = backgroundBottom,
        panelTop = panelTop,
        panelMid = panelMid,
        panelBottom = panelBottom,
        panelElevated = panelElevated,
        albumPlaceholderBg = albumPlaceholderBg,
        bottomBarSurface = bottomBarSurface,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        iconPrimary = iconPrimary,
        iconSubtle = iconSubtle,
        accent = accent,
        accentSoft = accentSoft,
        accentContainer = accentContainer,
        onAccent = onAccent,
        buttonSurface = buttonSurface,
        onButtonSurface = onButtonSurface,
        notificationPanelBg = notificationPanelBg,
        notificationCardBg = notificationCardBg,
        notificationTextPrimary = notificationTextPrimary,
        notificationTextSecondary = notificationTextSecondary,
        borderSubtle = borderSubtle,
        dividerMuted = dividerMuted,
        dividerGlowCenter = dividerGlowCenter,
        sliderTrackBg = sliderTrackBg,
        sliderInactive = sliderInactive,
        ambientTintOverlay = ambientTintOverlay
    )
}

@Composable
fun AutoDeckTheme(
    themeId: AutoDeckThemeId = AutoDeckThemeId.ORIGINAL_PURPLE,
    customThemeColors: CustomThemeColors = CustomThemeColors(),
    iconStyle: AutoDeckIconStyle = AutoDeckIconStyle.ORIGINAL,
    iconPackConfig: AutoDeckIconPackConfig = AutoDeckIconPackConfig(style = iconStyle),
    wallpaperConfig: AutoDeckWallpaperConfig = AutoDeckWallpaperConfig(),
    ambientStudioConfig: AmbientThemeStudioConfig = AmbientThemeStudioConfig(),
    displayCalibrationConfig: com.example.display.DisplayCalibrationConfig =
        com.example.display.DisplayCalibrationConfig.DEFAULT,
    animateTransitions: Boolean = ambientStudioConfig.autoDayNightConfig.smoothTransitionEnabled,
    transitionDurationMs: Int = ambientStudioConfig.autoDayNightConfig.transitionDurationMs,
    content: @Composable () -> Unit
) {
    val basePalette = remember(themeId, customThemeColors) {
        AutoDeckThemeEngine.resolvePalette(themeId, customThemeColors)
    }
    val ambientPalette = remember(basePalette, ambientStudioConfig.activeAccentOption) {
        AmbientThemeStudioEngine.resolveEffectivePalette(basePalette, ambientStudioConfig)
    }
    val activeDisplayProfile = remember(displayCalibrationConfig, ambientPalette.isLightTheme) {
        displayCalibrationConfig.resolveActiveProfile(ambientPalette.isLightTheme)
    }
    val targetPalette = remember(ambientPalette, activeDisplayProfile, displayCalibrationConfig.calibrationEnabled) {
        if (displayCalibrationConfig.calibrationEnabled) {
            com.example.display.DisplayCalibrationEngine.calibratePalette(ambientPalette, activeDisplayProfile)
        } else {
            ambientPalette
        }
    }
    val palette = rememberAnimatedPalette(
        target = targetPalette,
        animate = animateTransitions,
        durationMs = transitionDurationMs
    )
    val colorScheme = remember(palette) {
        palette.toMaterialColorScheme()
    }
    val baseDensity = LocalDensity.current
    val calibratedDensity = remember(
        baseDensity.density,
        baseDensity.fontScale,
        activeDisplayProfile.uiScale,
        activeDisplayProfile.textScale,
        displayCalibrationConfig.calibrationEnabled
    ) {
        if (displayCalibrationConfig.calibrationEnabled) {
            Density(
                density = baseDensity.density * activeDisplayProfile.uiScale.coerceIn(0.90f, 1.16f),
                fontScale = baseDensity.fontScale * activeDisplayProfile.textScale.coerceIn(0.85f, 1.30f)
            )
        } else {
            baseDensity
        }
    }
    CompositionLocalProvider(
        LocalAutoDeckTheme provides palette,
        LocalAutoDeckIconStyle provides iconPackConfig.style,
        LocalAutoDeckIconPackConfig provides iconPackConfig,
        LocalAutoDeckWallpaper provides wallpaperConfig,
        LocalAmbientThemeStudio provides ambientStudioConfig,
        LocalDisplayCalibrationConfig provides displayCalibrationConfig,
        LocalDensity provides calibratedDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AutoDeckTypography,
            shapes = AutoDeckShapes,
            content = content
        )
    }
}

@Composable
fun AutoDeckThemePreviewProvider(
    palette: AutoDeckPalette,
    iconStyle: AutoDeckIconStyle = LocalAutoDeckIconStyle.current,
    iconPackConfig: AutoDeckIconPackConfig = LocalAutoDeckIconPackConfig.current.copy(style = iconStyle),
    content: @Composable () -> Unit
) {
    val colorScheme = remember(palette) { palette.toMaterialColorScheme() }
    CompositionLocalProvider(
        LocalAutoDeckTheme provides palette,
        LocalAutoDeckIconStyle provides iconPackConfig.style,
        LocalAutoDeckIconPackConfig provides iconPackConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AutoDeckTypography,
            shapes = AutoDeckShapes,
            content = content
        )
    }
}
