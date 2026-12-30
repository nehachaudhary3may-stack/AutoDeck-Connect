package com.example.usage

import androidx.compose.runtime.Immutable
import com.example.launcher.InstalledApp
import java.util.Locale

enum class AppUsageCategory(
    val key: String,
    val label: String
) {
    ALL("all", "All"),
    NAVIGATION("navigation", "Navigation"),
    MEDIA("media", "Media"),
    COMMUNICATION("communication", "Communication"),
    UTILITIES("utilities", "Utilities"),
    OTHER("other", "Other")
}

enum class AppUsageRange(
    val key: String,
    val label: String,
    val windowMs: Long
) {
    TODAY("today", "Today", 24L * 60L * 60L * 1000L),
    LAST_7_DAYS("7d", "7 Days", 7L * 24L * 60L * 60L * 1000L),
    LAST_30_DAYS("30d", "30 Days", 30L * 24L * 60L * 60L * 1000L)
}

enum class AppUsageSortOrder(
    val key: String,
    val label: String
) {
    MOST_USED("most_used", "Most Used"),
    RECENT("recent", "Recently Used"),
    NAME_AZ("name_az", "Name A–Z")
}

@Immutable
data class InstalledAppUsageEntry(
    val app: InstalledApp,
    val category: AppUsageCategory,
    /** Foreground duration in ms; strictly null when Usage Access is not granted or unavailable. */
    val foregroundTimeMs: Long? = null,
    /** Last time used epoch ms; strictly null when Usage Access is not granted or never recorded. */
    val lastTimeUsedMs: Long? = null,
    /** Launch events count observed via UsageEvents; strictly null when unavailable. */
    val launchCount: Int? = null
) {
    val hasRecordedUsage: Boolean
        get() = (foregroundTimeMs ?: 0L) > 0L || (launchCount ?: 0) > 0
}

@Immutable
data class AppUsageSnapshot(
    val hasUsageAccess: Boolean = false,
    val range: AppUsageRange = AppUsageRange.LAST_7_DAYS,
    val entries: List<InstalledAppUsageEntry> = emptyList(),
    val frequentApps: List<InstalledAppUsageEntry> = emptyList(),
    val totalForegroundTimeMs: Long? = null,
    val activeAppCount: Int = 0,
    val errorMessage: String? = null,
    val collectedAtMs: Long = 0L
)

object AppUsageAnalytics {

    fun classifyCategory(
        androidCategory: Int,
        packageName: String,
        label: String
    ): AppUsageCategory {
        // Android 8+ (API 26+) official ApplicationInfo.CATEGORY_* values (fully supported on Android 10)
        when (androidCategory) {
            android.content.pm.ApplicationInfo.CATEGORY_MAPS -> return AppUsageCategory.NAVIGATION
            android.content.pm.ApplicationInfo.CATEGORY_AUDIO,
            android.content.pm.ApplicationInfo.CATEGORY_VIDEO,
            android.content.pm.ApplicationInfo.CATEGORY_GAME -> return AppUsageCategory.MEDIA
            android.content.pm.ApplicationInfo.CATEGORY_SOCIAL,
            android.content.pm.ApplicationInfo.CATEGORY_NEWS -> return AppUsageCategory.COMMUNICATION
            android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY,
            android.content.pm.ApplicationInfo.CATEGORY_IMAGE -> return AppUsageCategory.UTILITIES
        }

        val token = "${packageName.lowercase(Locale.ROOT)} ${label.lowercase(Locale.ROOT)}"
        return when {
            NAVIGATION_HINTS.any { token.contains(it) } -> AppUsageCategory.NAVIGATION
            MEDIA_HINTS.any { token.contains(it) } -> AppUsageCategory.MEDIA
            COMMUNICATION_HINTS.any { token.contains(it) } -> AppUsageCategory.COMMUNICATION
            UTILITY_HINTS.any { token.contains(it) } -> AppUsageCategory.UTILITIES
            else -> AppUsageCategory.OTHER
        }
    }

    fun filterAndSort(
        entries: List<InstalledAppUsageEntry>,
        query: String,
        category: AppUsageCategory,
        sortOrder: AppUsageSortOrder,
        hasUsageAccess: Boolean
    ): List<InstalledAppUsageEntry> {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        val effectiveSort = if (!hasUsageAccess && sortOrder != AppUsageSortOrder.NAME_AZ) {
            AppUsageSortOrder.NAME_AZ
        } else {
            sortOrder
        }

        return entries
            .asSequence()
            .filter { category == AppUsageCategory.ALL || it.category == category }
            .filter {
                trimmed.isEmpty() ||
                    it.app.label.lowercase(Locale.ROOT).contains(trimmed) ||
                    it.app.packageName.lowercase(Locale.ROOT).contains(trimmed) ||
                    it.category.label.lowercase(Locale.ROOT).contains(trimmed)
            }
            .sortedWith(
                when (effectiveSort) {
                    AppUsageSortOrder.MOST_USED ->
                        compareByDescending<InstalledAppUsageEntry> { it.foregroundTimeMs ?: -1L }
                            .thenByDescending { it.launchCount ?: -1 }
                            .thenByDescending { it.lastTimeUsedMs ?: -1L }
                            .thenBy { it.app.label.lowercase(Locale.ROOT) }
                    AppUsageSortOrder.RECENT ->
                        compareByDescending<InstalledAppUsageEntry> { it.lastTimeUsedMs ?: -1L }
                            .thenByDescending { it.foregroundTimeMs ?: -1L }
                            .thenBy { it.app.label.lowercase(Locale.ROOT) }
                    AppUsageSortOrder.NAME_AZ ->
                        compareBy { it.app.label.lowercase(Locale.ROOT) }
                }
            )
            .toList()
    }

    fun computeFrequentApps(
        entries: List<InstalledAppUsageEntry>,
        hasUsageAccess: Boolean,
        limit: Int = 6
    ): List<InstalledAppUsageEntry> {
        if (!hasUsageAccess) return emptyList()
        return entries
            .filter { it.hasRecordedUsage }
            .sortedWith(
                compareByDescending<InstalledAppUsageEntry> { it.foregroundTimeMs ?: 0L }
                    .thenByDescending { it.launchCount ?: 0 }
                    .thenByDescending { it.lastTimeUsedMs ?: 0L }
            )
            .take(limit)
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0m"
        val totalMinutes = durationMs / 60_000L
        if (totalMinutes < 1L) return "< 1m"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatLastUsed(lastTimeUsedMs: Long?, nowMs: Long): String {
        if (lastTimeUsedMs == null || lastTimeUsedMs <= 0L) return "No recent use"
        val diffMs = (nowMs - lastTimeUsedMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 2L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days < 30L -> "${days}d ago"
            else -> "30d+ ago"
        }
    }

    private val NAVIGATION_HINTS = listOf(
        "maps", "waze", "navigation", "gps", "sygic", "here", "osmand", "mappls", "navi", "carplay", "androidauto", "headunit", "zlink"
    )
    private val MEDIA_HINTS = listOf(
        "spotify", "music", "audio", "radio", "youtube", "vlc", "mxplayer", "video", "podcast", "gaana", "wynk", "jiosaavn", "netflix", "prime", "gallery", "photo"
    )
    private val COMMUNICATION_HINTS = listOf(
        "phone", "dialer", "telecom", "call", "whatsapp", "telegram", "signal", "sms", "mms", "message", "contact", "mail", "gmail"
    )
    private val UTILITY_HINTS = listOf(
        "settings", "chrome", "browser", "firefox", "file", "manager", "camera", "clock", "calendar", "calculator", "weather", "bluetooth", "systemui", "equalizer", "sound", "update", "store"
    )
}
