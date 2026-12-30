package com.example.ui.vehiclecare

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CoreDocumentKind
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.DigitalGloveboxHelper
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentFileAvailability
import com.example.data.DocumentRenewalSubmission
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDateHelper
import com.example.data.VehicleDocumentAttachmentStore
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.onboarding.OnboardingDateField
import com.example.ui.onboarding.OnboardingTextField
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DocumentRenewalDialog(
    document: TrackedVehicleDocument,
    onImportAttachment: suspend (Uri) -> DocumentAttachmentImportResult,
    onDismiss: () -> Unit,
    onConfirmRenewal: (DocumentRenewalSubmission) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val scope = rememberCoroutineScope()

    val isRcRegistration = document.coreKind == CoreDocumentKind.RC_REGISTRATION

    var previousExpiryDate by remember(document.id) { mutableStateOf(document.expiryDate) }
    var newIssueDate by remember(document.id) { mutableStateOf("") }
    // Never automatically extend an expiry date without explicit user entry & confirmation
    var newExpiryDate by remember(document.id) { mutableStateOf("") }
    var newDocumentNumber by remember(document.id) { mutableStateOf(document.documentNumber) }
    var attachmentName by remember(document.id) { mutableStateOf(document.attachmentName) }
    var attachmentLocalPath by remember(document.id) { mutableStateOf(document.attachmentLocalPath) }
    var attachmentMimeType by remember(document.id) { mutableStateOf(document.attachmentMimeType) }
    var notes by remember(document.id) { mutableStateOf("") }
    var userConfirmed by remember(document.id) { mutableStateOf(false) }
    var isImportingFile by remember { mutableStateOf(false) }
    var attachError by remember { mutableStateOf("") }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            isImportingFile = true
            attachError = ""
            scope.launch {
                when (val result = onImportAttachment(uri)) {
                    is DocumentAttachmentImportResult.Success -> {
                        attachmentName = result.displayName
                        attachmentLocalPath = result.localPath
                        attachmentMimeType = result.mimeType
                    }
                    is DocumentAttachmentImportResult.Error -> {
                        attachError = result.message
                    }
                }
                isImportingFile = false
            }
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handlePickedUri
    )
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedUri
    )

    val isExpiryValidFormat = VehicleDateHelper.parseToUtcMillis(newExpiryDate) != null
    val canSubmit = if (isRcRegistration) {
        val hasChange = newIssueDate.isNotBlank() ||
            newDocumentNumber.isNotBlank() ||
            newExpiryDate.isNotBlank() ||
            attachmentName.isNotBlank() ||
            notes.isNotBlank()
        val expiryOk = newExpiryDate.isBlank() || isExpiryValidFormat
        hasChange && expiryOk && userConfirmed && !isImportingFile
    } else {
        isExpiryValidFormat && userConfirmed && !isImportingFile
    }

    val titleText = when (document.coreKind) {
        CoreDocumentKind.PUC -> stringResource(R.string.doc_renewal_title_puc)
        CoreDocumentKind.INSURANCE -> stringResource(R.string.doc_renewal_title_insurance)
        CoreDocumentKind.RC_REGISTRATION -> stringResource(R.string.doc_renewal_title_rc)
        CoreDocumentKind.RC_FITNESS -> stringResource(R.string.doc_renewal_title_rc_fitness)
        null -> stringResource(R.string.doc_renewal_title_custom, document.title)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OnboardingDateField(
                    value = previousExpiryDate,
                    onValueChange = { previousExpiryDate = it },
                    label = stringResource(R.string.doc_renewal_prev_expiry_label),
                    showExpiryBadge = false,
                    testTag = "doc_renewal_prev_expiry_input"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OnboardingDateField(
                        value = newIssueDate,
                        onValueChange = { newIssueDate = it },
                        label = stringResource(R.string.doc_renewal_new_issue_label),
                        showExpiryBadge = false,
                        testTag = "doc_renewal_new_issue_input",
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            newIssueDate = VehicleDateHelper.formatUtcMillis(System.currentTimeMillis())
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(top = 8.dp)
                            .testTag("doc_renewal_today_issue_btn")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.calendar(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Today", style = MaterialTheme.typography.labelSmall)
                    }
                }

                OnboardingDateField(
                    value = newExpiryDate,
                    onValueChange = { newExpiryDate = it },
                    label = stringResource(
                        if (isRcRegistration) R.string.doc_renewal_new_expiry_rc_label else R.string.doc_renewal_new_expiry_label
                    ),
                    showExpiryBadge = true,
                    testTag = "doc_renewal_new_expiry_input"
                )

                if (!isRcRegistration && !isExpiryValidFormat) {
                    Text(
                        text = stringResource(R.string.doc_renewal_expiry_required_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warningAmber
                    )
                }

                OnboardingTextField(
                    value = newDocumentNumber,
                    onValueChange = { newDocumentNumber = it.take(48) },
                    label = stringResource(R.string.doc_renewal_new_number_label),
                    placeholder = stringResource(R.string.doc_renewal_new_number_hint),
                    testTag = "doc_renewal_new_number_input"
                )

                // Attachment picker section
                DocumentAttachmentPickerSection(
                    attachmentName = attachmentName,
                    isImporting = isImportingFile,
                    errorMessage = attachError,
                    onAttachFileClick = {
                        playUiClick()
                        openDocLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp"))
                    },
                    onAttachPhotoClick = {
                        playUiClick()
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClearAttachment = {
                        playUiClick()
                        attachmentName = ""
                        attachmentLocalPath = ""
                        attachmentMimeType = ""
                        attachError = ""
                    },
                    attachButtonTag = "doc_renewal_attach_button",
                    photoButtonTag = "doc_renewal_photo_button",
                    removeButtonTag = "doc_renewal_remove_attachment"
                )

                OnboardingTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = stringResource(R.string.doc_renewal_notes_label),
                    placeholder = stringResource(R.string.doc_renewal_notes_hint),
                    testTag = "doc_renewal_notes_input"
                )

                val validityPreview = VehicleCareHealthCalculator.formatValidityPeriod(
                    newIssueDate,
                    newExpiryDate
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panelElevated.copy(alpha = 0.6f))
                        .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.doc_centre_label_validity)}: $validityPreview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        modifier = Modifier.testTag("doc_renewal_validity_preview")
                    )
                }

                // Explicit confirmation checkbox (never auto-extend without user confirmation)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            playUiClick()
                            userConfirmed = !userConfirmed
                        }
                        .padding(vertical = 4.dp)
                        .testTag("doc_renewal_confirm_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = userConfirmed,
                        onCheckedChange = {
                            playUiClick()
                            userConfirmed = it
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accent,
                            checkmarkColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_renewal_confirm_checkbox")
                    )
                    Text(
                        text = stringResource(R.string.doc_renewal_confirm_checkbox),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onConfirmRenewal(
                        DocumentRenewalSubmission(
                            targetDocument = document,
                            previousExpiryDate = previousExpiryDate,
                            newIssueDate = newIssueDate,
                            newExpiryDate = newExpiryDate,
                            newDocumentNumber = newDocumentNumber,
                            attachmentName = attachmentName,
                            attachmentLocalPath = attachmentLocalPath,
                            attachmentMimeType = attachmentMimeType,
                            notes = notes,
                            userConfirmedExpiryUpdate = userConfirmed
                        )
                    )
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_renewal_save_button")
            ) {
                Text(text = stringResource(R.string.doc_renewal_confirm_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_renewal_cancel_button")
            ) {
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTrackedDocumentDialog(
    initialCategoryKey: String = "",
    onImportAttachment: suspend (Uri) -> DocumentAttachmentImportResult,
    onDismiss: () -> Unit,
    onAddDocument: (CustomDocumentCreationSubmission) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val scope = rememberCoroutineScope()

    var selectedCategoryKey by remember(initialCategoryKey) { mutableStateOf(initialCategoryKey) }
    var docName by remember { mutableStateOf("") }
    var docNumber by remember { mutableStateOf("") }
    var issueDate by remember { mutableStateOf("") }
    var expiryDate by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var attachmentLocalPath by remember { mutableStateOf("") }
    var attachmentMimeType by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var userConfirmed by remember { mutableStateOf(false) }
    var isImportingFile by remember { mutableStateOf(false) }
    var attachError by remember { mutableStateOf("") }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            isImportingFile = true
            attachError = ""
            scope.launch {
                when (val result = onImportAttachment(uri)) {
                    is DocumentAttachmentImportResult.Success -> {
                        attachmentName = result.displayName
                        attachmentLocalPath = result.localPath
                        attachmentMimeType = result.mimeType
                    }
                    is DocumentAttachmentImportResult.Error -> {
                        attachError = result.message
                    }
                }
                isImportingFile = false
            }
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handlePickedUri
    )
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handlePickedUri
    )

    val expiryValidOrBlank = expiryDate.isBlank() || VehicleDateHelper.parseToUtcMillis(expiryDate) != null
    val canSave = docName.isNotBlank() &&
        (expiryDate.isNotBlank() || docNumber.isNotBlank() || attachmentName.isNotBlank()) &&
        expiryValidOrBlank &&
        userConfirmed &&
        !isImportingFile

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.doc_add_dialog_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.glovebox_category_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedCategoryKey.isBlank(),
                        onClick = {
                            playUiClick()
                            selectedCategoryKey = ""
                        },
                        label = { Text(text = stringResource(R.string.glovebox_cat_custom)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_add_category_custom")
                    )
                    FilterChip(
                        selected = selectedCategoryKey == DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT,
                        onClick = {
                            playUiClick()
                            selectedCategoryKey = DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                        },
                        label = { Text(text = stringResource(R.string.glovebox_cat_service_receipt)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_add_category_service_receipt")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleProfile.SUGGESTED_DOCUMENT_NAMES.forEach { preset ->
                        FilterChip(
                            selected = docName.equals(preset, ignoreCase = true),
                            onClick = {
                                playUiClick()
                                docName = preset
                                if (preset.equals("Service Receipt", ignoreCase = true)) {
                                    selectedCategoryKey = DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                                }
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
                    testTag = "doc_add_name_input"
                )
                OnboardingTextField(
                    value = docNumber,
                    onValueChange = { docNumber = it.take(48) },
                    label = stringResource(R.string.doc_centre_label_doc_number),
                    placeholder = stringResource(R.string.doc_renewal_new_number_hint),
                    testTag = "doc_add_number_input"
                )
                OnboardingDateField(
                    value = issueDate,
                    onValueChange = { issueDate = it },
                    label = stringResource(R.string.doc_renewal_new_issue_label),
                    showExpiryBadge = false,
                    testTag = "doc_add_issue_input"
                )
                OnboardingDateField(
                    value = expiryDate,
                    onValueChange = { expiryDate = it },
                    label = stringResource(R.string.onboarding_custom_doc_expiry_label),
                    showExpiryBadge = true,
                    testTag = "doc_add_expiry_input"
                )
                DocumentAttachmentPickerSection(
                    attachmentName = attachmentName,
                    isImporting = isImportingFile,
                    errorMessage = attachError,
                    onAttachFileClick = {
                        playUiClick()
                        openDocLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp"))
                    },
                    onAttachPhotoClick = {
                        playUiClick()
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClearAttachment = {
                        playUiClick()
                        attachmentName = ""
                        attachmentLocalPath = ""
                        attachmentMimeType = ""
                        attachError = ""
                    },
                    attachButtonTag = "doc_add_attach_button",
                    photoButtonTag = "doc_add_photo_button",
                    removeButtonTag = "doc_add_remove_attachment"
                )
                OnboardingTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = stringResource(R.string.doc_renewal_notes_label),
                    placeholder = stringResource(R.string.doc_renewal_notes_hint),
                    testTag = "doc_add_notes_input"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            playUiClick()
                            userConfirmed = !userConfirmed
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = userConfirmed,
                        onCheckedChange = {
                            playUiClick()
                            userConfirmed = it
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accent,
                            checkmarkColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_add_confirm_checkbox")
                    )
                    Text(
                        text = stringResource(R.string.doc_renewal_confirm_checkbox),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onAddDocument(
                        CustomDocumentCreationSubmission(
                            documentName = docName,
                            issueDate = issueDate,
                            expiryDate = expiryDate,
                            documentNumber = docNumber,
                            attachmentName = attachmentName,
                            attachmentLocalPath = attachmentLocalPath,
                            attachmentMimeType = attachmentMimeType,
                            notes = notes,
                            userConfirmedValidity = userConfirmed,
                            categoryKey = selectedCategoryKey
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
                    .testTag("doc_add_save_button")
            ) {
                Text(text = stringResource(R.string.doc_renewal_confirm_cta))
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
private fun DocumentAttachmentPickerSection(
    attachmentName: String,
    isImporting: Boolean,
    errorMessage: String,
    onAttachFileClick: () -> Unit,
    onAttachPhotoClick: () -> Unit,
    onClearAttachment: () -> Unit,
    attachButtonTag: String,
    photoButtonTag: String,
    removeButtonTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.doc_renewal_attachment_label),
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.panelElevated.copy(alpha = 0.55f))
                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.pin(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = attachmentName.ifBlank { stringResource(R.string.doc_centre_no_attachment) },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (attachmentName.isNotBlank()) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                }
                if (attachmentName.isNotBlank()) {
                    IconButton(
                        onClick = onClearAttachment,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(removeButtonTag)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = stringResource(R.string.doc_renewal_remove_attach_cd),
                            tint = palette.errorCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAttachFileClick,
                    enabled = !isImporting,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(attachButtonTag)
                ) {
                    Text(
                        text = stringResource(
                            if (attachmentName.isNotBlank()) R.string.doc_renewal_replace_cta else R.string.glovebox_pick_pdf_file
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onAttachPhotoClick,
                    enabled = !isImporting,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(photoButtonTag)
                ) {
                    Text(
                        text = stringResource(R.string.glovebox_pick_photo),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
        if (errorMessage.isNotBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = palette.errorCoral
            )
        }
    }
}

@Composable
fun DocumentAttachmentPreviewDialog(
    attachmentName: String,
    localPath: String,
    mimeType: String,
    onDismiss: () -> Unit,
    onReplaceClick: (() -> Unit)? = null,
    onRemoveClick: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val context = LocalContext.current
    val playUiClick = LocalUiSoundFeedback.current
    var viewerError by remember { mutableStateOf("") }

    val inspection = remember(localPath, mimeType) {
        VehicleDocumentAttachmentStore(context).inspectAttachment(localPath, mimeType)
    }

    val isImage = inspection.isImage ||
        mimeType.startsWith("image/", ignoreCase = true) ||
        localPath.endsWith(".jpg", ignoreCase = true) ||
        localPath.endsWith(".jpeg", ignoreCase = true) ||
        localPath.endsWith(".png", ignoreCase = true) ||
        localPath.endsWith(".webp", ignoreCase = true)
    val isPdf = inspection.isPdf ||
        mimeType.equals("application/pdf", ignoreCase = true) ||
        localPath.endsWith(".pdf", ignoreCase = true)

    val previewBitmap by produceState<Bitmap?>(initialValue = null, localPath, isImage, inspection.isAvailable) {
        value = if (inspection.isAvailable && isImage) {
            withContext(Dispatchers.IO) {
                decodeSampledBitmap(localPath, 1280, 960)
            }
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.doc_attachment_preview_title),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                        contentDescription = null,
                        tint = if (inspection.isAvailable) palette.accent else palette.errorCoral,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachmentName.ifBlank { stringResource(R.string.doc_centre_no_attachment) },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaParts = buildList {
                            inspection.mimeType.ifBlank { mimeType }.takeIf { it.isNotBlank() }?.let { add(it) }
                            if (inspection.isAvailable) {
                                add("${formatGloveboxSize(inspection.sizeBytes)} • Saved Offline")
                            } else if (inspection.availability != DocumentFileAvailability.NO_ATTACHMENT) {
                                add(stringResource(R.string.glovebox_file_unavailable))
                            }
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (inspection.isAvailable) palette.textSecondary else palette.errorCoral
                            )
                        }
                    }
                }

                when {
                    !inspection.isAvailable -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.errorCoral.copy(alpha = 0.14f))
                                .border(BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.45f)), RoundedCornerShape(12.dp))
                                .testTag("doc_attachment_missing_banner")
                                .padding(14.dp)
                        ) {
                            Text(
                                text = inspection.detailMessage.ifBlank {
                                    stringResource(R.string.glovebox_preview_unavailable_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                    isPdf -> {
                        PdfInlinePreviewBox(localPath = localPath)
                    }
                    isImage && previewBitmap != null -> {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = attachmentName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.panelElevated.copy(alpha = 0.55f))
                                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isImage) {
                                    stringResource(R.string.glovebox_preview_image_decode_error)
                                } else {
                                    "File stored offline (${inspection.mimeType.ifBlank { "document" }})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                if (onReplaceClick != null || onRemoveClick != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onReplaceClick != null) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onReplaceClick()
                                },
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("doc_attachment_replace_button")
                            ) {
                                Text(text = stringResource(R.string.doc_renewal_replace_cta), maxLines = 1)
                            }
                        }
                        if (onRemoveClick != null) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onRemoveClick()
                                },
                                border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.errorCoral),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("doc_attachment_remove_button")
                            ) {
                                Text(text = stringResource(R.string.glovebox_remove_file_cta), maxLines = 1)
                            }
                        }
                    }
                }

                if (viewerError.isNotBlank()) {
                    Text(
                        text = viewerError,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.errorCoral
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    val intent = VehicleDocumentAttachmentStore(context)
                        .createOpenAttachmentIntent(localPath, inspection.mimeType.ifBlank { mimeType })
                    if (intent == null) {
                        viewerError = context.getString(R.string.glovebox_preview_unavailable_desc)
                    } else {
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            viewerError = context.getString(R.string.doc_attachment_open_error)
                        } catch (_: SecurityException) {
                            viewerError = context.getString(R.string.doc_attachment_open_error)
                        }
                    }
                },
                enabled = inspection.isAvailable,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_attachment_open_external_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.doc_attachment_open_external))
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
                Text(text = stringResource(R.string.doc_attachment_close))
            }
        }
    )
}

private fun decodeSampledBitmap(path: String, maxWidth: Int, maxHeight: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while ((bounds.outWidth / sample) > maxWidth || (bounds.outHeight / sample) > maxHeight) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }.getOrNull()
}
