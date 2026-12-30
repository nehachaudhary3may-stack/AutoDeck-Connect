package com.example.voice

import androidx.compose.runtime.Immutable
import com.example.startup.OfflineMaleVoiceSelector
import com.example.startup.TtsVoiceDescriptor
import com.example.startup.VoiceGenderHint
import org.json.JSONObject
import java.util.Locale

enum class VoiceGenderFilter(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    MALE("male", "Male"),
    FEMALE("female", "Female");

    companion object {
        fun fromKey(key: String?): VoiceGenderFilter =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MALE
    }
}

enum class TtsAvailabilityStatus {
    CHECKING,
    READY,
    NO_OFFLINE_VOICES,
    UNAVAILABLE
}

@Immutable
data class InstalledTtsVoiceOption(
    val name: String,
    val displayName: String,
    val localeTag: String,
    val localeLabel: String,
    val gender: VoiceGenderHint,
    val qualityScore: Int,
    val qualityLabel: String,
    val isOffline: Boolean,
    val isInstalled: Boolean
)

@Immutable
data class TtsEngineSnapshot(
    val status: TtsAvailabilityStatus = TtsAvailabilityStatus.CHECKING,
    val engineLabel: String = "System TTS",
    val statusDetail: String = "Checking installed text-to-speech voices…",
    val availableVoices: List<InstalledTtsVoiceOption> = emptyList(),
    val activeVoiceName: String? = null,
    val activeVoiceLabel: String = "System Default",
    val activeVoiceIsOffline: Boolean = true,
    val activeVoiceGender: VoiceGenderHint = VoiceGenderHint.UNKNOWN,
    val isSpeaking: Boolean = false,
    val mediaStreamVolume: Int = 0,
    val mediaStreamMaxVolume: Int = 15,
    val lastFallbackMessage: String? = null
) {
    val offlineCount: Int get() = availableVoices.count { it.isOffline && it.isInstalled }
    val maleOfflineCount: Int get() = availableVoices.count { it.isOffline && it.isInstalled && it.gender == VoiceGenderHint.MALE }
    val femaleOfflineCount: Int get() = availableVoices.count { it.isOffline && it.isInstalled && it.gender == VoiceGenderHint.FEMALE }
    val maleTotalCount: Int get() = availableVoices.count { it.isInstalled && it.gender == VoiceGenderHint.MALE }
    val femaleTotalCount: Int get() = availableVoices.count { it.isInstalled && it.gender == VoiceGenderHint.FEMALE }
}

@Immutable
data class VoiceFeedbackStudioConfig(
    val preferredVoiceName: String? = null,
    val genderFilter: VoiceGenderFilter = VoiceGenderFilter.MALE,
    val speechRate: Float = DEFAULT_SPEECH_RATE,
    val offlineOnly: Boolean = true,
    val commandConfirmationsEnabled: Boolean = true,
    val notificationAnnouncementsEnabled: Boolean = false,
    val greetingTemplate: String = DEFAULT_GREETING_TEMPLATE,
    val confirmationTemplate: String = DEFAULT_CONFIRMATION_TEMPLATE,
    val notificationTemplate: String = DEFAULT_NOTIFICATION_TEMPLATE
) {
    val normalizedSpeechRate: Float
        get() = speechRate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE)

    val hasCustomGreeting: Boolean
        get() = greetingTemplate.trim() != DEFAULT_GREETING_TEMPLATE

    companion object {
        const val MIN_SPEECH_RATE = 0.60f
        const val MAX_SPEECH_RATE = 1.50f
        const val DEFAULT_SPEECH_RATE = 0.94f

        const val DEFAULT_GREETING_TEMPLATE =
            "Welcome, {name}, to the Hyundai Creta. Have a nice drive."
        const val DEFAULT_CONFIRMATION_TEMPLATE = "{action}"
        const val DEFAULT_NOTIFICATION_TEMPLATE =
            "New notification from {app}: {title}."

        val DEFAULT = VoiceFeedbackStudioConfig()

        val SPEED_PRESETS: List<Pair<String, Float>> = listOf(
            "Slow" to 0.80f,
            "Calm" to 0.94f,
            "Crisp" to 1.08f,
            "Fast" to 1.28f
        )

        val CONFIRMATION_PRESETS: List<Pair<String, String>> = listOf(
            "Concise" to "{action}",
            "Confirm" to "Done. {action}.",
            "Friendly" to "Got it, {action}."
        )
    }
}

object VoiceFeedbackTemplates {

    fun resolveGreeting(template: String, driverName: String): String {
        val cleanTemplate = template.trim()
            .ifEmpty { VoiceFeedbackStudioConfig.DEFAULT_GREETING_TEMPLATE }
        val cleanName = driverName.trim()
        return if (cleanTemplate.contains("{name}", ignoreCase = true)) {
            if (cleanName.isNotEmpty()) {
                cleanTemplate.replace(Regex("\\{name\\}", RegexOption.IGNORE_CASE), cleanName)
            } else {
                cleanTemplate
                    .replace(Regex(",?\\s*\\{name\\}", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\{name\\}", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s{2,}"), " ")
                    .replace(Regex("\\s+([.,!])"), "$1")
                    .trim()
                    .ifBlank { "Welcome to the Hyundai Creta. Have a nice drive." }
            }
        } else {
            cleanTemplate
        }
    }

    fun resolveConfirmation(template: String, actionText: String): String {
        val cleanAction = actionText.trim().removeSuffix(".")
        if (cleanAction.isEmpty()) return ""
        val cleanTemplate = template.trim()
            .ifEmpty { VoiceFeedbackStudioConfig.DEFAULT_CONFIRMATION_TEMPLATE }
        return if (cleanTemplate.contains("{action}", ignoreCase = true)) {
            cleanTemplate.replace(Regex("\\{action\\}", RegexOption.IGNORE_CASE), cleanAction)
                .replace(Regex("\\.\\.+"), ".")
                .trim()
        } else {
            "$cleanTemplate $cleanAction".trim()
        }
    }

    fun resolveNotification(
        template: String,
        appName: String,
        title: String,
        hideSensitive: Boolean
    ): String {
        val cleanApp = appName.trim().ifBlank { "your phone" }
        if (hideSensitive) {
            return "New notification from $cleanApp."
        }
        val cleanTitle = title.trim().ifBlank { "Message received" }
        val cleanTemplate = template.trim()
            .ifEmpty { VoiceFeedbackStudioConfig.DEFAULT_NOTIFICATION_TEMPLATE }
        return cleanTemplate
            .replace(Regex("\\{app\\}", RegexOption.IGNORE_CASE), cleanApp)
            .replace(Regex("\\{title\\}", RegexOption.IGNORE_CASE), cleanTitle)
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    fun classifyInstalledVoices(descriptors: Collection<TtsVoiceDescriptor>): List<InstalledTtsVoiceOption> {
        return descriptors
            .asSequence()
            .filter { descriptor ->
                descriptor.language.equals("en", ignoreCase = true) ||
                    descriptor.language.equals("hi", ignoreCase = true) ||
                    descriptor.language.equals(Locale.getDefault().language, ignoreCase = true)
            }
            .map { descriptor ->
                val isNotInstalled = descriptor.features.any {
                    it.lowercase(Locale.ROOT).contains("notinstalled")
                }
                val isOffline = OfflineMaleVoiceSelector.isOfflineAvailable(descriptor)
                val gender = OfflineMaleVoiceSelector.classifyGender(descriptor)
                val tag = buildString {
                    append(descriptor.language.lowercase(Locale.ROOT).ifBlank { "en" })
                    if (descriptor.country.isNotBlank()) {
                        append("-")
                        append(descriptor.country.uppercase(Locale.ROOT))
                    }
                }
                InstalledTtsVoiceOption(
                    name = descriptor.name,
                    displayName = friendlyVoiceDisplayName(descriptor, tag, gender),
                    localeTag = tag,
                    localeLabel = localeDisplayLabel(descriptor.language, descriptor.country),
                    gender = gender,
                    qualityScore = descriptor.quality,
                    qualityLabel = qualityLabel(descriptor.quality),
                    isOffline = isOffline,
                    isInstalled = !isNotInstalled
                )
            }
            .filter { it.isInstalled }
            .sortedWith(
                compareByDescending<InstalledTtsVoiceOption> { it.isOffline }
                    .thenByDescending { it.localeTag.equals("en-IN", ignoreCase = true) }
                    .thenByDescending { it.qualityScore }
                    .thenBy { it.displayName }
            )
            .toList()
    }

    fun selectBestVoice(
        descriptors: Collection<TtsVoiceDescriptor>,
        config: VoiceFeedbackStudioConfig
    ): TtsVoiceDescriptor? {
        if (descriptors.isEmpty()) return null
        val eligible = descriptors.filter { d ->
            val notInstalled = d.features.any { it.lowercase(Locale.ROOT).contains("notinstalled") }
            if (notInstalled) return@filter false
            if (config.offlineOnly) OfflineMaleVoiceSelector.isOfflineAvailable(d) else true
        }
        if (eligible.isEmpty()) return null

        // 1. Honor explicit user-selected voice if still installed and eligible
        val preferredName = config.preferredVoiceName
        if (!preferredName.isNullOrBlank()) {
            eligible.firstOrNull { it.name == preferredName }?.let { return it }
        }

        // 2. Match requested gender filter strictly against actually available voices
        return when (config.genderFilter) {
            VoiceGenderFilter.MALE -> {
                val maleMatches = eligible.filter {
                    OfflineMaleVoiceSelector.classifyGender(it) == VoiceGenderHint.MALE
                }
                bestFromPool(maleMatches) ?: bestFromPool(eligible)
            }
            VoiceGenderFilter.FEMALE -> {
                val femaleMatches = eligible.filter {
                    OfflineMaleVoiceSelector.classifyGender(it) == VoiceGenderHint.FEMALE
                }
                bestFromPool(femaleMatches) ?: bestFromPool(eligible)
            }
            VoiceGenderFilter.AUTO -> bestFromPool(eligible)
        }
    }

    private fun bestFromPool(pool: List<TtsVoiceDescriptor>): TtsVoiceDescriptor? {
        if (pool.isEmpty()) return null
        return pool.maxByOrNull { d ->
            var score = d.quality.coerceIn(0, 500)
            if (OfflineMaleVoiceSelector.isOfflineAvailable(d)) score += 2000
            if (d.language.equals("en", ignoreCase = true)) score += 1000
            if (d.country.equals("IN", ignoreCase = true)) score += 400
            else if (d.country.equals("GB", ignoreCase = true)) score += 200
            else if (d.country.equals("AU", ignoreCase = true)) score += 150
            else if (d.country.equals("US", ignoreCase = true)) score += 100
            if (d.name.lowercase(Locale.ROOT).endsWith("-local")) score += 50
            score
        }
    }

    fun localeDisplayLabel(language: String, country: String): String = when {
        language.equals("en", ignoreCase = true) && country.equals("IN", ignoreCase = true) -> "English (India)"
        language.equals("en", ignoreCase = true) && country.equals("GB", ignoreCase = true) -> "English (UK)"
        language.equals("en", ignoreCase = true) && country.equals("US", ignoreCase = true) -> "English (US)"
        language.equals("en", ignoreCase = true) && country.equals("AU", ignoreCase = true) -> "English (Australia)"
        language.equals("hi", ignoreCase = true) -> "Hindi (India)"
        else -> {
            val locale = if (country.isNotBlank()) Locale(language, country) else Locale(language)
            locale.displayName.ifBlank { "$language-$country" }
        }
    }

    fun qualityLabel(quality: Int): String = when {
        quality >= 400 -> "High Quality"
        quality >= 300 -> "Standard"
        else -> "Compact"
    }

    fun friendlyVoiceDisplayName(
        descriptor: TtsVoiceDescriptor,
        localeTag: String,
        gender: VoiceGenderHint
    ): String {
        val raw = descriptor.name
        val genderWord = when (gender) {
            VoiceGenderHint.MALE -> "Male"
            VoiceGenderHint.FEMALE -> "Female"
            VoiceGenderHint.UNKNOWN -> "Voice"
        }
        val localeShort = when (localeTag.uppercase(Locale.ROOT)) {
            "EN-IN" -> "India"
            "EN-GB" -> "UK"
            "EN-US" -> "US"
            "EN-AU" -> "AU"
            "HI-IN" -> "Hindi"
            else -> localeTag.uppercase(Locale.ROOT)
        }
        val suffix = raw.substringAfterLast("-x-", "")
            .substringBefore("-local")
            .substringBefore("-network")
            .uppercase(Locale.ROOT)
        return if (suffix.isNotBlank() && suffix.length <= 6) {
            "$localeShort $genderWord ($suffix)"
        } else {
            val cleanRaw = raw
                .replace("-local", "")
                .replace("-network", "")
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            "$localeShort $genderWord • ${cleanRaw.take(18)}"
        }
    }

    fun formatSpeedLabel(rate: Float): String =
        String.format(Locale.US, "%.2fx", rate.coerceIn(
            VoiceFeedbackStudioConfig.MIN_SPEECH_RATE,
            VoiceFeedbackStudioConfig.MAX_SPEECH_RATE
        ))
}

object VoiceFeedbackCodec {

    fun encode(config: VoiceFeedbackStudioConfig): String = JSONObject().apply {
        put("preferredVoiceName", config.preferredVoiceName ?: JSONObject.NULL)
        put("genderFilter", config.genderFilter.key)
        put("speechRate", config.normalizedSpeechRate.toDouble())
        put("offlineOnly", config.offlineOnly)
        put("commandConfirmationsEnabled", config.commandConfirmationsEnabled)
        put("notificationAnnouncementsEnabled", config.notificationAnnouncementsEnabled)
        put("greetingTemplate", config.greetingTemplate.trim().take(220))
        put("confirmationTemplate", config.confirmationTemplate.trim().take(120))
        put("notificationTemplate", config.notificationTemplate.trim().take(180))
    }.toString()

    fun decode(rawJson: String?): VoiceFeedbackStudioConfig {
        if (rawJson.isNullOrBlank()) return VoiceFeedbackStudioConfig.DEFAULT
        return runCatching {
            val obj = JSONObject(rawJson)
            val prefName = if (obj.isNull("preferredVoiceName")) null else {
                obj.optString("preferredVoiceName", "").takeIf { it.isNotBlank() }
            }
            VoiceFeedbackStudioConfig(
                preferredVoiceName = prefName,
                genderFilter = VoiceGenderFilter.fromKey(obj.optString("genderFilter")),
                speechRate = obj.optDouble("speechRate", VoiceFeedbackStudioConfig.DEFAULT_SPEECH_RATE.toDouble())
                    .toFloat()
                    .coerceIn(
                        VoiceFeedbackStudioConfig.MIN_SPEECH_RATE,
                        VoiceFeedbackStudioConfig.MAX_SPEECH_RATE
                    ),
                offlineOnly = obj.optBoolean("offlineOnly", true),
                commandConfirmationsEnabled = obj.optBoolean("commandConfirmationsEnabled", true),
                notificationAnnouncementsEnabled = obj.optBoolean("notificationAnnouncementsEnabled", false),
                greetingTemplate = obj.optString(
                    "greetingTemplate",
                    VoiceFeedbackStudioConfig.DEFAULT_GREETING_TEMPLATE
                ).take(220).ifBlank { VoiceFeedbackStudioConfig.DEFAULT_GREETING_TEMPLATE },
                confirmationTemplate = obj.optString(
                    "confirmationTemplate",
                    VoiceFeedbackStudioConfig.DEFAULT_CONFIRMATION_TEMPLATE
                ).take(120).ifBlank { VoiceFeedbackStudioConfig.DEFAULT_CONFIRMATION_TEMPLATE },
                notificationTemplate = obj.optString(
                    "notificationTemplate",
                    VoiceFeedbackStudioConfig.DEFAULT_NOTIFICATION_TEMPLATE
                ).take(180).ifBlank { VoiceFeedbackStudioConfig.DEFAULT_NOTIFICATION_TEMPLATE }
            )
        }.getOrDefault(VoiceFeedbackStudioConfig.DEFAULT)
    }
}
