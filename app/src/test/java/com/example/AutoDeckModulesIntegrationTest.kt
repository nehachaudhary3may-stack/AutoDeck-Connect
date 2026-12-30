package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.camera.VehicleCameraUiState
import com.example.data.VehicleProfile
import com.example.launcher.InstalledApp
import com.example.launcher.PersonalAppShortcut
import com.example.launcher.PersonalShortcutStorageCodec
import com.example.launcher.ShortcutIconKey
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.IndiaRegionCatalog
import com.example.maps.MaharashtraRegionSpec
import com.example.maps.OfflineMapStorageManager
import com.example.maps.OfflinePlaceResult
import com.example.maps.OfflinePlacesRepository
import com.example.maps.PlaceCategory
import com.example.media.MediaUiState
import com.example.notifications.NotificationCategoryPreferences
import com.example.notifications.NotificationPriority
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.NotificationStorageCodec
import com.example.notifications.SmartNotificationEngine
import com.example.notifications.SmartNotificationItem
import com.example.notifications.SmartNotificationUiState
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.drawer.AppDrawerScreen
import com.example.ui.maps.AutoDeckMapsScreen
import com.example.ui.notifications.SmartNotificationPanelOverlay
import com.example.ui.parking.ParkingCentreScreenContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.widgets.WidgetDashboardActions
import com.example.ui.widgets.WidgetDashboardDataSnapshot
import com.example.ui.widgets.WidgetDashboardScreen
import com.example.voice.CretaWakeWordMatcher
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceParseResult
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WeatherWidgetRepository
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
import com.example.widgets.WidgetWeatherSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDeckModulesIntegrationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystem = SystemStatusState(
        formattedTime = "09:42",
        formattedDate = "Fri, 18/12",
        isWifiConnected = true,
        wifiSsid = "CretaHotspot",
        isWifiEnabled = true,
        isBluetoothEnabled = true,
        isBluetoothConnected = true,
        isPhoneConnected = true,
        isBatteryPresent = true,
        batteryPercent = 82,
        isBatteryCharging = false
    )

    // --- PROMPT 12: Parking Centre ---

    @Test
    fun parkingCentre_displaysHonestUnavailableCameraAndNoDistanceSensorDisclaimer() {
        var driveModeClicks = 0
        var vehicleCareClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ParkingCentreScreenContent(
                        systemStatus = sampleSystem,
                        volumeState = VolumeUiState(volumePercent = 60, isMuted = false),
                        cameraState = VehicleCameraUiState(
                            hasCameraPermission = true,
                            availableCameras = emptyList()
                        ),
                        onBack = {},
                        onTogglePreview = {},
                        onSwitchCamera = {},
                        onToggleVisualGuides = {},
                        onToggleMirror = {},
                        onRequestCameraPermission = {},
                        onToggleMute = {},
                        onOpenDriveMode = { driveModeClicks++ },
                        onOpenVehicleCare = { vehicleCareClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_centre_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_camera_unavailable_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_mcu_disclaimer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_shortcut_drive_mode").performClick()
        composeTestRule.onNodeWithTag("parking_shortcut_vehicle_care").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, driveModeClicks)
        assertEquals(1, vehicleCareClicks)
    }

    // --- PROMPT 13: Creta Voice Assistant (New Commands & Installed App Grammar) ---

    @Test
    fun cretaVoiceAssistant_parsesVehicleCareConnectivityWidgetsAndDynamicApps() {
        val commands = listOf(
            "Creta open vehicle care" to VoiceCommand.OpenVehicleCare,
            "check document expiry" to VoiceCommand.CheckDocumentExpiry,
            "open connectivity settings" to VoiceCommand.OpenConnectivity,
            "read vehicle reminders" to VoiceCommand.ReadVehicleReminders,
            "open parking centre" to VoiceCommand.OpenParkingCentre,
            "open widget dashboard" to VoiceCommand.OpenWidgetDashboard
        )
        commands.forEach { (phrase, expected) ->
            val parsed = VoiceCommandParser.parse(listOf(phrase), floatArrayOf(0.95f))
            assertTrue("Expected match for '$phrase'", parsed is VoiceParseResult.Matched)
            assertEquals(expected, (parsed as VoiceParseResult.Matched).command)
        }

        val dynamicApp = VoiceCommandParser.parse(listOf("open telegram"), floatArrayOf(0.95f))
        assertTrue(dynamicApp is VoiceParseResult.Matched)
        assertEquals(VoiceCommand.OpenAppByName("telegram"), (dynamicApp as VoiceParseResult.Matched).command)

        val grammar = CretaWakeWordMatcher.buildCommandGrammarJson(
            extraCommandPhrases = listOf("open telegram", "launch vlc")
        )
        assertTrue(grammar.contains("\"open vehicle care\""))
        assertTrue(grammar.contains("\"open connectivity settings\""))
        assertTrue(grammar.contains("\"open telegram\""))
        assertTrue(grammar.contains("\"launch vlc\""))
    }

    // --- PROMPT 14: Smart Notification Centre ---

    @Test
    fun smartNotificationEngine_synthesizesDeduplicatesFiltersCategoriesAndRecordsHistory() {
        val vehicleProfile = VehicleProfile(
            pucExpiryDate = "2020-01-01", // expired -> HIGH priority document alert
            insuranceExpiryDate = "2099-12-31"
        )
        val internal = SmartNotificationEngine.buildInternalAlerts(
            selfPackageName = "com.example",
            vehicleProfile = vehicleProfile,
            systemStatus = sampleSystem,
            mediaState = MediaUiState(
                isActiveSession = true,
                trackTitle = "Highway Cruising",
                artistName = "AutoDeck Band",
                isPlaying = true
            ),
            usbStorageCount = 1,
            nowMs = 1_750_000_000_000L
        )
        assertTrue(internal.any { it.sourceCategory == NotificationSourceCategory.DOCUMENT })
        assertTrue(internal.any { it.sourceCategory == NotificationSourceCategory.CONNECTIVITY })
        assertTrue(internal.any { it.sourceCategory == NotificationSourceCategory.MUSIC })

        val dupDevice = SmartNotificationItem(
            key = "ext_1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "Message",
            text = "Arriving in 5m",
            postTimeMs = 1_750_000_000_500L,
            isClearable = true,
            isOngoing = false
        )
        val merged = SmartNotificationEngine.mergeAndDeduplicate(
            internalAlerts = internal,
            deviceNotifications = listOf(dupDevice, dupDevice.copy(key = "ext_2")),
            dismissedDedupKeys = emptySet(),
            selfPackageName = "com.example",
            allowAllApps = true,
            allowedPackages = emptySet(),
            categoryPreferences = NotificationCategoryPreferences(showMusicAlerts = false)
        )
        assertFalse("Disabled MUSIC category should be filtered out", merged.any { it.sourceCategory == NotificationSourceCategory.MUSIC })
        assertEquals(1, merged.count { it.packageName == "com.whatsapp" })
        assertEquals(NotificationPriority.HIGH, merged.first().priority)

        val history = SmartNotificationEngine.recordToHistory(emptyList(), merged)
        assertTrue(history.isNotEmpty())
        val roundTrip = NotificationStorageCodec.decodeHistory(NotificationStorageCodec.encodeHistory(history))
        assertEquals(history.size, roundTrip.size)
        assertEquals(history.first().dedupKey, roundTrip.first().dedupKey)
    }

    @Test
    fun smartNotificationOverlay_switchesBetweenActivePriorityHistoryAndPreferencesTabs() {
        var toggledCat: NotificationSourceCategory? = null
        var clearedHistory = 0

        val activeNotif = SmartNotificationItem(
            key = "n1",
            packageName = "com.example",
            appName = "Vehicle Care",
            title = "PUC Expiry",
            text = "Your PUC certificate has expired.",
            postTimeMs = 1_750_000_000_000L,
            isClearable = true,
            isOngoing = false,
            sourceCategory = NotificationSourceCategory.DOCUMENT,
            priority = NotificationPriority.HIGH,
            isInternalAutoDeck = true
        )
        val history = SmartNotificationEngine.recordToHistory(emptyList(), listOf(activeNotif))

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    SmartNotificationPanelOverlay(
                        visible = true,
                        state = SmartNotificationUiState(
                            hasNotificationAccess = true,
                            visibleNotifications = listOf(activeNotif),
                            history = history
                        ),
                        installedApps = emptyList(),
                        onDismiss = {},
                        onClearOne = {},
                        onClearAll = {},
                        onToggleHideSensitive = {},
                        onUpdateAppFilter = { _, _ -> },
                        onOpenNotificationAccessSettings = {},
                        systemStatus = sampleSystem,
                        brightnessState = BrightnessUiState(),
                        volumeState = VolumeUiState(),
                        usbStorageCount = 0,
                        mediaState = MediaUiState(),
                        onToggleWifiClick = {},
                        onOpenBluetoothSettingsClick = {},
                        onOpenHotspotSettingsClick = {},
                        onToggleVolumeMute = {},
                        onMediaPlayPause = {},
                        onToggleCategoryEnabled = { cat, _ -> toggledCat = cat },
                        onClearHistory = { clearedHistory++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notification_tab_active").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_tab_priority").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PUC Expiry").assertIsDisplayed()

        composeTestRule.onNodeWithTag("notification_tab_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notification_clear_history_button").performClick()
        assertEquals(1, clearedHistory)

        composeTestRule.onNodeWithTag("notification_tab_prefs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notif_pref_cat_document").performClick()
        assertEquals(NotificationSourceCategory.DOCUMENT, toggledCat)
    }

    // --- PROMPT 15: Personal Shortcuts & App Management ---

    @Test
    fun personalShortcuts_codecRoundTripsAndDrawerShowsCustomNameFrequentAppsAndSettings() {
        val shortcuts = listOf(
            PersonalAppShortcut("com.spotify.music", "Drive Beats", ShortcutIconKey.MUSIC),
            PersonalAppShortcut("com.google.android.apps.maps", "Creta Nav", ShortcutIconKey.NAVIGATION)
        )
        val decoded = PersonalShortcutStorageCodec.decodeShortcuts(
            PersonalShortcutStorageCodec.encodeShortcuts(shortcuts)
        )
        assertEquals(shortcuts, decoded)

        val counts = mapOf("com.demo.app1" to 12, "com.demo.app2" to 4)
        assertEquals(
            counts,
            PersonalShortcutStorageCodec.decodeLaunchCounts(PersonalShortcutStorageCodec.encodeLaunchCounts(counts))
        )

        val apps = listOf(
            InstalledApp("com.demo.app1", "com.demo.app1.Main", "Original Music", null),
            InstalledApp("com.demo.app2", "com.demo.app2.Main", "Radio App", null)
        )
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AppDrawerScreen(
                        systemStatus = sampleSystem,
                        installedApps = apps,
                        isLoadingApps = false,
                        onBackToHome = {},
                        onAppClick = {},
                        onAndroidSettingsClick = {},
                        onAutoDeckSettingsClick = {},
                        favoriteAppPackages = listOf("com.demo.app1"),
                        recentAppPackages = listOf("com.demo.app2"),
                        hiddenAppPackages = emptySet(),
                        onToggleFavorite = {},
                        onMoveFavorite = { _, _ -> },
                        onToggleHidden = {},
                        onOpenDriveMode = {},
                        personalShortcuts = listOf(
                            PersonalAppShortcut("com.demo.app1", "Creta Tunes", ShortcutIconKey.MUSIC)
                        ),
                        appLaunchCounts = counts
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drawer_frequent_strip").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Creta Tunes")[0].assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_android_settings_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_autodeck_settings_button").performScrollTo().assertIsDisplayed()
    }

    // --- PROMPT 16: AutoDeck Widget Dashboard ---

    @Test
    fun widgetModels_supportAll21WidgetsStorageCodecAndWeatherOfflineFallback() {
        assertEquals(21, AutoDeckWidgetType.entries.size)

        val placements = AutoDeckWidgetType.entries.mapIndexed { idx, type ->
            DashboardWidgetPlacement("id_$idx", type, type.defaultSpan)
        }
        val decoded = WidgetStorageCodec.decodeLayout(WidgetStorageCodec.encodeLayout(placements))
        assertEquals(placements, decoded)

        assertEquals("Clear Sky", WeatherWidgetRepository.mapWmoWeatherCode(0))
        assertEquals("Thunderstorm", WeatherWidgetRepository.mapWmoWeatherCode(95))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val weatherRepo = WeatherWidgetRepository(context)
        val offline = weatherRepo.readCachedSnapshot(isOnline = false, hasLocationPermission = false)
        assertFalse(offline.isOnline)
        assertNull(offline.temperatureC)
        assertTrue(offline.statusDetail.contains("Offline"))
    }

    @Test
    fun widgetDashboardScreen_rendersWidgetsAndTogglesThemeAndEditMode() {
        var selectedTheme: WidgetThemeMode? = null
        var cycledId: String? = null
        var savedLayout: List<DashboardWidgetPlacement>? = null

        composeTestRule.setContent {
            var currentTheme by remember { mutableStateOf(WidgetThemeMode.BEIGE) }
            val placements = listOf(
                DashboardWidgetPlacement("w1", AutoDeckWidgetType.VEHICLE_INFO, WidgetSpanSize.WIDE_2X1),
                DashboardWidgetPlacement("w2", AutoDeckWidgetType.WEATHER, WidgetSpanSize.WIDE_2X1),
                DashboardWidgetPlacement("w3", AutoDeckWidgetType.PUC_STATUS, WidgetSpanSize.COMPACT_1X1)
            )
            Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                WidgetDashboardScreen(
                    placements = placements,
                    themeMode = currentTheme,
                    data = WidgetDashboardDataSnapshot(
                        systemStatus = sampleSystem,
                        weather = WidgetWeatherSnapshot(
                            isOnline = false,
                            hasFix = true,
                            locationLabel = "Pune, MH",
                            temperatureC = 29.5,
                            conditionLabel = "Clear Sky",
                            isCachedOffline = true,
                            statusDetail = "Offline • Last updated 09:00, 18 Dec"
                        )
                    ),
                    actions = WidgetDashboardActions(),
                    onBack = {},
                    onAddWidget = {},
                    onRemoveWidget = {},
                    onMoveWidget = { _, _ -> },
                    onCycleWidgetSize = { cycledId = it },
                    onSaveLayout = { savedLayout = it },
                    onSelectThemeMode = {
                        currentTheme = it
                        selectedTheme = it
                    },
                    onResetLayout = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_dashboard_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("29°C • Clear Sky").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_theme_dark").performClick()
        assertEquals(WidgetThemeMode.DARK, selectedTheme)

        composeTestRule.onNodeWithTag("widget_edit_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_resize_w1").performClick()
        assertNull(savedLayout)
        composeTestRule.onNodeWithTag("widget_save_layout_button").performClick()
        composeTestRule.waitForIdle()
        val committed = requireNotNull(savedLayout)
        assertEquals(WidgetSpanSize.WIDE_2X1.next(), committed.first { it.id == "w1" }.spanSize)
        assertNull(cycledId)
    }

    // --- PROMPT 17: AutoDeck Maps Recent Destinations & Whole-India Catalog ---

    @Test
    fun mapsRepository_persistsAndClearsRecentDestinationsAndExposesIndiaCatalog() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = OfflineMapStorageManager(context)
        val placesRepo = OfflinePlacesRepository(storage)
        placesRepo.clearRecentDestinations()

        val pune = OfflinePlaceResult(
            id = "recent_pune_1",
            name = "Shivajinagar Pune",
            category = PlaceCategory.CITY_TOWN,
            categoryLabel = PlaceCategory.CITY_TOWN.displayLabel,
            addressLine = "JM Road",
            cityOrTown = "Pune",
            district = "Pune",
            state = "Maharashtra",
            latitude = 18.5308,
            longitude = 73.8475
        )
        placesRepo.recordRecentDestination(pune)
        val recents = placesRepo.listRecentDestinations(18.52, 73.85)
        assertEquals(1, recents.size)
        assertEquals("Shivajinagar Pune", recents.first().name)

        placesRepo.clearRecentDestinations()
        assertTrue(placesRepo.listRecentDestinations().isEmpty())

        assertTrue(IndiaRegionCatalog.ENTRIES.any { it.packageId == MaharashtraRegionSpec.PACKAGE_ID })
        assertTrue("Expected multi-state India catalog", IndiaRegionCatalog.ENTRIES.size >= 5)
    }

    @Test
    fun mapsScreen_showsRecentDestinationsInSavedPanelAndDispatchesClear() {
        var clearRecentsClicks = 0
        val recent = OfflinePlaceResult(
            id = "r_mum_1",
            name = "Gateway of India",
            category = PlaceCategory.OTHER_POI,
            categoryLabel = PlaceCategory.OTHER_POI.displayLabel,
            addressLine = "Apollo Bandar",
            cityOrTown = "Mumbai",
            district = "Mumbai",
            state = "Maharashtra",
            latitude = 18.9220,
            longitude = 72.8347
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AutoDeckMapsScreen(
                        uiState = AutoDeckMapsUiState(recentDestinations = listOf(recent)),
                        externalMapsAppLabel = null,
                        onBack = {},
                        onMapMovedManually = { _, _, _, _ -> },
                        onSearchQueryChange = {},
                        onSelectCategory = {},
                        onSelectDestination = {},
                        onToggleSavePlace = {},
                        onSelectRouteOption = {},
                        onStartNavigation = {},
                        onStopNavigation = {},
                        onRecenterGps = {},
                        onZoomIn = {},
                        onZoomOut = {},
                        onToggle3dPerspective = {},
                        onToggleHeadingUp = {},
                        onToggleVoiceMuted = {},
                        onSetThemeMode = {},
                        onRequestLocationPermission = {},
                        onOpenLocationSettings = {},
                        onOpenExternalMapsApp = {},
                        onRefreshEnvironment = {},
                        onImportUsbZipClick = {},
                        onImportUsbFolderClick = {},
                        onStartDownload = { _, _ -> },
                        onCancelInstallOrDownload = {},
                        onClearResumeState = {},
                        onDismissOutcome = {},
                        onActivatePackage = {},
                        onDeletePackage = {},
                        onClearRecentDestinations = { clearRecentsClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("maps_saved_places_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("maps_recent_destinations_section").assertIsDisplayed()
        composeTestRule.onNodeWithText("Gateway of India").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maps_clear_recents_button").performClick()
        assertEquals(1, clearRecentsClicks)
    }
}
