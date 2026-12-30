package com.example

import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.os.ParcelUuid
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.wearables.WearableManagerScreen
import com.example.wearables.CompanionAppCatalog
import com.example.wearables.CompanionAppInfo
import com.example.wearables.WearableBondStatus
import com.example.wearables.WearableCategory
import com.example.wearables.WearableCompatibilityClassifier
import com.example.wearables.WearableCompatibilityLevel
import com.example.wearables.WearableDeviceInfo
import com.example.wearables.WearableEnvironmentState
import com.example.wearables.WearableManagerUiState
import com.example.wearables.WearableTransportType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
class WearableManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun classifier_detectsWearableMajorClassAndMatchesCompanion() {
        val result = WearableCompatibilityClassifier.classify(
            deviceName = "Galaxy Watch 6",
            majorDeviceClass = BluetoothClass.Device.Major.WEARABLE,
            deviceClass = BluetoothClass.Device.WEARABLE_WRIST_WATCH
        )
        assertTrue(result.isWearableCandidate)
        assertEquals(WearableCategory.SMARTWATCH, result.category)
        assertEquals(WearableCompatibilityLevel.LIMITED_COMPANION_REQUIRED, result.compatibilityLevel)
        assertEquals("com.samsung.android.app.watchmanager", result.matchedCompanionPackage)
        assertTrue(result.detectionBasis.contains("Major Class", ignoreCase = true))
    }

    @Test
    fun classifier_excludesPhoneAndCarAudioEvenWithWatchInName() {
        val phone = WearableCompatibilityClassifier.classify(
            deviceName = "My Watch Phone",
            majorDeviceClass = BluetoothClass.Device.Major.PHONE,
            deviceClass = BluetoothClass.Device.PHONE_SMART
        )
        val carAudio = WearableCompatibilityClassifier.classify(
            deviceName = "Watch Car Stereo",
            majorDeviceClass = BluetoothClass.Device.Major.AUDIO_VIDEO,
            deviceClass = BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO
        )
        assertFalse(phone.isWearableCandidate)
        assertFalse(carAudio.isWearableCandidate)
    }

    @Test
    fun classifier_flagsAppleWatchHonestlyAsUnavailable() {
        val result = WearableCompatibilityClassifier.classify(
            deviceName = "Apple Watch Series 9",
            majorDeviceClass = BluetoothClass.Device.Major.WEARABLE,
            deviceClass = BluetoothClass.Device.WEARABLE_WRIST_WATCH
        )
        assertTrue(result.isWearableCandidate)
        assertEquals(WearableCompatibilityLevel.UNAVAILABLE, result.compatibilityLevel)
        assertNull(result.matchedCompanionPackage)
        assertTrue(result.compatibilitySummary.contains("iPhone", ignoreCase = true))
    }

    @Test
    fun classifier_marksNameMatchesAsHeuristicAndSanitizesBattery() {
        val result = WearableCompatibilityClassifier.classify(
            deviceName = "Garmin Forerunner 265",
            majorDeviceClass = BluetoothClass.Device.Major.UNCATEGORIZED,
            deviceClass = null
        )
        assertTrue(result.isWearableCandidate)
        assertTrue(result.detectionBasis.contains("heuristic", ignoreCase = true))
        assertEquals("com.garmin.android.apps.connectmobile", result.matchedCompanionPackage)

        assertNull(WearableCompatibilityClassifier.sanitizeBatteryPercent(null))
        assertNull(WearableCompatibilityClassifier.sanitizeBatteryPercent(-1))
        assertNull(WearableCompatibilityClassifier.sanitizeBatteryPercent(101))
        assertEquals(0, WearableCompatibilityClassifier.sanitizeBatteryPercent(0))
        assertEquals(74, WearableCompatibilityClassifier.sanitizeBatteryPercent(74))
        assertEquals(100, WearableCompatibilityClassifier.sanitizeBatteryPercent(100))
    }

    @Test
    fun classifier_mapsStandardProfileUuidsAndTransportTypes() {
        val labels = WearableCompatibilityClassifier.mapProfileLabels(
            arrayOf(
                ParcelUuid(UUID.fromString("0000180F-0000-1000-8000-00805F9B34FB")),
                ParcelUuid(UUID.fromString("0000110B-0000-1000-8000-00805F9B34FB"))
            )
        )
        assertTrue(labels.contains("BLE Battery Service"))
        assertTrue(labels.contains("A2DP Audio Sink"))
        assertEquals(
            WearableTransportType.DUAL,
            WearableCompatibilityClassifier.describeTransportType(BluetoothDevice.DEVICE_TYPE_DUAL)
        )
    }

    @Test
    fun screen_displaysGracefulUnavailableStateAndHonestNotice() {
        var requestedPerms = false
        val state = WearableManagerUiState(
            environment = WearableEnvironmentState(
                isBluetoothSupported = true,
                isBluetoothEnabled = true,
                hasConnectPermission = false,
                hasScanPermission = false,
                hasNotificationAccess = false,
                notificationIntegrationEnabled = false
            ),
            companionApps = CompanionAppCatalog.entries
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    WearableManagerScreen(
                        uiState = state,
                        onBack = {},
                        onRefresh = {},
                        onRequestPermissions = { requestedPerms = true },
                        onToggleScan = {},
                        onSelectDevice = {},
                        onConnectWearable = {},
                        onDisconnectWearable = {},
                        onToggleNotificationIntegration = {},
                        onOpenBluetoothSettings = {},
                        onOpenNotificationSettings = {},
                        onLaunchCompanion = {},
                        onDismissMessage = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("wearable_manager_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("wearable_compatibility_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("wearable_unavailable_state_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Bluetooth Permission Needed").assertIsDisplayed()
        composeRule.onNodeWithTag("wearable_grant_permission_button").performScrollTo().performClick()
        assertTrue(requestedPerms)

        // Notification integration must remain disabled when Android Notification Access is absent
        composeRule.onNodeWithTag("wearable_notification_switch")
            .performScrollTo()
            .assertIsNotEnabled()
    }

    @Test
    fun screen_showsExposedAndUnexposedBattery_connectDisconnect_andCompanionShortcut() {
        var disconnectedAddr: String? = null
        var connectedAddr: String? = null
        var launchedPkg: String? = null
        var toggledNotif: Boolean? = null

        val watchWithBattery = WearableDeviceInfo(
            address = "AA:BB:CC:DD:EE:01",
            name = "Galaxy Watch 6",
            category = WearableCategory.SMARTWATCH,
            bondStatus = WearableBondStatus.BONDED,
            isConnected = true,
            batteryPercent = 74,
            bluetoothClassLabel = "Wearable • Wrist Watch",
            transportType = WearableTransportType.DUAL,
            supportedProfiles = listOf("Hands-Free (HFP)", "BLE Battery Service"),
            supportsConnectDisconnect = true,
            compatibilityLevel = WearableCompatibilityLevel.LIMITED_COMPANION_REQUIRED,
            compatibilitySummary = "Requires Galaxy Wearable for full sync.",
            detectionBasis = "Bluetooth Major Class: Wearable",
            matchedCompanionPackage = "com.samsung.android.app.watchmanager"
        )
        val bandWithoutBattery = WearableDeviceInfo(
            address = "AA:BB:CC:DD:EE:02",
            name = "Fitness Band Lite",
            category = WearableCategory.FITNESS_BAND,
            bondStatus = WearableBondStatus.BONDED,
            isConnected = false,
            batteryPercent = null,
            bluetoothClassLabel = "Uncategorized",
            transportType = WearableTransportType.LE,
            supportedProfiles = listOf("Hands-Free (HFP)"),
            supportsConnectDisconnect = true,
            compatibilityLevel = WearableCompatibilityLevel.LIMITED_COMPANION_REQUIRED,
            compatibilitySummary = "Proprietary phone app required.",
            detectionBasis = "Device name heuristic"
        )
        val companions = listOf(
            CompanionAppInfo(
                packageName = "com.samsung.android.app.watchmanager",
                defaultLabel = "Galaxy Wearable",
                resolvedLabel = "Galaxy Wearable",
                brandHint = "Samsung Galaxy Watch",
                purposeNote = "Samsung companion",
                isInstalled = true
            ),
            CompanionAppInfo(
                packageName = "com.garmin.android.apps.connectmobile",
                defaultLabel = "Garmin Connect",
                brandHint = "Garmin",
                purposeNote = "Garmin companion",
                isInstalled = false
            )
        )

        val state = WearableManagerUiState(
            environment = WearableEnvironmentState(
                isBluetoothSupported = true,
                isBluetoothEnabled = true,
                hasConnectPermission = true,
                hasScanPermission = true,
                hasNotificationAccess = true,
                notificationIntegrationEnabled = false
            ),
            pairedWearables = listOf(watchWithBattery, bandWithoutBattery),
            companionApps = companions,
            selectedDeviceAddress = watchWithBattery.address,
            nonWearablePairedCount = 2
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1024.dp, 600.dp)) {
                    WearableManagerScreen(
                        uiState = state,
                        onBack = {},
                        onRefresh = {},
                        onRequestPermissions = {},
                        onToggleScan = {},
                        onSelectDevice = {},
                        onConnectWearable = { connectedAddr = it },
                        onDisconnectWearable = { disconnectedAddr = it },
                        onToggleNotificationIntegration = { toggledNotif = it },
                        onOpenBluetoothSettings = {},
                        onOpenNotificationSettings = {},
                        onLaunchCompanion = { launchedPkg = it },
                        onDismissMessage = {}
                    )
                }
            }
        }

        // Exposed battery vs unexposed battery
        composeRule.onNodeWithText("Battery 74%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Battery: Not exposed").performScrollTo().assertIsDisplayed()

        // Disconnect & Connect actions
        composeRule.onNodeWithTag("wearable_disconnect_button_AA:BB:CC:DD:EE:01")
            .performScrollTo()
            .performClick()
        assertEquals("AA:BB:CC:DD:EE:01", disconnectedAddr)

        composeRule.onNodeWithTag("wearable_connect_button_AA:BB:CC:DD:EE:02")
            .performScrollTo()
            .performClick()
        assertEquals("AA:BB:CC:DD:EE:02", connectedAddr)

        // Notification integration is opt-in & enabled only when authorized
        composeRule.onNodeWithTag("wearable_notification_switch")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        assertEquals(true, toggledNotif)

        // Installed companion app launches cleanly
        composeRule.onNodeWithTag("wearable_launch_companion_com.samsung.android.app.watchmanager")
            .performScrollTo()
            .performClick()
        assertEquals("com.samsung.android.app.watchmanager", launchedPkg)

        // Uninstalled companion honestly shows Not installed
        composeRule.onNodeWithText("Not installed").performScrollTo().assertIsDisplayed()
    }
}
