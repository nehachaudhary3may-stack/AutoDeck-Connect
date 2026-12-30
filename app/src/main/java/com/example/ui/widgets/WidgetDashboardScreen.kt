package com.example.ui.widgets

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.runtime.mutableFloatStateOf
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.music.MusicPlayerStudioDialog
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.ClockMusicSlotState
import com.example.widgets.ClockMusicSwapEngine
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.WidgetClockMusicPolicy
import com.example.widgets.WidgetThemeMode
import kotlinx.coroutines.delay

@Composable
fun WidgetDashboardScreen(
    placements: List<DashboardWidgetPlacement>,
    themeMode: WidgetThemeMode,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    onBack: () -> Unit,
    onAddWidget: (AutoDeckWidgetType) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onMoveWidget: (String, Int) -> Unit,
    onCycleWidgetSize: (String) -> Unit,
    onSelectThemeMode: (WidgetThemeMode) -> Unit,
    onResetLayout: () -> Unit,
    onReplaceWidget: (String, AutoDeckWidgetType) -> Unit = { _, _ -> },
    onSaveLayout: (List<DashboardWidgetPlacement>) -> Unit = {},
    clockMusicPolicy: WidgetClockMusicPolicy = WidgetClockMusicPolicy(),
    onUpdateClockMusicPolicy: (WidgetClockMusicPolicy) -> Unit = {},
    analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    onUpdateAnalogClockStyleConfig: (AnalogClockStyleConfig) -> Unit = {},
    musicPlayerCustomization: MusicPlayerCustomization = MusicPlayerCustomization(),
    onUpdateMusicPlayerCustomization: (MusicPlayerCustomization) -> Unit = {},
    sharedClockMusicSlotMode: com.example.widgets.ClockMusicSlotMode? = null,
    onSharedClockMusicToggle: ((com.example.widgets.ClockMusicSlotMode) -> Unit)? = null,
    onAddWidgetWithSize: ((AutoDeckWidgetType, com.example.widgets.WidgetSpanSize) -> Unit)? = null,
    onSaveSmartStackConfig: (com.example.widgets.SmartStackConfig) -> Unit = {},
    isEmbeddedInPager: Boolean = false,
    onDragActiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    clockGalleryConfig: ClockGalleryConfig = data.clockGalleryConfig,
    onUpdateClockGalleryConfig: (ClockGalleryConfig) -> Unit = {},
    onOpenWidgetStudio: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        WidgetDashboardContent(
            placements = placements,
            themeMode = themeMode,
            data = data,
            actions = actions,
            onBack = onBack,
            onAddWidget = onAddWidget,
            onAddWidgetWithSize = onAddWidgetWithSize,
            onRemoveWidget = onRemoveWidget,
            onMoveWidget = onMoveWidget,
            onCycleWidgetSize = onCycleWidgetSize,
            onSelectThemeMode = onSelectThemeMode,
            onResetLayout = onResetLayout,
            onReplaceWidget = onReplaceWidget,
            onSaveLayout = onSaveLayout,
            clockMusicPolicy = clockMusicPolicy,
            onUpdateClockMusicPolicy = onUpdateClockMusicPolicy,
            analogClockStyleConfig = analogClockStyleConfig,
            onUpdateAnalogClockStyleConfig = onUpdateAnalogClockStyleConfig,
            musicPlayerCustomization = musicPlayerCustomization,
            onUpdateMusicPlayerCustomization = onUpdateMusicPlayerCustomization,
            sharedClockMusicSlotMode = sharedClockMusicSlotMode,
            onSharedClockMusicToggle = onSharedClockMusicToggle,
            onSaveSmartStackConfig = onSaveSmartStackConfig,
            isEmbeddedInPager = isEmbeddedInPager,
            onDragActiveChange = onDragActiveChange,
            modifier = modifier,
            clockGalleryConfig = clockGalleryConfig,
            onUpdateClockGalleryConfig = onUpdateClockGalleryConfig,
            onOpenWidgetStudio = onOpenWidgetStudio
        )
    }

    when (themeMode) {
        WidgetThemeMode.DARK -> AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) { content() }
        WidgetThemeMode.BEIGE -> AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) { content() }
        WidgetThemeMode.FOLLOW_APP -> content()
    }
}

@Composable
private fun WidgetDashboardContent(
    placements: List<DashboardWidgetPlacement>,
    themeMode: WidgetThemeMode,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    onBack: () -> Unit,
    onAddWidget: (AutoDeckWidgetType) -> Unit,
    onAddWidgetWithSize: ((AutoDeckWidgetType, com.example.widgets.WidgetSpanSize) -> Unit)?,
    onRemoveWidget: (String) -> Unit,
    onMoveWidget: (String, Int) -> Unit,
    onCycleWidgetSize: (String) -> Unit,
    onSelectThemeMode: (WidgetThemeMode) -> Unit,
    onResetLayout: () -> Unit,
    onReplaceWidget: (String, AutoDeckWidgetType) -> Unit,
    onSaveLayout: (List<DashboardWidgetPlacement>) -> Unit,
    clockMusicPolicy: WidgetClockMusicPolicy,
    onUpdateClockMusicPolicy: (WidgetClockMusicPolicy) -> Unit,
    analogClockStyleConfig: AnalogClockStyleConfig,
    onUpdateAnalogClockStyleConfig: (AnalogClockStyleConfig) -> Unit,
    musicPlayerCustomization: MusicPlayerCustomization,
    onUpdateMusicPlayerCustomization: (MusicPlayerCustomization) -> Unit,
    sharedClockMusicSlotMode: com.example.widgets.ClockMusicSlotMode?,
    onSharedClockMusicToggle: ((com.example.widgets.ClockMusicSlotMode) -> Unit)?,
    onSaveSmartStackConfig: (com.example.widgets.SmartStackConfig) -> Unit,
    isEmbeddedInPager: Boolean,
    onDragActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    clockGalleryConfig: ClockGalleryConfig,
    onUpdateClockGalleryConfig: (ClockGalleryConfig) -> Unit,
    onOpenWidgetStudio: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var isEditMode by remember { mutableStateOf(false) }
    var draftPlacements by remember(placements) { mutableStateOf(placements) }
    var selectedWidgetId by remember { mutableStateOf<String?>(null) }
    var draggingWidgetId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var showPickerDialog by remember { mutableStateOf(false) }
    var showSmartStackDialog by remember { mutableStateOf(false) }
    var replaceTargetId by remember { mutableStateOf<String?>(null) }
    var showSwapPolicyDialog by remember { mutableStateOf(false) }
    var showClockStudioDialog by remember { mutableStateOf(false) }
    var showClockGalleryDialog by remember { mutableStateOf(false) }
    var showMusicStudioDialog by remember { mutableStateOf(false) }
    var clockMusicSlotState by remember { mutableStateOf(ClockMusicSlotState()) }
    val activePlacements = if (isEditMode) draftPlacements else placements

    LaunchedEffect(isEditMode, draggingWidgetId) {
        onDragActiveChange(isEditMode || draggingWidgetId != null)
    }

    val isMediaPlaying = data.mediaState.isPlaying
    val hasActiveTrack = data.mediaState.isActiveSession || data.mediaState.trackTitle.isNotBlank()

    LaunchedEffect(sharedClockMusicSlotMode, isMediaPlaying, hasActiveTrack, clockMusicPolicy) {
        if (sharedClockMusicSlotMode != null) return@LaunchedEffect
        clockMusicSlotState = ClockMusicSwapEngine.advance(
            previous = clockMusicSlotState,
            policy = clockMusicPolicy,
            isPlaying = isMediaPlaying,
            hasActiveTrack = hasActiveTrack,
            nowMs = System.currentTimeMillis()
        )
        while (clockMusicSlotState.stoppedAtMs > 0L) {
            delay(1000L)
            clockMusicSlotState = ClockMusicSwapEngine.advance(
                previous = clockMusicSlotState,
                policy = clockMusicPolicy,
                isPlaying = isMediaPlaying,
                hasActiveTrack = hasActiveTrack,
                nowMs = System.currentTimeMillis()
            )
        }
    }

    if (!isEmbeddedInPager) {
        BackHandler(onBack = onBack)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isEmbeddedInPager) Modifier
                else Modifier.background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            )
            .testTag(if (isEmbeddedInPager) "embedded_widget_dashboard_page" else "widget_dashboard_screen")
    ) {
        if (!isEmbeddedInPager) {
            ThemeDecorativeBackground(palette = palette, intensity = 0.78f)
        }
        val columns = if (maxWidth >= 820.dp) 4 else 2
        val horizontalPad = if (isEmbeddedInPager) 2.dp else if (maxWidth >= 700.dp) 24.dp else 14.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isEmbeddedInPager) Modifier
                        else Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    )
                    .padding(horizontal = horizontalPad, vertical = if (isEmbeddedInPager) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isEmbeddedInPager) {
                    IconButton(
                        onClick = { playUiClick(); onBack() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widgets_back_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.textPrimary
                        )
                    }
                }

                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.widgets(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.widgets_dashboard_title),
                    style = (if (isEmbeddedInPager) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                        .copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                // Theme Switcher (App / Dark / Beige) — shown on standalone screen
                if (!isEmbeddedInPager) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.testTag("widget_theme_toggle")
                    ) {
                        listOf(
                            WidgetThemeMode.DARK to R.string.widgets_theme_dark,
                            WidgetThemeMode.BEIGE to R.string.widgets_theme_beige,
                            WidgetThemeMode.FOLLOW_APP to R.string.widgets_theme_app
                        ).forEach { (mode, labelRes) ->
                            val selected = themeMode == mode
                            Surface(
                                onClick = { playUiClick(); onSelectThemeMode(mode) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.accentContainer else palette.panelMid,
                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("widget_theme_${mode.key}")
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                if (!isEmbeddedInPager) {
                    OutlinedButton(
                        onClick = { playUiClick(); showClockStudioDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_clock_studio_button")
                    ) {
                        Text("Clock Studio", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { playUiClick(); showMusicStudioDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_music_studio_button")
                    ) {
                        Text("Music Studio", maxLines = 1)
                    }
                }

                if (onOpenWidgetStudio != null) {
                    OutlinedButton(
                        onClick = { playUiClick(); onOpenWidgetStudio() },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.accentContainer.copy(alpha = 0.65f),
                            contentColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widgets_open_studio_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.widgets(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.widget_studio_open_short), maxLines = 1)
                    }
                }

                if (isEditMode) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            draftPlacements = placements
                            selectedWidgetId = null
                            isEditMode = false
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_cancel_layout_button")
                    ) {
                        Text("Cancel", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            playUiClick()
                            onSaveLayout(draftPlacements)
                            selectedWidgetId = null
                            isEditMode = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_save_layout_button")
                    ) {
                        Text("Save Layout", maxLines = 1)
                    }
                    TextButton(
                        onClick = { playUiClick(); onResetLayout(); isEditMode = false },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_reset_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.widgets_reset_layout), color = palette.textSecondary)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            draftPlacements = placements
                            selectedWidgetId = placements.firstOrNull()?.id
                            isEditMode = true
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.panelMid,
                            contentColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_edit_toggle")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.widgets_edit_layout))
                    }
                }

                if (!isEmbeddedInPager) {
                    OutlinedButton(
                        onClick = { playUiClick(); showSwapPolicyDialog = true },
                        border = BorderStroke(
                            1.dp,
                            if (clockMusicPolicy.autoSwapEnabled) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (clockMusicPolicy.autoSwapEnabled) palette.accentContainer.copy(alpha = 0.65f) else palette.panelMid,
                            contentColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("widget_auto_swap_button")
                    ) {
                        Text(stringResource(R.string.widgets_auto_swap_label), maxLines = 1)
                    }
                }

                Button(
                    onClick = { playUiClick(); showPickerDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_add_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (isEmbeddedInPager) R.string.widgets_edit_widgets_button else R.string.widgets_add_button
                        ),
                        maxLines = 1
                    )
                }
                }
            }

            OemHorizontalAccentDivider()

            if (activePlacements.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.widgets_empty_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.widgets_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val moveDraft: (String, Int) -> Unit = { id, delta ->
                    val list = draftPlacements.toMutableList()
                    val idx = list.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        val target = (idx + delta).coerceIn(0, list.lastIndex)
                        if (target != idx) {
                            val item = list.removeAt(idx)
                            list.add(target, item)
                            draftPlacements = list
                        }
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .testTag("widget_dashboard_grid")
                ) {
                    items(
                        items = activePlacements,
                        key = { it.id },
                        span = { GridItemSpan(it.spanSize.columnSpan.coerceAtMost(columns)) }
                    ) { placement ->
                        val isDragging = draggingWidgetId == placement.id
                        AutoDeckWidgetTile(
                            placement = placement,
                            data = data,
                            actions = actions,
                            isEditMode = isEditMode,
                            isSelected = isEditMode && selectedWidgetId == placement.id,
                            analogClockStyleConfig = analogClockStyleConfig,
                            onMove = { delta ->
                                if (isEditMode) moveDraft(placement.id, delta) else onMoveWidget(placement.id, delta)
                            },
                            onCycleSize = {
                                if (isEditMode) {
                                    draftPlacements = draftPlacements.map {
                                        if (it.id == placement.id) it.copy(spanSize = it.spanSize.next()) else it
                                    }
                                } else onCycleWidgetSize(placement.id)
                            },
                            onRemove = {
                                if (isEditMode) {
                                    draftPlacements = draftPlacements.filterNot { it.id == placement.id }
                                } else onRemoveWidget(placement.id)
                            },
                            onReplace = { replaceTargetId = placement.id },
                            onConfigureSmartStack = { showSmartStackDialog = true },
                            clockMusicSlotMode = sharedClockMusicSlotMode ?: clockMusicSlotState.displayMode,
                            onManualClockMusicToggle = { mode ->
                                if (onSharedClockMusicToggle != null) {
                                    onSharedClockMusicToggle(mode)
                                } else {
                                    clockMusicSlotState = ClockMusicSwapEngine.applyManualSelection(
                                        previous = clockMusicSlotState,
                                        selection = mode
                                    )
                                }
                            },
                            modifier = Modifier
                                .zIndex(if (isDragging) 3f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationX = dragOffsetX
                                        translationY = dragOffsetY
                                        scaleX = 1.03f
                                        scaleY = 1.03f
                                    }
                                }
                                .then(
                                    if (isEditMode) {
                                        Modifier.pointerInput(placement.id, draftPlacements.size) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    selectedWidgetId = placement.id
                                                    draggingWidgetId = placement.id
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                },
                                                onDragEnd = {
                                                    draggingWidgetId = null
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingWidgetId = null
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetX += dragAmount.x
                                                    dragOffsetY += dragAmount.y
                                                    if (dragOffsetX > 120f) {
                                                        moveDraft(placement.id, 1)
                                                        dragOffsetX = 0f
                                                    } else if (dragOffsetX < -120f) {
                                                        moveDraft(placement.id, -1)
                                                        dragOffsetX = 0f
                                                    } else if (dragOffsetY > 110f) {
                                                        moveDraft(placement.id, columns)
                                                        dragOffsetY = 0f
                                                    } else if (dragOffsetY < -110f) {
                                                        moveDraft(placement.id, -columns)
                                                        dragOffsetY = 0f
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
            }
        }
    }

    if (showPickerDialog) {
        WidgetGalleryDialog(
            currentPlacements = activePlacements,
            data = data,
            analogClockStyleConfig = analogClockStyleConfig,
            onDismiss = { showPickerDialog = false },
            onConfigureSmartStack = {
                showPickerDialog = false
                showSmartStackDialog = true
            },
            onOpenClockGallery = {
                showPickerDialog = false
                showClockGalleryDialog = true
            },
            onAddWidget = { type, chosenSpan ->
                if (isEditMode) {
                    val uniqueId = "w_${type.key}_${System.currentTimeMillis()}"
                    draftPlacements = (draftPlacements + DashboardWidgetPlacement(uniqueId, type, chosenSpan)).take(24)
                } else if (onAddWidgetWithSize != null) {
                    onAddWidgetWithSize(type, chosenSpan)
                } else {
                    onAddWidget(type)
                }
                showPickerDialog = false
            }
        )
    }

    replaceTargetId?.let { targetId ->
        WidgetGalleryDialog(
            currentPlacements = activePlacements,
            data = data,
            analogClockStyleConfig = analogClockStyleConfig,
            isReplaceMode = true,
            onDismiss = { replaceTargetId = null },
            onAddWidget = { newType, chosenSpan ->
                if (isEditMode) {
                    draftPlacements = draftPlacements.map {
                        if (it.id == targetId) it.copy(type = newType, spanSize = chosenSpan) else it
                    }
                } else {
                    onReplaceWidget(targetId, newType)
                }
                replaceTargetId = null
            }
        )
    }

    if (showSmartStackDialog) {
        SmartStackEditorDialog(
            initialConfig = data.smartStackConfig,
            onSave = { cfg ->
                onSaveSmartStackConfig(cfg)
                showSmartStackDialog = false
            },
            onDismiss = { showSmartStackDialog = false }
        )
    }

    if (showClockStudioDialog) {
        ClockStudioDialog(
            initialConfig = analogClockStyleConfig,
            onApply = { cfg ->
                onUpdateAnalogClockStyleConfig(cfg)
                showClockStudioDialog = false
            },
            onDismiss = { showClockStudioDialog = false },
            onOpenClockGallery = {
                showClockStudioDialog = false
                showClockGalleryDialog = true
            }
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

    if (showMusicStudioDialog) {
        MusicPlayerStudioDialog(
            initialCustomization = musicPlayerCustomization,
            liveMediaState = data.mediaState,
            onApply = { cfg ->
                onUpdateMusicPlayerCustomization(cfg)
                showMusicStudioDialog = false
            },
            onDismiss = { showMusicStudioDialog = false }
        )
    }

    if (showSwapPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showSwapPolicyDialog = false },
            containerColor = palette.panelMid,
            title = {
                Text(
                    text = stringResource(R.string.widgets_auto_swap_dialog_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = stringResource(R.string.widgets_auto_swap_enable_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.widgets_auto_swap_enable_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = clockMusicPolicy.autoSwapEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateClockMusicPolicy(clockMusicPolicy.copy(autoSwapEnabled = enabled))
                            },
                            modifier = Modifier.testTag("widget_auto_swap_switch")
                        )
                    }

                    Text(
                        text = stringResource(R.string.widgets_auto_swap_delay_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidgetClockMusicPolicy.DELAY_OPTIONS_SECONDS.forEach { sec ->
                            val selected = clockMusicPolicy.stopReturnDelaySeconds == sec
                            Surface(
                                onClick = {
                                    playUiClick()
                                    onUpdateClockMusicPolicy(clockMusicPolicy.copy(stopReturnDelaySeconds = sec))
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.accentContainer else palette.panelElevated,
                                border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("widget_swap_delay_${sec}s")
                            ) {
                                Text(
                                    text = "${sec}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.widgets_auto_swap_manual_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSwapPolicyDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) {
                    Text(stringResource(R.string.widgets_done_editing))
                }
            }
        )
    }
}
