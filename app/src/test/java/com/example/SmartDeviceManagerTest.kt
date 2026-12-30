package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.devices.DeviceConnectionEventType
import com.example.devices.DeviceConnectionHistoryEntry
import com.example.devices.DeviceConnectionHistoryStore
import com.example.devices.DeviceTransitionDetector
import com.example.devices.ManagedDeviceTransport
import com.example.devices.SmartDeviceSnapshot
import com.example.devices.SmartUsbDeviceInfo
import com.example.ui.devices.SmartDeviceManagerScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.usb.UsbStorageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class SmartDeviceManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun transitionDetectorRecordsOnlyRealConnectAndDisconnectEvents() {
        val phone = BluetoothDeviceItem(
            address = "AA:BB:CC:DD:EE:01",
            name = "Pixel 9",
            kind = BluetoothDeviceKind.PHONE,
            bondStatus = BluetoothDeviceBondStatus.BONDED,
            isConnected = true,
            isA2dpConnected = true,
            isHfpConnected = true
        )
        val usb = SmartUsbDeviceInfo(
            id = "usb_1",
            label = "SanDisk 64GB",
            isMounted = true,
            isLinked = true,
            isRawPeripheralOnly = false,
            detailText = "Removable USB",
            usbClassLabel = "Removable Storage",
            storageInfo = UsbStorageInfo(totalBytes = 64_000_000_000L, freeBytes = 32_000_000_000L, usedBytes = 32_000_000_000L)
        )

        val connectEvents = DeviceTransitionDetector.detectTransitions(
            previousBtAddress = null,
            previousBtName = null,
            currentBt = BluetoothConnectivityState(isSupported = true, isEnabled = true, hasBluetoothConnectPermission = true, connectedDevice = phone),
            previousUsbIds = emptySet(),
            previousUsbLabels = emptyMap(),
            currentUsb = listOf(usb),
            nowMs = 1_000L
        )
        assertEquals(2, connectEvents.size)
        assertTrue(connectEvents.any { it.transport == ManagedDeviceTransport.BLUETOOTH && it.eventType == DeviceConnectionEventType.CONNECTED })
        assertTrue(connectEvents.any { it.transport == ManagedDeviceTransport.USB && it.eventType == DeviceConnectionEventType.CONNECTED })

        val disconnectEvents = DeviceTransitionDetector.detectTransitions(
            previousBtAddress = phone.address,
            previousBtName = phone.displayName,
            currentBt = BluetoothConnectivityState(isSupported = true, isEnabled = true, hasBluetoothConnectPermission = true, connectedDevice = null),
            previousUsbIds = setOf(usb.id),
            previousUsbLabels = mapOf(usb.id to usb.label),
            currentUsb = emptyList(),
            nowMs = 2_000L
        )
        assertEquals(2, disconnectEvents.size)
        assertTrue(disconnectEvents.all { it.eventType == DeviceConnectionEventType.DISCONNECTED })
    }

    @Test
    fun historyStoreEncodesDecodesCapsAndHandlesCorruptJson() {
        assertTrue(DeviceConnectionHistoryStore.decode("{bad").isEmpty())
        assertTrue(DeviceConnectionHistoryStore.decode(null).isEmpty())

        val many = (1..50).map { i ->
            DeviceConnectionHistoryEntry(
                id = "e$i",
                deviceKey = "bt:$i",
                deviceName = "Device $i",
                transport = ManagedDeviceTransport.BLUETOOTH,
                eventType = DeviceConnectionEventType.CONNECTED,
                timestampMs = i.toLong()
            )
        }
        val decoded = DeviceConnectionHistoryStore.decode(DeviceConnectionHistoryStore.encode(many))
        assertEquals(40, decoded.size)

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = DeviceConnectionHistoryStore(context)
        store.clearAll()
        assertTrue(store.readHistory().isEmpty())

        val saved = store.appendEvents(listOf(many.first(), many.last()))
        assertEquals(2, saved.size)
        assertEquals("e50", saved.first().id)

        store.clearAll()
        assertTrue(store.readHistory().isEmpty())
    }

    @Test
    fun screenHandlesPermissionsDevicesDetailDialogHistoryAndCapabilities() {
        val phone = BluetoothDeviceItem(
            address = "11:22:33:44:55:66",
            name = "Creta Phone",
            kind = BluetoothDeviceKind.PHONE,
            bondStatus = BluetoothDeviceBondStatus.BONDED,
            isConnected = true,
            isA2dpConnected = true
        )
        val usb = SmartUsbDeviceInfo(
            id = "usb_disk",
            label = "USB Music",
            isMounted = true,
            isLinked = false,
            isRawPeripheralOnly = false,
            detailText = "Removable USB",
            usbClassLabel = "Removable Storage",
            storageInfo = UsbStorageInfo(totalBytes = 16L * 1024 * 1024 * 1024, freeBytes = 8L * 1024 * 1024 * 1024, usedBytes = 8L * 1024 * 1024 * 1024)
        )
        val historyEntry = DeviceConnectionHistoryEntry(
            id = "h1",
            deviceKey = "bt:${phone.address}",
            deviceName = phone.name,
            transport = ManagedDeviceTransport.BLUETOOTH,
            eventType = DeviceConnectionEventType.CONNECTED,
            timestampMs = 1_700_000_000_000L,
            detail = "A2DP"
        )

        var disconnectedAddr: String? = null
        var clearedHistory = false
        var openedConnectivity = false

        val snapshot = SmartDeviceSnapshot(
            bluetoothState = BluetoothConnectivityState(
                isSupported = true,
                isEnabled = true,
                hasBluetoothConnectPermission = true,
                connectedDevice = phone,
                pairedDevices = listOf(phone)
            ),
            usbDevices = listOf(usb),
            hasCameraHardware = true,
            externalCameraCount = 0,
            history = listOf(historyEntry),
            refreshedAtMs = 1_700_000_000_000L
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SmartDeviceManagerScreen(
                        snapshot = snapshot,
                        onRefresh = {},
                        onBack = {},
                        onOpenConnectivityCentre = { openedConnectivity = true },
                        onOpenUsbFileCentre = {},
                        onOpenParkingCentre = {},
                        onOpenSystemBluetoothSettings = {},
                        onOpenSystemWifiSettings = {},
                        onRequestBluetoothPermissions = {},
                        onToggleBluetooth = {},
                        onStartScan = {},
                        onStopScan = {},
                        onConnectBluetooth = {},
                        onDisconnectBluetooth = { disconnectedAddr = it },
                        onPairBluetooth = {},
                        onForgetBluetooth = {},
                        onClearHistory = { clearedHistory = true }
                    )
                }
            }
        }

        // Devices tab displays live BT & USB cards + Connectivity Centre shortcut
        composeRule.onNodeWithTag("device_manager_summary_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("device_manager_bt_${phone.address}").assertIsDisplayed()
        composeRule.onNodeWithTag("device_manager_usb_${usb.id}").assertIsDisplayed()

        composeRule.onNodeWithTag("device_manager_connectivity_button").performClick()
        assertTrue(openedConnectivity)

        composeRule.onNodeWithTag("device_manager_bt_disconnect_${phone.address}").performClick()
        assertEquals(phone.address, disconnectedAddr)

        // Open detail dialog for Bluetooth device
        composeRule.onNodeWithTag("device_manager_bt_${phone.address}").performClick()
        composeRule.onNodeWithTag("device_manager_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        // Switch to History tab and clear with confirmation
        composeRule.onNodeWithTag("device_manager_tab_history").performClick()
        composeRule.onNodeWithTag("device_manager_history_h1").assertIsDisplayed()
        composeRule.onNodeWithTag("device_manager_clear_history_button").performClick()
        composeRule.onNodeWithText("Clear").performClick()
        assertTrue(clearedHistory)

        // Switch to Capabilities & Limits tab
        composeRule.onNodeWithTag("device_manager_tab_limits").performClick()
        composeRule.onNodeWithTag("device_manager_capabilities_list").assertIsDisplayed()
    }

    @Test
    fun screenShowsPermissionAndUnavailableBannersHonestly() {
        var requestedPerm = false
        val snapshot = SmartDeviceSnapshot(
            bluetoothState = BluetoothConnectivityState(
                isSupported = true,
                isEnabled = false,
                hasBluetoothConnectPermission = false
            ),
            usbDevices = emptyList()
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SmartDeviceManagerScreen(
                        snapshot = snapshot,
                        onRefresh = {},
                        onBack = {},
                        onOpenConnectivityCentre = {},
                        onOpenUsbFileCentre = {},
                        onOpenParkingCentre = {},
                        onOpenSystemBluetoothSettings = {},
                        onOpenSystemWifiSettings = {},
                        onRequestBluetoothPermissions = { requestedPerm = true },
                        onToggleBluetooth = {},
                        onStartScan = {},
                        onStopScan = {},
                        onConnectBluetooth = {},
                        onDisconnectBluetooth = {},
                        onPairBluetooth = {},
                        onForgetBluetooth = {},
                        onClearHistory = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("device_manager_bt_permission_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("device_manager_usb_empty_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Grant Permission").performClick()
        assertTrue(requestedPerm)
    }
}
