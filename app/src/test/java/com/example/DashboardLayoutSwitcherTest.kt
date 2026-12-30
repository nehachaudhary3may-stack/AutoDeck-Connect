package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardLayoutPresetId
import com.example.ui.dashboard.DashboardLayoutPresets
import com.example.ui.dashboard.DashboardLayoutSwitcherScreen
import com.example.ui.dashboard.HomePage1CardId
import com.example.ui.dashboard.HomePage1LayoutCodec
import com.example.ui.dashboard.HomePage1LayoutConfig
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.dashboard.HomePrimaryWidgetSize
import com.example.ui.dashboard.HomeWidgetSettingsDialog
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.widgets.WidgetClockMusicPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class DashboardLayoutSwitcherTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun allPresetsAreDistinctAndAlwaysKeepPrimaryWidgetVisible() {
        val presets = DashboardLayoutPresets.all
        assertEquals(5, presets.size)
        assertEquals(5, presets.map { it.id }.toSet().size)

        val signatures = presets.map { preset ->
            Triple(
                preset.config.cardOrder,
                preset.config.hiddenCards,
                preset.config.primaryWidgetMode to preset.config.primaryWidgetSize
            )
        }.toSet()
        assertEquals(5, signatures.size)

        presets.forEach { preset ->
            assertTrue(
                "Preset ${preset.id} must keep PRIMARY_WIDGET visible",
                HomePage1CardId.PRIMARY_WIDGET in preset.config.visibleCards()
            )
            assertFalse(
                "Preset ${preset.id} must not hide PRIMARY_WIDGET",
                HomePage1CardId.PRIMARY_WIDGET in preset.config.hiddenCards
            )
            assertEquals(preset.id, DashboardLayoutPresets.matchingPresetId(preset.config))
        }
    }

    @Test
    fun codecRoundTripsPresetKeyAndDefaultsLegacyJsonToClassic() {
        val original = DashboardLayoutPresets.all
            .first { it.id == DashboardLayoutPresetId.VEHICLE_FOCUS }
            .config

        val encoded = HomePage1LayoutCodec.encode(original)
        val decoded = HomePage1LayoutCodec.decode(encoded)

        assertEquals(original.cardOrder, decoded.cardOrder)
        assertEquals(original.hiddenCards, decoded.hiddenCards)
        assertEquals(original.primaryWidgetMode, decoded.primaryWidgetMode)
        assertEquals(original.primaryWidgetSize, decoded.primaryWidgetSize)
        assertEquals(DashboardLayoutPresetId.VEHICLE_FOCUS.key, decoded.presetKey)

        // Legacy JSON saved before presetKey existed
        val legacyJson = """
            {"order":["primary_widget","radio","phone","android_auto","apple_carplay"],"hidden":[],"primaryMode":"clock_only","primarySize":"wide"}
        """.trimIndent()
        val decodedLegacy = HomePage1LayoutCodec.decode(legacyJson)
        assertEquals("classic", decodedLegacy.presetKey)
        assertEquals(HomePrimaryWidgetMode.CLOCK_ONLY, decodedLegacy.primaryWidgetMode)
        assertEquals(HomePrimaryWidgetSize.WIDE, decodedLegacy.primaryWidgetSize)
        assertEquals(HomePage1CardId.RADIO, decodedLegacy.cardOrder[1])
    }

    @Test
    fun moveToggleModeSizeAndMatchingPresetHelpersWorkSafely() {
        val classic = HomePage1LayoutConfig()
        assertEquals(DashboardLayoutPresetId.CLASSIC, DashboardLayoutPresets.matchingPresetId(classic))

        // Move Radio left twice (index 3 -> index 1)
        val moved = DashboardLayoutPresets.moveCard(classic, HomePage1CardId.RADIO, -1)
        assertEquals(HomePage1CardId.RADIO, moved.cardOrder[2])
        assertEquals(DashboardLayoutPresetId.CUSTOM, DashboardLayoutPresets.matchingPresetId(moved))
        assertEquals(DashboardLayoutPresetId.CUSTOM.key, moved.presetKey)

        // PRIMARY_WIDGET cannot be hidden even if requested
        val triedHidePrimary = DashboardLayoutPresets.toggleCardVisibility(classic, HomePage1CardId.PRIMARY_WIDGET)
        assertFalse(HomePage1CardId.PRIMARY_WIDGET in triedHidePrimary.hiddenCards)

        // Toggle Android Auto hidden then visible again
        val hidden = DashboardLayoutPresets.toggleCardVisibility(classic, HomePage1CardId.ANDROID_AUTO)
        assertTrue(HomePage1CardId.ANDROID_AUTO in hidden.hiddenCards)
        assertFalse(HomePage1CardId.ANDROID_AUTO in hidden.visibleCards())

        val shownAgain = DashboardLayoutPresets.toggleCardVisibility(hidden, HomePage1CardId.ANDROID_AUTO)
        assertFalse(HomePage1CardId.ANDROID_AUTO in shownAgain.hiddenCards)

        // Changing mode & size updates preset matching
        val compact = DashboardLayoutPresets.setPrimarySize(classic, HomePrimaryWidgetSize.COMPACT)
        assertEquals(DashboardLayoutPresetId.COMPACT_ALL, DashboardLayoutPresets.matchingPresetId(compact))

        val musicWide = DashboardLayoutPresets.setPrimaryMode(
            DashboardLayoutPresets.setPrimarySize(classic, HomePrimaryWidgetSize.WIDE),
            HomePrimaryWidgetMode.MUSIC_ONLY
        )
        assertEquals(HomePrimaryWidgetMode.MUSIC_ONLY, musicWide.primaryWidgetMode)
        assertEquals(HomePrimaryWidgetSize.WIDE, musicWide.primaryWidgetSize)
        assertEquals(DashboardLayoutPresetId.CUSTOM, DashboardLayoutPresets.matchingPresetId(musicWide))
    }

    @Test
    fun switcherScreenPreviewsPresetsAndAppliesSelectedLayout() {
        var appliedLayout: HomePage1LayoutConfig? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DashboardLayoutSwitcherScreen(
                    currentLayout = HomePage1LayoutConfig(),
                    onApplyLayout = { appliedLayout = it },
                    onRestoreDefault = {},
                    onOpenWidgetStudio = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("dashboard_layout_live_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("layout_preview_card_android_auto").assertIsDisplayed()

        // Switch preview to Minimal -> Android Auto & CarPlay hidden in preview
        composeTestRule.onNodeWithTag("layout_preset_minimal").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("layout_preview_card_android_auto").assertDoesNotExist()
        composeTestRule.onNodeWithTag("layout_preview_card_apple_carplay").assertDoesNotExist()
        composeTestRule.onNodeWithTag("layout_preview_card_radio").assertIsDisplayed()

        // Switch preview to Media Focus -> all 5 cards visible again
        composeTestRule.onNodeWithTag("layout_preset_media_focus").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("layout_preview_card_android_auto").assertIsDisplayed()
        composeTestRule.onNodeWithTag("layout_preview_card_radio").assertIsDisplayed()

        // Switch preview to Vehicle Focus -> Android Auto moves before Primary Widget
        composeTestRule.onNodeWithTag("layout_preset_vehicle_focus").performScrollTo().performClick()
        val aaLeft = composeTestRule.onNodeWithTag("layout_preview_card_android_auto")
            .fetchSemanticsNode().boundsInRoot.left
        val primaryLeft = composeTestRule.onNodeWithTag("layout_preview_card_primary_widget")
            .fetchSemanticsNode().boundsInRoot.left
        assertTrue("Expected Android Auto left of Primary Widget in Vehicle Focus", aaLeft < primaryLeft)

        // Apply layout
        composeTestRule.onNodeWithTag("layout_switcher_apply_button").performClick()
        assertNotNull(appliedLayout)
        assertEquals(DashboardLayoutPresetId.VEHICLE_FOCUS.key, appliedLayout?.presetKey)
        assertEquals(HomePage1CardId.ANDROID_AUTO, appliedLayout?.cardOrder?.first())
    }

    @Test
    fun switcherScreenRearrangesHidesAndAppliesCustomLayout() {
        var appliedLayout: HomePage1LayoutConfig? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DashboardLayoutSwitcherScreen(
                    currentLayout = HomePage1LayoutConfig(),
                    onApplyLayout = { appliedLayout = it },
                    onRestoreDefault = {},
                    onOpenWidgetStudio = {},
                    onBack = {}
                )
            }
        }

        // Move Radio earlier and hide Apple CarPlay
        composeTestRule.onNodeWithTag("layout_move_left_radio").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("layout_toggle_vis_apple_carplay").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("layout_preview_card_apple_carplay").assertDoesNotExist()

        composeTestRule.onNodeWithTag("layout_switcher_apply_button").performClick()
        assertNotNull(appliedLayout)
        assertEquals(DashboardLayoutPresetId.CUSTOM.key, appliedLayout?.presetKey)
        assertEquals(HomePage1CardId.RADIO, appliedLayout?.cardOrder?.get(2))
        assertTrue(HomePage1CardId.APPLE_CARPLAY in (appliedLayout?.hiddenCards ?: emptySet()))
    }

    @Test
    fun restoreDefaultShowsConfirmationAndInvokesCallback() {
        var restoreCount = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DashboardLayoutSwitcherScreen(
                    currentLayout = DashboardLayoutPresets.all
                        .first { it.id == DashboardLayoutPresetId.MINIMAL }
                        .config,
                    onApplyLayout = {},
                    onRestoreDefault = { restoreCount += 1 },
                    onOpenWidgetStudio = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("layout_switcher_restore_button").performClick()
        composeTestRule.onNodeWithTag("layout_switcher_restore_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("layout_switcher_restore_confirm_button").performClick()

        assertEquals(1, restoreCount)
        composeTestRule.onNodeWithTag("layout_switcher_restore_dialog").assertDoesNotExist()
        // Preview reset back to Classic where Android Auto is visible again
        composeTestRule.onNodeWithTag("layout_preview_card_android_auto").assertIsDisplayed()
    }

    @Test
    fun quickSettingsExposesLayoutSwitcherEntryPoint() {
        var quickOpened = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(),
                    volumeState = VolumeUiState(),
                    brightnessState = BrightnessUiState(),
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
                    onOpenAutomationStudio = {},
                    onOpenLayoutSwitcher = { quickOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("quick_settings_layout_switcher_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(quickOpened)
    }

    @Test
    fun widgetSettingsExposesLayoutSwitcherEntryPoint() {
        var dialogOpened = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                HomeWidgetSettingsDialog(
                    clockMusicPolicy = WidgetClockMusicPolicy(),
                    layoutConfig = HomePage1LayoutConfig(),
                    onOpenClockStudio = {},
                    onOpenMusicStudio = {},
                    onEnterEditLayout = {},
                    onOpenWidgetLibrary = {},
                    onUpdateClockMusicPolicy = {},
                    onRestoreHiddenCards = {},
                    onResetDefaultLayout = {},
                    onDismiss = {},
                    onOpenLayoutSwitcher = { dialogOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("widget_settings_layout_switcher")
            .assertIsDisplayed()
            .performClick()
        assertTrue(dialogOpened)
    }
}
