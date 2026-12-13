package com.example.startup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BAL-compliant cold-boot receiver.
 *
 * On Android 10–16, background Activity launches from BOOT_COMPLETED are restricted.
 * Instead of attempting an illegal startActivity() call, this receiver durably records
 * a direct-boot-safe cold-boot flag. When Android launches AutoDeck as the Default HOME
 * launcher (or when the user opens AutoDeck under Tier-3 fallback), MainActivity consumes
 * this flag and immediately plays the offline welcome video.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action in SUPPORTED_BOOT_ACTIONS) {
            DirectBootFlagStore.markBootPending(context)
        }
    }

    companion object {
        private val SUPPORTED_BOOT_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON"
        )
    }
}
