package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Handles notification action buttons (e.g., "Remind Me Later") without requiring
 * the launcher to be opened. Temporarily snoozes the alert for
 * [SmartReminderEngine.DEFAULT_SNOOZE_DURATION_MS] so it automatically reappears
 * later instead of permanently suppressing the warning.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == ACTION_REMIND_LATER) {
            val docId = intent.getStringExtra(DocumentReminderNotifier.EXTRA_REMINDER_DOCUMENT_ID)
                ?.trim()
                .orEmpty()
            if (docId.isNotEmpty()) {
                Log.d(SmartReminderCoordinator.LOG_TAG, "Notification action REMIND_LATER received for docId=$docId")
                SmartReminderCoordinator.snoozeDocument(
                    context = context,
                    documentId = docId,
                    persistSynchronously = true
                )
            }
        }
    }

    companion object {
        const val ACTION_REMIND_LATER = "com.example.reminders.ACTION_REMIND_LATER"
    }
}
