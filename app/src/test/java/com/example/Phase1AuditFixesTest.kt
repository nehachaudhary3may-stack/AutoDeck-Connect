package com.example

import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.media.MediaSessionBridge
import com.example.reminders.ReminderScheduleStage
import com.example.reminders.SmartReminderEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class Phase1AuditFixesTest {

    @Test
    fun `isGenericPlaceholderTitle filters Android Auto and projection stub labels`() {
        assertTrue(MediaSessionBridge.isGenericPlaceholderTitle("Android Auto Playing"))
        assertTrue(MediaSessionBridge.isGenericPlaceholderTitle("android auto"))
        assertTrue(MediaSessionBridge.isGenericPlaceholderTitle("Apple CarPlay"))
        assertTrue(MediaSessionBridge.isGenericPlaceholderTitle("Bluetooth Audio"))
        assertTrue(MediaSessionBridge.isGenericPlaceholderTitle("Spotify", appLabel = "Spotify"))
        assertTrue(MediaSessionBridge.isGenericPlaceholderTitle("   "))

        assertFalse(MediaSessionBridge.isGenericPlaceholderTitle("Blinding Lights", appLabel = "Spotify"))
        assertFalse(MediaSessionBridge.isGenericPlaceholderTitle("Kesariya", appLabel = "Android Auto"))
    }

    @Test
    fun `scoreControllerCandidate prefers real track metadata over Android Auto stub`() {
        val stubScore = MediaSessionBridge.scoreControllerCandidate(
            isPlaying = true,
            isPausedOrBuffering = false,
            packageName = "com.google.android.projection.gearhead",
            title = "Android Auto Playing",
            artist = "",
            durationMs = 0L,
            hasArtwork = false
        )
        val realMusicScore = MediaSessionBridge.scoreControllerCandidate(
            isPlaying = true,
            isPausedOrBuffering = false,
            packageName = "com.spotify.music",
            title = "Nightcall",
            artist = "Kavinsky",
            durationMs = 258_000L,
            hasArtwork = true
        )
        assertTrue("Expected real music session ($realMusicScore) > stub ($stubScore)", realMusicScore > stubScore)
    }

    @Test
    fun `scoreControllerCandidate still prefers active real track over idle session`() {
        val playingReal = MediaSessionBridge.scoreControllerCandidate(
            isPlaying = true,
            isPausedOrBuffering = false,
            packageName = "com.spotify.music",
            title = "Starboy",
            artist = "The Weeknd",
            durationMs = 230_000L,
            hasArtwork = false
        )
        val pausedReal = MediaSessionBridge.scoreControllerCandidate(
            isPlaying = false,
            isPausedOrBuffering = true,
            packageName = "com.google.android.apps.youtube.music",
            title = "Levitating",
            artist = "Dua Lipa",
            durationMs = 203_000L,
            hasArtwork = true
        )
        assertTrue("Expected playing track ($playingReal) > paused track ($pausedReal)", playingReal > pausedReal)
    }

    @Test
    fun `VehicleDateHelper parses dot-separated and strict 2-digit Indian year formats`() {
        assertEquals(LocalDate.of(2026, 12, 18), VehicleDateHelper.parseLocalDate("18.12.2026"))
        assertEquals(LocalDate.of(2026, 12, 3), VehicleDateHelper.parseLocalDate("3.12.2026"))
        assertEquals(LocalDate.of(2026, 12, 18), VehicleDateHelper.parseLocalDate("18/12/26"))
        assertEquals(LocalDate.of(2026, 12, 18), VehicleDateHelper.parseLocalDate("18-12-26"))
        assertEquals(LocalDate.of(2026, 12, 18), VehicleDateHelper.parseLocalDate("18.12.26"))
        assertEquals(LocalDate.of(2026, 12, 3), VehicleDateHelper.parseLocalDate("3/12/26"))
        // Strict leap year validation remains enforced
        assertEquals(LocalDate.of(2024, 2, 29), VehicleDateHelper.parseLocalDate("29.02.2024"))
        assertNull(VehicleDateHelper.parseLocalDate("29.02.2025"))
        assertNull(VehicleDateHelper.parseLocalDate("31/02/26"))
    }

    @Test
    fun `reminder dedupeKey stays stable when lead window changes within the same stage`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val nowMs = VehicleDateHelper.computeLocalTriggerEpochMillis(
            targetLocalDate = LocalDate.of(2026, 12, 16),
            hour = 9,
            minute = 0,
            zoneId = zone
        )
        val profile15 = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = "18.12.2026",
            defaultReminderDaysBefore = 15
        )
        val profile20 = profile15.copy(defaultReminderDaysBefore = 20)
        val key15 = SmartReminderEngine.evaluateDueReminders(profile15, nowMs, zone).single().dedupeKey
        val key20 = SmartReminderEngine.evaluateDueReminders(profile20, nowMs, zone).single().dedupeKey
        assertEquals(key15, key20)
    }

    @Test
    fun `buildFutureMilestoneSchedule aligns 7-day lead window with SEVEN_DAYS_BEFORE stage`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val nowMs = VehicleDateHelper.computeLocalTriggerEpochMillis(
            targetLocalDate = LocalDate.of(2026, 12, 1),
            hour = 9,
            minute = 0,
            zoneId = zone
        )
        val profile = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = "18.12.2026",
            defaultReminderDaysBefore = 7
        )
        val schedule = SmartReminderEngine.buildFutureMilestoneSchedule(
            profile = profile,
            nowEpochMillis = nowMs,
            zoneId = zone
        )
        val leadJob = schedule.firstOrNull { it.milestoneDate == LocalDate.of(2026, 12, 11) }
        assertEquals(ReminderScheduleStage.SEVEN_DAYS_BEFORE, leadJob?.stage)
        assertEquals(
            ReminderScheduleStage.SEVEN_DAYS_BEFORE,
            SmartReminderEngine.stageForDaysRemaining(daysRemaining = 7L, leadDaysBefore = 7)
        )
    }
}
