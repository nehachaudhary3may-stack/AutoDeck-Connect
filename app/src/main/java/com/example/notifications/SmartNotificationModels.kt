package com.example.notifications

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local on-device representation of a live Android status bar notification captured via
 * [com.example.media.AutoDeckNotificationListenerService].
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
    val category: String? = null
)

data class SmartNotificationUiState(
    val isEnabled: Boolean = true,
    val hasNotificationAccess: Boolean = false,
    val hideSensitivePreviews: Boolean = false,
    val allowAllApps: Boolean = true,
    val allowedPackages: Set<String> = emptySet(),
    val visibleNotifications: List<SmartNotificationItem> = emptyList(),
    val rawNotificationCount: Int = 0
) {
    val count: Int get() = visibleNotifications.size
}

/**
 * Pure Kotlin notification filtering, privacy masking, and timestamp formatting logic.
 */
object SmartNotificationEngine {

    /**
     * Filters raw device notifications for automotive relevance and user app-selection rules:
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
                // Never clutter the panel with AutoDeck's own foreground wake-word notification
                if (item.packageName == selfPackageName) return@filter false
                // Skip empty silent placeholders that have neither title nor message text
                if (item.title.isBlank() && item.text.isBlank()) return@filter false
                // Respect user's app allow-list when selective filtering is enabled
                if (!allowAllApps && item.packageName !in allowedPackages) return@filter false
                true
            }
            .sortedByDescending { it.postTimeMs }
            .toList()
    }

    /**
     * Returns either the real message preview or a local privacy-protected placeholder
     * depending on [hideSensitivePreviews].
     */
    fun resolveMessagePreview(
        item: SmartNotificationItem,
        hideSensitivePreviews: Boolean,
        hiddenPlaceholder: String
    ): String {
        if (hideSensitivePreviews) {
            return hiddenPlaceholder
        }
        return item.text.trim()
    }

    /**
     * Formats notification arrival time concisely for glanceable in-car reading.
     */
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
