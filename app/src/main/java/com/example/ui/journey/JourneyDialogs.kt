package com.example.ui.journey

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.journey.JourneyEntry
import com.example.journey.JourneyJournalMath
import com.example.journey.JourneySource
import com.example.system.LocalUiSoundFeedback
import com.example.trip.TripComputerMath
import com.example.trip.TripTelemetryState
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun ManualJourneyDialog(
    onSave: (JourneyEntry) -> Unit,
    onDismiss: () -> Unit,
    initialTimestampMs: Long = System.currentTimeMillis()
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var title by remember { mutableStateOf("") }
    var startLabel by remember { mutableStateOf("") }
    var endLabel by remember { mutableStateOf("") }
    var distanceInput by remember { mutableStateOf("") }
    var durationMinutesInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedDateMs by remember { mutableLongStateOf(initialTimestampMs) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("manual_journey_dialog"),
        title = {
            Text(
                text = "Add Manual Journey",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Use when GPS is unavailable or off. Manual entries are saved without fake route coordinates.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Journey title (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_journey_title_input")
                )

                // Date quick selector (step by day offline without external picker)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                playUiClick()
                                selectedDateMs -= 86_400_000L
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("-1d") }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Date",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = JourneyJournalMath.formatDate(selectedDateMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                        TextButton(
                            onClick = {
                                playUiClick()
                                val next = selectedDateMs + 86_400_000L
                                if (next <= System.currentTimeMillis() + 60_000L) {
                                    selectedDateMs = next
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("+1d") }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = distanceInput,
                        onValueChange = { value ->
                            distanceInput = value.filter { it.isDigit() || it == '.' }
                            validationError = null
                        },
                        label = { Text("Distance (km)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_journey_distance_input")
                    )
                    OutlinedTextField(
                        value = durationMinutesInput,
                        onValueChange = { value ->
                            durationMinutesInput = value.filter { it.isDigit() }
                            validationError = null
                        },
                        label = { Text("Duration (min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_journey_duration_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startLabel,
                        onValueChange = { startLabel = it },
                        label = { Text("From") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_journey_start_input")
                    )
                    OutlinedTextField(
                        value = endLabel,
                        onValueChange = { endLabel = it },
                        label = { Text("To") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_journey_end_input")
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_journey_notes_input")
                )

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warningAmber,
                        modifier = Modifier.testTag("manual_journey_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    val distKm = distanceInput.toDoubleOrNull() ?: 0.0
                    val durMin = durationMinutesInput.toLongOrNull() ?: 0L
                    if (distKm <= 0.0 && durMin <= 0L) {
                        validationError = "Enter a distance or duration greater than zero."
                        return@Button
                    }
                    val durationMs = durMin * 60_000L
                    val entryTitle = title.trim().ifBlank {
                        when {
                            startLabel.isNotBlank() && endLabel.isNotBlank() -> "${startLabel.trim()} → ${endLabel.trim()}"
                            else -> JourneyJournalMath.defaultTitleForTimestamp(selectedDateMs)
                        }
                    }
                    val entry = JourneyEntry(
                        title = entryTitle,
                        dateEpochMs = selectedDateMs,
                        durationMs = durationMs,
                        distanceKm = distKm.coerceAtLeast(0.0),
                        averageSpeedKmh = JourneyJournalMath.computeAverageSpeedKmh(distKm, durationMs),
                        maxSpeedKmh = null,
                        source = JourneySource.MANUAL_ENTRY,
                        startLabel = startLabel.trim(),
                        endLabel = endLabel.trim(),
                        notes = notes.trim(),
                        routePoints = emptyList(),
                        elevationGainMeters = null
                    )
                    onSave(entry)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("manual_journey_save_button")
            ) {
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SaveGpsJourneyDialog(
    telemetry: TripTelemetryState,
    onSave: (JourneyEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val defaultTimestamp = telemetry.startedAtEpochMs
        ?: telemetry.routePoints.firstOrNull()?.timestampEpochMs
        ?: System.currentTimeMillis()
    var title by remember { mutableStateOf("") }
    var startLabel by remember { mutableStateOf("") }
    var endLabel by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("save_gps_journey_dialog"),
        title = {
            Text(
                text = "Save Recorded Journey",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Distance", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(
                                JourneyJournalMath.formatDistanceKm(telemetry.distanceKm.toDouble()),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                        Column {
                            Text("Duration", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(
                                TripComputerMath.formatDurationHms(telemetry.elapsedMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                        Column {
                            Text("GPS Pts", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(
                                "${telemetry.routePoints.size}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (optional)") },
                    placeholder = { Text(JourneyJournalMath.defaultTitleForTimestamp(defaultTimestamp)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_gps_title_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startLabel,
                        onValueChange = { startLabel = it },
                        label = { Text("From") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endLabel,
                        onValueChange = { endLabel = it },
                        label = { Text("To") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    val entry = JourneyJournalMath.createFromTripTelemetry(
                        telemetry = telemetry,
                        title = title,
                        startLabel = startLabel,
                        endLabel = endLabel,
                        notes = notes
                    )
                    if (entry != null) {
                        onSave(entry)
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_gps_confirm_button")
            ) {
                Text("Save Journey")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ConfirmJourneyDeleteDialog(
    journeyTitle: String,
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
        modifier = Modifier.testTag("journey_delete_confirm_dialog"),
        title = { Text("Delete Journey?") },
        text = { Text("Remove \"$journeyTitle\" from your local Journey Journal? This cannot be undone.") },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onConfirm() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("journey_delete_confirm_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("journey_delete_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ConfirmClearHistoryDialog(
    entryCount: Int,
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
        modifier = Modifier.testTag("journey_clear_confirm_dialog"),
        title = { Text("Clear All Journey History?") },
        text = {
            Text("Delete all $entryCount saved journey${if (entryCount == 1) "" else "s"} from local storage? This cannot be undone.")
        },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onConfirm() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("journey_clear_confirm_button")
            ) {
                Text("Clear History")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("journey_clear_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}
