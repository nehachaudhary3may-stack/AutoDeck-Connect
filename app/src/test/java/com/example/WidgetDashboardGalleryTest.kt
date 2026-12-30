package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.notifications.SmartNotificationItem
import com.example.notifications.SmartNotificationUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.icons.AutoDeckKiaIconLibrary
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.WidgetDashboardActions
import com.example.ui.widgets.WidgetDashboardDataSnapshot
import com.example.ui.widgets.WidgetDashboardScreen
import com.example.ui.widgets.WidgetGalleryDialog
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.CalendarAgendaItem
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.SmartStackConfig
import com.example.widgets.SmartStackResolver
import com.example.widgets.WidgetCalendarSnapshot
import com.example.widgets.WidgetGalleryCategory
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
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
class WidgetDashboardGalleryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val baseSystem = SystemStatusState(
        formattedTime = "14:25",
        formattedDate = "Wed, 23/12",
        isWifiConnected = true,
        wifiSsid = "CretaNet",
        isWifiEnabled = true,
        isBluetoothEnabled = true,
        isBluetoothConnected = true,
        isPhoneConnected = true,
        isBatteryPresent = false
    )

    private val baseMedia = MediaUiState(
        isActiveSession = true,
        isPlaying = true,
        trackTitle = "Highway Nights",
        artistName = "AutoDeck Audio",
        activeAppLabel = "USB Music",
        positionMs = 40_000L,
        durationMs = 190_000L
    )

    @Test
    fun twoScreenSwipe_homeDefaultAndSwipeLeftOpensLiveWidgetDashboard() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    DashboardScreen(
                        systemStatus = baseSystem,
                        mediaState = baseMedia,
                        volumeState = VolumeUiState(volumePercent = 50),
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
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
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {},
                        widgetDashboardData = WidgetDashboardDataSnapshot(
                            systemStatus = baseSystem,
                            mediaState = baseMedia
                        )
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Default landing MUST be Screen 1 Main Home
        composeTestRule.onNodeWithTag("home_page1_container").assertIsDisplayed()

        // Swipe LEFT -> Screen 2 dedicated Widget Dashboard
        composeTestRule.onNodeWithTag("home_horizontal_pager").performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("embedded_widget_dashboard_page").assertIsDisplayed()
        composeTestRule.onNodeWithText("EDIT WIDGETS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_card_smart_stack").assertIsDisplayed()

        // Swipe RIGHT -> returns smoothly to Screen 1 Main Home
        composeTestRule.onNodeWithTag("home_horizontal_pager").performTouchInput { swipeRight() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_page1_container").assertIsDisplayed()
    }

    @Test
    fun widgetGallery_hasAll10Categories_statusBadges_andAddsChosenSize() {
        assertEquals(10, WidgetGalleryCategory.entries.size)
        WidgetGalleryCategory.entries.forEach { cat ->
            assertTrue("Category ${cat.title} must contain >=1 widget", AutoDeckWidgetType.inCategory(cat).isNotEmpty())
            assertTrue("Icon key '${cat.iconKey}' must exist in library", AutoDeckKiaIconLibrary.allKeys.contains(cat.iconKey))
        }
        AutoDeckWidgetType.entries.forEach { type ->
            assertTrue("Widget iconKey '${type.iconKey}' must exist in library", AutoDeckKiaIconLibrary.allKeys.contains(type.iconKey))
        }

        var addedType: AutoDeckWidgetType? = null
        var addedSpan: WidgetSpanSize? = null
        val placements = listOf(
            DashboardWidgetPlacement("w_weather", AutoDeckWidgetType.WEATHER, WidgetSpanSize.WIDE_2X1)
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                WidgetGalleryDialog(
                    currentPlacements = placements,
                    data = WidgetDashboardDataSnapshot(
                        systemStatus = baseSystem,
                        weather = WidgetWeatherSnapshot(
                            isOnline = false,
                            statusDetail = "Offline • No cached weather data"
                        )
                    ),
                    analogClockStyleConfig = AnalogClockStyleConfig(),
                    onAddWidget = { type, span ->
                        addedType = type
                        addedSpan = span
                    },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_gallery_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_gallery_category_strip").assertIsDisplayed()

        // Filter to Weather category -> verify Added badge + offline honest status
        composeTestRule.onNodeWithTag("widget_gallery_cat_weather").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_gallery_status_weather").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Added")[0].assertIsDisplayed()

        // Filter to Notifications category -> verify Not Added badge, select Large size, add
        composeTestRule.onNodeWithTag("widget_gallery_cat_notifications").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_gallery_status_notifications").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Not Added")[0].assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_gallery_size_notifications_2x2").performClick()
        composeTestRule.onNodeWithTag("widget_pick_notifications").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AutoDeckWidgetType.NOTIFICATIONS, addedType)
        assertEquals(WidgetSpanSize.LARGE_2X2, addedSpan)
    }

    @Test
    fun smartStackResolver_prioritizesRealContextAndRespectsManualAndDisabledRotation() {
        val config = SmartStackConfig(
            memberTypes = listOf(
                AutoDeckWidgetType.WEATHER,
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.CONNECTIVITY,
                AutoDeckWidgetType.MAINTENANCE_REMINDERS,
                AutoDeckWidgetType.CALENDAR
            ),
            autoRotateEnabled = true
        )
        val now = 1_750_000_000_000L

        // 1. Music playing wins context priority
        val musicRes = SmartStackResolver.resolve(
            config = config,
            manualIndex = -1,
            autoIndex = 0,
            mediaState = baseMedia,
            systemStatus = baseSystem,
            vehicleProfile = VehicleProfile(),
            calendar = WidgetCalendarSnapshot(),
            nowMs = now
        )
        assertEquals(AutoDeckWidgetType.MUSIC_PLAYER, musicRes.activeType)
        assertEquals("Now Playing", musicRes.reasonLabel)
        assertTrue(musicRes.isContextOverride)

        // 2. Expired vehicle doc wins when music is idle
        val careRes = SmartStackResolver.resolve(
            config = config,
            manualIndex = -1,
            autoIndex = 0,
            mediaState = MediaUiState(),
            systemStatus = baseSystem,
            vehicleProfile = VehicleProfile(pucExpiryDate = "2020-01-01"),
            calendar = WidgetCalendarSnapshot(),
            nowMs = now
        )
        assertEquals(AutoDeckWidgetType.MAINTENANCE_REMINDERS, careRes.activeType)
        assertEquals("Attention Due", careRes.reasonLabel)

        // 3. Imminent calendar event wins when permission granted & event within 2h
        val calRes = SmartStackResolver.resolve(
            config = config,
            manualIndex = -1,
            autoIndex = 0,
            mediaState = MediaUiState(),
            systemStatus = baseSystem,
            vehicleProfile = VehicleProfile(pucExpiryDate = "2099-12-31"),
            calendar = WidgetCalendarSnapshot(
                hasPermission = true,
                isConfigured = true,
                upcomingEvents = listOf(
                    CalendarAgendaItem(1L, "Service Check", now + 30 * 60_000L, allDay = false)
                )
            ),
            nowMs = now
        )
        assertEquals(AutoDeckWidgetType.CALENDAR, calRes.activeType)
        assertEquals("Up Next", calRes.reasonLabel)

        // 4. Connectivity change wins when no higher priority context
        val connRes = SmartStackResolver.resolve(
            config = config,
            manualIndex = -1,
            autoIndex = 0,
            mediaState = MediaUiState(),
            systemStatus = baseSystem,
            vehicleProfile = VehicleProfile(pucExpiryDate = "2099-12-31"),
            calendar = WidgetCalendarSnapshot(),
            recentConnectivityChanged = true,
            nowMs = now
        )
        assertEquals(AutoDeckWidgetType.CONNECTIVITY, connRes.activeType)

        // 5. Auto-rotation disabled pins slot 0
        val pinnedRes = SmartStackResolver.resolve(
            config = config.copy(autoRotateEnabled = false),
            manualIndex = -1,
            autoIndex = 3,
            mediaState = MediaUiState(),
            systemStatus = baseSystem,
            vehicleProfile = VehicleProfile(pucExpiryDate = "2099-12-31"),
            calendar = WidgetCalendarSnapshot(),
            nowMs = now
        )
        assertEquals(AutoDeckWidgetType.WEATHER, pinnedRes.activeType)
        assertEquals("Pinned", pinnedRes.reasonLabel)

        // 6. Manual selection always overrides immediately
        val manualRes = SmartStackResolver.resolve(
            config = config,
            manualIndex = 2,
            autoIndex = 0,
            mediaState = baseMedia,
            systemStatus = baseSystem,
            vehicleProfile = VehicleProfile(pucExpiryDate = "2020-01-01"),
            calendar = WidgetCalendarSnapshot(),
            nowMs = now
        )
        assertEquals(AutoDeckWidgetType.CONNECTIVITY, manualRes.activeType)
        assertEquals("Manual", manualRes.reasonLabel)
    }

    @Test
    fun widgetAndSmartStackCodecs_roundTripAndRecoverSafelyFromCorruptJson() {
        val placements = listOf(
            DashboardWidgetPlacement("s1", AutoDeckWidgetType.SMART_STACK, WidgetSpanSize.WIDE_2X1),
            DashboardWidgetPlacement("n1", AutoDeckWidgetType.NOTIFICATIONS, WidgetSpanSize.LARGE_2X2),
            DashboardWidgetPlacement("b1", AutoDeckWidgetType.DEVICE_BATTERY, WidgetSpanSize.COMPACT_1X1)
        )
        assertEquals(placements, WidgetStorageCodec.decodeLayout(WidgetStorageCodec.encodeLayout(placements)))
        assertEquals(WidgetStorageCodec.defaultLayout(), WidgetStorageCodec.decodeLayout("{corrupt"))

        val stackCfg = SmartStackConfig(
            memberTypes = listOf(AutoDeckWidgetType.WEATHER, AutoDeckWidgetType.NOTIFICATIONS, AutoDeckWidgetType.DEVICE_BATTERY),
            autoRotateEnabled = false,
            rotationIntervalSeconds = 30,
            prioritizeMusicPlayback = false,
            prioritizeConnectivity = true,
            prioritizeVehicleCare = true,
            prioritizeCalendar = false
        )
        assertEquals(stackCfg, WidgetStorageCodec.decodeSmartStackConfig(WidgetStorageCodec.encodeSmartStackConfig(stackCfg)))
        assertEquals(SmartStackConfig(), WidgetStorageCodec.decodeSmartStackConfig("invalid-json"))
    }

    @Test
    fun widgetDashboard_smartStackEditor_notificationsLiveState_andRestoreDefault() {
        var savedStack: SmartStackConfig? = null
        var resetClicks = 0
        val notif = SmartNotificationItem(
            key = "k1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "Service Bay Ready",
            text = "Creta pickup confirmed at 5 PM",
            postTimeMs = 1_750_000_000_000L,
            isClearable = true,
            isOngoing = false
        )

        composeTestRule.setContent {
            var currentStack by remember { mutableStateOf(SmartStackConfig()) }
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    WidgetDashboardScreen(
                        placements = listOf(
                            DashboardWidgetPlacement("w_ss", AutoDeckWidgetType.SMART_STACK, WidgetSpanSize.WIDE_2X1),
                            DashboardWidgetPlacement("w_notif", AutoDeckWidgetType.NOTIFICATIONS, WidgetSpanSize.WIDE_2X1),
                            DashboardWidgetPlacement("w_bat", AutoDeckWidgetType.DEVICE_BATTERY, WidgetSpanSize.COMPACT_1X1)
                        ),
                        themeMode = WidgetThemeMode.FOLLOW_APP,
                        data = WidgetDashboardDataSnapshot(
                            systemStatus = baseSystem,
                            mediaState = MediaUiState(),
                            notificationsState = SmartNotificationUiState(
                                hasNotificationAccess = true,
                                visibleNotifications = listOf(notif)
                            ),
                            smartStackConfig = currentStack
                        ),
                        actions = WidgetDashboardActions(),
                        onBack = {},
                        onAddWidget = {},
                        onRemoveWidget = {},
                        onMoveWidget = { _, _ -> },
                        onCycleWidgetSize = {},
                        onSelectThemeMode = {},
                        onResetLayout = { resetClicks++ },
                        onSaveSmartStackConfig = {
                            currentStack = it
                            savedStack = it
                        }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Honest AC power battery state + real notification headline
        composeTestRule.onNodeWithText("AC Power").assertIsDisplayed()
        composeTestRule.onNodeWithText("Service Bay Ready").assertIsDisplayed()

        // Manual cycle on Smart Stack
        composeTestRule.onNodeWithTag("smart_stack_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Manual").assertIsDisplayed()

        // Open Smart Stack editor, toggle auto-rotate, save
        composeTestRule.onNodeWithTag("smart_stack_configure_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("smart_stack_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("smart_stack_auto_rotate_switch").performClick()
        composeTestRule.onNodeWithTag("smart_stack_save_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(requireNotNull(savedStack).autoRotateEnabled)

        // Enter Edit Layout and hit Reset
        composeTestRule.onNodeWithTag("widget_edit_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_reset_button").performClick()
        assertEquals(1, resetClicks)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
    fun widgetDashboard_1024x600HeadUnit_rendersWithoutClipping() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    WidgetDashboardScreen(
                        placements = WidgetStorageCodec.defaultLayout(),
                        themeMode = WidgetThemeMode.FOLLOW_APP,
                        data = WidgetDashboardDataSnapshot(systemStatus = baseSystem, mediaState = baseMedia),
                        actions = WidgetDashboardActions(),
                        onBack = {},
                        onAddWidget = {},
                        onRemoveWidget = {},
                        onMoveWidget = { _, _ -> },
                        onCycleWidgetSize = {},
                        onSelectThemeMode = {},
                        onResetLayout = {},
                        isEmbeddedInPager = true
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val pageBounds = composeTestRule.onNodeWithTag("embedded_widget_dashboard_page").assertIsDisplayed().getBoundsInRoot()
        val addBtnBounds = composeTestRule.onNodeWithTag("widget_add_button").assertIsDisplayed().getBoundsInRoot()
        assertTrue("EDIT WIDGETS button clipped right", addBtnBounds.right <= pageBounds.right + 1.dp)
        assertTrue("EDIT WIDGETS button touch height >= 47.5dp", addBtnBounds.bottom - addBtnBounds.top >= 47.5.dp)
    }
}
