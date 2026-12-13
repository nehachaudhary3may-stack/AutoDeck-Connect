package com.example.launcher

/**
 * Defines the exact 6 Smart Apps Dashboard cards displayed in a 2-column x 3-row layout
 * on AutoDeck 2.0 Home Page 2 in their exact specified order:
 * 1. Google Maps
 * 2. Compass
 * 3. Audio Equalizer
 * 4. Creta Offline Voice Assistant
 * 5. Trip Computer
 * 6. Video Player
 */
enum class HomePage2TileId(
    val key: String,
    val defaultLabel: String,
    val supportsInstalledAppDetection: Boolean
) {
    GOOGLE_MAPS(
        key = "google_maps",
        defaultLabel = "Google Maps",
        supportsInstalledAppDetection = true
    ),
    COMPASS(
        key = "compass",
        defaultLabel = "Compass",
        supportsInstalledAppDetection = false
    ),
    AUDIO_EQUALIZER(
        key = "audio_equalizer",
        defaultLabel = "Audio Equalizer",
        supportsInstalledAppDetection = false
    ),
    CRETA_VOICE(
        key = "creta_voice",
        defaultLabel = "Creta Offline Voice Assistant",
        supportsInstalledAppDetection = false
    ),
    TRIP_COMPUTER(
        key = "trip_computer",
        defaultLabel = "Trip Computer",
        supportsInstalledAppDetection = false
    ),
    VIDEO_PLAYER(
        key = "video_player",
        defaultLabel = "Video Player",
        supportsInstalledAppDetection = true
    );

    companion object {
        val defaultOrder: List<HomePage2TileId> = entries.toList()
        val defaultOrderKeys: List<String> = entries.map { it.key }

        fun fromKey(key: String?): HomePage2TileId? =
            entries.firstOrNull { it.key == key }

        fun normalizeOrder(savedKeys: List<String>): List<HomePage2TileId> {
            val seen = LinkedHashSet<HomePage2TileId>(entries.size)
            for (key in savedKeys) {
                val match = fromKey(key.trim())
                if (match != null) {
                    seen.add(match)
                }
            }
            for (tile in entries) {
                seen.add(tile)
            }
            return seen.toList()
        }

        fun encodeOrderKeys(keys: List<String>): String =
            normalizeOrder(keys).joinToString(",") { it.key }

        fun decodeOrderKeys(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return defaultOrderKeys
            val parsed = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            return normalizeOrder(parsed).map { it.key }
        }
    }
}
