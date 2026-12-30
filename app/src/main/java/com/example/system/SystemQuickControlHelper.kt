package com.example.system

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager

data class BrightnessUiState(
    val percent: Int = 75,
    val canWriteSystemSettings: Boolean = false,
    val isAutoBrightness: Boolean = false,
    val isWindowFallbackOnly: Boolean = true
)

/**
 * Real Android quick-control helper for screen brightness, display, sound, Wi-Fi, Hotspot, and Bluetooth settings.
 * Writes system brightness when ACTION_MANAGE_WRITE_SETTINGS permission is granted and applies
 * an immediate window-level brightness preview on the active Activity window.
 */
object SystemQuickControlHelper {

    fun readBrightnessState(context: Context): BrightnessUiState {
        val canWrite = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        val raw = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 190)
        }.getOrDefault(190)
        val mode = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
        }.getOrDefault(Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        val percent = ((raw.coerceIn(10, 255) - 10) * 100f / 245f).toInt().coerceIn(5, 100)
        return BrightnessUiState(
            percent = percent,
            canWriteSystemSettings = canWrite,
            isAutoBrightness = mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            isWindowFallbackOnly = !canWrite
        )
    }

    fun applyBrightnessPercent(context: Context, activity: Activity?, percent: Int): BrightnessUiState {
        val clamped = percent.coerceIn(5, 100)
        val brightnessInt = (10 + (clamped / 100f) * 245f).toInt().coerceIn(10, 255)
        val canWrite = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

        if (canWrite) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    brightnessInt
                )
            }
        }

        activity?.let { act ->
            runCatching {
                val lp = act.window.attributes
                lp.screenBrightness = (clamped / 100f).coerceIn(0.05f, 1.0f)
                act.window.attributes = lp
            }
        }

        return BrightnessUiState(
            percent = clamped,
            canWriteSystemSettings = canWrite,
            isAutoBrightness = false,
            isWindowFallbackOnly = !canWrite
        )
    }

    fun openWriteSettingsPermission(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun toggleWifiOrOpenSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return openIntentSafe(context, Settings.Panel.ACTION_WIFI)
                || openIntentSafe(context, Settings.ACTION_WIFI_SETTINGS)
        }
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm != null) {
            val toggled = runCatching {
                wm.isWifiEnabled = !wm.isWifiEnabled
                true
            }.getOrDefault(false)
            if (toggled) return true
        }
        return openIntentSafe(context, Settings.ACTION_WIFI_SETTINGS)
    }

    fun openHotspotSettings(context: Context): Boolean {
        return openIntentSafe(context, "android.settings.TETHER_SETTINGS")
            || openIntentSafe(context, Settings.ACTION_WIRELESS_SETTINGS)
            || openIntentSafe(context, Settings.ACTION_SETTINGS)
    }

    fun supportsDirectWifiToggle(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    fun openDisplaySettings(context: Context): Boolean {
        return openIntentSafe(context, Settings.ACTION_DISPLAY_SETTINGS)
            || openIntentSafe(context, Settings.ACTION_SETTINGS)
    }

    fun openSoundSettings(context: Context): Boolean {
        return openIntentSafe(context, Settings.ACTION_SOUND_SETTINGS)
            || openIntentSafe(context, Settings.ACTION_SETTINGS)
    }

    fun openBluetoothSettings(context: Context): Boolean {
        return openIntentSafe(context, Settings.ACTION_BLUETOOTH_SETTINGS)
            || openIntentSafe(context, Settings.ACTION_SETTINGS)
    }

    private fun openIntentSafe(context: Context, action: String): Boolean {
        return try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) == null) return false
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
