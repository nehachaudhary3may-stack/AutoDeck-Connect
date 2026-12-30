package com.example.system

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class SystemPerformanceCollector(
    private val context: Context
) {
    private val appContext: Context = context.applicationContext

    suspend fun collectSnapshot(): SystemPerformanceSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val uptimeMs = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        val memory = readMemorySnapshot()
        val storage = readStorageSnapshot()
        val cpuHardware = readCpuHardwareSnapshot()
        val appVersion = readAppVersionSnapshot()
        val battery = readBatterySnapshot()
        val appPerformance = readAppPerformanceSnapshot(uptimeMs)
        val diagnostics = readDiagnosticItems(uptimeMs, battery)
        val warnings = SystemPerformanceEvaluator.evaluateWarnings(
            memory = memory,
            storage = storage,
            cpuHardware = cpuHardware,
            battery = battery
        )
        val (healthStatus, healthSummary) = SystemPerformanceEvaluator.evaluateHealth(
            memory = memory,
            storage = storage,
            cpuHardware = cpuHardware,
            battery = battery
        )

        SystemPerformanceSnapshot(
            capturedAtMs = now,
            uptimeMs = uptimeMs,
            healthStatus = healthStatus,
            healthSummary = healthSummary,
            memory = memory,
            storage = storage,
            cpuHardware = cpuHardware,
            appVersion = appVersion,
            battery = battery,
            appPerformance = appPerformance,
            warnings = warnings,
            diagnostics = diagnostics
        )
    }

    private fun readMemorySnapshot(): MemorySnapshot {
        val activityManager = runCatching {
            appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        }.getOrNull()
        val memInfo = ActivityManager.MemoryInfo()
        val sysOk = runCatching {
            if (activityManager != null) {
                activityManager.getMemoryInfo(memInfo)
                memInfo.totalMem > 0L
            } else {
                false
            }
        }.getOrDefault(false)

        val runtime = Runtime.getRuntime()
        val heapUsed = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val heapMax = runtime.maxMemory().coerceAtLeast(0L)

        return MemorySnapshot(
            isSystemRamAvailable = sysOk,
            totalRamBytes = if (sysOk) memInfo.totalMem else 0L,
            availableRamBytes = if (sysOk) memInfo.availMem.coerceAtLeast(0L) else 0L,
            lowMemoryThresholdBytes = if (sysOk) memInfo.threshold.coerceAtLeast(0L) else 0L,
            isLowMemory = sysOk && memInfo.lowMemory,
            appHeapUsedBytes = heapUsed,
            appHeapMaxBytes = heapMax
        )
    }

    private fun readStorageSnapshot(): StorageSnapshot {
        val dataDir = runCatching { Environment.getDataDirectory() }.getOrNull()
        val statFs = if (dataDir != null && dataDir.exists()) {
            runCatching { StatFs(dataDir.absolutePath) }.getOrNull()
        } else {
            null
        }
        val internalOk = statFs != null && statFs.totalBytes > 0L

        val filesMeasure = measureDirBounded(appContext.filesDir)
        val cacheMeasure = measureDirBounded(appContext.cacheDir)

        return StorageSnapshot(
            isInternalAvailable = internalOk,
            internalTotalBytes = if (internalOk) statFs.totalBytes else 0L,
            internalAvailableBytes = if (internalOk) statFs.availableBytes.coerceAtLeast(0L) else 0L,
            appFilesBytes = filesMeasure.bytes,
            appCacheBytes = cacheMeasure.bytes,
            appSizeTruncated = filesMeasure.truncated || cacheMeasure.truncated
        )
    }

    private fun readCpuHardwareSnapshot(): CpuHardwareSnapshot {
        val cores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(0)
        val abis = runCatching { Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty() }.getOrDefault("")
        val powerManager = runCatching {
            appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        }.getOrNull()

        var thermalLabel = "Restricted / Unavailable"
        var thermalAvailable = false
        var thermalSevere = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            val status = runCatching { powerManager.currentThermalStatus }.getOrNull()
            if (status != null) {
                thermalAvailable = true
                thermalLabel = when (status) {
                    PowerManager.THERMAL_STATUS_NONE -> "Normal"
                    PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                    PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                    PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
                    else -> "Unknown"
                }
                thermalSevere = status >= PowerManager.THERMAL_STATUS_SEVERE
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            thermalLabel = "Requires Android 10+"
        }

        return CpuHardwareSnapshot(
            logicalCores = cores,
            supportedAbis = abis,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            board = Build.BOARD.orEmpty(),
            thermalStatusLabel = thermalLabel,
            thermalStatusAvailable = thermalAvailable,
            thermalStatusSevere = thermalSevere
        )
    }

    private fun readAppVersionSnapshot(): AppVersionSnapshot {
        val pkgInfo = runCatching {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }.getOrNull()
        val versionName = pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        val versionCode = pkgInfo?.let { PackageInfoCompat.getLongVersionCode(it) }
            ?: BuildConfig.VERSION_CODE.toLong()
        val securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH.orEmpty()
        } else {
            ""
        }

        val displayManager = runCatching {
            appContext.getSystemService(DisplayManager::class.java)
        }.getOrNull()
        val defaultDisplay = runCatching {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        }.getOrNull()
        val displayRes = if (defaultDisplay != null) {
            val metrics = DisplayMetrics()
            runCatching {
                @Suppress("DEPRECATION")
                defaultDisplay.getRealMetrics(metrics)
                "${metrics.widthPixels} × ${metrics.heightPixels} (${metrics.densityDpi} dpi)"
            }.getOrDefault("")
        } else {
            ""
        }
        val refreshHz = defaultDisplay?.refreshRate?.let { hz ->
            if (hz > 0f) String.format(Locale.US, "%.0f Hz", hz) else ""
        }.orEmpty()

        return AppVersionSnapshot(
            appVersionName = versionName,
            appVersionCode = versionCode,
            packageName = appContext.packageName,
            buildType = BuildConfig.BUILD_TYPE,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = securityPatch,
            osBuildId = Build.DISPLAY.orEmpty().ifBlank { Build.ID.orEmpty() },
            displayResolution = displayRes,
            displayRefreshHz = refreshHz
        )
    }

    private fun readBatterySnapshot(): BatterySnapshot {
        val batteryIntent = runCatching {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatterySnapshot(
            isReportedByHardware = false,
            isPresent = false,
            statusLabel = "Not reported by hardware",
            powerSourceLabel = "Unavailable"
        )

        val present = batteryIntent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)
        if (!present) {
            return BatterySnapshot(
                isReportedByHardware = true,
                isPresent = false,
                statusLabel = "No battery reported (wired head unit)",
                powerSourceLabel = "External Power"
            )
        }

        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) {
            return BatterySnapshot(
                isReportedByHardware = false,
                isPresent = false,
                statusLabel = "Not reported by hardware",
                powerSourceLabel = "Unavailable"
            )
        }

        val percent = ((level * 100) / scale).coerceIn(0, 100)
        val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }
        val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val powerSource = when {
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> "AC Power"
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> "USB Power"
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> "Wireless"
            else -> "Battery"
        }
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0

        return BatterySnapshot(
            isReportedByHardware = true,
            isPresent = true,
            percent = percent,
            statusLabel = statusLabel,
            powerSourceLabel = powerSource,
            isCharging = isCharging,
            isLowBattery = percent <= 15 && !isCharging
        )
    }

    private fun readAppPerformanceSnapshot(deviceElapsedMs: Long): AppPerformanceSnapshot {
        val nativeAllocated = runCatching { Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L) }.getOrDefault(0L)
        val activityManager = runCatching {
            appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        }.getOrNull()
        val memClass = runCatching { activityManager?.memoryClass ?: 0 }.getOrDefault(0)
        val largeMemClass = runCatching { activityManager?.largeMemoryClass ?: 0 }.getOrDefault(0)

        val importanceLabel = runCatching {
            val info = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(info)
            when (info.importance) {
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground (Active)"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "Foreground Service"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "Background Service"
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "Cached"
                else -> "Active"
            }
        }.getOrDefault("Unavailable")

        val processUptimeMs = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && deviceElapsedMs > 0L) {
                (deviceElapsedMs - Process.getStartElapsedRealtime()).coerceAtLeast(0L)
            } else {
                0L
            }
        }.getOrDefault(0L)

        val threads = runCatching { Thread.activeCount().coerceAtLeast(0) }.getOrDefault(0)

        return AppPerformanceSnapshot(
            nativeHeapAllocatedBytes = nativeAllocated,
            appMemoryClassMb = memClass,
            appLargeMemoryClassMb = largeMemClass,
            processImportanceLabel = importanceLabel,
            processUptimeMs = processUptimeMs,
            activeThreads = threads
        )
    }

    private fun readDiagnosticItems(
        uptimeMs: Long,
        battery: BatterySnapshot
    ): List<DiagnosticItem> {
        val items = mutableListOf<DiagnosticItem>()
        items.add(
            DiagnosticItem(
                id = "uptime",
                label = "Device Uptime",
                value = SystemPerformanceEvaluator.formatUptime(uptimeMs)
            )
        )

        val isDefaultHome = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = appContext.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == appContext.packageName
        }.getOrDefault(false)
        items.add(
            DiagnosticItem(
                id = "default_home",
                label = "Default Home Launcher",
                value = if (isDefaultHome) "AutoDeck Active" else "Another Launcher",
                isWarning = !isDefaultHome
            )
        )

        val notifAccess = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(appContext).contains(appContext.packageName)
        }.getOrDefault(false)
        items.add(
            DiagnosticItem(
                id = "notif_listener",
                label = "Media / Notification Access",
                value = if (notifAccess) "Granted" else "Not Granted",
                isWarning = !notifAccess
            )
        )

        val canWriteSettings = runCatching { Settings.System.canWrite(appContext) }.getOrDefault(false)
        items.add(
            DiagnosticItem(
                id = "write_settings",
                label = "Brightness Control Permission",
                value = if (canWriteSettings) "Granted" else "Restricted",
                isWarning = !canWriteSettings,
                isRestricted = !canWriteSettings
            )
        )

        val locationGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        items.add(
            DiagnosticItem(
                id = "location_perm",
                label = "Location Access",
                value = if (locationGranted) "Granted" else "Not Granted",
                isWarning = !locationGranted
            )
        )

        val powerManager = runCatching {
            appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        }.getOrNull()
        val powerSave = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
        items.add(
            DiagnosticItem(
                id = "power_save",
                label = "Android Battery Saver",
                value = if (powerSave) "On" else "Off",
                isWarning = powerSave
            )
        )

        // Honest battery telemetry check (fixed/virtual on many automotive head units)
        if (battery.hasValidPercent) {
            items.add(
                DiagnosticItem(
                    id = "battery_sensor",
                    label = "Device Power Telemetry",
                    value = "${battery.percent}% • ${battery.statusLabel} (${battery.powerSourceLabel})",
                    isWarning = battery.isLowBattery && !battery.isCharging
                )
            )
        } else {
            items.add(
                DiagnosticItem(
                    id = "battery_sensor",
                    label = "Device Power Telemetry",
                    value = battery.statusLabel,
                    isRestricted = true
                )
            )
        }

        return items
    }

    private data class DirMeasure(val bytes: Long, val truncated: Boolean)

    private fun measureDirBounded(root: File?, maxFiles: Int = 600): DirMeasure {
        if (root == null || !root.exists()) return DirMeasure(0L, false)
        var total = 0L
        var count = 0
        var truncated = false
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (count >= maxFiles) {
                    truncated = true
                    break
                }
                count += 1
                if (child.isFile) {
                    total += child.length().coerceAtLeast(0L)
                } else if (child.isDirectory) {
                    stack.add(child)
                }
            }
            if (truncated) break
        }
        return DirMeasure(total, truncated)
    }
}
