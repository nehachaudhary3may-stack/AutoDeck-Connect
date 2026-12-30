package com.example.ui.updates

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.updates.CheckStatus
import com.example.updates.CompatibilityReport
import com.example.updates.ImportedUpdatePackage
import com.example.updates.IntegrityCheckItem
import com.example.updates.SystemUpdateController
import com.example.updates.SystemUpdateUiState
import com.example.updates.UpdateHistoryEntry
import com.example.updates.UpdateManifestCodec
import com.example.updates.UpdateStage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SystemUpdateCentreRoute(
    onOpenBackupCentre: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val controller = remember(context.applicationContext) {
        SystemUpdateController(context.applicationContext)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()

    val apkImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            controller.importPackageFromUri(uri)
        }
    }

    val manifestImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            controller.importManifestFromUri(uri)
        }
    }

    LaunchedEffect(controller) {
        controller.refreshEnvironment()
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    SystemUpdateCentreScreenContent(
        uiState = uiState,
        onRefresh = { controller.refreshEnvironment() },
        onCheckOnline = { controller.checkForOnlineUpdates() },
        onConfigureEndpoint = { controller.setShowEndpointConfigDialog(true) },
        onSaveEndpoint = { controller.saveManifestUrl(it) },
        onDismissEndpointDialog = { controller.setShowEndpointConfigDialog(false) },
        onImportApkFromUsb = {
            apkImportLauncher.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
        },
        onImportManifestFromUsb = {
            manifestImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        },
        onCreatePreUpdateBackup = { controller.createPreUpdateBackup() },
        onOpenBackupCentre = onOpenBackupCentre,
        onClearStagedPackage = { controller.clearStagedPackage() },
        onShowManualInstallGuide = { controller.setShowManualInstallDialog(true) },
        onDismissManualInstallGuide = { controller.setShowManualInstallDialog(false) },
        onOpenAppInfo = { openAppInfoSettings(context) },
        onOpenUnknownAppsSettings = { openInstallUnknownAppsSettings(context) },
        onOpenDownloadPage = { url -> openSafeHttpsUrl(context, url) },
        onDismissError = { controller.dismissError() },
        onDismissNotice = { controller.dismissNotice() },
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun SystemUpdateCentreScreenContent(
    uiState: SystemUpdateUiState,
    onRefresh: () -> Unit,
    onCheckOnline: () -> Unit,
    onConfigureEndpoint: () -> Unit,
    onSaveEndpoint: (String) -> Unit,
    onDismissEndpointDialog: () -> Unit,
    onImportApkFromUsb: () -> Unit,
    onImportManifestFromUsb: () -> Unit,
    onCreatePreUpdateBackup: () -> Unit,
    onOpenBackupCentre: () -> Unit,
    onClearStagedPackage: () -> Unit,
    onShowManualInstallGuide: () -> Unit,
    onDismissManualInstallGuide: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenUnknownAppsSettings: () -> Unit,
    onOpenDownloadPage: (String) -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("system_update_centre_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            UpdateHeaderBar(
                installedVersion = uiState.installed.versionName,
                installedCode = uiState.installed.versionCode,
                isOnline = uiState.isOnline,
                networkLabel = uiState.networkTransportLabel,
                isBusy = uiState.isBusy,
                onRefresh = { playUiClick(); onRefresh() },
                onBack = { playUiClick(); onBack() }
            )
            OemHorizontalAccentDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = !uiState.errorTitle.isNullOrBlank()) {
                    UpdateFeedbackBanner(
                        title = uiState.errorTitle.orEmpty(),
                        detail = uiState.errorDetail.orEmpty(),
                        hint = uiState.recoveryHint,
                        isError = true,
                        onDismiss = onDismissError,
                        modifier = Modifier.testTag("update_error_banner")
                    )
                }

                AnimatedVisibility(visible = !uiState.noticeMessage.isNullOrBlank()) {
                    UpdateFeedbackBanner(
                        title = "Status",
                        detail = uiState.noticeMessage.orEmpty(),
                        hint = null,
                        isError = false,
                        onDismiss = onDismissNotice,
                        modifier = Modifier.testTag("update_notice_banner")
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val leftContent: @Composable () -> Unit = {
                    InstalledVersionCard(uiState = uiState)
                    UpdateProgressAndStatusCard(
                        uiState = uiState,
                        onClearStaged = { playUiClick(); onClearStagedPackage() },
                        onOpenManualGuide = { playUiClick(); onShowManualInstallGuide() }
                    )
                    OnlineAndUsbActionsCard(
                        uiState = uiState,
                        onCheckOnline = { playUiClick(); onCheckOnline() },
                        onConfigureEndpoint = { playUiClick(); onConfigureEndpoint() },
                        onImportApkFromUsb = { playUiClick(); onImportApkFromUsb() },
                        onImportManifestFromUsb = { playUiClick(); onImportManifestFromUsb() }
                    )
                }

                val rightContent: @Composable () -> Unit = {
                    SettingsPreservationCard(
                        lastBackupLabel = uiState.lastBackupLabel,
                        isBackupInProgress = uiState.isBackupInProgress,
                        onCreateBackup = { playUiClick(); onCreatePreUpdateBackup() },
                        onOpenBackupCentre = { playUiClick(); onOpenBackupCentre() }
                    )
                    CompatibilityReportCard(
                        report = uiState.compatibilityReport,
                        importedPackage = uiState.importedPackage
                    )
                    ReleaseNotesCard(
                        manifestVersion = uiState.activeManifest?.let { "v${it.versionName} (${it.releasedAt})" },
                        releaseNotes = uiState.releaseNotes,
                        downloadPageUrl = uiState.activeManifest?.downloadPageUrl,
                        onOpenDownloadPage = onOpenDownloadPage
                    )
                    ManualInstallSummaryCard(
                        onShowGuide = { playUiClick(); onShowManualInstallGuide() },
                        onOpenUnknownApps = { playUiClick(); onOpenUnknownAppsSettings() }
                    )
                    if (uiState.history.isNotEmpty()) {
                        UpdateHistoryCard(history = uiState.history)
                    }
                }

                if (maxWidth >= 780.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            leftContent()
                            Spacer(Modifier.height(6.dp))
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rightContent()
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        leftContent()
                        rightContent()
                    }
                }
            }
        }
    }

    if (uiState.showManualInstallDialog) {
        ManualInstallInstructionsDialog(
            importedPackage = uiState.importedPackage,
            downloadPageUrl = uiState.activeManifest?.downloadPageUrl,
            onOpenAppInfo = onOpenAppInfo,
            onOpenUnknownAppsSettings = onOpenUnknownAppsSettings,
            onOpenDownloadPage = onOpenDownloadPage,
            onOpenBackupCentre = onOpenBackupCentre,
            onDismiss = onDismissManualInstallGuide
        )
    }

    if (uiState.showEndpointConfigDialog) {
        ConfigureUpdateEndpointDialog(
            currentUrl = uiState.manifestUrl,
            onSave = onSaveEndpoint,
            onDismiss = onDismissEndpointDialog
        )
    }
}

@Composable
private fun UpdateHeaderBar(
    installedVersion: String,
    installedCode: Long,
    isOnline: Boolean,
    networkLabel: String,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val statusColor = if (isOnline) Color(0xFF4CD97B) else palette.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(palette.buttonSurface.copy(alpha = 0.85f))
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .testTag("update_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accent.copy(alpha = 0.16f))
                    .border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.download(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = stringResource(R.string.update_centre_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Installed v$installedVersion (build $installedCode)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("update_network_status_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = networkLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = statusColor,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onRefresh,
                enabled = !isBusy,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(palette.buttonSurface.copy(alpha = 0.85f))
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .testTag("update_refresh_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = "Refresh status",
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun InstalledVersionCard(uiState: SystemUpdateUiState) {
    val palette = LocalAutoDeckTheme.current
    val info = uiState.installed
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().testTag("update_installed_version_card")) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_installed_heading),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "AutoDeck v${info.versionName}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Text(
                        text = "Build ${info.versionCode}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 1
                    )
                }
            }

            InfoKeyValueRow("Package ID", info.packageName.ifBlank { "Unknown" })
            InfoKeyValueRow("Android OS", "Android ${info.androidRelease} (API ${info.androidSdkInt})")
            InfoKeyValueRow("Device", info.deviceModel)
            if (info.signingCertSha256.isNotBlank()) {
                InfoKeyValueRow("Signer Key", UpdateManifestCodec.shortFingerprint(info.signingCertSha256))
            }
            if (uiState.removableUsbCount > 0) {
                InfoKeyValueRow(
                    "USB Storage",
                    "${uiState.removableUsbCount} mounted (${uiState.removableUsbLabels.joinToString(", ")})"
                )
            } else {
                InfoKeyValueRow("USB Storage", "No removable USB detected")
            }
            if (uiState.lastCheckedEpochMs > 0L) {
                InfoKeyValueRow("Last Online Check", formatTimestamp(uiState.lastCheckedEpochMs))
            }
        }
    }
}

@Composable
private fun UpdateProgressAndStatusCard(
    uiState: SystemUpdateUiState,
    onClearStaged: () -> Unit,
    onOpenManualGuide: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val badgeColor = when (uiState.stage) {
        UpdateStage.READY_FOR_MANUAL_INSTALL, UpdateStage.UP_TO_DATE -> Color(0xFF4CD97B)
        UpdateStage.UPDATE_AVAILABLE -> palette.accent
        UpdateStage.FAILED -> palette.errorCoral
        UpdateStage.CHECKING_ONLINE,
        UpdateStage.IMPORTING_PACKAGE,
        UpdateStage.VALIDATING_INTEGRITY,
        UpdateStage.CHECKING_COMPATIBILITY -> palette.accent
        UpdateStage.IDLE -> palette.textSecondary
    }
    val stageLabel = when (uiState.stage) {
        UpdateStage.IDLE -> "Ready"
        UpdateStage.CHECKING_ONLINE -> "Checking"
        UpdateStage.IMPORTING_PACKAGE -> "Importing"
        UpdateStage.VALIDATING_INTEGRITY -> "Verifying"
        UpdateStage.CHECKING_COMPATIBILITY -> "Checking"
        UpdateStage.UPDATE_AVAILABLE -> "Available"
        UpdateStage.UP_TO_DATE -> "Up to Date"
        UpdateStage.READY_FOR_MANUAL_INSTALL -> "Verified"
        UpdateStage.FAILED -> "Blocked / Failed"
    }

    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().testTag("update_status_card")) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (uiState.isBusy && !uiState.isBackupInProgress) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = uiState.statusTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = uiState.statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            if (uiState.progressFraction > 0f || uiState.isBusy) {
                LinearProgressIndicator(
                    progress = { uiState.progressFraction.coerceIn(0f, 1f) },
                    color = badgeColor,
                    trackColor = palette.panelMid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .testTag("update_progress_bar")
                )
            }

            if (uiState.importedPackage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.hasVerifiedPackageReady) {
                        Button(
                            onClick = onOpenManualGuide,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("update_open_manual_install_button")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.shield(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Install Steps", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onClearStaged,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .weight(if (uiState.hasVerifiedPackageReady) 0.7f else 1f)
                            .minimumInteractiveComponentSize()
                            .testTag("update_clear_staged_button")
                    ) {
                        Text("Clear Package", maxLines = 1, color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineAndUsbActionsCard(
    uiState: SystemUpdateUiState,
    onCheckOnline: () -> Unit,
    onConfigureEndpoint: () -> Unit,
    onImportApkFromUsb: () -> Unit,
    onImportManifestFromUsb: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Update Sources",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            // USB Offline Import (Primary — works 100% offline!)
            Button(
                onClick = onImportApkFromUsb,
                enabled = !uiState.isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("update_import_usb_apk_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.update_import_usb_apk_cta), maxLines = 1)
            }

            OutlinedButton(
                onClick = onImportManifestFromUsb,
                enabled = !uiState.isBusy,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("update_import_manifest_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.document(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.update_import_manifest_cta),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(2.dp))
            OemHorizontalAccentDivider()
            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckOnline,
                    enabled = !uiState.isBusy,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("update_check_online_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.cloud(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check Online", color = palette.textPrimary, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onConfigureEndpoint,
                    enabled = !uiState.isBusy,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("update_configure_endpoint_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.settings(), contentDescription = "Configure update server URL", tint = palette.iconPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Server", color = palette.textPrimary, maxLines = 1)
                }
            }

            Text(
                text = if (uiState.manifestUrl.isBlank()) {
                    "No online HTTPS manifest configured. Offline USB updates work immediately."
                } else {
                    "Manifest URL: ${uiState.manifestUrl}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsPreservationCard(
    lastBackupLabel: String?,
    isBackupInProgress: Boolean,
    onCreateBackup: () -> Unit,
    onOpenBackupCentre: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().testTag("update_settings_preservation_card")) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.update_settings_preservation_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            Text(
                text = stringResource(R.string.update_settings_preservation_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (!lastBackupLabel.isNullOrBlank()) {
                Text(
                    text = "Latest backup: $lastBackupLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF4CD97B)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCreateBackup,
                    enabled = !isBackupInProgress,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentContainer,
                        contentColor = palette.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("update_backup_settings_button")
                ) {
                    if (isBackupInProgress) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = palette.accent, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(AutoDeckKiaNavGlyphs.shield(), contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Backup First", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenBackupCentre,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("update_open_backup_centre_button")
                ) {
                    Text("Manage", color = palette.textPrimary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CompatibilityReportCard(
    report: CompatibilityReport?,
    importedPackage: ImportedUpdatePackage?
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().testTag("update_compatibility_card")) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Integrity & Compatibility Checks",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            if (importedPackage != null) {
                InfoKeyValueRow("Selected File", importedPackage.displayName)
                InfoKeyValueRow("Package Size", UpdateManifestCodec.formatBytes(importedPackage.fileSizeBytes))
                InfoKeyValueRow("SHA-256", UpdateManifestCodec.shortFingerprint(importedPackage.sha256Hex))
            }

            if (report == null) {
                Text(
                    text = "Run an online update check or import a USB APK package to inspect package integrity, signing key match, version order, Android API compatibility, and native ABIs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                report.items.forEach { item ->
                    CheckResultRow(item = item)
                }
            }
        }
    }
}

@Composable
private fun CheckResultRow(item: IntegrityCheckItem) {
    val palette = LocalAutoDeckTheme.current
    val (color, label, icon) = when (item.status) {
        CheckStatus.PASS -> Triple(Color(0xFF4CD97B), "PASS", AutoDeckKiaNavGlyphs.checkCircle(filled = true))
        CheckStatus.WARNING -> Triple(Color(0xFFF5A623), "WARN", AutoDeckKiaNavGlyphs.warning(filled = true))
        CheckStatus.FAIL -> Triple(palette.errorCoral, "FAIL", AutoDeckKiaNavGlyphs.close())
        CheckStatus.SKIPPED -> Triple(palette.textSecondary, "SKIP", AutoDeckKiaNavGlyphs.info())
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp),
                    color = color
                )
            }
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun ReleaseNotesCard(
    manifestVersion: String?,
    releaseNotes: List<String>,
    downloadPageUrl: String?,
    onOpenDownloadPage: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth().testTag("update_release_notes_card")) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.update_release_notes_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                if (!manifestVersion.isNullOrBlank()) {
                    Text(
                        text = manifestVersion,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        maxLines = 1
                    )
                }
            }
            if (releaseNotes.isEmpty()) {
                Text(
                    text = "No release notes loaded yet. Check online with an HTTPS manifest or import a manifest .json file from USB.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                releaseNotes.forEach { note ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
            if (!downloadPageUrl.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onOpenDownloadPage(downloadPageUrl) },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("update_open_release_page_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.externalOpen(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Official Release Page", color = palette.textPrimary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ManualInstallSummaryCard(
    onShowGuide: () -> Unit,
    onOpenUnknownApps: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Manual Android Installation",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = stringResource(R.string.update_no_silent_install_notice),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onShowGuide,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("update_manual_guide_button")
                ) {
                    Text("Step-by-Step Guide", color = palette.textPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenUnknownApps,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("update_install_permissions_button")
                ) {
                    Text("System Settings", color = palette.textPrimary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun UpdateHistoryCard(history: List<UpdateHistoryEntry>) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Recent Update Activity",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            history.take(5).forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panelMid)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${entry.versionLabel} • ${entry.source.label}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = entry.outcome,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateFeedbackBanner(
    title: String,
    detail: String,
    hint: String?,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val accent = if (isError) palette.errorCoral else Color(0xFF4CD97B)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.50f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isError) AutoDeckKiaNavGlyphs.warning(filled = true) else AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                if (!hint.isNullOrBlank()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Dismiss", color = accent)
            }
        }
    }
}

@Composable
private fun InfoKeyValueRow(label: String, value: String) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Never"
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

private fun openAppInfoSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

private fun openInstallUnknownAppsSettings(context: Context) {
    val launched = runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
    if (!launched) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private fun openSafeHttpsUrl(context: Context, rawUrl: String) {
    val safe = UpdateManifestCodec.validateHttpsUrlStrict(rawUrl) ?: return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(safe)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
