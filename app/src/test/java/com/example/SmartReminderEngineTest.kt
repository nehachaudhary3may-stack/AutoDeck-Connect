package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.CoreDocumentKind
import com.example.data.CustomVehicleDocument
import com.example.data.DocumentRenewalEngine
import com.example.data.DocumentRenewalSubmission
import com.example.data.LauncherPreferences
import com.example.data.LauncherPreferencesRepository
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.reminders.DocumentReminderNotifier
import com.example.reminders.DocumentReminderWorker
import com.example.reminders.ReminderScheduleStage
import com.example.reminders.SmartReminderCoordinator
import com.example.reminders.SmartReminderEngine
import com.example.reminders.SmartReminderLedgerStore
import com.example.reminders.SmartReminderTrigger
import com.example.startup.BootCompletedReceiver
import com.example.startup.DirectBootFlagStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartReminderEngineTest {

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        SmartReminderLedgerStore(context).clearAll()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun fiveStageScheduleAndMessages_matchRequiredCopyExactly() {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 6, 10)
        val nowMs = ZonedDateTime.of(today.atTime(9, 30), zone).toInstant().toEpochMilli()

        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            defaultReminderDaysBefore = 30,
            pucExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(7)),         // 7 days before
            insuranceExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(1)),   // 1 day before
            rcRegistrationExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(30)), // 30 days before
            rcFitnessExpiryDate = VehicleDateHelper.formatLocalDate(today),              // On expiry date
            customDocuments = listOf(
                CustomVehicleDocument(
                    id = "c_road_tax",
                    documentName = "Road Tax",
                    expiryDate = VehicleDateHelper.formatLocalDate(today.minusDays(2))   // After expiry
                )
            )
        )

        val due = SmartReminderEngine.evaluateDueReminders(
            profile = profile,
            nowEpochMillis = nowMs,
            zoneId = zone
        )

        assertEquals(5, due.size)

        val puc = due.first { it.documentId == "doc_puc" }
        assertEquals(ReminderScheduleStage.SEVEN_DAYS_BEFORE, puc.stage)
        assertEquals("Your PUC expires on 17/06/2026. You have 7 days remaining.", puc.message)

        val insurance = due.first { it.documentId == "doc_insurance" }
        assertEquals(ReminderScheduleStage.ONE_DAY_BEFORE, insurance.stage)
        assertEquals("Your insurance expires on 11/06/2026. You have 1 day remaining.", insurance.message)

        val rcReg = due.first { it.documentId == "doc_rc_registration" }
        assertEquals(ReminderScheduleStage.THIRTY_DAYS_BEFORE, rcReg.stage)
        assertEquals("Your RC registration expires on 10/07/2026. You have 30 days remaining.", rcReg.message)

        val rcFitness = due.first { it.documentId == "doc_rc_fitness" }
        assertEquals(ReminderScheduleStage.ON_EXPIRY_DATE, rcFitness.stage)
        assertEquals("Your fitness certificate expires today (10/06/2026).", rcFitness.message)

        val roadTax = due.first { it.documentId == "doc_custom_c_road_tax" }
        assertEquals(ReminderScheduleStage.AFTER_EXPIRY, roadTax.stage)
        assertEquals("Your Road Tax has expired.", roadTax.message)

        // Also check expired PUC copy verbatim: "Your PUC certificate has expired."
        val expiredPucProfile = profile.copy(
            pucExpiryDate = VehicleDateHelper.formatLocalDate(today.minusDays(1))
        )
        val expiredPucDue = SmartReminderEngine.evaluateDueReminders(
            profile = expiredPucProfile,
            nowEpochMillis = nowMs,
            zoneId = zone
        ).first { it.documentId == "doc_puc" }
        assertEquals("Your PUC certificate has expired.", expiredPucDue.message)
    }

    @Test
    fun defaultFifteenDayLeadTime_perDocumentOverrides_andGlobalDisableToggle() {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 10, 1)
        val nowMs = ZonedDateTime.of(today.atTime(9, 0), zone).toInstant().toEpochMilli()

        // Default is 15 days before expiry
        val defaultProfile = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(16)),       // Outside 15d -> NOT due
            insuranceExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(15))  // Exactly 15d -> DUE
        )
        assertEquals(15, defaultProfile.defaultReminderDaysBefore)
        val defaultDue = SmartReminderEngine.evaluateDueReminders(defaultProfile, nowMs, zone)
        assertEquals(1, defaultDue.size)
        assertEquals("doc_insurance", defaultDue.first().documentId)
        assertEquals(15L, defaultDue.first().daysRemaining)

        // Per-document overrides: Insurance 15d, PUC 30d, Fitness 7d
        val overrideProfile = VehicleProfile(
            isConfigured = true,
            defaultReminderDaysBefore = 15,
            documentReminderDaysOverrides = mapOf(
                "doc_insurance" to 15,
                "doc_puc" to 30,
                "doc_rc_fitness" to 7
            ),
            insuranceExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(14)), // <= 15d -> DUE
            pucExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(25)),       // <= 30d -> DUE
            rcFitnessExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(10))  // > 7d -> NOT due
        )
        val overrideDue = SmartReminderEngine.evaluateDueReminders(overrideProfile, nowMs, zone)
        assertEquals(setOf("doc_insurance", "doc_puc"), overrideDue.map { it.documentId }.toSet())

        // Global disable toggle stops all reminders
        val pausedProfile = overrideProfile.copy(globalExpiryRemindersEnabled = false)
        assertTrue(SmartReminderEngine.evaluateDueReminders(pausedProfile, nowMs, zone).isEmpty())
        assertTrue(SmartReminderEngine.buildFutureMilestoneSchedule(pausedProfile, nowMs, zone).isEmpty())
    }

    @Test
    fun localDateCalculations_handleLeapYearsTimeZonesAndDstAccurately() {
        // Leap day parsing strictness
        assertNotNull(VehicleDateHelper.parseLocalDate("29/02/2024"))
        assertNull(VehicleDateHelper.parseLocalDate("29/02/2025"))

        // 30-day lookback across Feb 29 in leap year 2024 vs non-leap year 2025
        val utc = ZoneId.of("UTC")
        val leapProfile = VehicleProfile(isConfigured = true, defaultReminderDaysBefore = 30, pucExpiryDate = "02/03/2024")
        val leapCheckMs = ZonedDateTime.of(2024, 2, 1, 8, 0, 0, 0, utc).toInstant().toEpochMilli()
        val leapDue = SmartReminderEngine.evaluateDueReminders(leapProfile, leapCheckMs, utc)
        assertEquals(1, leapDue.size)
        assertEquals(30L, leapDue.first().daysRemaining)
        assertEquals(ReminderScheduleStage.THIRTY_DAYS_BEFORE, leapDue.first().stage)

        val nonLeapProfile = VehicleProfile(isConfigured = true, defaultReminderDaysBefore = 30, pucExpiryDate = "02/03/2025")
        val nonLeapCheckMs = ZonedDateTime.of(2025, 2, 1, 8, 0, 0, 0, utc).toInstant().toEpochMilli()
        val nonLeapDue = SmartReminderEngine.evaluateDueReminders(nonLeapProfile, nonLeapCheckMs, utc)
        assertEquals(1, nonLeapDue.size)
        assertEquals(29L, nonLeapDue.first().daysRemaining)

        // Same UTC instant around midnight maps to different calendar days in IST (+05:30) vs PST (-08:00)
        // 2026-06-10 21:00 UTC == 2026-06-11 02:30 IST (expiry day) vs 2026-06-10 13:00 PST (1 day before)
        val crossZoneInstant = ZonedDateTime.of(2026, 6, 10, 21, 0, 0, 0, utc).toInstant().toEpochMilli()
        val targetProfile = VehicleProfile(isConfigured = true, insuranceExpiryDate = "11/06/2026")

        val istDue = SmartReminderEngine.evaluateDueReminders(
            profile = targetProfile,
            nowEpochMillis = crossZoneInstant,
            zoneId = ZoneId.of("Asia/Kolkata")
        )
        assertEquals(ReminderScheduleStage.ON_EXPIRY_DATE, istDue.first().stage)
        assertEquals("Your insurance expires today (11/06/2026).", istDue.first().message)

        val pstDue = SmartReminderEngine.evaluateDueReminders(
            profile = targetProfile,
            nowEpochMillis = crossZoneInstant,
            zoneId = ZoneId.of("America/Los_Angeles")
        )
        assertEquals(ReminderScheduleStage.ONE_DAY_BEFORE, pstDue.first().stage)
        assertEquals("Your insurance expires on 11/06/2026. You have 1 day remaining.", pstDue.first().message)

        // DST Spring-Forward day (America/New_York 2026-03-08 has only 23 hours)
        val nyZone = ZoneId.of("America/New_York")
        val dstBeforeMs = ZonedDateTime.of(2026, 3, 8, 7, 0, 0, 0, nyZone).toInstant().toEpochMilli()
        val nyProfile = VehicleProfile(isConfigured = true, pucExpiryDate = "09/03/2026")
        val nyDue = SmartReminderEngine.evaluateDueReminders(nyProfile, dstBeforeMs, nyZone)
        assertEquals(1L, nyDue.first().daysRemaining)
        assertEquals(ReminderScheduleStage.ONE_DAY_BEFORE, nyDue.first().stage)
    }

    @Test
    fun deduplicationAndOverdueCooldown_preventDuplicateNotificationsAcrossTriggers() = runBlocking {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 8, 10)
        val day0Ms = ZonedDateTime.of(today.atTime(10, 0), zone).toInstant().toEpochMilli()

        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            pucExpiryDate = VehicleDateHelper.formatLocalDate(today.minusDays(1)),   // expired
            insuranceExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(7)) // 7d before
        )

        // 1. Startup dispatches 2 due notifications
        val firstBatch = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = profile,
            trigger = SmartReminderTrigger.STARTUP,
            nowEpochMillis = day0Ms,
            zoneId = zone
        )
        assertEquals(2, firstBatch.size)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(2, shadowOf(nm).allNotifications.size)

        // 2. Repeated vehicle connection event on same day must NOT dispatch duplicates
        val secondBatch = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = profile,
            trigger = SmartReminderTrigger.VEHICLE_CONNECTION,
            triggerDetail = "Bluetooth Connected: Creta BT",
            nowEpochMillis = day0Ms + 3_600_000L,
            zoneId = zone
        )
        assertTrue(secondBatch.isEmpty())

        // 3. Same stage 2 days later (within 7d stage and within 7d overdue cooldown) -> still 0
        val day2Ms = ZonedDateTime.of(today.plusDays(2).atTime(10, 0), zone).toInstant().toEpochMilli()
        val thirdBatch = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = profile,
            trigger = SmartReminderTrigger.BACKGROUND_WORK,
            nowEpochMillis = day2Ms,
            zoneId = zone
        )
        assertTrue(thirdBatch.isEmpty())

        // 4. Advance 6 days -> Insurance hits ONE_DAY_BEFORE (new milestone), PUC still < 7d cooldown
        val day6Ms = ZonedDateTime.of(today.plusDays(6).atTime(10, 0), zone).toInstant().toEpochMilli()
        val day6Batch = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = profile,
            trigger = SmartReminderTrigger.DEVICE_BOOT,
            nowEpochMillis = day6Ms,
            zoneId = zone
        )
        assertEquals(1, day6Batch.size)
        assertEquals("doc_insurance", day6Batch.first().documentId)
        assertEquals("Your insurance expires on 17/08/2026. You have 1 day remaining.", day6Batch.first().message)

        // 5. Advance to day 7 -> PUC hits 7-day overdue repeat cooldown
        val day7Ms = ZonedDateTime.of(today.plusDays(7).atTime(10, 0), zone).toInstant().toEpochMilli()
        val day7Batch = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = profile,
            trigger = SmartReminderTrigger.STARTUP,
            nowEpochMillis = day7Ms,
            zoneId = zone
        )
        assertTrue(day7Batch.any { it.documentId == "doc_puc" && it.stage == ReminderScheduleStage.AFTER_EXPIRY })
    }

    @Test
    fun documentRenewal_cancelsObsoleteNotificationsAndWorkManagerJobs_andSchedulesNewMilestones() = runBlocking {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 9, 1)
        val nowMs = ZonedDateTime.of(today.atTime(9, 0), zone).toInstant().toEpochMilli()

        val expiredProfile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            pucExpiryDate = "28/08/2026", // Expired -> posts notification
            insuranceExpiryDate = "20/11/2026" // Far in future -> schedules 5 future WorkManager jobs
        )

        val initialDue = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = expiredProfile,
            trigger = SmartReminderTrigger.STARTUP,
            nowEpochMillis = nowMs,
            zoneId = zone
        )
        assertEquals(1, initialDue.size)
        assertEquals("doc_puc", initialDue.first().documentId)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pucNotifId = SmartReminderEngine.notificationIdForDocument("doc_puc")
        assertNotNull(shadowOf(nm).getNotification(pucNotifId))

        // Renew PUC cleanly to 01/03/2027 (well in future -> 5 milestone jobs)
        val summary = VehicleCareHealthCalculator.computeLocalSummary(expiredProfile, nowMs, zone)
        val pucDoc = summary.trackedDocuments.first { it.coreKind == CoreDocumentKind.PUC }
        val renewedProfile = DocumentRenewalEngine.applyRenewal(
            profile = expiredProfile,
            submission = DocumentRenewalSubmission(
                targetDocument = pucDoc,
                previousExpiryDate = "28/08/2026",
                newIssueDate = "01/09/2026",
                newExpiryDate = "01/03/2027",
                newDocumentNumber = "PUC-RENEW-2027",
                attachmentName = "",
                attachmentLocalPath = "",
                attachmentMimeType = "",
                notes = "",
                userConfirmedExpiryUpdate = true
            ),
            nowUtcMillis = nowMs
        )

        SmartReminderCoordinator.cancelObsoleteRemindersForDocument(context, "doc_puc")
        val afterRenewalDue = SmartReminderCoordinator.evaluateAndSchedule(
            context = context,
            profile = renewedProfile,
            trigger = SmartReminderTrigger.DOCUMENT_UPDATED,
            nowEpochMillis = nowMs,
            zoneId = zone
        )

        // Obsolete PUC notification removed and no duplicate due alert
        assertNull(shadowOf(nm).getNotification(pucNotifId))
        assertTrue(afterRenewalDue.isEmpty())

        // Verify future offline WorkManager milestone jobs are queued for renewed PUC
        val wm = WorkManager.getInstance(context)
        val milestoneWork = wm.getWorkInfosForUniqueWork(
            SmartReminderEngine.milestoneWorkName("doc_puc", ReminderScheduleStage.CUSTOM_LEAD_WINDOW)
        ).get()
        assertFalse(milestoneWork.isEmpty())
        assertEquals(WorkInfo.State.ENQUEUED, milestoneWork.first().state)
        assertEquals(NetworkType.NOT_REQUIRED, milestoneWork.first().constraints.requiredNetworkType)
    }

    @Test
    fun bootReceiverAndOfflineWorker_surviveRebootAndPostDeepLinkedNotification() = runBlocking {
        // 1. Save a profile with a document expiring tomorrow into DataStore
        val repo = LauncherPreferencesRepository(context)
        val tomorrow = LocalDate.now().plusDays(1)
        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            insuranceExpiryDate = VehicleDateHelper.formatLocalDate(tomorrow)
        )
        repo.saveVehicleProfile(profile)

        // 2. Simulate device reboot & timezone change broadcast
        val receiver = BootCompletedReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(DirectBootFlagStore.hasPendingBoot(context))

        val wm = WorkManager.getInstance(context)
        val immediateWork = wm.getWorkInfosForUniqueWork(SmartReminderEngine.IMMEDIATE_WORK_NAME).get()
        assertFalse(immediateWork.isEmpty())
        assertTrue(
            immediateWork.first().state in setOf(
                WorkInfo.State.ENQUEUED,
                WorkInfo.State.RUNNING,
                WorkInfo.State.SUCCEEDED
            )
        )
        assertEquals(NetworkType.NOT_REQUIRED, immediateWork.first().constraints.requiredNetworkType)

        receiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        val tzWork = wm.getWorkInfosForUniqueWork(SmartReminderEngine.IMMEDIATE_WORK_NAME).get()
        assertFalse(tzWork.isEmpty())

        // 3. Execute DocumentReminderWorker directly via WorkManager testing API
        val worker = TestListenableWorkerBuilder<DocumentReminderWorker>(context)
            .setInputData(
                androidx.work.workDataOf(
                    DocumentReminderWorker.KEY_TRIGGER_NAME to SmartReminderTrigger.DEVICE_BOOT.name,
                    DocumentReminderWorker.KEY_TRIGGER_DETAIL to "Unit Test Reboot"
                )
            )
            .build()

        val workerResult = worker.doWork()
        assertEquals(androidx.work.ListenableWorker.Result.success(), workerResult)

        // 4. Verify offline notification posted with deep-link to Document Centre
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val insId = SmartReminderEngine.notificationIdForDocument("doc_insurance")
        val posted = shadowOf(nm).getNotification(insId)
        assertNotNull(posted)
        assertEquals(DocumentReminderNotifier.CHANNEL_ID, posted.channelId)
        val contentIntent = shadowOf(posted.contentIntent).savedIntent
        assertTrue(
            contentIntent.getBooleanExtra(DocumentReminderNotifier.EXTRA_OPEN_DOCUMENT_CENTRE, false)
        )
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }
}
