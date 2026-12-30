package com.example.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.reminders.DrivingReminderCategory
import com.example.reminders.DrivingReminderCentreConfig
import com.example.reminders.DrivingReminderItem
import com.example.reminders.DrivingReminderPriority
import com.example.reminders.DrivingReminderScheduleType
import com.example.reminders.DrivingReminderSchedulerMath
import com.example.ui.theme.LocalAutoDeckTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrivingReminderEditorDialog(
    existing: DrivingReminderItem?,
    onDismiss: () -> Unit,
    onSave: (DrivingReminderItem) -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: DrivingReminderCategory.SAFETY_CHECK) }
    var scheduleType by remember(existing) { mutableStateOf(existing?.scheduleType ?: DrivingReminderScheduleType.MANUAL) }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: DrivingReminderPriority.NORMAL) }
    var intervalMinutes by remember(existing) { mutableIntStateOf(existing?.intervalMinutes ?: 120) }
    var dateIso by remember(existing) {
        mutableStateOf(existing?.scheduledDateIso?.ifBlank { LocalDate.now().toString() } ?: LocalDate.now().toString())
    }
    var hourText by remember(existing) { mutableStateOf((existing?.hour ?: 8).toString().padStart(2, '0')) }
    var minuteText by remember(existing) { mutableStateOf((existing?.minute ?: 0).toString().padStart(2, '0')) }
    var dayOfWeek by remember(existing) { mutableIntStateOf(existing?.dayOfWeek ?: DayOfWeek.SUNDAY.value) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.borderSubtle,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.accentSoft,
        unfocusedLabelColor = palette.textSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = if (existing == null) "Add Driving Reminder" else "Edit Driving Reminder",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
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
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., Check Tyre Pressure") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driving_editor_title_input")
                )

                Text("Category", style = MaterialTheme.typography.labelLarge, color = palette.accentSoft)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DrivingReminderCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Text("Schedule Type", style = MaterialTheme.typography.labelLarge, color = palette.accentSoft)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DrivingReminderScheduleType.entries.forEach { type ->
                        FilterChip(
                            selected = scheduleType == type,
                            onClick = {
                                scheduleType = type
                                errorText = null
                            },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("driving_editor_schedule_${type.key}")
                        )
                    }
                }

                when (scheduleType) {
                    DrivingReminderScheduleType.BREAK_INTERVAL -> {
                        Text("Interval", style = MaterialTheme.typography.labelLarge, color = palette.accentSoft)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DrivingReminderCentreConfig.BREAK_INTERVAL_PRESETS_MIN.forEach { min ->
                                FilterChip(
                                    selected = intervalMinutes == min,
                                    onClick = { intervalMinutes = min },
                                    label = { Text(DrivingReminderSchedulerMath.formatIntervalMinutes(min)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    DrivingReminderScheduleType.ONE_TIME_DATE -> {
                        OutlinedTextField(
                            value = dateIso,
                            onValueChange = {
                                dateIso = it
                                errorText = null
                            },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driving_editor_date_input")
                        )
                    }

                    DrivingReminderScheduleType.WEEKLY_TIME -> {
                        Text("Day of Week", style = MaterialTheme.typography.labelLarge, color = palette.accentSoft)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DayOfWeek.entries.forEach { dow ->
                                FilterChip(
                                    selected = dayOfWeek == dow.value,
                                    onClick = { dayOfWeek = dow.value },
                                    label = { Text(dow.name.take(3)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }

                    DrivingReminderScheduleType.MANUAL,
                    DrivingReminderScheduleType.DAILY_TIME -> Unit
                }

                if (scheduleType == DrivingReminderScheduleType.ONE_TIME_DATE ||
                    scheduleType == DrivingReminderScheduleType.DAILY_TIME ||
                    scheduleType == DrivingReminderScheduleType.WEEKLY_TIME
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { if (it.length <= 2) hourText = it.filter(Char::isDigit) },
                            label = { Text("Hour (0-23)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { if (it.length <= 2) minuteText = it.filter(Char::isDigit) },
                            label = { Text("Minute (0-59)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelLarge, color = palette.accentSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrivingReminderPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    colors = textFieldColors,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.errorCoral
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) {
                        errorText = "Please enter a reminder title."
                        return@Button
                    }
                    if (scheduleType == DrivingReminderScheduleType.ONE_TIME_DATE &&
                        runCatching { LocalDate.parse(dateIso.trim()) }.isFailure
                    ) {
                        errorText = "Enter a valid date in YYYY-MM-DD format."
                        return@Button
                    }
                    val parsedHour = (hourText.toIntOrNull() ?: 8).coerceIn(0, 23)
                    val parsedMinute = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    onSave(
                        DrivingReminderItem(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            title = trimmedTitle,
                            notes = notes.trim(),
                            category = category,
                            scheduleType = scheduleType,
                            enabled = existing?.enabled ?: true,
                            priority = priority,
                            intervalMinutes = intervalMinutes,
                            scheduledDateIso = if (scheduleType == DrivingReminderScheduleType.ONE_TIME_DATE) {
                                dateIso.trim()
                            } else "",
                            hour = parsedHour,
                            minute = parsedMinute,
                            dayOfWeek = dayOfWeek,
                            lastCompletedEpochMs = existing?.lastCompletedEpochMs ?: 0L,
                            lastTriggeredEpochMs = existing?.lastTriggeredEpochMs ?: 0L,
                            snoozedUntilEpochMs = existing?.snoozedUntilEpochMs ?: 0L,
                            isPreset = existing?.isPreset ?: false
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driving_editor_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
