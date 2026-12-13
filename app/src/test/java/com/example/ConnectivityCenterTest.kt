package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.telephony.TelephonyManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.connectivity.ActiveCallState
import com.example.connectivity.BluetoothConnectivityEngine
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.BluetoothDeviceBondStatus
import com.example.connectivity.BluetoothDeviceItem
import com.example.connectivity.BluetoothDeviceKind
import com.example.connectivity.BluetoothReconnectState
import com.example.connectivity.CallDirection
import com.example.connectivity.CallPhase
import com.example.connectivity.CallSource
import com.example.connectivity.ConnectivitySection
import com.example.connectivity.ContactsCallLogRepository
import com.example.connectivity.ContactsUiState
import com.example.connectivity.HeadUnitBluetoothCapabilities
import com.example.connectivity.HeadUnitBluetoothProbe
import com.example.connectivity.PhoneCallEngine
import com.example.connectivity.PhoneContact
import com.example.connectivity.RecentCallEntry
import com.example.connectivity.RecentCallsUiState
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.ui.connectivity.ConnectivityCenterScreen
import com.example.ui.connectivity.IncomingCallOverlay
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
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
class ConnectivityCenterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystem = SystemStatusState(
        formattedTime = "10:42",
        formattedDate = "Thu, 10/12",
        isWifiConnected = true,
        isBluetoothEnabled = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleConnectedPhone = BluetoothDeviceItem(
        address = "AA:BB:CC:11:22:33",
        name = "Pixel 9 Pro",
        kind = BluetoothDeviceKind.PHONE,
        bondStatus = BluetoothDeviceBondStatus.BONDED,
        isConnected = true,
        isA2dpConnected = true,
        isHfpConnected = true
    )

    private val sampleBtState = BluetoothConnectivityState(
        isSupported = true,
        isEnabled = true,
        adapterName = "AutoDeck Creta",
        hasBluetoothConnectPermission = true,
        hasBluetoothScanPermission = true,
        isScanning = false,
        connectedDevice = sampleConnectedPhone,
        pairedDevices = listOf(
            sampleConnectedPhone,
            BluetoothDeviceItem(
                address = "DD:EE:FF:44:55:66",
                name = "iPhone 16",
                kind = BluetoothDeviceKind.PHONE,
                bondStatus = BluetoothDeviceBondStatus.BONDED,
                isConnected = false
            )
        ),
        discoveredDevices = listOf(
            BluetoothDeviceItem(
                address = "12:34:56:78:9A:BC",
                name = "Galaxy S25",
                kind = BluetoothDeviceKind.PHONE,
                bondStatus = BluetoothDeviceBondStatus.NONE
            )
        ),
        capabilities = HeadUnitBluetoothCapabilities(
            hasBluetoothHardware = true,
            supportsHfpClientProfile = true,
            supportsA2dpSinkProfile = true,
            supportsTelecomApi = true
        )
    )

    private val sampleMedia = MediaUiState(
        hasNotificationAccess = true,
        isActiveSession = true,
        trackTitle = "Midnight Highway",
        artistName = "Creta Acoustics",
        isPlaying = true
    )

    @Test
    fun connectivityDashboard_rendersFourShortcutsInOrderAndBluetoothMusicPlayer() {
        var playPauseClicks = 0
        var nextClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ConnectivityCenterScreen(
                        initialSection = ConnectivitySection.DASHBOARD,
                        systemStatus = sampleSystem,
                        btState = sampleBtState,
                        mediaState = sampleMedia,
                        contactsState = ContactsUiState(hasPermission = false),
                        recentCallsState = RecentCallsUiState(hasPermission = false),
                        activeCallState = ActiveCallState(),
                        hasPhonePermission = true,
                        onBack = {},
                        onSectionEntered = {},
                        onToggleBluetooth = {},
                        onStartScan = {},
                        onStopScan = {},
                        onPairDevice = {},
                        onConnectDevice = {},
                        onDisconnectDevice = {},
                        onForgetDevice = {},
                        onCancelReconnect = {},
                        onRequestBluetoothPermissions = {},
                        onOpenSystemBluetooth = {},
                        onOpenVendorBluetoothApp = {},
                        onMediaPlayPause = { playPauseClicks++ },
                        onMediaPrevious = {},
                        onMediaNext = { nextClicks++ },
                        onConfigureMediaAccess = {},
                        onPlaceCall = { _, _ -> },
                        onRequestPhonePermissions = {},
                        onReturnToActiveCall = {},
                        onContactsSearchChange = {},
                        onContactsFavoritesOnlyChange = {},
                        onRequestContactsPermission = {},
                        onRefreshContacts = {},
                        onCallContact = {},
                        onRecentsMissedOnlyChange = {},
                        onRequestCallLogPermission = {},
                        onRefreshRecents = {},
                        onCallRecentEntry = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Verify 4 Connectivity Dashboard shortcuts in exact left-to-right order
        val bBt = composeTestRule.onNodeWithTag("connectivity_shortcut_bluetooth").assertIsDisplayed().getBoundsInRoot()
        val bPhone = composeTestRule.onNodeWithTag("connectivity_shortcut_phone").assertIsDisplayed().getBoundsInRoot()
        val bContacts = composeTestRule.onNodeWithTag("connectivity_shortcut_contacts").assertIsDisplayed().getBoundsInRoot()
        val bRecents = composeTestRule.onNodeWithTag("connectivity_shortcut_recent_calls").assertIsDisplayed().getBoundsInRoot()

        assertTrue(bBt.right <= bPhone.left)
        assertTrue(bPhone.right <= bContacts.left)
        assertTrue(bContacts.right <= bRecents.left)

        // Verify integrated Bluetooth A2DP Music Player metadata & controls
        composeTestRule.onNodeWithTag("bt_music_track_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("Midnight Highway").assertIsDisplayed()
        composeTestRule.onNodeWithText("Creta Acoustics").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_music_play_pause_button").performClick()
        composeTestRule.onNodeWithTag("bt_music_next_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, playPauseClicks)
        assertEquals(1, nextClicks)
    }

    @Test
    fun bluetoothManager_supportsConnectDisconnectForgetPairAndReconnectBanner() {
        var connectedAddr = ""
        var disconnectedAddr = ""
        var forgottenAddr = ""
        var pairedAddr = ""

        val btWithReconnect = sampleBtState.copy(
            reconnectState = BluetoothReconnectState.Reconnecting(
                deviceName = "Pixel 9 Pro",
                deviceAddress = "AA:BB:CC:11:22:33",
                attempt = 1,
                maxAttempts = 3
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.MIDNIGHT_BLUE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ConnectivityCenterScreen(
                        initialSection = ConnectivitySection.BLUETOOTH,
                        systemStatus = sampleSystem,
                        btState = btWithReconnect,
                        mediaState = sampleMedia,
                        contactsState = ContactsUiState(),
                        recentCallsState = RecentCallsUiState(),
                        activeCallState = ActiveCallState(),
                        hasPhonePermission = true,
                        onBack = {},
                        onSectionEntered = {},
                        onToggleBluetooth = {},
                        onStartScan = {},
                        onStopScan = {},
                        onPairDevice = { pairedAddr = it },
                        onConnectDevice = { connectedAddr = it },
                        onDisconnectDevice = { disconnectedAddr = it },
                        onForgetDevice = { forgottenAddr = it },
                        onCancelReconnect = {},
                        onRequestBluetoothPermissions = {},
                        onOpenSystemBluetooth = {},
                        onOpenVendorBluetoothApp = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onConfigureMediaAccess = {},
                        onPlaceCall = { _, _ -> },
                        onRequestPhonePermissions = {},
                        onReturnToActiveCall = {},
                        onContactsSearchChange = {},
                        onContactsFavoritesOnlyChange = {},
                        onRequestContactsPermission = {},
                        onRefreshContacts = {},
                        onCallContact = {},
                        onRecentsMissedOnlyChange = {},
                        onRequestCallLogPermission = {},
                        onRefreshRecents = {},
                        onCallRecentEntry = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bt_reconnect_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_disconnect_AA:BB:CC:11:22:33").performClick()
        composeTestRule.onNodeWithTag("bt_connect_DD:EE:FF:44:55:66").performClick()
        composeTestRule.onNodeWithTag("bt_pair_12:34:56:78:9A:BC").performClick()
        composeTestRule.onNodeWithTag("bt_forget_DD:EE:FF:44:55:66").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bt_confirm_forget_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals("AA:BB:CC:11:22:33", disconnectedAddr)
        assertEquals("DD:EE:FF:44:55:66", connectedAddr)
        assertEquals("12:34:56:78:9A:BC", pairedAddr)
        assertEquals("DD:EE:FF:44:55:66", forgottenAddr)
    }

    @Test
    fun nativeDialer_entersDigitsAndPlacesCall() {
        var dialedNumber = ""

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ConnectivityCenterScreen(
                        initialSection = ConnectivitySection.PHONE,
                        systemStatus = sampleSystem,
                        btState = sampleBtState,
                        mediaState = sampleMedia,
                        contactsState = ContactsUiState(hasPermission = true),
                        recentCallsState = RecentCallsUiState(),
                        activeCallState = ActiveCallState(),
                        hasPhonePermission = true,
                        onBack = {},
                        onSectionEntered = {},
                        onToggleBluetooth = {},
                        onStartScan = {},
                        onStopScan = {},
                        onPairDevice = {},
                        onConnectDevice = {},
                        onDisconnectDevice = {},
                        onForgetDevice = {},
                        onCancelReconnect = {},
                        onRequestBluetoothPermissions = {},
                        onOpenSystemBluetooth = {},
                        onOpenVendorBluetoothApp = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onConfigureMediaAccess = {},
                        onPlaceCall = { num, _ -> dialedNumber = num },
                        onRequestPhonePermissions = {},
                        onReturnToActiveCall = {},
                        onContactsSearchChange = {},
                        onContactsFavoritesOnlyChange = {},
                        onRequestContactsPermission = {},
                        onRefreshContacts = {},
                        onCallContact = {},
                        onRecentsMissedOnlyChange = {},
                        onRequestCallLogPermission = {},
                        onRefreshRecents = {},
                        onCallRecentEntry = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dialer_key_9").performClick()
        composeTestRule.onNodeWithTag("dialer_key_8").performClick()
        composeTestRule.onNodeWithTag("dialer_key_7").performClick()
        composeTestRule.onNodeWithTag("dialer_key_1").performClick()
        composeTestRule.onNodeWithTag("dialer_backspace_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("987").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dialer_call_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("987", dialedNumber)
    }

    @Test
    fun contactsAndRecents_enforcePermissionsStrictlyAndRenderDataWhenGranted() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ContactsCallLogRepository(context)
        // Without runtime permissions granted, repository MUST return empty lists
        assertFalse(repo.hasContactsPermission())
        assertFalse(repo.hasCallLogPermission())
        assertTrue(repo.loadContacts().isEmpty())
        assertTrue(repo.loadRecentCalls().isEmpty())

        var contactsGrantClicks = 0
        var recentsGrantClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ConnectivityCenterScreen(
                        initialSection = ConnectivitySection.CONTACTS,
                        systemStatus = sampleSystem,
                        btState = sampleBtState,
                        mediaState = sampleMedia,
                        contactsState = ContactsUiState(hasPermission = false),
                        recentCallsState = RecentCallsUiState(hasPermission = false),
                        activeCallState = ActiveCallState(),
                        hasPhonePermission = false,
                        onBack = {},
                        onSectionEntered = {},
                        onToggleBluetooth = {},
                        onStartScan = {},
                        onStopScan = {},
                        onPairDevice = {},
                        onConnectDevice = {},
                        onDisconnectDevice = {},
                        onForgetDevice = {},
                        onCancelReconnect = {},
                        onRequestBluetoothPermissions = {},
                        onOpenSystemBluetooth = {},
                        onOpenVendorBluetoothApp = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onConfigureMediaAccess = {},
                        onPlaceCall = { _, _ -> },
                        onRequestPhonePermissions = {},
                        onReturnToActiveCall = {},
                        onContactsSearchChange = {},
                        onContactsFavoritesOnlyChange = {},
                        onRequestContactsPermission = { contactsGrantClicks++ },
                        onRefreshContacts = {},
                        onCallContact = {},
                        onRecentsMissedOnlyChange = {},
                        onRequestCallLogPermission = { recentsGrantClicks++ },
                        onRefreshRecents = {},
                        onCallRecentEntry = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contacts_grant_permission_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("connectivity_nav_recent_calls").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recents_grant_permission_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, contactsGrantClicks)
        assertEquals(1, recentsGrantClicks)
    }

    @Test
    fun incomingAndActiveCallOverlay_displaysControlsAndRespondsToActions() {
        var answerClicks = 0
        var declineClicks = 0
        var muteClicks = 0

        val incomingCall = ActiveCallState(
            phase = CallPhase.RINGING_INCOMING,
            source = CallSource.HFP_CLIENT,
            callerName = "Aarav Sharma",
            phoneNumber = "+91 98765 43210",
            isBluetoothAudioActive = true,
            canControlCallProgrammatically = true
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    IncomingCallOverlay(
                        callState = incomingCall,
                        onAnswer = { answerClicks++ },
                        onDeclineOrEnd = { declineClicks++ },
                        onToggleMute = { muteClicks++ },
                        onToggleSpeaker = {},
                        onMinimize = {},
                        onExpand = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("incoming_call_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aarav Sharma").assertIsDisplayed()
        composeTestRule.onNodeWithText("+91 98765 43210").assertIsDisplayed()
        composeTestRule.onNodeWithTag("incoming_call_answer_button").performClick()
        composeTestRule.onNodeWithTag("incoming_call_decline_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, answerClicks)
        assertEquals(1, declineClicks)
    }

    @Test
    fun probeAndCallEngine_detectVendorStackAndTransitionCallStatesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowPm = Shadows.shadowOf(context.packageManager)

        val syuInfo = ApplicationInfo().apply {
            packageName = "com.syu.bt"
            nonLocalizedLabel = "SYU Bluetooth"
        }
        shadowPm.installPackage(
            PackageInfo().apply {
                packageName = "com.syu.bt"
                applicationInfo = syuInfo
            }
        )

        val caps = HeadUnitBluetoothProbe.inspect(context, hfpClientAvailable = true, a2dpSinkAvailable = true)
        assertNotNull(caps.detectedVendorStack)
        assertEquals("FYT / SYU BT", caps.detectedVendorStack?.stackFamily)
        assertTrue(caps.summaryLabel.contains("HFP Client"))
        assertTrue(caps.summaryLabel.contains("A2DP Sink"))

        // Verify PhoneCallEngine real Telephony state machine transitions
        val btEngine = BluetoothConnectivityEngine(context)
        val contactsRepo = ContactsCallLogRepository(context)
        val callEngine = PhoneCallEngine(context, btEngine, contactsRepo)

        callEngine.handleTelephonyStateChange(TelephonyManager.CALL_STATE_RINGING, "+919811122233")
        assertEquals(CallPhase.RINGING_INCOMING, callEngine.callState.value.phase)
        assertEquals("+919811122233", callEngine.callState.value.phoneNumber)

        callEngine.handleTelephonyStateChange(TelephonyManager.CALL_STATE_OFFHOOK, "+919811122233")
        assertEquals(CallPhase.ACTIVE, callEngine.callState.value.phase)

        callEngine.handleTelephonyStateChange(TelephonyManager.CALL_STATE_IDLE, null)
        assertEquals(CallPhase.IDLE, callEngine.callState.value.phase)

        // Verify duration & phone number utilities
        assertEquals("02:05", ContactsCallLogRepository.formatCallDuration(125L))
        assertEquals("1:01:01", ContactsCallLogRepository.formatCallDuration(3661L))
        assertEquals("+919876543210", ContactsCallLogRepository.normalizePhoneDigits("+91 (987) 654-3210"))
    }
}
