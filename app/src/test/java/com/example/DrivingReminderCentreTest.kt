package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.VehicleProfile
import com.example.reminders.BreakTimerState
import com.example.reminders.DrivingReminderCategory
import com.example.reminders.DrivingReminderCentreConfig
import com.example.reminders.DrivingReminderCodec
import com.example.reminders.DrivingReminderHistoryEntry
import com.example.reminders.DrivingReminderHistoryOutcome
import com.example.reminders.DrivingReminderItem
import com.example.reminders.DrivingReminderPriority
import com.example.reminders.DrivingReminderSafetyPolicy
import com.example.reminders.DrivingReminderScheduleType
import com.example.reminders.DrivingReminderSchedulerMath
import com.example.reminders.SmartReminderSnapshot
import com.example.ui.reminders.DrivingReminderCentreScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.video.DrivingSafetyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DrivingReminderCentreTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codecRoundTripsConfigAndHistoryAndHandlesCorruptJson() {
        val original = DrivingReminderCentreConfig(
            drivingRemindersEnabled = true,
            suppressInteractiveAlertsWhileMoving = true,
            breakIntervalMinutes = 90,
            reminders = listOf(
                DrivingReminderItem(
                    id = "r1",
                    title = "Coolant Level Check",
                    notes = "Check reservoir when engine is cold",
                    category = DrivingReminderCategory.SAFETY_CHECK,
                    scheduleType = DrivingReminderScheduleType.WEEKLY_TIME,
                    enabled = true,
                    priority = DrivingReminderPriority.HIGH,
                    hour = 9,
                    minute = 15,
                    dayOfWeek = DayOfWeek.SATURDAY.value
                )
            )
        )
        val decoded = DrivingReminderCodec.decodeConfig(DrivingReminderCodec.encodeConfig(original))
        assertEquals(90, decoded.breakIntervalMinutes)
        assertEquals(1, decoded.reminders.size)
        assertEquals("Coolant Level Check", decoded.reminders.first().title)
        assertEquals(DayOfWeek.SATURDAY.value, decoded.reminders.first().dayOfWeek)
        assertTrue(DrivingReminderCodec.decodeConfig("{bad-json").reminders.isNotEmpty())

        val history = listOf(
            DrivingReminderHistoryEntry(
                id = "h1",
                reminderId = "r1",
                title = "Coolant Level Check",
                category = DrivingReminderCategory.SAFETY_CHECK,
                outcome = DrivingReminderHistoryOutcome.COMPLETED,
                detail = "Marked done",
                timestampEpochMs = 1_700_000_000_000L
            )
        )
        val decodedHistory = DrivingReminderCodec.decodeHistory(DrivingReminderCodec.encodeHistory(history))
        assertEquals(1, decodedHistory.size)
        assertEquals(DrivingReminderHistoryOutcome.COMPLETED, decodedHistory.first().outcome)
        assertTrue(DrivingReminderCodec.decodeHistory("not-json").isEmpty())
    }

    @Test
    fun schedulerMathHandlesOneTimeDailyWeeklyAndBreakTimer() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(LocalDate.of(2026, 6, 10), LocalTime.of(7, 30), zone)
            .toInstant().toEpochMilli()

        val daily = DrivingReminderItem(
            id = "d1",
            title = "Pre-trip",
            scheduleType = DrivingReminderScheduleType.DAILY_TIME,
            enabled = true,
            hour = 8,
            minute = 0
        )
        val nextDaily = DrivingReminderSchedulerMath.computeNextTriggerEpochMs(daily, now, zone)
        assertNotNull(nextDaily)
        assertTrue(nextDaily!! > now)
        assertFalse(DrivingReminderSchedulerMath.isTimeBasedDueNow(daily, now, zone))
        val laterToday = ZonedDateTime.of(LocalDate.of(2026, 6, 10), LocalTime.of(8, 30), zone)
            .toInstant().toEpochMilli()
        assertTrue(DrivingReminderSchedulerMath.isTimeBasedDueNow(daily, laterToday, zone))

        val oneTime = DrivingReminderItem(
            id = "o1",
            title = "PUC Renewal",
            scheduleType = DrivingReminderScheduleType.ONE_TIME_DATE,
            enabled = true,
            scheduledDateIso = "2026-06-10",
            hour = 7,
            minute = 0
        )
        assertTrue(DrivingReminderSchedulerMath.isTimeBasedDueNow(oneTime, now, zone))
        assertFalse(
            DrivingReminderSchedulerMath.isTimeBasedDueNow(
                oneTime.copy(lastCompletedEpochMs = now),
                now,
                zone
            )
        )

        val timer = BreakTimerState(
            isRunning = true,
            intervalMinutes = 60,
            startedEpochMs = now,
            accumulatedElapsedMs = 0L
        )
        assertEquals(60L * 60_000L, timer.remainingMillisAt(now))
        assertTrue(timer.isBreakDueAt(now + 61L * 60_000L))
    }

    @Test
    fun safetyPolicyAlwaysSuppressesInteractiveAlertsWhenMoving() {
        assertTrue(DrivingReminderSafetyPolicy.shouldSuppressInteractiveAlert(isVehicleMoving = true, suppressWhileMovingEnabled = true))
        assertTrue(DrivingReminderSafetyPolicy.shouldSuppressInteractiveAlert(isVehicleMoving = true, suppressWhileMovingEnabled = false))
        assertFalse(DrivingReminderSafetyPolicy.shouldSuppressInteractiveAlert(isVehicleMoving = false, suppressWhileMovingEnabled = true))
    }

    @Test
    fun screenDisplaysMotionBannerBreakControlsAndSwitchesTabs() {
        var startedInterval: Int? = null
        var clearedHistory = false
        var toggledPair: Pair<String, Boolean>? = null

        val historyItem = DrivingReminderHistoryEntry(
            id = "hist_1",
            reminderId = "preset_break_rest",
            title = "Long-Drive Rest Break",
            category = DrivingReminderCategory.BREAK,
            outcome = DrivingReminderHistoryOutcome.DEFERRED_MOVING,
            detail = "Suppressed while moving",
            timestampEpochMs = 1_760_000_000_000L
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DrivingReminderCentreScreen(
                        config = DrivingReminderCentreConfig(),
                        vehicleProfile = VehicleProfile(),
                        smartReminderSnapshot = SmartReminderSnapshot(),
                        breakTimer = BreakTimerState(intervalMinutes = 120),
                        history = listOf(historyItem),
                        drivingSafety = DrivingSafetyState(isVehicleMoving = true, speedKmh = 52f, hasGpsSpeedLock = true),
                        onBack = {},
                        onSetDrivingRemindersEnabled = {},
                        onSetGlobalExpiryRemindersEnabled = {},
                        onToggleReminder = { id, enabled -> toggledPair = id to enabled },
                        onUpsertReminder = {},
                        onDeleteReminder = {},
                        onCompleteReminder = {},
                        onSnoozeReminder = {},
                        onStartOrResumeBreakTimer = { startedInterval = it },
                        onPauseBreakTimer = {},
                        onResetBreakTimer = {},
                        onCheckNow = {},
                        onSnoozeVehicleCareAlert = {},
                        onOpenDocumentCentre = {},
                        onOpenMaintenance = {},
                        onClearHistory = { clearedHistory = true },
                        onRequestNotificationPermission = {},
                        onOpenNotificationSettings = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("driving_reminder_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("driving_reminder_motion_banner").assertIsDisplayed()
        composeRule.onNodeWithText("52 km/h", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("driving_break_start_pause_button").performScrollTo().performClick()
        assertEquals(120, startedInterval)

        composeRule.onNodeWithTag("driving_reminder_toggle_preset_break_rest").performScrollTo().performClick()
        assertEquals("preset_break_rest" to true, toggledPair)

        composeRule.onNodeWithTag("driving_tab_vehicle_care").performClick()
        composeRule.onNodeWithTag("driving_open_glovebox_button").assertIsDisplayed()
        composeRule.onNodeWithTag("driving_open_maintenance_button").assertIsDisplayed()

        composeRule.onNodeWithTag("driving_tab_history").performClick()
        composeRule.onNodeWithTag("driving_history_row_hist_1").assertIsDisplayed()
        composeRule.onNodeWithTag("driving_clear_history_button").performClick()
        composeRule.onNodeWithText("Clear").performClick()
        assertTrue(clearedHistory)
    }
}
