package com.example.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.launcher.InstalledApp
import java.util.Calendar

/**
 * Lightweight, Android 10 (API 29) compatible collector for installed apps and optional
 * UsageStatsManager analytics. Strictly never invents statistics when permission is missing.
 */
object AppUsageCollector {

    private const val MAX_USAGE_EVENTS_SCAN = 12_000

    fun hasUsageAccess(context: Context): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun buildUsageAccessSettingsIntent(context: Context): Intent? {
        val pm = context.packageManager
        val packageSpecific = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (packageSpecific.resolveActivity(pm) != null) return packageSpecific

        val general = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (general.resolveActivity(pm) != null) return general

        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return appDetails.takeIf { it.resolveActivity(pm) != null }
    }

    fun collectSnapshot(
        context: Context,
        installedApps: List<InstalledApp>,
        range: AppUsageRange,
        nowMs: Long = System.currentTimeMillis()
    ): AppUsageSnapshot {
        val pm = context.packageManager
        val uniqueApps = installedApps.distinctBy { it.packageName }
        val categoryMap = uniqueApps.associate { app ->
            val androidCategory = runCatching {
                pm.getApplicationInfo(app.packageName, 0).category
            }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
            app.packageName to AppUsageAnalytics.classifyCategory(
                androidCategory = androidCategory,
                packageName = app.packageName,
                label = app.label
            )
        }

        val granted = hasUsageAccess(context)
        if (!granted) {
            val entries = uniqueApps
                .map { app ->
                    InstalledAppUsageEntry(
                        app = app,
                        category = categoryMap[app.packageName] ?: AppUsageCategory.OTHER,
                        foregroundTimeMs = null,
                        lastTimeUsedMs = null,
                        launchCount = null
                    )
                }
                .sortedBy { it.app.label.lowercase() }

            return AppUsageSnapshot(
                hasUsageAccess = false,
                range = range,
                entries = entries,
                frequentApps = emptyList(),
                totalForegroundTimeMs = null,
                activeAppCount = 0,
                errorMessage = null,
                collectedAtMs = nowMs
            )
        }

        val startMs = resolveStartTimeMs(range, nowMs)
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        if (usageStatsManager == null) {
            val fallbackEntries = uniqueApps.map { app ->
                InstalledAppUsageEntry(
                    app = app,
                    category = categoryMap[app.packageName] ?: AppUsageCategory.OTHER
                )
            }
            return AppUsageSnapshot(
                hasUsageAccess = true,
                range = range,
                entries = fallbackEntries,
                frequentApps = emptyList(),
                totalForegroundTimeMs = null,
                activeAppCount = 0,
                errorMessage = "UsageStatsManager is unavailable on this Android build.",
                collectedAtMs = nowMs
            )
        }

        return try {
            val interval = when (range) {
                AppUsageRange.TODAY -> UsageStatsManager.INTERVAL_DAILY
                AppUsageRange.LAST_7_DAYS -> UsageStatsManager.INTERVAL_WEEKLY
                AppUsageRange.LAST_30_DAYS -> UsageStatsManager.INTERVAL_MONTHLY
            }
            val rawStats = usageStatsManager.queryUsageStats(interval, startMs, nowMs).orEmpty()

            val foregroundByPkg = HashMap<String, Long>()
            val lastUsedByPkg = HashMap<String, Long>()
            for (stat in rawStats) {
                val pkg = stat.packageName ?: continue
                if (stat.lastTimeUsed in startMs..nowMs) {
                    val prevLast = lastUsedByPkg[pkg] ?: 0L
                    if (stat.lastTimeUsed > prevLast) {
                        lastUsedByPkg[pkg] = stat.lastTimeUsed
                    }
                } else if (stat.totalTimeInForeground <= 0L) {
                    continue
                }
                val fg = stat.totalTimeInForeground.coerceAtLeast(0L)
                if (fg > 0L) {
                    foregroundByPkg[pkg] = (foregroundByPkg[pkg] ?: 0L) + fg
                }
            }

            // Lightweight launch count scan capped at MAX_USAGE_EVENTS_SCAN for smooth Android 10 performance.
            val launchesByPkg = HashMap<String, Int>()
            runCatching {
                val events = usageStatsManager.queryEvents(startMs, nowMs)
                if (events != null) {
                    val event = UsageEvents.Event()
                    var scanned = 0
                    val targetEventType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        UsageEvents.Event.ACTIVITY_RESUMED
                    } else {
                        @Suppress("DEPRECATION")
                        UsageEvents.Event.MOVE_TO_FOREGROUND
                    }
                    while (events.hasNextEvent() && scanned < MAX_USAGE_EVENTS_SCAN) {
                        events.getNextEvent(event)
                        scanned++
                        if (event.eventType == targetEventType && !event.packageName.isNullOrBlank()) {
                            val pkg = event.packageName
                            launchesByPkg[pkg] = (launchesByPkg[pkg] ?: 0) + 1
                            val prevLast = lastUsedByPkg[pkg] ?: 0L
                            if (event.timeStamp > prevLast) {
                                lastUsedByPkg[pkg] = event.timeStamp
                            }
                        }
                    }
                }
            }

            val entries = uniqueApps.map { app ->
                val fg = foregroundByPkg[app.packageName] ?: 0L
                val lastUsed = lastUsedByPkg[app.packageName]?.takeIf { it > 0L }
                val launches = launchesByPkg[app.packageName] ?: 0
                InstalledAppUsageEntry(
                    app = app,
                    category = categoryMap[app.packageName] ?: AppUsageCategory.OTHER,
                    foregroundTimeMs = fg,
                    lastTimeUsedMs = lastUsed,
                    launchCount = launches
                )
            }

            val frequent = AppUsageAnalytics.computeFrequentApps(entries, hasUsageAccess = true, limit = 6)
            val totalFg = entries.sumOf { (it.foregroundTimeMs ?: 0L) }
            val activeCount = entries.count { it.hasRecordedUsage }

            AppUsageSnapshot(
                hasUsageAccess = true,
                range = range,
                entries = entries,
                frequentApps = frequent,
                totalForegroundTimeMs = totalFg,
                activeAppCount = activeCount,
                errorMessage = null,
                collectedAtMs = nowMs
            )
        } catch (_: SecurityException) {
            AppUsageSnapshot(
                hasUsageAccess = false,
                range = range,
                entries = uniqueApps.map { app ->
                    InstalledAppUsageEntry(
                        app = app,
                        category = categoryMap[app.packageName] ?: AppUsageCategory.OTHER
                    )
                },
                frequentApps = emptyList(),
                totalForegroundTimeMs = null,
                activeAppCount = 0,
                errorMessage = "Android denied access to usage statistics.",
                collectedAtMs = nowMs
            )
        } catch (t: Throwable) {
            AppUsageSnapshot(
                hasUsageAccess = true,
                range = range,
                entries = uniqueApps.map { app ->
                    InstalledAppUsageEntry(
                        app = app,
                        category = categoryMap[app.packageName] ?: AppUsageCategory.OTHER
                    )
                },
                frequentApps = emptyList(),
                totalForegroundTimeMs = null,
                activeAppCount = 0,
                errorMessage = t.message ?: "Unable to read Android usage statistics.",
                collectedAtMs = nowMs
            )
        }
    }

    private fun resolveStartTimeMs(range: AppUsageRange, nowMs: Long): Long {
        if (range == AppUsageRange.TODAY) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        return (nowMs - range.windowMs).coerceAtLeast(0L)
    }
}
