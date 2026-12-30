package com.example.ui.backup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.backup.BackupCodec
import com.example.backup.BackupSection
import com.example.backup.DeviceBackupController
import com.example.backup.DeviceBackupUiState
import com.example.backup.SavedBackupMetadata
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@Composable
fun DeviceBackupCentreRoute(
    onOpenDriverProfiles: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val controller = remember(context.applicationContext) {
        DeviceBackupController(context.applicationContext)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    var exportTargetMeta by remember { mutableStateOf<SavedBackupMetadata?>(null) }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = exportTargetMeta
        exportTargetMeta = null
        if (target != null && uri != null) {
            controller.exportBackupToUri(target, uri)
        }
    }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            controller.importBackupFromUri(uri)
        }
    }

    LaunchedEffect(controller) {
        controller.refresh()
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    DeviceBackupCentreScreenContent(
        uiState = uiState,
        onBackupNameChange = { controller.updateBackupNameDraft(it) },
        onToggleSection = { controller.toggleSection(it) },
        onCreateBackup = { controller.createBackup() },
        onImportBackup = {
            importDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        },
        onExportBackup = { meta ->
            exportTargetMeta = meta
            val suggested = BackupCodec.buildSuggestedFileName(meta.backupName, meta.createdAtEpochMs)
            exportDocumentLauncher.launch(suggested)
        },
        onRequestRestore = { controller.requestRestoreSavedBackup(it) },
        onConfirmRestore = { controller.confirmRestore() },
        onCancelRestore = { controller.cancelRestore() },
        onRequestDelete = { controller.requestDeleteBackup(it) },
        onConfirmDelete = { controller.confirmDeleteBackup() },
        onCancelDelete = { controller.cancelDeleteBackup() },
        onRefresh = { controller.refresh() },
        onDismissError = { controller.dismissError() },
        onDismissNotice = { controller.dismissNotice() },
        onOpenDriverProfiles = onOpenDriverProfiles,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun DeviceBackupCentreScreenContent(
    uiState: DeviceBackupUiState,
    onBackupNameChange: (String) -> Unit,
    onToggleSection: (BackupSection) -> Unit,
    onCreateBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: (SavedBackupMetadata) -> Unit,
    onRequestRestore: (SavedBackupMetadata) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onRequestDelete: (SavedBackupMetadata) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
    onOpenDriverProfiles: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            BackupHeaderBar(
                appVersionName = uiState.appVersionName,
                isBusy = uiState.isBusy,
                onRefresh = { playUiClick(); onRefresh() },
                onBack = { playUiClick(); onBack() }
            )
            OemHorizontalAccentDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrivacyAndOfflineNoticeBanner()

                if (!uiState.errorMessage.isNullOrBlank()) {
                    StatusFeedbackBanner(
                        message = uiState.errorMessage,
                        isError = true,
                        testTag = "backup_error_banner",
                        onDismiss = onDismissError
                    )
                }

                if (!uiState.noticeMessage.isNullOrBlank()) {
                    StatusFeedbackBanner(
                        message = uiState.noticeMessage,
                        isError = false,
                        testTag = "backup_notice_banner",
                        onDismiss = onDismissNotice
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                if (maxWidth >= 780.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CreateAndImportPane(
                            uiState = uiState,
                            onBackupNameChange = onBackupNameChange,
                            onToggleSection = { playUiClick(); onToggleSection(it) },
                            onCreateBackup = { playUiClick(); onCreateBackup() },
                            onImportBackup = { playUiClick(); onImportBackup() },
                            onOpenDriverProfiles = onOpenDriverProfiles?.let { cb -> { playUiClick(); cb() } },
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        )
                        SavedBackupsVaultPane(
                            backups = uiState.savedBackups,
                            isBusy = uiState.isBusy,
                            onExportBackup = { playUiClick(); onExportBackup(it) },
                            onRequestRestore = { playUiClick(); onRequestRestore(it) },
                            onRequestDelete = { playUiClick(); onRequestDelete(it) },
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "create_import") {
                            CreateAndImportPane(
                                uiState = uiState,
                                onBackupNameChange = onBackupNameChange,
                                onToggleSection = { playUiClick(); onToggleSection(it) },
                                onCreateBackup = { playUiClick(); onCreateBackup() },
                                onImportBackup = { playUiClick(); onImportBackup() },
                                onOpenDriverProfiles = onOpenDriverProfiles?.let { cb -> { playUiClick(); cb() } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item(key = "vault_header") {
                            VaultSectionHeader(count = uiState.savedBackups.size)
                        }
                        if (uiState.savedBackups.isEmpty()) {
                            item(key = "vault_empty") { EmptyVaultCard() }
                        } else {
                            itemsIndexed(
                                items = uiState.savedBackups,
                                key = { _, item -> item.fileName }
                            ) { index, meta ->
                                SavedBackupCard(
                                    index = index,
                                    metadata = meta,
                                    isBusy = uiState.isBusy,
                                    onExport = { playUiClick(); onExportBackup(meta) },
                                    onRestore = { playUiClick(); onRequestRestore(meta) },
                                    onDelete = { playUiClick(); onRequestDelete(meta) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val restoreTarget = uiState.pendingRestoreBackup
    if (restoreTarget != null) {
        RestoreConfirmationDialog(
            envelope = restoreTarget,
            sourceLabel = uiState.pendingRestoreSourceLabel,
            onConfirm = { playUiClick(); onConfirmRestore() },
            onDismiss = { playUiClick(); onCancelRestore() }
        )
    }

    val deleteTarget = uiState.pendingDeleteBackup
    if (deleteTarget != null) {
        DeleteBackupConfirmationDialog(
            metadata = deleteTarget,
            onConfirm = { playUiClick(); onConfirmDelete() },
            onDismiss = { playUiClick(); onCancelDelete() }
        )
    }
}

@Composable
private fun BackupHeaderBar(
    appVersionName: String,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("backup_back_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.backup_centre_back_cd),
                tint = palette.textPrimary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.backup_centre_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    R.string.backup_centre_subtitle_fmt,
                    BackupCodec.CURRENT_SCHEMA_VERSION,
                    appVersionName
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isBusy) {
            CircularProgressIndicator(
                color = palette.accent,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(22.dp)
                    .padding(end = 2.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.accentContainer,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
        ) {
            Text(
                text = stringResource(R.string.backup_centre_offline_badge),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        IconButton(
            onClick = onRefresh,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("backup_refresh_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.refresh(),
                contentDescription = stringResource(R.string.backup_centre_refresh_cd),
                tint = palette.textPrimary
            )
        }
    }
}

@Composable
private fun PrivacyAndOfflineNoticeBanner() {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_privacy_notice")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.backup_centre_privacy_notice),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun StatusFeedbackBanner(
    message: String,
    isError: Boolean,
    testTag: String,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val accent = if (isError) MaterialTheme.colorScheme.error else palette.accent
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
        } else {
            palette.accentContainer.copy(alpha = 0.65f)
        },
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) {
                    AutoDeckKiaNavGlyphs.warning(filled = true)
                } else {
                    AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = stringResource(R.string.backup_centre_dismiss_cd),
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateAndImportPane(
    uiState: DeviceBackupUiState,
    onBackupNameChange: (String) -> Unit,
    onToggleSection: (BackupSection) -> Unit,
    onCreateBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenDriverProfiles: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.backup_centre_create_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )

            OutlinedTextField(
                value = uiState.backupNameDraft,
                onValueChange = onBackupNameChange,
                singleLine = true,
                label = { Text(stringResource(R.string.backup_centre_name_label)) },
                placeholder = { Text(stringResource(R.string.backup_centre_name_placeholder)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(
                        R.string.backup_centre_sections_selected_fmt,
                        uiState.selectedSections.size,
                        BackupSection.entries.size
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupSection.entries.forEach { section ->
                        val selected = section in uiState.selectedSections
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleSection(section) },
                            label = {
                                Text(
                                    text = section.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.check(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary,
                                selectedLeadingIconColor = palette.accent,
                                containerColor = palette.panelMid,
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = palette.accent.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("backup_section_${section.key}")
                        )
                    }
                }
            }

            Button(
                onClick = onCreateBackup,
                enabled = !uiState.isBusy && uiState.selectedSections.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("backup_create_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.download(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.backup_centre_create_button))
            }

            OutlinedButton(
                onClick = onImportBackup,
                enabled = !uiState.isBusy,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("backup_import_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.backup_centre_import_button))
            }

            Text(
                text = stringResource(R.string.backup_centre_import_hint),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            if (onOpenDriverProfiles != null) {
                OutlinedButton(
                    onClick = onOpenDriverProfiles,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("backup_open_driver_profiles_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.person(filled = false),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.driver_profile_open_cta))
                }
            }
        }
    }
}

@Composable
private fun SavedBackupsVaultPane(
    backups: List<SavedBackupMetadata>,
    isBusy: Boolean,
    onExportBackup: (SavedBackupMetadata) -> Unit,
    onRequestRestore: (SavedBackupMetadata) -> Unit,
    onRequestDelete: (SavedBackupMetadata) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VaultSectionHeader(count = backups.size)
        if (backups.isEmpty()) {
            EmptyVaultCard()
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = backups,
                    key = { _, item -> item.fileName }
                ) { index, meta ->
                    SavedBackupCard(
                        index = index,
                        metadata = meta,
                        isBusy = isBusy,
                        onExport = { onExportBackup(meta) },
                        onRestore = { onRequestRestore(meta) },
                        onDelete = { onRequestDelete(meta) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultSectionHeader(count: Int) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.backup_centre_vault_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = palette.panelMid,
            border = BorderStroke(1.dp, palette.borderSubtle)
        ) {
            Text(
                text = if (count == 1) "1 file" else "$count files",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun EmptyVaultCard() {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_empty_vault_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.storage(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.backup_centre_empty_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = stringResource(R.string.backup_centre_empty_body),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedBackupCard(
    index: Int,
    metadata: SavedBackupMetadata,
    isBusy: Boolean,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val statusColor = if (metadata.isValid) palette.accent else MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (metadata.isValid) palette.borderSubtle else MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_item_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = metadata.backupName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${BackupCodec.formatBackupDate(metadata.createdAtEpochMs)} • ${BackupCodec.formatFileSize(metadata.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = if (metadata.isValid) {
                            "Schema v${metadata.schemaVersion} • App v${metadata.appVersionName} • ${metadata.fileName}"
                        } else {
                            metadata.fileName
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (metadata.isValid) {
                            stringResource(R.string.backup_centre_status_valid)
                        } else {
                            stringResource(R.string.backup_centre_status_corrupted)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (metadata.isValid && metadata.includedSections.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    metadata.includedSections.forEach { section ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.panelMid,
                            border = BorderStroke(1.dp, palette.borderSubtle)
                        ) {
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else if (!metadata.validationError.isNullOrBlank()) {
                Text(
                    text = metadata.validationError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onRestore,
                    enabled = metadata.isValid && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("backup_restore_$index")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_centre_restore))
                }

                OutlinedButton(
                    onClick = onExport,
                    enabled = metadata.isValid && !isBusy,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("backup_export_$index")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.upload(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_centre_export_usb))
                }

                OutlinedButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("backup_delete_$index")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_centre_delete))
                }
            }
        }
    }
}
