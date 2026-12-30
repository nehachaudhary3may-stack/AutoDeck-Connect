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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.dock.DrivingSide
import com.example.dock.LiquidDockLayoutMode
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEntry
import com.example.dock.SmartAppDockPosition
import com.example.launcher.InstalledApp
import com.example.media.DetectedMediaSession
import com.example.media.ExternalAudioSourceType
import com.example.media.KnownMediaApp
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.music.UsbMusicUiState
import com.example.system.SystemStatusState
import com.example.ui.media.AlbumArtColorExtractor
import com.example.ui.media.LiquidGlassMediaCentreScreen
import com.example.ui.media.LiquidGlassQueueAndAppsDialog
import com.example.ui.media.LocalLiquidGlassWallpaper
import com.example.ui.media.rememberLiquidGlassTokens
import com.example.ui.media.supportsHardwareRenderEffect
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class LiquidGlassContinuityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outputDir = File("build/test-screenshots").apply { mkdirs() }

    private fun makeArtwork(top: Int, bottom: Int, orb: Int, accent: Int): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), intArrayOf(top, bottom), null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bg)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(size * 0.3f, size * 0.35f, size * 0.55f, intArrayOf(orb, AndroidColor.TRANSPARENT), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(size * 0.3f, size * 0.35f, size * 0.55f, glow)
        val accentOrb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(size * 0.72f, size * 0.68f, size * 0.45f, intArrayOf(accent, AndroidColor.TRANSPARENT), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(size * 0.72f, size * 0.68f, size * 0.45f, accentOrb)
        return bmp
    }

    private fun saveView(view: View, fileName: String, widthDp: Int = 1280, heightDp: Int = 720) {
        val bmp = Bitmap.createBitmap(widthDp, heightDp, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        composeRule.runOnIdle { view.draw(canvas) }
        val outFile = File(outputDir, fileName)
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue("Screenshot $fileName should be non-empty", outFile.length() > 4000)
    }

    @Test
    fun auroraFallbackBitmapGeneratesSoftGradientForDarkAndLight() {
        val dark = AlbumArtColorExtractor.createAuroraFallbackBitmap(isLightTheme = false)
        val light = AlbumArtColorExtractor.createAuroraFallbackBitmap(isLightTheme = true)
        assertNotNull(dark)
        assertNotNull(light)
        assertEquals(64, dark!!.width)
        assertEquals(36, dark.height)
        assertEquals(64, light!!.width)
        assertEquals(36, light.height)

        val darkSamples = listOf(dark.getPixel(4, 4), dark.getPixel(32, 18), dark.getPixel(56, 30)).distinct()
        val lightSamples = listOf(light.getPixel(4, 4), light.getPixel(32, 18), light.getPixel(56, 30)).distinct()
        assertTrue("Dark aurora fallback should have smooth color variation", darkSamples.size >= 2)
        assertTrue("Light aurora fallback should have smooth color variation", lightSamples.size >= 2)
    }

    @Test
    fun tokensUseRefinedBordersAndHighContrastActiveInkInDarkAndLight() {
        var darkBorderAlpha = 1f
        var darkActiveInkLum = 1f
        var lightBorderAlpha = 1f
        var lightActiveInkLum = 1f

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                val p = LocalAutoDeckTheme.current
                val t = rememberLiquidGlassTokens(p, albumArt = null, enabled = true)
                darkBorderAlpha = t.glassBorderHighlight.alpha
                darkActiveInkLum = t.activeContentInk.luminance()
            }
            AutoDeckTheme(themeId = AutoDeckThemeId.WHITE_MODE, animateTransitions = false) {
                val p = LocalAutoDeckTheme.current
                val t = rememberLiquidGlassTokens(p, albumArt = null, enabled = true)
                lightBorderAlpha = t.glassBorderHighlight.alpha
                lightActiveInkLum = t.activeContentInk.luminance()
            }
        }
        composeRule.waitForIdle()

        assertTrue("Dark rim highlight should stay subtle (<= 0.35), was $darkBorderAlpha", darkBorderAlpha <= 0.35f)
        assertTrue("Light rim highlight should stay balanced (<= 0.85), was $lightBorderAlpha", lightBorderAlpha <= 0.85f)
        assertTrue("Dark active ink should stay dark for pale active pill", darkActiveInkLum < 0.08f)
        assertTrue("Light active ink should stay dark for light active pill", lightActiveInkLum < 0.08f)
    }

    @Test
    fun lightThemeVisualCapture_continuityAndContrast() {
        val art = makeArtwork(
            top = AndroidColor.rgb(122, 184, 240),
            bottom = AndroidColor.rgb(214, 232, 248),
            orb = AndroidColor.rgb(250, 174, 152),
            accent = AndroidColor.rgb(92, 152, 234)
        )
        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current
            AutoDeckTheme(themeId = AutoDeckThemeId.WHITE_MODE, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "10:15", isWifiConnected = true),
                        externalMediaState = MediaUiState(
                            hasNotificationAccess = true,
                            isActiveSession = true,
                            isPlaying = true,
                            shuffleEnabled = true,
                            repeatMode = MediaRepeatMode.ALL,
                            trackTitle = "Daylight Coastline",
                            artistName = "Solar Horizon",
                            albumName = "Morning Drive",
                            albumArt = art,
                            positionMs = 74_000L,
                            durationMs = 210_000L,
                            activePackageName = "com.spotify.music",
                            activeAppLabel = "Spotify"
                        ),
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = SmartAppDockConfig(
                            drivingSide = DrivingSide.LHD,
                            position = SmartAppDockPosition.LEFT,
                            hasManualPositionOverride = true,
                            layoutMode = LiquidDockLayoutMode.COMPACT
                        ),
                        installedApps = listOf(InstalledApp("com.spotify.music", "Main", "Spotify", null)),
                        onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                        onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                        onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                        onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                        onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }, onOpenDockAppPicker = {}
                    )
                }
            }
        }
        composeRule.mainClock.autoAdvance = true
        repeat(6) {
            Thread.sleep(60)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(250)
        }
        saveView(hostView!!, "06_light_theme_continuity.png")
    }

    @Test
    fun queueAndMoreDialogsRenderAndStayInteractive() {
        val media = MediaUiState(
            hasNotificationAccess = true,
            isActiveSession = true,
            isPlaying = true,
            trackTitle = "Night Run",
            artistName = "Apex",
            activePackageName = "com.spotify.music",
            activeAppLabel = "Spotify",
            detectedSessions = listOf(
                DetectedMediaSession(
                    packageName = "com.spotify.music",
                    appLabel = "Spotify",
                    knownApp = KnownMediaApp.SPOTIFY,
                    trackTitle = "Night Run",
                    artistName = "Apex",
                    albumName = "Drive",
                    isPlaying = true,
                    durationMs = 180_000L,
                    positionMs = 42_000L,
                    availableActions = 0L,
                    hasArtwork = false,
                    externalSourceType = ExternalAudioSourceType.NONE
                )
            )
        )
        var showDockScroll by mutableStateOf(false)
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "21:04", isWifiConnected = true),
                        externalMediaState = media,
                        usbMusicState = UsbMusicUiState(),
                        bluetoothState = BluetoothConnectivityState(),
                        equalizerState = EqualizerUiState(),
                        dockConfig = SmartAppDockConfig(
                            pinnedApps = (1..8).map { SmartAppDockEntry("com.demo.app$it", "Main", "App $it") }
                        ),
                        installedApps = (1..8).map { InstalledApp("com.demo.app$it", "Main", "App $it", null) },
                        onBack = {}, onOpenHome = {}, onOpenSoundStudio = {}, onOpenVisualizer = {},
                        onOpenMusicSources = {}, onOpenNotificationAccessSettings = {}, onOpenDockCustomizer = {},
                        onUpdateDockConfig = {}, onLaunchDockApp = {}, onSelectExternalSession = {},
                        onPlayPause = {}, onPrevious = {}, onNext = {}, onSeekTo = {},
                        onToggleShuffle = {}, onCycleRepeat = {}, onToggleFavourite = {},
                        onPlayNativeTrack = { _, _ -> }, onOpenDockAppPicker = { showDockScroll = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("liquid_media_queue_button").performClick()
        composeRule.onNodeWithTag("liquid_media_queue_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_queue_done").performClick()

        composeRule.onNodeWithTag("liquid_media_more_button").performClick()
        composeRule.onNodeWithTag("liquid_media_more_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_opt_select_dock_apps").performClick()
        assertTrue(showDockScroll)
    }

    @Test
    @Config(sdk = [29], qualifiers = "w1024dp-h600dp-land-mdpi")
    fun api29Android10_1CompatibilityRendersWithoutRenderEffect() {
        assertFalse("API 29 must use software/canvas refraction, not RenderEffect", supportsHardwareRenderEffect())
        val art = makeArtwork(
            top = AndroidColor.rgb(22, 68, 128),
            bottom = AndroidColor.rgb(18, 28, 48),
            orb = AndroidColor.rgb(86, 178, 255),
            accent = AndroidColor.rgb(138, 102, 240)
        )
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    LiquidGlassMediaCentreScreen(
                        systemStatus = SystemStatusState(formattedTime = "08:45", isBluetoothConnected = true),
                        externalMediaState = MediaUiState(
                            hasNotificationAccess = true,
                            isActiveSession = true,
                            isPlaying = true,
                            shuffleEnabled = true,
                            trackTitle = "Creta Highway",
                            artistName = "Deccan Audio",
                            albumArt = art,
                            positionMs = 30_000L,
                            durationMs = 200_000L,
                            activePackageName = "com.spotify.music",
                            activeAppLabel = "Spotify"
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
                        onPlayNativeTrack = { _, _ -> }
                    )
                }
            }
        }
        composeRule.mainClock.autoAdvance = true
        repeat(4) {
            Thread.sleep(40)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(250)
        }
        composeRule.onNodeWithTag("liquid_glass_media_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_glass_dock_sidebar").assertIsDisplayed()
        composeRule.onNodeWithTag("liquid_media_shuffle_button").assertIsDisplayed()
    }
}
