package com.example.permissions

import android.graphics.drawable.Drawable
import androidx.compose.runtime.Immutable
import java.util.Locale

enum class PermissionCentreTab(val key: String, val label: String) {
    AUTODECK_STATUS("autodeck_status", "AutoDeck Status"),
    INSTALLED_APPS("installed_apps", "Installed Apps")
}

enum class PermissionCategory(val key: String, val label: String) {
    ALL("all", "All"),
    LOCATION("location", "Location"),
    MICROPHONE("microphone", "Microphone"),
    PHONE("phone", "Phone & Calls"),
    STORAGE("storage", "Storage"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    CAMERA("camera", "Camera"),
    CALENDAR("calendar", "Calendar"),
    NOTIFICATIONS("notifications", "Notifications"),
    SPECIAL("special", "Special Access"),
    OTHER("other", "Other")
}

enum class PermissionGrantStatus(val label: String, val isHealthy: Boolean) {
    GRANTED("Granted", true),
    DENIED("Not Granted", false),
    SPECIAL_NOT_GRANTED("Needs System Toggle", false),
    NOT_REQUIRED_ON_OS("Not Required on This Android", true),
    SCOPED_ONLY("Scoped Access Only", true),
    NOT_DECLARED("Not Declared", true)
}

enum class PermissionSettingsTarget {
    APP_DETAILS,
    WRITE_SETTINGS,
    USAGE_ACCESS,
    NOTIFICATION_LISTENER,
    LOCATION_SETTINGS,
    HOME_SETTINGS,
    BLUETOOTH_SETTINGS
}

@Immutable
data class AutoDeckPermissionItem(
    val id: String,
    val title: String,
    val manifestPermission: String,
    val category: PermissionCategory,
    val status: PermissionGrantStatus,
    val isRequiredForCore: Boolean,
    val featureLabel: String,
    val whyNeeded: String,
    val troubleshootingSteps: String,
    val settingsTarget: PermissionSettingsTarget = PermissionSettingsTarget.APP_DETAILS
)

@Immutable
data class AppPermissionGroupSummary(
    val category: PermissionCategory,
    val grantedCount: Int,
    val totalCount: Int,
    val permissions: List<String> = emptyList()
) {
    val statusLabel: String
        get() = when {
            totalCount <= 0 -> "None"
            grantedCount == totalCount -> "Granted ($grantedCount/$totalCount)"
            grantedCount == 0 -> "Denied (0/$totalCount)"
            else -> "Partial ($grantedCount/$totalCount)"
        }
}

@Immutable
data class InstalledAppPermissionInfo(
    val packageName: String,
    val label: String,
    val versionName: String = "",
    val isAutoDeck: Boolean = false,
    val isSystemApp: Boolean = false,
    val permissionsExposed: Boolean = true,
    val requestedPermissionsCount: Int = 0,
    val grantedPermissionsCount: Int = 0,
    val categorySummaries: List<AppPermissionGroupSummary> = emptyList(),
    val icon: Drawable? = null
) {
    fun hasCategory(category: PermissionCategory): Boolean {
        if (category == PermissionCategory.ALL) return true
        return categorySummaries.any { it.category == category && it.totalCount > 0 }
    }
}

@Immutable
data class AppPermissionCentreUiState(
    val activeTab: PermissionCentreTab = PermissionCentreTab.AUTODECK_STATUS,
    val autoDeckPermissions: List<AutoDeckPermissionItem> = emptyList(),
    val installedApps: List<InstalledAppPermissionInfo> = emptyList(),
    val selectedAppPackage: String? = null,
    val selectedCategoryFilter: PermissionCategory = PermissionCategory.ALL,
    val searchQuery: String = "",
    val showSystemApps: Boolean = false,
    val isLoadingApps: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val androidReleaseVersion: String = "",
    val androidSdkVersion: Int = 0,
    val lastRefreshedEpochMs: Long = 0L
) {
    val grantedCoreCount: Int
        get() = autoDeckPermissions.count { it.isRequiredForCore && it.status.isHealthy }

    val totalCoreCount: Int
        get() = autoDeckPermissions.count { it.isRequiredForCore }

    val missingRequiredCount: Int
        get() = autoDeckPermissions.count { it.isRequiredForCore && !it.status.isHealthy }

    val missingOptionalCount: Int
        get() = autoDeckPermissions.count { !it.isRequiredForCore && !it.status.isHealthy }

    val totalGrantedCount: Int
        get() = autoDeckPermissions.count { it.status.isHealthy }

    val filteredAutoDeckPermissions: List<AutoDeckPermissionItem>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            return autoDeckPermissions.filter { item ->
                val catMatch = selectedCategoryFilter == PermissionCategory.ALL ||
                    item.category == selectedCategoryFilter
                val queryMatch = q.isEmpty() ||
                    item.title.lowercase(Locale.ROOT).contains(q) ||
                    item.featureLabel.lowercase(Locale.ROOT).contains(q) ||
                    item.whyNeeded.lowercase(Locale.ROOT).contains(q) ||
                    item.manifestPermission.lowercase(Locale.ROOT).contains(q)
                catMatch && queryMatch
            }
        }

    val filteredInstalledApps: List<InstalledAppPermissionInfo>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            return installedApps.filter { app ->
                val sysMatch = showSystemApps || !app.isSystemApp || app.isAutoDeck
                val catMatch = app.hasCategory(selectedCategoryFilter)
                val queryMatch = q.isEmpty() ||
                    app.label.lowercase(Locale.ROOT).contains(q) ||
                    app.packageName.lowercase(Locale.ROOT).contains(q)
                sysMatch && catMatch && queryMatch
            }
        }

    val selectedApp: InstalledAppPermissionInfo?
        get() {
            val pkg = selectedAppPackage ?: return filteredInstalledApps.firstOrNull()
            return installedApps.firstOrNull { it.packageName == pkg }
                ?: filteredInstalledApps.firstOrNull()
        }
}

object AppPermissionClassifier {

    fun classifyManifestPermission(permission: String): PermissionCategory {
        val p = permission.uppercase(Locale.ROOT)
        return when {
            p.contains("ACCESS_FINE_LOCATION") ||
                p.contains("ACCESS_COARSE_LOCATION") ||
                p.contains("ACCESS_BACKGROUND_LOCATION") -> PermissionCategory.LOCATION
            p.contains("RECORD_AUDIO") ||
                p.contains("FOREGROUND_SERVICE_MICROPHONE") -> PermissionCategory.MICROPHONE
            p.contains("CALL_PHONE") ||
                p.contains("READ_PHONE_STATE") ||
                p.contains("READ_PHONE_NUMBERS") ||
                p.contains("ANSWER_PHONE_CALLS") ||
                p.contains("READ_CALL_LOG") ||
                p.contains("WRITE_CALL_LOG") ||
                p.contains("READ_CONTACTS") ||
                p.contains("WRITE_CONTACTS") -> PermissionCategory.PHONE
            p.contains("READ_EXTERNAL_STORAGE") ||
                p.contains("WRITE_EXTERNAL_STORAGE") ||
                p.contains("MANAGE_EXTERNAL_STORAGE") ||
                p.contains("READ_MEDIA_AUDIO") ||
                p.contains("READ_MEDIA_VIDEO") ||
                p.contains("READ_MEDIA_IMAGES") -> PermissionCategory.STORAGE
            p.contains("BLUETOOTH_CONNECT") ||
                p.contains("BLUETOOTH_SCAN") ||
                p.contains("BLUETOOTH_ADVERTISE") ||
                p == "ANDROID.PERMISSION.BLUETOOTH" ||
                p == "ANDROID.PERMISSION.BLUETOOTH_ADMIN" -> PermissionCategory.BLUETOOTH
            p.contains("CAMERA") -> PermissionCategory.CAMERA
            p.contains("READ_CALENDAR") || p.contains("WRITE_CALENDAR") -> PermissionCategory.CALENDAR
            p.contains("POST_NOTIFICATIONS") ||
                p.contains("BIND_NOTIFICATION_LISTENER_SERVICE") -> PermissionCategory.NOTIFICATIONS
            p.contains("WRITE_SETTINGS") ||
                p.contains("PACKAGE_USAGE_STATS") ||
                p.contains("SYSTEM_ALERT_WINDOW") -> PermissionCategory.SPECIAL
            else -> PermissionCategory.OTHER
        }
    }

    fun readablePermissionName(permission: String): String {
        val short = permission.substringAfterLast('.')
        return short
            .lowercase(Locale.ROOT)
            .split('_')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }
    }

    fun buildGroupSummaries(
        requestedPermissions: Array<String>?,
        requestedPermissionFlags: IntArray?,
        grantedFlagMask: Int
    ): List<AppPermissionGroupSummary> {
        if (requestedPermissions.isNullOrEmpty()) return emptyList()
        val trackedCategories = listOf(
            PermissionCategory.LOCATION,
            PermissionCategory.MICROPHONE,
            PermissionCategory.STORAGE,
            PermissionCategory.PHONE,
            PermissionCategory.BLUETOOTH,
            PermissionCategory.CAMERA,
            PermissionCategory.CALENDAR,
            PermissionCategory.NOTIFICATIONS,
            PermissionCategory.SPECIAL
        )
        val grouped = linkedMapOf<PermissionCategory, MutableList<Pair<String, Boolean>>>()
        requestedPermissions.forEachIndexed { index, perm ->
            val category = classifyManifestPermission(perm)
            if (category in trackedCategories) {
                val flags = requestedPermissionFlags?.getOrNull(index) ?: 0
                val granted = (flags and grantedFlagMask) != 0
                grouped.getOrPut(category) { mutableListOf() }.add(perm to granted)
            }
        }
        return trackedCategories.mapNotNull { cat ->
            val entries = grouped[cat] ?: return@mapNotNull null
            AppPermissionGroupSummary(
                category = cat,
                grantedCount = entries.count { it.second },
                totalCount = entries.size,
                permissions = entries.map { it.first }
            )
        }
    }
}
