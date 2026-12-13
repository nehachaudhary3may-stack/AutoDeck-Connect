package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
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
fun AutoDeckTheme(
    themeId: AutoDeckThemeId = AutoDeckThemeId.ORIGINAL_PURPLE,
    customThemeColors: CustomThemeColors = CustomThemeColors(),
    iconStyle: AutoDeckIconStyle = AutoDeckIconStyle.ORIGINAL,
    iconPackConfig: AutoDeckIconPackConfig = AutoDeckIconPackConfig(style = iconStyle),
    content: @Composable () -> Unit
) {
    val palette = remember(themeId, customThemeColors) {
        AutoDeckThemeEngine.resolvePalette(themeId, customThemeColors)
    }
    val colorScheme = remember(palette) {
        palette.toMaterialColorScheme()
    }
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
