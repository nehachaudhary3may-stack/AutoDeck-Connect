package com.example.ui.performance

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.Choreographer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.system.FrameMetricsSample
import com.example.system.HealthWarningAction
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemHealthSettingsTarget
import com.example.system.SystemPerformanceCollector
import com.example.system.SystemPerformanceEvaluator
import com.example.system.SystemPerformanceSnapshot
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.launch

private const val MAX_FRAME_SAMPLES = 24
private const val MAX_HEAP_HISTORY = 20

private fun openSystemHealthSetting(context: Context, target: SystemHealthSettingsTarget): Boolean {
    val primaryIntent = when (target) {
        SystemHealthSettingsTarget.STORAGE -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        SystemHealthSettingsTarget.APP_INFO -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        SystemHealthSettingsTarget.ALL_APPS -> Intent(Settings.ACTION_APPLICATION_SETTINGS)
        SystemHealthSettingsTarget.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        SystemHealthSettingsTarget.SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
        SystemHealthSettingsTarget.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        SystemHealthSettingsTarget.DEVICE_INFO -> Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
        SystemHealthSettingsTarget.SYSTEM -> Intent(Settings.ACTION_SETTINGS)
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    if (runCatching { context.startActivity(primaryIntent) }.isSuccess) return true

    // Safe fallback for BATTERY on OEM head units lacking ACTION_POWER_USAGE_SUMMARY
    if (target == SystemHealthSettingsTarget.BATTERY) {
        val fallback = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(fallback) }.isSuccess) return true
    }

    return false
}

@Composable
fun SystemPerformanceCentreScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val collector = remember(context) { SystemPerformanceCollector(context) }
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf<SystemPerformanceSnapshot?>(null) }
    var isRefreshing by remember { mutableStateOf(true) }
    var frameMetrics by remember { mutableStateOf(FrameMetricsSample()) }
    val heapHistory = remember { mutableStateListOf<Float>() }

    val recordSnapshot: (SystemPerformanceSnapshot) -> Unit = { snap ->
        snapshot = snap
        val pct = (snap.memory.appHeapUsedFraction * 100f).coerceIn(0f, 100f)
        heapHistory.add(pct)
        while (heapHistory.size > MAX_HEAP_HISTORY) {
            heapHistory.removeAt(0)
        }
    }

    val refreshNow: () -> Unit = {
        scope.launch {
            isRefreshing = true
            val snap = collector.collectSnapshot()
            recordSnapshot(snap)
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        recordSnapshot(collector.collectSnapshot())
        isRefreshing = false
    }

    // Lightweight Choreographer frame monitor strictly while this screen is RESUMED.
    DisposableEffect(lifecycleOwner) {
        val choreographer = runCatching { Choreographer.getInstance() }.getOrNull()
        val windowDeltas = ArrayDeque<Float>()
        var lastFrameNanos = 0L
        var totalFrames = 0
        var slowFrames = 0
        var totalDurationMs = 0.0
        var isActive = false

        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isActive) return
                if (lastFrameNanos > 0L) {
                    val deltaMs = ((frameTimeNanos - lastFrameNanos) / 1_000_000.0).toFloat()
                    if (deltaMs in 1f..250f) {
                        windowDeltas.addLast(deltaMs)
                        while (windowDeltas.size > MAX_FRAME_SAMPLES) {
                            windowDeltas.removeFirst()
                        }
                        totalFrames += 1
                        totalDurationMs += deltaMs
                        if (deltaMs > 20f) slowFrames += 1

                        // Update Compose state every 12 frames to avoid self-induced UI churn
                        if (totalFrames == 2 || totalFrames % 12 == 0) {
                            val avgMs = (totalDurationMs / totalFrames).toFloat()
                            val avgFps = if (avgMs > 0f) (1000f / avgMs).coerceIn(0f, 120f) else 0f
                            frameMetrics = FrameMetricsSample(
                                frameTimeSamplesMs = windowDeltas.toList(),
                                averageFps = avgFps,
                                avgFrameTimeMs = avgMs,
                                slowFrameCount = slowFrames,
                                totalSampledFrames = totalFrames
                            )
                        }
                    }
                }
                lastFrameNanos = frameTimeNanos
                choreographer?.postFrameCallback(this)
            }
        }

        val start = {
            if (!isActive && choreographer != null) {
                isActive = true
                lastFrameNanos = 0L
                choreographer.postFrameCallback(callback)
            }
        }
        val stop = {
            isActive = false
            choreographer?.removeFrameCallback(callback)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            start()
        }

        onDispose {
            stop()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val openSetting: (SystemHealthSettingsTarget) -> Unit = { target ->
        if (!openSystemHealthSetting(context, target)) {
            onShowMessage(context.getString(R.string.perf_centre_settings_unavailable))
        }
    }

    SystemPerformanceCentreContent(
        snapshot = snapshot,
        isRefreshing = isRefreshing,
        onBack = onBack,
        onRefresh = refreshNow,
        onCopyReport = { current ->
            val report = SystemPerformanceEvaluator.buildPlainTextReport(current)
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("AutoDeck System Health", report))
            }
            onShowMessage(context.getString(R.string.perf_centre_report_copied))
        },
        onOpenStorageSettings = { openSetting(SystemHealthSettingsTarget.STORAGE) },
        onOpenAppInfo = { openSetting(SystemHealthSettingsTarget.APP_INFO) },
        frameMetrics = frameMetrics,
        heapHistoryPercent = heapHistory.toList(),
        onOpenSettingsTarget = openSetting,
        modifier = modifier
    )
}

@Composable
fun SystemPerformanceCentreContent(
    snapshot: SystemPerformanceSnapshot?,
    isRefreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCopyReport: (SystemPerformanceSnapshot) -> Unit,
    onOpenStorageSettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
    frameMetrics: FrameMetricsSample = FrameMetricsSample(),
    heapHistoryPercent: List<Float> = emptyList(),
    onOpenSettingsTarget: ((SystemHealthSettingsTarget) -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val dispatchSetting: (SystemHealthSettingsTarget) -> Unit = { target ->
        if (onOpenSettingsTarget != null) {
            onOpenSettingsTarget(target)
        } else {
            when (target) {
                SystemHealthSettingsTarget.STORAGE -> onOpenStorageSettings()
                SystemHealthSettingsTarget.APP_INFO -> onOpenAppInfo()
                else -> onOpenAppInfo()
            }
        }
    }

    BackHandler(onBack = onBack)

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("perf_centre_screen")
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBack()
                },
                modifier = Modifier.testTag("perf_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.perf_centre_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.perf_centre_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    if (snapshot != null) onCopyReport(snapshot)
                },
                enabled = snapshot != null,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("perf_copy_report_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.info(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.perf_centre_copy_report),
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onRefresh()
                },
                enabled = !isRefreshing,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("perf_refresh_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.perf_centre_refresh),
                    maxLines = 1
                )
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

        if (snapshot == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        val leftColumn: @Composable () -> Unit = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PerformanceOverviewCard(snapshot = snapshot)

                HealthWarningsCard(
                    warnings = snapshot.warnings,
                    onActionClick = { action ->
                        when (action) {
                            HealthWarningAction.STORAGE -> dispatchSetting(SystemHealthSettingsTarget.STORAGE)
                            HealthWarningAction.APP_INFO -> dispatchSetting(SystemHealthSettingsTarget.ALL_APPS)
                            HealthWarningAction.BATTERY -> dispatchSetting(SystemHealthSettingsTarget.BATTERY)
                            HealthWarningAction.NONE -> Unit
                        }
                    }
                )

                // Resource Gauges Card (RAM, Internal Storage, App Heap)
                val ramColor = when {
                    !snapshot.memory.isSystemRamAvailable -> palette.textSecondary
                    snapshot.memory.isLowMemory || snapshot.memory.availableRamPercent < 10 -> palette.errorCoral
                    snapshot.memory.availableRamPercent < 20 -> palette.warningAmber
                    else -> palette.accent
                }
                val storageColor = when {
                    !snapshot.storage.isInternalAvailable -> palette.textSecondary
                    snapshot.storage.internalFreePercent < 8 -> palette.errorCoral
                    snapshot.storage.internalFreePercent < 15 -> palette.warningAmber
                    else -> palette.statusGreen
                }
                val heapUsedPct = (snapshot.memory.appHeapUsedFraction * 100f).toInt().coerceIn(0, 100)
                val heapColor = when {
                    heapUsedPct >= 85 -> palette.errorCoral
                    heapUsedPct >= 70 -> palette.warningAmber
                    else -> palette.accentSoft
                }

                PerformanceSectionCard(
                    title = stringResource(R.string.health_dashboard_gauges_title),
                    modifier = Modifier.testTag("health_gauges_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        HealthArcGauge(
                            label = stringResource(R.string.perf_centre_system_ram),
                            valueText = "${(snapshot.memory.usedRamFraction * 100f).toInt()}%",
                            subText = if (snapshot.memory.isSystemRamAvailable) {
                                "${SystemPerformanceEvaluator.formatBytes(snapshot.memory.availableRamBytes)} free"
                            } else {
                                stringResource(R.string.perf_centre_restricted_short)
                            },
                            usedFraction = snapshot.memory.usedRamFraction,
                            arcColor = ramColor,
                            isAvailable = snapshot.memory.isSystemRamAvailable,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("health_ram_gauge")
                        )
                        HealthArcGauge(
                            label = stringResource(R.string.perf_centre_internal_storage),
                            valueText = "${(snapshot.storage.internalUsedFraction * 100f).toInt()}%",
                            subText = if (snapshot.storage.isInternalAvailable) {
                                "${SystemPerformanceEvaluator.formatBytes(snapshot.storage.internalAvailableBytes)} free"
                            } else {
                                stringResource(R.string.perf_centre_restricted_short)
                            },
                            usedFraction = snapshot.storage.internalUsedFraction,
                            arcColor = storageColor,
                            isAvailable = snapshot.storage.isInternalAvailable,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("health_storage_gauge")
                        )
                        HealthArcGauge(
                            label = stringResource(R.string.health_dashboard_gauge_heap),
                            valueText = "$heapUsedPct%",
                            subText = SystemPerformanceEvaluator.formatBytes(snapshot.memory.appHeapUsedBytes),
                            usedFraction = snapshot.memory.appHeapUsedFraction,
                            arcColor = heapColor,
                            isAvailable = snapshot.memory.appHeapMaxBytes > 0L,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("health_heap_gauge")
                        )
                    }
                }

                // Memory card
                PerformanceSectionCard(
                    title = stringResource(R.string.perf_centre_memory_title),
                    modifier = Modifier.testTag("perf_memory_card")
                ) {
                    if (snapshot.memory.isSystemRamAvailable) {
                        PerformanceBarMetric(
                            title = stringResource(R.string.perf_centre_system_ram),
                            summaryValue = "${snapshot.memory.availableRamPercent}% free",
                            progressFraction = snapshot.memory.usedRamFraction,
                            barColor = ramColor,
                            caption = "${SystemPerformanceEvaluator.formatBytes(snapshot.memory.usedRamBytes)} used • " +
                                "${SystemPerformanceEvaluator.formatBytes(snapshot.memory.availableRamBytes)} free of " +
                                SystemPerformanceEvaluator.formatBytes(snapshot.memory.totalRamBytes)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PerformanceInfoRow(
                            label = stringResource(R.string.perf_centre_low_mem_flag),
                            value = if (snapshot.memory.isLowMemory) {
                                stringResource(R.string.perf_centre_yes_low)
                            } else {
                                stringResource(R.string.perf_centre_normal)
                            },
                            isWarning = snapshot.memory.isLowMemory
                        )
                        if (snapshot.memory.lowMemoryThresholdBytes > 0L) {
                            PerformanceInfoRow(
                                label = stringResource(R.string.perf_centre_low_mem_threshold),
                                value = SystemPerformanceEvaluator.formatBytes(snapshot.memory.lowMemoryThresholdBytes)
                            )
                        }
                    } else {
                        PerformanceInfoRow(
                            label = stringResource(R.string.perf_centre_system_ram),
                            value = stringResource(R.string.perf_centre_restricted_android),
                            isRestricted = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(8.dp))

                    PerformanceBarMetric(
                        title = stringResource(R.string.perf_centre_app_heap),
                        summaryValue = "$heapUsedPct% used",
                        progressFraction = snapshot.memory.appHeapUsedFraction,
                        barColor = palette.accentSoft,
                        caption = "${SystemPerformanceEvaluator.formatBytes(snapshot.memory.appHeapUsedBytes)} used of " +
                            "${SystemPerformanceEvaluator.formatBytes(snapshot.memory.appHeapMaxBytes)} limit"
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.perf_centre_no_cleaner_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                // Storage card
                PerformanceSectionCard(
                    title = stringResource(R.string.perf_centre_storage_title),
                    modifier = Modifier.testTag("perf_storage_card")
                ) {
                    if (snapshot.storage.isInternalAvailable) {
                        PerformanceBarMetric(
                            title = stringResource(R.string.perf_centre_internal_storage),
                            summaryValue = "${snapshot.storage.internalFreePercent}% free",
                            progressFraction = snapshot.storage.internalUsedFraction,
                            barColor = storageColor,
                            caption = "${SystemPerformanceEvaluator.formatBytes(snapshot.storage.internalUsedBytes)} used • " +
                                "${SystemPerformanceEvaluator.formatBytes(snapshot.storage.internalAvailableBytes)} free of " +
                                SystemPerformanceEvaluator.formatBytes(snapshot.storage.internalTotalBytes)
                        )
                    } else {
                        PerformanceInfoRow(
                            label = stringResource(R.string.perf_centre_internal_storage),
                            value = stringResource(R.string.perf_centre_restricted_android),
                            isRestricted = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val approxSuffix = if (snapshot.storage.appSizeTruncated) "+" else ""
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_app_data),
                        value = "${SystemPerformanceEvaluator.formatBytes(snapshot.storage.appFilesBytes)}$approxSuffix"
                    )
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_app_cache),
                        value = "${SystemPerformanceEvaluator.formatBytes(snapshot.storage.appCacheBytes)}$approxSuffix"
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenStorageSettings()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("perf_open_storage_settings_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.perf_centre_open_storage_settings))
                    }
                }

                // Battery status card (honest — never fabricates unavailable battery health/temp)
                HealthBatteryCard(
                    battery = snapshot.battery,
                    onOpenBatterySettings = { dispatchSetting(SystemHealthSettingsTarget.BATTERY) }
                )
            }
        }

        val rightColumn: @Composable () -> Unit = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Live In-App Performance Monitor
                HealthAppPerformanceCard(
                    appPerformance = snapshot.appPerformance,
                    frameMetrics = frameMetrics,
                    heapHistoryPercent = heapHistoryPercent
                )

                // Versions card
                PerformanceSectionCard(
                    title = stringResource(R.string.perf_centre_versions_title),
                    modifier = Modifier.testTag("perf_versions_card")
                ) {
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_app_version),
                        value = "${snapshot.appVersion.appVersionName} (build ${snapshot.appVersion.appVersionCode})",
                        testTag = "perf_app_version_row"
                    )
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_android_version),
                        value = "Android ${snapshot.appVersion.androidRelease} (API ${snapshot.appVersion.sdkInt})",
                        testTag = "perf_android_version_row"
                    )
                    if (snapshot.appVersion.securityPatch.isNotBlank()) {
                        PerformanceInfoRow(
                            label = stringResource(R.string.perf_centre_security_patch),
                            value = snapshot.appVersion.securityPatch
                        )
                    }
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_os_build),
                        value = snapshot.appVersion.osBuildId.ifBlank { stringResource(R.string.perf_centre_unavailable) }
                    )
                    if (snapshot.appVersion.displayResolution.isNotBlank()) {
                        val dispText = listOf(
                            snapshot.appVersion.displayResolution,
                            snapshot.appVersion.displayRefreshHz
                        ).filter { it.isNotBlank() }.joinToString(" • ")
                        PerformanceInfoRow(
                            label = stringResource(R.string.perf_centre_display),
                            value = dispText
                        )
                    }
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_package),
                        value = snapshot.appVersion.packageName
                    )
                }

                // CPU & Hardware card
                PerformanceSectionCard(
                    title = stringResource(R.string.perf_centre_cpu_title),
                    modifier = Modifier.testTag("perf_cpu_card")
                ) {
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_cpu_cores),
                        value = if (snapshot.cpuHardware.logicalCores > 0) {
                            "${snapshot.cpuHardware.logicalCores} logical cores"
                        } else {
                            stringResource(R.string.perf_centre_unavailable)
                        }
                    )
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_abis),
                        value = snapshot.cpuHardware.supportedAbis.ifBlank { stringResource(R.string.perf_centre_unavailable) }
                    )
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_device),
                        value = "${snapshot.cpuHardware.manufacturer} ${snapshot.cpuHardware.model}".trim()
                            .ifBlank { stringResource(R.string.perf_centre_unavailable) }
                    )
                    if (snapshot.cpuHardware.hardware.isNotBlank()) {
                        PerformanceInfoRow(
                            label = stringResource(R.string.perf_centre_hardware),
                            value = snapshot.cpuHardware.hardware
                        )
                    }
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_thermal_status),
                        value = snapshot.cpuHardware.thermalStatusLabel,
                        isWarning = snapshot.cpuHardware.thermalStatusSevere,
                        isRestricted = !snapshot.cpuHardware.thermalStatusAvailable
                    )
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_live_cpu_usage),
                        value = snapshot.cpuHardware.liveCpuUsageNote,
                        isRestricted = true,
                        testTag = "perf_cpu_restricted_row"
                    )
                    PerformanceInfoRow(
                        label = stringResource(R.string.perf_centre_cpu_temp),
                        value = snapshot.cpuHardware.cpuTempNote,
                        isRestricted = true
                    )
                }

                // Android System Settings Shortcuts
                HealthSystemShortcutsCard(onOpenTarget = dispatchSetting)

                // Diagnostics card
                PerformanceSectionCard(
                    title = stringResource(R.string.perf_centre_diagnostics_title),
                    modifier = Modifier.testTag("perf_diagnostics_card")
                ) {
                    snapshot.diagnostics.forEach { item ->
                        PerformanceInfoRow(
                            label = item.label,
                            value = item.value,
                            isWarning = item.isWarning,
                            isRestricted = item.isRestricted
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenAppInfo()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("perf_open_app_info_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.settings(filled = true),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.perf_centre_open_app_info))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelElevated.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.info(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.perf_centre_honest_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (maxWidth >= 780.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        leftColumn()
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        rightColumn()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    leftColumn()
                    rightColumn()
                }
            }
        }
    }
}
