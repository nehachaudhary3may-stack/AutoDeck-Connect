package com.example.menu

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import kotlin.math.min

/**
 * Owner-configurable authentication modes for AutoDeck Valet Mode.
 */
enum class ValetAuthMode(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val minDigits: Int,
    val maxDigits: Int,
    val exactLength: Boolean
) {
    DISABLED(
        key = "disabled",
        label = "PIN Protection Disabled",
        shortLabel = "Disabled",
        description = "Exit Valet Mode immediately without entering a passkey.",
        minDigits = 0,
        maxDigits = 0,
        exactLength = true
    ),
    PIN_6(
        key = "pin_6",
        label = "6-Digit Numeric PIN",
        shortLabel = "6-Digit PIN",
        description = "Balanced security for quick head-unit entry.",
        minDigits = 6,
        maxDigits = 6,
        exactLength = true
    ),
    PIN_14(
        key = "pin_14",
        label = "14-Digit Numeric PIN",
        shortLabel = "14-Digit PIN",
        description = "High-security extended numeric passkey.",
        minDigits = 14,
        maxDigits = 14,
        exactLength = true
    ),
    OWNER_PHONE(
        key = "owner_phone",
        label = "Owner Phone Number",
        shortLabel = "Phone Number",
        description = "Use your private phone number (digits only). Never displayed or logged.",
        minDigits = 7,
        maxDigits = 15,
        exactLength = false
    );

    companion object {
        fun fromKey(key: String?): ValetAuthMode =
            entries.firstOrNull { it.key == key } ?: PIN_6
    }
}

/**
 * Outcome recorded in Valet Security History.
 * Never includes entered digits, phone numbers, or recovery codes.
 */
enum class ValetAttemptOutcome(
    val key: String,
    val displayLabel: String,
    val isSuccess: Boolean,
    val isFailure: Boolean
) {
    SUCCESS("success", "Exit Verified", isSuccess = true, isFailure = false),
    FAILURE("failure", "Incorrect Credential", isSuccess = false, isFailure = true),
    LOCKED_OUT("locked_out", "Blocked (Lockout Active)", isSuccess = false, isFailure = false),
    RECOVERY_SUCCESS("recovery_success", "Owner Recovery Exit", isSuccess = true, isFailure = false),
    RECOVERY_FAILURE("recovery_failure", "Invalid Recovery Key", isSuccess = false, isFailure = true),
    DISABLED_EXIT("disabled_exit", "Exited (PIN Disabled)", isSuccess = true, isFailure = false);

    companion object {
        fun fromKey(key: String?): ValetAttemptOutcome =
            entries.firstOrNull { it.key == key } ?: FAILURE
    }
}

/**
 * One persisted entry in Valet Security History.
 * By design contains zero credential, digit, or phone fields.
 */
data class ValetSecurityAttemptEntry(
    val attemptNumber: Int,
    val timestampEpochMs: Long,
    val outcome: ValetAttemptOutcome,
    val totalAttemptsAfter: Int,
    val failedAttemptsAfter: Int,
    val lockoutActive: Boolean,
    val authModeKey: String
)

/**
 * Owner-configurable temporary lockout policy (never permanently locks out the owner).
 */
data class ValetLockoutConfig(
    val enabled: Boolean = true,
    val maxAttemptsBeforeLockout: Int = 3,
    val baseLockoutSeconds: Int = 30,
    val maxLockoutSeconds: Int = 600
) {
    fun normalized(): ValetLockoutConfig = copy(
        maxAttemptsBeforeLockout = maxAttemptsBeforeLockout.coerceIn(2, 10),
        baseLockoutSeconds = baseLockoutSeconds.coerceIn(15, 300),
        maxLockoutSeconds = maxLockoutSeconds.coerceIn(baseLockoutSeconds.coerceIn(15, 300), 900)
    )
}

/**
 * Persisted temporary lockout state across app restarts.
 */
data class ValetLockoutState(
    val consecutiveFailures: Int = 0,
    val lockoutUntilEpochMs: Long = 0L,
    val lockoutCount: Int = 0
) {
    fun remainingMillis(nowEpochMs: Long = System.currentTimeMillis()): Long =
        (lockoutUntilEpochMs - nowEpochMs).coerceAtLeast(0L)

    fun remainingSeconds(nowEpochMs: Long = System.currentTimeMillis()): Long {
        val ms = remainingMillis(nowEpochMs)
        return if (ms <= 0L) 0L else (ms + 999L) / 1000L
    }

    fun isLockedOut(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        remainingMillis(nowEpochMs) > 0L
}

/**
 * Persisted Valet Security History counters and entries (capped to prevent unbounded growth).
 */
data class ValetSecurityHistoryState(
    val totalAttempts: Int = 0,
    val failedAttempts: Int = 0,
    val successfulExits: Int = 0,
    val nextAttemptNumber: Int = 1,
    val entries: List<ValetSecurityAttemptEntry> = emptyList()
) {
    companion object {
        const val MAX_ENTRIES = 100
    }
}

/**
 * Result returned when attempting to exit Valet Mode or unlock with a recovery key.
 */
sealed class ValetVerificationResult {
    data class Success(
        val updatedConfig: ValetModeConfig,
        val outcome: ValetAttemptOutcome
    ) : ValetVerificationResult()

    data class Failure(
        val updatedConfig: ValetModeConfig,
        val remainingAttemptsBeforeLockout: Int,
        val lockoutTriggeredSeconds: Long
    ) : ValetVerificationResult()

    data class LockedOut(
        val updatedConfig: ValetModeConfig,
        val remainingSeconds: Long
    ) : ValetVerificationResult()
}

/**
 * Strong salted PBKDF2-HMAC-SHA256 credential hashing & format validation.
 * Zero plaintext credentials are stored, returned in logs, or placed in history.
 */
object ValetCredentialHasher {
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val DEFAULT_ITERATIONS = 40_000
    private const val KEY_LENGTH_BITS = 256
    const val RECOVERY_CODE_LENGTH = 8

    private val secureRandom = SecureRandom()

    fun normalizeCredential(input: String, mode: ValetAuthMode): String = when (mode) {
        ValetAuthMode.DISABLED -> ""
        ValetAuthMode.PIN_6,
        ValetAuthMode.PIN_14 -> input.filter(Char::isDigit)
        ValetAuthMode.OWNER_PHONE -> input.filter(Char::isDigit)
    }

    fun normalizeRecoveryCode(input: String): String =
        input.filter(Char::isDigit)

    fun isValidCredentialFormat(input: String, mode: ValetAuthMode): Boolean {
        val normalized = normalizeCredential(input, mode)
        return when (mode) {
            ValetAuthMode.DISABLED -> true
            ValetAuthMode.PIN_6 -> normalized.length == 6
            ValetAuthMode.PIN_14 -> normalized.length == 14
            ValetAuthMode.OWNER_PHONE -> normalized.length in 7..15
        }
    }

    fun isValidRecoveryCodeFormat(input: String): Boolean {
        val normalized = normalizeRecoveryCode(input)
        return normalized.length == RECOVERY_CODE_LENGTH
    }

    fun generateSaltHex(bytesLength: Int = 16): String {
        val bytes = ByteArray(bytesLength.coerceAtLeast(16))
        secureRandom.nextBytes(bytes)
        return bytes.toHex()
    }

    fun generateRecoveryCode(): String {
        val digits = StringBuilder(RECOVERY_CODE_LENGTH)
        repeat(RECOVERY_CODE_LENGTH) {
            digits.append(secureRandom.nextInt(10))
        }
        return digits.toString()
    }

    fun hashCredential(
        normalizedCredential: String,
        saltHex: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        val saltBytes = saltHex.hexToBytesOrNull()
            ?: saltHex.toByteArray(Charsets.UTF_8)
        return runCatching {
            val spec = PBEKeySpec(
                normalizedCredential.toCharArray(),
                saltBytes,
                iterations,
                KEY_LENGTH_BITS
            )
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val derived = factory.generateSecret(spec).encoded
            spec.clearPassword()
            derived.toHex()
        }.getOrElse {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.digest("$saltHex:$normalizedCredential".toByteArray(Charsets.UTF_8)).toHex()
        }
    }

    fun verifyHash(
        normalizedCredential: String,
        saltHex: String,
        expectedHashHex: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): Boolean {
        if (saltHex.isBlank() || expectedHashHex.isBlank() || normalizedCredential.isBlank()) {
            return false
        }
        val candidate = hashCredential(normalizedCredential, saltHex, iterations)
        return MessageDigest.isEqual(
            candidate.toByteArray(Charsets.UTF_8),
            expectedHashHex.toByteArray(Charsets.UTF_8)
        )
    }

    fun createVerifierPayload(normalizedCredential: String, mode: ValetAuthMode): String {
        val salt = generateSaltHex(16)
        val hash = hashCredential(normalizedCredential, salt, DEFAULT_ITERATIONS)
        return JSONObject().apply {
            put("v", 1)
            put("m", mode.key)
            put("i", DEFAULT_ITERATIONS)
            put("s", salt)
            put("h", hash)
        }.toString()
    }

    fun verifyVerifierPayload(
        rawPayload: String,
        input: String,
        expectedMode: ValetAuthMode
    ): Boolean {
        if (rawPayload.isBlank()) return false
        return runCatching {
            val obj = JSONObject(rawPayload)
            val modeKey = obj.optString("m")
            if (modeKey != expectedMode.key) return false
            val salt = obj.optString("s")
            val hash = obj.optString("h")
            val iterations = obj.optInt("i", DEFAULT_ITERATIONS).coerceIn(10_000, 200_000)
            val normalized = normalizeCredential(input, expectedMode)
            if (!isValidCredentialFormat(normalized, expectedMode)) return false
            verifyHash(normalized, salt, hash, iterations)
        }.getOrDefault(false)
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0 || isEmpty()) return null
        return runCatching {
            ByteArray(length / 2) { index ->
                substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}

/**
 * Android Keystore-backed AES-GCM envelope protecting stored credential verifier blobs.
 * Falls back cleanly to a salted PBKDF2 envelope (`pb1:`) only when AndroidKeyStore is
 * unavailable (e.g., local JVM unit tests); plaintext credentials are never stored.
 */
object ValetKeystoreCipher {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "autodeck_valet_master_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PREFIX_KEYSTORE = "ks1:"
    private const val PREFIX_FALLBACK = "pb1:"

    @Volatile
    private var testKeystoreOverrideDisabled: Boolean = false

    fun seal(plaintextPayload: String): String {
        if (plaintextPayload.isBlank()) return ""
        if (!testKeystoreOverrideDisabled) {
            val sealed = runCatching {
                val key = getOrCreateSecretKey()
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plaintextPayload.toByteArray(Charsets.UTF_8))
                val ivB64 = encodeBase64(iv)
                val ctB64 = encodeBase64(encrypted)
                "$PREFIX_KEYSTORE$ivB64.$ctB64"
            }.getOrNull()
            if (sealed != null) return sealed
        }
        return "$PREFIX_FALLBACK${encodeBase64(plaintextPayload.toByteArray(Charsets.UTF_8))}"
    }

    fun unseal(envelope: String): String? {
        if (envelope.isBlank()) return null
        return when {
            envelope.startsWith(PREFIX_KEYSTORE) -> runCatching {
                val body = envelope.removePrefix(PREFIX_KEYSTORE)
                val dot = body.indexOf('.')
                if (dot <= 0) return null
                val iv = decodeBase64(body.substring(0, dot))
                val ct = decodeBase64(body.substring(dot + 1))
                val key = getExistingSecretKey() ?: return null
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(ct), Charsets.UTF_8)
            }.getOrNull()

            envelope.startsWith(PREFIX_FALLBACK) -> runCatching {
                val body = envelope.removePrefix(PREFIX_FALLBACK)
                String(decodeBase64(body), Charsets.UTF_8)
            }.getOrNull()

            else -> null
        }
    }

    private fun getExistingSecretKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encodeBase64(bytes: ByteArray): String =
        runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }
            .getOrElse { java.util.Base64.getEncoder().encodeToString(bytes) }

    private fun decodeBase64(encoded: String): ByteArray =
        runCatching { Base64.decode(encoded, Base64.NO_WRAP) }
            .getOrElse { java.util.Base64.getDecoder().decode(encoded) }
}

/**
 * Pure deterministic Valet Mode security engine for credential setup, verification,
 * progressive temporary lockout, owner recovery, and audit history.
 */
object ValetSecurityEngine {

    fun sealCredentialForMode(rawCredential: String, mode: ValetAuthMode): String {
        if (mode == ValetAuthMode.DISABLED) return ""
        val normalized = ValetCredentialHasher.normalizeCredential(rawCredential, mode)
        if (!ValetCredentialHasher.isValidCredentialFormat(normalized, mode)) return ""
        val payload = ValetCredentialHasher.createVerifierPayload(normalized, mode)
        return ValetKeystoreCipher.seal(payload)
    }

    fun sealRecoveryCode(rawRecoveryCode: String): Pair<String, String> {
        val normalized = ValetCredentialHasher.normalizeRecoveryCode(rawRecoveryCode)
        val salt = ValetCredentialHasher.generateSaltHex(16)
        val hash = ValetCredentialHasher.hashCredential(normalized, salt)
        return salt to hash
    }

    fun computeLockoutDurationSeconds(
        lockoutCountAfterTrigger: Int,
        lockoutConfig: ValetLockoutConfig
    ): Long {
        val normalized = lockoutConfig.normalized()
        if (!normalized.enabled) return 0L
        val shift = (lockoutCountAfterTrigger - 1).coerceIn(0, 8)
        val multiplier = 1L shl shift
        return min(
            normalized.baseLockoutSeconds.toLong() * multiplier,
            normalized.maxLockoutSeconds.toLong()
        )
    }

    fun verifyCredential(config: ValetModeConfig, rawInput: String): Boolean {
        if (config.authMode == ValetAuthMode.DISABLED) return true
        if (config.credentialEnvelope.isNotBlank()) {
            val payload = ValetKeystoreCipher.unseal(config.credentialEnvelope) ?: return false
            return ValetCredentialHasher.verifyVerifierPayload(payload, rawInput, config.authMode)
        }
        // Legacy 4-digit PIN compatibility
        if (config.pinHashHex.isNotBlank() && config.pinSaltHex.isNotBlank()) {
            return ValetPinHasher.verify(rawInput, config.pinHashHex, config.pinSaltHex)
        }
        return false
    }

    fun verifyRecoveryCode(config: ValetModeConfig, rawRecoveryCode: String): Boolean {
        if (config.recoveryHashHex.isBlank() || config.recoverySaltHex.isBlank()) return false
        val normalized = ValetCredentialHasher.normalizeRecoveryCode(rawRecoveryCode)
        if (!ValetCredentialHasher.isValidRecoveryCodeFormat(normalized)) return false
        return ValetCredentialHasher.verifyHash(
            normalizedCredential = normalized,
            saltHex = config.recoverySaltHex,
            expectedHashHex = config.recoveryHashHex
        )
    }

    fun verifyAndRecordExitAttempt(
        config: ValetModeConfig,
        rawInput: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ValetVerificationResult {
        val normalizedLockout = config.lockoutConfig.normalized()

        if (config.authMode == ValetAuthMode.DISABLED) {
            val nextConfig = recordHistory(
                config = config.copy(
                    isEnabled = false,
                    lockoutState = ValetLockoutState()
                ),
                outcome = ValetAttemptOutcome.DISABLED_EXIT,
                nowEpochMs = nowEpochMs,
                lockoutActive = false
            )
            return ValetVerificationResult.Success(nextConfig, ValetAttemptOutcome.DISABLED_EXIT)
        }

        if (normalizedLockout.enabled && config.lockoutState.isLockedOut(nowEpochMs)) {
            val remaining = config.lockoutState.remainingSeconds(nowEpochMs)
            val nextConfig = recordHistory(
                config = config,
                outcome = ValetAttemptOutcome.LOCKED_OUT,
                nowEpochMs = nowEpochMs,
                lockoutActive = true
            )
            return ValetVerificationResult.LockedOut(nextConfig, remaining)
        }

        val matches = verifyCredential(config, rawInput)
        if (matches) {
            val nextConfig = recordHistory(
                config = config.copy(
                    isEnabled = false,
                    lockoutState = ValetLockoutState()
                ),
                outcome = ValetAttemptOutcome.SUCCESS,
                nowEpochMs = nowEpochMs,
                lockoutActive = false
            )
            return ValetVerificationResult.Success(nextConfig, ValetAttemptOutcome.SUCCESS)
        }

        val newConsecutive = config.lockoutState.consecutiveFailures + 1
        var triggeredSeconds = 0L
        val nextLockoutState = if (
            normalizedLockout.enabled &&
            newConsecutive >= normalizedLockout.maxAttemptsBeforeLockout
        ) {
            val nextTier = config.lockoutState.lockoutCount + 1
            triggeredSeconds = computeLockoutDurationSeconds(nextTier, normalizedLockout)
            ValetLockoutState(
                consecutiveFailures = 0,
                lockoutUntilEpochMs = nowEpochMs + triggeredSeconds * 1000L,
                lockoutCount = nextTier
            )
        } else {
            config.lockoutState.copy(consecutiveFailures = newConsecutive)
        }

        val remainingBeforeLockout = if (triggeredSeconds > 0L || !normalizedLockout.enabled) {
            0
        } else {
            (normalizedLockout.maxAttemptsBeforeLockout - newConsecutive).coerceAtLeast(0)
        }

        val nextConfig = recordHistory(
            config = config.copy(lockoutState = nextLockoutState),
            outcome = ValetAttemptOutcome.FAILURE,
            nowEpochMs = nowEpochMs,
            lockoutActive = triggeredSeconds > 0L
        )
        return ValetVerificationResult.Failure(
            updatedConfig = nextConfig,
            remainingAttemptsBeforeLockout = remainingBeforeLockout,
            lockoutTriggeredSeconds = triggeredSeconds
        )
    }

    /**
     * Owner recovery key always bypasses temporary lockout so the legitimate owner
     * is never permanently locked out. Never logs or stores the entered recovery key.
     */
    fun verifyRecoveryAndRecord(
        config: ValetModeConfig,
        rawRecoveryCode: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ValetVerificationResult {
        val valid = verifyRecoveryCode(config, rawRecoveryCode)
        return if (valid) {
            val nextConfig = recordHistory(
                config = config.copy(
                    isEnabled = false,
                    lockoutState = ValetLockoutState()
                ),
                outcome = ValetAttemptOutcome.RECOVERY_SUCCESS,
                nowEpochMs = nowEpochMs,
                lockoutActive = false
            )
            ValetVerificationResult.Success(nextConfig, ValetAttemptOutcome.RECOVERY_SUCCESS)
        } else {
            val nextConfig = recordHistory(
                config = config,
                outcome = ValetAttemptOutcome.RECOVERY_FAILURE,
                nowEpochMs = nowEpochMs,
                lockoutActive = config.lockoutState.isLockedOut(nowEpochMs)
            )
            ValetVerificationResult.Failure(
                updatedConfig = nextConfig,
                remainingAttemptsBeforeLockout = 0,
                lockoutTriggeredSeconds = 0L
            )
        }
    }

    fun clearHistoryAuthenticated(
        config: ValetModeConfig,
        rawCredential: String
    ): ValetModeConfig? {
        if (!verifyCredential(config, rawCredential)) return null
        return config.copy(securityHistory = ValetSecurityHistoryState())
    }

    fun formatCountdown(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val mins = safe / 60L
        val secs = safe % 60L
        return if (mins > 0L) "%d:%02d".format(mins, secs) else "${secs}s"
    }

    private fun recordHistory(
        config: ValetModeConfig,
        outcome: ValetAttemptOutcome,
        nowEpochMs: Long,
        lockoutActive: Boolean
    ): ValetModeConfig {
        val h = config.securityHistory
        val totalAfter = h.totalAttempts + 1
        val failedAfter = h.failedAttempts + if (outcome.isFailure) 1 else 0
        val successAfter = h.successfulExits + if (outcome.isSuccess) 1 else 0
        val entry = ValetSecurityAttemptEntry(
            attemptNumber = h.nextAttemptNumber,
            timestampEpochMs = nowEpochMs,
            outcome = outcome,
            totalAttemptsAfter = totalAfter,
            failedAttemptsAfter = failedAfter,
            lockoutActive = lockoutActive,
            authModeKey = config.authMode.key
        )
        val updatedEntries = (listOf(entry) + h.entries).take(ValetSecurityHistoryState.MAX_ENTRIES)
        return config.copy(
            securityHistory = ValetSecurityHistoryState(
                totalAttempts = totalAfter,
                failedAttempts = failedAfter,
                successfulExits = successAfter,
                nextAttemptNumber = h.nextAttemptNumber + 1,
                entries = updatedEntries
            )
        )
    }
}

/**
 * JSON codec helpers for Valet security policy, lockout state, and attempt history.
 */
object ValetSecurityStorageCodec {

    fun encodeLockoutConfig(cfg: ValetLockoutConfig): JSONObject = JSONObject().apply {
        val n = cfg.normalized()
        put("enabled", n.enabled)
        put("maxAttempts", n.maxAttemptsBeforeLockout)
        put("baseSec", n.baseLockoutSeconds)
        put("maxSec", n.maxLockoutSeconds)
    }

    fun decodeLockoutConfig(obj: JSONObject?): ValetLockoutConfig {
        if (obj == null) return ValetLockoutConfig()
        return ValetLockoutConfig(
            enabled = obj.optBoolean("enabled", true),
            maxAttemptsBeforeLockout = obj.optInt("maxAttempts", 3),
            baseLockoutSeconds = obj.optInt("baseSec", 30),
            maxLockoutSeconds = obj.optInt("maxSec", 600)
        ).normalized()
    }

    fun encodeLockoutState(state: ValetLockoutState): JSONObject = JSONObject().apply {
        put("consec", state.consecutiveFailures)
        put("until", state.lockoutUntilEpochMs)
        put("count", state.lockoutCount)
    }

    fun decodeLockoutState(obj: JSONObject?): ValetLockoutState {
        if (obj == null) return ValetLockoutState()
        return ValetLockoutState(
            consecutiveFailures = obj.optInt("consec", 0).coerceAtLeast(0),
            lockoutUntilEpochMs = obj.optLong("until", 0L).coerceAtLeast(0L),
            lockoutCount = obj.optInt("count", 0).coerceAtLeast(0)
        )
    }

    fun encodeHistory(history: ValetSecurityHistoryState): JSONObject = JSONObject().apply {
        put("total", history.totalAttempts)
        put("failed", history.failedAttempts)
        put("success", history.successfulExits)
        put("nextNo", history.nextAttemptNumber)
        val arr = JSONArray()
        history.entries.take(ValetSecurityHistoryState.MAX_ENTRIES).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("no", entry.attemptNumber)
                    put("ts", entry.timestampEpochMs)
                    put("out", entry.outcome.key)
                    put("tot", entry.totalAttemptsAfter)
                    put("fail", entry.failedAttemptsAfter)
                    put("lock", entry.lockoutActive)
                    put("mode", entry.authModeKey)
                }
            )
        }
        put("entries", arr)
    }

    fun decodeHistory(obj: JSONObject?): ValetSecurityHistoryState {
        if (obj == null) return ValetSecurityHistoryState()
        val entries = mutableListOf<ValetSecurityAttemptEntry>()
        val arr = obj.optJSONArray("entries")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                entries.add(
                    ValetSecurityAttemptEntry(
                        attemptNumber = item.optInt("no", i + 1),
                        timestampEpochMs = item.optLong("ts", 0L),
                        outcome = ValetAttemptOutcome.fromKey(item.optString("out")),
                        totalAttemptsAfter = item.optInt("tot", 0),
                        failedAttemptsAfter = item.optInt("fail", 0),
                        lockoutActive = item.optBoolean("lock", false),
                        authModeKey = item.optString("mode", ValetAuthMode.PIN_6.key)
                    )
                )
            }
        }
        return ValetSecurityHistoryState(
            totalAttempts = obj.optInt("total", 0).coerceAtLeast(0),
            failedAttempts = obj.optInt("failed", 0).coerceAtLeast(0),
            successfulExits = obj.optInt("success", 0).coerceAtLeast(0),
            nextAttemptNumber = obj.optInt("nextNo", entries.size + 1).coerceAtLeast(1),
            entries = entries
        )
    }
}
