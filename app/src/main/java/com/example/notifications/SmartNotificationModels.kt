package com.example.notifications

import com.example.data.DocumentExpiryStatus
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleMaintenanceTracker
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NotificationSourceCategory(val key: String, val label: String) {
    DOCUMENT("document", "Documents"),
    MAINTENANCE("maintenance", "Maintenance"),
    CONNECTIVITY("connectivity", "Connectivity"),
    MUSIC("music", "Music"),
    SYSTEM("system", "System"),
    APP("app", "Apps");

    companion object {
        fun fromKey(key: String?): NotificationSourceCategory =
            entries.firstOrNull { it.key == key } ?: APP
    }
}

enum class NotificationPriority(val weight: Int) {
    HIGH(3),
    NORMAL(2),
    LOW(1)
}

data class NotificationCategoryPreferences(
    val showDocumentAlerts: Boolean = true,
    val showMaintenanceAlerts: Boolean = true,
    val showConnectivityAlerts: Boolean = true,
    val showMusicAlerts: Boolean = true,
    val showSystemAlerts: Boolean = true,
    val showAppAlerts: Boolean = true
) {
    fun isEnabled(category: NotificationSourceCategory): Boolean = when (category) {
        NotificationSourceCategory.DOCUMENT -> showDocumentAlerts
        NotificationSourceCategory.MAINTENANCE -> showMaintenanceAlerts
        NotificationSourceCategory.CONNECTIVITY -> showConnectivityAlerts
        NotificationSourceCategory.MUSIC -> showMusicAlerts
        NotificationSourceCategory.SYSTEM -> showSystemAlerts
        NotificationSourceCategory.APP -> showAppAlerts
    }

    fun toggle(category: NotificationSourceCategory, enabled: Boolean): NotificationCategoryPreferences =
        when (category) {
            NotificationSourceCategory.DOCUMENT -> copy(showDocumentAlerts = enabled)
            NotificationSourceCategory.MAINTENANCE -> copy(showMaintenanceAlerts = enabled)
            NotificationSourceCategory.CONNECTIVITY -> copy(showConnectivityAlerts = enabled)
            NotificationSourceCategory.MUSIC -> copy(showMusicAlerts = enabled)
            NotificationSourceCategory.SYSTEM -> copy(showSystemAlerts = enabled)
            NotificationSourceCategory.APP -> copy(showAppAlerts = enabled)
        }
}

data class NotificationHistoryEntry(
    val dedupKey: String,
    val category: NotificationSourceCategory,
    val priority: NotificationPriority,
    val appName: String,
    val title: String,
    val message: String,
    val timestampMs: Long
)

/**
 * Local on-device representation of an AutoDeck or Android status bar notification.
 * Never transmitted off-device.
 */
data class SmartNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long,
    val isClearable: Boolean,
    val isOngoing: Boolean,
    val category: String? = null,
    val sourceCategory: NotificationSourceCategory = NotificationSourceCategory.APP,
    val priority: NotificationPriority = NotificationPriority.NORMAL,
    val dedupKey: String = "",
    val isInternalAutoDeck: Boolean = false
) {
    val effectiveDedupKey: String
        get() = dedupKey.ifBlank { "${sourceCategory.key}|$packageName|${title.trim()}|${text.trim()}" }
}

data class SmartNotificationUiState(
    val isEnabled: Boolean = true,
    val hasNotificationAccess: Boolean = false,
    val hasPostNotificationsPermission: Boolean = true,
    val hideSensitivePreviews: Boolean = false,
    val allowAllApps: Boolean = true,
    val allowedPackages: Set<String> = emptySet(),
    val categoryPreferences: NotificationCategoryPreferences = NotificationCategoryPreferences(),
    val visibleNotifications: List<SmartNotificationItem> = emptyList(),
    val rawNotificationCount: Int = 0,
    val history: List<NotificationHistoryEntry> = emptyList()
) {
    val count: Int get() = visibleNotifications.size
    val priorityCount: Int get() = visibleNotifications.count { it.priority == NotificationPriority.HIGH }
}

object NotificationStorageCodec {

    fun encodeHistory(entries: List<NotificationHistoryEntry>): String {
        val arr = JSONArray()
        entries.take(40).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("dk", entry.dedupKey)
                    put("cat", entry.category.key)
                    put("pri", entry.priority.name)
                    put("app", entry.appName)
                    put("title", entry.title)
                    put("msg", entry.message)
                    put("ts", entry.timestampMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeHistory(rawJson: String?): List<NotificationHistoryEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val priority = runCatching {
                        NotificationPriority.valueOf(obj.optString("pri"))
                    }.getOrDefault(NotificationPriority.NORMAL)
                    add(
                        NotificationHistoryEntry(
                            dedupKey = obj.optString("dk"),
                            category = NotificationSourceCategory.fromKey(obj.optString("cat")),
                            priority = priority,
                            appName = obj.optString("app"),
                            title = obj.optString("title"),
                            message = obj.optString("msg"),
                            timestampMs = obj.optLong("ts")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Pure Kotlin notification synthesis, deduplication, priority sorting, and formatting logic.
 */
object SmartNotificationEngine {

    /**
     * Synthesizes real on-device AutoDeck alerts (Vehicle documents, maintenance, connectivity,
     * active music, and system status) without fabricating telemetry.
     */
    fun buildInternalAlerts(
        selfPackageName: String,
        vehicleProfile: VehicleProfile,
        systemStatus: SystemStatusState,
        mediaState: MediaUiState,
        usbStorageCount: Int,
        bluetoothDeviceName: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): List<SmartNotificationItem> {
        val items = mutableListOf<SmartNotificationItem>()

        // 1. Vehicle Document Reminders
        val docSummary = VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile, nowEpochMillis = nowMs)
        docSummary.activeAlerts.forEach { alert ->
            val priority = when {
                alert.status == DocumentExpiryStatus.EXPIRED ||
                    alert.status == DocumentExpiryStatus.EXPIRES_TODAY -> NotificationPriority.HIGH
                alert.daysRemaining <= 7L -> NotificationPriority.HIGH
                else -> NotificationPriority.NORMAL
            }
            val dedup = "doc:${alert.documentId}:${alert.expiryDate}:${alert.status.name}"
            items.add(
                SmartNotificationItem(
                    key = "internal_$dedup",
                    packageName = selfPackageName,
                    appName = "Vehicle Care",
                    title = "${alert.documentTitle} Expiry",
                    text = alert.message,
                    postTimeMs = nowMs,
                    isClearable = true,
                    isOngoing = false,
                    sourceCategory = NotificationSourceCategory.DOCUMENT,
                    priority = priority,
                    dedupKey = dedup,
                    isInternalAutoDeck = true
                )
            )
        }

        // 2. Maintenance Reminders (pending oil/battery/tyres/service checks)
        val maintenance = VehicleMaintenanceTracker.buildSnapshot(vehicleProfile)
        maintenance.allReminders
            .filterNot { it.isCompleted }
            .take(4)
            .forEach { rem ->
                val isUrgent = rem.dueDate.contains("overdue", ignoreCase = true) ||
                    rem.dueDate.contains("due", ignoreCase = true)
                val dedup = "maint:${rem.id}:${rem.dueDate}"
                items.add(
                    SmartNotificationItem(
                        key = "internal_$dedup",
                        packageName = selfPackageName,
                        appName = "Maintenance (${rem.category})",
                        title = rem.title,
                        text = rem.dueDate.ifBlank { "Scheduled vehicle maintenance check" },
                        postTimeMs = nowMs - 1_000L,
                        isClearable = true,
                        isOngoing = false,
                        sourceCategory = NotificationSourceCategory.MAINTENANCE,
                        priority = if (isUrgent) NotificationPriority.HIGH else NotificationPriority.NORMAL,
                        dedupKey = dedup,
                        isInternalAutoDeck = true
                    )
                )
            }

        // 3. Connectivity Alerts (genuine state only)
        if (systemStatus.isBluetoothConnected) {
            val btTarget = bluetoothDeviceName.ifBlank { "Paired Phone" }
            val dedup = "conn:bt:$btTarget"
            items.add(
                SmartNotificationItem(
                    key = "internal_$dedup",
                    packageName = selfPackageName,
                    appName = "Connectivity",
                    title = "Bluetooth Connected",
                    text = "$btTarget connected for calls & media",
                    postTimeMs = nowMs - 2_000L,
                    isClearable = true,
                    isOngoing = true,
                    sourceCategory = NotificationSourceCategory.CONNECTIVITY,
                    priority = NotificationPriority.LOW,
                    dedupKey = dedup,
                    isInternalAutoDeck = true
                )
            )
        }
        if (usbStorageCount > 0) {
            val dedup = "conn:usb:$usbStorageCount"
            items.add(
                SmartNotificationItem(
                    key = "internal_$dedup",
                    packageName = selfPackageName,
                    appName = "USB Storage",
                    title = "$usbStorageCount USB Drive${if (usbStorageCount > 1) "s" else ""} Ready",
                    text = "Available for music, video & offline map packages",
                    postTimeMs = nowMs - 3_000L,
                    isClearable = true,
                    isOngoing = true,
                    sourceCategory = NotificationSourceCategory.CONNECTIVITY,
                    priority = NotificationPriority.LOW,
                    dedupKey = dedup,
                    isInternalAutoDeck = true
                )
            )
        }

        // 4. Music Information (active session only)
        if (mediaState.isActiveSession && mediaState.trackTitle.isNotBlank()) {
            val src = mediaState.activeAppLabel.ifBlank { "Media Player" }
            val stateWord = if (mediaState.isPlaying) "Playing" else "Paused"
            val dedup = "music:${mediaState.trackTitle}:${mediaState.artistName}:$stateWord"
            items.add(
                SmartNotificationItem(
                    key = "internal_$dedup",
                    packageName = selfPackageName,
                    appName = src,
                    title = "$stateWord: ${mediaState.trackTitle}",
                    text = listOf(mediaState.artistName, mediaState.albumName)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    postTimeMs = nowMs - 4_000L,
                    isClearable = true,
                    isOngoing = mediaState.isPlaying,
                    sourceCategory = NotificationSourceCategory.MUSIC,
                    priority = NotificationPriority.LOW,
                    dedupKey = dedup,
                    isInternalAutoDeck = true
                )
            )
        }

        // 5. System Notifications (genuine battery/network states)
        if (systemStatus.isBatteryPresent && systemStatus.batteryPercent <= 15 && !systemStatus.isBatteryCharging) {
            val dedup = "sys:low_battery:${systemStatus.batteryPercent / 5}"
            items.add(
                SmartNotificationItem(
                    key = "internal_$dedup",
                    packageName = selfPackageName,
                    appName = "System Power",
                    title = "Low Device Battery (${systemStatus.batteryPercent}%)",
                    text = "Connect power to avoid head-unit standby shutdown.",
                    postTimeMs = nowMs,
                    isClearable = true,
                    isOngoing = false,
                    sourceCategory = NotificationSourceCategory.SYSTEM,
                    priority = NotificationPriority.HIGH,
                    dedupKey = dedup,
                    isInternalAutoDeck = true
                )
            )
        }

        return items
    }

    /**
     * Merges AutoDeck internal alerts + Android status-bar notifications, applies category & app filters,
     * removes dismissed and duplicate items, and orders Priority (HIGH) alerts first then newest.
     */
    fun mergeAndDeduplicate(
        internalAlerts: List<SmartNotificationItem>,
        deviceNotifications: List<SmartNotificationItem>,
        dismissedDedupKeys: Set<String>,
        selfPackageName: String,
        allowAllApps: Boolean,
        allowedPackages: Set<String>,
        categoryPreferences: NotificationCategoryPreferences
    ): List<SmartNotificationItem> {
        val filteredDevice = filterNotifications(
            raw = deviceNotifications,
            selfPackageName = selfPackageName,
            allowAllApps = allowAllApps,
            allowedPackages = allowedPackages
        ).map { item ->
            val inferredCategory = when {
                item.category == "transport" || item.category == "msg" -> NotificationSourceCategory.APP
                item.packageName.contains("bluetooth") || item.packageName.contains("wifi") ->
                    NotificationSourceCategory.CONNECTIVITY
                else -> item.sourceCategory
            }
            val inferredPriority = if (item.category == "alarm" || item.category == "err") {
                NotificationPriority.HIGH
            } else {
                item.priority
            }
            item.copy(sourceCategory = inferredCategory, priority = inferredPriority)
        }

        val combined = internalAlerts + filteredDevice
        val seenKeys = LinkedHashSet<String>()
        val deduped = mutableListOf<SmartNotificationItem>()

        for (item in combined) {
            if (!categoryPreferences.isEnabled(item.sourceCategory)) continue
            val dKey = item.effectiveDedupKey
            if (dKey in dismissedDedupKeys) continue
            if (seenKeys.add(dKey)) {
                deduped.add(item)
            }
        }

        return deduped.sortedWith(
            compareByDescending<SmartNotificationItem> { it.priority.weight }
                .thenByDescending { it.postTimeMs }
        )
    }

    fun recordToHistory(
        existing: List<NotificationHistoryEntry>,
        activeItems: List<SmartNotificationItem>,
        maxEntries: Int = 40
    ): List<NotificationHistoryEntry> {
        if (activeItems.isEmpty()) return existing
        val existingSet = existing.map { "${it.dedupKey}|${it.title}|${it.message}" }.toHashSet()
        val newEntries = activeItems.mapNotNull { item ->
            val sig = "${item.effectiveDedupKey}|${item.title}|${item.text}"
            if (sig in existingSet) {
                null
            } else {
                existingSet.add(sig)
                NotificationHistoryEntry(
                    dedupKey = item.effectiveDedupKey,
                    category = item.sourceCategory,
                    priority = item.priority,
                    appName = item.appName,
                    title = item.title,
                    message = item.text,
                    timestampMs = item.postTimeMs
                )
            }
        }
        if (newEntries.isEmpty()) return existing
        return (newEntries + existing)
            .sortedByDescending { it.timestampMs }
            .take(maxEntries)
    }

    /**
     * Filters raw Android status-bar notifications for automotive relevance and user app-selection rules:
     * - Excludes AutoDeck's own ongoing service notification
     * - Applies allowed-app filtering when [allowAllApps] is false
     * - Sorts newest first
     */
    fun filterNotifications(
        raw: List<SmartNotificationItem>,
        selfPackageName: String,
        allowAllApps: Boolean,
        allowedPackages: Set<String>
    ): List<SmartNotificationItem> {
        return raw
            .asSequence()
            .filter { item ->
                if (item.packageName == selfPackageName) return@filter false
                if (item.title.isBlank() && item.text.isBlank()) return@filter false
                if (!allowAllApps && item.packageName !in allowedPackages) return@filter false
                true
            }
            .sortedByDescending { it.postTimeMs }
            .toList()
    }

    fun resolveMessagePreview(
        item: SmartNotificationItem,
        hideSensitivePreviews: Boolean,
        hiddenPlaceholder: String
    ): String {
        if (hideSensitivePreviews && !item.isInternalAutoDeck) {
            return hiddenPlaceholder
        }
        return item.text.trim()
    }

    fun formatNotificationTime(
        postTimeMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault()
    ): String {
        if (postTimeMs <= 0L) return ""
        val diffMs = (nowMs - postTimeMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            minutes < 24L * 60L -> SimpleDateFormat("HH:mm", locale).format(Date(postTimeMs))
            else -> SimpleDateFormat("dd MMM, HH:mm", locale).format(Date(postTimeMs))
        }
    }
}
