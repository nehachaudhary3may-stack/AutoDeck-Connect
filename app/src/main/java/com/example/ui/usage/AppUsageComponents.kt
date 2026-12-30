package com.example.ui.usage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.usage.AppUsageAnalytics
import com.example.usage.AppUsageSnapshot
import com.example.usage.InstalledAppUsageEntry

@Composable
internal fun UsageAccessPermissionBanner(
    onOpenUsageAccessSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_usage_permission_banner")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.lock(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_usage_permission_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = stringResource(R.string.app_usage_permission_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            Button(
                onClick = onOpenUsageAccessSettings,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("app_usage_grant_permission_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.settings(filled = true),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.app_usage_permission_grant),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun UsageSummaryStrip(
    snapshot: AppUsageSnapshot,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val totalFgText = snapshot.totalForegroundTimeMs?.let {
        if (it > 0L) AppUsageAnalytics.formatDuration(it) else "0m"
    } ?: "—"
    val topApp = snapshot.frequentApps.firstOrNull()?.app?.label ?: "None yet"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_usage_summary_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SummaryMetricTile(
            label = "Foreground (${snapshot.range.label})",
            value = totalFgText,
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "Active Apps",
            value = snapshot.activeAppCount.toString(),
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "Most Used",
            value = topApp,
            modifier = Modifier.weight(1.2f)
        )
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun FrequentAppTile(
    entry: InstalledAppUsageEntry,
    maxForegroundMs: Long,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val fg = entry.foregroundTimeMs ?: 0L
    val fraction = if (maxForegroundMs > 0L) (fg.toFloat() / maxForegroundMs.toFloat()).coerceIn(0.05f, 1f) else 0f

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .width(156.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("app_usage_frequent_${entry.app.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StyledAppIcon(
                    drawable = entry.app.icon,
                    contentDescription = entry.app.label,
                    cacheKey = entry.app.packageName,
                    modifier = Modifier.size(34.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.app.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = AppUsageAnalytics.formatDuration(fg),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.panelElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.accent)
                )
            }
        }
    }
}

@Composable
internal fun InstalledAppUsageCard(
    entry: InstalledAppUsageEntry,
    hasUsageAccess: Boolean,
    maxForegroundMs: Long,
    nowMs: Long,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val fg = entry.foregroundTimeMs ?: 0L
    val fraction = if (hasUsageAccess && maxForegroundMs > 0L && fg > 0L) {
        (fg.toFloat() / maxForegroundMs.toFloat()).coerceIn(0.04f, 1f)
    } else {
        0f
    }

    val metaLine = if (!hasUsageAccess) {
        entry.app.packageName
    } else {
        val parts = buildList {
            add(if (fg > 0L) AppUsageAnalytics.formatDuration(fg) else "No foreground time")
            val launches = entry.launchCount ?: 0
            if (launches > 0) {
                add(if (launches == 1) "1 launch" else "$launches launches")
            }
            if (entry.lastTimeUsedMs != null) {
                add(AppUsageAnalytics.formatLastUsed(entry.lastTimeUsedMs, nowMs))
            }
        }
        parts.joinToString(" • ")
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_usage_row_${entry.app.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StyledAppIcon(
                    drawable = entry.app.icon,
                    contentDescription = entry.app.label,
                    cacheKey = entry.app.packageName,
                    modifier = Modifier.size(40.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = entry.app.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.panelElevated)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = entry.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasUsageAccess && entry.hasRecordedUsage) palette.accentSoft else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpen,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("app_usage_open_${entry.app.packageName}")
                ) {
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }

            if (hasUsageAccess && fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.panelElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(4.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.accent)
                    )
                }
            }
        }
    }
}
