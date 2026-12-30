package com.example.ui.menu

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.connectivity.ConnectivityTransportSummary
import com.example.data.LauncherPreferences
import com.example.launcher.InstalledApp
import com.example.menu.VehicleShortcutId
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemSosHeaderButton
import com.example.ui.icons.StyledAppIcon
import com.example.ui.icons.UniversalAutoDeckIcon
import com.example.ui.icons.UniversalIconMode
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * AutoDeck 2.0 Premium Vehicle & Apps Menu.
 *
 * Strictly structured in two sections with Vehicle Functions ALWAYS above Installed Applications:
 *   - SECTION A: VEHICLE FUNCTIONS (10 primary + 8 additional automotive shortcuts)
 *   - SECTION B: INSTALLED APPLICATIONS (real detected Android apps, safe launch, refresh)
 *
 * Supports Edit Menu mode (reorder with accessible left/right controls, rename, universal icon picker,
 * custom uploaded icon via Photo Picker, pin favourites, hide/show, and Reset to Default confirmation).
 */
@Composable
fun VehicleAndAppsMenuScreen(
    systemStatus: SystemStatusState,
    connectivitySummary: ConnectivityTransportSummary,
    preferences: LauncherPreferences,
    installedApps: List<InstalledApp>,
    isLoadingApps: Boolean,
    onBackToHome: () -> Unit,
    onVehicleShortcutClick: (VehicleShortcutId) -> Unit,
    onAppClick: (InstalledApp) -> Unit,
    onRefreshApps: () -> Unit,
    onAutoDeckSettingsClick: () -> Unit,
    onMoveVehicleShortcut: (String, Int) -> Unit,
    onSaveVehicleCustomization: (
        shortcutKey: String,
        customName: String,
        iconKey: String,
        modeOverride: UniversalIconMode?,
        isHidden: Boolean,
        isPinned: Boolean,
        clearCustomImage: Boolean
    ) -> Unit,
    onImportVehicleIcon: (String, Uri) -> Unit,
    onMoveInstalledApp: (String, Int, List<String>) -> Unit,
    onToggleFavoriteApp: (String) -> Unit,
    onToggleHideApp: (String) -> Unit,
    onSaveAppCustomization: (
        packageName: String,
        customName: String,
        iconKey: String,
        modeOverride: UniversalIconMode?,
        clearCustomImage: Boolean
    ) -> Unit,
    onImportAppIcon: (String, Uri) -> Unit,
    onResetMenuToDefault: () -> Unit,
    onOpenSplitScreen: () -> Unit = {},
    onOpenDrivingModes: () -> Unit = {},
    onOpenJourneyJournal: () -> Unit = {},
    onOpenAmbientStudio: () -> Unit = {},
    onOpenUsbFileCentre: () -> Unit = {},
    onOpenAutomationStudio: () -> Unit = {},
    onOpenLayoutSwitcher: () -> Unit = {},
    onOpenShortcutManager: () -> Unit = {},
    onOpenScreensaverStudio: () -> Unit = {},
    onOpenParkingMemory: () -> Unit = {},
    onOpenPhotoGallery: () -> Unit = {},
    onOpenMediaLibrary: () -> Unit = {},
    onOpenStartupStudio: () -> Unit = {},
    onOpenThemeGallery: () -> Unit = {},
    onOpenPerformanceCentre: () -> Unit = {},
    onOpenVoiceCustomizer: () -> Unit = {},
    onOpenPassengerMode: () -> Unit = {},
    onOpenDrivingReminders: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenAppUsageDashboard: () -> Unit = {},
    onOpenDeviceManager: () -> Unit = {},
    onOpenDashboardStudio: () -> Unit = {},
    onOpenSmartAppDock: () -> Unit = {},
    onOpenRecentActivity: () -> Unit = {},
    onOpenWallpaperStudio: () -> Unit = {},
    onOpenFuelFinder: () -> Unit = {},
    onOpenEmergencyInfo: () -> Unit = {},
    onOpenKnowledgeCentre: () -> Unit = {},
    onOpenPermissionCentre: () -> Unit = {},
    onOpenBackupCentre: () -> Unit = {},
    onOpenDisplayCalibration: () -> Unit = {},
    onOpenUpdateCentre: () -> Unit = {},
    onOpenWearableManager: () -> Unit = {},
    onOpenDriverProfiles: () -> Unit = {}
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isEditMode by rememberSaveable { mutableStateOf(false) }
    var showHiddenInEdit by rememberSaveable { mutableStateOf(true) }
    var showResetConfirm by remember { mutableStateOf(false) }

    var editingVehicleId by remember { mutableStateOf<VehicleShortcutId?>(null) }
    var editingApp by remember { mutableStateOf<InstalledApp?>(null) }

    val valetConfig = preferences.valetModeConfig
    val quietConfig = preferences.quietModeConfig
    val query = searchQuery.trim().lowercase()

    val orderedVehicleIds = remember(preferences.vehicleMenuOrder) {
        VehicleShortcutId.normalizeOrder(preferences.vehicleMenuOrder)
    }

    val visibleVehicleShortcuts = remember(
        orderedVehicleIds,
        preferences.vehicleMenuCustomizations,
        valetConfig,
        isEditMode,
        showHiddenInEdit,
        query
    ) {
        orderedVehicleIds.filter { id ->
            val custom = preferences.vehicleMenuCustomizations[id.key]
            val userHidden = custom?.isHidden == true
            val valetHidden = valetConfig.isEnabled && id.key in valetConfig.hiddenVehicleShortcutKeys
            if (!isEditMode && (userHidden || valetHidden)) return@filter false
            if (isEditMode && !showHiddenInEdit && userHidden) return@filter false
            if (query.isNotEmpty()) {
                val resolvedTitle = custom?.resolvedTitle(id.defaultTitle) ?: id.defaultTitle
                resolvedTitle.lowercase().contains(query) || id.defaultSubtitle.lowercase().contains(query)
            } else {
                true
            }
        }
    }

    val pinnedVehicleShortcuts = remember(visibleVehicleShortcuts, preferences.vehicleMenuCustomizations, query) {
        if (query.isNotEmpty()) emptyList()
        else visibleVehicleShortcuts.filter {
            preferences.vehicleMenuCustomizations[it.key]?.isPinned == true
        }
    }

    val orderedInstalledApps = remember(
        installedApps,
        preferences.installedAppOrder,
        preferences.hiddenAppPackages,
        preferences.installedAppCustomizations,
        valetConfig,
        isEditMode,
        showHiddenInEdit,
        query
    ) {
        val rank = preferences.installedAppOrder.withIndex().associate { it.value to it.index }
        val sorted = installedApps.sortedWith(
            compareBy<InstalledApp> { rank[it.packageName] ?: Int.MAX_VALUE }
                .thenBy { it.label.lowercase() }
        )
        sorted.filter { app ->
            val userHidden = app.packageName in preferences.hiddenAppPackages
            val valetHidden = valetConfig.isEnabled && app.packageName in valetConfig.hiddenAppPackages
            if (!isEditMode && (userHidden || valetHidden)) return@filter false
            if (isEditMode && !showHiddenInEdit && userHidden) return@filter false
            if (query.isNotEmpty()) {
                val resolved = preferences.installedAppCustomizations[app.packageName]?.resolvedLabel(app.label) ?: app.label
                resolved.lowercase().contains(query) || app.packageName.lowercase().contains(query)
            } else {
                true
            }
        }
    }

    val pinnedApps = remember(orderedInstalledApps, preferences.favoriteAppPackages, query) {
        if (query.isNotEmpty()) emptyList()
        else {
            val favSet = preferences.favoriteAppPackages.toSet()
            orderedInstalledApps.filter { it.packageName in favSet }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 12.dp)
            .testTag("vehicle_and_apps_menu_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal OEM Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBackToHome()
                },
                modifier = Modifier.testTag("menu_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back to Home",
                    tint = palette.iconPrimary
                )
            }
            Text(
                text = "Menu",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            if (valetConfig.isEnabled) {
                StatusPill(
                    icon = AutoDeckKiaNavGlyphs.lock(),
                    label = "Valet Active",
                    tint = palette.warningAmber,
                    testTag = "menu_valet_active_pill"
                )
            }
            if (quietConfig.isEnabled) {
                StatusPill(
                    icon = AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
                    label = "Quiet Mode",
                    tint = palette.accent,
                    testTag = "menu_quiet_active_pill"
                )
            }

            Spacer(Modifier.weight(1f))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search functions & apps", maxLines = 1) },
                leadingIcon = { Icon(AutoDeckKiaNavGlyphs.search(), contentDescription = null, tint = palette.iconSubtle) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Clear search", tint = palette.iconSubtle)
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.panelMid,
                    unfocusedContainerColor = palette.panelMid,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .width(220.dp)
                    .testTag("menu_search_input")
            )

            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenSplitScreen()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_split_screen_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.layers(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Split Screen", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenScreensaverStudio()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_screensaver_studio_button")
            ) {
                Icon(
                    imageVector = com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs.clock(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Screensaver", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDrivingModes()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_driving_modes_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.car(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Driving Modes", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenJourneyJournal()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_journey_journal_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.history(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Journal", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenAmbientStudio()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_ambient_studio_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.palette(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ambient", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenUsbFileCentre()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_usb_file_centre_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("USB Files", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenAutomationStudio()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_automation_studio_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.layers(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Automations", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenLayoutSwitcher()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_layout_switcher_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.gridApps(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Layouts", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDashboardStudio()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_dashboard_studio_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.layers(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Dashboard Studio", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenSmartAppDock()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_smart_app_dock_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.tune(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("App Dock", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenRecentActivity()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_recent_activity_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.history(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Activity", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenWallpaperStudio()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_wallpaper_studio_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.image(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Wallpapers", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenFuelFinder()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_fuel_finder_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.fuel(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Fuel Finder", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenEmergencyInfo()
                },
                border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.errorCoral.copy(alpha = 0.14f),
                    contentColor = palette.errorCoral
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_emergency_info_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.emergencySiren(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Emergency SOS", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenShortcutManager()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_shortcut_manager_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.star(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Shortcuts", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenParkingMemory()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_parking_memory_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.locationPin(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Parking", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenPhotoGallery()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_photo_gallery_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.image(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gallery", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenMediaLibrary()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_media_library_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Media Library", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenStartupStudio()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_startup_studio_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.car(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Startup", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenThemeGallery()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_theme_gallery_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.palette(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Themes", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenPerformanceCentre()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_performance_centre_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.info(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Health", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenVoiceCustomizer()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_voice_customizer_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.mic(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Voice", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenPassengerMode()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_passenger_mode_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Passenger", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDrivingReminders()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_driving_reminders_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.bell(muted = false), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Reminders", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenSearch()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_search_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.search(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Search", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenAppUsageDashboard()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_app_usage_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.history(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Usage", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDeviceManager()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_device_manager_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Devices", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenKnowledgeCentre()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_knowledge_centre_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.document(filled = true), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Help", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenPermissionCentre()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_permission_centre_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.shield(filled = true), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Permissions", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenBackupCentre()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_backup_centre_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Backup", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDisplayCalibration()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_display_calibration_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.tune(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Display", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenUpdateCentre()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_update_centre_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.download(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Updates", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenWearableManager()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_wearable_manager_button")
            ) {
                Icon(AutoDeckKiaVehicleMediaGlyphs.clock(filled = false), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Wearables", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDriverProfiles()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.panelMid,
                    contentColor = palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_driver_profiles_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.person(filled = false), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Profiles", maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    isEditMode = !isEditMode
                },
                border = BorderStroke(1.dp, if (isEditMode) palette.accent else palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isEditMode) palette.accentContainer else palette.panelMid,
                    contentColor = if (isEditMode) palette.accent else palette.textPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("menu_edit_toggle_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isEditMode) "Done" else "Edit Menu")
            }
            }

            IconButton(
                onClick = {
                    playUiClick()
                    onAutoDeckSettingsClick()
                },
                modifier = Modifier.testTag("menu_settings_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.settings(),
                    contentDescription = "AutoDeck Settings",
                    tint = palette.iconPrimary
                )
            }

            OemSosHeaderButton(
                onClick = onOpenEmergencyInfo,
                showLabel = true,
                isCompact = true,
                testTag = "menu_sos_header_button"
            )
        }

        // Edit Mode Toolbar
        AnimatedVisibility(visible = isEditMode, enter = fadeIn(tween(180)), exit = fadeOut(tween(150))) {
            Surface(
                color = palette.panelMid,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Edit Mode: Tap any card to rename, change icon, pin or hide. Use arrows to reorder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            playUiClick()
                            showHiddenInEdit = !showHiddenInEdit
                        }
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.visibility(visible = showHiddenInEdit),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (showHiddenInEdit) "Showing Hidden" else "Hidden Filtered")
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            showResetConfirm = true
                        },
                        border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("menu_reset_default_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, tint = palette.errorCoral, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset to Default", color = palette.errorCoral)
                    }
                }
            }
        }

        // Main Scrollable Two-Section Infotainment Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("menu_main_grid")
        ) {
            // Optional Pinned Favourites Strip
            if ((pinnedVehicleShortcuts.isNotEmpty() || pinnedApps.isNotEmpty()) && !isEditMode) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "pinned_header") {
                    SectionHeaderRow(
                        icon = AutoDeckKiaNavGlyphs.pin(),
                        title = "Pinned Favourites",
                        count = pinnedVehicleShortcuts.size + pinnedApps.size
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "pinned_strip") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(pinnedVehicleShortcuts, key = { "pin_v_${it.key}" }) { id ->
                            val custom = preferences.vehicleMenuCustomizations[id.key]
                            Surface(
                                color = palette.panelMid,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        playUiClick()
                                        onVehicleShortcutClick(id)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UniversalAutoDeckIcon(
                                        iconKey = custom?.resolvedIconKey(id.defaultIconKey) ?: id.defaultIconKey,
                                        contentDescription = null,
                                        size = 32.dp,
                                        customImagePath = custom?.customImagePath,
                                        modeOverride = custom?.iconModeOverride
                                    )
                                    Text(
                                        text = custom?.resolvedTitle(id.defaultTitle) ?: id.defaultTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        items(pinnedApps, key = { "pin_a_${it.uniqueKey}" }) { app ->
                            val custom = preferences.installedAppCustomizations[app.packageName]
                            Surface(
                                color = palette.panelMid,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        playUiClick()
                                        onAppClick(app)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StyledAppIcon(
                                        drawable = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(30.dp),
                                        cacheKey = app.packageName
                                    )
                                    Text(
                                        text = custom?.resolvedLabel(app.label) ?: app.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ==========================================================
            // SECTION A: VEHICLE FUNCTIONS (ALWAYS ABOVE INSTALLED APPS)
            // ==========================================================
            item(span = { GridItemSpan(maxLineSpan) }, key = "section_vehicle_header") {
                SectionHeaderRow(
                    icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                    title = "Vehicle Functions",
                    count = visibleVehicleShortcuts.size,
                    testTag = "menu_section_vehicle_functions"
                )
            }

            itemsIndexed(
                items = visibleVehicleShortcuts,
                key = { _, id -> "veh_${id.key}" }
            ) { index, id ->
                val custom = preferences.vehicleMenuCustomizations[id.key]
                val title = custom?.resolvedTitle(id.defaultTitle) ?: id.defaultTitle
                val iconKey = custom?.resolvedIconKey(id.defaultIconKey) ?: id.defaultIconKey
                val isActive = when (id) {
                    VehicleShortcutId.VALET_MODE -> valetConfig.isEnabled
                    VehicleShortcutId.QUIET_MODE -> quietConfig.isEnabled
                    VehicleShortcutId.CONNECTIVITY_CENTRE -> systemStatus.isBluetoothConnected
                    VehicleShortcutId.PHONE_PROJECTION ->
                        connectivitySummary.androidAutoActiveSession || connectivitySummary.appleCarPlayActiveSession
                    else -> false
                }
                val badgeText = when {
                    custom?.isHidden == true -> "Hidden"
                    id == VehicleShortcutId.VALET_MODE && valetConfig.isEnabled -> "Active"
                    id == VehicleShortcutId.QUIET_MODE && quietConfig.isEnabled -> "On"
                    id == VehicleShortcutId.CLIMATE -> "No HW"
                    else -> null
                }

                VehicleFunctionCard(
                    title = title,
                    subtitle = id.defaultSubtitle,
                    iconKey = iconKey,
                    customImagePath = custom?.customImagePath,
                    iconModeOverride = custom?.iconModeOverride,
                    isActive = isActive,
                    isDimmed = custom?.isHidden == true,
                    badgeText = badgeText,
                    isEditMode = isEditMode,
                    canMoveLeft = index > 0,
                    canMoveRight = index < visibleVehicleShortcuts.lastIndex,
                    onMoveLeft = { onMoveVehicleShortcut(id.key, -1) },
                    onMoveRight = { onMoveVehicleShortcut(id.key, +1) },
                    onClick = {
                        playUiClick()
                        if (isEditMode) {
                            editingVehicleId = id
                        } else {
                            onVehicleShortcutClick(id)
                        }
                    },
                    testTag = "vehicle_shortcut_${id.key}"
                )
            }

            // ==========================================================
            // SECTION B: INSTALLED APPLICATIONS (ALWAYS BELOW VEHICLE)
            // ==========================================================
            item(span = { GridItemSpan(maxLineSpan) }, key = "section_apps_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeaderRow(
                        icon = AutoDeckKiaNavGlyphs.gridApps(),
                        title = "Installed Applications",
                        count = orderedInstalledApps.size,
                        testTag = "menu_section_installed_apps"
                    )
                    IconButton(
                        onClick = {
                            playUiClick()
                            onRefreshApps()
                        },
                        modifier = Modifier.testTag("menu_refresh_apps_button")
                    ) {
                        if (isLoadingApps) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.refresh(),
                                contentDescription = "Refresh installed applications",
                                tint = palette.iconSubtle
                            )
                        }
                    }
                }
            }

            if (orderedInstalledApps.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "apps_empty") {
                    Surface(
                        color = palette.panelMid,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isLoadingApps) "Scanning installed applications..."
                            else if (query.isNotEmpty()) "No apps match \"$searchQuery\"."
                            else "No launchable apps detected on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                val appOrderSnapshot = orderedInstalledApps.map { it.packageName }
                itemsIndexed(
                    items = orderedInstalledApps,
                    key = { _, app -> "app_${app.uniqueKey}" }
                ) { index, app ->
                    val custom = preferences.installedAppCustomizations[app.packageName]
                    val isFav = app.packageName in preferences.favoriteAppPackages
                    val isHidden = app.packageName in preferences.hiddenAppPackages
                    InstalledAppMenuCard(
                        app = app,
                        displayName = custom?.resolvedLabel(app.label) ?: app.label,
                        customIconKey = custom?.iconKey.orEmpty(),
                        customImagePath = custom?.customImagePath,
                        iconModeOverride = custom?.iconModeOverride,
                        isFavorite = isFav,
                        isHidden = isHidden,
                        isEditMode = isEditMode,
                        canMoveLeft = index > 0,
                        canMoveRight = index < orderedInstalledApps.lastIndex,
                        onMoveLeft = { onMoveInstalledApp(app.packageName, -1, appOrderSnapshot) },
                        onMoveRight = { onMoveInstalledApp(app.packageName, +1, appOrderSnapshot) },
                        onToggleFavorite = { onToggleFavoriteApp(app.packageName) },
                        onToggleHidden = { onToggleHideApp(app.packageName) },
                        onClick = {
                            playUiClick()
                            if (isEditMode) {
                                editingApp = app
                            } else {
                                onAppClick(app)
                            }
                        }
                    )
                }
            }
        }
    }

    // Customize Vehicle Shortcut Dialog
    editingVehicleId?.let { id ->
        val existing = preferences.vehicleMenuCustomizations[id.key]
        MenuItemCustomizeDialog(
            titleLabel = existing?.resolvedTitle(id.defaultTitle) ?: id.defaultTitle,
            defaultName = id.defaultTitle,
            defaultIconKey = id.defaultIconKey,
            initialCustomName = existing?.customName.orEmpty(),
            initialIconKey = existing?.iconKey.orEmpty(),
            initialCustomImagePath = existing?.customImagePath.orEmpty(),
            initialModeOverride = existing?.iconModeOverride,
            showHideAndPin = true,
            initialHidden = existing?.isHidden == true,
            initialPinned = existing?.isPinned == true,
            onDismiss = { editingVehicleId = null },
            onPickCustomImage = { uri -> onImportVehicleIcon(id.key, uri) },
            onSave = { name, iconKey, mode, hidden, pinned, clearImg ->
                onSaveVehicleCustomization(id.key, name, iconKey, mode, hidden, pinned, clearImg)
                editingVehicleId = null
            }
        )
    }

    // Customize Installed App Dialog
    editingApp?.let { app ->
        val existing = preferences.installedAppCustomizations[app.packageName]
        MenuItemCustomizeDialog(
            titleLabel = existing?.resolvedLabel(app.label) ?: app.label,
            defaultName = app.label,
            defaultIconKey = "apps",
            initialCustomName = existing?.customName.orEmpty(),
            initialIconKey = existing?.iconKey.orEmpty(),
            initialCustomImagePath = existing?.customImagePath.orEmpty(),
            initialModeOverride = existing?.iconModeOverride,
            showHideAndPin = false,
            onDismiss = { editingApp = null },
            onPickCustomImage = { uri -> onImportAppIcon(app.packageName, uri) },
            onSave = { name, iconKey, mode, _, _, clearImg ->
                onSaveAppCustomization(app.packageName, name, iconKey, mode, clearImg)
                editingApp = null
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = palette.notificationCardBg,
            title = { Text("Reset Menu to Default?", color = palette.textPrimary) },
            text = {
                Text(
                    "This restores default vehicle shortcut order, names, icons, and visibility. Valet Mode and Quiet Mode settings will not be changed.",
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetMenuToDefault()
                        showResetConfirm = false
                        isEditMode = false
                    },
                    modifier = Modifier.testTag("menu_confirm_reset_button")
                ) {
                    Text("Reset", color = palette.errorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeaderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    count: Int,
    testTag: String = ""
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textSecondary
        )
        Text(
            text = "• $count",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun StatusPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    testTag: String
) {
    Surface(
        color = tint.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = tint)
        }
    }
}

@Composable
private fun VehicleFunctionCard(
    title: String,
    subtitle: String,
    iconKey: String,
    customImagePath: String?,
    iconModeOverride: UniversalIconMode?,
    isActive: Boolean,
    isDimmed: Boolean,
    badgeText: String?,
    isEditMode: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    val bgColor by animateColorAsState(
        targetValue = if (isActive) palette.accentContainer else palette.panelMid,
        animationSpec = tween(180),
        label = "veh_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) palette.accent else palette.borderSubtle,
        animationSpec = tween(180),
        label = "veh_card_border"
    )

    Surface(
        color = bgColor.copy(alpha = if (isDimmed) 0.52f else 1f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (palette.isLightTheme) 3.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                UniversalAutoDeckIcon(
                    iconKey = iconKey,
                    contentDescription = title,
                    size = 44.dp,
                    isActive = isActive,
                    customImagePath = customImagePath,
                    modeOverride = iconModeOverride
                )
                Spacer(Modifier.width(6.dp))
                if (badgeText != null) {
                    Surface(
                        color = if (isActive) palette.accent.copy(alpha = 0.22f) else palette.panelElevated,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) palette.accent else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onMoveLeft,
                        enabled = canMoveLeft,
                        modifier = Modifier.testTag("${testTag}_move_left")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.chevronLeft(),
                            contentDescription = "Move left",
                            tint = if (canMoveLeft) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = onMoveRight,
                        enabled = canMoveRight,
                        modifier = Modifier.testTag("${testTag}_move_right")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                            contentDescription = "Move right",
                            tint = if (canMoveRight) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledAppMenuCard(
    app: InstalledApp,
    displayName: String,
    customIconKey: String,
    customImagePath: String?,
    iconModeOverride: UniversalIconMode?,
    isFavorite: Boolean,
    isHidden: Boolean,
    isEditMode: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        color = palette.panelMid.copy(alpha = if (isHidden) 0.52f else 1f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        shadowElevation = if (palette.isLightTheme) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("installed_app_card_${app.packageName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!customImagePath.isNullOrBlank() || customIconKey.isNotBlank()) {
                UniversalAutoDeckIcon(
                    iconKey = customIconKey.ifBlank { "apps" },
                    contentDescription = displayName,
                    size = 46.dp,
                    customImagePath = customImagePath,
                    modeOverride = iconModeOverride
                )
            } else {
                StyledAppIcon(
                    drawable = app.icon,
                    contentDescription = displayName,
                    modifier = Modifier.size(46.dp),
                    cacheKey = app.packageName
                )
            }

            Text(
                text = displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            if (isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = onMoveLeft, enabled = canMoveLeft) {
                        Icon(AutoDeckKiaNavGlyphs.chevronLeft(), contentDescription = "Move app left")
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.star(filled = isFavorite),
                            contentDescription = "Pin app",
                            tint = if (isFavorite) palette.accent else palette.iconSubtle
                        )
                    }
                    IconButton(onClick = onToggleHidden) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.visibility(visible = !isHidden),
                            contentDescription = "Toggle app visibility",
                            tint = palette.iconSubtle
                        )
                    }
                    IconButton(onClick = onMoveRight, enabled = canMoveRight) {
                        Icon(AutoDeckKiaNavGlyphs.chevronRight(), contentDescription = "Move app right")
                    }
                }
            }
        }
    }
}
