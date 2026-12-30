package com.example.backup

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class BackupSection(val key: String, val label: String, val summary: String) {
    THEMES("themes", "Themes & Icons", "Active theme, custom colors, icon pack & ambient mode"),
    DASHBOARD_LAYOUTS("dashboard_layouts", "Dashboard Layouts", "Home layouts, widgets, dock & shortcuts"),
    WALLPAPERS("wallpapers", "Wallpapers", "Wallpaper studio config & dimming settings"),
    CLOCK_PREFERENCES("clock_preferences", "Clock Preferences", "Clock style, analog design, day/night & seconds"),
    AUDIO_PROFILES("audio_profiles", "Audio Profiles", "Equalizer bands, custom EQ profiles & sound cues"),
    DRIVER_PROFILES("driver_profiles", "Driver Profiles", "All profiles, icons, layouts, themes, wallpapers, audio, clock & dock");

    companion object {
        fun fromKey(key: String?): BackupSection? =
            entries.firstOrNull { it.key == key }
    }
}

@Immutable
data class BackupEnvelope(
    val format: String = BackupCodec.BACKUP_FORMAT_ID,
    val schemaVersion: Int = BackupCodec.CURRENT_SCHEMA_VERSION,
    val appVersionName: String,
    val backupId: String,
    val backupName: String,
    val createdAtEpochMs: Long,
    val deviceModel: String,
    val includedSections: List<BackupSection>,
    val payloadSha256: String,
    val payload: JSONObject
)

@Immutable
data class SavedBackupMetadata(
    val fileName: String,
    val backupId: String,
    val backupName: String,
    val createdAtEpochMs: Long,
    val appVersionName: String,
    val schemaVersion: Int,
    val sizeBytes: Long,
    val includedSections: List<BackupSection>,
    val isValid: Boolean,
    val validationError: String? = null
)

sealed interface BackupValidationResult {
    data class Valid(val envelope: BackupEnvelope) : BackupValidationResult
    data class Invalid(val reason: String) : BackupValidationResult
}

@Immutable
data class DeviceBackupUiState(
    val selectedSections: Set<BackupSection> = BackupSection.entries.toSet(),
    val backupNameDraft: String = "",
    val savedBackups: List<SavedBackupMetadata> = emptyList(),
    val pendingRestoreBackup: BackupEnvelope? = null,
    val pendingRestoreSourceLabel: String = "",
    val pendingDeleteBackup: SavedBackupMetadata? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val appVersionName: String = "1.0"
)

object BackupCodec {

    const val BACKUP_FORMAT_ID = "autodeck_backup"
    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_BACKUP_FILE_BYTES = 2 * 1024 * 1024 // 2 MB cap

    /**
     * Sensitive / private keys that MUST NEVER appear anywhere in an exported or imported backup.
     */
    private val forbiddenSensitiveKeys = setOf(
        "valet_mode_json",
        "pin",
        "pinhash",
        "password",
        "passcode",
        "secret",
        "token",
        "apikey",
        "api_key",
        "notif_history_json",
        "notif_dismissed_keys",
        "budget_expenses_json",
        "mileage_records_json",
        "vehicle_profile_json"
    )

    fun createEnvelope(
        backupName: String,
        appVersionName: String,
        deviceModel: String,
        payload: JSONObject,
        includedSections: List<BackupSection>,
        createdAtEpochMs: Long = System.currentTimeMillis(),
        backupId: String = UUID.randomUUID().toString()
    ): BackupEnvelope {
        val cleanName = sanitizeBackupName(backupName, createdAtEpochMs)
        val canonical = canonicalJsonString(payload)
        val hash = computeSha256(canonical)
        return BackupEnvelope(
            format = BACKUP_FORMAT_ID,
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appVersionName = appVersionName.ifBlank { "1.0" },
            backupId = backupId,
            backupName = cleanName,
            createdAtEpochMs = createdAtEpochMs,
            deviceModel = deviceModel.ifBlank { "Android Head Unit" },
            includedSections = includedSections.distinct(),
            payloadSha256 = hash,
            payload = payload
        )
    }

    fun encodeBackup(envelope: BackupEnvelope): String {
        val sectionsArr = JSONArray()
        envelope.includedSections.forEach { sectionsArr.put(it.key) }
        return JSONObject().apply {
            put("format", envelope.format)
            put("schemaVersion", envelope.schemaVersion)
            put("appVersionName", envelope.appVersionName)
            put("backupId", envelope.backupId)
            put("backupName", envelope.backupName)
            put("createdAtEpochMs", envelope.createdAtEpochMs)
            put("deviceModel", envelope.deviceModel)
            put("includedSections", sectionsArr)
            put("payloadSha256", envelope.payloadSha256)
            put("payload", envelope.payload)
        }.toString(2)
    }

    fun validateAndDecodeBackup(rawJson: String?): BackupValidationResult {
        if (rawJson.isNullOrBlank()) {
            return BackupValidationResult.Invalid("Backup file is empty.")
        }
        if (rawJson.toByteArray(StandardCharsets.UTF_8).size > MAX_BACKUP_FILE_BYTES) {
            return BackupValidationResult.Invalid("Backup file is too large (maximum 2 MB).")
        }

        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return BackupValidationResult.Invalid("Backup file is not valid JSON or is corrupted.")

        val format = root.optString("format", "")
        if (format != BACKUP_FORMAT_ID) {
            return BackupValidationResult.Invalid("Unrecognized backup file format. Expected an AutoDeck backup.")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid(
                "Unsupported backup version (v$schemaVersion). This AutoDeck version supports v1."
            )
        }

        val payload = root.optJSONObject("payload")
            ?: return BackupValidationResult.Invalid("Backup file is missing its settings payload.")

        if (containsForbiddenSensitiveKey(payload)) {
            return BackupValidationResult.Invalid(
                "Backup rejected because it contains disallowed sensitive or credential fields."
            )
        }

        val declaredHash = root.optString("payloadSha256", "").lowercase(Locale.ROOT)
        if (declaredHash.length != 64) {
            return BackupValidationResult.Invalid("Backup integrity checksum is missing or invalid.")
        }
        val actualHash = computeSha256(canonicalJsonString(payload))
        if (actualHash != declaredHash) {
            return BackupValidationResult.Invalid(
                "Backup integrity check failed. The file may be corrupted or modified."
            )
        }

        val sectionsArr = root.optJSONArray("includedSections")
        val declaredSections = buildList {
            if (sectionsArr != null) {
                for (i in 0 until sectionsArr.length()) {
                    BackupSection.fromKey(sectionsArr.optString(i))?.let { add(it) }
                }
            }
        }.distinct()

        val validSections = declaredSections.filter { payload.optJSONObject(it.key) != null }
        if (validSections.isEmpty()) {
            return BackupValidationResult.Invalid("Backup contains no valid AutoDeck setting sections.")
        }

        val createdAt = root.optLong("createdAtEpochMs", 0L)
        if (createdAt <= 0L) {
            return BackupValidationResult.Invalid("Backup creation date is missing or invalid.")
        }

        val backupId = root.optString("backupId", "").ifBlank { UUID.randomUUID().toString() }
        val backupName = root.optString("backupName", "").ifBlank { "Imported Backup" }.take(48)

        return BackupValidationResult.Valid(
            BackupEnvelope(
                format = format,
                schemaVersion = schemaVersion,
                appVersionName = root.optString("appVersionName", "Unknown").take(32),
                backupId = backupId,
                backupName = backupName,
                createdAtEpochMs = createdAt,
                deviceModel = root.optString("deviceModel", "Android Head Unit").take(64),
                includedSections = validSections,
                payloadSha256 = declaredHash,
                payload = payload
            )
        )
    }

    fun computeSha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { b -> append(String.format(Locale.US, "%02x", b)) }
        }
    }

    fun canonicalJsonString(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> {
            val keys = value.keys().asSequence().toList().sorted()
            keys.joinToString(prefix = "{", postfix = "}", separator = ",") { key ->
                JSONObject.quote(key) + ":" + canonicalJsonString(value.opt(key))
            }
        }
        is JSONArray -> {
            (0 until value.length()).joinToString(prefix = "[", postfix = "]", separator = ",") { idx ->
                canonicalJsonString(value.opt(idx))
            }
        }
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> JSONObject.quote(value.toString())
    }

    private fun containsForbiddenSensitiveKey(obj: JSONObject): Boolean {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val lower = k.lowercase(Locale.ROOT)
            if (lower in forbiddenSensitiveKeys) return true
            when (val child = obj.opt(k)) {
                is JSONObject -> if (containsForbiddenSensitiveKey(child)) return true
                is JSONArray -> {
                    for (i in 0 until child.length()) {
                        val el = child.optJSONObject(i)
                        if (el != null && containsForbiddenSensitiveKey(el)) return true
                    }
                }
            }
        }
        return false
    }

    fun sanitizeBackupName(raw: String, fallbackEpochMs: Long = System.currentTimeMillis()): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9 _.-]"), "").take(40).trim()
        if (cleaned.isNotBlank()) return cleaned
        val stamp = SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(fallbackEpochMs))
        return "AutoDeck Backup ($stamp)"
    }

    fun buildSuggestedFileName(backupName: String, createdAtEpochMs: Long): String {
        val slug = backupName.trim()
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "settings" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(createdAtEpochMs))
        return "AutoDeck_${slug}_${stamp}.json"
    }

    fun formatBackupDate(epochMs: Long): String {
        if (epochMs <= 0L) return "Unknown date"
        return runCatching {
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(epochMs))
        }.getOrDefault("Unknown date")
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        return String.format(Locale.US, "%.2f MB", kb / 1024.0)
    }
}
