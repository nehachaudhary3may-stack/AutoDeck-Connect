package com.example.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.search.AutoDeckSearchEngine
import com.example.search.AutoDeckSearchItem
import com.example.search.SearchActionTarget
import com.example.search.SearchIndexCounts
import com.example.search.SearchResultCategory
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoDeckSearchScreen(
    searchIndex: List<AutoDeckSearchItem>,
    recentQueries: List<String>,
    onBack: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    onRemoveRecentQuery: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectResult: (AutoDeckSearchItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val focusManager = LocalFocusManager.current

    BackHandler(onBack = onBack)

    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(SearchResultCategory.ALL) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val counts = remember(searchIndex) { AutoDeckSearchEngine.computeCounts(searchIndex) }
    val results = remember(searchIndex, query, activeFilter) {
        AutoDeckSearchEngine.search(searchIndex, query, activeFilter)
    }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("autodeck_search_screen")
    ) {
        // Search Bar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { playUiClick(); onBack() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("autodeck_search_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.textPrimary
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.autodeck_search_placeholder),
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
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                playUiClick()
                                query = ""
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("autodeck_search_clear_input_button")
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (query.trim().length >= 2) {
                            onSubmitQuery(query.trim())
                        }
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("autodeck_search_input")
            )
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchResultCategory.entries.forEach { cat ->
                FilterChip(
                    selected = activeFilter == cat,
                    onClick = {
                        playUiClick()
                        activeFilter = cat
                    },
                    label = { Text(cat.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("autodeck_search_filter_${cat.key}")
                )
            }
        }

        HorizontalDivider(
            color = palette.borderSubtle.copy(alpha = 0.6f),
            modifier = Modifier.padding(top = 6.dp)
        )

        if (query.trim().isEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    OnDeviceIndexSummaryCard(counts = counts)
                }

                if (recentQueries.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.autodeck_search_recent_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                TextButton(
                                    onClick = {
                                        playUiClick()
                                        showClearHistoryDialog = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("autodeck_search_clear_history_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.autodeck_search_clear_history),
                                        color = palette.errorCoral
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recentQueries.forEach { recent ->
                                    RecentSearchPill(
                                        query = recent,
                                        onClick = {
                                            playUiClick()
                                            query = recent
                                            onSubmitQuery(recent)
                                        },
                                        onRemove = {
                                            playUiClick()
                                            onRemoveRecentQuery(recent)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.autodeck_search_offline_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        } else if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("autodeck_search_empty_state")
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.search(),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = stringResource(R.string.autodeck_search_empty_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.autodeck_search_empty_body, query.trim()),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                query = ""
                                activeFilter = SearchResultCategory.ALL
                            },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("autodeck_search_empty_clear_button")
                        ) {
                            Text(
                                text = stringResource(R.string.autodeck_search_clear_query),
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("autodeck_search_results_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = if (results.size == 1) "1 result on this device" else "${results.size} results on this device",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                items(results, key = { it.id }) { item ->
                    SearchResultCard(
                        item = item,
                        onClick = {
                            playUiClick()
                            if (query.trim().length >= 2) {
                                onSubmitQuery(query.trim())
                            }
                            onSelectResult(item)
                        }
                    )
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = palette.panelTop,
            title = {
                Text(
                    text = stringResource(R.string.autodeck_search_clear_history),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.autodeck_search_clear_history_confirm),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.errorCoral)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnDeviceIndexSummaryCard(counts: SearchIndexCounts) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("autodeck_search_index_summary")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Ready to search offline",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IndexCountChip("${counts.appCount} apps")
                IndexCountChip("${counts.screenCount} screens & settings")
                IndexCountChip("${counts.mediaCount} local media")
                IndexCountChip("${counts.documentCount} documents")
                IndexCountChip("${counts.recordCount} records")
            }
        }
    }
}

@Composable
private fun IndexCountChip(text: String) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.panelElevated)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun RecentSearchPill(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.testTag("autodeck_recent_chip_$query")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onClick)
                    .padding(vertical = 8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.history(),
                    contentDescription = null,
                    tint = palette.accentSoft,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = query,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("autodeck_recent_remove_$query")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = "Remove $query",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    item: AutoDeckSearchItem,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("autodeck_search_result_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = searchResultIcon(item),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.accentContainer)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1
                )
            }
        }
    }
}

private fun searchResultIcon(item: AutoDeckSearchItem): ImageVector = when (item.target) {
    is SearchActionTarget.LaunchApp -> AutoDeckKiaNavGlyphs.gridApps()
    is SearchActionTarget.OpenScreen -> AutoDeckKiaNavGlyphs.settings(filled = true)
    is SearchActionTarget.OpenRoute -> when (item.category) {
        SearchResultCategory.DOCUMENTS -> AutoDeckKiaVehicleMediaGlyphs.document()
        SearchResultCategory.RECORDS -> AutoDeckKiaVehicleMediaGlyphs.wrench()
        else -> AutoDeckKiaNavGlyphs.externalOpen()
    }
    is SearchActionTarget.PlayAudioTrack -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    is SearchActionTarget.OpenVideo -> AutoDeckKiaVehicleMediaGlyphs.video()
    is SearchActionTarget.OpenPlaylist -> AutoDeckKiaNavGlyphs.layers(filled = true)
}
