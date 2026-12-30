package com.example.launcher

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ManagedShortcutKind(val key: String) {
    INSTALLED_APP("installed_app"),
    AUTODECK_SCREEN("autodeck_screen");

    companion object {
        fun fromKey(key: String?): ManagedShortcutKind =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: INSTALLED_APP
    }
}

enum class DashboardShortcutArea(
    val key: String,
    val label: String,
    val subtitle: String
) {
    HOME_DOCK("home_dock", "Home Strip", "Pinned strip on Home Page 1"),
    UTILITIES_BAR("utilities_bar", "Apps Page Bar", "Pinned bar on Additional Apps page"),
    CONTROL_CENTRE("control_centre", "Control Centre", "Shown inside Control Centre 2.0");

    companion object {
        fun fromKey(key: String?): DashboardShortcutArea? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

enum class AutoDeckShortcutScreen(
    val key: String,
    val title: String,
    val subtitle: String
) {
    MAPS("maps", "AutoDeck Maps", "Navigation & offline maps"),
    USB_MUSIC("usb_music", "USB Music Player", "Offline audio playback"),
    VIDEO_PLAYER("video_player", "Video Player", "Parked video playback"),
    TRIP_COMPUTER("trip_computer", "Trip Computer", "Live GPS speed & distance"),
    JOURNEY_JOURNAL("journey_journal", "Journey Journal", "Saved trip logs & routes"),
    COMPASS("compass", "Digital Compass", "Live magnetic heading"),
    EQUALIZER("equalizer", "Sound Studio 2.0", "10-band EQ & 3D sound"),
    VEHICLE_CARE("vehicle_care", "Vehicle Care", "Vehicle health overview"),
    DOCUMENT_CENTRE("document_centre", "Document Centre", "PUC, insurance & RC vault"),
    MILEAGE_STUDIO("mileage_studio", "Mileage Studio", "Fuel & efficiency log"),
    BUDGET_DASHBOARD("budget_dashboard", "Budget Dashboard", "Vehicle expenses"),
    WEATHER_CENTRE("weather_centre", "Weather Centre", "Weather forecast & manual log"),
    PARKING_CENTRE("parking_centre", "Parking Centre", "Rear camera & parking aid"),
    PARKING_MEMORY("parking_memory", "Parking Memory", "Saved parking spots & notes"),
    PHOTO_GALLERY("photo_gallery", "Photo Gallery Studio", "Local & USB photo browser"),
    MEDIA_LIBRARY("media_library", "Media Library Manager", "Music, videos & playlists"),
    STARTUP_STUDIO("startup_studio", "Startup Experience Studio", "Welcome screen & presets"),
    THEME_GALLERY("theme_gallery", "Theme Gallery", "Browse themes & day/night"),
    PERFORMANCE_CENTRE("performance_centre", "System Health Dashboard", "RAM, storage, battery & diagnostics"),
    VOICE_CUSTOMIZER("voice_customizer", "Voice Command Customizer", "Custom phrases, toggles & test"),
    PASSENGER_MODE("passenger_mode", "Passenger Mode", "Entertainment, media & driver info"),
    DRIVING_REMINDERS("driving_reminders", "Driving Reminders", "Breaks, checks & Vehicle Care"),
    GLOBAL_SEARCH("autodeck_search", "AutoDeck Search", "Search apps, screens, media & records"),
    APP_USAGE_DASHBOARD("app_usage_dashboard", "App Usage Dashboard", "Installed apps, categories & usage"),
    DEVICE_MANAGER("device_manager", "Smart Device Manager", "Bluetooth, USB & connection history"),
    SPLIT_SCREEN("split_screen", "Smart Split Screen", "Dual-pane cockpit"),
    WIDGET_STUDIO("widget_studio", "Widget Studio", "Customize dashboard widgets"),
    DRIVING_MODES("driving_modes", "Driving Modes", "Launcher driving profiles"),
    AMBIENT_STUDIO("ambient_studio", "Ambient Theme Studio", "Visual effects & presets"),
    USB_FILE_CENTRE("usb_file_centre", "USB File Centre", "Browse USB storage files"),
    AUTOMATION_STUDIO("automation_studio", "Automation Studio", "Supported event rules"),
    LAYOUT_SWITCHER("layout_switcher", "Layout Switcher", "Dashboard layout presets"),
    DASHBOARD_STUDIO("dashboard_studio", "Dashboard Studio", "Customize widgets, presets & live preview"),
    RECENT_ACTIVITY("recent_activity_centre", "Recent Activity Centre", "Recent apps, music & visited screens"),
    WALLPAPER_STUDIO("wallpaper_studio", "Wallpaper Studio", "Day/Night wallpapers & gallery"),
    FUEL_FINDER("fuel_station_finder", "Fuel Station Finder", "Nearby petrol stations & navigation"),
    EMERGENCY_INFO("emergency_info", "Emergency SOS", "SOS calling & emergency contacts"),
    LAUNCHER_SETTINGS("launcher_settings", "AutoDeck Settings", "Launcher preferences");

    companion object {
        fun fromKey(key: String?): AutoDeckShortcutScreen? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class ShortcutGroup(
    val id: String,
    val name: String
)

@Immutable
data class ManagedShortcut(
    val id: String,
    val kind: ManagedShortcutKind,
    val targetId: String,
    val label: String,
    val groupId: String = SmartShortcutManagerConfig.DEFAULT_GROUP_ID,
    val isFavorite: Boolean = false,
    val dashboardAreas: Set<DashboardShortcutArea> = emptySet()
)

@Immutable
data class SmartShortcutManagerConfig(
    val groups: List<ShortcutGroup> = defaultGroups,
    val shortcuts: List<ManagedShortcut> = emptyList()
) {
    fun sanitized(): SmartShortcutManagerConfig {
        val cleanGroups = groups
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
            .distinctBy { it.id }
            .map { it.copy(name = it.name.trim().take(28)) }
            .ifEmpty { defaultGroups }
        val validGroupIds = cleanGroups.map { it.id }.toSet()
        val fallbackGroupId = cleanGroups.first().id

        val cleanShortcuts = shortcuts
            .filter { it.id.isNotBlank() && it.targetId.isNotBlank() }
            .distinctBy { it.id }
            .distinctBy { "${it.kind.key}:${it.targetId}" }
            .map { shortcut ->
                shortcut.copy(
                    label = shortcut.label.trim().take(36).ifBlank { shortcut.targetId },
                    groupId = if (shortcut.groupId in validGroupIds) shortcut.groupId else fallbackGroupId
                )
            }
        return copy(groups = cleanGroups, shortcuts = cleanShortcuts)
    }

    fun shortcutsForArea(area: DashboardShortcutArea): List<ManagedShortcut> =
        shortcuts.filter { area in it.dashboardAreas }

    fun favorites(): List<ManagedShortcut> =
        shortcuts.filter { it.isFavorite }

    fun resolveInstalledApp(
        shortcut: ManagedShortcut,
        installedApps: List<InstalledApp>
    ): InstalledApp? {
        if (shortcut.kind != ManagedShortcutKind.INSTALLED_APP) return null
        return installedApps.firstOrNull { it.packageName.equals(shortcut.targetId, ignoreCase = true) }
    }

    fun isAvailable(
        shortcut: ManagedShortcut,
        installedApps: List<InstalledApp>
    ): Boolean = when (shortcut.kind) {
        ManagedShortcutKind.INSTALLED_APP -> resolveInstalledApp(shortcut, installedApps) != null
        ManagedShortcutKind.AUTODECK_SCREEN -> AutoDeckShortcutScreen.fromKey(shortcut.targetId) != null
    }

    fun uninstalledShortcuts(installedApps: List<InstalledApp>): List<ManagedShortcut> =
        shortcuts.filter { it.kind == ManagedShortcutKind.INSTALLED_APP && resolveInstalledApp(it, installedApps) == null }

    companion object {
        const val DEFAULT_GROUP_ID = "daily_drive"
        val defaultGroups: List<ShortcutGroup> = listOf(
            ShortcutGroup("daily_drive", "Daily Drive"),
            ShortcutGroup("media", "Media"),
            ShortcutGroup("navigation", "Navigation"),
            ShortcutGroup("utilities", "Utilities")
        )
    }
}

object SmartShortcutManagerOps {

    fun addShortcut(
        config: SmartShortcutManagerConfig,
        kind: ManagedShortcutKind,
        targetId: String,
        label: String,
        groupId: String = SmartShortcutManagerConfig.DEFAULT_GROUP_ID,
        isFavorite: Boolean = false,
        dashboardAreas: Set<DashboardShortcutArea> = emptySet(),
        id: String = UUID.randomUUID().toString()
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        val exists = clean.shortcuts.any { it.kind == kind && it.targetId.equals(targetId, ignoreCase = true) }
        if (exists) return clean
        val item = ManagedShortcut(
            id = id,
            kind = kind,
            targetId = targetId.trim(),
            label = label.trim().ifBlank { targetId.trim() },
            groupId = groupId,
            isFavorite = isFavorite,
            dashboardAreas = dashboardAreas
        )
        return clean.copy(shortcuts = clean.shortcuts + item).sanitized()
    }

    fun updateShortcut(
        config: SmartShortcutManagerConfig,
        shortcutId: String,
        label: String,
        groupId: String,
        isFavorite: Boolean,
        dashboardAreas: Set<DashboardShortcutArea>
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        return clean.copy(
            shortcuts = clean.shortcuts.map { item ->
                if (item.id == shortcutId) {
                    item.copy(
                        label = label.trim().ifBlank { item.label },
                        groupId = groupId,
                        isFavorite = isFavorite,
                        dashboardAreas = dashboardAreas
                    )
                } else {
                    item
                }
            }
        ).sanitized()
    }

    fun removeShortcut(config: SmartShortcutManagerConfig, shortcutId: String): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        return clean.copy(shortcuts = clean.shortcuts.filterNot { it.id == shortcutId }).sanitized()
    }

    fun moveShortcut(
        config: SmartShortcutManagerConfig,
        shortcutId: String,
        delta: Int
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        val list = clean.shortcuts.toMutableList()
        val idx = list.indexOfFirst { it.id == shortcutId }
        if (idx < 0) return clean
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return clean
        val moved = list.removeAt(idx)
        list.add(target, moved)
        return clean.copy(shortcuts = list).sanitized()
    }

    fun toggleFavorite(config: SmartShortcutManagerConfig, shortcutId: String): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        return clean.copy(
            shortcuts = clean.shortcuts.map {
                if (it.id == shortcutId) it.copy(isFavorite = !it.isFavorite) else it
            }
        ).sanitized()
    }

    fun toggleDashboardArea(
        config: SmartShortcutManagerConfig,
        shortcutId: String,
        area: DashboardShortcutArea
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        return clean.copy(
            shortcuts = clean.shortcuts.map { item ->
                if (item.id == shortcutId) {
                    val nextAreas = if (area in item.dashboardAreas) {
                        item.dashboardAreas - area
                    } else {
                        item.dashboardAreas + area
                    }
                    item.copy(dashboardAreas = nextAreas)
                } else {
                    item
                }
            }
        ).sanitized()
    }

    fun addGroup(
        config: SmartShortcutManagerConfig,
        name: String,
        id: String = "grp_${UUID.randomUUID().toString().take(8)}"
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        val trimmed = name.trim().take(28)
        if (trimmed.isBlank()) return clean
        if (clean.groups.any { it.name.equals(trimmed, ignoreCase = true) }) return clean
        return clean.copy(groups = clean.groups + ShortcutGroup(id = id, name = trimmed)).sanitized()
    }

    fun renameGroup(
        config: SmartShortcutManagerConfig,
        groupId: String,
        newName: String
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        val trimmed = newName.trim().take(28)
        if (trimmed.isBlank()) return clean
        return clean.copy(
            groups = clean.groups.map { if (it.id == groupId) it.copy(name = trimmed) else it }
        ).sanitized()
    }

    fun deleteGroup(config: SmartShortcutManagerConfig, groupId: String): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        if (clean.groups.size <= 1) return clean
        val remaining = clean.groups.filterNot { it.id == groupId }
        val fallbackId = remaining.first().id
        val reassigned = clean.shortcuts.map {
            if (it.groupId == groupId) it.copy(groupId = fallbackId) else it
        }
        return clean.copy(groups = remaining, shortcuts = reassigned).sanitized()
    }

    fun removeUninstalled(
        config: SmartShortcutManagerConfig,
        installedApps: List<InstalledApp>
    ): SmartShortcutManagerConfig {
        val clean = config.sanitized()
        val installedPackages = installedApps.map { it.packageName.lowercase() }.toSet()
        return clean.copy(
            shortcuts = clean.shortcuts.filter { shortcut ->
                shortcut.kind != ManagedShortcutKind.INSTALLED_APP ||
                    shortcut.targetId.lowercase() in installedPackages
            }
        ).sanitized()
    }
}

object SmartShortcutManagerCodec {

    fun encode(config: SmartShortcutManagerConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("groups", JSONArray().apply {
                clean.groups.forEach { group ->
                    put(JSONObject().apply {
                        put("id", group.id)
                        put("name", group.name)
                    })
                }
            })
            put("shortcuts", JSONArray().apply {
                clean.shortcuts.forEach { shortcut ->
                    put(JSONObject().apply {
                        put("id", shortcut.id)
                        put("kind", shortcut.kind.key)
                        put("targetId", shortcut.targetId)
                        put("label", shortcut.label)
                        put("groupId", shortcut.groupId)
                        put("isFavorite", shortcut.isFavorite)
                        put("areas", JSONArray().apply {
                            shortcut.dashboardAreas.forEach { put(it.key) }
                        })
                    })
                }
            })
        }.toString()
    }

    fun decode(rawJson: String?): SmartShortcutManagerConfig {
        if (rawJson.isNullOrBlank()) return SmartShortcutManagerConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val groupsArr = obj.optJSONArray("groups")
            val parsedGroups = buildList {
                if (groupsArr != null) {
                    for (i in 0 until groupsArr.length()) {
                        val g = groupsArr.optJSONObject(i) ?: continue
                        val id = g.optString("id").trim()
                        val name = g.optString("name").trim()
                        if (id.isNotBlank() && name.isNotBlank()) add(ShortcutGroup(id, name))
                    }
                }
            }.ifEmpty { SmartShortcutManagerConfig.defaultGroups }

            val shortcutsArr = obj.optJSONArray("shortcuts")
            val parsedShortcuts = buildList {
                if (shortcutsArr != null) {
                    for (i in 0 until shortcutsArr.length()) {
                        val s = shortcutsArr.optJSONObject(i) ?: continue
                        val id = s.optString("id").trim()
                        val targetId = s.optString("targetId").trim()
                        if (id.isBlank() || targetId.isBlank()) continue
                        val areasArr = s.optJSONArray("areas")
                        val areas = buildSet {
                            if (areasArr != null) {
                                for (j in 0 until areasArr.length()) {
                                    DashboardShortcutArea.fromKey(areasArr.optString(j))?.let { add(it) }
                                }
                            }
                        }
                        add(
                            ManagedShortcut(
                                id = id,
                                kind = ManagedShortcutKind.fromKey(s.optString("kind")),
                                targetId = targetId,
                                label = s.optString("label").trim().ifBlank { targetId },
                                groupId = s.optString("groupId").trim().ifBlank { parsedGroups.first().id },
                                isFavorite = s.optBoolean("isFavorite", false),
                                dashboardAreas = areas
                            )
                        )
                    }
                }
            }
            SmartShortcutManagerConfig(groups = parsedGroups, shortcuts = parsedShortcuts).sanitized()
        }.getOrDefault(SmartShortcutManagerConfig())
    }
}
