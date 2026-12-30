package com.example.emergency

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Built-in emergency number suggestions per configured region. Displayed strictly as selectable
 * suggestions or quick-reference numbers — never dialed automatically.
 */
@Immutable
data class EmergencyNumberSuggestion(
    val number: String,
    val title: String,
    val subtitle: String
)

enum class EmergencyRegion(
    val key: String,
    val displayName: String,
    val defaultNumber: String,
    val defaultLabel: String
) {
    INDIA("india", "India", "112", "India Unified Emergency (112)"),
    US_CANADA("us_canada", "US / Canada", "911", "Emergency Services (911)"),
    UK("uk", "United Kingdom", "999", "UK Emergency Services (999)"),
    EUROPE("europe", "Europe (EU)", "112", "EU Emergency Services (112)"),
    AUSTRALIA("australia", "Australia", "000", "Australia Emergency (000)"),
    UAE("uae", "UAE", "999", "UAE Emergency Services (999)"),
    CUSTOM("custom", "Custom Region", "112", "Emergency Helpline (112)");

    val suggestions: List<EmergencyNumberSuggestion>
        get() = when (this) {
            INDIA -> IndiaEmergencyNumbers.suggestions
            US_CANADA -> listOf(
                EmergencyNumberSuggestion("911", "Emergency", "Police, Fire & Ambulance"),
                EmergencyNumberSuggestion("511", "Road Info", "Traffic & roadside conditions"),
                EmergencyNumberSuggestion("311", "Non-Emergency", "Local municipal services")
            )
            UK -> listOf(
                EmergencyNumberSuggestion("999", "Emergency", "Police, Fire & Ambulance"),
                EmergencyNumberSuggestion("112", "EU Unified", "Alternative emergency line"),
                EmergencyNumberSuggestion("101", "Police", "Non-emergency police"),
                EmergencyNumberSuggestion("111", "Medical", "NHS urgent advice")
            )
            EUROPE -> listOf(
                EmergencyNumberSuggestion("112", "EU Emergency", "Police, Fire & Ambulance")
            )
            AUSTRALIA -> listOf(
                EmergencyNumberSuggestion("000", "Emergency", "Triple Zero — All services"),
                EmergencyNumberSuggestion("112", "Mobile Emergency", "GSM mobile network fallback"),
                EmergencyNumberSuggestion("131444", "Police", "Non-emergency assistance")
            )
            UAE -> listOf(
                EmergencyNumberSuggestion("999", "Police", "Emergency police dispatch"),
                EmergencyNumberSuggestion("998", "Ambulance", "Emergency medical response"),
                EmergencyNumberSuggestion("997", "Civil Defence", "Fire & rescue services")
            )
            CUSTOM -> listOf(
                EmergencyNumberSuggestion("112", "International", "GSM emergency standard"),
                EmergencyNumberSuggestion("911", "North America", "Police, Fire & Ambulance"),
                EmergencyNumberSuggestion("999", "UK / UAE", "Emergency response")
            )
        }

    companion object {
        fun fromKey(key: String?): EmergencyRegion =
            entries.firstOrNull { it.key == key } ?: INDIA
    }
}

object IndiaEmergencyNumbers {
    const val DEFAULT_PRIMARY_NUMBER = "112"
    const val DEFAULT_PRIMARY_LABEL = "India Unified Emergency (112)"

    val suggestions: List<EmergencyNumberSuggestion> = listOf(
        EmergencyNumberSuggestion("112", "National Emergency", "Police, Fire & Ambulance"),
        EmergencyNumberSuggestion("108", "Ambulance", "Medical emergency response"),
        EmergencyNumberSuggestion("100", "Police", "Police control room"),
        EmergencyNumberSuggestion("101", "Fire", "Fire & rescue services"),
        EmergencyNumberSuggestion("102", "Medical Transport", "Patient transport helpline"),
        EmergencyNumberSuggestion("1073", "Road Accident", "Highway emergency helpline")
    )
}

enum class EmergencySimState(val label: String) {
    READY("SIM Ready"),
    ABSENT("No SIM Detected"),
    NO_CELLULAR("No Cellular Radio"),
    UNKNOWN("SIM Status Unknown")
}

@Immutable
data class EmergencyContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val relationship: String = "",
    val phoneNumber: String,
    val notes: String = "",
    val createdAtEpochMs: Long = 0L
)

@Immutable
data class EmergencyConfig(
    val region: EmergencyRegion = EmergencyRegion.INDIA,
    val primaryEmergencyNumber: String = IndiaEmergencyNumbers.DEFAULT_PRIMARY_NUMBER,
    val primaryEmergencyLabel: String = IndiaEmergencyNumbers.DEFAULT_PRIMARY_LABEL,
    val countdownSeconds: Int = DEFAULT_COUNTDOWN_SECONDS,
    val demoModeEnabled: Boolean = false,
    val bloodGroup: String = "",
    val medicalNotes: String = "",
    val insuranceHelpline: String = "",
    val roadsideAssistanceNumber: String = "",
    val contacts: List<EmergencyContact> = emptyList(),
    val lastUpdatedEpochMs: Long = 0L
) {
    companion object {
        const val DEFAULT_COUNTDOWN_SECONDS = 5
        val SUPPORTED_COUNTDOWNS = listOf(3, 5, 10)
    }
}

@Immutable
data class EmergencyCallCapability(
    val hasHfpConnection: Boolean,
    val connectedPhoneName: String,
    val hasCallPhonePermission: Boolean,
    val hasTelephonyHardware: Boolean,
    val hasDialerHandler: Boolean,
    val simState: EmergencySimState = EmergencySimState.UNKNOWN,
    val hasNetworkConnectivity: Boolean = false,
    val hasSmsHandler: Boolean = false,
    val hasLocationPermission: Boolean = false
) {
    val canAttemptDirectCall: Boolean
        get() = hasHfpConnection || (hasCallPhonePermission && hasTelephonyHardware)

    val canOpenDialer: Boolean
        get() = hasDialerHandler

    val canPlaceOrHandOffCall: Boolean
        get() = hasHfpConnection || hasCallPhonePermission || hasDialerHandler

    val summaryLabel: String
        get() = when {
            hasHfpConnection && connectedPhoneName.isNotBlank() ->
                "Connected phone ready via Bluetooth ($connectedPhoneName)"
            hasHfpConnection ->
                "Connected phone ready via Bluetooth Hands-Free"
            hasCallPhonePermission && hasTelephonyHardware && simState == EmergencySimState.ABSENT ->
                "No SIM detected — emergency numbers may still be attempted via the system dialer"
            hasCallPhonePermission && hasTelephonyHardware ->
                "Android telephony available (Phone permission granted)"
            hasDialerHandler && simState == EmergencySimState.ABSENT ->
                "No SIM detected — system dialer handoff remains available for emergency dialing"
            hasDialerHandler && !hasCallPhonePermission ->
                "System dialer handoff available (grant Phone permission for direct calls)"
            hasDialerHandler ->
                "System dialer available (head unit has no cellular modem detected)"
            else ->
                "No connected phone or calling handler available"
        }
}

sealed interface EmergencyCallOutcome {
    data class DemoSimulated(val number: String, val label: String) : EmergencyCallOutcome
    data class CallInitiated(val message: String, val number: String) : EmergencyCallOutcome
    data class DialerHandoff(val message: String, val number: String) : EmergencyCallOutcome
    data class PermissionRequired(val rationale: String) : EmergencyCallOutcome
    data class Unavailable(val message: String) : EmergencyCallOutcome
}

enum class EmergencyLocationStatus {
    PERMISSION_REQUIRED,
    LOCATION_DISABLED,
    UNAVAILABLE,
    SEARCHING,
    FRESH,
    STALE
}

@Immutable
data class EmergencyLocationSnapshot(
    val status: EmergencyLocationStatus = EmergencyLocationStatus.UNAVAILABLE,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val provider: String = "",
    val fixTimestampMs: Long = 0L,
    val isOnline: Boolean = false,
    val statusDetail: String = "Location not checked yet"
) {
    val hasFreshCoordinates: Boolean
        get() = status == EmergencyLocationStatus.FRESH && latitude != null && longitude != null
}

sealed interface EmergencyShareOutcome {
    data class DemoPreviewed(val recipientLabel: String, val previewText: String) : EmergencyShareOutcome
    data class HandoffOpened(val message: String) : EmergencyShareOutcome
    data class Unavailable(val message: String) : EmergencyShareOutcome
}

object EmergencySanitizer {

    /**
     * Strips formatting characters while preserving a leading `+` for international numbers
     * and digits `0–9`. Returns empty string if no usable digits remain.
     */
    fun sanitizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = trimmed.filter(Char::isDigit).take(16)
        if (digits.isEmpty()) return ""
        return if (hasLeadingPlus) "+$digits" else digits
    }

    fun isValidPhoneNumber(raw: String): Boolean {
        val cleaned = sanitizePhoneNumber(raw)
        val digitCount = cleaned.count(Char::isDigit)
        return digitCount in 3..15
    }

    fun normalizeCountdown(seconds: Int): Int {
        return when {
            seconds <= 3 -> 3
            seconds >= 10 -> 10
            else -> 5
        }
    }

    fun isKnownEmergencyNumber(raw: String): Boolean {
        val digits = sanitizePhoneNumber(raw).trimStart('+')
        return digits in setOf("112", "100", "101", "102", "108", "1073", "911", "999", "998", "997", "000")
    }
}

object EmergencyStorageCodec {

    fun encode(config: EmergencyConfig): String {
        val root = JSONObject().apply {
            put("version", 2)
            put("region", config.region.key)
            put(
                "primaryEmergencyNumber",
                EmergencySanitizer.sanitizePhoneNumber(config.primaryEmergencyNumber)
                    .ifBlank { config.region.defaultNumber }
            )
            put("primaryEmergencyLabel", config.primaryEmergencyLabel.trim().take(64))
            put("countdownSeconds", EmergencySanitizer.normalizeCountdown(config.countdownSeconds))
            put("demoModeEnabled", config.demoModeEnabled)
            put("bloodGroup", config.bloodGroup.trim().take(16))
            put("medicalNotes", config.medicalNotes.trim().take(240))
            put("insuranceHelpline", EmergencySanitizer.sanitizePhoneNumber(config.insuranceHelpline))
            put("roadsideAssistanceNumber", EmergencySanitizer.sanitizePhoneNumber(config.roadsideAssistanceNumber))
            put("lastUpdatedEpochMs", config.lastUpdatedEpochMs)

            val contactsArray = JSONArray()
            config.contacts.take(20).forEach { contact ->
                val cleanedNumber = EmergencySanitizer.sanitizePhoneNumber(contact.phoneNumber)
                if (cleanedNumber.isBlank() || contact.name.isBlank()) return@forEach
                contactsArray.put(
                    JSONObject().apply {
                        put("id", contact.id.ifBlank { UUID.randomUUID().toString() })
                        put("name", contact.name.trim().take(60))
                        put("relationship", contact.relationship.trim().take(40))
                        put("phoneNumber", cleanedNumber)
                        put("notes", contact.notes.trim().take(160))
                        put("createdAtEpochMs", contact.createdAtEpochMs)
                    }
                )
            }
            put("contacts", contactsArray)
        }
        return root.toString()
    }

    fun decode(rawJson: String?): EmergencyConfig {
        if (rawJson.isNullOrBlank()) return EmergencyConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val region = EmergencyRegion.fromKey(obj.optString("region", EmergencyRegion.INDIA.key))
            val rawPrimary = obj.optString("primaryEmergencyNumber", region.defaultNumber)
            val primaryNumber = EmergencySanitizer.sanitizePhoneNumber(rawPrimary)
                .takeIf { EmergencySanitizer.isValidPhoneNumber(it) }
                ?: region.defaultNumber
            val primaryLabel = obj.optString("primaryEmergencyLabel", region.defaultLabel)
                .trim()
                .ifBlank { region.defaultLabel }
                .take(64)

            val contacts = buildList {
                val arr = obj.optJSONArray("contacts") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val name = item.optString("name", "").trim()
                    val phone = EmergencySanitizer.sanitizePhoneNumber(item.optString("phoneNumber", ""))
                    if (name.isBlank() || !EmergencySanitizer.isValidPhoneNumber(phone)) continue
                    add(
                        EmergencyContact(
                            id = item.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                            name = name.take(60),
                            relationship = item.optString("relationship", "").trim().take(40),
                            phoneNumber = phone,
                            notes = item.optString("notes", "").trim().take(160),
                            createdAtEpochMs = item.optLong("createdAtEpochMs", 0L)
                        )
                    )
                }
            }

            EmergencyConfig(
                region = region,
                primaryEmergencyNumber = primaryNumber,
                primaryEmergencyLabel = primaryLabel,
                countdownSeconds = EmergencySanitizer.normalizeCountdown(
                    obj.optInt("countdownSeconds", EmergencyConfig.DEFAULT_COUNTDOWN_SECONDS)
                ),
                demoModeEnabled = obj.optBoolean("demoModeEnabled", false),
                bloodGroup = obj.optString("bloodGroup", "").trim().take(16),
                medicalNotes = obj.optString("medicalNotes", "").trim().take(240),
                insuranceHelpline = EmergencySanitizer.sanitizePhoneNumber(obj.optString("insuranceHelpline", "")),
                roadsideAssistanceNumber = EmergencySanitizer.sanitizePhoneNumber(obj.optString("roadsideAssistanceNumber", "")),
                contacts = contacts,
                lastUpdatedEpochMs = obj.optLong("lastUpdatedEpochMs", 0L)
            )
        }.getOrDefault(EmergencyConfig())
    }
}
