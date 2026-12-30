package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId

/**
 * Resolved monochrome & container tokens for AutoDeck's Kia-inspired geometric icon family.
 * Ensures consistent visual harmony in White Mode (charcoal on white/light grey) and
 * Violet Mode (lavender/soft-violet on deep violet surfaces), plus full compatibility with
 * all existing AutoDeck themes.
 */
data class AutoDeckIconTokens(
    val primaryInk: Color,
    val mutedInk: Color,
    val activeInk: Color,
    val containerFill: Color,
    val activeContainerFill: Color,
    val borderStroke: Color,
    val activeBorderStroke: Color,
    val elevation: Dp,
    val activeElevation: Dp,
    val cornerRadius: Dp
) {
    companion object {
        val SizeSmall: Dp = 18.dp
        val SizeStandard: Dp = 24.dp
        val SizeLarge: Dp = 32.dp
        val SizeHero: Dp = 44.dp

        fun resolve(palette: AutoDeckPalette): AutoDeckIconTokens = when (palette.id) {
            AutoDeckThemeId.WHITE_MODE -> AutoDeckIconTokens(
                primaryInk = palette.iconPrimary,
                mutedInk = palette.iconSubtle,
                activeInk = palette.accent,
                containerFill = palette.panelTop,
                activeContainerFill = palette.accentContainer,
                borderStroke = palette.borderSubtle,
                activeBorderStroke = palette.accent.copy(alpha = 0.55f),
                elevation = 2.dp,
                activeElevation = 4.dp,
                cornerRadius = 13.dp
            )

            AutoDeckThemeId.VIOLET_MODE -> AutoDeckIconTokens(
                primaryInk = palette.iconPrimary,
                mutedInk = palette.iconSubtle,
                activeInk = palette.accentSoft,
                containerFill = palette.panelElevated,
                activeContainerFill = palette.accentContainer,
                borderStroke = palette.borderSubtle,
                activeBorderStroke = palette.accent.copy(alpha = 0.72f),
                elevation = 1.dp,
                activeElevation = 6.dp,
                cornerRadius = 13.dp
            )

            else -> AutoDeckIconTokens(
                primaryInk = palette.iconPrimary,
                mutedInk = palette.iconSubtle,
                activeInk = if (palette.isLightTheme) palette.accent else palette.accentSoft,
                containerFill = if (palette.isLightTheme) {
                    palette.panelTop
                } else {
                    AutoDeckThemeEngine.blendColors(palette.panelElevated, palette.panelMid, 0.35f)
                },
                activeContainerFill = palette.accentContainer,
                borderStroke = palette.borderSubtle,
                activeBorderStroke = palette.accent.copy(alpha = if (palette.isLightTheme) 0.55f else 0.7f),
                elevation = if (palette.isLightTheme) 2.dp else 1.dp,
                activeElevation = 5.dp,
                cornerRadius = 13.dp
            )
        }
    }
}
