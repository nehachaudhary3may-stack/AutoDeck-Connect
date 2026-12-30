package com.example.drivemode

import androidx.compose.runtime.Immutable
import com.example.audio.SoundPreset
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.dashboard.HomePrimaryWidgetSize
import com.example.ui.theme.AutoDeckThemeId
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.WidgetThemeMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Selectable AutoDeck launcher driving profiles.
 *
 * Strictly configures AutoDeck software preferences (theme, permitted brightness,
 * dashboard layout, preferred widgets, UI sound preferences, equalizer preset,
 * and pinned launcher shortcuts). Never claims to control vehicle hardware such as
 * engine mapping, steering, brakes, suspension, headlights, or transmission.
 */
enum class DrivingModeId(
    val key: String,
    val title: String,
    val subtitle: String
) {
    NORMAL("normal", "Normal", "Standard dashboard, regular widgets & balanced audio"),
    CITY("city", "City", "Quick navigation, media & phone access"),
    HIGHWAY("highway", "Highway", "Clean high-legibility cruising layout"),
    NIGHT("night", "Night", "Dark interface, reduced glare, minimal layout & night clock"),
    LONG_JOURNEY("long_journey", "Long Journey", "Journey info, music, vehicle care, fuel & parking"),
    PASSENGER("passenger", "Passenger", "Media browsing, ambient sound & passenger dashboard"),
    PARKING("parking", "Parking", "Parking tools, vehicle care & quiet UI");

    val isFeaturedExperience: Boolean
        get() = this == NORMAL || this == NIGHT || this == LONG_JOURNEY || this == PASSENGER

    companion object {
        val featuredExperiences: List<DrivingModeId> = listOf(NORMAL, NIGHT, LONG_JOURNEY, PASSENGER)
        val additionalModes: List<DrivingModeId> = listOf(CITY, HIGHWAY, PARKING)

        fun fromKey(key: String?): DrivingModeId =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

enum class DrivingModeShortcut(
    val key: String,
    val label: String
) {
    MAPS("maps", "Maps"),
    MUSIC("music", "Music"),
    PHONE("phone", "Phone"),
    PARKING("parking", "Parking"),
    TRIP_COMPUTER("trip_computer", "Trip"),
    JOURNEY_JOURNAL("journey_journal", "Journey"),
    FUEL_FINDER("fuel_finder", "Fuel Stations"),
    VEHICLE_CARE("vehicle_care", "Vehicle Care"),
    MEDIA_LIBRARY("media_library", "Media Library"),
    AMBIENT_SOUND("ambient_sound", "Ambient Sound"),
    PASSENGER_DASHBOARD("passenger_dashboard", "Passenger View"),
    SPLIT_SCREEN("split_screen", "Split Screen"),
    WIDGET_STUDIO("widget_studio", "Widget Studio"),
    WEATHER("weather", "Weather"),
    CONNECTIVITY("connectivity", "Connectivity");

    companion object {
        fun fromKey(key: String?): DrivingModeShortcut? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

@Immutable
data class DrivingModeProfile(
    val modeId: DrivingModeId,
    val applyBrightness: Boolean = true,
    val brightnessPercent: Int = 70,
    val applyTheme: Boolean = true,
    val themeId: AutoDeckThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
    val applyWidgetTheme: Boolean = true,
    val widgetThemeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    val applyDashboardLayout: Boolean = true,
    val primaryWidgetMode: HomePrimaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
    val primaryWidgetSize: HomePrimaryWidgetSize = HomePrimaryWidgetSize.STANDARD,
    val applyPreferredWidgets: Boolean = false,
    val preferredWidgetTypes: List<AutoDeckWidgetType> = emptyList(),
    val applySoundPreferences: Boolean = true,
    val uiSoundsEnabled: Boolean = true,
    val uiSoundVolumePercent: Int = 35,
    val soundPreset: SoundPreset? = null,
    val applyClockStyle: Boolean = false,
    val clockStyle: DynamicClockStyle = DynamicClockStyle.HYUNDAI_HORIZON,
    val clockThemeMode: ScreensaverThemeMode = ScreensaverThemeMode.AUTO_FOLLOW,
    val minimalDashboard: Boolean = false,
    val ambientSoundEnabled: Boolean = false,
    val passengerMediaLockedWhileMoving: Boolean = true,
    val preferredDriverProfileId: String = "",
    val preferredShortcuts: List<DrivingModeShortcut> = listOf(
        DrivingModeShortcut.MAPS,
        DrivingModeShortcut.MUSIC,
        DrivingModeShortcut.PHONE
    )
) {
    fun sanitized(): DrivingModeProfile = copy(
        brightnessPercent = brightnessPercent.coerceIn(5, 100),
        uiSoundVolumePercent = uiSoundVolumePercent.coerceIn(0, 100),
        preferredWidgetTypes = preferredWidgetTypes.distinct().take(12),
        preferredDriverProfileId = preferredDriverProfileId.trim().take(64),
        preferredShortcuts = preferredShortcuts.distinct().take(4)
    )
}

@Immutable
data class DrivingModeAutomationConfig(
    val nightScheduleEnabled: Boolean = false,
    val nightStartHour: Int = 19,
    val nightEndHour: Int = 6,
    val gpsSpeedSuggestionEnabled: Boolean = false,
    val highwayThresholdKmh: Int = 70,
    val cityMaxThresholdKmh: Int = 60,
    val parkingSpeedThresholdKmh: Int = 2
) {
    fun sanitized(): DrivingModeAutomationConfig = copy(
        nightStartHour = nightStartHour.coerceIn(0, 23),
        nightEndHour = nightEndHour.coerceIn(0, 23),
        highwayThresholdKmh = highwayThresholdKmh.coerceIn(50, 140),
        cityMaxThresholdKmh = cityMaxThresholdKmh.coerceIn(20, 90),
        parkingSpeedThresholdKmh = parkingSpeedThresholdKmh.coerceIn(0, 10)
    )
}

@Immutable
data class DrivingModeSuggestion(
    val modeId: DrivingModeId,
    val reason: String,
    val triggerLabel: String
)

@Immutable
data class SmartDrivingModesConfig(
    val activeMode: DrivingModeId = DrivingModeId.NORMAL,
    val profiles: Map<DrivingModeId, DrivingModeProfile> = SmartDrivingModesDefaults.defaultProfiles(),
    val automation: DrivingModeAutomationConfig = DrivingModeAutomationConfig(),
    val lastSwitchSource: String = "Default",
    val lastSwitchedAtEpochMs: Long = 0L
) {
    fun profileFor(modeId: DrivingModeId): DrivingModeProfile =
        (profiles[modeId] ?: SmartDrivingModesDefaults.defaultProfile(modeId)).sanitized()

    fun activeProfile(): DrivingModeProfile = profileFor(activeMode)

    fun withProfile(profile: DrivingModeProfile): SmartDrivingModesConfig =
        copy(profiles = profiles + (profile.modeId to profile.sanitized()))

    fun sanitized(): SmartDrivingModesConfig {
        val merged = DrivingModeId.entries.associateWith { id ->
            (profiles[id] ?: SmartDrivingModesDefaults.defaultProfile(id)).sanitized()
        }
        return copy(
            profiles = merged,
            automation = automation.sanitized(),
            lastSwitchSource = lastSwitchSource.trim().take(48).ifBlank { "Manual" }
        )
    }
}

object SmartDrivingModesDefaults {
    fun defaultProfile(modeId: DrivingModeId): DrivingModeProfile = when (modeId) {
        DrivingModeId.NORMAL -> DrivingModeProfile(
            modeId = DrivingModeId.NORMAL,
            brightnessPercent = 75,
            themeId = AutoDeckThemeId.OBSIDIAN_COBALT,
            widgetThemeMode = WidgetThemeMode.FOLLOW_APP,
            primaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
            primaryWidgetSize = HomePrimaryWidgetSize.STANDARD,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.SMART_STACK,
                AutoDeckWidgetType.ANALOG_CLOCK,
                AutoDeckWidgetType.DATE_DAY,
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.WEATHER,
                AutoDeckWidgetType.CONNECTIVITY
            ),
            uiSoundsEnabled = true,
            uiSoundVolumePercent = 35,
            soundPreset = SoundPreset.NORMAL,
            preferredShortcuts = listOf(
                DrivingModeShortcut.MAPS,
                DrivingModeShortcut.MUSIC,
                DrivingModeShortcut.PHONE,
                DrivingModeShortcut.WIDGET_STUDIO
            )
        )
        DrivingModeId.CITY -> DrivingModeProfile(
            modeId = DrivingModeId.CITY,
            brightnessPercent = 85,
            themeId = AutoDeckThemeId.WHITE_MODE,
            widgetThemeMode = WidgetThemeMode.FOLLOW_APP,
            primaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
            primaryWidgetSize = HomePrimaryWidgetSize.STANDARD,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.NAVIGATION_PREVIEW,
                AutoDeckWidgetType.ETA,
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.TRIP_COMPUTER,
                AutoDeckWidgetType.NOTIFICATIONS,
                AutoDeckWidgetType.CONNECTIVITY
            ),
            uiSoundsEnabled = true,
            uiSoundVolumePercent = 45,
            soundPreset = SoundPreset.VOCAL_CLARITY,
            preferredShortcuts = listOf(
                DrivingModeShortcut.MAPS,
                DrivingModeShortcut.PHONE,
                DrivingModeShortcut.MUSIC,
                DrivingModeShortcut.SPLIT_SCREEN
            )
        )
        DrivingModeId.HIGHWAY -> DrivingModeProfile(
            modeId = DrivingModeId.HIGHWAY,
            brightnessPercent = 80,
            themeId = AutoDeckThemeId.MIDNIGHT_BLUE,
            widgetThemeMode = WidgetThemeMode.DARK,
            primaryWidgetMode = HomePrimaryWidgetMode.MUSIC_ONLY,
            primaryWidgetSize = HomePrimaryWidgetSize.WIDE,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.TRIP_COMPUTER,
                AutoDeckWidgetType.MILEAGE_SUMMARY,
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.WEATHER,
                AutoDeckWidgetType.ETA,
                AutoDeckWidgetType.DIGITAL_CLOCK
            ),
            uiSoundsEnabled = true,
            uiSoundVolumePercent = 30,
            soundPreset = SoundPreset.POP,
            preferredShortcuts = listOf(
                DrivingModeShortcut.MAPS,
                DrivingModeShortcut.TRIP_COMPUTER,
                DrivingModeShortcut.MUSIC,
                DrivingModeShortcut.WEATHER
            )
        )
        DrivingModeId.NIGHT -> DrivingModeProfile(
            modeId = DrivingModeId.NIGHT,
            brightnessPercent = 28,
            themeId = AutoDeckThemeId.GRAPHITE_BLACK,
            widgetThemeMode = WidgetThemeMode.DARK,
            primaryWidgetMode = HomePrimaryWidgetMode.CLOCK_ONLY,
            primaryWidgetSize = HomePrimaryWidgetSize.COMPACT,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.ANALOG_CLOCK,
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.TRIP_COMPUTER,
                AutoDeckWidgetType.CONNECTIVITY,
                AutoDeckWidgetType.WEATHER
            ),
            uiSoundsEnabled = false,
            uiSoundVolumePercent = 15,
            soundPreset = SoundPreset.ACOUSTIC,
            applyClockStyle = true,
            clockStyle = DynamicClockStyle.OLED_MINIMAL,
            clockThemeMode = ScreensaverThemeMode.DARK,
            minimalDashboard = true,
            preferredShortcuts = listOf(
                DrivingModeShortcut.MAPS,
                DrivingModeShortcut.MUSIC,
                DrivingModeShortcut.PHONE,
                DrivingModeShortcut.CONNECTIVITY
            )
        )
        DrivingModeId.LONG_JOURNEY -> DrivingModeProfile(
            modeId = DrivingModeId.LONG_JOURNEY,
            brightnessPercent = 80,
            themeId = AutoDeckThemeId.MIDNIGHT_BLUE,
            widgetThemeMode = WidgetThemeMode.DARK,
            primaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
            primaryWidgetSize = HomePrimaryWidgetSize.WIDE,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.TRIP_COMPUTER,
                AutoDeckWidgetType.MILEAGE_SUMMARY,
                AutoDeckWidgetType.ETA,
                AutoDeckWidgetType.WEATHER,
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.MAINTENANCE_REMINDERS
            ),
            uiSoundsEnabled = true,
            uiSoundVolumePercent = 30,
            soundPreset = SoundPreset.POP,
            applyClockStyle = true,
            clockStyle = DynamicClockStyle.SPLIT_CABIN,
            clockThemeMode = ScreensaverThemeMode.AUTO_FOLLOW,
            minimalDashboard = false,
            preferredShortcuts = listOf(
                DrivingModeShortcut.VEHICLE_CARE,
                DrivingModeShortcut.FUEL_FINDER,
                DrivingModeShortcut.PARKING,
                DrivingModeShortcut.MUSIC
            )
        )
        DrivingModeId.PASSENGER -> DrivingModeProfile(
            modeId = DrivingModeId.PASSENGER,
            brightnessPercent = 75,
            themeId = AutoDeckThemeId.ORIGINAL_PURPLE,
            widgetThemeMode = WidgetThemeMode.FOLLOW_APP,
            primaryWidgetMode = HomePrimaryWidgetMode.MUSIC_ONLY,
            primaryWidgetSize = HomePrimaryWidgetSize.WIDE,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.MUSIC_PLAYER,
                AutoDeckWidgetType.WEATHER,
                AutoDeckWidgetType.ANALOG_CLOCK,
                AutoDeckWidgetType.DEVICE_BATTERY,
                AutoDeckWidgetType.CONNECTIVITY
            ),
            uiSoundsEnabled = true,
            uiSoundVolumePercent = 35,
            soundPreset = SoundPreset.AUTODECK_ORIGINAL,
            applyClockStyle = false,
            clockStyle = DynamicClockStyle.HYUNDAI_HORIZON,
            clockThemeMode = ScreensaverThemeMode.AUTO_FOLLOW,
            minimalDashboard = false,
            ambientSoundEnabled = true,
            passengerMediaLockedWhileMoving = true,
            preferredShortcuts = listOf(
                DrivingModeShortcut.MEDIA_LIBRARY,
                DrivingModeShortcut.AMBIENT_SOUND,
                DrivingModeShortcut.MUSIC,
                DrivingModeShortcut.PASSENGER_DASHBOARD
            )
        )
        DrivingModeId.PARKING -> DrivingModeProfile(
            modeId = DrivingModeId.PARKING,
            brightnessPercent = 65,
            themeId = AutoDeckThemeId.ORIGINAL_PURPLE,
            widgetThemeMode = WidgetThemeMode.FOLLOW_APP,
            primaryWidgetMode = HomePrimaryWidgetMode.CLOCK_ONLY,
            primaryWidgetSize = HomePrimaryWidgetSize.STANDARD,
            applyPreferredWidgets = false,
            preferredWidgetTypes = listOf(
                AutoDeckWidgetType.VEHICLE_INFO,
                AutoDeckWidgetType.MILEAGE_SUMMARY,
                AutoDeckWidgetType.MAINTENANCE_REMINDERS,
                AutoDeckWidgetType.DEVICE_BATTERY,
                AutoDeckWidgetType.PUC_STATUS,
                AutoDeckWidgetType.INSURANCE_STATUS
            ),
            uiSoundsEnabled = false,
            uiSoundVolumePercent = 20,
            soundPreset = SoundPreset.NORMAL,
            preferredShortcuts = listOf(
                DrivingModeShortcut.PARKING,
                DrivingModeShortcut.VEHICLE_CARE,
                DrivingModeShortcut.WIDGET_STUDIO,
                DrivingModeShortcut.SPLIT_SCREEN
            )
        )
    }

    fun defaultProfiles(): Map<DrivingModeId, DrivingModeProfile> =
        DrivingModeId.entries.associateWith { defaultProfile(it) }
}

object SmartDrivingModesEngine {

    fun isNightScheduleActive(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        return when {
            start == end -> false
            start < end -> h in start until end
            else -> h >= start || h < end // overnight window, e.g. 19 -> 6
        }
    }

    fun isDistractingMediaBlocked(
        modeId: DrivingModeId,
        isVehicleMoving: Boolean
    ): Boolean = isVehicleMoving && modeId == DrivingModeId.PASSENGER

    fun isShortcutRestrictedWhileMoving(
        shortcut: DrivingModeShortcut,
        isVehicleMoving: Boolean
    ): Boolean = isVehicleMoving && (
        shortcut == DrivingModeShortcut.MEDIA_LIBRARY ||
            shortcut == DrivingModeShortcut.PASSENGER_DASHBOARD
        )

    fun shouldBlockAutoSwitch(
        candidate: DrivingModeId,
        isVehicleMoving: Boolean
    ): Boolean = isVehicleMoving && candidate == DrivingModeId.PASSENGER

    /**
     * Evaluates only reliable, Android-supported triggers:
     * 1. Scheduled Night Mode based on local system clock (works offline).
     * 2. Optional GPS speed-range suggestion strictly when Location permission is granted
     *    and a live GPS fix is available (never assumes CAN-bus/vehicle speed sensors).
     *
     * Never automatically suggests Passenger Mode or distracting media controls while moving.
     */
    fun evaluateSuggestedMode(
        config: SmartDrivingModesConfig,
        localHour: Int,
        tripTelemetry: TripTelemetryState,
        isVehicleMoving: Boolean = tripTelemetry.gpsStatus == TripGpsStatus.LIVE &&
            tripTelemetry.hasGpsFix &&
            tripTelemetry.currentSpeedKmh >= 5f
    ): DrivingModeSuggestion? {
        val clean = config.sanitized()
        val auto = clean.automation

        if (auto.nightScheduleEnabled && isNightScheduleActive(localHour, auto.nightStartHour, auto.nightEndHour)) {
            if (clean.activeMode != DrivingModeId.NIGHT) {
                return DrivingModeSuggestion(
                    modeId = DrivingModeId.NIGHT,
                    reason = "System clock is inside your Night schedule (${formatHour(auto.nightStartHour)}–${formatHour(auto.nightEndHour)}).",
                    triggerLabel = "Night Schedule"
                )
            }
        }

        if (auto.gpsSpeedSuggestionEnabled &&
            tripTelemetry.gpsStatus == TripGpsStatus.LIVE &&
            tripTelemetry.hasGpsFix
        ) {
            val speed = tripTelemetry.currentSpeedKmh
            val candidate = when {
                speed >= auto.highwayThresholdKmh -> DrivingModeId.HIGHWAY
                speed <= auto.parkingSpeedThresholdKmh -> DrivingModeId.PARKING
                speed <= auto.cityMaxThresholdKmh -> DrivingModeId.CITY
                else -> null
            }
            if (candidate != null &&
                candidate != clean.activeMode &&
                !shouldBlockAutoSwitch(candidate, isVehicleMoving)
            ) {
                return DrivingModeSuggestion(
                    modeId = candidate,
                    reason = "Live GPS speed (${speed.toInt()} km/h) matches your ${candidate.title} range. Tap to switch.",
                    triggerLabel = "GPS Speed Suggestion"
                )
            }
        }
        return null
    }

    fun formatHour(hour: Int): String = String.format("%02d:00", hour.coerceIn(0, 23))
}

object SmartDrivingModesCodec {

    fun encode(config: SmartDrivingModesConfig): String {
        val clean = config.sanitized()
        val profilesObj = JSONObject()
        clean.profiles.forEach { (id, profile) ->
            profilesObj.put(id.key, encodeProfile(profile))
        }
        val autoObj = JSONObject().apply {
            put("nightEnabled", clean.automation.nightScheduleEnabled)
            put("nightStart", clean.automation.nightStartHour)
            put("nightEnd", clean.automation.nightEndHour)
            put("gpsEnabled", clean.automation.gpsSpeedSuggestionEnabled)
            put("highwayKmh", clean.automation.highwayThresholdKmh)
            put("cityMaxKmh", clean.automation.cityMaxThresholdKmh)
            put("parkingKmh", clean.automation.parkingSpeedThresholdKmh)
        }
        return JSONObject().apply {
            put("activeMode", clean.activeMode.key)
            put("profiles", profilesObj)
            put("automation", autoObj)
            put("lastSource", clean.lastSwitchSource)
            put("lastAtMs", clean.lastSwitchedAtEpochMs)
        }.toString()
    }

    fun decode(rawJson: String?): SmartDrivingModesConfig {
        if (rawJson.isNullOrBlank()) return SmartDrivingModesConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val profilesObj = obj.optJSONObject("profiles")
            val parsedProfiles = DrivingModeId.entries.associateWith { id ->
                val pObj = profilesObj?.optJSONObject(id.key)
                if (pObj != null) decodeProfile(id, pObj) else SmartDrivingModesDefaults.defaultProfile(id)
            }
            val autoObj = obj.optJSONObject("automation")
            val automation = if (autoObj != null) {
                DrivingModeAutomationConfig(
                    nightScheduleEnabled = autoObj.optBoolean("nightEnabled", false),
                    nightStartHour = autoObj.optInt("nightStart", 19),
                    nightEndHour = autoObj.optInt("nightEnd", 6),
                    gpsSpeedSuggestionEnabled = autoObj.optBoolean("gpsEnabled", false),
                    highwayThresholdKmh = autoObj.optInt("highwayKmh", 70),
                    cityMaxThresholdKmh = autoObj.optInt("cityMaxKmh", 60),
                    parkingSpeedThresholdKmh = autoObj.optInt("parkingKmh", 2)
                )
            } else {
                DrivingModeAutomationConfig()
            }
            SmartDrivingModesConfig(
                activeMode = DrivingModeId.fromKey(obj.optString("activeMode")),
                profiles = parsedProfiles,
                automation = automation,
                lastSwitchSource = obj.optString("lastSource", "Default"),
                lastSwitchedAtEpochMs = obj.optLong("lastAtMs", 0L)
            ).sanitized()
        }.getOrDefault(SmartDrivingModesConfig())
    }

    private fun encodeProfile(profile: DrivingModeProfile): JSONObject {
        val clean = profile.sanitized()
        return JSONObject().apply {
            put("applyBrightness", clean.applyBrightness)
            put("brightness", clean.brightnessPercent)
            put("applyTheme", clean.applyTheme)
            put("theme", clean.themeId.key)
            put("applyWidgetTheme", clean.applyWidgetTheme)
            put("widgetTheme", clean.widgetThemeMode.key)
            put("applyLayout", clean.applyDashboardLayout)
            put("primaryMode", clean.primaryWidgetMode.key)
            put("primarySize", clean.primaryWidgetSize.key)
            put("applyWidgets", clean.applyPreferredWidgets)
            put("widgets", JSONArray().apply { clean.preferredWidgetTypes.forEach { put(it.key) } })
            put("applySound", clean.applySoundPreferences)
            put("uiSounds", clean.uiSoundsEnabled)
            put("uiVolume", clean.uiSoundVolumePercent)
            put("soundPreset", clean.soundPreset?.key ?: "")
            put("applyClock", clean.applyClockStyle)
            put("clockStyle", clean.clockStyle.key)
            put("clockTheme", clean.clockThemeMode.key)
            put("minimalDashboard", clean.minimalDashboard)
            put("ambientSound", clean.ambientSoundEnabled)
            put("lockMediaMoving", clean.passengerMediaLockedWhileMoving)
            put("driverProfileId", clean.preferredDriverProfileId)
            put("shortcuts", JSONArray().apply { clean.preferredShortcuts.forEach { put(it.key) } })
        }
    }

    private fun decodeProfile(id: DrivingModeId, obj: JSONObject): DrivingModeProfile {
        val base = SmartDrivingModesDefaults.defaultProfile(id)
        val widgetsArr = obj.optJSONArray("widgets")
        val widgets = if (widgetsArr != null) {
            buildList {
                for (i in 0 until widgetsArr.length()) {
                    AutoDeckWidgetType.fromKey(widgetsArr.optString(i))?.let { add(it) }
                }
            }
        } else {
            base.preferredWidgetTypes
        }
        val shortcutsArr = obj.optJSONArray("shortcuts")
        val shortcuts = if (shortcutsArr != null) {
            buildList {
                for (i in 0 until shortcutsArr.length()) {
                    DrivingModeShortcut.fromKey(shortcutsArr.optString(i))?.let { add(it) }
                }
            }.ifEmpty { base.preferredShortcuts }
        } else {
            base.preferredShortcuts
        }
        val presetKey = obj.optString("soundPreset", "")
        val preset = if (presetKey.isNotBlank()) {
            SoundPreset.entries.firstOrNull { it.key.equals(presetKey, ignoreCase = true) }
        } else {
            null
        }
        return DrivingModeProfile(
            modeId = id,
            applyBrightness = obj.optBoolean("applyBrightness", base.applyBrightness),
            brightnessPercent = obj.optInt("brightness", base.brightnessPercent),
            applyTheme = obj.optBoolean("applyTheme", base.applyTheme),
            themeId = if (obj.has("theme")) AutoDeckThemeId.fromKey(obj.optString("theme")) else base.themeId,
            applyWidgetTheme = obj.optBoolean("applyWidgetTheme", base.applyWidgetTheme),
            widgetThemeMode = if (obj.has("widgetTheme")) WidgetThemeMode.fromKey(obj.optString("widgetTheme")) else base.widgetThemeMode,
            applyDashboardLayout = obj.optBoolean("applyLayout", base.applyDashboardLayout),
            primaryWidgetMode = HomePrimaryWidgetMode.fromKey(obj.optString("primaryMode", base.primaryWidgetMode.key)),
            primaryWidgetSize = HomePrimaryWidgetSize.fromKey(obj.optString("primarySize", base.primaryWidgetSize.key)),
            applyPreferredWidgets = obj.optBoolean("applyWidgets", base.applyPreferredWidgets),
            preferredWidgetTypes = widgets,
            applySoundPreferences = obj.optBoolean("applySound", base.applySoundPreferences),
            uiSoundsEnabled = obj.optBoolean("uiSounds", base.uiSoundsEnabled),
            uiSoundVolumePercent = obj.optInt("uiVolume", base.uiSoundVolumePercent),
            soundPreset = preset,
            applyClockStyle = obj.optBoolean("applyClock", base.applyClockStyle),
            clockStyle = if (obj.has("clockStyle")) DynamicClockStyle.fromKey(obj.optString("clockStyle")) else base.clockStyle,
            clockThemeMode = if (obj.has("clockTheme")) ScreensaverThemeMode.fromKey(obj.optString("clockTheme")) else base.clockThemeMode,
            minimalDashboard = obj.optBoolean("minimalDashboard", base.minimalDashboard),
            ambientSoundEnabled = obj.optBoolean("ambientSound", base.ambientSoundEnabled),
            passengerMediaLockedWhileMoving = obj.optBoolean("lockMediaMoving", base.passengerMediaLockedWhileMoving),
            preferredDriverProfileId = obj.optString("driverProfileId", base.preferredDriverProfileId),
            preferredShortcuts = shortcuts
        ).sanitized()
    }
}
