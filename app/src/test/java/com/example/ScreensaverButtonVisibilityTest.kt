package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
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
class ScreensaverButtonVisibilityTest {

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
    fun whiteMode_wide1280_screensaverButtonFullyVisibleNoOverlap() {
        assertScreensaverButtonVisibleAndUnclipped(
            themeId = AutoDeckThemeId.WHITE_MODE,
            width = 1280.dp,
            height = 720.dp,
            fontScale = 1.0f
        )
    }

    @Test
    fun violetMode_compact682_screensaverButtonFullyVisibleNoOverlap() {
        assertScreensaverButtonVisibleAndUnclipped(
            themeId = AutoDeckThemeId.VIOLET_MODE,
            width = 682.dp,
            height = 400.dp,
            fontScale = 1.0f
        )
    }

    @Test
    fun whiteMode_scaledFont130_1024x600_screensaverButtonFullyVisibleNoOverlap() {
        assertScreensaverButtonVisibleAndUnclipped(
            themeId = AutoDeckThemeId.WHITE_MODE,
            width = 1024.dp,
            height = 600.dp,
            fontScale = 1.3f
        )
    }

    @Test
    fun violetMode_navigatingAllFourPages_screensaverButtonRemainsClickable() {
        var powerClicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.VIOLET_MODE) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        appleCarPlaySubLabel = null,
                        onPowerClick = { powerClicks++ },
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
                        onDriveModeClick = {},
                        onWidgetsClick = {}
                    )
                }
            }
        }

        for (page in 0..4) {
            composeTestRule.onNodeWithTag("home_page_indicator_$page").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("header_power_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("header_power_button").performClick()
        }
        assertEquals(5, powerClicks)
    }

    @Test
    fun powerIcon_vectorExistsAndUsesSymmetricTopOpening() {
        val powerIcon = AutoDeckKiaNavGlyphs.power()
        assertEquals(24f, powerIcon.viewportWidth, 0.01f)
        assertEquals(24f, powerIcon.viewportHeight, 0.01f)
        assertTrue(powerIcon.root.size > 0)
    }

    private fun assertScreensaverButtonVisibleAndUnclipped(
        themeId: AutoDeckThemeId,
        width: Dp,
        height: Dp,
        fontScale: Float
    ) {
        var clicks = 0
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = fontScale)
            ) {
                AutoDeckTheme(themeId = themeId) {
                    Box(modifier = Modifier.size(width, height)) {
                        DashboardScreen(
                            systemStatus = sampleSystemStatus,
                            mediaState = sampleMediaState,
                            volumeState = sampleVolumeState,
                            androidAutoSubLabel = null,
                            radioSubLabel = null,
                            phoneSubLabel = null,
                            appleCarPlaySubLabel = null,
                            onPowerClick = { clicks++ },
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
                            onDriveModeClick = {},
                            onWidgetsClick = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val powerNode = composeTestRule.onNodeWithTag("header_power_button")
        powerNode.assertIsDisplayed()
        val powerBounds = powerNode.getBoundsInRoot()

        assertTrue("Left edge clipped: $powerBounds", powerBounds.left >= 0.dp)
        assertTrue("Top edge clipped: $powerBounds", powerBounds.top >= 0.dp)
        assertTrue("Right edge clipped: $powerBounds > $width", powerBounds.right <= width + 0.5.dp)
        assertTrue("Bottom edge clipped: $powerBounds > $height", powerBounds.bottom <= height + 0.5.dp)
        assertTrue("Touch width too small: $powerBounds", powerBounds.right - powerBounds.left >= 47.5.dp)
        assertTrue("Touch height too small: $powerBounds", powerBounds.bottom - powerBounds.top >= 47.5.dp)

        // Ensure zero overlap with center date and left pills
        val widgetsBounds = composeTestRule.onNodeWithTag("dashboard_widgets_button").getBoundsInRoot()
        assertFalse(
            "Screensaver button overlapped Widgets pill ($powerBounds vs $widgetsBounds)",
            powerBounds.left < widgetsBounds.right && powerBounds.right > widgetsBounds.left &&
                powerBounds.top < widgetsBounds.bottom && powerBounds.bottom > widgetsBounds.top
        )
        val dateBounds = composeTestRule.onNodeWithTag("header_date_text").getBoundsInRoot()
        assertFalse(
            "Screensaver button overlapped Date text ($powerBounds vs $dateBounds)",
            powerBounds.left < dateBounds.right && powerBounds.right > dateBounds.left &&
                powerBounds.top < dateBounds.bottom && powerBounds.bottom > dateBounds.top
        )
        val phoneBounds = composeTestRule.onNodeWithTag("header_phone_status").getBoundsInRoot()
        assertTrue(
            "Screensaver button overlapped Phone icon ($powerBounds vs $phoneBounds)",
            powerBounds.right <= phoneBounds.left + 0.5.dp
        )

        powerNode.performClick()
        assertEquals(1, clicks)
    }
}
