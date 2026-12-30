package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.system.AppPerformanceSnapshot
import com.example.system.AppVersionSnapshot
import com.example.system.BatterySnapshot
import com.example.system.CpuHardwareSnapshot
import com.example.system.FrameMetricsSample
import com.example.system.HealthWarningAction
import com.example.system.HealthWarningSeverity
import com.example.system.MemorySnapshot
import com.example.system.PerformanceHealthStatus
import com.example.system.StorageSnapshot
import com.example.system.SystemHealthSettingsTarget
import com.example.system.SystemPerformanceEvaluator
import com.example.system.SystemPerformanceSnapshot
import com.example.ui.performance.SystemPerformanceCentreContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class SystemHealthDashboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildSnapshot(
        memory: MemorySnapshot = MemorySnapshot(
            isSystemRamAvailable = true,
            totalRamBytes = 4L * 1024 * 1024 * 1024,
            availableRamBytes = 1600L * 1024 * 1024,
            lowMemoryThresholdBytes = 256L * 1024 * 1024,
            isLowMemory = false,
            appHeapUsedBytes = 64L * 1024 * 1024,
            appHeapMaxBytes = 256L * 1024 * 1024
        ),
        storage: StorageSnapshot = StorageSnapshot(
            isInternalAvailable = true,
            internalTotalBytes = 32L * 1024 * 1024 * 1024,
            internalAvailableBytes = 14L * 1024 * 1024 * 1024,
            appFilesBytes = 18L * 1024 * 1024,
            appCacheBytes = 4L * 1024 * 1024
        ),
        cpuHardware: CpuHardwareSnapshot = CpuHardwareSnapshot(
            logicalCores = 8,
            supportedAbis = "arm64-v8a",
            manufacturer = "Hyundai",
            model = "Creta Head Unit",
            thermalStatusLabel = "Normal",
            thermalStatusAvailable = true,
            thermalStatusSevere = false
        ),
        battery: BatterySnapshot = BatterySnapshot(
            isReportedByHardware = true,
            isPresent = true,
            percent = 72,
            statusLabel = "Charging",
            powerSourceLabel = "USB Power",
            isCharging = true,
            isLowBattery = false
        )
    ): SystemPerformanceSnapshot {
        val warnings = SystemPerformanceEvaluator.evaluateWarnings(memory, storage, cpuHardware, battery)
        val (status, summary) = SystemPerformanceEvaluator.evaluateHealth(memory, storage, cpuHardware, battery)
        return SystemPerformanceSnapshot(
            capturedAtMs = 1_760_000_000_000L,
            uptimeMs = 95L * 60_000L,
            healthStatus = status,
            healthSummary = summary,
            memory = memory,
            storage = storage,
            cpuHardware = cpuHardware,
            appVersion = AppVersionSnapshot(
                appVersionName = "1.0",
                appVersionCode = 1L,
                packageName = "com.aistudio.autodeck.vnkxqr",
                androidRelease = "10",
                sdkInt = 29,
                osBuildId = "QP1A.190711.020"
            ),
            battery = battery,
            appPerformance = AppPerformanceSnapshot(
                nativeHeapAllocatedBytes = 24L * 1024 * 1024,
                appMemoryClassMb = 256,
                appLargeMemoryClassMb = 512,
                processImportanceLabel = "Foreground (Active)",
                processUptimeMs = 12L * 60_000L,
                activeThreads = 28
            ),
            warnings = warnings
        )
    }

    @Test
    fun warningsEvaluatorFlagsLowRamStorageThermalAndBattery() {
        val criticalSnapshot = buildSnapshot(
            memory = MemorySnapshot(
                isSystemRamAvailable = true,
                totalRamBytes = 2000L * 1024 * 1024,
                availableRamBytes = 120L * 1024 * 1024,
                isLowMemory = true
            ),
            storage = StorageSnapshot(
                isInternalAvailable = true,
                internalTotalBytes = 100L * 1024 * 1024,
                internalAvailableBytes = 5L * 1024 * 1024
            ),
            cpuHardware = CpuHardwareSnapshot(
                thermalStatusAvailable = true,
                thermalStatusSevere = true,
                thermalStatusLabel = "Severe"
            ),
            battery = BatterySnapshot(
                isReportedByHardware = true,
                isPresent = true,
                percent = 8,
                statusLabel = "Discharging",
                powerSourceLabel = "Battery",
                isCharging = false,
                isLowBattery = true
            )
        )

        assertEquals(PerformanceHealthStatus.ATTENTION, criticalSnapshot.healthStatus)
        assertEquals(4, criticalSnapshot.warnings.size)
        assertTrue(criticalSnapshot.warnings.any { it.id == "ram_critical" && it.severity == HealthWarningSeverity.CRITICAL })
        assertTrue(criticalSnapshot.warnings.any { it.id == "storage_critical" && it.action == HealthWarningAction.STORAGE })
        assertTrue(criticalSnapshot.warnings.any { it.id == "thermal_severe" })
        assertTrue(criticalSnapshot.warnings.any { it.id == "battery_low" && it.action == HealthWarningAction.BATTERY })

        // Charging low battery should NOT emit warning
        val chargingLow = SystemPerformanceEvaluator.evaluateWarnings(
            memory = MemorySnapshot(isSystemRamAvailable = true, totalRamBytes = 4000L, availableRamBytes = 2000L),
            storage = StorageSnapshot(isInternalAvailable = true, internalTotalBytes = 1000L, internalAvailableBytes = 500L),
            cpuHardware = CpuHardwareSnapshot(),
            battery = BatterySnapshot(isReportedByHardware = true, isPresent = true, percent = 10, isCharging = true, isLowBattery = false)
        )
        assertTrue(chargingLow.isEmpty())
    }

    @Test
    fun plainTextReportNeverFabricatesBatteryHealthForWiredHeadUnit() {
        val wired = buildSnapshot(
            battery = BatterySnapshot(
                isReportedByHardware = true,
                isPresent = false,
                statusLabel = "No battery reported (wired head unit)",
                powerSourceLabel = "External Power"
            )
        )
        val report = SystemPerformanceEvaluator.buildPlainTextReport(wired)
        assertTrue(report.contains("No battery reported (wired head unit)"))
        assertTrue(report.contains("Battery Health: Not exposed by head unit"))
        assertTrue(report.contains("[App Performance]"))
        assertTrue(report.contains("Native Heap:"))
        assertFalse(report.contains("Charge:"))
    }

    @Test
    fun dashboardUiShowsGaugesWarningsBatteryAppPerfAndShortcuts() {
        val warningSnap = buildSnapshot(
            storage = StorageSnapshot(
                isInternalAvailable = true,
                internalTotalBytes = 100L * 1024 * 1024,
                internalAvailableBytes = 10L * 1024 * 1024
            )
        )
        val clickedTargets = mutableListOf<SystemHealthSettingsTarget>()

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SystemPerformanceCentreContent(
                        snapshot = warningSnap,
                        isRefreshing = false,
                        onBack = {},
                        onRefresh = {},
                        onCopyReport = {},
                        onOpenStorageSettings = { clickedTargets.add(SystemHealthSettingsTarget.STORAGE) },
                        onOpenAppInfo = { clickedTargets.add(SystemHealthSettingsTarget.APP_INFO) },
                        frameMetrics = FrameMetricsSample(
                            frameTimeSamplesMs = listOf(14.2f, 16.0f, 15.1f, 17.4f, 15.8f),
                            averageFps = 60f,
                            avgFrameTimeMs = 15.7f,
                            slowFrameCount = 0,
                            totalSampledFrames = 24
                        ),
                        heapHistoryPercent = listOf(22f, 24f, 25f, 24f),
                        onOpenSettingsTarget = { clickedTargets.add(it) }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("health_warnings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("health_gauges_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("health_ram_gauge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("health_storage_gauge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("health_battery_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("72%", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("health_app_perf_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("60 fps", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("health_settings_shortcuts_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("health_shortcut_display").performScrollTo().performClick()
        composeRule.onNodeWithTag("health_shortcut_sound").performScrollTo().performClick()
        composeRule.onNodeWithTag("health_shortcut_battery").performScrollTo().performClick()
        composeRule.onNodeWithTag("health_shortcut_device_info").performScrollTo().performClick()
        composeRule.onNodeWithTag("health_warning_action_storage_low").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                SystemHealthSettingsTarget.DISPLAY,
                SystemHealthSettingsTarget.SOUND,
                SystemHealthSettingsTarget.BATTERY,
                SystemHealthSettingsTarget.DEVICE_INFO,
                SystemHealthSettingsTarget.STORAGE
            ),
            clickedTargets
        )
    }
}
