package com.example.widgets

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WeatherWidgetRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun refreshWeather(
        fallbackLat: Double? = null,
        fallbackLon: Double? = null,
        fallbackLabel: String = ""
    ): WidgetWeatherSnapshot = withContext(Dispatchers.IO) {
        val online = isValidatedInternetAvailable()
        val hasLocPerm = hasLocationPermission()
        val cached = readCachedSnapshot(isOnline = online, hasLocationPermission = hasLocPerm)

        if (!online) {
            return@withContext cached
        }

        val resolvedFix = resolveCoordinates(hasLocPerm, fallbackLat, fallbackLon, fallbackLabel)
        if (resolvedFix == null) {
            return@withContext cached.copy(
                isOnline = true,
                hasLocationPermission = hasLocPerm,
                hasFix = false,
                statusDetail = if (!hasLocPerm) {
                    "Grant Location permission or open AutoDeck Maps for local weather."
                } else {
                    "Waiting for GPS location fix."
                }
            )
        }

        val (lat, lon, label) = resolvedFix
        val fetched = fetchOpenMeteo(lat, lon, label)
        if (fetched != null) {
            saveCachedSnapshot(fetched)
            fetched.copy(isOnline = true, hasLocationPermission = hasLocPerm)
        } else {
            cached.copy(
                isOnline = true,
                hasLocationPermission = hasLocPerm,
                statusDetail = if (cached.temperatureC != null) {
                    "Weather service unreachable • Showing last cached reading"
                } else {
                    "Weather service unreachable"
                }
            )
        }
    }

    fun readCachedSnapshot(
        isOnline: Boolean = isValidatedInternetAvailable(),
        hasLocationPermission: Boolean = hasLocationPermission()
    ): WidgetWeatherSnapshot {
        val hasTemp = prefs.contains(KEY_TEMP_C)
        val temp = if (hasTemp) prefs.getFloat(KEY_TEMP_C, 0f).toDouble() else null
        val wind = if (prefs.contains(KEY_WIND_KMH)) prefs.getFloat(KEY_WIND_KMH, 0f).toDouble() else null
        val updated = prefs.getLong(KEY_UPDATED_AT, 0L)
        val condition = prefs.getString(KEY_CONDITION, "").orEmpty()
        val label = prefs.getString(KEY_LOCATION_LABEL, "").orEmpty()
        return WidgetWeatherSnapshot(
            isOnline = isOnline,
            hasLocationPermission = hasLocationPermission,
            hasFix = temp != null,
            locationLabel = label,
            temperatureC = temp,
            conditionLabel = condition,
            windKmh = wind,
            updatedAtEpochMs = updated,
            isCachedOffline = temp != null && !isOnline,
            statusDetail = when {
                temp == null && !isOnline -> "Offline • No cached weather data"
                !isOnline && updated > 0L -> "Offline • Last updated ${formatTimeLabel(updated)}"
                else -> ""
            }
        )
    }

    private fun saveCachedSnapshot(snapshot: WidgetWeatherSnapshot) {
        val editor = prefs.edit()
        snapshot.temperatureC?.let { editor.putFloat(KEY_TEMP_C, it.toFloat()) }
        snapshot.windKmh?.let { editor.putFloat(KEY_WIND_KMH, it.toFloat()) }
        editor.putString(KEY_CONDITION, snapshot.conditionLabel)
        editor.putString(KEY_LOCATION_LABEL, snapshot.locationLabel)
        editor.putLong(KEY_UPDATED_AT, snapshot.updatedAtEpochMs)
        editor.apply()
    }

    private fun isValidatedInternetAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private fun resolveCoordinates(
        hasLocPerm: Boolean,
        fallbackLat: Double?,
        fallbackLon: Double?,
        fallbackLabel: String
    ): Triple<Double, Double, String>? {
        if (hasLocPerm) {
            val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var best: Location? = null
            for (provider in providers) {
                val loc = runCatching { lm?.getLastKnownLocation(provider) }.getOrNull() ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            }
            if (best != null) {
                val label = fallbackLabel.ifBlank {
                    String.format(Locale.US, "%.2f°, %.2f°", best.latitude, best.longitude)
                }
                return Triple(best.latitude, best.longitude, label)
            }
        }
        if (fallbackLat != null && fallbackLon != null) {
            return Triple(
                fallbackLat,
                fallbackLon,
                fallbackLabel.ifBlank { String.format(Locale.US, "%.2f°, %.2f°", fallbackLat, fallbackLon) }
            )
        }
        return null
    }

    private fun fetchOpenMeteo(lat: Double, lon: Double, label: String): WidgetWeatherSnapshot? {
        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,wind_speed_10m",
            lat,
            lon
        )
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                requestMethod = "GET"
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val current = json.optJSONObject("current") ?: return null
            val temp = current.optDouble("temperature_2m", Double.NaN)
            if (temp.isNaN()) return null
            val code = current.optInt("weather_code", -1)
            val wind = current.optDouble("wind_speed_10m", Double.NaN).takeIf { !it.isNaN() }
            val now = System.currentTimeMillis()
            WidgetWeatherSnapshot(
                isOnline = true,
                hasLocationPermission = true,
                hasFix = true,
                locationLabel = label,
                temperatureC = temp,
                conditionLabel = mapWmoWeatherCode(code),
                windKmh = wind,
                updatedAtEpochMs = now,
                isCachedOffline = false,
                statusDetail = "Live • Updated ${formatTimeLabel(now)}"
            )
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "autodeck_widget_weather"
        private const val KEY_TEMP_C = "temp_c"
        private const val KEY_WIND_KMH = "wind_kmh"
        private const val KEY_CONDITION = "condition"
        private const val KEY_LOCATION_LABEL = "location_label"
        private const val KEY_UPDATED_AT = "updated_at_ms"

        fun formatTimeLabel(epochMs: Long): String {
            if (epochMs <= 0L) return ""
            return SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()).format(Date(epochMs))
        }

        fun mapWmoWeatherCode(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1, 2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog / Mist"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 65, 66, 67 -> "Rain"
            71, 73, 75, 77 -> "Snow"
            80, 81, 82 -> "Rain Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Local Weather"
        }
    }
}

class CalendarWidgetRepository(context: Context) {

    private val appContext = context.applicationContext

    suspend fun loadUpcomingEvents(): WidgetCalendarSnapshot = withContext(Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return@withContext WidgetCalendarSnapshot(
                hasPermission = false,
                isConfigured = false,
                upcomingEvents = emptyList()
            )
        }

        val hasAccounts = runCatching {
            appContext.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars._ID),
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                null
            )?.use { cursor -> cursor.count > 0 } ?: false
        }.getOrDefault(false)

        val now = System.currentTimeMillis()
        val end = now + 48L * 60L * 60L * 1000L
        val events = runCatching {
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, now)
            ContentUris.appendId(builder, end)
            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION
            )
            appContext.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                buildList {
                    val idIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                    val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                    val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                    val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                    val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                    while (cursor.moveToNext() && size < 4) {
                        val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty().trim() else ""
                        if (title.isBlank()) continue
                        add(
                            CalendarAgendaItem(
                                id = if (idIdx >= 0) cursor.getLong(idIdx) else size.toLong(),
                                title = title,
                                startEpochMs = if (beginIdx >= 0) cursor.getLong(beginIdx) else now,
                                allDay = allDayIdx >= 0 && cursor.getInt(allDayIdx) == 1,
                                location = if (locIdx >= 0) cursor.getString(locIdx).orEmpty().trim() else ""
                            )
                        )
                    }
                }
            } ?: emptyList()
        }.getOrDefault(emptyList())

        WidgetCalendarSnapshot(
            hasPermission = true,
            isConfigured = hasAccounts || events.isNotEmpty(),
            upcomingEvents = events
        )
    }
}
