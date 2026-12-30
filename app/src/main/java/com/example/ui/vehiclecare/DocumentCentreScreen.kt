package com.example.ui.vehiclecare

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CoreDocumentKind
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.DigitalGloveboxHelper
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentCategoryFilter
import com.example.data.DocumentExpiryStatus
import com.example.data.DocumentFileAvailability
import com.example.data.DocumentFileInspection
import com.example.data.DocumentHistoryEntry
import com.example.data.DocumentRenewalSubmission
import com.example.data.FuelMileageRecord
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareExportFormatter
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleCareOverallStatus
import com.example.data.VehicleCareSummary
import com.example.data.VehicleDateHelper
import com.example.data.VehicleDocumentAttachmentStore
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleProfile
import com.example.reminders.SmartReminderSnapshot
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.components.OemTopStatusBar
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

private enum class DocumentCentreTab {
    DOCUMENTS,
    HISTORY
}

private data class AttachmentPreviewTarget(
    val name: String,
    val localPath: String,
    val mimeType: String,
    val sourceDocument: TrackedVehicleDocument? = null
)

@Composable
fun DocumentCentreScreen(
    systemStatus: SystemStatusState,
    vehicleProfile: VehicleProfile,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    onLauncherSettingsClick: () -> Unit,
    onRenewOrUpdateDocument: (DocumentRenewalSubmission) -> Unit,
    onAddCustomDocument: (CustomDocumentCreationSubmission) -> Unit,
    onDeleteCustomDocument: (String) -> Unit,
    onImportAttachment: suspend (Uri) -> DocumentAttachmentImportResult,
    modifier: Modifier = Modifier,
    reminderSnapshot: SmartReminderSnapshot = SmartReminderSnapshot(),
    hasNotificationPermission: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    onCheckRemindersNow: () -> Unit = {},
    onSetDocumentReminderDays: (documentId: String, days: Int?) -> Unit = { _, _ -> },
    mileageRecords: List<FuelMileageRecord> = emptyList(),
    budgetExpenses: List<VehicleExpenseRecord> = emptyList(),
    onReplaceAttachment: (TrackedVehicleDocument, DocumentAttachmentImportResult.Success) -> Unit = { _, _ -> },
    onRemoveAttachment: (TrackedVehicleDocument) -> Unit = {},
    onOpenVehicleCareMaintenance: () -> Unit = {}
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val attachmentStore = remember(context) { VehicleDocumentAttachmentStore(context) }

    val summary = remember(vehicleProfile) {
        VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
    }
    val serviceReceiptLinks = remember(vehicleProfile.maintenanceRecords) {
        DigitalGloveboxHelper.buildServiceReceiptLinks(vehicleProfile)
    }
    val allGloveboxDocuments = remember(summary.trackedDocuments, serviceReceiptLinks) {
        summary.trackedDocuments + serviceReceiptLinks
    }

    var activeTab by remember { mutableStateOf(DocumentCentreTab.DOCUMENTS) }
    var selectedFilter by remember { mutableStateOf(DocumentCategoryFilter.ALL) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(selectedFilter) {
        gridState.scrollToItem(0)
    }
    var renewalTargetDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var reminderTargetDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var pendingReplaceDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var pendingRemoveAttachmentDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var pendingDeleteDoc by remember { mutableStateOf<TrackedVehicleDocument?>(null) }
    var showAddDocDialog by remember { mutableStateOf(false) }
    var addDialogInitialCategory by remember { mutableStateOf("") }
    var attachmentPreview by remember { mutableStateOf<AttachmentPreviewTarget?>(null) }
    var lastUpdatedBanner by remember { mutableStateOf<String?>(null) }
    var lastErrorBanner by remember { mutableStateOf<String?>(null) }
    var fileInspectionVersion by remember { mutableStateOf(0) }

    val fileInspections = remember(allGloveboxDocuments, fileInspectionVersion) {
        allGloveboxDocuments.associate { doc ->
            doc.id to attachmentStore.inspectAttachment(doc.attachmentLocalPath, doc.attachmentMimeType)
        }
    }
    val attachedAvailableCount = remember(fileInspections) {
        fileInspections.values.count { it.isAvailable }
    }
    val missingFileCount = remember(allGloveboxDocuments, fileInspections) {
        allGloveboxDocuments.count { doc ->
            doc.hasAttachment && fileInspections[doc.id]?.isAvailable == false
        }
    }
    val totalStoredBytes = remember(allGloveboxDocuments, fileInspections) {
        val seenPaths = mutableSetOf<String>()
        allGloveboxDocuments.sumOf { doc ->
            val insp = fileInspections[doc.id]
            if (insp?.isAvailable == true && seenPaths.add(doc.attachmentLocalPath)) insp.sizeBytes else 0L
        }
    }

    val replaceFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingReplaceDoc
        pendingReplaceDoc = null
        if (uri != null && target != null) {
            scope.launch {
                when (val result = onImportAttachment(uri)) {
                    is DocumentAttachmentImportResult.Success -> {
                        onReplaceAttachment(target, result)
                        fileInspectionVersion += 1
                        lastErrorBanner = null
                        lastUpdatedBanner = context.getString(R.string.glovebox_file_replaced_banner, target.title)
                    }
                    is DocumentAttachmentImportResult.Error -> {
                        lastErrorBanner = context.getString(R.string.doc_attachment_import_error, result.message)
                    }
                }
            }
        }
    }

    val exportFileName = remember { "autodeck_glovebox_backup_${LocalDate.now()}.json" }
    val backupSuccessFmt = stringResource(R.string.doc_centre_export_success)
    val backupErrorText = stringResource(R.string.doc_centre_export_error)
    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri ->
        if (targetUri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = VehicleCareExportFormatter.buildGloveboxBackupJson(
                            profile = vehicleProfile,
                            mileageRecords = mileageRecords,
                            budgetExpenses = budgetExpenses
                        )
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: return@runCatching false
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    lastErrorBanner = null
                    lastUpdatedBanner = backupSuccessFmt.format(exportFileName)
                } else {
                    lastErrorBanner = backupErrorText
                }
            }
        }
    }

    val pucDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.PUC }
    }
    val insuranceDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.INSURANCE }
    }
    val rcRegDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.RC_REGISTRATION }
    }
    val rcFitnessDoc = remember(summary.trackedDocuments) {
        summary.trackedDocuments.firstOrNull { it.coreKind == CoreDocumentKind.RC_FITNESS }
    }

    val filteredDocuments = remember(allGloveboxDocuments, selectedFilter) {
        if (selectedFilter == DocumentCategoryFilter.ALL) {
            allGloveboxDocuments
        } else {
            allGloveboxDocuments.filter { it.categoryFilter == selectedFilter }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("document_centre_screen")
    ) {
        ThemeDecorativeBackground(
            palette = palette,
            intensity = 0.6f,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            OemTopStatusBar(
                systemStatus = systemStatus,
                onHomeClick = onBack,
                onLauncherSettingsClick = onLauncherSettingsClick,
                onBluetoothClick = onBluetoothClick,
                isHomeHighlighted = false
            )

            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("doc_centre_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.doc_centre_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.vehicleName} • ${stringResource(R.string.doc_centre_subtitle)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == DocumentCentreTab.DOCUMENTS,
                        onClick = {
                            playUiClick()
                            activeTab = DocumentCentreTab.DOCUMENTS
                        },
                        label = { Text(text = stringResource(R.string.doc_centre_tab_documents)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_tab_documents")
                    )
                    FilterChip(
                        selected = activeTab == DocumentCentreTab.HISTORY,
                        onClick = {
                            playUiClick()
                            activeTab = DocumentCentreTab.HISTORY
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.history(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    R.string.doc_centre_tab_history,
                                    vehicleProfile.documentHistory.size
                                )
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_tab_history")
                    )
                }
            }

            // 5 Individual Primary Action Buttons Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryDocumentActionButton(
                    label = stringResource(R.string.doc_centre_action_renew_puc),
                    icon = AutoDeckKiaNavGlyphs.shield(filled = true),
                    isAlert = pucDoc?.status in setOf(
                        DocumentExpiryStatus.EXPIRED,
                        DocumentExpiryStatus.EXPIRES_TODAY,
                        DocumentExpiryStatus.EXPIRING_SOON
                    ),
                    onClick = {
                        playUiClick()
                        if (pucDoc != null) renewalTargetDoc = pucDoc
                    },
                    testTag = "doc_centre_btn_renew_puc"
                )
                PrimaryDocumentActionButton(
                    label = stringResource(R.string.doc_centre_action_renew_insurance),
                    icon = AutoDeckKiaNavGlyphs.shield(),
                    isAlert = insuranceDoc?.status in setOf(
                        DocumentExpiryStatus.EXPIRED,
                        DocumentExpiryStatus.EXPIRES_TODAY,
                        DocumentExpiryStatus.EXPIRING_SOON
                    ),
                    onClick = {
                        playUiClick()
                        if (insuranceDoc != null) renewalTargetDoc = insuranceDoc
                    },
                    testTag = "doc_centre_btn_renew_insurance"
                )
                PrimaryDocumentActionButton(
                    label = stringResource(R.string.doc_centre_action_update_rc),
                    icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                    isAlert = rcRegDoc?.status in setOf(
                        DocumentExpiryStatus.EXPIRED,
                        DocumentExpiryStatus.EXPIRES_TODAY,
                        DocumentExpiryStatus.EXPIRING_SOON
                    ),
                    onClick = {
                        playUiClick()
                        if (rcRegDoc != null) renewalTargetDoc = rcRegDoc
                    },
                    testTag = "doc_centre_btn_update_rc"
                )
                PrimaryDocumentActionButton(
                    label = stringResource(R.string.doc_centre_action_update_rc_fitness),
                    icon = AutoDeckKiaVehicleMediaGlyphs.document(),
                    isAlert = rcFitnessDoc?.status in setOf(
                        DocumentExpiryStatus.EXPIRED,
                        DocumentExpiryStatus.EXPIRES_TODAY,
                        DocumentExpiryStatus.EXPIRING_SOON
                    ),
                    onClick = {
                        playUiClick()
                        if (rcFitnessDoc != null) renewalTargetDoc = rcFitnessDoc
                    },
                    testTag = "doc_centre_btn_update_rc_fitness"
                )
                Button(
                    onClick = {
                        playUiClick()
                        addDialogInitialCategory = if (selectedFilter == DocumentCategoryFilter.SERVICE_RECEIPTS) {
                            DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                        } else {
                            ""
                        }
                        showAddDocDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .testTag("doc_centre_btn_add_document")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.doc_centre_action_add_document),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        backupLauncher.launch(exportFileName)
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .testTag("doc_centre_export_backup_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.doc_centre_export_backup),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1
                    )
                }
            }

            // Last Renewal Confirmation Banner (displays new validity period right after saving)
            lastUpdatedBanner?.let { bannerText ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.statusGreen.copy(alpha = 0.16f))
                        .border(BorderStroke(1.dp, palette.statusGreen.copy(alpha = 0.55f)), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("doc_centre_renewal_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                        contentDescription = null,
                        tint = palette.statusGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            lastErrorBanner?.let { errorText ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.errorCoral.copy(alpha = 0.16f))
                        .border(BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.55f)), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("doc_centre_error_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.close(),
                        contentDescription = null,
                        tint = palette.errorCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { lastErrorBanner = null },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = stringResource(R.string.doc_attachment_close),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Active Expiry Alerts + Overall Health Bar
            DocumentAlertsSummaryStrip(
                summary = summary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )

            // Combined compact Reminders & Glovebox Storage row (saves vertical space on 720dp head units)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                if (maxWidth >= 820.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SmartReminderStatusStrip(
                            reminderSnapshot = reminderSnapshot,
                            remindersEnabled = vehicleProfile.globalExpiryRemindersEnabled,
                            defaultLeadDays = vehicleProfile.defaultReminderDaysBefore,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = {
                                playUiClick()
                                onRequestNotificationPermission()
                            },
                            onCheckRemindersNow = {
                                playUiClick()
                                onCheckRemindersNow()
                            },
                            modifier = Modifier.weight(1.05f)
                        )
                        GloveboxOverviewStrip(
                            attachedAvailableCount = attachedAvailableCount,
                            missingFileCount = missingFileCount,
                            linkedReceiptsCount = serviceReceiptLinks.size,
                            totalBytes = totalStoredBytes,
                            onOpenMaintenanceClick = onOpenVehicleCareMaintenance,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SmartReminderStatusStrip(
                            reminderSnapshot = reminderSnapshot,
                            remindersEnabled = vehicleProfile.globalExpiryRemindersEnabled,
                            defaultLeadDays = vehicleProfile.defaultReminderDaysBefore,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = {
                                playUiClick()
                                onRequestNotificationPermission()
                            },
                            onCheckRemindersNow = {
                                playUiClick()
                                onCheckRemindersNow()
                            }
                        )
                        GloveboxOverviewStrip(
                            attachedAvailableCount = attachedAvailableCount,
                            missingFileCount = missingFileCount,
                            linkedReceiptsCount = serviceReceiptLinks.size,
                            totalBytes = totalStoredBytes,
                            onOpenMaintenanceClick = onOpenVehicleCareMaintenance
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                val twoColumns = maxWidth >= 820.dp
                if (activeTab == DocumentCentreTab.DOCUMENTS) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                    ) {
                        // Category Filter Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DocumentCategoryFilter.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedFilter == cat,
                                    onClick = {
                                        playUiClick()
                                        selectedFilter = cat
                                    },
                                    label = { Text(text = cat.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accentContainer,
                                        selectedLabelColor = palette.textPrimary
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("doc_centre_filter_${cat.name.lowercase()}")
                                )
                            }
                        }

                        if (filteredDocuments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val isReceipts = selectedFilter == DocumentCategoryFilter.SERVICE_RECEIPTS
                                GloveboxEmptyCategoryCard(
                                    title = stringResource(
                                        if (isReceipts) R.string.glovebox_service_receipt_empty_title
                                        else R.string.glovebox_custom_empty_title
                                    ),
                                    description = stringResource(
                                        if (isReceipts) R.string.glovebox_service_receipt_empty_desc
                                        else R.string.glovebox_custom_empty_desc
                                    ),
                                    actionLabel = stringResource(
                                        if (isReceipts) R.string.glovebox_cat_service_receipt
                                        else R.string.doc_centre_action_add_document
                                    ),
                                    onActionClick = {
                                        addDialogInitialCategory = if (isReceipts) {
                                            DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                                        } else {
                                            ""
                                        }
                                        showAddDocDialog = true
                                    },
                                    testTag = if (isReceipts) "glovebox_empty_receipts_card" else "glovebox_empty_custom_card"
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Fixed(if (twoColumns) 2 else 1),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("doc_centre_grid")
                            ) {
                                items(filteredDocuments, key = { it.id }) { doc ->
                                    val inspection = fileInspections[doc.id]
                                        ?: DocumentFileInspection(DocumentFileAvailability.NO_ATTACHMENT)
                                    DocumentCentreItemCard(
                                        document = doc,
                                        fileInspection = inspection,
                                        remindersEnabledGlobally = vehicleProfile.globalExpiryRemindersEnabled,
                                        historyCount = vehicleProfile.documentHistory.count { it.documentId == doc.id },
                                        onRenewClick = {
                                            playUiClick()
                                            renewalTargetDoc = doc
                                        },
                                        onReminderDaysClick = {
                                            playUiClick()
                                            reminderTargetDoc = doc
                                        },
                                        onViewAttachment = {
                                            playUiClick()
                                            attachmentPreview = AttachmentPreviewTarget(
                                                name = doc.attachmentName,
                                                localPath = doc.attachmentLocalPath,
                                                mimeType = doc.attachmentMimeType,
                                                sourceDocument = doc
                                            )
                                        },
                                        onAttachOrReplaceFile = {
                                            playUiClick()
                                            pendingReplaceDoc = doc
                                            replaceFileLauncher.launch(
                                                arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                                            )
                                        },
                                        onRemoveAttachment = {
                                            playUiClick()
                                            pendingRemoveAttachmentDoc = doc
                                        },
                                        onDeleteCustom = {
                                            playUiClick()
                                            pendingDeleteDoc = doc
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    DocumentHistoryPane(
                        historyEntries = vehicleProfile.documentHistory,
                        onViewAttachment = { entry ->
                            playUiClick()
                            attachmentPreview = AttachmentPreviewTarget(
                                name = entry.attachmentName,
                                localPath = entry.attachmentLocalPath,
                                mimeType = ""
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    renewalTargetDoc?.let { target ->
        DocumentRenewalDialog(
            document = target,
            onImportAttachment = onImportAttachment,
            onDismiss = { renewalTargetDoc = null },
            onConfirmRenewal = { submission ->
                onRenewOrUpdateDocument(submission)
                fileInspectionVersion += 1
                val validity = VehicleCareHealthCalculator.formatValidityPeriod(
                    submission.newIssueDate,
                    submission.newExpiryDate
                )
                lastErrorBanner = null
                lastUpdatedBanner = "Updated ${target.title} • Validity: $validity • Reminders recalculated"
                renewalTargetDoc = null
            }
        )
    }

    if (showAddDocDialog) {
        AddTrackedDocumentDialog(
            initialCategoryKey = addDialogInitialCategory,
            onImportAttachment = onImportAttachment,
            onDismiss = { showAddDocDialog = false },
            onAddDocument = { submission ->
                onAddCustomDocument(submission)
                fileInspectionVersion += 1
                val validity = VehicleCareHealthCalculator.formatValidityPeriod(
                    submission.issueDate,
                    submission.expiryDate
                )
                lastErrorBanner = null
                lastUpdatedBanner = "Added ${submission.documentName} • Validity: $validity • Reminders updated"
                showAddDocDialog = false
            }
        )
    }

    attachmentPreview?.let { target ->
        val srcDoc = target.sourceDocument
        DocumentAttachmentPreviewDialog(
            attachmentName = target.name,
            localPath = target.localPath,
            mimeType = target.mimeType,
            onDismiss = { attachmentPreview = null },
            onReplaceClick = if (srcDoc != null) {
                {
                    attachmentPreview = null
                    pendingReplaceDoc = srcDoc
                    replaceFileLauncher.launch(
                        arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                    )
                }
            } else null,
            onRemoveClick = if (srcDoc != null && srcDoc.hasAttachment) {
                {
                    attachmentPreview = null
                    pendingRemoveAttachmentDoc = srcDoc
                }
            } else null
        )
    }

    pendingRemoveAttachmentDoc?.let { doc ->
        ConfirmRemoveAttachmentDialog(
            document = doc,
            onDismiss = { pendingRemoveAttachmentDoc = null },
            onConfirm = {
                onRemoveAttachment(doc)
                fileInspectionVersion += 1
                lastErrorBanner = null
                lastUpdatedBanner = context.getString(R.string.glovebox_file_removed_banner, doc.title)
                pendingRemoveAttachmentDoc = null
            }
        )
    }

    pendingDeleteDoc?.let { doc ->
        ConfirmDeleteDocumentDialog(
            document = doc,
            onDismiss = { pendingDeleteDoc = null },
            onConfirm = {
                doc.customDocId?.let(onDeleteCustomDocument)
                fileInspectionVersion += 1
                pendingDeleteDoc = null
            }
        )
    }

    reminderTargetDoc?.let { doc ->
        ReminderDaysPickerDialog(
            title = doc.title,
            currentDays = doc.reminderDaysBefore,
            defaultFallbackDays = vehicleProfile.defaultReminderDaysBefore,
            onDismiss = { reminderTargetDoc = null },
            onSaveDays = { chosenDays ->
                onSetDocumentReminderDays(doc.id, chosenDays)
                reminderTargetDoc = null
            }
        )
    }
}

@Composable
private fun PrimaryDocumentActionButton(
    label: String,
    icon: ImageVector,
    isAlert: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    val borderColor = if (isAlert) palette.warningAmber else palette.accent.copy(alpha = 0.7f)
    val containerColor = if (isAlert) palette.warningAmber.copy(alpha = 0.14f) else palette.panelElevated.copy(alpha = 0.7f)
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = palette.textPrimary
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isAlert) palette.warningAmber else palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}

@Composable
private fun DocumentAlertsSummaryStrip(
    summary: VehicleCareSummary,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val (statusLabel, statusColor) = when (summary.overallStatus) {
        VehicleCareOverallStatus.HEALTHY -> stringResource(R.string.vehicle_care_status_healthy) to palette.statusGreen
        VehicleCareOverallStatus.EXPIRING_SOON -> stringResource(R.string.vehicle_care_status_expiring_soon) to palette.warningAmber
        VehicleCareOverallStatus.EXPIRED -> stringResource(R.string.vehicle_care_status_expired) to palette.errorCoral
        VehicleCareOverallStatus.NO_DATES -> stringResource(R.string.vehicle_care_status_no_dates) to palette.textSecondary
        VehicleCareOverallStatus.UNCONFIGURED -> stringResource(R.string.vehicle_care_status_unconfigured) to palette.warningAmber
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelElevated.copy(alpha = 0.6f))
            .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("doc_centre_alerts_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (summary.activeAlerts.isEmpty()) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaVehicleMediaGlyphs.bell(muted = false),
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = statusColor
            )
        }

        val alertsText = if (summary.activeAlerts.isEmpty()) {
            stringResource(R.string.doc_centre_alerts_clear)
        } else {
            summary.activeAlerts.joinToString(" • ") { it.message }
        }
        Text(
            text = alertsText,
            style = MaterialTheme.typography.bodySmall,
            color = if (summary.activeAlerts.isEmpty()) palette.textSecondary else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .testTag("doc_centre_alerts_message")
        )

        Text(
            text = "${summary.validCount} Valid • ${summary.expiringSoonCount} Soon • ${summary.expiredCount} Expired",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SmartReminderStatusStrip(
    reminderSnapshot: SmartReminderSnapshot,
    remindersEnabled: Boolean,
    defaultLeadDays: Int,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onCheckRemindersNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val scheduleText = if (remindersEnabled) {
        "Offline Reminders • Default ${defaultLeadDays}d before expiry"
    } else {
        stringResource(R.string.reminder_schedule_paused_badge)
    }
    val queuedText = if (remindersEnabled && reminderSnapshot.scheduledMilestoneCount > 0) {
        stringResource(R.string.reminder_milestones_queued, reminderSnapshot.scheduledMilestoneCount)
    } else {
        null
    }
    val nextText = if (remindersEnabled) {
        reminderSnapshot.nextMilestoneSummary.takeIf { it.isNotBlank() }
    } else {
        null
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelElevated.copy(alpha = 0.45f))
            .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .testTag("doc_centre_reminder_status_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (remindersEnabled && hasNotificationPermission) AutoDeckKiaVehicleMediaGlyphs.clock() else AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
            contentDescription = null,
            tint = if (remindersEnabled && hasNotificationPermission) palette.accent else palette.warningAmber,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = buildString {
                append(scheduleText)
                if (queuedText != null) {
                    append(" • ")
                    append(queuedText)
                }
                if (nextText != null) {
                    append(" • Next: ")
                    append(nextText)
                }
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (!hasNotificationPermission) {
            TextButton(
                onClick = onRequestNotificationPermission,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("doc_centre_enable_alerts_button")
            ) {
                Text(
                    text = stringResource(R.string.reminder_enable_notifications_cta),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.warningAmber
                )
            }
        }

        TextButton(
            onClick = onCheckRemindersNow,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("doc_centre_check_reminders_button")
        ) {
            Text(
                text = stringResource(R.string.reminder_check_now_cta),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
        }
    }
}

@Composable
private fun DocumentCentreItemCard(
    document: TrackedVehicleDocument,
    fileInspection: DocumentFileInspection,
    remindersEnabledGlobally: Boolean,
    historyCount: Int,
    onRenewClick: () -> Unit,
    onReminderDaysClick: () -> Unit,
    onViewAttachment: () -> Unit,
    onAttachOrReplaceFile: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val notRecorded = stringResource(R.string.onboarding_not_provided)

    val effectiveValidRc = document.coreKind == CoreDocumentKind.RC_REGISTRATION &&
        document.status == DocumentExpiryStatus.NONE &&
        (document.documentNumber.isNotBlank() || document.issueDate.isNotBlank())

    val (statusLabel, statusColor) = when {
        document.isServiceReceiptLink -> stringResource(R.string.glovebox_service_receipt_linked_badge) to palette.accent
        document.status == DocumentExpiryStatus.EXPIRED -> stringResource(R.string.doc_status_expired) to palette.errorCoral
        document.status == DocumentExpiryStatus.EXPIRES_TODAY -> stringResource(R.string.doc_status_expires_today) to palette.errorCoral
        document.status == DocumentExpiryStatus.EXPIRING_SOON -> stringResource(R.string.doc_status_expiring_soon) to palette.warningAmber
        document.status == DocumentExpiryStatus.VALID || effectiveValidRc -> stringResource(R.string.doc_status_valid) to palette.statusGreen
        else -> stringResource(R.string.doc_centre_status_not_set) to palette.textSecondary
    }

    val daysLabel = when {
        document.daysRemaining != null -> VehicleCareHealthCalculator.formatDaysDeltaLabel(
            document.daysRemaining,
            document.reminderDaysBefore.toLong()
        )
        effectiveValidRc -> "Active Registration"
        else -> "Date not set"
    }

    val actionLabel = when (document.coreKind) {
        CoreDocumentKind.RC_REGISTRATION -> stringResource(R.string.doc_centre_action_update_rc)
        CoreDocumentKind.RC_FITNESS -> stringResource(R.string.doc_centre_action_update_rc_fitness)
        CoreDocumentKind.PUC -> stringResource(R.string.doc_centre_action_renew_puc)
        CoreDocumentKind.INSURANCE -> stringResource(R.string.doc_centre_action_renew_insurance)
        null -> stringResource(R.string.doc_centre_renew_short)
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doc_centre_card_${document.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Title + Current Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (document.coreKind) {
                            CoreDocumentKind.PUC -> AutoDeckKiaNavGlyphs.shield(filled = true)
                            CoreDocumentKind.INSURANCE -> AutoDeckKiaNavGlyphs.shield()
                            CoreDocumentKind.RC_REGISTRATION -> AutoDeckKiaVehicleMediaGlyphs.car()
                            CoreDocumentKind.RC_FITNESS -> AutoDeckKiaVehicleMediaGlyphs.document()
                            null -> AutoDeckKiaVehicleMediaGlyphs.document()
                        },
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = document.categoryLabel.ifBlank { document.categoryFilter.label },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("doc_centre_status_${document.id}")
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        maxLines = 1
                    )
                }
            }

            OemHorizontalAccentDivider()

            if (document.isServiceReceiptLink) {
                DocumentDetailRow(
                    label = "Service Date",
                    value = document.issueDate.ifBlank { notRecorded },
                    valueTestTag = "doc_centre_issue_${document.id}"
                )
                if (document.detailText.isNotBlank()) {
                    DocumentDetailRow(
                        label = "Details",
                        value = document.detailText
                    )
                }
            } else {
                DocumentDetailRow(
                    label = stringResource(R.string.doc_centre_label_doc_number),
                    value = document.documentNumber.ifBlank { notRecorded },
                    valueTestTag = "doc_centre_number_${document.id}"
                )
                DocumentDetailRow(
                    label = stringResource(R.string.doc_centre_label_issue_date),
                    value = document.issueDate.ifBlank { notRecorded },
                    valueTestTag = "doc_centre_issue_${document.id}"
                )
                DocumentDetailRow(
                    label = stringResource(R.string.doc_centre_label_expiry_date),
                    value = document.expiryDate.ifBlank {
                        if (document.coreKind == CoreDocumentKind.RC_REGISTRATION) "Long-term / Optional" else notRecorded
                    },
                    valueTestTag = "doc_centre_expiry_${document.id}"
                )
                DocumentDetailRow(
                    label = stringResource(R.string.doc_centre_label_days_remaining),
                    value = daysLabel,
                    valueColor = statusColor,
                    valueTestTag = "doc_centre_days_${document.id}"
                )
                DocumentDetailRow(
                    label = stringResource(R.string.doc_centre_label_validity),
                    value = document.validityPeriodText,
                    valueTestTag = "doc_centre_validity_${document.id}"
                )
            }

            // Uploaded document attachment row with live availability badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.doc_centre_label_attachment),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(0.38f)
                )
                Row(
                    modifier = Modifier.weight(0.62f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.pin(),
                        contentDescription = null,
                        tint = when {
                            !document.hasAttachment -> palette.textSecondary
                            fileInspection.isAvailable -> palette.accent
                            else -> palette.errorCoral
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = document.attachmentName.ifBlank { stringResource(R.string.doc_centre_no_attachment) },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = when {
                            !document.hasAttachment -> palette.textSecondary
                            fileInspection.isAvailable -> palette.textPrimary
                            else -> palette.errorCoral
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doc_centre_attachment_${document.id}")
                    )
                    GloveboxFileStatusBadge(
                        inspection = fileInspection,
                        hasAttachmentMetadata = document.hasAttachment,
                        testTag = "doc_centre_file_badge_${document.id}"
                    )
                }
            }

            if (document.notes.isNotBlank()) {
                DocumentDetailRow(
                    label = stringResource(R.string.doc_centre_label_notes),
                    value = document.notes
                )
            }

            // Card Actions Footer (scrollable horizontally on narrow widths)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!document.isServiceReceiptLink) {
                    Button(
                        onClick = onRenewClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_card_action_${document.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.refresh(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }

                if (document.hasAttachment) {
                    OutlinedButton(
                        onClick = onViewAttachment,
                        border = BorderStroke(
                            1.dp,
                            if (fileInspection.isAvailable) palette.accent.copy(alpha = 0.65f) else palette.errorCoral.copy(alpha = 0.65f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (fileInspection.isAvailable) palette.textPrimary else palette.errorCoral
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_view_file_${document.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.visibility(visible = true),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.doc_centre_view_attachment),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onAttachOrReplaceFile,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_replace_file_${document.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.glovebox_replace_file_cta),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = onRemoveAttachment,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_remove_file_${document.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.glovebox_remove_file_cta),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.errorCoral,
                            maxLines = 1
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onAttachOrReplaceFile,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_attach_file_${document.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.pin(),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.glovebox_attach_file_cta),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }

                if (!document.isServiceReceiptLink) {
                    TextButton(
                        onClick = onReminderDaysClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_reminder_badge_${document.id}")
                    ) {
                        Icon(
                            imageVector = if (remindersEnabledGlobally) AutoDeckKiaVehicleMediaGlyphs.clock() else AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
                            contentDescription = null,
                            tint = if (remindersEnabledGlobally) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (remindersEnabledGlobally) {
                                stringResource(R.string.car_info_reminder_days_badge, document.reminderDaysBefore)
                            } else {
                                stringResource(R.string.car_info_reminder_paused_badge)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                if (historyCount > 0) {
                    Text(
                        text = "$historyCount archived",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                if (document.isCustom && !document.customDocId.isNullOrBlank()) {
                    IconButton(
                        onClick = onDeleteCustom,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_centre_delete_${document.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = stringResource(R.string.onboarding_cd_remove_doc),
                            tint = palette.errorCoral,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentHistoryPane(
    historyEntries: List<DocumentHistoryEntry>,
    onViewAttachment: (DocumentHistoryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    if (historyEntries.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            OemPanelCard(
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.history(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(R.string.doc_centre_history_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.doc_centre_history_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.testTag("doc_centre_history_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 14.dp)
    ) {
        items(historyEntries, key = { it.id }) { entry ->
            OemPanelCard(
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_centre_history_entry_${entry.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${entry.documentTitle} (${entry.actionType})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        val recordedDate = if (entry.recordedAtEpochMs > 0L) {
                            VehicleDateHelper.formatUtcMillis(entry.recordedAtEpochMs)
                        } else {
                            ""
                        }
                        if (recordedDate.isNotBlank()) {
                            Text(
                                text = "Recorded $recordedDate",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    val newValidity = VehicleCareHealthCalculator.formatValidityPeriod(
                        entry.newIssueDate,
                        entry.newExpiryDate
                    )
                    Text(
                        text = "Previous Expiry: ${entry.previousExpiryDate.ifBlank { "None" }}  →  New Validity: $newValidity",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.accent
                    )

                    if (entry.previousDocumentNumber.isNotBlank() || entry.newDocumentNumber.isNotBlank()) {
                        Text(
                            text = "Document No.: ${entry.previousDocumentNumber.ifBlank { "—" }} → ${entry.newDocumentNumber.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }

                    if (entry.notes.isNotBlank()) {
                        Text(
                            text = "Notes: ${entry.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    if (entry.attachmentName.isNotBlank() && entry.attachmentLocalPath.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onViewAttachment(entry) },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.pin(),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = entry.attachmentName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentDetailRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color? = null,
    valueTestTag: String? = null
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor ?: palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(0.58f)
                .let { mod -> if (valueTestTag != null) mod.testTag(valueTestTag) else mod }
        )
    }
}
