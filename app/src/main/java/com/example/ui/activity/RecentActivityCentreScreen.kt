package com.example.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.activity.RecentActivityConfig
import com.example.activity.RecentActivityEngine
import com.example.activity.RecentActivityEntry
import com.example.activity.RecentActivityFilter
import com.example.activity.RecentActivityType
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * Minimal automotive Recent Activity Centre displaying real AutoDeck-observed app launches,
 * music/media tracks, and visited AutoDeck screens organized by time with local persistence.
 */
@Composable
fun RecentActivityCentreScreen(
    config: RecentActivityConfig,
    installedApps: List<InstalledApp>,
    hasNotificationAccess: Boolean,
    nowMs: Long = System.currentTimeMillis(),
    onReopenEntry: (RecentActivityEntry) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onToggleHistoryEnabled: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var activeFilter by rememberSaveable { mutableStateOf(RecentActivityFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val appsByPackage = remember(installedApps) {
        installedApps.associateBy { it.packageName.lowercase() }
    }
    val groups = remember(config.entries, activeFilter, nowMs) {
        RecentActivityEngine.groupByTimeBucket(
            entries = config.entries,
            filter = activeFilter,
            nowMs = nowMs
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("recent_activity_screen")
    ) {
        ThemeDecorativeBackground(
            palette = palette,
            intensity = 0.55f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // OEM Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("recent_activity_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.recent_activity_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.recent_activity_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.recent_activity_save_toggle),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Switch(
                        checked = config.historyEnabled,
                        onCheckedChange = { enabled ->
                            playUiClick()
                            onToggleHistoryEnabled(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("recent_activity_history_switch")
                    )
                }

                OutlinedButton(
                    enabled = config.entries.isNotEmpty(),
                    onClick = {
                        playUiClick()
                        showClearConfirm = true
                    },
                    border = BorderStroke(
                        1.dp,
                        if (config.entries.isNotEmpty()) palette.accent.copy(alpha = 0.6f) else palette.borderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("recent_activity_clear_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.recent_activity_clear_cta), maxLines = 1)
                }
            }

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RecentActivityFilter.entries.forEach { filter ->
                    val count = remember(config.entries, filter) {
                        config.entries.count { filter.matches(it.type) }
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = {
                            playUiClick()
                            activeFilter = filter
                        },
                        label = { Text("${filter.label} ($count)", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("recent_activity_filter_${filter.key}")
                    )
                }
            }

            // Disabled History Notice
            if (!config.historyEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recent_activity_disabled_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.recent_activity_disabled_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                playUiClick()
                                onToggleHistoryEnabled(true)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("recent_activity_enable_button")
                        ) {
                            Text("Enable", color = palette.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Time-grouped activity list or crisp empty state
            if (groups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .testTag("recent_activity_empty_state")
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.history(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = stringResource(R.string.recent_activity_empty_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (!config.historyEnabled) {
                                    stringResource(R.string.recent_activity_empty_disabled_body)
                                } else {
                                    stringResource(R.string.recent_activity_empty_body)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("recent_activity_list"),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groups.forEach { group ->
                        item(key = "header_${group.bucket.name}") {
                            Text(
                                text = group.bucket.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                            )
                        }

                        items(group.entries, key = { it.id }) { entry ->
                            val resolvedApp = when (entry.type) {
                                RecentActivityType.APP -> appsByPackage[entry.targetKey.lowercase()]
                                RecentActivityType.MEDIA -> if (!entry.isUsbMedia && entry.targetKey.isNotBlank()) {
                                    appsByPackage[entry.targetKey.lowercase()]
                                } else null
                                RecentActivityType.SCREEN -> null
                            }
                            val isAvailable = when (entry.type) {
                                RecentActivityType.APP -> resolvedApp != null
                                RecentActivityType.MEDIA -> entry.isUsbMedia || entry.targetKey.isBlank() || resolvedApp != null
                                RecentActivityType.SCREEN -> true
                            }
                            RecentActivityRow(
                                entry = entry,
                                resolvedApp = resolvedApp,
                                isAvailable = isAvailable,
                                timeLabel = RecentActivityEngine.formatTimestamp(entry.timestampMs, nowMs),
                                onReopen = {
                                    playUiClick()
                                    onReopenEntry(entry)
                                },
                                onRemove = {
                                    playUiClick()
                                    onRemoveEntry(entry.id)
                                }
                            )
                        }
                    }
                }
            }

            // Concise honest Android privacy & restriction footer
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelTop.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (hasNotificationAccess) {
                            stringResource(R.string.recent_activity_privacy_note)
                        } else {
                            stringResource(R.string.recent_activity_privacy_note_no_media_access)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = palette.panelTop,
            title = {
                Text(
                    text = stringResource(R.string.recent_activity_clear_confirm_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.recent_activity_clear_confirm_body),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        playUiClick()
                        showClearConfirm = false
                        onClearHistory()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("recent_activity_clear_confirm_button")
                ) {
                    Text(stringResource(R.string.recent_activity_clear_cta), color = palette.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirm = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun RecentActivityRow(
    entry: RecentActivityEntry,
    resolvedApp: InstalledApp?,
    isAvailable: Boolean,
    timeLabel: String,
    onReopen: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = palette.panelMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (isAvailable) palette.borderSubtle else palette.accent.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isAvailable) 1f else 0.72f)
            .clip(shape)
            .clickable(onClick = onReopen)
            .testTag("recent_activity_item_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (resolvedApp != null) {
                StyledAppIcon(
                    drawable = resolvedApp.icon,
                    contentDescription = entry.title,
                    cacheKey = resolvedApp.uniqueKey,
                    modifier = Modifier.size(38.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panelElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (entry.type) {
                            RecentActivityType.APP -> AutoDeckKiaNavGlyphs.warning()
                            RecentActivityType.MEDIA -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
                            RecentActivityType.SCREEN -> AutoDeckKiaNavGlyphs.layers(filled = true)
                        },
                        contentDescription = entry.type.label,
                        tint = if (isAvailable) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = when {
                    entry.type == RecentActivityType.APP && !isAvailable -> "Not installed on device"
                    entry.subtitle.isNotBlank() -> entry.subtitle
                    else -> entry.sourceLabel
                }
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isAvailable) palette.textSecondary else palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.type.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = palette.accent
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("recent_activity_remove_${entry.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = stringResource(R.string.recent_activity_remove_cd),
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
