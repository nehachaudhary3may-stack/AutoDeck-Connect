package com.example.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/**
 * Observes live Android package install, uninstall, replace, and external-storage
 * mount events so the App Drawer updates automatically without restarting AutoDeck.
 */
class PackageChangeMonitor(
    private val context: Context,
    private val onPackagesChanged: () -> Unit
) {
    private var isStarted = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_REPLACED,
                Intent.ACTION_PACKAGE_CHANGED,
                Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE,
                Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE -> {
                    onPackagesChanged()
                }
            }
        }
    }

    fun start() {
        if (isStarted) return
        isStarted = true

        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                packageReceiver,
                packageFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }

        val externalFilter = IntentFilter().apply {
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                packageReceiver,
                externalFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        runCatching { context.unregisterReceiver(packageReceiver) }
    }
}
