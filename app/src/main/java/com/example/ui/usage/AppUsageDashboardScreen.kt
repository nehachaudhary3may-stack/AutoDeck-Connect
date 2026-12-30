package com.example.ui.usage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.usage.AppUsageAnalytics
import com.example.usage.AppUsageCategory
import com.example.usage.AppUsageRange
import com.example.usage.AppUsageSnapshot
import com.example.usage.AppUsageSortOrder

@Composable
fun AppUsageDashboardScreen(
    snapshot: AppUsageSnapshot,
    isLoading: Boolean,
    selectedRange: AppUsageRange,
    onSelectRange: (AppUsageRange) -> Unit,
    onRefresh: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenApp: (InstalledApp) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(AppUsageCategory.ALL) }
    var sortOrder by remember(snapshot.hasUsageAccess) {
        mutableStateOf(
            if (snapshot.hasUsageAccess) AppUsageSortOrder.MOST_USED else AppUsageSortOrder.NAME_AZ
        )
    }

    val filteredEntries = remember(
        snapshot.entries,
        searchQuery,
        selectedCategory,
        sortOrder,
        snapshot.hasUsageAccess
    ) {
        AppUsageAnalytics.filterAndSort(
            entries = snapshot.entries,
            query = searchQuery,
            category = selectedCategory,
            sortOrder = sortOrder,
            hasUsageAccess = snapshot.hasUsageAccess
        )
    }

    val maxForegroundMs = remember(snapshot.entries) {
        snapshot.entries.maxOfOrNull { it.foregroundTimeMs ?: 0L } ?: 0L
    }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("app_usage_dashboard_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = { playUiClick(); onBack() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("app_usage_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_usage_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${snapshot.entries.size} installed apps • ${stringResource(R.string.app_usage_subtitle)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Permission Status Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (snapshot.hasUsageAccess) palette.accentContainer else palette.panelElevated
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("app_usage_permission_status_badge")
            ) {
                Text(
                    text = stringResource(
                        if (snapshot.hasUsageAccess) R.string.app_usage_permission_badge_on
                        else R.string.app_usage_permission_badge_off
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (snapshot.hasUsageAccess) palette.accent else palette.textSecondary,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = { playUiClick(); onRefresh() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("app_usage_refresh_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = "Refresh app usage",
                        tint = palette.textPrimary
                    )
                }
            }
        }

        // Search & Filter Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.app_usage_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.search(),
                            contentDescription = null,
                            tint = palette.accent
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { playUiClick(); searchQuery = "" },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("app_usage_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = "Clear search",
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.panelMid,
                        unfocusedContainerColor = palette.panelMid,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedPlaceholderColor = palette.textSecondary,
                        unfocusedPlaceholderColor = palette.textSecondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_usage_search_input")
                )

                if (snapshot.hasUsageAccess) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppUsageRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { playUiClick(); onSelectRange(range) },
                                label = { Text(range.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("app_usage_range_${range.key}")
                            )
                        }
                    }
                }
            }

            // Category chips + sort options
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppUsageCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { playUiClick(); selectedCategory = category },
                        label = { Text(category.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("app_usage_category_${category.key}")
                    )
                }

                Spacer(Modifier.width(8.dp))

                val availableSorts = if (snapshot.hasUsageAccess) {
                    AppUsageSortOrder.entries
                } else {
                    listOf(AppUsageSortOrder.NAME_AZ)
                }
                availableSorts.forEach { order ->
                    FilterChip(
                        selected = sortOrder == order,
                        onClick = { playUiClick(); sortOrder = order },
                        label = { Text(order.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("app_usage_sort_${order.key}")
                    )
                }
            }
        }

        HorizontalDivider(
            color = palette.borderSubtle.copy(alpha = 0.6f),
            modifier = Modifier.padding(top = 6.dp)
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val useTwoColumns = maxWidth >= 780.dp
            val rowPairs = remember(filteredEntries, useTwoColumns) {
                if (useTwoColumns) filteredEntries.chunked(2) else filteredEntries.map { listOf(it) }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("app_usage_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!snapshot.hasUsageAccess) {
                    item(key = "permission_banner") {
                        UsageAccessPermissionBanner(
                            onOpenUsageAccessSettings = {
                                playUiClick()
                                onOpenUsageAccessSettings()
                            }
                        )
                    }
                } else {
                    item(key = "summary_strip") {
                        UsageSummaryStrip(snapshot = snapshot)
                    }

                    if (snapshot.errorMessage != null) {
                        item(key = "error_note") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.panelMid,
                                border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = snapshot.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.errorCoral,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    if (snapshot.frequentApps.isNotEmpty()) {
                        item(key = "frequent_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.app_usage_frequent_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.testTag("app_usage_frequent_row")
                                ) {
                                    items(snapshot.frequentApps, key = { "freq_${it.app.packageName}" }) { item ->
                                        FrequentAppTile(
                                            entry = item,
                                            maxForegroundMs = maxForegroundMs,
                                            onClick = {
                                                playUiClick()
                                                onOpenApp(item.app)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!isLoading) {
                        item(key = "no_stats_note") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.panelMid,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_usage_empty_stats_note")
                            ) {
                                Text(
                                    text = stringResource(R.string.app_usage_empty_no_stats),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "installed_header") {
                    Text(
                        text = "${stringResource(R.string.app_usage_all_apps_title)} (${filteredEntries.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }

                if (filteredEntries.isEmpty()) {
                    item(key = "empty_filter") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.panelMid,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_usage_empty_filter_state")
                        ) {
                            Text(
                                text = stringResource(R.string.app_usage_empty_filter),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = rowPairs,
                        key = { pair -> pair.joinToString("|") { it.app.packageName } }
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { entry ->
                                InstalledAppUsageCard(
                                    entry = entry,
                                    hasUsageAccess = snapshot.hasUsageAccess,
                                    maxForegroundMs = maxForegroundMs,
                                    nowMs = snapshot.collectedAtMs,
                                    onOpen = {
                                        playUiClick()
                                        onOpenApp(entry.app)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (useTwoColumns && pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                item(key = "offline_footer") {
                    Text(
                        text = stringResource(R.string.app_usage_offline_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
