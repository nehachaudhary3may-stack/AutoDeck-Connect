package com.example.connectivity

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.reminders.SmartReminderCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real Android Bluetooth Device Manager supporting Android 9 (API 28) head units and modern
 * Android (API 31–36) runtime permission models.
 *
 * Manages:
 * - Paired devices & live connection state across HFP, HFP Client (profile 16), A2DP, and A2DP Sink (profile 11).
 * - Real device discovery (`startDiscovery` / `cancelDiscovery`) and bonding (`createBond` / `removeBond`).
 * - Programmatic profile connect/disconnect where permitted by the head unit OS, with transparent
 *   system/vendor handoff when Android restricts hidden profile methods.
 * - Connection loss detection and bounded automatic reconnection (never on manual disconnect).
 * - HFP Client hands-free call signaling hooks for Android 9 automotive head units.
 */
class BluetoothConnectivityEngine(
    private val context: Context,
    private val onHfpClientCallUpdate: ((HfpClientCallEvent) -> Unit)? = null
) {

    data class HfpClientCallEvent(
        val phase: CallPhase,
        val phoneNumber: String,
        val deviceAddress: String
    )

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = runCatching { bluetoothManager?.adapter }.getOrNull()

    private val mainHandler = Handler(Looper.getMainLooper())

    private var a2dpProxy: BluetoothProfile? = null
    private var headsetProxy: BluetoothProfile? = null
    private var a2dpSinkProxy: BluetoothProfile? = null
    private var hfpClientProxy: BluetoothProfile? = null

    private val aclConnectedAddresses = mutableSetOf<String>()
    private val a2dpConnectedAddresses = mutableSetOf<String>()
    private val hfpConnectedAddresses = mutableSetOf<String>()
    private val batteryLevels = mutableMapOf<String, Int>()
    private val discoveredMap = linkedMapOf<String, BluetoothDeviceItem>()

    private var lastConnectedAddress: String? = null
    private var lastConnectedName: String? = null
    private val manuallyDisconnectedAddresses = mutableSetOf<String>()
    private var reconnectAttempt = 0
    private var reconnectRunnable: Runnable? = null

    private var receiverRegistered = false
    private var isStarted = false

    private val _state = MutableStateFlow(BluetoothConnectivityState())
    val state: StateFlow<BluetoothConnectivityState> = _state.asStateFlow()

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy
                BluetoothProfile.HEADSET -> headsetProxy = proxy
                PROFILE_A2DP_SINK -> a2dpSinkProxy = proxy
                PROFILE_HEADSET_CLIENT -> hfpClientProxy = proxy
            }
            refreshState()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
                PROFILE_A2DP_SINK -> a2dpSinkProxy = null
                PROFILE_HEADSET_CLIENT -> hfpClientProxy = null
            }
            refreshState()
        }
    }

    private val btReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (btState == BluetoothAdapter.STATE_OFF || btState == BluetoothAdapter.STATE_TURNING_OFF) {
                        clearConnectedTracking()
                        cancelPendingReconnect()
                        discoveredMap.clear()
                    } else if (btState == BluetoothAdapter.STATE_ON) {
                        bindProfileProxies()
                    }
                    refreshState()
                }

                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _state.value = _state.value.copy(isScanning = true, statusNotice = null)
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _state.value = _state.value.copy(isScanning = false)
                }

                BluetoothDevice.ACTION_FOUND -> {
                    if (!hasConnectPermission()) return
                    val device = extractDevice(intent) ?: return
                    val rssiExtra = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                    val rssi = rssiExtra.takeIf { it != Short.MIN_VALUE }
                    val item = toDeviceItem(device, rssi = rssi)
                    if (item.bondStatus != BluetoothDeviceBondStatus.BONDED) {
                        discoveredMap[item.address] = item
                        refreshState()
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = extractDevice(intent)
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    if (device != null && bondState == BluetoothDevice.BOND_BONDED) {
                        discoveredMap.remove(device.address)
                        // Attempt automatic profile connection once freshly bonded
                        attemptProfileConnect(device)
                    }
                    refreshState()
                }

                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = extractDevice(intent)
                    if (device != null) {
                        aclConnectedAddresses.add(device.address)
                        manuallyDisconnectedAddresses.remove(device.address)
                        recordConnectedDevice(device)
                        cancelPendingReconnect()
                    }
                    refreshState()
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = extractDevice(intent)
                    if (device != null) {
                        aclConnectedAddresses.remove(device.address)
                        a2dpConnectedAddresses.remove(device.address)
                        hfpConnectedAddresses.remove(device.address)
                        batteryLevels.remove(device.address)
                        handlePotentialConnectionLoss(device)
                    }
                    refreshState()
                }

                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                ACTION_A2DP_SINK_CONNECTION_STATE_CHANGED -> {
                    val device = extractDevice(intent)
                    val stateExtra = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                    if (device != null) {
                        when (stateExtra) {
                            BluetoothProfile.STATE_CONNECTED -> {
                                a2dpConnectedAddresses.add(device.address)
                                aclConnectedAddresses.add(device.address)
                                manuallyDisconnectedAddresses.remove(device.address)
                                recordConnectedDevice(device)
                                cancelPendingReconnect()
                            }
                            BluetoothProfile.STATE_DISCONNECTED -> {
                                a2dpConnectedAddresses.remove(device.address)
                            }
                        }
                    }
                    refreshState()
                }

                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
                ACTION_HEADSET_CLIENT_CONNECTION_STATE_CHANGED -> {
                    val device = extractDevice(intent)
                    val stateExtra = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                    if (device != null) {
                        when (stateExtra) {
                            BluetoothProfile.STATE_CONNECTED -> {
                                hfpConnectedAddresses.add(device.address)
                                aclConnectedAddresses.add(device.address)
                                manuallyDisconnectedAddresses.remove(device.address)
                                recordConnectedDevice(device)
                                cancelPendingReconnect()
                            }
                            BluetoothProfile.STATE_DISCONNECTED -> {
                                hfpConnectedAddresses.remove(device.address)
                            }
                        }
                    }
                    refreshState()
                }

                ACTION_HEADSET_CLIENT_CALL_CHANGED -> {
                    parseHfpClientCallBroadcast(intent)
                }

                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = extractDevice(intent)
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, BATTERY_LEVEL_UNKNOWN)
                    if (device != null) {
                        if (level in 0..100) {
                            batteryLevels[device.address] = level
                        } else {
                            batteryLevels.remove(device.address)
                        }
                        refreshState()
                    }
                }
            }
        }
    }

    fun start() {
        if (isStarted) {
            refreshState()
            return
        }
        isStarted = true
        registerReceiverIfNeeded()
        bindProfileProxies()
        refreshState()
    }

    fun stop() {
        isStarted = false
        cancelPendingReconnect()
        stopScan()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(btReceiver) }
            receiverRegistered = false
        }
        closeProfileProxies()
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredBluetoothPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val btAdapter = adapter
        val connectGranted = hasConnectPermission()
        val scanGranted = hasScanPermission()
        val enabled = runCatching { btAdapter?.isEnabled == true }.getOrDefault(false)
        val adapterName = if (btAdapter != null && connectGranted) {
            runCatching { btAdapter.name.orEmpty() }.getOrDefault("")
        } else {
            ""
        }

        // Sync live connected addresses from attached profile proxies
        if (enabled && connectGranted) {
            syncProxyConnectedDevices()
        } else if (!enabled) {
            clearConnectedTracking()
        }

        val pairedList = if (btAdapter != null && enabled && connectGranted) {
            runCatching {
                btAdapter.bondedDevices.orEmpty()
                    .map { toDeviceItem(it) }
                    .sortedWith(
                        compareByDescending<BluetoothDeviceItem> { it.isConnected }
                            .thenByDescending { it.isHfpConnected || it.isA2dpConnected }
                            .thenBy { it.displayName.lowercase() }
                    )
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val pairedAddresses = pairedList.map { it.address }.toSet()
        discoveredMap.keys.retainAll { it !in pairedAddresses }

        val activeConnected = pairedList.firstOrNull { it.isConnected }
        if (activeConnected != null) {
            lastConnectedAddress = activeConnected.address
            lastConnectedName = activeConnected.displayName
        }

        val capabilities = HeadUnitBluetoothProbe.inspect(
            context = context,
            hfpClientAvailable = hfpClientProxy != null,
            a2dpSinkAvailable = a2dpSinkProxy != null,
            standardHfpAvailable = headsetProxy != null,
            standardA2dpAvailable = a2dpProxy != null
        )

        val scanning = if (btAdapter != null && enabled && scanGranted) {
            runCatching { btAdapter.isDiscovering }.getOrDefault(_state.value.isScanning)
        } else {
            false
        }

        _state.value = _state.value.copy(
            isSupported = btAdapter != null,
            isEnabled = enabled,
            adapterName = adapterName,
            hasBluetoothConnectPermission = connectGranted,
            hasBluetoothScanPermission = scanGranted,
            isScanning = scanning,
            connectedDevice = activeConnected,
            pairedDevices = pairedList,
            discoveredDevices = discoveredMap.values.toList(),
            capabilities = capabilities
        )
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun toggleBluetooth(enable: Boolean): ConnectivityActionResult {
        val btAdapter = adapter
            ?: return ConnectivityActionResult.Unavailable("Bluetooth hardware is unavailable on this device.")
        if (!hasConnectPermission()) {
            return ConnectivityActionResult.PermissionNeeded(
                permissions = requiredBluetoothPermissions(),
                rationale = "Allow Bluetooth permission to manage connections."
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ConnectivityActionResult.SystemHandoff(
                "Android 13+ requires toggling Bluetooth from System Bluetooth settings."
            )
        }
        val ok = runCatching {
            if (enable) btAdapter.enable() else btAdapter.disable()
        }.getOrDefault(false)
        if (!enable) {
            cancelPendingReconnect()
        }
        refreshState()
        return if (ok) {
            ConnectivityActionResult.Success(if (enable) "Turning Bluetooth on…" else "Turning Bluetooth off…")
        } else {
            ConnectivityActionResult.SystemHandoff("Open System Bluetooth settings to change Bluetooth power.")
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan(): ConnectivityActionResult {
        val btAdapter = adapter
            ?: return ConnectivityActionResult.Unavailable("Bluetooth hardware is unavailable.")
        if (!hasConnectPermission() || !hasScanPermission()) {
            return ConnectivityActionResult.PermissionNeeded(
                permissions = requiredBluetoothPermissions(),
                rationale = "Allow Bluetooth discovery permissions to scan for nearby devices."
            )
        }
        if (!btAdapter.isEnabled) {
            return ConnectivityActionResult.Unavailable("Turn Bluetooth on before scanning for devices.")
        }
        discoveredMap.clear()
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
        }
        val started = runCatching { btAdapter.startDiscovery() }.getOrDefault(false)
        _state.value = _state.value.copy(
            isScanning = started,
            discoveredDevices = emptyList(),
            statusNotice = if (started) "Scanning for nearby Bluetooth devices…" else null
        )
        return if (started) {
            ConnectivityActionResult.Success("Scanning for nearby Bluetooth devices…")
        } else {
            ConnectivityActionResult.SystemHandoff(
                "Discovery could not start directly. Check Location services or open System Bluetooth."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val btAdapter = adapter ?: return
        if (hasScanPermission()) {
            runCatching {
                if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
            }
        }
        _state.value = _state.value.copy(isScanning = false)
    }

    @SuppressLint("MissingPermission")
    fun pairDevice(address: String): ConnectivityActionResult {
        val btAdapter = adapter
            ?: return ConnectivityActionResult.Unavailable("Bluetooth hardware is unavailable.")
        if (!hasConnectPermission()) {
            return ConnectivityActionResult.PermissionNeeded(
                permissions = requiredBluetoothPermissions(),
                rationale = "Allow Bluetooth permission to pair devices."
            )
        }
        stopScan()
        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
            ?: return ConnectivityActionResult.Unavailable("Bluetooth device address is invalid.")

        val started = runCatching { device.createBond() }.getOrDefault(false)
        refreshState()
        return if (started) {
            ConnectivityActionResult.Success("Pairing with ${device.name ?: address}…")
        } else {
            ConnectivityActionResult.SystemHandoff("Could not initiate pairing directly. Open System Bluetooth to pair.")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectDevice(address: String): ConnectivityActionResult {
        val btAdapter = adapter
            ?: return ConnectivityActionResult.Unavailable("Bluetooth hardware is unavailable.")
        if (!hasConnectPermission()) {
            return ConnectivityActionResult.PermissionNeeded(
                permissions = requiredBluetoothPermissions(),
                rationale = "Allow Bluetooth permission to connect devices."
            )
        }
        stopScan()
        manuallyDisconnectedAddresses.remove(address)
        cancelPendingReconnect()

        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
            ?: return ConnectivityActionResult.Unavailable("Bluetooth device not found.")

        val invoked = attemptProfileConnect(device)
        refreshState()
        return if (invoked) {
            ConnectivityActionResult.Success("Connecting to ${device.name ?: address}…")
        } else {
            ConnectivityActionResult.SystemHandoff(
                "Android restricted direct profile connect on this unit. Use System Bluetooth to connect ${device.name ?: address}."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectDevice(address: String): ConnectivityActionResult {
        val btAdapter = adapter
            ?: return ConnectivityActionResult.Unavailable("Bluetooth hardware is unavailable.")
        if (!hasConnectPermission()) {
            return ConnectivityActionResult.PermissionNeeded(
                permissions = requiredBluetoothPermissions(),
                rationale = "Allow Bluetooth permission to disconnect devices."
            )
        }
        manuallyDisconnectedAddresses.add(address)
        cancelPendingReconnect()

        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
            ?: return ConnectivityActionResult.Unavailable("Bluetooth device not found.")

        val invoked = attemptProfileDisconnect(device)
        refreshState()
        return if (invoked) {
            ConnectivityActionResult.Success("Disconnecting ${device.name ?: address}…")
        } else {
            ConnectivityActionResult.SystemHandoff(
                "Android restricted direct profile disconnect on this unit. Open System Bluetooth to disconnect."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun forgetDevice(address: String): ConnectivityActionResult {
        val btAdapter = adapter
            ?: return ConnectivityActionResult.Unavailable("Bluetooth hardware is unavailable.")
        if (!hasConnectPermission()) {
            return ConnectivityActionResult.PermissionNeeded(
                permissions = requiredBluetoothPermissions(),
                rationale = "Allow Bluetooth permission to forget paired devices."
            )
        }
        manuallyDisconnectedAddresses.add(address)
        cancelPendingReconnect()

        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
            ?: return ConnectivityActionResult.Unavailable("Bluetooth device not found.")

        attemptProfileDisconnect(device)
        val removed = runCatching {
            val method = device.javaClass.getMethod("removeBond")
            (method.invoke(device) as? Boolean) == true
        }.getOrDefault(false)

        if (lastConnectedAddress == address) {
            lastConnectedAddress = null
            lastConnectedName = null
        }
        refreshState()
        return if (removed) {
            ConnectivityActionResult.Success("Forgot ${device.name ?: address}.")
        } else {
            ConnectivityActionResult.SystemHandoff(
                "Android restricted forgetting this bond programmatically. Open System Bluetooth to unpair."
            )
        }
    }

    fun cancelPendingReconnect() {
        reconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        reconnectRunnable = null
        reconnectAttempt = 0
        if (_state.value.reconnectState !is BluetoothReconnectState.Idle) {
            _state.value = _state.value.copy(reconnectState = BluetoothReconnectState.Idle)
        }
    }

    // --- Head-Unit BluetoothHeadsetClient (HFP Client, profile 16) Hooks ---

    fun hasActiveHfpClientConnection(): Boolean {
        val proxy = hfpClientProxy ?: return false
        return getProxyConnectedDevices(proxy).isNotEmpty()
    }

    fun hfpClientDial(number: String): Boolean {
        val proxy = hfpClientProxy ?: return false
        val device = getProxyConnectedDevices(proxy).firstOrNull() ?: return false
        return runCatching {
            val method = proxy.javaClass.getMethod("dial", BluetoothDevice::class.java, String::class.java)
            method.invoke(proxy, device, number) != null
        }.getOrDefault(false)
    }

    fun hfpClientAcceptCall(): Boolean {
        val proxy = hfpClientProxy ?: return false
        val device = getProxyConnectedDevices(proxy).firstOrNull() ?: return false
        return runCatching {
            val method = proxy.javaClass.getMethod(
                "acceptCall",
                BluetoothDevice::class.java,
                Int::class.javaPrimitiveType
            )
            (method.invoke(proxy, device, 0) as? Boolean) == true
        }.getOrDefault(false)
    }

    fun hfpClientRejectOrEndCall(): Boolean {
        val proxy = hfpClientProxy ?: return false
        val device = getProxyConnectedDevices(proxy).firstOrNull() ?: return false
        val rejected = runCatching {
            val method = proxy.javaClass.getMethod("rejectCall", BluetoothDevice::class.java)
            (method.invoke(proxy, device) as? Boolean) == true
        }.getOrDefault(false)
        if (rejected) return true

        return runCatching {
            val getCalls = proxy.javaClass.getMethod("getCurrentCalls", BluetoothDevice::class.java)
            val calls = getCalls.invoke(proxy, device) as? List<*> ?: return@runCatching false
            val firstCall = calls.firstOrNull() ?: return@runCatching false
            val terminate = proxy.javaClass.methods.firstOrNull {
                it.name == "terminateCall" && it.parameterTypes.size == 2
            } ?: return@runCatching false
            (terminate.invoke(proxy, device, firstCall) as? Boolean) == true
        }.getOrDefault(false)
    }

    // --- Internal helpers ---

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(ACTION_A2DP_SINK_CONNECTION_STATE_CHANGED)
            addAction(ACTION_HEADSET_CLIENT_CONNECTION_STATE_CHANGED)
            addAction(ACTION_HEADSET_CLIENT_CALL_CHANGED)
            addAction(ACTION_BATTERY_LEVEL_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            btReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    private fun bindProfileProxies() {
        val btAdapter = adapter ?: return
        if (!runCatching { btAdapter.isEnabled }.getOrDefault(false)) return
        val profiles = listOf(
            BluetoothProfile.A2DP,
            BluetoothProfile.HEADSET,
            PROFILE_A2DP_SINK,
            PROFILE_HEADSET_CLIENT
        )
        profiles.forEach { profile ->
            runCatching {
                btAdapter.getProfileProxy(context, profileListener, profile)
            }
        }
    }

    private fun closeProfileProxies() {
        val btAdapter = adapter ?: return
        a2dpProxy?.let { runCatching { btAdapter.closeProfileProxy(BluetoothProfile.A2DP, it) } }
        headsetProxy?.let { runCatching { btAdapter.closeProfileProxy(BluetoothProfile.HEADSET, it) } }
        a2dpSinkProxy?.let { runCatching { btAdapter.closeProfileProxy(PROFILE_A2DP_SINK, it) } }
        hfpClientProxy?.let { runCatching { btAdapter.closeProfileProxy(PROFILE_HEADSET_CLIENT, it) } }
        a2dpProxy = null
        headsetProxy = null
        a2dpSinkProxy = null
        hfpClientProxy = null
    }

    private fun syncProxyConnectedDevices() {
        a2dpConnectedAddresses.clear()
        hfpConnectedAddresses.clear()

        listOfNotNull(a2dpProxy, a2dpSinkProxy).forEach { proxy ->
            getProxyConnectedDevices(proxy).forEach { dev ->
                a2dpConnectedAddresses.add(dev.address)
                aclConnectedAddresses.add(dev.address)
            }
        }
        listOfNotNull(headsetProxy, hfpClientProxy).forEach { proxy ->
            getProxyConnectedDevices(proxy).forEach { dev ->
                hfpConnectedAddresses.add(dev.address)
                aclConnectedAddresses.add(dev.address)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getProxyConnectedDevices(proxy: BluetoothProfile): List<BluetoothDevice> {
        if (!hasConnectPermission()) return emptyList()
        return runCatching { proxy.connectedDevices.orEmpty() }.getOrDefault(emptyList())
    }

    private fun attemptProfileConnect(device: BluetoothDevice): Boolean {
        val proxies = listOfNotNull(hfpClientProxy, a2dpSinkProxy, headsetProxy, a2dpProxy)
        var anySuccess = false
        for (proxy in proxies) {
            val ok = runCatching {
                val method = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                (method.invoke(proxy, device) as? Boolean) == true
            }.getOrDefault(false)
            if (ok) anySuccess = true
        }
        return anySuccess
    }

    private fun attemptProfileDisconnect(device: BluetoothDevice): Boolean {
        val proxies = listOfNotNull(hfpClientProxy, a2dpSinkProxy, headsetProxy, a2dpProxy)
        var anySuccess = false
        for (proxy in proxies) {
            val ok = runCatching {
                val method = proxy.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                (method.invoke(proxy, device) as? Boolean) == true
            }.getOrDefault(false)
            if (ok) anySuccess = true
        }
        return anySuccess
    }

    @SuppressLint("MissingPermission")
    private fun recordConnectedDevice(device: BluetoothDevice) {
        val isNewConnection = lastConnectedAddress != device.address
        lastConnectedAddress = device.address
        val displayName = if (hasConnectPermission()) {
            runCatching { device.name }.getOrNull().orEmpty().ifBlank { device.address }
        } else {
            device.address
        }
        lastConnectedName = displayName
        if (isNewConnection) {
            SmartReminderCoordinator.onVehicleConnectionEventAsync(
                context = context.applicationContext,
                connectionDetail = "Bluetooth connected: $displayName"
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun handlePotentialConnectionLoss(device: BluetoothDevice) {
        val addr = device.address
        if (addr in manuallyDisconnectedAddresses) return
        if (lastConnectedAddress != addr) return
        val btAdapter = adapter ?: return
        if (!runCatching { btAdapter.isEnabled }.getOrDefault(false)) return

        val name = if (hasConnectPermission()) {
            runCatching { device.name }.getOrNull().orEmpty().ifBlank { lastConnectedName ?: addr }
        } else {
            lastConnectedName ?: addr
        }

        _state.value = _state.value.copy(
            reconnectState = BluetoothReconnectState.ConnectionLost(name, addr)
        )
        scheduleReconnectAttempt(addr, name)
    }

    @SuppressLint("MissingPermission")
    private fun scheduleReconnectAttempt(address: String, deviceName: String) {
        reconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        if (reconnectAttempt >= MAX_RECONNECT_ATTEMPTS) {
            _state.value = _state.value.copy(
                reconnectState = BluetoothReconnectState.ConnectionLost(deviceName, address)
            )
            return
        }
        val nextAttempt = reconnectAttempt + 1
        val delayMs = RECONNECT_DELAY_MS * nextAttempt
        val runnable = Runnable {
            val btAdapter = adapter ?: return@Runnable
            if (!isStarted || !runCatching { btAdapter.isEnabled }.getOrDefault(false)) {
                cancelPendingReconnect()
                return@Runnable
            }
            if (address in manuallyDisconnectedAddresses || address in aclConnectedAddresses) {
                cancelPendingReconnect()
                return@Runnable
            }
            reconnectAttempt = nextAttempt
            _state.value = _state.value.copy(
                reconnectState = BluetoothReconnectState.Reconnecting(
                    deviceName = deviceName,
                    deviceAddress = address,
                    attempt = nextAttempt,
                    maxAttempts = MAX_RECONNECT_ATTEMPTS
                )
            )
            val remote = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
            val tried = remote != null && attemptProfileConnect(remote)
            if (tried && reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                scheduleReconnectAttempt(address, deviceName)
            } else if (!tried) {
                _state.value = _state.value.copy(
                    reconnectState = BluetoothReconnectState.ConnectionLost(deviceName, address)
                )
            }
        }
        reconnectRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun parseHfpClientCallBroadcast(intent: Intent) {
        val callback = onHfpClientCallUpdate ?: return
        val device = extractDevice(intent) ?: return
        @Suppress("DEPRECATION")
        val callObj = runCatching {
            intent.getParcelableExtra<android.os.Parcelable>(EXTRA_HEADSET_CLIENT_CALL)
        }.getOrNull() ?: return

        val stateCode = runCatching {
            callObj.javaClass.getMethod("getState").invoke(callObj) as? Int
        }.getOrNull() ?: return

        val number = runCatching {
            callObj.javaClass.getMethod("getNumber").invoke(callObj) as? String
        }.getOrNull().orEmpty()

        // Android BluetoothHeadsetClientCall state constants:
        // 0=ACTIVE, 1=HELD, 2=DIALING, 3=ALERTING, 4=INCOMING, 5=WAITING, 7=TERMINATED
        val phase = when (stateCode) {
            0, 1 -> CallPhase.ACTIVE
            2, 3 -> CallPhase.DIALING
            4, 5 -> CallPhase.RINGING_INCOMING
            else -> CallPhase.IDLE
        }
        callback(HfpClientCallEvent(phase = phase, phoneNumber = number, deviceAddress = device.address))
    }

    @SuppressLint("MissingPermission")
    private fun toDeviceItem(device: BluetoothDevice, rssi: Short? = null): BluetoothDeviceItem {
        val addr = device.address
        val name = if (hasConnectPermission()) {
            runCatching { device.name }.getOrNull().orEmpty()
        } else {
            ""
        }
        val bondStatus = if (hasConnectPermission()) {
            when (runCatching { device.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)) {
                BluetoothDevice.BOND_BONDED -> BluetoothDeviceBondStatus.BONDED
                BluetoothDevice.BOND_BONDING -> BluetoothDeviceBondStatus.BONDING
                else -> BluetoothDeviceBondStatus.NONE
            }
        } else {
            BluetoothDeviceBondStatus.NONE
        }
        val kind = if (hasConnectPermission()) {
            classifyDevice(runCatching { device.bluetoothClass }.getOrNull())
        } else {
            BluetoothDeviceKind.OTHER
        }

        val a2dp = addr in a2dpConnectedAddresses
        val hfp = addr in hfpConnectedAddresses
        val connected = a2dp || hfp || addr in aclConnectedAddresses
        val battery = if (connected && hasConnectPermission()) {
            resolveRealBatteryLevel(device, addr)
        } else {
            null
        }

        return BluetoothDeviceItem(
            address = addr,
            name = name,
            kind = kind,
            bondStatus = bondStatus,
            isConnected = connected,
            isA2dpConnected = a2dp,
            isHfpConnected = hfp,
            rssi = rssi,
            batteryPercent = battery
        )
    }

    /**
     * Reads real phone battery percentage (0..100) via cached broadcast or safe reflection on
     * `BluetoothDevice.getBatteryLevel()`. Returns null whenever Android does not report a valid level.
     */
    private fun resolveRealBatteryLevel(device: BluetoothDevice, address: String): Int? {
        batteryLevels[address]?.takeIf { it in 0..100 }?.let { return it }
        val reflected = runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            method.invoke(device) as? Int
        }.getOrNull()
        return if (reflected != null && reflected in 0..100) {
            batteryLevels[address] = reflected
            reflected
        } else {
            null
        }
    }

    private fun classifyDevice(btClass: BluetoothClass?): BluetoothDeviceKind {
        val major = btClass?.majorDeviceClass ?: return BluetoothDeviceKind.OTHER
        return when (major) {
            BluetoothClass.Device.Major.PHONE -> BluetoothDeviceKind.PHONE
            BluetoothClass.Device.Major.AUDIO_VIDEO -> {
                if (btClass.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO) {
                    BluetoothDeviceKind.CAR_AUDIO
                } else {
                    BluetoothDeviceKind.AUDIO
                }
            }
            else -> BluetoothDeviceKind.OTHER
        }
    }

    private fun clearConnectedTracking() {
        aclConnectedAddresses.clear()
        a2dpConnectedAddresses.clear()
        hfpConnectedAddresses.clear()
        batteryLevels.clear()
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
        }.getOrNull()
    }

    companion object {
        const val PROFILE_A2DP_SINK = 11
        const val PROFILE_HEADSET_CLIENT = 16

        private const val ACTION_A2DP_SINK_CONNECTION_STATE_CHANGED =
            "android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED"
        private const val ACTION_HEADSET_CLIENT_CONNECTION_STATE_CHANGED =
            "android.bluetooth.headsetclient.profile.action.CONNECTION_STATE_CHANGED"
        private const val ACTION_HEADSET_CLIENT_CALL_CHANGED =
            "android.bluetooth.headsetclient.profile.action.AG_CALL_CHANGED"
        private const val EXTRA_HEADSET_CLIENT_CALL =
            "android.bluetooth.headsetclient.extra.CALL"
        private const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val BATTERY_LEVEL_UNKNOWN = -1

        private const val MAX_RECONNECT_ATTEMPTS = 3
        private const val RECONNECT_DELAY_MS = 3_500L
    }
}
