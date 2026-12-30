package com.example.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Offline Android Notification dispatcher for vehicle document expiry reminders.
 * Deep-links directly to AutoDeck's Document Centre when tapped, exposes
 * "View Document" and "Remind Me Later" actions, and cancels obsolete alerts
 * cleanly when a document is renewed or removed.
 */
object DocumentReminderNotifier {

    const val CHANNEL_ID = "autodeck_document_reminders"
    const val EXTRA_OPEN_DOCUMENT_CENTRE = "com.example.reminders.EXTRA_OPEN_DOCUMENT_CENTRE"
    const val EXTRA_REMINDER_DOCUMENT_ID = "com.example.reminders.EXTRA_REMINDER_DOCUMENT_ID"
    private const val ACTION_REQUEST_OFFSET_VIEW = 10_000
    private const val ACTION_REQUEST_OFFSET_LATER = 20_000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminder_channel_description)
                    enableVibration(true)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areSystemNotificationsEnabled(context: Context): Boolean {
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
    }

    fun postReminderNotifications(
        context: Context,
        items: List<DueDocumentReminderNotification>
    ): Int = postReminderNotificationsAndReturnPosted(context, items).size

    /**
     * Attempts to post OS notifications for each item in [items] and returns ONLY the subset
     * that actually succeeded, so the deduplication ledger never permanently suppresses alerts
     * when POST_NOTIFICATIONS permission is denied or notifications are blocked by the OS.
     */
    fun postReminderNotificationsAndReturnPosted(
        context: Context,
        items: List<DueDocumentReminderNotification>
    ): List<DueDocumentReminderNotification> {
        if (items.isEmpty()) return emptyList()
        ensureChannel(context)

        val hasPermission = hasNotificationPermission(context)
        if (!hasPermission) {
            Log.w(
                SmartReminderCoordinator.LOG_TAG,
                "Skipped posting ${items.size} OS notification(s): POST_NOTIFICATIONS permission not granted."
            )
            return emptyList()
        }

        val systemEnabled = areSystemNotificationsEnabled(context)
        if (!systemEnabled) {
            Log.w(
                SmartReminderCoordinator.LOG_TAG,
                "Skipped posting ${items.size} OS notification(s): system notifications disabled for AutoDeck."
            )
            return emptyList()
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm == null) {
            Log.w(SmartReminderCoordinator.LOG_TAG, "NotificationManager unavailable; cannot post notifications.")
            return emptyList()
        }

        val posted = mutableListOf<DueDocumentReminderNotification>()
        items.forEach { item ->
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_DOCUMENT_CENTRE, true)
                putExtra(EXTRA_REMINDER_DOCUMENT_ID, item.documentId)
            }
            val contentPi = PendingIntent.getActivity(
                context,
                item.notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val viewActionPi = PendingIntent.getActivity(
                context,
                item.notificationId + ACTION_REQUEST_OFFSET_VIEW,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val remindLaterIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ReminderActionReceiver.ACTION_REMIND_LATER
                putExtra(EXTRA_REMINDER_DOCUMENT_ID, item.documentId)
            }
            val remindLaterPi = PendingIntent.getBroadcast(
                context,
                item.notificationId + ACTION_REQUEST_OFFSET_LATER,
                remindLaterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val expandedText = buildString {
                append(item.title)
                append('\n')
                append("Expiry date: ${item.readableExpiryDate}.")
                append('\n')
                append(item.daysSummaryText)
                append('\n')
                append(context.getString(R.string.expiry_alert_please_renew))
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_vehicle_alert)
                .setContentTitle(context.getString(R.string.expiry_alert_header))
                .setContentText("${item.title} ${item.daysSummaryText}")
                .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
                .setPriority(
                    if (item.isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
                )
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentPi)
                .addAction(
                    0,
                    context.getString(R.string.reminder_action_view_document),
                    viewActionPi
                )
                .addAction(
                    0,
                    context.getString(R.string.reminder_action_remind_later),
                    remindLaterPi
                )
                .build()

            val result = runCatching {
                nm.notify(item.notificationId, notification)
                posted.add(item)
                Log.d(
                    SmartReminderCoordinator.LOG_TAG,
                    "Posted OS notification id=${item.notificationId} doc=${item.documentId} expiry=${item.expiryIso} stage=${item.stage.name}"
                )
            }
            if (result.isFailure) {
                Log.e(
                    SmartReminderCoordinator.LOG_TAG,
                    "Failed posting OS notification for doc=${item.documentId}",
                    result.exceptionOrNull()
                )
            }
        }
        return posted
    }

    fun cancelForDocument(context: Context, documentId: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(SmartReminderEngine.notificationIdForDocument(documentId))
    }

    fun cancelAll(context: Context, knownDocumentIds: Set<String>) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        knownDocumentIds.forEach { docId ->
            nm.cancel(SmartReminderEngine.notificationIdForDocument(docId))
        }
    }
}
