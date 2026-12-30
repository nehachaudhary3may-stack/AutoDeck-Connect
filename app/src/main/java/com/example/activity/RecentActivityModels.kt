package com.example.activity

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class RecentActivityType(val key: String, val label: String) {
    APP("app", "Apps"),
    MEDIA("media", "Music"),
    SCREEN("screen", "Screens");

    companion object {
        fun fromKey(key: String?): RecentActivityType? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class RecentActivityFilter(val key: String, val label: String) {
    ALL("all", "All"),
    APPS("apps", "Apps"),
    MEDIA("media", "Music"),
    SCREENS("screens", "Screens");

    fun matches(type: RecentActivityType): Boolean = when (this) {
        ALL -> true
        APPS -> type == RecentActivityType.APP
        MEDIA -> type == RecentActivityType.MEDIA
        SCREENS -> type == RecentActivityType.SCREEN
    }
}

enum class RecentActivityTimeBucket(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("Earlier This Week"),
    OLDER("Older")
}

data class RecentActivityEntry(
    val id: String = UUID.randomUUID().toString(),
    val type: RecentActivityType,
    val title: String,
    val subtitle: String = "",
    val targetKey: String = "",
    val secondaryTarget: String = "",
    val sourceLabel: String = "",
    val isUsbMedia: Boolean = false,
    val timestampMs: Long
)

data class RecentActivityGroup(
    val bucket: RecentActivityTimeBucket,
    val entries: List<RecentActivityEntry>
)

data class RecentActivityConfig(
    val historyEnabled: Boolean = true,
    val entries: List<RecentActivityEntry> = emptyList()
) {
    fun sanitized(): RecentActivityConfig = copy(
        entries = entries
            .filter { it.title.isNotBlank() && it.timestampMs > 0L }
            .sortedByDescending { it.timestampMs }
            .take(MAX_ENTRIES)
    )

    companion object {
        const val MAX_ENTRIES = 60
        const val SCREEN_DEDUP_WINDOW_MS = 10_000L
        const val MEDIA_DEDUP_WINDOW_MS = 2 * 60_000L
    }
}

data class RouteActivityMeta(
    val routeKey: String,
    val title: String,
    val subtitle: String
)

object RecentActivityCodec {
    private const val KEY_ENABLED = "historyEnabled"
    private const val KEY_ENTRIES = "entries"
    private const val KEY_ID = "id"
    private const val KEY_TYPE = "type"
    private const val KEY_TITLE = "title"
    private const val KEY_SUBTITLE = "subtitle"
    private const val KEY_TARGET = "targetKey"
    private const val KEY_SECONDARY = "secondaryTarget"
    private const val KEY_SOURCE = "sourceLabel"
    private const val KEY_IS_USB = "isUsbMedia"
    private const val KEY_TIME = "timestampMs"

    fun encode(config: RecentActivityConfig): String {
        val safe = config.sanitized()
        val arr = JSONArray()
        safe.entries.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put(KEY_ID, entry.id)
                    put(KEY_TYPE, entry.type.key)
                    put(KEY_TITLE, entry.title)
                    put(KEY_SUBTITLE, entry.subtitle)
                    put(KEY_TARGET, entry.targetKey)
                    put(KEY_SECONDARY, entry.secondaryTarget)
                    put(KEY_SOURCE, entry.sourceLabel)
                    put(KEY_IS_USB, entry.isUsbMedia)
                    put(KEY_TIME, entry.timestampMs)
                }
            )
        }
        return JSONObject().apply {
            put(KEY_ENABLED, safe.historyEnabled)
            put(KEY_ENTRIES, arr)
        }.toString()
    }

    fun decode(raw: String?): RecentActivityConfig {
        if (raw.isNullOrBlank()) return RecentActivityConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val enabled = obj.optBoolean(KEY_ENABLED, true)
            val list = mutableListOf<RecentActivityEntry>()
            val arr = obj.optJSONArray(KEY_ENTRIES)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val type = RecentActivityType.fromKey(item.optString(KEY_TYPE, null)) ?: continue
                    val title = item.optString(KEY_TITLE, "").trim()
                    val ts = item.optLong(KEY_TIME, 0L)
                    if (title.isBlank() || ts <= 0L) continue
                    list.add(
                        RecentActivityEntry(
                            id = item.optString(KEY_ID, "").ifBlank { UUID.randomUUID().toString() },
                            type = type,
                            title = title,
                            subtitle = item.optString(KEY_SUBTITLE, "").trim(),
                            targetKey = item.optString(KEY_TARGET, "").trim(),
                            secondaryTarget = item.optString(KEY_SECONDARY, "").trim(),
                            sourceLabel = item.optString(KEY_SOURCE, "").trim(),
                            isUsbMedia = item.optBoolean(KEY_IS_USB, false),
                            timestampMs = ts
                        )
                    )
                }
            }
            RecentActivityConfig(historyEnabled = enabled, entries = list).sanitized()
        }.getOrElse { RecentActivityConfig() }
    }
}

object RecentActivityEngine {

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM • HH:mm")

    fun recordAppLaunch(
        config: RecentActivityConfig,
        packageName: String,
        appLabel: String,
        activityName: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): RecentActivityConfig {
        if (!config.historyEnabled) return config
        val cleanPkg = packageName.trim()
        val cleanLabel = appLabel.trim().ifBlank { cleanPkg }
        if (cleanPkg.isBlank()) return config

        val filtered = config.entries.filterNot {
            it.type == RecentActivityType.APP &&
                it.targetKey.equals(cleanPkg, ignoreCase = true)
        }
        val entry = RecentActivityEntry(
            id = "app_${cleanPkg.lowercase()}_$nowMs",
            type = RecentActivityType.APP,
            title = cleanLabel,
            subtitle = cleanPkg,
            targetKey = cleanPkg,
            secondaryTarget = activityName.trim(),
            sourceLabel = "Opened from AutoDeck",
            timestampMs = nowMs
        )
        return config.copy(entries = listOf(entry) + filtered).sanitized()
    }

    fun recordScreenVisit(
        config: RecentActivityConfig,
        routeKey: String,
        title: String,
        subtitle: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): RecentActivityConfig {
        if (!config.historyEnabled) return config
        val cleanRoute = routeKey.trim()
        val cleanTitle = title.trim()
        if (cleanRoute.isBlank() || cleanTitle.isBlank()) return config

        val latestSame = config.entries.firstOrNull {
            it.type == RecentActivityType.SCREEN && it.targetKey == cleanRoute
        }
        if (latestSame != null && (nowMs - latestSame.timestampMs) in 0L..RecentActivityConfig.SCREEN_DEDUP_WINDOW_MS) {
            return config
        }

        val filtered = config.entries.filterNot {
            it.type == RecentActivityType.SCREEN && it.targetKey == cleanRoute
        }
        val entry = RecentActivityEntry(
            id = "screen_${cleanRoute}_$nowMs",
            type = RecentActivityType.SCREEN,
            title = cleanTitle,
            subtitle = subtitle.trim(),
            targetKey = cleanRoute,
            sourceLabel = "AutoDeck Screen",
            timestampMs = nowMs
        )
        return config.copy(entries = listOf(entry) + filtered).sanitized()
    }

    fun recordMediaActivity(
        config: RecentActivityConfig,
        title: String,
        artist: String = "",
        album: String = "",
        sourceLabel: String = "",
        packageName: String = "",
        isUsbMedia: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): RecentActivityConfig {
        if (!config.historyEnabled) return config
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return config
        val cleanArtist = artist.trim()
        val cleanAlbum = album.trim()
        val cleanSource = sourceLabel.trim().ifBlank { if (isUsbMedia) "USB Music" else "Media Session" }

        val mostRecentMedia = config.entries.firstOrNull { it.type == RecentActivityType.MEDIA }
        if (
            mostRecentMedia != null &&
            mostRecentMedia.title.equals(cleanTitle, ignoreCase = true) &&
            mostRecentMedia.sourceLabel.equals(cleanSource, ignoreCase = true) &&
            mostRecentMedia.isUsbMedia == isUsbMedia &&
            (nowMs - mostRecentMedia.timestampMs) in 0L..RecentActivityConfig.MEDIA_DEDUP_WINDOW_MS
        ) {
            return config
        }

        val subtitle = listOfNotNull(
            cleanArtist.takeIf { it.isNotBlank() },
            cleanAlbum.takeIf { it.isNotBlank() },
            cleanSource.takeIf { it.isNotBlank() }
        ).joinToString(" • ")

        val filtered = config.entries.filterNot {
            it.type == RecentActivityType.MEDIA &&
                it.title.equals(cleanTitle, ignoreCase = true) &&
                it.sourceLabel.equals(cleanSource, ignoreCase = true) &&
                it.isUsbMedia == isUsbMedia
        }
        val entry = RecentActivityEntry(
            id = "media_${cleanTitle.hashCode()}_$nowMs",
            type = RecentActivityType.MEDIA,
            title = cleanTitle,
            subtitle = subtitle,
            targetKey = if (isUsbMedia) "usb_music" else packageName.trim(),
            sourceLabel = cleanSource,
            isUsbMedia = isUsbMedia,
            timestampMs = nowMs
        )
        return config.copy(entries = listOf(entry) + filtered).sanitized()
    }

    fun removeEntry(config: RecentActivityConfig, entryId: String): RecentActivityConfig =
        config.copy(entries = config.entries.filterNot { it.id == entryId })

    fun clearHistory(config: RecentActivityConfig): RecentActivityConfig =
        config.copy(entries = emptyList())

    fun setHistoryEnabled(config: RecentActivityConfig, enabled: Boolean): RecentActivityConfig =
        config.copy(historyEnabled = enabled)

    fun groupByTimeBucket(
        entries: List<RecentActivityEntry>,
        filter: RecentActivityFilter,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<RecentActivityGroup> {
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val filtered = entries
            .filter { filter.matches(it.type) }
            .sortedByDescending { it.timestampMs }

        if (filtered.isEmpty()) return emptyList()

        val grouped = linkedMapOf<RecentActivityTimeBucket, MutableList<RecentActivityEntry>>()
        filtered.forEach { entry ->
            val entryDate = Instant.ofEpochMilli(entry.timestampMs).atZone(zoneId).toLocalDate()
            val bucket = classifyDate(entryDate, today)
            grouped.getOrPut(bucket) { mutableListOf() }.add(entry)
        }
        return grouped.entries.map { RecentActivityGroup(it.key, it.value) }
    }

    private fun classifyDate(entryDate: LocalDate, today: LocalDate): RecentActivityTimeBucket {
        val daysDiff = ChronoUnit.DAYS.between(entryDate, today)
        return when {
            daysDiff <= 0L -> RecentActivityTimeBucket.TODAY
            daysDiff == 1L -> RecentActivityTimeBucket.YESTERDAY
            daysDiff in 2L..6L -> RecentActivityTimeBucket.THIS_WEEK
            else -> RecentActivityTimeBucket.OLDER
        }
    }

    fun formatTimestamp(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val zoned = Instant.ofEpochMilli(timestampMs).atZone(zoneId)
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val entryDate = zoned.toLocalDate()
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            entryDate == today -> timeFormatter.format(zoned)
            entryDate == today.minusDays(1L) -> "Yesterday • ${timeFormatter.format(zoned)}"
            else -> dateTimeFormatter.format(zoned)
        }
    }

    fun describeRoute(route: String?): RouteActivityMeta? {
        if (route.isNullOrBlank()) return null
        if (route == "dashboard" || route == "recent_activity_centre") return null
        if (route.startsWith("connectivity/")) {
            return RouteActivityMeta(route, "Connectivity Centre", "Bluetooth, Wi-Fi & devices")
        }
        return when (route) {
            "app_drawer" -> RouteActivityMeta(route, "Vehicle & Apps Menu", "Installed apps & shortcuts")
            "launcher_settings" -> RouteActivityMeta(route, "AutoDeck Settings", "Launcher preferences")
            "equalizer_settings" -> RouteActivityMeta(route, "Sound Studio 2.0", "10-band EQ & audio tuning")
            "digital_compass" -> RouteActivityMeta(route, "Digital Compass", "Live magnetic heading")
            "trip_computer" -> RouteActivityMeta(route, "Trip Computer", "GPS speed, distance & time")
            "video_player" -> RouteActivityMeta(route, "Video Player", "Parked video playback")
            "music_source_selection" -> RouteActivityMeta(route, "Music Sources", "Choose audio source")
            "usb_music" -> RouteActivityMeta(route, "USB Music Player", "Offline audio library")
            "autodeck_maps" -> RouteActivityMeta(route, "AutoDeck Maps", "Navigation & offline maps")
            "drive_mode" -> RouteActivityMeta(route, "Drive Mode", "Active driving interface")
            "parking_centre" -> RouteActivityMeta(route, "Parking Centre", "Rear camera & parking aid")
            "vehicle_care" -> RouteActivityMeta(route, "Vehicle Care", "Vehicle health overview")
            "vehicle_info_maintenance" -> RouteActivityMeta(route, "Vehicle Info & Maintenance", "Service & vehicle profile")
            "document_centre" -> RouteActivityMeta(route, "Document Centre", "PUC, insurance & RC vault")
            "widget_dashboard" -> RouteActivityMeta(route, "Widget Dashboard", "Modular cockpit widgets")
            "voice_memo" -> RouteActivityMeta(route, "Voice Memos", "Local audio memos")
            "climate_centre" -> RouteActivityMeta(route, "Climate Centre", "Cabin climate display")
            "valet_mode" -> RouteActivityMeta(route, "Valet Mode", "Privacy & restrictions")
            "phone_projection" -> RouteActivityMeta(route, "Phone Projection", "Android Auto & CarPlay")
            "weather_centre" -> RouteActivityMeta(route, "Weather Centre", "Forecast & conditions")
            "budget_dashboard" -> RouteActivityMeta(route, "Budget Dashboard", "Vehicle expenses")
            "mileage_studio" -> RouteActivityMeta(route, "Mileage Studio", "Fuel & efficiency log")
            "smart_split_screen" -> RouteActivityMeta(route, "Smart Split Screen", "Dual-pane cockpit")
            "widget_studio" -> RouteActivityMeta(route, "Widget Studio", "Customize dashboard widgets")
            "smart_driving_modes" -> RouteActivityMeta(route, "Smart Driving Modes", "Launcher driving profiles")
            "journey_journal" -> RouteActivityMeta(route, "Journey Journal", "Saved trip logs")
            "ambient_theme_studio" -> RouteActivityMeta(route, "Ambient Theme Studio", "Visual effects & themes")
            "usb_file_centre" -> RouteActivityMeta(route, "USB File Centre", "Browse USB storage")
            "smart_automation_studio" -> RouteActivityMeta(route, "Automation Studio", "Event-based rules")
            "dashboard_layout_switcher" -> RouteActivityMeta(route, "Layout Switcher", "Dashboard presets")
            "smart_shortcut_manager" -> RouteActivityMeta(route, "Smart Shortcut Manager", "Pinned shortcuts & groups")
            "screensaver_studio" -> RouteActivityMeta(route, "Screensaver Studio", "Clock & ambient mode")
            "parking_memory" -> RouteActivityMeta(route, "Parking Memory", "Saved parking spots")
            "photo_gallery_studio" -> RouteActivityMeta(route, "Photo Gallery Studio", "Local & USB photos")
            "media_library_manager" -> RouteActivityMeta(route, "Media Library Manager", "Music, video & playlists")
            "startup_experience_studio" -> RouteActivityMeta(route, "Startup Studio", "Welcome screen & presets")
            "theme_gallery" -> RouteActivityMeta(route, "Theme Gallery", "Themes & Auto Night Mode")
            "system_performance_centre" -> RouteActivityMeta(route, "System Health Dashboard", "RAM, storage, battery & diagnostics")
            "offline_knowledge_centre" -> RouteActivityMeta(route, "Offline Knowledge Centre", "Local guides, help & emergency info")
            "voice_command_customizer" -> RouteActivityMeta(route, "Voice Customizer", "Commands & test screen")
            "passenger_mode" -> RouteActivityMeta(route, "Passenger Mode", "Entertainment & media controls")
            "driving_reminders" -> RouteActivityMeta(route, "Driving Reminders", "Breaks & expiry alerts")
            "autodeck_search" -> RouteActivityMeta(route, "AutoDeck Search", "Search apps, screens & media")
            "app_usage_dashboard" -> RouteActivityMeta(route, "App Usage Dashboard", "Installed apps & usage stats")
            "smart_device_manager" -> RouteActivityMeta(route, "Smart Device Manager", "Bluetooth, USB & history")
            "dashboard_studio" -> RouteActivityMeta(route, "Dashboard Studio", "Custom dashboard layout")
            "wallpaper_studio" -> RouteActivityMeta(route, "Wallpaper Studio", "Day/Night wallpapers & gallery")
            "fuel_station_finder" -> RouteActivityMeta(route, "Fuel Station Finder", "Nearby petrol stations")
            "emergency_info" -> RouteActivityMeta(route, "Emergency Info & SOS", "SOS calling & safety contacts")
            else -> null
        }
    }
}
