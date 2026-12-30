package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.CoreDocumentKind
import com.example.data.CoreDocumentRecord
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.CustomVehicleDocument
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentExpiryStatus
import com.example.data.DocumentHistoryEntry
import com.example.data.DocumentRenewalEngine
import com.example.data.DocumentRenewalSubmission
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.data.VehicleProfileStorageCodec
import com.example.data.VehicleReminder
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.DocumentCentreScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DocumentCentreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "14:20",
        formattedDate = "Thu, 17/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    @Test
    fun renewalEngine_requiresUserConfirmationAndNeverAutoExtendsDates() {
        val nowMillis = VehicleDateHelper.parseToUtcMillis("17/12/2026")!!
        val profile = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = "01/12/2026"
        )
        val summary = VehicleCareHealthCalculator.computeSummary(profile, nowUtcMillis = nowMillis)
        val pucDoc = summary.trackedDocuments.first { it.coreKind == CoreDocumentKind.PUC }

        assertThrows(IllegalArgumentException::class.java) {
            DocumentRenewalEngine.applyRenewal(
                profile = profile,
                submission = DocumentRenewalSubmission(
                    targetDocument = pucDoc,
                    previousExpiryDate = "01/12/2026",
                    newIssueDate = "17/12/2026",
                    newExpiryDate = "17/06/2027",
                    newDocumentNumber = "PUC-9988",
                    attachmentName = "",
                    attachmentLocalPath = "",
                    attachmentMimeType = "",
                    notes = "",
                    userConfirmedExpiryUpdate = false
                ),
                nowUtcMillis = nowMillis
            )
        }
    }

    @Test
    fun renewalEngine_updatesRecordPreservesHistoryRecalculatesRemindersAndRemovesObsoleteAlerts() {
        val nowMillis = VehicleDateHelper.parseToUtcMillis("17/12/2026")!!
        val initialProfile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            pucExpiryDate = "01/12/2026", // EXPIRED -> obsolete alert
            pucRecord = CoreDocumentRecord(
                documentNumber = "PUC-OLD-01",
                issueDate = "01/06/2026"
            ),
            insuranceExpiryDate = "28/12/2026", // EXPIRING_SOON
            reminders = listOf(
                VehicleReminder(
                    id = "doc_rem_doc_puc",
                    title = "PUC Certificate expired — renew now",
                    dueDate = "01/12/2026",
                    category = "Compliance",
                    isCompleted = false,
                    linkedDocumentId = "doc_puc"
                ),
                VehicleReminder(
                    id = "default_rem_3",
                    title = "PUC & Insurance Renewal Check",
                    dueDate = "Annual Check",
                    category = "Compliance",
                    isCompleted = false
                ),
                VehicleReminder(
                    id = "service_rem_1",
                    title = "30,000 km Periodic Service",
                    dueDate = "Every 10,000 km",
                    category = "Service"
                )
            )
        )

        val beforeSummary = VehicleCareHealthCalculator.computeSummary(initialProfile, nowUtcMillis = nowMillis)
        assertTrue(beforeSummary.activeAlerts.any { it.documentId == "doc_puc" })

        val pucDoc = beforeSummary.trackedDocuments.first { it.coreKind == CoreDocumentKind.PUC }
        val renewedProfile = DocumentRenewalEngine.applyRenewal(
            profile = initialProfile,
            submission = DocumentRenewalSubmission(
                targetDocument = pucDoc,
                previousExpiryDate = "01/12/2026",
                newIssueDate = "17/12/2026",
                newExpiryDate = "17/06/2027",
                newDocumentNumber = "PUC-MH12-2027",
                attachmentName = "puc_certificate_2027.pdf",
                attachmentLocalPath = "/data/user/0/com.example/files/vehicle_documents/puc_certificate_2027.pdf",
                attachmentMimeType = "application/pdf",
                notes = "Authorized emission testing centre Pune",
                userConfirmedExpiryUpdate = true
            ),
            nowUtcMillis = nowMillis
        )

        // Record updated with new validity period
        val afterSummary = VehicleCareHealthCalculator.computeSummary(renewedProfile, nowUtcMillis = nowMillis)
        val updatedPuc = afterSummary.trackedDocuments.first { it.coreKind == CoreDocumentKind.PUC }
        assertEquals(DocumentExpiryStatus.VALID, updatedPuc.status)
        assertEquals("17/12/2026", updatedPuc.issueDate)
        assertEquals("17/06/2027", updatedPuc.expiryDate)
        assertEquals("17/12/2026 → 17/06/2027", updatedPuc.validityPeriodText)
        assertEquals("PUC-MH12-2027", updatedPuc.documentNumber)
        assertEquals("puc_certificate_2027.pdf", updatedPuc.attachmentName)

        // Obsolete PUC alert removed from activeAlerts and reminder list recalculated
        assertFalse(afterSummary.activeAlerts.any { it.documentId == "doc_puc" })
        assertTrue(afterSummary.activeAlerts.any { it.documentId == "doc_insurance" })
        assertFalse(renewedProfile.reminders.any { it.dueDate == "01/12/2026" })
        assertFalse(renewedProfile.reminders.any { it.id == "default_rem_3" })
        val pucReminder = renewedProfile.reminders.first { it.linkedDocumentId == "doc_puc" }
        assertEquals("17/06/2027", pucReminder.dueDate)
        assertEquals("PUC Certificate renewal due", pucReminder.title)

        // History preserved
        assertEquals(1, renewedProfile.documentHistory.size)
        val hist = renewedProfile.documentHistory.first()
        assertEquals("01/12/2026", hist.previousExpiryDate)
        assertEquals("PUC-OLD-01", hist.previousDocumentNumber)
        assertEquals("17/06/2027", hist.newExpiryDate)
        assertEquals("PUC-MH12-2027", hist.newDocumentNumber)

        // Codec round-trips all metadata & history cleanly
        val decoded = VehicleProfileStorageCodec.decode(VehicleProfileStorageCodec.encode(renewedProfile))
        assertEquals(renewedProfile.pucRecord, decoded.pucRecord)
        assertEquals(renewedProfile.documentHistory, decoded.documentHistory)
    }

    @Test
    fun documentCentreScreen_displaysAllCategoriesActionButtonsAndCompletesRenewalForm() {
        var submittedRenewal: DocumentRenewalSubmission? = null

        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "E",
            manufacturingYear = "2020",
            registrationNumber = "MH12DE2020",
            registrationDate = "10/08/2020",
            pucExpiryDate = "01/12/2026",
            pucRecord = CoreDocumentRecord(
                documentNumber = "PUC-OLD-77",
                issueDate = "01/06/2026",
                attachmentName = "puc_old.jpg",
                attachmentLocalPath = "/tmp/puc_old.jpg",
                attachmentMimeType = "image/jpeg"
            ),
            insuranceExpiryDate = "10/09/2027",
            insuranceRecord = CoreDocumentRecord(
                documentNumber = "POL-ICICI-441",
                issueDate = "11/09/2026"
            ),
            rcFitnessExpiryDate = "09/08/2035",
            rcFitnessRecord = CoreDocumentRecord(
                documentNumber = "FIT-MH12-2020",
                issueDate = "10/08/2020"
            ),
            customDocuments = listOf(
                CustomVehicleDocument(
                    id = "c1",
                    documentName = "FASTag",
                    issueDate = "01/01/2024",
                    expiryDate = "31/12/2029",
                    documentNumber = "FT-88991"
                )
            ),
            documentHistory = listOf(
                DocumentHistoryEntry(
                    id = "h1",
                    documentId = "doc_insurance",
                    documentTitle = "Vehicle Insurance",
                    categoryKey = "Insurance",
                    actionType = "RENEWAL",
                    previousExpiryDate = "10/09/2026",
                    newIssueDate = "11/09/2026",
                    newExpiryDate = "10/09/2027",
                    previousDocumentNumber = "POL-OLD-440",
                    newDocumentNumber = "POL-ICICI-441",
                    notes = "Comprehensive zero-dep",
                    recordedAtEpochMs = 1_789_000_000_000L
                )
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DocumentCentreScreen(
                        systemStatus = sampleSystemStatus,
                        vehicleProfile = profile,
                        onBack = {},
                        onBluetoothClick = {},
                        onLauncherSettingsClick = {},
                        onRenewOrUpdateDocument = { submittedRenewal = it },
                        onAddCustomDocument = { _: CustomDocumentCreationSubmission -> },
                        onDeleteCustomDocument = {},
                        onImportAttachment = { DocumentAttachmentImportResult.Error("none") }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("document_centre_screen").assertIsDisplayed()

        // Verify 5 individual action buttons
        composeTestRule.onNodeWithTag("doc_centre_btn_renew_puc").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_centre_btn_renew_insurance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_centre_btn_update_rc").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_centre_btn_update_rc_fitness").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_centre_btn_add_document").assertIsDisplayed()

        // Verify core document cards & key metadata rendered
        composeTestRule.onNodeWithTag("doc_centre_card_doc_puc").assertIsDisplayed()
        composeTestRule.onNodeWithText("PUC-OLD-77").assertIsDisplayed()
        composeTestRule.onNodeWithText("puc_old.jpg").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_centre_grid")
            .performScrollToNode(hasTestTag("doc_centre_card_doc_rc_registration"))
        composeTestRule.onNodeWithTag("doc_centre_card_doc_rc_registration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("doc_centre_grid")
            .performScrollToNode(hasTestTag("doc_centre_card_doc_puc"))

        // Press RENEW PUC -> open renewal form
        composeTestRule.onNodeWithTag("doc_centre_btn_renew_puc").performClick()
        composeTestRule.waitForIdle()

        // Save button must be disabled before explicit new expiry date & confirmation
        composeTestRule.onNodeWithTag("doc_renewal_save_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("doc_renewal_new_issue_input").performScrollTo().performTextInput("17/12/2026")
        composeTestRule.onNodeWithTag("doc_renewal_new_expiry_input").performScrollTo().performTextInput("17/06/2027")
        composeTestRule.onNodeWithTag("doc_renewal_new_number_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("doc_renewal_new_number_input").performTextInput("PUC-NEW-2027")
        composeTestRule.onNodeWithTag("doc_renewal_notes_input").performScrollTo().performTextInput("Creta E emission pass")
        composeTestRule.onNodeWithTag("doc_renewal_confirm_checkbox").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("doc_renewal_save_button").performClick()
        composeTestRule.waitForIdle()

        val result = submittedRenewal!!
        assertEquals("01/12/2026", result.previousExpiryDate)
        assertEquals("17/12/2026", result.newIssueDate)
        assertEquals("17/06/2027", result.newExpiryDate)
        assertEquals("PUC-NEW-2027", result.newDocumentNumber)
        assertEquals("Creta E emission pass", result.notes)
        assertTrue(result.userConfirmedExpiryUpdate)

        composeTestRule.onNodeWithTag("doc_centre_renewal_banner").assertIsDisplayed()

        // Verify ADD DOCUMENT dialog also works
        composeTestRule.onNodeWithTag("doc_centre_btn_add_document").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_add_name_input").performScrollTo().performTextInput("Road Tax")
        composeTestRule.onNodeWithTag("doc_add_expiry_input").performScrollTo().performTextInput("15/08/2035")
        composeTestRule.onNodeWithTag("doc_add_confirm_checkbox").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_add_save_button").performClick()
        composeTestRule.waitForIdle()

        // Check History tab
        composeTestRule.onNodeWithTag("doc_centre_tab_history").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_centre_history_list").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comprehensive zero-dep", substring = true).assertIsDisplayed()
    }
}
