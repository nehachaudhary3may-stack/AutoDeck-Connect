package com.example.ui.widgets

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.UniversalAutoDeckIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetGalleryCategory
import com.example.widgets.WidgetSpanSize

/**
 * Categorized Apple CarPlay-inspired Widget Gallery organized across all 10 categories.
 * Displays live mini previews from real [WidgetDashboardDataSnapshot], crisp Kia-inspired
 * vector icons, Add/Added status badges, and Small/Medium/Large size pickers.
 */
@Composable
fun WidgetGalleryDialog(
    currentPlacements: List<DashboardWidgetPlacement>,
    data: WidgetDashboardDataSnapshot,
    analogClockStyleConfig: AnalogClockStyleConfig,
    onAddWidget: (AutoDeckWidgetType, WidgetSpanSize) -> Unit,
    onConfigureSmartStack: () -> Unit = {},
    onOpenClockGallery: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    isReplaceMode: Boolean = false
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var selectedCategory by remember { mutableStateOf<WidgetGalleryCategory?>(null) }
    val selectedSizes = remember {
        mutableStateMapOf<AutoDeckWidgetType, WidgetSpanSize>().apply {
            AutoDeckWidgetType.entries.forEach { put(it, it.defaultSpan) }
        }
    }

    val addedCounts = remember(currentPlacements) {
        currentPlacements.groupingBy { it.type }.eachCount()
    }

    val visibleTypes = remember(selectedCategory) {
        val base = if (selectedCategory == null) {
            AutoDeckWidgetType.entries.toList()
        } else {
            AutoDeckWidgetType.inCategory(selectedCategory!!)
        }
        // Surface Smart Stack first inside "All" so drivers discover it immediately.
        if (selectedCategory == null) {
            listOf(AutoDeckWidgetType.SMART_STACK) + base.filterNot { it == AutoDeckWidgetType.SMART_STACK }
        } else {
            base
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 1040.dp)
                .fillMaxHeight(0.88f)
                .testTag("widget_gallery_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { playUiClick(); onDismiss() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_gallery_back_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.textPrimary
                        )
                    }
                    UniversalAutoDeckIcon(
                        iconKey = "widgets",
                        contentDescription = null,
                        size = 40.dp,
                        isActive = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (isReplaceMode) R.string.widgets_picker_replace_title else R.string.widgets_gallery_title
                            ),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.widgets_gallery_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isReplaceMode && onOpenClockGallery != null) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onOpenClockGallery()
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_gallery_open_clock_gallery")
                        ) {
                            Icon(
                                imageVector = com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs.clock(filled = true),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.clock_gallery_title),
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                    if (!isReplaceMode) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onConfigureSmartStack()
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_gallery_configure_stack_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.layers(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.widgets_smart_stack_title),
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 10-Category Filter Chip Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("widget_gallery_category_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GalleryCategoryChip(
                        label = stringResource(R.string.widgets_gallery_all_categories),
                        iconKey = "apps",
                        selected = selectedCategory == null,
                        onClick = { playUiClick(); selectedCategory = null },
                        testTag = "widget_gallery_cat_all"
                    )
                    WidgetGalleryCategory.entries.forEach { category ->
                        GalleryCategoryChip(
                            label = category.title,
                            iconKey = category.iconKey,
                            selected = selectedCategory == category,
                            onClick = { playUiClick(); selectedCategory = category },
                            testTag = "widget_gallery_cat_${category.key}"
                        )
                    }
                }

                // Categorized Preview Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 270.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("widget_gallery_grid"),
                    contentPadding = PaddingValues(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleTypes, key = { it.key }) { widgetType ->
                        val count = addedCounts[widgetType] ?: 0
                        val chosenSpan = selectedSizes[widgetType] ?: widgetType.defaultSpan
                        WidgetGalleryItemCard(
                            widgetType = widgetType,
                            addedCount = count,
                            selectedSpan = chosenSpan,
                            data = data,
                            analogClockStyleConfig = analogClockStyleConfig,
                            isReplaceMode = isReplaceMode,
                            onSelectSpan = { span ->
                                playUiClick()
                                selectedSizes[widgetType] = span
                            },
                            onAddClick = {
                                playUiClick()
                                onAddWidget(widgetType, chosenSpan)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryCategoryChip(
    label: String,
    iconKey: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = com.example.ui.icons.AutoDeckKiaIconLibrary.resolve(iconKey, filled = selected),
                contentDescription = null,
                tint = if (selected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) palette.accent else palette.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetGalleryItemCard(
    widgetType: AutoDeckWidgetType,
    addedCount: Int,
    selectedSpan: WidgetSpanSize,
    data: WidgetDashboardDataSnapshot,
    analogClockStyleConfig: AnalogClockStyleConfig,
    isReplaceMode: Boolean,
    onSelectSpan: (WidgetSpanSize) -> Unit,
    onAddClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val isAdded = addedCount > 0

    Surface(
        color = palette.panelElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isAdded && !isReplaceMode) 1.4.dp else 1.dp,
            color = if (isAdded && !isReplaceMode) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_gallery_card_${widgetType.key}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card header: Icon + Title + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UniversalAutoDeckIcon(
                    iconKey = widgetType.iconKey,
                    contentDescription = widgetType.title,
                    size = 38.dp,
                    isActive = isAdded || widgetType == AutoDeckWidgetType.SMART_STACK
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = widgetType.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = widgetType.category.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1
                    )
                }
                if (!isReplaceMode) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isAdded) palette.accentContainer else palette.panelMid,
                        border = BorderStroke(
                            1.dp,
                            if (isAdded) palette.accent.copy(alpha = 0.7f) else palette.borderSubtle
                        ),
                        modifier = Modifier.testTag("widget_gallery_status_${widgetType.key}")
                    ) {
                        Text(
                            text = if (isAdded) {
                                if (addedCount > 1) "Added ($addedCount)" else stringResource(R.string.widgets_gallery_status_added)
                            } else {
                                stringResource(R.string.widgets_gallery_status_not_added)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isAdded) palette.accent else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            // Live mini preview container (uses real state — never fake data)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panelBottom)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                WidgetGalleryLivePreview(
                    widgetType = widgetType,
                    data = data,
                    analogClockStyleConfig = analogClockStyleConfig
                )
            }

            Text(
                text = widgetType.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Size Selector: Small / Medium / Large
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                widgetType.supportedSpans.forEach { span ->
                    val isSelected = selectedSpan == span
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) palette.accentContainer else palette.panelMid)
                            .clickable { onSelectSpan(span) }
                            .padding(vertical = 8.dp)
                            .testTag("widget_gallery_size_${widgetType.key}_${span.key}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = span.sizeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) palette.accent else palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("widget_pick_${widgetType.key}")
            ) {
                Icon(
                    imageVector = if (isReplaceMode) AutoDeckKiaNavGlyphs.refresh() else AutoDeckKiaNavGlyphs.add(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isReplaceMode) {
                        stringResource(R.string.widgets_replace_button)
                    } else {
                        "${stringResource(R.string.widgets_add_button)} (${selectedSpan.sizeLabel})"
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WidgetGalleryLivePreview(
    widgetType: AutoDeckWidgetType,
    data: WidgetDashboardDataSnapshot,
    analogClockStyleConfig: AnalogClockStyleConfig
) {
    val palette = LocalAutoDeckTheme.current
    when (widgetType) {
        AutoDeckWidgetType.ANALOG_CLOCK -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(72.dp)) {
                    if (data.clockGalleryConfig.displayTargets.showOnWidgetDashboard) {
                        ClockGalleryFace(
                            config = data.clockGalleryConfig,
                            weatherSnapshot = data.weather,
                            compactMode = true,
                            isPreview = true,
                            enableSmoothSweep = false
                        )
                    } else {
                        AnalogClockWidgetFace(showDigitalReadout = false, styleConfig = analogClockStyleConfig)
                    }
                }
                Column {
                    Text(
                        text = if (data.clockGalleryConfig.displayTargets.showOnWidgetDashboard) {
                            data.clockGalleryConfig.selectedFaceId.title
                        } else {
                            "Live Time"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1
                    )
                    Text(
                        text = data.systemStatus.formattedTime.ifBlank { "--:--" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
            }
        }

        AutoDeckWidgetType.SMART_STACK -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Intelligent Rotating Stack",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1
                )
                Text(
                    text = "Music • Weather • Connectivity • Vehicle Care • Calendar • Alerts",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        else -> {
            WidgetTileBodyContent(
                type = widgetType,
                spanSize = WidgetSpanSize.WIDE_2X1,
                data = data,
                actions = WidgetDashboardActions(),
                analogClockStyleConfig = analogClockStyleConfig,
                isPreviewOnly = true
            )
        }
    }
}
