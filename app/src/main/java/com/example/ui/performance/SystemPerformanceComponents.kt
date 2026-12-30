package com.example.ui.performance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.PerformanceHealthStatus
import com.example.system.SystemPerformanceEvaluator
import com.example.system.SystemPerformanceSnapshot
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun PerformanceOverviewCard(
    snapshot: SystemPerformanceSnapshot,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val statusColor = when (snapshot.healthStatus) {
        PerformanceHealthStatus.HEALTHY -> palette.statusGreen
        PerformanceHealthStatus.MODERATE -> palette.warningAmber
        PerformanceHealthStatus.ATTENTION -> palette.errorCoral
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("perf_overview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (snapshot.healthStatus) {
                            PerformanceHealthStatus.HEALTHY -> AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                            PerformanceHealthStatus.MODERATE -> AutoDeckKiaNavGlyphs.info(filled = true)
                            PerformanceHealthStatus.ATTENTION -> AutoDeckKiaNavGlyphs.warning()
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = snapshot.healthStatus.label,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("perf_overview_status")
                    )
                }

                Text(
                    text = stringResource(
                        R.string.perf_centre_updated_at,
                        SystemPerformanceEvaluator.formatTimestamp(snapshot.capturedAtMs)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            Text(
                text = snapshot.healthSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverviewStatTile(
                    label = stringResource(R.string.perf_centre_stat_ram_free),
                    value = if (snapshot.memory.isSystemRamAvailable) {
                        SystemPerformanceEvaluator.formatBytes(snapshot.memory.availableRamBytes)
                    } else {
                        stringResource(R.string.perf_centre_restricted_short)
                    },
                    accentColor = if (snapshot.memory.isLowMemory) palette.errorCoral else palette.accent,
                    modifier = Modifier.weight(1f)
                )
                OverviewStatTile(
                    label = stringResource(R.string.perf_centre_stat_storage_free),
                    value = if (snapshot.storage.isInternalAvailable) {
                        SystemPerformanceEvaluator.formatBytes(snapshot.storage.internalAvailableBytes)
                    } else {
                        stringResource(R.string.perf_centre_restricted_short)
                    },
                    accentColor = if (snapshot.storage.isInternalAvailable && snapshot.storage.internalFreePercent < 10) {
                        palette.errorCoral
                    } else {
                        palette.accent
                    },
                    modifier = Modifier.weight(1f)
                )
                OverviewStatTile(
                    label = stringResource(R.string.perf_centre_stat_thermal),
                    value = snapshot.cpuHardware.thermalStatusLabel,
                    accentColor = if (snapshot.cpuHardware.thermalStatusSevere) palette.errorCoral else statusColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OverviewStatTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PerformanceBarMetric(
    title: String,
    summaryValue: String,
    progressFraction: Float,
    barColor: Color,
    caption: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = summaryValue,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = barColor
            )
        }
        LinearProgressIndicator(
            progress = { progressFraction.coerceIn(0f, 1f) },
            color = barColor,
            trackColor = palette.sliderTrackBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
fun PerformanceInfoRow(
    label: String,
    value: String,
    isWarning: Boolean = false,
    isRestricted: Boolean = false,
    testTag: String? = null
) {
    val palette = LocalAutoDeckTheme.current
    val valueColor = when {
        isWarning -> palette.warningAmber
        isRestricted -> palette.textSecondary
        else -> palette.textPrimary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            modifier = Modifier.weight(0.46f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (isRestricted) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.weight(0.54f)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = valueColor,
                modifier = Modifier.weight(0.54f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PerformanceSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
