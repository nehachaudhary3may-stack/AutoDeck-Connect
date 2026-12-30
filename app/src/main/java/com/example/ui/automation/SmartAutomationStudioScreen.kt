package com.example.ui.automation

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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.automation.AutomationHistoryEntry
import com.example.automation.AutomationRule
import com.example.automation.AutomationTriggerType
import com.example.automation.SmartAutomationCatalog
import com.example.automation.SmartAutomationSchedulerMath
import com.example.automation.SmartAutomationUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.util.UUID

private enum class AutomationInspectorTab(val key: String, val label: String) {
    HISTORY("history", "History & Errors"),
    UNAVAILABLE("unavailable", "Unavailable Triggers")
}

private enum class AutomationNarrowTab(val key: String, val label: String) {
    RULES("rules", "Rules"),
    HISTORY("history", "History"),
    UNAVAILABLE("unavailable", "Unavailable")
}

@Composable
fun SmartAutomationStudioScreen(
    uiState: SmartAutomationUiState,
    onSaveRule: (AutomationRule) -> Unit,
    onToggleRuleEnabled: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onTestRunRule: (AutomationRule) -> Unit,
    onClearHistory: () -> Unit,
    onDismissBanner: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutomationRule?>(null) }
    var pendingDeleteRule by remember { mutableStateOf<AutomationRule?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var inspectorTab by remember { mutableStateOf(AutomationInspectorTab.HISTORY) }
    var narrowTab by remember { mutableStateOf(AutomationNarrowTab.RULES) }

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("smart_automation_studio_screen")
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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("automation_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.automation_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${uiState.enabledCount} active • ${uiState.rules.size} total • ${uiState.errorCount} error${if (uiState.errorCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.errorCount > 0) palette.warningAmber else palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        playUiClick()
                        editingRule = null
                        showEditor = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("automation_new_rule_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Rule", maxLines = 1)
                }
            }

            OemHorizontalAccentDivider()

            // Result / error banner
            val bannerText = uiState.lastError ?: uiState.lastNotice
            val bannerIsError = uiState.lastError != null
            if (bannerText != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, if (bannerIsError) palette.warningAmber else palette.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (bannerIsError) AutoDeckKiaNavGlyphs.warning() else AutoDeckKiaNavGlyphs.checkCircle(),
                            contentDescription = null,
                            tint = if (bannerIsError) palette.warningAmber else palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onDismissBanner,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("OK")
                        }
                    }
                }
            }

            val rulesPane: @Composable (Modifier) -> Unit = { mod ->
                RulesListPane(
                    rules = uiState.rules,
                    onUseTemplate = { tpl ->
                        editingRule = tpl.copy(id = UUID.randomUUID().toString())
                        showEditor = true
                    },
                    onEdit = { rule ->
                        editingRule = rule
                        showEditor = true
                    },
                    onToggleEnabled = onToggleRuleEnabled,
                    onTestRun = onTestRunRule,
                    onDelete = { pendingDeleteRule = it },
                    modifier = mod
                )
            }

            val historyPane: @Composable (Modifier) -> Unit = { mod ->
                HistoryListPane(
                    history = uiState.history,
                    onClearHistory = { showClearHistoryDialog = true },
                    modifier = mod
                )
            }

            val unavailablePane: @Composable (Modifier) -> Unit = { mod ->
                UnavailableTriggersPane(modifier = mod)
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rulesPane(
                        Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutomationInspectorTab.entries.forEach { tab ->
                                    val label = if (tab == AutomationInspectorTab.HISTORY && uiState.errorCount > 0) {
                                        "${tab.label} (${uiState.errorCount}!)"
                                    } else {
                                        tab.label
                                    }
                                    FilterChip(
                                        selected = inspectorTab == tab,
                                        onClick = { playUiClick(); inspectorTab = tab },
                                        label = { Text(label, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accentContainer,
                                            selectedLabelColor = palette.accent
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("automation_tab_${tab.key}")
                                    )
                                }
                            }
                            when (inspectorTab) {
                                AutomationInspectorTab.HISTORY -> historyPane(Modifier.weight(1f).fillMaxWidth())
                                AutomationInspectorTab.UNAVAILABLE -> unavailablePane(Modifier.weight(1f).fillMaxWidth())
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutomationNarrowTab.entries.forEach { tab ->
                        FilterChip(
                            selected = narrowTab == tab,
                            onClick = { playUiClick(); narrowTab = tab },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("automation_tab_${tab.key}")
                        )
                    }
                }
                when (narrowTab) {
                    AutomationNarrowTab.RULES -> rulesPane(Modifier.weight(1f).fillMaxWidth())
                    AutomationNarrowTab.HISTORY -> Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        historyPane(Modifier.fillMaxSize().padding(14.dp))
                    }
                    AutomationNarrowTab.UNAVAILABLE -> Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        unavailablePane(Modifier.fillMaxSize().padding(14.dp))
                    }
                }
            }
        }
    }

    if (showEditor) {
        AutomationRuleEditorDialog(
            initialRule = editingRule,
            onSave = { rule ->
                onSaveRule(rule)
                showEditor = false
                editingRule = null
            },
            onDismiss = {
                showEditor = false
                editingRule = null
            }
        )
    }

    pendingDeleteRule?.let { target ->
        AutomationConfirmDialog(
            title = "Delete Automation Rule?",
            body = "Remove \"${target.name}\" and cancel any scheduled WorkManager job for it?",
            confirmLabel = "Delete",
            testTag = "automation_delete_dialog",
            confirmTestTag = "automation_delete_confirm_button",
            onConfirm = {
                onDeleteRule(target.id)
                pendingDeleteRule = null
            },
            onDismiss = { pendingDeleteRule = null }
        )
    }

    if (showClearHistoryDialog) {
        AutomationConfirmDialog(
            title = "Clear Automation History?",
            body = "Remove all logged execution records and errors?",
            confirmLabel = "Clear All",
            testTag = "automation_clear_history_dialog",
            confirmTestTag = "automation_clear_history_confirm_button",
            onConfirm = {
                onClearHistory()
                showClearHistoryDialog = false
            },
            onDismiss = { showClearHistoryDialog = false }
        )
    }
}

@Composable
private fun RulesListPane(
    rules: List<AutomationRule>,
    onUseTemplate: (AutomationRule) -> Unit,
    onEdit: (AutomationRule) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onTestRun: (AutomationRule) -> Unit,
    onDelete: (AutomationRule) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .testTag("automation_rules_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quick Starter Templates",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmartAutomationCatalog.starterTemplates.forEach { tpl ->
                            OutlinedButton(
                                onClick = { playUiClick(); onUseTemplate(tpl) },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("automation_template_${tpl.id}")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tpl.name, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (rules.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelElevated,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("automation_empty_rules_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.layers(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No automation rules yet",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Tap New Rule or pick a starter template above. All rules run locally on Android 10 using supported system events & WorkManager.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    RuleCard(
                        rule = rule,
                        onEdit = { onEdit(rule) },
                        onToggleEnabled = { enabled -> onToggleEnabled(rule.id, enabled) },
                        onTestRun = { onTestRun(rule) },
                        onDelete = { onDelete(rule) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleCard(
    rule: AutomationRule,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTestRun: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val trigIcon = when (rule.triggerType) {
        AutomationTriggerType.BLUETOOTH_CONNECTED,
        AutomationTriggerType.BLUETOOTH_DISCONNECTED -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(true)
        AutomationTriggerType.USB_STORAGE_ATTACHED,
        AutomationTriggerType.USB_STORAGE_REMOVED -> AutoDeckKiaVehicleMediaGlyphs.usb()
        AutomationTriggerType.SCHEDULED_TIME -> AutoDeckKiaVehicleMediaGlyphs.clock()
        AutomationTriggerType.NETWORK_ONLINE -> AutoDeckKiaVehicleMediaGlyphs.wifi(true)
        AutomationTriggerType.POWER_CONNECTED,
        AutomationTriggerType.HEAD_UNIT_START -> AutoDeckKiaVehicleMediaGlyphs.car()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelElevated,
        border = BorderStroke(
            width = if (rule.isEnabled) 1.5.dp else 1.dp,
            color = if (rule.isEnabled) palette.accent.copy(alpha = 0.5f) else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("automation_rule_card_${rule.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (rule.isEnabled) palette.accentContainer else palette.panelMid,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = trigIcon,
                            contentDescription = null,
                            tint = if (rule.isEnabled) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (rule.isEnabled) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "WHEN ${rule.triggerSummary()} → ${rule.actionSummary()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = { playUiClick(); onToggleEnabled(it) },
                    modifier = Modifier.testTag("automation_rule_toggle_${rule.id}")
                )
            }

            if (rule.lastRunAtEpochMs != null) {
                Text(
                    text = "Last run ${SmartAutomationSchedulerMath.formatTimestamp(rule.lastRunAtEpochMs)} • " +
                        (if (rule.lastRunSuccess == false) "Error: " else "OK: ") +
                        rule.lastRunSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rule.lastRunSuccess == false) palette.warningAmber else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { playUiClick(); onTestRun() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("automation_rule_test_${rule.id}")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.play(), contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test Run")
                }
                TextButton(
                    onClick = { playUiClick(); onEdit() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("automation_rule_edit_${rule.id}")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                IconButton(
                    onClick = { playUiClick(); onDelete() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("automation_rule_delete_${rule.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = "Delete rule",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryListPane(
    history: List<AutomationHistoryEntry>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Execution Log (${history.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            if (history.isNotEmpty()) {
                TextButton(
                    onClick = { playUiClick(); onClearHistory() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("automation_clear_history_button")
                ) {
                    Text("Clear")
                }
            }
        }

        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("automation_empty_history_card"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No runs recorded yet. Tap Test Run on a rule or wait for a real trigger event.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("automation_history_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(history, key = { it.id }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated,
                        border = BorderStroke(
                            1.dp,
                            if (entry.succeeded) palette.borderSubtle else palette.warningAmber.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.ruleName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (entry.succeeded) "OK" else "ERROR",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (entry.succeeded) palette.accent else palette.warningAmber
                                )
                            }
                            Text(
                                text = "${entry.source} • ${SmartAutomationSchedulerMath.formatTimestamp(entry.timestampEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entry.succeeded) palette.textSecondary else palette.warningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnavailableTriggersPane(modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Column(
        modifier = modifier.testTag("automation_unavailable_triggers_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Unavailable Hardware Triggers",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
        Text(
            text = "These vehicle signals are not accessible via standard Android 10 head-unit APIs without dedicated CAN/OBD hardware, so AutoDeck does not pretend to support them:",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(SmartAutomationCatalog.unavailableTriggers, key = { it.title }) { info ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.warning(),
                            contentDescription = null,
                            tint = palette.warningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = info.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = info.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
