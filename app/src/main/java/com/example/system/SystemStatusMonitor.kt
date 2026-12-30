package com.example.system

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemStatusState(
    val formattedTime: String = "",
    val formattedDate: String = "",
    val isWifiConnected: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isBluetoothConnected: Boolean = false,
    val isPhoneConnected: Boolean = false,
    val wifiSsid: String = "",
    val isWifiEnabled: Boolean = false,
    val isHotspotEnabled: Boolean = false,
    val isBatteryPresent: Boolean = false,
    val batteryPercent: Int = 100,
    val isBatteryCharging: Boolean = false,
    val wifiLinkSpeedMbps: Int = 0,
    val cellularNetworkConnected: Boolean = false,
    val connectedUsbDeviceCount: Int = 0,
    val connectedUsbDeviceNames: List<String> = emptyList(),
    val hasBluetoothAdapter: Boolean = true,
    val bluetoothPermissionGranted: Boolean = true,
    val hasWifiHardware: Boolean = true
)

/**
 * Monitors real-time system clock (respecting 12h/24h setting), live date (Sat, 05/12),
 * real Wi-Fi status, real Bluetooth connection status, real Phone connectivity
 * (Bluetooth HFP/ACL phone link or cellular transport), and battery/AC status across Android 7–16
 * with graceful permission handling.
 */
class SystemStatusMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val connectedBluetoothAddresses = mutableSetOf<String>()

    private val _state = MutableStateFlow(readSnapshot())
    val state: StateFlow<SystemStatusState> = _state.asStateFlow()

    private var receiverRegistered = false
    private var networkCallbackRegistered = false

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    _state.value = _state.value.copy(
                        formattedTime = formatNowTime(),
                        formattedDate = formatNowDate()
                    )
                }

                Intent.ACTION_BATTERY_CHANGED -> {
                    val battery = parseBatteryIntent(intent)
                    _state.value = _state.value.copy(
                        isBatteryPresent = battery.present,
                        batteryPercent = battery.percent,
                        isBatteryCharging = battery.charging
                    )
                }

                WifiManager.WIFI_STATE_CHANGED_ACTION,
                WIFI_AP_STATE_CHANGED_ACTION,
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    refreshConnectivitySnapshot()
                }

                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_STATE,
                        BluetoothAdapter.ERROR
                    )
                    if (btState == BluetoothAdapter.STATE_OFF ||
                        btState == BluetoothAdapter.STATE_TURNING_OFF
                    ) {
                        connectedBluetoothAddresses.clear()
                    }
                    refreshConnectivitySnapshot()
                }

                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    extractDeviceAddress(intent)?.let { connectedBluetoothAddresses.add(it) }
                    refreshConnectivitySnapshot()
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    extractDeviceAddress(intent)?.let { connectedBluetoothAddresses.remove(it) }
                    refreshConnectivitySnapshot()
                }

                BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val stateExtra = intent.getIntExtra(
                        BluetoothProfile.EXTRA_STATE,
                        intent.getIntExtra(BluetoothAdapter.EXTRA_CONNECTION_STATE, -1)
                    )
                    val addr = extractDeviceAddress(intent)
                    if (addr != null) {
                        if (stateExtra == BluetoothProfile.STATE_CONNECTED ||
                            stateExtra == BluetoothAdapter.STATE_CONNECTED
                        ) {
                            connectedBluetoothAddresses.add(addr)
                        } else if (stateExtra == BluetoothProfile.STATE_DISCONNECTED ||
                            stateExtra == BluetoothAdapter.STATE_DISCONNECTED
                        ) {
                            connectedBluetoothAddresses.remove(addr)
                        }
                    }
                    refreshConnectivitySnapshot()
                }
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshConnectivitySnapshot()
        override fun onLost(network: Network) = refreshConnectivitySnapshot()
        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) = refreshConnectivitySnapshot()
    }

    fun start() {
        _state.value = readSnapshot()

        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WIFI_AP_STATE_CHANGED_ACTION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(
                context,
                systemReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }

        if (!networkCallbackRegistered && connectivityManager != null) {
            runCatching {
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                    .build()
                connectivityManager?.registerNetworkCallback(request, networkCallback)
                networkCallbackRegistered = true
            }
        }
    }

    fun stop() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(systemReceiver) }
            receiverRegistered = false
        }
        if (networkCallbackRegistered && connectivityManager != null) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            networkCallbackRegistered = false
        }
    }

    fun refreshConnectivitySnapshot() {
        _state.value = readSnapshot()
    }

    private fun readSnapshot(): SystemStatusState {
        val wifi = checkTransportConnected(NetworkCapabilities.TRANSPORT_WIFI)
        val cellular = checkTransportConnected(NetworkCapabilities.TRANSPORT_CELLULAR)
        val btStatus = inspectBluetoothStatus()
        val battery = readStickyBatterySnapshot()
        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(wifi)
        val ssid = if (wifi) readWifiSsid() else ""
        val linkSpeed = if (wifi) readWifiLinkSpeedMbps() else 0
        val hotspot = isHotspotActive()
        val usbNames = readAttachedUsbDeviceNames()
        val hasWifiHw = wifiManager != null ||
            runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI) }
                .getOrDefault(false)
        return SystemStatusState(
            formattedTime = formatNowTime(),
            formattedDate = formatNowDate(),
            isWifiConnected = wifi,
            isBluetoothEnabled = btStatus.isEnabled,
            isBluetoothConnected = btStatus.isConnected,
            isPhoneConnected = btStatus.hasPhoneLink || cellular,
            wifiSsid = ssid,
            isWifiEnabled = wifiEnabled,
            isHotspotEnabled = hotspot,
            isBatteryPresent = battery.present,
            batteryPercent = battery.percent,
            isBatteryCharging = battery.charging,
            wifiLinkSpeedMbps = linkSpeed,
            cellularNetworkConnected = cellular,
            connectedUsbDeviceCount = usbNames.size,
            connectedUsbDeviceNames = usbNames,
            hasBluetoothAdapter = btStatus.hasAdapter,
            bluetoothPermissionGranted = btStatus.permissionGranted,
            hasWifiHardware = hasWifiHw
        )
    }

    @Suppress("DEPRECATION")
    private fun readWifiLinkSpeedMbps(): Int {
        return runCatching {
            wifiManager?.connectionInfo?.linkSpeed?.coerceAtLeast(0) ?: 0
        }.getOrDefault(0)
    }

    private fun readAttachedUsbDeviceNames(): List<String> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return runCatching {
            usbManager.deviceList.values.mapNotNull { device ->
                device.productName?.takeIf { it.isNotBlank() }
                    ?: device.manufacturerName?.takeIf { it.isNotBlank() }
                    ?: device.deviceName
            }
        }.getOrDefault(emptyList())
    }

    private data class BatterySnapshot(
        val present: Boolean,
        val percent: Int,
        val charging: Boolean
    )

    private fun readStickyBatterySnapshot(): BatterySnapshot {
        val sticky = runCatching {
            ContextCompat.registerReceiver(
                context,
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.getOrNull() ?: return BatterySnapshot(present = false, percent = 100, charging = false)
        return parseBatteryIntent(sticky)
    }

    private fun parseBatteryIntent(intent: Intent): BatterySnapshot {
        val present = intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val percent = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatterySnapshot(present = present, percent = percent, charging = charging)
    }

    @Suppress("DEPRECATION")
    private fun readWifiSsid(): String {
        return try {
            val raw = wifiManager?.connectionInfo?.ssid.orEmpty().trim('"')
            if (raw.isBlank() || raw == "<unknown ssid>") "" else raw
        } catch (_: Throwable) {
            ""
        }
    }

    private fun isHotspotActive(): Boolean {
        val wm = wifiManager ?: return false
        return try {
            val method = wm.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            method.invoke(wm) as? Boolean ?: false
        } catch (_: Throwable) {
            false
        }
    }

    private data class BluetoothSnapshot(
        val hasAdapter: Boolean,
        val permissionGranted: Boolean,
        val isEnabled: Boolean,
        val isConnected: Boolean,
        val hasPhoneLink: Boolean
    )

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun inspectBluetoothStatus(): BluetoothSnapshot {
        val adapter = try {
            bluetoothManager?.adapter
        } catch (_: Throwable) {
            null
        } ?: return BluetoothSnapshot(
            hasAdapter = false,
            permissionGranted = hasBluetoothConnectPermission(),
            isEnabled = false,
            isConnected = false,
            hasPhoneLink = false
        )

        val permGranted = hasBluetoothConnectPermission()
        val enabled = try {
            adapter.isEnabled
        } catch (_: SecurityException) {
            return BluetoothSnapshot(
                hasAdapter = true,
                permissionGranted = false,
                isEnabled = false,
                isConnected = connectedBluetoothAddresses.isNotEmpty(),
                hasPhoneLink = connectedBluetoothAddresses.isNotEmpty()
            )
        } catch (_: Throwable) {
            false
        }

        if (!enabled) {
            return BluetoothSnapshot(
                hasAdapter = true,
                permissionGranted = permGranted,
                isEnabled = false,
                isConnected = false,
                hasPhoneLink = false
            )
        }

        val hasAclLink = connectedBluetoothAddresses.isNotEmpty()

        return try {
            val headsetConnected =
                adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED
            val a2dpConnected =
                adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED
            // Profile 16 = HEADSET_CLIENT (car head unit HFP), Profile 11 = A2DP_SINK
            val hfpClientConnected = runCatching {
                adapter.getProfileConnectionState(PROFILE_HEADSET_CLIENT) == BluetoothProfile.STATE_CONNECTED
            }.getOrDefault(false)
            val a2dpSinkConnected = runCatching {
                adapter.getProfileConnectionState(PROFILE_A2DP_SINK) == BluetoothProfile.STATE_CONNECTED
            }.getOrDefault(false)

            val anyProfileConnected = headsetConnected || a2dpConnected ||
                hfpClientConnected || a2dpSinkConnected || hasAclLink
            val phoneLink = headsetConnected || hfpClientConnected || hasAclLink

            BluetoothSnapshot(
                hasAdapter = true,
                permissionGranted = permGranted,
                isEnabled = true,
                isConnected = anyProfileConnected,
                hasPhoneLink = phoneLink
            )
        } catch (_: SecurityException) {
            // Android 12+ without BLUETOOTH_CONNECT: never report connected unless an ACL link broadcast was seen.
            BluetoothSnapshot(
                hasAdapter = true,
                permissionGranted = false,
                isEnabled = true,
                isConnected = hasAclLink,
                hasPhoneLink = hasAclLink
            )
        } catch (_: Throwable) {
            BluetoothSnapshot(
                hasAdapter = true,
                permissionGranted = permGranted,
                isEnabled = true,
                isConnected = hasAclLink,
                hasPhoneLink = hasAclLink
            )
        }
    }

    private fun extractDeviceAddress(intent: Intent): String? {
        return try {
            @Suppress("DEPRECATION")
            val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
            device?.address
        } catch (_: Throwable) {
            null
        }
    }

    private fun formatNowTime(): String {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
    }

    private fun formatNowDate(): String {
        return SimpleDateFormat("EEE, dd/MM", Locale.getDefault()).format(Date())
    }

    private fun checkTransportConnected(transportType: Int): Boolean {
        val cm = connectivityManager ?: return false
        return try {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasTransport(transportType)
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val PROFILE_A2DP_SINK = 11
        private const val PROFILE_HEADSET_CLIENT = 16
        private const val WIFI_AP_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_AP_STATE_CHANGED"
    }
}
