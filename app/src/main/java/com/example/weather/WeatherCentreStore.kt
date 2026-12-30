package com.example.weather

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * User-entered local weather reading for strictly offline Weather Centre use.
 * Always labeled as manual/offline — never presented as live telemetry.
 */
data class ManualWeatherReading(
    val locationLabel: String = "",
    val temperatureC: Double? = null,
    val conditionLabel: String = "",
    val humidityPercent: Int? = null,
    val windKmh: Double? = null,
    val recordedAtEpochMs: Long = 0L
) {
    val hasData: Boolean get() = temperatureC != null || conditionLabel.isNotBlank()
}

data class SavedOfflineForecast(
    val id: String = UUID.randomUUID().toString().take(8),
    val dayLabel: String,
    val minTempC: Double,
    val maxTempC: Double,
    val condition: String,
    val notes: String = "",
    val savedAtEpochMs: Long = System.currentTimeMillis()
)

data class WeatherCentreLocalData(
    val manualReading: ManualWeatherReading? = null,
    val savedForecasts: List<SavedOfflineForecast> = emptyList()
)

object WeatherCentreCodec {

    fun encode(data: WeatherCentreLocalData): String {
        val root = JSONObject()
        data.manualReading?.let { reading ->
            root.put(
                "manual",
                JSONObject().apply {
                    put("loc", reading.locationLabel)
                    if (reading.temperatureC != null) put("temp", reading.temperatureC)
                    put("cond", reading.conditionLabel)
                    if (reading.humidityPercent != null) put("hum", reading.humidityPercent)
                    if (reading.windKmh != null) put("wind", reading.windKmh)
                    put("ts", reading.recordedAtEpochMs)
                }
            )
        }
        val arr = JSONArray()
        data.savedForecasts.forEach { fc ->
            arr.put(
                JSONObject().apply {
                    put("id", fc.id)
                    put("day", fc.dayLabel)
                    put("min", fc.minTempC)
                    put("max", fc.maxTempC)
                    put("cond", fc.condition)
                    put("notes", fc.notes)
                    put("ts", fc.savedAtEpochMs)
                }
            )
        }
        root.put("forecasts", arr)
        return root.toString()
    }

    fun decode(rawJson: String?): WeatherCentreLocalData {
        if (rawJson.isNullOrBlank()) return WeatherCentreLocalData()
        return runCatching {
            val root = JSONObject(rawJson)
            val manualObj = root.optJSONObject("manual")
            val manual = manualObj?.let { obj ->
                ManualWeatherReading(
                    locationLabel = obj.optString("loc").trim(),
                    temperatureC = if (obj.has("temp")) obj.optDouble("temp") else null,
                    conditionLabel = obj.optString("cond").trim(),
                    humidityPercent = if (obj.has("hum")) obj.optInt("hum") else null,
                    windKmh = if (obj.has("wind")) obj.optDouble("wind") else null,
                    recordedAtEpochMs = obj.optLong("ts", 0L)
                ).takeIf { it.hasData }
            }
            val arr = root.optJSONArray("forecasts")
            val forecasts = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val day = obj.optString("day").trim()
                        if (day.isEmpty()) continue
                        add(
                            SavedOfflineForecast(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
                                dayLabel = day,
                                minTempC = obj.optDouble("min", 0.0),
                                maxTempC = obj.optDouble("max", 0.0),
                                condition = obj.optString("cond").trim(),
                                notes = obj.optString("notes").trim(),
                                savedAtEpochMs = obj.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }
            WeatherCentreLocalData(manualReading = manual, savedForecasts = forecasts)
        }.getOrDefault(WeatherCentreLocalData())
    }

    /**
     * Produces an honest freshness badge for any timestamped weather entry.
     */
    fun freshnessLabel(
        isLiveSource: Boolean,
        isManual: Boolean,
        updatedAtEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (updatedAtEpochMs <= 0L) return if (isManual) "Offline • Manual" else "Offline • No data"
        val ageMinutes = ((nowMs - updatedAtEpochMs).coerceAtLeast(0L)) / 60_000L
        val ageLabel = when {
            ageMinutes < 1L -> "just now"
            ageMinutes < 60L -> "${ageMinutes}m ago"
            ageMinutes < 48L * 60L -> "${ageMinutes / 60L}h ago"
            else -> "${ageMinutes / (24L * 60L)}d ago"
        }
        return when {
            isManual -> "Offline • Manual ($ageLabel)"
            isLiveSource && ageMinutes < 90L -> "Live • Updated $ageLabel"
            else -> "Stale • Cached $ageLabel"
        }
    }
}

/**
 * SharedPreferences-backed local store for Weather Centre manual readings & offline forecasts.
 */
class WeatherCentreStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): WeatherCentreLocalData =
        WeatherCentreCodec.decode(prefs.getString(KEY_LOCAL_DATA, null))

    fun saveManualReading(reading: ManualWeatherReading?): WeatherCentreLocalData {
        val next = load().copy(manualReading = reading)
        persist(next)
        return next
    }

    fun addForecast(forecast: SavedOfflineForecast): WeatherCentreLocalData {
        val existing = load()
        val next = existing.copy(savedForecasts = (listOf(forecast) + existing.savedForecasts).take(14))
        persist(next)
        return next
    }

    fun deleteForecast(id: String): WeatherCentreLocalData {
        val existing = load()
        val next = existing.copy(savedForecasts = existing.savedForecasts.filterNot { it.id == id })
        persist(next)
        return next
    }

    private fun persist(data: WeatherCentreLocalData) {
        prefs.edit().putString(KEY_LOCAL_DATA, WeatherCentreCodec.encode(data)).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_weather_centre_local"
        private const val KEY_LOCAL_DATA = "weather_centre_local_json"
    }
}
