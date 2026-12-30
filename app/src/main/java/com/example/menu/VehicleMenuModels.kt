package com.example.menu

import com.example.notifications.NotificationPriority
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.SmartNotificationItem
import com.example.ui.icons.UniversalIconMode
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

enum class VehicleShortcutCategory {
    PRIMARY,
    ADDITIONAL
}

/**
 * Complete set of 18 factory-organized Vehicle Functions displayed in Section A
 * of the Premium Vehicle & Apps Menu (always above Installed Applications).
 */
enum class VehicleShortcutId(
    val key: String,
    val defaultTitle: String,
    val defaultSubtitle: String,
    val defaultIconKey: String,
    val category: VehicleShortcutCategory,
    val isSensitiveInValetByDefault: Boolean = false
) {
    // 10 Primary default shortcuts
    AUTODECK_MAPS(
        key = "autodeck_maps",
        defaultTitle = "AutoDeck Maps",
        defaultSubtitle = "Offline Maharashtra maps & routes",
        defaultIconKey = "maps",
        category = VehicleShortcutCategory.PRIMARY
    ),
    NAVIGATION(
        key = "navigation",
        defaultTitle = "Navigation",
        defaultSubtitle = "Route apps & saved destinations",
        defaultIconKey = "navigation",
        category = VehicleShortcutCategory.PRIMARY
    ),
    PHONE(
        key = "phone",
        defaultTitle = "Phone",
        defaultSubtitle = "Bluetooth calls & contacts",
        defaultIconKey = "phone",
        category = VehicleShortcutCategory.PRIMARY,
        isSensitiveInValetByDefault = true
    ),
    PHONE_PROJECTION(
        key = "phone_projection",
        defaultTitle = "Phone Projection",
        defaultSubtitle = "Android Auto & Apple CarPlay",
        defaultIconKey = "projection",
        category = VehicleShortcutCategory.PRIMARY
    ),
    VOICE_MEMO(
        key = "voice_memo",
        defaultTitle = "Voice Memo",
        defaultSubtitle = "Local audio notes & playback",
        defaultIconKey = "voice_memo",
        category = VehicleShortcutCategory.PRIMARY,
        isSensitiveInValetByDefault = true
    ),
    CLIMATE(
        key = "climate",
        defaultTitle = "Climate",
        defaultSubtitle = "Cabin info & hardware status",
        defaultIconKey = "climate",
        category = VehicleShortcutCategory.PRIMARY
    ),
    VALET_MODE(
        key = "valet_mode",
        defaultTitle = "Valet Mode",
        defaultSubtitle = "PIN privacy protection",
        defaultIconKey = "valet",
        category = VehicleShortcutCategory.PRIMARY
    ),
    QUIET_MODE(
        key = "quiet_mode",
        defaultTitle = "Quiet Mode",
        defaultSubtitle = "Reduce sounds & non-essential alerts",
        defaultIconKey = "quiet",
        category = VehicleShortcutCategory.PRIMARY
    ),
    RADIO(
        key = "radio",
        defaultTitle = "Radio",
        defaultSubtitle = "Tuner app & radio audio",
        defaultIconKey = "radio",
        category = VehicleShortcutCategory.PRIMARY
    ),
    MEDIA(
        key = "media",
        defaultTitle = "Media",
        defaultSubtitle = "Local, USB & Bluetooth audio",
        defaultIconKey = "media",
        category = VehicleShortcutCategory.PRIMARY
    ),

    // 8 Additional shortcuts
    VEHICLE_CARE(
        key = "vehicle_care",
        defaultTitle = "Vehicle Care",
        defaultSubtitle = "Documents, service & odometer",
        defaultIconKey = "vehicle_care",
        category = VehicleShortcutCategory.ADDITIONAL,
        isSensitiveInValetByDefault = true
    ),
    SOUND_STUDIO(
        key = "sound_studio",
        defaultTitle = "Sound Studio",
        defaultSubtitle = "EQ, bass, balance & fade",
        defaultIconKey = "sound_studio",
        category = VehicleShortcutCategory.ADDITIONAL
    ),
    PARKING(
        key = "parking",
        defaultTitle = "Parking",
        defaultSubtitle = "Reverse camera & parking centre",
        defaultIconKey = "parking",
        category = VehicleShortcutCategory.ADDITIONAL
    ),
    TRIP_COMPUTER(
        key = "trip_computer",
        defaultTitle = "Trip Computer",
        defaultSubtitle = "Distance, time & fuel logs",
        defaultIconKey = "trip",
        category = VehicleShortcutCategory.ADDITIONAL
    ),
    CRETA_VOICE(
        key = "creta_voice",
        defaultTitle = "Creta Voice",
        defaultSubtitle = "Offline voice assistant",
        defaultIconKey = "creta_voice",
        category = VehicleShortcutCategory.ADDITIONAL
    ),
    CONNECTIVITY_CENTRE(
        key = "connectivity_centre",
        defaultTitle = "Connectivity",
        defaultSubtitle = "Bluetooth, Wi-Fi, Hotspot & USB",
        defaultIconKey = "connectivity",
        category = VehicleShortcutCategory.ADDITIONAL
    ),
    WEATHER_CENTRE(
        key = "weather_centre",
        defaultTitle = "Weather Centre",
        defaultSubtitle = "Saved forecasts & offline readings",
        defaultIconKey = "weather",
        category = VehicleShortcutCategory.ADDITIONAL
    ),
    CLOCK_STUDIO(
        key = "clock_studio",
        defaultTitle = "Clock Studio",
        defaultSubtitle = "Dynamic clock screensaver",
        defaultIconKey = "clock",
        category = VehicleShortcutCategory.ADDITIONAL
    );

    companion object {
        val defaultOrderKeys: List<String> = entries.map { it.key }

        val defaultValetHiddenKeys: Set<String> =
            entries.filter { it.isSensitiveInValetByDefault }.map { it.key }.toSet()

        fun fromKey(key: String?): VehicleShortcutId? =
            entries.firstOrNull { it.key == key }

        fun normalizeOrder(storedKeys: List<String>): List<VehicleShortcutId> {
            val resolved = storedKeys.mapNotNull { fromKey(it) }.distinct().toMutableList()
            entries.forEach { id ->
                if (id !in resolved) resolved.add(id)
            }
            return resolved
        }
    }
}

/**
 * Per-shortcut user customization (persisted locally across restarts).
 */
data class MenuShortcutCustomization(
    val shortcutKey: String,
    val customName: String = "",
    val iconKey: String = "",
    val customImagePath: String = "",
    val iconModeOverride: UniversalIconMode? = null,
    val isHidden: Boolean = false,
    val isPinned: Boolean = false
) {
    fun resolvedTitle(defaultTitle: String): String =
        customName.trim().ifBlank { defaultTitle }

    fun resolvedIconKey(defaultIconKey: String): String =
        iconKey.trim().ifBlank { defaultIconKey }
}

/**
 * Per-installed-app menu customization (separate from system package info).
 */
data class InstalledAppMenuCustomization(
    val packageName: String,
    val customName: String = "",
    val iconKey: String = "",
    val customImagePath: String = "",
    val iconModeOverride: UniversalIconMode? = null
) {
    fun resolvedLabel(defaultLabel: String): String =
        customName.trim().ifBlank { defaultLabel }
}

/**
 * Dedicated Valet Mode configuration (strictly separate from Quiet Mode).
 * Protects in-app privacy only — never claims to restrict speed, engine, or physical access.
 */
data class ValetModeConfig(
    val isEnabled: Boolean = false,
    val pinHashHex: String = "",
    val pinSaltHex: String = "",
    val hiddenVehicleShortcutKeys: Set<String> = VehicleShortcutId.defaultValetHiddenKeys,
    val hiddenAppPackages: Set<String> = emptySet(),
    val hideOwnerAndRegistration: Boolean = true,
    val hideVehicleDocuments: Boolean = true,
    val hideRecentCallsAndShortcuts: Boolean = true,
    val authMode: ValetAuthMode = ValetAuthMode.PIN_6,
    val credentialEnvelope: String = "",
    val recoveryHashHex: String = "",
    val recoverySaltHex: String = "",
    val lockoutConfig: ValetLockoutConfig = ValetLockoutConfig(),
    val lockoutState: ValetLockoutState = ValetLockoutState(),
    val securityHistory: ValetSecurityHistoryState = ValetSecurityHistoryState()
) {
    val hasPinConfigured: Boolean
        get() = credentialEnvelope.isNotBlank() || (pinHashHex.isNotBlank() && pinSaltHex.isNotBlank())

    val hasRecoveryConfigured: Boolean
        get() = recoveryHashHex.isNotBlank() && recoverySaltHex.isNotBlank()

    val requiresExitVerification: Boolean
        get() = authMode != ValetAuthMode.DISABLED && hasPinConfigured
}

/**
 * Dedicated Quiet Mode configuration (strictly separate from Valet Mode).
 * Silences optional click sounds & suppresses non-essential alerts while ALWAYS
 * preserving essential vehicle warnings (documents & high-priority maintenance).
 */
data class QuietModeConfig(
    val isEnabled: Boolean = false,
    val muteClickSounds: Boolean = true,
    val suppressNonEssentialNotifications: Boolean = true
) {
    fun shouldSilenceClickSounds(): Boolean = isEnabled && muteClickSounds

    fun filterNotifications(items: List<SmartNotificationItem>): List<SmartNotificationItem> {
        if (!isEnabled || !suppressNonEssentialNotifications) return items
        return items.filter { item ->
            when {
                item.sourceCategory == NotificationSourceCategory.DOCUMENT -> true
                item.sourceCategory == NotificationSourceCategory.MAINTENANCE &&
                    item.priority == NotificationPriority.HIGH -> true
                else -> false
            }
        }
    }
}

/**
 * Salted SHA-256 PIN hashing utility for Valet Mode.
 * Never stores plaintext PINs in DataStore or logs.
 */
object ValetPinHasher {
    private val secureRandom = SecureRandom()

    fun generateSaltHex(bytesLength: Int = 16): String {
        val bytes = ByteArray(bytesLength)
        secureRandom.nextBytes(bytes)
        return bytes.toHex()
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val payload = "$saltHex:${pin.trim()}".toByteArray(Charsets.UTF_8)
        return digest.digest(payload).toHex()
    }

    fun isValidPinFormat(pin: String): Boolean {
        val trimmed = pin.trim()
        return trimmed.length == 4 && trimmed.all { it.isDigit() }
    }

    fun verify(pin: String, expectedHashHex: String, saltHex: String): Boolean {
        if (expectedHashHex.isBlank() || saltHex.isBlank()) return false
        val candidate = hashPin(pin, saltHex)
        return MessageDigest.isEqual(
            candidate.toByteArray(Charsets.UTF_8),
            expectedHashHex.toByteArray(Charsets.UTF_8)
        )
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }
}

/**
 * Ordered move helper shared by Edit Menu drag & accessible Up/Down controls.
 */
object MenuReorderHelper {
    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (items.isEmpty() || fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun moveKeyByDelta(keys: List<String>, targetKey: String, delta: Int): List<String> {
        val idx = keys.indexOf(targetKey)
        if (idx < 0) return keys
        val dest = (idx + delta).coerceIn(0, keys.lastIndex)
        return moveItem(keys, idx, dest)
    }
}

/**
 * Pure JSON codec for Vehicle & Apps Menu state stored in DataStore.
 */
object VehicleMenuStorageCodec {

    fun encodeOrder(keys: List<String>): String = keys.filter { it.isNotBlank() }.distinct().joinToString(",")

    fun decodeOrder(rawCsv: String?): List<String> {
        if (rawCsv.isNullOrBlank()) return emptyList()
        return rawCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }

    fun encodeVehicleCustomizations(map: Map<String, MenuShortcutCustomization>): String {
        val arr = JSONArray()
        map.values.forEach { item ->
            if (item.shortcutKey.isBlank()) return@forEach
            arr.put(
                JSONObject().apply {
                    put("k", item.shortcutKey)
                    put("name", item.customName.trim().take(36))
                    put("icon", item.iconKey.trim())
                    put("img", item.customImagePath.trim())
                    put("mode", item.iconModeOverride?.key ?: "")
                    put("hidden", item.isHidden)
                    put("pinned", item.isPinned)
                }
            )
        }
        return arr.toString()
    }

    fun decodeVehicleCustomizations(rawJson: String?): Map<String, MenuShortcutCustomization> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(rawJson)
            val result = LinkedHashMap<String, MenuShortcutCustomization>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("k").trim()
                if (key.isEmpty()) continue
                val modeKey = obj.optString("mode").trim()
                result[key] = MenuShortcutCustomization(
                    shortcutKey = key,
                    customName = obj.optString("name").trim().take(36),
                    iconKey = obj.optString("icon").trim(),
                    customImagePath = obj.optString("img").trim(),
                    iconModeOverride = modeKey.takeIf { it.isNotEmpty() }?.let { UniversalIconMode.fromKey(it) },
                    isHidden = obj.optBoolean("hidden", false),
                    isPinned = obj.optBoolean("pinned", false)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodeAppCustomizations(map: Map<String, InstalledAppMenuCustomization>): String {
        val arr = JSONArray()
        map.values.forEach { item ->
            if (item.packageName.isBlank()) return@forEach
            arr.put(
                JSONObject().apply {
                    put("pkg", item.packageName)
                    put("name", item.customName.trim().take(36))
                    put("icon", item.iconKey.trim())
                    put("img", item.customImagePath.trim())
                    put("mode", item.iconModeOverride?.key ?: "")
                }
            )
        }
        return arr.toString()
    }

    fun decodeAppCustomizations(rawJson: String?): Map<String, InstalledAppMenuCustomization> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(rawJson)
            val result = LinkedHashMap<String, InstalledAppMenuCustomization>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val pkg = obj.optString("pkg").trim()
                if (pkg.isEmpty()) continue
                val modeKey = obj.optString("mode").trim()
                result[pkg] = InstalledAppMenuCustomization(
                    packageName = pkg,
                    customName = obj.optString("name").trim().take(36),
                    iconKey = obj.optString("icon").trim(),
                    customImagePath = obj.optString("img").trim(),
                    iconModeOverride = modeKey.takeIf { it.isNotEmpty() }?.let { UniversalIconMode.fromKey(it) }
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodeValetConfig(config: ValetModeConfig): String {
        return JSONObject().apply {
            put("enabled", config.isEnabled)
            put("pinHash", config.pinHashHex)
            put("pinSalt", config.pinSaltHex)
            put("hiddenVeh", JSONArray(config.hiddenVehicleShortcutKeys.toList()))
            put("hiddenApps", JSONArray(config.hiddenAppPackages.toList()))
            put("hideOwner", config.hideOwnerAndRegistration)
            put("hideDocs", config.hideVehicleDocuments)
            put("hideRecent", config.hideRecentCallsAndShortcuts)
            put("authMode", config.authMode.key)
            put("credEnv", config.credentialEnvelope)
            put("recHash", config.recoveryHashHex)
            put("recSalt", config.recoverySaltHex)
            put("lockCfg", ValetSecurityStorageCodec.encodeLockoutConfig(config.lockoutConfig))
            put("lockState", ValetSecurityStorageCodec.encodeLockoutState(config.lockoutState))
            put("secHist", ValetSecurityStorageCodec.encodeHistory(config.securityHistory))
        }.toString()
    }

    fun decodeValetConfig(rawJson: String?): ValetModeConfig {
        if (rawJson.isNullOrBlank()) return ValetModeConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val hiddenVeh = buildSet {
                val arr = obj.optJSONArray("hiddenVeh")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val value = arr.optString(i).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                } else {
                    addAll(VehicleShortcutId.defaultValetHiddenKeys)
                }
            }
            val hiddenApps = buildSet {
                val arr = obj.optJSONArray("hiddenApps")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val value = arr.optString(i).trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
            }
            val authModeKey = obj.optString("authMode").trim()
            val hasLegacyPin = obj.optString("pinHash").isNotBlank() && obj.optString("pinSalt").isNotBlank()
            val hasEnvelope = obj.optString("credEnv").isNotBlank()
            val resolvedAuthMode = when {
                authModeKey.isNotEmpty() -> ValetAuthMode.fromKey(authModeKey)
                hasEnvelope || hasLegacyPin -> ValetAuthMode.PIN_6
                else -> ValetAuthMode.PIN_6
            }
            ValetModeConfig(
                isEnabled = obj.optBoolean("enabled", false),
                pinHashHex = obj.optString("pinHash", ""),
                pinSaltHex = obj.optString("pinSalt", ""),
                hiddenVehicleShortcutKeys = hiddenVeh,
                hiddenAppPackages = hiddenApps,
                hideOwnerAndRegistration = obj.optBoolean("hideOwner", true),
                hideVehicleDocuments = obj.optBoolean("hideDocs", true),
                hideRecentCallsAndShortcuts = obj.optBoolean("hideRecent", true),
                authMode = resolvedAuthMode,
                credentialEnvelope = obj.optString("credEnv", ""),
                recoveryHashHex = obj.optString("recHash", ""),
                recoverySaltHex = obj.optString("recSalt", ""),
                lockoutConfig = ValetSecurityStorageCodec.decodeLockoutConfig(obj.optJSONObject("lockCfg")),
                lockoutState = ValetSecurityStorageCodec.decodeLockoutState(obj.optJSONObject("lockState")),
                securityHistory = ValetSecurityStorageCodec.decodeHistory(obj.optJSONObject("secHist"))
            )
        }.getOrDefault(ValetModeConfig())
    }

    fun encodeQuietConfig(config: QuietModeConfig): String {
        return JSONObject().apply {
            put("enabled", config.isEnabled)
            put("muteClicks", config.muteClickSounds)
            put("suppressAlerts", config.suppressNonEssentialNotifications)
        }.toString()
    }

    fun decodeQuietConfig(rawJson: String?): QuietModeConfig {
        if (rawJson.isNullOrBlank()) return QuietModeConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            QuietModeConfig(
                isEnabled = obj.optBoolean("enabled", false),
                muteClickSounds = obj.optBoolean("muteClicks", true),
                suppressNonEssentialNotifications = obj.optBoolean("suppressAlerts", true)
            )
        }.getOrDefault(QuietModeConfig())
    }
}
