package com.example

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.music.MusicLibrarySection
import com.example.music.MusicSourceFilter
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicLibraryRepository
import com.example.music.UsbMusicPlaybackState
import com.example.music.UsbMusicUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.music.UsbMusicPlayerScreenContent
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
class PremiumMusicPlayerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStatus = SystemStatusState(
        formattedTime = "18:45",
        formattedDate = "Fri, 18/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleVolume = VolumeUiState(
        currentIndex = 11,
        maxIndex = 15,
        volumePercent = 73,
        isMuted = false
    )

    private val localTrack = UsbAudioTrack(
        uriString = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2FRaanjhanaa.mp3",
        title = "Raanjhanaa",
        artist = "A. R. Rahman",
        album = "Raanjhanaa OST",
        displayName = "Raanjhanaa.mp3",
        folderKey = "internal_music",
        folderName = "Internal / Music",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/primary%3AMusic",
        origin = MusicSourceOrigin.INTERNAL_STORAGE,
        mimeType = "audio/mpeg",
        durationMs = 252_000L
    )

    private val usbTrackNoAlbum = UsbAudioTrack(
        uriString = "content://com.android.externalstorage.documents/tree/USB1-9988%3A/document/USB1-9988%3ADrive.flac",
        title = "Highway Horizon",
        artist = "AutoDeck Audio",
        album = "",
        displayName = "Drive.flac",
        folderKey = "usb1_root",
        folderName = "SanDisk USB",
        rootTreeUri = "content://com.android.externalstorage.documents/tree/USB1-9988%3A",
        origin = MusicSourceOrigin.USB_DRIVE,
        mimeType = "audio/flac",
        durationMs = 210_000L
    )

    @Test
    fun oemPlayer_displaysArtworkTitleArtistAlbumControlsVolumeAndLocalSourceIndicator() {
        val sampleArt = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        var playPauseClicks = 0
        var prevClicks = 0
        var nextClicks = 0
        var shuffleClicks = 0
        var repeatClicks = 0
        var muteClicks = 0

        val tracks = listOf(localTrack, usbTrackNoAlbum)
        val uiState = UsbMusicUiState(
            allTracks = tracks,
            folders = UsbMusicLibraryRepository.buildFolderGroups(tracks),
            albums = UsbMusicLibraryRepository.buildAlbumGroups(tracks),
            artists = UsbMusicLibraryRepository.buildArtistGroups(tracks),
            selectedSection = MusicLibrarySection.ALL_SONGS,
            playback = UsbMusicPlaybackState(
                currentTrack = localTrack,
                currentArtwork = sampleArt,
                queue = tracks,
                queueIndex = 0,
                isPlaying = true,
                positionMs = 74_000L,
                durationMs = 252_000L,
                shuffleEnabled = true,
                repeatMode = MediaRepeatMode.ALL
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = uiState,
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(config = EqualizerConfig(masterEnabled = true)),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
                        onRemoveStorageRoot = {},
                        onRefreshLibrary = {},
                        onSelectSection = {},
                        onSelectGroup = {},
                        onPlayTrack = { _, _ -> },
                        onPlayPause = { playPauseClicks++ },
                        onPrevious = { prevClicks++ },
                        onNext = { nextClicks++ },
                        onSeekTo = {},
                        onToggleShuffle = { shuffleClicks++ },
                        onCycleRepeat = { repeatClicks++ },
                        onToggleFavourite = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = { muteClicks++ },
                        onOpenSoundStudio = {},
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Verify all required Prompt 9 elements are displayed
        composeTestRule.onNodeWithTag("usb_now_playing_source_indicator")
            .assertIsDisplayed()
            .assertTextContains("Local Storage", substring = true)
        composeTestRule.onNodeWithTag("usb_now_playing_artwork").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_now_playing_title").assertIsDisplayed().assertTextContains("Raanjhanaa")
        composeTestRule.onNodeWithTag("usb_now_playing_artist").assertIsDisplayed().assertTextContains("A. R. Rahman")
        composeTestRule.onNodeWithTag("usb_now_playing_album").assertIsDisplayed().assertTextContains("Raanjhanaa OST")
        composeTestRule.onNodeWithTag("usb_now_playing_format_badge").assertIsDisplayed().assertTextContains("MP3")
        composeTestRule.onNodeWithTag("usb_music_seek_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_elapsed_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_duration_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_volume_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_sound_studio_chip").assertIsDisplayed()

        // Verify interactive transport + shuffle + repeat + volume mute
        composeTestRule.onNodeWithTag("usb_music_play_pause_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_prev_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_next_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_shuffle_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_repeat_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_volume_mute_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, playPauseClicks)
        assertEquals(1, prevClicks)
        assertEquals(1, nextClicks)
        assertEquals(1, shuffleClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, muteClicks)
    }

    @Test
    fun oemPlayer_supportsUsbSourceAlbumFallbackAndBluetoothPlaybackDeckSwitching() {
        val sampleArt = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        var btPlayPauseClicks = 0
        var btNextClicks = 0
        var btShuffleClicks = 0
        var btRepeatClicks = 0
        var selectedFilter: MusicSourceFilter? = null

        val uiState = UsbMusicUiState(
            allTracks = listOf(usbTrackNoAlbum, localTrack),
            folders = UsbMusicLibraryRepository.buildFolderGroups(listOf(usbTrackNoAlbum, localTrack)),
            albums = UsbMusicLibraryRepository.buildAlbumGroups(listOf(usbTrackNoAlbum, localTrack)),
            artists = UsbMusicLibraryRepository.buildArtistGroups(listOf(usbTrackNoAlbum, localTrack)),
            playback = UsbMusicPlaybackState(
                currentTrack = usbTrackNoAlbum,
                queue = listOf(usbTrackNoAlbum, localTrack),
                queueIndex = 0,
                isPlaying = false,
                positionMs = 15_000L,
                durationMs = 210_000L
            )
        )

        val connectedBtState = BluetoothConnectivityState(
            isSupported = true,
            isEnabled = true,
            connectedDevice = BluetoothDeviceItem(
                name = "iPhone 15 Pro",
                address = "AA:BB:CC:11:22:33",
                kind = BluetoothDeviceKind.PHONE,
                bondStatus = BluetoothDeviceBondStatus.BONDED,
                isConnected = true,
                isA2dpConnected = true
            )
        )
        val btMediaState = MediaUiState(
            hasNotificationAccess = true,
            isActiveSession = true,
            trackTitle = "Blinding Lights",
            artistName = "The Weeknd",
            albumName = "After Hours",
            albumArt = sampleArt,
            isPlaying = true,
            positionMs = 45_000L,
            durationMs = 200_000L,
            activePackageName = "com.android.bluetooth",
            activeAppLabel = "Bluetooth Audio"
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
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
                        onSelectSourceFilter = { selectedFilter = it },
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
                        onDismissNotice = {},
                        btState = connectedBtState,
                        externalMediaState = btMediaState,
                        onExternalPlayPause = { btPlayPauseClicks++ },
                        onExternalNext = { btNextClicks++ },
                        onExternalToggleShuffle = { btShuffleClicks++ },
                        onExternalCycleRepeat = { btRepeatClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // 1. Initially shows USB Audio source indicator + explicit album fallback + FLAC badge
        composeTestRule.onNodeWithTag("usb_now_playing_source_indicator")
            .assertTextContains("USB Audio", substring = true)
        composeTestRule.onNodeWithTag("usb_now_playing_album").assertIsDisplayed().assertTextContains("Single / Unknown Album")
        composeTestRule.onNodeWithTag("usb_now_playing_format_badge").assertTextContains("FLAC")

        // 2. Switch to Bluetooth deck via library source pill
        composeTestRule.onNodeWithTag("usb_music_filter_bluetooth").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // 3. Now Playing deck now displays live Bluetooth track, artist, album, source indicator, and routes transport to external Bluetooth controls
        composeTestRule.onNodeWithTag("usb_now_playing_source_indicator")
            .assertTextContains("Bluetooth Audio", substring = true)
        composeTestRule.onNodeWithTag("usb_now_playing_title").assertTextContains("Blinding Lights")
        composeTestRule.onNodeWithTag("usb_now_playing_artist").assertTextContains("The Weeknd")
        composeTestRule.onNodeWithTag("usb_now_playing_album").assertTextContains("After Hours")
        composeTestRule.onNodeWithTag("usb_now_playing_format_badge").assertTextContains("A2DP")

        composeTestRule.onNodeWithTag("usb_music_play_pause_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_next_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_shuffle_button").performClick()
        composeTestRule.onNodeWithTag("usb_music_repeat_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, btPlayPauseClicks)
        assertEquals(1, btNextClicks)
        assertEquals(1, btShuffleClicks)
        assertEquals(1, btRepeatClicks)

        // 4. Switch back via USB Drive source filter
        composeTestRule.onNodeWithTag("usb_music_filter_usb").performClick()
        composeTestRule.waitForIdle()
        assertEquals(MusicSourceFilter.USB_DRIVE, selectedFilter)
        composeTestRule.onNodeWithTag("usb_now_playing_title").assertTextContains("Highway Horizon")
    }

    @Test
    fun oemPlayer_showsHonestDisconnectedBluetoothCard_whenNoBluetoothConnected() {
        var openBtSettingsClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    UsbMusicPlayerScreenContent(
                        systemStatus = sampleStatus,
                        uiState = UsbMusicUiState(),
                        volumeState = sampleVolume,
                        equalizerState = EqualizerUiState(),
                        onBack = {},
                        onAddFolderClick = {},
                        onConnectVolumeClick = {},
                        onOpenAudioFileClick = {},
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
                        onDismissNotice = {},
                        btState = BluetoothConnectivityState(isSupported = true, isEnabled = true),
                        externalMediaState = MediaUiState(),
                        onOpenBluetoothSettings = { openBtSettingsClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("usb_music_bt_deck_toggle").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("usb_music_bt_disconnected_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bluetooth Audio Not Connected").assertIsDisplayed()
        composeTestRule.onNodeWithTag("usb_music_open_bt_settings_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, openBtSettingsClicks)
    }
}
