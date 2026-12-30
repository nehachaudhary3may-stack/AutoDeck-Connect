package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.permissions.AppPermissionCentreController
import com.example.permissions.AppPermissionCentreUiState
import com.example.permissions.AppPermissionClassifier
import com.example.permissions.AppPermissionCollector
import com.example.permissions.AppPermissionGroupSummary
import com.example.permissions.AutoDeckPermissionItem
import com.example.permissions.InstalledAppPermissionInfo
import com.example.permissions.PermissionCategory
import com.example.permissions.PermissionCentreTab
import com.example.permissions.PermissionGrantStatus
import com.example.permissions.PermissionSettingsTarget
import com.example.ui.permissions.AppPermissionCentreScreenContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AppPermissionCentreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakePermissionCollector(
        context: Context,
        private val autoDeckPerms: List<AutoDeckPermissionItem>,
        private val apps: List<InstalledAppPermissionInfo>
    ) : AppPermissionCollector(context) {
        override fun getAndroidReleaseVersion(): String = "10"
        override fun getAndroidSdkVersion(): Int = 29
        override fun collectAutoDeckPermissions(): List<AutoDeckPermissionItem> = autoDeckPerms
        override suspend fun loadInstalledAppPermissions(): List<InstalledAppPermissionInfo> = apps
    }

    @Test
    fun classifierGroupsPermissionsAndCountsGrantsAccurately() {
        val perms = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.CAMERA
        )
        val granted = PackageInfo.REQUESTED_PERMISSION_GRANTED
        val flags = intArrayOf(granted, 0, granted, 0, 0, granted)

        val groups = AppPermissionClassifier.buildGroupSummaries(perms, flags, granted)
        val loc = groups.first { it.category == PermissionCategory.LOCATION }
        assertEquals(1, loc.grantedCount)
        assertEquals(2, loc.totalCount)
        assertEquals("Partial (1/2)", loc.statusLabel)

        val mic = groups.first { it.category == PermissionCategory.MICROPHONE }
        assertEquals("Granted (1/1)", mic.statusLabel)

        val storage = groups.first { it.category == PermissionCategory.STORAGE }
        assertEquals("Denied (0/1)", storage.statusLabel)

        assertEquals(
            "Access Fine Location",
            AppPermissionClassifier.readablePermissionName(Manifest.permission.ACCESS_FINE_LOCATION)
        )
    }

    @Test
    fun collectorBuildsValidAndroidSettingsIntentsAndReportsScopedStorageHonestly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val collector = AppPermissionCollector(context)

        val perms = collector.collectAutoDeckPermissions()
        val storageItem = perms.first { it.category == PermissionCategory.STORAGE }
        assertEquals(PermissionGrantStatus.SCOPED_ONLY, storageItem.status)
        assertTrue(perms.any { it.category == PermissionCategory.LOCATION })
        assertTrue(perms.any { it.category == PermissionCategory.MICROPHONE })
        assertTrue(perms.any { it.category == PermissionCategory.PHONE })

        val appDetailsIntent = collector.buildSettingsIntent(PermissionSettingsTarget.APP_DETAILS, "com.example.maps")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appDetailsIntent.action)
        assertEquals("package:com.example.maps", appDetailsIntent.dataString)

        val usageIntent = collector.buildSettingsIntent(PermissionSettingsTarget.USAGE_ACCESS)
        assertEquals(Settings.ACTION_USAGE_ACCESS_SETTINGS, usageIntent.action)
    }

    @Test
    fun controllerFiltersAppsAndAutoDeckPermissionsByQueryCategoryAndSystemFlag() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val autoDeckPerms = listOf(
            AutoDeckPermissionItem(
                id = "loc",
                title = "Location (GPS)",
                manifestPermission = Manifest.permission.ACCESS_FINE_LOCATION,
                category = PermissionCategory.LOCATION,
                status = PermissionGrantStatus.DENIED,
                isRequiredForCore = true,
                featureLabel = "Trip Computer",
                whyNeeded = "Tracks speed and distance.",
                troubleshootingSteps = "Enable in Settings."
            ),
            AutoDeckPermissionItem(
                id = "mic",
                title = "Microphone",
                manifestPermission = Manifest.permission.RECORD_AUDIO,
                category = PermissionCategory.MICROPHONE,
                status = PermissionGrantStatus.GRANTED,
                isRequiredForCore = false,
                featureLabel = "Creta Voice",
                whyNeeded = "Listens for voice commands.",
                troubleshootingSteps = "Allow mic."
            )
        )
        val apps = listOf(
            InstalledAppPermissionInfo(
                packageName = context.packageName,
                label = "AutoDeck",
                isAutoDeck = true,
                isSystemApp = false,
                requestedPermissionsCount = 2,
                grantedPermissionsCount = 1,
                categorySummaries = listOf(
                    AppPermissionGroupSummary(PermissionCategory.LOCATION, 0, 1, listOf(Manifest.permission.ACCESS_FINE_LOCATION)),
                    AppPermissionGroupSummary(PermissionCategory.MICROPHONE, 1, 1, listOf(Manifest.permission.RECORD_AUDIO))
                )
            ),
            InstalledAppPermissionInfo(
                packageName = "com.google.android.apps.maps",
                label = "Maps",
                isSystemApp = false,
                requestedPermissionsCount = 1,
                grantedPermissionsCount = 1,
                categorySummaries = listOf(
                    AppPermissionGroupSummary(PermissionCategory.LOCATION, 1, 1, listOf(Manifest.permission.ACCESS_FINE_LOCATION))
                )
            ),
            InstalledAppPermissionInfo(
                packageName = "com.android.systemui",
                label = "System UI",
                isSystemApp = true,
                permissionsExposed = false
            )
        )
        val controller = AppPermissionCentreController(context, FakePermissionCollector(context, autoDeckPerms, apps))
        controller.refresh()

        assertEquals(2, controller.uiState.value.autoDeckPermissions.size)
        assertEquals(1, controller.uiState.value.missingRequiredCount)
        assertEquals(2, controller.uiState.value.filteredInstalledApps.size) // excludes system app by default

        controller.toggleShowSystemApps(true)
        assertEquals(3, controller.uiState.value.filteredInstalledApps.size)

        controller.selectCategoryFilter(PermissionCategory.LOCATION)
        assertEquals(1, controller.uiState.value.filteredAutoDeckPermissions.size)
        assertEquals(2, controller.uiState.value.filteredInstalledApps.size)

        controller.updateSearchQuery("maps")
        assertEquals("com.google.android.apps.maps", controller.uiState.value.filteredInstalledApps.single().packageName)
        assertFalse(controller.uiState.value.isLoadingApps)
        controller.destroy()
    }

    @Test
    fun uiSwitchesTabsDisplaysTroubleshootingAndOpensIndividualAppSettings() {
        var openedAutoDeckTarget: PermissionSettingsTarget? = null
        var openedAppPackage: String? = null

        val permItem = AutoDeckPermissionItem(
            id = "perm_location",
            title = "Location (GPS)",
            manifestPermission = Manifest.permission.ACCESS_FINE_LOCATION,
            category = PermissionCategory.LOCATION,
            status = PermissionGrantStatus.DENIED,
            isRequiredForCore = true,
            featureLabel = "Trip Computer & Parking",
            whyNeeded = "Needed for real GPS speed and parked pin.",
            troubleshootingSteps = "Open Android Settings and allow Location.",
            settingsTarget = PermissionSettingsTarget.APP_DETAILS
        )
        val apps = listOf(
            InstalledAppPermissionInfo(
                packageName = "com.spotify.music",
                label = "Spotify",
                versionName = "8.9",
                requestedPermissionsCount = 1,
                grantedPermissionsCount = 1,
                categorySummaries = listOf(
                    AppPermissionGroupSummary(PermissionCategory.BLUETOOTH, 1, 1, listOf("android.permission.BLUETOOTH_CONNECT"))
                )
            ),
            InstalledAppPermissionInfo(
                packageName = "com.oem.hiddenapp",
                label = "OEM Service",
                permissionsExposed = false
            )
        )

        composeTestRule.setContent {
            val state = remember {
                mutableStateOf(
                    AppPermissionCentreUiState(
                        activeTab = PermissionCentreTab.AUTODECK_STATUS,
                        autoDeckPermissions = listOf(permItem),
                        installedApps = apps,
                        selectedAppPackage = "com.spotify.music",
                        androidReleaseVersion = "10",
                        androidSdkVersion = 29
                    )
                )
            }
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                AppPermissionCentreScreenContent(
                    uiState = state.value,
                    onSelectTab = { state.value = state.value.copy(activeTab = it) },
                    onSelectCategory = { state.value = state.value.copy(selectedCategoryFilter = it) },
                    onSearchQueryChange = { state.value = state.value.copy(searchQuery = it) },
                    onToggleShowSystemApps = { state.value = state.value.copy(showSystemApps = it) },
                    onSelectApp = { state.value = state.value.copy(selectedAppPackage = it) },
                    onOpenAutoDeckPermissionSettings = { openedAutoDeckTarget = it },
                    onOpenAppSettings = { openedAppPackage = it },
                    onRefresh = {},
                    onDismissError = {},
                    onDismissNotice = {},
                    onBack = {}
                )
            }
        }

        // AutoDeck Status tab
        composeTestRule.onNodeWithTag("permission_centre_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("permission_security_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("permission_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Needed for real GPS speed and parked pin.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Open Android Settings and allow Location.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("permission_open_settings_perm_location").performScrollTo().performClick()
        assertEquals(PermissionSettingsTarget.APP_DETAILS, openedAutoDeckTarget)

        // Switch to Installed Apps tab
        composeTestRule.onNodeWithTag("permission_tab_installed_apps").performClick()
        composeTestRule.onNodeWithTag("permission_app_detail_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("permission_open_app_info_button").performClick()
        assertEquals("com.spotify.music", openedAppPackage)

        // Select app whose permissions are not exposed by Android
        composeTestRule.onNodeWithTag("permission_app_row_com.oem.hiddenapp").performScrollTo().performClick()
        composeTestRule.onNodeWithText(
            "Android did not expose requested permission details for this application. Tap Open App Info & Permissions above to inspect it in Android Settings."
        ).assertIsDisplayed()

        composeTestRule.onNodeWithTag("permission_search_input").performTextInput("spot")
        composeTestRule.onNodeWithTag("permission_app_row_com.spotify.music").assertIsDisplayed()
    }
}
