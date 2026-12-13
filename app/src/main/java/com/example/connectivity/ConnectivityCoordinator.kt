package com.example.connectivity

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates Bluetooth Device Management, HFP/Telecom Phone Calling, Contacts, and Recent Calls
 * for AutoDeck's native Connectivity Center.
 */
class ConnectivityCoordinator(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val contactsRepository = ContactsCallLogRepository(context)

    private lateinit var phoneCallEngine: PhoneCallEngine

    val bluetoothEngine = BluetoothConnectivityEngine(
        context = context,
        onHfpClientCallUpdate = { event ->
            if (::phoneCallEngine.isInitialized) {
                phoneCallEngine.onHfpClientCallUpdate(event)
            }
        }
    )

    init {
        phoneCallEngine = PhoneCallEngine(
            context = context,
            bluetoothEngine = bluetoothEngine,
            contactsRepository = contactsRepository
        )
    }

    val bluetoothState: StateFlow<BluetoothConnectivityState> = bluetoothEngine.state
    val activeCallState: StateFlow<ActiveCallState> = phoneCallEngine.callState

    private val _contactsState = MutableStateFlow(
        ContactsUiState(hasPermission = contactsRepository.hasContactsPermission())
    )
    val contactsState: StateFlow<ContactsUiState> = _contactsState.asStateFlow()

    private val _recentCallsState = MutableStateFlow(
        RecentCallsUiState(hasPermission = contactsRepository.hasCallLogPermission())
    )
    val recentCallsState: StateFlow<RecentCallsUiState> = _recentCallsState.asStateFlow()

    private val _hasPhonePermission = MutableStateFlow(
        phoneCallEngine.hasCallPhonePermission() && phoneCallEngine.hasReadPhoneStatePermission()
    )
    val hasPhonePermission: StateFlow<Boolean> = _hasPhonePermission.asStateFlow()

    fun start() {
        bluetoothEngine.start()
        refreshPermissionsAndSnapshots()
        phoneCallEngine.startMonitoring()
    }

    fun stop() {
        phoneCallEngine.stopMonitoring()
        bluetoothEngine.stop()
    }

    fun tick() {
        phoneCallEngine.tickCallDuration()
    }

    fun refreshPermissionsAndSnapshots() {
        bluetoothEngine.refreshState()
        val hasPhone = phoneCallEngine.hasCallPhonePermission() && phoneCallEngine.hasReadPhoneStatePermission()
        _hasPhonePermission.value = hasPhone
        if (phoneCallEngine.hasReadPhoneStatePermission()) {
            phoneCallEngine.startMonitoring()
        }

        val hasContacts = contactsRepository.hasContactsPermission()
        if (_contactsState.value.hasPermission != hasContacts) {
            _contactsState.value = _contactsState.value.copy(
                hasPermission = hasContacts,
                contacts = if (hasContacts) _contactsState.value.contacts else emptyList()
            )
        }
        val hasCallLog = contactsRepository.hasCallLogPermission()
        if (_recentCallsState.value.hasPermission != hasCallLog) {
            _recentCallsState.value = _recentCallsState.value.copy(
                hasPermission = hasCallLog,
                entries = if (hasCallLog) _recentCallsState.value.entries else emptyList()
            )
        }
    }

    fun onSectionEntered(section: ConnectivitySection) {
        refreshPermissionsAndSnapshots()
        when (section) {
            ConnectivitySection.DASHBOARD -> {
                if (contactsRepository.hasContactsPermission() && _contactsState.value.contacts.isEmpty()) {
                    refreshContacts()
                }
                if (contactsRepository.hasCallLogPermission() && _recentCallsState.value.entries.isEmpty()) {
                    refreshRecentCalls()
                }
            }
            ConnectivitySection.BLUETOOTH -> {
                bluetoothEngine.refreshState()
            }
            ConnectivitySection.PHONE -> {
                if (contactsRepository.hasContactsPermission() && _contactsState.value.contacts.isEmpty()) {
                    refreshContacts()
                }
            }
            ConnectivitySection.CONTACTS -> {
                if (contactsRepository.hasContactsPermission()) {
                    refreshContacts()
                }
            }
            ConnectivitySection.RECENT_CALLS -> {
                if (contactsRepository.hasCallLogPermission()) {
                    refreshRecentCalls()
                }
            }
        }
    }

    fun refreshContacts() {
        val granted = contactsRepository.hasContactsPermission()
        if (!granted) {
            _contactsState.value = _contactsState.value.copy(
                hasPermission = false,
                isLoading = false,
                contacts = emptyList()
            )
            return
        }
        _contactsState.value = _contactsState.value.copy(hasPermission = true, isLoading = true)
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { contactsRepository.loadContacts() }
            _contactsState.value = _contactsState.value.copy(
                hasPermission = true,
                isLoading = false,
                contacts = loaded
            )
        }
    }

    fun refreshRecentCalls() {
        val granted = contactsRepository.hasCallLogPermission()
        if (!granted) {
            _recentCallsState.value = _recentCallsState.value.copy(
                hasPermission = false,
                isLoading = false,
                entries = emptyList()
            )
            return
        }
        _recentCallsState.value = _recentCallsState.value.copy(hasPermission = true, isLoading = true)
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { contactsRepository.loadRecentCalls() }
            _recentCallsState.value = _recentCallsState.value.copy(
                hasPermission = true,
                isLoading = false,
                entries = loaded
            )
        }
    }

    fun setContactsSearchQuery(query: String) {
        _contactsState.value = _contactsState.value.copy(searchQuery = query)
    }

    fun setContactsFavoritesOnly(favoritesOnly: Boolean) {
        _contactsState.value = _contactsState.value.copy(favoritesOnly = favoritesOnly)
    }

    fun setRecentsMissedOnly(missedOnly: Boolean) {
        _recentCallsState.value = _recentCallsState.value.copy(missedOnly = missedOnly)
    }

    fun requiredBluetoothPermissions(): List<String> = bluetoothEngine.requiredBluetoothPermissions()
    fun requiredPhonePermissions(): List<String> = phoneCallEngine.requiredPhonePermissions()

    fun toggleBluetooth(enable: Boolean): ConnectivityActionResult = bluetoothEngine.toggleBluetooth(enable)
    fun startScan(): ConnectivityActionResult = bluetoothEngine.startScan()
    fun stopScan() = bluetoothEngine.stopScan()
    fun pairDevice(address: String): ConnectivityActionResult = bluetoothEngine.pairDevice(address)
    fun connectDevice(address: String): ConnectivityActionResult = bluetoothEngine.connectDevice(address)
    fun disconnectDevice(address: String): ConnectivityActionResult = bluetoothEngine.disconnectDevice(address)
    fun forgetDevice(address: String): ConnectivityActionResult = bluetoothEngine.forgetDevice(address)
    fun cancelReconnect() = bluetoothEngine.cancelPendingReconnect()

    fun placeCall(number: String, displayName: String? = null): ConnectivityActionResult =
        phoneCallEngine.placeCall(number, displayName)

    fun answerIncomingCall(): ConnectivityActionResult = phoneCallEngine.answerIncomingCall()
    fun declineOrEndCall(): ConnectivityActionResult = phoneCallEngine.declineOrEndCall()
    fun toggleMicrophoneMute(): Boolean = phoneCallEngine.toggleMicrophoneMute()
    fun toggleSpeakerphone(): Boolean = phoneCallEngine.toggleSpeakerphone()
    fun setCallMinimized(minimized: Boolean) = phoneCallEngine.setMinimized(minimized)
}
