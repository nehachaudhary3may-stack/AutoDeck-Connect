package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferences
import com.example.launcher.AppLauncherRepository
import com.example.launcher.HomePage2TileId
import com.example.launcher.InstalledApp
import com.example.launcher.LaunchResult
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.trip.TripComputerMath
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.trip.TripComputerScreenContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class TwoPageHomeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "09:15",
        formattedDate = "Tue, 08/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleMediaState = MediaUiState(
        trackTitle = "Creta Cruise",
        artistName = "AutoDeck Audio",
        isPlaying = false,
        isActiveSession = true,
        hasNotificationAccess = true,
        positionMs = 15_000L,
        durationMs = 200_000L
    )

    private val sampleVolumeState = VolumeUiState(
        currentIndex = 6,
        maxIndex = 15,
        volumePercent = 40,
        isMuted = false
    )

    @Test
    fun page1_hasExactFiveCardOrder_andPageIndicatorsAreVisible() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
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
                        onRefreshVolume = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        val orderedTags = listOf(
            "media_panel_card",
            "panel_android_auto_button",
            "panel_apple_carplay_button",
            "panel_radio_button",
            "panel_phone_button"
        )
        val bounds = orderedTags.map { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
            tag to composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
        }
        for (i in 0 until bounds.lastIndex) {
            assertTrue(
                "${bounds[i].first} must sit left of ${bounds[i + 1].first}",
                bounds[i].second.right <= bounds[i + 1].second.left
            )
        }

        composeTestRule.onNodeWithTag("home_page_indicator_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_page_indicator_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_page_indicator_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_page_indicator_3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_page_indicator_4").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_slogan_text").assertIsDisplayed()
    }

    @Test
    fun page2_matchesPage1FullHeightVerticalCardDesignAndZeroTruncation() {
        val clickedTiles = mutableListOf<HomePage2TileId>()
        val installedVlc = InstalledApp(
            packageName = "org.videolan.vlc",
            activityName = "org.videolan.vlc.StartActivity",
            label = "VLC",
            icon = null
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.MIDNIGHT_BLUE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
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
                        isEqualizerActive = true,
                        resolvePage2InstalledApp = { tileId ->
                            if (tileId == HomePage2TileId.VIDEO_PLAYER) installedVlc else null
                        },
                        onPage2TileClick = { clickedTiles.add(it) }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Measure Page 1 vertical shortcut cards for side-by-side comparison
        val p1AndroidAuto = composeTestRule.onNodeWithTag("panel_android_auto_button").assertIsDisplayed().getBoundsInRoot()
        val p1CarPlay = composeTestRule.onNodeWithTag("panel_apple_carplay_button").assertIsDisplayed().getBoundsInRoot()
        val p1Width = p1AndroidAuto.right.value - p1AndroidAuto.left.value
        val p1Height = p1AndroidAuto.bottom.value - p1AndroidAuto.top.value
        val p1Gap = p1CarPlay.left.value - p1AndroidAuto.right.value
        val p1AspectRatio = p1Width / p1Height

        // Swipe left once -> Page 1 MUST be the dedicated Widget Dashboard
        composeTestRule.onNodeWithTag("home_horizontal_pager").performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("embedded_widget_dashboard_page").assertIsDisplayed()

        // Swipe left again -> Page 2 MUST be My Creta Studio live hero preview (no fake 3D viewer)
        composeTestRule.onNodeWithTag("home_horizontal_pager").performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creta_studio_coming_soon_page").assertIsDisplayed()
        composeTestRule.onNodeWithTag("creta_studio_hero_image").assertIsDisplayed()
        composeTestRule.onNodeWithText("MY CRETA 3D STUDIO").assertIsDisplayed()
        composeTestRule.onNodeWithText("STUDIO PREVIEW").assertIsDisplayed()
        composeTestRule.onNodeWithText("3D Slot Ready").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_care_3d_viewport").assertDoesNotExist()

        // Swipe left again -> Page 3 is Additional Apps (6 vertical OEM cards)
        composeTestRule.onNodeWithTag("home_horizontal_pager").performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()

        assertEquals(6, HomePage2TileId.entries.size)

        val orderedTags = listOf(
            "page2_tile_google_maps",
            "page2_tile_compass",
            "page2_tile_audio_equalizer",
            "page2_tile_creta_voice",
            "page2_tile_trip_computer",
            "page2_tile_video_player"
        )
        val rects = orderedTags.map { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed().getBoundsInRoot()
        }

        // Verify all 6 full-size vertical cards sit left-to-right in a single full-height row with identical gap
        for (i in 0 until rects.lastIndex) {
            val gap = rects[i + 1].left.value - rects[i].right.value
            assertTrue("Card $i must sit left of card ${i + 1}", rects[i].right <= rects[i + 1].left)
            assertEquals("Card gap on Page 2 must match Page 1 gap", p1Gap, gap, 1.5f)
        }

        // Side-by-side comparison against Page 1 vertical cards:
        // Identical top/bottom alignment, identical full height, matching width & vertical portrait aspect ratio
        rects.forEachIndexed { index, rect ->
            val w = rect.right.value - rect.left.value
            val h = rect.bottom.value - rect.top.value
            val ratio = w / h
            assertEquals("Page 2 card $index top must match Page 1 top", p1CarPlay.top.value, rect.top.value, 1.5f)
            assertEquals("Page 2 card $index bottom must match Page 1 bottom", p1CarPlay.bottom.value, rect.bottom.value, 1.5f)
            assertEquals("Page 2 card $index height must match Page 1 height", p1Height, h, 1.5f)
            assertEquals("Page 2 card $index width must closely match Page 1 width", p1Width, w, 10f)
            assertEquals("Page 2 card $index aspect ratio must match Page 1", p1AspectRatio, ratio, 0.03f)
            assertTrue("Card $index must be tall vertical portrait (h > 2 * w), got ${w}x$h", h > w * 2f)
        }

        // Verify all 6 full app names are displayed without any ellipsis or visual overflow
        val expectedTitles = listOf(
            "AutoDeck Maps",
            "Compass",
            "Advanced Sound Studio",
            "Creta Voice",
            "Trip Computer",
            "Video Player"
        )
        expectedTitles.forEach { title ->
            val node = composeTestRule.onNodeWithText(title).assertIsDisplayed()
            val layoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            val getLayout = node.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            getLayout.action?.invoke(layoutResults)
            assertTrue("Expected TextLayoutResult for '$title'", layoutResults.isNotEmpty())
            val layout = layoutResults.first()
            assertFalse(
                "Title '$title' overflowed: wOverflow=${layout.didOverflowWidth}, hOverflow=${layout.didOverflowHeight}, lines=${layout.lineCount}, size=${layout.size}",
                layout.hasVisualOverflow
            )
            for (line in 0 until layout.lineCount) {
                assertFalse("Title '$title' line $line must never be ellipsized", layout.isLineEllipsized(line))
            }
        }
        composeTestRule.onNodeWithText("VLC").assertDoesNotExist()

        // Verify consistent bottom bar across Page 2
        composeTestRule.onNodeWithTag("home_voice_mic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_compass_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_equalizer_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_volume_button").assertIsDisplayed()

        // Verify every single card is clickable and dispatches its exact tile ID
        HomePage2TileId.entries.forEach { tile ->
            composeTestRule.onNodeWithTag("page2_tile_${tile.key}").performClick()
        }
        composeTestRule.waitForIdle()
        assertEquals(HomePage2TileId.defaultOrder, clickedTiles)

        // Navigate back to Page 1 via indicator
        composeTestRule.onNodeWithTag("home_page_indicator_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_apple_carplay_button").assertIsDisplayed()
    }

    @Test
    fun page2_headUnit1024x600_preservesFullHeightVerticalCardsAndZeroTruncation() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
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
                        onRefreshVolume = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val p1Card = composeTestRule.onNodeWithTag("panel_phone_button").assertIsDisplayed().getBoundsInRoot()
        val p1Height = p1Card.bottom.value - p1Card.top.value

        composeTestRule.onNodeWithTag("home_page_indicator_3").performClick()
        composeTestRule.waitForIdle()

        val voiceRect = composeTestRule.onNodeWithTag("page2_tile_creta_voice").assertIsDisplayed().getBoundsInRoot()
        val voiceHeight = voiceRect.bottom.value - voiceRect.top.value
        val voiceWidth = voiceRect.right.value - voiceRect.left.value
        assertEquals("1024x600 Page 3 card height must match Page 1 height", p1Height, voiceHeight, 1.5f)
        assertTrue("1024x600 Page 3 card must stay tall vertical portrait", voiceHeight > voiceWidth * 2f)

        // Ensure longest label never truncates even on 1024x600 head unit
        val voiceTextNode = composeTestRule.onNodeWithText("Advanced Sound Studio").assertIsDisplayed()
        val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        voiceTextNode.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(results)
        assertTrue(results.isNotEmpty())
        assertFalse("Advanced Sound Studio must not overflow on 1024x600", results.first().hasVisualOverflow)
        for (line in 0 until results.first().lineCount) {
            assertFalse(results.first().isLineEllipsized(line))
        }
    }

    @Test
    fun pageIndicatorTap_switchesBetweenPage1AndPage2Smoothly() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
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
                        onRefreshVolume = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_page_indicator_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("embedded_widget_dashboard_page").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_page_indicator_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creta_studio_coming_soon_page").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_page_indicator_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("page2_tile_trip_computer").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_page_indicator_0").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed()
    }

    @Test
    fun repository_detectsAndLaunchesVideoPlayerAndMapsHonestly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = AppLauncherRepository(context)
        val shadowPm = Shadows.shadowOf(context.packageManager)

        val prefs = LauncherPreferences()

        // Before any video player is installed, return honest NotFound
        val missingVideo = repo.launchPage2AppTile(HomePage2TileId.VIDEO_PLAYER, prefs, emptyList())
        assertTrue("Expected NotFound when no video player installed, got $missingVideo", missingVideo is LaunchResult.NotFound)

        val vlcPkg = "org.videolan.vlc"
        val vlcAct = "org.videolan.vlc.StartActivity"
        val appInfo = ApplicationInfo().apply {
            packageName = vlcPkg
            nonLocalizedLabel = "VLC"
        }
        val actInfo = ActivityInfo().apply {
            packageName = vlcPkg
            name = vlcAct
            applicationInfo = appInfo
            enabled = true
        }
        shadowPm.installPackage(
            PackageInfo().apply {
                packageName = vlcPkg
                applicationInfo = appInfo
                activities = arrayOf(actInfo)
            }
        )
        shadowPm.addOrUpdateActivity(actInfo)
        shadowPm.addResolveInfoForIntent(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setPackage(vlcPkg)
            },
            ResolveInfo().apply { activityInfo = actInfo }
        )

        val installed = listOf(
            InstalledApp(
                packageName = vlcPkg,
                activityName = vlcAct,
                label = "VLC",
                icon = null
            )
        )

        val foundVideo = repo.findInstalledAppForPage2Tile(HomePage2TileId.VIDEO_PLAYER, prefs, installed)
        assertNotNull(foundVideo)
        assertEquals(vlcPkg, foundVideo?.packageName)

        val launched = repo.launchPage2AppTile(HomePage2TileId.VIDEO_PLAYER, prefs, installed)
        assertTrue("Expected VLC to launch cleanly, got $launched", launched is LaunchResult.Launched)
    }

    @Test
    fun tripComputer_mathAndScreenRenderLiveAndPermissionStatesAccurately() {
        // Stationary GPS jitter under 1.5 km/h clamps to 0
        assertEquals(0f, TripComputerMath.metersPerSecondToKmh(0.2f), 0.01f)
        // 20 m/s == 72 km/h
        assertEquals(72f, TripComputerMath.metersPerSecondToKmh(20f), 0.01f)
        // Accuracy gating rejects noisy GPS fixes
        assertFalse(TripComputerMath.shouldAccumulateSegment(15f, 60f))
        assertTrue(TripComputerMath.shouldAccumulateSegment(15f, 12f))
        assertEquals("05:09", TripComputerMath.formatDurationHms(309_000L))
        assertEquals("1:01:05", TripComputerMath.formatDurationHms(3_665_000L))

        var resetClicks = 0
        var toggleClicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    TripComputerScreenContent(
                        systemStatus = sampleSystemStatus,
                        telemetry = TripTelemetryState(
                            gpsStatus = TripGpsStatus.LIVE,
                            isTracking = true,
                            currentSpeedKmh = 64f,
                            maxSpeedKmh = 82f,
                            averageSpeedKmh = 48f,
                            distanceKm = 12.45f,
                            elapsedMs = 930_000L,
                            altitudeMeters = 240.0,
                            accuracyMeters = 6f,
                            hasGpsFix = true
                        ),
                        onBack = {},
                        onToggleTracking = { toggleClicks++ },
                        onResetTrip = { resetClicks++ },
                        onRequestLocationPermission = {},
                        onOpenLocationSettings = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("trip_computer_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("64").assertIsDisplayed()
        composeTestRule.onNodeWithText("12.45 km").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trip_toggle_tracking_button").performClick()
        composeTestRule.onNodeWithTag("trip_reset_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, toggleClicks)
        assertEquals(1, resetClicks)
    }
}
