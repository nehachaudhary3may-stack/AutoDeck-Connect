package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.launcher.InstalledApp
import com.example.menu.PassengerModeCodec
import com.example.menu.PassengerModeConfig
import com.example.menu.PassengerSafetyPolicy
import com.example.menu.PassengerShortcutId
import com.example.menu.PassengerVideoAccessStatus
import com.example.ui.passenger.PassengerMediaDisplayState
import com.example.ui.passenger.PassengerModeScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.video.DrivingSafetyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class PassengerModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codecRoundTripsAndSanitizesCorruptJson() {
        val original = PassengerModeConfig(
            isActive = true,
            enabledShortcutKeys = setOf("usb_music", "photo_gallery", "invalid_key"),
            allowedAppPackages = setOf("com.spotify.music", "   ", "com.google.android.youtube"),
            showClockAndDate = true,
            showSpeedAndMovement = false,
            showEssentialAlerts = true,
            showNavigationQuickLink = true,
            lockVideoWhileMoving = false
        )

        val encoded = PassengerModeCodec.encode(original)
        val decoded = PassengerModeCodec.decode(encoded)

        assertTrue(decoded.isActive)
        assertEquals(setOf("usb_music", "photo_gallery"), decoded.enabledShortcutKeys)
        assertEquals(setOf("com.spotify.music", "com.google.android.youtube"), decoded.allowedAppPackages)
        assertTrue(decoded.showClockAndDate)
        assertFalse(decoded.showSpeedAndMovement)
        assertTrue(decoded.showEssentialAlerts)
        assertTrue(decoded.showNavigationQuickLink)
        assertFalse(decoded.lockVideoWhileMoving)

        assertEquals(PassengerModeConfig(), PassengerModeCodec.decode(null))
        assertEquals(PassengerModeConfig(), PassengerModeCodec.decode("   "))
        assertEquals(PassengerModeConfig(), PassengerModeCodec.decode("{not-valid-json"))
    }

    @Test
    fun safetyPolicyBlocksVideoWhenMovingAndFlagsVideoApps() {
        assertEquals(
            PassengerVideoAccessStatus.BLOCKED_MOVING,
            PassengerSafetyPolicy.evaluateVideoAccess(
                DrivingSafetyState(isVehicleMoving = true, speedKmh = 42f, hasGpsSpeedLock = true)
            )
        )
        assertEquals(
            PassengerVideoAccessStatus.ALLOWED_PARKED,
            PassengerSafetyPolicy.evaluateVideoAccess(
                DrivingSafetyState(isVehicleMoving = false, speedKmh = 0f, hasGpsSpeedLock = true)
            )
        )
        assertEquals(
            PassengerVideoAccessStatus.PARKED_ONLY_CAUTION,
            PassengerSafetyPolicy.evaluateVideoAccess(
                DrivingSafetyState(isVehicleMoving = false, speedKmh = 0f, hasGpsSpeedLock = false)
            )
        )

        assertTrue(PassengerSafetyPolicy.isLikelyVideoApp("YouTube", "com.google.android.youtube"))
        assertTrue(PassengerSafetyPolicy.isLikelyVideoApp("Netflix", "com.netflix.mediaclient"))
        assertTrue(PassengerSafetyPolicy.isLikelyVideoApp("VLC", "org.videolan.vlc"))
        assertFalse(PassengerSafetyPolicy.isLikelyVideoApp("Maps", "com.google.android.apps.maps"))
        assertFalse(PassengerSafetyPolicy.isLikelyVideoApp("Spotify", "com.spotify.music"))
    }

    @Test
    fun passengerModeUiDisplaysDriverInfoMediaControlsAndExit() {
        var playPauseClicks = 0
        var nextClicks = 0
        var volumeUpClicks = 0
        var exitClicks = 0
        var lastOpenedShortcut: PassengerShortcutId? = null

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    PassengerModeScreen(
                        config = PassengerModeConfig(isActive = true),
                        drivingSafety = DrivingSafetyState(
                            isVehicleMoving = false,
                            speedKmh = 0f,
                            hasGpsSpeedLock = true,
                            hasLocationPermission = true,
                            isGpsProviderEnabled = true
                        ),
                        media = PassengerMediaDisplayState(
                            title = "Midnight Drive",
                            subtitle = "Roadtrip Mix",
                            sourceLabel = "USB Music",
                            isPlaying = true,
                            hasActiveTrack = true,
                            progressFraction = 0.45f,
                            volumePercent = 60,
                            isMuted = false
                        ),
                        essentialAlertHeadline = "PUC renewal due in 5 days",
                        installedApps = emptyList(),
                        onExitPassengerMode = { exitClicks++ },
                        onSaveConfig = {},
                        onOpenShortcut = { lastOpenedShortcut = it },
                        onLaunchInstalledApp = {},
                        onOpenVehicleCare = {},
                        onMediaPlayPause = { playPauseClicks++ },
                        onMediaPrevious = {},
                        onMediaNext = { nextClicks++ },
                        onVolumeDown = {},
                        onVolumeUp = { volumeUpClicks++ },
                        onToggleMute = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("passenger_mode_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_driver_info_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_clock_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_speed_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_essential_alert_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_media_card").assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_shortcut_photo_gallery").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("passenger_exit_button").assertIsDisplayed()

        composeRule.onNodeWithTag("passenger_media_play_pause_button").performClick()
        composeRule.onNodeWithTag("passenger_media_next_button").performClick()
        composeRule.onNodeWithTag("passenger_volume_up_button").performClick()
        composeRule.onNodeWithTag("passenger_quick_maps_button").performClick()
        composeRule.onNodeWithTag("passenger_exit_button").performClick()

        assertEquals(1, playPauseClicks)
        assertEquals(1, nextClicks)
        assertEquals(1, volumeUpClicks)
        assertEquals(PassengerShortcutId.MAPS, lastOpenedShortcut)
        assertEquals(1, exitClicks)
    }

    @Test
    fun passengerModeLocksVideoAndShowsNoticeWhileMoving() {
        var shortcutOpens = 0
        var appLaunches = 0
        val messages = mutableListOf<String>()

        val youtubeApp = InstalledApp(
            packageName = "com.google.android.youtube",
            activityName = "com.google.android.youtube.HomeActivity",
            label = "YouTube",
            icon = null
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    PassengerModeScreen(
                        config = PassengerModeConfig(
                            isActive = true,
                            allowedAppPackages = setOf(youtubeApp.packageName)
                        ),
                        drivingSafety = DrivingSafetyState(
                            isVehicleMoving = true,
                            speedKmh = 48f,
                            hasGpsSpeedLock = true,
                            hasLocationPermission = true,
                            isGpsProviderEnabled = true
                        ),
                        media = PassengerMediaDisplayState(),
                        essentialAlertHeadline = null,
                        installedApps = listOf(youtubeApp),
                        onExitPassengerMode = {},
                        onSaveConfig = {},
                        onOpenShortcut = { shortcutOpens++ },
                        onLaunchInstalledApp = { appLaunches++ },
                        onOpenVehicleCare = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onVolumeDown = {},
                        onVolumeUp = {},
                        onToggleMute = {},
                        onShowMessage = { messages.add(it) }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("passenger_safety_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Video is locked while the vehicle is moving (48 km/h)", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("passenger_shortcut_video_player").performScrollTo().performClick()
        composeRule.onNodeWithTag("passenger_app_com.google.android.youtube").performScrollTo().performClick()

        assertEquals(0, shortcutOpens)
        assertEquals(0, appLaunches)
        assertEquals(2, messages.size)
        assertTrue(messages.all { it.contains("48") })
    }

    @Test
    fun customizeDialogTogglesShortcutsAndSavesConfig() {
        var savedConfig: PassengerModeConfig? = null

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    PassengerModeScreen(
                        config = PassengerModeConfig(isActive = true),
                        drivingSafety = DrivingSafetyState(hasGpsSpeedLock = true),
                        media = PassengerMediaDisplayState(),
                        essentialAlertHeadline = null,
                        installedApps = emptyList(),
                        onExitPassengerMode = {},
                        onSaveConfig = { savedConfig = it },
                        onOpenShortcut = {},
                        onLaunchInstalledApp = {},
                        onOpenVehicleCare = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onVolumeDown = {},
                        onVolumeUp = {},
                        onToggleMute = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("passenger_customize_button").performClick()
        composeRule.onNodeWithTag("passenger_cfg_shortcut_weather").performScrollTo().performClick()
        composeRule.onNodeWithTag("passenger_cfg_save_button").performClick()

        val updated = requireNotNull(savedConfig)
        assertFalse("weather" in updated.enabledShortcutKeys)
        assertTrue("photo_gallery" in updated.enabledShortcutKeys)
    }
}
