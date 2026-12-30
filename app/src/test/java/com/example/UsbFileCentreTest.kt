package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.usb.UsbFileCentreScreenContent
import com.example.usb.FolderListResult
import com.example.usb.TextPreviewResult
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
import com.example.usb.UsbLinkedRoot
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
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class UsbFileCentreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUsbFileCentreRepository(
        context: Context,
        var roots: MutableList<UsbLinkedRoot> = mutableListOf(),
        var devices: List<UsbDetectedDevice> = emptyList(),
        var childrenByDocId: Map<String, FolderListResult> = emptyMap(),
        var textPreviewResult: Result<TextPreviewResult> = Result.success(TextPreviewResult("Service OK", false))
    ) : UsbFileCentreRepository(context) {
        var simulateRemoved = false

        override fun loadLinkedRoots(): List<UsbLinkedRoot> = roots.toList()

        override fun saveLinkedRoots(roots: List<UsbLinkedRoot>) {
            this.roots = roots.toMutableList()
        }

        override fun detectDevicesAndRefreshRoots(
            linkedRoots: List<UsbLinkedRoot>
        ): Pair<List<UsbDetectedDevice>, List<UsbLinkedRoot>> {
            return if (simulateRemoved) {
                emptyList<UsbDetectedDevice>() to linkedRoots.map { it.copy(isAvailable = false) }
            } else {
                devices to linkedRoots.map { it.copy(isAvailable = true) }
            }
        }

        override fun getRootDocumentId(treeUriString: String): String = "USB-1234:"

        override suspend fun listDirectoryChildren(
            rootTreeUriString: String,
            parentDocumentId: String
        ): FolderListResult {
            return if (simulateRemoved) {
                FolderListResult.AccessLost("USB drive removed.")
            } else {
                childrenByDocId[parentDocumentId] ?: FolderListResult.Success(emptyList(), "USB-1234:")
            }
        }

        override suspend fun readTextPreview(uriString: String, maxBytes: Int): Result<TextPreviewResult> =
            textPreviewResult

        override suspend fun loadPhotoBitmap(uriString: String, maxDimensionPx: Int): Bitmap? = null

        override fun registerStorageMonitor(
            onStorageMounted: () -> Unit,
            onStorageRemoved: () -> Unit
        ): BroadcastReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: android.content.Intent?) {}
        }

        override fun unregisterStorageMonitor(receiver: BroadcastReceiver?) {}
    }

    @Test
    fun classifierDetectsAllMediaTypesAndFormatsSizesProperly() {
        assertEquals(UsbFileCategory.MUSIC, UsbFileCentreClassifier.classify("audio/mpeg", "drive.mp3", false))
        assertEquals(UsbFileCategory.MUSIC, UsbFileCentreClassifier.classify(null, "mix.flac", false))
        assertEquals(UsbFileCategory.VIDEO, UsbFileCentreClassifier.classify("video/mp4", "trip.mp4", false))
        assertEquals(UsbFileCategory.VIDEO, UsbFileCentreClassifier.classify("application/octet-stream", "dash.mkv", false))
        assertEquals(UsbFileCategory.PHOTOS, UsbFileCentreClassifier.classify("image/jpeg", "creta.jpg", false))
        assertEquals(UsbFileCategory.DOCUMENTS, UsbFileCentreClassifier.classify("application/pdf", "insurance.pdf", false))
        assertEquals(UsbFileCategory.DOCUMENTS, UsbFileCentreClassifier.classify("text/csv", "mileage.csv", false))
        assertEquals(UsbFileCategory.OTHER, UsbFileCentreClassifier.classify("application/zip", "archive.zip", false))
        assertEquals(UsbFileCategory.ALL, UsbFileCentreClassifier.classify(null, "Music", true))

        assertTrue(UsbFileCentreClassifier.isTextPreviewable(
            UsbFileEntry("u", "d", "r", "notes.txt", "text/plain", false, extension = "txt")
        ))
        assertFalse(UsbFileCentreClassifier.isTextPreviewable(
            UsbFileEntry("u", "d", "r", "rc.pdf", "application/pdf", false, extension = "pdf")
        ))

        assertEquals("512 B", UsbFileCentreClassifier.formatBytes(512L))
        assertEquals("2.0 KB", UsbFileCentreClassifier.formatBytes(2048L))
        assertEquals("1.5 MB", UsbFileCentreClassifier.formatBytes(1_572_864L))
        assertEquals("2.00 GB", UsbFileCentreClassifier.formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun storeRoundTripsLinkedRootsAndHandlesCorruptJson() {
        val roots = listOf(
            UsbLinkedRoot(
                treeUri = "content://com.android.externalstorage.documents/tree/ABCD-1234%3A",
                label = "SanDisk USB",
                isRemovableUsb = true,
                volumeUuid = "ABCD-1234",
                addedAtEpochMs = 1_700_000_000_000L
            )
        )
        val encoded = UsbFileCentreStore.encodeRoots(roots)
        val decoded = UsbFileCentreStore.decodeRoots(encoded)
        assertEquals(1, decoded.size)
        assertEquals("SanDisk USB", decoded[0].label)
        assertTrue(decoded[0].isRemovableUsb)
        assertEquals("ABCD-1234", decoded[0].volumeUuid)

        assertTrue(UsbFileCentreStore.decodeRoots("{corrupt").isEmpty())
        assertTrue(UsbFileCentreStore.decodeRoots(null).isEmpty())
    }

    @Test
    fun controllerHandlesUsbRemovalSafelyWithoutCrashingOrLeavingStalePreview() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = UsbLinkedRoot(
            treeUri = "content://com.android.externalstorage.documents/tree/USB-1234%3A",
            label = "RoadTrip USB",
            isRemovableUsb = true,
            isAvailable = true,
            volumeUuid = "USB-1234"
        )
        val docEntry = UsbFileEntry(
            uriString = "content://doc/readme",
            documentId = "USB-1234:readme.txt",
            rootTreeUri = root.treeUri,
            name = "readme.txt",
            mimeType = "text/plain",
            isDirectory = false,
            sizeBytes = 120L,
            category = UsbFileCategory.DOCUMENTS,
            extension = "txt"
        )
        val repo = FakeUsbFileCentreRepository(
            context = context,
            roots = mutableListOf(root),
            devices = listOf(
                UsbDetectedDevice(
                    id = "USB-1234",
                    label = "RoadTrip USB",
                    isRemovableUsb = true,
                    isMounted = true,
                    isLinked = true,
                    linkedTreeUri = root.treeUri,
                    storageInfo = UsbStorageInfo(16_000_000_000L, 8_000_000_000L, 8_000_000_000L)
                )
            ),
            childrenByDocId = mapOf(
                "USB-1234:" to FolderListResult.Success(listOf(docEntry), "USB-1234:")
            )
        )
        val controller = UsbFileCentreController(context, repo)
        controller.start()
        assertEquals(UsbConnectionStatus.CONNECTED_READY, controller.uiState.value.connectionStatus)

        controller.openDocumentPreview(docEntry)
        assertEquals("readme.txt", controller.uiState.value.activeDocumentPreview?.name)

        // Simulate physical USB unplugging mid-session
        repo.simulateRemoved = true
        controller.handleUsbRemoved()

        val state = controller.uiState.value
        assertEquals(UsbConnectionStatus.REMOVED, state.connectionStatus)
        assertNull(state.activeRoot)
        assertNull(state.activeDocumentPreview)
        assertNull(state.activePhotoPreview)
        assertTrue(state.entries.isEmpty())
        assertFalse(state.isLoading)
        controller.destroy()
    }

    @Test
    fun screenDisplaysHonestEmptyStateFilesFoldersCategoriesAndCallbacks() {
        var openedFile: UsbFileEntry? = null
        var openedFolder: UsbFileEntry? = null
        var refreshed = false
        var grantedAccess = false
        var selectedCategory: UsbFileCategory? = null
        var searchVal = ""

        val root = UsbLinkedRoot(
            treeUri = "content://usb/tree/1",
            label = "Creta USB",
            isRemovableUsb = true,
            storageInfo = UsbStorageInfo(32L * 1024 * 1024 * 1024, 20L * 1024 * 1024 * 1024, 12L * 1024 * 1024 * 1024)
        )
        val folder = UsbFileEntry("uri://f1", "d1", root.treeUri, "Albums", "vnd.android.document/directory", true)
        val song = UsbFileEntry("uri://s1", "d2", root.treeUri, "Cruising.mp3", "audio/mpeg", false, 4_200_000L, category = UsbFileCategory.MUSIC, extension = "mp3")
        val video = UsbFileEntry("uri://v1", "d3", root.treeUri, "Dashcam.mp4", "video/mp4", false, 52_000_000L, category = UsbFileCategory.VIDEO, extension = "mp4")

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                UsbFileCentreScreenContent(
                    uiState = UsbFileCentreUiState(
                        connectionStatus = UsbConnectionStatus.CONNECTED_READY,
                        statusMessage = "Browsing USB storage: Creta USB",
                        detectedDevices = listOf(
                            UsbDetectedDevice(
                                id = "USB-1",
                                label = "Creta USB",
                                isRemovableUsb = true,
                                isMounted = true,
                                isLinked = true,
                                storageInfo = root.storageInfo,
                                detailText = "Removable USB"
                            )
                        ),
                        linkedRoots = listOf(root),
                        activeRoot = root,
                        breadcrumbs = listOf(UsbFolderBreadcrumb("USB-1:", "Creta USB")),
                        entries = listOf(folder, song, video)
                    ),
                    onRefresh = { refreshed = true },
                    onGrantGenericAccess = { grantedAccess = true },
                    onGrantVolumeAccess = {},
                    onBrowseSingleFile = {},
                    onSelectRoot = {},
                    onRequestRemoveRoot = {},
                    onConfirmRemoveRoot = {},
                    onCancelRemoveRoot = {},
                    onOpenFolder = { openedFolder = it },
                    onNavigateUp = { false },
                    onNavigateBreadcrumb = {},
                    onSelectCategory = { selectedCategory = it },
                    onSearchQueryChange = { searchVal = it },
                    onOpenFile = { openedFile = it },
                    onPhotoPrev = {},
                    onPhotoNext = {},
                    onOpenExternal = {},
                    onOpenDocumentCentre = {},
                    onClosePreview = {},
                    onDismissError = {},
                    onDismissNotice = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("usb_file_centre_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_connection_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_entry_albums").assertIsDisplayed().performClick()
        assertEquals("Albums", openedFolder?.name)

        composeTestRule.onNodeWithTag("usb_entry_cruising.mp3").performClick()
        assertEquals("Cruising.mp3", openedFile?.name)

        composeTestRule.onNodeWithTag("usb_category_video").performScrollTo().performClick()
        assertEquals(UsbFileCategory.VIDEO, selectedCategory)

        composeTestRule.onNodeWithTag("usb_search_input").performTextInput("dash")
        assertEquals("dash", searchVal)

        composeTestRule.onNodeWithTag("usb_centre_refresh_button").performClick()
        assertTrue(refreshed)

        composeTestRule.onNodeWithTag("usb_centre_grant_access_button").performClick()
        assertTrue(grantedAccess)
    }

    @Test
    fun screenShowsHonestEmptyStateWhenNoUsbConnected() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                UsbFileCentreScreenContent(
                    uiState = UsbFileCentreUiState(),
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
                    onClosePreview = {},
                    onDismissError = {},
                    onDismissNotice = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("usb_empty_no_drive_card").assertIsDisplayed()
    }

    @Test
    fun quickSettingsShowsUsbFileCentreTile() {
        var openedUsb = false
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
                    onOpenAmbientStudio = {},
                    onOpenUsbFileCentre = { openedUsb = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("quick_settings_usb_file_centre_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedUsb)
    }
}
