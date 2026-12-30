package com.example.ui.dashboardstudio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

private enum class StudioEditorTab(val label: String, val key: String) {
    PRESETS("Presets", "presets"),
    LAYOUT("Widgets", "layout"),
    ADD("Add Widget", "add")
}

/**
 * Full-screen AutoDeck 2.0 Dashboard Studio inspired by modern Hyundai / Kia infotainment systems.
 * Supports presets (Minimal, Classic, Premium, Information), adding/removing/rearranging/resizing
 * widgets, live adaptive preview, Save, Reset, Restore Default, and persistent DataStore storage.
 */
@Composable
fun DashboardStudioScreen(
    savedConfig: DashboardStudioConfig,
    liveSnapshot: DashboardStudioLiveSnapshot,
    onSaveConfig: (DashboardStudioConfig) -> Unit,
    onRestoreDefault: () -> Unit,
    onOpenLayoutSwitcher: () -> Unit = {},
    onOpenWidgetStudio: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(savedConfig) { mutableStateOf(savedConfig.sanitized()) }
    var selectedWidgetId by remember(savedConfig) { mutableStateOf(savedConfig.widgets.firstOrNull()?.id) }
    var activeTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val cleanSaved = remember(savedConfig) { savedConfig.sanitized() }
    val hasUnsavedChanges = remember(draft, cleanSaved) { draft != cleanSaved }
    val activePreset = remember(draft.widgets) { DashboardStudioOperations.matchingPresetId(draft.widgets) }
    val savedPreset = remember(cleanSaved.widgets) { DashboardStudioOperations.matchingPresetId(cleanSaved.widgets) }
    val activeTab = StudioEditorTab.entries.getOrElse(activeTabIndex) { StudioEditorTab.PRESETS }

    val handleBack: () -> Unit = {
        if (hasUnsavedChanges) showUnsavedDialog = true else onBack()
    }
    BackHandler(onBack = handleBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("dashboard_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.65f)
        val isWide = maxWidth >= 780.dp
        val headUnitCols = DashboardStudioOperations.columnsForWidthDp(maxWidth.value)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // OEM Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); handleBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dashboard_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${activePreset.label} • ${draft.widgets.size} widgets • " +
                            if (draft.isEnabled) "Active on Home" else "Classic 5-Card Home",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            draft = cleanSaved
                            selectedWidgetId = cleanSaved.widgets.firstOrNull()?.id
                            statusMessage = "Unsaved changes discarded."
                        },
                        enabled = hasUnsavedChanges,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_studio_reset_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            showRestoreDialog = true
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_studio_restore_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore Default", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            playUiClick()
                            val toSave = draft.sanitized()
                            onSaveConfig(toSave)
                            draft = toSave
                            statusMessage = "Saved ${DashboardStudioOperations.matchingPresetId(toSave.widgets).label} layout."
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_studio_save_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.check(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save", maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider()

            AnimatedVisibility(
                visible = hasUnsavedChanges || statusMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasUnsavedChanges) palette.accentContainer.copy(alpha = 0.72f) else palette.panelElevated,
                    border = BorderStroke(1.dp, if (hasUnsavedChanges) palette.accent else palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_studio_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (hasUnsavedChanges) {
                                "Unsaved changes — tap Save to persist your custom dashboard."
                            } else {
                                statusMessage.orEmpty()
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasUnsavedChanges) palette.accent else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!hasUnsavedChanges && statusMessage != null) {
                            TextButton(
                                onClick = { statusMessage = null },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Dismiss", color = palette.accent)
                            }
                        }
                    }
                }
            }

            val previewPane: @Composable (Modifier) -> Unit = { mod ->
                StudioLivePreviewPanel(
                    draft = draft,
                    liveSnapshot = liveSnapshot,
                    activePreset = activePreset,
                    headUnitColumns = headUnitCols,
                    selectedWidgetId = selectedWidgetId,
                    onSelectWidget = { id ->
                        selectedWidgetId = id
                        activeTabIndex = StudioEditorTab.LAYOUT.ordinal
                    },
                    onToggleEnabled = { enabled ->
                        playUiClick()
                        draft = draft.copy(isEnabled = enabled)
                        statusMessage = null
                    },
                    onToggleCompact = { compact ->
                        playUiClick()
                        draft = draft.copy(compactDensity = compact)
                        statusMessage = null
                    },
                    onToggleTitles = { show ->
                        playUiClick()
                        draft = draft.copy(showWidgetTitles = show)
                        statusMessage = null
                    },
                    modifier = mod
                )
            }

            val editorPane: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Editor Tab Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioEditorTab.entries.forEachIndexed { idx, tab ->
                            FilterChip(
                                selected = activeTabIndex == idx,
                                onClick = { playUiClick(); activeTabIndex = idx },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accentContainer,
                                    selectedLabelColor = palette.accent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_studio_tab_${tab.key}")
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (activeTab) {
                            StudioEditorTab.PRESETS -> {
                                DashboardStudioPresets.selectablePresets.forEach { preset ->
                                    val isSelected = activePreset == preset.id
                                    val isSaved = savedPreset == preset.id && cleanSaved.isEnabled
                                    StudioPresetCard(
                                        preset = preset,
                                        isSelected = isSelected,
                                        isSavedActive = isSaved,
                                        onClick = {
                                            playUiClick()
                                            val next = DashboardStudioOperations.applyPreset(
                                                draft.copy(isEnabled = true),
                                                preset.id
                                            )
                                            draft = next
                                            selectedWidgetId = next.widgets.firstOrNull()?.id
                                            statusMessage = null
                                        }
                                    )
                                }
                                StudioQuickLinksCard(
                                    onOpenLayoutSwitcher = onOpenLayoutSwitcher,
                                    onOpenWidgetStudio = onOpenWidgetStudio
                                )
                            }

                            StudioEditorTab.LAYOUT -> {
                                Text(
                                    text = "Reorder widgets, resize spans, or remove items (at least 1 widget remains).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                draft.widgets.forEachIndexed { idx, item ->
                                    val isSelected = item.id == selectedWidgetId
                                    StudioWidgetEditorRow(
                                        item = item,
                                        index = idx,
                                        totalCount = draft.widgets.size,
                                        isSelected = isSelected,
                                        onSelect = { selectedWidgetId = item.id },
                                        onMoveUp = {
                                            playUiClick()
                                            draft = DashboardStudioOperations.moveWidget(draft, item.id, -1)
                                            selectedWidgetId = item.id
                                            statusMessage = null
                                        },
                                        onMoveDown = {
                                            playUiClick()
                                            draft = DashboardStudioOperations.moveWidget(draft, item.id, 1)
                                            selectedWidgetId = item.id
                                            statusMessage = null
                                        },
                                        onResize = { nextSize ->
                                            playUiClick()
                                            draft = DashboardStudioOperations.resizeWidget(draft, item.id, nextSize)
                                            selectedWidgetId = item.id
                                            statusMessage = null
                                        },
                                        onRemove = {
                                            playUiClick()
                                            val updated = DashboardStudioOperations.removeWidget(draft, item.id)
                                            draft = updated
                                            if (selectedWidgetId == item.id) {
                                                selectedWidgetId = updated.widgets.firstOrNull()?.id
                                            }
                                            statusMessage = null
                                        }
                                    )
                                }
                            }

                            StudioEditorTab.ADD -> {
                                val atLimit = draft.widgets.size >= DashboardStudioConfig.MAX_WIDGETS
                                Text(
                                    text = "Tap Add to place a live widget on your dashboard (${draft.widgets.size}/${DashboardStudioConfig.MAX_WIDGETS}).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (atLimit) palette.errorCoral else palette.textSecondary
                                )
                                DashboardStudioWidgetType.entries.forEach { type ->
                                    StudioAddWidgetCard(
                                        type = type,
                                        enabled = !atLimit,
                                        onAdd = { size ->
                                            playUiClick()
                                            val prevIds = draft.widgets.map { it.id }.toSet()
                                            val next = DashboardStudioOperations.addWidget(draft, type, size)
                                            draft = next
                                            selectedWidgetId = next.widgets.firstOrNull { it.id !in prevIds }?.id
                                            statusMessage = null
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    previewPane(
                        Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                    )
                    editorPane(
                        Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    previewPane(
                        Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )
                    editorPane(
                        Modifier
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
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            modifier = Modifier.testTag("dashboard_studio_restore_dialog"),
            title = { Text("Restore Default Layout?") },
            text = { Text("Resets Dashboard Studio back to the default Classic widget layout and saves immediately.") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onRestoreDefault()
                        draft = DashboardStudioOperations.restoreDefaultConfig(keepEnabled = true)
                        selectedWidgetId = draft.widgets.firstOrNull()?.id
                        statusMessage = "Default Classic layout restored."
                        showRestoreDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_restore_confirm_button")
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRestoreDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Cancel") }
            }
        )
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Unsaved Layout Changes") },
            text = { Text("Save your Dashboard Studio layout before leaving, or discard your draft edits?") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onSaveConfig(draft.sanitized())
                        showUnsavedDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Save & Exit") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        playUiClick()
                        showUnsavedDialog = false
                        onBack()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Discard") }
            }
        )
    }
}

@Composable
private fun StudioLivePreviewPanel(
    draft: DashboardStudioConfig,
    liveSnapshot: DashboardStudioLiveSnapshot,
    activePreset: DashboardStudioPresetId,
    headUnitColumns: Int,
    selectedWidgetId: String?,
    onSelectWidget: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleCompact: (Boolean) -> Unit,
    onToggleTitles: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = modifier.testTag("dashboard_studio_live_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE PREVIEW • ${activePreset.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent
                )
                Text(
                    text = "$headUnitColumns-col adaptive",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            // Head-unit screen preview bezel
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.backgroundTop,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                ) {
                    DashboardStudioAdaptiveGrid(
                        config = draft,
                        snapshot = liveSnapshot,
                        actions = DashboardStudioWidgetActions(),
                        isPreview = true,
                        selectedWidgetId = selectedWidgetId,
                        onSelectWidget = onSelectWidget,
                        forcedMaxColumns = if (headUnitColumns >= 4) 4 else headUnitColumns,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Compact live toggles row
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Use Custom Layout on Home Screen",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = draft.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("dashboard_studio_enable_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = draft.compactDensity,
                        onClick = { onToggleCompact(!draft.compactDensity) },
                        label = { Text(if (draft.compactDensity) "Compact Spacing" else "Spacious Spacing", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_studio_density_chip")
                    )
                    FilterChip(
                        selected = draft.showWidgetTitles,
                        onClick = { onToggleTitles(!draft.showWidgetTitles) },
                        label = { Text(if (draft.showWidgetTitles) "Titles On" else "Titles Off", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_studio_titles_chip")
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioPresetCard(
    preset: DashboardStudioPreset,
    isSelected: Boolean,
    isSavedActive: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("dashboard_studio_preset_${preset.id.key}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preset.id.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    if (isSavedActive) {
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                    }
                    Text(
                        text = "${preset.widgets.size} widgets",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Text(
                    text = preset.id.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
                Text(
                    text = preset.id.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                    contentDescription = "Selected preset",
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StudioWidgetEditorRow(
    item: DashboardStudioItem,
    index: Int,
    totalCount: Int,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onResize: (DashboardWidgetSize) -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) palette.accentContainer.copy(alpha = 0.55f) else palette.panelElevated,
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("dashboard_studio_widget_row_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${index + 1}.",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent
                )
                Icon(
                    imageVector = widgetTypeGlyph(item.type),
                    contentDescription = null,
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.type.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Size: ${item.size.label} (${item.size.shortLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(
                    onClick = onMoveUp,
                    enabled = index > 0,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_move_up_${item.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronUp(),
                        contentDescription = "Move widget earlier",
                        tint = if (index > 0) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = index < totalCount - 1,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_move_down_${item.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronDown(),
                        contentDescription = "Move widget later",
                        tint = if (index < totalCount - 1) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRemove,
                    enabled = totalCount > 1,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_remove_${item.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = "Remove widget",
                        tint = if (totalCount > 1) palette.errorCoral else palette.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item.type.supportedSizes.forEach { sizeOption ->
                    FilterChip(
                        selected = item.size == sizeOption,
                        onClick = { onResize(sizeOption) },
                        label = { Text("${sizeOption.label} ${sizeOption.shortLabel}", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_studio_resize_${item.id}_${sizeOption.key}")
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioAddWidgetCard(
    type: DashboardStudioWidgetType,
    enabled: Boolean,
    onAdd: (DashboardWidgetSize) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = widgetTypeGlyph(type),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = type.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = type.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = { onAdd(type.defaultSize) },
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_studio_add_${type.key}")
            ) {
                Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add", maxLines = 1)
            }
        }
    }
}

@Composable
private fun StudioQuickLinksCard(
    onOpenLayoutSwitcher: () -> Unit,
    onOpenWidgetStudio: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Related AutoDeck Tools",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenLayoutSwitcher,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_open_legacy_layouts")
                ) {
                    Text("5-Card Switcher", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenWidgetStudio,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_studio_open_widget_studio")
                ) {
                    Text("Widget Studio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun widgetTypeGlyph(type: DashboardStudioWidgetType): ImageVector = when (type) {
    DashboardStudioWidgetType.CLOCK -> AutoDeckKiaVehicleMediaGlyphs.clock(filled = true)
    DashboardStudioWidgetType.MUSIC_PLAYER -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    DashboardStudioWidgetType.VEHICLE_INFO -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
    DashboardStudioWidgetType.CONNECTIVITY -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true)
    DashboardStudioWidgetType.WEATHER -> AutoDeckKiaVehicleMediaGlyphs.cloud(filled = true)
    DashboardStudioWidgetType.SHORTCUTS -> AutoDeckKiaNavGlyphs.gridApps()
    DashboardStudioWidgetType.QUICK_CONTROLS -> AutoDeckKiaNavGlyphs.layers(filled = true)
    DashboardStudioWidgetType.TRIP_MILEAGE -> AutoDeckKiaVehicleMediaGlyphs.fuel()
    DashboardStudioWidgetType.REMINDERS -> AutoDeckKiaVehicleMediaGlyphs.bell()
}
