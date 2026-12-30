package com.example.ui.boot

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.boot.BootBehaviorMode
import com.example.boot.BootLogEvent
import com.example.boot.BootManagerConfig
import com.example.boot.BootStartupEntry
import com.example.boot.BootStatusKind
import com.example.boot.BootSystemDiagnostics
import com.example.boot.BootTargetKind
import com.example.boot.supportedAutoDeckBootScreens
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BootInstalledAppChoice(
    val packageName: String,
    val label: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartBootManagerContent(
    config: BootManagerConfig,
    diagnostics: BootSystemDiagnostics,
    installedApps: List<BootInstalledAppChoice>,
    onUpdateConfig: (BootManagerConfig) -> Unit,
    onMovePriority: (String, Int) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onAddEntry: (BootStartupEntry) -> Unit,
    onRunEntryNow: (BootStartupEntry) -> Unit,
    onRunManualStartupSequence: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val topBadgeText: String
    val topBadgeColor: Color
    when {
        config.behaviorMode == BootBehaviorMode.MANUAL_ONLY -> {
            topBadgeText = stringResource(R.string.boot_manager_badge_manual)
            topBadgeColor = palette.warningAmber
        }
        diagnostics.canReliableAutoStart -> {
            topBadgeText = stringResource(R.string.boot_manager_badge_ready)
            topBadgeColor = palette.statusGreen
        }
        else -> {
            topBadgeText = stringResource(R.string.boot_manager_badge_restricted)
            topBadgeColor = palette.errorCoral
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("smart_boot_manager_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.45f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    IconButton(
                        onClick = {
                            playUiClick()
                            onBack()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.buttonSurface.copy(alpha = 0.85f))
                            .border(1.dp, palette.borderSubtle, CircleShape)
                            .testTag("boot_manager_back_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.power(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.boot_manager_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = topBadgeColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, topBadgeColor.copy(alpha = 0.48f)),
                                modifier = Modifier
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("boot_manager_status_badge")
                            ) {
                                Text(
                                    text = topBadgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = topBadgeColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.boot_manager_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = {
                        playUiClick()
                        onRunManualStartupSequence()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("boot_manual_run_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.boot_manager_run_now), maxLines = 1)
                }
            }

            OemHorizontalAccentDivider(modifier = Modifier.padding(horizontal = 20.dp))

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "diagnostics") {
                    BootDiagnosticsCard(
                        config = config,
                        diagnostics = diagnostics,
                        palette = palette,
                        onOpenHomeSettings = onOpenHomeSettings,
                        onOpenBatterySettings = onOpenBatterySettings,
                        onOpenAppInfoSettings = onOpenAppInfoSettings
                    )
                }

                item(key = "behavior") {
                    BootBehaviorSettingsCard(
                        config = config,
                        palette = palette,
                        onUpdateConfig = onUpdateConfig
                    )
                }

                item(key = "priority_manager") {
                    BootPriorityManagerCard(
                        entries = config.startupEntries,
                        palette = palette,
                        onToggleEntry = { id, enabled ->
                            val updated = config.startupEntries.map {
                                if (it.id == id) it.copy(enabled = enabled) else it
                            }
                            onUpdateConfig(config.copy(startupEntries = updated))
                        },
                        onMovePriority = onMovePriority,
                        onRunEntryNow = onRunEntryNow,
                        onRemoveEntry = onRemoveEntry,
                        onAddClick = { showAddDialog = true }
                    )
                }

                item(key = "logs") {
                    BootActivityLogCard(
                        logs = config.recentLogs,
                        palette = palette,
                        onClearLogs = onClearLogs
                    )
                }

                item(key = "disclaimer") {
                    Text(
                        text = stringResource(R.string.boot_manager_android_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddBootStartupEntryDialog(
            existingTargets = config.startupEntries.map { "${it.kind.key}:${it.target}" }.toSet(),
            installedApps = installedApps,
            nextPriority = config.startupEntries.size + 1,
            palette = palette,
            onAdd = { entry ->
                onAddEntry(entry)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BootDiagnosticsCard(
    config: BootManagerConfig,
    diagnostics: BootSystemDiagnostics,
    palette: AutoDeckPalette,
    onOpenHomeSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    val lastBootText = if (config.lastBootTimestampMs > 0L) {
        val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
        "${config.lastBootAction.substringAfterLast('.')} • ${fmt.format(Date(config.lastBootTimestampMs))}"
    } else {
        stringResource(R.string.boot_manager_no_boot_yet)
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("boot_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.boot_manager_diagnostics_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${diagnostics.androidVersionLabel}  •  Last Boot: $lastBootText",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagnosticStatusPill(
                    label = if (diagnostics.isDefaultHomeLauncher) "Default Home: Active" else "Default Home: Not Set",
                    ok = diagnostics.isDefaultHomeLauncher,
                    palette = palette
                )
                DiagnosticStatusPill(
                    label = if (diagnostics.hasReceiveBootPermission) "Boot Receiver: Ready" else "Boot Receiver: Missing",
                    ok = diagnostics.hasReceiveBootPermission,
                    palette = palette
                )
                DiagnosticStatusPill(
                    label = if (diagnostics.isIgnoringBatteryOptimizations) "Battery: Unrestricted" else "Battery: Optimized",
                    ok = diagnostics.isIgnoringBatteryOptimizations,
                    palette = palette
                )
                DiagnosticStatusPill(
                    label = if (diagnostics.backgroundLaunchRestricted) "Android 10+ BAL Active" else "Legacy Launch Allowed",
                    ok = !diagnostics.backgroundLaunchRestricted || diagnostics.isDefaultHomeLauncher,
                    palette = palette
                )
            }

            diagnostics.troubleshootingNotes.forEach { note ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = if (diagnostics.canReliableAutoStart) palette.statusGreen else palette.warningAmber,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenHomeSettings()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("boot_open_home_settings")
                ) {
                    Text(stringResource(R.string.boot_manager_btn_home_settings), maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenBatterySettings()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("boot_open_battery_settings")
                ) {
                    Text(stringResource(R.string.boot_manager_btn_battery), maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenAppInfoSettings()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("boot_open_app_info")
                ) {
                    Text(stringResource(R.string.boot_manager_btn_app_info), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticStatusPill(
    label: String,
    ok: Boolean,
    palette: AutoDeckPalette
) {
    val color = if (ok) palette.statusGreen else palette.warningAmber
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.42f)),
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BootBehaviorSettingsCard(
    config: BootManagerConfig,
    palette: AutoDeckPalette,
    onUpdateConfig: (BootManagerConfig) -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    OemPanelCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.boot_manager_behavior_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BootBehaviorMode.entries.forEach { mode ->
                    val selected = config.behaviorMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateConfig(config.copy(behaviorMode = mode))
                        },
                        label = { Text(mode.displayName, maxLines = 1) },
                        colors = bootChipColors(palette),
                        border = bootChipBorder(selected, palette),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("boot_mode_${mode.key}")
                    )
                }
            }

            BootSwitchRow(
                title = stringResource(R.string.boot_manager_auto_open_title),
                subtitle = stringResource(R.string.boot_manager_auto_open_desc),
                checked = config.autoOpenAutoDeckOnBoot,
                enabled = config.behaviorMode == BootBehaviorMode.AUTO_OPEN,
                onCheckedChange = { onUpdateConfig(config.copy(autoOpenAutoDeckOnBoot = it)) },
                testTag = "boot_auto_open_switch",
                palette = palette
            )

            BootSwitchRow(
                title = stringResource(R.string.boot_manager_resume_last_title),
                subtitle = stringResource(R.string.boot_manager_resume_last_desc, config.lastScreenLabel),
                checked = config.resumeLastScreen,
                enabled = true,
                onCheckedChange = { onUpdateConfig(config.copy(resumeLastScreen = it)) },
                testTag = "boot_resume_last_switch",
                palette = palette
            )

            BootSwitchRow(
                title = stringResource(R.string.boot_manager_prevent_dup_title),
                subtitle = stringResource(R.string.boot_manager_prevent_dup_desc, config.duplicateCooldownMinutes),
                checked = config.preventDuplicateLaunch,
                enabled = true,
                onCheckedChange = { onUpdateConfig(config.copy(preventDuplicateLaunch = it)) },
                testTag = "boot_prevent_dup_switch",
                palette = palette
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.boot_manager_delay_label, config.startupDelaySeconds),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BootManagerConfig.delayPresetsSeconds.forEach { sec ->
                        val selected = config.startupDelaySeconds == sec
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                onUpdateConfig(config.copy(startupDelaySeconds = sec))
                            },
                            label = { Text(if (sec == 0) "No Delay" else "${sec}s", maxLines = 1) },
                            colors = bootChipColors(palette),
                            border = bootChipBorder(selected, palette),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("boot_delay_$sec")
                        )
                    }
                }
            }

            if (config.preventDuplicateLaunch) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.boot_manager_cooldown_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = palette.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BootManagerConfig.cooldownPresetsMinutes.forEach { mins ->
                            val selected = config.duplicateCooldownMinutes == mins
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    playUiClick()
                                    onUpdateConfig(config.copy(duplicateCooldownMinutes = mins))
                                },
                                label = { Text("${mins}m", maxLines = 1) },
                                colors = bootChipColors(palette),
                                border = bootChipBorder(selected, palette),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("boot_cooldown_$mins")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BootPriorityManagerCard(
    entries: List<BootStartupEntry>,
    palette: AutoDeckPalette,
    onToggleEntry: (String, Boolean) -> Unit,
    onMovePriority: (String, Int) -> Unit,
    onRunEntryNow: (BootStartupEntry) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    val ordered = remember(entries) { entries.sortedBy { it.priority } }

    OemPanelCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.boot_manager_priority_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.boot_manager_priority_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("boot_add_entry_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.boot_manager_add_app), maxLines = 1)
                }
            }

            if (ordered.isEmpty()) {
                Text(
                    text = stringResource(R.string.boot_manager_priority_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                ordered.forEachIndexed { index, entry ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelElevated.copy(alpha = if (entry.enabled) 0.72f else 0.36f),
                        border = BorderStroke(1.dp, if (entry.enabled) palette.borderSubtle else palette.borderSubtle.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("boot_entry_card_${entry.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.accent.copy(alpha = 0.18f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "#${entry.priority}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.accent
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.kind.label}  •  ${entry.target}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onMovePriority(entry.id, -1)
                                },
                                enabled = index > 0,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("boot_entry_up_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.chevronUp(),
                                    contentDescription = "Move up",
                                    tint = if (index > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onMovePriority(entry.id, 1)
                                },
                                enabled = index < ordered.lastIndex,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("boot_entry_down_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.chevronDown(),
                                    contentDescription = "Move down",
                                    tint = if (index < ordered.lastIndex) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onRunEntryNow(entry)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("boot_entry_test_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = true),
                                    contentDescription = "Test launch ${entry.label}",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Switch(
                                checked = entry.enabled,
                                onCheckedChange = { onToggleEntry(entry.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.accent
                                ),
                                modifier = Modifier.testTag("boot_entry_toggle_${entry.id}")
                            )
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onRemoveEntry(entry.id)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("boot_entry_delete_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.delete(),
                                    contentDescription = "Remove ${entry.label}",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BootActivityLogCard(
    logs: List<BootLogEvent>,
    palette: AutoDeckPalette,
    onClearLogs: () -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    val timeFmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }

    OemPanelCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.boot_manager_logs_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            onClearLogs()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("boot_clear_log_button")
                    ) {
                        Text(stringResource(R.string.boot_manager_clear_logs), color = palette.textSecondary)
                    }
                }
            }

            if (logs.isEmpty()) {
                Text(
                    text = stringResource(R.string.boot_manager_logs_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                logs.take(10).forEach { log ->
                    val statusColor = when (log.status) {
                        BootStatusKind.SUCCESS -> palette.statusGreen
                        BootStatusKind.SKIPPED_DUPLICATE -> palette.warningAmber
                        BootStatusKind.BLOCKED_BY_OS,
                        BootStatusKind.APP_NOT_FOUND,
                        BootStatusKind.FAILED -> palette.errorCoral
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated.copy(alpha = 0.48f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${log.targetLabel} • ${log.action}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = log.status.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor
                                )
                            }
                            if (log.detail.isNotBlank()) {
                                Text(
                                    text = log.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (log.timestampMs > 0L) {
                                Text(
                                    text = timeFmt.format(Date(log.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = palette.textSecondary.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddBootStartupEntryDialog(
    existingTargets: Set<String>,
    installedApps: List<BootInstalledAppChoice>,
    nextPriority: Int,
    palette: AutoDeckPalette,
    onAdd: (BootStartupEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var showAppsTab by remember { mutableStateOf(false) }

    val availableScreens = remember(existingTargets) {
        supportedAutoDeckBootScreens.filter { "${BootTargetKind.AUTODECK_SCREEN.key}:${it.route}" !in existingTargets }
    }
    val availableApps = remember(installedApps, existingTargets) {
        installedApps
            .filter { "${BootTargetKind.INSTALLED_APP.key}:${it.packageName}" !in existingTargets }
            .sortedBy { it.label.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = { Text(stringResource(R.string.boot_manager_add_dialog_title), color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showAppsTab,
                        onClick = { showAppsTab = false },
                        label = { Text("AutoDeck Screens") },
                        colors = bootChipColors(palette),
                        border = bootChipBorder(!showAppsTab, palette),
                        modifier = Modifier.testTag("boot_picker_tab_screens")
                    )
                    FilterChip(
                        selected = showAppsTab,
                        onClick = { showAppsTab = true },
                        label = { Text("Installed Apps (${availableApps.size})") },
                        colors = bootChipColors(palette),
                        border = bootChipBorder(showAppsTab, palette),
                        modifier = Modifier.testTag("boot_picker_tab_apps")
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!showAppsTab) {
                        items(availableScreens, key = { it.route }) { opt ->
                            Surface(
                                onClick = {
                                    onAdd(
                                        BootStartupEntry(
                                            id = "scr_${opt.route}",
                                            label = opt.label,
                                            target = opt.route,
                                            kind = BootTargetKind.AUTODECK_SCREEN,
                                            enabled = true,
                                            priority = nextPriority
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.panelElevated.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("boot_pick_screen_${opt.route}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(opt.label, color = palette.textPrimary, fontWeight = FontWeight.Medium)
                                    Text("AutoDeck", color = palette.accent, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        if (availableApps.isEmpty()) {
                            item {
                                Text(
                                    text = "No additional launchable apps available.",
                                    color = palette.textSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        } else {
                            items(availableApps, key = { it.packageName }) { app ->
                                Surface(
                                    onClick = {
                                        onAdd(
                                            BootStartupEntry(
                                                id = "app_${app.packageName.hashCode()}",
                                                label = app.label,
                                                target = app.packageName,
                                                kind = BootTargetKind.INSTALLED_APP,
                                                enabled = true,
                                                priority = nextPriority
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.panelElevated.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                        Text(app.label, color = palette.textPrimary, fontWeight = FontWeight.Medium)
                                        Text(app.packageName, color = palette.textSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun BootSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    palette: AutoDeckPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.panelElevated,
                uncheckedBorderColor = palette.borderSubtle
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun bootChipColors(palette: AutoDeckPalette) =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = palette.accentContainer,
        selectedLabelColor = palette.textPrimary,
        containerColor = palette.panelElevated.copy(alpha = 0.55f),
        labelColor = palette.textSecondary
    )

@Composable
private fun bootChipBorder(selected: Boolean, palette: AutoDeckPalette) =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = palette.borderSubtle,
        selectedBorderColor = palette.accent
    )
