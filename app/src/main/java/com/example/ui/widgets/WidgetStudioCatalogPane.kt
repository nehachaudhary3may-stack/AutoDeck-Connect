package com.example.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetGalleryCategory
import com.example.widgets.WidgetSpanSize

/**
 * Searchable, categorized Widget Studio catalog displaying live previews driven by
 * real [WidgetDashboardDataSnapshot] state (never sample/placeholder data).
 */
@Composable
internal fun WidgetStudioCatalogPane(
    draftPlacements: List<DashboardWidgetPlacement>,
    data: WidgetDashboardDataSnapshot,
    analogClockStyleConfig: AnalogClockStyleConfig,
    onAddWidget: (AutoDeckWidgetType, WidgetSpanSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = remember(selectedCategoryKey) { WidgetGalleryCategory.fromKey(selectedCategoryKey) }
    val chosenSpans = remember { mutableStateMapOf<AutoDeckWidgetType, WidgetSpanSize>() }

    val countsByType = remember(draftPlacements) {
        draftPlacements.groupingBy { it.type }.eachCount()
    }

    val filteredWidgets = remember(searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        AutoDeckWidgetType.entries.filter { type ->
            val matchesCat = selectedCategory == null || type.category == selectedCategory
            val matchesQuery = q.isEmpty() ||
                type.title.lowercase().contains(q) ||
                type.subtitle.lowercase().contains(q) ||
                type.category.title.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.widget_studio_search_hint), maxLines = 1) },
            leadingIcon = {
                Icon(AutoDeckKiaNavGlyphs.search(), contentDescription = null, tint = palette.iconSubtle)
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Clear search", tint = palette.iconSubtle)
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.panelMid,
                unfocusedContainerColor = palette.panelMid,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_studio_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { playUiClick(); selectedCategoryKey = null },
                label = { Text("All (${AutoDeckWidgetType.entries.size})", maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accentContainer,
                    selectedLabelColor = palette.accent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("widget_studio_cat_all")
            )
            WidgetGalleryCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { playUiClick(); selectedCategoryKey = cat.key },
                    label = { Text(cat.title, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentContainer,
                        selectedLabelColor = palette.accent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_studio_cat_${cat.key}")
                )
            }
        }

        if (filteredWidgets.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching widgets found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredWidgets, key = { it.key }) { type ->
                    val chosenSpan = chosenSpans[type] ?: type.defaultSpan
                    val placedCount = countsByType[type] ?: 0
                    WidgetStudioCatalogCard(
                        type = type,
                        chosenSpan = chosenSpan,
                        placedCount = placedCount,
                        data = data,
                        analogClockStyleConfig = analogClockStyleConfig,
                        onSelectSpan = { chosenSpans[type] = it },
                        onAdd = { onAddWidget(type, chosenSpan) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetStudioCatalogCard(
    type: AutoDeckWidgetType,
    chosenSpan: WidgetSpanSize,
    placedCount: Int,
    data: WidgetDashboardDataSnapshot,
    analogClockStyleConfig: AnalogClockStyleConfig,
    onSelectSpan: (WidgetSpanSize) -> Unit,
    onAdd: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val previewHeight = when (chosenSpan) {
        WidgetSpanSize.COMPACT_1X1 -> 96.dp
        WidgetSpanSize.WIDE_2X1 -> 108.dp
        WidgetSpanSize.LARGE_2X2 -> 132.dp
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_studio_catalog_${type.key}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.accentContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = widgetTypeIcon(type),
                            contentDescription = type.title,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = type.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${type.category.title} • ${type.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (placedCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.statusGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.statusGreen.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Added ×$placedCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.statusGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Live Data Preview Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                    .padding(10.dp)
                    .testTag("widget_studio_preview_${type.key}"),
                contentAlignment = Alignment.BottomStart
            ) {
                if (type == AutoDeckWidgetType.SMART_STACK) {
                    SmartStackWidgetBody(
                        config = data.smartStackConfig,
                        spanSize = chosenSpan,
                        data = data,
                        actions = WidgetDashboardActions(),
                        analogClockStyleConfig = analogClockStyleConfig,
                        isEditMode = true,
                        onOpenConfigure = {}
                    )
                } else {
                    WidgetTileBodyContent(
                        type = type,
                        spanSize = chosenSpan,
                        data = data,
                        actions = WidgetDashboardActions(),
                        analogClockStyleConfig = analogClockStyleConfig,
                        isPreviewOnly = true
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                type.supportedSpans.forEach { span ->
                    val selected = span == chosenSpan
                    Surface(
                        onClick = { playUiClick(); onSelectSpan(span) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) palette.accentContainer else palette.panelElevated,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_studio_cat_size_${type.key}_${span.key}")
                    ) {
                        Text(
                            text = span.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) palette.accent else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = { playUiClick(); onAdd() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_studio_add_${type.key}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.widget_studio_add_widget), maxLines = 1)
                }
            }
        }
    }
}
