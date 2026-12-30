package com.example

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.launcher.InstalledApp
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.usage.AppUsageDashboardScreen
import com.example.usage.AppUsageAnalytics
import com.example.usage.AppUsageCategory
import com.example.usage.AppUsageRange
import com.example.usage.AppUsageSnapshot
import com.example.usage.AppUsageSortOrder
import com.example.usage.InstalledAppUsageEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AppUsageDashboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(pkg: String, label: String) =
        InstalledApp(pkg, "MainActivity", label, null)

    @Test
    fun classifyCategoryUsesAndroidCategoryAndKeywordFallbacks() {
        assertEquals(
            AppUsageCategory.NAVIGATION,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_MAPS, "com.vendor.x", "Road")
        )
        assertEquals(
            AppUsageCategory.MEDIA,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_AUDIO, "com.vendor.y", "Player")
        )
        assertEquals(
            AppUsageCategory.COMMUNICATION,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_UNDEFINED, "com.whatsapp", "WhatsApp")
        )
        assertEquals(
            AppUsageCategory.NAVIGATION,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_UNDEFINED, "com.waze", "Waze")
        )
        assertEquals(
            AppUsageCategory.MEDIA,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_UNDEFINED, "com.spotify.music", "Spotify")
        )
        assertEquals(
            AppUsageCategory.UTILITIES,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_UNDEFINED, "com.android.settings", "Settings")
        )
        assertEquals(
            AppUsageCategory.OTHER,
            AppUsageAnalytics.classifyCategory(ApplicationInfo.CATEGORY_UNDEFINED, "com.foo.bar", "Tool")
        )
    }

    @Test
    fun filterAndSortRespectsPermissionAndNeverInventsFrequentApps() {
        val entriesWithoutPerm = listOf(
            InstalledAppUsageEntry(sampleApp("com.spotify.music", "Spotify"), AppUsageCategory.MEDIA, null, null, null),
            InstalledAppUsageEntry(sampleApp("com.google.maps", "Maps"), AppUsageCategory.NAVIGATION, null, null, null)
        )
        assertTrue(AppUsageAnalytics.computeFrequentApps(entriesWithoutPerm, hasUsageAccess = false).isEmpty())

        // Without permission, sorting falls back cleanly to alphabetical Name A–Z
        val sortedNoPerm = AppUsageAnalytics.filterAndSort(
            entries = entriesWithoutPerm,
            query = "",
            category = AppUsageCategory.ALL,
            sortOrder = AppUsageSortOrder.MOST_USED,
            hasUsageAccess = false
        )
        assertEquals(listOf("Maps", "Spotify"), sortedNoPerm.map { it.app.label })

        val entriesWithPerm = listOf(
            InstalledAppUsageEntry(sampleApp("com.spotify.music", "Spotify"), AppUsageCategory.MEDIA, 4_200_000L, 2_000L, 12),
            InstalledAppUsageEntry(sampleApp("com.google.maps", "Maps"), AppUsageCategory.NAVIGATION, 9_600_000L, 5_000L, 8),
            InstalledAppUsageEntry(sampleApp("com.unused.app", "Unused"), AppUsageCategory.OTHER, 0L, null, 0)
        )
        val frequent = AppUsageAnalytics.computeFrequentApps(entriesWithPerm, hasUsageAccess = true)
        assertEquals(listOf("Maps", "Spotify"), frequent.map { it.app.label })

        val navOnly = AppUsageAnalytics.filterAndSort(
            entries = entriesWithPerm,
            query = "map",
            category = AppUsageCategory.NAVIGATION,
            sortOrder = AppUsageSortOrder.MOST_USED,
            hasUsageAccess = true
        )
        assertEquals(listOf("Maps"), navOnly.map { it.app.label })

        assertEquals("2h 40m", AppUsageAnalytics.formatDuration(9_600_000L))
        assertEquals("< 1m", AppUsageAnalytics.formatDuration(20_000L))
        assertEquals("0m", AppUsageAnalytics.formatDuration(0L))
    }

    @Test
    fun dashboardShowsPermissionBannerAndSettingsShortcutWhenDenied() {
        var openedSettings = false
        var openedApp: InstalledApp? = null
        val snapshot = AppUsageSnapshot(
            hasUsageAccess = false,
            range = AppUsageRange.LAST_7_DAYS,
            entries = listOf(
                InstalledAppUsageEntry(sampleApp("com.google.maps", "Maps"), AppUsageCategory.NAVIGATION),
                InstalledAppUsageEntry(sampleApp("com.spotify.music", "Spotify"), AppUsageCategory.MEDIA)
            ),
            frequentApps = emptyList(),
            totalForegroundTimeMs = null
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AppUsageDashboardScreen(
                        snapshot = snapshot,
                        isLoading = false,
                        selectedRange = AppUsageRange.LAST_7_DAYS,
                        onSelectRange = {},
                        onRefresh = {},
                        onOpenUsageAccessSettings = { openedSettings = true },
                        onOpenApp = { openedApp = it },
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("app_usage_permission_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("app_usage_grant_permission_button").performClick()
        assertTrue(openedSettings)

        composeRule.onNodeWithTag("app_usage_search_input").performTextInput("spotify")
        composeRule.onNodeWithTag("app_usage_open_com.spotify.music").performClick()
        assertEquals("com.spotify.music", openedApp?.packageName)
    }

    @Test
    fun dashboardShowsSummaryFrequentAppsAndCategoryFiltersWhenGranted() {
        var selectedRange = AppUsageRange.LAST_7_DAYS
        var openedApp: InstalledApp? = null
        val maps = sampleApp("com.google.maps", "Maps")
        val spotify = sampleApp("com.spotify.music", "Spotify")
        val entries = listOf(
            InstalledAppUsageEntry(maps, AppUsageCategory.NAVIGATION, 7_200_000L, 1_000_000L, 14),
            InstalledAppUsageEntry(spotify, AppUsageCategory.MEDIA, 3_600_000L, 900_000L, 9)
        )
        val snapshot = AppUsageSnapshot(
            hasUsageAccess = true,
            range = AppUsageRange.LAST_7_DAYS,
            entries = entries,
            frequentApps = entries,
            totalForegroundTimeMs = 10_800_000L,
            activeAppCount = 2,
            collectedAtMs = 1_100_000L
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AppUsageDashboardScreen(
                        snapshot = snapshot,
                        isLoading = false,
                        selectedRange = selectedRange,
                        onSelectRange = { selectedRange = it },
                        onRefresh = {},
                        onOpenUsageAccessSettings = {},
                        onOpenApp = { openedApp = it },
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("app_usage_summary_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("app_usage_frequent_row").assertIsDisplayed()
        composeRule.onNodeWithTag("app_usage_range_today").performClick()
        assertEquals(AppUsageRange.TODAY, selectedRange)

        composeRule.onNodeWithTag("app_usage_frequent_com.google.maps").performClick()
        assertEquals("com.google.maps", openedApp?.packageName)

        composeRule.onNodeWithTag("app_usage_category_media").performClick()
        composeRule.onNodeWithTag("app_usage_row_com.spotify.music").assertIsDisplayed()
    }
}
