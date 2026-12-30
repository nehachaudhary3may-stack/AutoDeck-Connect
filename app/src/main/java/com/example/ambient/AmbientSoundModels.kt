package com.example.ambient

import com.example.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class AmbientSoundCategory(val label: String) {
    NATURE("Nature"),
    WEATHER("Weather"),
    WARMTH("Warmth"),
    FOCUS("Focus"),
    IMPORTED("USB / Local")
}

data class AmbientSoundTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: AmbientSoundCategory,
    val rawResName: String? = null,
    val customUri: String? = null,
    val isBuiltIn: Boolean = true,
    val defaultVolume: Float = 0.7f
)

enum class AmbientSleepTimerPreset(val minutes: Int, val label: String) {
    OFF(0, "Off"),
    MIN_15(15, "15m"),
    MIN_30(30, "30m"),
    MIN_45(45, "45m"),
    MIN_60(60, "60m"),
    MIN_90(90, "90m")
}

data class AmbientStudioConfig(
    val masterVolume: Float = 0.8f,
    val trackVolumes: Map<String, Float> = emptyMap(),
    val importedTracks: List<AmbientSoundTrack> = emptyList(),
    val lastSleepTimerMinutes: Int = 0
)

val builtInAmbientTracks: List<AmbientSoundTrack> = listOf(
    AmbientSoundTrack(
        id = "rain",
        title = "Rain",
        subtitle = "Steady rain on cabin glass",
        category = AmbientSoundCategory.WEATHER,
        rawResName = "ambient_rain",
        defaultVolume = 0.75f
    ),
    AmbientSoundTrack(
        id = "forest",
        title = "Forest",
        subtitle = "Soft canopy rustle & breeze",
        category = AmbientSoundCategory.NATURE,
        rawResName = "ambient_forest",
        defaultVolume = 0.70f
    ),
    AmbientSoundTrack(
        id = "ocean",
        title = "Ocean Waves",
        subtitle = "Gentle rolling coastal surf",
        category = AmbientSoundCategory.NATURE,
        rawResName = "ambient_ocean",
        defaultVolume = 0.72f
    ),
    AmbientSoundTrack(
        id = "stream",
        title = "Water Stream",
        subtitle = "Calm flowing mountain brook",
        category = AmbientSoundCategory.NATURE,
        rawResName = "ambient_stream",
        defaultVolume = 0.68f
    ),
    AmbientSoundTrack(
        id = "wind",
        title = "Wind",
        subtitle = "Smooth open-air breeze",
        category = AmbientSoundCategory.WEATHER,
        rawResName = "ambient_wind",
        defaultVolume = 0.65f
    ),
    AmbientSoundTrack(
        id = "fireplace",
        title = "Fireplace",
        subtitle = "Warm hearth & soft crackle",
        category = AmbientSoundCategory.WARMTH,
        rawResName = "ambient_fireplace",
        defaultVolume = 0.70f
    ),
    AmbientSoundTrack(
        id = "white_noise",
        title = "White Noise",
        subtitle = "Balanced cabin sound masking",
        category = AmbientSoundCategory.FOCUS,
        rawResName = "ambient_white_noise",
        defaultVolume = 0.55f
    )
)

fun resolveBuiltInRawResId(rawResName: String?): Int? = when (rawResName) {
    "ambient_rain" -> R.raw.ambient_rain
    "ambient_forest" -> R.raw.ambient_forest
    "ambient_ocean" -> R.raw.ambient_ocean
    "ambient_stream" -> R.raw.ambient_stream
    "ambient_wind" -> R.raw.ambient_wind
    "ambient_fireplace" -> R.raw.ambient_fireplace
    "ambient_white_noise" -> R.raw.ambient_white_noise
    else -> null
}

val defaultAmbientTrackVolumes: Map<String, Float> = builtInAmbientTracks.associate {
    it.id to it.defaultVolume
}

data class AmbientStudioUiState(
    val builtInTracks: List<AmbientSoundTrack> = builtInAmbientTracks,
    val importedTracks: List<AmbientSoundTrack> = emptyList(),
    val playingTrackIds: Set<String> = emptySet(),
    val isMasterPaused: Boolean = false,
    val masterVolume: Float = 0.8f,
    val trackVolumes: Map<String, Float> = defaultAmbientTrackVolumes,
    val sleepTimerMinutes: Int = 0,
    val sleepTimerRemainingSec: Int = 0,
    val errorNotice: String? = null
) {
    val allTracks: List<AmbientSoundTrack>
        get() = builtInTracks + importedTracks

    val activeTracks: List<AmbientSoundTrack>
        get() = allTracks.filter { it.id in playingTrackIds }

    val hasActiveMix: Boolean
        get() = playingTrackIds.isNotEmpty()

    val isAudiblyPlaying: Boolean
        get() = playingTrackIds.isNotEmpty() && !isMasterPaused

    val activeCount: Int
        get() = playingTrackIds.size

    fun volumeFor(track: AmbientSoundTrack): Float =
        (trackVolumes[track.id] ?: track.defaultVolume).coerceIn(0f, 1f)

    val statusBadgeText: String
        get() = when {
            playingTrackIds.isEmpty() -> "Idle"
            isMasterPaused -> "Paused (${playingTrackIds.size})"
            playingTrackIds.size == 1 -> "1 Playing"
            else -> "${playingTrackIds.size} Mixing"
        }
}

fun formatRemainingTimer(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

object AmbientStudioCodec {
    private const val KEY_MASTER_VOLUME = "master_volume"
    private const val KEY_TRACK_VOLUMES = "track_volumes"
    private const val KEY_IMPORTED_TRACKS = "imported_tracks"
    private const val KEY_LAST_TIMER = "last_sleep_timer_minutes"

    fun encode(config: AmbientStudioConfig): String {
        val root = JSONObject()
        root.put(KEY_MASTER_VOLUME, config.masterVolume.coerceIn(0f, 1f).toDouble())
        root.put(KEY_LAST_TIMER, config.lastSleepTimerMinutes.coerceIn(0, 180))

        val volumesJson = JSONObject()
        config.trackVolumes.forEach { (id, vol) ->
            if (id.isNotBlank()) {
                volumesJson.put(id, vol.coerceIn(0f, 1f).toDouble())
            }
        }
        root.put(KEY_TRACK_VOLUMES, volumesJson)

        val importedJson = JSONArray()
        config.importedTracks.forEach { track ->
            val uri = track.customUri
            if (!uri.isNullOrBlank()) {
                importedJson.put(
                    JSONObject().apply {
                        put("id", track.id)
                        put("title", track.title)
                        put("subtitle", track.subtitle)
                        put("customUri", uri)
                        put("defaultVolume", track.defaultVolume.coerceIn(0f, 1f).toDouble())
                    }
                )
            }
        }
        root.put(KEY_IMPORTED_TRACKS, importedJson)
        return root.toString()
    }

    fun decode(raw: String?): AmbientStudioConfig {
        if (raw.isNullOrBlank()) return AmbientStudioConfig()
        return runCatching {
            val root = JSONObject(raw)
            val master = root.optDouble(KEY_MASTER_VOLUME, 0.8).toFloat().coerceIn(0f, 1f)
            val lastTimer = root.optInt(KEY_LAST_TIMER, 0).coerceIn(0, 180)

            val volumes = linkedMapOf<String, Float>()
            val volumesObj = root.optJSONObject(KEY_TRACK_VOLUMES)
            if (volumesObj != null) {
                val keys = volumesObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val v = volumesObj.optDouble(key, Double.NaN)
                    if (!v.isNaN()) {
                        volumes[key] = v.toFloat().coerceIn(0f, 1f)
                    }
                }
            }

            val imported = mutableListOf<AmbientSoundTrack>()
            val arr = root.optJSONArray(KEY_IMPORTED_TRACKS)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val uri = obj.optString("customUri").trim()
                    if (id.isBlank() || uri.isBlank()) continue
                    val title = obj.optString("title").trim().ifBlank { "Imported Sound" }
                    val subtitle = obj.optString("subtitle").trim().ifBlank { "Imported from USB / Local" }
                    val defaultVol = obj.optDouble("defaultVolume", 0.7).toFloat().coerceIn(0f, 1f)
                    imported.add(
                        AmbientSoundTrack(
                            id = id,
                            title = title,
                            subtitle = subtitle,
                            category = AmbientSoundCategory.IMPORTED,
                            rawResName = null,
                            customUri = uri,
                            isBuiltIn = false,
                            defaultVolume = defaultVol
                        )
                    )
                }
            }

            AmbientStudioConfig(
                masterVolume = master,
                trackVolumes = volumes,
                importedTracks = imported,
                lastSleepTimerMinutes = lastTimer
            )
        }.getOrElse { AmbientStudioConfig() }
    }
}
