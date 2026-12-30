package com.example.ui.automation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationActionType
import com.example.automation.AutomationRule
import com.example.automation.AutomationScreenTarget
import com.example.automation.AutomationTriggerType
import com.example.drivemode.DrivingModeId
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale
import java.util.UUID

@Composable
internal fun AutomationRuleEditorDialog(
    initialRule: AutomationRule?,
    onSave: (AutomationRule) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var name by remember { mutableStateOf(initialRule?.name ?: "") }
    var isEnabled by remember { mutableStateOf(initialRule?.isEnabled ?: true) }
    var triggerType by remember { mutableStateOf(initialRule?.triggerType ?: AutomationTriggerType.HEAD_UNIT_START) }
    var scheduledHour by remember { mutableStateOf(initialRule?.scheduledHour ?: 19) }
    var scheduledMinute by remember { mutableStateOf(initialRule?.scheduledMinute ?: 0) }
    var actionType by remember { mutableStateOf(initialRule?.actionType ?: AutomationActionType.OPEN_SCREEN) }
    var actionParam by remember {
        mutableStateOf(
            initialRule?.actionParam?.takeIf { it.isNotBlank() }
                ?: defaultParamFor(initialRule?.actionType ?: AutomationActionType.OPEN_SCREEN)
        )
    }
    var actionMessage by remember { mutableStateOf(initialRule?.actionMessage ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickThemes = remember {
        listOf(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeId.WHITE_MODE,
            AutoDeckThemeId.GRAPHITE_BLACK,
            AutoDeckThemeId.MIDNIGHT_BLUE,
            AutoDeckThemeId.BEIGE
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("automation_rule_editor_dialog"),
        title = {
            Text(
                text = if (initialRule == null) "New Automation Rule" else "Edit Automation Rule",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(48); errorText = null },
                    label = { Text("Rule name") },
                    placeholder = { Text("e.g. Night Theme at 19:00") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_rule_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rule Enabled", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { isEnabled = it },
                        modifier = Modifier.testTag("automation_rule_enabled_switch")
                    )
                }

                Text("WHEN (Trigger)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.accent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AutomationTriggerType.entries.forEach { trig ->
                        FilterChip(
                            selected = triggerType == trig,
                            onClick = { playUiClick(); triggerType = trig },
                            label = { Text(trig.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("automation_trigger_${trig.key}")
                        )
                    }
                }
                Text(
                    text = triggerType.caveat ?: triggerType.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (triggerType.caveat != null) palette.warningAmber else palette.textSecondary
                )

                if (triggerType == AutomationTriggerType.SCHEDULED_TIME) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "Scheduled Time: %02d:%02d", scheduledHour, scheduledMinute),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text("Hour ($scheduledHour)", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = scheduledHour.toFloat(),
                                onValueChange = { scheduledHour = it.toInt().coerceIn(0, 23) },
                                valueRange = 0f..23f,
                                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                            )
                            Text("Minute (${String.format(Locale.US, "%02d", scheduledMinute)})", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = scheduledMinute.toFloat(),
                                onValueChange = { scheduledMinute = it.toInt().coerceIn(0, 59) },
                                valueRange = 0f..59f,
                                colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                            )
                        }
                    }
                }

                Text("THEN (Action)", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.accent)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AutomationActionType.entries.forEach { act ->
                        FilterChip(
                            selected = actionType == act,
                            onClick = {
                                playUiClick()
                                actionType = act
                                actionParam = defaultParamFor(act)
                            },
                            label = { Text(act.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("automation_action_${act.key}")
                        )
                    }
                }

                when (actionType) {
                    AutomationActionType.OPEN_SCREEN -> {
                        Text("Destination Screen", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AutomationScreenTarget.entries.forEach { target ->
                                FilterChip(
                                    selected = actionParam == target.key,
                                    onClick = { playUiClick(); actionParam = target.key },
                                    label = { Text(target.label, maxLines = 1) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                    AutomationActionType.APPLY_THEME -> {
                        Text("Theme", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickThemes.forEach { themeId ->
                                FilterChip(
                                    selected = actionParam == themeId.key,
                                    onClick = { playUiClick(); actionParam = themeId.key },
                                    label = { Text(themeId.displayName, maxLines = 1) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                    AutomationActionType.APPLY_DRIVING_MODE -> {
                        Text("Driving Mode", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DrivingModeId.entries.forEach { mode ->
                                FilterChip(
                                    selected = actionParam == mode.key,
                                    onClick = { playUiClick(); actionParam = mode.key },
                                    label = { Text(mode.title, maxLines = 1) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                    AutomationActionType.SET_BRIGHTNESS -> {
                        val pct = actionParam.toIntOrNull()?.coerceIn(10, 100) ?: 70
                        Text("Target Brightness: $pct%", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                        Slider(
                            value = pct.toFloat(),
                            onValueChange = { actionParam = it.toInt().coerceIn(10, 100).toString() },
                            valueRange = 10f..100f,
                            colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                        )
                    }
                    AutomationActionType.SHOW_NOTICE -> {
                        OutlinedTextField(
                            value = actionMessage,
                            onValueChange = { actionMessage = it.take(120) },
                            label = { Text("Notice message") },
                            placeholder = { Text("e.g. Check tyre pressure before highway trip") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    AutomationActionType.REFRESH_USB_MEDIA,
                    AutomationActionType.SHOW_CONNECTIVITY_STATUS -> {
                        Text(actionType.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }

                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("automation_rule_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) {
                        errorText = "Please enter a name for this rule."
                        return@Button
                    }
                    playUiClick()
                    onSave(
                        AutomationRule(
                            id = initialRule?.id ?: UUID.randomUUID().toString(),
                            name = trimmedName,
                            isEnabled = isEnabled,
                            triggerType = triggerType,
                            scheduledHour = scheduledHour,
                            scheduledMinute = scheduledMinute,
                            actionType = actionType,
                            actionParam = actionParam,
                            actionMessage = actionMessage,
                            lastRunAtEpochMs = initialRule?.lastRunAtEpochMs,
                            lastRunSuccess = initialRule?.lastRunSuccess,
                            lastRunSummary = initialRule?.lastRunSummary ?: "",
                            runCount = initialRule?.runCount ?: 0
                        ).sanitized()
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("automation_rule_save_button")
            ) { Text("Save Rule") }
        },
        dismissButton = {
            TextButton(
                onClick = { playUiClick(); onDismiss() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("Cancel") }
        }
    )
}

@Composable
internal fun AutomationConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    testTag: String,
    confirmTestTag: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag(testTag),
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onConfirm() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(confirmTestTag)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { playUiClick(); onDismiss() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}

private fun defaultParamFor(actionType: AutomationActionType): String = when (actionType) {
    AutomationActionType.OPEN_SCREEN -> AutomationScreenTarget.DASHBOARD.key
    AutomationActionType.APPLY_THEME -> AutoDeckThemeId.OBSIDIAN_COBALT.key
    AutomationActionType.APPLY_DRIVING_MODE -> DrivingModeId.NORMAL.key
    AutomationActionType.SET_BRIGHTNESS -> "70"
    AutomationActionType.REFRESH_USB_MEDIA,
    AutomationActionType.SHOW_CONNECTIVITY_STATUS,
    AutomationActionType.SHOW_NOTICE -> ""
}
