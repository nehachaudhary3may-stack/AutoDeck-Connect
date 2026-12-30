package com.example

import androidx.compose.ui.unit.dp
import com.example.ui.icons.AutoDeckIconPackEngine
import com.example.ui.icons.AutoDeckIconTokens
import com.example.ui.icons.AutoDeckKiaIconLibrary
import com.example.ui.icons.UniversalIconRegistry
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KiaIconSystemTest {

    @Test
    fun allKiaLibraryKeysResolveOnConsistent24GridWithGeometry() {
        assertTrue("Expected non-empty Kia icon library", AutoDeckKiaIconLibrary.allKeys.isNotEmpty())
        assertEquals(45, AutoDeckKiaIconLibrary.allKeys.size)

        AutoDeckKiaIconLibrary.allKeys.forEach { key ->
            listOf(false, true).forEach { filled ->
                val vector = AutoDeckKiaIconLibrary.resolve(key = key, filled = filled)
                assertEquals("defaultWidth mismatch for '$key' (filled=$filled)", 24.dp, vector.defaultWidth)
                assertEquals("defaultHeight mismatch for '$key' (filled=$filled)", 24.dp, vector.defaultHeight)
                assertEquals("viewportWidth mismatch for '$key' (filled=$filled)", 24f, vector.viewportWidth, 0.001f)
                assertEquals("viewportHeight mismatch for '$key' (filled=$filled)", 24f, vector.viewportHeight, 0.001f)
                assertTrue(
                    "Vector name '${vector.name}' for '$key' should start with 'AutoDeckKia.'",
                    vector.name.startsWith("AutoDeckKia.")
                )
                assertTrue(
                    "Vector geometry for '$key' (filled=$filled) must be non-empty",
                    vector.root.size > 0
                )
            }
        }
    }

    @Test
    fun universalIconRegistryDelegatesExclusivelyToKiaIconLibrary() {
        assertTrue(UniversalIconRegistry.allKeys.isNotEmpty())
        UniversalIconRegistry.allKeys.forEach { key ->
            val outline = UniversalIconRegistry.resolve(key = key, filled = false)
            val filled = UniversalIconRegistry.resolve(key = key, filled = true)
            assertTrue(
                "Outline icon for '$key' should come from AutoDeckKiaIconLibrary, got '${outline.name}'",
                outline.name.startsWith("AutoDeckKia.")
            )
            assertTrue(
                "Filled icon for '$key' should come from AutoDeckKiaIconLibrary, got '${filled.name}'",
                filled.name.startsWith("AutoDeckKia.")
            )
        }
    }

    @Test
    fun iconTokensMeetReadableContrastInWhiteAndVioletModes() {
        listOf(AutoDeckThemeId.WHITE_MODE, AutoDeckThemeId.VIOLET_MODE).forEach { themeId ->
            val palette = AutoDeckThemeEngine.resolvePalette(themeId)
            val tokens = AutoDeckIconTokens.resolve(palette)
            val contrast = AutoDeckThemeEngine.contrastRatio(tokens.primaryInk, tokens.containerFill)
            assertTrue(
                "Theme ${themeId.displayName} icon primaryInk/containerFill contrast $contrast must be >= 4.5",
                contrast >= 4.5f
            )
        }
    }

    @Test
    fun iconPackEngineProducesColorFilterForOutlineAndFilledInWhiteAndVioletModes() {
        listOf(AutoDeckThemeId.WHITE_MODE, AutoDeckThemeId.VIOLET_MODE).forEach { themeId ->
            val palette = AutoDeckThemeEngine.resolvePalette(themeId)
            listOf(AutoDeckIconStyle.OUTLINE_MINIMAL, AutoDeckIconStyle.FILLED_SOLID).forEach { style ->
                val spec = AutoDeckIconPackEngine.resolveFrameSpec(
                    iconStyle = style,
                    palette = palette
                )
                assertNotNull(
                    "Expected non-null colorFilter for $style on ${themeId.displayName}",
                    spec.colorFilter
                )
            }
        }
    }
}
