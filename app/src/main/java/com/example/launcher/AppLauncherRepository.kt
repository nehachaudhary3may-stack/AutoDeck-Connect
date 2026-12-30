package com.example.launcher

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.data.LauncherPreferences
import com.example.data.ShortcutSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?,
    val isDetectedBridgeApp: Boolean = false
) {
    val uniqueKey: String
        get() = if (activityName.isNotBlank()) "$packageName/$activityName" else packageName
}

sealed interface LaunchResult {
    data class Launched(val appLabel: String) : LaunchResult
    data class NotFound(val slot: ShortcutSlot?, val slotLabel: String) : LaunchResult
    data class Failed(val targetLabel: String) : LaunchResult
}

/**
 * Resolves and launches installed Android applications, head-unit Android Auto bridge apps
 * (ZLink, TLink, CarLink, AutoKit, Headunit Reloaded), navigation, OEM radio, and system settings.
 */
class AppLauncherRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                val actName = activityInfo.name ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                if (!activityInfo.enabled) return@mapNotNull null
                val appEnabled = activityInfo.applicationInfo?.enabled ?: true
                if (!appEnabled) return@mapNotNull null
                Triple(info, pkg, actName)
            }
            .distinctBy { (_, pkg, actName) -> "$pkg/$actName" }
            .map { (info, pkg, actName) ->
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                InstalledApp(
                    packageName = pkg,
                    activityName = actName,
                    label = label,
                    icon = icon,
                    isDetectedBridgeApp = isAndroidAutoBridgeApp(pkg, label)
                )
            }
            .sortedWith(compareBy<InstalledApp> { it.label.lowercase() }.thenBy { it.packageName })
            .toList()
    }

    fun isDefaultHomeLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun launchInstalledApp(app: InstalledApp): LaunchResult {
        if (app.activityName.isNotBlank()) {
            val explicitIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            if (tryStartActivity(explicitIntent)) {
                return LaunchResult.Launched(app.label)
            }
        }
        return launchPackage(app.packageName, app.label)
    }

    fun launchSlot(
        slot: ShortcutSlot,
        prefs: LauncherPreferences,
        installedApps: List<InstalledApp>
    ): LaunchResult {
        val configuredPkg = prefs.shortcutPackageFor(slot)
        if (configuredPkg.isNotBlank()) {
            val result = launchPackage(configuredPkg, resolveAppLabel(configuredPkg))
            if (result is LaunchResult.Launched) return result
        }

        return when (slot) {
            ShortcutSlot.MAPS -> launchMaps(installedApps)
            ShortcutSlot.ANDROID_AUTO -> launchAndroidAuto(installedApps)
            ShortcutSlot.APPLE_CARPLAY -> launchAppleCarPlay(installedApps)
            ShortcutSlot.PHONE -> launchPhone(installedApps)
            ShortcutSlot.RADIO -> launchRadio(installedApps)
            ShortcutSlot.MUSIC -> launchMusic(installedApps)
        }
    }

    fun resolveLabelForSlot(
        slot: ShortcutSlot,
        prefs: LauncherPreferences,
        installedApps: List<InstalledApp>
    ): String? {
        val configuredPkg = prefs.shortcutPackageFor(slot)
        if (configuredPkg.isNotBlank()) {
            val match = installedApps.firstOrNull { it.packageName == configuredPkg }
            if (match != null) return match.label
            val directLabel = resolveAppLabel(configuredPkg)
            if (directLabel != configuredPkg) return directLabel
        }
        val autoDetected = when (slot) {
            ShortcutSlot.ANDROID_AUTO -> findBestMatch(installedApps, ANDROID_AUTO_PACKAGES, ANDROID_AUTO_KEYWORDS)
            ShortcutSlot.APPLE_CARPLAY -> findBestMatch(installedApps, APPLE_CARPLAY_PACKAGES, APPLE_CARPLAY_KEYWORDS)
            ShortcutSlot.PHONE -> findBestMatch(installedApps, PHONE_PACKAGES, PHONE_KEYWORDS)
            ShortcutSlot.MAPS -> findBestMatch(installedApps, MAPS_PACKAGES, MAPS_KEYWORDS)
            ShortcutSlot.RADIO -> findBestMatch(installedApps, RADIO_PACKAGES, RADIO_KEYWORDS)
            ShortcutSlot.MUSIC -> findBestMatch(installedApps, MUSIC_PACKAGES, MUSIC_KEYWORDS)
        }
        return autoDetected?.label
    }

    fun isAndroidAutoAvailable(
        prefs: LauncherPreferences,
        installedApps: List<InstalledApp>
    ): Boolean {
        val configuredPkg = prefs.androidAutoPackage
        if (configuredPkg.isNotBlank() && pm.getLaunchIntentForPackage(configuredPkg) != null) {
            return true
        }
        return findBestMatch(installedApps, ANDROID_AUTO_PACKAGES, ANDROID_AUTO_KEYWORDS) != null
    }

    fun isAppleCarPlayAvailable(
        prefs: LauncherPreferences,
        installedApps: List<InstalledApp>
    ): Boolean {
        val configuredPkg = prefs.appleCarPlayPackage
        if (configuredPkg.isNotBlank() && pm.getLaunchIntentForPackage(configuredPkg) != null) {
            return true
        }
        return findBestMatch(installedApps, APPLE_CARPLAY_PACKAGES, APPLE_CARPLAY_KEYWORDS) != null
    }

    fun launchPackage(packageName: String, displayLabel: String = packageName): LaunchResult {
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
            ?: return LaunchResult.NotFound(null, displayLabel)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(launchIntent)
            LaunchResult.Launched(displayLabel)
        } catch (_: ActivityNotFoundException) {
            LaunchResult.NotFound(null, displayLabel)
        } catch (_: SecurityException) {
            LaunchResult.Failed(displayLabel)
        }
    }

    fun openBluetoothSettings(): Boolean = startSystemIntent(
        Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openWifiSettings(): Boolean = startSystemIntent(
        Intent(Settings.ACTION_WIFI_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openHotspotSettings(): Boolean {
        val candidates = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.android.settings.TetherSettings"
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.android.settings.Settings\$TetherSettingsActivity"
                )
            },
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_WIFI_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStartActivity(intent)) return true
        }
        return false
    }

    fun openAndroidSettings(): Boolean = startSystemIntent(
        primary = Intent(Settings.ACTION_SETTINGS),
        fallback = runCatching { pm.getLaunchIntentForPackage("com.android.settings") }.getOrNull()
    )

    fun openLocationSettings(): Boolean = startSystemIntent(
        primary = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openDefaultHomeSettings(): Boolean = startSystemIntent(
        Intent(Settings.ACTION_HOME_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openNotificationAccessSettings(): Boolean = startSystemIntent(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openVoiceInputSettings(): Boolean = startSystemIntent(
        primary = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun openAppDetailsSettings(): Boolean = startSystemIntent(
        primary = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        },
        fallback = Intent(Settings.ACTION_SETTINGS)
    )

    fun launchYouTube(installedApps: List<InstalledApp>): LaunchResult {
        val exactMatch = findBestMatch(installedApps, YOUTUBE_PACKAGES, emptyList())
        if (exactMatch != null) {
            return launchPackage(exactMatch.packageName, exactMatch.label)
        }
        val fuzzyMatch = installedApps.firstOrNull { app ->
            val hay = "${app.label} ${app.packageName}".lowercase()
            hay.contains("youtube") && !hay.contains("music")
        }
        if (fuzzyMatch != null) {
            return launchPackage(fuzzyMatch.packageName, fuzzyMatch.label)
        }
        return LaunchResult.NotFound(null, "YouTube")
    }

    /**
     * Detects the actual installed Android application corresponding to a Page 2 Smart Apps card
     * so AutoDeck can display its authentic app icon and label.
     */
    fun findInstalledAppForPage2Tile(
        tileId: HomePage2TileId,
        prefs: LauncherPreferences,
        installedApps: List<InstalledApp>
    ): InstalledApp? {
        return when (tileId) {
            HomePage2TileId.GOOGLE_MAPS -> {
                if (prefs.mapsPackage.isNotBlank()) {
                    installedApps.firstOrNull { it.packageName == prefs.mapsPackage }
                        ?: findBestMatch(installedApps, MAPS_PACKAGES, MAPS_KEYWORDS)
                } else {
                    findBestMatch(installedApps, MAPS_PACKAGES, MAPS_KEYWORDS)
                }
            }
            HomePage2TileId.VIDEO_PLAYER -> {
                findBestMatch(installedApps, VIDEO_PLAYER_PACKAGES, VIDEO_PLAYER_KEYWORDS)
            }
            else -> null
        }
    }

    /**
     * Launches the real installed application for an external Page 2 Smart Apps card
     * (Google Maps or Video Player), honestly returning [LaunchResult.NotFound] if no
     * compatible application is installed.
     */
    fun launchPage2AppTile(
        tileId: HomePage2TileId,
        prefs: LauncherPreferences,
        installedApps: List<InstalledApp>
    ): LaunchResult {
        if (tileId == HomePage2TileId.GOOGLE_MAPS) {
            return launchSlot(ShortcutSlot.MAPS, prefs, installedApps)
        }

        val detected = findInstalledAppForPage2Tile(tileId, prefs, installedApps)
        if (detected != null) {
            val res = launchInstalledApp(detected)
            if (res is LaunchResult.Launched) return res
        }

        return LaunchResult.NotFound(null, tileId.defaultLabel)
    }

    private fun canResolveActivity(intent: Intent): Boolean {
        return try {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved != null
        } catch (_: Exception) {
            false
        }
    }

    private fun launchMaps(installedApps: List<InstalledApp>): LaunchResult {
        val match = findBestMatch(installedApps, MAPS_PACKAGES, MAPS_KEYWORDS)
        if (match != null) {
            return launchPackage(match.packageName, match.label)
        }
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(geoIntent)) {
            LaunchResult.Launched("Maps")
        } else {
            LaunchResult.NotFound(ShortcutSlot.MAPS, "Maps")
        }
    }

    private fun launchAndroidAuto(installedApps: List<InstalledApp>): LaunchResult {
        val match = findBestMatch(installedApps, ANDROID_AUTO_PACKAGES, ANDROID_AUTO_KEYWORDS)
        if (match != null) {
            return launchPackage(match.packageName, match.label)
        }
        return LaunchResult.NotFound(ShortcutSlot.ANDROID_AUTO, "Android Auto")
    }

    private fun launchAppleCarPlay(installedApps: List<InstalledApp>): LaunchResult {
        val match = findBestMatch(installedApps, APPLE_CARPLAY_PACKAGES, APPLE_CARPLAY_KEYWORDS)
        if (match != null) {
            return launchPackage(match.packageName, match.label)
        }
        return LaunchResult.NotFound(ShortcutSlot.APPLE_CARPLAY, "Apple CarPlay")
    }

    private fun launchPhone(installedApps: List<InstalledApp>): LaunchResult {
        val match = findBestMatch(installedApps, PHONE_PACKAGES, PHONE_KEYWORDS)
        if (match != null) {
            return launchPackage(match.packageName, match.label)
        }
        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(dialIntent)) {
            LaunchResult.Launched("Phone")
        } else {
            LaunchResult.NotFound(ShortcutSlot.PHONE, "Phone")
        }
    }

    private fun launchRadio(installedApps: List<InstalledApp>): LaunchResult {
        val match = findBestMatch(installedApps, RADIO_PACKAGES, RADIO_KEYWORDS)
        if (match != null) {
            return launchPackage(match.packageName, match.label)
        }
        return LaunchResult.NotFound(ShortcutSlot.RADIO, "Radio")
    }

    private fun launchMusic(installedApps: List<InstalledApp>): LaunchResult {
        val match = findBestMatch(installedApps, MUSIC_PACKAGES, MUSIC_KEYWORDS)
        if (match != null) {
            return launchPackage(match.packageName, match.label)
        }
        return LaunchResult.NotFound(ShortcutSlot.MUSIC, "Music")
    }

    private fun findBestMatch(
        installedApps: List<InstalledApp>,
        preferredPackages: List<String>,
        fuzzyKeywords: List<String>
    ): InstalledApp? {
        for (pkg in preferredPackages) {
            val found = installedApps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
            if (found != null) return found
            // Also probe PackageManager directly in case the app has a launcher intent
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                return InstalledApp(
                    packageName = pkg,
                    activityName = "",
                    label = resolveAppLabel(pkg),
                    icon = null
                )
            }
        }
        return installedApps.firstOrNull { app ->
            val hay = "${app.label} ${app.packageName}".lowercase()
            fuzzyKeywords.any { kw -> hay.contains(kw) }
        }
    }

    private fun isAndroidAutoBridgeApp(packageName: String, label: String): Boolean {
        if (ANDROID_AUTO_PACKAGES.any { it.equals(packageName, ignoreCase = true) }) return true
        if (APPLE_CARPLAY_PACKAGES.any { it.equals(packageName, ignoreCase = true) }) return true
        val hay = "$label $packageName".lowercase()
        return ANDROID_AUTO_KEYWORDS.any { hay.contains(it) } ||
            APPLE_CARPLAY_KEYWORDS.any { hay.contains(it) }
    }

    private fun resolveAppLabel(packageName: String): String {
        return try {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Throwable) {
            packageName
        }
    }

    private fun startSystemIntent(primary: Intent, fallback: Intent? = null): Boolean {
        primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (tryStartActivity(primary)) return true
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return tryStartActivity(fallback)
        }
        return false
    }

    private fun tryStartActivity(intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        val ANDROID_AUTO_PACKAGES = listOf(
            "com.zjinnova.zlink",
            "com.zjinnova.zlink5",
            "com.zjinnova.zlink.pro",
            "com.zjinnova.tlink",
            "com.linkin.tlink",
            "com.carletter.tlink",
            "com.tlink.app",
            "com.carlink.carlink",
            "com.carlink.carlink2",
            "com.syu.carlink",
            "com.carletter.carlink",
            "com.carletter.app",
            "cn.manstep.phonemirrorBox",
            "gb.xxy.hr",
            "gb.xxy.trial",
            "com.google.android.projection.gearhead"
        )

        val ANDROID_AUTO_KEYWORDS = listOf(
            "zlink",
            "tlink",
            "carlink",
            "carletter",
            "autokit",
            "headunit",
            "android auto",
            "carplay"
        )

        val APPLE_CARPLAY_PACKAGES = listOf(
            "com.carplay.app",
            "com.suding.carplay",
            "com.suding.speedplay",
            "com.auto.carplay",
            "com.carlink.carlink",
            "com.carlink.carlink2",
            "com.syu.carlink",
            "com.carletter.carlink",
            "com.carletter.app",
            "com.zjinnova.zlink",
            "com.zjinnova.zlink5",
            "com.zjinnova.zlink.pro",
            "com.zjinnova.tlink",
            "com.linkin.tlink",
            "com.carletter.tlink",
            "com.tlink.app",
            "cn.manstep.phonemirrorBox",
            "com.carbit.carlink"
        )

        val APPLE_CARPLAY_KEYWORDS = listOf(
            "carplay",
            "speedplay",
            "carlink",
            "zlink",
            "tlink",
            "carletter",
            "autokit"
        )

        val MAPS_PACKAGES = listOf(
            "com.google.android.apps.maps",
            "com.waze",
            "com.here.app.maps",
            "net.osmand.plus",
            "net.osmand",
            "com.sygic.aura",
            "com.tomtom.gplay.navapp",
            "com.generalmagic.magicearth",
            "com.mapfactor.navigator"
        )

        val MAPS_KEYWORDS = listOf("maps", "waze", "navigation", "osmand", "sygic")

        val PHONE_PACKAGES = listOf(
            "com.syu.bt",
            "com.tw.bt",
            "com.microntek.bluetooth",
            "com.ts.bt",
            "com.goodocom.gocsdk",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.dialer",
            "com.android.contacts"
        )

        val PHONE_KEYWORDS = listOf("bt phone", "bluetooth phone", "dialer", "phone")

        val RADIO_PACKAGES = listOf(
            "com.navimods.radio",
            "com.navimods.radio_free",
            "com.syu.radio",
            "com.tw.radio",
            "com.microntek.radio",
            "com.ts.MainUI",
            "com.android.fmradio",
            "com.caf.fmradio",
            "com.qualcomm.fmradio",
            "tunein.player",
            "com.streema.simpleradio"
        )

        val RADIO_KEYWORDS = listOf("radio", "fmradio", "navradio", "dab")

        val MUSIC_PACKAGES = listOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.maxmpz.audioplayer",
            "com.apple.android.music",
            "in.krosbits.musicolet",
            "org.videolan.vlc",
            "com.amazon.mp3",
            "com.soundcloud.android"
        )

        val MUSIC_KEYWORDS = listOf("spotify", "music", "poweramp", "musicolet", "audio")

        val YOUTUBE_PACKAGES = listOf(
            "com.google.android.youtube",
            "com.google.android.youtube.tv",
            "com.google.android.apps.youtube.tv",
            "app.revanced.android.youtube",
            "com.liskovsoft.smarttubetv.beta",
            "com.liskovsoft.smarttubetv"
        )

        val VIDEO_PLAYER_PACKAGES = listOf(
            "com.syu.video",
            "com.tw.video",
            "com.ts.video",
            "com.microntek.media",
            "com.car.video",
            "org.videolan.vlc",
            "com.mxtech.videoplayer.pro",
            "com.mxtech.videoplayer.ad",
            "com.brouken.player",
            "is.xyz.mpv",
            "com.nova.videoplayer",
            "org.courville.nova",
            "com.samsung.android.video",
            "com.miui.videoplayer",
            "com.google.android.videos",
            "com.android.gallery3d"
        )

        val VIDEO_PLAYER_KEYWORDS = listOf(
            "video player",
            "vlc",
            "mx player",
            "mpv",
            "video",
            "movie"
        )

        val ANDROID_SETTINGS_PACKAGES = listOf(
            "com.android.settings",
            "com.syu.settings",
            "com.ts.settings"
        )

        val CALCULATOR_PACKAGES = listOf(
            "com.google.android.calculator",
            "com.android.calculator2",
            "com.android.calculator",
            "com.sec.android.app.popupcalculator",
            "com.miui.calculator",
            "com.oneplus.calculator",
            "com.coloros.calculator",
            "com.simplemobiletools.calculator"
        )

        val CALCULATOR_KEYWORDS = listOf("calculator", "calc")

        val CALENDAR_PACKAGES = listOf(
            "com.google.android.calendar",
            "com.android.calendar",
            "com.samsung.android.calendar",
            "com.xiaomi.calendar",
            "com.simplemobiletools.calendar.pro",
            "com.simplemobiletools.calendar",
            "org.fossify.calendar"
        )

        val CALENDAR_KEYWORDS = listOf("calendar")

        val GALLERY_PACKAGES = listOf(
            "com.google.android.apps.photos",
            "com.google.android.apps.photosgo",
            "com.android.gallery3d",
            "com.android.gallery",
            "com.sec.android.gallery3d",
            "com.miui.gallery",
            "com.oneplus.gallery",
            "com.simplemobiletools.gallery.pro",
            "com.simplemobiletools.gallery",
            "org.fossify.gallery"
        )

        val GALLERY_KEYWORDS = listOf("gallery", "photos", "album")

        val FILE_MANAGER_PACKAGES = listOf(
            "com.google.android.apps.nbu.files",
            "com.google.android.documentsui",
            "com.android.documentsui",
            "com.android.fileexplorer",
            "com.mi.android.globalFileexplorer",
            "com.sec.android.app.myfiles",
            "com.syu.filemanager",
            "com.tw.filemanager",
            "com.ts.filemanager",
            "com.cxinventor.file.explorer",
            "pl.solidexplorer2",
            "com.estrongs.android.pop",
            "com.simplemobiletools.filemanager.pro",
            "org.fossify.filemanager"
        )

        val FILE_MANAGER_KEYWORDS = listOf("file manager", "files", "file explorer", "my files", "explorer")

        fun filterInstalledApps(apps: List<InstalledApp>, query: String): List<InstalledApp> {
            val trimmed = query.trim().lowercase()
            if (trimmed.isEmpty()) return apps
            return apps.filter { app ->
                app.label.lowercase().contains(trimmed) ||
                    app.packageName.lowercase().contains(trimmed)
            }
        }
    }
}
