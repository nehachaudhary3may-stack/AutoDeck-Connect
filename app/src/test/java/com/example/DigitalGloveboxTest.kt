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
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.CoreDocumentKind
import com.example.data.CoreDocumentRecord
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.CustomVehicleDocument
import com.example.data.DigitalGloveboxHelper
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentCategoryFilter
import com.example.data.DocumentFileAvailability
import com.example.data.DocumentHistoryEntry
import com.example.data.DocumentRenewalEngine
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDateHelper
import com.example.data.VehicleDocumentAttachmentStore
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleProfile
import com.example.data.VehicleProfileStorageCodec
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.DocumentCentreScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DigitalGloveboxTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "10:15",
        formattedDate = "Sun, 27/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    @Test
    fun attachmentStore_inspectsAvailableMissingAndInvalidPathsSafely() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = VehicleDocumentAttachmentStore(context)
        val docsDir = File(context.filesDir, "vehicle_documents").apply { mkdirs() }
        val validFile = File(docsDir, "test_insurance.pdf").apply {
            writeBytes(ByteArray(2048) { 1 })
        }
        val emptyFile = File(docsDir, "test_empty.jpg").apply {
            writeBytes(ByteArray(0))
        }
        val missingFile = File(docsDir, "gone.pdf").apply {
            if (exists()) delete()
        }

        try {
            val available = store.inspectAttachment(validFile.absolutePath, "application/pdf")
            assertEquals(DocumentFileAvailability.AVAILABLE, available.availability)
            assertTrue(available.isPdf)
            assertEquals(2048L, available.sizeBytes)

            val emptyCheck = store.inspectAttachment(emptyFile.absolutePath, "image/jpeg")
            assertEquals(DocumentFileAvailability.MISSING_OR_MOVED, emptyCheck.availability)

            val missingCheck = store.inspectAttachment(missingFile.absolutePath, "application/pdf")
            assertEquals(DocumentFileAvailability.MISSING_OR_MOVED, missingCheck.availability)
            assertNull(store.createOpenAttachmentIntent(missingFile.absolutePath, "application/pdf"))

            val outsideCheck = store.inspectAttachment("/tmp/external_untrusted.pdf", "application/pdf")
            assertEquals(DocumentFileAvailability.INVALID_PATH, outsideCheck.availability)
            assertNull(store.createOpenAttachmentIntent("/tmp/external_untrusted.pdf", "application/pdf"))

            val noneCheck = store.inspectAttachment("", "")
            assertEquals(DocumentFileAvailability.NO_ATTACHMENT, noneCheck.availability)
        } finally {
            validFile.delete()
            emptyFile.delete()
        }
    }

    @Test
    fun serviceReceiptsAndAttachmentUpdates_preserveVehicleCareRecordsAndHistoryRefs() {
        val nowMillis = VehicleDateHelper.parseToUtcMillis("27/12/2026")!!
        val sharedOldPath = "/data/user/0/com.example/files/vehicle_documents/old_puc.pdf"
        val profile = VehicleProfile(
            isConfigured = true,
            pucExpiryDate = "10/06/2027",
            pucRecord = CoreDocumentRecord(
                documentNumber = "PUC-100",
                issueDate = "10/12/2026",
                attachmentName = "old_puc.pdf",
                attachmentLocalPath = sharedOldPath,
                attachmentMimeType = "application/pdf"
            ),
            customDocuments = listOf(
                CustomVehicleDocument(
                    id = "rcpt_custom_1",
                    documentName = "Wheel Alignment Receipt",
                    issueDate = "01/12/2026",
                    categoryKey = DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                )
            ),
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "m1",
                    title = "30,000 km Periodic Service",
                    serviceDate = "15/11/2026",
                    odometerKm = 30120,
                    entryType = VehicleMaintenanceEntryType.SERVICE,
                    serviceCenter = "Hyundai Authorized Pune",
                    costAmount = "₹6,500",
                    invoiceAttachmentName = "service_30k.pdf",
                    invoiceAttachmentLocalPath = "/data/user/0/com.example/files/vehicle_documents/service_30k.pdf"
                ),
                VehicleMaintenanceRecord(
                    id = "m2",
                    title = "Wiper Replacement",
                    serviceDate = "01/10/2026",
                    odometerKm = 29500,
                    entryType = VehicleMaintenanceEntryType.REPAIR
                )
            ),
            documentHistory = listOf(
                DocumentHistoryEntry(
                    id = "h1",
                    documentId = "doc_puc",
                    documentTitle = "PUC Certificate",
                    attachmentName = "old_puc.pdf",
                    attachmentLocalPath = sharedOldPath
                )
            )
        )

        // Codec round-trips categoryKey on CustomVehicleDocument
        val decoded = VehicleProfileStorageCodec.decode(VehicleProfileStorageCodec.encode(profile))
        assertEquals(
            DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT,
            decoded.customDocuments.first().categoryKey
        )

        // Only maintenance records with invoices appear as linked service receipts (no duplication)
        val links = DigitalGloveboxHelper.buildServiceReceiptLinks(profile)
        assertEquals(1, links.size)
        assertTrue(links.first().isServiceReceiptLink)
        assertEquals(DocumentCategoryFilter.SERVICE_RECEIPTS, links.first().categoryFilter)
        assertEquals("service_30k.pdf", links.first().attachmentName)

        // Standalone custom service receipt maps to SERVICE_RECEIPTS
        val summary = VehicleCareHealthCalculator.computeSummary(profile, nowUtcMillis = nowMillis)
        val customRcpt = summary.trackedDocuments.first { it.customDocId == "rcpt_custom_1" }
        assertEquals(DocumentCategoryFilter.SERVICE_RECEIPTS, customRcpt.categoryFilter)

        // Removing attachment from linked service receipt keeps the maintenance record intact
        val afterReceiptRemove = DocumentRenewalEngine.updateAttachmentOnly(
            profile = profile,
            target = links.first(),
            attachmentName = "",
            attachmentLocalPath = "",
            attachmentMimeType = ""
        )
        assertEquals(2, afterReceiptRemove.maintenanceRecords.size)
        assertEquals("", afterReceiptRemove.maintenanceRecords.first { it.id == "m1" }.invoiceAttachmentName)

        // Removing attachment from PUC keeps expiry date & keeps old file referenced by history
        val pucDoc = summary.trackedDocuments.first { it.coreKind == CoreDocumentKind.PUC }
        val afterPucRemove = DocumentRenewalEngine.updateAttachmentOnly(
            profile = profile,
            target = pucDoc,
            attachmentName = "",
            attachmentLocalPath = "",
            attachmentMimeType = ""
        )
        assertEquals("10/06/2027", afterPucRemove.pucExpiryDate)
        assertEquals("", afterPucRemove.pucRecord.attachmentName)
        assertTrue(DocumentRenewalEngine.isAttachmentPathReferenced(afterPucRemove, sharedOldPath))
        assertFalse(
            DocumentRenewalEngine.isAttachmentPathReferenced(
                afterPucRemove,
                "/data/user/0/com.example/files/vehicle_documents/unreferenced.pdf"
            )
        )
    }

    @Test
    fun digitalGlovebox_showsServiceReceiptsHandlesMissingFilePreviewAndConfirmsRemove() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val docsDir = File(context.filesDir, "vehicle_documents").apply { mkdirs() }
        val missingPath = File(docsDir, "missing_puc_scan.pdf").apply {
            if (exists()) delete()
        }.absolutePath

        var removedDoc: TrackedVehicleDocument? = null
        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            pucExpiryDate = "10/06/2027",
            pucRecord = CoreDocumentRecord(
                documentNumber = "PUC-MISS-01",
                issueDate = "10/12/2026",
                attachmentName = "missing_puc_scan.pdf",
                attachmentLocalPath = missingPath,
                attachmentMimeType = "application/pdf"
            ),
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "m10",
                    title = "Annual Service Invoice",
                    serviceDate = "20/11/2026",
                    odometerKm = 31000,
                    serviceCenter = "Creta Service Centre",
                    costAmount = "₹5,200",
                    invoiceAttachmentName = "annual_invoice.pdf",
                    invoiceAttachmentLocalPath = missingPath
                )
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DocumentCentreScreen(
                        systemStatus = sampleSystemStatus,
                        vehicleProfile = profile,
                        onBack = {},
                        onBluetoothClick = {},
                        onLauncherSettingsClick = {},
                        onRenewOrUpdateDocument = {},
                        onAddCustomDocument = { _: CustomDocumentCreationSubmission -> },
                        onDeleteCustomDocument = {},
                        onImportAttachment = { DocumentAttachmentImportResult.Error("none") },
                        onRemoveAttachment = { removedDoc = it }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("glovebox_overview_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("glovebox_missing_count_badge").assertIsDisplayed()

        // Filter to Service Receipts shows the linked Vehicle Care receipt (not duplicated)
        composeTestRule.onNodeWithTag("doc_centre_filter_service_receipts").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_centre_card_svc_receipt_m10").assertIsDisplayed()
        composeTestRule.onNodeWithText("Annual Service Invoice").assertIsDisplayed()

        // Switch back to All and inspect missing PUC file preview
        composeTestRule.onNodeWithTag("doc_centre_filter_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_centre_grid")
            .performScrollToNode(hasTestTag("doc_centre_card_doc_puc"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_centre_view_file_doc_puc").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_attachment_open_external_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("doc_attachment_missing_banner").performScrollTo().assertIsDisplayed()

        // Remove action from preview opens confirmation dialog
        composeTestRule.onNodeWithTag("doc_attachment_remove_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("glovebox_confirm_remove_file_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("doc_puc", removedDoc?.id)
    }
}
