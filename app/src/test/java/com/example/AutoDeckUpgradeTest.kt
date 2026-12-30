package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerUiState
import com.example.camera.AvailableCameraInfo
import com.example.camera.VehicleCameraUiState
import com.example.data.LauncherPreferences
import com.example.launcher.InstalledApp
import com.example.media.MediaUiState
import com.example.music.MusicSourceFilter
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicUiState
import com.example.notifications.SmartNotificationUiState
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.drawer.AppDrawerScreen
import com.example.ui.drivemode.CameraAutoReturnMode
import com.example.ui.drivemode.DriveModeScreenContent
import com.example.ui.music.UsbMusicPlayerScreenContent
import com.example.ui.notifications.SmartNotificationPanelOverlay
import com.example.ui.settings.ThemeCustomizationSection
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDeckUpgradeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystem = SystemStatusState(
        formattedTime = "17:45",
        formattedDate = "Thu, 17/12",
        isWifiConnected = true,
        isBluetoothEnabled = true,
        isBluetoothConnected = true,
        isPhoneConnected = true,
        isWifiEnabled = true,
        isHotspotEnabled = false,
        isBatteryPresent = true,
        batteryPercent = 88,
        isBatteryCharging = true
    )

    private val sampleVolume = VolumeUiState(
        currentIndex = 9,
        maxIndex = 15,
        volumePercent = 60,
        isMuted = false
    )

    private val sampleApps = (1..14).map { idx ->
        InstalledApp(
            packageName = "com.demo.app$idx",
            activityName = "com.demo.app$idx.MainActivity",
            label = "Creta App $idx",
            icon = null
        )
    }

    @Test
    fun driveModeScreen_displaysShortcutsTelemetryAndHonestCameraAvailability() {
        var mapsClicks = 0
        var phoneClicks = 0
        var playPauseClicks = 0
        var grantPermClicks = 0
        var selectedMode = CameraAutoReturnMode.AUTO_10S

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                var modeState by remember { mutableStateOf(CameraAutoReturnMode.AUTO_10S) }
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DriveModeScreenContent(
                        systemStatus = sampleSystem,
                        mediaState = MediaUiState(
                            isActiveSession = true,
                            trackTitle = "Midnight Drive",
                            artistName = "AutoDeck Band",
                            isPlaying = true
                        ),
                        brightnessState = BrightnessUiState(percent = 70, canWriteSystemSettings = true),
                        telemetry = TripTelemetryState(
                            gpsStatus = TripGpsStatus.LIVE,
                            currentSpeedKmh = 54.0f,
                            distanceKm = 18.4f,
                            elapsedMs = 1_260_000L,
                            hasGpsFix = true
                        ),
                        cameraState = VehicleCameraUiState(
                            hasCameraPermission = false,
                            availableCameras = listOf(
                                AvailableCameraInfo(
                                    cameraId = "0",
                                    lensFacing = 2,
                                    label = "USB Vehicle Camera"
                                )
                            ),
                            selectedCameraId = "0"
                        ),
                        isCameraPanelOpen = false,
                        autoReturnMode = modeState,
                        remainingSeconds = 0,
                        onBack = {},
                        onOpenMaps = { mapsClicks++ },
                        onOpenMusicSources = {},
                        onOpenBluetoothDialer = { phoneClicks++ },
                        onMediaPlayPause = { playPauseClicks++ },
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onBrightnessPercentChange = {},
                        onToggleCameraPreview = {},
                        onRequestCameraPermission = { grantPermClicks++ },
                        onSwitchCamera = {},
                        onSelectAutoReturnMode = {
                            modeState = it
                            selectedMode = it
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drive_mode_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_mode_telemetry_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_mode_camera_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drive_mode_maps_button").performClick()
        composeTestRule.onNodeWithTag("drive_mode_phone_button").performClick()
        composeTestRule.onNodeWithTag("drive_mode_media_play_pause").performClick()
        composeTestRule.onNodeWithTag("drive_mode_camera_grant_perm").performClick()
        composeTestRule.onNodeWithTag("drive_mode_camera_timer_auto_20s").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, mapsClicks)
        assertEquals(1, phoneClicks)
        assertEquals(1, playPauseClicks)
        assertEquals(1, grantPermClicks)
        assertEquals(CameraAutoReturnMode.AUTO_20S, selectedMode)
    }

    @Test
    fun driveModeScreen_showsHonestUnavailableMessageWhenNoCameraDetected() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DriveModeScreenContent(
                        systemStatus = sampleSystem,
                        mediaState = MediaUiState(),
                        brightnessState = BrightnessUiState(percent = 75, canWriteSystemSettings = false),
                        telemetry = TripTelemetryState(gpsStatus = TripGpsStatus.SEARCHING),
                        cameraState = VehicleCameraUiState(
                            hasCameraPermission = true,
                            availableCameras = emptyList()
                        ),
                        onBack = {},
                        onOpenMaps = {},
                        onOpenMusicSources = {},
                        onOpenBluetoothDialer = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onBrightnessPercentChange = {},
                        onToggleCameraPreview = {},
                        onRequestCameraPermission = {},
                        onSwitchCamera = {},
                        onSelectAutoReturnMode = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drive_mode_camera_unavailable_notice").assertIsDisplayed()
    }

    @Test
    fun smartNotificationPanel_rendersQuickControlsAndDispatchesQuickActions() {
        var wifiClicks = 0
        var btClicks = 0
        var hotspotClicks = 0
        var mediaPlayClicks = 0
        var muteClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    SmartNotificationPanelOverlay(
                        visible = true,
                        state = SmartNotificationUiState(
                            isEnabled = true,
                            hasNotificationAccess = true
                        ),
                        installedApps = sampleApps,
                        onDismiss = {},
                        onClearOne = {},
                        onClearAll = {},
                        onToggleHideSensitive = {},
                        onUpdateAppFilter = { _, _ -> },
                        onOpenNotificationAccessSettings = {},
                        systemStatus = sampleSystem,
                        brightnessState = BrightnessUiState(percent = 80, canWriteSystemSettings = false),
                        volumeState = sampleVolume,
                        usbStorageCount = 1,
                        mediaState = MediaUiState(
                            isActiveSession = true,
                            trackTitle = "Highway Breeze",
                            artistName = "Creta FM",
                            isPlaying = true
                        ),
                        onToggleWifiClick = { wifiClicks++ },
                        onOpenBluetoothSettingsClick = { btClicks++ },
                        onOpenHotspotSettingsClick = { hotspotClicks++ },
                        onToggleVolumeMute = { muteClicks++ },
                        onMediaPlayPause = { mediaPlayClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_notification_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_controls_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_wifi_chip").performClick()
        composeTestRule.onNodeWithTag("quick_bluetooth_chip").performClick()
        composeTestRule.onNodeWithTag("quick_hotspot_chip").performClick()
        composeTestRule.onNodeWithTag("quick_volume_mute_button").performClick()
        composeTestRule.onNodeWithTag("quick_music_mini_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_music_play_pause_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, wifiClicks)
        assertEquals(1, btClicks)
        assertEquals(1, hotspotClicks)
        assertEquals(1, muteClicks)
        assertEquals(1, mediaPlayClicks)
    }

    @Test
    fun appDrawer_supportsFavouritesRecentsPagerDotsDriveModeAndOrganizeMode() {
        var driveModeClicks = 0
        var toggledFavoritePkg: String? = null
        var toggledHiddenPkg: String? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AppDrawerScreen(
                        systemStatus = sampleSystem,
                        installedApps = sampleApps,
                        isLoadingApps = false,
                        onBackToHome = {},
                        onAppClick = {},
                        onAndroidSettingsClick = {},
                        onAutoDeckSettingsClick = {},
                        favoriteAppPackages = listOf("com.demo.app1", "com.demo.app2"),
                        recentAppPackages = listOf("com.demo.app3"),
                        hiddenAppPackages = emptySet(),
                        onToggleFavorite = { toggledFavoritePkg = it },
                        onMoveFavorite = { _, _ -> },
                        onToggleHidden = { toggledHiddenPkg = it },
                        onOpenDriveMode = { driveModeClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_drawer_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_favourites_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_recent_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_pager_dots").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_drive_mode_button").performClick()
        composeTestRule.onNodeWithTag("drawer_organize_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawer_pin_button_com.demo.app4").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("drawer_hide_button_com.demo.app4").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, driveModeClicks)
        assertEquals("com.demo.app4", toggledFavoritePkg)
        assertEquals("com.demo.app4", toggledHiddenPkg)
    }

    @Test
    fun themeCustomizationSection_displaysWallpaperControlsAndDispatchesResetAndClear() {
        var clearWallpaperClicks = 0
        var resetDefaultClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Column(
                    modifier = Modifier
                        .size(width = 1000.dp, height = 720.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    ThemeCustomizationSection(
                        preferences = LauncherPreferences(
                            themeId = AutoDeckThemeId.BEIGE,
                            customWallpaperPath = "/data/user/0/com.example/files/custom_wallpaper.jpg",
                            wallpaperDimPercent = 40
                        ),
                        onApplyTheme = { _, _ -> },
                        onApplyCustomTheme = {},
                        onImportWallpaper = {},
                        onClearWallpaper = { clearWallpaperClicks++ },
                        onWallpaperDimChange = {},
                        onResetThemeToDefault = { resetDefaultClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_choose_wallpaper_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_wallpaper_dim_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_clear_wallpaper_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("theme_reset_default_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, clearWallpaperClicks)
        assertEquals(1, resetDefaultClicks)
    }

    @Test
    fun usbMusicPlayer_sourceFiltersToggleBetweenUsbAndLocalDeviceTracks() {
        var selectedFilter = MusicSourceFilter.ALL
        val usbTrack = UsbAudioTrack(
            uriString = "content://usb/song1.mp3",
            title = "USB Anthem",
            artist = "Drive Artist",
            album = "Pendrive Hits",
            displayName = "song1.mp3",
            folderKey = "usb_1",
            folderName = "USB Root",
            rootTreeUri = "content://usb_root",
            origin = MusicSourceOrigin.USB_DRIVE,
            mimeType = "audio/mpeg",
            durationMs = 190_000L
        )
        val localTrack = UsbAudioTrack(
            uriString = "content://media/external/audio/media/99",
            title = "Local Groove",
            artist = "Device Artist",
            album = "Internal",
            displayName = "local_groove.mp3",
            folderKey = "autodeck::local_device_mediastore",
            folderName = "Local Device",
            rootTreeUri = null,
            origin = MusicSourceOrigin.INTERNAL_STORAGE,
            mimeType = "audio/mpeg",
            durationMs = 210_000L
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                var uiState by remember {
                    mutableStateOf(
                        UsbMusicUiState(
                            allTracks = listOf(usbTrack, localTrack),
                            sourceFilter = MusicSourceFilter.ALL
                        )
                    )
                }
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleSystem,
                        uiState = uiState,
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = {},
                        onSelectSection = {},
                        onSelectSourceFilter = { filter ->
                            selectedFilter = filter
                            uiState = uiState.copy(sourceFilter = filter)
                        },
                        onSelectGroup = {},
                        onPlayTrack = { _, _ -> },
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onOpenSoundStudio = {},
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_source_filter_row").assertIsDisplayed()
        composeTestRule.onNodeWithText("USB Anthem").assertIsDisplayed()
        composeTestRule.onNodeWithText("Local Groove").assertIsDisplayed()

        composeTestRule.onNodeWithTag("usb_music_filter_usb").performClick()
        composeTestRule.waitForIdle()
        assertEquals(MusicSourceFilter.USB_DRIVE, selectedFilter)
        composeTestRule.onNodeWithText("USB Anthem").assertIsDisplayed()

        composeTestRule.onNodeWithTag("usb_music_filter_local").performClick()
        composeTestRule.waitForIdle()
        assertEquals(MusicSourceFilter.LOCAL_DEVICE, selectedFilter)
        composeTestRule.onNodeWithText("Local Groove").assertIsDisplayed()
    }
}
