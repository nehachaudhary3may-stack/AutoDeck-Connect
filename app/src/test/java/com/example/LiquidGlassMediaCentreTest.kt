package com.example

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.dock.DrivingSide
import com.example.dock.LiquidDockLayoutMode
import com.example.dock.SmartAppDockCodec
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEngine
import com.example.dock.SmartAppDockEntry
import com.example.dock.SmartAppDockIconSize
import com.example.dock.SmartAppDockPosition
import com.example.launcher.InstalledApp
import com.example.media.DetectedMediaSession
import com.example.media.ExternalAudioSourceType
import com.example.media.KnownMediaApp
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.UsbMusicUiState
import com.example.system.SystemStatusState
import com.example.ui.dashboard.HomeMediaSourceResolver
import com.example.ui.media.AlbumArtColorExtractor
import com.example.ui.media.InterfaceAdaptationMode
import com.example.ui.media.LiquidGlassMediaCentreScreen
import com.example.ui.media.UniversalMediaAdaptation
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class LiquidGlassMediaCentreTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleApps = listOf(
        InstalledApp("com.google.android.apps.maps", "Maps", "Maps", null),
        InstalledApp("com.spotify.music", "Main", "Spotify", null),
        InstalledApp("org.videolan.vlc", "Vlc", "VLC", null)
    )

    @Test
    fun knownMediaAppsAndTimestampsResolveCorrectly() {
        assertEquals(KnownMediaApp.SPOTIFY, MediaSessionBridge.resolveKnownMediaApp("com.spotify.music", "Spotify"))
        assertEquals(KnownMediaApp.YOUTUBE_MUSIC, MediaSessionBridge.resolveKnownMediaApp("com.google.android.apps.youtube.music", "YouTube Music"))
        assertEquals(KnownMediaApp.AMAZON_MUSIC, MediaSessionBridge.resolveKnownMediaApp("com.amazon.mp3", "Amazon Music"))
        assertEquals(KnownMediaApp.APPLE_MUSIC, MediaSessionBridge.resolveKnownMediaApp("com.apple.android.music", "Apple Music"))
        assertEquals(KnownMediaApp.VLC, MediaSessionBridge.resolveKnownMediaApp("org.videolan.vlc", "VLC"))
        assertEquals(KnownMediaApp.AUTODECK_USB_LOCAL, MediaSessionBridge.resolveKnownMediaApp("", "USB Music"))
        assertEquals(KnownMediaApp.OTHER_COMPATIBLE, MediaSessionBridge.resolveKnownMediaApp("com.custom.radio", "RadioX"))

        assertEquals("1:21", MediaSessionBridge.formatElapsed(81_000L))
        assertEquals("-3:15", MediaSessionBridge.formatRemaining(81_000L, 276_000L))
        assertEquals("--:--", MediaSessionBridge.formatRemaining(5_000L, 0L))
    }

    @Test
    fun automaticInterfaceAdaptationSelectsModeA_B_AndC() {
        val aaState = MediaUiState(
            isActiveSession = true,
            activePackageName = "com.google.android.projection.gearhead",
            activeAppLabel = "Android Auto"
        )
        assertEquals(
            InterfaceAdaptationMode.ANDROID_AUTO_CONNECTED,
            UniversalMediaAdaptation.resolveMode(aaState)
        )

        val carPlayState = MediaUiState(
            isActiveSession = true,
            activePackageName = "com.zjinnova.zlink",
            activeAppLabel = "ZLink"
        )
        assertEquals(
            InterfaceAdaptationMode.APPLE_CARPLAY_CONNECTED,
            UniversalMediaAdaptation.resolveMode(carPlayState)
        )

        val spotifyState = MediaUiState(
            isActiveSession = true,
            activePackageName = "com.spotify.music",
            activeAppLabel = "Spotify"
        )
        assertEquals(
            InterfaceAdaptationMode.NATIVE_AUTODECK,
            UniversalMediaAdaptation.resolveMode(spotifyState)
        )
        assertEquals(
            InterfaceAdaptationMode.NATIVE_AUTODECK,
            UniversalMediaAdaptation.resolveMode(MediaUiState())
        )
    }

    @Test
    fun dockRhdDefaultLhdAdaptationAndManualOverrideProtectionRoundTrip() {
        // Default Hyundai Creta RHD -> RIGHT edge on wide displays
        val defaultCfg = SmartAppDockConfig()
        assertEquals(DrivingSide.RHD, defaultCfg.drivingSide)
        assertEquals(
            SmartAppDockPosition.RIGHT,
            SmartAppDockEngine.resolveLiquidMediaDockPosition(defaultCfg, maxWidthDp = 1280)
        )
        // Narrow viewport falls back cleanly to BOTTOM
        assertEquals(
            SmartAppDockPosition.BOTTOM,
            SmartAppDockEngine.resolveLiquidMediaDockPosition(defaultCfg, maxWidthDp = 412)
        )

        // Switching driving side without manual override updates default side
        val lhdAuto = SmartAppDockEngine.applyDrivingSide(defaultCfg, DrivingSide.LHD)
        assertEquals(
            SmartAppDockPosition.LEFT,
            SmartAppDockEngine.resolveLiquidMediaDockPosition(lhdAuto, maxWidthDp = 1280)
        )

        // Manual override to RIGHT is NEVER overwritten by switching driving side
        val manualRight = SmartAppDockEngine.applyManualPosition(lhdAuto, SmartAppDockPosition.RIGHT)
        assertTrue(manualRight.hasManualPositionOverride)
        val afterDrivingSideChange = SmartAppDockEngine.applyDrivingSide(manualRight, DrivingSide.LHD)
        assertEquals(
            SmartAppDockPosition.RIGHT,
            SmartAppDockEngine.resolveLiquidMediaDockPosition(afterDrivingSideChange, maxWidthDp = 1280)
        )

        // Full codec round-trip preserves all Liquid Glass Dock fields
        val richCfg = afterDrivingSideChange.copy(
            iconSize = SmartAppDockIconSize.LARGE,
            layoutMode = LiquidDockLayoutMode.EXPANDED,
            iconSpacingDp = 14,
            liquidGlassStyleEnabled = false,
            showClockInDock = false,
            showShortcutsInDock = true,
            pinnedApps = listOf(
                SmartAppDockEntry("com.spotify.music", "Main", "Spotify"),
                SmartAppDockEntry("com.google.android.apps.maps", "Maps", "Maps")
            ),
            hasInitializedDefaults = true
        )
        val decoded = SmartAppDockCodec.decode(SmartAppDockCodec.encode(richCfg))
        assertEquals(richCfg, decoded)

        // Reorder helper moves app to exact target index
        val reordered = SmartAppDockEngine.reorderApp(richCfg, "com.google.android.apps.maps", 0)
        assertEquals("com.google.android.apps.maps", reordered.pinnedApps.first().packageName)

        // Reset to driving side clears manual override
        val backToAuto = SmartAppDockEngine.resetPositionToDrivingSide(reordered)
        assertFalse(backToAuto.hasManualPositionOverride)
        assertEquals(SmartAppDockPosition.LEFT, backToAuto.position)
    }

    @Test
    fun dashboardMediaResolverSwitchesCleanlyWhenExternalMusicStops() {
        val activeSpotify = MediaUiState(
            isActiveSession = true,
            isPlaying = true,
            activePackageName = "com.spotify.music",
            activeAppLabel = "Spotify",
            trackTitle = "Highway Star",
            artistName = "Deep Purple"
        )
        val resolvedPlaying = HomeMediaSourceResolver.resolveEffectiveMediaState(activeSpotify, UsbMusicUiState().playback)
        assertEquals("Highway Star", resolvedPlaying.trackTitle)
        assertEquals("Spotify", resolvedPlaying.activeAppLabel)

        val stopped = MediaUiState(isActiveSession = false, isPlaying = false)
        val resolvedStopped = HomeMediaSourceResolver.resolveEffectiveMediaState(stopped, UsbMusicUiState().playback)
        assertFalse(resolvedStopped.isActiveSession)
        assertEquals("", resolvedStopped.trackTitle)
    }

    @Test
    fun screenRendersLiquidGlassPlayerSwitchesDockSideAndOpensQueue() {
        val dockState = mutableStateOf(
            SmartAppDockConfig(
                pinnedApps = listOf(
                    SmartAppDockEntry("com.google.android.apps.maps", "Maps", "Maps"),
                    SmartAppDockEntry("com.spotify.music", "Main", "Spotify")
                ),
                hasInitializedDefaults = true
            )
        )
        val mediaState = MediaUiState(
            hasNotificationAccess = true,
            isActiveSession = true,
            trackTitle = "Midnight Drive",
            artistName = "Creta Waves",
            albumName = "Night Roads",
            isPlaying = true,
            positionMs = 81_000L,
            durationMs = 276_000L,
            activePackageName = "com.spotify.music",
            activeAppLabel = "Spotify",
            detectedSessions = listOf(
                DetectedMediaSession(
                    packageName = "com.spotify.music",
                    appLabel = "Spotify",
                    knownApp = KnownMediaApp.SPOTIFY,
                    trackTitle = "Midnight Drive",
                    artistName = "Creta Waves",
                    albumName = "Night Roads",
                    isPlaying = true,
                    durationMs = 276_000L,
                    positionMs = 81_000L,
                    availableActions = 0L,
                    hasArtwork = false,
                    externalSourceType = ExternalAudioSourceType.NONE
                )
            )
        )
        var playPauseClicked = false
        var soundStudioClicked = false
        var selectedSessionPkg: String? = null

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "16:31", isWifiConnected = true),
                        externalMediaState = mediaState,
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = dockState.value,
                        installedApps = sampleApps,
                        onBack = {},
                        onOpenHome = {},
                        onOpenSoundStudio = { soundStudioClicked = true },
                        onOpenVisualizer = {},
                        onOpenMusicSources = {},
                        onOpenNotificationAccessSettings = {},
                        onOpenDockCustomizer = {},
                        onUpdateDockConfig = { dockState.value = it },
                        onLaunchDockApp = {},
                        onSelectExternalSession = { selectedSessionPkg = it },
                        onPlayPause = { playPauseClicked = true },
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("liquid_glass_media_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_dock_sidebar").assertIsDisplayed()
        composeRule.onNodeWithText("Midnight Drive").assertIsDisplayed()
        composeRule.onNodeWithText("Creta Waves").assertIsDisplayed()
        composeRule.onNodeWithText("1:21").assertIsDisplayed()
        composeRule.onNodeWithText("-3:15").assertIsDisplayed()

        // Toggle play/pause
        composeRule.onNodeWithTag("liquid_media_play_pause_button").performClick()
        assertTrue(playPauseClicked)

        // Swap dock from default RIGHT -> LEFT via quick button
        composeRule.onNodeWithTag("liquid_dock_swap_side_button").performClick()
        assertEquals(SmartAppDockPosition.LEFT, dockState.value.position)
        assertTrue(dockState.value.hasManualPositionOverride)

        // Sound Studio link
        composeRule.onNodeWithTag("liquid_media_sound_studio_button").performClick()
        assertTrue(soundStudioClicked)

        // Open Queue & Active Apps sheet and tap Spotify session
        composeRule.onNodeWithTag("liquid_media_queue_button").performClick()
        composeRule.onNodeWithTag("liquid_media_queue_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_session_com.spotify.music").performClick()
        assertEquals("com.spotify.music", selectedSessionPkg)
    }

    @Test
    fun lightThemeAndModeABannerRenderGracefullyWithMissingArtwork() {
        val aaMedia = MediaUiState(
            hasNotificationAccess = true,
            isActiveSession = true,
            activePackageName = "com.google.android.projection.gearhead",
            activeAppLabel = "Android Auto",
            trackTitle = "",
            artistName = "",
            albumArt = null
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.WHITE_MODE, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "09:15"),
                        externalMediaState = aaMedia,
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = SmartAppDockConfig(drivingSide = DrivingSide.RHD),
                        installedApps = emptyList(),
                        onBack = {},
                        onOpenHome = {},
                        onOpenSoundStudio = {},
                        onOpenVisualizer = {},
                        onOpenMusicSources = {},
                        onOpenNotificationAccessSettings = {},
                        onOpenDockCustomizer = {},
                        onUpdateDockConfig = {},
                        onLaunchDockApp = {},
                        onSelectExternalSession = {},
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("liquid_media_mode_banner_mode_a_android_auto").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_album_artwork").assertIsDisplayed()
    }

    @Test
    fun readyToPlayEmptyStateShowsArtworkAndTriggersSourceAndAccessActions() {
        var openSourcesClicked = false
        var openAccessClicked = false

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "18:45", isWifiConnected = true),
                        externalMediaState = MediaUiState(
                            hasNotificationAccess = false,
                            isActiveSession = false,
                            trackTitle = "",
                            artistName = ""
                        ),
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = SmartAppDockConfig(
                            pinnedApps = listOf(SmartAppDockEntry("com.spotify.music", "Main", "Spotify")),
                            hasInitializedDefaults = true
                        ),
                        installedApps = sampleApps,
                        onBack = {},
                        onOpenHome = {},
                        onOpenSoundStudio = {},
                        onOpenVisualizer = {},
                        onOpenMusicSources = { openSourcesClicked = true },
                        onOpenNotificationAccessSettings = { openAccessClicked = true },
                        onOpenDockCustomizer = {},
                        onUpdateDockConfig = {},
                        onLaunchDockApp = {},
                        onSelectExternalSession = {},
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("liquid_media_album_artwork").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_select_source_cta").assertIsDisplayed().performClick()
        assertTrue(openSourcesClicked)

        composeRule.onNodeWithTag("liquid_media_ready_secondary_cta").assertIsDisplayed().performClick()
        assertTrue(openAccessClicked)
    }

    @Test
    fun moreOptionsGlassDialogSwapsDockPosition() {
        val dockState = mutableStateOf(
            SmartAppDockConfig(
                drivingSide = DrivingSide.RHD,
                hasInitializedDefaults = true
            )
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "20:10", isBluetoothConnected = true),
                        externalMediaState = MediaUiState(
                            hasNotificationAccess = true,
                            isActiveSession = true,
                            trackTitle = "Coastal Highway",
                            artistName = "Night Horizon",
                            isPlaying = true,
                            activePackageName = "com.spotify.music",
                            activeAppLabel = "Spotify"
                        ),
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = dockState.value,
                        installedApps = sampleApps,
                        onBack = {},
                        onOpenHome = {},
                        onOpenSoundStudio = {},
                        onOpenVisualizer = {},
                        onOpenMusicSources = {},
                        onOpenNotificationAccessSettings = {},
                        onOpenDockCustomizer = {},
                        onUpdateDockConfig = { dockState.value = it },
                        onLaunchDockApp = {},
                        onSelectExternalSession = {},
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }
                    )
                }
            }
        }

        assertEquals(
            SmartAppDockPosition.RIGHT,
            SmartAppDockEngine.resolveLiquidMediaDockPosition(dockState.value, 1280)
        )
        composeRule.onNodeWithTag("liquid_media_more_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("liquid_media_more_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_opt_swap_dock").performScrollTo().performClick()
        assertEquals(SmartAppDockPosition.LEFT, dockState.value.position)
        assertTrue(dockState.value.hasManualPositionOverride)
    }

    @Test
    @Config(qualifiers = "w1024dp-h600dp-land")
    fun compactHeadUnit1024x600DisplaysAllPrimaryControlsInActiveAndEmptyStates() {
        val showEmpty = mutableStateOf(false)

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "14:22", isWifiConnected = true),
                        externalMediaState = if (showEmpty.value) {
                            MediaUiState(hasNotificationAccess = false, isActiveSession = false)
                        } else {
                            MediaUiState(
                                hasNotificationAccess = true,
                                isActiveSession = true,
                                isPlaying = true,
                                trackTitle = "Sunset Over Hyderabad",
                                artistName = "Deccan Synth",
                                albumName = "Highway Nights",
                                positionMs = 45_000L,
                                durationMs = 210_000L,
                                activePackageName = "com.spotify.music",
                                activeAppLabel = "Spotify"
                            )
                        },
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = SmartAppDockConfig(
                            drivingSide = DrivingSide.RHD,
                            layoutMode = LiquidDockLayoutMode.COMPACT,
                            pinnedApps = listOf(
                                SmartAppDockEntry("com.google.android.apps.maps", "Maps", "Maps"),
                                SmartAppDockEntry("com.spotify.music", "Main", "Spotify")
                            ),
                            hasInitializedDefaults = true
                        ),
                        installedApps = sampleApps,
                        onBack = {},
                        onOpenHome = {},
                        onOpenSoundStudio = {},
                        onOpenVisualizer = {},
                        onOpenMusicSources = {},
                        onOpenNotificationAccessSettings = {},
                        onOpenDockCustomizer = {},
                        onUpdateDockConfig = {},
                        onLaunchDockApp = {},
                        onSelectExternalSession = {},
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }
                    )
                }
            }
        }

        // Active playback state checks on 1024x600
        composeRule.onNodeWithTag("liquid_glass_dock_sidebar").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_queue_button").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_album_artwork").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_prev_button").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_progress_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_sound_studio_button").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_more_button").assertIsDisplayed()

        // Switch to Ready-to-Play empty state on 1024x600
        composeRule.runOnIdle { showEmpty.value = true }
        composeRule.onNodeWithTag("liquid_media_album_artwork").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_select_source_cta").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_ready_secondary_cta").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_sound_studio_button").assertIsDisplayed()
    }

    @Test
    fun softBackdropBitmapHelperHandlesNullAndValidArtworkSafely() {
        assertNull(AlbumArtColorExtractor.createSoftBackdropBitmap(null))

        val source = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        source.eraseColor(AndroidColor.rgb(32, 96, 192))
        val blurred = AlbumArtColorExtractor.createSoftBackdropBitmap(source)
        assertNotNull(blurred)
        assertEquals(28, blurred!!.width)
        assertEquals(28, blurred.height)
    }

    @Test
    fun connectedPhoneBatteryNeverFabricatesInvalidOrMissingValues() {
        val noDevice = BluetoothConnectivityState()
        assertNull(noDevice.connectedPhoneBatteryPercent)

        val baseDevice = BluetoothDeviceItem(
            address = "AA:BB:CC:DD:EE:01",
            name = "Driver Phone",
            kind = BluetoothDeviceKind.PHONE,
            bondStatus = BluetoothDeviceBondStatus.BONDED,
            isConnected = true,
            batteryPercent = null
        )
        val unknownBattery = BluetoothConnectivityState(connectedDevice = baseDevice)
        assertNull(unknownBattery.connectedPhoneBatteryPercent)

        val negativeBattery = unknownBattery.copy(
            connectedDevice = baseDevice.copy(batteryPercent = -1)
        )
        assertNull(negativeBattery.connectedPhoneBatteryPercent)

        val overMaxBattery = unknownBattery.copy(
            connectedDevice = baseDevice.copy(batteryPercent = 140)
        )
        assertNull(overMaxBattery.connectedPhoneBatteryPercent)

        val validBattery = unknownBattery.copy(
            connectedDevice = baseDevice.copy(batteryPercent = 84)
        )
        assertEquals(84, validBattery.connectedPhoneBatteryPercent)
    }

    @Test
    fun dockBatteryRendersOnlyWhenReportedAndSelectDockAppsOpensPicker() {
        val btState = mutableStateOf(
            BluetoothConnectivityState(
                connectedDevice = BluetoothDeviceItem(
                    address = "AA:BB:CC:DD:EE:01",
                    name = "Pixel",
                    kind = BluetoothDeviceKind.PHONE,
                    bondStatus = BluetoothDeviceBondStatus.BONDED,
                    isConnected = true,
                    batteryPercent = 84
                )
            )
        )
        var pickerOpenCount = 0

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "16:31", isWifiConnected = true),
                        externalMediaState = MediaUiState(
                            hasNotificationAccess = true,
                            isActiveSession = true,
                            isPlaying = true,
                            trackTitle = "When The World Was At War",
                            artistName = "Lana Del Rey",
                            albumName = "Lust For Life",
                            activePackageName = "com.spotify.music",
                            activeAppLabel = "Spotify"
                        ),
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = btState.value,
                        equalizerState = EqualizerUiState(),
                        dockConfig = SmartAppDockConfig(
                            drivingSide = DrivingSide.LHD,
                            showShortcutsInDock = true
                        ),
                        installedApps = sampleApps,
                        onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                        onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                        onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                        onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                        onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> },
                        onOpenDockAppPicker = { pickerOpenCount++ }
                    )
                }
            }
        }

        // Valid reported phone battery renders honestly
        composeRule.onNodeWithTag("liquid_dock_phone_battery").assertIsDisplayed()
        composeRule.onNodeWithText("84%").assertIsDisplayed()

        // Dock + button opens Select Dock Apps directly
        composeRule.onNodeWithTag("liquid_dock_customize_button").performClick()
        assertEquals(1, pickerOpenCount)

        // More Options glass sheet also exposes Select Dock Apps
        composeRule.onNodeWithTag("liquid_media_more_button").performClick()
        composeRule.onNodeWithTag("liquid_media_opt_select_dock_apps").assertIsDisplayed().performClick()
        assertEquals(2, pickerOpenCount)

        // When phone stops reporting battery, badge disappears completely (zero fake value)
        composeRule.runOnIdle {
            btState.value = BluetoothConnectivityState(
                connectedDevice = btState.value.connectedDevice!!.copy(batteryPercent = null)
            )
        }
        composeRule.onNodeWithTag("liquid_dock_phone_battery").assertDoesNotExist()
    }
}
