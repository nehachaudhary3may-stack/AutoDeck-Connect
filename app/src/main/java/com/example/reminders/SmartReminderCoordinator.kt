package com.example.reminders

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.LauncherPreferencesRepository
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Central coordinator for AutoDeck's offline Smart Reminder Engine.
 *
 * Bridges:
 * - AutoDeck startup checks
 * - Vehicle connection triggers (Bluetooth A2DP/HFP/ACL, USB drive mount, Android Auto/CarPlay, ACC wake)
 * - Periodic and milestone-scheduled WorkManager jobs (surviving device reboot and app restart)
 * - Document renewal / profile update cancellation & rescheduling
 */
object SmartReminderCoordinator {

    const val LOG_TAG = "AutoDeckReminders"

    private val mutex = Mutex()
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(SmartReminderSnapshot())
    val snapshot: StateFlow<SmartReminderSnapshot> = _snapshot.asStateFlow()

    fun ensurePeriodicWorkScheduled(context: Context) {
        val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        val offlineConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        val periodicRequest = PeriodicWorkRequestBuilder<DocumentReminderWorker>(
            12, TimeUnit.HOURS
        )
            .setConstraints(offlineConstraints)
            .addTag(SmartReminderEngine.WORK_TAG_ALL_REMINDERS)
            .setInputData(
                Data.Builder()
                    .putString(DocumentReminderWorker.KEY_TRIGGER_NAME, SmartReminderTrigger.BACKGROUND_WORK.name)
                    .build()
            )
            .build()

        wm.enqueueUniquePeriodicWork(
            SmartReminderEngine.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )
    }

    fun enqueueImmediateBackgroundCheck(
        context: Context,
        trigger: SmartReminderTrigger,
        detail: String = ""
    ) {
        val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        ensurePeriodicWorkScheduled(context)
        val request = OneTimeWorkRequestBuilder<DocumentReminderWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build()
            )
            .addTag(SmartReminderEngine.WORK_TAG_ALL_REMINDERS)
            .setInputData(
                Data.Builder()
                    .putString(DocumentReminderWorker.KEY_TRIGGER_NAME, trigger.name)
                    .putString(DocumentReminderWorker.KEY_TRIGGER_DETAIL, detail)
                    .build()
            )
            .build()

        wm.enqueueUniqueWork(
            SmartReminderEngine.IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun onAutoDeckStartedAsync(context: Context, profile: VehicleProfile) {
        val appCtx = context.applicationContext
        backgroundScope.launch {
            ensurePeriodicWorkScheduled(appCtx)
            evaluateAndSchedule(
                context = appCtx,
                profile = profile,
                trigger = SmartReminderTrigger.STARTUP,
                triggerDetail = "Launcher started"
            )
        }
    }

    fun onVehicleConnectionEventAsync(context: Context, connectionDetail: String) {
        val appCtx = context.applicationContext
        backgroundScope.launch {
            val profile = runCatching {
                LauncherPreferencesRepository(appCtx).currentPreferences().vehicleProfile
            }.getOrNull() ?: return@launch
            if (!profile.isConfigured &&
                !VehicleDateHelper.hasAnyDocumentExpiryDates(profile) &&
                !SmartReminderEngine.hasAnyMaintenanceDueDates(profile)
            ) return@launch
            ensurePeriodicWorkScheduled(appCtx)
            evaluateAndSchedule(
                context = appCtx,
                profile = profile,
                trigger = SmartReminderTrigger.VEHICLE_CONNECTION,
                triggerDetail = connectionDetail
            )
        }
    }

    fun onDocumentRenewedOrUpdatedAsync(
        context: Context,
        updatedProfile: VehicleProfile,
        renewedDocumentId: String
    ) {
        val appCtx = context.applicationContext
        backgroundScope.launch {
            cancelObsoleteRemindersForDocument(appCtx, renewedDocumentId)
            ensurePeriodicWorkScheduled(appCtx)
            evaluateAndSchedule(
                context = appCtx,
                profile = updatedProfile,
                trigger = SmartReminderTrigger.DOCUMENT_UPDATED,
                triggerDetail = "Renewed $renewedDocumentId"
            )
        }
    }

    fun onDocumentDeletedAsync(
        context: Context,
        updatedProfile: VehicleProfile,
        deletedDocumentId: String
    ) {
        val appCtx = context.applicationContext
        backgroundScope.launch {
            cancelObsoleteRemindersForDocument(appCtx, deletedDocumentId)
            evaluateAndSchedule(
                context = appCtx,
                profile = updatedProfile,
                trigger = SmartReminderTrigger.DOCUMENT_UPDATED,
                triggerDetail = "Removed $deletedDocumentId"
            )
        }
    }

    fun onProfileSavedAsync(context: Context, updatedProfile: VehicleProfile) {
        val appCtx = context.applicationContext
        backgroundScope.launch {
            ensurePeriodicWorkScheduled(appCtx)
            evaluateAndSchedule(
                context = appCtx,
                profile = updatedProfile,
                trigger = SmartReminderTrigger.DOCUMENT_UPDATED,
                triggerDetail = "Vehicle profile saved"
            )
        }
    }

    fun onProfileResetAsync(context: Context) {
        val appCtx = context.applicationContext
        backgroundScope.launch {
            mutex.withLock {
                val ledgerStore = SmartReminderLedgerStore(appCtx)
                val knownIds = ledgerStore.readKnownDocumentIds()
                DocumentReminderNotifier.cancelAll(appCtx, knownIds)
                runCatching {
                    WorkManager.getInstance(appCtx).cancelAllWorkByTag(SmartReminderEngine.WORK_TAG_ALL_REMINDERS)
                }
                ledgerStore.clearAll()
                _snapshot.value = SmartReminderSnapshot()
            }
        }
    }

    /**
     * Temporarily snoozes the alert for [documentId] for [durationMs] (default 6 hours),
     * cancelling its current OS notification and hiding it from [snapshot.inAppAlertItems]
     * without permanently suppressing future alerts.
     */
    fun snoozeDocument(
        context: Context,
        documentId: String,
        durationMs: Long = SmartReminderEngine.DEFAULT_SNOOZE_DURATION_MS,
        nowEpochMillis: Long = System.currentTimeMillis(),
        persistSynchronously: Boolean = false
    ) {
        val appCtx = context.applicationContext
        val untilMs = nowEpochMillis + durationMs.coerceAtLeast(60_000L)
        SmartReminderLedgerStore(appCtx).snoozeDocument(
            documentId = documentId,
            untilEpochMillis = untilMs,
            synchronous = persistSynchronously
        )
        DocumentReminderNotifier.cancelForDocument(appCtx, documentId)
        val current = _snapshot.value
        val updatedSnoozed = current.snoozedDocumentIds + documentId
        _snapshot.value = current.copy(
            snoozedDocumentIds = updatedSnoozed,
            inAppAlertItems = current.inAppAlertItems.filterNot { it.documentId == documentId }
        )
        Log.d(
            LOG_TAG,
            "Snoozed document $documentId until epochMs=$untilMs (durationMs=$durationMs)"
        )
    }

    fun cancelObsoleteRemindersForDocument(context: Context, documentId: String) {
        val appCtx = context.applicationContext
        DocumentReminderNotifier.cancelForDocument(appCtx, documentId)
        SmartReminderLedgerStore(appCtx).clearForDocument(documentId)
        val wm = runCatching { WorkManager.getInstance(appCtx) }.getOrNull() ?: return
        SmartReminderEngine.allMilestoneWorkNamesForDocument(documentId).forEach { workName ->
            wm.cancelUniqueWork(workName)
        }
    }

    suspend fun evaluateAndSchedule(
        context: Context,
        profile: VehicleProfile,
        trigger: SmartReminderTrigger,
        triggerDetail: String = "",
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DueDocumentReminderNotification> = mutex.withLock {
        val appCtx = context.applicationContext
        val ledgerStore = SmartReminderLedgerStore(appCtx)
        val todayLocal = VehicleDateHelper.todayLocalDate(nowEpochMillis, zoneId)
        val hasPerm = DocumentReminderNotifier.hasNotificationPermission(appCtx)
        val systemNotifEnabled = DocumentReminderNotifier.areSystemNotificationsEnabled(appCtx)
        val hasAnyDates = VehicleDateHelper.hasAnyDocumentExpiryDates(profile) ||
            SmartReminderEngine.hasAnyMaintenanceDueDates(profile)

        Log.d(
            LOG_TAG,
            "Check started: trigger=${trigger.name} detail='$triggerDetail' todayLocal=$todayLocal zone=$zoneId configured=${profile.isConfigured} hasDates=$hasAnyDates remindersEnabled=${profile.globalExpiryRemindersEnabled} postPerm=$hasPerm sysNotif=$systemNotifEnabled"
        )

        if (!profile.isConfigured && !hasAnyDates) {
            Log.d(LOG_TAG, "Skipping check: profile unconfigured and no dated documents found.")
            return@withLock emptyList()
        }

        if (!profile.globalExpiryRemindersEnabled) {
            val knownIds = ledgerStore.readKnownDocumentIds()
            DocumentReminderNotifier.cancelAll(appCtx, knownIds)
            runCatching {
                WorkManager.getInstance(appCtx).cancelAllWorkByTag(SmartReminderEngine.WORK_TAG_MILESTONE)
            }
            _snapshot.value = SmartReminderSnapshot(
                lastCheckedEpochMs = nowEpochMillis,
                lastTrigger = trigger,
                lastTriggerDetail = "Global expiry reminders disabled",
                scheduledMilestoneCount = 0,
                nextMilestoneSummary = "Reminders paused",
                dueNotificationCount = 0,
                activeHeadlineMessages = emptyList(),
                inAppAlertItems = emptyList(),
                snoozedDocumentIds = emptySet(),
                hasNotificationPermission = hasPerm,
                notificationsBlockedBySystem = !systemNotifEnabled
            )
            return@withLock emptyList()
        }

        // 1. Prune ledger entries, snoozes, OS notifications & jobs for deleted/changed expiry dates
        val activeExpiries = buildActiveExpiryMap(profile, nowEpochMillis, zoneId)
        val previousIds = ledgerStore.readKnownDocumentIds()
        val removedIds = previousIds - activeExpiries.keys
        val changedIds = ledgerStore.retainActiveDocumentsAndExpiries(activeExpiries)
        (removedIds + changedIds).forEach { obsoleteId ->
            DocumentReminderNotifier.cancelForDocument(appCtx, obsoleteId)
            cancelWorkNamesForDoc(appCtx, obsoleteId)
            Log.d(LOG_TAG, "Cancelled obsolete reminders/notifications for doc=$obsoleteId")
        }
        ledgerStore.writeKnownDocumentIds(activeExpiries.keys)

        // Log per-document calculation details for internal debugging
        val summary = com.example.data.VehicleCareHealthCalculator.computeLocalSummary(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId
        )
        summary.trackedDocuments.forEach { doc ->
            Log.d(
                LOG_TAG,
                "Doc check: id=${doc.id} rawExpiry='${doc.expiryDate}' reminderStart=${doc.reminderStartDate} leadDays=${doc.reminderDaysBefore} daysRemaining=${doc.daysRemaining} status=${doc.status}"
            )
        }

        // 2. Schedule future WorkManager milestone checks (lead window, 7d, 1d, 0d, +1d)
        val futureJobs = SmartReminderEngine.buildFutureMilestoneSchedule(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId
        )
        rescheduleMilestoneJobs(appCtx, activeExpiries.keys, futureJobs)

        // 3. Evaluate due reminders against ledger & active snoozes
        val snoozedIds = ledgerStore.readActiveSnoozedDocumentIds(nowEpochMillis)
        val existingLedger = ledgerStore.readLedger()
        val dueItems = SmartReminderEngine.evaluateDueReminders(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId,
            existingLedger = existingLedger
        ).filterNot { it.documentId in snoozedIds }

        var postedItems: List<DueDocumentReminderNotification> = emptyList()
        if (dueItems.isNotEmpty()) {
            postedItems = DocumentReminderNotifier.postReminderNotificationsAndReturnPosted(appCtx, dueItems)
            if (postedItems.isNotEmpty()) {
                // Only record items that actually posted so denied permissions never permanently suppress alerts!
                ledgerStore.recordDispatched(
                    notifications = postedItems,
                    todayLocalDate = todayLocal,
                    nowEpochMillis = nowEpochMillis
                )
            }
        }

        // 4. Always build active in-app alerts (independent of OS notification permission!)
        val allCurrentActive = SmartReminderEngine.evaluateDueReminders(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId,
            existingLedger = emptyMap()
        )
        val visibleInAppAlerts = allCurrentActive.filterNot { it.documentId in snoozedIds }

        val nextMilestoneText = futureJobs.firstOrNull()?.let { next ->
            "${next.documentTitle}: ${next.stage.label} (${VehicleDateHelper.formatLocalDate(next.milestoneDate)})"
        } ?: ""

        val headlines = allCurrentActive.map { it.message }
        ledgerStore.saveLastCheckMetadata(nowEpochMillis, trigger.name, headlines)

        Log.d(
            LOG_TAG,
            "Check complete: dueNew=${dueItems.size} postedOS=${postedItems.size} activeTotal=${allCurrentActive.size} inAppVisible=${visibleInAppAlerts.size} snoozed=${snoozedIds.size} futureJobs=${futureJobs.size}"
        )

        _snapshot.value = SmartReminderSnapshot(
            lastCheckedEpochMs = nowEpochMillis,
            lastTrigger = trigger,
            lastTriggerDetail = triggerDetail,
            scheduledMilestoneCount = futureJobs.size,
            nextMilestoneSummary = nextMilestoneText,
            dueNotificationCount = allCurrentActive.size,
            activeHeadlineMessages = headlines,
            dispatchedNotificationsCount = _snapshot.value.dispatchedNotificationsCount + postedItems.size,
            inAppAlertItems = visibleInAppAlerts,
            snoozedDocumentIds = snoozedIds,
            hasNotificationPermission = hasPerm,
            notificationsBlockedBySystem = !systemNotifEnabled
        )

        postedItems
    }

    private fun buildActiveExpiryMap(
        profile: VehicleProfile,
        nowEpochMillis: Long,
        zoneId: ZoneId
    ): Map<String, String> {
        val summary = com.example.data.VehicleCareHealthCalculator.computeLocalSummary(
            profile = profile,
            nowEpochMillis = nowEpochMillis,
            zoneId = zoneId
        )
        val map = linkedMapOf<String, String>()
        summary.trackedDocuments.forEach { doc ->
            val parsed = VehicleDateHelper.parseLocalDate(doc.expiryDate)
            if (parsed != null) {
                map[doc.id] = parsed.toString()
            }
        }
        SmartReminderEngine.extractDatedMaintenanceTargets(profile).forEach { target ->
            map[target.id] = target.dueLocalDate.toString()
        }
        return map
    }

    private fun rescheduleMilestoneJobs(
        context: Context,
        activeDocIds: Set<String>,
        futureJobs: List<ScheduledMilestoneJobSpec>
    ) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        val activeWorkNames = futureJobs.mapTo(hashSetOf()) { it.uniqueWorkName }

        // Cancel any milestone work for active docs whose milestone date is no longer in the future
        activeDocIds.forEach { docId ->
            SmartReminderEngine.allMilestoneWorkNamesForDocument(docId).forEach { candidateName ->
                if (candidateName !in activeWorkNames) {
                    wm.cancelUniqueWork(candidateName)
                }
            }
        }

        val offlineConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        futureJobs.forEach { spec ->
            val request = OneTimeWorkRequestBuilder<DocumentReminderWorker>()
                .setInitialDelay(spec.delayMs.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
                .setConstraints(offlineConstraints)
                .addTag(SmartReminderEngine.WORK_TAG_ALL_REMINDERS)
                .addTag(SmartReminderEngine.WORK_TAG_MILESTONE)
                .addTag("doc_${spec.documentId}")
                .setInputData(
                    Data.Builder()
                        .putString(DocumentReminderWorker.KEY_TRIGGER_NAME, SmartReminderTrigger.BACKGROUND_WORK.name)
                        .putString(DocumentReminderWorker.KEY_TRIGGER_DETAIL, "${spec.documentTitle} (${spec.stage.label})")
                        .build()
                )
                .build()

            wm.enqueueUniqueWork(
                spec.uniqueWorkName,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    private fun cancelWorkNamesForDoc(context: Context, docId: String) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        SmartReminderEngine.allMilestoneWorkNamesForDocument(docId).forEach { name ->
            wm.cancelUniqueWork(name)
        }
    }
}
