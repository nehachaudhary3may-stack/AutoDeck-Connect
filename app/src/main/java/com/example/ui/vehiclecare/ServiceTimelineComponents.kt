package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VehicleDateHelper
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleMaintenanceSnapshot
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class UpcomingServiceStatus(val label: String) {
    OVERDUE("Overdue"),
    DUE_SOON("Due Soon"),
    UPCOMING("Upcoming"),
    UNSCHEDULED("Scheduled (km/note)")
}

enum class UpcomingMilestoneKind {
    NEXT_SERVICE_DATE,
    REMINDER,
    ODOMETER_INTERVAL
}

@Immutable
data class UpcomingServiceMilestone(
    val id: String,
    val title: String,
    val category: String,
    val dateText: String,
    val dueKm: Int = 0,
    val statusText: String,
    val status: UpcomingServiceStatus,
    val kind: UpcomingMilestoneKind,
    val sourceReminderId: String? = null,
    val sortEpochDay: Long = Long.MAX_VALUE
)

object ServiceTimelineBuilder {

    /**
     * Combines upcoming Vehicle Care service date, incomplete service reminders, and
     * odometer-based next-due intervals into a single chronologically sorted list.
     * Never fabricates dates or claims live ECU diagnostics.
     */
    fun buildUpcomingMilestones(
        snapshot: VehicleMaintenanceSnapshot,
        currentOdometerKm: Int,
        today: LocalDate = LocalDate.now()
    ): List<UpcomingServiceMilestone> {
        val items = mutableListOf<UpcomingServiceMilestone>()

        // 1. Scheduled Next Service Date from Vehicle Care
        val nextDateRaw = snapshot.nextServiceDate.trim()
        if (nextDateRaw.isNotBlank()) {
            val parsed = VehicleDateHelper.parseLocalDate(nextDateRaw)
            if (parsed != null) {
                val days = ChronoUnit.DAYS.between(today, parsed)
                val (status, text) = classifyDayDelta(days)
                items.add(
                    UpcomingServiceMilestone(
                        id = "upcoming_next_service",
                        title = "Scheduled Periodic Service",
                        category = "Service",
                        dateText = nextDateRaw,
                        statusText = text,
                        status = status,
                        kind = UpcomingMilestoneKind.NEXT_SERVICE_DATE,
                        sortEpochDay = parsed.toEpochDay()
                    )
                )
            } else {
                items.add(
                    UpcomingServiceMilestone(
                        id = "upcoming_next_service",
                        title = "Scheduled Periodic Service",
                        category = "Service",
                        dateText = nextDateRaw,
                        statusText = nextDateRaw,
                        status = UpcomingServiceStatus.UNSCHEDULED,
                        kind = UpcomingMilestoneKind.NEXT_SERVICE_DATE
                    )
                )
            }
        }

        // 2. Active (incomplete) Vehicle Care reminders
        snapshot.allReminders
            .filterNot { it.isCompleted }
            .forEach { rem ->
                val rawDue = rem.dueDate.trim()
                val parsed = VehicleDateHelper.parseLocalDate(rawDue)
                val (status, text, sortDay) = if (parsed != null) {
                    val days = ChronoUnit.DAYS.between(today, parsed)
                    val (s, t) = classifyDayDelta(days)
                    Triple(s, t, parsed.toEpochDay())
                } else {
                    Triple(
                        UpcomingServiceStatus.UNSCHEDULED,
                        rawDue.ifBlank { "No due date set" },
                        Long.MAX_VALUE - 10L
                    )
                }
                items.add(
                    UpcomingServiceMilestone(
                        id = "upcoming_rem_${rem.id}",
                        title = rem.title.ifBlank { "Service Reminder" },
                        category = rem.category.ifBlank { "Reminder" },
                        dateText = rawDue,
                        statusText = text,
                        status = status,
                        kind = UpcomingMilestoneKind.REMINDER,
                        sourceReminderId = rem.id,
                        sortEpochDay = sortDay
                    )
                )
            }

        // 3. Odometer next-due intervals recorded on past services (only latest per title to avoid clutter)
        val latestNextDueByTitle = snapshot.allRecords
            .filter { it.nextDueKm > 0 }
            .sortedByDescending {
                VehicleDateHelper.parseLocalDate(it.serviceDate)?.toEpochDay() ?: Long.MIN_VALUE
            }
            .distinctBy { it.title.trim().lowercase(Locale.US) }

        latestNextDueByTitle.forEach { rec ->
            val targetKm = rec.nextDueKm
            val statusAndText = if (currentOdometerKm > 0) {
                val remaining = targetKm - currentOdometerKm
                when {
                    remaining < 0 -> UpcomingServiceStatus.OVERDUE to
                        "Overdue by ${String.format(Locale.US, "%,d", -remaining)} km"
                    remaining <= 1000 -> UpcomingServiceStatus.DUE_SOON to
                        "Due in ${String.format(Locale.US, "%,d", remaining)} km"
                    else -> UpcomingServiceStatus.UPCOMING to
                        "Due in ${String.format(Locale.US, "%,d", remaining)} km"
                }
            } else {
                UpcomingServiceStatus.UNSCHEDULED to
                    "Target: ${String.format(Locale.US, "%,d", targetKm)} km"
            }

            items.add(
                UpcomingServiceMilestone(
                    id = "upcoming_odo_${rec.id}",
                    title = "Next: ${rec.title}",
                    category = rec.entryType.label,
                    dateText = "At ${String.format(Locale.US, "%,d", targetKm)} km",
                    dueKm = targetKm,
                    statusText = statusAndText.second,
                    status = statusAndText.first,
                    kind = UpcomingMilestoneKind.ODOMETER_INTERVAL,
                    sortEpochDay = Long.MAX_VALUE - 5L
                )
            )
        }

        return items.sortedWith(
            compareBy<UpcomingServiceMilestone> {
                when (it.status) {
                    UpcomingServiceStatus.OVERDUE -> 0
                    UpcomingServiceStatus.DUE_SOON -> 1
                    UpcomingServiceStatus.UPCOMING -> 2
                    UpcomingServiceStatus.UNSCHEDULED -> 3
                }
            }.thenBy { it.sortEpochDay }
                .thenBy { if (it.dueKm > 0) it.dueKm else Int.MAX_VALUE }
        )
    }

    private fun classifyDayDelta(daysUntilDue: Long): Pair<UpcomingServiceStatus, String> = when {
        daysUntilDue < 0L -> UpcomingServiceStatus.OVERDUE to
            if (daysUntilDue == -1L) "Overdue by 1 day" else "Overdue by ${-daysUntilDue} days"
        daysUntilDue == 0L -> UpcomingServiceStatus.DUE_SOON to "Due today"
        daysUntilDue <= 14L -> UpcomingServiceStatus.DUE_SOON to
            if (daysUntilDue == 1L) "Due tomorrow" else "Due in $daysUntilDue days"
        else -> UpcomingServiceStatus.UPCOMING to "Due in $daysUntilDue days"
    }
}

@Composable
internal fun UpcomingTimelineMilestoneRow(
    milestone: UpcomingServiceMilestone,
    onToggleReminder: (String) -> Unit,
    onUpdateServiceDates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val statusColor = when (milestone.status) {
        UpcomingServiceStatus.OVERDUE -> palette.errorCoral
        UpcomingServiceStatus.DUE_SOON -> palette.warningAmber
        UpcomingServiceStatus.UPCOMING -> palette.accent
        UpcomingServiceStatus.UNSCHEDULED -> palette.textSecondary
    }
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("maint_upcoming_node_${milestone.id}"),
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
                    .border(2.5.dp, statusColor, CircleShape)
                    .background(palette.backgroundTop, CircleShape)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .padding(vertical = 4.dp)
                    .background(statusColor.copy(alpha = 0.35f))
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
                .clip(shape)
                .background(statusColor.copy(alpha = 0.10f), shape)
                .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.42f)), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = milestone.status.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = milestone.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        milestone.dateText.takeIf { it.isNotBlank() && it != milestone.statusText },
                        milestone.statusText
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (milestone.status == UpcomingServiceStatus.OVERDUE) palette.errorCoral else palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when (milestone.kind) {
                UpcomingMilestoneKind.REMINDER -> {
                    val remId = milestone.sourceReminderId
                    if (remId != null) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onToggleReminder(remId)
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("maint_upcoming_done_$remId")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.check(),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Done", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                UpcomingMilestoneKind.NEXT_SERVICE_DATE -> {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onUpdateServiceDates()
                        },
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("maint_upcoming_update_date_btn")
                    ) {
                        Text(text = "Update", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                UpcomingMilestoneKind.ODOMETER_INTERVAL -> Unit
            }
        }
    }
}

@Composable
internal fun TimelineNowDividerRow(
    currentOdometerKm: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("maint_timeline_today_divider"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(palette.accent, CircleShape)
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = palette.accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
        ) {
            Text(
                text = if (currentOdometerKm > 0) {
                    "Today • ${String.format(Locale.US, "%,d km", currentOdometerKm)}"
                } else {
                    "Today"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(palette.accent.copy(alpha = 0.35f))
        )
    }
}

@Composable
internal fun DeleteMaintenanceRecordDialog(
    record: VehicleMaintenanceRecord,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.maint_delete_confirm_title),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.maint_delete_confirm_desc,
                    record.title,
                    record.serviceDate.ifBlank { "unscheduled date" }
                ),
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("maint_delete_confirm_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("maint_delete_confirm_dialog")
    )
}
