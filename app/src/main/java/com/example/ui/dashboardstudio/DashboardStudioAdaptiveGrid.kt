package com.example.ui.dashboardstudio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Adaptive head-unit dashboard grid used by both the Dashboard Studio Live Preview
 * and the Main Dashboard Page 1 when a custom Dashboard Studio layout is enabled.
 * Automatically adjusts column count and row heights to the available viewport size.
 */
@Composable
fun DashboardStudioAdaptiveGrid(
    config: DashboardStudioConfig,
    snapshot: DashboardStudioLiveSnapshot,
    actions: DashboardStudioWidgetActions,
    isPreview: Boolean = false,
    selectedWidgetId: String? = null,
    onSelectWidget: ((String) -> Unit)? = null,
    forcedMaxColumns: Int? = null,
    modifier: Modifier = Modifier
) {
    val cleanConfig = remember(config) { config.sanitized() }
    val gap = when {
        isPreview -> 6.dp
        cleanConfig.compactDensity -> 8.dp
        else -> 12.dp
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isPreview) "dashboard_studio_preview_grid" else "home_dashboard_studio_grid")
    ) {
        val columns = forcedMaxColumns ?: DashboardStudioOperations.columnsForWidthDp(maxWidth.value)
        val rows = remember(cleanConfig.widgets, columns) {
            DashboardStudioOperations.packIntoRows(cleanConfig.widgets, columns)
        }
        val totalUnits = remember(rows) { rows.sumOf { it.rowUnits }.coerceAtLeast(1) }
        val totalGapsDp = gap * (rows.size - 1).coerceAtLeast(0)
        val availableForRows = (maxHeight - totalGapsDp).coerceAtLeast(100.dp)
        val minUnitHeight = when {
            isPreview -> 62.dp
            cleanConfig.compactDensity -> 112.dp
            else -> 132.dp
        }
        val computedUnitHeight = (availableForRows / totalUnits.toFloat())
        val shouldScroll = computedUnitHeight < minUnitHeight
        val effectiveUnitHeight = if (shouldScroll) minUnitHeight else computedUnitHeight

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (shouldScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            rows.forEach { row ->
                val rowHeight = effectiveUnitHeight * row.rowUnits.toFloat() +
                    (if (row.rowUnits > 1) gap * (row.rowUnits - 1) else 0.dp)
                val usedCols = row.items.sumOf { it.effectiveColSpan }
                val trailingCols = (columns - usedCols).coerceAtLeast(0)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    row.items.forEach { packed ->
                        DashboardStudioWidgetCard(
                            item = packed.item,
                            snapshot = snapshot,
                            actions = actions,
                            compactDensity = cleanConfig.compactDensity,
                            showTitle = cleanConfig.showWidgetTitles,
                            isPreview = isPreview,
                            isSelected = isPreview && packed.item.id == selectedWidgetId,
                            onPreviewSelect = if (onSelectWidget != null) {
                                { onSelectWidget(packed.item.id) }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .weight(packed.effectiveColSpan.toFloat())
                                .fillMaxHeight()
                        )
                    }
                    if (trailingCols > 0) {
                        Spacer(modifier = Modifier.weight(trailingCols.toFloat()))
                    }
                }
            }
        }
    }
}
