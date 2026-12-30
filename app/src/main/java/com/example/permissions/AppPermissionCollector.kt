package com.example.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Play-Policy-compliant permission inspector for AutoDeck App Permission Centre.
 *
 * - Reads only permissions Android exposes via PackageManager / ContextCompat / Settings APIs.
 * - Uses existing `<queries>` (MAIN + LAUNCHER) — never declares `QUERY_ALL_PACKAGES`.
 * - Never silently grants, revokes, or claims to override Android security restrictions.
 */
open class AppPermissionCollector(context: Context) {

    protected val appContext: Context = context.applicationContext
    private val pm: PackageManager = appContext.packageManager

    open fun getAndroidReleaseVersion(): String = Build.VERSION.RELEASE ?: "Unknown"

    open fun getAndroidSdkVersion(): Int = Build.VERSION.SDK_INT

    open fun collectAutoDeckPermissions(): List<AutoDeckPermissionItem> {
        val sdk = Build.VERSION.SDK_INT
        val hasFineLoc = isRuntimeGranted(Manifest.permission.ACCESS_FINE_LOCATION)
        val hasCoarseLoc = isRuntimeGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        val locationStatus = when {
            hasFineLoc || hasCoarseLoc -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        val btStatus = when {
            sdk < Build.VERSION_CODES.S -> PermissionGrantStatus.NOT_REQUIRED_ON_OS
            isRuntimeGranted(Manifest.permission.BLUETOOTH_CONNECT) -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        val btScanStatus = when {
            sdk < Build.VERSION_CODES.S -> PermissionGrantStatus.NOT_REQUIRED_ON_OS
            isRuntimeGranted(Manifest.permission.BLUETOOTH_SCAN) -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        val notifStatus = when {
            sdk < Build.VERSION_CODES.TIRAMISU -> PermissionGrantStatus.NOT_REQUIRED_ON_OS
            isRuntimeGranted(Manifest.permission.POST_NOTIFICATIONS) -> PermissionGrantStatus.GRANTED
            else -> PermissionGrantStatus.DENIED
        }

        return listOf(
            AutoDeckPermissionItem(
                id = "perm_location",
                title = "Location (GPS)",
                manifestPermission = Manifest.permission.ACCESS_FINE_LOCATION,
                category = PermissionCategory.LOCATION,
                status = locationStatus,
                isRequiredForCore = false,
                featureLabel = "Trip Computer, Parking Memory & Weather",
                whyNeeded = "Measures real GPS speed and distance, saves your parked car pin, and fetches local weather when enabled.",
                troubleshootingSteps = "1. Tap Open Settings below.\n2. Select Permissions → Location.\n3. Choose Allow while using the app.\n4. Make sure Android Location services are turned on.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_microphone",
                title = "Microphone",
                manifestPermission = Manifest.permission.RECORD_AUDIO,
                category = PermissionCategory.MICROPHONE,
                status = runtimeStatus(Manifest.permission.RECORD_AUDIO),
                isRequiredForCore = false,
                featureLabel = "Creta Voice Commands & Wake Word",
                whyNeeded = "Listens locally for spoken infotainment commands and the opt-in \"Creta\" wake word.",
                troubleshootingSteps = "1. Open Android App Info → Permissions → Microphone.\n2. Choose Allow while using the app.\n3. Check that no other app or head-unit privacy switch is muting the mic.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_phone",
                title = "Phone & Call Control",
                manifestPermission = Manifest.permission.CALL_PHONE,
                category = PermissionCategory.PHONE,
                status = runtimeStatus(Manifest.permission.CALL_PHONE),
                isRequiredForCore = false,
                featureLabel = "Hands-Free Dialer & Quick Calls",
                whyNeeded = "Places outbound phone calls and reads active call state inside AutoDeck's native dialer.",
                troubleshootingSteps = "1. Open App Info → Permissions → Phone.\n2. Set Phone permission to Allow.\n3. Confirm Bluetooth HFP calling is connected on your head unit.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_contacts",
                title = "Contacts & Call Log",
                manifestPermission = Manifest.permission.READ_CONTACTS,
                category = PermissionCategory.PHONE,
                status = if (isRuntimeGranted(Manifest.permission.READ_CONTACTS) &&
                    isRuntimeGranted(Manifest.permission.READ_CALL_LOG)
                ) {
                    PermissionGrantStatus.GRANTED
                } else {
                    PermissionGrantStatus.DENIED
                },
                isRequiredForCore = false,
                featureLabel = "Dialer Search & Recent Calls",
                whyNeeded = "Displays saved contact names and recent call history for fast hands-free calling.",
                troubleshootingSteps = "1. Open App Info → Permissions.\n2. Allow both Contacts and Call logs.\n3. If synced from a phone, enable contact sharing in Bluetooth settings.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_storage_saf",
                title = "Storage & USB Media (Scoped)",
                manifestPermission = "Storage Access Framework / Photo Picker",
                category = PermissionCategory.STORAGE,
                status = PermissionGrantStatus.SCOPED_ONLY,
                isRequiredForCore = false,
                featureLabel = "Smart USB Library, Music, Video & Gallery",
                whyNeeded = "AutoDeck intentionally avoids broad storage permissions (READ_EXTERNAL_STORAGE / READ_MEDIA_*). You grant individual USB drives or pick files safely through Android's built-in picker.",
                troubleshootingSteps = "If USB files do not appear:\n1. Open Smart USB Library.\n2. Tap Grant Access and select your USB drive.\n3. Reconnect the drive if Android unmounted it.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_bluetooth_connect",
                title = "Bluetooth Connect",
                manifestPermission = "android.permission.BLUETOOTH_CONNECT",
                category = PermissionCategory.BLUETOOTH,
                status = btStatus,
                isRequiredForCore = sdk >= Build.VERSION_CODES.S,
                featureLabel = "Bluetooth Audio & Connected Device Status",
                whyNeeded = "Reads paired head-unit phones and A2DP/HFP connection states on Android 12 and newer.",
                troubleshootingSteps = "1. Open App Info → Permissions → Nearby devices.\n2. Tap Allow.\n3. Ensure Bluetooth is turned on in Android Settings.",
                settingsTarget = PermissionSettingsTarget.BLUETOOTH_SETTINGS
            ),
            AutoDeckPermissionItem(
                id = "perm_bluetooth_scan",
                title = "Bluetooth Scan",
                manifestPermission = "android.permission.BLUETOOTH_SCAN",
                category = PermissionCategory.BLUETOOTH,
                status = btScanStatus,
                isRequiredForCore = false,
                featureLabel = "Nearby Bluetooth Device Discovery",
                whyNeeded = "Discovers nearby Bluetooth audio devices inside AutoDeck's Connectivity screen on Android 12+.",
                troubleshootingSteps = "1. Open App Info → Permissions → Nearby devices.\n2. Choose Allow.\n3. On Android 10–11, Location permission is used by Android for Bluetooth scanning.",
                settingsTarget = PermissionSettingsTarget.BLUETOOTH_SETTINGS
            ),
            AutoDeckPermissionItem(
                id = "perm_camera",
                title = "Camera",
                manifestPermission = Manifest.permission.CAMERA,
                category = PermissionCategory.CAMERA,
                status = runtimeStatus(Manifest.permission.CAMERA),
                isRequiredForCore = false,
                featureLabel = "Drive Mode Camera Preview",
                whyNeeded = "Shows an optional live camera feed when opened on head units with a connected camera.",
                troubleshootingSteps = "1. Open App Info → Permissions → Camera.\n2. Choose Allow while using the app.\n3. Confirm the external USB or reverse camera is supported by Android.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_calendar",
                title = "Calendar",
                manifestPermission = Manifest.permission.READ_CALENDAR,
                category = PermissionCategory.CALENDAR,
                status = runtimeStatus(Manifest.permission.READ_CALENDAR),
                isRequiredForCore = false,
                featureLabel = "Upcoming Agenda Widget",
                whyNeeded = "Shows your upcoming calendar appointments on the dashboard agenda card when opted in.",
                troubleshootingSteps = "1. Open App Info → Permissions → Calendar.\n2. Select Allow.\n3. Return to AutoDeck to refresh your agenda widget.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_notifications",
                title = "Post Notifications",
                manifestPermission = "android.permission.POST_NOTIFICATIONS",
                category = PermissionCategory.NOTIFICATIONS,
                status = notifStatus,
                isRequiredForCore = false,
                featureLabel = "Driving Reminders & Playback Controls",
                whyNeeded = "Displays optional reminder alerts, USB music playback controls, and wake-word service notifications on Android 13+.",
                troubleshootingSteps = "1. Open App Info → Notifications.\n2. Enable Allow notifications.\n3. Confirm AutoDeck notification channels are not muted.",
                settingsTarget = PermissionSettingsTarget.APP_DETAILS
            ),
            AutoDeckPermissionItem(
                id = "perm_media_listener",
                title = "Notification / Media Access",
                manifestPermission = "BIND_NOTIFICATION_LISTENER_SERVICE",
                category = PermissionCategory.NOTIFICATIONS,
                status = if (isNotificationListenerGranted()) {
                    PermissionGrantStatus.GRANTED
                } else {
                    PermissionGrantStatus.SPECIAL_NOT_GRANTED
                },
                isRequiredForCore = false,
                featureLabel = "Universal Media Player & Bluetooth Track Info",
                whyNeeded = "Lets AutoDeck read live song title, artist, album art, and playback buttons from Spotify, YouTube Music, and Bluetooth apps.",
                troubleshootingSteps = "1. Tap Open Settings below.\n2. Find AutoDeck in Notification Access.\n3. Switch it ON and confirm Allow.\n4. Some head-unit ROMs may restrict this toggle for sideloaded apps.",
                settingsTarget = PermissionSettingsTarget.NOTIFICATION_LISTENER
            ),
            AutoDeckPermissionItem(
                id = "perm_write_settings",
                title = "Modify System Settings",
                manifestPermission = Manifest.permission.WRITE_SETTINGS,
                category = PermissionCategory.SPECIAL,
                status = if (canWriteSystemSettings()) {
                    PermissionGrantStatus.GRANTED
                } else {
                    PermissionGrantStatus.SPECIAL_NOT_GRANTED
                },
                isRequiredForCore = false,
                featureLabel = "Dashboard Brightness Slider",
                whyNeeded = "Allows Quick Settings and Day/Night theme modes to adjust actual screen brightness.",
                troubleshootingSteps = "1. Tap Open Settings below.\n2. Toggle Allow modifying system settings ON.\n3. Return to AutoDeck to verify brightness control.",
                settingsTarget = PermissionSettingsTarget.WRITE_SETTINGS
            ),
            AutoDeckPermissionItem(
                id = "perm_usage_access",
                title = "Usage Access",
                manifestPermission = "android.permission.PACKAGE_USAGE_STATS",
                category = PermissionCategory.SPECIAL,
                status = if (hasUsageStatsAccess()) {
                    PermissionGrantStatus.GRANTED
                } else {
                    PermissionGrantStatus.SPECIAL_NOT_GRANTED
                },
                isRequiredForCore = false,
                featureLabel = "App Usage Dashboard",
                whyNeeded = "Optional special access so Android reports accurate foreground app screen time inside AutoDeck.",
                troubleshootingSteps = "1. Tap Open Settings below.\n2. Select AutoDeck in Usage Access.\n3. Turn Permit usage access ON.\n4. Restart the dashboard if stats remain empty.",
                settingsTarget = PermissionSettingsTarget.USAGE_ACCESS
            ),
            AutoDeckPermissionItem(
                id = "perm_default_home",
                title = "Default Home Launcher",
                manifestPermission = "android.intent.category.HOME",
                category = PermissionCategory.SPECIAL,
                status = if (isDefaultHomeLauncher()) {
                    PermissionGrantStatus.GRANTED
                } else {
                    PermissionGrantStatus.SPECIAL_NOT_GRANTED
                },
                isRequiredForCore = true,
                featureLabel = "Home Button & Boot Experience",
                whyNeeded = "Allows pressing the Home button to return to AutoDeck and enables reliable post-boot display without background-launch hacks.",
                troubleshootingSteps = "1. Tap Open Settings below.\n2. Select Default Home App.\n3. Choose AutoDeck as the Home launcher.",
                settingsTarget = PermissionSettingsTarget.HOME_SETTINGS
            )
        )
    }

    open suspend fun loadInstalledAppPermissions(): List<InstalledAppPermissionInfo> = withContext(Dispatchers.IO) {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        val visiblePackages = linkedMapOf<String, String>()
        // Always include AutoDeck itself first
        val selfLabel = runCatching {
            pm.getApplicationLabel(appContext.applicationInfo).toString()
        }.getOrDefault("AutoDeck")
        visiblePackages[appContext.packageName] = selfLabel

        resolveInfos.forEach { info ->
            val act = info.activityInfo ?: return@forEach
            val pkg = act.packageName ?: return@forEach
            if (!visiblePackages.containsKey(pkg)) {
                val label = runCatching { info.loadLabel(pm).toString().trim() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: pkg
                visiblePackages[pkg] = label
            }
        }

        visiblePackages.entries.map { (pkg, label) ->
            inspectPackagePermissions(pkg, label)
        }.sortedWith(
            compareByDescending<InstalledAppPermissionInfo> { it.isAutoDeck }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun inspectPackagePermissions(packageName: String, label: String): InstalledAppPermissionInfo {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull()

        val icon = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        val isAutoDeck = packageName == appContext.packageName
        if (pkgInfo == null) {
            return InstalledAppPermissionInfo(
                packageName = packageName,
                label = label,
                isAutoDeck = isAutoDeck,
                permissionsExposed = false,
                icon = icon
            )
        }

        val isSystemApp = ((pkgInfo.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
        val reqPerms = pkgInfo.requestedPermissions
        val reqFlags = pkgInfo.requestedPermissionsFlags
        val summaries = AppPermissionClassifier.buildGroupSummaries(
            requestedPermissions = reqPerms,
            requestedPermissionFlags = reqFlags,
            grantedFlagMask = PackageInfo.REQUESTED_PERMISSION_GRANTED
        )
        val grantedTracked = summaries.sumOf { it.grantedCount }
        val totalTracked = summaries.sumOf { it.totalCount }

        return InstalledAppPermissionInfo(
            packageName = packageName,
            label = label,
            versionName = pkgInfo.versionName.orEmpty(),
            isAutoDeck = isAutoDeck,
            isSystemApp = isSystemApp,
            permissionsExposed = reqPerms != null,
            requestedPermissionsCount = totalTracked,
            grantedPermissionsCount = grantedTracked,
            categorySummaries = summaries,
            icon = icon
        )
    }

    open fun buildSettingsIntent(
        target: PermissionSettingsTarget,
        packageName: String = appContext.packageName
    ): Intent {
        val pkgUri = Uri.fromParts("package", packageName, null)
        return when (target) {
            PermissionSettingsTarget.APP_DETAILS -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = pkgUri
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PermissionSettingsTarget.WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = pkgUri
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PermissionSettingsTarget.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PermissionSettingsTarget.NOTIFICATION_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PermissionSettingsTarget.LOCATION_SETTINGS -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PermissionSettingsTarget.HOME_SETTINGS -> Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PermissionSettingsTarget.BLUETOOTH_SETTINGS -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    open fun openSettings(
        activityContext: Context,
        target: PermissionSettingsTarget,
        packageName: String = appContext.packageName
    ): Result<Unit> = runCatching {
        val primary = buildSettingsIntent(target, packageName)
        try {
            activityContext.startActivity(primary)
        } catch (_: ActivityNotFoundException) {
            val fallback = if (target != PermissionSettingsTarget.APP_DETAILS) {
                buildSettingsIntent(PermissionSettingsTarget.APP_DETAILS, packageName)
            } else {
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activityContext.startActivity(fallback)
        }
    }

    private fun runtimeStatus(permission: String): PermissionGrantStatus =
        if (isRuntimeGranted(permission)) PermissionGrantStatus.GRANTED else PermissionGrantStatus.DENIED

    private fun isRuntimeGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun canWriteSystemSettings(): Boolean =
        runCatching { Settings.System.canWrite(appContext) }.getOrDefault(false)

    private fun isNotificationListenerGranted(): Boolean = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(appContext).contains(appContext.packageName)
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun hasUsageStatsAccess(): Boolean = runCatching {
        val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return@runCatching false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    private fun isDefaultHomeLauncher(): Boolean = runCatching {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        resolved?.activityInfo?.packageName == appContext.packageName
    }.getOrDefault(false)
}
