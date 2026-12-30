package com.example.menu

import com.example.video.DrivingSafetyState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class PassengerShortcutId(
    val key: String,
    val title: String,
    val subtitle: String,
    val isVideoContent: Boolean = false
) {
    MUSIC_SOURCES("music_sources", "Music Sources", "USB, Bluetooth & radio apps"),
    USB_MUSIC("usb_music", "USB Music", "Offline audio playback"),
    MEDIA_LIBRARY("media_library", "Media Library", "Songs, albums & playlists"),
    PHOTO_GALLERY("photo_gallery", "Photo Gallery", "Photos & slideshow"),
    EQUALIZER("equalizer", "Sound Studio", "EQ & cabin sound tuning"),
    MAPS("maps", "Maps", "Route & navigation view"),
    WEATHER("weather", "Weather", "Local forecast & conditions"),
    VIDEO_PLAYER("video_player", "Video Player", "Parked only — safety locked while moving", isVideoContent = true);

    companion object {
        val defaultKeys: Set<String> = entries.map { it.key }.toSet()

        fun fromKey(key: String?): PassengerShortcutId? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

data class PassengerModeConfig(
    val isActive: Boolean = false,
    val enabledShortcutKeys: Set<String> = PassengerShortcutId.defaultKeys,
    val allowedAppPackages: Set<String> = emptySet(),
    val showClockAndDate: Boolean = true,
    val showSpeedAndMovement: Boolean = true,
    val showEssentialAlerts: Boolean = true,
    val showNavigationQuickLink: Boolean = true,
    val lockVideoWhileMoving: Boolean = true
) {
    fun enabledShortcuts(): List<PassengerShortcutId> =
        PassengerShortcutId.entries.filter { it.key in enabledShortcutKeys }

    fun sanitized(): PassengerModeConfig {
        val validKeys = PassengerShortcutId.entries.map { it.key }.toSet()
        val cleanShortcuts = enabledShortcutKeys.filter { it in validKeys }.toSet()
        val cleanPackages = allowedAppPackages
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= 160 }
            .take(24)
            .toSet()
        return copy(
            enabledShortcutKeys = cleanShortcuts,
            allowedAppPackages = cleanPackages
        )
    }
}

enum class PassengerVideoAccessStatus {
    BLOCKED_MOVING,
    PARKED_ONLY_CAUTION,
    ALLOWED_PARKED
}

object PassengerSafetyPolicy {
    private val VIDEO_KEYWORDS = listOf(
        "youtube", "netflix", "primevideo", "prime video", "hotstar", "disney",
        "mxplayer", "mx player", "vlc", "plex", "hulu", "jiocinema", "sonyliv",
        "zee5", "twitch", "tiktok", "video"
    )

    /**
     * Evaluates video access conservatively.
     * Note: Always returns [PassengerVideoAccessStatus.BLOCKED_MOVING] when GPS reports motion,
     * regardless of user toggles, so Passenger Mode never bypasses driver safety restrictions.
     */
    fun evaluateVideoAccess(drivingSafety: DrivingSafetyState): PassengerVideoAccessStatus {
        return when {
            drivingSafety.isVehicleMoving -> PassengerVideoAccessStatus.BLOCKED_MOVING
            drivingSafety.hasGpsSpeedLock -> PassengerVideoAccessStatus.ALLOWED_PARKED
            else -> PassengerVideoAccessStatus.PARKED_ONLY_CAUTION
        }
    }

    fun isLikelyVideoApp(label: String, packageName: String): Boolean {
        val combined = "${label.lowercase(Locale.ROOT)} ${packageName.lowercase(Locale.ROOT)}"
        return VIDEO_KEYWORDS.any { combined.contains(it) }
    }
}

object PassengerModeCodec {
    private const val KEY_IS_ACTIVE = "isActive"
    private const val KEY_SHORTCUTS = "enabledShortcutKeys"
    private const val KEY_APPS = "allowedAppPackages"
    private const val KEY_SHOW_CLOCK = "showClockAndDate"
    private const val KEY_SHOW_SPEED = "showSpeedAndMovement"
    private const val KEY_SHOW_ALERTS = "showEssentialAlerts"
    private const val KEY_SHOW_NAV = "showNavigationQuickLink"
    private const val KEY_LOCK_VIDEO = "lockVideoWhileMoving"

    fun encode(config: PassengerModeConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put(KEY_IS_ACTIVE, clean.isActive)
            put(KEY_SHORTCUTS, JSONArray(clean.enabledShortcutKeys.toList()))
            put(KEY_APPS, JSONArray(clean.allowedAppPackages.toList()))
            put(KEY_SHOW_CLOCK, clean.showClockAndDate)
            put(KEY_SHOW_SPEED, clean.showSpeedAndMovement)
            put(KEY_SHOW_ALERTS, clean.showEssentialAlerts)
            put(KEY_SHOW_NAV, clean.showNavigationQuickLink)
            put(KEY_LOCK_VIDEO, clean.lockVideoWhileMoving)
        }.toString()
    }

    fun decode(rawJson: String?): PassengerModeConfig {
        if (rawJson.isNullOrBlank()) return PassengerModeConfig()
        return runCatching {
            val root = JSONObject(rawJson)
            val shortcutsArr = root.optJSONArray(KEY_SHORTCUTS)
            val shortcuts = if (shortcutsArr != null) {
                buildSet {
                    for (i in 0 until shortcutsArr.length()) {
                        val value = shortcutsArr.optString(i).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
            } else {
                PassengerShortcutId.defaultKeys
            }
            val appsArr = root.optJSONArray(KEY_APPS)
            val apps = if (appsArr != null) {
                buildSet {
                    for (i in 0 until appsArr.length()) {
                        val value = appsArr.optString(i).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
            } else {
                emptySet()
            }
            PassengerModeConfig(
                isActive = root.optBoolean(KEY_IS_ACTIVE, false),
                enabledShortcutKeys = shortcuts,
                allowedAppPackages = apps,
                showClockAndDate = root.optBoolean(KEY_SHOW_CLOCK, true),
                showSpeedAndMovement = root.optBoolean(KEY_SHOW_SPEED, true),
                showEssentialAlerts = root.optBoolean(KEY_SHOW_ALERTS, true),
                showNavigationQuickLink = root.optBoolean(KEY_SHOW_NAV, true),
                lockVideoWhileMoving = root.optBoolean(KEY_LOCK_VIDEO, true)
            ).sanitized()
        }.getOrElse { PassengerModeConfig() }
    }
}
