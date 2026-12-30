package com.example.backup

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Controller for AutoDeck Device Backup Centre.
 * Enforces validation before importing and explicit confirmation before restoring.
 */
class DeviceBackupController(
    context: Context,
    private val repository: DeviceBackupRepository = DeviceBackupRepository(context)
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(
        DeviceBackupUiState(appVersionName = repository.getAppVersionName())
    )
    val uiState: StateFlow<DeviceBackupUiState> = _uiState.asStateFlow()

    fun refresh() {
        scope.launch {
            val backups = repository.listSavedBackups()
            _uiState.update {
                it.copy(
                    savedBackups = backups,
                    appVersionName = repository.getAppVersionName()
                )
            }
        }
    }

    fun updateBackupNameDraft(name: String) {
        _uiState.update { it.copy(backupNameDraft = name.take(40)) }
    }

    fun toggleSection(section: BackupSection) {
        _uiState.update { state ->
            val next = state.selectedSections.toMutableSet()
            if (section in next) {
                if (next.size > 1) next.remove(section)
            } else {
                next.add(section)
            }
            state.copy(selectedSections = next)
        }
    }

    fun createBackup() {
        val state = _uiState.value
        if (state.isBusy) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, noticeMessage = null) }
        scope.launch {
            repository.createBackup(state.backupNameDraft, state.selectedSections)
                .onSuccess { created ->
                    val list = repository.listSavedBackups()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            backupNameDraft = "",
                            savedBackups = list,
                            noticeMessage = "Backup \"${created.backupName}\" created offline."
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = ex.message ?: "Unable to create backup."
                        )
                    }
                }
        }
    }

    fun requestRestoreSavedBackup(meta: SavedBackupMetadata) {
        if (!meta.isValid) {
            _uiState.update {
                it.copy(
                    errorMessage = meta.validationError
                        ?: "This backup file is corrupted and cannot be restored."
                )
            }
            return
        }
        scope.launch {
            when (val res = repository.readAndValidateSavedBackup(meta.fileName)) {
                is BackupValidationResult.Valid -> {
                    _uiState.update {
                        it.copy(
                            pendingRestoreBackup = res.envelope,
                            pendingRestoreSourceLabel = meta.fileName,
                            errorMessage = null
                        )
                    }
                }
                is BackupValidationResult.Invalid -> {
                    _uiState.update {
                        it.copy(errorMessage = "Restore blocked: ${res.reason}")
                    }
                }
            }
        }
    }

    fun importBackupFromUri(uri: Uri?) {
        if (uri == null) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, noticeMessage = null) }
        scope.launch {
            when (val res = repository.importAndValidateFromUri(uri)) {
                is BackupValidationResult.Valid -> {
                    val saved = repository.saveValidatedEnvelope(res.envelope).getOrNull()
                    val list = repository.listSavedBackups()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            savedBackups = list,
                            pendingRestoreBackup = res.envelope,
                            pendingRestoreSourceLabel = saved?.fileName ?: "Imported file",
                            noticeMessage = "Backup validated successfully. Confirm below to restore settings."
                        )
                    }
                }
                is BackupValidationResult.Invalid -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = "Import rejected: ${res.reason} Your current settings were not changed."
                        )
                    }
                }
            }
        }
    }

    fun confirmRestore() {
        val target = _uiState.value.pendingRestoreBackup ?: return
        _uiState.update {
            it.copy(
                pendingRestoreBackup = null,
                pendingRestoreSourceLabel = "",
                isBusy = true,
                errorMessage = null,
                noticeMessage = null
            )
        }
        scope.launch {
            repository.restoreBackup(target)
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            noticeMessage = "Restored \"${target.backupName}\" ($count settings updated)."
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = ex.message ?: "Restore failed. Existing settings were preserved."
                        )
                    }
                }
        }
    }

    fun cancelRestore() {
        _uiState.update {
            it.copy(pendingRestoreBackup = null, pendingRestoreSourceLabel = "")
        }
    }

    fun exportBackupToUri(meta: SavedBackupMetadata, uri: Uri?) {
        if (uri == null) return
        _uiState.update { it.copy(isBusy = true, errorMessage = null, noticeMessage = null) }
        scope.launch {
            repository.exportBackupToUri(meta.fileName, uri)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            noticeMessage = "Exported \"${meta.backupName}\" to selected storage."
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = ex.message ?: "Unable to export backup file."
                        )
                    }
                }
        }
    }

    fun requestDeleteBackup(meta: SavedBackupMetadata) {
        _uiState.update { it.copy(pendingDeleteBackup = meta) }
    }

    fun cancelDeleteBackup() {
        _uiState.update { it.copy(pendingDeleteBackup = null) }
    }

    fun confirmDeleteBackup() {
        val target = _uiState.value.pendingDeleteBackup ?: return
        _uiState.update { it.copy(pendingDeleteBackup = null) }
        scope.launch {
            val deleted = repository.deleteSavedBackup(target.fileName)
            val list = repository.listSavedBackups()
            _uiState.update {
                it.copy(
                    savedBackups = list,
                    noticeMessage = if (deleted) "Deleted backup \"${target.backupName}\"." else null,
                    errorMessage = if (!deleted) "Unable to delete backup file." else null
                )
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    fun destroy() {
        scope.cancel()
    }
}
