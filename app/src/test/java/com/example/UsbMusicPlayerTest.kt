package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackException
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AndroidAudioEffectEngine
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerUiState
import com.example.audio.SoundPreset
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.music.DemoMusicCatalog
import com.example.music.DetectedUsbAudioVolume
import com.example.music.EmulatorEnvironmentDetector
import com.example.music.MusicLibrarySection
import com.example.music.MusicSourceOrigin
import com.example.music.MusicStorageRoot
import com.example.music.SavedPlaybackSnapshot
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicEngine
import com.example.music.UsbMusicLibraryRepository
import com.example.music.UsbMusicPlaybackError
import com.example.music.UsbMusicPlaybackService
import com.example.music.UsbMusicPlaybackState
import com.example.music.UsbMusicStore
import com.example.music.UsbMusicUiState
import kotlinx.coroutines.runBlocking
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.music.UsbMusicPlayerScreenContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class UsbMusicPlayerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStatus = SystemStatusState(
        formattedTime = "14:25",
        formattedDate = "Thu, 10/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleVolume = VolumeUiState(
        currentIndex = 10,
        maxIndex = 15,
        volumePercent = 67,
        isMuted = false
    )

    private val trackFlac = UsbAudioTrack(
        uriString = "content://com.android.externalstorage.documents/tree/USB1-9988%3A/document/USB1-9988%3AHindi%2FKesariya.flac",
        title = "Kesariya",
        artist = "Arijit Singh",
        album = "Brahmastra",
        displayName = "01 - Arijit Singh - Kesariya.flac",
        folderKey = "usb1_hindi",
        folderName = "USB1 / Hindi",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/USB1-9988%3A",
        origin = MusicSourceOrigin.USB_DRIVE,
        mimeType = "audio/flac",
        durationMs = 268_000L
    )

    private val trackMp3 = UsbAudioTrack(
        uriString = "content://com.android.externalstorage.documents/tree/USB1-9988%3A/document/USB1-9988%3ADrive%2FStarboy.mp3",
        title = "Starboy",
        artist = "The Weeknd",
        album = "Starboy",
        displayName = "Starboy.mp3",
        folderKey = "usb1_drive",
        folderName = "USB1 / Drive",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/USB1-9988%3A",
        origin = MusicSourceOrigin.USB_DRIVE,
        mimeType = "audio/mpeg",
        durationMs = 230_000L
    )

    private val trackWav = UsbAudioTrack(
        uriString = "content://com.android.externalstorage.documents/tree/USB2-5544%3A/document/USB2-5544%3ALossless%2FNightDrive.wav",
        title = "Night Drive",
        artist = "Arijit Singh",
        album = "Midnight Sessions",
        displayName = "NightDrive.wav",
        folderKey = "usb2_lossless",
        folderName = "USB2 / Lossless",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/USB2-5544%3A",
        origin = MusicSourceOrigin.USB_DRIVE,
        mimeType = "audio/wav",
        durationMs = 195_000L
    )

    @Test
    fun repository_detectsSupportedAudioFormatsMultiUsbOriginsAndGroups() {
        // Supported Android 9+ audio codecs & containers
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("song.mp3", ""))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("master.wav", "application/octet-stream"))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("studio.flac", ""))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("track.aac", ""))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("album.m4a", ""))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("podcast.ogg", ""))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("stream.opus", ""))
        assertTrue(UsbMusicLibraryRepository.isSupportedAudio("blob", "audio/mpeg"))
        assertFalse(UsbMusicLibraryRepository.isSupportedAudio("photo.jpg", "image/jpeg"))
        assertFalse(UsbMusicLibraryRepository.isSupportedAudio("manual.pdf", "application/pdf"))

        // Filename fallback parsing
        val (artist, title) = UsbMusicLibraryRepository.parseFilenameTitleArtist("01 - Arijit Singh - Kesariya.flac")
        assertEquals("Arijit Singh", artist)
        assertEquals("Kesariya", title)

        // Multi-USB SAF URI origin inference & volume matching
        val usb1Uri = Uri.parse("content://com.android.externalstorage.documents/tree/USB1-9988%3AMusic")
        val usb2Uri = Uri.parse("content://com.android.externalstorage.documents/tree/USB2-5544%3ALossless")
        val internalUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3AMusic")
        assertEquals(MusicSourceOrigin.USB_DRIVE, UsbMusicLibraryRepository.inferOriginFromUri(usb1Uri))
        assertEquals(MusicSourceOrigin.USB_DRIVE, UsbMusicLibraryRepository.inferOriginFromUri(usb2Uri))
        assertEquals(MusicSourceOrigin.INTERNAL_STORAGE, UsbMusicLibraryRepository.inferOriginFromUri(internalUri))
        assertTrue(UsbMusicLibraryRepository.matchesVolume(usb1Uri.toString(), uuid = "USB1-9988", isPrimary = false))
        assertFalse(UsbMusicLibraryRepository.matchesVolume(usb1Uri.toString(), uuid = "USB2-5544", isPrimary = false))

        // Library grouping: Folders, Albums, Artists
        val tracks = listOf(trackFlac, trackMp3, trackWav)
        val folders = UsbMusicLibraryRepository.buildFolderGroups(tracks)
        val albums = UsbMusicLibraryRepository.buildAlbumGroups(tracks)
        val artists = UsbMusicLibraryRepository.buildArtistGroups(tracks)
        assertEquals(3, folders.size)
        assertEquals(3, albums.size)
        assertEquals(2, artists.size)
        val arijit = artists.first { it.artistName == "Arijit Singh" }
        assertEquals(2, arijit.trackCount)
        assertEquals(2, arijit.albumCount)
    }

    @Test
    fun queueControls_handleNextPreviousShuffleRepeatOneAndRepeatAll() {
        // Repeat cycle: OFF -> ALL -> ONE -> OFF
        assertEquals(MediaRepeatMode.ALL, UsbMusicStore.cycleRepeatMode(MediaRepeatMode.OFF))
        assertEquals(MediaRepeatMode.ONE, UsbMusicStore.cycleRepeatMode(MediaRepeatMode.ALL))
        assertEquals(MediaRepeatMode.OFF, UsbMusicStore.cycleRepeatMode(MediaRepeatMode.ONE))

        // Auto-advance with Repeat ONE stays on current track
        assertEquals(
            1,
            UsbMusicStore.computeNextIndex(
                currentIndex = 1,
                queueSize = 3,
                repeatMode = MediaRepeatMode.ONE,
                shuffleEnabled = false,
                userInitiated = false
            )
        )

        // End of queue with Repeat OFF stops (-1) on auto-advance, wraps to 0 on Repeat ALL
        assertEquals(
            -1,
            UsbMusicStore.computeNextIndex(
                currentIndex = 2,
                queueSize = 3,
                repeatMode = MediaRepeatMode.OFF,
                shuffleEnabled = false,
                userInitiated = false
            )
        )
        assertEquals(
            0,
            UsbMusicStore.computeNextIndex(
                currentIndex = 2,
                queueSize = 3,
                repeatMode = MediaRepeatMode.ALL,
                shuffleEnabled = false,
                userInitiated = false
            )
        )

        // Shuffle picks a different track than currentIndex
        val shuffled = UsbMusicStore.computeNextIndex(
            currentIndex = 1,
            queueSize = 3,
            repeatMode = MediaRepeatMode.OFF,
            shuffleEnabled = true,
            userInitiated = true,
            randomIndexProvider = { 1 } // Even if RNG picks currentIndex, engine shifts to another track
        )
        assertEquals(2, shuffled)

        // Previous wraps on Repeat ALL and clamps at 0 on Repeat OFF
        assertEquals(2, UsbMusicStore.computePreviousIndex(0, queueSize = 3, repeatMode = MediaRepeatMode.ALL))
        assertEquals(0, UsbMusicStore.computePreviousIndex(0, queueSize = 3, repeatMode = MediaRepeatMode.OFF))
        assertEquals(1, UsbMusicStore.computePreviousIndex(2, queueSize = 3, repeatMode = MediaRepeatMode.OFF))
    }

    @Test
    fun store_persistsPlaybackSnapshotRestorationFavouritesAndRecents() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = UsbMusicStore(context)

        // Storage roots persistence across restarts
        store.saveStorageRoots(
            listOf(
                MusicStorageRoot(
                    treeUri = "content://com.android.externalstorage.documents/tree/USB1-9988%3A",
                    label = "SanDisk Cruzer",
                    origin = MusicSourceOrigin.USB_DRIVE
                ),
                MusicStorageRoot(
                    treeUri = "content://com.android.externalstorage.documents/tree/USB2-5544%3A",
                    label = "Samsung FIT Plus",
                    origin = MusicSourceOrigin.USB_DRIVE
                )
            )
        )
        val roots = store.loadStorageRoots()
        assertEquals(2, roots.size)
        assertEquals("SanDisk Cruzer", roots[0].label)
        assertEquals("Samsung FIT Plus", roots[1].label)

        // Favourites toggle
        val favsAdded = store.toggleFavourite(trackFlac.uriString)
        assertTrue(trackFlac.uriString in favsAdded)
        val favsRemoved = store.toggleFavourite(trackFlac.uriString)
        assertFalse(trackFlac.uriString in favsRemoved)

        // Recently played ordering (most recent first, de-duplicated)
        store.recordRecentlyPlayed(trackMp3.uriString)
        val recents = store.recordRecentlyPlayed(trackFlac.uriString)
        assertEquals(trackFlac.uriString, recents.first())
        assertTrue(trackMp3.uriString in recents)

        // Playback snapshot save & restore
        val snapshot = SavedPlaybackSnapshot(
            trackUri = trackFlac.uriString,
            positionMs = 84_500L,
            durationMs = 268_000L,
            queueUris = listOf(trackFlac.uriString, trackMp3.uriString),
            shuffleEnabled = true,
            repeatMode = MediaRepeatMode.ALL,
            savedTrackFallback = trackFlac
        )
        store.savePlaybackSnapshot(snapshot)
        val restored = store.loadPlaybackSnapshot()
        assertNotNull(restored)
        assertEquals(trackFlac.uriString, restored?.trackUri)
        assertEquals(84_500L, restored?.positionMs)
        assertTrue(restored?.shuffleEnabled == true)
        assertEquals(MediaRepeatMode.ALL, restored?.repeatMode)
        assertEquals("Kesariya", restored?.savedTrackFallback?.title)

        // Restoration thresholds
        assertFalse(UsbMusicStore.shouldRestorePosition(positionMs = 1_200L, durationMs = 268_000L))
        assertTrue(UsbMusicStore.shouldRestorePosition(positionMs = 84_500L, durationMs = 268_000L))
        assertFalse(UsbMusicStore.shouldRestorePosition(positionMs = 264_000L, durationMs = 268_000L))
        assertEquals("4:28", UsbMusicStore.formatDuration(268_000L))
    }

    @Test
    fun usbDisconnectionAndCodecErrors_areClassifiedGracefully() {
        val removedError = UsbMusicEngine.classifyPlaybackError(
            error = PlaybackException("IO error", null, PlaybackException.ERROR_CODE_IO_UNSPECIFIED),
            sourceStillReadable = false
        )
        assertTrue(removedError.isStorageRemoved)
        assertTrue(removedError.title.contains("Disconnected"))

        val unsupportedError = UsbMusicEngine.classifyPlaybackError(
            error = PlaybackException("Decoder unsupported", null, PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED),
            sourceStillReadable = true
        )
        assertFalse(unsupportedError.isStorageRemoved)
        assertTrue(unsupportedError.title.contains("Unsupported"))
    }

    @Test
    fun backgroundPlaybackService_handlesLifecycleAndIntentsCleanly() {
        val controller = Robolectric.buildService(UsbMusicPlaybackService::class.java)
        val service = controller.create().get()
        // When no track is active, starting the service stops cleanly without crashing
        val result = service.onStartCommand(Intent(), 0, 1)
        assertEquals(android.app.Service.START_NOT_STICKY, result)
        controller.destroy()
        assertFalse(UsbMusicPlaybackService.isRunning)
    }

    @Test
    fun equalizerIntegration_updatesNativeMusicSessionHonestly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val effectEngine = AndroidAudioEffectEngine(context)
        effectEngine.updateConfig(
            config = EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.DEEP_BASS
            ),
            customProfiles = emptyList()
        )
        // Connecting ExoPlayer's audio session probes hardware honestly without throwing or faking DSP
        effectEngine.updateNativeMusicSession(sessionId = 42, isPlaying = true)
        assertTrue(effectEngine.state.value.capabilities.probed)
        assertEquals(SoundPreset.DEEP_BASS, effectEngine.state.value.config.selectedPreset)
        effectEngine.updateNativeMusicSession(sessionId = 0, isPlaying = false)
        effectEngine.stopMonitoring()
    }

    @Test
    fun emptyState_displaysMultiUsbQuickConnectAndStorageButtons_inBeigeTheme() {
        var connectedVolumeId: String? = null
        var addFolderClicks = 0
        var openFileClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = UsbMusicUiState(
                            detectedVolumes = listOf(
                                DetectedUsbAudioVolume(
                                    id = "USB1-9988",
                                    label = "SanDisk USB",
                                    isRemovableUsb = true,
                                    isMounted = true,
                                    isAlreadyLinked = false
                                ),
                                DetectedUsbAudioVolume(
                                    id = "USB2-5544",
                                    label = "Samsung USB",
                                    isRemovableUsb = true,
                                    isMounted = true,
                                    isAlreadyLinked = false
                                )
                            )
                        ),
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(),
                        onBack = {},
                        onAddFolderClick = { addFolderClicks++ },
                        onConnectVolumeClick = { connectedVolumeId = it.id },
                        onOpenAudioFileClick = { openFileClicks++ },
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = {},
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
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_connect_vol_USB1-9988").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_connect_vol_USB2-5544").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("usb_music_empty_add_folder").performClick()
        composeTestRule.onNodeWithTag("usb_music_empty_open_file").performClick()
        composeTestRule.waitForIdle()

        assertEquals("USB2-5544", connectedVolumeId)
        assertEquals(1, addFolderClicks)
        assertEquals(1, openFileClicks)
    }

    @Test
    fun fullPlayer_supportsSixLibrarySectionsTransportControlsEqualizerChipAndUsbErrorBanner() {
        val tracks = listOf(trackFlac, trackMp3, trackWav)
        val folders = UsbMusicLibraryRepository.buildFolderGroups(tracks)
        val albums = UsbMusicLibraryRepository.buildAlbumGroups(tracks)
        val artists = UsbMusicLibraryRepository.buildArtistGroups(tracks)

        var selectedSection: MusicLibrarySection? = null
        var playedTrack: UsbAudioTrack? = null
        var playPauseClicks = 0
        var prevClicks = 0
        var nextClicks = 0
        var shuffleClicks = 0
        var repeatClicks = 0
        var eqClicks = 0
        var favUri: String? = null

        val uiState = UsbMusicUiState(
            storageRoots = listOf(
                MusicStorageRoot(
                    treeUri = "content://com.android.externalstorage.documents/tree/USB1-9988%3A",
                    label = "SanDisk USB",
                    origin = MusicSourceOrigin.USB_DRIVE,
                    isAvailable = true
                )
            ),
            allTracks = tracks,
            folders = folders,
            albums = albums,
            artists = artists,
            recentlyPlayedUris = listOf(trackFlac.uriString),
            favouriteUris = setOf(trackFlac.uriString),
            selectedSection = MusicLibrarySection.ALL_SONGS,
            playback = UsbMusicPlaybackState(
                currentTrack = trackFlac,
                queue = tracks,
                queueIndex = 0,
                isPlaying = true,
                positionMs = 65_000L,
                durationMs = 268_000L,
                shuffleEnabled = true,
                repeatMode = MediaRepeatMode.ONE,
                audioSessionId = 42,
                playbackError = UsbMusicPlaybackError(
                    title = "USB Storage Disconnected",
                    detail = "Reconnect USB drive to continue.",
                    isStorageRemoved = true
                )
            )
        )

        val eqState = EqualizerUiState(
            config = EqualizerConfig(masterEnabled = true, selectedPreset = SoundPreset.AUTODECK_ORIGINAL),
            capabilities = AudioHardwareCapabilities(
                probed = true,
                eqBackend = EqBackendKind.DYNAMICS_PROCESSING_10_BAND,
                supportedBandCount = 10
            ),
            isEngineAttached = true
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.DIWALI) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = uiState,
                        volumeState = sampleVolume,
                        equalizerState = eqState,
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = {},
                        onSelectSection = { selectedSection = it },
                        onSelectGroup = {},
                        onPlayTrack = { track, _ -> playedTrack = track },
                        onPlayPause = { playPauseClicks++ },
                        onPrevious = { prevClicks++ },
                        onNext = { nextClicks++ },
                        onSeekTo = {},
                        onToggleShuffle = { shuffleClicks++ },
                        onCycleRepeat = { repeatClicks++ },
                        onToggleFavourite = { favUri = it },
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onOpenSoundStudio = { eqClicks++ },
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Verify Now Playing Console & Transport Controls
        composeTestRule.onNodeWithTag("usb_music_now_playing_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_now_playing_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_play_pause_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_prev_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_next_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_shuffle_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_repeat_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_sound_studio_chip").assertIsDisplayed().performClick()

        // Verify USB Removal Error Banner & All 6 Library Section Tabs
        composeTestRule.onNodeWithTag("usb_music_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_tab_all_songs").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_tab_folders").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_tab_albums").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_tab_artists").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_tab_recently_played").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_tab_favourites").assertIsDisplayed().performClick()

        // Verify Track Row click & Favourite toggle
        composeTestRule.onNodeWithTag("usb_music_track_Starboy").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("usb_music_fav_Starboy").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, playPauseClicks)
        assertEquals(1, prevClicks)
        assertEquals(1, nextClicks)
        assertEquals(1, shuffleClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, eqClicks)
        assertEquals(MusicLibrarySection.FAVOURITES, selectedSection)
        assertEquals(trackMp3.uriString, playedTrack?.uriString)
        assertEquals(trackMp3.uriString, favUri)
    }

    @Test
    fun dashboardNowPlayingMiniPlayer_displaysAndControlsNativeUsbPlayback_withoutBreakingPage1() {
        var openFullPlayerClicks = 0
        var miniPlayPauseClicks = 0
        var miniNextClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleStatus,
                        mediaState = MediaUiState(
                            trackTitle = trackFlac.title,
                            artistName = trackFlac.artist,
                            isPlaying = true,
                            isActiveSession = true,
                            hasNotificationAccess = true,
                            positionMs = 45_000L,
                            durationMs = 268_000L
                        ),
                        volumeState = sampleVolume,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        appleCarPlaySubLabel = null,
                        onPowerClick = {},
                        onHeaderBluetoothClick = {},
                        onHeaderMenuClick = {},
                        onMediaHeaderClick = {},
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
                        usbMusicPlayback = UsbMusicPlaybackState(
                            currentTrack = trackFlac,
                            isPlaying = true,
                            positionMs = 45_000L,
                            durationMs = 268_000L
                        ),
                        onOpenUsbMusicPlayer = { openFullPlayerClicks++ },
                        onMiniPlayerPlayPause = { miniPlayPauseClicks++ },
                        onMiniPlayerNext = { miniNextClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Page 1 still shows all 5 cards intact
        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_android_auto_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_apple_carplay_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_radio_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_phone_button").assertIsDisplayed()

        // Now Playing Mini Player is visible and interactive
        composeTestRule.onNodeWithTag("now_playing_mini_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_player_open_area").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("mini_player_play_pause").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("mini_player_next").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, openFullPlayerClicks)
        assertEquals(1, miniPlayPauseClicks)
        assertEquals(1, miniNextClicks)
    }

    @Test
    fun emulatorDetector_distinguishesEmulatorFromRealAndroid9HeadUnit() {
        // Cloud / AVD Android emulators
        assertTrue(
            EmulatorEnvironmentDetector.isEmulatorBuild(
                fingerprint = "google/sdk_gphone64_x86_64/emu64x:14/UE1A/123:userdebug/dev-keys",
                model = "sdk_gphone64_x86_64",
                manufacturer = "Google",
                brand = "google",
                device = "emu64x",
                product = "sdk_gphone64_x86_64",
                hardware = "ranchu"
            )
        )
        assertTrue(
            EmulatorEnvironmentDetector.isEmulatorBuild(
                fingerprint = "google/aosp_cf_arm64_phone/vsoc_arm64:14/UE1A/123:userdebug/test-keys",
                model = "Cuttlefish arm64 phone",
                manufacturer = "Google",
                brand = "google",
                device = "vsoc_arm64",
                product = "aosp_cf_arm64_phone",
                hardware = "cutf_cvm"
            )
        )
        assertTrue(
            EmulatorEnvironmentDetector.isEmulatorBuild(
                fingerprint = "generic/aosp_x86/generic_x86:9/PSR1/123:userdebug/test-keys",
                model = "Android SDK built for x86",
                manufacturer = "unknown",
                brand = "generic",
                device = "generic_x86",
                product = "sdk_x86",
                hardware = "goldfish"
            )
        )

        // Physical Android 9 automotive head unit (e.g., Rockchip PX5 / Allwinner T3 / TS10)
        assertFalse(
            EmulatorEnvironmentDetector.isEmulatorBuild(
                fingerprint = "Allwinner/t3_p1/t3-p1:9/PPR1.180610.011/20210412:user/release-keys",
                model = "T3-AutoHeadUnit",
                manufacturer = "Allwinner",
                brand = "Allwinner",
                device = "t3-p1",
                product = "t3_p1",
                hardware = "sun8iw11p1"
            )
        )
        assertFalse(
            EmulatorEnvironmentDetector.isEmulatorBuild(
                fingerprint = "Rockchip/px5/px5:9/PI/20201105:user/release-keys",
                model = "PX5",
                manufacturer = "Rockchip",
                brand = "Rockchip",
                device = "px5",
                product = "px5",
                hardware = "rk30board"
            )
        )
    }

    @Test
    fun demoCatalogAndEngine_enableOnlyOnEmulator_generatePlayableWavAndNeverBlockRealHeadUnit() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Verify realistic demo catalog metadata, DEMO_TEST origin, and artwork
        val demos = DemoMusicCatalog.demoTracks
        assertEquals(6, demos.size)
        demos.forEach { track ->
            assertTrue(track.isDemoTrack)
            assertEquals(MusicSourceOrigin.DEMO_TEST, track.origin)
            assertTrue(DemoMusicCatalog.isDemoUri(track.uriString))
            assertTrue(track.title.isNotBlank())
            assertTrue(track.artist.isNotBlank())
            assertTrue(track.durationMs >= 180_000L)
            val art = DemoMusicCatalog.getOrCreateDemoArtwork(track.uriString)
            assertNotNull(art)
        }

        // 2. Verify real RIFF/WAVE PCM file synthesis for genuine ExoPlayer playback & seeking
        val wavFile = runBlocking {
            DemoMusicCatalog.ensurePlayableDemoFile(context, demos.first())
        }
        assertTrue(wavFile.exists())
        val header = wavFile.inputStream().use { stream ->
            ByteArray(12).also { stream.read(it) }
        }
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
        DemoMusicCatalog.clearDemoAudioCache(context)

        // 3. On a physical Android 9 head unit (isEmulator = false), Demo Mode MUST NOT activate
        val headUnitEngine = UsbMusicEngine.createForTesting(context, isEmulator = false)
        assertFalse(headUnitEngine.uiState.value.isEmulatorEnvironment)
        assertFalse(headUnitEngine.enableDemoMusicLibrary())
        assertFalse(headUnitEngine.uiState.value.isDemoModeActive)

        // 4. On an emulator (isEmulator = true), Demo Music Library enables, supports favourites/shuffle/repeat, and exits cleanly
        val emulatorEngine = UsbMusicEngine.createForTesting(context, isEmulator = true)
        assertTrue(emulatorEngine.uiState.value.isEmulatorEnvironment)
        assertTrue(emulatorEngine.enableDemoMusicLibrary())
        assertTrue(emulatorEngine.uiState.value.isDemoModeActive)
        assertEquals(6, emulatorEngine.uiState.value.allTracks.size)
        assertEquals(3, emulatorEngine.uiState.value.folders.size)

        // Toggle favourite, shuffle, and repeat on demo library
        val firstDemoUri = demos.first().uriString
        emulatorEngine.toggleFavourite(firstDemoUri)
        assertTrue(firstDemoUri in emulatorEngine.uiState.value.favouriteUris)
        emulatorEngine.toggleShuffle()
        assertTrue(emulatorEngine.uiState.value.playback.shuffleEnabled)
        emulatorEngine.cycleRepeatMode()
        assertEquals(MediaRepeatMode.ALL, emulatorEngine.uiState.value.playback.repeatMode)
        emulatorEngine.cycleRepeatMode()
        assertEquals(MediaRepeatMode.ONE, emulatorEngine.uiState.value.playback.repeatMode)

        // Exit demo mode cleanly
        emulatorEngine.disableDemoMusicLibrary()
        assertFalse(emulatorEngine.uiState.value.isDemoModeActive)
    }

    @Test
    fun emptyState_hidesDemoOptionOnRealHeadUnit_andShowsDemoAndRefreshUsbOnEmulator() {
        var enableDemoClicks = 0
        var refreshUsbClicks = 0

        // First verify REAL HEAD UNIT (isEmulatorEnvironment = false): Demo Music Library button MUST NOT appear
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = UsbMusicUiState(
                            isEmulatorEnvironment = false,
                            isDemoModeActive = false
                        ),
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = { refreshUsbClicks++ },
                        onEnableDemoMode = { enableDemoClicks++ },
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
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No USB Pen Drive Connected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_demo_library_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("usb_music_empty_refresh_usb_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("usb_music_refresh_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, enableDemoClicks)
        assertEquals(2, refreshUsbClicks)
    }

    @Test
    fun emulatorEmptyState_showsDemoLibraryOptionAndRefreshUsbDevices() {
        var enableDemoClicks = 0
        var refreshUsbClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = UsbMusicUiState(
                            isEmulatorEnvironment = true,
                            isDemoModeActive = false
                        ),
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = { refreshUsbClicks++ },
                        onEnableDemoMode = { enableDemoClicks++ },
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
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No USB Pen Drive Visible in Emulator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_demo_library_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("usb_music_empty_refresh_usb_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, enableDemoClicks)
        assertEquals(1, refreshUsbClicks)
    }

    @Test
    fun demoModeActiveUi_clearlyLabelsAllDemoContentAndSupportsExitDemo() {
        val demos = DemoMusicCatalog.demoTracks
        val firstDemo = demos.first()
        var exitDemoClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = UsbMusicUiState(
                            isEmulatorEnvironment = true,
                            isDemoModeActive = true,
                            allTracks = demos,
                            folders = UsbMusicLibraryRepository.buildFolderGroups(demos),
                            albums = UsbMusicLibraryRepository.buildAlbumGroups(demos),
                            artists = UsbMusicLibraryRepository.buildArtistGroups(demos),
                            playback = UsbMusicPlaybackState(
                                currentTrack = firstDemo,
                                queue = demos,
                                queueIndex = 0,
                                isPlaying = true,
                                positionMs = 30_000L,
                                durationMs = firstDemo.durationMs
                            )
                        ),
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = {},
                        onEnableDemoMode = {},
                        onDisableDemoMode = { exitDemoClicks++ },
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
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_header_demo_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_demo_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_now_playing_demo_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_track_demo_badge_Midnight Highway", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_exit_demo_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, exitDemoClicks)
    }

    @Test
    fun dashboardMiniPlayer_showsDemoBadgeWhenPlayingDemoTrack() {
        val firstDemo = DemoMusicCatalog.demoTracks.first()
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleStatus,
                        mediaState = MediaUiState(
                            trackTitle = firstDemo.title,
                            artistName = firstDemo.artist,
                            isPlaying = true,
                            isActiveSession = true,
                            hasNotificationAccess = true,
                            activeAppLabel = "Demo Music"
                        ),
                        volumeState = sampleVolume,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        appleCarPlaySubLabel = null,
                        onPowerClick = {},
                        onHeaderBluetoothClick = {},
                        onHeaderMenuClick = {},
                        onMediaHeaderClick = {},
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
                        usbMusicPlayback = UsbMusicPlaybackState(
                            currentTrack = firstDemo,
                            isPlaying = true,
                            positionMs = 15_000L,
                            durationMs = firstDemo.durationMs
                        )
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("now_playing_mini_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_player_demo_badge", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun navigation_tappingMusicCardAndBottomMusicButton_opensUsbMusicPlayerAndLoadsDemoLibrary() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                val navController = rememberNavController()
                var musicState by remember {
                    mutableStateOf(
                        UsbMusicUiState(
                            isEmulatorEnvironment = true,
                            isDemoModeActive = false
                        )
                    )
                }

                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                systemStatus = sampleStatus,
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
                                    navController.navigate(ROUTE_USB_MUSIC) { launchSingleTop = true }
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
                                usbMusicPlayback = musicState.playback,
                                onOpenUsbMusicPlayer = {
                                    navController.navigate(ROUTE_USB_MUSIC) { launchSingleTop = true }
                                },
                                primaryWidgetMode = com.example.widgets.ClockMusicSlotMode.MUSIC
                            )
                        }

                        composable(ROUTE_USB_MUSIC) {
                            UsbMusicPlayerScreenContent(
                                systemStatus = sampleStatus,
                                uiState = musicState,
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
                                    musicState = musicState.copy(
                                        isDemoModeActive = true,
                                        allTracks = demos,
                                        folders = UsbMusicLibraryRepository.buildFolderGroups(demos),
                                        albums = UsbMusicLibraryRepository.buildAlbumGroups(demos),
                                        artists = UsbMusicLibraryRepository.buildArtistGroups(demos)
                                    )
                                },
                                onDisableDemoMode = {
                                    musicState = musicState.copy(
                                        isDemoModeActive = false,
                                        allTracks = emptyList()
                                    )
                                },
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
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        // 1. Page 1 Music card clearly displays USB Music entry point and opens USB Music Player directly
        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_open_usb_music_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_panel_card").performClick()
        composeTestRule.waitForIdle()

        // 2. USB Music Player screen is now open and Demo Music Library is immediately accessible
        composeTestRule.onNodeWithTag("usb_music_player_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_demo_library_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // 3. Demo songs load cleanly with unmistakable DEMO banner & labels
        composeTestRule.onNodeWithTag("usb_music_demo_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_track_Midnight Highway").assertIsDisplayed()

        // 4. Return to Home Dashboard and verify bottom bar Music Player button also opens the same player
        composeTestRule.onNodeWithTag("usb_music_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_music_player_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_player_screen").assertIsDisplayed()
    }
}
