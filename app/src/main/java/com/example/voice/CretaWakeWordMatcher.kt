package com.example.voice

import java.util.Locale

/**
 * Constrained-grammar wake-word matcher & Vosk JSON helper for the "Creta" wake word.
 *
 * Architectural design:
 * - Restricts Vosk's Stage-A decoder strictly to "creta", carefully selected phonetic variants
 *   present in standard English acoustic lexicons, and "[unk]" (catch-all garbage token).
 * - Never runs full-vocabulary continuous speech recognition in wake-word mode, minimizing
 *   CPU/RAM load and preventing unrelated cabin speech from triggering the assistant.
 */
object CretaWakeWordMatcher {

    const val WAKE_WORD_DISPLAY = "Creta"
    const val UNKNOWN_TOKEN = "[unk]"

    /**
     * Narrow phonetic variants of "Creta" that standard offline English Vosk models
     * (e.g., vosk-model-small-en-us / vosk-model-small-en-in) reliably decode when
     * drivers pronounce "Creta" across different accents.
     *
     * Intentionally excludes common conversational words ("great", "create", "credit", "okay")
     * to prevent accidental cabin false triggers.
     */
    val acceptedWakePhrases: Set<String> = setOf(
        "creta",
        "kreta",
        "creeta",
        "greta",
        "crater",
        "hey creta",
        "ok creta",
        "okay creta",
        "hey kreta",
        "ok kreta",
        "hey greta",
        "ok greta",
        "hey crater",
        "ok crater"
    )

    /**
     * Stage-A constrained Vosk grammar JSON containing ONLY the wake-word phrases and "[unk]".
     */
    val wakeWordGrammarJson: String by lazy {
        buildGrammarJson(acceptedWakePhrases + UNKNOWN_TOKEN)
    }

    /**
     * Stage-B constrained Vosk command grammar JSON derived directly from [VoiceCommandParser]
     * so every supported AutoDeck voice command (plus optional installed app launch phrases)
     * is recognized cleanly offline.
     */
    fun buildCommandGrammarJson(
        languageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG,
        extraCommandPhrases: Collection<String> = emptySet(),
        customizerConfig: VoiceCommandCustomizerConfig = VoiceCommandCustomizerConfig()
    ): String {
        val phrases = VoiceCommandParser.allGrammarPhrases(languageTag, customizerConfig) +
            extraCommandPhrases.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotBlank() } +
            UNKNOWN_TOKEN
        return buildGrammarJson(phrases)
    }

    /**
     * Pure Kotlin JSON array builder for Vosk recognizer grammar strings.
     */
    internal fun buildGrammarJson(phrases: Collection<String>): String {
        val escaped = phrases
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(separator = ", ") { phrase ->
                val safe = phrase.replace("\\", "\\\\").replace("\"", "\\\"")
                "\"$safe\""
            }
        return "[$escaped]"
    }

    /**
     * Pure Kotlin extractor for Vosk's {"text" : "..."} and {"partial" : "..."} JSON payloads
     * so matching logic is 100% deterministic and JVM unit-testable without Android JSON mocks.
     */
    fun extractTextFromVoskJson(json: String?): String {
        if (json.isNullOrBlank()) return ""
        val textMatch = TEXT_FIELD_REGEX.find(json)
        if (textMatch != null) {
            return unescapeJsonString(textMatch.groupValues[1]).trim()
        }
        val partialMatch = PARTIAL_FIELD_REGEX.find(json)
        if (partialMatch != null) {
            return unescapeJsonString(partialMatch.groupValues[1]).trim()
        }
        return ""
    }

    /**
     * Returns the matched canonical wake phrase if [rawTranscript] contains a clean match
     * for "Creta" (or an accepted narrow phonetic variant), or null if unrelated / "[unk]".
     */
    fun matchWakeWord(rawTranscript: String?): String? {
        if (rawTranscript.isNullOrBlank()) return null
        val cleaned = rawTranscript
            .lowercase(Locale.ROOT)
            .replace(UNKNOWN_TOKEN, " ")
            .replace(Regex("[^a-z\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isEmpty()) return null

        // Direct exact match
        if (cleaned in acceptedWakePhrases) {
            return cleaned
        }

        // Check individual tokens and 2-word tails (for short utterances like "uh creta")
        // Reject long unrelated sentences to avoid accidental mid-conversation triggers.
        val tokens = cleaned.split(" ")
        if (tokens.size > 3) return null

        if (tokens.size >= 2) {
            val lastTwo = "${tokens[tokens.size - 2]} ${tokens.last()}"
            if (lastTwo in acceptedWakePhrases) return lastTwo
        }

        val lastToken = tokens.last()
        if (lastToken in SINGLE_WORD_WAKE_TOKENS) {
            return lastToken
        }

        return null
    }

    /**
     * Cleans Stage-B Vosk command output by stripping "[unk]" noise tokens.
     */
    fun cleanCommandTranscript(rawTranscript: String?): String {
        if (rawTranscript.isNullOrBlank()) return ""
        return rawTranscript
            .lowercase(Locale.ROOT)
            .replace(UNKNOWN_TOKEN, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun unescapeJsonString(value: String): String {
        return value
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    private val SINGLE_WORD_WAKE_TOKENS: Set<String> = setOf(
        "creta",
        "kreta",
        "creeta",
        "greta",
        "crater"
    )

    private val TEXT_FIELD_REGEX = Regex("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
    private val PARTIAL_FIELD_REGEX = Regex("\"partial\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
}

/**
 * Prevents double-triggering on partial + final Vosk hypotheses or acoustic echoes.
 */
class WakeWordCooldownGate(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    private var lastTriggerMs: Long = Long.MIN_VALUE

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = nowProvider()
        if (lastTriggerMs != Long.MIN_VALUE && (now - lastTriggerMs) < cooldownMs) {
            return false
        }
        lastTriggerMs = now
        return true
    }

    @Synchronized
    fun reset() {
        lastTriggerMs = Long.MIN_VALUE
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 2_200L
    }
}
