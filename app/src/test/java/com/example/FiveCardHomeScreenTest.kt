package com.example

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferences
import com.example.data.ShortcutSlot
import com.example.launcher.AppLauncherRepository
import com.example.launcher.InstalledApp
import com.example.launcher.LaunchResult
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class FiveCardHomeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "10:42",
        formattedDate = "Mon, 07/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleMediaState = MediaUiState(
        trackTitle = "Highway Horizon",
        artistName = "AutoDeck Audio",
        isPlaying = true,
        isActiveSession = true,
        hasNotificationAccess = true,
        positionMs = 45_000L,
        durationMs = 180_000L
    )

    private val sampleVolumeState = VolumeUiState(
        currentIndex = 8,
        maxIndex = 15,
        volumePercent = 53,
        isMuted = false
    )

    @Test
    fun card1_musicPlayerCard_displaysAndDispatchesAllActions() {
        var headerClicks = 0
        var playPauseClicks = 0
        var prevClicks = 0
        var nextClicks = 0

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
                        onMediaHeaderClick = { headerClicks++ },
                        onMediaPlayPause = { playPauseClicks++ },
                        onMediaPrevious = { prevClicks++ },
                        onMediaNext = { nextClicks++ },
                        onMediaSeekTo = {},
                        onAndroidAutoClick = {},
                        onRadioClick = {},
                        onPhoneClick = {},
                        onAppleCarPlayClick = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {},
                        primaryWidgetMode = com.example.widgets.ClockMusicSlotMode.MUSIC
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Highway Horizon").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_header_area").performClick()
        composeTestRule.onNodeWithTag("media_previous_button").performClick()
        composeTestRule.onNodeWithTag("media_play_pause_button").performClick()
        composeTestRule.onNodeWithTag("media_next_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, headerClicks)
        assertEquals(1, prevClicks)
        assertEquals(1, playPauseClicks)
        assertEquals(1, nextClicks)
    }

    @Test
    fun card2_androidAutoCard_displaysAndTriggersIndependently() {
        var androidAutoClicks = 0
        var carPlayClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.MIDNIGHT_BLUE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
                        androidAutoSubLabel = "Headunit Reloaded",
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        appleCarPlaySubLabel = "CarLink",
                        onPowerClick = {},
                        onHeaderBluetoothClick = {},
                        onHeaderMenuClick = {},
                        onMediaHeaderClick = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onMediaSeekTo = {},
                        onAndroidAutoClick = { androidAutoClicks++ },
                        onRadioClick = {},
                        onPhoneClick = {},
                        onAppleCarPlayClick = { carPlayClicks++ },
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_android_auto_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Android Auto").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_android_auto_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, androidAutoClicks)
        assertEquals(0, carPlayClicks)
    }

    @Test
    fun card3_radioCard_displaysAndTriggersIndependently() {
        var radioClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
                        androidAutoSubLabel = null,
                        radioSubLabel = "NavRadio+",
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
                        onRadioClick = { radioClicks++ },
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
        composeTestRule.onNodeWithTag("panel_radio_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Radio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_radio_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, radioClicks)
    }

    @Test
    fun card4_phoneCard_displaysAndTriggersIndependently() {
        var phoneClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE, iconStyle = AutoDeckIconStyle.BEIGE_PREMIUM) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = "BT Dialer",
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
                        onPhoneClick = { phoneClicks++ },
                        onAppleCarPlayClick = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_phone_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Phone").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_phone_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, phoneClicks)
    }

    @Test
    fun card5_appleCarPlayCard_displaysAndTriggersIndependently() {
        var carPlayClicks = 0
        var androidAutoClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.SPIDER_MAN, iconStyle = AutoDeckIconStyle.ROUNDED) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        appleCarPlaySubLabel = "SpeedPlay",
                        onPowerClick = {},
                        onHeaderBluetoothClick = {},
                        onHeaderMenuClick = {},
                        onMediaHeaderClick = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onMediaSeekTo = {},
                        onAndroidAutoClick = { androidAutoClicks++ },
                        onRadioClick = {},
                        onPhoneClick = {},
                        onAppleCarPlayClick = { carPlayClicks++ },
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_apple_carplay_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Apple CarPlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("SpeedPlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_apple_carplay_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, carPlayClicks)
        assertEquals(0, androidAutoClicks)
    }

    @Test
    fun fiveCardLayout_rendersAllFiveCardsWithoutOverlapOnWideHeadUnit() {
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
        val cardTags = listOf(
            "media_panel_card",
            "panel_android_auto_button",
            "panel_apple_carplay_button",
            "panel_radio_button",
            "panel_phone_button"
        )
        val rects = cardTags.map { tag ->
            val bounds = composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
            val rect = Rect(bounds.left.value, bounds.top.value, bounds.right.value, bounds.bottom.value)
            assertTrue("Card $tag should have positive width", rect.width > 50f)
            assertTrue("Card $tag should have positive height", rect.height > 100f)
            tag to rect
        }

        // Verify left-to-right ordering with zero horizontal overlap
        for (i in 0 until rects.lastIndex) {
            val (leftTag, leftRect) = rects[i]
            val (rightTag, rightRect) = rects[i + 1]
            assertTrue(
                "$leftTag right (${leftRect.right}) must not overlap $rightTag left (${rightRect.left})",
                leftRect.right <= rightRect.left
            )
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w600dp-h540dp-land")
    fun fiveCardLayout_adaptsCleanlyOnCompactScreenWithoutOverlap() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 600.dp, height = 540.dp)) {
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
        val musicBounds = composeTestRule.onNodeWithTag("media_panel_card").getBoundsInRoot()
        val shortcutTags = listOf(
            "panel_android_auto_button",
            "panel_apple_carplay_button",
            "panel_radio_button",
            "panel_phone_button"
        )
        val shortcutBounds = shortcutTags.map { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
            tag to composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
        }

        // Music card sits cleanly above the 4 shortcut cards
        shortcutBounds.forEach { (tag, bounds) ->
            assertTrue(
                "Music bottom (${musicBounds.bottom}) must sit above $tag top (${bounds.top})",
                musicBounds.bottom <= bounds.top
            )
        }
        // All 4 shortcut cards sit side-by-side without overlap
        for (i in 0 until shortcutBounds.lastIndex) {
            assertTrue(shortcutBounds[i].second.right <= shortcutBounds[i + 1].second.left)
        }
    }

    @Test
    fun appleCarPlayRepository_detectsAvailabilityLaunchesRealAppAndReportsNotConfigured() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = AppLauncherRepository(context)
        val emptyPrefs = LauncherPreferences()

        // 1. When no CarPlay app is installed or configured, availability is false and launch returns NotFound (no fake screen)
        assertFalse(repo.isAppleCarPlayAvailable(emptyPrefs, emptyList()))
        val unavailableResult = repo.launchSlot(ShortcutSlot.APPLE_CARPLAY, emptyPrefs, emptyList())
        assertTrue(unavailableResult is LaunchResult.NotFound)
        assertEquals(ShortcutSlot.APPLE_CARPLAY, (unavailableResult as LaunchResult.NotFound).slot)
        assertEquals("Apple CarPlay", unavailableResult.slotLabel)

        // 2. Installing Android Auto Gearhead alone does NOT falsely satisfy Apple CarPlay
        val gearheadOnly = listOf(
            InstalledApp(
                packageName = "com.google.android.projection.gearhead",
                activityName = "com.google.android.projection.gearhead.MainActivity",
                label = "Android Auto",
                icon = null,
                isDetectedBridgeApp = true
            )
        )
        assertFalse(repo.isAppleCarPlayAvailable(emptyPrefs, gearheadOnly))

        // 3. Registering a real CarPlay app in PackageManager makes CarPlay available and launchable independently
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val carPlayPkg = "com.suding.speedplay"
        val carPlayActivity = "com.suding.speedplay.MainActivity"
        val appInfo = ApplicationInfo().apply {
            packageName = carPlayPkg
            nonLocalizedLabel = "SpeedPlay"
        }
        val carPlayActivityInfo = ActivityInfo().apply {
            packageName = carPlayPkg
            name = carPlayActivity
            applicationInfo = appInfo
            enabled = true
        }
        val pkgInfo = PackageInfo().apply {
            packageName = carPlayPkg
            applicationInfo = appInfo
            activities = arrayOf(carPlayActivityInfo)
        }
        shadowPm.installPackage(pkgInfo)
        shadowPm.addOrUpdateActivity(carPlayActivityInfo)
        val launcherQueryIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setPackage(carPlayPkg)
        }
        shadowPm.addResolveInfoForIntent(
            launcherQueryIntent,
            ResolveInfo().apply { activityInfo = carPlayActivityInfo }
        )

        val installedWithCarPlay = gearheadOnly + InstalledApp(
            packageName = carPlayPkg,
            activityName = carPlayActivity,
            label = "SpeedPlay",
            icon = null,
            isDetectedBridgeApp = true
        )
        val prefsWithIndependentSlots = LauncherPreferences(
            androidAutoPackage = "com.google.android.projection.gearhead",
            appleCarPlayPackage = carPlayPkg
        )

        assertTrue(repo.isAppleCarPlayAvailable(prefsWithIndependentSlots, installedWithCarPlay))
        assertEquals("SpeedPlay", repo.resolveLabelForSlot(ShortcutSlot.APPLE_CARPLAY, prefsWithIndependentSlots, installedWithCarPlay))
        assertEquals("Android Auto", repo.resolveLabelForSlot(ShortcutSlot.ANDROID_AUTO, prefsWithIndependentSlots, installedWithCarPlay))

        val launchedResult = repo.launchSlot(ShortcutSlot.APPLE_CARPLAY, prefsWithIndependentSlots, installedWithCarPlay)
        assertTrue("Expected CarPlay to launch cleanly, got $launchedResult", launchedResult is LaunchResult.Launched)
        assertEquals("SpeedPlay", (launchedResult as LaunchResult.Launched).appLabel)
    }
}
