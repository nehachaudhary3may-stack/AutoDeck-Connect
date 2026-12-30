package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentExpiryStatus
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleCareOverallStatus
import com.example.data.VehicleCareShowcaseDisplay
import com.example.data.VehicleCareSummary
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleProfile
import com.example.data.VehicleReminder
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun VehicleDetailsCard(
    display: VehicleCareShowcaseDisplay,
    selectedPaint: VehiclePaintOption,
    onEditOdometerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_care_card_details")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionCardHeader(
                icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                title = stringResource(R.string.vehicle_care_card_details_title)
            )
            OemHorizontalAccentDivider()

            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_detail_year),
                value = display.year
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_detail_make_model),
                value = "${display.manufacturer} ${display.model}"
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_detail_variant),
                value = display.variant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.vehicle_care_detail_colour),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(0.44f)
                )
                Row(
                    modifier = Modifier.weight(0.56f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(selectedPaint.swatchColor, CircleShape)
                            .border(1.dp, palette.borderSubtle, CircleShape)
                    )
                    Text(
                        text = display.colour,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_detail_powertrain),
                value = display.fuelType.label
            )

            // Odometer Banner Row
            val odoShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(odoShape)
                    .background(palette.panelElevated.copy(alpha = 0.58f), odoShape)
                    .border(BorderStroke(1.dp, palette.borderSubtle), odoShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.trip(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.vehicle_care_odometer_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.vehicle_care_odometer_value, display.odometerKm),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("vehicle_care_odometer_readout")
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditOdometerClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_edit_odometer_button")
                ) {
                    Text(
                        text = stringResource(R.string.vehicle_care_odometer_edit_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun OwnershipInfoCard(
    profile: VehicleProfile,
    onEditProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val notProvided = stringResource(R.string.onboarding_not_provided)

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_care_card_ownership")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaVehicleMediaGlyphs.document(),
                    title = stringResource(R.string.vehicle_care_card_ownership_title),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        playUiClick()
                        onEditProfileClick()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_ownership_edit_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = stringResource(R.string.vehicle_care_edit_full_profile),
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            OemHorizontalAccentDivider()

            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_driver),
                value = profile.driverName.ifBlank { notProvided }
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_reg),
                value = profile.registrationNumber.ifBlank { notProvided }
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_rto),
                value = listOf(profile.rtoRegistrationCode, profile.rtoRegistrationCity)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { notProvided }
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_purchase),
                value = profile.purchaseDate.ifBlank { notProvided }
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_reg_date),
                value = profile.registrationDate.ifBlank { notProvided }
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_rc),
                value = profile.rcInformation.ifBlank { notProvided }
            )
        }
    }
}

@Composable
fun VehicleDocumentsCard(
    summary: VehicleCareSummary,
    onPickDateForDoc: (TrackedVehicleDocument) -> Unit,
    onAddCustomDocClick: () -> Unit,
    onDeleteCustomDoc: (String) -> Unit,
    onOpenDocumentCentreClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val (statusRes, statusColor) = when (summary.overallStatus) {
        VehicleCareOverallStatus.HEALTHY -> R.string.vehicle_care_status_healthy to palette.statusGreen
        VehicleCareOverallStatus.EXPIRING_SOON -> R.string.vehicle_care_status_expiring_soon to palette.warningAmber
        VehicleCareOverallStatus.EXPIRED -> R.string.vehicle_care_status_expired to palette.errorCoral
        VehicleCareOverallStatus.NO_DATES -> R.string.vehicle_care_status_no_dates to palette.textSecondary
        VehicleCareOverallStatus.UNCONFIGURED -> R.string.vehicle_care_status_unconfigured to palette.warningAmber
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_care_card_documents")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaVehicleMediaGlyphs.document(),
                    title = stringResource(R.string.vehicle_care_card_documents_title),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        playUiClick()
                        onAddCustomDocClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_add_doc_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.vehicle_care_add_reminder_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            // Document Centre Launch Strip
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDocumentCentreClick()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.68f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.accentContainer.copy(alpha = 0.35f),
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("vehicle_care_open_document_centre_button")
            ) {
                Text(
                    text = stringResource(R.string.doc_centre_open_cta),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }

            // Compact Document Status Summary Bar
            val statusShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(statusShape)
                    .background(statusColor.copy(alpha = 0.14f), statusShape)
                    .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)), statusShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(statusRes),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = statusColor
                )
                Text(
                    text = "${summary.attentionCount} due • ${summary.validCount} valid",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }

            summary.trackedDocuments.forEach { doc ->
                val effectiveValidRc = doc.coreKind == com.example.data.CoreDocumentKind.RC_REGISTRATION &&
                    doc.status == DocumentExpiryStatus.NONE &&
                    (doc.documentNumber.isNotBlank() || doc.issueDate.isNotBlank())
                val badgeColor = when {
                    doc.status == DocumentExpiryStatus.EXPIRED ||
                        doc.status == DocumentExpiryStatus.EXPIRES_TODAY -> palette.errorCoral
                    doc.status == DocumentExpiryStatus.EXPIRING_SOON -> palette.warningAmber
                    doc.status == DocumentExpiryStatus.VALID || effectiveValidRc -> palette.statusGreen
                    else -> palette.textSecondary
                }
                val docShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(docShape)
                        .background(palette.panelElevated.copy(alpha = 0.54f), docShape)
                        .border(BorderStroke(1.dp, palette.borderSubtle), docShape)
                        .testTag("vehicle_care_doc_${doc.id}")
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            doc.status == DocumentExpiryStatus.VALID || effectiveValidRc -> AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                            doc.status == DocumentExpiryStatus.EXPIRED ||
                                doc.status == DocumentExpiryStatus.EXPIRES_TODAY ||
                                doc.status == DocumentExpiryStatus.EXPIRING_SOON -> AutoDeckKiaNavGlyphs.warning()
                            else -> AutoDeckKiaNavGlyphs.calendar()
                        },
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val primaryMeta = if (effectiveValidRc && doc.expiryDate.isBlank()) {
                            listOfNotNull(
                                doc.documentNumber.ifBlank { null },
                                "Active Registration"
                            ).joinToString(" • ")
                        } else {
                            listOfNotNull(
                                doc.expiryDate.ifBlank { stringResource(R.string.onboarding_not_provided) },
                                VehicleCareHealthCalculator.formatDaysDeltaLabel(doc.daysRemaining)
                            ).joinToString(" • ")
                        }
                        Text(
                            text = primaryMeta,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = badgeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (doc.documentNumber.isNotBlank() || doc.hasAttachment) {
                            val subMeta = listOfNotNull(
                                doc.documentNumber.takeIf { it.isNotBlank() }?.let { "#$it" },
                                doc.attachmentName.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = subMeta,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onPickDateForDoc(doc)
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vehicle_care_update_${doc.id}")
                    ) {
                        Text(
                            text = stringResource(
                                if (doc.expiryDate.isBlank()) R.string.vehicle_care_add_date else R.string.vehicle_care_update_date
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    if (doc.isCustom && !doc.customDocId.isNullOrBlank()) {
                        IconButton(
                            onClick = {
                                playUiClick()
                                onDeleteCustomDoc(doc.customDocId)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("vehicle_care_delete_${doc.id}")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.delete(),
                                contentDescription = stringResource(R.string.onboarding_cd_remove_doc),
                                tint = palette.errorCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleMaintenanceCard(
    records: List<VehicleMaintenanceRecord>,
    onAddMaintenanceClick: () -> Unit,
    onDeleteMaintenance: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_care_card_maintenance")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaVehicleMediaGlyphs.wrench(),
                    title = stringResource(R.string.vehicle_care_card_maintenance_title),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddMaintenanceClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_add_maintenance_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.vehicle_care_add_maintenance_cta),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
            OemHorizontalAccentDivider()

            records.forEach { rec ->
                val itemShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(palette.panelElevated.copy(alpha = 0.54f), itemShape)
                        .border(BorderStroke(1.dp, palette.borderSubtle), itemShape)
                        .testTag("vehicle_care_maint_${rec.id}")
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            if (rec.serviceDate.isNotBlank()) add(rec.serviceDate)
                            if (rec.odometerKm > 0) add("%,d km".format(rec.odometerKm))
                            if (rec.nextDueKm > 0) add("Next %,d km".format(rec.nextDueKm))
                        }.joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (rec.isCompleted) palette.statusGreen else palette.warningAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (rec.notes.isNotBlank()) {
                            Text(
                                text = rec.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            playUiClick()
                            onDeleteMaintenance(rec.id)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vehicle_care_delete_maint_${rec.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = stringResource(R.string.cd_remove_maintenance),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleRemindersCard(
    reminders: List<VehicleReminder>,
    onToggleReminder: (String) -> Unit,
    onAddReminderClick: () -> Unit,
    onDeleteReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_care_card_reminders")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaVehicleMediaGlyphs.clock(),
                    title = stringResource(R.string.vehicle_care_card_reminders_title),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddReminderClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_add_reminder_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.vehicle_care_add_reminder_cta),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
            OemHorizontalAccentDivider()

            reminders.forEach { reminder ->
                val itemShape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(palette.panelElevated.copy(alpha = 0.54f), itemShape)
                        .border(BorderStroke(1.dp, palette.borderSubtle), itemShape)
                        .testTag("vehicle_care_reminder_${reminder.id}")
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val toggleCd = stringResource(R.string.cd_toggle_reminder)
                    IconButton(
                        onClick = {
                            playUiClick()
                            onToggleReminder(reminder.id)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = toggleCd }
                            .testTag("vehicle_care_toggle_reminder_${reminder.id}")
                    ) {
                        Icon(
                            imageVector = if (reminder.isCompleted) {
                                AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                            } else {
                                AutoDeckKiaNavGlyphs.checkCircle(filled = false)
                            },
                            contentDescription = null,
                            tint = if (reminder.isCompleted) palette.statusGreen else palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (reminder.isCompleted) palette.textSecondary else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(reminder.category, reminder.dueDate)
                                .filter { it.isNotBlank() }
                                .joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (reminder.isCompleted) palette.statusGreen else palette.warningAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            playUiClick()
                            onDeleteReminder(reminder.id)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vehicle_care_delete_reminder_${reminder.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = stringResource(R.string.cd_remove_reminder),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SectionCardHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun InfoKeyValueRow(
    label: String,
    value: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.56f)
        )
    }
}
