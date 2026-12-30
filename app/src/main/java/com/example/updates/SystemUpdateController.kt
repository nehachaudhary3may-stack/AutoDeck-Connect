package com.example.updates

import android.content.Context
import android.net.Uri
import com.example.backup.BackupSection
import com.example.backup.DeviceBackupRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * State controller for AutoDeck System Update Centre.
 * Works cleanly offline for USB package imports and online for HTTPS update manifest checks.
 */
class SystemUpdateController(
    context: Context,
    private val repository: SystemUpdateRepository = SystemUpdateRepository(context),
    private val backupRepository: DeviceBackupRepository = DeviceBackupRepository(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null

    private val _uiState = MutableStateFlow(SystemUpdateUiState())
    val uiState: StateFlow<SystemUpdateUiState> = _uiState.asStateFlow()

    fun refreshEnvironment() {
        val installed = repository.readInstalledVersionInfo()
        val net = repository.checkNetworkStatus()
        val usbLabels = repository.detectRemovableUsbLabels()

        _uiState.update {
            it.copy(
                installed = installed,
                isOnline = net.isOnline,
                networkTransportLabel = net.transportLabel,
                removableUsbCount = usbLabels.size,
                removableUsbLabels = usbLabels
            )
        }

        scope.launch {
            val savedUrl = repository.loadManifestUrl()
            val lastChecked = repository.loadLastCheckedEpochMs()
            val history = repository.loadHistory()
            val latestBackup = runCatching {
                backupRepository.listSavedBackups().maxByOrNull { it.createdAtEpochMs }
            }.getOrNull()
            _uiState.update {
                it.copy(
                    manifestUrl = savedUrl,
                    lastCheckedEpochMs = lastChecked,
                    history = history,
                    lastBackupLabel = latestBackup?.backupName
                )
            }
        }
    }

    fun checkForOnlineUpdates() {
        if (_uiState.value.isBusy) return
        activeJob?.cancel()
        activeJob = scope.launch {
            val installed = repository.readInstalledVersionInfo()
            val net = repository.checkNetworkStatus()
            val url = _uiState.value.manifestUrl.trim()
            _uiState.update {
                it.copy(
                    installed = installed,
                    isOnline = net.isOnline,
                    networkTransportLabel = net.transportLabel,
                    stage = UpdateStage.CHECKING_ONLINE,
                    progressFraction = 0.25f,
                    statusTitle = "Checking for updates…",
                    statusDetail = "Contacting configured HTTPS update manifest.",
                    errorTitle = null,
                    errorDetail = null,
                    recoveryHint = null,
                    noticeMessage = null
                )
            }

            when (val result = repository.checkOnlineManifest(url, installed)) {
                OnlineCheckResult.NoEndpointConfigured -> {
                    _uiState.update {
                        it.copy(
                            stage = UpdateStage.IDLE,
                            progressFraction = 0f,
                            statusTitle = "No online update server configured",
                            statusDetail = "Configure an official HTTPS manifest URL for online checks, or import an update APK directly from USB offline.",
                            noticeMessage = "Offline USB updates are ready to use without any server configuration."
                        )
                    }
                }
                OnlineCheckResult.Offline -> {
                    _uiState.update {
                        it.copy(
                            stage = UpdateStage.FAILED,
                            progressFraction = 0f,
                            statusTitle = "Head unit is offline",
                            statusDetail = "Connect Wi-Fi or mobile data to check online, or use USB import.",
                            errorTitle = "No Internet Connection",
                            errorDetail = "AutoDeck could not verify an active internet connection for online update checking.",
                            recoveryHint = "USB offline updates remain fully available — tap Import from USB."
                        )
                    }
                }
                is OnlineCheckResult.UpToDate -> {
                    val now = System.currentTimeMillis()
                    repository.saveLastCheckedEpochMs(now)
                    val report = UpdateCompatibilityEvaluator.evaluateManifestOnly(installed, result.manifest)
                    val updatedHistory = repository.appendHistory(
                        UpdateHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampEpochMs = now,
                            source = UpdateSourceKind.ONLINE_MANIFEST,
                            versionLabel = "v${result.manifest.versionName} (${result.manifest.versionCode})",
                            outcome = "Up to Date",
                            summary = "Installed build ${installed.versionName} (${installed.versionCode}) is current."
                        )
                    )
                    _uiState.update {
                        it.copy(
                            stage = UpdateStage.UP_TO_DATE,
                            progressFraction = 1f,
                            lastCheckedEpochMs = now,
                            remoteManifest = result.manifest,
                            compatibilityReport = report,
                            releaseNotes = result.manifest.releaseNotes,
                            statusTitle = "AutoDeck is up to date",
                            statusDetail = "Installed v${installed.versionName} (build ${installed.versionCode}) matches the latest published release.",
                            history = updatedHistory
                        )
                    }
                }
                is OnlineCheckResult.UpdateAvailable -> {
                    val now = System.currentTimeMillis()
                    repository.saveLastCheckedEpochMs(now)
                    val report = UpdateCompatibilityEvaluator.evaluateManifestOnly(installed, result.manifest)
                    val updatedHistory = repository.appendHistory(
                        UpdateHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampEpochMs = now,
                            source = UpdateSourceKind.ONLINE_MANIFEST,
                            versionLabel = "v${result.manifest.versionName} (${result.manifest.versionCode})",
                            outcome = if (report.overallCompatible) "Available" else "Incompatible",
                            summary = if (report.overallCompatible) {
                                "Update published (${result.manifest.releasedAt}). Review release notes before downloading."
                            } else {
                                "Newer build found, but compatibility checks reported issues."
                            }
                        )
                    )
                    _uiState.update {
                        it.copy(
                            stage = if (report.overallCompatible) UpdateStage.UPDATE_AVAILABLE else UpdateStage.FAILED,
                            progressFraction = 1f,
                            lastCheckedEpochMs = now,
                            remoteManifest = result.manifest,
                            compatibilityReport = report,
                            releaseNotes = result.manifest.releaseNotes,
                            statusTitle = if (report.overallCompatible) {
                                "Update v${result.manifest.versionName} available"
                            } else {
                                "Update v${result.manifest.versionName} is incompatible"
                            },
                            statusDetail = if (report.overallCompatible) {
                                "Download the signed APK from the official release page, then import it via USB/Files to verify and install manually."
                            } else {
                                "Compatibility checks failed for this head unit."
                            },
                            errorTitle = if (report.overallCompatible) null else "Incompatible Online Update",
                            errorDetail = if (report.overallCompatible) null else report.items.firstOrNull { it.status == CheckStatus.FAIL }?.detail,
                            recoveryHint = if (report.overallCompatible) null else "Stay on the current version to protect settings and stability.",
                            history = updatedHistory
                        )
                    }
                }
                is OnlineCheckResult.Failed -> {
                    val now = System.currentTimeMillis()
                    val updatedHistory = repository.appendHistory(
                        UpdateHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampEpochMs = now,
                            source = UpdateSourceKind.ONLINE_MANIFEST,
                            versionLabel = "Manifest check",
                            outcome = "Failed",
                            summary = result.title
                        )
                    )
                    _uiState.update {
                        it.copy(
                            stage = UpdateStage.FAILED,
                            progressFraction = 0f,
                            statusTitle = result.title,
                            statusDetail = result.detail,
                            errorTitle = result.title,
                            errorDetail = result.detail,
                            recoveryHint = result.recoveryHint,
                            history = updatedHistory
                        )
                    }
                }
            }
        }
    }

    fun importManifestFromUri(uri: Uri) {
        if (_uiState.value.isBusy) return
        activeJob?.cancel()
        activeJob = scope.launch {
            _uiState.update {
                it.copy(
                    stage = UpdateStage.VALIDATING_INTEGRITY,
                    progressFraction = 0.4f,
                    statusTitle = "Reading update manifest…",
                    statusDetail = "Validating JSON structure, version info, and SHA-256 checksum.",
                    errorTitle = null,
                    errorDetail = null,
                    recoveryHint = null,
                    noticeMessage = null
                )
            }
            val result = repository.importManifestFromUri(uri)
            result.fold(
                onSuccess = { manifest ->
                    val installed = _uiState.value.installed
                    val currentPkg = _uiState.value.importedPackage
                    val report = if (currentPkg != null) {
                        UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, currentPkg, manifest)
                    } else {
                        UpdateCompatibilityEvaluator.evaluateManifestOnly(installed, manifest)
                    }
                    _uiState.update {
                        it.copy(
                            sidecarManifest = manifest,
                            releaseNotes = manifest.releaseNotes.ifEmpty { it.releaseNotes },
                            compatibilityReport = report,
                            stage = when {
                                currentPkg != null && report.overallCompatible -> UpdateStage.READY_FOR_MANUAL_INSTALL
                                currentPkg != null -> UpdateStage.FAILED
                                report.isUpgrade && report.overallCompatible -> UpdateStage.UPDATE_AVAILABLE
                                report.isSameVersion -> UpdateStage.UP_TO_DATE
                                else -> UpdateStage.FAILED
                            },
                            progressFraction = 1f,
                            statusTitle = "Manifest loaded: v${manifest.versionName}",
                            statusDetail = "Release notes and SHA-256 checksum loaded for offline verification.",
                            noticeMessage = "Update manifest loaded. Import the matching APK to complete verification.",
                            errorTitle = if (report.overallCompatible) null else "Manifest Check Failed",
                            errorDetail = if (report.overallCompatible) null else report.items.firstOrNull { it.status == CheckStatus.FAIL }?.detail,
                            recoveryHint = if (report.overallCompatible) null else "Verify you selected the correct AutoDeck manifest file."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            stage = UpdateStage.FAILED,
                            progressFraction = 0f,
                            statusTitle = "Manifest import failed",
                            statusDetail = err.localizedMessage ?: "Could not parse update manifest.",
                            errorTitle = "Invalid Manifest File",
                            errorDetail = err.localizedMessage ?: "The selected JSON file could not be validated.",
                            recoveryHint = "Existing installed AutoDeck version and settings were not changed."
                        )
                    }
                }
            )
        }
    }

    fun importPackageFromUri(uri: Uri) {
        if (_uiState.value.isBusy) return
        activeJob?.cancel()
        activeJob = scope.launch {
            val installed = repository.readInstalledVersionInfo()
            val activeManifest = _uiState.value.activeManifest
            _uiState.update {
                it.copy(
                    installed = installed,
                    stage = UpdateStage.IMPORTING_PACKAGE,
                    progressFraction = 0.05f,
                    statusTitle = "Importing update package from USB…",
                    statusDetail = "Preparing safe verification sandbox.",
                    errorTitle = null,
                    errorDetail = null,
                    recoveryHint = null,
                    noticeMessage = null
                )
            }

            val result = repository.importAndVerifyApkFromUri(
                uri = uri,
                installed = installed,
                expectedManifest = activeManifest,
                onProgress = { fraction, label ->
                    val nextStage = when {
                        fraction >= 0.80f -> UpdateStage.CHECKING_COMPATIBILITY
                        fraction >= 0.60f -> UpdateStage.VALIDATING_INTEGRITY
                        else -> UpdateStage.IMPORTING_PACKAGE
                    }
                    _uiState.update {
                        it.copy(
                            stage = nextStage,
                            progressFraction = fraction.coerceIn(0f, 1f),
                            statusTitle = when (nextStage) {
                                UpdateStage.IMPORTING_PACKAGE -> "Importing package…"
                                UpdateStage.VALIDATING_INTEGRITY -> "Validating integrity…"
                                else -> "Checking compatibility…"
                            },
                            statusDetail = label
                        )
                    }
                }
            )

            result.fold(
                onSuccess = { outcome ->
                    val now = System.currentTimeMillis()
                    val pkg = outcome.importedPackage
                    val report = outcome.compatibilityReport
                    val verLabel = pkg.archiveVersionName?.let {
                        "v$it (${pkg.archiveVersionCode ?: "?"})"
                    } ?: pkg.displayName

                    val updatedHistory = repository.appendHistory(
                        UpdateHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampEpochMs = now,
                            source = UpdateSourceKind.USB_PACKAGE,
                            versionLabel = verLabel,
                            outcome = if (report.overallCompatible) "Verified" else "Blocked",
                            summary = if (report.overallCompatible) {
                                "Integrity & compatibility passed. Ready for manual Android install."
                            } else {
                                report.items.firstOrNull { it.status == CheckStatus.FAIL }?.detail
                                    ?: "Compatibility verification failed."
                            }
                        )
                    )

                    _uiState.update {
                        it.copy(
                            importedPackage = pkg,
                            compatibilityReport = report,
                            stage = if (report.overallCompatible) {
                                UpdateStage.READY_FOR_MANUAL_INSTALL
                            } else {
                                UpdateStage.FAILED
                            },
                            progressFraction = 1f,
                            statusTitle = if (report.overallCompatible) {
                                "Package verified — ready for manual install"
                            } else {
                                "Update package blocked safely"
                            },
                            statusDetail = if (report.overallCompatible) {
                                "$verLabel passed integrity & compatibility checks. Follow manual Android install steps."
                            } else {
                                "The package failed one or more safety checks and was discarded from cache."
                            },
                            errorTitle = if (report.overallCompatible) null else "Package Verification Failed",
                            errorDetail = if (report.overallCompatible) {
                                null
                            } else {
                                report.items.firstOrNull { it.status == CheckStatus.FAIL }?.detail
                                    ?: "One or more integrity or compatibility checks failed."
                            },
                            recoveryHint = if (report.overallCompatible) {
                                null
                            } else {
                                "Your installed AutoDeck app and all user settings remain untouched. Select a signed, compatible AutoDeck APK."
                            },
                            noticeMessage = if (report.overallCompatible && !report.canSafelyUpgrade) {
                                "Review warning items below before proceeding with manual installation."
                            } else {
                                null
                            },
                            history = updatedHistory
                        )
                    }
                },
                onFailure = { err ->
                    val now = System.currentTimeMillis()
                    val updatedHistory = repository.appendHistory(
                        UpdateHistoryEntry(
                            id = UUID.randomUUID().toString(),
                            timestampEpochMs = now,
                            source = UpdateSourceKind.USB_PACKAGE,
                            versionLabel = "USB Import",
                            outcome = "Failed",
                            summary = err.localizedMessage ?: "Import failed safely."
                        )
                    )
                    _uiState.update {
                        it.copy(
                            stage = UpdateStage.FAILED,
                            progressFraction = 0f,
                            statusTitle = "Import failed safely",
                            statusDetail = err.localizedMessage ?: "Could not import the selected update file.",
                            errorTitle = "Update Import Failed",
                            errorDetail = err.localizedMessage ?: "Unable to read or verify the selected package.",
                            recoveryHint = "Nothing was installed and your settings remain unchanged. Reconnect USB and retry.",
                            history = updatedHistory
                        )
                    }
                }
            )
        }
    }

    fun saveManifestUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isNotEmpty() && UpdateManifestCodec.validateHttpsUrlStrict(trimmed) == null) {
            _uiState.update {
                it.copy(
                    errorTitle = "HTTPS Required",
                    errorDetail = "Only HTTPS URLs without embedded credentials are permitted for online update manifests.",
                    recoveryHint = "Enter an https:// URL or leave blank to use USB offline updates only."
                )
            }
            return
        }
        scope.launch {
            repository.saveManifestUrl(trimmed)
            _uiState.update {
                it.copy(
                    manifestUrl = trimmed,
                    showEndpointConfigDialog = false,
                    errorTitle = null,
                    errorDetail = null,
                    recoveryHint = null,
                    noticeMessage = if (trimmed.isEmpty()) {
                        "Online update URL cleared. USB offline updates remain available."
                    } else {
                        "HTTPS update manifest URL saved."
                    }
                )
            }
        }
    }

    fun createPreUpdateBackup() {
        if (_uiState.value.isBackupInProgress) return
        scope.launch {
            _uiState.update {
                it.copy(
                    isBackupInProgress = true,
                    errorTitle = null,
                    errorDetail = null,
                    noticeMessage = null
                )
            }
            val label = "Pre-Update v${_uiState.value.installed.versionName}"
            val result = backupRepository.createBackup(
                backupName = label,
                sections = BackupSection.entries.toSet()
            )
            result.fold(
                onSuccess = { saved ->
                    _uiState.update {
                        it.copy(
                            isBackupInProgress = false,
                            lastBackupLabel = saved.backupName,
                            noticeMessage = "Saved backup \"${saved.backupName}\" locally. Your settings are protected."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isBackupInProgress = false,
                            errorTitle = "Backup Failed",
                            errorDetail = err.localizedMessage ?: "Could not create a pre-update settings backup.",
                            recoveryHint = "Open Device Backup Centre to retry or export settings to USB."
                        )
                    }
                }
            )
        }
    }

    fun clearStagedPackage() {
        repository.clearStagedPackage()
        _uiState.update {
            it.copy(
                importedPackage = null,
                compatibilityReport = it.activeManifest?.let { m ->
                    UpdateCompatibilityEvaluator.evaluateManifestOnly(it.installed, m)
                },
                stage = if (it.remoteManifest != null && it.remoteManifest.versionCode > it.installed.versionCode) {
                    UpdateStage.UPDATE_AVAILABLE
                } else {
                    UpdateStage.IDLE
                },
                progressFraction = 0f,
                statusTitle = "Staged package cleared",
                statusDetail = "Temporary verification cache was cleaned. Installed app and settings are unchanged.",
                errorTitle = null,
                errorDetail = null,
                recoveryHint = null,
                noticeMessage = "Cached update file removed."
            )
        }
    }

    fun setShowManualInstallDialog(show: Boolean) {
        _uiState.update { it.copy(showManualInstallDialog = show) }
    }

    fun setShowEndpointConfigDialog(show: Boolean) {
        _uiState.update { it.copy(showEndpointConfigDialog = show) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorTitle = null, errorDetail = null, recoveryHint = null) }
    }

    fun destroy() {
        activeJob?.cancel()
        scope.cancel()
    }
}
