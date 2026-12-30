package com.example.widgets

import org.json.JSONArray
import org.json.JSONObject

enum class WidgetGalleryCategory(
    val key: String,
    val title: String,
    val description: String,
    val iconKey: String
) {
    CLOCK_DATE("clock_date", "Clock & Date", "Analog & digital clocks and live date", "clock"),
    MUSIC_MEDIA("music_media", "Music & Media", "Active USB, local & Bluetooth playback", "media"),
    NAVIGATION("navigation", "Navigation", "Offline map preview & route ETA", "navigation"),
    WEATHER("weather", "Weather", "Live forecast or offline cached reading", "weather"),
    CONNECTIVITY("connectivity", "Connectivity", "Bluetooth, Wi-Fi, Hotspot & USB status", "connectivity"),
    VEHICLE_CARE("vehicle_care", "Vehicle Care", "Profile, PUC, Insurance, RC & service", "vehicle_care"),
    BATTERY("battery", "Battery Information", "Battery level or head-unit AC power", "battery"),
    CALENDAR("calendar", "Calendar & Reminders", "Upcoming schedule from device calendar", "calendar"),
    NOTIFICATIONS("notifications", "Notifications", "Priority alerts & message summary", "info"),
    QUICK_CONTROLS("quick_controls", "Quick Controls", "System toggles, voice & Smart Stack", "widgets");

    companion object {
        fun fromKey(key: String?): WidgetGalleryCategory? =
            entries.firstOrNull { it.key == key }
    }
}

enum class AutoDeckWidgetType(
    val key: String,
    val title: String,
    val subtitle: String,
    val defaultSpan: WidgetSpanSize,
    val category: WidgetGalleryCategory,
    val iconKey: String,
    val supportedSpans: List<WidgetSpanSize> = listOf(
        WidgetSpanSize.COMPACT_1X1,
        WidgetSpanSize.WIDE_2X1,
        WidgetSpanSize.LARGE_2X2
    )
) {
    WEATHER("weather", "Weather", "Live online forecast or cached offline", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.WEATHER, "weather"),
    ANALOG_CLOCK("analog_clock", "Analog Clock", "Real-time classic dial clock", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.CLOCK_DATE, "clock"),
    DIGITAL_CLOCK("digital_clock", "Digital Clock", "Large real-time head unit clock", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.CLOCK_DATE, "clock"),
    DATE_DAY("date_day", "Date & Day", "Current day of week and calendar date", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.CLOCK_DATE, "calendar"),
    VEHICLE_INFO("vehicle_info", "Vehicle Information", "Model, registration, colour & odometer", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.VEHICLE_CARE, "vehicle_care"),
    PUC_STATUS("puc_status", "PUC Status", "Pollution certificate validity & days left", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.VEHICLE_CARE, "shield"),
    INSURANCE_STATUS("insurance_status", "Insurance Status", "Policy expiry & attention status", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.VEHICLE_CARE, "shield"),
    RC_FITNESS_STATUS("rc_fitness_status", "RC Fitness Status", "Registration & fitness validity", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.VEHICLE_CARE, "document"),
    MUSIC_PLAYER("music_player", "Music Player", "Active USB, local or Bluetooth playback", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.MUSIC_MEDIA, "media"),
    CONNECTIVITY("connectivity", "Connectivity", "Bluetooth, Wi-Fi, Hotspot & USB drives", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.CONNECTIVITY, "connectivity"),
    NAVIGATION_PREVIEW("navigation_preview", "Navigation Preview", "Offline Maps route & region status", WidgetSpanSize.LARGE_2X2, WidgetGalleryCategory.NAVIGATION, "navigation"),
    ETA("eta", "ETA & Distance", "Live route arrival & remaining distance", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.NAVIGATION, "location"),
    DEVICE_BATTERY("device_battery", "Device Battery", "Battery level or head-unit AC power", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.BATTERY, "battery"),
    CALENDAR("calendar", "Calendar", "Upcoming schedule when configured", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.CALENDAR, "calendar"),
    QUICK_CONTROLS("quick_controls", "Quick Controls", "Wi-Fi, Bluetooth, Hotspot & Mute", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.QUICK_CONTROLS, "widgets"),
    CRETA_VOICE("creta_voice", "Creta Voice", "Offline Creta voice & wake status", WidgetSpanSize.COMPACT_1X1, WidgetGalleryCategory.QUICK_CONTROLS, "creta_voice"),
    MAINTENANCE_REMINDERS("maintenance_reminders", "Maintenance Reminders", "Service due dates & inspection alerts", WidgetSpanSize.LARGE_2X2, WidgetGalleryCategory.VEHICLE_CARE, "tools"),
    NOTIFICATIONS("notifications", "Notifications", "Live alert count & latest notification", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.NOTIFICATIONS, "info"),
    SMART_STACK("smart_stack", "Smart Stack", "Context-aware rotating widget stack", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.QUICK_CONTROLS, "layers"),
    MILEAGE_SUMMARY("mileage_summary", "Mileage & Fuel", "Real average km/L, cost/km & fuel logs", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.VEHICLE_CARE, "fuel"),
    TRIP_COMPUTER("trip_computer", "Trip Computer", "Live GPS speed, distance & session status", WidgetSpanSize.WIDE_2X1, WidgetGalleryCategory.NAVIGATION, "trip");

    val isClockWidget: Boolean
        get() = this == ANALOG_CLOCK || this == DIGITAL_CLOCK

    companion object {
        fun fromKey(key: String?): AutoDeckWidgetType? =
            entries.firstOrNull { it.key == key }

        fun inCategory(category: WidgetGalleryCategory): List<AutoDeckWidgetType> =
            entries.filter { it.category == category }

        val stackEligibleTypes: List<AutoDeckWidgetType>
            get() = entries.filter { it != SMART_STACK }
    }
}

enum class WidgetSpanSize(
    val key: String,
    val columnSpan: Int,
    val minHeightDp: Int,
    val shortLabel: String,
    val sizeLabel: String
) {
    COMPACT_1X1("1x1", 1, 148, "1×1", "Small"),
    WIDE_2X1("2x1", 2, 152, "2×1", "Medium"),
    LARGE_2X2("2x2", 2, 244, "2×2", "Large");

    fun next(): WidgetSpanSize = when (this) {
        COMPACT_1X1 -> WIDE_2X1
        WIDE_2X1 -> LARGE_2X2
        LARGE_2X2 -> COMPACT_1X1
    }

    companion object {
        fun fromKey(key: String?): WidgetSpanSize =
            entries.firstOrNull { it.key == key } ?: COMPACT_1X1
    }
}

enum class WidgetThemeMode(val key: String) {
    FOLLOW_APP("follow_app"),
    DARK("dark"),
    BEIGE("beige");

    companion object {
        fun fromKey(key: String?): WidgetThemeMode =
            entries.firstOrNull { it.key == key } ?: FOLLOW_APP
    }
}

data class DashboardWidgetPlacement(
    val id: String,
    val type: AutoDeckWidgetType,
    val spanSize: WidgetSpanSize = type.defaultSpan
)

data class SmartStackConfig(
    val memberTypes: List<AutoDeckWidgetType> = DEFAULT_MEMBER_TYPES,
    val autoRotateEnabled: Boolean = true,
    val rotationIntervalSeconds: Int = DEFAULT_ROTATION_INTERVAL_SECONDS,
    val prioritizeMusicPlayback: Boolean = true,
    val prioritizeConnectivity: Boolean = true,
    val prioritizeVehicleCare: Boolean = true,
    val prioritizeCalendar: Boolean = true
) {
    fun sanitized(): SmartStackConfig {
        val cleaned = memberTypes
            .filter { it != AutoDeckWidgetType.SMART_STACK }
            .distinct()
            .ifEmpty { DEFAULT_MEMBER_TYPES }
            .take(MAX_STACK_ITEMS)
        return copy(
            memberTypes = cleaned,
            rotationIntervalSeconds = rotationIntervalSeconds.coerceIn(5, 120)
        )
    }

    companion object {
        const val DEFAULT_ROTATION_INTERVAL_SECONDS = 20
        const val MAX_STACK_ITEMS = 8
        val ROTATION_OPTIONS_SECONDS: List<Int> = listOf(10, 15, 20, 30, 60)
        val DEFAULT_MEMBER_TYPES: List<AutoDeckWidgetType> = listOf(
            AutoDeckWidgetType.MUSIC_PLAYER,
            AutoDeckWidgetType.WEATHER,
            AutoDeckWidgetType.CONNECTIVITY,
            AutoDeckWidgetType.MAINTENANCE_REMINDERS,
            AutoDeckWidgetType.CALENDAR,
            AutoDeckWidgetType.NOTIFICATIONS
        )
    }
}

/**
 * Policy controlling automatic Clock ↔ Music widget swapping:
 * - When audio playback begins, Clock widgets show the live Music player view.
 * - When playback pauses, the Music view stays visible (user may resume).
 * - When playback stops, it returns to Clock after [stopReturnDelaySeconds].
 * - Manual user toggle overrides the automatic state until the next playback transition.
 */
data class WidgetClockMusicPolicy(
    val autoSwapEnabled: Boolean = true,
    val stopReturnDelaySeconds: Int = DEFAULT_STOP_RETURN_DELAY_SECONDS,
    val manualPrimaryMode: ClockMusicSlotMode? = null
) {
    fun sanitized(): WidgetClockMusicPolicy = copy(
        stopReturnDelaySeconds = stopReturnDelaySeconds.coerceIn(5, 120)
    )

    companion object {
        const val DEFAULT_STOP_RETURN_DELAY_SECONDS = 15
        val DELAY_OPTIONS_SECONDS: List<Int> = listOf(5, 10, 15, 30, 60)
    }
}

enum class ClockMusicSlotMode(val key: String) {
    CLOCK("clock"),
    MUSIC("music");

    companion object {
        fun fromKeyOrNull(key: String?): ClockMusicSlotMode? = when {
            key.equals(CLOCK.key, ignoreCase = true) -> CLOCK
            key.equals(MUSIC.key, ignoreCase = true) -> MUSIC
            else -> null
        }
    }
}

/**
 * Deterministic state snapshot for the Clock ↔ Music swap slot.
 */
data class ClockMusicSlotState(
    val displayMode: ClockMusicSlotMode = ClockMusicSlotMode.CLOCK,
    val manualOverride: ClockMusicSlotMode? = null,
    val lastPlayingAtMs: Long = 0L,
    val stoppedAtMs: Long = 0L,
    val hadActiveMedia: Boolean = false
)

object ClockMusicSwapEngine {

    /**
     * Evaluates the effective widget display mode given current playback state and elapsed time.
     * - If auto-swap is disabled, always returns manualOverride ?: CLOCK.
     * - Starting playback clears manual override and switches to MUSIC.
     * - Pausing keeps MUSIC visible (unless the user manually switched back to CLOCK).
     * - Stopping returns to CLOCK once [WidgetClockMusicPolicy.stopReturnDelaySeconds] elapses.
     */
    fun advance(
        previous: ClockMusicSlotState,
        policy: WidgetClockMusicPolicy,
        isPlaying: Boolean,
        hasActiveTrack: Boolean,
        nowMs: Long
    ): ClockMusicSlotState {
        val cleanPolicy = policy.sanitized()
        if (!cleanPolicy.autoSwapEnabled) {
            val mode = previous.manualOverride ?: cleanPolicy.manualPrimaryMode ?: ClockMusicSlotMode.CLOCK
            return previous.copy(
                displayMode = mode,
                manualOverride = mode,
                hadActiveMedia = hasActiveTrack
            )
        }

        val justStartedPlaying = isPlaying && previous.lastPlayingAtMs == 0L
        val justStopped = !isPlaying && !hasActiveTrack && previous.hadActiveMedia

        if (isPlaying) {
            // Respect explicit manual override to CLOCK only if playback was already ongoing;
            // a fresh play event always brings Music forward.
            val override = if (justStartedPlaying) null else previous.manualOverride
            return previous.copy(
                displayMode = override ?: ClockMusicSlotMode.MUSIC,
                manualOverride = override,
                lastPlayingAtMs = nowMs,
                stoppedAtMs = 0L,
                hadActiveMedia = true
            )
        }

        if (hasActiveTrack) {
            // Paused with track still loaded -> stay on Music unless manually overridden to Clock.
            val mode = previous.manualOverride ?: if (previous.lastPlayingAtMs > 0L) {
                ClockMusicSlotMode.MUSIC
            } else {
                ClockMusicSlotMode.CLOCK
            }
            return previous.copy(
                displayMode = mode,
                stoppedAtMs = 0L,
                hadActiveMedia = true
            )
        }

        // Stopped (no active track)
        val stoppedSince = when {
            justStopped -> nowMs
            previous.stoppedAtMs > 0L -> previous.stoppedAtMs
            else -> 0L
        }
        val delayMs = cleanPolicy.stopReturnDelaySeconds * 1000L
        val delayElapsed = stoppedSince > 0L && (nowMs - stoppedSince) >= delayMs
        return when {
            previous.manualOverride == ClockMusicSlotMode.MUSIC -> previous.copy(
                displayMode = ClockMusicSlotMode.MUSIC,
                lastPlayingAtMs = 0L,
                stoppedAtMs = stoppedSince,
                hadActiveMedia = false
            )
            delayElapsed || stoppedSince == 0L -> ClockMusicSlotState(
                displayMode = ClockMusicSlotMode.CLOCK,
                manualOverride = null,
                lastPlayingAtMs = 0L,
                stoppedAtMs = 0L,
                hadActiveMedia = false
            )
            else -> previous.copy(
                displayMode = ClockMusicSlotMode.MUSIC,
                lastPlayingAtMs = 0L,
                stoppedAtMs = stoppedSince,
                hadActiveMedia = false
            )
        }
    }

    fun applyManualSelection(
        previous: ClockMusicSlotState,
        selection: ClockMusicSlotMode
    ): ClockMusicSlotState = previous.copy(
        displayMode = selection,
        manualOverride = selection
    )
}

data class WidgetWeatherSnapshot(
    val isOnline: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasFix: Boolean = false,
    val locationLabel: String = "",
    val temperatureC: Double? = null,
    val conditionLabel: String = "",
    val windKmh: Double? = null,
    val updatedAtEpochMs: Long = 0L,
    val isCachedOffline: Boolean = false,
    val isRefreshing: Boolean = false,
    val statusDetail: String = ""
)

data class CalendarAgendaItem(
    val id: Long,
    val title: String,
    val startEpochMs: Long,
    val allDay: Boolean,
    val location: String = ""
)

data class WidgetCalendarSnapshot(
    val hasPermission: Boolean = false,
    val isConfigured: Boolean = false,
    val upcomingEvents: List<CalendarAgendaItem> = emptyList()
)

object WidgetStorageCodec {

    fun defaultLayout(): List<DashboardWidgetPlacement> = listOf(
        DashboardWidgetPlacement("w_smart_stack", AutoDeckWidgetType.SMART_STACK, WidgetSpanSize.WIDE_2X1),
        DashboardWidgetPlacement("w_analog_clock", AutoDeckWidgetType.ANALOG_CLOCK, WidgetSpanSize.COMPACT_1X1),
        DashboardWidgetPlacement("w_date", AutoDeckWidgetType.DATE_DAY, WidgetSpanSize.COMPACT_1X1),
        DashboardWidgetPlacement("w_music", AutoDeckWidgetType.MUSIC_PLAYER, WidgetSpanSize.WIDE_2X1),
        DashboardWidgetPlacement("w_weather", AutoDeckWidgetType.WEATHER, WidgetSpanSize.WIDE_2X1),
        DashboardWidgetPlacement("w_conn", AutoDeckWidgetType.CONNECTIVITY, WidgetSpanSize.WIDE_2X1),
        DashboardWidgetPlacement("w_vehicle", AutoDeckWidgetType.VEHICLE_INFO, WidgetSpanSize.WIDE_2X1),
        DashboardWidgetPlacement("w_puc", AutoDeckWidgetType.PUC_STATUS, WidgetSpanSize.COMPACT_1X1),
        DashboardWidgetPlacement("w_ins", AutoDeckWidgetType.INSURANCE_STATUS, WidgetSpanSize.COMPACT_1X1),
        DashboardWidgetPlacement("w_notif", AutoDeckWidgetType.NOTIFICATIONS, WidgetSpanSize.WIDE_2X1)
    )

    fun encodeLayout(placements: List<DashboardWidgetPlacement>): String {
        val arr = JSONArray()
        placements.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.key)
                    put("span", item.spanSize.key)
                }
            )
        }
        return arr.toString()
    }

    fun decodeLayout(rawJson: String?): List<DashboardWidgetPlacement> {
        if (rawJson.isNullOrBlank()) return defaultLayout()
        return runCatching {
            val arr = JSONArray(rawJson)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = AutoDeckWidgetType.fromKey(obj.optString("type")) ?: continue
                    val id = obj.optString("id").ifBlank { "w_${type.key}_$i" }
                    val span = WidgetSpanSize.fromKey(obj.optString("span"))
                    add(DashboardWidgetPlacement(id = id, type = type, spanSize = span))
                }
            }
            if (parsed.isEmpty()) defaultLayout() else parsed
        }.getOrDefault(defaultLayout())
    }

    fun encodeClockMusicPolicy(policy: WidgetClockMusicPolicy): String {
        val clean = policy.sanitized()
        return JSONObject().apply {
            put("autoSwapEnabled", clean.autoSwapEnabled)
            put("stopReturnDelaySeconds", clean.stopReturnDelaySeconds)
            if (clean.manualPrimaryMode != null) {
                put("manualPrimaryMode", clean.manualPrimaryMode.key)
            }
        }.toString()
    }

    fun decodeClockMusicPolicy(rawJson: String?): WidgetClockMusicPolicy {
        if (rawJson.isNullOrBlank()) return WidgetClockMusicPolicy()
        return runCatching {
            val obj = JSONObject(rawJson)
            WidgetClockMusicPolicy(
                autoSwapEnabled = obj.optBoolean("autoSwapEnabled", true),
                stopReturnDelaySeconds = obj.optInt(
                    "stopReturnDelaySeconds",
                    WidgetClockMusicPolicy.DEFAULT_STOP_RETURN_DELAY_SECONDS
                ),
                manualPrimaryMode = ClockMusicSlotMode.fromKeyOrNull(obj.optString("manualPrimaryMode", ""))
            ).sanitized()
        }.getOrDefault(WidgetClockMusicPolicy())
    }

    fun encodeSmartStackConfig(config: SmartStackConfig): String {
        val clean = config.sanitized()
        val arr = JSONArray()
        clean.memberTypes.forEach { arr.put(it.key) }
        return JSONObject().apply {
            put("members", arr)
            put("autoRotateEnabled", clean.autoRotateEnabled)
            put("rotationIntervalSeconds", clean.rotationIntervalSeconds)
            put("prioritizeMusicPlayback", clean.prioritizeMusicPlayback)
            put("prioritizeConnectivity", clean.prioritizeConnectivity)
            put("prioritizeVehicleCare", clean.prioritizeVehicleCare)
            put("prioritizeCalendar", clean.prioritizeCalendar)
        }.toString()
    }

    fun decodeSmartStackConfig(rawJson: String?): SmartStackConfig {
        if (rawJson.isNullOrBlank()) return SmartStackConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("members")
            val parsedMembers = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val type = AutoDeckWidgetType.fromKey(arr.optString(i)) ?: continue
                        if (type != AutoDeckWidgetType.SMART_STACK) add(type)
                    }
                }
            }
            SmartStackConfig(
                memberTypes = parsedMembers.ifEmpty { SmartStackConfig.DEFAULT_MEMBER_TYPES },
                autoRotateEnabled = obj.optBoolean("autoRotateEnabled", true),
                rotationIntervalSeconds = obj.optInt(
                    "rotationIntervalSeconds",
                    SmartStackConfig.DEFAULT_ROTATION_INTERVAL_SECONDS
                ),
                prioritizeMusicPlayback = obj.optBoolean("prioritizeMusicPlayback", true),
                prioritizeConnectivity = obj.optBoolean("prioritizeConnectivity", true),
                prioritizeVehicleCare = obj.optBoolean("prioritizeVehicleCare", true),
                prioritizeCalendar = obj.optBoolean("prioritizeCalendar", true)
            ).sanitized()
        }.getOrDefault(SmartStackConfig())
    }
}
