package com.example.ui.maps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.MapThemeMode
import com.example.maps.MapsGpsStatus
import com.example.maps.MapsGpsTelemetry
import com.example.maps.OfflineMapStyleResolver
import com.example.maps.OfflinePlaceResult
import com.example.maps.OfflineRouteOption
import com.example.maps.PlaceCategory
import com.example.maps.PlacesSearchOutcome
import com.example.maps.RegionalCatalogEntry
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Integrated AutoDeck Maps automotive cockpit UI inspired by Hyundai/Kia ccNC infotainment.
 *
 * Stateless UI surface driven purely by [AutoDeckMapsUiState] so both runtime head-unit operation
 * and Robolectric Compose UI verification work deterministically.
 */
@Composable
fun AutoDeckMapsScreen(
    uiState: AutoDeckMapsUiState,
    externalMapsAppLabel: String?,
    onBack: () -> Unit,
    onMapMovedManually: (lat: Double, lon: Double, zoom: Double, byUserGesture: Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (PlaceCategory) -> Unit,
    onSelectDestination: (OfflinePlaceResult) -> Unit,
    onToggleSavePlace: (OfflinePlaceResult) -> Unit,
    onSelectRouteOption: (Int) -> Unit,
    onStartNavigation: () -> Unit,
    onStopNavigation: () -> Unit,
    onRecenterGps: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onToggle3dPerspective: () -> Unit,
    onToggleHeadingUp: () -> Unit,
    onToggleVoiceMuted: () -> Unit,
    onSetThemeMode: (MapThemeMode) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenExternalMapsApp: () -> Unit,
    onRefreshEnvironment: () -> Unit,
    onImportUsbZipClick: () -> Unit,
    onImportUsbFolderClick: (volumeId: String?) -> Unit,
    onStartDownload: (entry: RegionalCatalogEntry, customUrl: String) -> Unit,
    onCancelInstallOrDownload: () -> Unit,
    onClearResumeState: (packageId: String) -> Unit,
    onDismissOutcome: () -> Unit,
    onActivatePackage: (packageId: String) -> Unit,
    onDeletePackage: (packageId: String) -> Unit,
    onClearRecentDestinations: () -> Unit = {}
) {
    val palette = LocalAutoDeckTheme.current
    val effectiveTheme = remember(uiState.themePreference, palette.isLightTheme, palette.id) {
        OfflineMapStyleResolver.resolveEffectiveTheme(
            preference = uiState.themePreference,
            isLauncherLightTheme = palette.isLightTheme,
            isBeigeLauncherTheme = palette.id == AutoDeckThemeId.BEIGE
        )
    }
    val styleJson = remember(
        effectiveTheme,
        uiState.activePackage?.manifest?.packageId,
        uiState.styleRevision,
        uiState.localTileUrlTemplate
    ) {
        OfflineMapStyleResolver.buildStyleJson(
            theme = effectiveTheme,
            activePackage = uiState.activePackage,
            localTileUrlTemplate = uiState.localTileUrlTemplate,
            mbtilesMetadata = uiState.mbtilesMetadata
        )
    }

    var showSavedDrawer by remember { mutableStateOf(false) }
    var showSearchResults by remember { mutableStateOf(false) }
    var showMapSettings by remember { mutableStateOf(false) }
    var showOfflineManager by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundTop)
            .testTag("autodeck_maps_screen")
    ) {
        // 1. Full-screen MapLibre Native OpenGL ES map canvas
        MapLibreCanvasView(
            styleJson = styleJson,
            effectiveTheme = effectiveTheme,
            gps = uiState.gps,
            routeOptions = uiState.routeOptions,
            selectedRouteIndex = uiState.selectedRouteIndex,
            selectedDestination = uiState.selectedDestination,
            cameraCommand = uiState.cameraCommand,
            onMapMovedManually = onMapMovedManually,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Top Floating OEM Bar: Back, Search, Offline Maps Manager badge, Voice Mute, Map Settings
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelMid.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(50.dp)
                            .testTag("maps_back_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                            contentDescription = "Return to AutoDeck Home",
                            tint = palette.iconPrimary
                        )
                    }
                }

                // Destination / Place Search Field
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelMid.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = {
                            onSearchQueryChange(it)
                            showSavedDrawer = false
                            showSearchResults = true
                        },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Search offline Maharashtra cities, villages, petrol pumps…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = palette.textSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.search(),
                                contentDescription = null,
                                tint = palette.accent
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty() || showSearchResults) {
                                IconButton(
                                    onClick = {
                                        onSearchQueryChange("")
                                        showSearchResults = false
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.close(),
                                        contentDescription = "Clear Search",
                                        tint = palette.iconSubtle
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("maps_search_input")
                    )
                }

                // Saved Locations Quick Toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (showSavedDrawer) palette.accentContainer else palette.panelMid.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showSavedDrawer = !showSavedDrawer
                            if (showSavedDrawer) showSearchResults = false
                        }
                        .testTag("maps_saved_places_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.star(filled = true),
                            contentDescription = "Saved Locations",
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Saved (${uiState.savedPlaces.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }

                // Offline Maps Manager Trigger
                val activePkg = uiState.activePackage
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (activePkg == null) palette.warningAmber.copy(alpha = 0.22f) else palette.panelMid.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        if (activePkg == null) palette.warningAmber else palette.borderSubtle
                    ),
                    modifier = Modifier
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onRefreshEnvironment()
                            showOfflineManager = true
                        }
                        .testTag("maps_offline_manager_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.layers(),
                            contentDescription = "Offline Maps Manager",
                            tint = if (activePkg == null) palette.warningAmber else palette.statusGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = activePkg?.manifest?.regionName ?: "Offline Maps",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }

                // Voice Guidance Mute Toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelMid.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    IconButton(
                        onClick = onToggleVoiceMuted,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(50.dp)
                            .testTag("maps_voice_mute_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = uiState.isVoiceMuted),
                            contentDescription = if (uiState.isVoiceMuted) "Unmute Turn Voice" else "Mute Turn Voice",
                            tint = if (uiState.isVoiceMuted) palette.textSecondary else palette.accent
                        )
                    }
                }

                // Map Settings Button
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.panelMid.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    IconButton(
                        onClick = { showMapSettings = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(50.dp)
                            .testTag("maps_settings_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.settings(),
                            contentDescription = "Map Settings",
                            tint = palette.iconPrimary
                        )
                    }
                }
            }

            // Category Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlaceCategory.entries.forEach { cat ->
                    val selected = uiState.selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) palette.accent else palette.panelMid.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectCategory(cat)
                                showSavedDrawer = false
                                showSearchResults = true
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.displayLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) palette.onAccent else palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // 3. Left Floating Panel: Active Turn Guidance / Route Preview / Search Results / Saved Places / Honest Empty Package Banner
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(start = 16.dp, bottom = 74.dp)
                .widthIn(max = 430.dp)
        ) {
            when {
                uiState.isActiveNavigation && uiState.activeRoute != null -> {
                    ActiveGuidancePanel(
                        uiState = uiState,
                        route = uiState.activeRoute!!,
                        onStopNavigation = onStopNavigation
                    )
                }
                showSavedDrawer -> {
                    SavedPlacesPanel(
                        places = uiState.savedPlaces,
                        recentDestinations = uiState.recentDestinations,
                        onClose = { showSavedDrawer = false },
                        onSelectPlace = {
                            showSavedDrawer = false
                            onSelectDestination(it)
                        },
                        onToggleSave = onToggleSavePlace,
                        onClearRecents = onClearRecentDestinations
                    )
                }
                showSearchResults -> {
                    PlacesSearchPanel(
                        uiState = uiState,
                        onClose = { showSearchResults = false },
                        onOpenManager = {
                            showSearchResults = false
                            onRefreshEnvironment()
                            showOfflineManager = true
                        },
                        onSelectPlace = {
                            showSearchResults = false
                            onSelectDestination(it)
                        },
                        onToggleSave = onToggleSavePlace,
                        onClearRecents = onClearRecentDestinations
                    )
                }
                uiState.selectedDestination != null -> {
                    RoutePreviewPanel(
                        uiState = uiState,
                        destination = uiState.selectedDestination,
                        onClose = onStopNavigation,
                        onToggleSave = { onToggleSavePlace(uiState.selectedDestination) },
                        onSelectRoute = onSelectRouteOption,
                        onStartNavigation = onStartNavigation
                    )
                }
                uiState.activePackage == null -> {
                    NoOfflinePackageCard(
                        onOpenManager = {
                            onRefreshEnvironment()
                            showOfflineManager = true
                        }
                    )
                }
            }
        }

        // 4. Right-side Vertical Map Control Rail: Current Location, Zoom+, Zoom-, 2D/3D, Heading Mode
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(end = 16.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            MapControlButton(
                icon = AutoDeckKiaNavGlyphs.locationPin(),
                label = null,
                contentDescription = "Center on Current GPS Location",
                highlighted = uiState.isFollowingGps && uiState.gps.hasLocationFix,
                testTag = "maps_recenter_button",
                onClick = onRecenterGps
            )
            MapControlButton(
                icon = AutoDeckKiaNavGlyphs.add(),
                label = null,
                contentDescription = "Zoom In",
                testTag = "maps_zoom_in_button",
                onClick = onZoomIn
            )
            MapControlButton(
                icon = AutoDeckKiaNavGlyphs.minus(),
                label = null,
                contentDescription = "Zoom Out",
                testTag = "maps_zoom_out_button",
                onClick = onZoomOut
            )
            MapControlButton(
                icon = AutoDeckKiaNavGlyphs.layers(),
                label = if (uiState.is3dPerspective) "3D" else "2D",
                contentDescription = "Toggle 2D and 3D Map Tilt",
                highlighted = uiState.is3dPerspective,
                testTag = "maps_toggle_3d_button",
                onClick = onToggle3dPerspective
            )
            MapControlButton(
                icon = AutoDeckKiaNavGlyphs.compass(),
                label = if (uiState.isHeadingUp) "Course" else "North",
                contentDescription = "Toggle North-Up or Moving Course-Up",
                highlighted = uiState.isHeadingUp,
                testTag = "maps_toggle_heading_button",
                onClick = onToggleHeadingUp
            )
        }

        // 5. Bottom-Left Live GPS Telemetry & Status Pill
        GpsStatusBarPill(
            gps = uiState.gps,
            onRequestPermission = onRequestLocationPermission,
            onOpenLocationSettings = onOpenLocationSettings,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                .padding(start = 16.dp, bottom = 16.dp)
        )
    }

    if (showMapSettings) {
        MapSettingsDialog(
            uiState = uiState,
            externalMapsAppLabel = externalMapsAppLabel,
            onSetThemeMode = onSetThemeMode,
            onToggle3d = onToggle3dPerspective,
            onToggleVoiceMute = onToggleVoiceMuted,
            onOpenOfflineManager = {
                showMapSettings = false
                onRefreshEnvironment()
                showOfflineManager = true
            },
            onOpenExternalMapsApp = {
                showMapSettings = false
                onOpenExternalMapsApp()
            },
            onDismiss = { showMapSettings = false }
        )
    }

    if (showOfflineManager) {
        OfflineMapsManagerSheet(
            uiState = uiState,
            onDismiss = { showOfflineManager = false },
            onRefreshEnvironment = onRefreshEnvironment,
            onImportUsbZipClick = onImportUsbZipClick,
            onImportUsbFolderClick = onImportUsbFolderClick,
            onStartDownload = onStartDownload,
            onCancelInstallOrDownload = onCancelInstallOrDownload,
            onClearResumeState = onClearResumeState,
            onDismissOutcome = onDismissOutcome,
            onActivatePackage = onActivatePackage,
            onDeletePackage = onDeletePackage
        )
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    contentDescription: String,
    highlighted: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) palette.accentContainer else palette.panelMid.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, if (highlighted) palette.accent else palette.borderSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .widthIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) palette.accent else palette.iconPrimary,
                modifier = Modifier.size(22.dp)
            )
            if (!label.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun GpsStatusBarPill(
    gps: MapsGpsTelemetry,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val statusColor = when (gps.status) {
        MapsGpsStatus.LIVE -> palette.statusGreen
        MapsGpsStatus.SEARCHING, MapsGpsStatus.SIGNAL_LOST -> palette.warningAmber
        MapsGpsStatus.PERMISSION_REQUIRED,
        MapsGpsStatus.GPS_DISABLED,
        MapsGpsStatus.GPS_UNAVAILABLE -> palette.errorCoral
    }

    val text = when (gps.status) {
        MapsGpsStatus.LIVE -> {
            val acc = gps.accuracyMeters?.let { "±${it.roundToInt()} m" } ?: "GPS"
            val spd = "${gps.speedKmh.roundToInt()} km/h"
            val sats = if (gps.satellitesVisible > 0) " • ${gps.satellitesUsed}/${gps.satellitesVisible} sats" else ""
            "$spd • $acc$sats"
        }
        MapsGpsStatus.SEARCHING -> {
            if (gps.isLastKnownFallback) "Acquiring live fix (showing last known position)"
            else "Searching GPS satellites…"
        }
        MapsGpsStatus.SIGNAL_LOST -> "GPS Signal Lost — Waiting for signal"
        MapsGpsStatus.PERMISSION_REQUIRED -> "Location Permission Needed (Tap)"
        MapsGpsStatus.GPS_DISABLED -> "GPS Disabled (Tap to Enable)"
        MapsGpsStatus.GPS_UNAVAILABLE -> "GPS Hardware Unavailable"
    }

    val clickableMod = when (gps.status) {
        MapsGpsStatus.PERMISSION_REQUIRED -> Modifier.clickable(onClick = onRequestPermission)
        MapsGpsStatus.GPS_DISABLED -> Modifier.clickable(onClick = onOpenLocationSettings)
        else -> Modifier
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
        modifier = modifier
            .height(48.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .then(clickableMod)
            .testTag("maps_gps_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (gps.hasLocationFix) AutoDeckKiaNavGlyphs.locationPin(filled = true) else AutoDeckKiaNavGlyphs.warning(),
                contentDescription = gps.status.label,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoOfflinePackageCard(onOpenManager: () -> Unit) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.6f)),
        modifier = Modifier.testTag("maps_no_package_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.map(),
                    contentDescription = null,
                    tint = palette.warningAmber
                )
                Text(
                    text = "Offline Map Data Not Installed",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "AutoDeck Maps never renders fake roads or placeholder routes. Connect a USB pendrive containing the Maharashtra regional map package (manifest.json + MBTiles/PMTiles + places.sqlite + routing/) or open Offline Maps Manager.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Button(
                onClick = onOpenManager,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("maps_open_manager_cta")
            ) {
                Text("Open Offline Maps Manager")
            }
        }
    }
}

@Composable
private fun PlacesSearchPanel(
    uiState: AutoDeckMapsUiState,
    onClose: () -> Unit,
    onOpenManager: () -> Unit,
    onSelectPlace: (OfflinePlaceResult) -> Unit,
    onToggleSave: (OfflinePlaceResult) -> Unit,
    onClearRecents: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .testTag("maps_search_results_panel")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Offline Search • ${uiState.selectedCategory.displayLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Close Search Results", tint = palette.iconSubtle)
                }
            }

            if (uiState.isSearchingPlaces) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = palette.accent)
            } else {
                when (val outcome = uiState.searchOutcome) {
                    PlacesSearchOutcome.NoPackageInstalled -> {
                        if (uiState.recentDestinations.isNotEmpty() && uiState.searchQuery.isBlank()) {
                            RecentDestinationsHeader(onClearRecents = onClearRecents)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(uiState.recentDestinations, key = { "recent_${it.id}" }) { place ->
                                    PlaceRowCard(
                                        place = place,
                                        onSelect = { onSelectPlace(place) },
                                        onToggleSave = { onToggleSave(place) }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "No offline map package installed yet. Install Maharashtra data via Offline Maps Manager to search places.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Button(onClick = onOpenManager, modifier = Modifier.height(48.dp)) {
                                Text("Install Offline Map")
                            }
                        }
                    }
                    PlacesSearchOutcome.NoPlacesDatabaseInPackage -> {
                        Text(
                            text = "The active map package does not contain places.sqlite.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAmber
                        )
                    }
                    is PlacesSearchOutcome.Error -> {
                        Text(
                            text = outcome.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.errorCoral
                        )
                    }
                    is PlacesSearchOutcome.Success -> {
                        if (outcome.results.isEmpty() && (uiState.searchQuery.isNotBlank() || uiState.recentDestinations.isEmpty())) {
                            Text(
                                text = "No matching offline places found for your query.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (uiState.searchQuery.isBlank() && uiState.recentDestinations.isNotEmpty()) {
                                    item(key = "recent_header_in_search") {
                                        RecentDestinationsHeader(onClearRecents = onClearRecents)
                                    }
                                    items(uiState.recentDestinations.take(5), key = { "recent_search_${it.id}" }) { place ->
                                        PlaceRowCard(
                                            place = place,
                                            onSelect = { onSelectPlace(place) },
                                            onToggleSave = { onToggleSave(place) }
                                        )
                                    }
                                }
                                items(outcome.results, key = { it.id }) { place ->
                                    PlaceRowCard(
                                        place = place,
                                        onSelect = { onSelectPlace(place) },
                                        onToggleSave = { onToggleSave(place) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedPlacesPanel(
    places: List<OfflinePlaceResult>,
    recentDestinations: List<OfflinePlaceResult>,
    onClose: () -> Unit,
    onSelectPlace: (OfflinePlaceResult) -> Unit,
    onToggleSave: (OfflinePlaceResult) -> Unit,
    onClearRecents: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 400.dp)
            .testTag("maps_saved_places_panel")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved & Recent Destinations",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Close Saved Places", tint = palette.iconSubtle)
                }
            }
            if (places.isEmpty() && recentDestinations.isEmpty()) {
                Text(
                    text = "No saved or recent destinations yet. Bookmark or route to any place for one-tap offline access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (places.isNotEmpty()) {
                        item(key = "saved_header") {
                            Text(
                                text = "Saved Places (${places.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        items(places, key = { "saved_${it.id}" }) { place ->
                            PlaceRowCard(
                                place = place,
                                onSelect = { onSelectPlace(place) },
                                onToggleSave = { onToggleSave(place) }
                            )
                        }
                    }
                    if (recentDestinations.isNotEmpty()) {
                        item(key = "recent_destinations_section") {
                            RecentDestinationsHeader(
                                onClearRecents = onClearRecents,
                                modifier = Modifier.testTag("maps_recent_destinations_section")
                            )
                        }
                        items(recentDestinations, key = { "recent_${it.id}" }) { place ->
                            PlaceRowCard(
                                place = place,
                                onSelect = { onSelectPlace(place) },
                                onToggleSave = { onToggleSave(place) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentDestinationsHeader(
    onClearRecents: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Recent Destinations",
            style = MaterialTheme.typography.labelMedium,
            color = palette.accent,
            fontWeight = FontWeight.SemiBold
        )
        TextButton(
            onClick = onClearRecents,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("maps_clear_recents_button")
        ) {
            Text("Clear", color = palette.textSecondary)
        }
    }
}

@Composable
private fun PlaceRowCard(
    place: OfflinePlaceResult,
    onSelect: () -> Unit,
    onToggleSave: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitleParts = listOfNotNull(
                    place.categoryLabel.takeIf { it.isNotBlank() },
                    place.cityOrTown.ifBlank { place.district }.takeIf { it.isNotBlank() },
                    place.distanceMeters?.let { formatDistance(it) }
                )
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.star(filled = place.isSaved),
                    contentDescription = if (place.isSaved) "Remove Saved Place" else "Save Place",
                    tint = if (place.isSaved) palette.accent else palette.iconSubtle
                )
            }
        }
    }
}

@Composable
private fun RoutePreviewPanel(
    uiState: AutoDeckMapsUiState,
    destination: OfflinePlaceResult,
    onClose: () -> Unit,
    onToggleSave: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onStartNavigation: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("maps_route_preview_panel")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destination.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(destination.categoryLabel, destination.cityOrTown, destination.district)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = onToggleSave, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.star(filled = destination.isSaved),
                        contentDescription = "Save Destination",
                        tint = if (destination.isSaved) palette.accent else palette.iconSubtle
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Close Destination", tint = palette.iconSubtle)
                }
            }

            if (uiState.isCalculatingRoute) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = palette.accent)
                    Text("Calculating offline route…", color = palette.textSecondary)
                }
            } else if (uiState.routeOptions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.routeOptions.forEachIndexed { idx, opt ->
                        val selected = idx == uiState.selectedRouteIndex
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectRoute(idx) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = formatEta(opt.etaMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${formatDistance(opt.distanceMeters)} • ${opt.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = onStartNavigation,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("maps_start_guidance_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.navigation(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start Offline Guidance")
                }
            } else if (!uiState.routeStatusTitle.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = uiState.routeStatusTitle.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.warningAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.routeStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveGuidancePanel(
    uiState: AutoDeckMapsUiState,
    route: OfflineRouteOption,
    onStopNavigation: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val step = uiState.currentTurnStep
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid.copy(alpha = 0.96f),
        border = BorderStroke(1.5.dp, palette.accent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("maps_active_guidance_panel")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.navigation(filled = true),
                        contentDescription = null,
                        tint = palette.onAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = step?.instructionText ?: "Follow active route",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val detail = listOfNotNull(
                        step?.streetName?.takeIf { it.isNotBlank() },
                        step?.distanceMeters?.let { formatDistance(it) }
                    ).joinToString(" • ")
                    if (detail.isNotBlank()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ETA ${formatEta(route.etaMs)} • ${formatDistance(route.distanceMeters)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.statusGreen,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                OutlinedButton(
                    onClick = onStopNavigation,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("maps_stop_guidance_button")
                ) {
                    Text("End Route", color = palette.errorCoral)
                }
            }
        }
    }
}

@Composable
private fun MapSettingsDialog(
    uiState: AutoDeckMapsUiState,
    externalMapsAppLabel: String?,
    onSetThemeMode: (MapThemeMode) -> Unit,
    onToggle3d: () -> Unit,
    onToggleVoiceMute: () -> Unit,
    onOpenOfflineManager: () -> Unit,
    onOpenExternalMapsApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AutoDeck Maps Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Map Theme", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapThemeMode.entries.forEach { mode ->
                        val selected = uiState.themePreference == mode
                        OutlinedButton(
                            onClick = { onSetThemeMode(mode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) palette.accent else palette.borderSubtle
                            )
                        ) {
                            Text(if (selected) "✓ ${mode.label}" else mode.label)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onToggle3d, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(if (uiState.is3dPerspective) "3D Perspective" else "2D Top-Down")
                    }
                    OutlinedButton(onClick = onToggleVoiceMute, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(if (uiState.isVoiceMuted) "Voice Muted" else "Voice On")
                    }
                }
                Button(
                    onClick = onOpenOfflineManager,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Offline Maps Manager")
                }
                if (!externalMapsAppLabel.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onOpenExternalMapsApp,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Open $externalMapsAppLabel (External)")
                    }
                }
                Text(
                    text = "Offline Note: Real-time traffic and live road closures require an active internet connection and are not available offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

private fun formatDistance(meters: Double): String {
    return if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1f km", meters / 1_000.0)
    } else {
        "${meters.roundToInt()} m"
    }
}

private fun formatEta(etaMs: Long): String {
    val totalMinutes = (etaMs / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return if (hours > 0L) "${hours}h ${mins}m" else "${mins} min"
}
