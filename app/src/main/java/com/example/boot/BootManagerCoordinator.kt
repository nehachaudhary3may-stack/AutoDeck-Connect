package com.example.boot

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Coordinates Android 10+ compliant boot diagnostics, launch guards, troubleshooting logs,
 * and safe execution of configured startup screens/apps.
 */
object BootManagerCoordinator {
    const val SELF_LAUNCH_KEY = "autodeck_self"

    fun readBootCount(context: Context): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Throwable) {
        -1
    }

    fun inspectDiagnostics(context: Context): BootSystemDiagnostics {
        val sdk = Build.VERSION.SDK_INT
        val versionLabel = "Android ${Build.VERSION.RELEASE ?: sdk} (API $sdk)"
        val hasBootPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_BOOT_COMPLETED
        ) == PackageManager.PERMISSION_GRANTED

        val homeResolve = runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        val isDefaultHome = homeResolve?.activityInfo?.packageName == context.packageName

        val canDrawOverlays = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        } else {
            true
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && pm != null) {
            runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
        } else {
            true
        }

        val balRestricted = sdk >= Build.VERSION_CODES.Q
        val notes = mutableListOf<String>()

        if (!hasBootPerm) {
            notes.add("RECEIVE_BOOT_COMPLETED permission is missing. Boot events cannot be detected automatically.")
        }
        if (balRestricted && !isDefaultHome && !canDrawOverlays) {
            notes.add(
                "Android 10+ blocks silent background app launches after boot. Set AutoDeck as the Default Home Launcher (recommended) or enable Display Over Other Apps."
            )
        } else if (balRestricted && isDefaultHome) {
            notes.add(
                "AutoDeck is your Default Home Launcher — Android will open AutoDeck automatically on head-unit startup."
            )
        }
        if (!ignoringBattery) {
            notes.add(
                "Battery optimization is enabled. Some head units delay boot receivers unless AutoDeck is set to Unrestricted."
            )
        }
        if (notes.isEmpty()) {
            notes.add("All required Android startup checks look healthy. Note: vendor firmware Auto-Start toggles may still apply on aftermarket head units.")
        }

        return BootSystemDiagnostics(
            androidVersionLabel = versionLabel,
            sdkInt = sdk,
            isDefaultHomeLauncher = isDefaultHome,
            hasReceiveBootPermission = hasBootPerm,
            canDrawOverlays = canDrawOverlays,
            isIgnoringBatteryOptimizations = ignoringBattery,
            backgroundLaunchRestricted = balRestricted,
            troubleshootingNotes = notes
        )
    }

    /**
     * Called from [com.example.startup.BootCompletedReceiver] after an unlocked boot broadcast.
     * Never silently bypasses Android 10+ background activity launch restrictions.
     */
    fun onBootBroadcastReceived(context: Context, action: String) {
        val store = BootManagerStore(context)
        val bootCount = readBootCount(context)
        val nowMs = System.currentTimeMillis()
        val config = store.recordBootDetected(action = action, bootCount = bootCount, nowMs = nowMs)

        if (config.behaviorMode != BootBehaviorMode.AUTO_OPEN || !config.autoOpenAutoDeckOnBoot) {
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "AUTO_OPEN",
                    targetLabel = "AutoDeck",
                    status = BootStatusKind.SKIPPED_DUPLICATE,
                    detail = "Manual startup mode is enabled — waiting for user launch."
                )
            )
            return
        }

        if (config.preventDuplicateLaunch &&
            store.shouldSkipDuplicate(SELF_LAUNCH_KEY, bootCount, config.duplicateCooldownMinutes, nowMs)
        ) {
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "AUTO_OPEN",
                    targetLabel = "AutoDeck",
                    status = BootStatusKind.SKIPPED_DUPLICATE,
                    detail = "Skipped duplicate launch for this boot session."
                )
            )
            return
        }

        val diagnostics = inspectDiagnostics(context)
        if (!diagnostics.canReliableAutoStart) {
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "AUTO_OPEN",
                    targetLabel = "AutoDeck",
                    status = BootStatusKind.BLOCKED_BY_OS,
                    detail = "Blocked by Android ${Build.VERSION.RELEASE} background launch limits. Set AutoDeck as Default Home Launcher or grant overlay permission."
                )
            )
            return
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent == null) {
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "AUTO_OPEN",
                    targetLabel = "AutoDeck",
                    status = BootStatusKind.APP_NOT_FOUND,
                    detail = "Could not resolve AutoDeck launcher activity."
                )
            )
            return
        }

        try {
            context.startActivity(launchIntent)
            store.recordLaunchStamp(SELF_LAUNCH_KEY, bootCount, nowMs)
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "AUTO_OPEN",
                    targetLabel = "AutoDeck",
                    status = BootStatusKind.SUCCESS,
                    detail = "Requested AutoDeck launch after $action."
                )
            )
        } catch (t: Throwable) {
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "AUTO_OPEN",
                    targetLabel = "AutoDeck",
                    status = BootStatusKind.FAILED,
                    detail = "Android declined launch: ${t.localizedMessage ?: t.javaClass.simpleName}"
                )
            )
        }
    }

    fun launchStartupEntry(
        context: Context,
        entry: BootStartupEntry,
        store: BootManagerStore,
        manualTrigger: Boolean,
        onOpenAutoDeckScreen: (String) -> Unit
    ): BootStatusKind {
        val bootCount = readBootCount(context)
        val nowMs = System.currentTimeMillis()
        val config = store.load()
        val stampKey = "${entry.kind.key}:${entry.target}"

        if (!manualTrigger && config.preventDuplicateLaunch &&
            store.shouldSkipDuplicate(stampKey, bootCount, config.duplicateCooldownMinutes, nowMs)
        ) {
            store.appendLog(
                BootLogEvent(
                    timestampMs = nowMs,
                    action = "STARTUP_APP",
                    targetLabel = entry.label,
                    status = BootStatusKind.SKIPPED_DUPLICATE,
                    detail = "Already launched for this boot session (duplicate guard active)."
                )
            )
            return BootStatusKind.SKIPPED_DUPLICATE
        }

        return when (entry.kind) {
            BootTargetKind.AUTODECK_SCREEN -> {
                try {
                    onOpenAutoDeckScreen(entry.target)
                    store.recordLaunchStamp(stampKey, bootCount, nowMs)
                    store.appendLog(
                        BootLogEvent(
                            timestampMs = nowMs,
                            action = if (manualTrigger) "MANUAL_RUN" else "STARTUP_SCREEN",
                            targetLabel = entry.label,
                            status = BootStatusKind.SUCCESS,
                            detail = "Opened AutoDeck screen (${entry.target})."
                        )
                    )
                    BootStatusKind.SUCCESS
                } catch (t: Throwable) {
                    store.appendLog(
                        BootLogEvent(
                            timestampMs = nowMs,
                            action = if (manualTrigger) "MANUAL_RUN" else "STARTUP_SCREEN",
                            targetLabel = entry.label,
                            status = BootStatusKind.FAILED,
                            detail = "Could not open ${entry.label}: ${t.localizedMessage ?: "navigation error"}"
                        )
                    )
                    BootStatusKind.FAILED
                }
            }
            BootTargetKind.INSTALLED_APP -> {
                val intent = runCatching {
                    context.packageManager.getLaunchIntentForPackage(entry.target)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }.getOrNull()

                if (intent == null) {
                    store.appendLog(
                        BootLogEvent(
                            timestampMs = nowMs,
                            action = if (manualTrigger) "MANUAL_RUN" else "STARTUP_APP",
                            targetLabel = entry.label,
                            status = BootStatusKind.APP_NOT_FOUND,
                            detail = "Package '${entry.target}' is not installed or has no launcher activity."
                        )
                    )
                    return BootStatusKind.APP_NOT_FOUND
                }

                try {
                    context.startActivity(intent)
                    store.recordLaunchStamp(stampKey, bootCount, nowMs)
                    store.appendLog(
                        BootLogEvent(
                            timestampMs = nowMs,
                            action = if (manualTrigger) "MANUAL_RUN" else "STARTUP_APP",
                            targetLabel = entry.label,
                            status = BootStatusKind.SUCCESS,
                            detail = "Launched ${entry.label} (${entry.target})."
                        )
                    )
                    BootStatusKind.SUCCESS
                } catch (t: Throwable) {
                    store.appendLog(
                        BootLogEvent(
                            timestampMs = nowMs,
                            action = if (manualTrigger) "MANUAL_RUN" else "STARTUP_APP",
                            targetLabel = entry.label,
                            status = BootStatusKind.FAILED,
                            detail = "Failed to launch ${entry.label}: ${t.localizedMessage ?: t.javaClass.simpleName}"
                        )
                    )
                    BootStatusKind.FAILED
                }
            }
        }
    }

    fun openHomeSettings(context: Context): Boolean = runCatching {
        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun openOverlaySettings(context: Context): Boolean = runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun openBatteryOptimizationSettings(context: Context): Boolean = runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun openAppInfoSettings(context: Context): Boolean = runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
