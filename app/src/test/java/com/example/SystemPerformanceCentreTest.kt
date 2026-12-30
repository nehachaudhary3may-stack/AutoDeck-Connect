package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.system.AppVersionSnapshot
import com.example.system.CpuHardwareSnapshot
import com.example.system.DiagnosticItem
import com.example.system.MemorySnapshot
import com.example.system.PerformanceHealthStatus
import com.example.system.StorageSnapshot
import com.example.system.SystemPerformanceCollector
import com.example.system.SystemPerformanceEvaluator
import com.example.system.SystemPerformanceSnapshot
import com.example.ui.performance.SystemPerformanceCentreContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.runBlocking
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
class SystemPerformanceCentreTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSnapshot(
        memory: MemorySnapshot = MemorySnapshot(
            isSystemRamAvailable = true,
            totalRamBytes = 4L * 1024 * 1024 * 1024,
            availableRamBytes = 1800L * 1024 * 1024,
            lowMemoryThresholdBytes = 256L * 1024 * 1024,
            isLowMemory = false,
            appHeapUsedBytes = 64L * 1024 * 1024,
            appHeapMaxBytes = 256L * 1024 * 1024
        ),
        storage: StorageSnapshot = StorageSnapshot(
            isInternalAvailable = true,
            internalTotalBytes = 32L * 1024 * 1024 * 1024,
            internalAvailableBytes = 12L * 1024 * 1024 * 1024,
            appFilesBytes = 18L * 1024 * 1024,
            appCacheBytes = 4L * 1024 * 1024,
            appSizeTruncated = false
        ),
        cpuHardware: CpuHardwareSnapshot = CpuHardwareSnapshot(
            logicalCores = 8,
            supportedAbis = "arm64-v8a, armeabi-v7a",
            manufacturer = "AutoDeck",
            model = "Creta Head Unit",
            hardware = "mt6765",
            board = "creta_e",
            thermalStatusLabel = "None (Normal)",
            thermalStatusAvailable = true,
            thermalStatusSevere = false,
            liveCpuUsageNote = "Restricted by Android (API 26+)",
            cpuTempNote = "Restricted on standard head units"
        )
    ): SystemPerformanceSnapshot {
        val (status, summary) = SystemPerformanceEvaluator.evaluateHealth(memory, storage, cpuHardware)
        return SystemPerformanceSnapshot(
            capturedAtMs = 1_760_000_000_000L,
            uptimeMs = (2L * 60L + 15L) * 60_000L,
            healthStatus = status,
            healthSummary = summary,
            memory = memory,
            storage = storage,
            cpuHardware = cpuHardware,
            appVersion = AppVersionSnapshot(
                appVersionName = "1.0",
                appVersionCode = 1L,
                packageName = "com.aistudio.autodeck.vnkxqr",
                buildType = "debug",
                androidRelease = "10",
                sdkInt = 29,
                securityPatch = "2020-08-05",
                osBuildId = "QP1A.190711.020",
                displayResolution = "1280 x 720",
                displayRefreshHz = "60 Hz"
            ),
            diagnostics = listOf(
                DiagnosticItem(id = "uptime", label = "System Uptime", value = "2h 15m"),
                DiagnosticItem(id = "thermal", label = "Thermal State", value = "None (Normal)"),
                DiagnosticItem(
                    id = "battery",
                    label = "Power Source",
                    value = "Unavailable",
                    isRestricted = true
                )
            )
        )
    }

    @Test
    fun formatBytesAndUptimeProduceCleanReadableStrings() {
        assertEquals("Unavailable", SystemPerformanceEvaluator.formatBytes(-1L))
        assertEquals("512 B", SystemPerformanceEvaluator.formatBytes(512L))
        assertEquals("2 KB", SystemPerformanceEvaluator.formatBytes(2048L))
        assertEquals("1.5 MB", SystemPerformanceEvaluator.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.00 GB", SystemPerformanceEvaluator.formatBytes(2L * 1024 * 1024 * 1024))

        assertEquals("Unavailable", SystemPerformanceEvaluator.formatUptime(0L))
        assertEquals("42m", SystemPerformanceEvaluator.formatUptime(42L * 60_000L))
        assertEquals("3h 5m", SystemPerformanceEvaluator.formatUptime((3L * 60L + 5L) * 60_000L))
        assertEquals(
            "1d 2h 10m",
            SystemPerformanceEvaluator.formatUptime(((24L + 2L) * 60L + 10L) * 60_000L)
        )
    }

    @Test
    fun evaluateHealthClassifiesHealthyModerateAttentionAndRestricted() {
        val healthy = sampleSnapshot()
        assertEquals(PerformanceHealthStatus.HEALTHY, healthy.healthStatus)

        val moderateStorage = SystemPerformanceEvaluator.evaluateHealth(
            memory = healthy.memory,
            storage = healthy.storage.copy(
                internalTotalBytes = 100L * 1024 * 1024,
                internalAvailableBytes = 12L * 1024 * 1024
            ),
            cpuHardware = healthy.cpuHardware
        )
        assertEquals(PerformanceHealthStatus.MODERATE, moderateStorage.first)
        assertTrue(moderateStorage.second.contains("15%"))

        val lowRam = SystemPerformanceEvaluator.evaluateHealth(
            memory = healthy.memory.copy(isLowMemory = true),
            storage = healthy.storage,
            cpuHardware = healthy.cpuHardware
        )
        assertEquals(PerformanceHealthStatus.ATTENTION, lowRam.first)

        val lowStorage = SystemPerformanceEvaluator.evaluateHealth(
            memory = healthy.memory,
            storage = healthy.storage.copy(
                internalTotalBytes = 100L * 1024 * 1024,
                internalAvailableBytes = 5L * 1024 * 1024
            ),
            cpuHardware = healthy.cpuHardware
        )
        assertEquals(PerformanceHealthStatus.ATTENTION, lowStorage.first)

        val severeThermal = SystemPerformanceEvaluator.evaluateHealth(
            memory = healthy.memory,
            storage = healthy.storage,
            cpuHardware = healthy.cpuHardware.copy(thermalStatusSevere = true)
        )
        assertEquals(PerformanceHealthStatus.ATTENTION, severeThermal.first)

        val restrictedBoth = SystemPerformanceEvaluator.evaluateHealth(
            memory = MemorySnapshot(isSystemRamAvailable = false),
            storage = StorageSnapshot(isInternalAvailable = false),
            cpuHardware = healthy.cpuHardware.copy(thermalStatusAvailable = false)
        )
        assertEquals(PerformanceHealthStatus.MODERATE, restrictedBoth.first)
        assertTrue(restrictedBoth.second.contains("restricted", ignoreCase = true))
    }

    @Test
    fun plainTextReportIncludesRealFieldsAndRestrictedNotes() {
        val report = SystemPerformanceEvaluator.buildPlainTextReport(sampleSnapshot())
        assertTrue(report.contains("AutoDeck System Performance Report"))
        assertTrue(report.contains("AutoDeck: 1.0 (1)"))
        assertTrue(report.contains("Android: 10 (API 29)"))
        assertTrue(report.contains("Uptime: 2h 15m"))
        assertTrue(report.contains("Restricted by Android (API 26+)"))
        assertTrue(report.contains("System RAM:"))
        assertTrue(report.contains("Internal Storage:"))

        val restrictedReport = SystemPerformanceEvaluator.buildPlainTextReport(
            sampleSnapshot(
                memory = MemorySnapshot(
                    isSystemRamAvailable = false,
                    appHeapUsedBytes = 32L * 1024 * 1024,
                    appHeapMaxBytes = 256L * 1024 * 1024
                ),
                storage = StorageSnapshot(isInternalAvailable = false)
            )
        )
        assertTrue(restrictedReport.contains("System RAM: Restricted / Unavailable"))
        assertTrue(restrictedReport.contains("Internal Storage: Restricted / Unavailable"))
        assertFalse(restrictedReport.contains("% free"))
    }

    @Test
    fun performanceCentreUiDisplaysMetricsAndHandlesActions() {
        val snapshot = sampleSnapshot()
        var refreshCount = 0
        var copiedReportCount = 0
        var storageSettingsCount = 0
        var appInfoCount = 0

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SystemPerformanceCentreContent(
                        snapshot = snapshot,
                        isRefreshing = false,
                        onBack = {},
                        onRefresh = { refreshCount++ },
                        onCopyReport = { copiedReportCount++ },
                        onOpenStorageSettings = { storageSettingsCount++ },
                        onOpenAppInfo = { appInfoCount++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("perf_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("perf_overview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("perf_memory_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("perf_storage_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("perf_versions_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("perf_cpu_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("perf_cpu_restricted_row", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Restricted by Android (API 26+)", useUnmergedTree = true)
            .assertIsDisplayed()

        composeRule.onNodeWithTag("perf_refresh_button").performClick()
        composeRule.onNodeWithTag("perf_copy_report_button").performClick()
        composeRule.onNodeWithTag("perf_open_storage_settings_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("perf_open_app_info_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, refreshCount)
        assertEquals(1, copiedReportCount)
        assertEquals(1, storageSettingsCount)
        assertEquals(1, appInfoCount)
    }

    @Test
    fun performanceCentreUiHandlesRestrictedMetricsGracefully() {
        val restricted = sampleSnapshot(
            memory = MemorySnapshot(
                isSystemRamAvailable = false,
                appHeapUsedBytes = 24L * 1024 * 1024,
                appHeapMaxBytes = 256L * 1024 * 1024
            ),
            storage = StorageSnapshot(isInternalAvailable = false),
            cpuHardware = CpuHardwareSnapshot(
                logicalCores = 4,
                supportedAbis = "armeabi-v7a",
                manufacturer = "Generic",
                model = "Head Unit",
                thermalStatusLabel = "Restricted / Unavailable",
                thermalStatusAvailable = false,
                thermalStatusSevere = false,
                liveCpuUsageNote = "Restricted by Android (API 26+)",
                cpuTempNote = "Restricted on standard head units"
            )
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    SystemPerformanceCentreContent(
                        snapshot = restricted,
                        isRefreshing = false,
                        onBack = {},
                        onRefresh = {},
                        onCopyReport = {},
                        onOpenStorageSettings = {},
                        onOpenAppInfo = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("perf_overview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("perf_memory_card").performScrollTo().assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Restricted by Android", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
    }

    @Test
    fun performanceCollectorReadsRealSnapshotOnRobolectric() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = SystemPerformanceCollector(context).collectSnapshot()

        assertTrue(snapshot.capturedAtMs > 0L)
        assertEquals(36, snapshot.appVersion.sdkInt)
        assertTrue(snapshot.appVersion.appVersionName.isNotBlank())
        assertTrue(snapshot.cpuHardware.logicalCores > 0)
        assertTrue(snapshot.diagnostics.isNotEmpty())
        assertTrue(snapshot.cpuHardware.liveCpuUsageNote.contains("Restricted", ignoreCase = true))
    }
}
