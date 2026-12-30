package com.example.wearables

import com.example.connectivity.ConnectivityActionResult
import com.example.connectivity.ConnectivityCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State controller for AutoDeck Wearable Manager.
 * Coordinates real Bluetooth wearable discovery, compatibility inspection, companion app
 * shortcuts, and strictly opt-in notification integration.
 */
class WearableManagerController(
    private val repository: WearableRepository,
    private val connectivity: ConnectivityCoordinator? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(WearableManagerUiState(isLoading = true))
    val uiState: StateFlow<WearableManagerUiState> = _uiState.asStateFlow()

    fun start() {
        repository.startListening { refresh() }
        refresh()
    }

    fun stop() {
        repository.stopDiscoveryScan()
        repository.stopListening()
    }

    fun destroy() {
        stop()
        scope.cancel()
    }

    fun refresh() {
        scope.launch {
            val connectedHint = buildConnectedAddressHint()
            val snapshot = withContext(Dispatchers.IO) {
                repository.inspectWearables(connectedAddressesHint = connectedHint)
            }
            _uiState.update { current ->
                val retainedSelection = current.selectedDeviceAddress?.takeIf { addr ->
                    snapshot.pairedWearables.any { it.address == addr } ||
                        snapshot.discoveredWearables.any { it.address == addr }
                }
                current.copy(
                    environment = snapshot.environment,
                    pairedWearables = snapshot.pairedWearables,
                    discoveredWearables = snapshot.discoveredWearables,
                    companionApps = snapshot.companionApps,
                    selectedDeviceAddress = retainedSelection
                        ?: snapshot.pairedWearables.firstOrNull { it.isConnected }?.address
                        ?: snapshot.pairedWearables.firstOrNull()?.address
                        ?: snapshot.discoveredWearables.firstOrNull()?.address,
                    nonWearablePairedCount = snapshot.nonWearablePairedCount,
                    isLoading = false
                )
            }
        }
    }

    fun toggleDiscoveryScan() {
        val env = _uiState.value.environment
        if (!env.isBluetoothSupported) {
            postMessage("Bluetooth hardware is not available on this head unit.", isError = true)
            return
        }
        if (!env.hasConnectPermission || !env.hasScanPermission) {
            postMessage("Grant Bluetooth permissions before scanning for wearable devices.", isError = true)
            return
        }
        if (!env.isBluetoothEnabled) {
            postMessage("Turn on Bluetooth in System Settings before scanning.", isError = true)
            return
        }

        if (env.isScanning) {
            repository.stopDiscoveryScan()
            postMessage("Stopped Bluetooth wearable discovery.", isError = false)
            refresh()
        } else {
            val started = repository.startDiscoveryScan()
            if (started) {
                postMessage(
                    "Scanning nearby Bluetooth devices for wearables. Many watches must be put in pairing mode or paired via their phone app.",
                    isError = false
                )
            } else {
                postMessage(
                    "Android did not start Bluetooth discovery. Check Location services or open System Bluetooth Settings.",
                    isError = true
                )
            }
            refresh()
        }
    }

    fun selectDevice(address: String) {
        _uiState.update { it.copy(selectedDeviceAddress = address) }
    }

    fun connectWearable(address: String) {
        val coord = connectivity
        if (coord == null) {
            postMessage(
                "Open System Bluetooth Settings to connect this wearable device.",
                isError = false
            )
            return
        }
        handleActionResult(coord.connectDevice(address))
        refresh()
    }

    fun disconnectWearable(address: String) {
        val coord = connectivity
        if (coord == null) {
            postMessage(
                "Open System Bluetooth Settings to disconnect this wearable device.",
                isError = false
            )
            return
        }
        handleActionResult(coord.disconnectDevice(address))
        refresh()
    }

    fun setNotificationIntegrationEnabled(enabled: Boolean) {
        val hasAccess = repository.hasNotificationAccess()
        if (enabled && !hasAccess) {
            postMessage(
                "Notification integration requires explicit Android Notification Access. Enable it in System Settings first.",
                isError = true
            )
            refresh()
            return
        }
        scope.launch {
            repository.setNotificationOptIn(enabled)
            postMessage(
                if (enabled) {
                    "Optional wearable notification bridge enabled."
                } else {
                    "Wearable notification bridge disabled."
                },
                isError = false
            )
            refresh()
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(statusMessage = null, isErrorNotice = false) }
    }

    private fun buildConnectedAddressHint(): Set<String> {
        val btState = connectivity?.bluetoothState?.value ?: return emptySet()
        val result = mutableSetOf<String>()
        btState.connectedDevice?.address?.let { result.add(it) }
        btState.pairedDevices.filter { it.isConnected }.forEach { result.add(it.address) }
        return result
    }

    private fun handleActionResult(result: ConnectivityActionResult) {
        when (result) {
            is ConnectivityActionResult.Success -> postMessage(result.message, isError = false)
            is ConnectivityActionResult.SystemHandoff -> postMessage(result.message, isError = false)
            is ConnectivityActionResult.PermissionNeeded -> postMessage(result.rationale, isError = true)
            is ConnectivityActionResult.Unavailable -> postMessage(result.message, isError = true)
        }
    }

    private fun postMessage(message: String, isError: Boolean) {
        _uiState.update { it.copy(statusMessage = message, isErrorNotice = isError) }
    }
}
