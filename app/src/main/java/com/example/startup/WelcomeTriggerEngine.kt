package com.example.startup

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.example.data.LauncherPreferences
import com.example.data.WelcomeTriggerReason
import kotlin.math.abs

data class BootSnapshot(
    val bootCount: Int,
    val bootEpochMs: Long
)

data class AwakeCheckpoint(
    val elapsedRealtimeMs: Long = 0L,
    val uptimeMs: Long = 0L
)

interface SystemClockProvider {
    fun elapsedRealtimeMs(): Long
    fun uptimeMillis(): Long
    fun currentTimeMillis(): Long
    fun readBootSnapshot(): BootSnapshot
}

class AndroidSystemClockProvider(private val context: Context) : SystemClockProvider {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun uptimeMillis(): Long = SystemClock.uptimeMillis()

    override fun currentTimeMillis(): Long = System.currentTimeMillis()

    override fun readBootSnapshot(): BootSnapshot {
        val bootCount = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: Throwable) {
            -1
        }
        val bootEpochMs = currentTimeMillis() - elapsedRealtimeMs()
        return BootSnapshot(bootCount = bootCount, bootEpochMs = bootEpochMs)
    }
}

/**
 * Direct-boot safe flag store (device-protected storage on API 24+) so BootCompletedReceiver
 * can record LOCKED_BOOT_COMPLETED before credential-encrypted DataStore is unlocked,
 * and so ACC screen-off / Sleep-to-RAM / external-app-return checkpoints survive process kills
 * on automotive head units.
 */
object DirectBootFlagStore {
    private const val PREFS_NAME = "autodeck_direct_boot_flags"
    private const val KEY_PENDING_BOOT = "pending_cold_boot"
    private const val KEY_BOOT_RECORDED_AT = "boot_recorded_at_ms"
    private const val KEY_SCREEN_OFF_ELAPSED = "screen_off_elapsed_ms"
    private const val KEY_LAST_AWAKE_ELAPSED = "last_awake_elapsed_ms"
    private const val KEY_LAST_AWAKE_UPTIME = "last_awake_uptime_ms"
    private const val KEY_EXTERNAL_APP_LAUNCH_ELAPSED = "external_app_launch_elapsed_ms"

    private fun prefs(context: Context) =
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.createDeviceProtectedStorageContext()
        } else {
            context
        }).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun markBootPending(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit()
            .putBoolean(KEY_PENDING_BOOT, true)
            .putLong(KEY_BOOT_RECORDED_AT, nowMs)
            .apply()
    }

    fun hasPendingBoot(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PENDING_BOOT, false)

    fun clearPendingBoot(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_PENDING_BOOT, false)
            .apply()
    }

    fun recordScreenOff(context: Context, elapsedMs: Long) {
        prefs(context).edit()
            .putLong(KEY_SCREEN_OFF_ELAPSED, elapsedMs)
            .apply()
    }

    fun readScreenOffElapsedMs(context: Context): Long =
        prefs(context).getLong(KEY_SCREEN_OFF_ELAPSED, 0L)

    fun clearScreenOff(context: Context) {
        prefs(context).edit()
            .remove(KEY_SCREEN_OFF_ELAPSED)
            .apply()
    }

    fun recordLastAwakeCheckpoint(context: Context, elapsedMs: Long, uptimeMs: Long) {
        prefs(context).edit()
            .putLong(KEY_LAST_AWAKE_ELAPSED, elapsedMs)
            .putLong(KEY_LAST_AWAKE_UPTIME, uptimeMs)
            .apply()
    }

    fun readLastAwakeCheckpoint(context: Context): AwakeCheckpoint {
        val p = prefs(context)
        return AwakeCheckpoint(
            elapsedRealtimeMs = p.getLong(KEY_LAST_AWAKE_ELAPSED, 0L),
            uptimeMs = p.getLong(KEY_LAST_AWAKE_UPTIME, 0L)
        )
    }

    fun recordExternalAppLaunch(context: Context, elapsedMs: Long) {
        prefs(context).edit()
            .putLong(KEY_EXTERNAL_APP_LAUNCH_ELAPSED, elapsedMs)
            .apply()
    }

    fun readExternalAppLaunchElapsedMs(context: Context): Long =
        prefs(context).getLong(KEY_EXTERNAL_APP_LAUNCH_ELAPSED, 0L)

    fun clearExternalAppLaunch(context: Context) {
        prefs(context).edit()
            .remove(KEY_EXTERNAL_APP_LAUNCH_ELAPSED)
            .apply()
    }
}

sealed interface WelcomeTriggerDecision {
    data class Play(val reason: WelcomeTriggerReason) : WelcomeTriggerDecision
    data object Skip : WelcomeTriggerDecision
}

/**
 * Deterministic startup state machine governing cold-boot, fresh head-unit launch,
 * and ACC Sleep-to-RAM / screen-off wake playback of AutoDeck's 4-stage startup sequence.
 *
 * - Never skips Stage 1 (Hyundai Welcome + voice) or Stage 3 (Safety Reminder + voice)
 *   merely because Stage 2 video is disabled or unavailable.
 * - Detects Sleep-to-RAM / Fast Boot on Android car head units (where BOOT_COUNT does not
 *   increment and BOOT_COMPLETED is not broadcast) using kernel deep-sleep delta
 *   (`deltaElapsedRealtime - deltaUptimeMillis`) and persisted screen-off timestamps.
 * - Runs once on a fresh OS process start (unless returning from an external app launched
 *   during the same continuous awake session) and never replays during ordinary navigation,
 *   screen refreshes, Home presses, or brief screen-off interruptions.
 */
class WelcomeTriggerEngine(
    private val clock: SystemClockProvider,
    private val pendingWakeTtlMs: Long = DEFAULT_PENDING_WAKE_TTL_MS
) {
    @Volatile
    private var lastScreenOffElapsedMs: Long? = null

    @Volatile
    private var inMemoryWakeArmedAtWallMs: Long? = null

    @Volatile
    private var hasEvaluatedColdStartInProcess: Boolean = false

    fun onScreenOff(): Long {
        val nowElapsed = clock.elapsedRealtimeMs()
        lastScreenOffElapsedMs = nowElapsed
        return nowElapsed
    }

    /**
     * Called on ACTION_SCREEN_ON. Arms ACC wake playback ONLY when the screen remained off
     * for at least [LauncherPreferences.minSleepSecondsForWake] seconds.
     *
     * @return wall-clock timestamp if wake was armed, or null if sleep was too brief or disabled.
     */
    fun onScreenOn(
        prefs: LauncherPreferences,
        persistedScreenOffElapsedMs: Long = 0L
    ): Long? {
        val screenOffAt = lastScreenOffElapsedMs
            ?: persistedScreenOffElapsedMs.takeIf { it > 0L }
        lastScreenOffElapsedMs = null

        if (!prefs.playOnWakeEnabled) {
            return null
        }

        if (screenOffAt == null) {
            return null
        }

        val nowElapsed = clock.elapsedRealtimeMs()
        if (nowElapsed < screenOffAt) {
            // Device rebooted since screen-off was recorded.
            return null
        }

        val sleepDurationMs = (nowElapsed - screenOffAt).coerceAtLeast(0L)
        val minRequiredMs = prefs.minSleepSecondsForWake.coerceAtLeast(1) * 1000L
        return if (sleepDurationMs >= minRequiredMs) {
            val nowWall = clock.currentTimeMillis()
            inMemoryWakeArmedAtWallMs = nowWall
            nowWall
        } else {
            null
        }
    }

    /**
     * Evaluates whether the 4-stage startup sequence should run right now when AutoDeck
     * enters the foreground.
     */
    fun evaluateOnForeground(
        prefs: LauncherPreferences,
        hasDirectBootFlag: Boolean,
        persistedScreenOffElapsedMs: Long = 0L,
        lastAwakeCheckpoint: AwakeCheckpoint = AwakeCheckpoint(),
        lastExternalAppLaunchElapsedMs: Long = 0L
    ): WelcomeTriggerDecision {
        val isFreshProcessEvaluation = !hasEvaluatedColdStartInProcess
        hasEvaluatedColdStartInProcess = true

        val bootSnapshot = clock.readBootSnapshot()
        val nowElapsed = clock.elapsedRealtimeMs()
        val nowUptime = clock.uptimeMillis()
        val minRequiredWakeMs = prefs.minSleepSecondsForWake.coerceAtLeast(1) * 1000L

        // 1. Cold boot detection (DirectBoot receiver flag, persisted pending flag, BOOT_COUNT delta,
        // elapsedRealtime reset after reboot, or boot-epoch fallback when BOOT_COUNT is unsupported).
        val isNewBootCount = bootSnapshot.bootCount > 0 &&
            prefs.lastConsumedBootCount != bootSnapshot.bootCount
        val isNewBootEpoch = bootSnapshot.bootCount <= 0 &&
            (prefs.lastConsumedBootEpochMs == 0L ||
                abs(bootSnapshot.bootEpochMs - prefs.lastConsumedBootEpochMs) > BOOT_EPOCH_DRIFT_MS)
        val elapsedClockReset = lastAwakeCheckpoint.elapsedRealtimeMs > 0L &&
            nowElapsed < lastAwakeCheckpoint.elapsedRealtimeMs

        if (hasDirectBootFlag || prefs.pendingBootTrigger || isNewBootCount || isNewBootEpoch || elapsedClockReset) {
            return WelcomeTriggerDecision.Play(WelcomeTriggerReason.COLD_BOOT)
        }

        // Compute kernel deep-sleep duration (elapsedRealtime advances during Sleep-to-RAM while uptime pauses).
        val deepSleepDeltaMs = if (
            lastAwakeCheckpoint.elapsedRealtimeMs > 0L &&
            lastAwakeCheckpoint.uptimeMs > 0L &&
            nowElapsed >= lastAwakeCheckpoint.elapsedRealtimeMs &&
            nowUptime >= lastAwakeCheckpoint.uptimeMs
        ) {
            val deltaElapsed = nowElapsed - lastAwakeCheckpoint.elapsedRealtimeMs
            val deltaUptime = nowUptime - lastAwakeCheckpoint.uptimeMs
            (deltaElapsed - deltaUptime).coerceAtLeast(0L)
        } else {
            0L
        }

        // 2. ACC sleep/wake & head-unit Sleep-to-RAM (Fast Boot) detection.
        if (prefs.playOnWakeEnabled) {
            val nowWall = clock.currentTimeMillis()
            val wakeTimestamp = listOfNotNull(
                inMemoryWakeArmedAtWallMs,
                prefs.pendingWakeTimestampMs.takeIf { it > 0L }
            ).maxOrNull()

            if (wakeTimestamp != null) {
                val ageMs = nowWall - wakeTimestamp
                if (ageMs in 0L..pendingWakeTtlMs) {
                    return WelcomeTriggerDecision.Play(WelcomeTriggerReason.ACC_WAKE)
                } else {
                    // Expired stale wake trigger so it never surprises a driver mid-trip.
                    clearInMemoryWake()
                }
            }

            // Persisted screen-off timestamp survives if head unit kills AutoDeck during ACC sleep.
            if (persistedScreenOffElapsedMs > 0L && nowElapsed >= persistedScreenOffElapsedMs) {
                val screenOffDurationMs = nowElapsed - persistedScreenOffElapsedMs
                if (screenOffDurationMs >= minRequiredWakeMs) {
                    return WelcomeTriggerDecision.Play(WelcomeTriggerReason.ACC_WAKE)
                }
            }

            // Kernel Sleep-to-RAM detection works even when MCU sleeps without sending ACTION_SCREEN_OFF.
            if (deepSleepDeltaMs >= minRequiredWakeMs) {
                return WelcomeTriggerDecision.Play(WelcomeTriggerReason.ACC_WAKE)
            }
        }

        // 3. Fresh OS process launch (fresh app open, post-update launch, or head-unit fast-start
        // where BOOT_COUNT did not change) — run once unless returning from an external app
        // launched during this same continuous awake session.
        if (isFreshProcessEvaluation) {
            val isSameSessionExternalAppReturn =
                lastExternalAppLaunchElapsedMs > 0L &&
                    nowElapsed >= lastExternalAppLaunchElapsedMs &&
                    deepSleepDeltaMs < minRequiredWakeMs
            if (!isSameSessionExternalAppReturn) {
                return WelcomeTriggerDecision.Play(WelcomeTriggerReason.COLD_BOOT)
            }
        }

        // 4. Routine app-return / Home press / in-app navigation / brief screen dim -> do NOT replay.
        return WelcomeTriggerDecision.Skip
    }

    fun consumeAndSnapshotBoot(): BootSnapshot {
        hasEvaluatedColdStartInProcess = true
        clearInMemoryWake()
        lastScreenOffElapsedMs = null
        return clock.readBootSnapshot()
    }

    fun clearInMemoryWake() {
        inMemoryWakeArmedAtWallMs = null
    }

    companion object {
        /** 2-minute TTL for deferred Tier-3 wake triggers so stale wakes never fire mid-trip. */
        const val DEFAULT_PENDING_WAKE_TTL_MS = 120_000L
        /** 60-second tolerance for boot-epoch drift caused by NTP/GPS clock sync. */
        const val BOOT_EPOCH_DRIFT_MS = 60_000L
    }
}
