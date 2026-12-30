package com.example.ui.vehiclecare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleDateHelper
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.onboarding.OnboardingDateField
import com.example.ui.onboarding.OnboardingTextField
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDateUpdateDialog(
    document: TrackedVehicleDocument,
    onDismiss: () -> Unit,
    onConfirmDate: (String) -> Unit
) {
    val initialMillis = remember(document.expiryDate) {
        VehicleDateHelper.parseToUtcMillis(document.expiryDate)
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        onConfirmDate(VehicleDateHelper.formatUtcMillis(millis))
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(text = stringResource(R.string.onboarding_date_picker_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomDocumentDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var docName by remember { mutableStateOf("") }
    var docExpiry by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.vehicle_care_add_doc_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleProfile.SUGGESTED_DOCUMENT_NAMES.forEach { preset ->
                        val selected = docName.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                docName = preset
                            },
                            label = { Text(text = preset, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                OnboardingTextField(
                    value = docName,
                    onValueChange = { docName = it.take(48) },
                    label = stringResource(R.string.onboarding_custom_doc_name_label),
                    placeholder = stringResource(R.string.onboarding_custom_doc_name_hint),
                    testTag = "vehicle_care_dialog_doc_name"
                )
                OnboardingDateField(
                    value = docExpiry,
                    onValueChange = { docExpiry = it },
                    label = stringResource(R.string.onboarding_custom_doc_expiry_label),
                    showExpiryBadge = true,
                    testTag = "vehicle_care_dialog_doc_expiry"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    if (docName.isNotBlank() || docExpiry.isNotBlank()) {
                        onAdd(docName.trim(), docExpiry.trim())
                    }
                },
                enabled = docName.isNotBlank() || docExpiry.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vehicle_care_dialog_save_button")
            ) {
                Text(text = stringResource(R.string.onboarding_date_picker_confirm))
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
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
fun EditOdometerDialog(
    initialKm: Int,
    onDismiss: () -> Unit,
    onConfirmKm: (Int) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var text by remember(initialKm) { mutableStateOf(initialKm.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.vehicle_care_odometer_dialog_title)) },
        text = {
            OnboardingTextField(
                value = text,
                onValueChange = { input -> text = input.filter { it.isDigit() }.take(7) },
                label = stringResource(R.string.vehicle_care_odometer_input_label),
                placeholder = "28450",
                testTag = "vehicle_care_dialog_odometer_input"
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    val km = text.toIntOrNull()
                    if (km != null) {
                        onConfirmKm(km)
                    }
                },
                enabled = text.toIntOrNull() != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vehicle_care_dialog_odometer_save")
            ) {
                Text(text = stringResource(R.string.vehicle_care_save_cta))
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
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMaintenanceDialog(
    currentOdometerKm: Int,
    initialEntryType: VehicleMaintenanceEntryType = VehicleMaintenanceEntryType.SERVICE,
    initialTitle: String = "",
    editingRecord: com.example.data.VehicleMaintenanceRecord? = null,
    onDismiss: () -> Unit,
    onAdd: (title: String, serviceDate: String, odometerKm: Int, nextDueKm: Int, notes: String) -> Unit = { _, _, _, _, _ -> },
    onAddDetailed: ((title: String, serviceDate: String, odometerKm: Int, nextDueKm: Int, notes: String, entryType: VehicleMaintenanceEntryType, serviceCenter: String, costAmount: String) -> Unit)? = null,
    onSaveRecord: ((com.example.data.VehicleMaintenanceRecord) -> Unit)? = null,
    onImportInvoiceAttachment: suspend (android.net.Uri) -> com.example.data.DocumentAttachmentImportResult = {
        com.example.data.DocumentAttachmentImportResult.Error("Attachment storage unavailable")
    }
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var entryType by remember(initialEntryType, editingRecord) {
        mutableStateOf(editingRecord?.entryType ?: initialEntryType)
    }
    var title by remember(initialTitle, editingRecord) {
        mutableStateOf(editingRecord?.title ?: initialTitle)
    }
    var serviceDate by remember(editingRecord) { mutableStateOf(editingRecord?.serviceDate.orEmpty()) }
    var odometerText by remember(editingRecord) {
        mutableStateOf((editingRecord?.odometerKm?.takeIf { it > 0 } ?: currentOdometerKm).toString())
    }
    var nextDueText by remember(editingRecord) {
        mutableStateOf((editingRecord?.nextDueKm?.takeIf { it > 0 } ?: (currentOdometerKm + 10_000)).toString())
    }
    var serviceCenter by remember(editingRecord) { mutableStateOf(editingRecord?.serviceCenter.orEmpty()) }
    var costAmount by remember(editingRecord) { mutableStateOf(editingRecord?.costAmount.orEmpty()) }
    var partsSummary by remember(editingRecord) { mutableStateOf(editingRecord?.partsSummary.orEmpty()) }
    var workPerformed by remember(editingRecord) { mutableStateOf(editingRecord?.workPerformed.orEmpty()) }
    var invoiceName by remember(editingRecord) { mutableStateOf(editingRecord?.invoiceAttachmentName.orEmpty()) }
    var invoicePath by remember(editingRecord) { mutableStateOf(editingRecord?.invoiceAttachmentLocalPath.orEmpty()) }
    var invoiceError by remember { mutableStateOf<String?>(null) }
    var notes by remember(editingRecord) { mutableStateOf(editingRecord?.notes.orEmpty()) }

    val invoicePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                when (val res = onImportInvoiceAttachment(uri)) {
                    is com.example.data.DocumentAttachmentImportResult.Success -> {
                        invoiceName = res.displayName
                        invoicePath = res.localPath
                        invoiceError = null
                    }
                    is com.example.data.DocumentAttachmentImportResult.Error -> {
                        invoiceError = res.message
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.vehicle_care_add_maintenance_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleMaintenanceEntryType.entries.forEach { type ->
                        FilterChip(
                            selected = entryType == type,
                            onClick = {
                                playUiClick()
                                entryType = type
                            },
                            label = { Text(text = type.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vehicle_care_dialog_maint_type_${type.key}")
                        )
                    }
                }
                OnboardingTextField(
                    value = title,
                    onValueChange = { title = it.take(64) },
                    label = stringResource(R.string.vehicle_care_maint_title_label),
                    placeholder = stringResource(R.string.vehicle_care_maint_title_hint),
                    testTag = "vehicle_care_dialog_maint_title"
                )
                OnboardingDateField(
                    value = serviceDate,
                    onValueChange = { serviceDate = it },
                    label = stringResource(R.string.vehicle_care_maint_date_label),
                    showExpiryBadge = false,
                    testTag = "vehicle_care_dialog_maint_date"
                )
                OnboardingTextField(
                    value = odometerText,
                    onValueChange = { s -> odometerText = s.filter { it.isDigit() }.take(7) },
                    label = stringResource(R.string.vehicle_care_maint_odo_label),
                    placeholder = "28450",
                    testTag = "vehicle_care_dialog_maint_odo"
                )
                OnboardingTextField(
                    value = nextDueText,
                    onValueChange = { s -> nextDueText = s.filter { it.isDigit() }.take(7) },
                    label = stringResource(R.string.vehicle_care_maint_next_km_label),
                    placeholder = "38450",
                    testTag = "vehicle_care_dialog_maint_next"
                )
                OnboardingTextField(
                    value = serviceCenter,
                    onValueChange = { serviceCenter = it.take(64) },
                    label = stringResource(R.string.maint_center_label),
                    placeholder = stringResource(R.string.maint_center_hint),
                    testTag = "vehicle_care_dialog_maint_center"
                )
                OnboardingTextField(
                    value = costAmount,
                    onValueChange = { costAmount = it.take(24) },
                    label = stringResource(R.string.maint_cost_label),
                    placeholder = stringResource(R.string.maint_cost_hint),
                    testTag = "vehicle_care_dialog_maint_cost"
                )
                OnboardingTextField(
                    value = partsSummary,
                    onValueChange = { partsSummary = it.take(180) },
                    label = "Parts replaced (optional)",
                    placeholder = "Oil filter, air filter, brake pads",
                    testTag = "vehicle_care_dialog_maint_parts"
                )
                OnboardingTextField(
                    value = workPerformed,
                    onValueChange = { workPerformed = it.take(240) },
                    label = "Work performed (optional)",
                    placeholder = "Periodic oil change & inspection",
                    testTag = "vehicle_care_dialog_maint_work"
                )
                OnboardingTextField(
                    value = notes,
                    onValueChange = { notes = it.take(160) },
                    label = stringResource(R.string.vehicle_care_maint_notes_label),
                    placeholder = "Oil, filters & brake pad inspection",
                    testTag = "vehicle_care_dialog_maint_notes"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            invoicePicker.launch(arrayOf("application/pdf", "image/*"))
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vehicle_care_dialog_maint_invoice_btn")
                    ) {
                        Text(if (invoiceName.isBlank()) "Attach Invoice" else "Replace Invoice")
                    }
                    if (invoiceName.isNotBlank()) {
                        Text(
                            text = invoiceName,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                invoiceError?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = palette.errorCoral)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    if (title.isNotBlank()) {
                        val odo = odometerText.toIntOrNull() ?: currentOdometerKm
                        val next = nextDueText.toIntOrNull() ?: 0
                        if (onSaveRecord != null) {
                            onSaveRecord(
                                com.example.data.VehicleMaintenanceRecord(
                                    id = editingRecord?.id ?: java.util.UUID.randomUUID().toString(),
                                    title = title.trim(),
                                    serviceDate = serviceDate.trim(),
                                    odometerKm = odo,
                                    nextDueKm = next,
                                    notes = notes.trim(),
                                    isCompleted = editingRecord?.isCompleted ?: true,
                                    entryType = entryType,
                                    serviceCenter = serviceCenter.trim(),
                                    costAmount = costAmount.trim(),
                                    partsSummary = partsSummary.trim(),
                                    workPerformed = workPerformed.trim(),
                                    invoiceAttachmentName = invoiceName.trim(),
                                    invoiceAttachmentLocalPath = invoicePath.trim()
                                )
                            )
                        } else if (onAddDetailed != null) {
                            onAddDetailed(
                                title.trim(),
                                serviceDate.trim(),
                                odo,
                                next,
                                notes.trim(),
                                entryType,
                                serviceCenter.trim(),
                                costAmount.trim()
                            )
                        } else {
                            onAdd(title.trim(), serviceDate.trim(), odo, next, notes.trim())
                        }
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vehicle_care_dialog_maint_save")
            ) {
                Text(text = stringResource(R.string.vehicle_care_save_cta))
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
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
fun ServiceDatesDialog(
    initialLastServiceDate: String,
    initialNextServiceDate: String,
    onDismiss: () -> Unit,
    onSave: (lastServiceDate: String, nextServiceDate: String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var lastDate by remember(initialLastServiceDate) { mutableStateOf(initialLastServiceDate) }
    var nextDate by remember(initialNextServiceDate) { mutableStateOf(initialNextServiceDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.maint_service_dates_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OnboardingDateField(
                    value = lastDate,
                    onValueChange = { lastDate = it },
                    label = stringResource(R.string.maint_last_service_date_label),
                    showExpiryBadge = false,
                    testTag = "maint_dialog_last_service_input"
                )
                OnboardingDateField(
                    value = nextDate,
                    onValueChange = { nextDate = it },
                    label = stringResource(R.string.maint_next_service_date_label),
                    showExpiryBadge = true,
                    testTag = "maint_dialog_next_service_input"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onSave(lastDate.trim(), nextDate.trim())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("maint_dialog_service_dates_save")
            ) {
                Text(text = stringResource(R.string.vehicle_care_save_cta))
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
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
fun MaintenanceNotesDialog(
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var notes by remember(initialNotes) { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.maint_notes_dialog_title)) },
        text = {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text(text = stringResource(R.string.maint_notes_label)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.maint_notes_hint),
                        color = palette.textSecondary.copy(alpha = 0.65f)
                    )
                },
                minLines = 3,
                maxLines = 6,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.panelElevated.copy(alpha = 0.62f),
                    unfocusedContainerColor = palette.panelElevated.copy(alpha = 0.42f),
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maint_dialog_notes_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onSave(notes.trim())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("maint_dialog_notes_save")
            ) {
                Text(text = stringResource(R.string.vehicle_care_save_cta))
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
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddReminderDialog(
    initialCategory: String = "Service",
    initialTitle: String = "",
    onDismiss: () -> Unit,
    onAdd: (title: String, dueDate: String, category: String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val categories = remember { listOf("Service", "Oil Change", "Battery", "Tyres", "Compliance", "Wash") }
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var dueDate by remember { mutableStateOf("") }
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = { Text(text = stringResource(R.string.vehicle_care_add_reminder_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                playUiClick()
                                category = cat
                            },
                            label = { Text(text = cat, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                OnboardingTextField(
                    value = title,
                    onValueChange = { title = it.take(64) },
                    label = stringResource(R.string.vehicle_care_rem_title_label),
                    placeholder = stringResource(R.string.vehicle_care_rem_title_hint),
                    testTag = "vehicle_care_dialog_rem_title"
                )
                OnboardingTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it.take(24) },
                    label = stringResource(R.string.vehicle_care_rem_due_label),
                    placeholder = stringResource(R.string.vehicle_care_rem_due_hint),
                    testTag = "vehicle_care_dialog_rem_due"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    if (title.isNotBlank()) {
                        onAdd(title.trim(), dueDate.trim(), category)
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("vehicle_care_dialog_rem_save")
            ) {
                Text(text = stringResource(R.string.vehicle_care_save_cta))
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
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}
