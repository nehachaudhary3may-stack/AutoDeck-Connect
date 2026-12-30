package com.example.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Offline coordinator for Driving Reminder Centre.
 * Schedules time-based reminders via WorkManager (no internet required),
 * posts notifications where Android permits, keeps a local history log,
 * and avoids distracting interactive alerts while the vehicle is moving.
 */
object DrivingReminderCoordinator {

    const val CHANNEL_ID = "autodeck_driving_reminders"
    const val WORK_TAG_DRIVING_REMINDERS = "autodeck_driving_reminders"
    const val EXTRA_OPEN_DRIVING_REMINDERS = "com.example.reminders.EXTRA_OPEN_DRIVING_REMINDERS"
    const val LOG_TAG = "AutoDeckDrivingReminders"
    private const val NOTIFICATION_BASE_ID = 54_000

    private val _history = MutableStateFlow<List<DrivingReminderHistoryEntry>>(emptyList())
    val history: StateFlow<List<DrivingReminderHistoryEntry>> = _history.asStateFlow()

    private val _breakTimer = MutableStateFlow(BreakTimerState())
    val breakTimer: StateFlow<BreakTimerState> = _breakTimer.asStateFlow()

    fun hydrate(context: Context) {
        val store = DrivingReminderStore(context)
        _history.value = store.readHistory()
        _breakTimer.value = store.readBreakTimer()
    }

    fun recordHistory(
        context: Context,
        reminderId: String,
        title: String,
        category: DrivingReminderCategory,
        outcome: DrivingReminderHistoryOutcome,
        detail: String = "",
        timestampEpochMs: Long = System.currentTimeMillis()
    ) {
        val store = DrivingReminderStore(context)
        _history.value = store.appendHistory(
            DrivingReminderHistoryEntry(
                reminderId = reminderId,
                title = title,
                category = category,
                outcome = outcome,
                detail = detail,
                timestampEpochMs = timestampEpochMs
            )
        )
    }

    fun clearHistory(context: Context) {
        DrivingReminderStore(context).clearHistory()
        _history.value = emptyList()
    }

    fun startOrResumeBreakTimer(
        context: Context,
        intervalMinutes: Int,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): BreakTimerState {
        val store = DrivingReminderStore(context)
        val current = store.readBreakTimer()
        val updated = current.copy(
            isRunning = true,
            intervalMinutes = intervalMinutes.coerceIn(15, 360),
            startedEpochMs = nowEpochMillis
        )
        store.writeBreakTimer(updated)
        _breakTimer.value = updated
        return updated
    }

    fun pauseBreakTimer(
        context: Context,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): BreakTimerState {
        val store = DrivingReminderStore(context)
        val current = store.readBreakTimer()
        val elapsed = current.elapsedMillisAt(nowEpochMillis)
        val updated = current.copy(
            isRunning = false,
            startedEpochMs = 0L,
            accumulatedElapsedMs = elapsed
        )
        store.writeBreakTimer(updated)
        _breakTimer.value = updated
        return updated
    }

    fun resetBreakTimer(
        context: Context,
        intervalMinutes: Int? = null
    ): BreakTimerState {
        val store = DrivingReminderStore(context)
        val current = store.readBreakTimer()
        val updated = BreakTimerState(
            isRunning = false,
            intervalMinutes = (intervalMinutes ?: current.intervalMinutes).coerceIn(15, 360),
            startedEpochMs = 0L,
            accumulatedElapsedMs = 0L,
            lastAlertedCycle = 0
        )
        store.writeBreakTimer(updated)
        _breakTimer.value = updated
        return updated
    }

    fun checkBreakTimerDue(
        context: Context,
        isVehicleMoving: Boolean,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val store = DrivingReminderStore(context)
        val timer = store.readBreakTimer()
        _breakTimer.value = timer
        if (!timer.isRunning) return false
        val targetMs = timer.targetDurationMillis()
        if (targetMs <= 0L) return false
        val elapsed = timer.elapsedMillisAt(nowEpochMillis)
        val completedCycles = (elapsed / targetMs).toInt()
        if (completedCycles <= 0 || completedCycles <= timer.lastAlertedCycle) return false

        val updated = timer.copy(lastAlertedCycle = completedCycles)
        store.writeBreakTimer(updated)
        _breakTimer.value = updated

        val title = "Driving Break Reminder (${DrivingReminderSchedulerMath.formatIntervalMinutes(timer.intervalMinutes)})"
        val outcome = postOrDeferNotification(
            context = context,
            notificationId = NOTIFICATION_BASE_ID + 1,
            title = title,
            body = "You have reached your scheduled driving interval. Consider a safe rest stop when convenient.",
            isVehicleMoving = isVehicleMoving,
            isUrgent = false
        )
        recordHistory(
            context = context,
            reminderId = "break_timer",
            title = title,
            category = DrivingReminderCategory.BREAK,
            outcome = outcome,
            detail = if (outcome == DrivingReminderHistoryOutcome.DEFERRED_MOVING) {
                "Logged quietly without interrupting driving"
            } else {
                "Elapsed ${DrivingReminderSchedulerMath.formatDurationClock(elapsed)}"
            },
            timestampEpochMs = nowEpochMillis
        )
        return true
    }

    fun syncAndReschedule(
        context: Context,
        config: DrivingReminderCentreConfig,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ) {
        val appCtx = context.applicationContext
        DrivingReminderStore(appCtx).writeConfigSnapshot(config)
        val wm = runCatching { WorkManager.getInstance(appCtx) }.getOrNull() ?: return
        wm.cancelAllWorkByTag(WORK_TAG_DRIVING_REMINDERS)
        if (!config.drivingRemindersEnabled) return

        val offlineConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        config.reminders.forEach { item ->
            val nextEpoch = DrivingReminderSchedulerMath.computeNextTriggerEpochMs(
                item = item,
                nowEpochMillis = nowEpochMillis,
                zoneId = zoneId
            ) ?: return@forEach
            val delayMs = (nextEpoch - nowEpochMillis).coerceAtLeast(5_000L)
            val request = OneTimeWorkRequestBuilder<DocumentReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setConstraints(offlineConstraints)
                .addTag(WORK_TAG_DRIVING_REMINDERS)
                .addTag("driving_rem_${item.id}")
                .setInputData(
                    Data.Builder()
                        .putString(DocumentReminderWorker.KEY_TRIGGER_NAME, SmartReminderTrigger.BACKGROUND_WORK.name)
                        .putString(DocumentReminderWorker.KEY_TRIGGER_DETAIL, "Driving reminder: ${item.title}")
                        .build()
                )
                .build()
            wm.enqueueUniqueWork(
                "autodeck_driving_rem_${item.id}",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun evaluateDueDrivingReminders(
        context: Context,
        config: DrivingReminderCentreConfig,
        isVehicleMoving: Boolean,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DrivingReminderCentreConfig {
        if (!config.drivingRemindersEnabled) return config
        val appCtx = context.applicationContext
        var changed = false
        val updatedReminders = config.reminders.map { item ->
            if (DrivingReminderSchedulerMath.isTimeBasedDueNow(item, nowEpochMillis, zoneId)) {
                val suppress = DrivingReminderSafetyPolicy.shouldSuppressInteractiveAlert(
                    isVehicleMoving = isVehicleMoving,
                    suppressWhileMovingEnabled = config.suppressInteractiveAlertsWhileMoving
                )
                val outcome = postOrDeferNotification(
                    context = appCtx,
                    notificationId = notificationIdFor(item.id),
                    title = item.title,
                    body = item.notes.ifBlank { DrivingReminderSchedulerMath.formatScheduleSummary(item, zoneId) },
                    isVehicleMoving = suppress,
                    isUrgent = item.priority == DrivingReminderPriority.HIGH
                )
                recordHistory(
                    context = appCtx,
                    reminderId = item.id,
                    title = item.title,
                    category = item.category,
                    outcome = outcome,
                    detail = when (outcome) {
                        DrivingReminderHistoryOutcome.DEFERRED_MOVING -> "Interactive alert suppressed while vehicle is moving"
                        DrivingReminderHistoryOutcome.NOTIFICATION_BLOCKED -> "Notification permission disabled in Android"
                        else -> DrivingReminderSchedulerMath.formatScheduleSummary(item, zoneId)
                    },
                    timestampEpochMs = nowEpochMillis
                )
                changed = true
                item.copy(lastTriggeredEpochMs = nowEpochMillis)
            } else {
                item
            }
        }
        return if (changed) config.copy(reminders = updatedReminders) else config
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.driving_reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.driving_reminder_channel_desc)
                    enableVibration(false)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun postOrDeferNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        isVehicleMoving: Boolean,
        isUrgent: Boolean
    ): DrivingReminderHistoryOutcome {
        if (isVehicleMoving) {
            Log.d(LOG_TAG, "Deferred alert while moving: $title")
            return DrivingReminderHistoryOutcome.DEFERRED_MOVING
        }
        ensureChannel(context)
        if (!DocumentReminderNotifier.hasNotificationPermission(context) ||
            !DocumentReminderNotifier.areSystemNotificationsEnabled(context)
        ) {
            return DrivingReminderHistoryOutcome.NOTIFICATION_BLOCKED
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return DrivingReminderHistoryOutcome.NOTIFICATION_BLOCKED

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DRIVING_REMINDERS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vehicle_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (isUrgent) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            nm.notify(notificationId, notification)
            DrivingReminderHistoryOutcome.NOTIFICATION_POSTED
        }.getOrElse {
            DrivingReminderHistoryOutcome.NOTIFICATION_BLOCKED
        }
    }

    fun notificationIdFor(reminderId: String): Int =
        NOTIFICATION_BASE_ID + 10 + (abs(reminderId.hashCode()) % 5_000)
}
