package com.example.automation

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.drivemode.DrivingModeId
import com.example.ui.theme.AutoDeckThemeId
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AutomationTriggerType(
    val key: String,
    val label: String,
    val subtitle: String,
    val caveat: String? = null
) {
    HEAD_UNIT_START(
        key = "head_unit_start",
        label = "When AutoDeck Starts",
        subtitle = "Runs when the launcher opens or after reboot unlock"
    ),
    BLUETOOTH_CONNECTED(
        key = "bt_connected",
        label = "Bluetooth Connected",
        subtitle = "Runs on live Android Bluetooth ACL connection"
    ),
    BLUETOOTH_DISCONNECTED(
        key = "bt_disconnected",
        label = "Bluetooth Disconnected",
        subtitle = "Runs on live Android Bluetooth ACL disconnect"
    ),
    USB_STORAGE_ATTACHED(
        key = "usb_attached",
        label = "USB Storage Detected",
        subtitle = "Runs when USB media mounts or attaches"
    ),
    USB_STORAGE_REMOVED(
        key = "usb_removed",
        label = "USB Storage Removed",
        subtitle = "Runs when USB storage ejects or detaches"
    ),
    SCHEDULED_TIME(
        key = "scheduled_time",
        label = "At Selected Time",
        subtitle = "Daily local schedule powered by Jetpack WorkManager",
        caveat = "Android Doze may shift exact delivery by a few minutes when idle."
    ),
    POWER_CONNECTED(
        key = "power_connected",
        label = "External Power Connected",
        subtitle = "Runs on Android ACTION_POWER_CONNECTED broadcast",
        caveat = "Hardwired head units may not emit charging state changes."
    ),
    NETWORK_ONLINE(
        key = "network_online",
        label = "Network Connected",
        subtitle = "Runs when Wi-Fi or mobile internet becomes active"
    );

    companion object {
        fun fromKey(key: String?): AutomationTriggerType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: HEAD_UNIT_START
    }
}

enum class AutomationActionType(
    val key: String,
    val label: String,
    val subtitle: String
) {
    OPEN_SCREEN(
        key = "open_screen",
        label = "Open Screen",
        subtitle = "Navigate to a selected AutoDeck dashboard or module"
    ),
    APPLY_THEME(
        key = "apply_theme",
        label = "Apply Theme",
        subtitle = "Switch AutoDeck to a chosen Day/Night or OEM theme"
    ),
    APPLY_DRIVING_MODE(
        key = "apply_driving_mode",
        label = "Activate Driving Mode",
        subtitle = "Switch to a configured Smart Driving Mode profile"
    ),
    REFRESH_USB_MEDIA(
        key = "refresh_usb_media",
        label = "Refresh Media Library",
        subtitle = "Rescan connected USB drives in AutoDeck Music"
    ),
    SHOW_CONNECTIVITY_STATUS(
        key = "show_connectivity",
        label = "Show Connectivity Status",
        subtitle = "Display live Bluetooth, Wi-Fi & USB status summary"
    ),
    SET_BRIGHTNESS(
        key = "set_brightness",
        label = "Set Brightness",
        subtitle = "Adjust screen brightness (requires Modify System Settings)"
    ),
    SHOW_NOTICE(
        key = "show_notice",
        label = "Show In-App Notice",
        subtitle = "Display a custom reminder or status banner inside AutoDeck"
    );

    companion object {
        fun fromKey(key: String?): AutomationActionType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SHOW_NOTICE
    }
}

enum class AutomationScreenTarget(val key: String, val label: String) {
    DASHBOARD("dashboard", "Home Dashboard"),
    WIDGET_DASHBOARD("widget_dashboard", "Widget Dashboard"),
    MAPS("maps", "AutoDeck Maps"),
    USB_MUSIC("usb_music", "USB Music Player"),
    USB_FILE_CENTRE("usb_file_centre", "USB File Centre"),
    CONNECTIVITY("connectivity", "Connectivity Centre"),
    DRIVE_MODE("drive_mode", "Drive Mode Cockpit"),
    TRIP_COMPUTER("trip_computer", "Trip Computer"),
    JOURNEY_JOURNAL("journey_journal", "Journey Journal"),
    AMBIENT_STUDIO("ambient_studio", "Ambient Theme Studio");

    companion object {
        fun fromKey(key: String?): AutomationScreenTarget =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: DASHBOARD
    }
}

@Immutable
data class UnavailableTriggerInfo(
    val title: String,
    val reason: String
)

@Immutable
data class AutomationRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isEnabled: Boolean = true,
    val triggerType: AutomationTriggerType = AutomationTriggerType.HEAD_UNIT_START,
    val scheduledHour: Int = 19,
    val scheduledMinute: Int = 0,
    val actionType: AutomationActionType = AutomationActionType.OPEN_SCREEN,
    val actionParam: String = AutomationScreenTarget.DASHBOARD.key,
    val actionMessage: String = "",
    val lastRunAtEpochMs: Long? = null,
    val lastRunSuccess: Boolean? = null,
    val lastRunSummary: String = "",
    val runCount: Int = 0
) {
    fun sanitized(): AutomationRule = copy(
        name = name.trim().take(48).ifBlank { "Untitled Rule" },
        scheduledHour = scheduledHour.coerceIn(0, 23),
        scheduledMinute = scheduledMinute.coerceIn(0, 59),
        actionMessage = actionMessage.trim().take(120),
        runCount = runCount.coerceAtLeast(0)
    )

    fun triggerSummary(): String = when (triggerType) {
        AutomationTriggerType.SCHEDULED_TIME ->
            String.format(Locale.US, "Daily at %02d:%02d", scheduledHour, scheduledMinute)
        else -> triggerType.label
    }

    fun actionSummary(): String = when (actionType) {
        AutomationActionType.OPEN_SCREEN -> "Open ${AutomationScreenTarget.fromKey(actionParam).label}"
        AutomationActionType.APPLY_THEME -> "Theme: ${AutoDeckThemeId.fromKey(actionParam).displayName}"
        AutomationActionType.APPLY_DRIVING_MODE -> "Mode: ${DrivingModeId.fromKey(actionParam).title}"
        AutomationActionType.REFRESH_USB_MEDIA -> "Refresh USB Music Library"
        AutomationActionType.SHOW_CONNECTIVITY_STATUS -> "Show Bluetooth/Wi-Fi/USB Status"
        AutomationActionType.SET_BRIGHTNESS -> "Brightness ${actionParam.toIntOrNull()?.coerceIn(10, 100) ?: 70}%"
        AutomationActionType.SHOW_NOTICE -> if (actionMessage.isNotBlank()) "Notice: $actionMessage" else "Show Notice"
    }
}

@Immutable
data class AutomationHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val ruleId: String,
    val ruleName: String,
    val triggerLabel: String,
    val actionLabel: String,
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val succeeded: Boolean,
    val message: String,
    val source: String
)

@Immutable
data class AutomationPendingCommand(
    val ruleId: String,
    val ruleName: String,
    val actionType: AutomationActionType,
    val actionParam: String,
    val actionMessage: String,
    val queuedAtEpochMs: Long
)

@Immutable
data class SmartAutomationUiState(
    val rules: List<AutomationRule> = emptyList(),
    val history: List<AutomationHistoryEntry> = emptyList(),
    val lastNotice: String? = null,
    val lastError: String? = null
) {
    val enabledCount: Int get() = rules.count { it.isEnabled }
    val errorCount: Int get() = history.count { !it.succeeded }
}

object SmartAutomationCatalog {

    val starterTemplates: List<AutomationRule> = listOf(
        AutomationRule(
            id = "tpl_start_widgets",
            name = "Start on Widget Dashboard",
            isEnabled = true,
            triggerType = AutomationTriggerType.HEAD_UNIT_START,
            actionType = AutomationActionType.OPEN_SCREEN,
            actionParam = AutomationScreenTarget.WIDGET_DASHBOARD.key
        ),
        AutomationRule(
            id = "tpl_bt_status",
            name = "Show Connectivity on Bluetooth",
            isEnabled = true,
            triggerType = AutomationTriggerType.BLUETOOTH_CONNECTED,
            actionType = AutomationActionType.SHOW_CONNECTIVITY_STATUS,
            actionParam = ""
        ),
        AutomationRule(
            id = "tpl_usb_refresh",
            name = "Refresh Media on USB Attach",
            isEnabled = true,
            triggerType = AutomationTriggerType.USB_STORAGE_ATTACHED,
            actionType = AutomationActionType.REFRESH_USB_MEDIA,
            actionParam = ""
        ),
        AutomationRule(
            id = "tpl_night_theme",
            name = "Night Theme at 19:00",
            isEnabled = true,
            triggerType = AutomationTriggerType.SCHEDULED_TIME,
            scheduledHour = 19,
            scheduledMinute = 0,
            actionType = AutomationActionType.APPLY_THEME,
            actionParam = AutoDeckThemeId.OBSIDIAN_COBALT.key
        )
    )

    val unavailableTriggers: List<UnavailableTriggerInfo> = listOf(
        UnavailableTriggerInfo(
            title = "Ignition / ACC Wire Signal",
            reason = "Requires head-unit MCU or CAN-bus broadcast not exposed by standard Android 10 APIs."
        ),
        UnavailableTriggerInfo(
            title = "Reverse Gear / R-Cam Wire",
            reason = "Vendor-specific MCU hardware signal; standard Android apps cannot read gear state."
        ),
        UnavailableTriggerInfo(
            title = "Headlights / Illumination Wire",
            reason = "Requires an aftermarket ILL wire interface or CAN decoder. Use Scheduled Time instead."
        ),
        UnavailableTriggerInfo(
            title = "Door Open / Boot / Lock State",
            reason = "OEM body control module (BCM) data is unavailable without CAN-bus hardware."
        ),
        UnavailableTriggerInfo(
            title = "Fuel Level / Low Fuel Alert",
            reason = "No fuel tank sensor API exists on Android head units without an OBD-II adapter."
        ),
        UnavailableTriggerInfo(
            title = "Engine RPM & Coolant Temp",
            reason = "Requires a paired OBD-II / ELM327 reader; not built into standard head units."
        ),
        UnavailableTriggerInfo(
            title = "TPMS Tyre Pressure Sensors",
            reason = "Requires external RF/BLE TPMS receivers with proprietary protocols."
        ),
        UnavailableTriggerInfo(
            title = "Parking Brake / Handbrake Wire",
            reason = "Hardware BRAKE input is handled by the MCU firmware and hidden from standard apps."
        )
    )
}

object SmartAutomationSchedulerMath {
    /**
     * Computes milliseconds until the next local occurrence of [hour]:[minute].
     * Always returns a strictly positive delay >= 60_000 ms (or exact remaining ms if > 1s).
     */
    fun computeInitialDelayMs(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 1_000L) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "Never"
        return runCatching {
            SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()).format(Date(epochMs))
        }.getOrDefault("")
    }
}

class SmartAutomationStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRules(): List<AutomationRule> = decodeRules(prefs.getString(KEY_RULES, null))

    fun saveRules(rules: List<AutomationRule>) {
        prefs.edit().putString(KEY_RULES, encodeRules(rules)).apply()
    }

    fun loadHistory(): List<AutomationHistoryEntry> = decodeHistory(prefs.getString(KEY_HISTORY, null))

    fun saveHistory(history: List<AutomationHistoryEntry>) {
        val capped = history.take(MAX_HISTORY_ENTRIES)
        prefs.edit().putString(KEY_HISTORY, encodeHistory(capped)).apply()
    }

    fun appendHistory(entry: AutomationHistoryEntry): List<AutomationHistoryEntry> {
        val updated = (listOf(entry) + loadHistory()).take(MAX_HISTORY_ENTRIES)
        saveHistory(updated)
        return updated
    }

    fun enqueuePendingCommand(command: AutomationPendingCommand) {
        val existing = loadPendingCommands().toMutableList()
        existing.add(command)
        prefs.edit().putString(KEY_PENDING_COMMANDS, encodePendingCommands(existing.takeLast(12))).apply()
    }

    fun drainPendingCommands(): List<AutomationPendingCommand> {
        val items = loadPendingCommands()
        if (items.isNotEmpty()) {
            prefs.edit().remove(KEY_PENDING_COMMANDS).apply()
        }
        return items
    }

    private fun loadPendingCommands(): List<AutomationPendingCommand> =
        decodePendingCommands(prefs.getString(KEY_PENDING_COMMANDS, null))

    companion object {
        private const val PREFS_NAME = "autodeck_smart_automation"
        private const val KEY_RULES = "rules_json"
        private const val KEY_HISTORY = "history_json"
        private const val KEY_PENDING_COMMANDS = "pending_commands_json"
        const val MAX_HISTORY_ENTRIES = 50
        const val MAX_RULES = 30

        fun encodeRules(rules: List<AutomationRule>): String {
            val arr = JSONArray()
            rules.take(MAX_RULES).forEach { r ->
                val clean = r.sanitized()
                arr.put(
                    JSONObject().apply {
                        put("id", clean.id)
                        put("name", clean.name)
                        put("enabled", clean.isEnabled)
                        put("trigger", clean.triggerType.key)
                        put("hour", clean.scheduledHour)
                        put("minute", clean.scheduledMinute)
                        put("action", clean.actionType.key)
                        put("param", clean.actionParam)
                        put("message", clean.actionMessage)
                        put("lastRunAt", clean.lastRunAtEpochMs ?: -1L)
                        put("lastRunSuccess", if (clean.lastRunSuccess == null) -1 else if (clean.lastRunSuccess) 1 else 0)
                        put("lastRunSummary", clean.lastRunSummary)
                        put("runCount", clean.runCount)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeRules(rawJson: String?): List<AutomationRule> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val lastAt = obj.optLong("lastRunAt", -1L).takeIf { it > 0L }
                        val lastOkInt = obj.optInt("lastRunSuccess", -1)
                        val lastOk = when (lastOkInt) {
                            1 -> true
                            0 -> false
                            else -> null
                        }
                        add(
                            AutomationRule(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                name = obj.optString("name", "Untitled Rule"),
                                isEnabled = obj.optBoolean("enabled", true),
                                triggerType = AutomationTriggerType.fromKey(obj.optString("trigger")),
                                scheduledHour = obj.optInt("hour", 19),
                                scheduledMinute = obj.optInt("minute", 0),
                                actionType = AutomationActionType.fromKey(obj.optString("action")),
                                actionParam = obj.optString("param", ""),
                                actionMessage = obj.optString("message", ""),
                                lastRunAtEpochMs = lastAt,
                                lastRunSuccess = lastOk,
                                lastRunSummary = obj.optString("lastRunSummary", ""),
                                runCount = obj.optInt("runCount", 0)
                            ).sanitized()
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeHistory(history: List<AutomationHistoryEntry>): String {
            val arr = JSONArray()
            history.take(MAX_HISTORY_ENTRIES).forEach { h ->
                arr.put(
                    JSONObject().apply {
                        put("id", h.id)
                        put("ruleId", h.ruleId)
                        put("ruleName", h.ruleName)
                        put("triggerLabel", h.triggerLabel)
                        put("actionLabel", h.actionLabel)
                        put("timestamp", h.timestampEpochMs)
                        put("succeeded", h.succeeded)
                        put("message", h.message)
                        put("source", h.source)
                    }
                )
            }
            return arr.toString()
        }

        fun decodeHistory(rawJson: String?): List<AutomationHistoryEntry> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            AutomationHistoryEntry(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                ruleId = obj.optString("ruleId"),
                                ruleName = obj.optString("ruleName", "Rule"),
                                triggerLabel = obj.optString("triggerLabel"),
                                actionLabel = obj.optString("actionLabel"),
                                timestampEpochMs = obj.optLong("timestamp", 0L),
                                succeeded = obj.optBoolean("succeeded", true),
                                message = obj.optString("message"),
                                source = obj.optString("source", "Live Event")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        private fun encodePendingCommands(items: List<AutomationPendingCommand>): String {
            val arr = JSONArray()
            items.forEach { cmd ->
                arr.put(
                    JSONObject().apply {
                        put("ruleId", cmd.ruleId)
                        put("ruleName", cmd.ruleName)
                        put("action", cmd.actionType.key)
                        put("param", cmd.actionParam)
                        put("message", cmd.actionMessage)
                        put("ts", cmd.queuedAtEpochMs)
                    }
                )
            }
            return arr.toString()
        }

        private fun decodePendingCommands(rawJson: String?): List<AutomationPendingCommand> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            AutomationPendingCommand(
                                ruleId = obj.optString("ruleId"),
                                ruleName = obj.optString("ruleName"),
                                actionType = AutomationActionType.fromKey(obj.optString("action")),
                                actionParam = obj.optString("param"),
                                actionMessage = obj.optString("message"),
                                queuedAtEpochMs = obj.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
