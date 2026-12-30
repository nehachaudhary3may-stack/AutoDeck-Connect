package com.example.ui.reminders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.data.VehicleProfile
import com.example.reminders.BreakTimerState
import com.example.reminders.DrivingReminderCentreConfig
import com.example.reminders.DrivingReminderHistoryEntry
import com.example.reminders.DrivingReminderItem
import com.example.reminders.SmartReminderEngine
import com.example.reminders.SmartReminderSnapshot
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.video.DrivingSafetyState
import kotlinx.coroutines.delay

enum class DrivingReminderTab(val labelRes: Int) {
    CHECKS(R.string.driving_reminder_tab_checks),
    VEHICLE_CARE(R.string.driving_reminder_tab_vehicle),
    HISTORY(R.string.driving_reminder_tab_history)
}

@Composable
fun DrivingReminderCentreScreen(
    config: DrivingReminderCentreConfig,
    vehicleProfile: VehicleProfile,
    smartReminderSnapshot: SmartReminderSnapshot,
    breakTimer: BreakTimerState,
    history: List<DrivingReminderHistoryEntry>,
    drivingSafety: DrivingSafetyState,
    onBack: () -> Unit,
    onSetDrivingRemindersEnabled: (Boolean) -> Unit,
    onSetGlobalExpiryRemindersEnabled: (Boolean) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onUpsertReminder: (DrivingReminderItem) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onCompleteReminder: (String) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onStartOrResumeBreakTimer: (Int) -> Unit,
    onPauseBreakTimer: () -> Unit,
    onResetBreakTimer: (Int?) -> Unit,
    onCheckNow: () -> Unit,
    onSnoozeVehicleCareAlert: (String) -> Unit,
    onOpenDocumentCentre: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onClearHistory: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableStateOf(DrivingReminderTab.CHECKS) }
    var editingItem by remember { mutableStateOf<DrivingReminderItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<DrivingReminderItem?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    var nowEpochMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(breakTimer.isRunning) {
        nowEpochMillis = System.currentTimeMillis()
        while (breakTimer.isRunning) {
            delay(1_000L)
            nowEpochMillis = System.currentTimeMillis()
        }
    }

    val vehicleCareAlerts = remember(vehicleProfile, smartReminderSnapshot) {
        if (smartReminderSnapshot.inAppAlertItems.isNotEmpty()) {
            smartReminderSnapshot.inAppAlertItems
        } else {
            SmartReminderEngine.evaluateDueReminders(
                profile = vehicleProfile,
                existingLedger = emptyMap()
            )
        }
    }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("driving_reminder_centre_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { playUiClick(); onBack() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driving_reminder_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.driving_reminder_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.driving_reminder_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { playUiClick(); onCheckNow() },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driving_reminder_check_now_button")
            ) {
                Text(stringResource(R.string.driving_reminder_check_now), maxLines = 1)
            }
            Button(
                onClick = {
                    playUiClick()
                    editingItem = null
                    showCreateDialog = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driving_reminder_add_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.driving_reminder_add), maxLines = 1)
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

        // Summary & Control Column
        val overviewColumn: @Composable () -> Unit = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DrivingMotionSafetyBanner(
                    isVehicleMoving = drivingSafety.isVehicleMoving,
                    speedKmh = drivingSafety.speedKmh
                )
                NotificationStatusBanner(
                    hasNotificationPermission = smartReminderSnapshot.hasNotificationPermission,
                    notificationsBlockedBySystem = smartReminderSnapshot.notificationsBlockedBySystem,
                    onRequestPermission = onRequestNotificationPermission,
                    onOpenSettings = onOpenNotificationSettings
                )
                BreakTimerCard(
                    breakTimer = breakTimer,
                    nowEpochMillis = nowEpochMillis,
                    onStartOrResume = onStartOrResumeBreakTimer,
                    onPause = onPauseBreakTimer,
                    onReset = onResetBreakTimer
                )
                // Master Enable / Disable toggles
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToggleSettingRow(
                            title = "Driving & Break Reminders",
                            subtitle = "${config.reminders.count { it.enabled }} of ${config.reminders.size} checks enabled",
                            checked = config.drivingRemindersEnabled,
                            onCheckedChange = onSetDrivingRemindersEnabled,
                            testTag = "driving_master_toggle"
                        )
                        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
                        ToggleSettingRow(
                            title = "Vehicle Care Expiry Reminders",
                            subtitle = "PUC, insurance, RC & dated maintenance",
                            checked = vehicleProfile.globalExpiryRemindersEnabled,
                            onCheckedChange = onSetGlobalExpiryRemindersEnabled,
                            testTag = "vehicle_care_master_toggle"
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.driving_reminder_offline_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        }

        // Right / Tabbed Details Column
        val tabbedContentColumn: @Composable () -> Unit = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrivingReminderTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { playUiClick(); selectedTab = tab },
                            label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("driving_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                when (selectedTab) {
                    DrivingReminderTab.CHECKS -> {
                        if (config.reminders.isEmpty()) {
                            EmptyMessageCard(stringResource(R.string.driving_reminder_empty_checks))
                        } else {
                            config.reminders.forEach { item ->
                                DrivingReminderItemCard(
                                    item = item,
                                    masterEnabled = config.drivingRemindersEnabled,
                                    nowEpochMillis = nowEpochMillis,
                                    onToggle = { enabled -> onToggleReminder(item.id, enabled) },
                                    onMarkDone = { onCompleteReminder(item.id) },
                                    onSnooze = { onSnoozeReminder(item.id) },
                                    onEdit = {
                                        editingItem = item
                                        showCreateDialog = true
                                    },
                                    onDelete = { pendingDeleteItem = item }
                                )
                            }
                        }
                    }

                    DrivingReminderTab.VEHICLE_CARE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { playUiClick(); onOpenDocumentCentre() },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("driving_open_glovebox_button")
                            ) {
                                Text(stringResource(R.string.driving_reminder_open_documents), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { playUiClick(); onOpenMaintenance() },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("driving_open_maintenance_button")
                            ) {
                                Text(stringResource(R.string.driving_reminder_open_maintenance), maxLines = 1)
                            }
                        }
                        if (vehicleCareAlerts.isEmpty()) {
                            EmptyMessageCard(stringResource(R.string.driving_reminder_empty_vehicle))
                        } else {
                            vehicleCareAlerts.forEach { alert ->
                                VehicleCareAlertCard(
                                    alert = alert,
                                    isSnoozed = alert.documentId in smartReminderSnapshot.snoozedDocumentIds,
                                    onOpenTarget = {
                                        if (alert.documentId.startsWith("maint_")) {
                                            onOpenMaintenance()
                                        } else {
                                            onOpenDocumentCentre()
                                        }
                                    },
                                    onSnooze = { onSnoozeVehicleCareAlert(alert.documentId) }
                                )
                            }
                        }
                    }

                    DrivingReminderTab.HISTORY -> {
                        if (history.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { playUiClick(); showClearHistoryDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("driving_clear_history_button")
                                ) {
                                    Text(
                                        stringResource(R.string.driving_reminder_clear_history),
                                        color = palette.errorCoral
                                    )
                                }
                            }
                        }
                        if (history.isEmpty()) {
                            EmptyMessageCard(stringResource(R.string.driving_reminder_empty_history))
                        } else {
                            history.forEach { entry ->
                                ReminderHistoryRow(entry = entry)
                            }
                        }
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val availableWidth = maxWidth
            if (availableWidth >= 780.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        overviewColumn()
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        tabbedContentColumn()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    overviewColumn()
                    tabbedContentColumn()
                }
            }
        }
    }

    if (showCreateDialog) {
        DrivingReminderEditorDialog(
            existing = editingItem,
            onDismiss = {
                showCreateDialog = false
                editingItem = null
            },
            onSave = onUpsertReminder
        )
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = palette.panelTop,
            title = { Text(stringResource(R.string.driving_reminder_delete_confirm_title), color = palette.textPrimary) },
            text = {
                Text(
                    stringResource(R.string.driving_reminder_delete_confirm_body, target.title),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReminder(target.id)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.errorCoral)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = palette.panelTop,
            title = { Text(stringResource(R.string.driving_reminder_clear_history), color = palette.textPrimary) },
            text = {
                Text(stringResource(R.string.driving_reminder_clear_history_confirm), color = palette.textSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.errorCoral)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = { playUiClick(); onCheckedChange(it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun EmptyMessageCard(message: String) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            modifier = Modifier.padding(16.dp)
        )
    }
}
