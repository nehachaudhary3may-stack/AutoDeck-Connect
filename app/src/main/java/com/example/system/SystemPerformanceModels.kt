package com.example.system

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PerformanceHealthStatus(val label: String) {
    HEALTHY("Healthy"),
    MODERATE("Moderate"),
    ATTENTION("Needs Attention")
}

data class MemorySnapshot(
    val isSystemRamAvailable: Boolean = false,
    val totalRamBytes: Long = 0L,
    val availableRamBytes: Long = 0L,
    val lowMemoryThresholdBytes: Long = 0L,
    val isLowMemory: Boolean = false,
    val appHeapUsedBytes: Long = 0L,
    val appHeapMaxBytes: Long = 0L
) {
    val usedRamBytes: Long
        get() = (totalRamBytes - availableRamBytes).coerceAtLeast(0L)

    val usedRamFraction: Float
        get() = if (isSystemRamAvailable && totalRamBytes > 0L) {
            (usedRamBytes.toFloat() / totalRamBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val availableRamPercent: Int
        get() = if (isSystemRamAvailable && totalRamBytes > 0L) {
            ((availableRamBytes.toDouble() / totalRamBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else {
            0
        }

    val appHeapUsedFraction: Float
        get() = if (appHeapMaxBytes > 0L) {
            (appHeapUsedBytes.toFloat() / appHeapMaxBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class StorageSnapshot(
    val isInternalAvailable: Boolean = false,
    val internalTotalBytes: Long = 0L,
    val internalAvailableBytes: Long = 0L,
    val appFilesBytes: Long = 0L,
    val appCacheBytes: Long = 0L,
    val appSizeTruncated: Boolean = false
) {
    val internalUsedBytes: Long
        get() = (internalTotalBytes - internalAvailableBytes).coerceAtLeast(0L)

    val internalUsedFraction: Float
        get() = if (isInternalAvailable && internalTotalBytes > 0L) {
            (internalUsedBytes.toFloat() / internalTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val internalFreePercent: Int
        get() = if (isInternalAvailable && internalTotalBytes > 0L) {
            ((internalAvailableBytes.toDouble() / internalTotalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else {
            0
        }
}

data class CpuHardwareSnapshot(
    val logicalCores: Int = 0,
    val supportedAbis: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val hardware: String = "",
    val board: String = "",
    val thermalStatusLabel: String = "Restricted / Unavailable",
    val thermalStatusAvailable: Boolean = false,
    val thermalStatusSevere: Boolean = false,
    val liveCpuUsageNote: String = "Restricted by Android (API 26+)",
    val cpuTempNote: String = "Restricted on standard head units"
)

data class AppVersionSnapshot(
    val appVersionName: String = "",
    val appVersionCode: Long = 0L,
    val packageName: String = "",
    val buildType: String = "",
    val androidRelease: String = "",
    val sdkInt: Int = 0,
    val securityPatch: String = "",
    val osBuildId: String = "",
    val displayResolution: String = "",
    val displayRefreshHz: String = ""
)

data class DiagnosticItem(
    val id: String,
    val label: String,
    val value: String,
    val isWarning: Boolean = false,
    val isRestricted: Boolean = false
)

enum class HealthWarningSeverity {
    WARNING,
    CRITICAL
}

enum class HealthWarningAction {
    STORAGE,
    APP_INFO,
    BATTERY,
    NONE
}

data class HealthWarningItem(
    val id: String,
    val title: String,
    val detail: String,
    val severity: HealthWarningSeverity,
    val action: HealthWarningAction = HealthWarningAction.NONE
)

data class BatterySnapshot(
    val isReportedByHardware: Boolean = false,
    val isPresent: Boolean = false,
    val percent: Int = -1,
    val statusLabel: String = "Not reported",
    val powerSourceLabel: String = "Unavailable",
    val isCharging: Boolean = false,
    val isLowBattery: Boolean = false,
    val healthNote: String = "Not exposed by head unit"
) {
    val hasValidPercent: Boolean
        get() = isReportedByHardware && isPresent && percent in 0..100
}

data class AppPerformanceSnapshot(
    val nativeHeapAllocatedBytes: Long = 0L,
    val appMemoryClassMb: Int = 0,
    val appLargeMemoryClassMb: Int = 0,
    val processImportanceLabel: String = "Unavailable",
    val processUptimeMs: Long = 0L,
    val activeThreads: Int = 0
)

data class FrameMetricsSample(
    val frameTimeSamplesMs: List<Float> = emptyList(),
    val averageFps: Float = 0f,
    val avgFrameTimeMs: Float = 0f,
    val slowFrameCount: Int = 0,
    val totalSampledFrames: Int = 0
)

enum class SystemHealthSettingsTarget {
    STORAGE,
    APP_INFO,
    ALL_APPS,
    DISPLAY,
    SOUND,
    BATTERY,
    DEVICE_INFO,
    SYSTEM
}

data class SystemPerformanceSnapshot(
    val capturedAtMs: Long = 0L,
    val uptimeMs: Long = 0L,
    val healthStatus: PerformanceHealthStatus = PerformanceHealthStatus.HEALTHY,
    val healthSummary: String = "",
    val memory: MemorySnapshot = MemorySnapshot(),
    val storage: StorageSnapshot = StorageSnapshot(),
    val cpuHardware: CpuHardwareSnapshot = CpuHardwareSnapshot(),
    val appVersion: AppVersionSnapshot = AppVersionSnapshot(),
    val battery: BatterySnapshot = BatterySnapshot(),
    val appPerformance: AppPerformanceSnapshot = AppPerformanceSnapshot(),
    val warnings: List<HealthWarningItem> = emptyList(),
    val diagnostics: List<DiagnosticItem> = emptyList()
)

object SystemPerformanceEvaluator {

    fun evaluateWarnings(
        memory: MemorySnapshot,
        storage: StorageSnapshot,
        cpuHardware: CpuHardwareSnapshot,
        battery: BatterySnapshot = BatterySnapshot()
    ): List<HealthWarningItem> {
        val list = mutableListOf<HealthWarningItem>()

        if (memory.isSystemRamAvailable) {
            if (memory.isLowMemory || memory.availableRamPercent < 10) {
                list.add(
                    HealthWarningItem(
                        id = "ram_critical",
                        title = "Critically Low RAM",
                        detail = "Only ${formatBytes(memory.availableRamBytes)} (${memory.availableRamPercent}%) system RAM is free. Close unused apps in Android Settings to improve stability.",
                        severity = HealthWarningSeverity.CRITICAL,
                        action = HealthWarningAction.APP_INFO
                    )
                )
            } else if (memory.availableRamPercent < 20) {
                list.add(
                    HealthWarningItem(
                        id = "ram_low",
                        title = "Low Available Memory",
                        detail = "${memory.availableRamPercent}% system RAM free (${formatBytes(memory.availableRamBytes)}). Heavy multitasking may cause reloads.",
                        severity = HealthWarningSeverity.WARNING,
                        action = HealthWarningAction.APP_INFO
                    )
                )
            }
        }

        if (storage.isInternalAvailable) {
            if (storage.internalFreePercent < 8) {
                list.add(
                    HealthWarningItem(
                        id = "storage_critical",
                        title = "Internal Storage Nearly Full",
                        detail = "Only ${formatBytes(storage.internalAvailableBytes)} (${storage.internalFreePercent}%) remains. Free space soon to avoid media, map, or app errors.",
                        severity = HealthWarningSeverity.CRITICAL,
                        action = HealthWarningAction.STORAGE
                    )
                )
            } else if (storage.internalFreePercent < 15) {
                list.add(
                    HealthWarningItem(
                        id = "storage_low",
                        title = "Low Internal Storage",
                        detail = "${formatBytes(storage.internalAvailableBytes)} (${storage.internalFreePercent}%) free. Consider clearing unused downloads or cached media.",
                        severity = HealthWarningSeverity.WARNING,
                        action = HealthWarningAction.STORAGE
                    )
                )
            }
        }

        if (cpuHardware.thermalStatusAvailable && cpuHardware.thermalStatusSevere) {
            list.add(
                HealthWarningItem(
                    id = "thermal_severe",
                    title = "Elevated Thermal Status",
                    detail = "Android reports '${cpuHardware.thermalStatusLabel}' thermal state. Performance may be throttled until the head unit cools.",
                    severity = HealthWarningSeverity.CRITICAL,
                    action = HealthWarningAction.NONE
                )
            )
        }

        if (battery.hasValidPercent && battery.isLowBattery && !battery.isCharging) {
            list.add(
                HealthWarningItem(
                    id = "battery_low",
                    title = "Low Battery Level",
                    detail = "Device battery reports ${battery.percent}% and is not charging.",
                    severity = if (battery.percent <= 5) HealthWarningSeverity.CRITICAL else HealthWarningSeverity.WARNING,
                    action = HealthWarningAction.BATTERY
                )
            )
        }

        return list
    }

    fun evaluateHealth(
        memory: MemorySnapshot,
        storage: StorageSnapshot,
        cpuHardware: CpuHardwareSnapshot
    ): Pair<PerformanceHealthStatus, String> =
        evaluateHealth(memory = memory, storage = storage, cpuHardware = cpuHardware, battery = BatterySnapshot())

    fun evaluateHealth(
        memory: MemorySnapshot,
        storage: StorageSnapshot,
        cpuHardware: CpuHardwareSnapshot,
        battery: BatterySnapshot
    ): Pair<PerformanceHealthStatus, String> {
        val issues = mutableListOf<String>()
        var isSevere = false

        if (memory.isSystemRamAvailable) {
            if (memory.isLowMemory || memory.availableRamPercent < 10) {
                issues.add("available Android memory is very low")
                isSevere = true
            } else if (memory.availableRamPercent < 20) {
                issues.add("available Android memory is getting low")
            }
        }

        if (storage.isInternalAvailable) {
            if (storage.internalFreePercent < 8) {
                issues.add("internal storage is nearly full")
                isSevere = true
            } else if (storage.internalFreePercent < 15) {
                issues.add("internal storage free space is under 15%")
            }
        }

        if (cpuHardware.thermalStatusAvailable && cpuHardware.thermalStatusSevere) {
            issues.add("Android reports elevated device thermal status")
            isSevere = true
        }

        if (battery.hasValidPercent && battery.isLowBattery && !battery.isCharging) {
            issues.add("device battery level is low (${battery.percent}%)")
            if (battery.percent <= 5) isSevere = true
        }

        if (issues.isEmpty()) {
            return if (!memory.isSystemRamAvailable && !storage.isInternalAvailable) {
                PerformanceHealthStatus.MODERATE to "Some system metrics are restricted on this device."
            } else {
                PerformanceHealthStatus.HEALTHY to "Memory and storage headroom look healthy."
            }
        }

        val status = if (isSevere) PerformanceHealthStatus.ATTENTION else PerformanceHealthStatus.MODERATE
        val joined = issues.joinToString("; ").replaceFirstChar { it.uppercaseChar() }
        return status to "$joined."
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unavailable"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatUptime(uptimeMs: Long): String {
        if (uptimeMs <= 0L) return "Unavailable"
        val totalMinutes = uptimeMs / 60_000L
        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            days > 0L -> "${days}d ${hours}h ${minutes}m"
            hours > 0L -> "${hours}h ${minutes}m"
            else -> "${minutes}m"
        }
    }

    fun formatTimestamp(timeMs: Long): String {
        if (timeMs <= 0L) return "—"
        return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timeMs))
    }

    fun buildPlainTextReport(snapshot: SystemPerformanceSnapshot): String = buildString {
        appendLine("AutoDeck System Performance Report")
        appendLine("Captured: ${formatTimestamp(snapshot.capturedAtMs)}")
        appendLine("Overview: ${snapshot.healthStatus.label} — ${snapshot.healthSummary}")
        appendLine()
        appendLine("[Memory]")
        if (snapshot.memory.isSystemRamAvailable) {
            appendLine("System RAM: ${formatBytes(snapshot.memory.availableRamBytes)} free / ${formatBytes(snapshot.memory.totalRamBytes)} total (${snapshot.memory.availableRamPercent}% free)")
            appendLine("Low Memory Flag: ${if (snapshot.memory.isLowMemory) "Yes" else "No"}")
        } else {
            appendLine("System RAM: Restricted / Unavailable")
        }
        appendLine("AutoDeck Heap: ${formatBytes(snapshot.memory.appHeapUsedBytes)} / ${formatBytes(snapshot.memory.appHeapMaxBytes)}")
        if (snapshot.appPerformance.nativeHeapAllocatedBytes > 0L) {
            appendLine("Native Heap: ${formatBytes(snapshot.appPerformance.nativeHeapAllocatedBytes)}")
        }
        appendLine()
        appendLine("[Storage]")
        if (snapshot.storage.isInternalAvailable) {
            appendLine("Internal Storage: ${formatBytes(snapshot.storage.internalAvailableBytes)} free / ${formatBytes(snapshot.storage.internalTotalBytes)} total (${snapshot.storage.internalFreePercent}% free)")
        } else {
            appendLine("Internal Storage: Restricted / Unavailable")
        }
        val suffix = if (snapshot.storage.appSizeTruncated) "+" else ""
        appendLine("AutoDeck App Data: ${formatBytes(snapshot.storage.appFilesBytes)}$suffix | Cache: ${formatBytes(snapshot.storage.appCacheBytes)}$suffix")
        appendLine()
        appendLine("[Battery]")
        if (snapshot.battery.hasValidPercent) {
            appendLine("Charge: ${snapshot.battery.percent}% (${snapshot.battery.statusLabel})")
            appendLine("Power Source: ${snapshot.battery.powerSourceLabel}")
        } else {
            appendLine("Status: ${snapshot.battery.statusLabel}")
        }
        appendLine("Battery Health: ${snapshot.battery.healthNote}")
        appendLine()
        appendLine("[CPU & System]")
        appendLine("Logical Cores: ${if (snapshot.cpuHardware.logicalCores > 0) snapshot.cpuHardware.logicalCores else "Unavailable"}")
        appendLine("ABIs: ${snapshot.cpuHardware.supportedAbis.ifBlank { "Unavailable" }}")
        appendLine("Device: ${snapshot.cpuHardware.manufacturer} ${snapshot.cpuHardware.model}".trim())
        appendLine("Thermal Status: ${snapshot.cpuHardware.thermalStatusLabel}")
        appendLine("Live CPU %: ${snapshot.cpuHardware.liveCpuUsageNote}")
        appendLine("CPU Temp: ${snapshot.cpuHardware.cpuTempNote}")
        appendLine()
        appendLine("[App Performance]")
        appendLine("Process State: ${snapshot.appPerformance.processImportanceLabel}")
        if (snapshot.appPerformance.appMemoryClassMb > 0) {
            appendLine("Memory Class: ${snapshot.appPerformance.appMemoryClassMb} MB (large: ${snapshot.appPerformance.appLargeMemoryClassMb} MB)")
        }
        if (snapshot.appPerformance.processUptimeMs > 0L) {
            appendLine("App Uptime: ${formatUptime(snapshot.appPerformance.processUptimeMs)}")
        }
        if (snapshot.appPerformance.activeThreads > 0) {
            appendLine("Active Threads: ${snapshot.appPerformance.activeThreads}")
        }
        appendLine()
        appendLine("[Versions]")
        appendLine("AutoDeck: ${snapshot.appVersion.appVersionName} (${snapshot.appVersion.appVersionCode})")
        appendLine("Android: ${snapshot.appVersion.androidRelease} (API ${snapshot.appVersion.sdkInt})")
        if (snapshot.appVersion.securityPatch.isNotBlank()) {
            appendLine("Security Patch: ${snapshot.appVersion.securityPatch}")
        }
        appendLine("Build: ${snapshot.appVersion.osBuildId}")
        if (snapshot.appVersion.displayResolution.isNotBlank()) {
            appendLine("Display: ${snapshot.appVersion.displayResolution} ${snapshot.appVersion.displayRefreshHz}".trim())
        }
        appendLine()
        appendLine("[Diagnostics]")
        appendLine("Uptime: ${formatUptime(snapshot.uptimeMs)}")
        snapshot.diagnostics.forEach { item ->
            appendLine("${item.label}: ${item.value}")
        }
        if (snapshot.warnings.isNotEmpty()) {
            appendLine()
            appendLine("[Active Warnings]")
            snapshot.warnings.forEach { w ->
                appendLine("${w.severity.name}: ${w.title} — ${w.detail}")
            }
        }
    }.trim()
}
