package com.example.ui.performance

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.AppPerformanceSnapshot
import com.example.system.BatterySnapshot
import com.example.system.FrameMetricsSample
import com.example.system.HealthWarningAction
import com.example.system.HealthWarningItem
import com.example.system.HealthWarningSeverity
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemHealthSettingsTarget
import com.example.system.SystemPerformanceEvaluator
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale

/**
 * Lightweight automotive radial arc gauge for RAM, internal storage, or app heap usage.
 */
@Composable
fun HealthArcGauge(
    label: String,
    valueText: String,
    subText: String,
    usedFraction: Float,
    arcColor: Color,
    isAvailable: Boolean,
    modifier: Modifier = Modifier,
    gaugeSize: Dp = 112.dp,
    strokeWidth: Dp = 10.dp
) {
    val palette = LocalAutoDeckTheme.current
    val animatedFraction by animateFloatAsState(
        targetValue = if (isAvailable) usedFraction.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "health_arc_$label"
    )
    val trackColor = palette.sliderTrackBg
    val accessibilityText = if (isAvailable) "$label: $valueText used, $subText" else "$label: Unavailable"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = accessibilityText
        }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(gaugeSize)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = strokeWidth.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                val topLeft = Offset(inset, inset)
                val startAngle = 135f
                val maxSweep = 270f

                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                if (isAvailable && animatedFraction > 0.005f) {
                    drawArc(
                        color = arcColor,
                        startAngle = startAngle,
                        sweepAngle = maxSweep * animatedFraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isAvailable) valueText else "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isAvailable) arcColor else palette.textSecondary,
                    maxLines = 1
                )
                Text(
                    text = if (isAvailable) "used" else "restricted",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subText,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Lightweight Compose Canvas sparkline for real frame-time (ms) or session heap history samples.
 */
@Composable
fun HealthSparklineChart(
    samples: List<Float>,
    lineColor: Color,
    unitLabel: String,
    emptyMessage: String,
    modifier: Modifier = Modifier,
    referenceLineValue: Float? = null,
    referenceLineLabel: String? = null,
    chartHeight: Dp = 76.dp
) {
    val palette = LocalAutoDeckTheme.current

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated.copy(alpha = 0.52f),
        border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        if (samples.size < 2) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val minVal = samples.minOrNull() ?: 0f
            val maxRaw = samples.maxOrNull() ?: 1f
            val refVal = referenceLineValue ?: 0f
            val maxVal = maxOf(maxRaw, refVal * 1.1f, minVal + 1f)
            val avgVal = samples.average().toFloat()

            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(Locale.US, "Avg %.1f %s", avgVal, unitLabel),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "Range %.1f–%.1f %s", minVal, maxRaw, unitLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight - 28.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val range = (maxVal - 0f).coerceAtLeast(1f)

                    if (referenceLineValue != null && referenceLineValue in 0f..maxVal) {
                        val refY = h - (referenceLineValue / range) * h
                        drawLine(
                            color = palette.warningAmber.copy(alpha = 0.55f),
                            start = Offset(0f, refY),
                            end = Offset(w, refY),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    }

                    val stepX = w / (samples.size - 1).coerceAtLeast(1)
                    val linePath = Path()
                    val fillPath = Path()

                    samples.forEachIndexed { idx, value ->
                        val x = idx * stepX
                        val norm = (value / range).coerceIn(0f, 1f)
                        val y = h - norm * h
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(w, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )

                    val lastX = (samples.size - 1) * stepX
                    val lastY = h - (samples.last() / range).coerceIn(0f, 1f) * h
                    drawCircle(
                        color = lineColor,
                        radius = 4f,
                        center = Offset(lastX, lastY)
                    )
                }

                if (!referenceLineLabel.isNullOrBlank()) {
                    Text(
                        text = referenceLineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warningAmber
                    )
                }
            }
        }
    }
}

/**
 * Prominent banner listing active low-RAM, low-storage, thermal, or low-battery warnings.
 */
@Composable
fun HealthWarningsCard(
    warnings: List<HealthWarningItem>,
    onActionClick: (HealthWarningAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    if (warnings.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.statusGreen.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, palette.statusGreen.copy(alpha = 0.4f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("health_warnings_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                    contentDescription = null,
                    tint = palette.statusGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.health_dashboard_no_warnings),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
            }
        }
        return
    }

    val hasCritical = warnings.any { it.severity == HealthWarningSeverity.CRITICAL }
    val bannerColor = if (hasCritical) palette.errorCoral else palette.warningAmber

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bannerColor.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("health_warnings_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.warning(),
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.health_dashboard_warnings_title, warnings.size),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = bannerColor
                )
            }

            warnings.forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider(color = bannerColor.copy(alpha = 0.25f))
                }
                val rowColor = if (item.severity == HealthWarningSeverity.CRITICAL) {
                    palette.errorCoral
                } else {
                    palette.warningAmber
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = rowColor
                        )
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    if (item.action != HealthWarningAction.NONE) {
                        val actionLabel = when (item.action) {
                            HealthWarningAction.STORAGE -> stringResource(R.string.health_dashboard_shortcut_storage)
                            HealthWarningAction.APP_INFO -> stringResource(R.string.health_dashboard_shortcut_apps)
                            HealthWarningAction.BATTERY -> stringResource(R.string.health_dashboard_shortcut_battery)
                            HealthWarningAction.NONE -> ""
                        }
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onActionClick(item.action)
                            },
                            border = BorderStroke(1.dp, rowColor.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = rowColor),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("health_warning_action_${item.id}")
                        ) {
                            Text(actionLabel, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Honest battery status card: displays level, charging state, and power source only if exposed.
 * Never fabricates battery health percentages or temperature readings.
 */
@Composable
fun HealthBatteryCard(
    battery: BatterySnapshot,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    PerformanceSectionCard(
        title = stringResource(R.string.health_dashboard_battery_title),
        modifier = modifier.testTag("health_battery_card")
    ) {
        if (battery.hasValidPercent) {
            val barColor = when {
                battery.isLowBattery && !battery.isCharging -> palette.errorCoral
                battery.isCharging -> palette.statusGreen
                battery.percent <= 30 -> palette.warningAmber
                else -> palette.accent
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${battery.percent}%",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = barColor,
                    modifier = Modifier.testTag("health_battery_percent")
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = barColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, barColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = battery.statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = barColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (battery.percent / 100f).coerceIn(0f, 1f) },
                color = barColor,
                trackColor = palette.sliderTrackBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(8.dp))
            PerformanceInfoRow(
                label = stringResource(R.string.health_dashboard_power_source),
                value = battery.powerSourceLabel
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.power(filled = false),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = battery.statusLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.health_dashboard_battery_unavailable_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        PerformanceInfoRow(
            label = stringResource(R.string.health_dashboard_battery_health),
            value = battery.healthNote,
            isRestricted = true,
            testTag = "health_battery_health_restricted"
        )

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                playUiClick()
                onOpenBatterySettings()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("health_open_battery_settings_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.health_dashboard_open_battery_settings), maxLines = 1)
        }
    }
}

/**
 * In-app performance monitor using Choreographer frame times (when resumed) and process heap stats.
 */
@Composable
fun HealthAppPerformanceCard(
    appPerformance: AppPerformanceSnapshot,
    frameMetrics: FrameMetricsSample,
    heapHistoryPercent: List<Float>,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    PerformanceSectionCard(
        title = stringResource(R.string.health_dashboard_app_perf_title),
        modifier = modifier.testTag("health_app_perf_card")
    ) {
        Text(
            text = stringResource(R.string.health_dashboard_app_perf_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniMetricTile(
                label = stringResource(R.string.health_dashboard_metric_fps),
                value = if (frameMetrics.totalSampledFrames >= 2) {
                    String.format(Locale.US, "%.0f fps", frameMetrics.averageFps)
                } else {
                    "Sampling..."
                },
                accent = when {
                    frameMetrics.totalSampledFrames < 2 -> palette.textSecondary
                    frameMetrics.averageFps >= 50f -> palette.statusGreen
                    frameMetrics.averageFps >= 35f -> palette.warningAmber
                    else -> palette.errorCoral
                },
                modifier = Modifier.weight(1f)
            )
            MiniMetricTile(
                label = stringResource(R.string.health_dashboard_metric_frame_time),
                value = if (frameMetrics.totalSampledFrames >= 2) {
                    String.format(Locale.US, "%.1f ms", frameMetrics.avgFrameTimeMs)
                } else {
                    "—"
                },
                accent = palette.accent,
                modifier = Modifier.weight(1f)
            )
            MiniMetricTile(
                label = stringResource(R.string.health_dashboard_metric_slow_frames),
                value = if (frameMetrics.totalSampledFrames >= 2) {
                    "${frameMetrics.slowFrameCount}/${frameMetrics.totalSampledFrames}"
                } else {
                    "—"
                },
                accent = if (frameMetrics.slowFrameCount > 3) palette.warningAmber else palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.health_dashboard_frame_chart_label),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        HealthSparklineChart(
            samples = frameMetrics.frameTimeSamplesMs,
            lineColor = palette.accent,
            unitLabel = "ms",
            emptyMessage = stringResource(R.string.health_dashboard_frame_chart_empty),
            referenceLineValue = 16.7f,
            referenceLineLabel = stringResource(R.string.health_dashboard_frame_budget_note)
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.health_dashboard_heap_trend_label),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        HealthSparklineChart(
            samples = heapHistoryPercent,
            lineColor = palette.accentSoft,
            unitLabel = "%",
            emptyMessage = stringResource(R.string.health_dashboard_heap_trend_empty),
            chartHeight = 64.dp
        )

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(6.dp))

        PerformanceInfoRow(
            label = stringResource(R.string.health_dashboard_process_state),
            value = appPerformance.processImportanceLabel
        )
        PerformanceInfoRow(
            label = stringResource(R.string.health_dashboard_native_heap),
            value = if (appPerformance.nativeHeapAllocatedBytes > 0L) {
                SystemPerformanceEvaluator.formatBytes(appPerformance.nativeHeapAllocatedBytes)
            } else {
                stringResource(R.string.perf_centre_unavailable)
            }
        )
        if (appPerformance.appMemoryClassMb > 0) {
            PerformanceInfoRow(
                label = stringResource(R.string.health_dashboard_memory_class),
                value = "${appPerformance.appMemoryClassMb} MB (large: ${appPerformance.appLargeMemoryClassMb} MB)"
            )
        }
        if (appPerformance.processUptimeMs > 0L) {
            PerformanceInfoRow(
                label = stringResource(R.string.health_dashboard_app_uptime),
                value = SystemPerformanceEvaluator.formatUptime(appPerformance.processUptimeMs)
            )
        }
        if (appPerformance.activeThreads > 0) {
            PerformanceInfoRow(
                label = stringResource(R.string.health_dashboard_active_threads),
                value = "${appPerformance.activeThreads}"
            )
        }
    }
}

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Shortcuts card providing safe access to relevant Android system settings screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthSystemShortcutsCard(
    onOpenTarget: (SystemHealthSettingsTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val shortcuts = listOf(
        Triple(SystemHealthSettingsTarget.STORAGE, stringResource(R.string.health_dashboard_shortcut_storage), "health_shortcut_storage"),
        Triple(SystemHealthSettingsTarget.APP_INFO, stringResource(R.string.health_dashboard_shortcut_app_info), "health_shortcut_app_info"),
        Triple(SystemHealthSettingsTarget.ALL_APPS, stringResource(R.string.health_dashboard_shortcut_apps), "health_shortcut_apps"),
        Triple(SystemHealthSettingsTarget.DISPLAY, stringResource(R.string.health_dashboard_shortcut_display), "health_shortcut_display"),
        Triple(SystemHealthSettingsTarget.SOUND, stringResource(R.string.health_dashboard_shortcut_sound), "health_shortcut_sound"),
        Triple(SystemHealthSettingsTarget.BATTERY, stringResource(R.string.health_dashboard_shortcut_battery), "health_shortcut_battery"),
        Triple(SystemHealthSettingsTarget.DEVICE_INFO, stringResource(R.string.health_dashboard_shortcut_device_info), "health_shortcut_device_info"),
        Triple(SystemHealthSettingsTarget.SYSTEM, stringResource(R.string.health_dashboard_shortcut_system), "health_shortcut_system")
    )

    PerformanceSectionCard(
        title = stringResource(R.string.health_dashboard_shortcuts_title),
        modifier = modifier.testTag("health_settings_shortcuts_card")
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            shortcuts.forEach { (target, label, tag) ->
                val icon = when (target) {
                    SystemHealthSettingsTarget.STORAGE -> AutoDeckKiaNavGlyphs.layers()
                    SystemHealthSettingsTarget.APP_INFO -> AutoDeckKiaNavGlyphs.info()
                    SystemHealthSettingsTarget.ALL_APPS -> AutoDeckKiaNavGlyphs.gridApps()
                    SystemHealthSettingsTarget.DISPLAY -> AutoDeckKiaVehicleMediaGlyphs.sun()
                    SystemHealthSettingsTarget.SOUND -> AutoDeckKiaVehicleMediaGlyphs.volume()
                    SystemHealthSettingsTarget.BATTERY -> AutoDeckKiaNavGlyphs.power()
                    SystemHealthSettingsTarget.DEVICE_INFO -> AutoDeckKiaVehicleMediaGlyphs.smartphone()
                    SystemHealthSettingsTarget.SYSTEM -> AutoDeckKiaNavGlyphs.settings()
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenTarget(target)
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = palette.panelElevated.copy(alpha = 0.55f),
                        contentColor = palette.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(tag)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(label, maxLines = 1)
                }
            }
        }
    }
}
