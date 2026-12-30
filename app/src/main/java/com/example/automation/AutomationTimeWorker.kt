package com.example.automation

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.LauncherPreferencesRepository
import com.example.drivemode.DrivingModeId
import com.example.ui.theme.AutoDeckThemeId

/**
 * Offline Jetpack WorkManager worker that executes scheduled daily automation rules.
 *
 * - Runs safely without violating Android 10 background activity launch (BAL) restrictions:
 *   direct DataStore updates (Theme / Driving Mode) execute immediately, while UI-only actions
 *   (Open Screen, Brightness, Notice) are queued safely for the next active launcher session.
 * - Logs exact success or error entries into [SmartAutomationStore] and reschedules the next day.
 */
class AutomationTimeWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val ruleId = inputData.getString(KEY_RULE_ID) ?: return Result.success()
        val store = SmartAutomationStore(applicationContext)
        val rules = store.loadRules()
        val rule = rules.firstOrNull { it.id == ruleId } ?: return Result.success()
        if (!rule.isEnabled || rule.triggerType != AutomationTriggerType.SCHEDULED_TIME) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        var succeeded = true
        var resultMessage: String

        try {
            when (rule.actionType) {
                AutomationActionType.APPLY_THEME -> {
                    val themeId = AutoDeckThemeId.fromKey(rule.actionParam)
                    LauncherPreferencesRepository(applicationContext).setThemeId(themeId)
                    resultMessage = "Applied theme ${themeId.displayName} via WorkManager."
                }
                AutomationActionType.APPLY_DRIVING_MODE -> {
                    val modeId = DrivingModeId.fromKey(rule.actionParam)
                    store.enqueuePendingCommand(
                        AutomationPendingCommand(rule.id, rule.name, rule.actionType, rule.actionParam, rule.actionMessage, now)
                    )
                    resultMessage = "Queued Driving Mode ${modeId.title} for next active AutoDeck session."
                }
                AutomationActionType.OPEN_SCREEN,
                AutomationActionType.SET_BRIGHTNESS,
                AutomationActionType.SHOW_CONNECTIVITY_STATUS,
                AutomationActionType.SHOW_NOTICE,
                AutomationActionType.REFRESH_USB_MEDIA -> {
                    store.enqueuePendingCommand(
                        AutomationPendingCommand(rule.id, rule.name, rule.actionType, rule.actionParam, rule.actionMessage, now)
                    )
                    resultMessage = "Scheduled action queued safely (Android 10 restricts background UI launches)."
                }
            }
        } catch (ex: Exception) {
            succeeded = false
            resultMessage = ex.message ?: "Scheduled automation failed."
        }

        val updatedRules = rules.map { existing ->
            if (existing.id == rule.id) {
                existing.copy(
                    lastRunAtEpochMs = now,
                    lastRunSuccess = succeeded,
                    lastRunSummary = resultMessage,
                    runCount = existing.runCount + 1
                )
            } else {
                existing
            }
        }
        store.saveRules(updatedRules)
        store.appendHistory(
            AutomationHistoryEntry(
                ruleId = rule.id,
                ruleName = rule.name,
                triggerLabel = rule.triggerSummary(),
                actionLabel = rule.actionSummary(),
                timestampEpochMs = now,
                succeeded = succeeded,
                message = resultMessage,
                source = "WorkManager"
            )
        )

        // Notify live foreground coordinator (if active) to refresh state immediately
        SmartAutomationScheduler.onWorkerCompletedCallback?.invoke()

        // Reschedule for tomorrow's occurrence
        SmartAutomationScheduler.scheduleRule(applicationContext, rule)
        return Result.success()
    }

    companion object {
        const val KEY_RULE_ID = "automation_rule_id"
    }
}
