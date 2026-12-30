package com.example.ui.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.DocumentExpiryStatus
import com.example.reminders.BreakTimerState
import com.example.reminders.DrivingReminderCategory
import com.example.reminders.DrivingReminderCentreConfig
import com.example.reminders.DrivingReminderHistoryEntry
import com.example.reminders.DrivingReminderHistoryOutcome
import com.example.reminders.DrivingReminderItem
import com.example.reminders.DrivingReminderPriority
import com.example.reminders.DrivingReminderSchedulerMath
import com.example.reminders.DueDocumentReminderNotification
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DrivingMotionSafetyBanner(
    isVehicleMoving: Boolean,
    speedKmh: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isVehicleMoving) {
            palette.warningAmber.copy(alpha = 0.14f)
        } else {
            palette.panelElevated.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            1.dp,
            if (isVehicleMoving) palette.warningAmber.copy(alpha = 0.55f) else palette.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driving_reminder_motion_banner")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                contentDescription = null,
                tint = if (isVehicleMoving) palette.warningAmber else palette.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isVehicleMoving) {
                    stringResource(R.string.driving_reminder_motion_moving, speedKmh)
                } else {
                    stringResource(R.string.driving_reminder_motion_parked)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isVehicleMoving) palette.textPrimary else palette.textSecondary
            )
        }
    }
}

@Composable
fun NotificationStatusBanner(
    hasNotificationPermission: Boolean,
    notificationsBlockedBySystem: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hasNotificationPermission && !notificationsBlockedBySystem) return
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.warningAmber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driving_reminder_notif_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
                contentDescription = null,
                tint = palette.warningAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (!hasNotificationPermission) {
                    stringResource(R.string.driving_reminder_notif_missing)
                } else {
                    stringResource(R.string.driving_reminder_notif_blocked)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    playUiClick()
                    if (!hasNotificationPermission) onRequestPermission() else onOpenSettings()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driving_reminder_notif_action")
            ) {
                Text(
                    text = if (!hasNotificationPermission) "Enable" else "Settings",
                    color = palette.warningAmber,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BreakTimerCard(
    breakTimer: BreakTimerState,
    nowEpochMillis: Long,
    onStartOrResume: (Int) -> Unit,
    onPause: () -> Unit,
    onReset: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val elapsedMs = breakTimer.elapsedMillisAt(nowEpochMillis)
    val remainingMs = breakTimer.remainingMillisAt(nowEpochMillis)
    val progress = breakTimer.progressFractionAt(nowEpochMillis)
    val isDue = breakTimer.isBreakDueAt(nowEpochMillis)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(
            1.dp,
            if (isDue) palette.warningAmber.copy(alpha = 0.7f) else palette.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driving_break_timer_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            (if (isDue) palette.warningAmber else palette.accent).copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                        contentDescription = null,
                        tint = if (isDue) palette.warningAmber else palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.driving_reminder_break_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.driving_reminder_break_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (isDue) "Break Due" else "Remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDue) palette.warningAmber else palette.textSecondary
                    )
                    Text(
                        text = DrivingReminderSchedulerMath.formatDurationClock(remainingMs),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isDue) palette.warningAmber else palette.textPrimary,
                        modifier = Modifier.testTag("driving_break_remaining_text")
                    )
                }
                Text(
                    text = "Elapsed: ${DrivingReminderSchedulerMath.formatDurationClock(elapsedMs)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = if (isDue) palette.warningAmber else palette.accent,
                trackColor = palette.panelElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DrivingReminderCentreConfig.BREAK_INTERVAL_PRESETS_MIN.forEach { min ->
                    FilterChip(
                        selected = breakTimer.intervalMinutes == min,
                        onClick = {
                            playUiClick()
                            if (breakTimer.isRunning) onStartOrResume(min) else onReset(min)
                        },
                        label = { Text(DrivingReminderSchedulerMath.formatIntervalMinutes(min)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driving_break_interval_$min")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        if (breakTimer.isRunning) onPause() else onStartOrResume(breakTimer.intervalMinutes)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("driving_break_start_pause_button")
                ) {
                    Text(
                        text = when {
                            breakTimer.isRunning -> "Pause"
                            elapsedMs > 0L -> "Resume"
                            else -> "Start Timer"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onReset(breakTimer.intervalMinutes)
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("driving_break_reset_button")
                ) {
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
fun DrivingReminderItemCard(
    item: DrivingReminderItem,
    masterEnabled: Boolean,
    nowEpochMillis: Long,
    onToggle: (Boolean) -> Unit,
    onMarkDone: () -> Unit,
    onSnooze: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val isSnoozed = item.isSnoozedAt(nowEpochMillis)
    val isHighPriority = item.priority == DrivingReminderPriority.HIGH
    val scheduleText = DrivingReminderSchedulerMath.formatScheduleSummary(item)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (item.enabled && masterEnabled) palette.panelMid else palette.panelMid.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (isHighPriority && item.enabled && masterEnabled) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driving_reminder_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent.copy(alpha = if (item.enabled && masterEnabled) 0.16f else 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(item.category),
                        contentDescription = null,
                        tint = if (item.enabled && masterEnabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isHighPriority) {
                            BadgePill("High", palette.warningAmber)
                        }
                        if (isSnoozed) {
                            BadgePill("Snoozed", palette.accentSoft)
                        }
                    }
                    Text(
                        text = "${item.category.label} • $scheduleText",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = item.enabled,
                    enabled = masterEnabled,
                    onCheckedChange = {
                        playUiClick()
                        onToggle(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent
                    ),
                    modifier = Modifier.testTag("driving_reminder_toggle_${item.id}")
                )
            }

            if (item.notes.isNotBlank()) {
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = { playUiClick(); onMarkDone() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driving_reminder_done_${item.id}")
                    ) {
                        Text("Done", color = palette.accent, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { playUiClick(); onSnooze() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driving_reminder_snooze_${item.id}")
                    ) {
                        Text("Snooze 1h", color = palette.textSecondary)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { playUiClick(); onEdit() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driving_reminder_edit_${item.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.edit(),
                            contentDescription = "Edit reminder",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { playUiClick(); onDelete() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("driving_reminder_delete_${item.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = "Delete reminder",
                            tint = palette.errorCoral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleCareAlertCard(
    alert: DueDocumentReminderNotification,
    isSnoozed: Boolean,
    onOpenTarget: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val statusColor = when (alert.expiryStatus) {
        DocumentExpiryStatus.EXPIRED, DocumentExpiryStatus.EXPIRES_TODAY -> palette.errorCoral
        DocumentExpiryStatus.EXPIRING_SOON -> palette.warningAmber
        else -> palette.accent
    }
    val statusLabel = when (alert.expiryStatus) {
        DocumentExpiryStatus.EXPIRED -> "Expired"
        DocumentExpiryStatus.EXPIRES_TODAY -> "Due Today"
        DocumentExpiryStatus.EXPIRING_SOON -> "Due Soon"
        else -> "Active"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("vehicle_care_alert_card_${alert.documentId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (alert.documentId.startsWith("maint_")) {
                        AutoDeckKiaVehicleMediaGlyphs.wrench()
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.document()
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = alert.documentTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                BadgePill(if (isSnoozed) "Snoozed" else statusLabel, if (isSnoozed) palette.accentSoft else statusColor)
            }
            Text(
                text = "${alert.readableExpiryDate} • ${alert.daysSummaryText}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { playUiClick(); onOpenTarget() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        if (alert.documentId.startsWith("maint_")) "Open Maintenance" else "View Document",
                        color = palette.textPrimary
                    )
                }
                if (!isSnoozed) {
                    TextButton(
                        onClick = { playUiClick(); onSnooze() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Snooze 6h", color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun ReminderHistoryRow(
    entry: DrivingReminderHistoryEntry,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val stamp = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(entry.timestampEpochMs))
    val outcomeColor = when (entry.outcome) {
        DrivingReminderHistoryOutcome.COMPLETED -> palette.accent
        DrivingReminderHistoryOutcome.DEFERRED_MOVING -> palette.warningAmber
        DrivingReminderHistoryOutcome.NOTIFICATION_BLOCKED -> palette.errorCoral
        else -> palette.accentSoft
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driving_history_row_${entry.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = categoryIcon(entry.category),
                contentDescription = null,
                tint = outcomeColor,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(stamp)
                        if (entry.detail.isNotBlank()) {
                            append(" • ")
                            append(entry.detail)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BadgePill(entry.outcome.label, outcomeColor)
        }
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1
        )
    }
}

fun categoryIcon(category: DrivingReminderCategory): ImageVector = when (category) {
    DrivingReminderCategory.BREAK -> AutoDeckKiaVehicleMediaGlyphs.clock()
    DrivingReminderCategory.DOCUMENT -> AutoDeckKiaVehicleMediaGlyphs.document()
    DrivingReminderCategory.SERVICING -> AutoDeckKiaVehicleMediaGlyphs.wrench()
    DrivingReminderCategory.SAFETY_CHECK -> AutoDeckKiaNavGlyphs.shield(filled = true)
    DrivingReminderCategory.FUEL_TOLL -> AutoDeckKiaVehicleMediaGlyphs.fuel()
    DrivingReminderCategory.CUSTOM -> AutoDeckKiaVehicleMediaGlyphs.bell(muted = false)
}
