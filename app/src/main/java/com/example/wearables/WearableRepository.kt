package com.example.wearables

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.wearableManagerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "autodeck_wearable_manager"
)

/**
 * Snapshot produced by [WearableRepository.inspectWearables].
 */
data class WearableInspectionSnapshot(
    val environment: WearableEnvironmentState,
    val pairedWearables: List<WearableDeviceInfo>,
    val discoveredWearables: List<WearableDeviceInfo>,
    val companionApps: List<CompanionAppInfo>,
    val nonWearablePairedCount: Int
)

/**
 * Reads genuine Android Bluetooth state, device metadata, exposed battery levels, installed
 * launcher-visible companion apps, and explicit Notification Access status.
 *
 * Strictly honest:
 * - Never fabricates devices or battery percentages.
 * - Never uses QUERY_ALL_PACKAGES or restricted permissions.
 * - Notification integration defaults to OFF and requires explicit user opt-in + Android grant.
 */
class WearableRepository(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = runCatching { bluetoothManager?.adapter }.getOrNull()

    private val batteryCache = mutableMapOf<String, Int>()
    private val aclConnectedAddresses = mutableSetOf<String>()
    private val discoveredDevices = linkedMapOf<String, WearableDeviceInfo>()
    private var receiverRegistered = false
    private var onBroadcastEvent: (() -> Unit)? = null

    private val btReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                        batteryCache.clear()
                        aclConnectedAddresses.clear()
                        discoveredDevices.clear()
                    }
                    onBroadcastEvent?.invoke()
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED,
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    onBroadcastEvent?.invoke()
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    extractDevice(intent)?.address?.let { aclConnectedAddresses.add(it) }
                    onBroadcastEvent?.invoke()
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    extractDevice(intent)?.address?.let {
                        aclConnectedAddresses.remove(it)
                        batteryCache.remove(it)
                    }
                    onBroadcastEvent?.invoke()
                }
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = extractDevice(intent)
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (device != null) {
                        val valid = WearableCompatibilityClassifier.sanitizeBatteryPercent(level)
                        if (valid != null) {
                            batteryCache[device.address] = valid
                        } else {
                            batteryCache.remove(device.address)
                        }
                        onBroadcastEvent?.invoke()
                    }
                }
                BluetoothDevice.ACTION_FOUND -> {
                    if (!hasConnectPermission()) return
                    val device = extractDevice(intent) ?: return
                    val rssiRaw = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                    val rssi = rssiRaw.takeIf { it != Short.MIN_VALUE }
                    val candidate = toWearableDeviceInfo(
                        device = device,
                        isDiscoveredOnly = true,
                        isConnectedOverride = false,
                        rssi = rssi
                    )
                    if (candidate != null) {
                        discoveredDevices[candidate.address] = candidate
                        onBroadcastEvent?.invoke()
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    onBroadcastEvent?.invoke()
                }
            }
        }
    }

    val notificationOptInFlow: Flow<Boolean> =
        context.wearableManagerDataStore.data.map { prefs ->
            prefs[KEY_NOTIFICATIONS_OPT_IN] ?: false
        }

    suspend fun setNotificationOptIn(enabled: Boolean) {
        context.wearableManagerDataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_OPT_IN] = enabled
        }
    }

    fun startListening(onEvent: () -> Unit) {
        onBroadcastEvent = onEvent
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_FOUND)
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

    fun stopListening() {
        onBroadcastEvent = null
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(btReceiver) }
            receiverRegistered = false
        }
    }

    fun hasConnectPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    fun hasScanPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun requiredPermissions(): List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasNotificationAccess(): Boolean = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    suspend fun inspectWearables(connectedAddressesHint: Set<String> = emptySet()): WearableInspectionSnapshot {
        val btAdapter = adapter
        val connectGranted = hasConnectPermission()
        val scanGranted = hasScanPermission()
        val btEnabled = runCatching { btAdapter?.isEnabled == true }.getOrDefault(false)
        val adapterName = if (btAdapter != null && connectGranted) {
            runCatching { btAdapter.name.orEmpty() }.getOrDefault("")
        } else {
            ""
        }
        val scanning = if (btAdapter != null && btEnabled && scanGranted) {
            runCatching { btAdapter.isDiscovering }.getOrDefault(false)
        } else {
            false
        }

        val notificationAccess = hasNotificationAccess()
        val notificationOptIn = runCatching { notificationOptInFlow.first() }.getOrDefault(false)

        val pairedWearables = mutableListOf<WearableDeviceInfo>()
        var nonWearableCount = 0

        if (btAdapter != null && btEnabled && connectGranted) {
            val bonded = runCatching { btAdapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
            bonded.forEach { device ->
                val isConnected = device.address in connectedAddressesHint ||
                    device.address in aclConnectedAddresses ||
                    isDeviceConnectedReflective(device)
                val wearable = toWearableDeviceInfo(
                    device = device,
                    isDiscoveredOnly = false,
                    isConnectedOverride = isConnected,
                    rssi = null
                )
                if (wearable != null) {
                    pairedWearables.add(wearable)
                } else {
                    nonWearableCount += 1
                }
            }
        }

        val pairedAddresses = pairedWearables.map { it.address }.toSet()
        discoveredDevices.keys.retainAll { it !in pairedAddresses }

        val sortedPaired = pairedWearables.sortedWith(
            compareByDescending<WearableDeviceInfo> { it.isConnected }
                .thenBy { it.displayName.lowercase() }
        )

        val companions = inspectCompanionApps()

        return WearableInspectionSnapshot(
            environment = WearableEnvironmentState(
                isBluetoothSupported = btAdapter != null,
                isBluetoothEnabled = btEnabled,
                adapterName = adapterName,
                hasConnectPermission = connectGranted,
                hasScanPermission = scanGranted,
                isScanning = scanning,
                hasNotificationAccess = notificationAccess,
                notificationIntegrationEnabled = notificationOptIn,
                lastRefreshedAtMs = System.currentTimeMillis()
            ),
            pairedWearables = sortedPaired,
            discoveredWearables = discoveredDevices.values.toList(),
            companionApps = companions,
            nonWearablePairedCount = nonWearableCount
        )
    }

    @SuppressLint("MissingPermission")
    fun startDiscoveryScan(): Boolean {
        val btAdapter = adapter ?: return false
        if (!hasConnectPermission() || !hasScanPermission()) return false
        if (!runCatching { btAdapter.isEnabled }.getOrDefault(false)) return false
        discoveredDevices.clear()
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
        }
        return runCatching { btAdapter.startDiscovery() }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun stopDiscoveryScan() {
        val btAdapter = adapter ?: return
        if (!hasScanPermission()) return
        runCatching {
            if (btAdapter.isDiscovering) btAdapter.cancelDiscovery()
        }
    }

    /**
     * Checks launcher-visible companion apps using the existing `<queries>` MAIN/LAUNCHER rule.
     */
    fun inspectCompanionApps(): List<CompanionAppInfo> {
        val pm = context.packageManager
        return CompanionAppCatalog.entries.map { entry ->
            val launchIntent = runCatching { pm.getLaunchIntentForPackage(entry.packageName) }.getOrNull()
            if (launchIntent != null) {
                val appLabel = runCatching {
                    val resolveInfo = pm.resolveActivity(launchIntent, 0)
                    resolveInfo?.loadLabel(pm)?.toString().orEmpty()
                }.getOrDefault("").ifBlank { entry.defaultLabel }
                entry.copy(resolvedLabel = appLabel, isInstalled = true)
            } else {
                entry.copy(resolvedLabel = entry.defaultLabel, isInstalled = false)
            }
        }.sortedWith(
            compareByDescending<CompanionAppInfo> { it.isInstalled }
                .thenBy { it.resolvedLabel.lowercase() }
        )
    }

    fun buildLaunchCompanionIntent(packageName: String): Intent? =
        runCatching { context.packageManager.getLaunchIntentForPackage(packageName) }
            .getOrNull()
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    fun buildBluetoothSettingsIntent(): Intent =
        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildNotificationAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    @SuppressLint("MissingPermission")
    private fun toWearableDeviceInfo(
        device: BluetoothDevice,
        isDiscoveredOnly: Boolean,
        isConnectedOverride: Boolean,
        rssi: Short?
    ): WearableDeviceInfo? {
        if (!hasConnectPermission()) return null
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val btClass = runCatching { device.bluetoothClass }.getOrNull()
        val majorClass = btClass?.majorDeviceClass
        val fullClass = btClass?.deviceClass
        val uuids = runCatching { device.uuids }.getOrNull()
        val profileLabels = WearableCompatibilityClassifier.mapProfileLabels(uuids)

        val classification = WearableCompatibilityClassifier.classify(
            deviceName = name,
            majorDeviceClass = majorClass,
            deviceClass = fullClass,
            profileLabels = profileLabels
        )
        if (!classification.isWearableCandidate) return null

        val bondStatus = when (runCatching { device.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)) {
            BluetoothDevice.BOND_BONDED -> WearableBondStatus.BONDED
            BluetoothDevice.BOND_BONDING -> WearableBondStatus.BONDING
            else -> WearableBondStatus.NONE
        }

        val transport = WearableCompatibilityClassifier.describeTransportType(
            runCatching { device.type }.getOrNull()
        )

        val battery = if (isConnectedOverride) {
            resolveExposedBatteryLevel(device, device.address)
        } else {
            null
        }

        val supportsClassicProfileControl = bondStatus == WearableBondStatus.BONDED &&
            profileLabels.any {
                it.startsWith("A2DP") || it.startsWith("Hands-Free") || it.startsWith("Headset")
            }

        return WearableDeviceInfo(
            address = device.address,
            name = name,
            category = classification.category,
            bondStatus = bondStatus,
            isConnected = isConnectedOverride,
            isDiscoveredOnly = isDiscoveredOnly,
            batteryPercent = battery,
            rssi = rssi,
            bluetoothClassLabel = classification.bluetoothClassLabel,
            transportType = transport,
            supportedProfiles = profileLabels,
            supportsConnectDisconnect = supportsClassicProfileControl,
            compatibilityLevel = classification.compatibilityLevel,
            compatibilitySummary = classification.compatibilitySummary,
            detectionBasis = classification.detectionBasis,
            matchedCompanionPackage = classification.matchedCompanionPackage
        )
    }

    /**
     * Reads battery percentage strictly when exposed by Android/device.
     * Returns null when unavailable; never fabricates values.
     */
    private fun resolveExposedBatteryLevel(device: BluetoothDevice, address: String): Int? {
        batteryCache[address]?.takeIf { it in 0..100 }?.let { return it }
        val reflected = runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            method.invoke(device) as? Int
        }.getOrNull()
        val valid = WearableCompatibilityClassifier.sanitizeBatteryPercent(reflected)
        if (valid != null) {
            batteryCache[address] = valid
        }
        return valid
    }

    private fun isDeviceConnectedReflective(device: BluetoothDevice): Boolean = runCatching {
        val method = device.javaClass.getMethod("isConnected")
        (method.invoke(device) as? Boolean) == true
    }.getOrDefault(false)

    private fun extractDevice(intent: Intent): BluetoothDevice? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }.getOrNull()

    companion object {
        private val KEY_NOTIFICATIONS_OPT_IN = booleanPreferencesKey("wearable_notifications_opt_in")
        private const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
