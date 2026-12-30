package com.example.ui.parking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.maps.MapsGpsStatus
import com.example.maps.MapsGpsTelemetry
import com.example.parking.ParkingMemoryMath
import com.example.parking.ParkingRecordSource
import com.example.parking.ParkingSpotRecord
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun SaveParkingSpotDialog(
    gpsTelemetry: MapsGpsTelemetry,
    preferManualNotesOnly: Boolean,
    onDismiss: () -> Unit,
    onSave: (ParkingSpotRecord) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val capturedAtMs = remember { System.currentTimeMillis() }
    val hasGpsCoords = !preferManualNotesOnly &&
        gpsTelemetry.hasLocationFix &&
        ParkingMemoryMath.areValidCoordinates(gpsTelemetry.latitude, gpsTelemetry.longitude)
    val recordSource = when {
        !hasGpsCoords -> ParkingRecordSource.MANUAL_NOTES
        gpsTelemetry.isLastKnownFallback || gpsTelemetry.status == MapsGpsStatus.SIGNAL_LOST ->
            ParkingRecordSource.GPS_LAST_KNOWN
        else -> ParkingRecordSource.GPS_FIX
    }

    var label by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var manualLat by remember { mutableStateOf("") }
    var manualLon by remember { mutableStateOf("") }
    var floorLevel by remember { mutableStateOf("") }
    var bayOrPillar by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val parsedManualCoords = if (preferManualNotesOnly) {
        ParkingMemoryMath.parseManualCoordinates(manualLat, manualLon)
    } else null
    val hasInvalidManualCoords = preferManualNotesOnly &&
        ParkingMemoryMath.hasPartialOrInvalidCoordinates(manualLat, manualLon)

    val canSave = !hasInvalidManualCoords && (
        hasGpsCoords ||
            parsedManualCoords != null ||
            address.isNotBlank() ||
            label.isNotBlank() ||
            floorLevel.isNotBlank() ||
            bayOrPillar.isNotBlank() ||
            notes.isNotBlank()
        )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.panelElevated,
        unfocusedContainerColor = palette.panelElevated,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.borderSubtle,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(
                    if (hasGpsCoords) R.string.parking_memory_save_dialog_title
                    else R.string.parking_memory_manual_dialog_title
                ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (recordSource == ParkingRecordSource.GPS_FIX) {
                                palette.statusGreen.copy(alpha = 0.14f)
                            } else {
                                palette.warningAmber.copy(alpha = 0.14f)
                            }
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (recordSource == ParkingRecordSource.GPS_FIX) {
                                    palette.statusGreen.copy(alpha = 0.45f)
                                } else {
                                    palette.warningAmber.copy(alpha = 0.45f)
                                }
                            ),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (hasGpsCoords) {
                            AutoDeckKiaNavGlyphs.locationPin(filled = true)
                        } else {
                            AutoDeckKiaNavGlyphs.info()
                        },
                        contentDescription = null,
                        tint = if (recordSource == ParkingRecordSource.GPS_FIX) {
                            palette.statusGreen
                        } else {
                            palette.warningAmber
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (recordSource) {
                                ParkingRecordSource.GPS_FIX -> stringResource(
                                    R.string.parking_memory_gps_capture_label,
                                    ParkingMemoryMath.formatCoordinatePair(
                                        gpsTelemetry.latitude!!,
                                        gpsTelemetry.longitude!!
                                    )
                                )
                                ParkingRecordSource.GPS_LAST_KNOWN -> stringResource(
                                    R.string.parking_memory_last_known_capture_label,
                                    ParkingMemoryMath.formatCoordinatePair(
                                        gpsTelemetry.latitude!!,
                                        gpsTelemetry.longitude!!
                                    )
                                )
                                ParkingRecordSource.MANUAL_NOTES -> stringResource(
                                    R.string.parking_memory_no_gps_manual_notice
                                )
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = buildString {
                                append(ParkingMemoryMath.formatDateTime(capturedAtMs))
                                if (hasGpsCoords && gpsTelemetry.accuracyMeters != null) {
                                    append(" • ±${gpsTelemetry.accuracyMeters.toInt()} m")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(80) },
                    label = { Text(stringResource(R.string.parking_memory_field_label)) },
                    placeholder = { Text(stringResource(R.string.parking_memory_field_label_hint)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_save_label_input")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(160) },
                    label = { Text(stringResource(R.string.parking_memory_field_address)) },
                    placeholder = { Text(stringResource(R.string.parking_memory_field_address_hint)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_save_address_input")
                )

                if (preferManualNotesOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualLat,
                            onValueChange = { manualLat = it.take(18) },
                            label = { Text(stringResource(R.string.parking_memory_field_manual_lat)) },
                            placeholder = { Text("28.6139") },
                            singleLine = true,
                            isError = hasInvalidManualCoords,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("parking_save_lat_input")
                        )
                        OutlinedTextField(
                            value = manualLon,
                            onValueChange = { manualLon = it.take(18) },
                            label = { Text(stringResource(R.string.parking_memory_field_manual_lon)) },
                            placeholder = { Text("77.2090") },
                            singleLine = true,
                            isError = hasInvalidManualCoords,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("parking_save_lon_input")
                        )
                    }
                    if (hasInvalidManualCoords) {
                        Text(
                            text = stringResource(R.string.parking_memory_invalid_coords_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.errorCoral
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = floorLevel,
                        onValueChange = { floorLevel = it.take(32) },
                        label = { Text(stringResource(R.string.parking_memory_field_floor)) },
                        placeholder = { Text("B2") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("parking_save_floor_input")
                    )
                    OutlinedTextField(
                        value = bayOrPillar,
                        onValueChange = { bayOrPillar = it.take(32) },
                        label = { Text(stringResource(R.string.parking_memory_field_bay)) },
                        placeholder = { Text("P-14") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("parking_save_bay_input")
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text(stringResource(R.string.parking_memory_field_notes)) },
                    placeholder = { Text(stringResource(R.string.parking_memory_field_notes_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_save_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    val finalLat = when {
                        hasGpsCoords -> gpsTelemetry.latitude
                        parsedManualCoords != null -> parsedManualCoords.first
                        else -> null
                    }
                    val finalLon = when {
                        hasGpsCoords -> gpsTelemetry.longitude
                        parsedManualCoords != null -> parsedManualCoords.second
                        else -> null
                    }
                    onSave(
                        ParkingSpotRecord(
                            label = label.trim(),
                            address = address.trim(),
                            floorLevel = floorLevel.trim(),
                            bayOrPillar = bayOrPillar.trim(),
                            notes = notes.trim(),
                            savedAtEpochMs = capturedAtMs,
                            source = recordSource,
                            latitude = finalLat,
                            longitude = finalLon,
                            accuracyMeters = if (hasGpsCoords) gpsTelemetry.accuracyMeters else null,
                            altitudeMeters = if (hasGpsCoords) gpsTelemetry.altitudeMeters else null
                        )
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_save_confirm_button")
            ) {
                Text(stringResource(R.string.parking_memory_save_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
fun EditParkingNotesDialog(
    record: ParkingSpotRecord,
    gpsTelemetry: MapsGpsTelemetry? = null,
    onDismiss: () -> Unit,
    onSave: (ParkingSpotRecord) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var label by remember(record.id) { mutableStateOf(record.label) }
    var address by remember(record.id) { mutableStateOf(record.address) }
    var floorLevel by remember(record.id) { mutableStateOf(record.floorLevel) }
    var bayOrPillar by remember(record.id) { mutableStateOf(record.bayOrPillar) }
    var notes by remember(record.id) { mutableStateOf(record.notes) }
    var refreshGpsOnSave by remember(record.id) { mutableStateOf(false) }

    val canRefreshFromGps = gpsTelemetry != null &&
        gpsTelemetry.hasLocationFix &&
        ParkingMemoryMath.areValidCoordinates(gpsTelemetry.latitude, gpsTelemetry.longitude)

    val canSave = record.hasValidCoordinates ||
        (refreshGpsOnSave && canRefreshFromGps) ||
        address.isNotBlank() ||
        label.isNotBlank() ||
        floorLevel.isNotBlank() ||
        bayOrPillar.isNotBlank() ||
        notes.isNotBlank()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.panelElevated,
        unfocusedContainerColor = palette.panelElevated,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.borderSubtle,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.parking_memory_edit_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(80) },
                    label = { Text(stringResource(R.string.parking_memory_field_label)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_edit_label_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(160) },
                    label = { Text(stringResource(R.string.parking_memory_field_address)) },
                    placeholder = { Text(stringResource(R.string.parking_memory_field_address_hint)) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_edit_address_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = floorLevel,
                        onValueChange = { floorLevel = it.take(32) },
                        label = { Text(stringResource(R.string.parking_memory_field_floor)) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("parking_edit_floor_input")
                    )
                    OutlinedTextField(
                        value = bayOrPillar,
                        onValueChange = { bayOrPillar = it.take(32) },
                        label = { Text(stringResource(R.string.parking_memory_field_bay)) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("parking_edit_bay_input")
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text(stringResource(R.string.parking_memory_field_notes)) },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parking_edit_notes_input")
                )
                if (canRefreshFromGps && gpsTelemetry != null) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            refreshGpsOnSave = !refreshGpsOnSave
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("parking_edit_update_gps_button")
                    ) {
                        Text(
                            text = if (refreshGpsOnSave) {
                                "✓ Will update location to current GPS"
                            } else {
                                "Update coordinates to current GPS"
                            },
                            color = if (refreshGpsOnSave) palette.statusGreen else palette.accent
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    val useNewGps = refreshGpsOnSave && canRefreshFromGps && gpsTelemetry != null
                    val nextSource = if (useNewGps) {
                        if (gpsTelemetry!!.isLastKnownFallback || gpsTelemetry.status == MapsGpsStatus.SIGNAL_LOST) {
                            ParkingRecordSource.GPS_LAST_KNOWN
                        } else {
                            ParkingRecordSource.GPS_FIX
                        }
                    } else record.source
                    onSave(
                        record.copy(
                            label = label.trim(),
                            address = address.trim(),
                            floorLevel = floorLevel.trim(),
                            bayOrPillar = bayOrPillar.trim(),
                            notes = notes.trim(),
                            savedAtEpochMs = if (useNewGps) System.currentTimeMillis() else record.savedAtEpochMs,
                            source = nextSource,
                            latitude = if (useNewGps) gpsTelemetry!!.latitude else record.latitude,
                            longitude = if (useNewGps) gpsTelemetry!!.longitude else record.longitude,
                            accuracyMeters = if (useNewGps) gpsTelemetry!!.accuracyMeters else record.accuracyMeters,
                            altitudeMeters = if (useNewGps) gpsTelemetry!!.altitudeMeters else record.altitudeMeters
                        )
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_edit_save_button")
            ) {
                Text(stringResource(R.string.parking_memory_save_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
fun ConfirmDeleteParkingDialog(
    record: ParkingSpotRecord,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.parking_memory_delete_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.parking_memory_delete_body,
                    record.displayTitle,
                    ParkingMemoryMath.formatDateTime(record.savedAtEpochMs)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_confirm_delete_button")
            ) {
                Text(stringResource(R.string.parking_memory_delete_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
fun ConfirmClearParkingHistoryDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.parking_memory_clear_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = stringResource(R.string.parking_memory_clear_body, count),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_confirm_clear_button")
            ) {
                Text(stringResource(R.string.parking_memory_clear_all_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}
