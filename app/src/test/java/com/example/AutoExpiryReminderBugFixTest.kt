package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.CoreDocumentKind
import com.example.data.CustomVehicleDocument
import com.example.data.DocumentExpiryStatus
import com.example.data.DocumentRenewalEngine
import com.example.data.DocumentRenewalSubmission
import com.example.data.LauncherPreferencesRepository
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.reminders.DocumentReminderNotifier
import com.example.reminders.DocumentReminderWorker
import com.example.reminders.ReminderActionReceiver
import com.example.reminders.ReminderScheduleStage
import com.example.reminders.SmartReminderCoordinator
import com.example.reminders.SmartReminderEngine
import com.example.reminders.SmartReminderLedgerStore
import com.example.reminders.SmartReminderTrigger
import com.example.startup.BootCompletedReceiver
import com.example.ui.dashboard.CarInformationHomePage
import com.example.ui.reminders.VehicleExpiryAlertOverlay
import com.example.ui.theme.AutoDeckTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-mdpi")
class AutoExpiryReminderBugFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application
    private val istZone: ZoneId = ZoneId.of("Asia/Kolkata")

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
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun testA_reminderDateCalculation_fifteenDaysBeforeExpiryIsDec3() {
        val profile = VehicleProfile(
            isConfigured = true,
            defaultReminderDaysBefore = 15,
            pucExpiryDate = "18/12/2026"
        )
        val dec2Ms = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val dec3Ms = ZonedDateTime.of(2026, 12, 3, 10, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val summaryDec2 = VehicleCareHealthCalculator.computeLocalSummary(profile, dec2Ms, istZone)
        val pucDoc = summaryDec2.trackedDocuments.first { it.id == "doc_puc" }
        assertEquals(LocalDate.of(2026, 12, 3), pucDoc.reminderStartDate)
        assertEquals(DocumentExpiryStatus.VALID, pucDoc.status)
        assertTrue(SmartReminderEngine.evaluateDueReminders(profile, dec2Ms, istZone).isEmpty())

        val summaryDec3 = VehicleCareHealthCalculator.computeLocalSummary(profile, dec3Ms, istZone)
        assertEquals(DocumentExpiryStatus.EXPIRING_SOON, summaryDec3.trackedDocuments.first { it.id == "doc_puc" }.status)
        val dueDec3 = SmartReminderEngine.evaluateDueReminders(profile, dec3Ms, istZone)
        assertEquals(1, dueDec3.size)
        assertEquals("2026-12-03", dueDec3.first().reminderStartDateIso)
        assertEquals(15L, dueDec3.first().daysRemaining)
    }

    @Test
    fun testB_expiringSoon_dec10ForDec18ExpiryShows8DaysRemaining() {
        val profile = VehicleProfile(isConfigured = true, pucExpiryDate = "18/12/2026")
        val dec10Ms = ZonedDateTime.of(2026, 12, 10, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val summary = VehicleCareHealthCalculator.computeLocalSummary(profile, dec10Ms, istZone)
        val puc = summary.trackedDocuments.first { it.id == "doc_puc" }
        assertEquals(DocumentExpiryStatus.EXPIRING_SOON, puc.status)
        assertEquals(8L, puc.daysRemaining)

        val due = SmartReminderEngine.evaluateDueReminders(profile, dec10Ms, istZone).first()
        assertEquals("8 days remaining.", due.daysSummaryText)
        assertEquals("18 December 2026", due.readableExpiryDate)
    }

    @Test
    fun testC_expiresToday_dec18ForDec18ExpiryAndIstNearMidnight() {
        val profile = VehicleProfile(isConfigured = true, pucExpiryDate = "18/12/2026")
        // 2026-12-17 20:00 UTC == 2026-12-18 01:30 IST (MUST be EXPIRES_TODAY in IST, not 1 day left!)
        val istEarlyMorningMs = ZonedDateTime.of(2026, 12, 17, 20, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

        val summary = VehicleCareHealthCalculator.computeLocalSummary(profile, istEarlyMorningMs, istZone)
        val puc = summary.trackedDocuments.first { it.id == "doc_puc" }
        assertEquals(DocumentExpiryStatus.EXPIRES_TODAY, puc.status)
        assertEquals(0L, puc.daysRemaining)
        assertEquals(1, summary.attentionCount)

        val due = SmartReminderEngine.evaluateDueReminders(profile, istEarlyMorningMs, istZone).first()
        assertEquals(ReminderScheduleStage.ON_EXPIRY_DATE, due.stage)
        assertEquals(DocumentExpiryStatus.EXPIRES_TODAY, due.expiryStatus)
        assertEquals("Expires today.", due.daysSummaryText)
    }

    @Test
    fun testD_expired_dec20ForDec18ExpiryShowsExpired2DaysAgo() {
        val profile = VehicleProfile(isConfigured = true, pucExpiryDate = "18/12/2026")
        val dec20Ms = ZonedDateTime.of(2026, 12, 20, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()

        val summary = VehicleCareHealthCalculator.computeLocalSummary(profile, dec20Ms, istZone)
        val puc = summary.trackedDocuments.first { it.id == "doc_puc" }
        assertEquals(DocumentExpiryStatus.EXPIRED, puc.status)
        assertEquals(-2L, puc.daysRemaining)

        val due = SmartReminderEngine.evaluateDueReminders(profile, dec20Ms, istZone).first()
        assertEquals(ReminderScheduleStage.AFTER_EXPIRY, due.stage)
        assertEquals("Expired 2 days ago.", due.daysSummaryText)
    }

    @Test
    fun testE_renewPuc_cancelsOldNotificationAndSnoozeAndComputesNewReminderDate() = runBlocking {
        val todayMs = ZonedDateTime.of(2026, 12, 18, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val oldProfile = VehicleProfile(isConfigured = true, pucExpiryDate = "18/12/2026")

        SmartReminderCoordinator.evaluateAndSchedule(context, oldProfile, SmartReminderTrigger.STARTUP, nowEpochMillis = todayMs, zoneId = istZone)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pucNotifId = SmartReminderEngine.notificationIdForDocument("doc_puc")
        assertNotNull(shadowOf(nm).getNotification(pucNotifId))

        SmartReminderCoordinator.snoozeDocument(context, "doc_puc", nowEpochMillis = todayMs)
        assertTrue(SmartReminderLedgerStore(context).readActiveSnoozedDocumentIds(todayMs).contains("doc_puc"))

        val pucDoc = VehicleCareHealthCalculator.computeLocalSummary(oldProfile, todayMs, istZone)
            .trackedDocuments.first { it.coreKind == CoreDocumentKind.PUC }
        val renewed = DocumentRenewalEngine.applyRenewal(
            profile = oldProfile,
            submission = DocumentRenewalSubmission(
                targetDocument = pucDoc,
                previousExpiryDate = "18/12/2026",
                newIssueDate = "18/12/2026",
                newExpiryDate = "18/06/2027",
                newDocumentNumber = "PUC-2027-01",
                attachmentName = "",
                attachmentLocalPath = "",
                attachmentMimeType = "",
                notes = "",
                userConfirmedExpiryUpdate = true
            ),
            nowUtcMillis = todayMs
        )

        SmartReminderCoordinator.cancelObsoleteRemindersForDocument(context, "doc_puc")
        val after = SmartReminderCoordinator.evaluateAndSchedule(context, renewed, SmartReminderTrigger.DOCUMENT_UPDATED, nowEpochMillis = todayMs, zoneId = istZone)
        assertTrue(after.isEmpty())
        assertNull(shadowOf(nm).getNotification(pucNotifId))
        assertFalse(SmartReminderLedgerStore(context).readActiveSnoozedDocumentIds(todayMs).contains("doc_puc"))

        val updatedPuc = VehicleCareHealthCalculator.computeLocalSummary(renewed, todayMs, istZone)
            .trackedDocuments.first { it.id == "doc_puc" }
        assertEquals(DocumentExpiryStatus.VALID, updatedPuc.status)
        assertEquals(LocalDate.of(2027, 6, 3), updatedPuc.reminderStartDate)
    }

    @Test
    fun testF_saveInsuranceExpiry_reopenRepositoryStillTriggersReminder() = runBlocking {
        val repo1 = LauncherPreferencesRepository(context)
        val today = LocalDate.now()
        val profile = VehicleProfile(
            isConfigured = true,
            insuranceExpiryDate = VehicleDateHelper.formatLocalDate(today.plusDays(5))
        )
        repo1.saveVehicleProfile(profile)

        // Simulate app reopen with fresh repository instance
        val repo2 = LauncherPreferencesRepository(context)
        val reloaded = repo2.currentPreferences().vehicleProfile
        val posted = SmartReminderCoordinator.evaluateAndSchedule(context, reloaded, SmartReminderTrigger.STARTUP)
        assertTrue(posted.any { it.documentId == "doc_insurance" })
        assertTrue(SmartReminderCoordinator.snapshot.value.inAppAlertItems.any { it.documentId == "doc_insurance" })
    }

    @Test
    fun testG_saveRcExpiry_rebootAndReopenPersistsAndChecksReminder() = runBlocking {
        val repo = LauncherPreferencesRepository(context)
        val today = LocalDate.now()
        val profile = VehicleProfile(
            isConfigured = true,
            rcRegistrationExpiryDate = VehicleDateHelper.formatLocalDate(today)
        )
        repo.saveVehicleProfile(profile)

        BootCompletedReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        val worker = TestListenableWorkerBuilder<DocumentReminderWorker>(context)
            .setInputData(androidx.work.workDataOf(DocumentReminderWorker.KEY_TRIGGER_NAME to SmartReminderTrigger.DEVICE_BOOT.name))
            .build()
        val result = worker.doWork()
        assertEquals(androidx.work.ListenableWorker.Result.success(), result)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val rcId = SmartReminderEngine.notificationIdForDocument("doc_rc_registration")
        val posted = shadowOf(nm).getNotification(rcId)
        assertNotNull(posted)
        assertTrue(SmartReminderCoordinator.snapshot.value.inAppAlertItems.any { it.documentId == "doc_rc_registration" })
    }

    @Test
    fun deniedNotificationPermission_doesNotSuppressLedgerAndStillShowsInAppAlert() = runBlocking {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val dec18Ms = ZonedDateTime.of(2026, 12, 18, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val profile = VehicleProfile(
            isConfigured = false, // Even if partial/legacy profile has isConfigured = false!
            pucExpiryDate = "18/12/2026",
            insuranceExpiryDate = "20/12/2026",
            rcRegistrationExpiryDate = "25/12/2026",
            rcFitnessExpiryDate = "28/12/2026",
            customDocuments = listOf(CustomVehicleDocument(id = "c1", documentName = "FASTag Permit", expiryDate = "19/12/2026"))
        )

        val firstPosted = SmartReminderCoordinator.evaluateAndSchedule(context, profile, SmartReminderTrigger.STARTUP, nowEpochMillis = dec18Ms, zoneId = istZone)
        assertTrue(firstPosted.isEmpty())
        assertTrue(SmartReminderLedgerStore(context).readLedger().isEmpty())
        assertEquals(5, SmartReminderCoordinator.snapshot.value.inAppAlertItems.size)
        assertFalse(SmartReminderCoordinator.snapshot.value.hasNotificationPermission)

        // Once permission is granted, OS notification MUST fire (not permanently suppressed!)
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val secondPosted = SmartReminderCoordinator.evaluateAndSchedule(context, profile, SmartReminderTrigger.STARTUP, nowEpochMillis = dec18Ms, zoneId = istZone)
        assertEquals(5, secondPosted.size)
        assertTrue(SmartReminderCoordinator.snapshot.value.hasNotificationPermission)
    }

    @Test
    fun remindMeLater_snoozesTemporarilyAndExpiresAutomatically() = runBlocking {
        val dec18Ms = ZonedDateTime.of(2026, 12, 18, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val profile = VehicleProfile(isConfigured = true, pucExpiryDate = "18/12/2026")
        SmartReminderCoordinator.evaluateAndSchedule(context, profile, SmartReminderTrigger.STARTUP, nowEpochMillis = dec18Ms, zoneId = istZone)
        assertEquals(1, SmartReminderCoordinator.snapshot.value.inAppAlertItems.size)

        // Simulate tapping "Remind Me Later" from notification broadcast action
        val intent = Intent(ReminderActionReceiver.ACTION_REMIND_LATER).apply {
            putExtra(DocumentReminderNotifier.EXTRA_REMINDER_DOCUMENT_ID, "doc_puc")
        }
        ReminderActionReceiver().onReceive(context, intent)
        assertTrue(SmartReminderCoordinator.snapshot.value.inAppAlertItems.isEmpty())

        // After snooze window expires (+7 hours), reminder reappears automatically
        val afterSnoozeMs = System.currentTimeMillis() + SmartReminderEngine.DEFAULT_SNOOZE_DURATION_MS + 60_000L
        val afterSnoozeProfile = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = VehicleDateHelper.formatLocalDate(VehicleDateHelper.todayLocalDate(afterSnoozeMs, istZone))
        )
        SmartReminderCoordinator.evaluateAndSchedule(context, afterSnoozeProfile, SmartReminderTrigger.STARTUP, nowEpochMillis = afterSnoozeMs, zoneId = istZone)
        assertEquals(1, SmartReminderCoordinator.snapshot.value.inAppAlertItems.size)
    }

    @Test
    fun flexibleDateParsing_acceptsCommonIndianFormatsAndRejectsInvalidLeapDays() {
        val expected = LocalDate.of(2026, 12, 18)
        assertEquals(expected, VehicleDateHelper.parseLocalDate("18/12/2026"))
        assertEquals(expected, VehicleDateHelper.parseLocalDate("18-12-2026"))
        assertEquals(expected, VehicleDateHelper.parseLocalDate("2026-12-18"))
        assertEquals(expected, VehicleDateHelper.parseLocalDate("18 Dec 2026"))
        assertEquals(expected, VehicleDateHelper.parseLocalDate("18 December 2026"))
        assertEquals(LocalDate.of(2026, 12, 3), VehicleDateHelper.parseLocalDate("3/12/2026"))
        assertEquals(LocalDate.of(2024, 2, 29), VehicleDateHelper.parseLocalDate("29/02/2024"))
        assertNull(VehicleDateHelper.parseLocalDate("29/02/2025"))
        assertNull(VehicleDateHelper.parseLocalDate("31/02/2026"))
    }

    @Test
    fun launcherOverlayAndPage4RcCard_displayCorrectlyAndSupportActions() {
        val dec18Ms = ZonedDateTime.of(2026, 12, 18, 9, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val profile = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = "18/12/2026",
            insuranceExpiryDate = "20/12/2026",
            rcRegistrationExpiryDate = "25/12/2026",
            rcFitnessExpiryDate = "28/12/2026"
        )
        val alerts = SmartReminderEngine.evaluateDueReminders(profile, dec18Ms, istZone)
        var viewedDocId: String? = null
        var snoozedDocId: String? = null

        composeTestRule.setContent {
            AutoDeckTheme {
                Box(
                    modifier = Modifier.size(width = 1024.dp, height = 600.dp)
                ) {
                    VehicleExpiryAlertOverlay(
                        alerts = alerts,
                        visible = true,
                        hasNotificationPermission = true,
                        notificationsBlockedBySystem = false,
                        onViewDocument = { viewedDocId = it.documentId },
                        onRemindMeLater = { snoozedDocId = it.documentId },
                        onRequestNotificationPermission = {},
                        onOpenNotificationSettings = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("expiry_alert_overlay_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("AUTODECK – VEHICLE ALERT").assertIsDisplayed()
        composeTestRule.onNodeWithTag("expiry_alert_status_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Expiry date: 18 December 2026.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("expiry_alert_remind_later_button").performClick()
        assertEquals("doc_puc", snoozedDocId)
        composeTestRule.onNodeWithTag("expiry_alert_view_document_button").performClick()
        assertEquals("doc_puc", viewedDocId)
    }

    @Test
    fun carInformationPage_rendersAllFiveDocumentCategoriesIncludingRcRegistration() {
        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            pucExpiryDate = "18/12/2026",
            insuranceExpiryDate = "20/12/2026",
            rcRegistrationExpiryDate = "25/12/2026",
            rcFitnessExpiryDate = "28/12/2026"
        )
        composeTestRule.setContent {
            AutoDeckTheme {
                Box(
                    modifier = Modifier.size(width = 1280.dp, height = 720.dp)
                ) {
                    CarInformationHomePage(
                        vehicleProfile = profile,
                        onEditVehicleProfile = {},
                        onOpenMaintenance = {},
                        onOpenDocumentCentre = {},
                        onOpenReminderSettings = {},
                        onRenewOrUpdateDocument = {},
                        onAddCustomDocument = {},
                        onImportAttachment = { error("Unused") },
                        onSetDocumentReminderDays = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("car_info_doc_card_doc_insurance").assertExists()
        composeTestRule.onNodeWithTag("car_info_doc_card_doc_puc").assertExists()
        composeTestRule.onNodeWithTag("car_info_doc_card_doc_rc_registration").assertExists()
        composeTestRule.onNodeWithTag("car_info_doc_card_doc_rc_fitness").assertExists()
    }
}
