package com.example.boot

import android.content.Context
import android.os.Build

/**
 * Direct-boot aware persistence store (uses device-protected storage on API 24+) so
 * [com.example.startup.BootCompletedReceiver] can record boot detection and guard against
 * repeated launches even before credential-encrypted storage is unlocked.
 */
class BootManagerStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        appContext.createDeviceProtectedStorageContext()
    } else {
        appContext
    }).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): BootManagerConfig =
        BootManagerCodec.decode(prefs.getString(KEY_CONFIG_JSON, null))

    fun save(config: BootManagerConfig) {
        prefs.edit()
            .putString(KEY_CONFIG_JSON, BootManagerCodec.encode(config))
            .apply()
    }

    fun recordBootDetected(action: String, bootCount: Int, nowMs: Long = System.currentTimeMillis()): BootManagerConfig {
        val current = load()
        val detail = if (bootCount >= 0) {
            "Detected $action (boot #$bootCount)"
        } else {
            "Detected $action"
        }
        val log = BootLogEvent(
            timestampMs = nowMs,
            action = action,
            targetLabel = "Head Unit",
            status = BootStatusKind.SUCCESS,
            detail = detail
        )
        val updated = current.copy(
            lastBootTimestampMs = nowMs,
            lastBootAction = action,
            lastBootCount = bootCount,
            recentLogs = listOf(log) + current.recentLogs
        ).sanitized()
        save(updated)
        return updated
    }

    fun recordLastScreen(route: String?) {
        val label = friendlyScreenLabel(route) ?: return
        val cleanRoute = route?.substringBefore("?")?.trim().orEmpty()
        if (cleanRoute.isBlank()) return
        val current = load()
        if (current.lastScreenRoute == cleanRoute && current.lastScreenLabel == label) return
        save(current.copy(lastScreenRoute = cleanRoute, lastScreenLabel = label))
    }

    fun appendLog(event: BootLogEvent): BootManagerConfig {
        val current = load()
        val updated = current.copy(
            recentLogs = listOf(event) + current.recentLogs
        ).sanitized()
        save(updated)
        return updated
    }

    fun clearLogs(): BootManagerConfig {
        val current = load()
        val updated = current.copy(recentLogs = emptyList())
        save(updated)
        return updated
    }

    fun recordLaunchStamp(targetKey: String, bootCount: Int, nowMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putLong(stampTimeKey(targetKey), nowMs)
            .putInt(stampBootKey(targetKey), bootCount)
            .apply()
    }

    fun shouldSkipDuplicate(
        targetKey: String,
        bootCount: Int,
        cooldownMinutes: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val lastMs = prefs.getLong(stampTimeKey(targetKey), 0L)
        val lastBoot = prefs.getInt(stampBootKey(targetKey), -99)
        return shouldSuppressDuplicateLaunch(
            lastLaunchMs = lastMs,
            nowMs = nowMs,
            currentBootCount = bootCount,
            lastLaunchBootCount = lastBoot,
            cooldownMinutes = cooldownMinutes
        )
    }

    fun hasExecutedSessionQueueForBoot(bootCount: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        val lastMs = prefs.getLong(KEY_SESSION_QUEUE_TIME, 0L)
        val lastBoot = prefs.getInt(KEY_SESSION_QUEUE_BOOT, -99)
        return shouldSuppressDuplicateLaunch(
            lastLaunchMs = lastMs,
            nowMs = nowMs,
            currentBootCount = bootCount,
            lastLaunchBootCount = lastBoot,
            cooldownMinutes = 3
        )
    }

    fun markSessionQueueExecuted(bootCount: Int, nowMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putLong(KEY_SESSION_QUEUE_TIME, nowMs)
            .putInt(KEY_SESSION_QUEUE_BOOT, bootCount)
            .apply()
    }

    private fun stampTimeKey(targetKey: String): String = "launch_time_${targetKey.hashCode()}"
    private fun stampBootKey(targetKey: String): String = "launch_boot_${targetKey.hashCode()}"

    companion object {
        private const val PREFS_NAME = "autodeck_boot_manager_prefs"
        private const val KEY_CONFIG_JSON = "boot_manager_config_json"
        private const val KEY_SESSION_QUEUE_TIME = "session_queue_last_time_ms"
        private const val KEY_SESSION_QUEUE_BOOT = "session_queue_last_boot_count"
    }
}
