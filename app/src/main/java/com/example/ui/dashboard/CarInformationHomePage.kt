package com.example.ui.dashboard

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CoreDocumentKind
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentExpiryStatus
import com.example.data.DocumentHistoryEntry
import com.example.data.DocumentRenewalSubmission
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.vehiclecare.AddTrackedDocumentDialog
import com.example.ui.vehiclecare.DocumentRenewalDialog
import com.example.ui.vehiclecare.ReminderDaysPickerDialog

/**
 * Page 4 of AutoDeck 2.0: CAR INFORMATION.
 *
 * Combines:
 * - Left pane: Owner/Driver, Registration No., RTO Code & City, Make/Model/Variant/Year/Colour/Fuel,
 *   plus actions to Edit Profile, open Maintenance, open Full Document Centre, and Expiry Reminder Settings.
 * - Right pane: Separate document management cards for:
 *   1. Vehicle Insurance
 *   2. PUC Certificate
 *   3. Fitness Certificate
 *   4. Other / Custom Vehicle Documents (+ Add Document)
 *   Each card displays issue date, expiry date, colour+text status badge, clickable per-document
 *   reminder lead badge, Renew action (explicit confirmation via [DocumentRenewalDialog]), and
 *   saved Renewal History viewer.
 */
@Composable
fun CarInformationHomePage(
    vehicleProfile: VehicleProfile,
    isCompactHeight: Boolean = false,
    onEditVehicleProfile: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenDocumentCentre: () -> Unit,
    onOpenReminderSettings: () -> Unit,
    onRenewOrUpdateDocument: (DocumentRenewalSubmission) -> Unit,
    onAddCustomDocument: (CustomDocumentCreationSubmission) -> Unit,
    onImportAttachment: suspend (Uri) -> DocumentAttachmentImportResult,
    onSetDocumentReminderDays: (documentId: String, daysBefore: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val summary = remember(vehicleProfile) {
        VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
    }
    val insuranceDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.INSURANCE }
    }
    val pucDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.PUC }
    }
    val rcRegDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.RC_REGISTRATION }
    }
    val fitnessDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.RC_FITNESS }
    }
    val customDocs = remember(summary.trackedDocuments) {
        summary.trackedDocuments.filter { it.isCustom }
    }

    var renewalTargetDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var historyTargetDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var reminderTargetDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var showAddDocDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("car_information_page")
    ) {
        val useTwoColumns = maxWidth >= 700.dp

        if (useTwoColumns) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VehicleIdentityPanel(
                    vehicleProfile = vehicleProfile,
                    summaryValidCount = summary.validCount,
                    summarySoonCount = summary.expiringSoonCount,
                    summaryExpiredCount = summary.expiredCount,
                    isCompactHeight = isCompactHeight,
                    onEditVehicleProfile = onEditVehicleProfile,
                    onOpenMaintenance = onOpenMaintenance,
                    onOpenDocumentCentre = onOpenDocumentCentre,
                    onOpenReminderSettings = onOpenReminderSettings,
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                )

                DocumentsManagementPanel(
                    vehicleProfile = vehicleProfile,
                    insuranceDoc = insuranceDoc,
                    pucDoc = pucDoc,
                    rcRegDoc = rcRegDoc,
                    fitnessDoc = fitnessDoc,
                    customDocs = customDocs,
                    isCompactHeight = isCompactHeight,
                    onRenewClick = { renewalTargetDoc = it },
                    onHistoryClick = { historyTargetDoc = it },
                    onReminderBadgeClick = { reminderTargetDoc = it },
                    onAddDocumentClick = {
                        playUiClick()
                        showAddDocDialog = true
                    },
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VehicleIdentityPanel(
                    vehicleProfile = vehicleProfile,
                    summaryValidCount = summary.validCount,
                    summarySoonCount = summary.expiringSoonCount,
                    summaryExpiredCount = summary.expiredCount,
                    isCompactHeight = true,
                    onEditVehicleProfile = onEditVehicleProfile,
                    onOpenMaintenance = onOpenMaintenance,
                    onOpenDocumentCentre = onOpenDocumentCentre,
                    onOpenReminderSettings = onOpenReminderSettings,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
                DocumentsManagementPanel(
                    vehicleProfile = vehicleProfile,
                    insuranceDoc = insuranceDoc,
                    pucDoc = pucDoc,
                    rcRegDoc = rcRegDoc,
                    fitnessDoc = fitnessDoc,
                    customDocs = customDocs,
                    isCompactHeight = true,
                    onRenewClick = { renewalTargetDoc = it },
                    onHistoryClick = { historyTargetDoc = it },
                    onReminderBadgeClick = { reminderTargetDoc = it },
                    onAddDocumentClick = {
                        playUiClick()
                        showAddDocDialog = true
                    },
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    renewalTargetDoc?.let { target ->
        DocumentRenewalDialog(
            document = target,
            onImportAttachment = onImportAttachment,
            onDismiss = { renewalTargetDoc = null },
            onConfirmRenewal = { submission ->
                onRenewOrUpdateDocument(submission)
                renewalTargetDoc = null
            }
        )
    }

    if (showAddDocDialog) {
        AddTrackedDocumentDialog(
            onImportAttachment = onImportAttachment,
            onDismiss = { showAddDocDialog = false },
            onAddDocument = { submission ->
                onAddCustomDocument(submission)
                showAddDocDialog = false
            }
        )
    }

    historyTargetDoc?.let { doc ->
        val entries = vehicleProfile.documentHistory.filter { it.documentId == doc.id }
        DocumentRenewalHistoryQuickDialog(
            documentTitle = doc.title,
            entries = entries,
            onDismiss = { historyTargetDoc = null }
        )
    }

    reminderTargetDoc?.let { doc ->
        ReminderDaysPickerDialog(
            title = doc.title,
            currentDays = doc.reminderDaysBefore,
            defaultFallbackDays = vehicleProfile.defaultReminderDaysBefore,
            onDismiss = { reminderTargetDoc = null },
            onSaveDays = { chosenDays ->
                onSetDocumentReminderDays(doc.id, chosenDays)
                reminderTargetDoc = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleIdentityPanel(
    vehicleProfile: VehicleProfile,
    summaryValidCount: Int,
    summarySoonCount: Int,
    summaryExpiredCount: Int,
    isCompactHeight: Boolean,
    onEditVehicleProfile: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenDocumentCentre: () -> Unit,
    onOpenReminderSettings: () -> Unit,
    scrollable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val notProvided = stringResource(R.string.onboarding_not_provided)

    val makeModel = listOfNotNull(
        vehicleProfile.manufacturingYear.takeIf { it.isNotBlank() },
        vehicleProfile.manufacturer.takeIf { it.isNotBlank() },
        vehicleProfile.model.takeIf { it.isNotBlank() },
        vehicleProfile.variant.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { notProvided }

    val rtoDisplay = listOfNotNull(
        vehicleProfile.rtoRegistrationCode.takeIf { it.isNotBlank() },
        vehicleProfile.rtoRegistrationCity.takeIf { it.isNotBlank() }
    ).joinToString(" • ").ifBlank { notProvided }

    val colourFuel = listOfNotNull(
        vehicleProfile.vehicleColour.takeIf { it.isNotBlank() },
        vehicleProfile.fuelType.label.takeIf { vehicleProfile.isConfigured || vehicleProfile.manufacturer.isNotBlank() }
    ).joinToString(" • ").ifBlank { notProvided }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier.testTag("car_info_vehicle_panel")
    ) {
        val columnModifier = if (scrollable) {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }
        Column(
            modifier = columnModifier.padding(if (isCompactHeight) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.car_info_page_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = makeModel,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OemHorizontalAccentDivider()

            // Health summary pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactCountPill("$summaryValidCount Valid", palette.statusGreen)
                CompactCountPill("$summarySoonCount Soon", palette.warningAmber)
                CompactCountPill("$summaryExpiredCount Expired", palette.errorCoral)
            }

            InfoFieldRow(
                label = stringResource(R.string.vehicle_care_owner_driver),
                value = vehicleProfile.driverName.ifBlank { notProvided },
                testTag = "car_info_owner_name"
            )
            InfoFieldRow(
                label = stringResource(R.string.vehicle_care_owner_reg),
                value = vehicleProfile.registrationNumber.ifBlank { notProvided },
                testTag = "car_info_reg_number"
            )
            InfoFieldRow(
                label = stringResource(R.string.vehicle_care_owner_rto),
                value = rtoDisplay,
                testTag = "car_info_rto"
            )
            InfoFieldRow(
                label = stringResource(R.string.vehicle_care_detail_colour),
                value = colourFuel
            )
            if (vehicleProfile.purchaseDate.isNotBlank() || vehicleProfile.registrationDate.isNotBlank()) {
                InfoFieldRow(
                    label = stringResource(R.string.vehicle_care_owner_reg_date),
                    value = vehicleProfile.registrationDate.ifBlank { vehicleProfile.purchaseDate }
                )
            }
            if (vehicleProfile.odometerKm > 0) {
                InfoFieldRow(
                    label = stringResource(R.string.vehicle_care_odometer_label),
                    value = stringResource(R.string.vehicle_care_odometer_value, vehicleProfile.odometerKm)
                )
            }

            if (scrollable) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditVehicleProfile()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("car_info_edit_profile_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.car_info_edit_profile_cta),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenMaintenance()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("car_info_maintenance_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.wrench(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.car_info_maintenance_cta),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        onOpenDocumentCentre()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("car_info_document_centre_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.folder(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.car_info_full_docs_cta),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenReminderSettings()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("car_info_reminder_settings_button")
                ) {
                    Icon(
                        imageVector = if (vehicleProfile.globalExpiryRemindersEnabled) {
                            AutoDeckKiaVehicleMediaGlyphs.bell(muted = false)
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.bell(muted = true)
                        },
                        contentDescription = stringResource(R.string.car_info_reminder_settings_cta),
                        tint = if (vehicleProfile.globalExpiryRemindersEnabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentsManagementPanel(
    vehicleProfile: VehicleProfile,
    insuranceDoc: TrackedVehicleDocument?,
    pucDoc: TrackedVehicleDocument?,
    rcRegDoc: TrackedVehicleDocument?,
    fitnessDoc: TrackedVehicleDocument?,
    customDocs: List<TrackedVehicleDocument>,
    isCompactHeight: Boolean,
    onRenewClick: (TrackedVehicleDocument) -> Unit,
    onHistoryClick: (TrackedVehicleDocument) -> Unit,
    onReminderBadgeClick: (TrackedVehicleDocument) -> Unit,
    onAddDocumentClick: () -> Unit,
    scrollable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier.testTag("car_info_documents_panel")
    ) {
        val colMod = if (scrollable) {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

        Column(
            modifier = colMod.padding(if (isCompactHeight) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.car_info_documents_section_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onAddDocumentClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("car_info_add_document_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.car_info_add_document_cta),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }

            // 1. Vehicle Insurance
            insuranceDoc?.let { doc ->
                CarInfoDocumentRowCard(
                    titleOverride = stringResource(R.string.car_info_doc_insurance_title),
                    icon = AutoDeckKiaNavGlyphs.shield(),
                    document = doc,
                    remindersEnabledGlobally = vehicleProfile.globalExpiryRemindersEnabled,
                    historyCount = vehicleProfile.documentHistory.count { it.documentId == doc.id },
                    onRenewClick = { onRenewClick(doc) },
                    onHistoryClick = { onHistoryClick(doc) },
                    onReminderBadgeClick = { onReminderBadgeClick(doc) }
                )
            }

            // 2. PUC Certificate
            pucDoc?.let { doc ->
                CarInfoDocumentRowCard(
                    titleOverride = stringResource(R.string.car_info_doc_puc_title),
                    icon = AutoDeckKiaNavGlyphs.shield(filled = true),
                    document = doc,
                    remindersEnabledGlobally = vehicleProfile.globalExpiryRemindersEnabled,
                    historyCount = vehicleProfile.documentHistory.count { it.documentId == doc.id },
                    onRenewClick = { onRenewClick(doc) },
                    onHistoryClick = { onHistoryClick(doc) },
                    onReminderBadgeClick = { onReminderBadgeClick(doc) }
                )
            }

            // 3. RC Registration Certificate
            rcRegDoc?.let { doc ->
                CarInfoDocumentRowCard(
                    titleOverride = stringResource(R.string.car_info_doc_rc_reg_title),
                    icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                    document = doc,
                    remindersEnabledGlobally = vehicleProfile.globalExpiryRemindersEnabled,
                    historyCount = vehicleProfile.documentHistory.count { it.documentId == doc.id },
                    onRenewClick = { onRenewClick(doc) },
                    onHistoryClick = { onHistoryClick(doc) },
                    onReminderBadgeClick = { onReminderBadgeClick(doc) }
                )
            }

            // 4. Fitness Certificate
            fitnessDoc?.let { doc ->
                CarInfoDocumentRowCard(
                    titleOverride = stringResource(R.string.car_info_doc_fitness_title),
                    icon = AutoDeckKiaVehicleMediaGlyphs.document(),
                    document = doc,
                    remindersEnabledGlobally = vehicleProfile.globalExpiryRemindersEnabled,
                    historyCount = vehicleProfile.documentHistory.count { it.documentId == doc.id },
                    onRenewClick = { onRenewClick(doc) },
                    onHistoryClick = { onHistoryClick(doc) },
                    onReminderBadgeClick = { onReminderBadgeClick(doc) }
                )
            }

            // 5. Other Vehicle Documents
            Text(
                text = stringResource(R.string.car_info_other_docs_title),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp)
            )
            if (customDocs.isEmpty()) {
                Text(
                    text = stringResource(R.string.car_info_no_other_docs),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary.copy(alpha = 0.8f),
                    modifier = Modifier.testTag("car_info_no_other_docs_text")
                )
            } else {
                customDocs.forEach { doc ->
                    CarInfoDocumentRowCard(
                        titleOverride = null,
                        icon = AutoDeckKiaVehicleMediaGlyphs.document(),
                        document = doc,
                        remindersEnabledGlobally = vehicleProfile.globalExpiryRemindersEnabled,
                        historyCount = vehicleProfile.documentHistory.count { it.documentId == doc.id },
                        onRenewClick = { onRenewClick(doc) },
                        onHistoryClick = { onHistoryClick(doc) },
                        onReminderBadgeClick = { onReminderBadgeClick(doc) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CarInfoDocumentRowCard(
    titleOverride: String?,
    icon: ImageVector,
    document: TrackedVehicleDocument,
    remindersEnabledGlobally: Boolean,
    historyCount: Int,
    onRenewClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onReminderBadgeClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val notSet = stringResource(R.string.doc_centre_status_not_set)

    val (statusLabel, statusColor) = when (document.status) {
        DocumentExpiryStatus.VALID -> stringResource(R.string.doc_status_valid) to palette.statusGreen
        DocumentExpiryStatus.EXPIRING_SOON -> stringResource(R.string.doc_status_expiring_soon) to palette.warningAmber
        DocumentExpiryStatus.EXPIRES_TODAY -> stringResource(R.string.doc_status_expires_today) to palette.errorCoral
        DocumentExpiryStatus.EXPIRED -> stringResource(R.string.doc_status_expired) to palette.errorCoral
        DocumentExpiryStatus.NONE -> notSet to palette.textSecondary
    }

    val daysLabel = document.daysRemaining?.let {
        VehicleCareHealthCalculator.formatDaysDeltaLabel(it, document.reminderDaysBefore.toLong())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelElevated.copy(alpha = 0.62f))
            .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("car_info_doc_card_${document.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = titleOverride ?: document.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.16f))
                    .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("car_info_doc_status_${document.id}")
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor,
                    maxLines = 1
                )
            }
        }

        // Issue & Expiry Dates + Days Remaining
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Issued: ${document.issueDate.ifBlank { notSet }}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.42f)
            )
            Text(
                text = "Expires: ${document.expiryDate.ifBlank { notSet }}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (document.expiryDate.isBlank()) palette.textSecondary else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.58f)
            )
        }

        if (daysLabel != null) {
            Text(
                text = daysLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = statusColor
            )
        }

        // Reminder badge + History + Renew actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Clickable per-document reminder badge
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.panelMid.copy(alpha = 0.7f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(8.dp))
                    .clickable {
                        playUiClick()
                        onReminderBadgeClick()
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("car_info_doc_reminder_badge_${document.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (remindersEnabledGlobally) {
                        AutoDeckKiaVehicleMediaGlyphs.bell(muted = false)
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.bell(muted = true)
                    },
                    contentDescription = null,
                    tint = if (remindersEnabledGlobally) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (remindersEnabledGlobally) {
                        stringResource(R.string.car_info_reminder_days_badge, document.reminderDaysBefore)
                    } else {
                        stringResource(R.string.car_info_reminder_paused_badge)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
                onClick = {
                    playUiClick()
                    onHistoryClick()
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("car_info_doc_history_${document.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.history(),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (historyCount > 0) {
                        stringResource(R.string.car_info_history_count_cta, historyCount)
                    } else {
                        stringResource(R.string.car_info_history_cta)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }

            Button(
                onClick = {
                    playUiClick()
                    onRenewClick()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("car_info_doc_renew_${document.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.doc_centre_renew_short),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DocumentRenewalHistoryQuickDialog(
    documentTitle: String,
    entries: List<DocumentHistoryEntry>,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelElevated,
        titleContentColor = palette.textPrimary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = stringResource(R.string.car_info_renewal_history_dialog_title, documentTitle),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.car_info_renewal_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.panelMid.copy(alpha = 0.65f))
                                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val recordedText = if (entry.recordedAtEpochMs > 0L) {
                                java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                                    .format(java.util.Date(entry.recordedAtEpochMs))
                            } else {
                                "—"
                            }
                            Text(
                                text = "Recorded: $recordedText",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent
                            )
                            Text(
                                text = "Previous expiry: ${entry.previousExpiryDate.ifBlank { "—" }} → New: ${entry.newExpiryDate.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textPrimary
                            )
                            if (entry.newDocumentNumber.isNotBlank()) {
                                Text(
                                    text = "No.: ${entry.newDocumentNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (entry.notes.isNotBlank()) {
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.doc_attachment_close), color = palette.accent)
            }
        }
    )
}

@Composable
private fun CompactCountPill(
    label: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, color.copy(alpha = 0.45f)), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun InfoFieldRow(
    label: String,
    value: String,
    testTag: String? = null
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(0.58f)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
    }
}
