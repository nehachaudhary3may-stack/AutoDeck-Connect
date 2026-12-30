package com.example.ui.widgets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
import java.util.UUID

/**
 * Full-screen AutoDeck 2.0 Widget Studio for browsing, previewing with live data,
 * adding, removing, resizing, rearranging, saving, and restoring the Widget Dashboard layout.
 */
@Composable
fun WidgetStudioScreen(
    placements: List<DashboardWidgetPlacement>,
    themeMode: WidgetThemeMode,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    clockGalleryConfig: ClockGalleryConfig = data.clockGalleryConfig,
    onSaveLayout: (List<DashboardWidgetPlacement>) -> Unit,
    onResetLayout: () -> Unit,
    onSelectThemeMode: (WidgetThemeMode) -> Unit,
    onUpdateClockGalleryConfig: (ClockGalleryConfig) -> Unit = {},
    onOpenWidgetDashboard: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        WidgetStudioContent(
            placements = placements,
            themeMode = themeMode,
            data = data,
            actions = actions,
            analogClockStyleConfig = analogClockStyleConfig,
            clockGalleryConfig = clockGalleryConfig,
            onSaveLayout = onSaveLayout,
            onResetLayout = onResetLayout,
            onSelectThemeMode = onSelectThemeMode,
            onUpdateClockGalleryConfig = onUpdateClockGalleryConfig,
            onOpenWidgetDashboard = onOpenWidgetDashboard,
            onBack = onBack,
            modifier = modifier
        )
    }

    when (themeMode) {
        WidgetThemeMode.DARK -> AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) { content() }
        WidgetThemeMode.BEIGE -> AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) { content() }
        WidgetThemeMode.FOLLOW_APP -> content()
    }
}

@Composable
private fun WidgetStudioContent(
    placements: List<DashboardWidgetPlacement>,
    themeMode: WidgetThemeMode,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    analogClockStyleConfig: AnalogClockStyleConfig,
    clockGalleryConfig: ClockGalleryConfig,
    onSaveLayout: (List<DashboardWidgetPlacement>) -> Unit,
    onResetLayout: () -> Unit,
    onSelectThemeMode: (WidgetThemeMode) -> Unit,
    onUpdateClockGalleryConfig: (ClockGalleryConfig) -> Unit,
    onOpenWidgetDashboard: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draftPlacements by remember(placements) { mutableStateOf(placements) }
    var selectedWidgetId by remember(placements) { mutableStateOf(placements.firstOrNull()?.id) }
    var showCatalogTabOnCompact by rememberSaveable { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var replaceTargetId by remember { mutableStateOf<String?>(null) }
    var showClockGalleryDialog by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = remember(draftPlacements, placements) { draftPlacements != placements }
    val selectedIndex = remember(draftPlacements, selectedWidgetId) {
        draftPlacements.indexOfFirst { it.id == selectedWidgetId }
    }
    val selectedItem = draftPlacements.getOrNull(selectedIndex)

    val handleBack: () -> Unit = {
        if (hasUnsavedChanges) showUnsavedDialog = true else onBack()
    }
    BackHandler(onBack = handleBack)

    fun addWidget(type: AutoDeckWidgetType, span: WidgetSpanSize) {
        val newItem = DashboardWidgetPlacement(
            id = "w_${type.key}_${UUID.randomUUID().toString().take(8)}",
            type = type,
            spanSize = span
        )
        draftPlacements = draftPlacements + newItem
        selectedWidgetId = newItem.id
        savedBanner = "Added ${type.title} (${span.shortLabel}). Tap Save Layout to persist."
    }

    fun moveWidget(id: String, delta: Int) {
        val list = draftPlacements.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        val target = idx + delta
        if (idx !in list.indices || target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        draftPlacements = list
        selectedWidgetId = id
        savedBanner = null
    }

    fun resizeWidget(id: String, span: WidgetSpanSize) {
        draftPlacements = draftPlacements.map { item ->
            if (item.id == id) item.copy(spanSize = span) else item
        }
        selectedWidgetId = id
        savedBanner = null
    }

    fun cycleWidgetSize(id: String) {
        draftPlacements = draftPlacements.map { item ->
            if (item.id == id) item.copy(spanSize = item.spanSize.next()) else item
        }
        selectedWidgetId = id
        savedBanner = null
    }

    fun removeWidget(id: String) {
        val updated = draftPlacements.filterNot { it.id == id }
        draftPlacements = updated
        if (selectedWidgetId == id) {
            selectedWidgetId = updated.firstOrNull()?.id
        }
        savedBanner = null
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("widget_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
        val isWide = maxWidth >= 740.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); handleBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_studio_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.widget_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            hasUnsavedChanges -> "${stringResource(R.string.widget_studio_unsaved_changes)} • ${draftPlacements.size} widgets"
                            !savedBanner.isNullOrBlank() -> savedBanner.orEmpty()
                            else -> "${draftPlacements.size} widgets in live layout"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasUnsavedChanges) palette.warningAmber else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { playUiClick(); showRestoreDialog = true },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_studio_reset_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.widget_studio_restore_default), maxLines = 1)
                }

                OutlinedButton(
                    onClick = { playUiClick(); onOpenWidgetDashboard() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_studio_open_dashboard_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.widgets(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.widget_studio_open_dashboard), maxLines = 1)
                }

                Button(
                    onClick = {
                        playUiClick()
                        onSaveLayout(draftPlacements)
                        savedBanner = "Layout saved to Widget Dashboard"
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_studio_save_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.check(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.widget_studio_save_layout), maxLines = 1)
                }
            }

            // Secondary Toolbar: Theme mode + Compact pane toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isWide) {
                    FilterChip(
                        selected = !showCatalogTabOnCompact,
                        onClick = { playUiClick(); showCatalogTabOnCompact = false },
                        label = { Text("${stringResource(R.string.widget_studio_layout_tab)} (${draftPlacements.size})", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_studio_tab_layout")
                    )
                    FilterChip(
                        selected = showCatalogTabOnCompact,
                        onClick = { playUiClick(); showCatalogTabOnCompact = true },
                        label = { Text(stringResource(R.string.widget_studio_browse_tab), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_studio_tab_catalog")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "Widget Theme:",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                listOf(
                    WidgetThemeMode.FOLLOW_APP to R.string.widgets_theme_app,
                    WidgetThemeMode.DARK to R.string.widgets_theme_dark,
                    WidgetThemeMode.BEIGE to R.string.widgets_theme_beige
                ).forEach { (mode, labelRes) ->
                    val selected = themeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { playUiClick(); onSelectThemeMode(mode) },
                        label = { Text(stringResource(labelRes), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_studio_theme_${mode.key}")
                    )
                }
            }

            // Main Content
            if (isWide) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WidgetStudioCatalogPane(
                        draftPlacements = draftPlacements,
                        data = data,
                        analogClockStyleConfig = analogClockStyleConfig,
                        onAddWidget = { type, span -> addWidget(type, span) },
                        modifier = Modifier
                            .weight(0.43f)
                            .fillMaxHeight()
                    )
                    StudioCanvasColumn(
                        draftPlacements = draftPlacements,
                        selectedItem = selectedItem,
                        selectedIndex = selectedIndex,
                        data = data,
                        actions = actions,
                        analogClockStyleConfig = analogClockStyleConfig,
                        onSelect = { selectedWidgetId = it },
                        onMove = ::moveWidget,
                        onResize = ::resizeWidget,
                        onCycleSize = ::cycleWidgetSize,
                        onRemove = ::removeWidget,
                        onReplace = { replaceTargetId = it },
                        onOpenClockGallery = { showClockGalleryDialog = true },
                        onRestoreDefault = { showRestoreDialog = true },
                        modifier = Modifier
                            .weight(0.57f)
                            .fillMaxHeight()
                    )
                }
            } else {
                if (showCatalogTabOnCompact) {
                    WidgetStudioCatalogPane(
                        draftPlacements = draftPlacements,
                        data = data,
                        analogClockStyleConfig = analogClockStyleConfig,
                        onAddWidget = { type, span ->
                            addWidget(type, span)
                            showCatalogTabOnCompact = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                } else {
                    StudioCanvasColumn(
                        draftPlacements = draftPlacements,
                        selectedItem = selectedItem,
                        selectedIndex = selectedIndex,
                        data = data,
                        actions = actions,
                        analogClockStyleConfig = analogClockStyleConfig,
                        onSelect = { selectedWidgetId = it },
                        onMove = ::moveWidget,
                        onResize = ::resizeWidget,
                        onCycleSize = ::cycleWidgetSize,
                        onRemove = ::removeWidget,
                        onReplace = { replaceTargetId = it },
                        onOpenClockGallery = { showClockGalleryDialog = true },
                        onRestoreDefault = { showRestoreDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = palette.panelMid,
            modifier = Modifier.testTag("widget_studio_reset_confirm_dialog"),
            title = { Text(stringResource(R.string.widget_studio_restore_title)) },
            text = { Text(stringResource(R.string.widget_studio_restore_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        val defaults = WidgetStorageCodec.defaultLayout()
                        draftPlacements = defaults
                        selectedWidgetId = defaults.firstOrNull()?.id
                        onResetLayout()
                        savedBanner = "Default layout restored"
                        showRestoreDialog = false
                    },
                    modifier = Modifier.testTag("widget_studio_reset_confirm_button")
                ) {
                    Text(stringResource(R.string.widget_studio_restore_default))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            containerColor = palette.panelMid,
            modifier = Modifier.testTag("widget_studio_unsaved_dialog"),
            title = { Text("Save Layout Changes?") },
            text = { Text("You have unsaved changes to your Widget Dashboard layout.") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onSaveLayout(draftPlacements)
                        showUnsavedDialog = false
                        onBack()
                    },
                    modifier = Modifier.testTag("widget_studio_save_and_exit")
                ) {
                    Text("Save & Exit")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { showUnsavedDialog = false; onBack() },
                        modifier = Modifier.testTag("widget_studio_discard_and_exit")
                    ) {
                        Text("Discard")
                    }
                    TextButton(onClick = { showUnsavedDialog = false }) {
                        Text("Keep Editing")
                    }
                }
            }
        )
    }

    replaceTargetId?.let { targetId ->
        WidgetGalleryDialog(
            currentPlacements = draftPlacements,
            data = data,
            analogClockStyleConfig = analogClockStyleConfig,
            isReplaceMode = true,
            onAddWidget = { newType, newSpan ->
                draftPlacements = draftPlacements.map { item ->
                    if (item.id == targetId) item.copy(type = newType, spanSize = newSpan) else item
                }
                selectedWidgetId = targetId
                replaceTargetId = null
            },
            onDismiss = { replaceTargetId = null }
        )
    }

    if (showClockGalleryDialog) {
        ClockGalleryDialog(
            initialConfig = clockGalleryConfig,
            weatherSnapshot = data.weather,
            onApply = { cfg ->
                onUpdateClockGalleryConfig(cfg)
                showClockGalleryDialog = false
            },
            onDismiss = { showClockGalleryDialog = false }
        )
    }
}

@Composable
private fun StudioCanvasColumn(
    draftPlacements: List<DashboardWidgetPlacement>,
    selectedItem: DashboardWidgetPlacement?,
    selectedIndex: Int,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    analogClockStyleConfig: AnalogClockStyleConfig,
    onSelect: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onResize: (String, WidgetSpanSize) -> Unit,
    onCycleSize: (String) -> Unit,
    onRemove: (String) -> Unit,
    onReplace: (String) -> Unit,
    onOpenClockGallery: () -> Unit,
    onRestoreDefault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Selected Widget Inspector Bar
        if (selectedItem != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.panelMid,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_studio_inspector")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = widgetTypeIcon(selectedItem.type),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${selectedItem.type.title} • #${selectedIndex + 1} of ${draftPlacements.size}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedItem.type.isClockWidget) {
                            TextButton(
                                onClick = { playUiClick(); onOpenClockGallery() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("widget_studio_clock_gallery_btn")
                            ) {
                                Text("Clock Gallery", maxLines = 1)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedItem.type.supportedSpans.forEach { span ->
                            val isSelected = selectedItem.spanSize == span
                            FilterChip(
                                selected = isSelected,
                                onClick = { playUiClick(); onResize(selectedItem.id, span) },
                                label = { Text("${span.sizeLabel} ${span.shortLabel}", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accentContainer,
                                    selectedLabelColor = palette.accent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("widget_studio_resize_${span.key}")
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { playUiClick(); onMove(selectedItem.id, -1) },
                            enabled = selectedIndex > 0,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_studio_move_up")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.chevronLeft(),
                                contentDescription = "Move earlier",
                                tint = if (selectedIndex > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(
                            onClick = { playUiClick(); onMove(selectedItem.id, 1) },
                            enabled = selectedIndex in 0 until draftPlacements.lastIndex,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_studio_move_down")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                                contentDescription = "Move later",
                                tint = if (selectedIndex in 0 until draftPlacements.lastIndex) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f)
                            )
                        }
                        OutlinedButton(
                            onClick = { playUiClick(); onRemove(selectedItem.id) },
                            border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.errorCoral),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_studio_remove_selected")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live Layout Grid Canvas
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.panelMid.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (draftPlacements.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.widget_studio_empty_layout),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.padding(top = 12.dp))
                    OutlinedButton(
                        onClick = { playUiClick(); onRestoreDefault() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.widget_studio_restore_default))
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("widget_studio_layout_grid")
                ) {
                    items(
                        items = draftPlacements,
                        key = { it.id },
                        span = { item -> GridItemSpan(item.spanSize.columnSpan.coerceAtMost(2)) }
                    ) { item ->
                        AutoDeckWidgetTile(
                            placement = item,
                            data = data,
                            actions = actions,
                            isEditMode = true,
                            isSelected = item.id == selectedItem?.id,
                            onMove = { delta -> onMove(item.id, delta) },
                            onCycleSize = { onCycleSize(item.id) },
                            onRemove = { onRemove(item.id) },
                            onReplace = { onReplace(item.id) },
                            analogClockStyleConfig = analogClockStyleConfig,
                            modifier = Modifier.clickable { onSelect(item.id) }
                        )
                    }
                }
            }
        }
    }
}
