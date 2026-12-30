package com.example.ui.dock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.dock.DrivingSide
import com.example.dock.LiquidDockLayoutMode
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEngine
import com.example.dock.SmartAppDockIconSize
import com.example.dock.SmartAppDockPosition
import com.example.launcher.AppLauncherRepository
import com.example.launcher.InstalledApp
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Clean Smart App Dock customization dialog accessible from the dock itself, Apps & Vehicle Menu,
 * and AutoDeck Settings (so users can always restore visibility after hiding the dock).
 */
@Composable
fun SmartAppDockCustomizerDialog(
    config: SmartAppDockConfig,
    installedApps: List<InstalledApp>,
    maxWidthDp: Int,
    onUpdateConfig: (SmartAppDockConfig) -> Unit,
    onOpenAppPicker: () -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val supportedPositions = remember(maxWidthDp) {
        SmartAppDockEngine.supportedPositions(maxWidthDp)
    }
    val effectivePosition = remember(config.position, maxWidthDp) {
        SmartAppDockEngine.resolveEffectivePosition(config.position, maxWidthDp)
    }
    val resolvedItems = remember(config.pinnedApps, installedApps) {
        SmartAppDockEngine.resolveDisplayItems(config, installedApps)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.smart_app_dock_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("smart_app_dock_customizer_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Visibility toggle
                DockToggleRow(
                    title = stringResource(R.string.smart_app_dock_show_label),
                    subtitle = stringResource(R.string.smart_app_dock_show_subtitle),
                    checked = config.isVisible,
                    testTag = "smart_app_dock_visibility_switch",
                    onCheckedChange = { onUpdateConfig(config.copy(isVisible = it)) }
                )

                // Dock labels toggle
                DockToggleRow(
                    title = stringResource(R.string.smart_app_dock_labels_title),
                    subtitle = stringResource(R.string.smart_app_dock_labels_subtitle),
                    checked = config.showLabels,
                    testTag = "smart_app_dock_labels_switch",
                    onCheckedChange = { onUpdateConfig(config.copy(showLabels = it)) }
                )

                // Position customization (display-aware, sets manual override so RHD/LHD auto never overwrites it)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.smart_app_dock_position_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartAppDockPosition.entries.forEach { pos ->
                            val isSupported = pos in supportedPositions
                            FilterChip(
                                selected = config.position == pos,
                                enabled = isSupported,
                                onClick = {
                                    onUpdateConfig(SmartAppDockEngine.applyManualPosition(config, pos))
                                },
                                label = { Text(pos.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("smart_app_dock_position_${pos.key}")
                            )
                        }
                    }
                    if (effectivePosition != config.position) {
                        Text(
                            text = "Side docks need a wider display (≥720 dp); showing at Bottom for now.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    } else if (supportedPositions.size < SmartAppDockPosition.entries.size) {
                        Text(
                            text = "Left and Right docks unlock on landscape displays (≥720 dp).",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                // Icon size customization
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.smart_app_dock_icon_size_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartAppDockIconSize.entries.forEach { size ->
                            FilterChip(
                                selected = config.iconSize == size,
                                onClick = { onUpdateConfig(config.copy(iconSize = size)) },
                                label = { Text(size.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("smart_app_dock_size_${size.key}")
                            )
                        }
                    }
                }

                // Driving position (RHD default for Hyundai Creta, LHD option)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Driving Position (Auto Side Dock)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DrivingSide.entries.forEach { side ->
                            FilterChip(
                                selected = config.drivingSide == side,
                                onClick = {
                                    onUpdateConfig(SmartAppDockEngine.applyDrivingSide(config, side))
                                },
                                label = { Text(if (side == DrivingSide.RHD) "RHD (Right)" else "LHD (Left)", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("smart_app_dock_driving_side_${side.key}")
                            )
                        }
                    }
                    if (config.hasManualPositionOverride) {
                        TextButton(
                            onClick = { onUpdateConfig(SmartAppDockEngine.resetPositionToDrivingSide(config)) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("smart_app_dock_reset_auto_side")
                        ) {
                            Text(
                                text = "Manual override active • Tap to follow ${config.drivingSide.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                        }
                    }
                }

                // Liquid Glass Layout Mode (Compact vs Expanded)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Liquid Glass Dock Layout",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidDockLayoutMode.entries.forEach { mode ->
                            FilterChip(
                                selected = config.layoutMode == mode,
                                onClick = { onUpdateConfig(config.copy(layoutMode = mode)) },
                                label = { Text(mode.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("smart_app_dock_layout_${mode.key}")
                            )
                        }
                    }
                }

                // Icon spacing slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Icon Spacing",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${config.iconSpacingDp} dp",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                    }
                    Slider(
                        value = config.iconSpacingDp.toFloat(),
                        onValueChange = { next ->
                            onUpdateConfig(config.copy(iconSpacingDp = next.toInt()).sanitized())
                        },
                        valueRange = SmartAppDockConfig.MIN_ICON_SPACING_DP.toFloat()..SmartAppDockConfig.MAX_ICON_SPACING_DP.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.sliderTrackBg
                        ),
                        modifier = Modifier.testTag("smart_app_dock_spacing_slider")
                    )
                }

                DockToggleRow(
                    title = "Liquid Glass Effect",
                    subtitle = "Translucent frosted glass & dynamic album-art sheen",
                    checked = config.liquidGlassStyleEnabled,
                    testTag = "smart_app_dock_liquid_glass_switch",
                    onCheckedChange = { onUpdateConfig(config.copy(liquidGlassStyleEnabled = it)) }
                )

                DockToggleRow(
                    title = "Show Clock & Status in Dock",
                    subtitle = "Displays time and connectivity indicator at top of side dock",
                    checked = config.showClockInDock,
                    testTag = "smart_app_dock_clock_switch",
                    onCheckedChange = { onUpdateConfig(config.copy(showClockInDock = it)) }
                )

                DockToggleRow(
                    title = "Show Dock Shortcuts",
                    subtitle = "Include quick customization & audio shortcut inside sidebar",
                    checked = config.showShortcutsInDock,
                    testTag = "smart_app_dock_shortcuts_switch",
                    onCheckedChange = { onUpdateConfig(config.copy(showShortcutsInDock = it)) }
                )

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

                // Favourite apps list header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Favourite Apps (${config.pinnedApps.size}/${SmartAppDockConfig.MAX_PINNED_APPS})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    OutlinedButton(
                        onClick = onOpenAppPicker,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("smart_app_dock_open_picker_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.add(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.smart_app_dock_add_app),
                            color = palette.accent,
                            maxLines = 1
                        )
                    }
                }

                if (resolvedItems.isEmpty()) {
                    Surface(
                        color = palette.panelMid,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.smart_app_dock_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        resolvedItems.forEachIndexed { index, item ->
                            Surface(
                                color = palette.panelMid,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("smart_app_dock_manage_row_${item.entry.packageName}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (item.isInstalled && item.installedApp != null) {
                                        StyledAppIcon(
                                            drawable = item.installedApp.icon,
                                            contentDescription = item.label,
                                            cacheKey = item.installedApp.uniqueKey,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.panelElevated),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = AutoDeckKiaNavGlyphs.warning(),
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (item.isInstalled) {
                                                item.entry.packageName
                                            } else {
                                                stringResource(R.string.smart_app_dock_not_installed)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.isInstalled) palette.textSecondary else palette.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        enabled = index > 0,
                                        onClick = {
                                            onUpdateConfig(SmartAppDockEngine.moveApp(config, item.entry.packageName, -1))
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("smart_app_dock_move_up_${item.entry.packageName}")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.chevronUp(),
                                            contentDescription = "Move up",
                                            tint = if (index > 0) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        enabled = index < resolvedItems.lastIndex,
                                        onClick = {
                                            onUpdateConfig(SmartAppDockEngine.moveApp(config, item.entry.packageName, 1))
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("smart_app_dock_move_down_${item.entry.packageName}")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.chevronDown(),
                                            contentDescription = "Move down",
                                            tint = if (index < resolvedItems.lastIndex) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            onUpdateConfig(SmartAppDockEngine.removeApp(config, item.entry.packageName))
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("smart_app_dock_remove_${item.entry.packageName}")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                                            contentDescription = "Remove from dock",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onResetDefaults,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("smart_app_dock_reset_defaults_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.smart_app_dock_reset_defaults),
                        color = palette.textPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("smart_app_dock_customizer_done")
            ) {
                Text("Done", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

/**
 * Clean searchable dialog for choosing real installed Android apps to pin to the Smart App Dock.
 */
@Composable
fun SmartAppDockPickerDialog(
    config: SmartAppDockConfig,
    installedApps: List<InstalledApp>,
    onToggleApp: (InstalledApp) -> Unit,
    onRefreshApps: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var query by remember { mutableStateOf("") }
    val pinnedSet = remember(config.pinnedApps) {
        config.pinnedApps.map { it.packageName.lowercase() }.toSet()
    }
    val filteredApps = remember(installedApps, query) {
        AppLauncherRepository.filterInstalledApps(installedApps, query)
    }
    val isFull = config.pinnedApps.size >= SmartAppDockConfig.MAX_PINNED_APPS

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.smart_app_dock_picker_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("smart_app_dock_picker_refresh")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = "Refresh installed apps",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_app_dock_picker_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.smart_app_dock_picker_search_hint),
                            color = palette.textSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.search(),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = "Clear search",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_app_dock_picker_search")
                )

                Text(
                    text = "${filteredApps.size} installed • ${config.pinnedApps.size}/${SmartAppDockConfig.MAX_PINNED_APPS} in dock",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                if (filteredApps.isEmpty()) {
                    Surface(
                        color = palette.panelMid,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (installedApps.isEmpty()) {
                                "No launchable Android apps were detected on this device."
                            } else {
                                "No installed apps match \"$query\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredApps, key = { it.uniqueKey }) { app ->
                            val isPinned = app.packageName.lowercase() in pinnedSet
                            Surface(
                                color = if (isPinned) palette.accentContainer else palette.panelMid,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isPinned) palette.accent.copy(alpha = 0.7f) else palette.borderSubtle
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = isPinned || !isFull) {
                                        onToggleApp(app)
                                    }
                                    .testTag("smart_app_dock_picker_item_${app.packageName}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StyledAppIcon(
                                        drawable = app.icon,
                                        contentDescription = app.label,
                                        cacheKey = app.uniqueKey,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isPinned) {
                                        Button(
                                            onClick = { onToggleApp(app) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.accent,
                                                contentColor = palette.onAccent
                                            ),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = AutoDeckKiaNavGlyphs.check(),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Added", maxLines = 1)
                                        }
                                    } else {
                                        OutlinedButton(
                                            enabled = !isFull,
                                            onClick = { onToggleApp(app) },
                                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("Add", color = if (isFull) palette.textSecondary else palette.accent, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("smart_app_dock_picker_done")
            ) {
                Text("Done", color = palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun DockToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
