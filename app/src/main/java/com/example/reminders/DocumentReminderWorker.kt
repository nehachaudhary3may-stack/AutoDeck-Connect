package com.example.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.LauncherPreferencesRepository

/**
 * Offline Jetpack WorkManager worker that evaluates vehicle document expiry dates
 * in the background and dispatches non-duplicate reminder notifications.
 */
class DocumentReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val triggerName = inputData.getString(KEY_TRIGGER_NAME)
        val trigger = ReminderTriggerParser.parse(triggerName)
        val detail = inputData.getString(KEY_TRIGGER_DETAIL).orEmpty()

        return runCatching {
            val repo = LauncherPreferencesRepository(applicationContext)
            val prefs = repo.currentPreferences()
            SmartReminderCoordinator.evaluateAndSchedule(
                context = applicationContext,
                profile = prefs.vehicleProfile,
                trigger = trigger,
                triggerDetail = detail
            )
            // Also evaluate offline driving reminders without interrupting driving (worker has no UI modal)
            val updatedDriving = DrivingReminderCoordinator.evaluateDueDrivingReminders(
                context = applicationContext,
                config = prefs.drivingReminderCentreConfig,
                isVehicleMoving = false
            )
            if (updatedDriving != prefs.drivingReminderCentreConfig) {
                repo.saveDrivingReminderCentreConfig(updatedDriving)
            }
            DrivingReminderCoordinator.checkBreakTimerDue(
                context = applicationContext,
                isVehicleMoving = false
            )
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        const val KEY_TRIGGER_NAME = "trigger_name"
        const val KEY_TRIGGER_DETAIL = "trigger_detail"
    }
}

private object ReminderTriggerParser {
    fun parse(raw: String?): SmartReminderTrigger {
        if (raw.isNullOrBlank()) return SmartReminderTrigger.BACKGROUND_WORK
        return SmartReminderTrigger.entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true)
        } ?: SmartReminderTrigger.BACKGROUND_WORK
    }
}
