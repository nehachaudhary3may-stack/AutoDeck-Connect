package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.usb.UsbFileCentreScreenContent
import com.example.usb.FolderListResult
import com.example.usb.UsbConnectionStatus
import com.example.usb.UsbDetectedDevice
import com.example.usb.UsbFileCategory
import com.example.usb.UsbFileCentreClassifier
import com.example.usb.UsbFileCentreController
import com.example.usb.UsbFileCentreRepository
import com.example.usb.UsbFileCentreStore
import com.example.usb.UsbFileCentreUiState
import com.example.usb.UsbFileEntry
import com.example.usb.UsbFolderBreadcrumb
import com.example.usb.UsbLibraryPreferences
import com.example.usb.UsbLinkedRoot
import com.example.usb.UsbMediaMetadata
import com.example.usb.UsbRecentMediaItem
import com.example.usb.UsbSortOption
import com.example.usb.UsbStorageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class SmartUsbLibraryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeSmartUsbRepository(
        context: Context,
        var roots: MutableList<UsbLinkedRoot> = mutableListOf(),
        var devices: List<UsbDetectedDevice> = emptyList(),
        var childrenByDocId: Map<String, FolderListResult> = emptyMap(),
        var savedPrefs: UsbLibraryPreferences = UsbLibraryPreferences(),
        var savedRecent: List<UsbRecentMediaItem> = emptyList(),
        var fakeMetadata: Map<String, UsbMediaMetadata> = emptyMap()
    ) : UsbFileCentreRepository(context) {
        var simulateRemoved = false
        var mountCallback: (() -> Unit)? = null
        var removeCallback: (() -> Unit)? = null
        var detectCallCount = 0

        override fun loadLinkedRoots(): List<UsbLinkedRoot> = roots.toList()
        override fun saveLinkedRoots(roots: List<UsbLinkedRoot>) {
            this.roots = roots.toMutableList()
        }

        override fun loadPreferences(): UsbLibraryPreferences = savedPrefs
        override fun savePreferences(preferences: UsbLibraryPreferences) {
            savedPrefs = preferences
        }

        override fun loadRecentMedia(): List<UsbRecentMediaItem> = savedRecent
        override fun saveRecentMedia(items: List<UsbRecentMediaItem>) {
            savedRecent = items
        }

        override fun detectDevicesAndRefreshRoots(
            linkedRoots: List<UsbLinkedRoot>
        ): Pair<List<UsbDetectedDevice>, List<UsbLinkedRoot>> {
            detectCallCount++
            return if (simulateRemoved) {
                emptyList<UsbDetectedDevice>() to linkedRoots.map { it.copy(isAvailable = false) }
            } else {
                devices to linkedRoots.map { it.copy(isAvailable = true) }
            }
        }

        override fun getRootDocumentId(treeUriString: String): String = "USB-SMART:"

        override suspend fun listDirectoryChildren(
            rootTreeUriString: String,
            parentDocumentId: String
        ): FolderListResult {
            return if (simulateRemoved) {
                FolderListResult.AccessLost("USB drive disconnected.")
            } else {
                childrenByDocId[parentDocumentId] ?: FolderListResult.Success(emptyList(), "USB-SMART:")
            }
        }

        override suspend fun readMediaMetadata(
            uriString: String,
            category: UsbFileCategory
        ): UsbMediaMetadata? = fakeMetadata[uriString]

        override suspend fun loadPhotoBitmap(uriString: String, maxDimensionPx: Int): Bitmap? = null

        override fun registerStorageMonitor(
            onStorageMounted: () -> Unit,
            onStorageRemoved: () -> Unit
        ): BroadcastReceiver {
            mountCallback = onStorageMounted
            removeCallback = onStorageRemoved
            return object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {}
            }
        }

        override fun unregisterStorageMonitor(receiver: BroadcastReceiver?) {}
    }

    @Test
    fun sortingOptionsKeepFoldersFirstAndOrderFilesAccurately() {
        val rootUri = "content://usb/tree/1"
        val folderB = UsbFileEntry("u://fb", "fb", rootUri, "Videos", "vnd.android.document/directory", true)
        val folderA = UsbFileEntry("u://fa", "fa", rootUri, "Audio", "vnd.android.document/directory", true)
        val file1 = UsbFileEntry("u://1", "1", rootUri, "Beta.mp4", "video/mp4", false, sizeBytes = 50_000L, lastModifiedMs = 1_000L, category = UsbFileCategory.VIDEO, extension = "mp4")
        val file2 = UsbFileEntry("u://2", "2", rootUri, "Alpha.flac", "audio/flac", false, sizeBytes = 120_000L, lastModifiedMs = 3_000L, category = UsbFileCategory.MUSIC, extension = "flac")
        val file3 = UsbFileEntry("u://3", "3", rootUri, "Gamma.aac", "audio/aac", false, sizeBytes = 10_000L, lastModifiedMs = 2_000L, category = UsbFileCategory.MUSIC, extension = "aac")

        val entries = listOf(file1, folderB, file3, file2, folderA)

        val nameAsc = UsbFileCentreUiState(entries = entries, sortOption = UsbSortOption.NAME_ASC).visibleEntries
        assertEquals(listOf("Audio", "Videos", "Alpha.flac", "Beta.mp4", "Gamma.aac"), nameAsc.map { it.name })

        val nameDesc = UsbFileCentreUiState(entries = entries, sortOption = UsbSortOption.NAME_DESC).visibleEntries
        assertEquals(listOf("Videos", "Audio", "Gamma.aac", "Beta.mp4", "Alpha.flac"), nameDesc.map { it.name })

        val newest = UsbFileCentreUiState(entries = entries, sortOption = UsbSortOption.DATE_NEWEST).visibleEntries
        assertEquals(listOf("Audio", "Videos", "Alpha.flac", "Gamma.aac", "Beta.mp4"), newest.map { it.name })

        val largest = UsbFileCentreUiState(entries = entries, sortOption = UsbSortOption.SIZE_LARGEST).visibleEntries
        assertEquals(listOf("Audio", "Videos", "Alpha.flac", "Beta.mp4", "Gamma.aac"), largest.map { it.name })

        val byFormat = UsbFileCentreUiState(entries = entries, sortOption = UsbSortOption.FORMAT_ASC).visibleEntries
        assertEquals(listOf("Audio", "Videos", "Gamma.aac", "Alpha.flac", "Beta.mp4"), byFormat.map { it.name })

        assertEquals("3:45", UsbFileCentreClassifier.formatDurationMs(225_000L))
        assertEquals("1:02:05", UsbFileCentreClassifier.formatDurationMs(3_725_000L))
    }

    @Test
    fun storePersistsPreferencesAndCapsAndDedupesRecentMedia() {
        val prefs = UsbLibraryPreferences(
            lastSelectedCategory = UsbFileCategory.MUSIC,
            selectedSortOption = UsbSortOption.DATE_NEWEST,
            autoRefreshOnReconnect = false,
            rememberLastFolder = true,
            lastRootTreeUri = "content://usb/tree/9",
            lastDocumentId = "USB-9:Music"
        )
        val decodedPrefs = UsbFileCentreStore.decodePreferences(UsbFileCentreStore.encodePreferences(prefs))
        assertEquals(prefs, decodedPrefs)
        assertEquals(UsbLibraryPreferences(), UsbFileCentreStore.decodePreferences("{broken"))

        val many = (1..20).map { i ->
            UsbRecentMediaItem(
                uriString = if (i == 2) "u://1" else "u://$i",
                rootTreeUri = "content://usb/tree/9",
                name = "Track $i.mp3",
                category = UsbFileCategory.MUSIC,
                extension = "mp3",
                mimeType = "audio/mpeg",
                playedAtMs = i * 1000L,
                metadataSummary = "Artist • 3:00"
            )
        }
        val decodedRecent = UsbFileCentreStore.decodeRecentMedia(UsbFileCentreStore.encodeRecentMedia(many))
        assertEquals(UsbFileCentreStore.MAX_RECENT_MEDIA_ITEMS, decodedRecent.size)
        assertEquals("u://1", decodedRecent.first().uriString)
        assertTrue(UsbFileCentreStore.decodeRecentMedia("not-json").isEmpty())
    }

    @Test
    fun controllerTracksRecentMediaMetadataReconnectPreferenceAndSafeRemoval() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = UsbLinkedRoot(
            treeUri = "content://com.android.externalstorage.documents/tree/USB-SMART%3A",
            label = "Creta Smart USB",
            isRemovableUsb = true,
            isAvailable = true,
            volumeUuid = "USB-SMART"
        )
        val track = UsbFileEntry(
            uriString = "content://usb/track1",
            documentId = "USB-SMART:track1.mp3",
            rootTreeUri = root.treeUri,
            name = "Highway.mp3",
            mimeType = "audio/mpeg",
            isDirectory = false,
            sizeBytes = 5_000_000L,
            category = UsbFileCategory.MUSIC,
            extension = "mp3"
        )
        val repo = FakeSmartUsbRepository(
            context = context,
            roots = mutableListOf(root),
            devices = listOf(
                UsbDetectedDevice(
                    id = "USB-SMART",
                    label = "Creta Smart USB",
                    isRemovableUsb = true,
                    isMounted = true,
                    isLinked = true,
                    linkedTreeUri = root.treeUri,
                    storageInfo = UsbStorageInfo(32_000_000_000L, 16_000_000_000L, 16_000_000_000L)
                )
            ),
            childrenByDocId = mapOf("USB-SMART:" to FolderListResult.Success(listOf(track), "USB-SMART:")),
            fakeMetadata = mapOf(
                track.uriString to UsbMediaMetadata(
                    title = "Highway",
                    artist = "Creta Drive",
                    album = "Night Tour",
                    durationMs = 210_000L,
                    bitrateKbps = 320
                )
            )
        )

        val controller = UsbFileCentreController(context, repo)
        controller.start()
        assertEquals(UsbConnectionStatus.CONNECTED_READY, controller.uiState.value.connectionStatus)

        controller.selectSortOption(UsbSortOption.SIZE_LARGEST)
        assertEquals(UsbSortOption.SIZE_LARGEST, repo.savedPrefs.selectedSortOption)

        controller.recordRecentPlayed(track)
        assertEquals(1, controller.uiState.value.recentMedia.size)
        assertTrue(controller.uiState.value.isRecentItemAvailable(controller.uiState.value.recentMedia.first()))

        // Open details triggers metadata load
        controller.openFileDetails(track)
        assertEquals("Creta Drive", controller.uiState.value.activeFileMetadata?.artist)

        // Toggle auto-refresh off and verify mount event does not re-scan
        val detectBefore = repo.detectCallCount
        controller.toggleAutoRefreshOnReconnect(false)
        repo.mountCallback?.invoke()
        assertEquals(detectBefore, repo.detectCallCount)

        // Re-enable auto-refresh and verify reconnect refreshes
        controller.toggleAutoRefreshOnReconnect(true)
        repo.mountCallback?.invoke()
        assertEquals(detectBefore + 1, repo.detectCallCount)

        // Disconnect marks recent item unavailable and clears active metadata dialog
        repo.simulateRemoved = true
        controller.handleUsbRemoved()
        assertNull(controller.uiState.value.activeFileMetadata)
        assertFalse(controller.uiState.value.isRecentItemAvailable(controller.uiState.value.recentMedia.first()))

        controller.clearRecentMedia()
        assertTrue(controller.uiState.value.recentMedia.isEmpty())
        controller.destroy()
    }

    @Test
    fun uiRendersSmartLibraryControlsRecentStripAndMetadataDialog() {
        var selectedSort: UsbSortOption? = null
        var clearedRecent = false
        var openedRecent: UsbRecentMediaItem? = null
        var openedMediaCenter = false
        var toggledAutoRefresh: Boolean? = null

        val root = UsbLinkedRoot(
            treeUri = "content://usb/tree/1",
            label = "Creta USB",
            isRemovableUsb = true,
            isAvailable = true
        )
        val song = UsbFileEntry("u://s1", "d1", root.treeUri, "Midnight.mp3", "audio/mpeg", false, 4_200_000L, category = UsbFileCategory.MUSIC, extension = "mp3")
        val recentItem = UsbRecentMediaItem(
            uriString = song.uriString,
            rootTreeUri = root.treeUri,
            name = song.name,
            category = UsbFileCategory.MUSIC,
            extension = "mp3",
            mimeType = "audio/mpeg",
            metadataSummary = "Road Artist • 3:30"
        )
        val offlineRecent = UsbRecentMediaItem(
            uriString = "u://old",
            rootTreeUri = "content://usb/tree/disconnected",
            name = "OldTrip.mp4",
            category = UsbFileCategory.VIDEO,
            extension = "mp4",
            mimeType = "video/mp4"
        )

        composeTestRule.setContent {
            val detailsState = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf<UsbFileEntry?>(song)
            }
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                UsbFileCentreScreenContent(
                    uiState = UsbFileCentreUiState(
                        connectionStatus = UsbConnectionStatus.CONNECTED_READY,
                        statusMessage = "Browsing USB storage: Creta USB",
                        linkedRoots = listOf(root),
                        activeRoot = root,
                        breadcrumbs = listOf(UsbFolderBreadcrumb("USB-1:", "Creta USB")),
                        entries = listOf(song),
                        recentMedia = listOf(recentItem, offlineRecent),
                        activeFileDetails = detailsState.value,
                        activeFileMetadata = UsbMediaMetadata(
                            title = "Midnight",
                            artist = "Road Artist",
                            album = "Highway Mix",
                            durationMs = 210_000L,
                            bitrateKbps = 320
                        )
                    ),
                    onRefresh = {},
                    onGrantGenericAccess = {},
                    onGrantVolumeAccess = {},
                    onBrowseSingleFile = {},
                    onSelectRoot = {},
                    onRequestRemoveRoot = {},
                    onConfirmRemoveRoot = {},
                    onCancelRemoveRoot = {},
                    onOpenFolder = {},
                    onNavigateUp = { false },
                    onNavigateBreadcrumb = {},
                    onSelectCategory = {},
                    onSearchQueryChange = {},
                    onOpenFile = {},
                    onPhotoPrev = {},
                    onPhotoNext = {},
                    onOpenExternal = {},
                    onOpenDocumentCentre = {},
                    onClosePreview = { detailsState.value = null },
                    onDismissError = {},
                    onDismissNotice = {},
                    onBack = {},
                    onSelectSortOption = { selectedSort = it },
                    onOpenRecentMedia = { openedRecent = it },
                    onClearRecentMedia = { clearedRecent = true },
                    onToggleAutoRefresh = { toggledAutoRefresh = it },
                    onOpenMediaCenter = { openedMediaCenter = true }
                )
            }
        }

        // Metadata dialog displays embedded tags without closing first
        composeTestRule.onNodeWithTag("usb_file_details_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Artist: Road Artist").assertIsDisplayed()
        composeTestRule.onNodeWithText("Duration: 3:30").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()

        // Wait for dialog dismissal check
        composeTestRule.onNodeWithTag("usb_centre_media_center_button").performClick()
        assertTrue(openedMediaCenter)

        composeTestRule.onNodeWithTag("usb_recent_item_0").performScrollTo().performClick()
        assertEquals("Midnight.mp3", openedRecent?.name)
        composeTestRule.onNodeWithText("Drive disconnected").assertIsDisplayed()

        composeTestRule.onNodeWithTag("usb_recent_clear_button").performClick()
        assertTrue(clearedRecent)

        composeTestRule.onNodeWithTag("usb_sort_size_largest").performScrollTo().performClick()
        assertEquals(UsbSortOption.SIZE_LARGEST, selectedSort)

        composeTestRule.onNodeWithTag("usb_pref_auto_refresh_chip").performScrollTo().performClick()
        assertEquals(false, toggledAutoRefresh)
    }
}
