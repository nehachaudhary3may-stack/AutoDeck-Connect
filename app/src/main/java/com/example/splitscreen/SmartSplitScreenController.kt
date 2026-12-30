package com.example.splitscreen

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.launcher.InstalledApp

/**
 * Android-supported split-screen probe and launcher helper (API 24–36, Android 10 safe).
 *
 * Honest platform handling:
 * - Third-party apps cannot force Android OS split-screen mode without user gesture (Recents)
 *   or an enabled Accessibility Service / OEM system privilege.
 * - Uses [Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT] when already in multi-window mode.
 * - Reads resizeability metadata safely without relying on hard compile-time hidden SDK symbols.
 */
object SmartSplitScreenController {

    private const val RESIZE_MODE_UNRESIZEABLE = 0
    private const val RESIZE_MODE_RESIZEABLE_VIA_SDK_VERSION = 1
    private const val RESIZE_MODE_RESIZEABLE = 2
    private const val RESIZE_MODE_FORCE_RESIZEABLE = 4

    fun isInMultiWindowMode(activity: Activity?): Boolean {
        if (activity == null) return false
        return runCatching { activity.isInMultiWindowMode }.getOrDefault(false)
    }

    fun probeAppSplitCapability(
        pm: PackageManager,
        app: InstalledApp
    ): InstalledAppSplitCapability {
        if (app.packageName.isBlank()) {
            return InstalledAppSplitCapability(
                app = app,
                supportStatus = AppSplitSupportStatus.UNKNOWN,
                reason = "Missing package identifier."
            )
        }
        val component = if (app.activityName.isNotBlank()) {
            ComponentName(app.packageName, app.activityName)
        } else {
            pm.getLaunchIntentForPackage(app.packageName)?.component
        } ?: return InstalledAppSplitCapability(
            app = app,
            supportStatus = AppSplitSupportStatus.UNKNOWN,
            reason = "No launchable entry activity reported by PackageManager."
        )

        val activityInfo: ActivityInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getActivityInfo(component, PackageManager.ComponentInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getActivityInfo(component, 0)
            }
        }.getOrNull()

        if (activityInfo == null) {
            return InstalledAppSplitCapability(
                app = app,
                supportStatus = AppSplitSupportStatus.UNKNOWN,
                reason = "Activity metadata unavailable on this Android version."
            )
        }

        val targetSdk = activityInfo.applicationInfo?.targetSdkVersion ?: 0
        val reflectedResizeMode = runCatching {
            ActivityInfo::class.java.getField("resizeMode").getInt(activityInfo)
        }.getOrNull()

        return classifyResizeMode(
            app = app,
            reflectedResizeMode = reflectedResizeMode,
            targetSdkVersion = targetSdk
        )
    }

    /** Pure classification logic exposed for deterministic JVM unit testing. */
    fun classifyResizeMode(
        app: InstalledApp,
        reflectedResizeMode: Int?,
        targetSdkVersion: Int
    ): InstalledAppSplitCapability = when (reflectedResizeMode) {
        RESIZE_MODE_UNRESIZEABLE -> InstalledAppSplitCapability(
            app = app,
            supportStatus = AppSplitSupportStatus.UNRESIZEABLE,
            reason = "This app declares resizeableActivity=false and may block split-screen.",
            targetSdkVersion = targetSdkVersion
        )
        RESIZE_MODE_RESIZEABLE, RESIZE_MODE_FORCE_RESIZEABLE -> InstalledAppSplitCapability(
            app = app,
            supportStatus = AppSplitSupportStatus.RESIZEABLE,
            reason = "Declares multi-window resizeable support.",
            targetSdkVersion = targetSdkVersion
        )
        RESIZE_MODE_RESIZEABLE_VIA_SDK_VERSION -> InstalledAppSplitCapability(
            app = app,
            supportStatus = AppSplitSupportStatus.RESIZEABLE_VIA_SDK,
            reason = "Multi-window enabled via target SDK $targetSdkVersion; test on head unit.",
            targetSdkVersion = targetSdkVersion
        )
        else -> if (targetSdkVersion >= Build.VERSION_CODES.N) {
            InstalledAppSplitCapability(
                app = app,
                supportStatus = AppSplitSupportStatus.RESIZEABLE_VIA_SDK,
                reason = "Targets API $targetSdkVersion (multi-window default); OEM restrictions may still apply.",
                targetSdkVersion = targetSdkVersion
            )
        } else if (targetSdkVersion > 0) {
            InstalledAppSplitCapability(
                app = app,
                supportStatus = AppSplitSupportStatus.UNRESIZEABLE,
                reason = "Targets legacy API $targetSdkVersion (pre-Android 7 multi-window).",
                targetSdkVersion = targetSdkVersion
            )
        } else {
            InstalledAppSplitCapability(
                app = app,
                supportStatus = AppSplitSupportStatus.UNKNOWN,
                reason = "Could not verify split-screen support on this device."
            )
        }
    }

    fun launchAppAdjacent(
        context: Context,
        capability: InstalledAppSplitCapability,
        isCurrentlyInMultiWindow: Boolean
    ): SplitLaunchOutcome {
        val app = capability.app
        if (capability.isExplicitlyRestricted) {
            return SplitLaunchOutcome.UnsupportedApp(
                app = app,
                reason = capability.reason
            )
        }
        if (!isCurrentlyInMultiWindow) {
            return SplitLaunchOutcome.RequiresSystemSplitMode(
                app = app,
                reason = "Android 10 does not let third-party apps force system split-screen automatically. Enter split-screen from Recents (or your head unit's split button), then tap Launch Adjacent."
            )
        }
        val intent = buildLaunchIntent(context.packageManager, app, adjacent = true)
            ?: return SplitLaunchOutcome.Failed(app.label, "No launchable intent found.")
        return try {
            context.startActivity(intent)
            SplitLaunchOutcome.LaunchedAdjacent(app.label)
        } catch (_: ActivityNotFoundException) {
            SplitLaunchOutcome.Failed(app.label, "App activity is no longer available.")
        } catch (_: SecurityException) {
            SplitLaunchOutcome.Failed(app.label, "Android restricted launching this activity adjacent.")
        } catch (t: Throwable) {
            SplitLaunchOutcome.Failed(app.label, t.message ?: "Unable to launch app in split-screen.")
        }
    }

    fun launchAppNormally(context: Context, app: InstalledApp): SplitLaunchOutcome {
        val intent = buildLaunchIntent(context.packageManager, app, adjacent = false)
            ?: return SplitLaunchOutcome.Failed(app.label, "No launchable intent found.")
        return try {
            context.startActivity(intent)
            SplitLaunchOutcome.LaunchedNormally(app.label)
        } catch (_: ActivityNotFoundException) {
            SplitLaunchOutcome.Failed(app.label, "App activity is no longer available.")
        } catch (_: SecurityException) {
            SplitLaunchOutcome.Failed(app.label, "Permission denied launching app.")
        }
    }

    fun buildLaunchIntent(
        pm: PackageManager,
        app: InstalledApp,
        adjacent: Boolean
    ): Intent? {
        val base = if (app.activityName.isNotBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
            }
        } else {
            pm.getLaunchIntentForPackage(app.packageName)
        } ?: return null

        base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (adjacent) {
            base.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }
        return base
    }

    fun openAccessibilitySettings(context: Context): Boolean = runCatching {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openAppDetailsSettings(context: Context, packageName: String): Boolean = runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
