package com.example.reminders

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

enum class DrivingReminderCategory(
    val key: String,
    val label: String,
    val subtitle: String
) {
    BREAK("break", "Driving Break", "Rest stops & fatigue checks"),
    DOCUMENT("document", "Document", "PUC, insurance, RC & permits"),
    SERVICING("servicing", "Servicing", "Oil, battery, tyres & maintenance"),
    SAFETY_CHECK("safety_check", "Safety Check", "Pre-trip lights, tyres & wipers"),
    FUEL_TOLL("fuel_toll", "Fuel & Toll", "Refuelling & FASTag balance"),
    CUSTOM("custom", "Custom", "Personal driving reminders");

    companion object {
        fun fromKey(key: String?): DrivingReminderCategory =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CUSTOM
    }
}

enum class DrivingReminderScheduleType(
    val key: String,
    val label: String
) {
    MANUAL("manual", "Manual"),
    ONE_TIME_DATE("one_time_date", "One-Time Date & Time"),
    DAILY_TIME("daily_time", "Daily"),
    WEEKLY_TIME("weekly_time", "Weekly"),
    BREAK_INTERVAL("break_interval", "Break Interval");

    companion object {
        fun fromKey(key: String?): DrivingReminderScheduleType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: MANUAL
    }
}

enum class DrivingReminderPriority(
    val key: String,
    val label: String
) {
    NORMAL("normal", "Normal"),
    HIGH("high", "High");

    companion object {
        fun fromKey(key: String?): DrivingReminderPriority =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

@Immutable
data class DrivingReminderItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val category: DrivingReminderCategory = DrivingReminderCategory.SAFETY_CHECK,
    val scheduleType: DrivingReminderScheduleType = DrivingReminderScheduleType.MANUAL,
    val enabled: Boolean = true,
    val priority: DrivingReminderPriority = DrivingReminderPriority.NORMAL,
    val intervalMinutes: Int = 120,
    val scheduledDateIso: String = "",
    val hour: Int = 8,
    val minute: Int = 0,
    val dayOfWeek: Int = DayOfWeek.SUNDAY.value,
    val lastCompletedEpochMs: Long = 0L,
    val lastTriggeredEpochMs: Long = 0L,
    val snoozedUntilEpochMs: Long = 0L,
    val isPreset: Boolean = false
) {
    fun sanitized(): DrivingReminderItem = copy(
        id = id.trim().ifBlank { UUID.randomUUID().toString() },
        title = title.trim().take(60).ifBlank { "Driving Check" },
        notes = notes.trim().take(200),
        intervalMinutes = intervalMinutes.coerceIn(15, 360),
        scheduledDateIso = scheduledDateIso.trim().take(16),
        hour = hour.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59),
        dayOfWeek = dayOfWeek.coerceIn(1, 7)
    )

    fun isSnoozedAt(nowEpochMillis: Long): Boolean = snoozedUntilEpochMs > nowEpochMillis
}

enum class DrivingReminderHistoryOutcome(
    val key: String,
    val label: String
) {
    TRIGGERED("triggered", "Triggered"),
    NOTIFICATION_POSTED("notification_posted", "Notified"),
    NOTIFICATION_BLOCKED("notification_blocked", "Permission Needed"),
    DEFERRED_MOVING("deferred_moving", "Deferred (Moving)"),
    COMPLETED("completed", "Completed"),
    SNOOZED("snoozed", "Snoozed"),
    UPDATED("updated", "Updated");

    companion object {
        fun fromKey(key: String?): DrivingReminderHistoryOutcome =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: TRIGGERED
    }
}

@Immutable
data class DrivingReminderHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val reminderId: String,
    val title: String,
    val category: DrivingReminderCategory,
    val outcome: DrivingReminderHistoryOutcome,
    val detail: String = "",
    val timestampEpochMs: Long = System.currentTimeMillis()
)

@Immutable
data class BreakTimerState(
    val isRunning: Boolean = false,
    val intervalMinutes: Int = 120,
    val startedEpochMs: Long = 0L,
    val accumulatedElapsedMs: Long = 0L,
    val lastAlertedCycle: Int = 0
) {
    fun elapsedMillisAt(nowEpochMillis: Long): Long {
        val liveDelta = if (isRunning && startedEpochMs > 0L) {
            (nowEpochMillis - startedEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return (accumulatedElapsedMs + liveDelta).coerceAtLeast(0L)
    }

    fun targetDurationMillis(): Long = intervalMinutes.coerceIn(15, 360) * 60_000L

    fun remainingMillisAt(nowEpochMillis: Long): Long =
        (targetDurationMillis() - elapsedMillisAt(nowEpochMillis)).coerceAtLeast(0L)

    fun progressFractionAt(nowEpochMillis: Long): Float {
        val target = targetDurationMillis().toFloat().coerceAtLeast(1f)
        return (elapsedMillisAt(nowEpochMillis).toFloat() / target).coerceIn(0f, 1f)
    }

    fun isBreakDueAt(nowEpochMillis: Long): Boolean =
        elapsedMillisAt(nowEpochMillis) >= targetDurationMillis()
}

@Immutable
data class DrivingReminderCentreConfig(
    val drivingRemindersEnabled: Boolean = true,
    val suppressInteractiveAlertsWhileMoving: Boolean = true,
    val breakIntervalMinutes: Int = 120,
    val reminders: List<DrivingReminderItem> = defaultPresetTemplates()
) {
    fun sanitized(): DrivingReminderCentreConfig {
        val cleanReminders = reminders
            .map { it.sanitized() }
            .distinctBy { it.id }
            .take(50)
        return copy(
            breakIntervalMinutes = breakIntervalMinutes.coerceIn(15, 360),
            reminders = cleanReminders
        )
    }

    companion object {
        val BREAK_INTERVAL_PRESETS_MIN = listOf(30, 60, 90, 120, 150, 180)

        /**
         * Disabled configurable starter templates for useful driving checks.
         * Never creates fake overdue alerts or fake Vehicle Care documents.
         */
        fun defaultPresetTemplates(): List<DrivingReminderItem> = listOf(
            DrivingReminderItem(
                id = "preset_break_rest",
                title = "Long-Drive Rest Break",
                notes = "Stretch, hydrate, and rest your eyes on longer journeys.",
                category = DrivingReminderCategory.BREAK,
                scheduleType = DrivingReminderScheduleType.BREAK_INTERVAL,
                enabled = false,
                priority = DrivingReminderPriority.HIGH,
                intervalMinutes = 120,
                isPreset = true
            ),
            DrivingReminderItem(
                id = "preset_tyre_pressure",
                title = "Weekly Tyre Pressure Check",
                notes = "Check cold tyre pressure across all 4 tyres and spare.",
                category = DrivingReminderCategory.SAFETY_CHECK,
                scheduleType = DrivingReminderScheduleType.WEEKLY_TIME,
                enabled = false,
                priority = DrivingReminderPriority.NORMAL,
                hour = 8,
                minute = 30,
                dayOfWeek = DayOfWeek.SUNDAY.value,
                isPreset = true
            ),
            DrivingReminderItem(
                id = "preset_pretrip_walkaround",
                title = "Pre-Trip Lights & Wipers Check",
                notes = "Quick check of headlamps, brake lights, wipers, and washer fluid.",
                category = DrivingReminderCategory.SAFETY_CHECK,
                scheduleType = DrivingReminderScheduleType.DAILY_TIME,
                enabled = false,
                priority = DrivingReminderPriority.NORMAL,
                hour = 8,
                minute = 0,
                isPreset = true
            ),
            DrivingReminderItem(
                id = "preset_fastag_fuel",
                title = "Check Fuel & FASTag Balance",
                notes = "Verify fuel range and toll tag balance before highway trips.",
                category = DrivingReminderCategory.FUEL_TOLL,
                scheduleType = DrivingReminderScheduleType.MANUAL,
                enabled = false,
                priority = DrivingReminderPriority.NORMAL,
                isPreset = true
            )
        )
    }
}

object DrivingReminderSafetyPolicy {
    /**
     * Suppresses distracting interactive popups whenever the vehicle is moving.
     * Motion always takes priority so AutoDeck never displays interactive alerts while driving.
     */
    fun shouldSuppressInteractiveAlert(
        isVehicleMoving: Boolean,
        suppressWhileMovingEnabled: Boolean = true
    ): Boolean = isVehicleMoving || (isVehicleMoving && suppressWhileMovingEnabled)
}

object DrivingReminderSchedulerMath {
    private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())

    fun computeNextTriggerEpochMs(
        item: DrivingReminderItem,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!item.enabled) return null
        val nowZdt = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId)
        return when (item.scheduleType) {
            DrivingReminderScheduleType.MANUAL,
            DrivingReminderScheduleType.BREAK_INTERVAL -> null

            DrivingReminderScheduleType.ONE_TIME_DATE -> {
                val date = runCatching { LocalDate.parse(item.scheduledDateIso.trim()) }.getOrNull() ?: return null
                val time = LocalTime.of(item.hour.coerceIn(0, 23), item.minute.coerceIn(0, 59))
                val trigger = ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli()
                if (trigger > item.lastCompletedEpochMs && trigger > item.lastTriggeredEpochMs) {
                    trigger
                } else {
                    null
                }
            }

            DrivingReminderScheduleType.DAILY_TIME -> {
                val time = LocalTime.of(item.hour.coerceIn(0, 23), item.minute.coerceIn(0, 59))
                var candidate = ZonedDateTime.of(nowZdt.toLocalDate(), time, zoneId)
                if (!candidate.toInstant().toEpochMilli().let { it > nowEpochMillis }) {
                    candidate = candidate.plusDays(1)
                }
                candidate.toInstant().toEpochMilli()
            }

            DrivingReminderScheduleType.WEEKLY_TIME -> {
                val targetDow = DayOfWeek.of(item.dayOfWeek.coerceIn(1, 7))
                val time = LocalTime.of(item.hour.coerceIn(0, 23), item.minute.coerceIn(0, 59))
                val daysAhead = (targetDow.value - nowZdt.dayOfWeek.value + 7) % 7
                var candidate = ZonedDateTime.of(nowZdt.toLocalDate().plusDays(daysAhead.toLong()), time, zoneId)
                if (candidate.toInstant().toEpochMilli() <= nowEpochMillis) {
                    candidate = candidate.plusWeeks(1)
                }
                candidate.toInstant().toEpochMilli()
            }
        }
    }

    /**
     * Checks whether a time-based reminder is currently due since its most recent scheduled slot,
     * respecting completion, snooze, and prior trigger timestamps.
     */
    fun isTimeBasedDueNow(
        item: DrivingReminderItem,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (!item.enabled || item.isSnoozedAt(nowEpochMillis)) return false
        val nowZdt = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId)
        val scheduledTime = LocalTime.of(item.hour.coerceIn(0, 23), item.minute.coerceIn(0, 59))

        return when (item.scheduleType) {
            DrivingReminderScheduleType.MANUAL,
            DrivingReminderScheduleType.BREAK_INTERVAL -> false

            DrivingReminderScheduleType.ONE_TIME_DATE -> {
                val date = runCatching { LocalDate.parse(item.scheduledDateIso.trim()) }.getOrNull() ?: return false
                val targetMs = ZonedDateTime.of(date, scheduledTime, zoneId).toInstant().toEpochMilli()
                nowEpochMillis >= targetMs &&
                    item.lastCompletedEpochMs < targetMs &&
                    item.lastTriggeredEpochMs < targetMs
            }

            DrivingReminderScheduleType.DAILY_TIME -> {
                val todaySlotMs = ZonedDateTime.of(nowZdt.toLocalDate(), scheduledTime, zoneId)
                    .toInstant().toEpochMilli()
                nowEpochMillis >= todaySlotMs &&
                    item.lastCompletedEpochMs < todaySlotMs &&
                    item.lastTriggeredEpochMs < todaySlotMs
            }

            DrivingReminderScheduleType.WEEKLY_TIME -> {
                val targetDow = DayOfWeek.of(item.dayOfWeek.coerceIn(1, 7))
                val daysSince = (nowZdt.dayOfWeek.value - targetDow.value + 7) % 7
                val latestSlotMs = ZonedDateTime.of(nowZdt.toLocalDate().minusDays(daysSince.toLong()), scheduledTime, zoneId)
                    .toInstant().toEpochMilli()
                nowEpochMillis >= latestSlotMs &&
                    item.lastCompletedEpochMs < latestSlotMs &&
                    item.lastTriggeredEpochMs < latestSlotMs
            }
        }
    }

    fun formatScheduleSummary(
        item: DrivingReminderItem,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val timeText = LocalTime.of(item.hour.coerceIn(0, 23), item.minute.coerceIn(0, 59)).format(TIME_FMT)
        return when (item.scheduleType) {
            DrivingReminderScheduleType.MANUAL -> "Manual check"
            DrivingReminderScheduleType.BREAK_INTERVAL -> "Every ${formatIntervalMinutes(item.intervalMinutes)} while driving"
            DrivingReminderScheduleType.DAILY_TIME -> "Daily at $timeText"
            DrivingReminderScheduleType.WEEKLY_TIME -> {
                val dow = DayOfWeek.of(item.dayOfWeek.coerceIn(1, 7))
                val dayLabel = dow.name.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
                "Every $dayLabel at $timeText"
            }
            DrivingReminderScheduleType.ONE_TIME_DATE -> {
                val date = runCatching { LocalDate.parse(item.scheduledDateIso.trim()) }.getOrNull()
                if (date != null) {
                    "${date.format(DATE_FMT)} at $timeText"
                } else {
                    "Date not set"
                }
            }
        }
    }

    fun formatIntervalMinutes(minutes: Int): String {
        val m = minutes.coerceAtLeast(1)
        val hours = m / 60
        val rem = m % 60
        return when {
            hours == 0 -> "${rem}m"
            rem == 0 -> "${hours}h"
            else -> "${hours}h ${rem}m"
        }
    }

    fun formatDurationClock(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1_000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

object DrivingReminderCodec {
    fun encodeConfig(config: DrivingReminderCentreConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("enabled", clean.drivingRemindersEnabled)
            put("suppressMoving", clean.suppressInteractiveAlertsWhileMoving)
            put("breakMin", clean.breakIntervalMinutes)
            put("reminders", JSONArray().apply {
                clean.reminders.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("notes", item.notes)
                        put("category", item.category.key)
                        put("scheduleType", item.scheduleType.key)
                        put("enabled", item.enabled)
                        put("priority", item.priority.key)
                        put("intervalMinutes", item.intervalMinutes)
                        put("scheduledDateIso", item.scheduledDateIso)
                        put("hour", item.hour)
                        put("minute", item.minute)
                        put("dayOfWeek", item.dayOfWeek)
                        put("lastCompletedEpochMs", item.lastCompletedEpochMs)
                        put("lastTriggeredEpochMs", item.lastTriggeredEpochMs)
                        put("snoozedUntilEpochMs", item.snoozedUntilEpochMs)
                        put("isPreset", item.isPreset)
                    })
                }
            })
        }.toString()
    }

    fun decodeConfig(rawJson: String?): DrivingReminderCentreConfig {
        if (rawJson.isNullOrBlank()) return DrivingReminderCentreConfig()
        return runCatching {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("reminders")
            val reminders = if (arr != null) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id").trim()
                        val title = o.optString("title").trim()
                        if (id.isEmpty() || title.isEmpty()) continue
                        add(
                            DrivingReminderItem(
                                id = id,
                                title = title,
                                notes = o.optString("notes", ""),
                                category = DrivingReminderCategory.fromKey(o.optString("category")),
                                scheduleType = DrivingReminderScheduleType.fromKey(o.optString("scheduleType")),
                                enabled = o.optBoolean("enabled", true),
                                priority = DrivingReminderPriority.fromKey(o.optString("priority")),
                                intervalMinutes = o.optInt("intervalMinutes", 120),
                                scheduledDateIso = o.optString("scheduledDateIso", ""),
                                hour = o.optInt("hour", 8),
                                minute = o.optInt("minute", 0),
                                dayOfWeek = o.optInt("dayOfWeek", DayOfWeek.SUNDAY.value),
                                lastCompletedEpochMs = o.optLong("lastCompletedEpochMs", 0L),
                                lastTriggeredEpochMs = o.optLong("lastTriggeredEpochMs", 0L),
                                snoozedUntilEpochMs = o.optLong("snoozedUntilEpochMs", 0L),
                                isPreset = o.optBoolean("isPreset", false)
                            )
                        )
                    }
                }
            } else {
                DrivingReminderCentreConfig.defaultPresetTemplates()
            }
            DrivingReminderCentreConfig(
                drivingRemindersEnabled = root.optBoolean("enabled", true),
                suppressInteractiveAlertsWhileMoving = root.optBoolean("suppressMoving", true),
                breakIntervalMinutes = root.optInt("breakMin", 120),
                reminders = reminders
            ).sanitized()
        }.getOrElse { DrivingReminderCentreConfig() }
    }

    fun encodeHistory(entries: List<DrivingReminderHistoryEntry>): String {
        val arr = JSONArray()
        entries.take(120).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("rid", e.reminderId)
                    put("t", e.title)
                    put("c", e.category.key)
                    put("o", e.outcome.key)
                    put("d", e.detail)
                    put("ts", e.timestampEpochMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeHistory(rawJson: String?): List<DrivingReminderHistoryEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("t").trim()
                    if (title.isEmpty()) continue
                    add(
                        DrivingReminderHistoryEntry(
                            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                            reminderId = o.optString("rid", ""),
                            title = title,
                            category = DrivingReminderCategory.fromKey(o.optString("c")),
                            outcome = DrivingReminderHistoryOutcome.fromKey(o.optString("o")),
                            detail = o.optString("d", ""),
                            timestampEpochMs = o.optLong("ts", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.timestampEpochMs }
        }.getOrDefault(emptyList())
    }
}
