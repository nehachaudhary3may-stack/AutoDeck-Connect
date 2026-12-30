package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.connectivity.ConnectivityTransportSummary
import com.example.data.LauncherPreferences
import com.example.menu.ValetModeConfig
import com.example.menu.VehicleShortcutId
import com.example.system.SystemStatusState
import com.example.ui.icons.AutoDeckKiaIconLibrary
import com.example.ui.icons.resolveUniversalInnerIconSize
import com.example.ui.menu.VehicleAndAppsMenuScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Robolectric JVM verification for Vehicle Functions vector icon quality,
 * crisp integer-dp sizing, distinct glyph mapping, and non-clipped Menu card layout
 * at the target 1024x600dp Android 10 automotive head-unit resolution.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
class VehicleFunctionsIconQualityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun allEighteenVehicleFunctionIconsResolveCrisplyOn24Grid() {
        VehicleShortcutId.entries.forEach { shortcut ->
            listOf(false, true).forEach { filled ->
                val vector = AutoDeckKiaIconLibrary.resolve(shortcut.defaultIconKey, filled = filled)
                assertEquals(24.dp, vector.defaultWidth)
                assertEquals(24.dp, vector.defaultHeight)
                assertEquals(24f, vector.viewportWidth, 0.001f)
                assertEquals(24f, vector.viewportHeight, 0.001f)
                assertTrue(
                    "Expected AutoDeckKia prefix for ${shortcut.key}",
                    vector.name.startsWith("AutoDeckKia.")
                )
                assertTrue(
                    "Expected non-empty vector geometry for ${shortcut.key}",
                    vector.root.size > 0
                )
            }
        }
        // Voice Memo (mic) and Creta Voice (waveform) should be visually distinct
        assertNotEquals(
            AutoDeckKiaIconLibrary.resolve("voice_memo", filled = false).name,
            AutoDeckKiaIconLibrary.resolve("creta_voice", filled = false).name
        )
    }

    @Test
    fun innerIconSizesSnapToCrispIntegerDpValues() {
        assertEquals(24.dp, resolveUniversalInnerIconSize(46.dp))
        assertEquals(24.dp, resolveUniversalInnerIconSize(44.dp))
        assertEquals(20.dp, resolveUniversalInnerIconSize(38.dp))
        assertEquals(18.dp, resolveUniversalInnerIconSize(32.dp))
        assertEquals(14.dp, resolveUniversalInnerIconSize(24.dp))
    }

    @Test
    fun vehicleFunctionsRenderWithoutClippingAtHeadUnitResolution1024x600() {
        val prefs = LauncherPreferences(
            valetModeConfig = ValetModeConfig(isEnabled = false)
        )
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    VehicleAndAppsMenuScreen(
                        systemStatus = SystemStatusState(
                            batteryPercent = 85,
                            isWifiConnected = false,
                            isBluetoothConnected = true,
                            isPhoneConnected = true
                        ),
                        connectivitySummary = ConnectivityTransportSummary(),
                        preferences = prefs,
                        installedApps = emptyList(),
                        isLoadingApps = false,
                        onBackToHome = {},
                        onVehicleShortcutClick = {},
                        onAppClick = {},
                        onRefreshApps = {},
                        onAutoDeckSettingsClick = {},
                        onMoveVehicleShortcut = { _, _ -> },
                        onSaveVehicleCustomization = { _, _, _, _, _, _, _ -> },
                        onImportVehicleIcon = { _, _ -> },
                        onMoveInstalledApp = { _, _, _ -> },
                        onToggleFavoriteApp = {},
                        onToggleHideApp = {},
                        onSaveAppCustomization = { _, _, _, _, _ -> },
                        onImportAppIcon = { _, _ -> },
                        onResetMenuToDefault = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("menu_section_vehicle_functions").assertIsDisplayed()

        // Verify all initially visible Vehicle Function cards stay inside 1024x600 root bounds
        val visibleIds = listOf(
            VehicleShortcutId.AUTODECK_MAPS,
            VehicleShortcutId.NAVIGATION,
            VehicleShortcutId.PHONE,
            VehicleShortcutId.PHONE_PROJECTION,
            VehicleShortcutId.VOICE_MEMO,
            VehicleShortcutId.CLIMATE,
            VehicleShortcutId.VALET_MODE,
            VehicleShortcutId.QUIET_MODE,
            VehicleShortcutId.RADIO,
            VehicleShortcutId.MEDIA
        )
        visibleIds.forEach { id ->
            val bounds = composeTestRule
                .onNodeWithTag("vehicle_shortcut_${id.key}")
                .assertIsDisplayed()
                .getBoundsInRoot()
            assertTrue("Left bound clipped for ${id.key}: ${bounds.left}", bounds.left >= 0.dp)
            assertTrue("Right bound clipped for ${id.key}: ${bounds.right}", bounds.right <= 1024.dp)
            assertTrue("Card width too narrow for ${id.key}: ${bounds.right - bounds.left}", (bounds.right - bounds.left) >= 140.dp)
            assertTrue("Card height too small for 44dp icon + text on ${id.key}: ${bounds.bottom - bounds.top}", (bounds.bottom - bounds.top) >= 96.dp)
        }
    }
}
