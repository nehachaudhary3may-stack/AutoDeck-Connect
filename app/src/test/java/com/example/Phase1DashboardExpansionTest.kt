package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.media.MediaUiState
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicPlaybackState
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.HomeMediaSourceResolver
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.AnalogClockWidgetFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Robolectric JVM suite verifying Phase 1: Dashboard & Widgets expansion:
 * - Obsidian Cobalt OEM theme palette, icon recommendation, and Day/Night toggle
 * - HomeMediaSourceResolver dual-source unification (USB/local/demo vs external MediaSession)
 * - Home Quick Settings Panel overlay and all system/launcher shortcuts
 * - Analog Clock hero date readout visibility at compact height
 *
 * Physical head-unit verification (hardware brightness write, live Wi-Fi/BT/Hotspot toggles,
 * real USB pen-drive mounting, Android 10 head-unit display scaling) must be checked on device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class Phase1DashboardExpansionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val baseStatus = SystemStatusState(
        batteryPercent = 88,
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val baseVolume = VolumeUiState(
        currentIndex = 9,
        maxIndex = 15,
        volumePercent = 60,
        isMuted = false
    )

    private fun sampleTrack(
        origin: MusicSourceOrigin = MusicSourceOrigin.USB_DRIVE,
        title: String = "Highway Horizon",
        artist: String = "Creta Mix",
        album: String = "Drive 2026"
    ) = UsbAudioTrack(
        uriString = "content://usb/${origin.storageKey}/track_1.mp3",
        title = title,
        artist = artist,
        album = album,
        displayName = "track_1.mp3",
        folderKey = "usb_root",
        folderName = "USB Root",
        rootTreeUri = "content://usb",
        origin = origin,
        mimeType = "audio/mpeg",
        durationMs = 215_000L
    )

    @Test
    fun `obsidian cobalt palette resolves as dark OEM theme with minimal monochrome icons`() {
        val palette = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.OBSIDIAN_COBALT)
        assertEquals(AutoDeckThemeId.OBSIDIAN_COBALT, palette.id)
        assertFalse(palette.isLightTheme)
        assertEquals(Color(0xFF0B0E14), palette.backgroundTop)
        assertEquals(Color(0xFF07090D), palette.backgroundBottom)
        assertEquals(Color(0xFF3B82F6), palette.accent)
        assertEquals(Color(0xFF60A5FA), palette.accentSoft)
        assertEquals(
            AutoDeckIconStyle.MINIMAL_MONOCHROME,
            AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.OBSIDIAN_COBALT)
        )
        assertTrue(AutoDeckThemeId.permanentThemes.contains(AutoDeckThemeId.OBSIDIAN_COBALT))
        assertEquals(AutoDeckThemeId.OBSIDIAN_COBALT, AutoDeckThemeId.fromKey("obsidian_cobalt"))
    }

    @Test
    fun `toggleDayNightTheme flips cleanly between daytime white and dark obsidian cobalt`() {
        assertEquals(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeEngine.toggleDayNightTheme(AutoDeckThemeId.WHITE_MODE)
        )
        assertEquals(
            AutoDeckThemeId.WHITE_MODE,
            AutoDeckThemeEngine.toggleDayNightTheme(AutoDeckThemeId.OBSIDIAN_COBALT)
        )
        assertEquals(
            AutoDeckThemeId.WHITE_MODE,
            AutoDeckThemeEngine.toggleDayNightTheme(AutoDeckThemeId.ORIGINAL_PURPLE)
        )
        // Guard against a light preferredNightTheme fallback
        assertEquals(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeEngine.toggleDayNightTheme(
                currentThemeId = AutoDeckThemeId.WHITE_MODE,
                preferredNightTheme = AutoDeckThemeId.BEIGE
            )
        )
    }

    @Test
    fun `homeMediaSourceResolver prefers live USB playback and reflects source origin label`() {
        val externalIdle = MediaUiState(hasNotificationAccess = true)
        val usbPlaying = UsbMusicPlaybackState(
            currentTrack = sampleTrack(origin = MusicSourceOrigin.USB_DRIVE),
            isPlaying = true,
            positionMs = 45_000L,
            durationMs = 215_000L
        )

        assertTrue(HomeMediaSourceResolver.isNativeUsbSourceActive(externalIdle, usbPlaying))
        val resolved = HomeMediaSourceResolver.resolveEffectiveMediaState(externalIdle, usbPlaying)
        assertTrue(resolved.isActiveSession)
        assertTrue(resolved.isPlaying)
        assertEquals("Highway Horizon", resolved.trackTitle)
        assertEquals("Creta Mix", resolved.artistName)
        assertEquals("USB Music", resolved.activeAppLabel)
        assertEquals(45_000L, resolved.positionMs)
        assertEquals(215_000L, resolved.durationMs)
        assertTrue(resolved.hasNotificationAccess)

        // Internal storage origin maps to "Local Music"
        val localResolved = HomeMediaSourceResolver.resolveEffectiveMediaState(
            externalIdle,
            usbPlaying.copy(currentTrack = sampleTrack(origin = MusicSourceOrigin.INTERNAL_STORAGE))
        )
        assertEquals("Local Music", localResolved.activeAppLabel)

        // Single file origin maps to "Local File"
        val fileResolved = HomeMediaSourceResolver.resolveEffectiveMediaState(
            externalIdle,
            usbPlaying.copy(currentTrack = sampleTrack(origin = MusicSourceOrigin.SINGLE_FILE))
        )
        assertEquals("Local File", fileResolved.activeAppLabel)

        // Demo origin maps to "Demo Music"
        val demoResolved = HomeMediaSourceResolver.resolveEffectiveMediaState(
            externalIdle,
            usbPlaying.copy(currentTrack = sampleTrack(origin = MusicSourceOrigin.DEMO_TEST))
        )
        assertEquals("Demo Music", demoResolved.activeAppLabel)
    }

    @Test
    fun `homeMediaSourceResolver prefers active external media over paused USB and avoids fake metadata`() {
        val emptyExternal = MediaUiState()
        val emptyUsb = UsbMusicPlaybackState()
        assertFalse(HomeMediaSourceResolver.isNativeUsbSourceActive(emptyExternal, emptyUsb))
        val idleResolved = HomeMediaSourceResolver.resolveEffectiveMediaState(emptyExternal, emptyUsb)
        assertFalse(idleResolved.isActiveSession)
        assertEquals("", idleResolved.trackTitle)

        val externalPlaying = MediaUiState(
            isActiveSession = true,
            isPlaying = true,
            trackTitle = "BT Live Track",
            artistName = "Phone",
            activeAppLabel = "Bluetooth Audio"
        )
        val usbPaused = UsbMusicPlaybackState(
            currentTrack = sampleTrack(origin = MusicSourceOrigin.USB_DRIVE),
            isPlaying = false
        )
        assertFalse(HomeMediaSourceResolver.isNativeUsbSourceActive(externalPlaying, usbPaused))
        val resolvedPlaying = HomeMediaSourceResolver.resolveEffectiveMediaState(externalPlaying, usbPaused)
        assertEquals("BT Live Track", resolvedPlaying.trackTitle)
        assertEquals("Bluetooth Audio", resolvedPlaying.activeAppLabel)

        // When both paused and external has no track, fall back to loaded USB track
        assertTrue(HomeMediaSourceResolver.isNativeUsbSourceActive(emptyExternal, usbPaused))
        assertEquals(
            "Highway Horizon",
            HomeMediaSourceResolver.resolveEffectiveMediaState(emptyExternal, usbPaused).trackTitle
        )
    }

    @Test
    fun `quickSettingsPanel opens from header and invokes all theme brightness and launcher callbacks`() {
        var dayNightClicks = 0
        var obsidianClicks = 0
        var writeSettingsClicks = 0
        var wifiClicks = 0
        var btClicks = 0
        var hotspotClicks = 0
        var muteClicks = 0
        var appsClicks = 0
        var widgetsClicks = 0
        var voiceClicks = 0
        var screensaverClicks = 0
        var autoDeckSettingsClicks = 0
        var androidSettingsClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    DashboardScreen(
                        systemStatus = baseStatus,
                        mediaState = MediaUiState(),
                        volumeState = baseVolume,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        onPowerClick = { screensaverClicks++ },
                        onHeaderBluetoothClick = { btClicks++ },
                        onHeaderMenuClick = { appsClicks++ },
                        onMediaHeaderClick = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onMediaSeekTo = {},
                        onAndroidAutoClick = {},
                        onRadioClick = {},
                        onPhoneClick = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = { muteClicks++ },
                        onRefreshVolume = {},
                        onVoiceMicClick = { voiceClicks++ },
                        onWidgetsClick = { widgetsClicks++ },
                        currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                        brightnessState = BrightnessUiState(percent = 65, canWriteSystemSettings = false),
                        onBrightnessChange = {},
                        onRequestWriteSettings = { writeSettingsClicks++ },
                        onToggleWifiQuickControl = { wifiClicks++ },
                        onOpenHotspotSettings = { hotspotClicks++ },
                        onToggleDayNightTheme = { dayNightClicks++ },
                        onSelectObsidianTheme = { obsidianClicks++ },
                        onOpenAutoDeckSettings = { autoDeckSettingsClicks++ },
                        onOpenAndroidSettings = { androidSettingsClicks++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Open Quick Settings Panel
        composeTestRule.onNodeWithTag("header_quick_settings_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_settings_panel").assertIsDisplayed()

        // Controls that keep the panel open
        composeTestRule.onNodeWithTag("quick_settings_day_night_toggle").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("quick_settings_obsidian_theme").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("quick_settings_brightness_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_settings_write_settings_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("quick_settings_mute").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, dayNightClicks)
        assertEquals(1, obsidianClicks)
        assertEquals(1, writeSettingsClicks)
        assertEquals(1, muteClicks)

        // Close button dismisses panel cleanly
        composeTestRule.onNodeWithTag("quick_settings_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_settings_panel").assertDoesNotExist()

        // Verify dismiss-on-action shortcuts
        val actionChecks = listOf(
            "quick_settings_wifi" to { wifiClicks },
            "quick_settings_bluetooth" to { btClicks },
            "quick_settings_hotspot" to { hotspotClicks },
            "quick_settings_apps_button" to { appsClicks },
            "quick_settings_widgets_button" to { widgetsClicks },
            "quick_settings_voice_button" to { voiceClicks },
            "quick_settings_screensaver_button" to { screensaverClicks },
            "quick_settings_autodeck_settings" to { autoDeckSettingsClicks },
            "quick_settings_android_settings" to { androidSettingsClicks }
        )
        for ((tag, countProvider) in actionChecks) {
            composeTestRule.onNodeWithTag("header_quick_settings_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(tag).performScrollTo().performClick()
            composeTestRule.waitForIdle()
            assertEquals("Expected callback for $tag", 1, countProvider())
        }
    }

    @Test
    fun `analogClockHeroDisplaysDateReadoutAtCompactHeight`() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 300.dp, height = 140.dp)) {
                    AnalogClockWidgetFace(
                        showDigitalReadout = true,
                        heroLayout = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analog_clock_date_readout").assertIsDisplayed()
    }
}
