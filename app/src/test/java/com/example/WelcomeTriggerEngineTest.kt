package com.example

import com.example.data.LauncherPreferences
import com.example.data.WelcomeTriggerReason
import com.example.data.WelcomeVideoSource
import com.example.startup.AwakeCheckpoint
import com.example.startup.BootSnapshot
import com.example.startup.SystemClockProvider
import com.example.startup.WelcomeTriggerDecision
import com.example.startup.WelcomeTriggerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

private class FakeClockProvider(
    var elapsedMs: Long = 10_000L,
    var uptimeMs: Long = 10_000L,
    var wallMs: Long = 1_700_000_000_000L,
    var bootCount: Int = 5,
    var bootEpochMs: Long = 1_699_999_990_000L
) : SystemClockProvider {
    override fun elapsedRealtimeMs(): Long = elapsedMs
    override fun uptimeMillis(): Long = uptimeMs
    override fun currentTimeMillis(): Long = wallMs
    override fun readBootSnapshot(): BootSnapshot = BootSnapshot(bootCount, bootEpochMs)
}

class WelcomeTriggerEngineTest {

    @Test
    fun coldBootPlaysOnce_andReturningFromMapsOrRadioDoesNotReplay() {
        val clock = FakeClockProvider(bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val initialPrefs = LauncherPreferences(
            welcomeVideoEnabled = true,
            videoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
            lastConsumedBootCount = 11
        )

        // First launch after cold boot -> MUST play
        val bootDecision = engine.evaluateOnForeground(initialPrefs, hasDirectBootFlag = true)
        assertEquals(WelcomeTriggerDecision.Play(WelcomeTriggerReason.COLD_BOOT), bootDecision)

        // Mark consumed (as ViewModel does on playback start)
        val snapshot = engine.consumeAndSnapshotBoot()
        val consumedPrefs = initialPrefs.copy(
            lastConsumedBootCount = snapshot.bootCount,
            lastConsumedBootEpochMs = snapshot.bootEpochMs,
            pendingBootTrigger = false,
            pendingWakeTimestampMs = 0L
        )

        // User opens Maps, Radio, Settings, then presses Home -> MUST NOT replay
        clock.elapsedMs += 120_000L
        clock.uptimeMs += 120_000L
        clock.wallMs += 120_000L
        val returnFromMaps = engine.evaluateOnForeground(consumedPrefs, hasDirectBootFlag = false)
        assertEquals(WelcomeTriggerDecision.Skip, returnFromMaps)
    }

    @Test
    fun freshProcessLaunch_sameBootCount_runsStartupSequenceOnceThenSkipsReturns() {
        val clock = FakeClockProvider(elapsedMs = 90_000L, uptimeMs = 90_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val alreadyConsumedBootPrefs = LauncherPreferences(
            welcomeVideoEnabled = true,
            lastConsumedBootCount = 12,
            lastConsumedBootEpochMs = clock.bootEpochMs
        )

        // Fresh process start (e.g. fresh app open / post-update / head-unit fast-start) -> MUST play
        assertEquals(
            WelcomeTriggerDecision.Play(WelcomeTriggerReason.COLD_BOOT),
            engine.evaluateOnForeground(alreadyConsumedBootPrefs, hasDirectBootFlag = false)
        )
        engine.consumeAndSnapshotBoot()

        // Subsequent in-process foreground return -> MUST skip
        clock.elapsedMs += 30_000L
        clock.uptimeMs += 30_000L
        assertEquals(
            WelcomeTriggerDecision.Skip,
            engine.evaluateOnForeground(alreadyConsumedBootPrefs, hasDirectBootFlag = false)
        )
    }

    @Test
    fun headUnitSleepToRam_detectsDeepSleepEvenWithoutBootCountOrScreenOffBroadcast() {
        val clock = FakeClockProvider(elapsedMs = 50_000L, uptimeMs = 50_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val prefs = LauncherPreferences(
            playOnWakeEnabled = true,
            minSleepSecondsForWake = 30,
            lastConsumedBootCount = 12
        )

        // Initial process already completed startup
        engine.consumeAndSnapshotBoot()
        val checkpointBeforeSleep = AwakeCheckpoint(elapsedRealtimeMs = 50_000L, uptimeMs = 50_000L)

        // Head unit sleeps in RAM for 5 minutes: elapsedRealtime advances 300s, uptime pauses (only +2s)
        clock.elapsedMs += 300_000L
        clock.uptimeMs += 2_000L
        clock.wallMs += 300_000L

        assertEquals(
            WelcomeTriggerDecision.Play(WelcomeTriggerReason.ACC_WAKE),
            engine.evaluateOnForeground(
                prefs = prefs,
                hasDirectBootFlag = false,
                lastAwakeCheckpoint = checkpointBeforeSleep
            )
        )
    }

    @Test
    fun persistedScreenOff_survivesProcessKillAndTriggersAccWake() {
        val clock = FakeClockProvider(elapsedMs = 200_000L, uptimeMs = 200_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val prefs = LauncherPreferences(
            playOnWakeEnabled = true,
            minSleepSecondsForWake = 30,
            lastConsumedBootCount = 12
        )

        // Screen turned off 60s ago in previous process before MCU killed app
        val decision = engine.evaluateOnForeground(
            prefs = prefs,
            hasDirectBootFlag = false,
            persistedScreenOffElapsedMs = 140_000L,
            lastExternalAppLaunchElapsedMs = 130_000L
        )
        assertEquals(WelcomeTriggerDecision.Play(WelcomeTriggerReason.ACC_WAKE), decision)
    }

    @Test
    fun returningFromExternalAppAfterLowMemoryKill_sameAwakeSession_doesNotReplay() {
        val clock = FakeClockProvider(elapsedMs = 200_000L, uptimeMs = 200_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val prefs = LauncherPreferences(
            playOnWakeEnabled = true,
            minSleepSecondsForWake = 30,
            lastConsumedBootCount = 12
        )

        // User launched Maps at 120s and returned at 200s with zero deep sleep (car stayed ON)
        val decision = engine.evaluateOnForeground(
            prefs = prefs,
            hasDirectBootFlag = false,
            lastAwakeCheckpoint = AwakeCheckpoint(elapsedRealtimeMs = 120_000L, uptimeMs = 120_000L),
            lastExternalAppLaunchElapsedMs = 120_000L
        )
        assertEquals(WelcomeTriggerDecision.Skip, decision)
    }

    @Test
    fun shortScreenOff_belowThreshold_doesNotTriggerAccWake() {
        val clock = FakeClockProvider(elapsedMs = 50_000L, uptimeMs = 50_000L, wallMs = 1_700_000_050_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val prefs = LauncherPreferences(
            welcomeVideoEnabled = true,
            playOnWakeEnabled = true,
            minSleepSecondsForWake = 30,
            lastConsumedBootCount = 12
        )

        engine.consumeAndSnapshotBoot()
        engine.onScreenOff()
        // Only 10 seconds elapsed (< 30s threshold)
        clock.elapsedMs += 10_000L
        clock.uptimeMs += 10_000L
        clock.wallMs += 10_000L

        val wakeArmed = engine.onScreenOn(prefs)
        assertNull(wakeArmed)
        assertEquals(WelcomeTriggerDecision.Skip, engine.evaluateOnForeground(prefs, false))
    }

    @Test
    fun genuineAccSleep_meetsThreshold_playsOnceThenSkipsAppReturns() {
        val clock = FakeClockProvider(elapsedMs = 50_000L, uptimeMs = 50_000L, wallMs = 1_700_000_050_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock)
        val prefs = LauncherPreferences(
            welcomeVideoEnabled = true,
            playOnWakeEnabled = true,
            minSleepSecondsForWake = 30,
            lastConsumedBootCount = 12
        )

        engine.consumeAndSnapshotBoot()
        // Car ACC off -> screen turns off for 45 seconds
        engine.onScreenOff()
        clock.elapsedMs += 45_000L
        clock.uptimeMs += 45_000L
        clock.wallMs += 45_000L

        val wakeArmedAt = engine.onScreenOn(prefs)
        assertNotNull(wakeArmedAt)

        val decision = engine.evaluateOnForeground(prefs, hasDirectBootFlag = false)
        assertEquals(WelcomeTriggerDecision.Play(WelcomeTriggerReason.ACC_WAKE), decision)

        // Consume and return from Radio -> MUST skip
        engine.consumeAndSnapshotBoot()
        assertEquals(WelcomeTriggerDecision.Skip, engine.evaluateOnForeground(prefs, false))
    }

    @Test
    fun stalePendingWake_expiresAfterTtl() {
        val clock = FakeClockProvider(elapsedMs = 50_000L, uptimeMs = 50_000L, wallMs = 1_700_000_300_000L, bootCount = 12)
        val engine = WelcomeTriggerEngine(clock, pendingWakeTtlMs = 120_000L)
        engine.consumeAndSnapshotBoot()
        val prefs = LauncherPreferences(
            welcomeVideoEnabled = true,
            playOnWakeEnabled = true,
            lastConsumedBootCount = 12,
            pendingWakeTimestampMs = clock.wallMs - 180_000L // 3 minutes old > 2 min TTL
        )

        assertEquals(WelcomeTriggerDecision.Skip, engine.evaluateOnForeground(prefs, false))
    }

    @Test
    fun disabledWelcomeVideo_stillRunsStartupSequenceSoWelcomeAndSafetyStagesRun() {
        val clock = FakeClockProvider(bootCount = 20)
        val engine = WelcomeTriggerEngine(clock)
        val disabledVideoPrefs = LauncherPreferences(
            welcomeVideoEnabled = false,
            videoSource = WelcomeVideoSource.NONE,
            welcomeAnnouncementEnabled = true,
            safetyReminderEnabled = true,
            lastConsumedBootCount = 19
        )

        // Stage 1 (Hyundai Welcome + voice) and Stage 3 (Safety + voice) must NOT be skipped
        // just because Stage 2 video is disabled or cleared.
        assertEquals(
            WelcomeTriggerDecision.Play(WelcomeTriggerReason.COLD_BOOT),
            engine.evaluateOnForeground(disabledVideoPrefs, hasDirectBootFlag = true)
        )
    }

    @Test
    fun bootEpochFallback_detectsColdBootWhenHeadUnitLacksBootCount() {
        val clock = FakeClockProvider(
            bootCount = -1,
            bootEpochMs = 1_700_000_500_000L
        )
        val engine = WelcomeTriggerEngine(clock)
        val oldEpochPrefs = LauncherPreferences(
            welcomeVideoEnabled = true,
            lastConsumedBootCount = -1,
            lastConsumedBootEpochMs = 1_700_000_000_000L
        )

        assertEquals(
            WelcomeTriggerDecision.Play(WelcomeTriggerReason.COLD_BOOT),
            engine.evaluateOnForeground(oldEpochPrefs, hasDirectBootFlag = false)
        )

        engine.consumeAndSnapshotBoot()
        val consumed = oldEpochPrefs.copy(lastConsumedBootEpochMs = clock.bootEpochMs)
        // Small NTP clock drift (15s < 60s tolerance) does NOT trigger a false boot replay
        clock.bootEpochMs += 15_000L
        assertEquals(WelcomeTriggerDecision.Skip, engine.evaluateOnForeground(consumed, false))
    }
}
