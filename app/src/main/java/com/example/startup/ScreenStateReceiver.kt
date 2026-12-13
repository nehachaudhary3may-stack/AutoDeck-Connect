package com.example.startup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/**
 * Runtime receiver for ACC sleep/wake screen transitions.
 * Uses ContextCompat.registerReceiver with RECEIVER_NOT_EXPORTED for full Android 7–16 safety.
 */
class ScreenStateReceiver(
    private val onScreenOff: () -> Unit,
    private val onScreenOn: () -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SCREEN_OFF -> onScreenOff()
            Intent.ACTION_SCREEN_ON -> onScreenOn()
        }
    }

    companion object {
        fun register(
            context: Context,
            onScreenOff: () -> Unit,
            onScreenOn: () -> Unit
        ): ScreenStateReceiver {
            val receiver = ScreenStateReceiver(onScreenOff, onScreenOn)
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            return receiver
        }
    }
}
