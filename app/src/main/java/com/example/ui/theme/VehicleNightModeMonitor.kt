package com.example.ui.theme

import android.Manifest
import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.roundToInt

data class VehicleNightFlagState(
    /** True = headlights/night flag ON; False = explicitly OFF; Null = not exposed by this device/ROM. */
    val isHeadlightOrNightOn: Boolean? = null,
    val signalSource: String = "Checking head-unit flags…",
    val hasLightSensor: Boolean = false,
    val ambientLux: Float? = null,
    val lightSensorStatus: String = "Not checked",
    val systemBrightnessPercent: Int? = null,
    val systemBrightnessStatus: String = "Not checked"
)

/**
 * Passively observes real car headlight / illumination broadcasts, Android car/UI night-mode flags,
 * optional hardware ambient light sensor (only when verified present), and Android system brightness.
 * Strictly never simulates hardware sensors or headlight signals.
 */
class VehicleNightModeMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = runCatching {
        sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    }.getOrNull()

    private var lastBroadcastFlag: Boolean? = null
    private var lastBroadcastSource: String? = null
    private var lastLux: Float? = null
    private var isRegistered = false
    private var isSensorRegistered = false
    private var isBrightnessObserverRegistered = false

    private val _state = MutableStateFlow(buildSnapshot())
    val state: StateFlow<VehicleNightFlagState> = _state.asStateFlow()

    private val lightListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val lux = event?.values?.firstOrNull() ?: return
            if (!lux.isFinite() || lux < 0f) return
            lastLux = lux
            _state.value = buildSnapshot()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val brightnessObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            _state.value = buildSnapshot()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                UiModeManager.ACTION_ENTER_CAR_MODE,
                UiModeManager.ACTION_EXIT_CAR_MODE -> {
                    lastBroadcastFlag = null
                    lastBroadcastSource = null
                    _state.value = buildSnapshot()
                }
                else -> {
                    val flag = extractBooleanFlag(intent)
                    if (flag != null) {
                        lastBroadcastFlag = flag
                        lastBroadcastSource = "Head-unit illumination ($action)"
                    }
                    _state.value = buildSnapshot()
                }
            }
        }
    }

    fun start() {
        if (!isRegistered) {
            val filter = IntentFilter().apply {
                addAction(UiModeManager.ACTION_ENTER_CAR_MODE)
                addAction(UiModeManager.ACTION_EXIT_CAR_MODE)
                KNOWN_ILLUMINATION_ACTIONS.forEach { addAction(it) }
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(receiver, filter)
                }
                isRegistered = true
            }
        }
        if (lightSensor != null && !isSensorRegistered) {
            runCatching {
                isSensorRegistered = sensorManager?.registerListener(
                    lightListener,
                    lightSensor,
                    SensorManager.SENSOR_DELAY_NORMAL
                ) == true
            }
        }
        if (!isBrightnessObserverRegistered) {
            runCatching {
                val uri = Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS)
                if (uri != null) {
                    appContext.contentResolver.registerContentObserver(uri, false, brightnessObserver)
                    isBrightnessObserverRegistered = true
                }
            }
        }
        refresh()
    }

    fun stop() {
        if (isRegistered) {
            runCatching { appContext.unregisterReceiver(receiver) }
            isRegistered = false
        }
        if (isSensorRegistered) {
            runCatching { sensorManager?.unregisterListener(lightListener) }
            isSensorRegistered = false
        }
        if (isBrightnessObserverRegistered) {
            runCatching { appContext.contentResolver.unregisterContentObserver(brightnessObserver) }
            isBrightnessObserverRegistered = false
        }
    }

    fun refresh() {
        _state.value = buildSnapshot()
    }

    private fun buildSnapshot(): VehicleNightFlagState {
        val baseFlag = if (lastBroadcastFlag != null) {
            VehicleNightFlagState(
                isHeadlightOrNightOn = lastBroadcastFlag,
                signalSource = lastBroadcastSource ?: "Head-unit illumination flag"
            )
        } else {
            readSystemNightFlag()
        }

        val hasSensor = lightSensor != null
        val sensorStatus = when {
            !hasSensor -> "No ambient light sensor — using schedule"
            lastLux != null -> String.format(Locale.US, "Detected • %.0f lx", lastLux)
            else -> "Detected • waiting for reading"
        }

        val brightnessPct = readSystemBrightnessPercent(appContext)
        val brightnessStatus = if (brightnessPct != null) {
            "$brightnessPct% (Android system)"
        } else {
            "Unavailable"
        }

        return baseFlag.copy(
            hasLightSensor = hasSensor,
            ambientLux = if (hasSensor) lastLux else null,
            lightSensorStatus = sensorStatus,
            systemBrightnessPercent = brightnessPct,
            systemBrightnessStatus = brightnessStatus
        )
    }

    private fun readSystemNightFlag(): VehicleNightFlagState {
        val uiModeManager = appContext.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val uiNightMode = runCatching { uiModeManager?.nightMode }.getOrNull()
        val configNightMask = appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        val isCarMode = runCatching {
            uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_CAR
        }.getOrDefault(false)

        return when {
            isCarMode && configNightMask == Configuration.UI_MODE_NIGHT_YES -> VehicleNightFlagState(
                isHeadlightOrNightOn = true,
                signalSource = "Android Car Mode night flag: ON"
            )
            isCarMode && configNightMask == Configuration.UI_MODE_NIGHT_NO -> VehicleNightFlagState(
                isHeadlightOrNightOn = false,
                signalSource = "Android Car Mode night flag: OFF"
            )
            uiNightMode == UiModeManager.MODE_NIGHT_YES -> VehicleNightFlagState(
                isHeadlightOrNightOn = true,
                signalSource = "System UI night mode: ON"
            )
            uiNightMode == UiModeManager.MODE_NIGHT_NO -> VehicleNightFlagState(
                isHeadlightOrNightOn = false,
                signalSource = "System UI night mode: OFF"
            )
            else -> VehicleNightFlagState(
                isHeadlightOrNightOn = null,
                signalSource = "No headlight or car night flag exposed by this head unit"
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun readLastKnownCoordinates(): Pair<Pair<Double, Double>, String>? {
        val hasFine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (hasFine) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        val chosen = best ?: return null
        val label = String.format(Locale.US, "%.2f°, %.2f°", chosen.latitude, chosen.longitude)
        return (chosen.latitude to chosen.longitude) to label
    }

    companion object {
        private val KNOWN_ILLUMINATION_ACTIONS = listOf(
            "com.android.settings.action.NIGHT_MODE_CHANGED",
            "com.fyt.ill.change",
            "com.microntek.ill.change",
            "com.tw.ill.change",
            "com.ts.ill.change"
        )

        private val BOOLEAN_KEYS = listOf("ill", "headlight", "headlights", "night", "night_mode", "state", "status", "on")

        internal fun readSystemBrightnessPercent(context: Context): Int? {
            val raw = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            }.getOrNull() ?: return null
            if (raw < 0) return null
            return ((raw.coerceIn(0, 255) / 255f) * 100f).roundToInt().coerceIn(0, 100)
        }

        internal fun extractBooleanFlag(intent: Intent): Boolean? {
            val extras = intent.extras ?: return null
            for (key in BOOLEAN_KEYS) {
                if (!extras.containsKey(key)) continue
                @Suppress("DEPRECATION")
                when (val raw = extras.get(key)) {
                    is Boolean -> return raw
                    is Int -> return raw != 0
                    is String -> when (raw.trim().lowercase(Locale.ROOT)) {
                        "1", "true", "on", "yes", "night" -> return true
                        "0", "false", "off", "no", "day" -> return false
                    }
                }
            }
            return null
        }
    }
}
