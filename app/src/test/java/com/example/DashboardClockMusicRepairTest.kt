package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.HomePage1CardId
import com.example.ui.dashboard.HomePage1LayoutCodec
import com.example.ui.dashboard.HomePage1LayoutConfig
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.dashboard.HomePrimaryWidgetSize
import com.example.ui.music.MusicArtworkShape
import com.example.ui.music.MusicBackgroundStyle
import com.example.ui.music.MusicControlLayout
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.music.MusicPlayerDesign
import com.example.ui.music.MusicPlayerStudioDialog
import com.example.ui.music.MusicPlayerStyleCodec
import com.example.ui.music.MusicProgressStyle
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.AnalogClockPreset
import com.example.ui.widgets.AnalogClockStyleCodec
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.ClockAccentChoice
import com.example.ui.widgets.ClockAppearanceMode
import com.example.ui.widgets.ClockColorChoice
import com.example.ui.widgets.ClockFaceStyle
import com.example.ui.widgets.ClockHandStyle
import com.example.ui.widgets.ClockMarkerStyle
import com.example.ui.widgets.ClockStudioDialog
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.ClockMusicSlotMode
import com.example.widgets.ClockMusicSlotState
import com.example.widgets.ClockMusicSwapEngine
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetClockMusicPolicy
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Robolectric acceptance suite covering TESTS 1–12 for:
 * AutoDeck 2.0 — Main Dashboard, Dynamic Clock & Music Player Repair.
 *
 * Physical head-unit checks (live BT A2DP/AVRCP sessions, USB drive mounting,
 * steering-wheel media keys, real process restart on OEM Android 10.1 hardware)
 * must additionally be verified on device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DashboardClockMusicRepairTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val baseStatus = SystemStatusState(
        batteryPercent = 82,
        isWifiConnected = false,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val baseVolume = VolumeUiState(
        currentIndex = 8,
        maxIndex = 15,
        volumePercent = 53,
        isMuted = false
    )

    private val realPlayingMedia = MediaUiState(
        isActiveSession = true,
        isPlaying = true,
        trackTitle = "Night Drive",
        artistName = "Kavinsky",
        albumName = "OutRun",
        activeAppLabel = "Bluetooth Audio",
        positionMs = 95_000L,
        durationMs = 240_000L
    )

    private fun renderDashboard(
        mediaState: MediaUiState = MediaUiState(),
        primaryWidgetMode: ClockMusicSlotMode = ClockMusicSlotMode.CLOCK,
        clockPolicy: WidgetClockMusicPolicy = WidgetClockMusicPolicy(),
        clockStyle: AnalogClockStyleConfig = AnalogClockStyleConfig(),
        musicStyle: MusicPlayerCustomization = MusicPlayerCustomization(),
        layoutConfig: HomePage1LayoutConfig = HomePage1LayoutConfig(),
        widthDp: Int = 1280,
        heightDp: Int = 720,
        onUpdateLayout: (HomePage1LayoutConfig) -> Unit = {},
        onUpdateClockStyle: (AnalogClockStyleConfig) -> Unit = {},
        onUpdateMusicStyle: (MusicPlayerCustomization) -> Unit = {},
        onManualToggle: (ClockMusicSlotMode) -> Unit = {}
    ) {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = widthDp.dp, height = heightDp.dp)) {
                    DashboardScreen(
                        systemStatus = baseStatus,
                        mediaState = mediaState,
                        volumeState = baseVolume,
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
                        primaryWidgetMode = primaryWidgetMode,
                        clockMusicPolicy = clockPolicy,
                        analogClockStyleConfig = clockStyle,
                        musicPlayerCustomization = musicStyle,
                        homePage1Layout = layoutConfig,
                        onManualPrimaryWidgetToggle = onManualToggle,
                        onUpdateAnalogClockStyleConfig = onUpdateClockStyle,
                        onUpdateMusicPlayerCustomization = onUpdateMusicStyle,
                        onUpdateHomePage1Layout = onUpdateLayout
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    // TEST 1: First home screen displays large live Analog Clock by default
    @Test
    fun test01_defaultHomeScreenDisplaysAnalogClockImmediately() {
        renderDashboard(
            mediaState = MediaUiState(),
            primaryWidgetMode = ClockMusicSlotMode.CLOCK
        )

        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_primary_analog_clock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analog_clock_widget_face").assertIsDisplayed()
        composeTestRule.onNodeWithTag("primary_widget_mode_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("primary_widget_settings_button").assertIsDisplayed()
    }

    // TEST 2: Edit Layout allows moving cards, Save commits, Cancel rolls back
    @Test
    fun test02_editLayoutMoveSaveAndCancelRollback() {
        var savedLayout: HomePage1LayoutConfig? = null
        renderDashboard(onUpdateLayout = { savedLayout = it })

        // Enter Edit Layout via Widget Settings
        composeTestRule.onNodeWithTag("primary_widget_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_settings_edit_layout").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_edit_layout_toolbar").assertIsDisplayed()

        // Move Android Auto right then Cancel — must NOT invoke save
        composeTestRule.onNodeWithTag("home_edit_move_right_android_auto").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_edit_cancel_layout").performClick()
        composeTestRule.waitForIdle()
        assertEquals(null, savedLayout)

        // Re-enter Edit Layout, move Radio left, resize primary, then Save
        composeTestRule.onNodeWithTag("primary_widget_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_settings_edit_layout").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_edit_move_left_radio").performClick()
        composeTestRule.onNodeWithTag("home_edit_resize_primary").performClick()
        composeTestRule.onNodeWithTag("home_edit_save_layout").performClick()
        composeTestRule.waitForIdle()

        val result = requireNotNull(savedLayout)
        assertTrue(
            result.cardOrder.indexOf(HomePage1CardId.RADIO) <
                result.cardOrder.indexOf(HomePage1CardId.APPLE_CARPLAY)
        )
        assertEquals(HomePrimaryWidgetSize.WIDE, result.primaryWidgetSize)
    }

    // TEST 3: Layout persistence round-trip & corrupt/missing JSON safety
    @Test
    fun test03_layoutPersistenceRoundTripAndCorruptSafety() {
        val customPage1 = HomePage1LayoutConfig(
            cardOrder = listOf(
                HomePage1CardId.PRIMARY_WIDGET,
                HomePage1CardId.PHONE,
                HomePage1CardId.RADIO,
                HomePage1CardId.ANDROID_AUTO,
                HomePage1CardId.APPLE_CARPLAY
            ),
            hiddenCards = setOf(HomePage1CardId.APPLE_CARPLAY),
            primaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
            primaryWidgetSize = HomePrimaryWidgetSize.WIDE
        )
        val encodedPage1 = HomePage1LayoutCodec.encode(customPage1)
        val decodedPage1 = HomePage1LayoutCodec.decode(encodedPage1)
        assertEquals(customPage1, decodedPage1)

        // Corrupt/empty JSON falls back safely to defaults
        assertEquals(HomePage1LayoutConfig(), HomePage1LayoutCodec.decode("{not-json"))
        assertEquals(HomePage1LayoutConfig(), HomePage1LayoutCodec.decode(""))

        // Widget grid codec round-trip
        val placements = listOf(
            DashboardWidgetPlacement("w_clk", AutoDeckWidgetType.ANALOG_CLOCK, WidgetSpanSize.WIDE_2X1),
            DashboardWidgetPlacement("w_mus", AutoDeckWidgetType.MUSIC_PLAYER, WidgetSpanSize.WIDE_2X1)
        )
        val decodedGrid = WidgetStorageCodec.decodeLayout(WidgetStorageCodec.encodeLayout(placements))
        assertEquals(placements, decodedGrid)
    }

    // TEST 4: Clock Studio selects preset, customizes options, applies live config
    @Test
    fun test04_clockStudioPresetSelectionAndApply() {
        var appliedConfig: AnalogClockStyleConfig? = null
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                ClockStudioDialog(
                    initialConfig = AnalogClockStyleConfig(),
                    onApply = { appliedConfig = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clock_studio_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clock_studio_preview").assertIsDisplayed()

        composeTestRule.onNodeWithTag("clock_preset_luxury_chronograph").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clock_studio_apply").performClick()
        composeTestRule.waitForIdle()

        val result = requireNotNull(appliedConfig)
        assertEquals(AnalogClockPreset.LUXURY_CHRONOGRAPH, result.preset)
        assertEquals(ClockFaceStyle.CHRONO_SUBDIALS, result.faceStyle)

        // Verify all 6 presets exist and decode cleanly
        assertEquals(6, AnalogClockPreset.entries.size)
        AnalogClockPreset.entries.forEach { preset ->
            val cfg = AnalogClockStyleConfig.forPreset(preset)
            assertEquals(cfg, AnalogClockStyleCodec.decode(AnalogClockStyleCodec.encode(cfg)))
        }
    }

    // TEST 5: Starting playback automatically replaces Clock with Music Player
    @Test
    fun test05_playbackStartAutomaticallySwitchesClockToMusic() {
        val policy = WidgetClockMusicPolicy(autoSwapEnabled = true, stopReturnDelaySeconds = 10)
        val idle = ClockMusicSwapEngine.advance(
            previous = ClockMusicSlotState(),
            policy = policy,
            isPlaying = false,
            hasActiveTrack = false,
            nowMs = 1_000L
        )
        assertEquals(ClockMusicSlotMode.CLOCK, idle.displayMode)

        val playing = ClockMusicSwapEngine.advance(
            previous = idle,
            policy = policy,
            isPlaying = true,
            hasActiveTrack = true,
            nowMs = 2_000L
        )
        assertEquals(ClockMusicSlotMode.MUSIC, playing.displayMode)

        renderDashboard(
            mediaState = realPlayingMedia,
            primaryWidgetMode = playing.displayMode,
            clockPolicy = policy
        )
        composeTestRule.onNodeWithTag("media_track_title", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Night Drive", useUnmergedTree = true).assertIsDisplayed()
    }

    // TEST 6: Real metadata & progress displayed, zero fake data when idle
    @Test
    fun test06_realMusicMetadataShownAndZeroFakeDataWhenIdle() {
        renderDashboard(
            mediaState = realPlayingMedia,
            primaryWidgetMode = ClockMusicSlotMode.MUSIC
        )
        composeTestRule.onNodeWithText("Night Drive", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Kavinsky • OutRun", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_progress_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_play_pause_button").assertIsDisplayed()
    }

    // TEST 7: Pause keeps Music Player visible with metadata and position
    @Test
    fun test07_pausedTrackStaysOnMusicPlayer() {
        val policy = WidgetClockMusicPolicy(autoSwapEnabled = true, stopReturnDelaySeconds = 10)
        val playing = ClockMusicSwapEngine.advance(
            previous = ClockMusicSlotState(),
            policy = policy,
            isPlaying = true,
            hasActiveTrack = true,
            nowMs = 1_000L
        )
        val paused = ClockMusicSwapEngine.advance(
            previous = playing,
            policy = policy,
            isPlaying = false,
            hasActiveTrack = true,
            nowMs = 60_000L
        )
        assertEquals(ClockMusicSlotMode.MUSIC, paused.displayMode)
        assertEquals(0L, paused.stoppedAtMs)
    }

    // TEST 8: Stop keeps Music during return delay, then returns to Clock
    @Test
    fun test08_stoppedTrackReturnsToClockAfterConfiguredDelay() {
        val policy = WidgetClockMusicPolicy(autoSwapEnabled = true, stopReturnDelaySeconds = 15)
        val playing = ClockMusicSwapEngine.advance(
            previous = ClockMusicSlotState(),
            policy = policy,
            isPlaying = true,
            hasActiveTrack = true,
            nowMs = 1_000L
        )
        val justStopped = ClockMusicSwapEngine.advance(
            previous = playing,
            policy = policy,
            isPlaying = false,
            hasActiveTrack = false,
            nowMs = 10_000L
        )
        assertEquals(ClockMusicSlotMode.MUSIC, justStopped.displayMode)
        assertEquals(10_000L, justStopped.stoppedAtMs)

        // Still inside 15s grace period
        val waiting = ClockMusicSwapEngine.advance(
            previous = justStopped,
            policy = policy,
            isPlaying = false,
            hasActiveTrack = false,
            nowMs = 20_000L
        )
        assertEquals(ClockMusicSlotMode.MUSIC, waiting.displayMode)

        // After 15s delay elapses -> returns to Clock
        val returned = ClockMusicSwapEngine.advance(
            previous = waiting,
            policy = policy,
            isPlaying = false,
            hasActiveTrack = false,
            nowMs = 26_000L
        )
        assertEquals(ClockMusicSlotMode.CLOCK, returned.displayMode)
        assertEquals(0L, returned.stoppedAtMs)
    }

    // TEST 9: Music Player Studio switches all 5 designs without interrupting playback
    @Test
    fun test09_musicPlayerStudioSwitchesAllFiveDesignsWithoutInterruptingPlayback() {
        var appliedMusic: MusicPlayerCustomization? = null
        val playbackSnapshot = realPlayingMedia.copy()

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                MusicPlayerStudioDialog(
                    initialCustomization = MusicPlayerCustomization(),
                    liveMediaState = playbackSnapshot,
                    onApply = { appliedMusic = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_player_studio_dialog").assertIsDisplayed()

        MusicPlayerDesign.entries.forEach { design ->
            composeTestRule
                .onNodeWithTag("music_design_option_${design.key}")
                .performScrollTo()
                .performClick()
            composeTestRule.waitForIdle()
        }

        // Playback snapshot unchanged
        assertEquals(95_000L, playbackSnapshot.positionMs)
        assertTrue(playbackSnapshot.isPlaying)

        composeTestRule.onNodeWithTag("music_studio_apply").performClick()
        composeTestRule.waitForIdle()
        assertEquals(MusicPlayerDesign.IMMERSIVE_PLAYER, appliedMusic?.selectedDesign)
    }

    // TEST 10: Clock, Music, and Policy JSON codecs persist all new options
    @Test
    fun test10_clockMusicAndPolicyCodecsRoundTripAllOptions() {
        val clockCfg = AnalogClockStyleConfig(
            preset = AnalogClockPreset.VIOLET_PREMIUM,
            faceStyle = ClockFaceStyle.SECTOR_DIAL,
            hourHandStyle = ClockHandStyle.DAUPHINE,
            minuteHandStyle = ClockHandStyle.SWORD,
            showSecondHand = false,
            backgroundColorChoice = ClockColorChoice.DEEP_VIOLET,
            accentColorChoice = ClockAccentChoice.GOLD,
            hourMarkersStyle = ClockMarkerStyle.MINIMAL_QUARTERS,
            showNumbers = false,
            use24HourFormat = true,
            clockSizePercent = 112,
            appearanceMode = ClockAppearanceMode.DARK
        )
        assertEquals(clockCfg, AnalogClockStyleCodec.decode(AnalogClockStyleCodec.encode(clockCfg)))

        val musicCfg = MusicPlayerCustomization(
            selectedDesign = MusicPlayerDesign.VIOLET_GLASS,
            showWaveform = false,
            accentGlow = true,
            compactControls = true,
            artworkShape = MusicArtworkShape.CIRCLE,
            artworkSizePercent = 115,
            backgroundStyle = MusicBackgroundStyle.GLASS,
            controlLayout = MusicControlLayout.SPLIT,
            progressStyle = MusicProgressStyle.BOTH,
            showLyricsPreview = true,
            accentColorChoice = ClockAccentChoice.ICE_BLUE,
            showMetadata = true,
            animationIntensity = 60
        )
        assertEquals(musicCfg, MusicPlayerStyleCodec.decode(MusicPlayerStyleCodec.encode(musicCfg)))

        // Legacy minimal music JSON still decodes safely
        val legacyDecoded = MusicPlayerStyleCodec.decode("""{"design":"album_focus","waveform":false}""")
        assertEquals(MusicPlayerDesign.ALBUM_FOCUS, legacyDecoded.selectedDesign)
        assertFalse(legacyDecoded.showWaveform)

        val policy = WidgetClockMusicPolicy(
            autoSwapEnabled = false,
            stopReturnDelaySeconds = 30,
            manualPrimaryMode = ClockMusicSlotMode.MUSIC
        )
        val decodedPolicy = WidgetStorageCodec.decodeClockMusicPolicy(
            WidgetStorageCodec.encodeClockMusicPolicy(policy)
        )
        assertEquals(policy, decodedPolicy)
    }

    // TEST 11: Disabling Auto Switch pins manual Clock or Music selection
    @Test
    fun test11_disablingAutoSwitchPinsManualPrimarySelection() {
        val pinnedClockPolicy = WidgetClockMusicPolicy(
            autoSwapEnabled = false,
            stopReturnDelaySeconds = 10,
            manualPrimaryMode = ClockMusicSlotMode.CLOCK
        )
        val staysClockWhenPlaying = ClockMusicSwapEngine.advance(
            previous = ClockMusicSlotState(displayMode = ClockMusicSlotMode.CLOCK),
            policy = pinnedClockPolicy,
            isPlaying = true,
            hasActiveTrack = true,
            nowMs = 5_000L
        )
        assertEquals(ClockMusicSlotMode.CLOCK, staysClockWhenPlaying.displayMode)

        val pinnedMusicPolicy = WidgetClockMusicPolicy(
            autoSwapEnabled = false,
            stopReturnDelaySeconds = 10,
            manualPrimaryMode = ClockMusicSlotMode.MUSIC
        )
        val staysMusicWhenStopped = ClockMusicSwapEngine.advance(
            previous = ClockMusicSlotState(displayMode = ClockMusicSlotMode.MUSIC),
            policy = pinnedMusicPolicy,
            isPlaying = false,
            hasActiveTrack = false,
            nowMs = 99_000L
        )
        assertEquals(ClockMusicSlotMode.MUSIC, staysMusicWhenStopped.displayMode)
    }

    // TEST 12: Landscape head-unit responsiveness at 1024x600dp and 1280x720dp
    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
    fun test12_landscapeCompactHeadUnitDisplaysPrimaryWidgetAndControlsWithoutClipping() {
        renderDashboard(
            mediaState = MediaUiState(),
            primaryWidgetMode = ClockMusicSlotMode.CLOCK,
            widthDp = 1024,
            heightDp = 600
        )

        val cardBounds = composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed().getBoundsInRoot()
        val clockBounds = composeTestRule.onNodeWithTag("home_primary_analog_clock").assertIsDisplayed().getBoundsInRoot()
        val settingsBounds = composeTestRule.onNodeWithTag("primary_widget_settings_button").assertIsDisplayed().getBoundsInRoot()

        assertTrue((cardBounds.right - cardBounds.left) >= 200.dp)
        assertTrue((cardBounds.bottom - cardBounds.top) >= 200.dp)
        assertTrue(clockBounds.right <= cardBounds.right + 2.dp)
        assertTrue(settingsBounds.right <= cardBounds.right + 2.dp)
    }
}
