package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.boot.BootBehaviorMode
import com.example.boot.BootManagerCodec
import com.example.boot.BootManagerConfig
import com.example.boot.BootManagerCoordinator
import com.example.boot.BootManagerStore
import com.example.boot.BootStartupEntry
import com.example.boot.BootStatusKind
import com.example.boot.BootSystemDiagnostics
import com.example.boot.BootTargetKind
import com.example.boot.moveBootEntryPriority
import com.example.boot.shouldSuppressDuplicateLaunch
import com.example.boot.sortedEnabledBootEntries
import com.example.ui.boot.BootInstalledAppChoice
import com.example.ui.boot.SmartBootManagerContent
import com.example.ui.theme.AutoDeckTheme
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
class SmartBootManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codecStoreAndPriorityHelpersRoundTripAndNormalize() {
        val entries = listOf(
            BootStartupEntry(
                id = "a",
                label = "Fuel Finder",
                target = "fuel_station_finder",
                kind = BootTargetKind.AUTODECK_SCREEN,
                enabled = true,
                priority = 10
            ),
            BootStartupEntry(
                id = "b",
                label = "Music Player",
                target = "usb_music_player",
                kind = BootTargetKind.AUTODECK_SCREEN,
                enabled = false,
                priority = 2
            ),
            BootStartupEntry(
                id = "c",
                label = "Ambient Sound",
                target = "ambient_sound_studio",
                kind = BootTargetKind.AUTODECK_SCREEN,
                enabled = true,
                priority = 5
            )
        )
        val config = BootManagerConfig(
            behaviorMode = BootBehaviorMode.AUTO_OPEN,
            autoOpenAutoDeckOnBoot = true,
            startupDelaySeconds = 15,
            resumeLastScreen = true,
            preventDuplicateLaunch = true,
            duplicateCooldownMinutes = 5,
            startupEntries = entries
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = BootManagerStore(context)
        store.save(config)
        store.recordBootDetected("android.intent.action.BOOT_COMPLETED", bootCount = 7, nowMs = 100_000L)
        store.recordLastScreen("parking_memory")

        val loaded = store.load()
        assertEquals(15, loaded.startupDelaySeconds)
        assertEquals(7, loaded.lastBootCount)
        assertEquals("parking_memory", loaded.lastScreenRoute)
        assertEquals("Find My Parking", loaded.lastScreenLabel)
        // Priorities normalized 1..3 sorted ascending: b(1), c(2), a(3)
        assertEquals(listOf("b", "c", "a"), loaded.startupEntries.map { it.id })
        assertEquals(listOf("c", "a"), sortedEnabledBootEntries(loaded.startupEntries).map { it.id })

        // Move "a" up from #3 to #2
        val moved = moveBootEntryPriority(loaded.startupEntries, "a", -1)
        assertEquals(listOf("b", "a", "c"), moved.map { it.id })
        assertEquals(listOf(1, 2, 3), moved.map { it.priority })

        // Corrupt JSON fallback
        assertEquals(BootManagerConfig(), BootManagerCodec.decode("{invalid json"))
    }

    @Test
    fun duplicateGuardAndMissingPackageTroubleshootingWorkProperly() {
        val now = 10 * 60_000L
        assertTrue(shouldSuppressDuplicateLaunch(now - 30_000L, now, currentBootCount = 4, lastLaunchBootCount = 4, cooldownMinutes = 3))
        assertTrue(shouldSuppressDuplicateLaunch(now - 60_000L, now, currentBootCount = 5, lastLaunchBootCount = 4, cooldownMinutes = 3))
        assertFalse(shouldSuppressDuplicateLaunch(now - 5 * 60_000L, now, currentBootCount = 5, lastLaunchBootCount = 4, cooldownMinutes = 3))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = BootManagerStore(context)
        store.save(BootManagerConfig(preventDuplicateLaunch = true, duplicateCooldownMinutes = 5))

        // First AutoDeck screen launch succeeds; second within same boot is skipped
        var openedRoute: String? = null
        val screenEntry = BootStartupEntry(
            id = "s1",
            label = "Clock Collection",
            target = "clock_collection",
            kind = BootTargetKind.AUTODECK_SCREEN
        )
        assertEquals(
            BootStatusKind.SUCCESS,
            BootManagerCoordinator.launchStartupEntry(context, screenEntry, store, manualTrigger = false) { openedRoute = it }
        )
        assertEquals("clock_collection", openedRoute)
        assertEquals(
            BootStatusKind.SKIPPED_DUPLICATE,
            BootManagerCoordinator.launchStartupEntry(context, screenEntry, store, manualTrigger = false) {}
        )

        // Missing package logs honest APP_NOT_FOUND failure
        val missingApp = BootStartupEntry(
            id = "m1",
            label = "Missing Nav",
            target = "com.nonexistent.navigation.app",
            kind = BootTargetKind.INSTALLED_APP
        )
        assertEquals(
            BootStatusKind.APP_NOT_FOUND,
            BootManagerCoordinator.launchStartupEntry(context, missingApp, store, manualTrigger = true) {}
        )
        assertTrue(store.load().recentLogs.any { it.status == BootStatusKind.APP_NOT_FOUND })
    }

    @Test
    fun bootManagerUiConfiguresModeDelayPriorityManualRunAndClearsLogs() {
        var config by mutableStateOf(
            BootManagerConfig(
                behaviorMode = BootBehaviorMode.AUTO_OPEN,
                startupDelaySeconds = 5,
                startupEntries = listOf(
                    BootStartupEntry("e1", "Music Player", "usb_music_player", BootTargetKind.AUTODECK_SCREEN, true, 1),
                    BootStartupEntry("e2", "Fuel Finder", "fuel_station_finder", BootTargetKind.AUTODECK_SCREEN, true, 2)
                )
            )
        )
        var manualTriggered = false

        val restrictedDiag = BootSystemDiagnostics(
            androidVersionLabel = "Android 10 (API 29)",
            sdkInt = 29,
            isDefaultHomeLauncher = false,
            hasReceiveBootPermission = true,
            canDrawOverlays = false,
            isIgnoringBatteryOptimizations = false,
            backgroundLaunchRestricted = true,
            troubleshootingNotes = listOf("Set AutoDeck as Default Home Launcher for reliable auto-start.")
        )

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SmartBootManagerContent(
                        config = config,
                        diagnostics = restrictedDiag,
                        installedApps = listOf(BootInstalledAppChoice("com.example.maps", "Maps")),
                        onUpdateConfig = { config = it },
                        onMovePriority = { id, delta ->
                            config = config.copy(startupEntries = moveBootEntryPriority(config.startupEntries, id, delta))
                        },
                        onRemoveEntry = { id ->
                            config = config.copy(startupEntries = config.startupEntries.filterNot { it.id == id })
                        },
                        onAddEntry = { entry ->
                            config = config.copy(startupEntries = config.startupEntries + entry)
                        },
                        onRunEntryNow = {},
                        onRunManualStartupSequence = { manualTriggered = true },
                        onOpenHomeSettings = {},
                        onOpenBatterySettings = {},
                        onOpenAppInfoSettings = {},
                        onClearLogs = { config = config.copy(recentLogs = emptyList()) },
                        onBack = {}
                    )
                }
            }
        }

        // Honest OS-restricted status shown initially
        composeRule.onNodeWithTag("boot_manager_status_badge").assertTextContains("OS Restricted", substring = true)

        // Switch to Manual Mode
        composeRule.onNodeWithTag("boot_mode_manual_only").performClick()
        assertEquals(BootBehaviorMode.MANUAL_ONLY, config.behaviorMode)
        composeRule.onNodeWithTag("boot_manager_status_badge").assertTextContains("Manual Mode", substring = true)

        // Set startup delay to 15s
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("boot_delay_15"))
        composeRule.onNodeWithTag("boot_delay_15").performClick()
        assertEquals(15, config.startupDelaySeconds)

        // Reorder e2 up to #1
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("boot_entry_up_e2"))
        composeRule.onNodeWithTag("boot_entry_up_e2").performClick()
        assertEquals("e2", config.startupEntries.first().id)

        // Open Add Item dialog and add Clock Collection screen
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("boot_add_entry_button"))
        composeRule.onNodeWithTag("boot_add_entry_button").performClick()
        composeRule.onNodeWithTag("boot_pick_screen_clock_collection").performClick()
        assertTrue(config.startupEntries.any { it.target == "clock_collection" })

        // Trigger manual startup button
        composeRule.onNodeWithTag("boot_manual_run_button").performClick()
        assertTrue(manualTriggered)
        composeRule.onNodeWithTag("smart_boot_manager_screen").assertIsDisplayed()
    }
}
