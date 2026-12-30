package com.example.ui.dashboard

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

@Composable
fun DashboardLayoutSwitcherScreen(
    currentLayout: HomePage1LayoutConfig,
    onApplyLayout: (HomePage1LayoutConfig) -> Unit,
    onRestoreDefault: () -> Unit,
    onOpenWidgetStudio: () -> Unit,
    onBack: () -> Unit,
    onOpenDashboardStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(currentLayout) { mutableStateOf(currentLayout.sanitized()) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    val activePresetId = remember(draft) { DashboardLayoutPresets.matchingPresetId(draft) }
    val savedPresetId = remember(currentLayout) { DashboardLayoutPresets.matchingPresetId(currentLayout) }

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("dashboard_layout_switcher_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.65f)
        val isWide = maxWidth >= 780.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top OEM Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("layout_switcher_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.layout_switcher_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Previewing: ${activePresetId.label} • Saved: ${savedPresetId.label}",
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
                    if (onOpenDashboardStudio != null) {
                        OutlinedButton(
                            onClick = { playUiClick(); onOpenDashboardStudio() },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("layout_switcher_open_dashboard_studio_button")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.layers(), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dashboard Studio", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { playUiClick(); onOpenWidgetStudio() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("layout_switcher_open_widget_studio_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.widgets(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Widget Studio", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { playUiClick(); showRestoreDialog = true },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("layout_switcher_restore_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            playUiClick()
                            onApplyLayout(draft.sanitized())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("layout_switcher_apply_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.check(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Layout", maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider()

            val previewPane: @Composable (Modifier) -> Unit = { mod ->
                LayoutLivePreviewCard(
                    draft = draft,
                    activePresetId = activePresetId,
                    modifier = mod
                )
            }

            val controlsPane: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Presets selector
                    LayoutSectionCard(title = "Dashboard Layout Presets") {
                        DashboardLayoutPresets.all.forEach { preset ->
                            val selected = activePresetId == preset.id
                            val isSaved = savedPresetId == preset.id
                            Surface(
                                onClick = {
                                    playUiClick()
                                    draft = preset.config.sanitized()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) palette.accentContainer else palette.panelElevated,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.borderSubtle
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("layout_preset_${preset.id.key}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = preset.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary
                                            )
                                            if (isSaved) {
                                                Text(
                                                    text = "ACTIVE",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = palette.accent
                                                )
                                            }
                                        }
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = preset.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                            contentDescription = "Selected for preview",
                                            tint = palette.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Primary widget mode & size
                    LayoutSectionCard(title = "Clock / Music Widget Style") {
                        Text("Mode", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HomePrimaryWidgetMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.primaryWidgetMode == mode,
                                    onClick = {
                                        playUiClick()
                                        draft = DashboardLayoutPresets.setPrimaryMode(draft, mode)
                                    },
                                    label = { Text(mode.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accentContainer,
                                        selectedLabelColor = palette.accent
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("layout_mode_${mode.key}")
                                )
                            }
                        }

                        Text("Width", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HomePrimaryWidgetSize.entries.forEach { size ->
                                FilterChip(
                                    selected = draft.primaryWidgetSize == size,
                                    onClick = {
                                        playUiClick()
                                        draft = DashboardLayoutPresets.setPrimarySize(draft, size)
                                    },
                                    label = { Text(size.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accentContainer,
                                        selectedLabelColor = palette.accent
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("layout_size_${size.key}")
                                )
                            }
                        }
                    }

                    // Rearrange dashboard elements
                    LayoutSectionCard(title = "Rearrange Dashboard Elements") {
                        Text(
                            text = "Reorder cards left-to-right or hide shortcuts you don't need. Clock / Music Widget stays pinned.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        draft.cardOrder.forEachIndexed { idx, cardId ->
                            val isHidden = cardId in draft.hiddenCards && cardId.canRemove
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.panelElevated,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("layout_order_item_${cardId.key}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.accent
                                    )
                                    Icon(
                                        imageVector = cardGlyph(cardId),
                                        contentDescription = null,
                                        tint = if (isHidden) palette.textSecondary else palette.iconPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = cardId.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isHidden) palette.textSecondary else palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            playUiClick()
                                            draft = DashboardLayoutPresets.moveCard(draft, cardId, -1)
                                        },
                                        enabled = idx > 0,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("layout_move_left_${cardId.key}")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                                            contentDescription = "Move earlier",
                                            tint = if (idx > 0) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            playUiClick()
                                            draft = DashboardLayoutPresets.moveCard(draft, cardId, 1)
                                        },
                                        enabled = idx < draft.cardOrder.lastIndex,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("layout_move_right_${cardId.key}")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                                            contentDescription = "Move later",
                                            tint = if (idx < draft.cardOrder.lastIndex) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (cardId.canRemove) {
                                        TextButton(
                                            onClick = {
                                                playUiClick()
                                                draft = DashboardLayoutPresets.toggleCardVisibility(draft, cardId)
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("layout_toggle_vis_${cardId.key}")
                                        ) {
                                            Text(
                                                text = if (isHidden) "Show" else "Hide",
                                                color = if (isHidden) palette.accent else palette.textSecondary
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Pinned",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    previewPane(
                        Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )
                    controlsPane(
                        Modifier
                            .weight(0.54f)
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
                            .height(220.dp)
                    )
                    controlsPane(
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
            modifier = Modifier.testTag("layout_switcher_restore_dialog"),
            title = { Text("Restore Classic Layout?") },
            text = { Text("Resets Page 1 card order, hidden shortcuts, and widget size back to the default Classic dashboard layout.") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onRestoreDefault()
                        draft = HomePage1LayoutConfig()
                        showRestoreDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("layout_switcher_restore_confirm_button")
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
}

@Composable
private fun LayoutLivePreviewCard(
    draft: HomePage1LayoutConfig,
    activePresetId: DashboardLayoutPresetId,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val visible = draft.visibleCards()
    val secondaryCount = visible.count { it != HomePage1CardId.PRIMARY_WIDGET }.coerceAtLeast(1)
    val primaryWeight = draft.primaryWidgetSize.weight
    val secondaryWeight = ((1f - primaryWeight).coerceAtLeast(0.45f)) / secondaryCount.toFloat()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = modifier.testTag("dashboard_layout_live_preview")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE PREVIEW • ${activePresetId.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
                Text(
                    text = "${visible.size} of 5 cards",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            // Scaled proportional cockpit strip matching DashboardScreen Page 1 logic
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.backgroundTop,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visible.forEach { cardId ->
                        val isPrimary = cardId == HomePage1CardId.PRIMARY_WIDGET
                        val weight = if (isPrimary) primaryWeight else secondaryWeight
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPrimary) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isPrimary) palette.accent.copy(alpha = 0.7f) else palette.borderSubtle
                            ),
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .testTag("layout_preview_card_${cardId.key}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = cardGlyph(cardId),
                                    contentDescription = cardId.displayName,
                                    tint = if (isPrimary) palette.accent else palette.iconPrimary,
                                    modifier = Modifier.size(if (isPrimary) 28.dp else 22.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (isPrimary) {
                                        when (draft.primaryWidgetMode) {
                                            HomePrimaryWidgetMode.CLOCK_ONLY -> "Clock"
                                            HomePrimaryWidgetMode.MUSIC_ONLY -> "Music"
                                            HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC -> "Clock/Music"
                                        }
                                    } else {
                                        cardId.displayName.replace("Apple ", "")
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isPrimary) {
                                    Text(
                                        text = draft.primaryWidgetSize.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Primary Widget: ${draft.primaryWidgetMode.label} (${draft.primaryWidgetSize.label})",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "All existing dashboard pages, shortcuts, and Page 5 widgets remain intact.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun LayoutSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            content()
        }
    }
}

private fun cardGlyph(cardId: HomePage1CardId): ImageVector = when (cardId) {
    HomePage1CardId.PRIMARY_WIDGET -> AutoDeckKiaVehicleMediaGlyphs.clock(filled = true)
    HomePage1CardId.ANDROID_AUTO -> AutoDeckKiaNavGlyphs.navigation()
    HomePage1CardId.APPLE_CARPLAY -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
    HomePage1CardId.RADIO -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    HomePage1CardId.PHONE -> AutoDeckKiaVehicleMediaGlyphs.phone()
}
