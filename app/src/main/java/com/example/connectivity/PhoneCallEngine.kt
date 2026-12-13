package com.example.connectivity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages real phone call placement, call state observation (TelephonyManager + head-unit HFP Client),
 * call answering/ending (TelecomManager / HFP Client), microphone mute, and audio routing.
 *
 * Strictly respects Android runtime permissions and never simulates fake calls.
 */
class PhoneCallEngine(
    private val context: Context,
    private val bluetoothEngine: BluetoothConnectivityEngine,
    private val contactsRepository: ContactsCallLogRepository
) {

    private val telecomManager =
        context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _callState = MutableStateFlow(ActiveCallState())
    val callState: StateFlow<ActiveCallState> = _callState.asStateFlow()

    private var legacyPhoneStateListener: PhoneStateListener? = null
    private var modernTelephonyCallback: Any? = null
    private var isMonitoringTelephony = false
    private var lastDialedNumber: String = ""

    fun hasCallPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasReadPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnswerPhoneCallsPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun requiredPhonePermissions(): List<String> = buildList {
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            add(Manifest.permission.ANSWER_PHONE_CALLS)
        }
    }

    fun startMonitoring() {
        if (isMonitoringTelephony) return
        if (!hasReadPhoneStatePermission() || telephonyManager == null) return
        registerTelephonyObserver()
    }

    fun stopMonitoring() {
        if (!isMonitoringTelephony) return
        unregisterTelephonyObserver()
    }

    /**
     * Places a real call using head-unit HFP Client where connected, then Android Telecom/ACTION_CALL
     * when CALL_PHONE is granted, or honest ACTION_DIAL system dialer fallback otherwise.
     */
    @SuppressLint("MissingPermission")
    fun placeCall(rawNumber: String, displayNameHint: String? = null): ConnectivityActionResult {
        val cleaned = ContactsCallLogRepository.normalizePhoneDigits(rawNumber)
        if (cleaned.isBlank()) {
            return ConnectivityActionResult.Unavailable("Enter a valid phone number first.")
        }
        lastDialedNumber = cleaned

        // 1. Prefer Android 9 car head-unit Bluetooth HFP Client when connected
        if (bluetoothEngine.hasActiveHfpClientConnection() && bluetoothEngine.hfpClientDial(cleaned)) {
            val resolvedName = displayNameHint?.takeIf { it.isNotBlank() }
                ?: contactsRepository.lookupContactName(cleaned)
                ?: ""
            _callState.value = ActiveCallState(
                phase = CallPhase.DIALING,
                source = CallSource.HFP_CLIENT,
                callerName = resolvedName,
                phoneNumber = cleaned,
                isMuted = readAudioMute(),
                isSpeakerOn = readSpeakerOn(),
                isBluetoothAudioActive = true,
                canControlCallProgrammatically = true,
                isMinimized = false
            )
            return ConnectivityActionResult.Success("Dialing via Bluetooth Hands-Free…")
        }

        val telUri = Uri.fromParts("tel", cleaned, null)

        // 2. Standard Android TelecomManager / ACTION_CALL when CALL_PHONE is granted
        if (hasCallPhonePermission()) {
            val placedViaTelecom = runCatching {
                if (telecomManager != null) {
                    telecomManager.placeCall(telUri, Bundle())
                    true
                } else {
                    false
                }
            }.getOrDefault(false)

            if (placedViaTelecom) {
                return ConnectivityActionResult.Success("Placing call to ${displayNameHint ?: cleaned}…")
            }

            val callIntent = Intent(Intent.ACTION_CALL, telUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val startedCall = runCatching {
                context.startActivity(callIntent)
                true
            }.getOrDefault(false)
            if (startedCall) {
                return ConnectivityActionResult.Success("Placing call to ${displayNameHint ?: cleaned}…")
            }
        }

        // 3. Zero-permission ACTION_DIAL fallback (never fakes a call)
        val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedDialer = runCatching {
            context.startActivity(dialIntent)
            true
        }.getOrDefault(false)
        return if (openedDialer) {
            ConnectivityActionResult.SystemHandoff(
                "Opened system dialer with $cleaned. Grant Phone permission for direct one-tap calling."
            )
        } else {
            ConnectivityActionResult.Unavailable(
                "No Bluetooth Hands-Free link or phone calling handler is available on this device."
            )
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun answerIncomingCall(): ConnectivityActionResult {
        val current = _callState.value
        if (current.source == CallSource.HFP_CLIENT && bluetoothEngine.hfpClientAcceptCall()) {
            return ConnectivityActionResult.Success("Call answered via Bluetooth Hands-Free.")
        }

        val tm = telecomManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && tm != null) {
            if (!hasAnswerPhoneCallsPermission()) {
                return ConnectivityActionResult.PermissionNeeded(
                    permissions = listOf(Manifest.permission.ANSWER_PHONE_CALLS),
                    rationale = "Allow Answer Phone Calls permission to answer calls from AutoDeck."
                )
            }
            val accepted = runCatching {
                tm.acceptRingingCall()
                true
            }.getOrDefault(false)
            if (accepted) {
                return ConnectivityActionResult.Success("Call answered.")
            }
        }

        return ConnectivityActionResult.Unavailable(
            "This head unit restricts answering calls directly. Answer using steering controls or your phone."
        )
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun declineOrEndCall(): ConnectivityActionResult {
        val current = _callState.value
        if (current.source == CallSource.HFP_CLIENT && bluetoothEngine.hfpClientRejectOrEndCall()) {
            return ConnectivityActionResult.Success("Call ended via Bluetooth Hands-Free.")
        }

        val tm = telecomManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && tm != null) {
            if (!hasAnswerPhoneCallsPermission()) {
                return ConnectivityActionResult.PermissionNeeded(
                    permissions = listOf(Manifest.permission.ANSWER_PHONE_CALLS),
                    rationale = "Allow Answer Phone Calls permission to end calls from AutoDeck."
                )
            }
            val ended = runCatching { tm.endCall() }.getOrDefault(false)
            if (ended) {
                return ConnectivityActionResult.Success("Call ended.")
            }
        }

        return ConnectivityActionResult.Unavailable(
            "Unable to end call programmatically on this device."
        )
    }

    fun toggleMicrophoneMute(): Boolean {
        val manager = audioManager ?: return false
        val target = !readAudioMute()
        runCatching { manager.isMicrophoneMute = target }
        val actual = readAudioMute()
        _callState.value = _callState.value.copy(isMuted = actual)
        return actual
    }

    @Suppress("DEPRECATION")
    fun toggleSpeakerphone(): Boolean {
        val manager = audioManager ?: return false
        val target = !readSpeakerOn()
        runCatching { manager.isSpeakerphoneOn = target }
        val actual = readSpeakerOn()
        _callState.value = _callState.value.copy(isSpeakerOn = actual)
        return actual
    }

    fun setMinimized(minimized: Boolean) {
        if (_callState.value.isInCall) {
            _callState.value = _callState.value.copy(isMinimized = minimized)
        }
    }

    fun tickCallDuration() {
        val current = _callState.value
        if (current.phase == CallPhase.ACTIVE && current.startedAtElapsedMs > 0L) {
            val seconds = ((SystemClock.elapsedRealtime() - current.startedAtElapsedMs) / 1000L)
                .coerceAtLeast(0L)
            if (seconds != current.durationSeconds) {
                _callState.value = current.copy(
                    durationSeconds = seconds,
                    isMuted = readAudioMute(),
                    isSpeakerOn = readSpeakerOn()
                )
            }
        }
    }

    /**
     * Called by [BluetoothConnectivityEngine] when an Android 9 car head unit emits
     * `BluetoothHeadsetClient` call state broadcasts.
     */
    fun onHfpClientCallUpdate(event: BluetoothConnectivityEngine.HfpClientCallEvent) {
        val prev = _callState.value
        if (event.phase == CallPhase.IDLE) {
            if (prev.source == CallSource.HFP_CLIENT) {
                _callState.value = ActiveCallState()
            }
            return
        }
        val number = event.phoneNumber.ifBlank { prev.phoneNumber }
        val callerName = if (number.isNotBlank()) {
            contactsRepository.lookupContactName(number) ?: prev.callerName
        } else {
            prev.callerName
        }
        val startedAt = when {
            event.phase == CallPhase.ACTIVE && prev.phase != CallPhase.ACTIVE -> SystemClock.elapsedRealtime()
            event.phase == CallPhase.ACTIVE -> prev.startedAtElapsedMs
            else -> 0L
        }
        _callState.value = ActiveCallState(
            phase = event.phase,
            source = CallSource.HFP_CLIENT,
            callerName = callerName,
            phoneNumber = number,
            startedAtElapsedMs = startedAt,
            durationSeconds = if (event.phase == CallPhase.ACTIVE && startedAt > 0L) {
                ((SystemClock.elapsedRealtime() - startedAt) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            },
            isMuted = readAudioMute(),
            isSpeakerOn = readSpeakerOn(),
            isBluetoothAudioActive = true,
            canControlCallProgrammatically = true,
            isMinimized = if (event.phase == CallPhase.RINGING_INCOMING) false else prev.isMinimized
        )
    }

    /**
     * Processes real [TelephonyManager] call state changes. Publicly exposed for unit testing.
     */
    fun handleTelephonyStateChange(state: Int, incomingNumber: String? = null) {
        val prev = _callState.value
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                val number = incomingNumber.orEmpty().ifBlank { prev.phoneNumber }
                val callerName = if (number.isNotBlank()) {
                    contactsRepository.lookupContactName(number).orEmpty()
                } else {
                    ""
                }
                _callState.value = ActiveCallState(
                    phase = CallPhase.RINGING_INCOMING,
                    source = CallSource.TELECOM,
                    callerName = callerName,
                    phoneNumber = number,
                    startedAtElapsedMs = 0L,
                    durationSeconds = 0L,
                    isMuted = readAudioMute(),
                    isSpeakerOn = readSpeakerOn(),
                    isBluetoothAudioActive = bluetoothEngine.state.value.isHfpActive,
                    canControlCallProgrammatically = hasAnswerPhoneCallsPermission(),
                    isMinimized = false
                )
            }

            TelephonyManager.CALL_STATE_OFFHOOK -> {
                val number = incomingNumber.orEmpty()
                    .ifBlank { prev.phoneNumber }
                    .ifBlank { lastDialedNumber }
                val callerName = if (number.isNotBlank()) {
                    contactsRepository.lookupContactName(number) ?: prev.callerName
                } else {
                    prev.callerName
                }
                val startedAt = if (prev.phase == CallPhase.ACTIVE && prev.startedAtElapsedMs > 0L) {
                    prev.startedAtElapsedMs
                } else {
                    SystemClock.elapsedRealtime()
                }
                _callState.value = ActiveCallState(
                    phase = CallPhase.ACTIVE,
                    source = CallSource.TELECOM,
                    callerName = callerName,
                    phoneNumber = number,
                    startedAtElapsedMs = startedAt,
                    durationSeconds = 0L,
                    isMuted = readAudioMute(),
                    isSpeakerOn = readSpeakerOn(),
                    isBluetoothAudioActive = bluetoothEngine.state.value.isHfpActive,
                    canControlCallProgrammatically = hasAnswerPhoneCallsPermission(),
                    isMinimized = prev.isMinimized
                )
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                lastDialedNumber = ""
                if (prev.source != CallSource.HFP_CLIENT) {
                    _callState.value = ActiveCallState()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun registerTelephonyObserver() {
        val tm = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleTelephonyStateChange(state, null)
                }
            }
            val registered = runCatching {
                tm.registerTelephonyCallback(context.mainExecutor, callback)
                true
            }.getOrDefault(false)
            if (registered) {
                modernTelephonyCallback = callback
                isMonitoringTelephony = true
            }
        } else {
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleTelephonyStateChange(state, phoneNumber)
                }
            }
            val registered = runCatching {
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                true
            }.getOrDefault(false)
            if (registered) {
                legacyPhoneStateListener = listener
                isMonitoringTelephony = true
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun unregisterTelephonyObserver() {
        val tm = telephonyManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = modernTelephonyCallback as? TelephonyCallback
            if (tm != null && cb != null) {
                runCatching { tm.unregisterTelephonyCallback(cb) }
            }
            modernTelephonyCallback = null
        } else {
            val listener = legacyPhoneStateListener
            if (tm != null && listener != null) {
                runCatching { tm.listen(listener, PhoneStateListener.LISTEN_NONE) }
            }
            legacyPhoneStateListener = null
        }
        isMonitoringTelephony = false
    }

    private fun readAudioMute(): Boolean =
        runCatching { audioManager?.isMicrophoneMute == true }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun readSpeakerOn(): Boolean =
        runCatching { audioManager?.isSpeakerphoneOn == true }.getOrDefault(false)
}
