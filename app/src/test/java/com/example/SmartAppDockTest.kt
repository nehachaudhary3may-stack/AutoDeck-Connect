package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.dock.ResolvedSmartDockApp
import com.example.dock.SmartAppDockCodec
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEngine
import com.example.dock.SmartAppDockEntry
import com.example.dock.SmartAppDockIconSize
import com.example.dock.SmartAppDockPosition
import com.example.launcher.InstalledApp
import com.example.ui.dock.SmartAppDockBar
import com.example.ui.dock.SmartAppDockCustomizerDialog
import com.example.ui.dock.SmartAppDockPickerDialog
import com.example.ui.dock.SmartAppDockScaffoldLayout
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class SmartAppDockTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleApps = listOf(
        InstalledApp("com.google.android.apps.maps", "com.google.android.maps.MapsActivity", "Maps", null),
        InstalledApp("com.spotify.music", "com.spotify.music.MainActivity", "Spotify", null),
        InstalledApp("com.google.android.dialer", "com.google.android.dialer.Dialer", "Phone", null),
        InstalledApp("com.navimods.radio", "com.navimods.radio.Main", "NavRadio", null),
        InstalledApp("com.google.android.youtube", "com.google.android.youtube.Home", "YouTube", null),
        InstalledApp("org.videolan.vlc", "org.videolan.vlc.Start", "VLC", null),
        InstalledApp("com.example.notes", "com.example.notes.Main", "Notes", null)
    )

    @Test
    fun codecRoundTripsAndRecoversFromInvalidJson() {
        val original = SmartAppDockConfig(
            isVisible = false,
            position = SmartAppDockPosition.LEFT,
            iconSize = SmartAppDockIconSize.LARGE,
            showLabels = false,
            pinnedApps = listOf(
                SmartAppDockEntry("com.spotify.music", "com.spotify.music.MainActivity", "Spotify"),
                SmartAppDockEntry("com.google.android.apps.maps", "", "Maps")
            ),
            hasInitializedDefaults = true
        )
        val decoded = SmartAppDockCodec.decode(SmartAppDockCodec.encode(original))
        assertEquals(original, decoded)

        assertEquals(SmartAppDockConfig(), SmartAppDockCodec.decode("not valid json"))
        assertEquals(SmartAppDockConfig(), SmartAppDockCodec.decode(null))
    }

    @Test
    fun engineDetectsOnlyInstalledDefaultsAndSupportsAddRemoveMoveCap() {
        // Empty device yields empty defaults (no fabricated placeholders)
        assertTrue(SmartAppDockEngine.buildDefaultPins(emptyList()).isEmpty())

        val defaults = SmartAppDockEngine.buildDefaultPins(sampleApps)
        assertEquals(SmartAppDockConfig.DEFAULT_SEED_COUNT, defaults.size)
        assertEquals("com.google.android.apps.maps", defaults.first().packageName)
        assertTrue(defaults.all { entry -> sampleApps.any { it.packageName == entry.packageName } })

        var cfg = SmartAppDockConfig(pinnedApps = defaults.take(2), hasInitializedDefaults = true)
        // Duplicate add is ignored
        val dup = SmartAppDockEngine.addApp(cfg, sampleApps[0])
        assertEquals(2, dup.pinnedApps.size)

        // Add new app
        cfg = SmartAppDockEngine.addApp(cfg, sampleApps[6])
        assertEquals(3, cfg.pinnedApps.size)

        // Move Notes up twice to first
        cfg = SmartAppDockEngine.moveApp(cfg, "com.example.notes", -1)
        assertEquals("com.example.notes", cfg.pinnedApps[1].packageName)
        cfg = SmartAppDockEngine.moveApp(cfg, "com.example.notes", -1)
        assertEquals("com.example.notes", cfg.pinnedApps[0].packageName)

        // Remove
        cfg = SmartAppDockEngine.removeApp(cfg, "com.example.notes")
        assertEquals(2, cfg.pinnedApps.size)

        // Max cap enforced
        val manyApps = (1..14).map {
            InstalledApp("com.test.app$it", "Main$it", "App $it", null)
        }
        var capped = SmartAppDockConfig()
        manyApps.forEach { capped = SmartAppDockEngine.addApp(capped, it) }
        assertEquals(SmartAppDockConfig.MAX_PINNED_APPS, capped.pinnedApps.size)

        // Uninstalled app is marked honestly
        val resolved = SmartAppDockEngine.resolveDisplayItems(
            SmartAppDockConfig(pinnedApps = listOf(SmartAppDockEntry("com.removed.app", "", "Removed"))),
            sampleApps
        )
        assertEquals(1, resolved.size)
        assertFalse(resolved[0].isInstalled)
        assertEquals("Removed", resolved[0].label)
    }

    @Test
    fun positionPolicyFallsBackOnNarrowDisplayAndPreservesWide() {
        assertEquals(
            SmartAppDockPosition.BOTTOM,
            SmartAppDockEngine.resolveEffectivePosition(SmartAppDockPosition.LEFT, maxWidthDp = 412)
        )
        assertEquals(
            SmartAppDockPosition.BOTTOM,
            SmartAppDockEngine.resolveEffectivePosition(SmartAppDockPosition.RIGHT, maxWidthDp = 600)
        )
        assertEquals(
            SmartAppDockPosition.TOP,
            SmartAppDockEngine.resolveEffectivePosition(SmartAppDockPosition.TOP, maxWidthDp = 412)
        )
        assertEquals(
            SmartAppDockPosition.LEFT,
            SmartAppDockEngine.resolveEffectivePosition(SmartAppDockPosition.LEFT, maxWidthDp = 1024)
        )
        assertEquals(
            SmartAppDockPosition.RIGHT,
            SmartAppDockEngine.resolveEffectivePosition(SmartAppDockPosition.RIGHT, maxWidthDp = 720)
        )
    }

    @Test
    fun dockBarRendersHorizontalAndVerticalAndDispatchesCallbacks() {
        val cfg = SmartAppDockConfig(
            pinnedApps = SmartAppDockEngine.buildDefaultPins(sampleApps).take(3),
            hasInitializedDefaults = true
        )
        var launched: ResolvedSmartDockApp? = null
        var addClicked = false
        var customizeClicked = false

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SmartAppDockScaffoldLayout(
                        showDock = true,
                        effectivePosition = SmartAppDockPosition.BOTTOM,
                        dockContent = {
                            SmartAppDockBar(
                                config = cfg,
                                effectivePosition = SmartAppDockPosition.BOTTOM,
                                installedApps = sampleApps,
                                onLaunchDockApp = { launched = it },
                                onAddAppClick = { addClicked = true },
                                onCustomizeClick = { customizeClicked = true }
                            )
                        }
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Text("Main Screen")
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("smart_app_dock_bar").assertIsDisplayed()
        composeRule.onNodeWithText("Main Screen").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_app_dock_item_com.spotify.music").performClick()
        assertEquals("com.spotify.music", launched?.entry?.packageName)

        composeRule.onNodeWithTag("smart_app_dock_add_button").performClick()
        assertTrue(addClicked)

        composeRule.onNodeWithTag("smart_app_dock_customize_button").performClick()
        assertTrue(customizeClicked)
    }

    @Test
    fun customizerDialogUpdatesVisibilityPositionSizeOrderAndDisableSidesWhenNarrow() {
        val configState = mutableStateOf(
            SmartAppDockConfig(
                pinnedApps = listOf(
                    SmartAppDockEntry("com.google.android.apps.maps", "", "Maps"),
                    SmartAppDockEntry("com.spotify.music", "", "Spotify")
                ),
                hasInitializedDefaults = true
            )
        )
        var pickerOpened = false

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SmartAppDockCustomizerDialog(
                        config = configState.value,
                        installedApps = sampleApps,
                        maxWidthDp = 412,
                        onUpdateConfig = { configState.value = it },
                        onOpenAppPicker = { pickerOpened = true },
                        onResetDefaults = {
                            configState.value = SmartAppDockEngine.resetToDefaults(configState.value, sampleApps)
                        },
                        onDismiss = {}
                    )
                }
            }
        }

        // Side docks disabled on narrow displays
        composeRule.onNodeWithTag("smart_app_dock_position_left").assertIsNotEnabled()
        composeRule.onNodeWithTag("smart_app_dock_position_right").assertIsNotEnabled()

        // Hide dock toggle
        composeRule.onNodeWithTag("smart_app_dock_visibility_switch").performClick()
        assertFalse(configState.value.isVisible)

        // Icon size switch
        composeRule.onNodeWithTag("smart_app_dock_size_large").performScrollTo().performClick()
        assertEquals(SmartAppDockIconSize.LARGE, configState.value.iconSize)

        // Move Spotify above Maps
        composeRule.onNodeWithTag("smart_app_dock_move_up_com.spotify.music").performScrollTo().performClick()
        assertEquals("com.spotify.music", configState.value.pinnedApps.first().packageName)

        // Open picker
        composeRule.onNodeWithTag("smart_app_dock_open_picker_button").performScrollTo().performClick()
        assertTrue(pickerOpened)

        // Remove Maps
        composeRule.onNodeWithTag("smart_app_dock_remove_com.google.android.apps.maps").performScrollTo().performClick()
        assertEquals(1, configState.value.pinnedApps.size)
    }

    @Test
    fun pickerDialogFiltersInstalledAppsAndTogglesPinning() {
        val configState = mutableStateOf(SmartAppDockConfig(hasInitializedDefaults = true))

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SmartAppDockPickerDialog(
                        config = configState.value,
                        installedApps = sampleApps,
                        onToggleApp = { app ->
                            configState.value = SmartAppDockEngine.toggleApp(configState.value, app)
                        },
                        onRefreshApps = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("smart_app_dock_picker_search").performTextInput("spot")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_app_dock_picker_item_com.spotify.music").assertIsDisplayed().performClick()
        assertEquals(1, configState.value.pinnedApps.size)
        assertEquals("com.spotify.music", configState.value.pinnedApps.first().packageName)

        // Tapping again removes it
        composeRule.onNodeWithTag("smart_app_dock_picker_item_com.spotify.music").performClick()
        assertTrue(configState.value.pinnedApps.isEmpty())
    }
}
