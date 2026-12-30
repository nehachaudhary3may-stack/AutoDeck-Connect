package com.example.reminders

import androidx.compose.runtime.Immutable
import com.example.data.CoreDocumentKind
import com.example.data.DocumentExpiryStatus
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class ReminderScheduleStage(
    val offsetDays: Long,
    val priority: Int,
    val label: String
) {
    CUSTOM_LEAD_WINDOW(offsetDays = -15L, priority = 1, label = "15 days before expiry"),
    THIRTY_DAYS_BEFORE(offsetDays = -30L, priority = 1, label = "30 days before expiry"),
    SEVEN_DAYS_BEFORE(offsetDays = -7L, priority = 2, label = "7 days before expiry"),
    ONE_DAY_BEFORE(offsetDays = -1L, priority = 3, label = "1 day before expiry"),
    ON_EXPIRY_DATE(offsetDays = 0L, priority = 4, label = "On expiry date"),
    AFTER_EXPIRY(offsetDays = 1L, priority = 5, label = "After expiry")
}

enum class SmartReminderTrigger(val label: String) {
    STARTUP("AutoDeck startup"),
    VEHICLE_CONNECTION("Vehicle connection"),
    BACKGROUND_WORK("Scheduled background check"),
    DEVICE_BOOT("Device boot"),
    CLOCK_OR_TIMEZONE_CHANGED("Clock / time zone change"),
    DOCUMENT_UPDATED("Document updated or renewed")
}

@Immutable
data class ScheduledMilestoneJobSpec(
    val uniqueWorkName: String,
    val documentId: String,
    val documentTitle: String,
    val expiryDate: String,
    val expiryIso: String,
    val stage: ReminderScheduleStage,
    val milestoneDate: LocalDate,
    val triggerAtEpochMs: Long,
    val delayMs: Long
)

@Immutable
data class DueDocumentReminderNotification(
    val dedupeKey: String,
    val notificationId: Int,
    val documentId: String,
    val documentTitle: String,
    val stage: ReminderScheduleStage,
    val daysRemaining: Long,
    val expiryDate: String,
    val expiryIso: String,
    val title: String,
    val message: String,
    val detailMessage: String,
    val isUrgent: Boolean,
    val expiryStatus: DocumentExpiryStatus = when {
        daysRemaining < 0L -> DocumentExpiryStatus.EXPIRED
        daysRemaining == 0L -> DocumentExpiryStatus.EXPIRES_TODAY
        else -> DocumentExpiryStatus.EXPIRING_SOON
    },
    val readableExpiryDate: String = VehicleDateHelper.formatReadableDate(expiryDate),
    val daysSummaryText: String = when {
        daysRemaining < -1L -> "Expired ${abs(daysRemaining)} days ago."
        daysRemaining == -1L -> "Expired 1 day ago."
        daysRemaining == 0L -> "Expires today."
        daysRemaining == 1L -> "1 day remaining."
        else -> "$daysRemaining days remaining."
    },
    val reminderStartDateIso: String = "",
    val reminderDaysBefore: Int = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS
)

@Immutable
data class ReminderLedgerRecord(
    val dedupeKey: String,
    val documentId: String,
    val expiryIso: String,
    val stageName: String,
    val lastDispatchedLocalDateIso: String,
    val lastDispatchedEpochMs: Long
)

@Immutable
data class SmartReminderSnapshot(
    val lastCheckedEpochMs: Long = 0L,
    val lastTrigger: SmartReminderTrigger? = null,
    val lastTriggerDetail: String = "",
    val scheduledMilestoneCount: Int = 0,
    val nextMilestoneSummary: String = "",
    val dueNotificationCount: Int = 0,
    val activeHeadlineMessages: List<String> = emptyList(),
    val dispatchedNotificationsCount: Int = 0,
    val inAppAlertItems: List<DueDocumentReminderNotification> = emptyList(),
    val snoozedDocumentIds: Set<String> = emptySet(),
    val hasNotificationPermission: Boolean = true,
    val notificationsBlockedBySystem: Boolean = false
)

/**
 * Pure, offline Smart Reminder Engine for AutoDeck 2.0.
 *
 * Uses [java.time.LocalDate] and [ZoneId] for all calendar math so leap years (Feb 29),
 * variable month lengths, DST shifts, and car head-unit time zones are calculated accurately
 * without requiring internet connectivity.
 */
object SmartReminderEngine {

    const val WORK_TAG_ALL_REMINDERS = "autodeck_smart_reminders_all"
    const val WORK_TAG_MILESTONE = "autodeck_smart_reminder_milestone"
    const val PERIODIC_WORK_NAME = "autodeck_smart_reminder_periodic_check"
    const val IMMEDIATE_WORK_NAME = "autodeck_smart_reminder_immediate_check"

    /** Re-remind for an already-expired document at most once per 7 local days to prevent spam. */
    const val OVERDUE_REPEAT_COOLDOWN_DAYS = 7L

    /** Temporary snooze duration when user taps "Remind Me Later" (never permanent suppression). */
    const val DEFAULT_SNOOZE_DURATION_MS = 6L * 60L * 60L * 1_000L

    private const val DEFAULT_MILESTONE_HOUR = 8
    private const val DEFAULT_MILESTONE_MINUTE = 0
    private const val NOTIFICATION_BASE_ID = 42_000

    fun stageForDaysRemaining(
        daysRemaining: Long,
        leadDaysBefore: Int = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS
    ): ReminderScheduleStage? {
        val safeLead = leadDaysBefore.coerceIn(
            VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
            VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
        ).toLong()
        return when {
            daysRemaining < 0L -> ReminderScheduleStage.AFTER_EXPIRY
            daysRemaining == 0L -> ReminderScheduleStage.ON_EXPIRY_DATE
            daysRemaining == 1L -> ReminderScheduleStage.ONE_DAY_BEFORE
            daysRemaining in 2L..minOf(7L, safeLead) -> ReminderScheduleStage.SEVEN_DAYS_BEFORE
            daysRemaining in 8L..safeLead -> if (safeLead == 30L) {
                ReminderScheduleStage.THIRTY_DAYS_BEFORE
            } else {
                ReminderScheduleStage.CUSTOM_LEAD_WINDOW
            }
            else -> null
        }
    }

    fun milestoneWorkName(documentId: String, stage: ReminderScheduleStage): String =
        "autodeck_doc_ms_${documentId}_${stage.name}"

    fun allMilestoneWorkNamesForDocument(documentId: String): List<String> =
        ReminderScheduleStage.entries.map { stage -> milestoneWorkName(documentId, stage) }

    fun notificationIdForDocument(documentId: String): Int =
        NOTIFICATION_BASE_ID + (abs(documentId.hashCode()) % 10_000)

    fun formatNotificationTitle(doc: TrackedVehicleDocument, stage: ReminderScheduleStage): String {
        val subject = when (doc.coreKind) {
            CoreDocumentKind.PUC -> "PUC certificate"
            CoreDocumentKind.INSURANCE -> "vehicle insurance"
            CoreDocumentKind.RC_REGISTRATION -> "RC registration"
            CoreDocumentKind.RC_FITNESS -> "fitness certificate"
            null -> doc.title.trim().ifBlank { "vehicle document" }
        }
        return when (stage) {
            ReminderScheduleStage.AFTER_EXPIRY -> "Your $subject has expired!"
            ReminderScheduleStage.ON_EXPIRY_DATE -> "Your $subject expires today!"
            ReminderScheduleStage.ONE_DAY_BEFORE,
            ReminderScheduleStage.SEVEN_DAYS_BEFORE,
            ReminderScheduleStage.CUSTOM_LEAD_WINDOW,
            ReminderScheduleStage.THIRTY_DAYS_BEFORE -> "Your $subject is expiring soon!"
        }
    }

    fun formatReminderMessage(
        doc: TrackedVehicleDocument,
        stage: ReminderScheduleStage,
        daysRemaining: Long
    ): String {
        val upcomingSubject = when (doc.coreKind) {
            CoreDocumentKind.PUC -> "PUC"
            CoreDocumentKind.INSURANCE -> "insurance"
            CoreDocumentKind.RC_REGISTRATION -> "RC registration"
            CoreDocumentKind.RC_FITNESS -> "fitness certificate"
            null -> doc.title.trim().ifBlank { "vehicle document" }
        }
        val expiredSubject = when (doc.coreKind) {
            CoreDocumentKind.PUC -> "PUC certificate"
            CoreDocumentKind.INSURANCE -> "insurance"
            CoreDocumentKind.RC_REGISTRATION -> "RC registration"
            CoreDocumentKind.RC_FITNESS -> "fitness certificate"
            null -> doc.title.trim().ifBlank { "vehicle document" }
        }

        return when (stage) {
            ReminderScheduleStage.AFTER_EXPIRY -> "Your $expiredSubject has expired."
            ReminderScheduleStage.ON_EXPIRY_DATE -> "Your $upcomingSubject expires today (${doc.expiryDate})."
            ReminderScheduleStage.ONE_DAY_BEFORE ->
                "Your $upcomingSubject expires on ${doc.expiryDate}. You have 1 day remaining."
            ReminderScheduleStage.SEVEN_DAYS_BEFORE,
            ReminderScheduleStage.CUSTOM_LEAD_WINDOW,
            ReminderScheduleStage.THIRTY_DAYS_BEFORE ->
                "Your $upcomingSubject expires on ${doc.expiryDate}. You have $daysRemaining days remaining."
        }
    }

    fun formatDetailMessage(
        doc: TrackedVehicleDocument,
        stage: ReminderScheduleStage,
        daysRemaining: Long
    ): String = when (stage) {
        ReminderScheduleStage.AFTER_EXPIRY -> {
            val overdueDays = abs(daysRemaining)
            val dayWord = if (overdueDays == 1L) "day" else "days"
            "Expired $overdueDays $dayWord ago (${doc.expiryDate}). Open Car Information to renew."
        }
        else -> "Reminder window: ${doc.reminderDaysBefore} days before expiry. Tap to open and renew."
    }

    /**
     * Parses dated, incomplete maintenance reminders (oil, battery, tyres, service, custom)
     * and the configured next service date. Never uses placeholder defaults or unparseable text.
     */
    data class MaintenanceReminderTarget(
        val id: String,
        val title: String,
        val category: String,
        val dueDateRaw: String,
        val dueLocalDate: LocalDate,
        val leadDaysBefore: Int
    )

    fun extractDatedMaintenanceTargets(profile: VehicleProfile): List<MaintenanceReminderTarget> {
        val clean = profile.sanitized()
        val leadDays = clean.defaultReminderDaysBefore.coerceIn(
            VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
            VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
        )
        val targets = mutableListOf<MaintenanceReminderTarget>()
        val nextSvcLocal = VehicleDateHelper.parseLocalDate(clean.nextServiceDate)
        if (nextSvcLocal != null) {
            targets.add(
                MaintenanceReminderTarget(
                    id = NEXT_SERVICE_TARGET_ID,
                    title = "Scheduled Vehicle Service",
                    category = "Service",
                    dueDateRaw = clean.nextServiceDate.trim(),
                    dueLocalDate = nextSvcLocal,
                    leadDaysBefore = leadDays
                )
            )
        }
        clean.reminders.forEach { rem ->
            if (rem.isCompleted) return@forEach
            val dueLocal = VehicleDateHelper.parseLocalDate(rem.dueDate) ?: return@forEach
            targets.add(
                MaintenanceReminderTarget(
                    id = "maint_rem_${rem.id}",
                    title = rem.title.trim().ifBlank { "Maintenance Check" },
                    category = rem.category.trim().ifBlank { "Service" },
                    dueDateRaw = rem.dueDate.trim(),
                    dueLocalDate = dueLocal,
                    leadDaysBefore = leadDays
                )
            )
        }
        return targets
    }

    fun hasAnyMaintenanceDueDates(profile: VehicleProfile): Boolean =
        extractDatedMaintenanceTargets(profile).isNotEmpty()

    private fun formatMaintenanceTitle(target: MaintenanceReminderTarget, stage: ReminderScheduleStage): String {
        val subject = target.title.ifBlank { "${target.category} reminder" }
        return when (stage) {
            ReminderScheduleStage.AFTER_EXPIRY -> "$subject is overdue!"
            ReminderScheduleStage.ON_EXPIRY_DATE -> "$subject is due today!"
            ReminderScheduleStage.ONE_DAY_BEFORE,
            ReminderScheduleStage.SEVEN_DAYS_BEFORE,
            ReminderScheduleStage.CUSTOM_LEAD_WINDOW,
            ReminderScheduleStage.THIRTY_DAYS_BEFORE -> "Upcoming: $subject"
        }
    }

    private fun formatMaintenanceMessage(
        target: MaintenanceReminderTarget,
        stage: ReminderScheduleStage,
        daysRemaining: Long
    ): String = when (stage) {
        ReminderScheduleStage.AFTER_EXPIRY -> "${target.title} (${target.category}) was due on ${target.dueDateRaw}."
        ReminderScheduleStage.ON_EXPIRY_DATE -> "${target.title} (${target.category}) is due today (${target.dueDateRaw})."
        ReminderScheduleStage.ONE_DAY_BEFORE -> "${target.title} (${target.category}) is due tomorrow (${target.dueDateRaw})."
        ReminderScheduleStage.SEVEN_DAYS_BEFORE,
        ReminderScheduleStage.CUSTOM_LEAD_WINDOW,
        ReminderScheduleStage.THIRTY_DAYS_BEFORE ->
            "${target.title} (${target.category}) is due on ${target.dueDateRaw}. $daysRemaining days remaining."
    }

    private fun formatMaintenanceDetail(
        target: MaintenanceReminderTarget,
        stage: ReminderScheduleStage,
        daysRemaining: Long
    ): String = when (stage) {
        ReminderScheduleStage.AFTER_EXPIRY -> {
            val overdue = abs(daysRemaining)
            val word = if (overdue == 1L) "day" else "days"
            "Overdue by $overdue $word (${target.dueDateRaw}). Open Vehicle Maintenance to log or update."
        }
        else -> "${target.category} interval reminder • Window: ${target.leadDaysBefore} days before due date."
    }

    const val NEXT_SERVICE_TARGET_ID = "maint_next_service"

    /**
     * Evaluates which tracked documents and dated maintenance reminders currently fall in a
     * reminder stage for the local calendar date at [nowEpochMillis] in [zoneId], filtering out
     * any milestone already dispatched according to [existingLedger] to avoid duplicate alerts.
     */
    fun evaluateDueReminders(
        profile: VehicleProfile,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        existingLedger: Map<String, ReminderLedgerRecord> = emptyMap()
    ): List<DueDocumentReminderNotification> {
        if (!profile.globalExpiryRemindersEnabled) {
            return emptyList()
        }
        val summary = VehicleCareHealthCalculator.computeLocalSummary(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId
        )
        val today = VehicleDateHelper.todayLocalDate(nowEpochMillis, zoneId)
        val result = mutableListOf<DueDocumentReminderNotification>()

        summary.trackedDocuments.forEach { doc ->
            val expiryLocalDate = VehicleDateHelper.parseLocalDate(doc.expiryDate) ?: return@forEach
            val daysRemaining = ChronoUnit.DAYS.between(today, expiryLocalDate)
            val stage = stageForDaysRemaining(daysRemaining, doc.reminderDaysBefore) ?: return@forEach
            val expiryIso = expiryLocalDate.toString()
            val dedupeKey = "${doc.id}|$expiryIso|${stage.name}"

            val existing = existingLedger[dedupeKey]
            val shouldSuppress = if (existing == null) {
                false
            } else if (stage == ReminderScheduleStage.AFTER_EXPIRY) {
                val lastDate = runCatching { LocalDate.parse(existing.lastDispatchedLocalDateIso) }.getOrNull()
                if (lastDate == null) {
                    false
                } else {
                    val daysSinceLast = ChronoUnit.DAYS.between(lastDate, today)
                    daysSinceLast < OVERDUE_REPEAT_COOLDOWN_DAYS
                }
            } else {
                // Strictly once per (doc, expiryDate, milestone stage)
                true
            }

            if (!shouldSuppress) {
                val headline = formatReminderMessage(doc, stage, daysRemaining)
                val reminderStartIso = expiryLocalDate.minusDays(doc.reminderDaysBefore.toLong()).toString()
                val expiryStatus = when {
                    daysRemaining < 0L -> DocumentExpiryStatus.EXPIRED
                    daysRemaining == 0L -> DocumentExpiryStatus.EXPIRES_TODAY
                    else -> DocumentExpiryStatus.EXPIRING_SOON
                }
                result.add(
                    DueDocumentReminderNotification(
                        dedupeKey = dedupeKey,
                        notificationId = notificationIdForDocument(doc.id),
                        documentId = doc.id,
                        documentTitle = doc.title,
                        stage = stage,
                        daysRemaining = daysRemaining,
                        expiryDate = doc.expiryDate,
                        expiryIso = expiryIso,
                        title = formatNotificationTitle(doc, stage),
                        message = headline,
                        detailMessage = formatDetailMessage(doc, stage, daysRemaining),
                        isUrgent = stage == ReminderScheduleStage.AFTER_EXPIRY ||
                            stage == ReminderScheduleStage.ON_EXPIRY_DATE ||
                            stage == ReminderScheduleStage.ONE_DAY_BEFORE,
                        expiryStatus = expiryStatus,
                        readableExpiryDate = VehicleDateHelper.formatReadableLocalDate(expiryLocalDate),
                        reminderStartDateIso = reminderStartIso,
                        reminderDaysBefore = doc.reminderDaysBefore
                    )
                )
            }
        }

        // Include dated, incomplete maintenance reminders (oil, battery, tyres, service) & next service date
        extractDatedMaintenanceTargets(profile).forEach { target ->
            val daysRemaining = ChronoUnit.DAYS.between(today, target.dueLocalDate)
            val stage = stageForDaysRemaining(daysRemaining, target.leadDaysBefore) ?: return@forEach
            val expiryIso = target.dueLocalDate.toString()
            val dedupeKey = "${target.id}|$expiryIso|${stage.name}"

            val existing = existingLedger[dedupeKey]
            val shouldSuppress = if (existing == null) {
                false
            } else if (stage == ReminderScheduleStage.AFTER_EXPIRY) {
                val lastDate = runCatching { LocalDate.parse(existing.lastDispatchedLocalDateIso) }.getOrNull()
                lastDate != null && ChronoUnit.DAYS.between(lastDate, today) < OVERDUE_REPEAT_COOLDOWN_DAYS
            } else {
                true
            }

            if (!shouldSuppress) {
                val reminderStartIso = target.dueLocalDate.minusDays(target.leadDaysBefore.toLong()).toString()
                val expiryStatus = when {
                    daysRemaining < 0L -> DocumentExpiryStatus.EXPIRED
                    daysRemaining == 0L -> DocumentExpiryStatus.EXPIRES_TODAY
                    else -> DocumentExpiryStatus.EXPIRING_SOON
                }
                val daysSummary = when {
                    daysRemaining < -1L -> "Overdue by ${abs(daysRemaining)} days."
                    daysRemaining == -1L -> "Overdue by 1 day."
                    daysRemaining == 0L -> "Due today."
                    daysRemaining == 1L -> "1 day remaining."
                    else -> "$daysRemaining days remaining."
                }
                result.add(
                    DueDocumentReminderNotification(
                        dedupeKey = dedupeKey,
                        notificationId = notificationIdForDocument(target.id),
                        documentId = target.id,
                        documentTitle = target.title,
                        stage = stage,
                        daysRemaining = daysRemaining,
                        expiryDate = target.dueDateRaw,
                        expiryIso = expiryIso,
                        title = formatMaintenanceTitle(target, stage),
                        message = formatMaintenanceMessage(target, stage, daysRemaining),
                        detailMessage = formatMaintenanceDetail(target, stage, daysRemaining),
                        isUrgent = stage == ReminderScheduleStage.AFTER_EXPIRY ||
                            stage == ReminderScheduleStage.ON_EXPIRY_DATE ||
                            stage == ReminderScheduleStage.ONE_DAY_BEFORE,
                        expiryStatus = expiryStatus,
                        readableExpiryDate = VehicleDateHelper.formatReadableLocalDate(target.dueLocalDate),
                        daysSummaryText = daysSummary,
                        reminderStartDateIso = reminderStartIso,
                        reminderDaysBefore = target.leadDaysBefore
                    )
                )
            }
        }

        return result.sortedWith(
            compareByDescending<DueDocumentReminderNotification> { it.stage.priority }
                .thenBy { it.daysRemaining }
        )
    }

    /**
     * Computes future background schedule points (30d before, 7d before, 1d before,
     * on expiry date, and +1d after expiry) in the device's local timezone at [DEFAULT_MILESTONE_HOUR]:00.
     */
    fun buildFutureMilestoneSchedule(
        profile: VehicleProfile,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        triggerHour: Int = DEFAULT_MILESTONE_HOUR,
        triggerMinute: Int = DEFAULT_MILESTONE_MINUTE
    ): List<ScheduledMilestoneJobSpec> {
        if (!profile.globalExpiryRemindersEnabled) {
            return emptyList()
        }
        val summary = VehicleCareHealthCalculator.computeLocalSummary(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId
        )
        val specs = mutableListOf<ScheduledMilestoneJobSpec>()

        summary.trackedDocuments.forEach { doc ->
            val expiryLocalDate = VehicleDateHelper.parseLocalDate(doc.expiryDate) ?: return@forEach
            val expiryIso = expiryLocalDate.toString()
            val leadDays = doc.reminderDaysBefore.coerceIn(
                VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
                VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
            ).toLong()

            val leadStage = when (leadDays) {
                30L -> ReminderScheduleStage.THIRTY_DAYS_BEFORE
                7L -> ReminderScheduleStage.SEVEN_DAYS_BEFORE
                else -> ReminderScheduleStage.CUSTOM_LEAD_WINDOW
            }
            val stageOffsets = linkedMapOf<ReminderScheduleStage, Long>(
                leadStage to -leadDays,
                ReminderScheduleStage.ONE_DAY_BEFORE to -1L,
                ReminderScheduleStage.ON_EXPIRY_DATE to 0L,
                ReminderScheduleStage.AFTER_EXPIRY to 1L
            )
            if (leadDays > 7L) {
                stageOffsets[ReminderScheduleStage.SEVEN_DAYS_BEFORE] = -7L
            }

            stageOffsets.forEach { (stage, offsetDays) ->
                val milestoneDate = expiryLocalDate.plusDays(offsetDays)
                val triggerEpoch = VehicleDateHelper.computeLocalTriggerEpochMillis(
                    targetLocalDate = milestoneDate,
                    hour = triggerHour,
                    minute = triggerMinute,
                    zoneId = zoneId
                )
                val delayMs = triggerEpoch - nowEpochMillis
                if (delayMs > 0L) {
                    specs.add(
                        ScheduledMilestoneJobSpec(
                            uniqueWorkName = milestoneWorkName(doc.id, stage),
                            documentId = doc.id,
                            documentTitle = doc.title,
                            expiryDate = doc.expiryDate,
                            expiryIso = expiryIso,
                            stage = stage,
                            milestoneDate = milestoneDate,
                            triggerAtEpochMs = triggerEpoch,
                            delayMs = delayMs
                        )
                    )
                }
            }
        }

        // Schedule future WorkManager milestone jobs for dated maintenance reminders & next service date
        extractDatedMaintenanceTargets(profile).forEach { target ->
            val expiryIso = target.dueLocalDate.toString()
            val leadDays = target.leadDaysBefore.toLong()
            val leadStage = when (leadDays) {
                30L -> ReminderScheduleStage.THIRTY_DAYS_BEFORE
                7L -> ReminderScheduleStage.SEVEN_DAYS_BEFORE
                else -> ReminderScheduleStage.CUSTOM_LEAD_WINDOW
            }
            val stageOffsets = linkedMapOf<ReminderScheduleStage, Long>(
                leadStage to -leadDays,
                ReminderScheduleStage.ONE_DAY_BEFORE to -1L,
                ReminderScheduleStage.ON_EXPIRY_DATE to 0L,
                ReminderScheduleStage.AFTER_EXPIRY to 1L
            )
            if (leadDays > 7L) {
                stageOffsets[ReminderScheduleStage.SEVEN_DAYS_BEFORE] = -7L
            }
            stageOffsets.forEach { (stage, offsetDays) ->
                val milestoneDate = target.dueLocalDate.plusDays(offsetDays)
                val triggerEpoch = VehicleDateHelper.computeLocalTriggerEpochMillis(
                    targetLocalDate = milestoneDate,
                    hour = triggerHour,
                    minute = triggerMinute,
                    zoneId = zoneId
                )
                val delayMs = triggerEpoch - nowEpochMillis
                if (delayMs > 0L) {
                    specs.add(
                        ScheduledMilestoneJobSpec(
                            uniqueWorkName = milestoneWorkName(target.id, stage),
                            documentId = target.id,
                            documentTitle = target.title,
                            expiryDate = target.dueDateRaw,
                            expiryIso = expiryIso,
                            stage = stage,
                            milestoneDate = milestoneDate,
                            triggerAtEpochMs = triggerEpoch,
                            delayMs = delayMs
                        )
                    )
                }
            }
        }

        return specs.sortedBy { it.triggerAtEpochMs }
    }

    fun allTrackedDocumentIds(profile: VehicleProfile): Set<String> {
        val summary = VehicleCareHealthCalculator.computeLocalSummary(profile)
        return summary.trackedDocuments.map { it.id }.toSet()
    }

    fun allTrackedAlertTargetIds(profile: VehicleProfile): Set<String> =
        allTrackedDocumentIds(profile) + extractDatedMaintenanceTargets(profile).map { it.id }.toSet()
}
