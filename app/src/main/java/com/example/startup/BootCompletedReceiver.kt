package com.example.startup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.automation.SmartAutomationScheduler
import com.example.boot.BootManagerCoordinator
import com.example.reminders.SmartReminderCoordinator
import com.example.reminders.SmartReminderTrigger

/**
 * BAL-compliant cold-boot, reboot, package-update, and clock/timezone change receiver.
 *
 * - On [Intent.ACTION_LOCKED_BOOT_COMPLETED], records only the device-protected cold-boot flag
 *   (because credential-encrypted DataStore is not yet unlocked before user unlock).
 * - On unlocked boot, app restart/upgrade, or local date/timezone change, enqueues an offline
 *   WorkManager background check and records Smart Boot Manager diagnostics.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                DirectBootFlagStore.markBootPending(context)
            }
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            ACTION_HTC_QUICKBOOT_POWERON -> {
                DirectBootFlagStore.markBootPending(context)
                runCatching { BootManagerCoordinator.onBootBroadcastReceived(context, action) }
                SmartReminderCoordinator.enqueueImmediateBackgroundCheck(
                    context = context,
                    trigger = SmartReminderTrigger.DEVICE_BOOT,
                    detail = action
                )
                SmartAutomationScheduler.rescheduleAll(context)
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                SmartReminderCoordinator.enqueueImmediateBackgroundCheck(
                    context = context,
                    trigger = SmartReminderTrigger.STARTUP,
                    detail = action
                )
                SmartAutomationScheduler.rescheduleAll(context)
            }
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                SmartReminderCoordinator.enqueueImmediateBackgroundCheck(
                    context = context,
                    trigger = SmartReminderTrigger.CLOCK_OR_TIMEZONE_CHANGED,
                    detail = action
                )
                SmartAutomationScheduler.rescheduleAll(context)
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
    }
}
