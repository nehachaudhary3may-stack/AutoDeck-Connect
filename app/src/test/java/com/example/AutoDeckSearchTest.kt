package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.BudgetCategory
import com.example.data.CustomVehicleDocument
import com.example.data.FuelMileageRecord
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleProfile
import com.example.data.VehicleReminder
import com.example.launcher.InstalledApp
import com.example.medialibrary.MediaPlaylist
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.reminders.DrivingReminderCategory
import com.example.reminders.DrivingReminderItem
import com.example.search.AutoDeckSearchEngine
import com.example.search.AutoDeckSearchHistoryStore
import com.example.search.AutoDeckSearchItem
import com.example.search.SearchResultCategory
import com.example.ui.search.AutoDeckSearchScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.video.VideoLibraryItem
import com.example.video.VideoSourceOrigin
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
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDeckSearchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleAudio(
        uri: String = "content://media/audio/1",
        title: String = "Highway Horizon",
        artist: String = "Arijit",
        album: String = "Roadtrip",
        origin: MusicSourceOrigin = MusicSourceOrigin.USB_DRIVE
    ) = UsbAudioTrack(
        uriString = uri,
        title = title,
        artist = artist,
        album = album,
        displayName = "$title.mp3",
        folderKey = "usb_music",
        folderName = "Drive Songs",
        rootTreeUri = "content://tree/usb",
        origin = origin,
        mimeType = "audio/mpeg",
        durationMs = 210_000L
    )

    private fun sampleVideo(
        uri: String = "content://media/video/1",
        name: String = "Manali_Clip.mp4"
    ) = VideoLibraryItem(
        uriString = uri,
        displayName = name,
        folderKey = "usb_video",
        folderName = "Dash Videos",
        rootTreeUri = "content://tree/usb",
        origin = VideoSourceOrigin.USB_DRIVE,
        mimeType = "video/mp4",
        sizeBytes = 1024L * 1024L
    )

    @Test
    fun buildIndexExcludesEmptyDocumentsAndDemoMedia() {
        val index = AutoDeckSearchEngine.buildIndex(
            installedApps = listOf(
                InstalledApp("com.spotify.music", "MainActivity", "Spotify", null),
                InstalledApp("com.spotify.music", "AltActivity", "Spotify", null)
            ),
            audioTracks = listOf(
                sampleAudio(uri = "content://demo/1", title = "Demo Tone", origin = MusicSourceOrigin.DEMO_TEST),
                sampleAudio(uri = "content://usb/1", title = "Monsoon Drive", origin = MusicSourceOrigin.USB_DRIVE),
                sampleAudio(uri = "content://usb/1", title = "Monsoon Drive Duplicate", origin = MusicSourceOrigin.USB_DRIVE)
            ),
            videos = listOf(sampleVideo()),
            playlists = listOf(MediaPlaylist(id = "pl1", name = "Night Cruise", trackUris = listOf("content://usb/1"))),
            vehicleProfile = VehicleProfile(
                // Blank core documents (must NOT appear)
                pucExpiryDate = "",
                insuranceExpiryDate = "",
                rcRegistrationExpiryDate = "",
                rcFitnessExpiryDate = "",
                // Populated custom doc & maintenance & reminder (MUST appear)
                customDocuments = listOf(
                    CustomVehicleDocument(id = "cd1", documentName = "FASTag Permit", expiryDate = "2027-04-12")
                ),
                maintenanceRecords = listOf(
                    VehicleMaintenanceRecord(
                        id = "m1",
                        title = "Oil Change",
                        serviceDate = "2026-09-10",
                        serviceCenter = "Hyundai Service",
                        odometerKm = 32000,
                        entryType = VehicleMaintenanceEntryType.SERVICE
                    )
                ),
                reminders = listOf(
                    VehicleReminder(id = "vr1", title = "Tyre Rotation", dueDate = "2027-01-15")
                )
            ),
            drivingReminders = listOf(
                DrivingReminderItem(id = "dr1", title = "Highway Break", category = DrivingReminderCategory.BREAK)
            ),
            mileageRecords = listOf(
                FuelMileageRecord(
                    id = "f1",
                    dateText = "2026-12-01",
                    odometerKm = 33500,
                    fuelLitres = 38.0,
                    totalCostInr = 3990.0,
                    stationName = "IndianOil Highway"
                )
            ),
            budgetExpenses = listOf(
                VehicleExpenseRecord(
                    id = "e1",
                    title = "NH48 Toll",
                    category = BudgetCategory.TOLL_PARKING,
                    amountInr = 215.0,
                    dateText = "2026-12-05"
                )
            )
        )

        val counts = AutoDeckSearchEngine.computeCounts(index)
        assertEquals(1, counts.appCount)
        assertEquals(3, counts.mediaCount) // 1 real song + 1 video + 1 playlist (demo & duplicate excluded)
        assertEquals(1, counts.documentCount) // only FASTag Permit; empty PUC/Ins/RC/Fitness excluded
        assertEquals(5, counts.recordCount) // Oil Change + Tyre Rotation + Highway Break + IndianOil + NH48 Toll
    }

    @Test
    fun searchRanksExactPrefixAndMultiTokenOffline() {
        val index = AutoDeckSearchEngine.buildIndex(
            installedApps = listOf(
                InstalledApp("com.example.maps", "Main", "Maps", null),
                InstalledApp("com.example.mapspro", "Main", "Maps Offline Pro", null)
            ),
            audioTracks = listOf(
                sampleAudio(uri = "content://usb/a", title = "Coastal Breeze", artist = "Shankar", album = "Blue")
            ),
            videos = listOf(sampleVideo(uri = "content://usb/v", name = "Shimla_Drive.mp4")),
            playlists = listOf(MediaPlaylist(id = "pl1", name = "Morning Commute", trackUris = listOf("content://usb/a"))),
            vehicleProfile = VehicleProfile(
                pucExpiryDate = "2027-06-30",
                insuranceExpiryDate = "2027-08-15",
                customDocuments = listOf(CustomVehicleDocument(id = "cd1", documentName = "Road Tax", expiryDate = "2030-01-01"))
            ),
            drivingReminders = emptyList(),
            mileageRecords = emptyList(),
            budgetExpenses = emptyList()
        )

        // Exact title match ranks ahead of prefix match
        val mapResults = AutoDeckSearchEngine.search(index, "maps", SearchResultCategory.APPS)
        assertEquals(listOf("Maps", "Maps Offline Pro"), mapResults.map { it.title })

        // Multi-token match across title + subtitle
        val multiToken = AutoDeckSearchEngine.search(index, "coastal shankar", SearchResultCategory.MEDIA)
        assertEquals(1, multiToken.size)
        assertEquals("Coastal Breeze", multiToken.first().title)

        // Category restriction excludes items in other categories
        val docOnly = AutoDeckSearchEngine.search(index, "puc", SearchResultCategory.DOCUMENTS)
        assertEquals(1, docOnly.size)
        assertEquals("PUC Certificate", docOnly.first().title)
        assertTrue(AutoDeckSearchEngine.search(index, "puc", SearchResultCategory.MEDIA).isEmpty())

        // Unmatched query returns empty list
        assertTrue(AutoDeckSearchEngine.search(index, "zzznomatch").isEmpty())
    }

    @Test
    fun historyStoreEncodeDecodeDeduplicatesAndClears() {
        // Corrupt JSON falls back cleanly to empty
        assertTrue(AutoDeckSearchHistoryStore.decode("{broken").isEmpty())
        assertTrue(AutoDeckSearchHistoryStore.decode(null).isEmpty())

        // Deduplicates case-insensitively and caps at 12
        val many = (1..15).map { "query$it" } + listOf("QUERY15")
        val decoded = AutoDeckSearchHistoryStore.decode(AutoDeckSearchHistoryStore.encode(many))
        assertEquals(12, decoded.size)
        assertEquals("query1", decoded.first())

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = AutoDeckSearchHistoryStore(context)
        store.clearAll()
        assertTrue(store.readRecentQueries().isEmpty())

        store.recordQuery("a") // ignored (< 2 chars)
        assertTrue(store.readRecentQueries().isEmpty())

        store.recordQuery("PUC")
        store.recordQuery("Spotify")
        store.recordQuery("puc") // promoted to front, deduplicated
        assertEquals(listOf("puc", "Spotify"), store.readRecentQueries())

        store.removeQuery("SPOTIFY")
        assertEquals(listOf("puc"), store.readRecentQueries())

        store.clearAll()
        assertTrue(store.readRecentQueries().isEmpty())
    }

    @Test
    fun searchScreenShowsIndexSummaryRecentSearchesEmptyStateAndNavigates() {
        val index = AutoDeckSearchEngine.buildIndex(
            installedApps = listOf(InstalledApp("com.spotify.music", "Main", "Spotify", null)),
            audioTracks = listOf(sampleAudio(uri = "content://usb/1", title = "Ocean Drive", artist = "Duke")),
            videos = emptyList(),
            playlists = emptyList(),
            vehicleProfile = VehicleProfile(pucExpiryDate = "2027-05-01"),
            drivingReminders = emptyList(),
            mileageRecords = emptyList(),
            budgetExpenses = emptyList()
        )

        var selectedItem: AutoDeckSearchItem? = null
        var lastSubmitted: String? = null
        var historyCleared = false
        var recentQueries = listOf("puc", "spotify")

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AutoDeckSearchScreen(
                        searchIndex = index,
                        recentQueries = recentQueries,
                        onBack = {},
                        onSubmitQuery = { lastSubmitted = it },
                        onRemoveRecentQuery = { q -> recentQueries = recentQueries - q },
                        onClearHistory = {
                            historyCleared = true
                            recentQueries = emptyList()
                        },
                        onSelectResult = { selectedItem = it }
                    )
                }
            }
        }

        // Index summary & recent searches are shown initially
        composeRule.onNodeWithTag("autodeck_search_index_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("autodeck_recent_chip_puc").assertIsDisplayed()

        // Unmatched query renders explicit empty state
        composeRule.onNodeWithTag("autodeck_search_input").performTextInput("zzznomatch")
        composeRule.onNodeWithTag("autodeck_search_empty_state").assertIsDisplayed()

        // Clear query button resets to recent searches
        composeRule.onNodeWithTag("autodeck_search_empty_clear_button").performClick()
        composeRule.onNodeWithTag("autodeck_recent_chip_puc").assertIsDisplayed()

        // Clicking recent chip populates query and shows matching PUC document
        composeRule.onNodeWithText("puc").performClick()
        composeRule.onNodeWithTag("autodeck_search_result_doc_puc").assertIsDisplayed()

        // Clicking result triggers navigation callback & records query
        composeRule.onNodeWithTag("autodeck_search_result_doc_puc").performClick()
        assertNotNull(selectedItem)
        assertEquals("doc_puc", selectedItem?.id)
        assertEquals("puc", lastSubmitted)

        // Clearing input brings back recent history and Clear History confirmation dialog works
        composeRule.onNodeWithTag("autodeck_search_clear_input_button").performClick()
        composeRule.onNodeWithTag("autodeck_search_clear_history_button").performClick()
        composeRule.onNodeWithText("Clear").performClick()
        assertTrue(historyCleared)
        assertFalse(recentQueries.isNotEmpty())
    }
}
