package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.launcher.AutoDeckShortcutScreen
import com.example.launcher.DashboardShortcutArea
import com.example.launcher.InstalledApp
import com.example.launcher.ManagedShortcut
import com.example.launcher.ManagedShortcutKind
import com.example.launcher.SmartShortcutManagerCodec
import com.example.launcher.SmartShortcutManagerConfig
import com.example.launcher.SmartShortcutManagerOps
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.shortcuts.DashboardPinnedShortcutStrip
import com.example.ui.shortcuts.SmartShortcutManagerScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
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
class SmartShortcutManagerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleInstalledApps = listOf(
        InstalledApp(
            packageName = "org.videolan.vlc",
            activityName = "org.videolan.vlc.StartActivity",
            label = "VLC",
            icon = null
        ),
        InstalledApp(
            packageName = "com.spotify.music",
            activityName = "com.spotify.music.MainActivity",
            label = "Spotify",
            icon = null
        )
    )

    @Test
    fun defaultConfigStartsEmptyWithNoFakeApps() {
        val cfg = SmartShortcutManagerConfig()
        assertTrue(cfg.shortcuts.isEmpty())
        assertEquals(4, cfg.groups.size)
        assertTrue(cfg.favorites().isEmpty())
        assertTrue(cfg.shortcutsForArea(DashboardShortcutArea.HOME_DOCK).isEmpty())
        assertTrue(cfg.shortcutsForArea(DashboardShortcutArea.UTILITIES_BAR).isEmpty())
        assertTrue(cfg.shortcutsForArea(DashboardShortcutArea.CONTROL_CENTRE).isEmpty())
    }

    @Test
    fun codecRoundTripsAndHandlesCorruptJsonSafely() {
        var cfg = SmartShortcutManagerConfig()
        cfg = SmartShortcutManagerOps.addGroup(cfg, "Road Trip", id = "road_trip")
        cfg = SmartShortcutManagerOps.addShortcut(
            config = cfg,
            kind = ManagedShortcutKind.INSTALLED_APP,
            targetId = "org.videolan.vlc",
            label = "VLC Media",
            groupId = "road_trip",
            isFavorite = true,
            dashboardAreas = setOf(DashboardShortcutArea.HOME_DOCK, DashboardShortcutArea.CONTROL_CENTRE),
            id = "s_vlc"
        )
        cfg = SmartShortcutManagerOps.addShortcut(
            config = cfg,
            kind = ManagedShortcutKind.AUTODECK_SCREEN,
            targetId = AutoDeckShortcutScreen.MAPS.key,
            label = "AutoDeck Maps",
            groupId = "navigation",
            isFavorite = false,
            dashboardAreas = setOf(DashboardShortcutArea.UTILITIES_BAR),
            id = "s_maps"
        )

        val encoded = SmartShortcutManagerCodec.encode(cfg)
        val decoded = SmartShortcutManagerCodec.decode(encoded)

        assertEquals(5, decoded.groups.size)
        assertTrue(decoded.groups.any { it.id == "road_trip" && it.name == "Road Trip" })
        assertEquals(2, decoded.shortcuts.size)
        assertEquals("s_vlc", decoded.favorites().single().id)
        assertEquals(
            setOf(DashboardShortcutArea.HOME_DOCK, DashboardShortcutArea.CONTROL_CENTRE),
            decoded.shortcuts.first { it.id == "s_vlc" }.dashboardAreas
        )
        assertEquals(listOf("s_maps"), decoded.shortcutsForArea(DashboardShortcutArea.UTILITIES_BAR).map { it.id })

        val corrupt = SmartShortcutManagerCodec.decode("{not-valid-json")
        assertTrue(corrupt.shortcuts.isEmpty())
        assertEquals(4, corrupt.groups.size)
    }

    @Test
    fun opsAddDedupeMoveFavoriteGroupAndRemoveUninstalled() {
        var cfg = SmartShortcutManagerConfig()
        cfg = SmartShortcutManagerOps.addShortcut(
            config = cfg,
            kind = ManagedShortcutKind.INSTALLED_APP,
            targetId = "org.videolan.vlc",
            label = "VLC",
            id = "s1"
        )
        // Duplicate same kind + target should be ignored
        cfg = SmartShortcutManagerOps.addShortcut(
            config = cfg,
            kind = ManagedShortcutKind.INSTALLED_APP,
            targetId = "org.videolan.vlc",
            label = "VLC Duplicate",
            id = "s1_dup"
        )
        assertEquals(1, cfg.shortcuts.size)

        cfg = SmartShortcutManagerOps.addShortcut(
            config = cfg,
            kind = ManagedShortcutKind.INSTALLED_APP,
            targetId = "com.removed.app",
            label = "Old App",
            id = "s2"
        )
        assertEquals(2, cfg.shortcuts.size)

        // Move s2 up to index 0
        cfg = SmartShortcutManagerOps.moveShortcut(cfg, "s2", delta = -1)
        assertEquals(listOf("s2", "s1"), cfg.shortcuts.map { it.id })

        // Toggle favorite and area
        cfg = SmartShortcutManagerOps.toggleFavorite(cfg, "s1")
        assertTrue(cfg.shortcuts.first { it.id == "s1" }.isFavorite)
        cfg = SmartShortcutManagerOps.toggleDashboardArea(cfg, "s1", DashboardShortcutArea.HOME_DOCK)
        assertTrue(DashboardShortcutArea.HOME_DOCK in cfg.shortcuts.first { it.id == "s1" }.dashboardAreas)

        // Add, rename, assign, delete group (reassigns orphaned shortcuts)
        cfg = SmartShortcutManagerOps.addGroup(cfg, "Weekend", id = "wknd")
        cfg = SmartShortcutManagerOps.renameGroup(cfg, "wknd", "Long Drives")
        assertEquals("Long Drives", cfg.groups.first { it.id == "wknd" }.name)
        cfg = SmartShortcutManagerOps.updateShortcut(
            config = cfg,
            shortcutId = "s1",
            label = "VLC Player",
            groupId = "wknd",
            isFavorite = true,
            dashboardAreas = setOf(DashboardShortcutArea.HOME_DOCK)
        )
        cfg = SmartShortcutManagerOps.deleteGroup(cfg, "wknd")
        assertFalse(cfg.groups.any { it.id == "wknd" })
        assertEquals(cfg.groups.first().id, cfg.shortcuts.first { it.id == "s1" }.groupId)

        // Cannot delete last remaining group
        var singleGroupCfg = SmartShortcutManagerConfig(groups = listOf(cfg.groups.first()))
        singleGroupCfg = SmartShortcutManagerOps.deleteGroup(singleGroupCfg, singleGroupCfg.groups.first().id)
        assertEquals(1, singleGroupCfg.groups.size)

        // Remove uninstalled keeps only installed apps (and AutoDeck screens)
        cfg = SmartShortcutManagerOps.addShortcut(
            config = cfg,
            kind = ManagedShortcutKind.AUTODECK_SCREEN,
            targetId = AutoDeckShortcutScreen.TRIP_COMPUTER.key,
            label = "Trip Computer",
            id = "s3"
        )
        assertEquals(listOf("s2"), cfg.uninstalledShortcuts(sampleInstalledApps).map { it.id })
        val cleaned = SmartShortcutManagerOps.removeUninstalled(cfg, sampleInstalledApps)
        assertEquals(listOf("s1", "s3"), cleaned.shortcuts.map { it.id })

        // Explicit remove
        val removed = SmartShortcutManagerOps.removeShortcut(cleaned, "s1")
        assertEquals(listOf("s3"), removed.shortcuts.map { it.id })
    }

    @Test
    fun managerScreenShowsEmptyStateAndAddsRealAppAndAutoDeckScreen() {
        var latestConfig by mutableStateOf(SmartShortcutManagerConfig())

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                SmartShortcutManagerScreen(
                    config = latestConfig,
                    installedApps = sampleInstalledApps,
                    onUpdateConfig = { latestConfig = it },
                    onLaunchShortcut = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("shortcut_manager_empty_state").assertIsDisplayed()

        // Add real installed app
        composeTestRule.onNodeWithTag("shortcut_manager_add_button").performClick()
        composeTestRule.onNodeWithTag("add_shortcut_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_shortcut_area_${DashboardShortcutArea.HOME_DOCK.key}").performClick()
        composeTestRule.onNodeWithTag("pick_app_org.videolan.vlc").performClick()

        assertEquals(1, latestConfig.shortcuts.size)
        assertEquals("org.videolan.vlc", latestConfig.shortcuts.first().targetId)
        assertTrue(DashboardShortcutArea.HOME_DOCK in latestConfig.shortcuts.first().dashboardAreas)

        // Add AutoDeck screen
        composeTestRule.onNodeWithTag("shortcut_manager_add_button").performClick()
        composeTestRule.onNodeWithTag("add_shortcut_tab_screens").performClick()
        composeTestRule.onNodeWithTag("pick_screen_${AutoDeckShortcutScreen.MAPS.key}")
            .performScrollTo()
            .performClick()

        assertEquals(2, latestConfig.shortcuts.size)
        assertEquals(ManagedShortcutKind.AUTODECK_SCREEN, latestConfig.shortcuts.last().kind)
    }

    @Test
    fun managerScreenHandlesUninstalledCleanupFavoriteReorderAndGroupCreation() {
        var latestConfig by mutableStateOf(
            SmartShortcutManagerConfig(
                shortcuts = listOf(
                    ManagedShortcut(
                        id = "s_vlc",
                        kind = ManagedShortcutKind.INSTALLED_APP,
                        targetId = "org.videolan.vlc",
                        label = "VLC"
                    ),
                    ManagedShortcut(
                        id = "s_gone",
                        kind = ManagedShortcutKind.INSTALLED_APP,
                        targetId = "com.uninstalled.pkg",
                        label = "Removed App"
                    )
                )
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                SmartShortcutManagerScreen(
                    config = latestConfig,
                    installedApps = sampleInstalledApps,
                    onUpdateConfig = { latestConfig = it },
                    onLaunchShortcut = {},
                    onBack = {}
                )
            }
        }

        // Uninstalled badge & cleanup button visible
        composeTestRule.onNodeWithTag("shortcut_uninstalled_badge_s_gone", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("shortcut_manager_cleanup_button").assertIsDisplayed()

        // Toggle favorite & move up
        composeTestRule.onNodeWithTag("shortcut_fav_s_vlc").performClick()
        assertTrue(latestConfig.shortcuts.first { it.id == "s_vlc" }.isFavorite)

        composeTestRule.onNodeWithTag("shortcut_up_s_gone").performClick()
        assertEquals(listOf("s_gone", "s_vlc"), latestConfig.shortcuts.map { it.id })

        // Create new group
        composeTestRule.onNodeWithTag("shortcut_manager_new_group_button").performClick()
        composeTestRule.onNodeWithTag("shortcut_group_name_input").performTextInput("Commute")
        composeTestRule.onNodeWithTag("shortcut_group_confirm_button").performClick()
        assertTrue(latestConfig.groups.any { it.name == "Commute" })

        // Clean uninstalled via confirmation dialog
        composeTestRule.onNodeWithTag("shortcut_manager_cleanup_button").performClick()
        composeTestRule.onNodeWithTag("shortcut_cleanup_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shortcut_cleanup_confirm").performClick()
        assertEquals(listOf("s_vlc"), latestConfig.shortcuts.map { it.id })
    }

    @Test
    fun pinnedStripRendersNothingWhenEmptyAndMarksMissingApps() {
        var launched: ManagedShortcut? = null
        val shortcuts = listOf(
            ManagedShortcut(
                id = "s_ok",
                kind = ManagedShortcutKind.INSTALLED_APP,
                targetId = "org.videolan.vlc",
                label = "VLC"
            ),
            ManagedShortcut(
                id = "s_missing",
                kind = ManagedShortcutKind.INSTALLED_APP,
                targetId = "com.gone.app",
                label = "Old Nav"
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DashboardPinnedShortcutStrip(
                    shortcuts = emptyList(),
                    installedApps = sampleInstalledApps,
                    testTagPrefix = "empty_area",
                    onLaunchShortcut = {}
                )
                DashboardPinnedShortcutStrip(
                    shortcuts = shortcuts,
                    installedApps = sampleInstalledApps,
                    testTagPrefix = "home_dock",
                    onLaunchShortcut = { launched = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("empty_area_strip").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_dock_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_dock_item_s_missing")
            .assertTextContains("Old Nav (Missing)")
        composeTestRule.onNodeWithTag("home_dock_item_s_ok").performClick()
        assertNotNull(launched)
        assertEquals("s_ok", launched?.id)
    }

    @Test
    fun controlCentreExposesShortcutManagerButtonAndPinnedShortcuts() {
        var openedManager = false
        var launched: ManagedShortcut? = null
        val pinned = listOf(
            ManagedShortcut(
                id = "cc_maps",
                kind = ManagedShortcutKind.AUTODECK_SCREEN,
                targetId = AutoDeckShortcutScreen.MAPS.key,
                label = "Maps",
                dashboardAreas = setOf(DashboardShortcutArea.CONTROL_CENTRE)
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(formattedTime = "10:30"),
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
                    onOpenShortcutManager = { openedManager = true },
                    controlCentreShortcuts = pinned,
                    installedApps = sampleInstalledApps,
                    onLaunchManagedShortcut = { launched = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("control_centre_pinned_item_cc_maps")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals("cc_maps", launched?.id)

        composeTestRule.onNodeWithTag("quick_settings_shortcut_manager_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedManager)
    }
}
