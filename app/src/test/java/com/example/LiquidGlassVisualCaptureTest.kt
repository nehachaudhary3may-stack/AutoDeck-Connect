package com.example

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.dock.DockIntegrationStatus
import com.example.dock.DrivingSide
import com.example.dock.LiquidDockLayoutMode
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockPosition
import com.example.dock.UniversalMediaDockKey
import com.example.dock.UniversalMediaDockResolver
import com.example.launcher.InstalledApp
import com.example.media.DetectedMediaSession
import com.example.media.ExternalAudioSourceType
import com.example.media.KnownMediaApp
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.music.UsbMusicUiState
import com.example.system.SystemStatusState
import com.example.ui.media.LiquidGlassMediaCentreScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land-mdpi")
class LiquidGlassVisualCaptureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outputDir = File("build/test-screenshots").apply { mkdirs() }

    private fun makeRichAlbumArt(
        topColor: Int,
        bottomColor: Int,
        orbColor: Int,
        accentColor: Int
    ): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(topColor, bottomColor),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val orb1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.32f, size * 0.38f, size * 0.50f,
                intArrayOf(orbColor, AndroidColor.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.32f, size * 0.38f, size * 0.50f, orb1)

        val orb2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.74f, size * 0.68f, size * 0.42f,
                intArrayOf(accentColor, AndroidColor.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.74f, size * 0.68f, size * 0.42f, orb2)

        // Crisp geometric album emblem so foreground sharpness vs blurred wallpaper stands out clearly
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(215, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.25f, ringPaint)
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(235, 255, 255, 255)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.06f, corePaint)
        return bmp
    }

    private fun renderAndSave(
        fileName: String,
        widthDp: Int = 1280,
        heightDp: Int = 720,
        content: @androidx.compose.runtime.Composable () -> Unit
    ) {
        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(widthDp.dp, heightDp.dp)) {
                    content()
                }
            }
        }
        // Advance clock past background blur coroutine & color crossfade
        composeRule.mainClock.autoAdvance = true
        repeat(6) {
            Thread.sleep(60)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(250)
        }
        composeRule.waitForIdle()

        val view = hostView ?: error("Host view missing for $fileName")
        val bmp = Bitmap.createBitmap(widthDp, heightDp, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        composeRule.runOnIdle {
            view.draw(canvas)
        }
        val outFile = File(outputDir, fileName)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        assertTrue("Screenshot $fileName should be non-empty", outFile.length() > 4000)
    }

    @Test
    fun coreFiveDockEntriesHonestAvailabilityAndProjectionFlags() {
        val installed = listOf(
            InstalledApp("com.spotify.music", "Main", "Spotify", null),
            InstalledApp("com.google.android.projection.gearhead", "Main", "Android Auto", null)
        )
        val media = MediaUiState(
            hasNotificationAccess = true,
            isActiveSession = true,
            isPlaying = true,
            activePackageName = "com.spotify.music",
            activeAppLabel = "Spotify"
        )
        val items = UniversalMediaDockResolver.resolveItems(
            config = SmartAppDockConfig(),
            installedApps = installed,
            externalMediaState = media,
            externalSourceType = ExternalAudioSourceType.NONE
        )

        assertEquals(5, items.size)
        assertEquals(
            listOf(
                UniversalMediaDockKey.ANDROID_AUTO,
                UniversalMediaDockKey.SPOTIFY,
                UniversalMediaDockKey.YOUTUBE_MUSIC,
                UniversalMediaDockKey.AMAZON_MUSIC,
                UniversalMediaDockKey.APPLE_CARPLAY
            ),
            items.map { it.coreKey }
        )

        // Projection integrations strictly classified & honest
        val aa = items[0]
        assertTrue(aa.isProjection)
        assertEquals(DockIntegrationStatus.AVAILABLE, aa.status) // Installed, NOT connected!

        val spotify = items[1]
        assertFalse(spotify.isProjection)
        assertEquals(DockIntegrationStatus.PLAYING, spotify.status)

        val ytMusic = items[2]
        assertEquals(DockIntegrationStatus.NOT_INSTALLED, ytMusic.status)

        val amazon = items[3]
        assertEquals(DockIntegrationStatus.NOT_INSTALLED, amazon.status)

        val carPlay = items[4]
        assertTrue(carPlay.isProjection)
        assertEquals(DockIntegrationStatus.NOT_INSTALLED, carPlay.status)
    }

    @Test
    fun capture01_activeTealCoralArtworkRightDock() {
        val art = makeRichAlbumArt(
            topColor = AndroidColor.rgb(20, 88, 98),
            bottomColor = AndroidColor.rgb(18, 36, 48),
            orbColor = AndroidColor.rgb(64, 210, 198),
            accentColor = AndroidColor.rgb(244, 114, 94)
        )
        val apps = listOf(
            InstalledApp("com.spotify.music", "Main", "Spotify", null),
            InstalledApp("com.google.android.projection.gearhead", "Main", "Android Auto", null),
            InstalledApp("com.google.android.apps.youtube.music", "Main", "YouTube Music", null)
        )
        renderAndSave("01_active_teal_coral_rhd.png") {
            LiquidGlassMediaCentreScreen(
                systemStatus = SystemStatusState(formattedTime = "16:31", isWifiConnected = true),
                externalMediaState = MediaUiState(
                    hasNotificationAccess = true,
                    isActiveSession = true,
                    isPlaying = true,
                    isExplicit = true,
                    shuffleEnabled = true,
                    repeatMode = MediaRepeatMode.ALL,
                    trackTitle = "When The World Was At War",
                    artistName = "Lana Del Rey",
                    albumName = "Lust For Life",
                    albumArt = art,
                    positionMs = 81_000L,
                    durationMs = 276_000L,
                    activePackageName = "com.spotify.music",
                    activeAppLabel = "Spotify",
                    detectedSessions = listOf(
                        DetectedMediaSession(
                            packageName = "com.spotify.music",
                            appLabel = "Spotify",
                            knownApp = KnownMediaApp.SPOTIFY,
                            trackTitle = "When The World Was At War",
                            artistName = "Lana Del Rey",
                            albumName = "Lust For Life",
                            isPlaying = true,
                            durationMs = 276_000L,
                            positionMs = 81_000L,
                            availableActions = 0L,
                            hasArtwork = true,
                            externalSourceType = ExternalAudioSourceType.NONE
                        )
                    )
                ),
                usbMusicState = UsbMusicUiState(),
                bluetoothState = BluetoothConnectivityState(
                    connectedDevice = BluetoothDeviceItem(
                        address = "AA:BB:CC:DD:EE:01",
                        name = "Driver Phone",
                        kind = BluetoothDeviceKind.PHONE,
                        bondStatus = BluetoothDeviceBondStatus.BONDED,
                        isConnected = true,
                        isA2dpConnected = true,
                        batteryPercent = 84
                    )
                ),
                equalizerState = EqualizerUiState(),
                dockConfig = SmartAppDockConfig(drivingSide = DrivingSide.RHD, layoutMode = LiquidDockLayoutMode.COMPACT),
                installedApps = apps,
                onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                onPlayNativeTrack = { _, _ -> },
                onOpenDockAppPicker = {}
            )
        }
    }

    @Test
    fun capture02_activeSunsetCrimsonLeftDock() {
        val art = makeRichAlbumArt(
            topColor = AndroidColor.rgb(122, 30, 58),
            bottomColor = AndroidColor.rgb(42, 18, 52),
            orbColor = AndroidColor.rgb(255, 118, 66),
            accentColor = AndroidColor.rgb(232, 68, 128)
        )
        renderAndSave("02_active_sunset_lhd.png") {
            LiquidGlassMediaCentreScreen(
                systemStatus = SystemStatusState(formattedTime = "19:08", isBluetoothConnected = true),
                externalMediaState = MediaUiState(
                    hasNotificationAccess = true,
                    isActiveSession = true,
                    isPlaying = true,
                    trackTitle = "Blinding Highway Lights",
                    artistName = "Night Horizon",
                    albumName = "After Hours Session",
                    albumArt = art,
                    positionMs = 132_000L,
                    durationMs = 244_000L,
                    activePackageName = "com.google.android.apps.youtube.music",
                    activeAppLabel = "YouTube Music"
                ),
                usbMusicState = UsbMusicUiState(),
                bluetoothState = BluetoothConnectivityState(
                    connectedDevice = BluetoothDeviceItem(
                        address = "AA:BB:CC:DD:EE:02",
                        name = "iPhone",
                        kind = BluetoothDeviceKind.PHONE,
                        bondStatus = BluetoothDeviceBondStatus.BONDED,
                        isConnected = true,
                        isA2dpConnected = true,
                        batteryPercent = 84
                    )
                ),
                equalizerState = EqualizerUiState(),
                dockConfig = SmartAppDockConfig(
                    drivingSide = DrivingSide.RHD,
                    position = SmartAppDockPosition.LEFT,
                    hasManualPositionOverride = true,
                    layoutMode = LiquidDockLayoutMode.COMPACT
                ),
                installedApps = emptyList(),
                onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                onPlayNativeTrack = { _, _ -> },
                onOpenDockAppPicker = {}
            )
        }
    }

    @Test
    fun capture03_emptyReadyToPlayAurora() {
        renderAndSave("03_empty_ready_aurora.png") {
            LiquidGlassMediaCentreScreen(
                systemStatus = SystemStatusState(formattedTime = "11:24", isWifiConnected = true),
                externalMediaState = MediaUiState(hasNotificationAccess = false, isActiveSession = false),
                usbMusicState = UsbMusicUiState(),
                bluetoothState = BluetoothConnectivityState(),
                equalizerState = EqualizerUiState(),
                dockConfig = SmartAppDockConfig(drivingSide = DrivingSide.RHD, layoutMode = LiquidDockLayoutMode.EXPANDED),
                installedApps = listOf(
                    InstalledApp("com.spotify.music", "Main", "Spotify", null),
                    InstalledApp("com.google.android.projection.gearhead", "Main", "Android Auto", null)
                ),
                onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {}, onPlayNativeTrack = { _, _ -> }
            )
        }
    }

    @Test
    @Config(qualifiers = "w1024dp-h600dp-land-mdpi")
    fun capture04_creta1024x600Compact() {
        val art = makeRichAlbumArt(
            topColor = AndroidColor.rgb(22, 64, 130),
            bottomColor = AndroidColor.rgb(16, 22, 48),
            orbColor = AndroidColor.rgb(88, 166, 255),
            accentColor = AndroidColor.rgb(142, 92, 246)
        )
        renderAndSave("04_creta_1024x600_compact.png", widthDp = 1024, heightDp = 600) {
            LiquidGlassMediaCentreScreen(
                systemStatus = SystemStatusState(formattedTime = "14:22", isWifiConnected = true),
                externalMediaState = MediaUiState(
                    hasNotificationAccess = true,
                    isActiveSession = true,
                    isPlaying = true,
                    shuffleEnabled = true,
                    trackTitle = "Midnight Drive Creta",
                    artistName = "Deccan Synth",
                    albumName = "Hyderabad Nights",
                    albumArt = art,
                    positionMs = 64_000L,
                    durationMs = 212_000L,
                    activePackageName = "com.amazon.mp3",
                    activeAppLabel = "Amazon Music"
                ),
                usbMusicState = UsbMusicUiState(),
                bluetoothState = BluetoothConnectivityState(),
                equalizerState = EqualizerUiState(),
                dockConfig = SmartAppDockConfig(drivingSide = DrivingSide.RHD, layoutMode = LiquidDockLayoutMode.COMPACT),
                installedApps = emptyList(),
                onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                onPlayNativeTrack = { _, _ -> },
                onOpenDockAppPicker = {}
            )
        }
    }

    @Test
    fun capture05_carPlayPhotoMatchLeftDockThreeApps() {
        val art = makeRichAlbumArt(
            topColor = AndroidColor.rgb(54, 78, 86),
            bottomColor = AndroidColor.rgb(34, 48, 56),
            orbColor = AndroidColor.rgb(120, 152, 164),
            accentColor = AndroidColor.rgb(198, 212, 218)
        )
        val apps = listOf(
            InstalledApp("com.google.android.apps.maps", "Maps", "Maps", null),
            InstalledApp("com.spotify.music", "Main", "Spotify", null),
            InstalledApp("com.android.settings", "Settings", "Settings", null)
        )
        val customConfig = SmartAppDockConfig(
            drivingSide = DrivingSide.LHD,
            position = SmartAppDockPosition.LEFT,
            hasManualPositionOverride = true,
            layoutMode = LiquidDockLayoutMode.COMPACT,
            hiddenUniversalDockKeys = setOf("android_auto", "youtube_music", "amazon_music", "apple_carplay"),
            pinnedApps = listOf(
                com.example.dock.SmartAppDockEntry("com.google.android.apps.maps", "Maps", "Maps"),
                com.example.dock.SmartAppDockEntry("com.android.settings", "Settings", "Settings")
            )
        )
        renderAndSave("05_carplay_photo_match_left.png") {
            LiquidGlassMediaCentreScreen(
                systemStatus = SystemStatusState(formattedTime = "16:31", isWifiConnected = true),
                externalMediaState = MediaUiState(
                    hasNotificationAccess = true,
                    isActiveSession = true,
                    isPlaying = true,
                    isExplicit = true,
                    shuffleEnabled = true,
                    repeatMode = MediaRepeatMode.ALL,
                    trackTitle = "When The World Wa...",
                    artistName = "Lana Del Rey",
                    albumName = "Lust For Life",
                    albumArt = art,
                    positionMs = 81_000L,
                    durationMs = 276_000L,
                    activePackageName = "com.spotify.music",
                    activeAppLabel = "Spotify"
                ),
                usbMusicState = UsbMusicUiState(),
                bluetoothState = BluetoothConnectivityState(
                    connectedDevice = BluetoothDeviceItem(
                        address = "AA:BB:CC:DD:EE:05",
                        name = "Driver Phone",
                        kind = BluetoothDeviceKind.PHONE,
                        bondStatus = BluetoothDeviceBondStatus.BONDED,
                        isConnected = true,
                        isA2dpConnected = true,
                        batteryPercent = 84
                    )
                ),
                equalizerState = EqualizerUiState(),
                dockConfig = customConfig,
                installedApps = apps,
                onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                onPlayNativeTrack = { _, _ -> },
                onOpenDockAppPicker = {}
            )
        }
    }
}
