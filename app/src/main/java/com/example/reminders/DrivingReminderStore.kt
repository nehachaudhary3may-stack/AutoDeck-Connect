package com.example.reminders

import android.content.Context

/**
 * Local offline storage for Driving Reminder history, active break-session timer state,
 * and a fast snapshot of the Driving Reminder configuration for background WorkManager checks.
 */
class DrivingReminderStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun readHistory(): List<DrivingReminderHistoryEntry> =
        DrivingReminderCodec.decodeHistory(prefs.getString(KEY_HISTORY_JSON, null))

    @Synchronized
    fun appendHistory(entry: DrivingReminderHistoryEntry): List<DrivingReminderHistoryEntry> {
        val next = (listOf(entry) + readHistory()).take(MAX_HISTORY_ENTRIES)
        prefs.edit().putString(KEY_HISTORY_JSON, DrivingReminderCodec.encodeHistory(next)).apply()
        return next
    }

    @Synchronized
    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY_JSON).apply()
    }

    @Synchronized
    fun readBreakTimer(): BreakTimerState = BreakTimerState(
        isRunning = prefs.getBoolean(KEY_BREAK_RUNNING, false),
        intervalMinutes = prefs.getInt(KEY_BREAK_INTERVAL_MIN, 120).coerceIn(15, 360),
        startedEpochMs = prefs.getLong(KEY_BREAK_STARTED_MS, 0L),
        accumulatedElapsedMs = prefs.getLong(KEY_BREAK_ACCUMULATED_MS, 0L),
        lastAlertedCycle = prefs.getInt(KEY_BREAK_ALERTED_CYCLE, 0)
    )

    @Synchronized
    fun writeBreakTimer(state: BreakTimerState) {
        prefs.edit()
            .putBoolean(KEY_BREAK_RUNNING, state.isRunning)
            .putInt(KEY_BREAK_INTERVAL_MIN, state.intervalMinutes.coerceIn(15, 360))
            .putLong(KEY_BREAK_STARTED_MS, state.startedEpochMs)
            .putLong(KEY_BREAK_ACCUMULATED_MS, state.accumulatedElapsedMs)
            .putInt(KEY_BREAK_ALERTED_CYCLE, state.lastAlertedCycle)
            .apply()
    }

    @Synchronized
    fun readConfigSnapshot(): DrivingReminderCentreConfig =
        DrivingReminderCodec.decodeConfig(prefs.getString(KEY_CONFIG_SNAPSHOT_JSON, null))

    @Synchronized
    fun writeConfigSnapshot(config: DrivingReminderCentreConfig) {
        prefs.edit()
            .putString(KEY_CONFIG_SNAPSHOT_JSON, DrivingReminderCodec.encodeConfig(config))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_driving_reminder_centre"
        private const val KEY_HISTORY_JSON = "history_entries_json"
        private const val KEY_BREAK_RUNNING = "break_is_running"
        private const val KEY_BREAK_INTERVAL_MIN = "break_interval_minutes"
        private const val KEY_BREAK_STARTED_MS = "break_started_epoch_ms"
        private const val KEY_BREAK_ACCUMULATED_MS = "break_accumulated_elapsed_ms"
        private const val KEY_BREAK_ALERTED_CYCLE = "break_last_alerted_cycle"
        private const val KEY_CONFIG_SNAPSHOT_JSON = "config_snapshot_json"
        private const val MAX_HISTORY_ENTRIES = 120
    }
}
