package com.example

import com.example.menu.ValetAttemptOutcome
import com.example.menu.ValetAuthMode
import com.example.menu.ValetCredentialHasher
import com.example.menu.ValetLockoutConfig
import com.example.menu.ValetModeConfig
import com.example.menu.ValetPinHasher
import com.example.menu.ValetSecurityEngine
import com.example.menu.ValetVerificationResult
import com.example.menu.VehicleMenuStorageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ValetModeSecurityTest {

    @Test
    fun credentialValidationSupportsAllFourModes() {
        assertTrue(ValetCredentialHasher.isValidCredentialFormat("", ValetAuthMode.DISABLED))

        assertTrue(ValetCredentialHasher.isValidCredentialFormat("482913", ValetAuthMode.PIN_6))
        assertFalse(ValetCredentialHasher.isValidCredentialFormat("48291", ValetAuthMode.PIN_6))
        assertFalse(ValetCredentialHasher.isValidCredentialFormat("4829137", ValetAuthMode.PIN_6))

        assertTrue(ValetCredentialHasher.isValidCredentialFormat("12345678901234", ValetAuthMode.PIN_14))
        assertFalse(ValetCredentialHasher.isValidCredentialFormat("1234567890123", ValetAuthMode.PIN_14))

        assertTrue(ValetCredentialHasher.isValidCredentialFormat("+91 98765-43210", ValetAuthMode.OWNER_PHONE))
        assertEquals("919876543210", ValetCredentialHasher.normalizeCredential("+91 98765-43210", ValetAuthMode.OWNER_PHONE))
        assertFalse(ValetCredentialHasher.isValidCredentialFormat("12345", ValetAuthMode.OWNER_PHONE))
    }

    @Test
    fun disabledModeExitsWithoutVerificationAndLogsHistory() {
        val config = ValetModeConfig(
            isEnabled = true,
            authMode = ValetAuthMode.DISABLED
        )
        val result = ValetSecurityEngine.verifyAndRecordExitAttempt(config, "", nowEpochMs = 1_000L)
        assertTrue(result is ValetVerificationResult.Success)
        val success = result as ValetVerificationResult.Success
        assertFalse(success.updatedConfig.isEnabled)
        assertEquals(ValetAttemptOutcome.DISABLED_EXIT, success.outcome)
        assertEquals(1, success.updatedConfig.securityHistory.totalAttempts)
        assertEquals(1, success.updatedConfig.securityHistory.successfulExits)
        assertEquals(0, success.updatedConfig.securityHistory.failedAttempts)
    }

    @Test
    fun pin6AndPin14AndOwnerPhoneVerifyWithoutStoringPlaintext() {
        val testCases = listOf(
            ValetAuthMode.PIN_6 to "749205",
            ValetAuthMode.PIN_14 to "90817263544321",
            ValetAuthMode.OWNER_PHONE to "9876543210"
        )

        testCases.forEach { (mode, secret) ->
            val envelope = ValetSecurityEngine.sealCredentialForMode(secret, mode)
            assertTrue("Envelope must be non-blank for $mode", envelope.isNotBlank())
            assertFalse("Envelope must never contain plaintext secret for $mode", envelope.contains(secret))

            val recoveryCode = ValetCredentialHasher.generateRecoveryCode()
            val (recSalt, recHash) = ValetSecurityEngine.sealRecoveryCode(recoveryCode)

            val config = ValetModeConfig(
                isEnabled = true,
                authMode = mode,
                credentialEnvelope = envelope,
                recoverySaltHex = recSalt,
                recoveryHashHex = recHash
            )

            // Serialized config must not leak passkey or recovery key
            val json = VehicleMenuStorageCodec.encodeValetConfig(config)
            assertFalse("Serialized JSON leaked secret for $mode", json.contains(secret))
            assertFalse("Serialized JSON leaked recovery code for $mode", json.contains(recoveryCode))

            // Wrong credential fails
            val fail = ValetSecurityEngine.verifyAndRecordExitAttempt(config, "000000", nowEpochMs = 2_000L)
            assertTrue(fail is ValetVerificationResult.Failure)
            val afterFailJson = VehicleMenuStorageCodec.encodeValetConfig((fail as ValetVerificationResult.Failure).updatedConfig)
            assertFalse(afterFailJson.contains("000000"))

            // Correct credential succeeds
            val ok = ValetSecurityEngine.verifyAndRecordExitAttempt(fail.updatedConfig, secret, nowEpochMs = 3_000L)
            assertTrue("Expected success for $mode", ok is ValetVerificationResult.Success)
            val okCfg = (ok as ValetVerificationResult.Success).updatedConfig
            assertFalse(okCfg.isEnabled)
            assertEquals(2, okCfg.securityHistory.totalAttempts)
            assertEquals(1, okCfg.securityHistory.failedAttempts)
            assertEquals(1, okCfg.securityHistory.successfulExits)
            assertEquals(2, okCfg.securityHistory.entries.first().attemptNumber)
            assertEquals(1, okCfg.securityHistory.entries.last().attemptNumber)
        }
    }

    @Test
    fun ownerPhoneMatchesNormalizedFormatting() {
        val rawPhone = "+91 98765-43210"
        val envelope = ValetSecurityEngine.sealCredentialForMode(rawPhone, ValetAuthMode.OWNER_PHONE)
        val config = ValetModeConfig(
            isEnabled = true,
            authMode = ValetAuthMode.OWNER_PHONE,
            credentialEnvelope = envelope
        )
        assertTrue(ValetSecurityEngine.verifyCredential(config, "919876543210"))
        assertTrue(ValetSecurityEngine.verifyCredential(config, "+91-98765 43210"))
        assertFalse(ValetSecurityEngine.verifyCredential(config, "919876543211"))
    }

    @Test
    fun progressiveTemporaryLockoutPersistsAcrossRestartRoundTrip() {
        val pin = "615243"
        val envelope = ValetSecurityEngine.sealCredentialForMode(pin, ValetAuthMode.PIN_6)
        val lockoutCfg = ValetLockoutConfig(
            enabled = true,
            maxAttemptsBeforeLockout = 3,
            baseLockoutSeconds = 30,
            maxLockoutSeconds = 120
        )
        var config = ValetModeConfig(
            isEnabled = true,
            authMode = ValetAuthMode.PIN_6,
            credentialEnvelope = envelope,
            lockoutConfig = lockoutCfg
        )

        val t0 = 100_000L
        val r1 = ValetSecurityEngine.verifyAndRecordExitAttempt(config, "111111", t0) as ValetVerificationResult.Failure
        assertEquals(2, r1.remainingAttemptsBeforeLockout)
        assertEquals(0L, r1.lockoutTriggeredSeconds)

        val r2 = ValetSecurityEngine.verifyAndRecordExitAttempt(r1.updatedConfig, "222222", t0 + 1_000L) as ValetVerificationResult.Failure
        assertEquals(1, r2.remainingAttemptsBeforeLockout)
        assertEquals(0L, r2.lockoutTriggeredSeconds)

        // 3rd failure triggers initial 30s lockout
        val r3 = ValetSecurityEngine.verifyAndRecordExitAttempt(r2.updatedConfig, "333333", t0 + 2_000L) as ValetVerificationResult.Failure
        assertEquals(30L, r3.lockoutTriggeredSeconds)
        assertTrue(r3.updatedConfig.lockoutState.isLockedOut(t0 + 5_000L))

        // Simulate app restart via JSON codec round-trip
        val persistedJson = VehicleMenuStorageCodec.encodeValetConfig(r3.updatedConfig)
        val restored = VehicleMenuStorageCodec.decodeValetConfig(persistedJson)
        assertTrue(restored.isEnabled)
        assertTrue(restored.lockoutState.isLockedOut(t0 + 10_000L))
        assertEquals(3, restored.securityHistory.failedAttempts)

        // Correct PIN is blocked while lockout is active
        val blocked = ValetSecurityEngine.verifyAndRecordExitAttempt(restored, pin, t0 + 10_000L)
        assertTrue(blocked is ValetVerificationResult.LockedOut)
        assertEquals(ValetAttemptOutcome.LOCKED_OUT, (blocked as ValetVerificationResult.LockedOut).updatedConfig.securityHistory.entries.first().outcome)

        // After first lockout expires, 3 more failures escalate cooldown to 60s
        val afterFirst = t0 + 35_000L
        var c = blocked.updatedConfig
        repeat(3) { idx ->
            val res = ValetSecurityEngine.verifyAndRecordExitAttempt(c, "999999", afterFirst + idx * 1_000L) as ValetVerificationResult.Failure
            c = res.updatedConfig
            if (idx == 2) {
                assertEquals(60L, res.lockoutTriggeredSeconds)
            }
        }
        assertEquals(2, c.lockoutState.lockoutCount)
        assertEquals(120L, ValetSecurityEngine.computeLockoutDurationSeconds(3, lockoutCfg))
        assertEquals(120L, ValetSecurityEngine.computeLockoutDurationSeconds(10, lockoutCfg))
    }

    @Test
    fun ownerRecoveryKeyBypassesLockoutAndResetsStateWithoutLeakingCode() {
        val pin = "135790"
        val recoveryCode = "84920173"
        val envelope = ValetSecurityEngine.sealCredentialForMode(pin, ValetAuthMode.PIN_6)
        val (recSalt, recHash) = ValetSecurityEngine.sealRecoveryCode(recoveryCode)
        val lockedConfig = ValetModeConfig(
            isEnabled = true,
            authMode = ValetAuthMode.PIN_6,
            credentialEnvelope = envelope,
            recoverySaltHex = recSalt,
            recoveryHashHex = recHash,
            lockoutState = com.example.menu.ValetLockoutState(
                consecutiveFailures = 0,
                lockoutUntilEpochMs = 500_000L,
                lockoutCount = 2
            )
        )

        // Wrong recovery key stays locked
        val bad = ValetSecurityEngine.verifyRecoveryAndRecord(lockedConfig, "00000000", 200_000L)
        assertTrue(bad is ValetVerificationResult.Failure)
        assertTrue((bad as ValetVerificationResult.Failure).updatedConfig.isEnabled)

        // Valid recovery key bypasses lockout and exits cleanly
        val ok = ValetSecurityEngine.verifyRecoveryAndRecord(bad.updatedConfig, recoveryCode, 201_000L)
        assertTrue(ok is ValetVerificationResult.Success)
        val next = (ok as ValetVerificationResult.Success).updatedConfig
        assertFalse(next.isEnabled)
        assertEquals(0, next.lockoutState.lockoutCount)
        assertEquals(0L, next.lockoutState.lockoutUntilEpochMs)
        assertEquals(ValetAttemptOutcome.RECOVERY_SUCCESS, next.securityHistory.entries.first().outcome)

        val serialized = VehicleMenuStorageCodec.encodeValetConfig(next)
        assertFalse(serialized.contains(recoveryCode))
        assertFalse(serialized.contains(pin))
    }

    @Test
    fun clearingHistoryRequiresOwnerAuthentication() {
        val pin = "246810"
        val envelope = ValetSecurityEngine.sealCredentialForMode(pin, ValetAuthMode.PIN_6)
        val initial = ValetModeConfig(
            isEnabled = true,
            authMode = ValetAuthMode.PIN_6,
            credentialEnvelope = envelope
        )
        val afterAttempt = (ValetSecurityEngine.verifyAndRecordExitAttempt(initial, "111111", 5_000L) as ValetVerificationResult.Failure).updatedConfig
        assertEquals(1, afterAttempt.securityHistory.totalAttempts)

        // Wrong credential rejected
        assertNull(ValetSecurityEngine.clearHistoryAuthenticated(afterAttempt, "000000"))

        // Correct credential clears history
        val cleared = ValetSecurityEngine.clearHistoryAuthenticated(afterAttempt, pin)
        assertNotNull(cleared)
        assertEquals(0, cleared!!.securityHistory.totalAttempts)
        assertEquals(0, cleared.securityHistory.failedAttempts)
        assertTrue(cleared.securityHistory.entries.isEmpty())
    }

    @Test
    fun legacyFourDigitPinStillVerifiesAndMalformedJsonFallsBackSafely() {
        val salt = ValetPinHasher.generateSaltHex()
        val hash = ValetPinHasher.hashPin("2580", salt)
        val legacy = ValetModeConfig(isEnabled = true, pinHashHex = hash, pinSaltHex = salt)
        assertTrue(ValetSecurityEngine.verifyCredential(legacy, "2580"))
        assertFalse(ValetSecurityEngine.verifyCredential(legacy, "9999"))

        val fallback = VehicleMenuStorageCodec.decodeValetConfig("{not-valid-json")
        assertFalse(fallback.isEnabled)
    }
}
