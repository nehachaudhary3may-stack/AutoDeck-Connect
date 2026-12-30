package com.example.permissions

import android.content.Context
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

/**
 * Controller for AutoDeck App Permission Centre.
 * Strictly read-only inspection — never silently grants or revokes permissions.
 */
class AppPermissionCentreController(
    context: Context,
    private val collector: AppPermissionCollector = AppPermissionCollector(context)
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loadAppsJob: Job? = null

    private val _uiState = MutableStateFlow(
        AppPermissionCentreUiState(
            androidReleaseVersion = collector.getAndroidReleaseVersion(),
            androidSdkVersion = collector.getAndroidSdkVersion()
        )
    )
    val uiState: StateFlow<AppPermissionCentreUiState> = _uiState.asStateFlow()

    fun refresh(showNotice: Boolean = false) {
        val autoDeckPerms = collector.collectAutoDeckPermissions()
        _uiState.update { state ->
            state.copy(
                autoDeckPermissions = autoDeckPerms,
                androidReleaseVersion = collector.getAndroidReleaseVersion(),
                androidSdkVersion = collector.getAndroidSdkVersion(),
                isLoadingApps = true,
                errorMessage = null,
                noticeMessage = if (showNotice) "Permission status refreshed from Android." else state.noticeMessage,
                lastRefreshedEpochMs = System.currentTimeMillis()
            )
        }

        loadAppsJob?.cancel()
        loadAppsJob = scope.launch {
            runCatching { collector.loadInstalledAppPermissions() }
                .onSuccess { apps ->
                    _uiState.update { state ->
                        val nextSelected = state.selectedAppPackage?.takeIf { pkg ->
                            apps.any { it.packageName == pkg }
                        } ?: apps.firstOrNull()?.packageName
                        state.copy(
                            installedApps = apps,
                            selectedAppPackage = nextSelected,
                            isLoadingApps = false,
                            lastRefreshedEpochMs = System.currentTimeMillis()
                        )
                    }
                }
                .onFailure { ex ->
                    _uiState.update { state ->
                        state.copy(
                            isLoadingApps = false,
                            errorMessage = ex.message ?: "Unable to read installed app permissions from Android."
                        )
                    }
                }
        }
    }

    fun selectTab(tab: PermissionCentreTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectCategoryFilter(category: PermissionCategory) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query.take(80)) }
    }

    fun toggleShowSystemApps(show: Boolean) {
        _uiState.update { it.copy(showSystemApps = show) }
    }

    fun selectApp(packageName: String) {
        _uiState.update { it.copy(selectedAppPackage = packageName) }
    }

    fun openPermissionSettings(
        activityContext: Context,
        target: PermissionSettingsTarget,
        packageName: String = activityContext.packageName
    ) {
        collector.openSettings(activityContext, target, packageName)
            .onFailure { ex ->
                _uiState.update {
                    it.copy(
                        errorMessage = ex.message ?: "Android did not open the requested settings screen."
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
        loadAppsJob?.cancel()
        scope.cancel()
    }
}
