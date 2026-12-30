package com.example.boot

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

enum class BootBehaviorMode(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    AUTO_OPEN(
        key = "auto_open",
        displayName = "Auto-Open After Boot",
        subtitle = "Attempt automatic launch when permitted by Android & head-unit settings"
    ),
    MANUAL_ONLY(
        key = "manual_only",
        displayName = "Manual Startup Only",
        subtitle = "Log boot events only and run startup apps when you tap Start"
    );

    companion object {
        fun fromKey(key: String?): BootBehaviorMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: AUTO_OPEN
    }
}

enum class BootTargetKind(val key: String, val label: String) {
    AUTODECK_SCREEN("autodeck_screen", "AutoDeck"),
    INSTALLED_APP("installed_app", "App");

    companion object {
        fun fromKey(key: String?): BootTargetKind =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: INSTALLED_APP
    }
}

enum class BootStatusKind(val label: String) {
    SUCCESS("Launched"),
    BLOCKED_BY_OS("OS Blocked"),
    SKIPPED_DUPLICATE("Skipped"),
    APP_NOT_FOUND("Missing"),
    FAILED("Failed");

    companion object {
        fun fromName(raw: String?): BootStatusKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: FAILED
    }
}

@Immutable
data class BootStartupEntry(
    val id: String,
    val label: String,
    val target: String,
    val kind: BootTargetKind,
    val enabled: Boolean = true,
    val priority: Int = 1,
    val delaySeconds: Int = 0
)

@Immutable
data class BootLogEvent(
    val timestampMs: Long,
    val action: String,
    val targetLabel: String,
    val status: BootStatusKind,
    val detail: String
)

@Immutable
data class BootSystemDiagnostics(
    val androidVersionLabel: String,
    val sdkInt: Int,
    val isDefaultHomeLauncher: Boolean,
    val hasReceiveBootPermission: Boolean,
    val canDrawOverlays: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val backgroundLaunchRestricted: Boolean,
    val troubleshootingNotes: List<String>
) {
    val canReliableAutoStart: Boolean
        get() = hasReceiveBootPermission && (isDefaultHomeLauncher || !backgroundLaunchRestricted || canDrawOverlays)
}

@Immutable
data class BootManagerConfig(
    val behaviorMode: BootBehaviorMode = BootBehaviorMode.AUTO_OPEN,
    val autoOpenAutoDeckOnBoot: Boolean = true,
    val startupDelaySeconds: Int = 5,
    val resumeLastScreen: Boolean = true,
    val preventDuplicateLaunch: Boolean = true,
    val duplicateCooldownMinutes: Int = 3,
    val startupEntries: List<BootStartupEntry> = emptyList(),
    val lastScreenRoute: String = "dashboard",
    val lastScreenLabel: String = "Dashboard",
    val lastBootTimestampMs: Long = 0L,
    val lastBootAction: String = "",
    val lastBootCount: Int = -1,
    val recentLogs: List<BootLogEvent> = emptyList()
) {
    fun sanitized(): BootManagerConfig {
        val normalizedEntries = startupEntries
            .filter { it.id.isNotBlank() && it.target.isNotBlank() }
            .sortedBy { it.priority }
            .mapIndexed { idx, item ->
                item.copy(
                    priority = idx + 1,
                    delaySeconds = item.delaySeconds.coerceIn(0, 60),
                    label = item.label.trim().ifBlank { item.target }
                )
            }
        return copy(
            startupDelaySeconds = startupDelaySeconds.coerceIn(0, 60),
            duplicateCooldownMinutes = duplicateCooldownMinutes.coerceIn(1, 30),
            startupEntries = normalizedEntries,
            lastScreenRoute = lastScreenRoute.trim().ifBlank { "dashboard" },
            lastScreenLabel = lastScreenLabel.trim().ifBlank { "Dashboard" },
            recentLogs = recentLogs.take(MAX_LOG_ENTRIES)
        )
    }

    companion object {
        const val MAX_LOG_ENTRIES = 25
        val delayPresetsSeconds = listOf(0, 3, 5, 10, 15, 30, 60)
        val cooldownPresetsMinutes = listOf(1, 3, 5, 10)
    }
}

data class BootResumableScreenOption(
    val route: String,
    val label: String
)

val supportedAutoDeckBootScreens: List<BootResumableScreenOption> = listOf(
    BootResumableScreenOption("dashboard", "Dashboard Home"),
    BootResumableScreenOption("music_source_selection", "Media Center"),
    BootResumableScreenOption("usb_music_player", "Music Player"),
    BootResumableScreenOption("fuel_station_finder", "Fuel Station Finder"),
    BootResumableScreenOption("parking_memory", "Find My Parking"),
    BootResumableScreenOption("ambient_sound_studio", "Ambient Sound Studio"),
    BootResumableScreenOption("clock_collection", "Clock Collection"),
    BootResumableScreenOption("emergency_info", "Emergency Info"),
    BootResumableScreenOption("vehicle_care", "Vehicle Care"),
    BootResumableScreenOption("budget_dashboard", "Expense Manager")
)

fun friendlyScreenLabel(route: String?): String? {
    val clean = route?.substringBefore("?")?.trim().orEmpty()
    if (clean.isBlank()) return null
    if (clean == "smart_boot_manager" || clean == "startup_experience_studio") return null
    return supportedAutoDeckBootScreens.firstOrNull { it.route == clean }?.label
}

fun sortedEnabledBootEntries(entries: List<BootStartupEntry>): List<BootStartupEntry> =
    entries.filter { it.enabled }.sortedBy { it.priority }

fun moveBootEntryPriority(
    entries: List<BootStartupEntry>,
    entryId: String,
    delta: Int
): List<BootStartupEntry> {
    val ordered = entries.sortedBy { it.priority }.toMutableList()
    val currentIndex = ordered.indexOfFirst { it.id == entryId }
    if (currentIndex < 0) return entries
    val targetIndex = (currentIndex + delta).coerceIn(0, ordered.lastIndex)
    if (targetIndex == currentIndex) return ordered.mapIndexed { idx, e -> e.copy(priority = idx + 1) }
    val item = ordered.removeAt(currentIndex)
    ordered.add(targetIndex, item)
    return ordered.mapIndexed { idx, e -> e.copy(priority = idx + 1) }
}

fun shouldSuppressDuplicateLaunch(
    lastLaunchMs: Long,
    nowMs: Long,
    currentBootCount: Int,
    lastLaunchBootCount: Int,
    cooldownMinutes: Int
): Boolean {
    if (lastLaunchMs <= 0L) return false
    if (currentBootCount >= 0 && lastLaunchBootCount == currentBootCount) {
        return true
    }
    val cooldownMs = cooldownMinutes.coerceAtLeast(1) * 60_000L
    return (nowMs - lastLaunchMs) in 0L until cooldownMs
}

object BootManagerCodec {
    fun encode(config: BootManagerConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("behaviorMode", clean.behaviorMode.key)
            put("autoOpenAutoDeckOnBoot", clean.autoOpenAutoDeckOnBoot)
            put("startupDelaySeconds", clean.startupDelaySeconds)
            put("resumeLastScreen", clean.resumeLastScreen)
            put("preventDuplicateLaunch", clean.preventDuplicateLaunch)
            put("duplicateCooldownMinutes", clean.duplicateCooldownMinutes)
            put("lastScreenRoute", clean.lastScreenRoute)
            put("lastScreenLabel", clean.lastScreenLabel)
            put("lastBootTimestampMs", clean.lastBootTimestampMs)
            put("lastBootAction", clean.lastBootAction)
            put("lastBootCount", clean.lastBootCount)

            val entriesJson = JSONArray()
            clean.startupEntries.forEach { entry ->
                entriesJson.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("label", entry.label)
                        put("target", entry.target)
                        put("kind", entry.kind.key)
                        put("enabled", entry.enabled)
                        put("priority", entry.priority)
                        put("delaySeconds", entry.delaySeconds)
                    }
                )
            }
            put("startupEntries", entriesJson)

            val logsJson = JSONArray()
            clean.recentLogs.forEach { log ->
                logsJson.put(
                    JSONObject().apply {
                        put("timestampMs", log.timestampMs)
                        put("action", log.action)
                        put("targetLabel", log.targetLabel)
                        put("status", log.status.name)
                        put("detail", log.detail)
                    }
                )
            }
            put("recentLogs", logsJson)
        }.toString()
    }

    fun decode(raw: String?): BootManagerConfig {
        if (raw.isNullOrBlank()) return BootManagerConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val entries = mutableListOf<BootStartupEntry>()
            val entriesArr = obj.optJSONArray("startupEntries")
            if (entriesArr != null) {
                for (i in 0 until entriesArr.length()) {
                    val e = entriesArr.optJSONObject(i) ?: continue
                    val id = e.optString("id").trim()
                    val target = e.optString("target").trim()
                    if (id.isBlank() || target.isBlank()) continue
                    entries.add(
                        BootStartupEntry(
                            id = id,
                            label = e.optString("label").trim().ifBlank { target },
                            target = target,
                            kind = BootTargetKind.fromKey(e.optString("kind")),
                            enabled = e.optBoolean("enabled", true),
                            priority = e.optInt("priority", i + 1),
                            delaySeconds = e.optInt("delaySeconds", 0)
                        )
                    )
                }
            }

            val logs = mutableListOf<BootLogEvent>()
            val logsArr = obj.optJSONArray("recentLogs")
            if (logsArr != null) {
                for (i in 0 until logsArr.length()) {
                    val l = logsArr.optJSONObject(i) ?: continue
                    logs.add(
                        BootLogEvent(
                            timestampMs = l.optLong("timestampMs", 0L),
                            action = l.optString("action", "BOOT"),
                            targetLabel = l.optString("targetLabel", "AutoDeck"),
                            status = BootStatusKind.fromName(l.optString("status")),
                            detail = l.optString("detail", "")
                        )
                    )
                }
            }

            BootManagerConfig(
                behaviorMode = BootBehaviorMode.fromKey(obj.optString("behaviorMode")),
                autoOpenAutoDeckOnBoot = obj.optBoolean("autoOpenAutoDeckOnBoot", true),
                startupDelaySeconds = obj.optInt("startupDelaySeconds", 5),
                resumeLastScreen = obj.optBoolean("resumeLastScreen", true),
                preventDuplicateLaunch = obj.optBoolean("preventDuplicateLaunch", true),
                duplicateCooldownMinutes = obj.optInt("duplicateCooldownMinutes", 3),
                startupEntries = entries,
                lastScreenRoute = obj.optString("lastScreenRoute", "dashboard"),
                lastScreenLabel = obj.optString("lastScreenLabel", "Dashboard"),
                lastBootTimestampMs = obj.optLong("lastBootTimestampMs", 0L),
                lastBootAction = obj.optString("lastBootAction", ""),
                lastBootCount = obj.optInt("lastBootCount", -1),
                recentLogs = logs
            ).sanitized()
        }.getOrElse { BootManagerConfig() }
    }
}
