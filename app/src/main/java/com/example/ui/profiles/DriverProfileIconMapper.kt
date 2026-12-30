package com.example.ui.profiles

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.profiles.DriverProfileAccent
import com.example.profiles.DriverProfileIcon
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

object DriverProfileVisuals {

    fun iconVector(icon: DriverProfileIcon, filled: Boolean = false): ImageVector = when (icon) {
        DriverProfileIcon.DRIVER -> AutoDeckKiaNavGlyphs.person(filled = filled)
        DriverProfileIcon.CAR -> AutoDeckKiaVehicleMediaGlyphs.car(filled = filled)
        DriverProfileIcon.STAR -> AutoDeckKiaNavGlyphs.star(filled = filled)
        DriverProfileIcon.COMPASS -> AutoDeckKiaNavGlyphs.compass(filled = filled)
        DriverProfileIcon.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = filled)
        DriverProfileIcon.CLOCK -> AutoDeckKiaVehicleMediaGlyphs.clock(filled = filled)
        DriverProfileIcon.SHIELD -> AutoDeckKiaNavGlyphs.shield(filled = filled)
        DriverProfileIcon.SUN -> AutoDeckKiaVehicleMediaGlyphs.sun(filled = filled)
        DriverProfileIcon.MOON -> AutoDeckKiaVehicleMediaGlyphs.moon(filled = filled)
        DriverProfileIcon.SPARKLES -> AutoDeckKiaNavGlyphs.sparkles()
    }

    @Composable
    fun accentColor(accent: DriverProfileAccent): Color {
        val palette = LocalAutoDeckTheme.current
        return when (accent) {
            DriverProfileAccent.THEME_ACCENT -> palette.accent
            DriverProfileAccent.COBALT -> Color(0xFF3B82F6)
            DriverProfileAccent.EMERALD -> Color(0xFF10B981)
            DriverProfileAccent.AMBER -> Color(0xFFF59E0B)
            DriverProfileAccent.ROSE -> Color(0xFFF43F5E)
            DriverProfileAccent.SLATE -> Color(0xFF94A3B8)
        }
    }
}
