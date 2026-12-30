package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.activity.RecentActivityCodec
import com.example.activity.RecentActivityConfig
import com.example.activity.RecentActivityEngine
import com.example.activity.RecentActivityEntry
import com.example.activity.RecentActivityFilter
import com.example.activity.RecentActivityTimeBucket
import com.example.activity.RecentActivityType
import com.example.launcher.InstalledApp
import com.example.ui.activity.RecentActivityCentreScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class RecentActivityCentreTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val zone = ZoneId.of("UTC")
    private val nowMs = ZonedDateTime.of(2026, 6, 21, 15, 30, 0, 0, zone).toInstant().toEpochMilli()

    private val sampleApps = listOf(
        InstalledApp("com.spotify.music", "com.spotify.music.MainActivity", "Spotify", null),
        InstalledApp("com.google.android.apps.maps", "com.google.android.maps.MapsActivity", "Maps", null)
    )

    @Test
    fun codecRoundTripsAndHandlesCorruptJsonSafely() {
        val original = RecentActivityConfig(
            historyEnabled = false,
            entries = listOf(
                RecentActivityEntry(
                    id = "e1",
                    type = RecentActivityType.MEDIA,
                    title = "Midnight Drive",
                    subtitle = "Artist • Album • USB Music",
                    targetKey = "usb_music",
                    sourceLabel = "USB Music",
                    isUsbMedia = true,
                    timestampMs = nowMs - 60_000L
                ),
                RecentActivityEntry(
                    id = "e2",
                    type = RecentActivityType.APP,
                    title = "Spotify",
                    subtitle = "com.spotify.music",
                    targetKey = "com.spotify.music",
                    sourceLabel = "Opened from AutoDeck",
                    timestampMs = nowMs - 120_000L
                )
            )
        )
        val decoded = RecentActivityCodec.decode(RecentActivityCodec.encode(original))
        assertEquals(original, decoded)
        assertEquals(RecentActivityConfig(), RecentActivityCodec.decode("{invalid"))
        assertEquals(RecentActivityConfig(), RecentActivityCodec.decode(null))
    }

    @Test
    fun engineRespectsDisabledToggleDeduplicatesAndCapsEntries() {
        val disabled = RecentActivityConfig(historyEnabled = false)
        assertTrue(
            RecentActivityEngine.recordAppLaunch(disabled, "com.spotify.music", "Spotify", nowMs = nowMs).entries.isEmpty()
        )
        assertTrue(
            RecentActivityEngine.recordScreenVisit(disabled, "trip_computer", "Trip Computer", nowMs = nowMs).entries.isEmpty()
        )
        assertTrue(
            RecentActivityEngine.recordMediaActivity(disabled, "Track 1", nowMs = nowMs).entries.isEmpty()
        )

        var cfg = RecentActivityConfig()
        cfg = RecentActivityEngine.recordMediaActivity(cfg, "Highway", "Band", "LP", "USB Music", "", true, nowMs)
        // Duplicate track within dedup window ignored
        cfg = RecentActivityEngine.recordMediaActivity(cfg, "Highway", "Band", "LP", "USB Music", "", true, nowMs + 15_000L)
        assertEquals(1, cfg.entries.size)

        // Screen route dedup & dashboard skipped
        assertNull(RecentActivityEngine.describeRoute("dashboard"))
        assertNull(RecentActivityEngine.describeRoute("recent_activity_centre"))
        cfg = RecentActivityEngine.recordScreenVisit(cfg, "trip_computer", "Trip Computer", "GPS", nowMs + 20_000L)
        cfg = RecentActivityEngine.recordScreenVisit(cfg, "trip_computer", "Trip Computer", "GPS", nowMs + 25_000L)
        assertEquals(2, cfg.entries.size)

        // Max cap enforced
        var capped = RecentActivityConfig()
        for (i in 1..75) {
            capped = RecentActivityEngine.recordAppLaunch(capped, "com.test.app$i", "App $i", nowMs = nowMs + i * 1_000L)
        }
        assertEquals(RecentActivityConfig.MAX_ENTRIES, capped.entries.size)
    }

    @Test
    fun engineGroupsByTimeBucketsAndFiltersCategories() {
        val todayEntry = RecentActivityEntry("t1", RecentActivityType.APP, "Spotify", "com.spotify.music", "com.spotify.music", timestampMs = nowMs - 10 * 60_000L)
        val yesterdayEntry = RecentActivityEntry("y1", RecentActivityType.MEDIA, "Sunset Song", "USB Music", "usb_music", isUsbMedia = true, timestampMs = nowMs - 24 * 60 * 60_000L)
        val weekEntry = RecentActivityEntry("w1", RecentActivityType.SCREEN, "Trip Computer", "GPS", "trip_computer", timestampMs = nowMs - 3 * 24 * 60 * 60_000L)
        val olderEntry = RecentActivityEntry("o1", RecentActivityType.APP, "Maps", "com.google.android.apps.maps", "com.google.android.apps.maps", timestampMs = nowMs - 14 * 24 * 60 * 60_000L)

        val groups = RecentActivityEngine.groupByTimeBucket(
            entries = listOf(olderEntry, todayEntry, weekEntry, yesterdayEntry),
            filter = RecentActivityFilter.ALL,
            nowMs = nowMs,
            zoneId = zone
        )
        assertEquals(
            listOf(
                RecentActivityTimeBucket.TODAY,
                RecentActivityTimeBucket.YESTERDAY,
                RecentActivityTimeBucket.THIS_WEEK,
                RecentActivityTimeBucket.OLDER
            ),
            groups.map { it.bucket }
        )

        val musicOnly = RecentActivityEngine.groupByTimeBucket(
            entries = listOf(todayEntry, yesterdayEntry, weekEntry, olderEntry),
            filter = RecentActivityFilter.MEDIA,
            nowMs = nowMs,
            zoneId = zone
        )
        assertEquals(1, musicOnly.size)
        assertEquals("Sunset Song", musicOnly.first().entries.first().title)
    }

    @Test
    fun screenFiltersReopensRemovesTogglesAndClearsHistory() {
        val state = mutableStateOf(
            RecentActivityConfig(
                historyEnabled = true,
                entries = listOf(
                    RecentActivityEntry("a1", RecentActivityType.APP, "Spotify", "com.spotify.music", "com.spotify.music", timestampMs = nowMs - 5 * 60_000L),
                    RecentActivityEntry("m1", RecentActivityType.MEDIA, "Blue Skies", "Artist • USB Music", "usb_music", isUsbMedia = true, timestampMs = nowMs - 15 * 60_000L),
                    RecentActivityEntry("s1", RecentActivityType.SCREEN, "Trip Computer", "GPS speed", "trip_computer", timestampMs = nowMs - 30 * 60_000L)
                )
            )
        )
        var reopenedId: String? = null

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    RecentActivityCentreScreen(
                        config = state.value,
                        installedApps = sampleApps,
                        hasNotificationAccess = false,
                        nowMs = nowMs,
                        onReopenEntry = { reopenedId = it.id },
                        onRemoveEntry = { id ->
                            state.value = RecentActivityEngine.removeEntry(state.value, id)
                        },
                        onClearHistory = {
                            state.value = RecentActivityEngine.clearHistory(state.value)
                        },
                        onToggleHistoryEnabled = { enabled ->
                            state.value = RecentActivityEngine.setHistoryEnabled(state.value, enabled)
                        },
                        onBack = {}
                    )
                }
            }
        }

        // All visible & grouped under Today
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithTag("recent_activity_item_a1").assertIsDisplayed().performClick()
        assertEquals("a1", reopenedId)

        // Filter to Music
        composeRule.onNodeWithTag("recent_activity_filter_media").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recent_activity_item_m1").assertIsDisplayed()
        composeRule.onNodeWithTag("recent_activity_item_a1").assertDoesNotExist()

        // Remove Music entry individually
        composeRule.onNodeWithTag("recent_activity_remove_m1").performClick()
        composeRule.waitForIdle()
        assertEquals(2, state.value.entries.size)
        composeRule.onNodeWithTag("recent_activity_empty_state").assertIsDisplayed()

        // Toggle history off
        composeRule.onNodeWithTag("recent_activity_history_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(state.value.historyEnabled)
        composeRule.onNodeWithTag("recent_activity_disabled_banner").assertIsDisplayed()

        // Clear remaining history with confirm dialog
        composeRule.onNodeWithTag("recent_activity_clear_button").performClick()
        composeRule.onNodeWithTag("recent_activity_clear_confirm_button").performClick()
        composeRule.waitForIdle()
        assertTrue(state.value.entries.isEmpty())
    }
}
