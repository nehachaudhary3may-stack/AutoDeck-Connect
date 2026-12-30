package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.theme.AmbientAccentOption
import com.example.ui.theme.AmbientAppearanceMode
import com.example.ui.theme.AmbientBackgroundStyle
import com.example.ui.theme.AmbientEffectType
import com.example.ui.theme.AmbientPreset
import com.example.ui.theme.AmbientThemeStudioCodec
import com.example.ui.theme.AmbientThemeStudioConfig
import com.example.ui.theme.AmbientThemeStudioDefaults
import com.example.ui.theme.AmbientThemeStudioEngine
import com.example.ui.theme.AmbientThemeStudioScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class AmbientThemeStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun codecRoundTripsConfigAndCustomPresetsAndSanitizesBadValues() {
        val customPreset = AmbientPreset(
            id = "custom_highway_teal",
            name = "   Highway Teal With Extra Characters Beyond Thirty Six Limit   ",
            isBuiltIn = false,
            themeId = AutoDeckThemeId.MIDNIGHT_BLUE,
            appearanceMode = AmbientAppearanceMode.NIGHT,
            backgroundStyle = AmbientBackgroundStyle.AURORA_BANDS,
            accentOption = AmbientAccentOption.EMERALD_TEAL,
            effectType = AmbientEffectType.DRIFTING_ORBS,
            effectIntensityPercent = 180,
            animationsEnabled = true,
            glowSpeedPercent = 5
        )
        val original = AmbientThemeStudioConfig(
            activeBackgroundStyle = AmbientBackgroundStyle.HORIZON_GLOW,
            activeAccentOption = AmbientAccentOption.ICE_CYAN,
            activeEffectType = AmbientEffectType.EDGE_STRIP,
            effectIntensityPercent = 200,
            animationsEnabled = false,
            glowSpeedPercent = 500,
            preferredAppearance = AmbientAppearanceMode.DAY,
            dayThemeId = AutoDeckThemeId.BEIGE,
            nightThemeId = AutoDeckThemeId.GRAPHITE_BLACK,
            customPresets = listOf(customPreset),
            activePresetId = "custom_highway_teal"
        )

        val encoded = AmbientThemeStudioCodec.encode(original)
        val decoded = AmbientThemeStudioCodec.decode(encoded)

        assertEquals(AmbientBackgroundStyle.HORIZON_GLOW, decoded.activeBackgroundStyle)
        assertEquals(AmbientAccentOption.ICE_CYAN, decoded.activeAccentOption)
        assertEquals(AmbientEffectType.EDGE_STRIP, decoded.activeEffectType)
        assertEquals(100, decoded.effectIntensityPercent)
        assertFalse(decoded.animationsEnabled)
        assertEquals(150, decoded.glowSpeedPercent)
        assertEquals(AmbientAppearanceMode.DAY, decoded.preferredAppearance)
        assertEquals(AutoDeckThemeId.BEIGE, decoded.dayThemeId)
        assertEquals(AutoDeckThemeId.GRAPHITE_BLACK, decoded.nightThemeId)
        assertEquals("custom_highway_teal", decoded.activePresetId)

        assertEquals(1, decoded.customPresets.size)
        val decodedPreset = decoded.customPresets.first()
        assertEquals("custom_highway_teal", decodedPreset.id)
        assertEquals(36, decodedPreset.name.length)
        assertEquals(100, decodedPreset.effectIntensityPercent)
        assertEquals(25, decodedPreset.glowSpeedPercent)
        assertEquals(AmbientBackgroundStyle.AURORA_BANDS, decodedPreset.backgroundStyle)
        assertEquals(AmbientAccentOption.EMERALD_TEAL, decodedPreset.accentOption)
        assertEquals(AmbientEffectType.DRIFTING_ORBS, decodedPreset.effectType)
        assertFalse(decodedPreset.isBuiltIn)

        // Corrupt JSON gracefully returns default config
        val fallback = AmbientThemeStudioCodec.decode("{invalid-json")
        assertEquals(AmbientThemeStudioConfig(), fallback)
        assertNull(fallback.activePresetId)
    }

    @Test
    fun engineResolvesAccentOverridesAndLeavesFollowThemeUnchanged() {
        val customColors = CustomThemeColors()
        val darkBase = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.OBSIDIAN_COBALT, customColors)
        val lightBase = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.WHITE_MODE, customColors)

        // FOLLOW_THEME leaves base palette untouched
        val darkUnchanged = AmbientThemeStudioEngine.resolveEffectivePalette(
            darkBase,
            AmbientThemeStudioConfig(activeAccentOption = AmbientAccentOption.FOLLOW_THEME)
        )
        assertEquals(darkBase, darkUnchanged)

        val lightUnchanged = AmbientThemeStudioEngine.resolveEffectivePalette(
            lightBase,
            AmbientThemeStudioConfig(activeAccentOption = AmbientAccentOption.FOLLOW_THEME)
        )
        assertEquals(lightBase, lightUnchanged)

        // Custom accent overrides accent, accentSoft, accentContainer on dark and light themes
        val goldConfig = AmbientThemeStudioConfig(activeAccentOption = AmbientAccentOption.CHAMPAGNE_GOLD)
        val darkGold = AmbientThemeStudioEngine.resolveEffectivePalette(darkBase, goldConfig)
        assertNotEquals(darkBase.accent, darkGold.accent)
        assertNotEquals(darkBase.accentSoft, darkGold.accentSoft)
        assertNotEquals(darkBase.accentContainer, darkGold.accentContainer)
        assertEquals(AmbientAccentOption.CHAMPAGNE_GOLD.swatchColor, darkGold.accent)

        val lightGold = AmbientThemeStudioEngine.resolveEffectivePalette(lightBase, goldConfig)
        assertEquals(AmbientAccentOption.CHAMPAGNE_GOLD.swatchColor, lightGold.accent)
        assertNotEquals(lightBase.accentContainer, lightGold.accentContainer)
        assertEquals(0.14f, lightGold.accentContainer.alpha, 0.01f)
    }

    @Test
    fun builtInPresetsAndApplyPresetUpdateAllStudioFields() {
        val presets = AmbientThemeStudioDefaults.builtInPresets
        assertEquals(4, presets.size)
        assertTrue(presets.all { it.isBuiltIn })

        val execPreset = presets.first { it.id == "builtin_executive_midnight" }
        val dayPreset = presets.first { it.id == "builtin_daylight_cabin" }

        val appliedNight = AmbientThemeStudioConfig().applyPreset(execPreset)
        assertEquals(AmbientAppearanceMode.NIGHT, appliedNight.preferredAppearance)
        assertEquals(AutoDeckThemeId.MIDNIGHT_BLUE, appliedNight.nightThemeId)
        assertEquals(AmbientBackgroundStyle.RADIAL_HALO, appliedNight.activeBackgroundStyle)
        assertEquals(AmbientAccentOption.CHAMPAGNE_GOLD, appliedNight.activeAccentOption)
        assertEquals(AmbientEffectType.BREATHING_GLOW, appliedNight.activeEffectType)
        assertEquals(execPreset.id, appliedNight.activePresetId)

        val appliedDay = appliedNight.applyPreset(dayPreset)
        assertEquals(AmbientAppearanceMode.DAY, appliedDay.preferredAppearance)
        assertEquals(AutoDeckThemeId.WHITE_MODE, appliedDay.dayThemeId)
        // Night theme slot preserved when applying a Day preset
        assertEquals(AutoDeckThemeId.MIDNIGHT_BLUE, appliedDay.nightThemeId)
        assertEquals(dayPreset.id, appliedDay.activePresetId)
    }

    @Test
    fun studioScreenHandlesPreviewCustomizationSavePresetApplyPresetAndRestore() {
        var appliedConfig: AmbientThemeStudioConfig? = null
        var appliedThemeId: AutoDeckThemeId? = null
        var savedPreset: AmbientPreset? = null
        var appliedPreset: AmbientPreset? = null
        var restoredDefaults = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                AmbientThemeStudioScreen(
                    currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                    customThemeColors = CustomThemeColors(),
                    studioConfig = AmbientThemeStudioConfig(),
                    formattedTime = "10:24",
                    onApplyConfig = { cfg, themeId ->
                        appliedConfig = cfg
                        appliedThemeId = themeId
                    },
                    onSaveCustomPreset = { preset -> savedPreset = preset },
                    onDeleteCustomPreset = {},
                    onApplyPreset = { preset -> appliedPreset = preset },
                    onRestoreDefaults = { restoredDefaults = true },
                    onBack = {}
                )
            }
        }

        // Live preview and Day/Night toggle
        composeTestRule.onNodeWithTag("ambient_studio_live_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_preview_day_button").performClick()
        composeTestRule.onNodeWithTag("ambient_preview_night_button").performClick()

        // Customize background, accent, effect, animations switch, then Apply
        composeTestRule.onNodeWithTag("ambient_bg_horizon_glow").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ambient_accent_ice_cyan").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ambient_effect_edge_strip").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ambient_animations_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ambient_studio_apply_button").performClick()

        assertNotNull(appliedConfig)
        assertEquals(AmbientBackgroundStyle.HORIZON_GLOW, appliedConfig?.activeBackgroundStyle)
        assertEquals(AmbientAccentOption.ICE_CYAN, appliedConfig?.activeAccentOption)
        assertEquals(AmbientEffectType.EDGE_STRIP, appliedConfig?.activeEffectType)
        assertEquals(false, appliedConfig?.animationsEnabled)
        assertEquals(AutoDeckThemeId.OBSIDIAN_COBALT, appliedThemeId)

        // Save custom preset via dialog
        composeTestRule.onNodeWithTag("ambient_save_preset_button").performClick()
        composeTestRule.onNodeWithTag("ambient_save_preset_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_preset_name_input").performTextClearance()
        composeTestRule.onNodeWithTag("ambient_preset_name_input").performTextInput("My Night Drive")
        composeTestRule.onNodeWithTag("ambient_preset_save_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(savedPreset)
        assertEquals("My Night Drive", savedPreset?.name)
        assertEquals(AmbientBackgroundStyle.HORIZON_GLOW, savedPreset?.backgroundStyle)
        assertEquals(AmbientAccentOption.ICE_CYAN, savedPreset?.accentOption)
        assertEquals(AmbientEffectType.EDGE_STRIP, savedPreset?.effectType)

        // Apply built-in preset (scroll outer vertical controls pane first, then inner horizontal row)
        composeTestRule.onNodeWithTag("ambient_animations_switch").performTouchInput {
            swipeUp(startY = bottom, endY = top - 600f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ambient_preset_builtin_executive_midnight")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals("builtin_executive_midnight", appliedPreset?.id)

        // Restore defaults confirmation dialog
        composeTestRule.onNodeWithTag("ambient_studio_restore_button").performClick()
        composeTestRule.onNodeWithTag("ambient_restore_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_restore_confirm_button").performClick()
        assertTrue(restoredDefaults)
    }

    @Test
    fun quickSettingsShowsAmbientThemeStudioTile() {
        var openedAmbient = false
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(),
                    volumeState = VolumeUiState(),
                    brightnessState = BrightnessUiState(percent = 70, canWriteSystemSettings = true),
                    currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                    onDismiss = {},
                    onToggleDayNightTheme = {},
                    onSelectObsidianTheme = {},
                    onBrightnessChange = {},
                    onRequestWriteSettings = {},
                    onToggleWifi = {},
                    onOpenBluetooth = {},
                    onOpenHotspot = {},
                    onToggleMute = {},
                    onOpenInstalledApps = {},
                    onOpenWidgets = {},
                    onTriggerVoice = {},
                    onOpenScreensaver = {},
                    onOpenAutoDeckSettings = {},
                    onOpenAndroidSettings = {},
                    onOpenSplitScreen = {},
                    onOpenWidgetStudio = {},
                    onOpenDrivingModes = {},
                    activeDrivingModeLabel = "Normal",
                    onOpenJourneyJournal = {},
                    onOpenAmbientStudio = { openedAmbient = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_ambient_studio_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedAmbient)
    }
}
