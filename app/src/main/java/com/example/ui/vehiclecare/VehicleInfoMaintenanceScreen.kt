package com.example.ui.vehiclecare

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.data.MaintenanceHistoryFilter
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceTracker
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemTopStatusBar
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@Composable
fun VehicleInfoMaintenanceScreen(
    systemStatus: SystemStatusState,
    vehicleProfile: VehicleProfile,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    onLauncherSettingsClick: () -> Unit,
    onEditFullProfileClick: () -> Unit,
    onUpdateOdometer: (Int) -> Unit,
    onUpdateServiceDates: (lastServiceDate: String, nextServiceDate: String) -> Unit,
    onUpdateMaintenanceNotes: (String) -> Unit,
    onAddDetailedMaintenance: (
        title: String,
        serviceDate: String,
        odometerKm: Int,
        nextDueKm: Int,
        notes: String,
        entryType: VehicleMaintenanceEntryType,
        serviceCenter: String,
        costAmount: String
    ) -> Unit,
    onDeleteMaintenance: (String) -> Unit,
    onAddReminder: (title: String, dueDate: String, category: String) -> Unit,
    onToggleReminder: (String) -> Unit,
    onSaveMaintenanceRecord: ((com.example.data.VehicleMaintenanceRecord) -> Unit)? = null,
    onImportInvoiceAttachment: suspend (android.net.Uri) -> com.example.data.DocumentAttachmentImportResult = {
        com.example.data.DocumentAttachmentImportResult.Error("Attachment storage unavailable")
    },
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val showcase = remember(vehicleProfile) {
        VehicleCareHealthCalculator.resolveShowcaseDisplay(vehicleProfile)
    }
    val snapshot = remember(vehicleProfile) {
        VehicleMaintenanceTracker.buildSnapshot(vehicleProfile)
    }
    val selectedPaint = remember(showcase.colour) {
        VehiclePaintCatalog.resolveFromName(showcase.colour)
    }

    var historyFilter by remember { mutableStateOf(MaintenanceHistoryFilter.ALL) }
    var showOdometerDialog by remember { mutableStateOf(false) }
    var showServiceDatesDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    var pendingLogDialog by remember { mutableStateOf<Pair<VehicleMaintenanceEntryType, String>?>(null) }
    var editingRecord by remember { mutableStateOf<com.example.data.VehicleMaintenanceRecord?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<com.example.data.VehicleMaintenanceRecord?>(null) }
    var pendingReminderDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("vehicle_info_maintenance_screen")
    ) {
        ThemeDecorativeBackground(
            palette = palette,
            intensity = 0.65f,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            OemTopStatusBar(
                systemStatus = systemStatus,
                onHomeClick = onBack,
                onLauncherSettingsClick = onLauncherSettingsClick,
                onBluetoothClick = onBluetoothClick,
                isHomeHighlighted = false
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_info_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.vehicle_info_maint_screen_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${showcase.fullTitle} • ${vehicleProfile.registrationNumber.ifBlank { showcase.colour }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                val isWide = maxWidth >= 820.dp
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DetailedVehicleInformationCard(
                                profile = vehicleProfile,
                                showcase = showcase,
                                selectedPaint = selectedPaint,
                                onEditProfileClick = onEditFullProfileClick,
                                onUpdateOdometerClick = { showOdometerDialog = true }
                            )
                            MaintenanceNotesCard(
                                notes = snapshot.maintenanceNotes,
                                onEditNotesClick = { showNotesDialog = true }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ServiceScheduleAndInspectionsCard(
                                snapshot = snapshot,
                                onUpdateServiceDatesClick = { showServiceDatesDialog = true },
                                onToggleReminder = onToggleReminder,
                                onQuickAddReminder = { cat, title ->
                                    pendingReminderDialog = cat to title
                                },
                                onQuickLogInspection = { type, title ->
                                    pendingLogDialog = type to title
                                }
                            )
                            ServiceAndRepairHistoryCard(
                                snapshot = snapshot,
                                selectedFilter = historyFilter,
                                onSelectFilter = { historyFilter = it },
                                onLogEntryClick = { type -> pendingLogDialog = type to "" },
                                onEditRecord = { rec -> editingRecord = rec },
                                onDeleteRecord = { id ->
                                    pendingDeleteRecord = snapshot.allRecords.firstOrNull { it.id == id }
                                },
                                currentOdometerKm = showcase.odometerKm,
                                onToggleReminder = onToggleReminder,
                                onUpdateServiceDatesClick = { showServiceDatesDialog = true }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DetailedVehicleInformationCard(
                            profile = vehicleProfile,
                            showcase = showcase,
                            selectedPaint = selectedPaint,
                            onEditProfileClick = onEditFullProfileClick,
                            onUpdateOdometerClick = { showOdometerDialog = true }
                        )
                        ServiceScheduleAndInspectionsCard(
                            snapshot = snapshot,
                            onUpdateServiceDatesClick = { showServiceDatesDialog = true },
                            onToggleReminder = onToggleReminder,
                            onQuickAddReminder = { cat, title ->
                                pendingReminderDialog = cat to title
                            },
                            onQuickLogInspection = { type, title ->
                                pendingLogDialog = type to title
                            }
                        )
                        ServiceAndRepairHistoryCard(
                            snapshot = snapshot,
                            selectedFilter = historyFilter,
                            onSelectFilter = { historyFilter = it },
                            onLogEntryClick = { type -> pendingLogDialog = type to "" },
                            onEditRecord = { rec -> editingRecord = rec },
                            onDeleteRecord = { id ->
                                pendingDeleteRecord = snapshot.allRecords.firstOrNull { it.id == id }
                            },
                            currentOdometerKm = showcase.odometerKm,
                            onToggleReminder = onToggleReminder,
                            onUpdateServiceDatesClick = { showServiceDatesDialog = true }
                        )
                        MaintenanceNotesCard(
                            notes = snapshot.maintenanceNotes,
                            onEditNotesClick = { showNotesDialog = true }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        if (showOdometerDialog) {
            EditOdometerDialog(
                initialKm = showcase.odometerKm,
                onDismiss = { showOdometerDialog = false },
                onConfirmKm = { km ->
                    onUpdateOdometer(km)
                    showOdometerDialog = false
                }
            )
        }

        if (showServiceDatesDialog) {
            ServiceDatesDialog(
                initialLastServiceDate = snapshot.lastServiceDate,
                initialNextServiceDate = snapshot.nextServiceDate,
                onDismiss = { showServiceDatesDialog = false },
                onSave = { lastDate, nextDate ->
                    onUpdateServiceDates(lastDate, nextDate)
                    showServiceDatesDialog = false
                }
            )
        }

        if (showNotesDialog) {
            MaintenanceNotesDialog(
                initialNotes = snapshot.maintenanceNotes,
                onDismiss = { showNotesDialog = false },
                onSave = { updatedNotes ->
                    onUpdateMaintenanceNotes(updatedNotes)
                    showNotesDialog = false
                }
            )
        }

        pendingLogDialog?.let { (entryType, presetTitle) ->
            AddMaintenanceDialog(
                currentOdometerKm = showcase.odometerKm,
                initialEntryType = entryType,
                initialTitle = presetTitle,
                onDismiss = { pendingLogDialog = null },
                onImportInvoiceAttachment = onImportInvoiceAttachment,
                onSaveRecord = onSaveMaintenanceRecord?.let { saver ->
                    { rec ->
                        saver(rec)
                        pendingLogDialog = null
                    }
                },
                onAddDetailed = { title, date, odo, nextKm, notes, type, center, cost ->
                    onAddDetailedMaintenance(title, date, odo, nextKm, notes, type, center, cost)
                    pendingLogDialog = null
                }
            )
        }

        editingRecord?.let { existing ->
            AddMaintenanceDialog(
                currentOdometerKm = existing.odometerKm.takeIf { it > 0 } ?: showcase.odometerKm,
                initialEntryType = existing.entryType,
                initialTitle = existing.title,
                editingRecord = existing,
                onDismiss = { editingRecord = null },
                onImportInvoiceAttachment = onImportInvoiceAttachment,
                onSaveRecord = { updated ->
                    if (onSaveMaintenanceRecord != null) {
                        onSaveMaintenanceRecord(updated)
                    } else {
                        onAddDetailedMaintenance(
                            updated.title,
                            updated.serviceDate,
                            updated.odometerKm,
                            updated.nextDueKm,
                            updated.notes,
                            updated.entryType,
                            updated.serviceCenter,
                            updated.costAmount
                        )
                    }
                    editingRecord = null
                }
            )
        }

        pendingReminderDialog?.let { (cat, presetTitle) ->
            AddReminderDialog(
                initialCategory = cat,
                initialTitle = presetTitle,
                onDismiss = { pendingReminderDialog = null },
                onAdd = { title, due, category ->
                    onAddReminder(title, due, category)
                    pendingReminderDialog = null
                }
            )
        }

        pendingDeleteRecord?.let { target ->
            DeleteMaintenanceRecordDialog(
                record = target,
                onConfirmDelete = {
                    onDeleteMaintenance(target.id)
                    pendingDeleteRecord = null
                },
                onDismiss = { pendingDeleteRecord = null }
            )
        }
    }
}
