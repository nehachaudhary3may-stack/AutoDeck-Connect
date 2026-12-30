package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.gallery.GalleryActiveSource
import com.example.gallery.PhotoGalleryFolderCard
import com.example.gallery.PhotoGalleryFormatter
import com.example.gallery.PhotoGalleryItem
import com.example.gallery.PhotoGallerySorter
import com.example.gallery.PhotoGalleryStore
import com.example.gallery.PhotoGalleryUiState
import com.example.gallery.PhotoSortOrder
import com.example.gallery.PhotoViewMode
import com.example.gallery.SlideshowInterval
import com.example.ui.gallery.PhotoGalleryStudioContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.usb.UsbLinkedRoot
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
class PhotoGalleryStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleItems = listOf(
        PhotoGalleryItem(
            uriString = "content://media/picker/1",
            documentId = "doc_1",
            rootTreeUri = "content://usb/tree",
            name = "zebra.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 512_000L,
            lastModifiedMs = 1_700_000_000_000L,
            relativeFolder = "Roadtrip"
        ),
        PhotoGalleryItem(
            uriString = "content://media/picker/2",
            documentId = "doc_2",
            rootTreeUri = "content://usb/tree",
            name = "Alpha.png",
            mimeType = "image/png",
            sizeBytes = 2_500_000L,
            lastModifiedMs = 1_750_000_000_000L,
            relativeFolder = "Roadtrip"
        ),
        PhotoGalleryItem(
            uriString = "content://media/picker/3",
            documentId = "doc_3",
            rootTreeUri = "",
            name = "middle.webp",
            mimeType = "image/webp",
            sizeBytes = 1_024_000L,
            lastModifiedMs = 1_725_000_000_000L,
            relativeFolder = "Picked Photos",
            isPickedPhoto = true,
            isAvailable = false
        )
    )

    @Test
    fun photoGallerySorter_sortsByNewestOldestNameAndSize() {
        assertEquals(
            listOf("Alpha.png", "middle.webp", "zebra.jpg"),
            PhotoGallerySorter.sort(sampleItems, PhotoSortOrder.NEWEST).map { it.name }
        )
        assertEquals(
            listOf("zebra.jpg", "middle.webp", "Alpha.png"),
            PhotoGallerySorter.sort(sampleItems, PhotoSortOrder.OLDEST).map { it.name }
        )
        assertEquals(
            listOf("Alpha.png", "middle.webp", "zebra.jpg"),
            PhotoGallerySorter.sort(sampleItems, PhotoSortOrder.NAME_ASC).map { it.name }
        )
        assertEquals(
            listOf("zebra.jpg", "middle.webp", "Alpha.png"),
            PhotoGallerySorter.sort(sampleItems, PhotoSortOrder.NAME_DESC).map { it.name }
        )
        assertEquals(
            listOf("Alpha.png", "middle.webp", "zebra.jpg"),
            PhotoGallerySorter.sort(sampleItems, PhotoSortOrder.LARGEST).map { it.name }
        )
    }

    @Test
    fun photoGalleryFormatter_formatsSizeAndDate() {
        assertEquals("Unknown size", PhotoGalleryFormatter.formatSize(0L))
        assertEquals("500 KB", PhotoGalleryFormatter.formatSize(512_000L))
        assertEquals("2.4 MB", PhotoGalleryFormatter.formatSize(2_516_582L))
        assertEquals("1.00 GB", PhotoGalleryFormatter.formatSize(1024L * 1024L * 1024L))
        assertEquals("Date unavailable", PhotoGalleryFormatter.formatDate(0L))
        assertTrue(PhotoGalleryFormatter.formatDate(1_750_000_000_000L).contains("2025"))
    }

    @Test
    fun photoGalleryStore_roundTripsPickedPhotosAndStartsEmpty() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("autodeck_photo_gallery_store", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val store = PhotoGalleryStore(context)
        assertTrue(store.loadPickedPhotos().isEmpty())

        val toSave = listOf(
            sampleItems[0].copy(isPickedPhoto = true, rootTreeUri = ""),
            sampleItems[0].copy(isPickedPhoto = true, rootTreeUri = ""), // duplicate should be deduped
            sampleItems[2]
        )
        store.savePickedPhotos(toSave)

        val loaded = store.loadPickedPhotos()
        assertEquals(2, loaded.size)
        assertEquals("zebra.jpg", loaded[0].name)
        assertEquals("middle.webp", loaded[1].name)
        assertTrue(loaded.all { it.isPickedPhoto })
    }

    @Test
    fun photoGalleryStudioContent_showsEmptyOnboardingAndFolderControls() {
        var pickedClicked = false
        var addFolderClicked = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(Modifier.size(width = 1280.dp, height = 720.dp)) {
                    PhotoGalleryStudioContent(
                        state = PhotoGalleryUiState(),
                        viewerBitmap = null,
                        loadThumbnail = { null },
                        onBack = {},
                        onPickPhotos = { pickedClicked = true },
                        onAddFolder = { addFolderClicked = true },
                        onConnectVolume = {},
                        onRefresh = {},
                        onSelectAllLinked = {},
                        onSelectPickedOnly = {},
                        onSelectRoot = {},
                        onRequestRemoveRoot = {},
                        onCancelRemoveRoot = {},
                        onConfirmRemoveRoot = {},
                        onSetSortOrder = {},
                        onSetViewMode = {},
                        onOpenSubfolder = {},
                        onNavigateBreadcrumb = {},
                        onOpenViewerAt = {},
                        onCloseViewer = {},
                        onStepViewer = {},
                        onToggleSlideshow = {},
                        onSelectInterval = {},
                        onToggleLoop = {},
                        onOpenExternal = {},
                        onRemovePickedPhoto = {},
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("photo_gallery_studio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_empty_state_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_pick_photos_button").performClick()
        composeTestRule.onNodeWithTag("gallery_add_folder_button").performClick()
        assertTrue(pickedClicked)
        assertTrue(addFolderClicked)
    }

    @Test
    fun photoGalleryStudioContent_displaysGridSortFoldersViewerSlideshowAndMissingState() {
        val usbRoot = UsbLinkedRoot(
            treeUri = "content://usb/tree",
            label = "CretaUSB",
            isRemovableUsb = true,
            isAvailable = true,
            volumeUuid = "usb_1"
        )
        val folderCard = PhotoGalleryFolderCard(
            documentId = "folder_roadtrip",
            name = "Roadtrip",
            rootTreeUri = usbRoot.treeUri
        )

        val stateHolder = mutableStateOf(
            PhotoGalleryUiState(
                linkedRoots = listOf(usbRoot),
                activeSource = GalleryActiveSource.ALL_LINKED,
                viewMode = PhotoViewMode.FOLDERS,
                subfolders = listOf(folderCard),
                photos = sampleItems,
                pickedPhotos = listOf(sampleItems[2]),
                sortOrder = PhotoSortOrder.NEWEST
            )
        )
        var openedFolderName: String? = null
        var confirmedUnlink = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                val state = stateHolder.value
                Box(Modifier.size(width = 1280.dp, height = 720.dp)) {
                    PhotoGalleryStudioContent(
                        state = state,
                        viewerBitmap = null,
                        loadThumbnail = { null },
                        onBack = {},
                        onPickPhotos = {},
                        onAddFolder = {},
                        onConnectVolume = {},
                        onRefresh = {},
                        onSelectAllLinked = {},
                        onSelectPickedOnly = {},
                        onSelectRoot = {},
                        onRequestRemoveRoot = { stateHolder.value = state.copy(pendingRemoveRoot = it) },
                        onCancelRemoveRoot = { stateHolder.value = state.copy(pendingRemoveRoot = null) },
                        onConfirmRemoveRoot = {
                            confirmedUnlink = true
                            stateHolder.value = state.copy(pendingRemoveRoot = null)
                        },
                        onSetSortOrder = { stateHolder.value = state.copy(sortOrder = it) },
                        onSetViewMode = { stateHolder.value = state.copy(viewMode = it) },
                        onOpenSubfolder = { openedFolderName = it.name },
                        onNavigateBreadcrumb = {},
                        onOpenViewerAt = { idx ->
                            val missing = state.visiblePhotos.getOrNull(idx)?.isAvailable == false
                            stateHolder.value = state.copy(viewerIndex = idx, viewerIsMissing = missing)
                        },
                        onCloseViewer = {
                            stateHolder.value = state.copy(viewerIndex = null, isSlideshowPlaying = false)
                        },
                        onStepViewer = { delta ->
                            val cur = state.viewerIndex ?: return@PhotoGalleryStudioContent
                            val next = (cur + delta).coerceIn(0, state.visiblePhotos.lastIndex)
                            stateHolder.value = state.copy(
                                viewerIndex = next,
                                viewerIsMissing = !state.visiblePhotos[next].isAvailable
                            )
                        },
                        onToggleSlideshow = {
                            stateHolder.value = state.copy(isSlideshowPlaying = !state.isSlideshowPlaying)
                        },
                        onSelectInterval = { stateHolder.value = state.copy(slideshowInterval = it) },
                        onToggleLoop = { stateHolder.value = state.copy(slideshowLoop = !state.slideshowLoop) },
                        onOpenExternal = {},
                        onRemovePickedPhoto = {},
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("gallery_thumbnail_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_folder_card_Roadtrip").assertIsDisplayed().performClick()
        assertEquals("Roadtrip", openedFolderName)

        composeTestRule.onNodeWithTag("gallery_sort_name_asc").performScrollTo().performClick()
        assertEquals(PhotoSortOrder.NAME_ASC, stateHolder.value.sortOrder)

        composeTestRule.onNodeWithTag("gallery_thumb_card_middle.webp").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("gallery_fullscreen_viewer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_missing_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gallery_viewer_remove_missing_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("gallery_slideshow_toggle_button").performClick()
        assertTrue(stateHolder.value.isSlideshowPlaying)

        composeTestRule.onNodeWithTag("gallery_interval_8s").performClick()
        assertEquals(SlideshowInterval.RELAXED, stateHolder.value.slideshowInterval)

        composeTestRule.onNodeWithTag("gallery_viewer_close_button").performClick()
        assertFalse(stateHolder.value.isSlideshowPlaying)

        // Verify unlink confirmation dialog flow
        stateHolder.value = stateHolder.value.copy(pendingRemoveRoot = usbRoot)
        composeTestRule.onNodeWithTag("gallery_confirm_unlink_button").assertIsDisplayed().performClick()
        assertTrue(confirmedUnlink)
    }
}
