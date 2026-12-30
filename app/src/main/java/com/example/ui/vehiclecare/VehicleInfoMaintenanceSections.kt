package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MaintenanceHistoryFilter
import com.example.data.VehicleCareExportFormatter
import com.example.data.VehicleCareShowcaseDisplay
import com.example.data.VehicleDateHelper
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleMaintenanceSnapshot
import com.example.data.VehicleProfile
import com.example.data.VehicleReminder
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale

@Composable
internal fun DetailedVehicleInformationCard(
    profile: VehicleProfile,
    showcase: VehicleCareShowcaseDisplay,
    selectedPaint: VehiclePaintOption,
    onEditProfileClick: () -> Unit,
    onUpdateOdometerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val notProvided = stringResource(R.string.onboarding_not_provided)

    val driverName = profile.driverName.ifBlank { notProvided }
    val regNumber = profile.registrationNumber.ifBlank { notProvided }
    val rtoCode = profile.rtoRegistrationCode.ifBlank { notProvided }
    val rtoCity = profile.rtoRegistrationCity.ifBlank { notProvided }
    val manufacturer = profile.manufacturer.ifBlank { showcase.manufacturer }
    val model = profile.model.ifBlank { showcase.model }
    val variant = profile.variant.ifBlank { showcase.variant }
    val year = profile.manufacturingYear.ifBlank { showcase.year }
    val colour = profile.vehicleColour.ifBlank { showcase.colour }
    val fuelType = showcase.fuelType.label
    val purchaseDate = profile.purchaseDate.ifBlank { notProvided }
    val registrationDate = profile.registrationDate.ifBlank { notProvided }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_info_detail_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                    title = stringResource(R.string.vehicle_info_section_title),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditProfileClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_info_edit_profile_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vehicle_info_edit_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            OemHorizontalAccentDivider()

            // Honest manual-record disclosure (no fabricated OBD/ECU diagnostics)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.panelElevated.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vehicle_info_no_fabricated_diag_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.vehicle_info_manual_records_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_driver),
                value = driverName
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_reg),
                value = regNumber
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_info_rto_code_label),
                value = rtoCode
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_info_rto_city_label),
                value = rtoCity
            )
            InfoKeyValueRow(
                label = stringResource(R.string.onboarding_manufacturer_label),
                value = manufacturer
            )
            InfoKeyValueRow(
                label = stringResource(R.string.onboarding_model_label),
                value = model
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_detail_variant),
                value = variant
            )
            InfoKeyValueRow(
                label = stringResource(R.string.onboarding_year_label),
                value = year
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
                        text = colour,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            InfoKeyValueRow(
                label = stringResource(R.string.onboarding_fuel_type_label),
                value = fuelType
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_purchase),
                value = purchaseDate
            )
            InfoKeyValueRow(
                label = stringResource(R.string.vehicle_care_owner_reg_date),
                value = registrationDate
            )

            val odoShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(odoShape)
                    .background(palette.panelElevated.copy(alpha = 0.62f), odoShape)
                    .border(BorderStroke(1.dp, palette.borderSubtle), odoShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.vehicle_care_odometer_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.vehicle_care_odometer_value, showcase.odometerKm),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("vehicle_info_odometer_value")
                        )
                    }
                }
                Button(
                    onClick = {
                        playUiClick()
                        onUpdateOdometerClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_info_update_odometer_button")
                ) {
                    Text(text = stringResource(R.string.vehicle_care_odometer_edit_cta), maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun ServiceScheduleAndInspectionsCard(
    snapshot: VehicleMaintenanceSnapshot,
    onUpdateServiceDatesClick: () -> Unit,
    onToggleReminder: (String) -> Unit,
    onQuickAddReminder: (category: String, defaultTitle: String) -> Unit,
    onQuickLogInspection: (VehicleMaintenanceEntryType, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val notRecorded = stringResource(R.string.maint_not_recorded)

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("maint_schedule_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaNavGlyphs.calendar(),
                    title = stringResource(R.string.maint_schedule_title),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onUpdateServiceDatesClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("maint_update_dates_button")
                ) {
                    Text(
                        text = stringResource(R.string.maint_update_dates_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            OemHorizontalAccentDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ServiceDatePill(
                    label = stringResource(R.string.maint_last_service_label),
                    value = snapshot.lastServiceDate.ifBlank { notRecorded },
                    accentColor = palette.statusGreen,
                    testTag = "maint_last_service_value",
                    modifier = Modifier.weight(1f)
                )
                ServiceDatePill(
                    label = stringResource(R.string.maint_next_service_label),
                    value = snapshot.nextServiceDate.ifBlank { notRecorded },
                    accentColor = palette.accent,
                    testTag = "maint_next_service_value",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = stringResource(R.string.maint_inspection_reminders_heading),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.accentContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maint_unified_reminders_hint")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.maint_driving_reminders_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            InspectionReminderBucketRow(
                title = stringResource(R.string.maint_oil_change_title),
                icon = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                reminders = snapshot.oilChangeReminders,
                onToggleReminder = onToggleReminder,
                onAddReminder = { onQuickAddReminder("Oil Change", "Engine Oil & Filter Change") },
                onLogEntry = { onQuickLogInspection(VehicleMaintenanceEntryType.SERVICE, "Engine Oil Change") },
                testTag = "maint_bucket_oil"
            )

            InspectionReminderBucketRow(
                title = stringResource(R.string.maint_battery_inspection_title),
                icon = AutoDeckKiaVehicleMediaGlyphs.battery(),
                reminders = snapshot.batteryInspectionReminders,
                onToggleReminder = onToggleReminder,
                onAddReminder = { onQuickAddReminder("Battery", "12V Battery Inspection") },
                onLogEntry = { onQuickLogInspection(VehicleMaintenanceEntryType.INSPECTION, "Battery Inspection") },
                testTag = "maint_bucket_battery"
            )

            InspectionReminderBucketRow(
                title = stringResource(R.string.maint_tyre_inspection_title),
                icon = AutoDeckKiaVehicleMediaGlyphs.wrench(),
                reminders = snapshot.tyreInspectionReminders,
                onToggleReminder = onToggleReminder,
                onAddReminder = { onQuickAddReminder("Tyres", "Tyre Inspection & Rotation") },
                onLogEntry = { onQuickLogInspection(VehicleMaintenanceEntryType.INSPECTION, "Tyre Inspection") },
                testTag = "maint_bucket_tyres"
            )
        }
    }
}

@Composable
private fun ServiceDatePill(
    label: String,
    value: String,
    accentColor: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.panelElevated.copy(alpha = 0.62f), shape)
            .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun InspectionReminderBucketRow(
    title: String,
    icon: ImageVector,
    reminders: List<VehicleReminder>,
    onToggleReminder: (String) -> Unit,
    onAddReminder: () -> Unit,
    onLogEntry: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.panelElevated.copy(alpha = 0.46f), shape)
            .border(BorderStroke(1.dp, palette.borderSubtle), shape)
            .padding(10.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onLogEntry()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTag}_log_btn")
                ) {
                    Text(
                        text = stringResource(R.string.maint_log_check_cta),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddReminder()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTag}_add_btn")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = stringResource(R.string.vehicle_care_add_reminder_cta),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }

        if (reminders.isEmpty()) {
            Text(
                text = stringResource(R.string.maint_no_reminder_for_category),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        } else {
            reminders.forEach { rem ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            playUiClick()
                            onToggleReminder(rem.id)
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("maint_rem_item_${rem.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (rem.isCompleted) {
                            AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                        } else {
                            AutoDeckKiaNavGlyphs.checkCircle(filled = false)
                        },
                        contentDescription = stringResource(R.string.cd_toggle_reminder),
                        tint = if (rem.isCompleted) palette.statusGreen else palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = rem.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else null
                        ),
                        color = if (rem.isCompleted) palette.textSecondary else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (rem.dueDate.isNotBlank()) {
                        Text(
                            text = rem.dueDate,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServiceAndRepairHistoryCard(
    snapshot: VehicleMaintenanceSnapshot,
    selectedFilter: MaintenanceHistoryFilter,
    onSelectFilter: (MaintenanceHistoryFilter) -> Unit,
    onLogEntryClick: (VehicleMaintenanceEntryType) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onEditRecord: (VehicleMaintenanceRecord) -> Unit = {},
    currentOdometerKm: Int = 0,
    onToggleReminder: (String) -> Unit = {},
    onUpdateServiceDatesClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val displayedRecords = when (selectedFilter) {
        MaintenanceHistoryFilter.ALL -> snapshot.allRecords
        MaintenanceHistoryFilter.SERVICE -> snapshot.serviceHistory
        MaintenanceHistoryFilter.REPAIR -> snapshot.repairHistory
        MaintenanceHistoryFilter.INSPECTION -> snapshot.inspectionHistory
    }

    var timelineMode by remember { mutableStateOf(false) }

    // Chronological order (newest first) for Timeline View with real odometer deltas
    val chronologicalRecords = remember(displayedRecords) {
        displayedRecords.sortedWith(
            compareByDescending<VehicleMaintenanceRecord> { rec ->
                VehicleDateHelper.parseLocalDate(rec.serviceDate)?.toEpochDay() ?: Long.MIN_VALUE
            }.thenByDescending { it.odometerKm }
        )
    }
    val upcomingMilestones = remember(snapshot, currentOdometerKm) {
        ServiceTimelineBuilder.buildUpcomingMilestones(
            snapshot = snapshot,
            currentOdometerKm = currentOdometerKm
        )
    }
    val totalLoggedSpend = remember(displayedRecords) {
        displayedRecords.sumOf { VehicleCareExportFormatter.parseCostAmount(it.costAmount) ?: 0.0 }
    }
    val latestOdometerKm = remember(displayedRecords) {
        displayedRecords.maxOfOrNull { it.odometerKm }?.takeIf { it > 0 }
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("maint_history_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaVehicleMediaGlyphs.wrench(),
                    title = stringResource(R.string.maint_history_title),
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onLogEntryClick(VehicleMaintenanceEntryType.REPAIR)
                        },
                        border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("maint_log_repair_button")
                    ) {
                        Text(text = stringResource(R.string.maint_log_repair_cta), maxLines = 1)
                    }
                    Button(
                        onClick = {
                            playUiClick()
                            onLogEntryClick(VehicleMaintenanceEntryType.SERVICE)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("maint_log_service_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.add(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.vehicle_care_add_maintenance_cta), maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MaintenanceHistoryFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        MaintenanceHistoryFilter.ALL -> snapshot.allRecords.size
                        MaintenanceHistoryFilter.SERVICE -> snapshot.serviceHistory.size
                        MaintenanceHistoryFilter.REPAIR -> snapshot.repairHistory.size
                        MaintenanceHistoryFilter.INSPECTION -> snapshot.inspectionHistory.size
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = {
                            playUiClick()
                            onSelectFilter(filter)
                        },
                        label = { Text(text = "${filter.label} ($count)", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("maint_filter_${filter.name.lowercase()}")
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                FilterChip(
                    selected = !timelineMode,
                    onClick = {
                        playUiClick()
                        timelineMode = false
                    },
                    label = { Text(text = stringResource(R.string.maint_view_list), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("maint_view_list_button")
                )
                FilterChip(
                    selected = timelineMode,
                    onClick = {
                        playUiClick()
                        timelineMode = true
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.history(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(text = stringResource(R.string.maint_view_timeline), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("maint_view_timeline_button")
                )
            }

            if (timelineMode && (displayedRecords.isNotEmpty() || upcomingMilestones.isNotEmpty())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maint_timeline_summary_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ServiceDatePill(
                        label = stringResource(R.string.maint_timeline_upcoming_label),
                        value = upcomingMilestones.size.toString(),
                        accentColor = if (upcomingMilestones.any { it.status == UpcomingServiceStatus.OVERDUE }) {
                            palette.errorCoral
                        } else {
                            palette.warningAmber
                        },
                        testTag = "maint_timeline_upcoming_value",
                        modifier = Modifier.weight(1f)
                    )
                    ServiceDatePill(
                        label = stringResource(R.string.maint_timeline_entries_label),
                        value = displayedRecords.size.toString(),
                        accentColor = palette.accent,
                        testTag = "maint_timeline_entries_value",
                        modifier = Modifier.weight(1f)
                    )
                    ServiceDatePill(
                        label = stringResource(R.string.maint_timeline_spend_label),
                        value = if (totalLoggedSpend > 0.0) {
                            String.format(Locale.US, "₹%,.0f", totalLoggedSpend)
                        } else {
                            "—"
                        },
                        accentColor = palette.statusGreen,
                        testTag = "maint_timeline_spend_value",
                        modifier = Modifier.weight(1f)
                    )
                    ServiceDatePill(
                        label = stringResource(R.string.maint_timeline_latest_odo_label),
                        value = latestOdometerKm?.let { String.format(Locale.US, "%,d km", it) } ?: "—",
                        accentColor = palette.accent,
                        testTag = "maint_timeline_latest_odo_value",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (timelineMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maint_timeline_list")
                ) {
                    if (upcomingMilestones.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.panelElevated.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("maint_timeline_no_upcoming")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.maint_timeline_no_upcoming),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onUpdateServiceDatesClick()
                                    },
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Schedule", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        upcomingMilestones.forEach { milestone ->
                            UpcomingTimelineMilestoneRow(
                                milestone = milestone,
                                onToggleReminder = onToggleReminder,
                                onUpdateServiceDates = onUpdateServiceDatesClick
                            )
                        }
                    }

                    TimelineNowDividerRow(currentOdometerKm = currentOdometerKm)

                    if (chronologicalRecords.isEmpty()) {
                        Text(
                            text = stringResource(R.string.maint_history_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        chronologicalRecords.forEachIndexed { idx, record ->
                            val prior = chronologicalRecords.getOrNull(idx + 1)
                            val odoDelta = if (record.odometerKm > 0 && prior != null && prior.odometerKm > 0 &&
                                record.odometerKm > prior.odometerKm
                            ) {
                                record.odometerKm - prior.odometerKm
                            } else {
                                null
                            }
                            MaintenanceTimelineItemRow(
                                record = record,
                                isLast = idx == chronologicalRecords.lastIndex,
                                odometerDeltaKm = odoDelta,
                                isSampleEntry = snapshot.isUsingDefaultRecords,
                                onEdit = { onEditRecord(record) },
                                onDelete = { onDeleteRecord(record.id) }
                            )
                        }
                    }
                }
            } else if (displayedRecords.isEmpty()) {
                Text(
                    text = stringResource(R.string.maint_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                displayedRecords.forEach { record ->
                    MaintenanceRecordItemRow(
                        record = record,
                        isSampleEntry = snapshot.isUsingDefaultRecords,
                        onEdit = { onEditRecord(record) },
                        onDelete = { onDeleteRecord(record.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MaintenanceTimelineItemRow(
    record: VehicleMaintenanceRecord,
    isLast: Boolean,
    odometerDeltaKm: Int?,
    isSampleEntry: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val nodeColor = when (record.entryType) {
        VehicleMaintenanceEntryType.SERVICE -> palette.statusGreen
        VehicleMaintenanceEntryType.REPAIR -> palette.warningAmber
        VehicleMaintenanceEntryType.INSPECTION -> palette.accent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("maint_timeline_node_${record.id}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(nodeColor, CircleShape)
                    .border(2.dp, palette.backgroundTop, CircleShape)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(vertical = 4.dp)
                        .background(palette.accent.copy(alpha = 0.35f))
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (odometerDeltaKm != null) {
                Text(
                    text = stringResource(R.string.maint_timeline_delta_format, odometerDeltaKm),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.accent
                )
            }
            MaintenanceRecordItemRow(
                record = record,
                isSampleEntry = isSampleEntry,
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun MaintenanceRecordItemRow(
    record: VehicleMaintenanceRecord,
    isSampleEntry: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val badgeColor = when (record.entryType) {
        VehicleMaintenanceEntryType.SERVICE -> palette.statusGreen
        VehicleMaintenanceEntryType.REPAIR -> palette.warningAmber
        VehicleMaintenanceEntryType.INSPECTION -> palette.accent
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.panelElevated.copy(alpha = 0.50f), shape)
            .border(BorderStroke(1.dp, palette.borderSubtle), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("maint_record_${record.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = record.entryType.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val metaParts = buildList {
                if (record.serviceDate.isNotBlank()) add(record.serviceDate)
                if (record.odometerKm > 0) add("${"%,d".format(record.odometerKm)} km")
                if (record.nextDueKm > 0) add("Next: ${"%,d".format(record.nextDueKm)} km")
                if (record.serviceCenter.isNotBlank()) add(record.serviceCenter)
                if (record.costAmount.isNotBlank()) add(record.costAmount)
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (record.partsSummary.isNotBlank()) {
                Text(
                    text = "Parts: ${record.partsSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (record.workPerformed.isNotBlank()) {
                Text(
                    text = "Work: ${record.workPerformed}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (record.notes.isNotBlank()) {
                Text(
                    text = record.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (record.invoiceAttachmentName.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = palette.accentContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Invoice: ${record.invoiceAttachmentName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (!isSampleEntry) {
            IconButton(
                onClick = {
                    playUiClick()
                    onEdit()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("maint_edit_${record.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = "Edit record",
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    playUiClick()
                    onDelete()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("maint_delete_${record.id}")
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

@Composable
internal fun MaintenanceNotesCard(
    notes: String,
    onEditNotesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("maint_notes_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionCardHeader(
                    icon = AutoDeckKiaNavGlyphs.edit(),
                    title = stringResource(R.string.maint_notes_section_title),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditNotesClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("maint_edit_notes_button")
                ) {
                    Text(
                        text = stringResource(R.string.maint_edit_notes_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
            OemHorizontalAccentDivider()
            Text(
                text = notes.ifBlank { stringResource(R.string.maint_notes_empty) },
                style = MaterialTheme.typography.bodyMedium,
                color = if (notes.isBlank()) palette.textSecondary else palette.textPrimary,
                modifier = Modifier.testTag("maint_notes_body")
            )
        }
    }
}
