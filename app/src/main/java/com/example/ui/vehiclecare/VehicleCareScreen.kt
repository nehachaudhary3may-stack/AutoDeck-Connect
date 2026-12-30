package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemTopStatusBar
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@Composable
fun VehicleCareScreen(
    systemStatus: SystemStatusState,
    vehicleProfile: VehicleProfile,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    onLauncherSettingsClick: () -> Unit,
    onEditFullProfileClick: () -> Unit,
    onUpdateDocumentExpiry: (TrackedVehicleDocument, String) -> Unit,
    onAddCustomDocument: (String, String) -> Unit,
    onDeleteCustomDocument: (String) -> Unit,
    onUpdateColour: (String) -> Unit = {},
    onUpdateOdometer: (Int) -> Unit = {},
    onAddMaintenance: (title: String, serviceDate: String, odometerKm: Int, nextDueKm: Int, notes: String) -> Unit = { _, _, _, _, _ -> },
    onDeleteMaintenance: (String) -> Unit = {},
    onAddReminder: (title: String, dueDate: String, category: String) -> Unit = { _, _, _ -> },
    onToggleReminder: (String) -> Unit = {},
    onDeleteReminder: (String) -> Unit = {},
    onOpenDocumentCentreClick: () -> Unit = {},
    onOpenInfoMaintenanceClick: () -> Unit = {},
    onOpenBudgetClick: () -> Unit = {},
    onOpenMileageClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val summary = remember(vehicleProfile) {
        VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
    }
    val showcase = remember(vehicleProfile) {
        VehicleCareHealthCalculator.resolveShowcaseDisplay(vehicleProfile)
    }
    val selectedPaint = remember(showcase.colour) {
        VehiclePaintCatalog.resolveFromName(showcase.colour)
    }

    var documentPendingDatePick by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var showAddDocumentDialog by remember { mutableStateOf(false) }
    var showEditOdometerDialog by remember { mutableStateOf(false) }
    var showAddMaintenanceDialog by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("vehicle_care_screen")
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

            // Header Row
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
                        .testTag("vehicle_care_back_button")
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
                        text = stringResource(R.string.vehicle_care_screen_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${showcase.fullTitle} • ${showcase.colour} • ${showcase.fuelType.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("vehicle_care_header_subtitle")
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = {
                        playUiClick()
                        onOpenDocumentCentreClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_header_doc_centre_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.doc_centre_open_cta), maxLines = 1)
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenInfoMaintenanceClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_header_info_maint_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.wrench(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.vehicle_info_maint_open_cta), maxLines = 1)
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenBudgetClick()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_header_budget_button")
                ) {
                    Text(text = stringResource(R.string.vehicle_care_open_budget), maxLines = 1)
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenMileageClick()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_header_mileage_button")
                ) {
                    Text(text = stringResource(R.string.vehicle_care_open_mileage), maxLines = 1)
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onEditFullProfileClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vehicle_care_edit_profile_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.vehicle_care_edit_full_profile), maxLines = 1)
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                val surroundCenterLayout = maxWidth >= 860.dp

                if (surroundCenterLayout) {
                    // Wide Automotive Cockpit Layout:
                    // Left Cards (Vehicle Details + Ownership) | Central 3D Creta | Right Cards (Documents + Maintenance + Reminders)
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.26f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VehicleDetailsCard(
                                display = showcase,
                                selectedPaint = selectedPaint,
                                onEditOdometerClick = { showEditOdometerDialog = true }
                            )
                            OwnershipInfoCard(
                                profile = vehicleProfile,
                                onEditProfileClick = onEditFullProfileClick
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        InteractiveVehicle3DStage(
                            vehicleTitle = showcase.fullTitle,
                            vehicleSubtitle = "${showcase.fuelType.label} • ${"%,d km".format(showcase.odometerKm)}",
                            selectedPaint = selectedPaint,
                            onSelectPaint = { paint -> onUpdateColour(paint.displayName) },
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxHeight()
                                .padding(bottom = 6.dp)
                        )

                        Column(
                            modifier = Modifier
                                .weight(0.26f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VehicleDocumentsCard(
                                summary = summary,
                                onPickDateForDoc = { documentPendingDatePick = it },
                                onAddCustomDocClick = { showAddDocumentDialog = true },
                                onDeleteCustomDoc = onDeleteCustomDocument,
                                onOpenDocumentCentreClick = onOpenDocumentCentreClick
                            )
                            VehicleMaintenanceCard(
                                records = showcase.maintenanceRecords,
                                onAddMaintenanceClick = { showAddMaintenanceDialog = true },
                                onDeleteMaintenance = onDeleteMaintenance
                            )
                            VehicleRemindersCard(
                                reminders = showcase.reminders,
                                onToggleReminder = onToggleReminder,
                                onAddReminderClick = { showAddReminderDialog = true },
                                onDeleteReminder = onDeleteReminder
                            )
                            Spacer(modifier = Modifier.height(6.dp))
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
                        InteractiveVehicle3DStage(
                            vehicleTitle = showcase.fullTitle,
                            vehicleSubtitle = "${showcase.fuelType.label} • ${"%,d km".format(showcase.odometerKm)}",
                            selectedPaint = selectedPaint,
                            onSelectPaint = { paint -> onUpdateColour(paint.displayName) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                        )
                        VehicleDetailsCard(
                            display = showcase,
                            selectedPaint = selectedPaint,
                            onEditOdometerClick = { showEditOdometerDialog = true }
                        )
                        VehicleDocumentsCard(
                            summary = summary,
                            onPickDateForDoc = { documentPendingDatePick = it },
                            onAddCustomDocClick = { showAddDocumentDialog = true },
                            onDeleteCustomDoc = onDeleteCustomDocument,
                            onOpenDocumentCentreClick = onOpenDocumentCentreClick
                        )
                        VehicleMaintenanceCard(
                            records = showcase.maintenanceRecords,
                            onAddMaintenanceClick = { showAddMaintenanceDialog = true },
                            onDeleteMaintenance = onDeleteMaintenance
                        )
                        VehicleRemindersCard(
                            reminders = showcase.reminders,
                            onToggleReminder = onToggleReminder,
                            onAddReminderClick = { showAddReminderDialog = true },
                            onDeleteReminder = onDeleteReminder
                        )
                        OwnershipInfoCard(
                            profile = vehicleProfile,
                            onEditProfileClick = onEditFullProfileClick
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }

    documentPendingDatePick?.let { targetDoc ->
        DocumentDateUpdateDialog(
            document = targetDoc,
            onDismiss = { documentPendingDatePick = null },
            onConfirmDate = { formattedDate ->
                onUpdateDocumentExpiry(targetDoc, formattedDate)
                documentPendingDatePick = null
            }
        )
    }

    if (showAddDocumentDialog) {
        AddCustomDocumentDialog(
            onDismiss = { showAddDocumentDialog = false },
            onAdd = { name, expiry ->
                onAddCustomDocument(name, expiry)
                showAddDocumentDialog = false
            }
        )
    }

    if (showEditOdometerDialog) {
        EditOdometerDialog(
            initialKm = showcase.odometerKm,
            onDismiss = { showEditOdometerDialog = false },
            onConfirmKm = { km ->
                onUpdateOdometer(km)
                showEditOdometerDialog = false
            }
        )
    }

    if (showAddMaintenanceDialog) {
        AddMaintenanceDialog(
            currentOdometerKm = showcase.odometerKm,
            onDismiss = { showAddMaintenanceDialog = false },
            onAdd = { title, date, odo, nextKm, notes ->
                onAddMaintenance(title, date, odo, nextKm, notes)
                showAddMaintenanceDialog = false
            }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            onDismiss = { showAddReminderDialog = false },
            onAdd = { title, dueDate, category ->
                onAddReminder(title, dueDate, category)
                showAddReminderDialog = false
            }
        )
    }
}
