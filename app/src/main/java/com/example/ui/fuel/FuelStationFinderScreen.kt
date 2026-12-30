package com.example.ui.fuel

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.fuel.FuelDataStatus
import com.example.fuel.FuelFinderUiState
import com.example.fuel.FuelLocationState
import com.example.fuel.FuelStation
import com.example.fuel.FuelStationFinderController
import com.example.fuel.FuelStationMath
import com.example.fuel.FuelStationSource
import com.example.fuel.FuelViewMode
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun FuelStationFinderRoute(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val controller = remember(context) { FuelStationFinderController(context) }
    val state by controller.uiState.collectAsStateWithLifecycle()

    val noNavAppMessage = stringResource(R.string.fuel_finder_no_nav_app)
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.refresh()
    }

    LaunchedEffect(controller) {
        controller.refresh()
    }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    FuelStationFinderScreen(
        state = state,
        onBack = onBack,
        onRefresh = { controller.refresh() },
        onSearchQueryChange = { controller.updateSearchQuery(it) },
        onViewModeChange = { controller.selectViewMode(it) },
        onRadiusChange = { controller.selectRadius(it) },
        onSelectStation = { controller.selectStation(it) },
        onRequestLocationPermission = {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        },
        onOpenLocationSettings = { controller.openLocationSettings() },
        onNavigateToStation = { station ->
            if (!controller.openStationNavigation(station)) {
                onShowMessage(noNavAppMessage)
            }
        },
        onOpenGenericNavSearch = {
            if (!controller.openGenericFuelSearchInNavApp()) {
                onShowMessage(noNavAppMessage)
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuelStationFinderScreen(
    state: FuelFinderUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onViewModeChange: (FuelViewMode) -> Unit,
    onRadiusChange: (Int) -> Unit,
    onSelectStation: (String?) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onNavigateToStation: (FuelStation) -> Unit,
    onOpenGenericNavSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val selectedStation = remember(state.stations, state.selectedStationId) {
        state.stations.firstOrNull { it.id == state.selectedStationId } ?: state.stations.firstOrNull()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("fuel_finder_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Navigation Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fuel_finder_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.fuel_finder_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildStatusSummaryLine(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("fuel_finder_status_summary")
                    )
                }

                // Map / List segmented buttons
                FuelViewMode.entries.forEach { mode ->
                    val selected = state.viewMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onViewModeChange(mode)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mode == FuelViewMode.MAP) {
                                    AutoDeckKiaNavGlyphs.map(filled = selected)
                                } else {
                                    AutoDeckKiaNavGlyphs.menu(filled = selected)
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(mode.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent,
                            selectedLeadingIconColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("fuel_view_${mode.name.lowercase()}")
                    )
                }

                OutlinedButton(
                    enabled = !state.isRefreshing,
                    onClick = {
                        playUiClick()
                        onRefresh()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fuel_finder_refresh_button")
                ) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.refresh(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.fuel_finder_refresh), color = palette.textPrimary, maxLines = 1)
                }
            }

            // Search Bar & Radius Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            stringResource(R.string.fuel_finder_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.search(),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onSearchQueryChange("")
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("fuel_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = "Clear search",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.panelMid,
                        unfocusedContainerColor = palette.panelMid,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fuel_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FuelStationMath.RADIUS_OPTIONS_METERS.forEach { radius ->
                        val selected = state.radiusMeters == radius
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                onRadiusChange(radius)
                            },
                            label = { Text("${radius / 1000} km", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fuel_radius_${radius / 1000}km")
                        )
                    }
                }
            }

            // Honest Permission / Offline / Error Banner
            FuelStatusNoticeBanner(
                state = state,
                onRequestLocationPermission = onRequestLocationPermission,
                onOpenLocationSettings = onOpenLocationSettings,
                onOpenGenericNavSearch = onOpenGenericNavSearch
            )

            // Main Content Area (Map or List)
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 780.dp
                when {
                    state.status == FuelDataStatus.LOADING && state.stations.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = palette.accent)
                                Text(
                                    text = "Searching nearby petrol stations…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    state.stations.isEmpty() && state.viewMode == FuelViewMode.LIST -> {
                        FuelEmptyStateCard(
                            state = state,
                            onRefresh = onRefresh,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onOpenGenericNavSearch = onOpenGenericNavSearch
                        )
                    }

                    state.viewMode == FuelViewMode.MAP -> {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                FuelRadarMapCard(
                                    state = state,
                                    selectedStation = selectedStation,
                                    onSelectStation = onSelectStation,
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .fillMaxHeight()
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (selectedStation != null) {
                                        SelectedStationDetailCard(
                                            station = selectedStation,
                                            hasNavigationApp = state.hasNavigationApp,
                                            onNavigate = { onNavigateToStation(selectedStation) }
                                        )
                                    } else {
                                        FuelEmptyStateCard(
                                            state = state,
                                            onRefresh = onRefresh,
                                            onRequestLocationPermission = onRequestLocationPermission,
                                            onOpenGenericNavSearch = onOpenGenericNavSearch
                                        )
                                    }
                                    if (state.stations.isNotEmpty()) {
                                        LazyColumn(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(state.stations, key = { it.id }) { station ->
                                                CompactStationRow(
                                                    station = station,
                                                    isSelected = station.id == selectedStation?.id,
                                                    onClick = { onSelectStation(station.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FuelRadarMapCard(
                                    state = state,
                                    selectedStation = selectedStation,
                                    onSelectStation = onSelectStation,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                                if (selectedStation != null) {
                                    SelectedStationDetailCard(
                                        station = selectedStation,
                                        hasNavigationApp = state.hasNavigationApp,
                                        onNavigate = { onNavigateToStation(selectedStation) }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("fuel_stations_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(state.stations, key = { it.id }) { station ->
                                FuelStationListCard(
                                    station = station,
                                    isSelected = station.id == selectedStation?.id,
                                    onSelect = { onSelectStation(station.id) },
                                    onShowOnMap = {
                                        onSelectStation(station.id)
                                        onViewModeChange(FuelViewMode.MAP)
                                    },
                                    onNavigate = { onNavigateToStation(station) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildStatusSummaryLine(state: FuelFinderUiState): String {
    val netLabel = if (state.isInternetAvailable) "Online" else "Offline"
    val gpsLabel = when (val loc = state.locationState) {
        is FuelLocationState.Available -> if (loc.isLastKnown) "Last known GPS" else "GPS Locked"
        FuelLocationState.PermissionRequired -> "Location permission needed"
        FuelLocationState.LocationDisabled -> "GPS disabled"
        FuelLocationState.Unavailable -> "Waiting for GPS"
        FuelLocationState.Checking -> "Checking GPS…"
    }
    val updated = state.lastUpdatedEpochMs?.let {
        " • Updated ${FuelStationMath.formatRelativeTime(it)}"
    }.orEmpty()
    return "$netLabel • $gpsLabel • ${state.stations.size} station(s)$updated"
}

@Composable
private fun FuelStatusNoticeBanner(
    state: FuelFinderUiState,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenGenericNavSearch: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val showBanner = state.locationState !is FuelLocationState.Available ||
        !state.isInternetAvailable ||
        state.status == FuelDataStatus.ERROR_WITH_CACHE ||
        state.status == FuelDataStatus.ERROR_NO_DATA ||
        state.status == FuelDataStatus.OFFLINE_MAP_PACK

    if (!showBanner) return

    val (headline, body, ctaLabel, ctaAction, testTag) = when (state.locationState) {
        FuelLocationState.PermissionRequired -> BannerSpec(
            headline = stringResource(R.string.fuel_finder_permission_title),
            body = stringResource(R.string.fuel_finder_permission_body),
            ctaLabel = stringResource(R.string.fuel_finder_grant_location),
            ctaAction = onRequestLocationPermission,
            testTag = "fuel_grant_location_button"
        )
        FuelLocationState.LocationDisabled -> BannerSpec(
            headline = stringResource(R.string.fuel_finder_gps_off_title),
            body = stringResource(R.string.fuel_finder_gps_off_body),
            ctaLabel = stringResource(R.string.fuel_finder_open_location_settings),
            ctaAction = onOpenLocationSettings,
            testTag = "fuel_location_settings_button"
        )
        FuelLocationState.Unavailable -> BannerSpec(
            headline = stringResource(R.string.fuel_finder_no_fix_title),
            body = stringResource(R.string.fuel_finder_no_fix_body),
            ctaLabel = stringResource(R.string.fuel_finder_open_nav_app),
            ctaAction = onOpenGenericNavSearch,
            testTag = "fuel_banner_nav_search_button"
        )
        else -> BannerSpec(
            headline = if (!state.isInternetAvailable) {
                "Offline Mode"
            } else {
                "Connection Notice"
            },
            body = state.statusMessage ?: stringResource(R.string.fuel_finder_offline_notice),
            ctaLabel = stringResource(R.string.fuel_finder_open_nav_app),
            ctaAction = onOpenGenericNavSearch,
            testTag = "fuel_banner_nav_search_button"
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (!state.isInternetAvailable) {
                    AutoDeckKiaVehicleMediaGlyphs.wifi(connected = false)
                } else {
                    AutoDeckKiaNavGlyphs.warning()
                },
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = ctaAction,
                border = BorderStroke(1.dp, palette.accent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text(ctaLabel, color = palette.accent, maxLines = 1)
            }
        }
    }
}

private data class BannerSpec(
    val headline: String,
    val body: String,
    val ctaLabel: String,
    val ctaAction: () -> Unit,
    val testTag: String
)

@Composable
private fun FuelRadarMapCard(
    state: FuelFinderUiState,
    selectedStation: FuelStation?,
    onSelectStation: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val availableLoc = state.locationState as? FuelLocationState.Available
    val refLat = availableLoc?.latitude ?: state.stations.firstOrNull()?.latitude
    val refLon = availableLoc?.longitude ?: state.stations.firstOrNull()?.longitude

    val mappedPoints = remember(state.stations, refLat, refLon, state.radiusMeters) {
        if (refLat == null || refLon == null) {
            emptyList()
        } else {
            val cosLat = cos(Math.toRadians(refLat)).coerceAtLeast(0.15)
            val maxMeters = state.radiusMeters.toDouble().coerceAtLeast(1_000.0)
            state.stations.mapNotNull { station ->
                if (!station.hasValidCoordinates) return@mapNotNull null
                val dyMeters = (station.latitude - refLat) * 111_320.0
                val dxMeters = (station.longitude - refLon) * 111_320.0 * cosLat
                val nx = (dxMeters / maxMeters).toFloat()
                val ny = (-dyMeters / maxMeters).toFloat()
                val mag = hypot(nx.toDouble(), ny.toDouble()).toFloat()
                val clampedScale = if (mag > 0.92f) 0.92f / mag else 1f
                Triple(station, nx * clampedScale, ny * clampedScale)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .testTag("fuel_radar_map")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(mappedPoints) {
                        detectTapGestures { tap ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radiusPx = min(size.width, size.height) * 0.42f
                            val nearest = mappedPoints.minByOrNull { (_, nx, ny) ->
                                val px = center.x + nx * radiusPx
                                val py = center.y + ny * radiusPx
                                hypot(tap.x - px, tap.y - py)
                            }
                            if (nearest != null) {
                                val (st, nx, ny) = nearest
                                val px = center.x + nx * radiusPx
                                val py = center.y + ny * radiusPx
                                if (hypot(tap.x - px, tap.y - py) <= 56f) {
                                    onSelectStation(st.id)
                                }
                            }
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = min(size.width, size.height) * 0.42f

                // Subtle navigation grid
                val gridStep = maxR / 3f
                var gx = center.x % gridStep
                while (gx < size.width) {
                    drawLine(
                        color = palette.borderSubtle.copy(alpha = 0.25f),
                        start = Offset(gx, 0f),
                        end = Offset(gx, size.height),
                        strokeWidth = 1f
                    )
                    gx += gridStep
                }
                var gy = center.y % gridStep
                while (gy < size.height) {
                    drawLine(
                        color = palette.borderSubtle.copy(alpha = 0.25f),
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1f
                    )
                    gy += gridStep
                }

                // Distance rings
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                listOf(0.33f, 0.66f, 1f).forEachIndexed { idx, frac ->
                    drawCircle(
                        color = if (idx == 2) palette.accent.copy(alpha = 0.45f) else palette.borderSubtle.copy(alpha = 0.55f),
                        radius = maxR * frac,
                        center = center,
                        style = Stroke(width = if (idx == 2) 2f else 1.5f, pathEffect = if (idx < 2) dash else null)
                    )
                }

                // Highlight route line to selected station
                val selEntry = mappedPoints.firstOrNull { (st, _, _) -> st.id == selectedStation?.id }
                if (selEntry != null && availableLoc != null) {
                    val end = Offset(center.x + selEntry.second * maxR, center.y + selEntry.third * maxR)
                    drawLine(
                        color = palette.accent.copy(alpha = 0.85f),
                        start = center,
                        end = end,
                        strokeWidth = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                    )
                }

                // Station pins
                mappedPoints.forEach { (station, nx, ny) ->
                    val pos = Offset(center.x + nx * maxR, center.y + ny * maxR)
                    val isSel = station.id == selectedStation?.id
                    if (isSel) {
                        drawCircle(
                            color = palette.accent.copy(alpha = 0.26f),
                            radius = 24f,
                            center = pos
                        )
                    }
                    drawCircle(
                        color = if (isSel) palette.accent else palette.panelElevated,
                        radius = if (isSel) 13f else 10f,
                        center = pos
                    )
                    drawCircle(
                        color = if (isSel) palette.onAccent else palette.accent,
                        radius = if (isSel) 13f else 10f,
                        center = pos,
                        style = Stroke(width = 2.5f)
                    )
                }

                // Vehicle chevron marker at center if live/last-known GPS available
                if (availableLoc != null) {
                    val chevron = Path().apply {
                        moveTo(center.x, center.y - 14f)
                        lineTo(center.x + 11f, center.y + 11f)
                        lineTo(center.x, center.y + 5f)
                        lineTo(center.x - 11f, center.y + 11f)
                        close()
                    }
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.22f),
                        radius = 24f,
                        center = center
                    )
                    drawPath(path = chevron, color = palette.accent)
                }
            }

            // Cardinal labels
            Text(
                text = "N",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
            )
            Text(
                text = "S",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
            )
            Text(
                text = "W",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
            )
            Text(
                text = "E",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
            )

            // Scale badge
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.panelElevated.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Range: ${state.radiusMeters / 1000} km • Tap pin to select",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            if (refLat == null || refLon == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = "No GPS fix yet — offline schematic ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedStationDetailCard(
    station: FuelStation,
    hasNavigationApp: Boolean,
    onNavigate: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_selected_station_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = station.displayAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DistanceBadge(station.distanceMeters)
            }

            // Fuel types & verified prices only
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SourcePill(station.source)
                station.fuelTypes.forEach { fuel ->
                    InfoPill(label = fuel, color = palette.panelMid)
                }
                station.prices.forEach { price ->
                    InfoPill(label = "${price.fuelType}: ${price.priceDisplay}", color = palette.accentContainer)
                }
            }

            if (station.prices.isEmpty()) {
                Text(
                    text = stringResource(R.string.fuel_finder_price_unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            if (!station.openingHours.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = station.openingHours,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = {
                    playUiClick()
                    onNavigate()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("fuel_navigate_selected_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.navigation(filled = true),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (hasNavigationApp) {
                        stringResource(R.string.fuel_finder_navigate)
                    } else {
                        "Open Geo Coordinates"
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelStationListCard(
    station: FuelStation,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onShowOnMap: () -> Unit,
    onNavigate: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                playUiClick()
                onSelect()
            }
            .testTag("fuel_station_card_${station.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = station.displayAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DistanceBadge(station.distanceMeters)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SourcePill(station.source)
                if (station.brand.isNotBlank() && !station.name.equals(station.brand, ignoreCase = true)) {
                    InfoPill(station.brand, palette.panelElevated)
                }
                station.fuelTypes.forEach { ft ->
                    InfoPill(ft, palette.panelElevated)
                }
                station.prices.forEach { p ->
                    InfoPill("${p.fuelType}: ${p.priceDisplay}", palette.accentContainer)
                }
            }

            if (station.prices.isEmpty() || !station.openingHours.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (station.prices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.fuel_finder_price_unavailable),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    if (!station.openingHours.isNullOrBlank()) {
                        Text(
                            text = "Hours: ${station.openingHours}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onShowOnMap()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("fuel_show_map_${station.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.locationPin(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("View on Map", color = palette.textPrimary, maxLines = 1)
                }

                Button(
                    onClick = {
                        playUiClick()
                        onNavigate()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("fuel_navigate_${station.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.navigation(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.fuel_finder_navigate), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CompactStationRow(
    station: FuelStation,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) palette.accentContainer.copy(alpha = 0.65f) else palette.panelMid,
        border = BorderStroke(1.dp, if (isSelected) palette.accent else palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("fuel_compact_row_${station.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                contentDescription = null,
                tint = if (isSelected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.displayTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = station.displayAddress,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = FuelStationMath.formatDistance(station.distanceMeters),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
        }
    }
}

@Composable
private fun DistanceBadge(distanceMeters: Double?) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.accentContainer,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f))
    ) {
        Text(
            text = FuelStationMath.formatDistance(distanceMeters),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SourcePill(source: FuelStationSource) {
    val palette = LocalAutoDeckTheme.current
    InfoPill(
        label = source.badgeLabel,
        color = when (source) {
            FuelStationSource.LIVE_OVERPASS -> palette.accentContainer
            FuelStationSource.OFFLINE_MAP_PACKAGE -> palette.panelElevated
            FuelStationSource.CACHED_LAST_KNOWN -> palette.panelElevated
        }
    )
}

@Composable
private fun InfoPill(label: String, color: Color) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color,
        border = BorderStroke(1.dp, palette.borderSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun FuelEmptyStateCard(
    state: FuelFinderUiState,
    onRefresh: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenGenericNavSearch: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_empty_state")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (state.searchQuery.isNotBlank()) {
                    "No matching stations found"
                } else {
                    stringResource(R.string.fuel_finder_empty_title)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Text(
                text = state.statusMessage ?: stringResource(R.string.fuel_finder_offline_notice),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.locationState is FuelLocationState.PermissionRequired) {
                    Button(
                        onClick = onRequestLocationPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.fuel_finder_grant_location))
                    }
                } else {
                    OutlinedButton(
                        onClick = onRefresh,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.fuel_finder_refresh), color = palette.textPrimary)
                    }
                }
                Button(
                    onClick = onOpenGenericNavSearch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fuel_empty_open_nav_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.navigation(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.fuel_finder_open_nav_app))
                }
            }
        }
    }
}
