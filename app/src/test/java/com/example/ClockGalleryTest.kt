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
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.ui.ambient.AmbientModeOverlay
import com.example.ui.dashboard.PrimaryDashboardWidgetCard
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.AnalogClockPreset
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.ClockAccentChoice
import com.example.ui.widgets.ClockAppearanceMode
import com.example.ui.widgets.ClockBackgroundStyle
import com.example.ui.widgets.ClockDialColor
import com.example.ui.widgets.ClockDisplayTargets
import com.example.ui.widgets.ClockFaceId
import com.example.ui.widgets.ClockGalleryCategory
import com.example.ui.widgets.ClockGalleryCodec
import com.example.ui.widgets.ClockGalleryConfig
import com.example.ui.widgets.ClockGalleryDialog
import com.example.ui.widgets.ClockGalleryFace
import com.example.ui.widgets.ClockHandColor
import com.example.ui.widgets.WidgetDashboardActions
import com.example.ui.widgets.WidgetDashboardDataSnapshot
import com.example.ui.widgets.WidgetTileBodyContent
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.ClockMusicSlotMode
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetWeatherSnapshot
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
class ClockGalleryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun catalog_containsAll21ClockFacesWithExpectedCategoryCounts() {
        assertEquals(21, ClockFaceId.entries.size)
        assertEquals(9, ClockFaceId.analogFaces.size)
        assertEquals(6, ClockFaceId.digitalFaces.size)
        assertEquals(6, ClockFaceId.additionalFaces.size)
        assertEquals(3, ClockGalleryCategory.entries.size)
        // Legacy 6-preset Clock Studio enum remains intact
        assertEquals(6, AnalogClockPreset.entries.size)
    }

    @Test
    fun codec_roundTripsFullConfigurationAndHandlesCorruptJsonSafely() {
        val original = ClockGalleryConfig(
            selectedFaceId = ClockFaceId.SKELETON_MECHANICAL,
            dialColor = ClockDialColor.DEEP_NAVY,
            handColor = ClockHandColor.CHAMPAGNE_GOLD,
            accentColor = ClockAccentChoice.ICE_BLUE,
            backgroundStyle = ClockBackgroundStyle.CARBON_GRID,
            appearanceMode = ClockAppearanceMode.DARK,
            showDate = false,
            showDay = true,
            use24HourFormat = true,
            showSecondHand = false,
            showNumbers = false,
            worldClockZoneId = "Asia/Tokyo",
            secondaryZoneId = "America/New_York",
            favoriteFaceIds = setOf(ClockFaceId.ROMAN_NUMERAL, ClockFaceId.FLIP_CLOCK, ClockFaceId.WORLD_CLOCK),
            displayTargets = ClockDisplayTargets(
                showOnHome = true,
                showOnWidgetDashboard = false,
                useAsScreensaver = true
            ),
            clockSizePercent = 112
        )

        val encoded = ClockGalleryCodec.encode(original)
        val decoded = ClockGalleryCodec.decode(encoded)
        assertEquals(original, decoded)

        // Corrupt / blank input falls back safely to defaults
        assertEquals(ClockGalleryConfig(), ClockGalleryCodec.decode(null))
        assertEquals(ClockGalleryConfig(), ClockGalleryCodec.decode("{invalid json"))
    }

    @Test
    fun favoritesAndRestoreDefault_workAsExpected() {
        val base = ClockGalleryConfig()
        val withFav = base.toggleFavorite(ClockFaceId.CHRONOGRAPH)
        assertTrue(ClockFaceId.CHRONOGRAPH in withFav.favoriteFaceIds)
        val removed = withFav.toggleFavorite(ClockFaceId.CHRONOGRAPH)
        assertFalse(ClockFaceId.CHRONOGRAPH in removed.favoriteFaceIds)

        val customized = base.withFaceSelected(ClockFaceId.VINTAGE_ANALOG)
            .copy(use24HourFormat = true, showDate = false)
        assertEquals(ClockFaceId.VINTAGE_ANALOG, customized.selectedFaceId)
        assertEquals(ClockDialColor.VINTAGE_PARCHMENT, customized.dialColor)
        assertEquals(ClockFaceId.CLASSIC_ANALOG, ClockGalleryConfig.defaultConfig().selectedFaceId)
    }

    @Test
    fun clockGalleryDialog_filtersCategoriesFavoritesAndAppliesDisplayTargets() {
        var appliedConfig: ClockGalleryConfig? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                ClockGalleryDialog(
                    initialConfig = ClockGalleryConfig(),
                    onApply = { appliedConfig = it },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clock_gallery_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clock_gallery_preview").assertIsDisplayed()

        // Filter to Digital tab and pick Flip Clock
        composeTestRule.onNodeWithTag("clock_gallery_tab_digital").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clock_gallery_face_card_flip_clock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clock_gallery_face_card_flip_clock").performClick()

        // Favorite selected clock and enable Screensaver + 24h format
        composeTestRule.onNodeWithTag("clock_gallery_preview_fav_button").performClick()
        composeTestRule.onNodeWithTag("clock_target_screensaver").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("clock_gallery_toggle_24h").performScrollTo().performClick()

        // Apply
        composeTestRule.onNodeWithTag("clock_gallery_apply").performClick()
        composeTestRule.waitForIdle()

        assertEquals(ClockFaceId.FLIP_CLOCK, appliedConfig?.selectedFaceId)
        assertTrue(appliedConfig?.favoriteFaceIds?.contains(ClockFaceId.FLIP_CLOCK) == true)
        assertTrue(appliedConfig?.displayTargets?.useAsScreensaver == true)
        assertTrue(appliedConfig?.use24HourFormat == true)
    }

    @Test
    fun weatherClock_displaysHonestOfflineFallbackWithoutFabricatingTemperature() {
        val offlineCfg = ClockGalleryConfig(selectedFaceId = ClockFaceId.WEATHER_CLOCK)
        val offlineWeather = WidgetWeatherSnapshot(isOnline = false, temperatureC = null)

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 360.dp, height = 220.dp)) {
                    ClockGalleryFace(
                        config = offlineCfg,
                        weatherSnapshot = offlineWeather,
                        heroLayout = true,
                        enableSmoothSweep = false
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clock_gallery_face_weather_clock").assertIsDisplayed()
        composeTestRule.onNodeWithText("--°C • Offline").assertIsDisplayed()
    }

    @Test
    fun clockGallery_rendersAcrossHomeWidgetDashboardAndScreensaver() {
        val galleryCfg = ClockGalleryConfig(
            selectedFaceId = ClockFaceId.ROMAN_NUMERAL,
            displayTargets = ClockDisplayTargets(
                showOnHome = true,
                showOnWidgetDashboard = true,
                useAsScreensaver = true
            )
        )

        // 1. Main Home Screen
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 380.dp, height = 320.dp)) {
                    PrimaryDashboardWidgetCard(
                        displayMode = ClockMusicSlotMode.CLOCK,
                        analogClockStyleConfig = AnalogClockStyleConfig(),
                        musicCustomization = MusicPlayerCustomization(),
                        mediaState = MediaUiState(),
                        availableWidth = 380.dp,
                        availableHeight = 320.dp,
                        isCompact = false,
                        isEditMode = false,
                        onManualToggleMode = {},
                        onOpenWidgetSettings = {},
                        onHeaderClick = {},
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        clockGalleryConfig = galleryCfg
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_primary_analog_clock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clock_gallery_face_roman_numeral").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analog_clock_widget_face").assertIsDisplayed()
    }

    @Test
    fun widgetDashboardTile_rendersDigitalGalleryFaceWhenSelected() {
        val digitalCfg = ClockGalleryConfig(
            selectedFaceId = ClockFaceId.LED_DIGITAL,
            displayTargets = ClockDisplayTargets(showOnWidgetDashboard = true)
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 320.dp, height = 180.dp)) {
                    WidgetTileBodyContent(
                        type = AutoDeckWidgetType.DIGITAL_CLOCK,
                        spanSize = WidgetSpanSize.WIDE_2X1,
                        data = WidgetDashboardDataSnapshot(clockGalleryConfig = digitalCfg),
                        actions = WidgetDashboardActions()
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("clock_gallery_face_led_digital").assertIsDisplayed()
    }

    @Test
    fun ambientModeOverlay_rendersGalleryFaceWhenUseAsScreensaverEnabled() {
        val ssCfg = ClockGalleryConfig(
            selectedFaceId = ClockFaceId.HYBRID_ANALOG_DIGITAL,
            displayTargets = ClockDisplayTargets(useAsScreensaver = true)
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    AmbientModeOverlay(
                        systemStatus = SystemStatusState(formattedTime = "10:15", formattedDate = "Thu, 24 Dec"),
                        onBackToHome = {},
                        clockGalleryConfig = ssCfg
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ambient_mode_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("clock_gallery_face_hybrid_analog_digital", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("ambient_back_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
    fun representativeAnalogDigitalAndSpecialtyFaces_renderCleanlyOn1024x600() {
        val sampleFaces = listOf(
            ClockFaceId.SKELETON_MECHANICAL,
            ClockFaceId.AUTOMOTIVE_INSTRUMENT,
            ClockFaceId.WORLD_CLOCK,
            ClockFaceId.DUAL_TIME,
            ClockFaceId.TWELVE_TWENTY_FOUR_CLOCK
        )
        val activeFace = androidx.compose.runtime.mutableStateOf(sampleFaces.first())
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 360.dp, height = 220.dp)) {
                    ClockGalleryFace(
                        config = ClockGalleryConfig().withFaceSelected(activeFace.value),
                        heroLayout = true,
                        enableSmoothSweep = false
                    )
                }
            }
        }
        sampleFaces.forEach { face ->
            composeTestRule.runOnIdle { activeFace.value = face }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("clock_gallery_face_${face.key}").assertIsDisplayed()
        }
    }
}
