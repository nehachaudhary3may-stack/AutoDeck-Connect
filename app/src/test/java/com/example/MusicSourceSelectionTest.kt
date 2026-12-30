package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.EqualizerUiState
import com.example.connectivity.ActiveCallState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.connectivity.ConnectivitySection
import com.example.connectivity.ContactsUiState
import com.example.connectivity.RecentCallsUiState
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.DemoMusicCatalog
import com.example.music.DetectedUsbAudioVolume
import com.example.music.MusicSourceFilter
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicLibraryRepository
import com.example.music.UsbMusicUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.connectivity.BluetoothA2dpMusicCard
import com.example.ui.connectivity.ConnectivityCenterScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.music.MusicSourceSelectionScreen
import com.example.ui.music.UsbMusicPlayerScreenContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class MusicSourceSelectionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystem = SystemStatusState(
        formattedTime = "16:10",
        formattedDate = "Thu, 10/12",
        isWifiConnected = true,
        isBluetoothEnabled = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleVolume = VolumeUiState(
        currentIndex = 10,
        maxIndex = 15,
        volumePercent = 67,
        isMuted = false
    )

    private val connectedPhone = BluetoothDeviceItem(
        address = "AA:BB:CC:11:22:33",
        name = "Pixel 9 Pro",
        kind = BluetoothDeviceKind.PHONE,
        bondStatus = BluetoothDeviceBondStatus.BONDED,
        isConnected = true,
        isA2dpConnected = true,
        isHfpConnected = true
    )

    @Test
    fun externalSourceClassifier_detectsBluetoothAndroidAutoCarPlayAndDisconnectedHonestly() {
        // 1. Completely disconnected -> NONE (never fake Bluetooth playback)
        assertEquals(
            ExternalAudioSourceType.NONE,
            MediaSessionBridge.classifyExternalAudioSource(
                mediaState = MediaUiState(isActiveSession = false),
                isBluetoothA2dpActive = false,
                isBluetoothConnected = false
            )
        )

        // 2. Real Bluetooth A2DP phone connected -> BLUETOOTH_AUDIO
        assertEquals(
            ExternalAudioSourceType.BLUETOOTH_AUDIO,
            MediaSessionBridge.classifyExternalAudioSource(
                mediaState = MediaUiState(
                    isActiveSession = true,
                    activePackageName = "com.android.bluetooth",
                    activeAppLabel = "Bluetooth"
                ),
                isBluetoothA2dpActive = true,
                isBluetoothConnected = true
            )
        )

        // 3. Android Auto audio session -> ANDROID_AUTO
        assertEquals(
            ExternalAudioSourceType.ANDROID_AUTO,
            MediaSessionBridge.classifyExternalAudioSource(
                mediaState = MediaUiState(
                    isActiveSession = true,
                    activePackageName = "com.google.android.projection.gearhead",
                    activeAppLabel = "Android Auto"
                ),
                isBluetoothA2dpActive = false,
                isBluetoothConnected = false
            )
        )

        // 4. Apple CarPlay head-unit bridge session (e.g., ZLink / CarLinkit) -> APPLE_CARPLAY
        assertEquals(
            ExternalAudioSourceType.APPLE_CARPLAY,
            MediaSessionBridge.classifyExternalAudioSource(
                mediaState = MediaUiState(
                    isActiveSession = true,
                    activePackageName = "com.zjinnova.zlink",
                    activeAppLabel = "ZLink CarPlay"
                ),
                isBluetoothA2dpActive = false,
                isBluetoothConnected = false
            )
        )
    }

    @Test
    fun sourceSelectionScreen_rendersThreeLargeVerticalPortraitCardsWithSimultaneousLiveStatus() {
        var usbClicks = 0
        var btClicks = 0
        var localClicks = 0

        val usbTrack = UsbAudioTrack(
            uriString = "content://usb/track1.mp3",
            title = "Roadtrip",
            artist = "AutoDeck",
            album = "Drive",
            displayName = "track1.mp3",
            folderKey = "usb_root",
            folderName = "Music",
            rootTreeUri = "content://usb_root",
            origin = MusicSourceOrigin.USB_DRIVE,
            mimeType = "audio/mpeg",
            durationMs = 180_000L
        )
        val localTrack = UsbAudioTrack(
            uriString = "content://media/external/audio/media/42",
            title = "City Rain",
            artist = "Creta Sounds",
            album = "Local",
            displayName = "city_rain.mp3",
            folderKey = "autodeck::local_device_mediastore",
            folderName = "Local Device",
            rootTreeUri = null,
            origin = MusicSourceOrigin.INTERNAL_STORAGE,
            mimeType = "audio/mpeg",
            durationMs = 200_000L
        )

        val usbStateBoth = UsbMusicUiState(
            detectedVolumes = listOf(
                DetectedUsbAudioVolume(
                    id = "USB1-9988",
                    label = "SanDisk Cruzer",
                    isRemovableUsb = true,
                    isMounted = true,
                    isAlreadyLinked = true
                )
            ),
            allTracks = listOf(usbTrack, localTrack),
            sourceFilter = MusicSourceFilter.ALL
        )
        assertEquals(2, usbStateBoth.filteredTracks.size)
        assertEquals(listOf(usbTrack), usbStateBoth.copy(sourceFilter = MusicSourceFilter.USB_DRIVE).filteredTracks)
        assertEquals(listOf(localTrack), usbStateBoth.copy(sourceFilter = MusicSourceFilter.LOCAL_DEVICE).filteredTracks)

        val btStateConnected = BluetoothConnectivityState(
            isSupported = true,
            isEnabled = true,
            connectedDevice = connectedPhone
        )
        val btMediaPlaying = MediaUiState(
            hasNotificationAccess = true,
            isActiveSession = true,
            trackTitle = "Blinding Lights",
            artistName = "The Weeknd",
            isPlaying = true,
            activePackageName = "com.android.bluetooth",
            activeAppLabel = "Bluetooth Audio"
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    MusicSourceSelectionScreen(
                        systemStatus = sampleSystem,
                        usbMusicState = usbStateBoth,
                        btState = btStateConnected,
                        externalMediaState = btMediaPlaying,
                        onSelectUsb = { usbClicks++ },
                        onSelectBluetooth = { btClicks++ },
                        onSelectLocalDevice = { localClicks++ },
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_source_selection_screen").assertIsDisplayed()

        // Verify ALL THREE large cards exist side-by-side with strict vertical portrait proportions (height > width)
        val usbBounds = composeTestRule.onNodeWithTag("music_source_card_usb").assertIsDisplayed().getBoundsInRoot()
        val btBounds = composeTestRule.onNodeWithTag("music_source_card_bluetooth").assertIsDisplayed().getBoundsInRoot()
        val localBounds = composeTestRule.onNodeWithTag("music_source_card_local").assertIsDisplayed().getBoundsInRoot()

        val usbWidth = usbBounds.right - usbBounds.left
        val usbHeight = usbBounds.bottom - usbBounds.top
        val btWidth = btBounds.right - btBounds.left
        val btHeight = btBounds.bottom - btBounds.top
        val localWidth = localBounds.right - localBounds.left
        val localHeight = localBounds.bottom - localBounds.top

        assertTrue("USB card must be a vertical portrait card (height > width)", usbHeight > usbWidth)
        assertTrue("Bluetooth card must be a vertical portrait card (height > width)", btHeight > btWidth)
        assertTrue("Local Device card must be a vertical portrait card (height > width)", localHeight > localWidth)
        assertTrue("USB card should appear to the left of Bluetooth card", usbBounds.right < btBounds.left)
        assertTrue("Bluetooth card should appear to the left of Local Device card", btBounds.right < localBounds.left)

        // Verify labels & simultaneous live status on all 3 cards
        composeTestRule.onNodeWithText("USB / Pendrive").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bluetooth").assertIsDisplayed()
        composeTestRule.onNodeWithText("Local Device").assertIsDisplayed()
        composeTestRule.onNodeWithText("USB Connected • SanDisk Cruzer").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connected • Pixel 9 Pro").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 Device Tracks").assertIsDisplayed()
        composeTestRule.onNodeWithText("Blinding Lights — The Weeknd").assertIsDisplayed()

        composeTestRule.onNodeWithTag("music_source_card_usb").performClick()
        composeTestRule.onNodeWithTag("music_source_card_bluetooth").performClick()
        composeTestRule.onNodeWithTag("music_source_card_local").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, usbClicks)
        assertEquals(1, btClicks)
        assertEquals(1, localClicks)
    }

    @Test
    fun sourceSelectionAndBluetoothPlayer_neverFakeBluetoothPlaybackWhenDisconnected_andSupportAndroidAuto() {
        // 1. Disconnected Bluetooth player: honest "No Bluetooth Audio Connected" and disabled controls
        var playClicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                    BluetoothA2dpMusicCard(
                        btState = BluetoothConnectivityState(
                            isSupported = true,
                            isEnabled = true,
                            connectedDevice = null
                        ),
                        mediaState = MediaUiState(
                            hasNotificationAccess = true,
                            isActiveSession = false,
                            trackTitle = "",
                            artistName = "",
                            isPlaying = false
                        ),
                        onPlayPause = { playClicks++ },
                        onPrevious = {},
                        onNext = {},
                        onConfigureMediaAccess = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No Bluetooth Audio Connected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Not Connected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_music_play_pause_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("bt_music_prev_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("bt_music_next_button").assertIsNotEnabled()
        assertEquals(0, playClicks)
    }

    @Test
    fun bluetoothPlayerCard_supportsAndroidAutoMediaSessionMetadataAndControls() {
        var playClicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 640.dp, height = 360.dp)) {
                    BluetoothA2dpMusicCard(
                        btState = BluetoothConnectivityState(
                            isSupported = true,
                            isEnabled = true,
                            connectedDevice = null
                        ),
                        mediaState = MediaUiState(
                            hasNotificationAccess = true,
                            isActiveSession = true,
                            trackTitle = "Highway Star",
                            artistName = "Deep Purple",
                            isPlaying = true,
                            activePackageName = "com.google.android.projection.gearhead",
                            activeAppLabel = "Android Auto"
                        ),
                        onPlayPause = { playClicks++ },
                        onPrevious = {},
                        onNext = {},
                        onConfigureMediaAccess = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Android Auto Audio").assertIsDisplayed()
        composeTestRule.onNodeWithText("Highway Star").assertIsDisplayed()
        composeTestRule.onNodeWithText("Deep Purple").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_music_play_pause_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, playClicks)
    }

    @Test
    fun endToEndNavigation_musicCardOpensSourceSelection_andBothUsbAndBluetoothPathsWorkCleanly() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                val navController = rememberNavController()
                var usbState by remember {
                    mutableStateOf(
                        UsbMusicUiState(
                            isEmulatorEnvironment = true,
                            isDemoModeActive = false
                        )
                    )
                }
                val btState = BluetoothConnectivityState(
                    isSupported = true,
                    isEnabled = true,
                    hasBluetoothConnectPermission = true,
                    hasBluetoothScanPermission = true,
                    connectedDevice = connectedPhone,
                    pairedDevices = listOf(connectedPhone)
                )
                val externalBtMedia = MediaUiState(
                    hasNotificationAccess = true,
                    isActiveSession = true,
                    trackTitle = "Starboy",
                    artistName = "The Weeknd",
                    isPlaying = true,
                    activePackageName = "com.android.bluetooth",
                    activeAppLabel = "Bluetooth Audio"
                )

                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                systemStatus = sampleSystem,
                                mediaState = MediaUiState(),
                                volumeState = sampleVolume,
                                androidAutoSubLabel = null,
                                radioSubLabel = null,
                                phoneSubLabel = null,
                                appleCarPlaySubLabel = null,
                                onPowerClick = {},
                                onHeaderBluetoothClick = {},
                                onHeaderMenuClick = {},
                                onMediaHeaderClick = {
                                    navController.navigate(ROUTE_MUSIC_SOURCE) { launchSingleTop = true }
                                },
                                onMediaPlayPause = {},
                                onMediaPrevious = {},
                                onMediaNext = {},
                                onMediaSeekTo = {},
                                onAndroidAutoClick = {},
                                onRadioClick = {},
                                onPhoneClick = {},
                                onAppleCarPlayClick = {},
                                onVolumePercentChange = {},
                                onToggleVolumeMute = {},
                                onRefreshVolume = {},
                                usbMusicPlayback = usbState.playback,
                                onOpenMusicSources = {
                                    navController.navigate(ROUTE_MUSIC_SOURCE) { launchSingleTop = true }
                                },
                                onOpenUsbMusicPlayer = {
                                    navController.navigate(ROUTE_USB_MUSIC) { launchSingleTop = true }
                                },
                                primaryWidgetMode = com.example.widgets.ClockMusicSlotMode.MUSIC
                            )
                        }

                        composable(ROUTE_MUSIC_SOURCE) {
                            MusicSourceSelectionScreen(
                                systemStatus = sampleSystem,
                                usbMusicState = usbState,
                                btState = btState,
                                externalMediaState = externalBtMedia,
                                onSelectUsb = {
                                    navController.navigate(ROUTE_USB_MUSIC) { launchSingleTop = true }
                                },
                                onSelectBluetooth = {
                                    navController.navigate(connectivityRoute(ConnectivitySection.BLUETOOTH)) {
                                        launchSingleTop = true
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_USB_MUSIC) {
                            UsbMusicPlayerScreenContent(
                                systemStatus = sampleSystem,
                                uiState = usbState,
                                volumeState = sampleVolume,
                                equalizerState = EqualizerUiState(),
                                onBack = { navController.popBackStack() },
                                onAddFolderClick = {},
                                onConnectVolumeClick = {},
                                onOpenAudioFileClick = {},
                                onRemoveStorageRoot = {},
                                onRefreshLibrary = {},
                                onEnableDemoMode = {
                                    val demos = DemoMusicCatalog.demoTracks
                                    usbState = usbState.copy(
                                        isDemoModeActive = true,
                                        allTracks = demos,
                                        folders = UsbMusicLibraryRepository.buildFolderGroups(demos),
                                        albums = UsbMusicLibraryRepository.buildAlbumGroups(demos),
                                        artists = UsbMusicLibraryRepository.buildArtistGroups(demos)
                                    )
                                },
                                onDisableDemoMode = {},
                                onSelectSection = {},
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

                        composable(
                            route = ROUTE_CONNECTIVITY,
                            arguments = listOf(navArgument("section") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val section = ConnectivitySection.fromKey(backStackEntry.arguments?.getString("section"))
                            ConnectivityCenterScreen(
                                initialSection = section,
                                systemStatus = sampleSystem,
                                btState = btState,
                                mediaState = externalBtMedia,
                                contactsState = ContactsUiState(),
                                recentCallsState = RecentCallsUiState(),
                                activeCallState = ActiveCallState(),
                                hasPhonePermission = true,
                                onBack = { navController.popBackStack() },
                                onSectionEntered = {},
                                onToggleBluetooth = {},
                                onStartScan = {},
                                onStopScan = {},
                                onPairDevice = {},
                                onConnectDevice = {},
                                onDisconnectDevice = {},
                                onForgetDevice = {},
                                onCancelReconnect = {},
                                onRequestBluetoothPermissions = {},
                                onOpenSystemBluetooth = {},
                                onOpenVendorBluetoothApp = {},
                                onMediaPlayPause = {},
                                onMediaPrevious = {},
                                onMediaNext = {},
                                onConfigureMediaAccess = {},
                                onPlaceCall = { _, _ -> },
                                onRequestPhonePermissions = {},
                                onReturnToActiveCall = {},
                                onContactsSearchChange = {},
                                onContactsFavoritesOnlyChange = {},
                                onRequestContactsPermission = {},
                                onRefreshContacts = {},
                                onCallContact = {},
                                onRecentsMissedOnlyChange = {},
                                onRequestCallLogPermission = {},
                                onRefreshRecents = {},
                                onCallRecentEntry = {}
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        // PATH 1: Page 1 Music card -> Music Source Selection -> USB / Pendrive -> USB Music Player + Demo Library
        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_source_selection_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_source_card_usb").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_player_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_demo_library_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_track_Midnight Highway").assertIsDisplayed()

        // Navigate back to Music Source Selection -> PATH 2: Bluetooth -> Bluetooth Music Player
        composeTestRule.onNodeWithTag("usb_music_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_source_selection_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_source_card_bluetooth").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Verify existing Bluetooth Music Player inside Connectivity Center opens with live Bluetooth track metadata
        composeTestRule.onNodeWithTag("connectivity_center_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_music_player_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Starboy").assertIsDisplayed()
        composeTestRule.onNodeWithText("The Weeknd").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_music_play_pause_button").assertIsEnabled()
    }
}
