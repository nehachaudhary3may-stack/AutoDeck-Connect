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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.dock.DrivingSide
import com.example.dock.LiquidDockLayoutMode
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockPosition
import com.example.launcher.InstalledApp
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.music.UsbMusicUiState
import com.example.system.SystemStatusState
import com.example.ui.dock.SmartAppDockBar
import com.example.ui.dock.SmartAppDockScaffoldLayout
import com.example.ui.media.LiquidGlassMediaCentreScreen
import com.example.ui.motion.AutoDeckMotionConfig
import com.example.ui.motion.AutoDeckScreenTransitions
import com.example.ui.music.MusicSourceSelectionScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w1024dp-h600dp-land-mdpi")
class MediaCentreVisibilityAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outputDir = File("build/test-screenshots").apply { mkdirs() }

    private fun saveView(view: View, fileName: String, widthPx: Int, heightPx: Int) {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        composeRule.runOnIdle { view.draw(canvas) }
        val outFile = File(outputDir, fileName)
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
    }

    private fun makeArtwork(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(AndroidColor.rgb(20, 88, 120), AndroidColor.rgb(18, 24, 52)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bg)
        val orb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.25f, size * 0.30f, size * 0.50f,
                intArrayOf(AndroidColor.rgb(72, 224, 210), AndroidColor.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.25f, size * 0.30f, size * 0.50f, orb)
        val orb2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                size * 0.78f, size * 0.72f, size * 0.45f,
                intArrayOf(AndroidColor.rgb(248, 118, 92), AndroidColor.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(size * 0.78f, size * 0.72f, size * 0.45f, orb2)
        return bmp
    }

    @Test
    fun audit_musicSourceSelection_insideScaffoldDockAndNavHost_1024x600() {
        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                val palette = LocalAutoDeckTheme.current
                val navController = rememberNavController()
                Scaffold(containerColor = palette.backgroundTop) { _ ->
                    Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                        SmartAppDockScaffoldLayout(
                            showDock = true,
                            effectivePosition = SmartAppDockPosition.BOTTOM,
                            dockContent = {
                                SmartAppDockBar(
                                    config = SmartAppDockConfig(),
                                    effectivePosition = SmartAppDockPosition.BOTTOM,
                                    installedApps = emptyList(),
                                    onLaunchDockApp = {},
                                    onAddAppClick = {},
                                    onCustomizeClick = {}
                                )
                            }
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_MUSIC_SOURCE,
                                enterTransition = { AutoDeckScreenTransitions.enter(AutoDeckMotionConfig()) },
                                exitTransition = { AutoDeckScreenTransitions.exit(AutoDeckMotionConfig()) },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(ROUTE_MUSIC_SOURCE) {
                                    MusicSourceSelectionScreen(
                                        systemStatus = SystemStatusState(formattedTime = "16:31", formattedDate = "Wed, 30/12", isWifiConnected = true),
                                        usbMusicState = UsbMusicUiState(),
                                        btState = BluetoothConnectivityState(),
                                        externalMediaState = MediaUiState(),
                                        onSelectUsb = {},
                                        onSelectBluetooth = {},
                                        onSelectLocalDevice = {},
                                        onSelectVideo = {},
                                        onOpenMediaLibrary = {},
                                        onOpenVisualizer = {},
                                        onOpenAmbientStudio = {},
                                        onOpenLiquidGlassMedia = {},
                                        onBack = {}
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        saveView(hostView!!, "audit_music_source_1024x600.png", 1024, 600)

        val headerBounds = composeRule.onNodeWithTag("music_source_back_button").getUnclippedBoundsInRoot()
        val usbBounds = composeRule.onNodeWithTag("music_source_card_usb").getUnclippedBoundsInRoot()
        val btBounds = composeRule.onNodeWithTag("music_source_card_bluetooth").getUnclippedBoundsInRoot()
        val localBounds = composeRule.onNodeWithTag("music_source_card_local").getUnclippedBoundsInRoot()
        val videoBounds = composeRule.onNodeWithTag("music_source_card_video").getUnclippedBoundsInRoot()

        println("AUDIT_MUSIC_SOURCE_1024x600:")
        println("  backButton=$headerBounds")
        println("  usb=$usbBounds")
        println("  bt=$btBounds")
        println("  local=$localBounds")
        println("  video=$videoBounds")

        assertTrue("Header back button must be near the top (top < 120dp), was ${headerBounds.top}", headerBounds.top < 120.dp)
        assertTrue("USB card height must be >= 200dp, was ${usbBounds.bottom - usbBounds.top}", usbBounds.bottom - usbBounds.top >= 200.dp)
        assertTrue("BT card must be visible with positive width", btBounds.right - btBounds.left > 100.dp)
        assertTrue("Local card must be visible with positive width", localBounds.right - localBounds.left > 100.dp)
        assertTrue("Video card must be visible with positive width", videoBounds.right - videoBounds.left > 100.dp)
    }

    @Test
    fun audit_liquidGlassMediaCentre_insideScaffoldAndNavHost_1024x600() {
        val art = makeArtwork()
        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                val palette = LocalAutoDeckTheme.current
                val navController = rememberNavController()
                Scaffold(containerColor = palette.backgroundTop) { _ ->
                    Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                        SmartAppDockScaffoldLayout(
                            showDock = false,
                            effectivePosition = SmartAppDockPosition.BOTTOM,
                            dockContent = {}
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_LIQUID_GLASS_MEDIA,
                                enterTransition = { AutoDeckScreenTransitions.enter(AutoDeckMotionConfig()) },
                                exitTransition = { AutoDeckScreenTransitions.exit(AutoDeckMotionConfig()) },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(ROUTE_LIQUID_GLASS_MEDIA) {
                                    LiquidGlassMediaCentreScreen(
                                        systemStatus = SystemStatusState(formattedTime = "16:31", isWifiConnected = true),
                                        externalMediaState = MediaUiState(
                                            hasNotificationAccess = true,
                                            isActiveSession = true,
                                            isPlaying = true,
                                            shuffleEnabled = true,
                                            repeatMode = MediaRepeatMode.ALL,
                                            trackTitle = "When The World Was At War",
                                            artistName = "Lana Del Rey",
                                            albumName = "Lust For Life",
                                            albumArt = art,
                                            positionMs = 81_000L,
                                            durationMs = 276_000L,
                                            activePackageName = "com.spotify.music",
                                            activeAppLabel = "Spotify"
                                        ),
                                        usbMusicState = UsbMusicUiState(),
                                        bluetoothState = BluetoothConnectivityState(),
                                        equalizerState = EqualizerUiState(),
                                        dockConfig = SmartAppDockConfig(
                                            drivingSide = DrivingSide.RHD,
                                            layoutMode = LiquidDockLayoutMode.COMPACT
                                        ),
                                        installedApps = listOf(
                                            InstalledApp("com.spotify.music", "Main", "Spotify", null)
                                        ),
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
                    }
                }
            }
        }
        composeRule.mainClock.autoAdvance = true
        repeat(5) {
            Thread.sleep(50)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(250)
        }
        saveView(hostView!!, "audit_liquid_glass_1024x600.png", 1024, 600)

        val backBounds = composeRule.onNodeWithTag("liquid_media_back_button").getUnclippedBoundsInRoot()
        val queueBounds = composeRule.onNodeWithTag("liquid_media_queue_button").getUnclippedBoundsInRoot()
        val artBounds = composeRule.onNodeWithTag("liquid_media_album_artwork").getUnclippedBoundsInRoot()
        val playBounds = composeRule.onNodeWithTag("liquid_media_play_pause_button").getUnclippedBoundsInRoot()
        val shuffleBounds = composeRule.onNodeWithTag("liquid_media_shuffle_button").getUnclippedBoundsInRoot()
        val dockBounds = composeRule.onNodeWithTag("liquid_glass_dock_sidebar").getUnclippedBoundsInRoot()

        println("AUDIT_LIQUID_GLASS_1024x600:")
        println("  back=$backBounds")
        println("  queue=$queueBounds")
        println("  art=$artBounds")
        println("  play=$playBounds")
        println("  shuffle=$shuffleBounds")
        println("  dock=$dockBounds")

        assertTrue("Top back button must be near top (top < 60dp), was ${backBounds.top}", backBounds.top < 60.dp)
        assertTrue("Queue button must be near top (top < 60dp), was ${queueBounds.top}", queueBounds.top < 60.dp)
        assertTrue("Artwork must be visible with substantial size", artBounds.right - artBounds.left > 180.dp)
        assertTrue("Bottom shuffle button must be near bottom (bottom > 520dp), was ${shuffleBounds.bottom}", shuffleBounds.bottom > 520.dp)
        assertTrue("Dock must span nearly full height", dockBounds.bottom - dockBounds.top > 500.dp)
    }
}
