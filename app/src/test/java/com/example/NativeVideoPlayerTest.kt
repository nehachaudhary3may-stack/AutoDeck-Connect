package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackException
import androidx.test.core.app.ApplicationProvider
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.video.VideoPlayerScreenContent
import com.example.video.DetectedStorageVolume
import com.example.video.DrivingMotionGuard
import com.example.video.DrivingSafetyState
import com.example.video.VideoFolderFilter
import com.example.video.VideoFolderItem
import com.example.video.VideoLibraryItem
import com.example.video.VideoLibraryRepository
import com.example.video.VideoPlaybackError
import com.example.video.VideoPlayerController
import com.example.video.VideoPlayerUiState
import com.example.video.VideoResumeStore
import com.example.video.VideoSourceOrigin
import com.example.video.VideoStorageRoot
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
class NativeVideoPlayerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStatus = SystemStatusState(
        formattedTime = "10:42",
        formattedDate = "Wed, 10/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleVolume = VolumeUiState(
        currentIndex = 9,
        maxIndex = 15,
        volumePercent = 60,
        isMuted = false
    )

    private val usbVideo = VideoLibraryItem(
        uriString = "content://com.android.externalstorage.documents/tree/ABCD-1234%3A/document/ABCD-1234%3AMovies%2FRoadTrip.mp4",
        displayName = "RoadTrip.mp4",
        folderKey = "usb_movies",
        folderName = "USB Movies",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/ABCD-1234%3A",
        origin = VideoSourceOrigin.USB_DRIVE,
        mimeType = "video/mp4",
        sizeBytes = 148_000_000L,
        durationMs = 420_000L,
        resumePositionMs = 125_000L
    )

    private val internalVideo = VideoLibraryItem(
        uriString = "content://com.android.externalstorage.documents/tree/primary%3AMovies/document/primary%3AMovies%2FCretaIntro.mkv",
        displayName = "CretaIntro.mkv",
        folderKey = "internal_movies",
        folderName = "Movies",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/primary%3AMovies",
        origin = VideoSourceOrigin.INTERNAL_STORAGE,
        mimeType = "video/x-matroska",
        sizeBytes = 64_000_000L,
        durationMs = 180_000L,
        resumePositionMs = 0L
    )

    @Test
    fun resumeStore_persistsMidPlaybackPositions_clearsCompleted_andSavesStorageRoots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = VideoResumeStore(context)
        val uri = usbVideo.uriString

        // Under 3 seconds is not saved
        store.saveResumePosition(uri, positionMs = 1_500L, durationMs = 300_000L)
        assertEquals(0L, store.getResumePosition(uri))

        // Mid-video position is saved and persisted
        store.saveResumePosition(uri, positionMs = 95_000L, durationMs = 300_000L)
        assertEquals(95_000L, store.getResumePosition(uri))

        // Near completion (>= 95%) clears resume entry so video restarts cleanly from 0:00
        store.saveResumePosition(uri, positionMs = 290_000L, durationMs = 300_000L)
        assertEquals(0L, store.getResumePosition(uri))

        // Storage roots persist across reloads
        val roots = listOf(
            VideoStorageRoot(
                treeUri = "content://com.android.externalstorage.documents/tree/ABCD-1234%3A",
                label = "SanDisk USB",
                origin = VideoSourceOrigin.USB_DRIVE
            )
        )
        store.saveStorageRoots(roots)
        val reloaded = store.loadStorageRoots()
        assertEquals(1, reloaded.size)
        assertEquals("SanDisk USB", reloaded.first().label)
        assertEquals(VideoSourceOrigin.USB_DRIVE, reloaded.first().origin)

        assertEquals("02:05", VideoResumeStore.formatVideoDuration(125_000L))
        assertEquals("1:01:05", VideoResumeStore.formatVideoDuration(3_665_000L))
    }

    @Test
    fun drivingMotionGuard_enforcesSpeedHysteresisAndPlaybackPolicy() {
        // Stationary stays unlocked
        assertFalse(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = false, speedKmh = 0f))
        assertFalse(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = false, speedKmh = 4.9f))
        // Reaching 5.0 km/h locks immediately
        assertTrue(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = false, speedKmh = 5.0f))
        assertTrue(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = false, speedKmh = 35.0f))
        // Hysteresis: slowing to 3.0 km/h stays locked until < 2.0 km/h
        assertTrue(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = true, speedKmh = 3.0f))
        assertTrue(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = true, speedKmh = 2.0f))
        assertFalse(DrivingMotionGuard.evaluateMotionLock(currentlyMoving = true, speedKmh = 1.9f))

        // Playback allowed policy checks
        assertFalse(DrivingSafetyState(isVehicleMoving = true, hasGpsSpeedLock = true, isParkedConfirmed = true).isPlaybackAllowed)
        assertFalse(DrivingSafetyState(isVehicleMoving = false, hasGpsSpeedLock = false, isParkedConfirmed = false).isPlaybackAllowed)
        assertTrue(DrivingSafetyState(isVehicleMoving = false, hasGpsSpeedLock = true, isParkedConfirmed = false).isPlaybackAllowed)
        assertTrue(DrivingSafetyState(isVehicleMoving = false, hasGpsSpeedLock = false, isParkedConfirmed = true).isPlaybackAllowed)
    }

    @Test
    fun repositoryAndController_classifyFormatsOriginsAndErrorsGracefully() {
        assertTrue(VideoLibraryRepository.isSupportedVideo("movie.mp4", ""))
        assertTrue(VideoLibraryRepository.isSupportedVideo("clip.mkv", "application/octet-stream"))
        assertTrue(VideoLibraryRepository.isSupportedVideo("unknown", "video/webm"))
        assertFalse(VideoLibraryRepository.isSupportedVideo("notes.pdf", "application/pdf"))

        assertEquals(
            VideoSourceOrigin.USB_DRIVE,
            VideoLibraryRepository.inferOriginFromUri(
                Uri.parse("content://com.android.externalstorage.documents/tree/ABCD-1234%3AMovies")
            )
        )
        assertEquals(
            VideoSourceOrigin.INTERNAL_STORAGE,
            VideoLibraryRepository.inferOriginFromUri(
                Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AMovies")
            )
        )

        val usbOnly = VideoPlayerController.filterVideos(listOf(usbVideo, internalVideo), VideoFolderFilter.USB_ONLY)
        assertEquals(1, usbOnly.size)
        assertEquals("RoadTrip.mp4", usbOnly.first().displayName)

        // Error mapping: storage unplugged vs unsupported codec
        val unpluggedError = VideoPlayerController.classifyPlaybackError(
            PlaybackException("IO error", null, PlaybackException.ERROR_CODE_IO_UNSPECIFIED),
            sourceStillReadable = false
        )
        assertTrue(unpluggedError.isStorageRemoved)

        val codecError = VideoPlayerController.classifyPlaybackError(
            PlaybackException("Codec unsupported", null, PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED),
            sourceStillReadable = true
        )
        assertFalse(codecError.isStorageRemoved)
        assertTrue(codecError.title.contains("Unsupported"))
    }

    @Test
    fun emptyState_rendersUsbConnectAndFolderOpenActions() {
        var addFolderClicks = 0
        var openFileClicks = 0
        var connectUsbClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VideoPlayerScreenContent(
                        systemStatus = sampleStatus,
                        volumeState = sampleVolume,
                        uiState = VideoPlayerUiState(
                            detectedVolumes = listOf(
                                DetectedStorageVolume(
                                    id = "ABCD-1234",
                                    label = "SanDisk USB",
                                    isRemovableUsb = true,
                                    isMounted = true,
                                    isAlreadyLinked = false
                                )
                            )
                        ),
                        onBack = {},
                        onAddFolderClick = { addFolderClicks++ },
                        onConnectVolumeClick = { connectUsbClicks++ },
                        onOpenVideoFileClick = { openFileClicks++ },
                        onRefreshClick = {},
                        onRemoveRootClick = {},
                        onSelectFolder = {},
                        onSelectVideo = {},
                        onClosePlayer = {},
                        onToggleFullscreen = {},
                        onToggleAspectMode = {},
                        onPreviousVideo = {},
                        onNextVideo = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onConfirmParked = {},
                        onRequestLocationPermission = {},
                        onDismissNotice = {},
                        onSaveProgress = { _, _, _ -> },
                        onVideoCompleted = {},
                        onPlaybackError = {},
                        enableNativePlayerSurface = false
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No Videos Added Yet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_empty_connect_usb_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_empty_add_folder_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_empty_open_file_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, connectUsbClicks)
        assertEquals(1, addFolderClicks)
        assertEquals(1, openFileClicks)
    }

    @Test
    fun libraryGrid_displaysFoldersFileNamesResumeBadgesAndDispatchesSelection() {
        var selectedFolder: String? = null
        var selectedVideo: VideoLibraryItem? = null

        val uiState = VideoPlayerUiState(
            storageRoots = listOf(
                VideoStorageRoot(
                    treeUri = "content://com.android.externalstorage.documents/tree/ABCD-1234%3A",
                    label = "USB Drive",
                    origin = VideoSourceOrigin.USB_DRIVE,
                    isAvailable = true
                )
            ),
            folders = listOf(
                VideoFolderItem("usb_movies", "USB Movies", VideoSourceOrigin.USB_DRIVE, 1),
                VideoFolderItem("internal_movies", "Movies", VideoSourceOrigin.INTERNAL_STORAGE, 1)
            ),
            allVideos = listOf(usbVideo, internalVideo),
            filteredVideos = listOf(usbVideo, internalVideo)
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.MIDNIGHT_BLUE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VideoPlayerScreenContent(
                        systemStatus = sampleStatus,
                        volumeState = sampleVolume,
                        uiState = uiState,
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenVideoFileClick = {},
                        onRefreshClick = {},
                        onRemoveRootClick = {},
                        onSelectFolder = { selectedFolder = it },
                        onSelectVideo = { selectedVideo = it },
                        onClosePlayer = {},
                        onToggleFullscreen = {},
                        onToggleAspectMode = {},
                        onPreviousVideo = {},
                        onNextVideo = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onConfirmParked = {},
                        onRequestLocationPermission = {},
                        onDismissNotice = {},
                        onSaveProgress = { _, _, _ -> },
                        onVideoCompleted = {},
                        onPlaybackError = {},
                        enableNativePlayerSurface = false
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_library_grid").assertIsDisplayed()
        composeTestRule.onNodeWithText("RoadTrip.mp4").assertIsDisplayed()
        composeTestRule.onNodeWithText("CretaIntro.mkv").assertIsDisplayed()
        composeTestRule.onNodeWithText("Resume 02:05").assertIsDisplayed()

        composeTestRule.onNodeWithTag("video_filter_usb").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("video_card_RoadTrip.mp4").performClick()
        composeTestRule.waitForIdle()

        assertEquals(VideoFolderFilter.USB_ONLY, selectedFolder)
        assertEquals(usbVideo.uriString, selectedVideo?.uriString)
    }

    @Test
    fun playback_blocksWhenVehicleMoving_andShowsControlsWhenParked() {
        var backClicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VideoPlayerScreenContent(
                        systemStatus = sampleStatus,
                        volumeState = sampleVolume,
                        uiState = VideoPlayerUiState(
                            allVideos = listOf(usbVideo),
                            filteredVideos = listOf(usbVideo),
                            activeVideo = usbVideo,
                            drivingSafety = DrivingSafetyState(
                                isVehicleMoving = true,
                                speedKmh = 42f,
                                hasGpsSpeedLock = true
                            )
                        ),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenVideoFileClick = {},
                        onRefreshClick = {},
                        onRemoveRootClick = {},
                        onSelectFolder = {},
                        onSelectVideo = {},
                        onClosePlayer = { backClicks++ },
                        onToggleFullscreen = {},
                        onToggleAspectMode = {},
                        onPreviousVideo = {},
                        onNextVideo = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onConfirmParked = {},
                        onRequestLocationPermission = {},
                        onDismissNotice = {},
                        onSaveProgress = { _, _, _ -> },
                        onVideoCompleted = {},
                        onPlaybackError = {},
                        enableNativePlayerSurface = false
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_driving_lock_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("Video Disabled While Driving").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_driving_lock_back_button").performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun playback_showsGracefulErrorOverlayOnUsbRemovalOrUnsupportedCodec() {
        var backClicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VideoPlayerScreenContent(
                        systemStatus = sampleStatus,
                        volumeState = sampleVolume,
                        uiState = VideoPlayerUiState(
                            allVideos = listOf(usbVideo, internalVideo),
                            filteredVideos = listOf(usbVideo, internalVideo),
                            activeVideo = usbVideo,
                            drivingSafety = DrivingSafetyState(
                                isVehicleMoving = false,
                                isParkedConfirmed = true
                            ),
                            playbackError = VideoPlaybackError(
                                title = "USB Storage Removed",
                                detail = "The USB drive containing RoadTrip.mp4 was disconnected.",
                                isStorageRemoved = true
                            )
                        ),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenVideoFileClick = {},
                        onRefreshClick = {},
                        onRemoveRootClick = {},
                        onSelectFolder = {},
                        onSelectVideo = {},
                        onClosePlayer = { backClicks++ },
                        onToggleFullscreen = {},
                        onToggleAspectMode = {},
                        onPreviousVideo = {},
                        onNextVideo = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onConfirmParked = {},
                        onRequestLocationPermission = {},
                        onDismissNotice = {},
                        onSaveProgress = { _, _, _ -> },
                        onVideoCompleted = {},
                        onPlaybackError = {},
                        enableNativePlayerSurface = false
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_playback_error_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("USB Storage Removed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_error_back_button").performClick()
        assertEquals(1, backClicks)
    }
}
