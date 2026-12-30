package com.example.ui.journey

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.journey.JourneyEntry
import com.example.journey.JourneyJournalMath
import com.example.journey.JourneySource
import com.example.journey.JourneySummaryRange
import com.example.system.LocalUiSoundFeedback
import com.example.trip.TripComputerMath
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlin.math.roundToInt

private enum class JourneySourceFilter(val label: String) {
    ALL("All"),
    GPS("GPS"),
    MANUAL("Manual")
}

@Composable
fun JourneyJournalScreen(
    journeys: List<JourneyEntry>,
    telemetry: TripTelemetryState,
    onToggleRecording: () -> Unit,
    onResetRecording: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onSaveJourney: (JourneyEntry, Boolean) -> Unit,
    onDeleteJourney: (String) -> Unit,
    onClearAllJourneys: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var selectedRange by remember { mutableStateOf(JourneySummaryRange.ALL_TIME) }
    var sourceFilter by remember { mutableStateOf(JourneySourceFilter.ALL) }
    var selectedJourneyId by remember { mutableStateOf<String?>(null) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showSaveGpsDialog by remember { mutableStateOf(false) }
    var pendingDeleteEntry by remember { mutableStateOf<JourneyEntry?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val rangedJourneys = remember(journeys, selectedRange) {
        JourneyJournalMath.filterByRange(journeys, selectedRange)
    }
    val summary = remember(rangedJourneys) {
        JourneyJournalMath.computeSummaryStats(rangedJourneys)
    }
    val visibleJourneys = remember(rangedJourneys, sourceFilter) {
        when (sourceFilter) {
            JourneySourceFilter.ALL -> rangedJourneys
            JourneySourceFilter.GPS -> rangedJourneys.filter { it.source == JourneySource.GPS_RECORDED }
            JourneySourceFilter.MANUAL -> rangedJourneys.filter { it.source == JourneySource.MANUAL_ENTRY }
        }
    }
    val selectedJourney = remember(journeys, selectedJourneyId) {
        journeys.firstOrNull { it.id == selectedJourneyId }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("journey_journal_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
        val isWideLayout = maxWidth >= 780.dp

        BackHandler {
            if (!isWideLayout && selectedJourney != null) {
                selectedJourneyId = null
            } else {
                onBack()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        if (!isWideLayout && selectedJourney != null) {
                            selectedJourneyId = null
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("journey_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.journey_journal_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${journeys.size} saved • Offline local storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            playUiClick()
                            showManualDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("journey_add_manual_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Manual Entry", maxLines = 1)
                    }

                    if (journeys.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                showClearConfirm = true
                            },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("journey_clear_history_button")
                        ) {
                            Icon(
                                AutoDeckKiaNavGlyphs.delete(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear", color = palette.textPrimary, maxLines = 1)
                        }
                    }
                }
            }

            OemHorizontalAccentDivider()

            if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left column: Recorder + Summary + History list
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                            .testTag("journey_history_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        item(key = "recorder") {
                            LiveRecorderCard(
                                telemetry = telemetry,
                                onToggleRecording = onToggleRecording,
                                onResetRecording = onResetRecording,
                                onSaveClick = { showSaveGpsDialog = true },
                                onRequestLocationPermission = onRequestLocationPermission,
                                onOpenLocationSettings = onOpenLocationSettings
                            )
                        }
                        item(key = "summary") {
                            SummaryStripCard(
                                selectedRange = selectedRange,
                                onSelectRange = { selectedRange = it },
                                sourceFilter = sourceFilter,
                                onSelectSource = { sourceFilter = it },
                                summary = summary
                            )
                        }
                        if (visibleJourneys.isEmpty()) {
                            item(key = "empty") {
                                EmptyJourneysCard(
                                    hasAnyJourneys = journeys.isNotEmpty(),
                                    onAddManual = { showManualDialog = true }
                                )
                            }
                        } else {
                            items(visibleJourneys, key = { it.id }) { entry ->
                                JourneyListItemCard(
                                    entry = entry,
                                    isSelected = entry.id == selectedJourney?.id,
                                    onClick = { selectedJourneyId = entry.id }
                                )
                            }
                        }
                    }

                    // Right column: Detail pane
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                    ) {
                        val activeDetail = selectedJourney ?: visibleJourneys.firstOrNull()
                        if (activeDetail != null) {
                            JourneyDetailPane(
                                entry = activeDetail,
                                onRequestDelete = { pendingDeleteEntry = activeDetail },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.history(),
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Select a journey to inspect details",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Recorded GPS trips include date, duration, distance, speed stats, and an offline route map.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Compact single-pane layout with list -> detail switch
                if (selectedJourney != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        JourneyDetailPane(
                            entry = selectedJourney,
                            onRequestDelete = { pendingDeleteEntry = selectedJourney },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("journey_history_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        item(key = "recorder") {
                            LiveRecorderCard(
                                telemetry = telemetry,
                                onToggleRecording = onToggleRecording,
                                onResetRecording = onResetRecording,
                                onSaveClick = { showSaveGpsDialog = true },
                                onRequestLocationPermission = onRequestLocationPermission,
                                onOpenLocationSettings = onOpenLocationSettings
                            )
                        }
                        item(key = "summary") {
                            SummaryStripCard(
                                selectedRange = selectedRange,
                                onSelectRange = { selectedRange = it },
                                sourceFilter = sourceFilter,
                                onSelectSource = { sourceFilter = it },
                                summary = summary
                            )
                        }
                        if (visibleJourneys.isEmpty()) {
                            item(key = "empty") {
                                EmptyJourneysCard(
                                    hasAnyJourneys = journeys.isNotEmpty(),
                                    onAddManual = { showManualDialog = true }
                                )
                            }
                        } else {
                            items(visibleJourneys, key = { it.id }) { entry ->
                                JourneyListItemCard(
                                    entry = entry,
                                    isSelected = false,
                                    onClick = { selectedJourneyId = entry.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        ManualJourneyDialog(
            onSave = { entry ->
                onSaveJourney(entry, false)
                selectedJourneyId = entry.id
                showManualDialog = false
            },
            onDismiss = { showManualDialog = false }
        )
    }

    if (showSaveGpsDialog) {
        SaveGpsJourneyDialog(
            telemetry = telemetry,
            onSave = { entry ->
                onSaveJourney(entry, true)
                selectedJourneyId = entry.id
                showSaveGpsDialog = false
            },
            onDismiss = { showSaveGpsDialog = false }
        )
    }

    pendingDeleteEntry?.let { target ->
        ConfirmJourneyDeleteDialog(
            journeyTitle = target.title,
            onConfirm = {
                onDeleteJourney(target.id)
                if (selectedJourneyId == target.id) {
                    selectedJourneyId = null
                }
                pendingDeleteEntry = null
            },
            onDismiss = { pendingDeleteEntry = null }
        )
    }

    if (showClearConfirm) {
        ConfirmClearHistoryDialog(
            entryCount = journeys.size,
            onConfirm = {
                onClearAllJourneys()
                selectedJourneyId = null
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false }
        )
    }
}

@Composable
private fun LiveRecorderCard(
    telemetry: TripTelemetryState,
    onToggleRecording: () -> Unit,
    onResetRecording: () -> Unit,
    onSaveClick: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val canSave = telemetry.distanceKm > 0f || telemetry.elapsedMs >= 1_000L || telemetry.routePoints.isNotEmpty()

    val (badgeLabel, badgeColor) = when (telemetry.gpsStatus) {
        TripGpsStatus.LIVE -> "GPS LIVE" to palette.statusGreen
        TripGpsStatus.SEARCHING -> "SEARCHING" to palette.accent
        TripGpsStatus.GPS_DISABLED -> "GPS OFF" to palette.warningAmber
        TripGpsStatus.PERMISSION_REQUIRED -> "PERMISSION" to palette.warningAmber
        TripGpsStatus.GPS_UNAVAILABLE -> "NO GPS" to MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("journey_recorder_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.locationPin(filled = telemetry.gpsStatus == TripGpsStatus.LIVE),
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Live GPS Recorder",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStat("Distance", JourneyJournalMath.formatDistanceKm(telemetry.distanceKm.toDouble()), Modifier.weight(1f))
                MiniStat("Duration", TripComputerMath.formatDurationHms(telemetry.elapsedMs), Modifier.weight(1f))
                MiniStat("Route Pts", "${telemetry.routePoints.size}", Modifier.weight(1f))
            }

            when (telemetry.gpsStatus) {
                TripGpsStatus.PERMISSION_REQUIRED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Grant location access to record GPS distance & route.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { playUiClick(); onRequestLocationPermission() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("journey_grant_permission_button")
                        ) { Text("Grant") }
                    }
                }
                TripGpsStatus.GPS_DISABLED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Device Location/GPS is turned off. Use Manual Entry or enable GPS.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { playUiClick(); onOpenLocationSettings() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("journey_open_location_settings_button")
                        ) { Text("Settings") }
                    }
                }
                TripGpsStatus.GPS_UNAVAILABLE -> {
                    Text(
                        text = "GPS hardware is unavailable on this unit. Add journeys manually.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.warningAmber
                    )
                }
                else -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { playUiClick(); onToggleRecording() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isTracking) palette.panelElevated else palette.accent,
                        contentColor = if (telemetry.isTracking) palette.textPrimary else palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("journey_toggle_record_button")
                ) {
                    Icon(
                        imageVector = if (telemetry.isTracking) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (telemetry.isTracking) "Pause" else "Record", maxLines = 1)
                }

                Button(
                    onClick = { playUiClick(); onSaveClick() },
                    enabled = canSave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("journey_save_live_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.check(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Trip", maxLines = 1)
                }

                OutlinedButton(
                    onClick = { playUiClick(); onResetRecording() },
                    enabled = canSave,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("journey_reset_live_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = "Reset live trip", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SummaryStripCard(
    selectedRange: JourneySummaryRange,
    onSelectRange: (JourneySummaryRange) -> Unit,
    sourceFilter: JourneySourceFilter,
    onSelectSource: (JourneySourceFilter) -> Unit,
    summary: com.example.journey.JourneySummaryStats
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("journey_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                JourneySummaryRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { playUiClick(); onSelectRange(range) },
                        label = { Text(range.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("journey_range_${range.key}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStat("Journeys", "${summary.totalJourneys} (${summary.gpsRecordedCount}G/${summary.manualEntryCount}M)", Modifier.weight(1f))
                MiniStat("Total Dist", JourneyJournalMath.formatDistanceKm(summary.totalDistanceKm), Modifier.weight(1f))
                MiniStat("Total Time", JourneyJournalMath.formatDurationHuman(summary.totalDurationMs), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStat("Avg Speed", "${summary.averageSpeedKmh.roundToInt()} km/h", Modifier.weight(1f))
                MiniStat("Longest", JourneyJournalMath.formatDistanceKm(summary.longestJourneyKm), Modifier.weight(1f))
                MiniStat("Routes", "${summary.routesCapturedCount}", Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                JourneySourceFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = sourceFilter == filter,
                        onClick = { playUiClick(); onSelectSource(filter) },
                        label = { Text(filter.label, maxLines = 1) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun JourneyListItemCard(
    entry: JourneyEntry,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val badgeColor = if (entry.source == JourneySource.GPS_RECORDED) palette.accent else palette.textSecondary

    Surface(
        onClick = { playUiClick(); onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) palette.accentContainer.copy(alpha = 0.65f) else palette.panelMid,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("journey_item_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = entry.source.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = JourneyJournalMath.formatDateTime(entry.dateEpochMs),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = JourneyJournalMath.formatDistanceKm(entry.distanceKm),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
                Text(
                    text = JourneyJournalMath.formatDurationHuman(entry.durationMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
                if (entry.averageSpeedKmh > 0.0) {
                    Text(
                        text = "${entry.averageSpeedKmh.roundToInt()} km/h avg",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                if (entry.hasRouteGeometry) {
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.map(),
                        contentDescription = "Route saved",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun JourneyDetailPane(
    entry: JourneyEntry,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("journey_detail_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "${JourneyJournalMath.formatDateTime(entry.dateEpochMs)} • ${entry.source.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
            }
            OutlinedButton(
                onClick = { playUiClick(); onRequestDelete() },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("journey_detail_delete_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.delete(),
                    contentDescription = "Delete journey",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete", color = MaterialTheme.colorScheme.error, maxLines = 1)
            }
        }

        JourneyRouteCanvas(routePoints = entry.routePoints, heightDp = 210)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailMetricTile(AutoDeckKiaNavGlyphs.navigation(), "Distance", JourneyJournalMath.formatDistanceKm(entry.distanceKm), Modifier.weight(1f))
            DetailMetricTile(AutoDeckKiaVehicleMediaGlyphs.clock(), "Duration", JourneyJournalMath.formatDurationHuman(entry.durationMs), Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailMetricTile(AutoDeckKiaNavGlyphs.trip(), "Avg Speed", "${entry.averageSpeedKmh.roundToInt()} km/h", Modifier.weight(1f))
            DetailMetricTile(
                AutoDeckKiaNavGlyphs.trip(filled = true),
                "Max Speed",
                entry.maxSpeedKmh?.let { "${it.roundToInt()} km/h" } ?: "—",
                Modifier.weight(1f)
            )
        }
        entry.elevationGainMeters?.let { gain ->
            DetailMetricTile(AutoDeckKiaNavGlyphs.compass(), "Elevation Gain", "+${gain.roundToInt()} m", Modifier.fillMaxWidth())
        }

        if (entry.startLabel.isNotBlank() || entry.endLabel.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Endpoints", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = "${entry.startLabel.ifBlank { "Unspecified" }}  →  ${entry.endLabel.ifBlank { "Unspecified" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }

        if (entry.notes.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Notes", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(text = entry.notes, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun EmptyJourneysCard(
    hasAnyJourneys: Boolean,
    onAddManual: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("journey_empty_state_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.history(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = if (hasAnyJourneys) "No journeys match this filter" else "No journeys saved yet",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = if (hasAnyJourneys) {
                    "Try switching the date range or source filter above."
                } else {
                    "Record a trip with live GPS above or add a manual entry when GPS is unavailable. AutoDeck never adds sample journeys."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            if (!hasAnyJourneys) {
                OutlinedButton(
                    onClick = { playUiClick(); onAddManual() },
                    border = BorderStroke(1.dp, palette.accent),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Add Manual Journey", color = palette.accent)
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
            }
        }
    }
}
