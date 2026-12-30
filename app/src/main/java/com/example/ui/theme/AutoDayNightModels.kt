package com.example.ui.theme

import androidx.compose.runtime.Immutable
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

enum class AutoDayNightMode(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    AUTO_SMART(
        key = "auto_smart",
        label = "Automatic",
        shortLabel = "Auto",
        description = "Uses verified ambient light sensor or car headlight flag when available; otherwise uses scheduled switching."
    ),
    ALWAYS_DAY(
        key = "always_day",
        label = "Always Day",
        shortLabel = "Day",
        description = "Keeps AutoDeck locked to your selected Day theme."
    ),
    ALWAYS_NIGHT(
        key = "always_night",
        label = "Always Night",
        shortLabel = "Night",
        description = "Keeps AutoDeck locked to your selected Night theme."
    ),
    OFF(
        key = "off",
        label = "Off (Manual)",
        shortLabel = "Off",
        description = "Switch between day and night themes manually."
    ),
    SUNRISE_SUNSET(
        key = "sunrise_sunset",
        label = "Sunrise / Sunset",
        shortLabel = "Sun",
        description = "Uses offline solar times from your last known GPS location (or custom switching times)."
    ),
    CAR_HEADLIGHT_FLAG(
        key = "headlight",
        label = "Car Headlight / Night Flag",
        shortLabel = "Lights",
        description = "Follows head-unit illumination broadcasts or Android car night-mode flags when exposed."
    ),
    BOTH_HEADLIGHT_PRIORITY(
        key = "both",
        label = "Headlight Priority + Sun",
        shortLabel = "Auto+",
        description = "Switches to night when headlights turn on; otherwise follows sunrise and sunset."
    );

    companion object {
        val primaryModes: List<AutoDayNightMode> = listOf(AUTO_SMART, ALWAYS_DAY, ALWAYS_NIGHT, OFF)
        val advancedModes: List<AutoDayNightMode> = listOf(SUNRISE_SUNSET, CAR_HEADLIGHT_FLAG, BOTH_HEADLIGHT_PRIORITY)

        fun fromKey(key: String?): AutoDayNightMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: OFF
    }
}

enum class AutoDayNightTarget {
    DAY,
    NIGHT,
    NO_CHANGE
}

@Immutable
data class AutoDayNightConfig(
    val mode: AutoDayNightMode = AutoDayNightMode.OFF,
    val manualFallbackEnabled: Boolean = true,
    val preferCustomSchedule: Boolean = false,
    val fallbackSunriseMinutes: Int = 6 * 60 + 30, // 06:30
    val fallbackSunsetMinutes: Int = 18 * 60 + 30, // 18:30
    val useLightSensor: Boolean = true,
    val lightSensorThresholdLux: Float = 25f,
    val useSystemBrightness: Boolean = false,
    val brightnessThresholdPercent: Int = 35,
    val smoothTransitionEnabled: Boolean = true,
    val transitionDurationMs: Int = 550,
    val lastKnownLatitude: Double? = null,
    val lastKnownLongitude: Double? = null,
    val lastKnownLocationLabel: String = ""
) {
    val hasSavedCoordinates: Boolean
        get() = lastKnownLatitude != null && lastKnownLongitude != null &&
            lastKnownLatitude in -90.0..90.0 && lastKnownLongitude in -180.0..180.0

    fun sanitized(): AutoDayNightConfig = copy(
        fallbackSunriseMinutes = fallbackSunriseMinutes.coerceIn(0, 1425),
        fallbackSunsetMinutes = fallbackSunsetMinutes.coerceIn(0, 1425),
        lightSensorThresholdLux = if (lightSensorThresholdLux.isFinite()) {
            lightSensorThresholdLux.coerceIn(5f, 300f)
        } else {
            25f
        },
        brightnessThresholdPercent = brightnessThresholdPercent.coerceIn(5, 90),
        transitionDurationMs = transitionDurationMs.coerceIn(150, 1200),
        lastKnownLatitude = lastKnownLatitude?.takeIf { it.isFinite() && it in -90.0..90.0 },
        lastKnownLongitude = lastKnownLongitude?.takeIf { it.isFinite() && it in -180.0..180.0 },
        lastKnownLocationLabel = lastKnownLocationLabel.trim().take(48)
    )
}

@Immutable
data class SolarTimes(
    val sunriseMinutes: Int,
    val sunsetMinutes: Int
)

@Immutable
data class AutoDayNightResolution(
    val target: AutoDayNightTarget,
    val sourceLabel: String,
    val sunriseMinutes: Int? = null,
    val sunsetMinutes: Int? = null,
    val isHeadlightSignalAvailable: Boolean = false,
    val isHeadlightOn: Boolean? = null,
    val usedFallbackSchedule: Boolean = false,
    val usedLightSensor: Boolean = false,
    val usedSystemBrightness: Boolean = false,
    val usedCustomSchedule: Boolean = false,
    val lightSensorAvailable: Boolean = false,
    val ambientLux: Float? = null,
    val systemBrightnessPercent: Int? = null
)

object AutoDayNightCodec {
    fun encode(config: AutoDayNightConfig): JSONObject {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("mode", clean.mode.key)
            put("fallbackEnabled", clean.manualFallbackEnabled)
            put("preferCustomSchedule", clean.preferCustomSchedule)
            put("fallbackSunrise", clean.fallbackSunriseMinutes)
            put("fallbackSunset", clean.fallbackSunsetMinutes)
            put("useLightSensor", clean.useLightSensor)
            put("lightThresholdLux", clean.lightSensorThresholdLux.toDouble())
            put("useSystemBrightness", clean.useSystemBrightness)
            put("brightnessThresholdPct", clean.brightnessThresholdPercent)
            put("smoothTransition", clean.smoothTransitionEnabled)
            put("transitionMs", clean.transitionDurationMs)
            if (clean.lastKnownLatitude != null && clean.lastKnownLongitude != null) {
                put("lat", clean.lastKnownLatitude)
                put("lon", clean.lastKnownLongitude)
            }
            put("locLabel", clean.lastKnownLocationLabel)
        }
    }

    fun decode(obj: JSONObject?): AutoDayNightConfig {
        if (obj == null) return AutoDayNightConfig()
        val lat = if (obj.has("lat") && !obj.isNull("lat")) obj.optDouble("lat") else Double.NaN
        val lon = if (obj.has("lon") && !obj.isNull("lon")) obj.optDouble("lon") else Double.NaN
        val luxRaw = obj.optDouble("lightThresholdLux", 25.0)
        return AutoDayNightConfig(
            mode = AutoDayNightMode.fromKey(obj.optString("mode")),
            manualFallbackEnabled = obj.optBoolean("fallbackEnabled", true),
            preferCustomSchedule = obj.optBoolean("preferCustomSchedule", false),
            fallbackSunriseMinutes = obj.optInt("fallbackSunrise", 6 * 60 + 30),
            fallbackSunsetMinutes = obj.optInt("fallbackSunset", 18 * 60 + 30),
            useLightSensor = obj.optBoolean("useLightSensor", true),
            lightSensorThresholdLux = if (luxRaw.isFinite()) luxRaw.toFloat() else 25f,
            useSystemBrightness = obj.optBoolean("useSystemBrightness", false),
            brightnessThresholdPercent = obj.optInt("brightnessThresholdPct", 35),
            smoothTransitionEnabled = obj.optBoolean("smoothTransition", true),
            transitionDurationMs = obj.optInt("transitionMs", 550),
            lastKnownLatitude = lat.takeIf { it.isFinite() },
            lastKnownLongitude = lon.takeIf { it.isFinite() },
            lastKnownLocationLabel = obj.optString("locLabel")
        ).sanitized()
    }
}

/**
 * Pure offline NOAA sunrise/sunset calculator (official 90.833° solar zenith).
 * Zero network calls, Android 10 compatible.
 */
object SolarScheduleCalculator {

    private const val OFFICIAL_ZENITH_DEG = 90.833

    fun calculate(
        date: LocalDate,
        latitudeDeg: Double,
        longitudeDeg: Double,
        zoneId: ZoneId
    ): SolarTimes? {
        if (!latitudeDeg.isFinite() || !longitudeDeg.isFinite()) return null
        if (latitudeDeg !in -89.5..89.5 || longitudeDeg !in -180.0..180.0) return null

        val dayOfYear = date.dayOfYear.toDouble()
        val tzOffsetHours = zoneId.rules.getOffset(date.atStartOfDay(zoneId).toInstant()).totalSeconds / 3600.0

        val sunriseUtcHours = calculateEventUtcHours(dayOfYear, latitudeDeg, longitudeDeg, isSunrise = true)
            ?: return null
        val sunsetUtcHours = calculateEventUtcHours(dayOfYear, latitudeDeg, longitudeDeg, isSunrise = false)
            ?: return null

        val sunriseLocal = normalizeHours(sunriseUtcHours + tzOffsetHours)
        val sunsetLocal = normalizeHours(sunsetUtcHours + tzOffsetHours)

        return SolarTimes(
            sunriseMinutes = (sunriseLocal * 60.0).toInt().coerceIn(0, 1439),
            sunsetMinutes = (sunsetLocal * 60.0).toInt().coerceIn(0, 1439)
        )
    }

    private fun calculateEventUtcHours(
        dayOfYear: Double,
        latitudeDeg: Double,
        longitudeDeg: Double,
        isSunrise: Boolean
    ): Double? {
        val lngHour = longitudeDeg / 15.0
        val t = if (isSunrise) {
            dayOfYear + ((6.0 - lngHour) / 24.0)
        } else {
            dayOfYear + ((18.0 - lngHour) / 24.0)
        }

        val m = (0.9856 * t) - 3.289
        val mRad = m * PI / 180.0
        var l = m + (1.916 * sin(mRad)) + (0.020 * sin(2.0 * mRad)) + 282.634
        l = normalizeDegrees(l)

        val lRad = l * PI / 180.0
        var ra = Math.toDegrees(kotlin.math.atan(0.91764 * tan(lRad)))
        ra = normalizeDegrees(ra)

        val lQuadrant = kotlin.math.floor(l / 90.0) * 90.0
        val raQuadrant = kotlin.math.floor(ra / 90.0) * 90.0
        ra = (ra + (lQuadrant - raQuadrant)) / 15.0

        val sinDec = 0.39782 * sin(lRad)
        val cosDec = cos(kotlin.math.asin(sinDec))
        val latRad = latitudeDeg * PI / 180.0

        val cosH = (cos(OFFICIAL_ZENITH_DEG * PI / 180.0) - (sinDec * sin(latRad))) / (cosDec * cos(latRad))
        if (cosH > 1.0 || cosH < -1.0) return null // Polar night or midnight sun

        var h = Math.toDegrees(acos(cosH))
        h = if (isSunrise) (360.0 - h) / 15.0 else h / 15.0

        val localMeanTime = h + ra - (0.06571 * t) - 6.622
        return normalizeHours(localMeanTime - lngHour)
    }

    private fun normalizeDegrees(deg: Double): Double {
        var r = deg % 360.0
        if (r < 0.0) r += 360.0
        return r
    }

    private fun normalizeHours(hours: Double): Double {
        var r = hours % 24.0
        if (r < 0.0) r += 24.0
        return r
    }
}

object AutoDayNightEngine {

    private const val LIGHT_SENSOR_HYSTERESIS_LUX = 15f
    private const val BRIGHTNESS_HYSTERESIS_PERCENT = 10

    fun resolveTarget(
        config: AutoDayNightConfig,
        nowEpochMs: Long,
        zoneId: ZoneId,
        headlightOn: Boolean?,
        ambientLux: Float? = null,
        hasLightSensor: Boolean = false,
        systemBrightnessPercent: Int? = null,
        previousTarget: AutoDayNightTarget? = null
    ): AutoDayNightResolution {
        val clean = config.sanitized()
        val zonedNow = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val nowMinutes = zonedNow.hour * 60 + zonedNow.minute

        val solarTimes = if (clean.hasSavedCoordinates) {
            SolarScheduleCalculator.calculate(
                date = zonedNow.toLocalDate(),
                latitudeDeg = clean.lastKnownLatitude!!,
                longitudeDeg = clean.lastKnownLongitude!!,
                zoneId = zoneId
            )
        } else {
            null
        }

        val headlightAvailable = headlightOn != null
        val usableLux = if (hasLightSensor && ambientLux != null && ambientLux.isFinite() && ambientLux >= 0f) {
            ambientLux
        } else {
            null
        }
        val usableBrightness = systemBrightnessPercent?.coerceIn(0, 100)

        fun resolveBySchedule(prefixNote: String? = null): AutoDayNightResolution {
            val useCustomNow = clean.preferCustomSchedule || solarTimes == null
            if (!useCustomNow && solarTimes != null) {
                val isDay = isDaytime(nowMinutes, solarTimes.sunriseMinutes, solarTimes.sunsetMinutes)
                val baseLabel = "Solar schedule (${formatMinutes(solarTimes.sunriseMinutes)} / ${formatMinutes(solarTimes.sunsetMinutes)})"
                return AutoDayNightResolution(
                    target = if (isDay) AutoDayNightTarget.DAY else AutoDayNightTarget.NIGHT,
                    sourceLabel = if (prefixNote.isNullOrBlank()) baseLabel else "$prefixNote • $baseLabel",
                    sunriseMinutes = solarTimes.sunriseMinutes,
                    sunsetMinutes = solarTimes.sunsetMinutes,
                    isHeadlightSignalAvailable = headlightAvailable,
                    isHeadlightOn = headlightOn,
                    usedFallbackSchedule = false,
                    usedCustomSchedule = false,
                    lightSensorAvailable = hasLightSensor,
                    ambientLux = usableLux,
                    systemBrightnessPercent = usableBrightness
                )
            }
            if (clean.manualFallbackEnabled || clean.preferCustomSchedule) {
                val isDay = isDaytime(nowMinutes, clean.fallbackSunriseMinutes, clean.fallbackSunsetMinutes)
                val baseLabel = if (clean.preferCustomSchedule) {
                    "Custom schedule (${formatMinutes(clean.fallbackSunriseMinutes)} / ${formatMinutes(clean.fallbackSunsetMinutes)})"
                } else {
                    "Fallback schedule (${formatMinutes(clean.fallbackSunriseMinutes)} / ${formatMinutes(clean.fallbackSunsetMinutes)})"
                }
                return AutoDayNightResolution(
                    target = if (isDay) AutoDayNightTarget.DAY else AutoDayNightTarget.NIGHT,
                    sourceLabel = if (prefixNote.isNullOrBlank()) baseLabel else "$prefixNote • $baseLabel",
                    sunriseMinutes = clean.fallbackSunriseMinutes,
                    sunsetMinutes = clean.fallbackSunsetMinutes,
                    isHeadlightSignalAvailable = headlightAvailable,
                    isHeadlightOn = headlightOn,
                    usedFallbackSchedule = !clean.preferCustomSchedule,
                    usedCustomSchedule = clean.preferCustomSchedule,
                    lightSensorAvailable = hasLightSensor,
                    ambientLux = usableLux,
                    systemBrightnessPercent = usableBrightness
                )
            }
            return AutoDayNightResolution(
                target = AutoDayNightTarget.NO_CHANGE,
                sourceLabel = "Waiting for GPS location or custom schedule",
                isHeadlightSignalAvailable = headlightAvailable,
                isHeadlightOn = headlightOn,
                lightSensorAvailable = hasLightSensor,
                ambientLux = usableLux,
                systemBrightnessPercent = usableBrightness
            )
        }

        fun resolveByLightSensor(): AutoDayNightResolution? {
            if (!clean.useLightSensor || usableLux == null) return null
            val nightMax = clean.lightSensorThresholdLux
            val dayMin = nightMax + LIGHT_SENSOR_HYSTERESIS_LUX
            val target = when {
                usableLux <= nightMax -> AutoDayNightTarget.NIGHT
                usableLux >= dayMin -> AutoDayNightTarget.DAY
                previousTarget == AutoDayNightTarget.DAY || previousTarget == AutoDayNightTarget.NIGHT -> previousTarget
                else -> return null
            }
            val label = String.format(
                Locale.US,
                "Ambient light sensor (%.0f lx • threshold %.0f lx)",
                usableLux,
                nightMax
            )
            return AutoDayNightResolution(
                target = target,
                sourceLabel = label,
                sunriseMinutes = solarTimes?.sunriseMinutes ?: clean.fallbackSunriseMinutes,
                sunsetMinutes = solarTimes?.sunsetMinutes ?: clean.fallbackSunsetMinutes,
                isHeadlightSignalAvailable = headlightAvailable,
                isHeadlightOn = headlightOn,
                usedLightSensor = true,
                lightSensorAvailable = true,
                ambientLux = usableLux,
                systemBrightnessPercent = usableBrightness
            )
        }

        fun resolveByBrightness(): AutoDayNightResolution? {
            if (!clean.useSystemBrightness || usableBrightness == null) return null
            val nightMax = clean.brightnessThresholdPercent
            val dayMin = (nightMax + BRIGHTNESS_HYSTERESIS_PERCENT).coerceAtMost(100)
            val target = when {
                usableBrightness <= nightMax -> AutoDayNightTarget.NIGHT
                usableBrightness >= dayMin -> AutoDayNightTarget.DAY
                previousTarget == AutoDayNightTarget.DAY || previousTarget == AutoDayNightTarget.NIGHT -> previousTarget
                else -> return null
            }
            return AutoDayNightResolution(
                target = target,
                sourceLabel = "System brightness ($usableBrightness% • threshold $nightMax%)",
                sunriseMinutes = solarTimes?.sunriseMinutes ?: clean.fallbackSunriseMinutes,
                sunsetMinutes = solarTimes?.sunsetMinutes ?: clean.fallbackSunsetMinutes,
                isHeadlightSignalAvailable = headlightAvailable,
                isHeadlightOn = headlightOn,
                usedSystemBrightness = true,
                lightSensorAvailable = hasLightSensor,
                ambientLux = usableLux,
                systemBrightnessPercent = usableBrightness
            )
        }

        return when (clean.mode) {
            AutoDayNightMode.OFF -> AutoDayNightResolution(
                target = AutoDayNightTarget.NO_CHANGE,
                sourceLabel = "Manual mode",
                sunriseMinutes = solarTimes?.sunriseMinutes,
                sunsetMinutes = solarTimes?.sunsetMinutes,
                isHeadlightSignalAvailable = headlightAvailable,
                isHeadlightOn = headlightOn,
                lightSensorAvailable = hasLightSensor,
                ambientLux = usableLux,
                systemBrightnessPercent = usableBrightness
            )

            AutoDayNightMode.ALWAYS_DAY -> AutoDayNightResolution(
                target = AutoDayNightTarget.DAY,
                sourceLabel = "Always Day override",
                sunriseMinutes = solarTimes?.sunriseMinutes,
                sunsetMinutes = solarTimes?.sunsetMinutes,
                isHeadlightSignalAvailable = headlightAvailable,
                isHeadlightOn = headlightOn,
                lightSensorAvailable = hasLightSensor,
                ambientLux = usableLux,
                systemBrightnessPercent = usableBrightness
            )

            AutoDayNightMode.ALWAYS_NIGHT -> AutoDayNightResolution(
                target = AutoDayNightTarget.NIGHT,
                sourceLabel = "Always Night override",
                sunriseMinutes = solarTimes?.sunriseMinutes,
                sunsetMinutes = solarTimes?.sunsetMinutes,
                isHeadlightSignalAvailable = headlightAvailable,
                isHeadlightOn = headlightOn,
                lightSensorAvailable = hasLightSensor,
                ambientLux = usableLux,
                systemBrightnessPercent = usableBrightness
            )

            AutoDayNightMode.AUTO_SMART -> {
                if (headlightOn != null) {
                    AutoDayNightResolution(
                        target = if (headlightOn) AutoDayNightTarget.NIGHT else AutoDayNightTarget.DAY,
                        sourceLabel = if (headlightOn) "Headlight / night flag: ON" else "Headlight / night flag: OFF",
                        sunriseMinutes = solarTimes?.sunriseMinutes ?: clean.fallbackSunriseMinutes,
                        sunsetMinutes = solarTimes?.sunsetMinutes ?: clean.fallbackSunsetMinutes,
                        isHeadlightSignalAvailable = true,
                        isHeadlightOn = headlightOn,
                        lightSensorAvailable = hasLightSensor,
                        ambientLux = usableLux,
                        systemBrightnessPercent = usableBrightness
                    )
                } else {
                    resolveByLightSensor()
                        ?: resolveByBrightness()
                        ?: resolveBySchedule(
                            prefixNote = if (clean.useLightSensor && !hasLightSensor) "No light sensor" else null
                        )
                }
            }

            AutoDayNightMode.SUNRISE_SUNSET -> resolveBySchedule()

            AutoDayNightMode.CAR_HEADLIGHT_FLAG -> {
                if (headlightOn != null) {
                    AutoDayNightResolution(
                        target = if (headlightOn) AutoDayNightTarget.NIGHT else AutoDayNightTarget.DAY,
                        sourceLabel = if (headlightOn) "Car headlight / night flag: ON" else "Car headlight / night flag: OFF",
                        sunriseMinutes = solarTimes?.sunriseMinutes,
                        sunsetMinutes = solarTimes?.sunsetMinutes,
                        isHeadlightSignalAvailable = true,
                        isHeadlightOn = headlightOn,
                        lightSensorAvailable = hasLightSensor,
                        ambientLux = usableLux,
                        systemBrightnessPercent = usableBrightness
                    )
                } else if (clean.manualFallbackEnabled || clean.preferCustomSchedule) {
                    resolveBySchedule(prefixNote = "No headlight flag")
                } else {
                    AutoDayNightResolution(
                        target = AutoDayNightTarget.NO_CHANGE,
                        sourceLabel = "Headlight flag not exposed by head unit",
                        sunriseMinutes = solarTimes?.sunriseMinutes,
                        sunsetMinutes = solarTimes?.sunsetMinutes,
                        isHeadlightSignalAvailable = false,
                        isHeadlightOn = null,
                        lightSensorAvailable = hasLightSensor,
                        ambientLux = usableLux,
                        systemBrightnessPercent = usableBrightness
                    )
                }
            }

            AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY -> {
                if (headlightOn != null) {
                    AutoDayNightResolution(
                        target = if (headlightOn) AutoDayNightTarget.NIGHT else AutoDayNightTarget.DAY,
                        sourceLabel = if (headlightOn) "Headlight priority: ON (Night)" else "Headlight priority: OFF (Day)",
                        sunriseMinutes = solarTimes?.sunriseMinutes,
                        sunsetMinutes = solarTimes?.sunsetMinutes,
                        isHeadlightSignalAvailable = true,
                        isHeadlightOn = headlightOn,
                        lightSensorAvailable = hasLightSensor,
                        ambientLux = usableLux,
                        systemBrightnessPercent = usableBrightness
                    )
                } else {
                    resolveBySchedule()
                }
            }
        }
    }

    fun resolveThemeForTarget(
        target: AutoDayNightTarget,
        preferredDayTheme: AutoDeckThemeId,
        preferredNightTheme: AutoDeckThemeId
    ): AutoDeckThemeId? = when (target) {
        AutoDayNightTarget.NO_CHANGE -> null
        AutoDayNightTarget.DAY -> {
            if (AutoDeckThemeEngine.resolvePalette(preferredDayTheme).isLightTheme) {
                preferredDayTheme
            } else {
                AutoDeckThemeId.WHITE_MODE
            }
        }
        AutoDayNightTarget.NIGHT -> {
            if (!AutoDeckThemeEngine.resolvePalette(preferredNightTheme).isLightTheme) {
                preferredNightTheme
            } else {
                AutoDeckThemeId.OBSIDIAN_COBALT
            }
        }
    }

    fun isDaytime(nowMinutes: Int, sunriseMinutes: Int, sunsetMinutes: Int): Boolean {
        return if (sunriseMinutes <= sunsetMinutes) {
            nowMinutes in sunriseMinutes until sunsetMinutes
        } else {
            nowMinutes >= sunriseMinutes || nowMinutes < sunsetMinutes
        }
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 1439)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }
}
