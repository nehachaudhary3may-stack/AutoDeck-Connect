package com.example.startup

import java.util.Locale

/**
 * Pure Kotlin descriptor mirroring [android.speech.tts.Voice] so offline male voice selection
 * is deterministic and fully JVM unit-testable across head-unit TTS engines.
 */
data class TtsVoiceDescriptor(
    val name: String,
    val language: String,
    val country: String,
    val quality: Int,
    val isNetworkRequired: Boolean,
    val features: Set<String> = emptySet()
)

enum class VoiceGenderHint {
    MALE,
    FEMALE,
    UNKNOWN
}

data class RankedVoiceCandidate(
    val descriptor: TtsVoiceDescriptor,
    val isIndianEnglish: Boolean,
    val gender: VoiceGenderHint,
    val score: Int,
    val tierDescription: String
)

/**
 * Selects the best installed, 100% offline professional male voice for AutoDeck's announcements.
 *
 * Priority order:
 * 1. Installed offline Indian English (en-IN) confirmed male voice (highest quality first).
 * 2. Installed offline other English (en-GB, en-AU, en-US, en) confirmed male voice.
 * 3. Installed offline Indian English voice with unspecified gender (only if no male voice exists).
 * 4. Installed offline other English voice with unspecified gender.
 * 5. Installed offline English fallback only when zero male or unspecified voices are installed.
 *
 * Strictly excludes network-dependent and not-installed voices.
 */
object OfflineMaleVoiceSelector {

    private const val NOT_INSTALLED_FEATURE = "notinstalled"

    // Well-known Google Speech Services (com.google.android.tts) offline voice IDs
    private val KNOWN_MALE_VOICE_PREFIXES: Set<String> = setOf(
        // Indian English (en-IN) male voices
        "en-in-x-end",
        "en-in-x-ene",
        // UK English (en-GB) male voices
        "en-gb-x-gbb",
        "en-gb-x-gbd",
        "en-gb-x-rjs",
        // Australian English (en-AU) male voices
        "en-au-x-aub",
        "en-au-x-aud",
        // US English (en-US) male voices
        "en-us-x-iom",
        "en-us-x-iol",
        "en-us-x-tpd"
    )

    private val KNOWN_FEMALE_VOICE_PREFIXES: Set<String> = setOf(
        // Indian English (en-IN) female voices
        "en-in-x-ena",
        "en-in-x-enc",
        "en-in-x-ahp",
        "en-in-x-cxx",
        // UK English (en-GB) female voices
        "en-gb-x-gba",
        "en-gb-x-gbc",
        "en-gb-x-gbg",
        // Australian English (en-AU) female voices
        "en-au-x-aua",
        "en-au-x-auc",
        // US English (en-US) female voices
        "en-us-x-sfg",
        "en-us-x-tpf",
        "en-us-x-tpc",
        "en-us-x-iob"
    )

    // Common named male voices across Samsung TTS, Acapela, Vocalizer, RHVoice, eSpeak, Sherpa, OEM head units
    private val MALE_NAME_TOKENS: Set<String> = setOf(
        "male", "man", "guy",
        "rishi", "arjun", "neel", "rohan", "kabir", "vikram", "dev", "aaditya", "rahul", "prabhat",
        "daniel", "george", "arthur", "oliver", "david", "mark", "james", "ryan",
        "matthew", "brian", "alan", "alex", "andrew", "christopher", "eric", "liam", "william",
        "bdl", "rms", "m1", "m2", "m3", "m4", "m5", "m6", "m7"
    )

    // Common named female voices to actively avoid when a male voice is available
    private val FEMALE_NAME_TOKENS: Set<String> = setOf(
        "female", "woman", "girl",
        "veena", "sangeeta", "lekha", "priya", "aditi", "kavya", "neerja", "swara", "meera", "ananya",
        "samantha", "karen", "moira", "tessa", "serena", "martha", "kate", "fiona",
        "amy", "emma", "joanna", "salli", "aria", "jenny", "libby", "sonia", "natasha",
        "slt", "clb", "f1", "f2", "f3", "f4", "f5"
    )

    private val PREFERRED_WARM_INDIAN_MALE_IDS: Set<String> = setOf(
        "en-in-x-end-local",
        "en-in-x-ene-local"
    )

    fun isOfflineAvailable(voice: TtsVoiceDescriptor): Boolean {
        if (voice.isNetworkRequired) return false
        val lowerName = voice.name.lowercase(Locale.ROOT)
        if (lowerName.contains("-network") || lowerName.contains("_network")) {
            return false
        }
        val hasNotInstalledFlag = voice.features.any { feature ->
            feature.lowercase(Locale.ROOT).contains(NOT_INSTALLED_FEATURE)
        }
        return !hasNotInstalledFlag
    }

    fun isIndianEnglish(voice: TtsVoiceDescriptor): Boolean {
        return voice.language.equals("en", ignoreCase = true) &&
            voice.country.equals("IN", ignoreCase = true)
    }

    fun isEnglish(voice: TtsVoiceDescriptor): Boolean {
        return voice.language.equals("en", ignoreCase = true)
    }

    fun classifyGender(voice: TtsVoiceDescriptor): VoiceGenderHint {
        val lowerName = voice.name.lowercase(Locale.ROOT)
        val lowerFeatures = voice.features.map { it.lowercase(Locale.ROOT) }

        // 1. Explicit gender feature metadata (some OEM & third-party engines provide this)
        if (lowerFeatures.any { it == "female" || it == "gender=female" || it.endsWith(":female") }) {
            return VoiceGenderHint.FEMALE
        }
        if (lowerFeatures.any { it == "male" || it == "gender=male" || it.endsWith(":male") }) {
            return VoiceGenderHint.MALE
        }

        // 2. Known Google Speech Services voice ID prefixes
        if (KNOWN_MALE_VOICE_PREFIXES.any { lowerName.startsWith(it) }) {
            return VoiceGenderHint.MALE
        }
        if (KNOWN_FEMALE_VOICE_PREFIXES.any { lowerName.startsWith(it) }) {
            return VoiceGenderHint.FEMALE
        }

        // 3. Tokenized name inspection (safely prevents "female" from matching "male")
        val tokens = lowerName
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
            .toSet()

        if (tokens.any { it in FEMALE_NAME_TOKENS }) {
            return VoiceGenderHint.FEMALE
        }
        if (tokens.any { it in MALE_NAME_TOKENS }) {
            return VoiceGenderHint.MALE
        }

        // Compact single-letter gender tags like "en-in-m-local" or "en_in_f_01"
        if (tokens.contains("m") && !tokens.contains("f")) {
            return VoiceGenderHint.MALE
        }
        if (tokens.contains("f") && !tokens.contains("m")) {
            return VoiceGenderHint.FEMALE
        }

        return VoiceGenderHint.UNKNOWN
    }

    /**
     * Returns all offline-available English voices ranked from best to worst for AutoDeck's
     * professional Indian English male announcement profile.
     */
    fun rankOfflineCandidates(voices: Collection<TtsVoiceDescriptor>): List<RankedVoiceCandidate> {
        return voices
            .asSequence()
            .filter { isOfflineAvailable(it) && isEnglish(it) }
            .map { voice ->
                val indian = isIndianEnglish(voice)
                val gender = classifyGender(voice)
                val lowerName = voice.name.lowercase(Locale.ROOT)

                val (tierBase, tierLabel) = when {
                    indian && gender == VoiceGenderHint.MALE ->
                        4_000 to "Offline Indian English Male"
                    !indian && gender == VoiceGenderHint.MALE ->
                        3_000 to "Offline English Male"
                    indian && gender == VoiceGenderHint.UNKNOWN ->
                        2_000 to "Offline Indian English (Unspecified Gender)"
                    !indian && gender == VoiceGenderHint.UNKNOWN ->
                        1_000 to "Offline English (Unspecified Gender)"
                    else ->
                        500 to "Offline English Fallback (No Male Voice Installed)"
                }

                val accentBonus = when (voice.country.uppercase(Locale.ROOT)) {
                    "IN" -> 40
                    "GB" -> 25
                    "AU" -> 20
                    "US" -> 15
                    else -> 10
                }
                val qualityBonus = voice.quality.coerceIn(0, 500)
                val localSuffixBonus = if (lowerName.endsWith("-local") || lowerName.endsWith("_local")) 30 else 0
                val warmIndianMaleBonus = if (lowerName in PREFERRED_WARM_INDIAN_MALE_IDS) {
                    if (lowerName == "en-in-x-end-local") 20 else 10
                } else 0

                RankedVoiceCandidate(
                    descriptor = voice,
                    isIndianEnglish = indian,
                    gender = gender,
                    score = tierBase + accentBonus + qualityBonus + localSuffixBonus + warmIndianMaleBonus,
                    tierDescription = tierLabel
                )
            }
            .sortedWith(
                compareByDescending<RankedVoiceCandidate> { it.score }
                    .thenBy { it.descriptor.name }
            )
            .toList()
    }

    fun selectBestOfflineMaleVoice(voices: Collection<TtsVoiceDescriptor>): RankedVoiceCandidate? {
        return rankOfflineCandidates(voices).firstOrNull()
    }
}
