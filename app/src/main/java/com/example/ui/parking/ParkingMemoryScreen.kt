package com.example.ui.parking

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.MapsGpsStatus
import com.example.maps.MapsGpsTelemetry
import com.example.parking.ParkingMemoryMath
import com.example.parking.ParkingRecordFilter
import com.example.parking.ParkingRecordSource
import com.example.parking.ParkingSpotRecord
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@Composable
fun ParkingMemoryScreen(
    records: List<ParkingSpotRecord>,
    gpsTelemetry: MapsGpsTelemetry,
    mapsState: AutoDeckMapsUiState,
    isOnline: Boolean,
    hasExternalNavApp: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onSaveRecord: (ParkingSpotRecord) -> Unit,
    onUpdateRecord: (ParkingSpotRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onClearAllRecords: () -> Unit,
    onNavigateBackToSpot: (ParkingSpotRecord) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var selectedFilter by remember { mutableStateOf(ParkingRecordFilter.ALL) }
    var selectedRecordId by remember { mutableStateOf<String?>(null) }
    var showSaveGpsDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<ParkingSpotRecord?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<ParkingSpotRecord?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filteredRecords = remember(records, selectedFilter) {
        when (selectedFilter) {
            ParkingRecordFilter.ALL -> records
            ParkingRecordFilter.WITH_GPS -> records.filter { it.hasValidCoordinates }
            ParkingRecordFilter.NOTES_ONLY -> records.filter { !it.hasValidCoordinates }
        }
    }

    val activeRecord = remember(filteredRecords, selectedRecordId) {
        filteredRecords.firstOrNull { it.id == selectedRecordId } ?: filteredRecords.firstOrNull()
    }

    val canSaveGps = gpsTelemetry.hasLocationFix &&
        ParkingMemoryMath.areValidCoordinates(gpsTelemetry.latitude, gpsTelemetry.longitude)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("parking_memory_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
        val isWide = maxWidth >= 780.dp

        BackHandler {
            onBack()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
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
                        .testTag("parking_memory_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.locationPin(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.parking_memory_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${records.size} saved • Manual save only",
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
                            showSaveGpsDialog = true
                        },
                        enabled = canSaveGps,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("parking_save_gps_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.locationPin(filled = true),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.parking_memory_save_gps_cta), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            showManualDialog = true
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("parking_add_manual_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.edit(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.parking_memory_manual_note_cta), maxLines = 1)
                    }

                    if (records.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                playUiClick()
                                showClearConfirm = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("parking_clear_all_button")
                        ) {
                            Text(
                                text = stringResource(R.string.parking_memory_clear_all_cta),
                                color = palette.errorCoral,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OemHorizontalAccentDivider()

            // GPS + Offline + Honest Manual-Trigger Status Strip
            ParkingGpsStatusStrip(
                gpsTelemetry = gpsTelemetry,
                isOnline = isOnline,
                hasOfflineMap = mapsState.activePackage?.integrity?.isValid == true,
                onRequestLocationPermission = onRequestLocationPermission,
                onOpenLocationSettings = onOpenLocationSettings
            )

            // Main content
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ParkingRecordListColumn(
                        records = filteredRecords,
                        totalRecordCount = records.size,
                        selectedFilter = selectedFilter,
                        selectedRecordId = activeRecord?.id,
                        onSelectFilter = { selectedFilter = it },
                        onSelectRecord = { selectedRecordId = it.id },
                        onQuickDelete = { pendingDeleteRecord = it },
                        onAddManualClick = { showManualDialog = true },
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )

                    Box(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (activeRecord != null) {
                            ParkingMemoryMapCard(
                                record = activeRecord,
                                gpsTelemetry = gpsTelemetry,
                                mapsState = mapsState,
                                isOnline = isOnline,
                                hasExternalNavApp = hasExternalNavApp,
                                onNavigateBack = onNavigateBackToSpot,
                                onEditNotes = { editingRecord = it },
                                onDeleteRecord = { pendingDeleteRecord = it },
                                onOpenOfflineMaps = onOpenOfflineMaps,
                                onUpdateLocation = { target ->
                                    if (canSaveGps) {
                                        val nextSource = if (gpsTelemetry.isLastKnownFallback || gpsTelemetry.status == MapsGpsStatus.SIGNAL_LOST) {
                                            ParkingRecordSource.GPS_LAST_KNOWN
                                        } else {
                                            ParkingRecordSource.GPS_FIX
                                        }
                                        onUpdateRecord(
                                            target.copy(
                                                source = nextSource,
                                                latitude = gpsTelemetry.latitude,
                                                longitude = gpsTelemetry.longitude,
                                                accuracyMeters = gpsTelemetry.accuracyMeters,
                                                altitudeMeters = gpsTelemetry.altitudeMeters,
                                                savedAtEpochMs = System.currentTimeMillis()
                                            )
                                        )
                                    } else {
                                        editingRecord = target
                                    }
                                }
                            )
                        } else {
                            ParkingEmptyDetailPlaceholder(
                                onAddManualClick = { showManualDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeRecord != null) {
                        ParkingMemoryMapCard(
                            record = activeRecord,
                            gpsTelemetry = gpsTelemetry,
                            mapsState = mapsState,
                            isOnline = isOnline,
                            hasExternalNavApp = hasExternalNavApp,
                            onNavigateBack = onNavigateBackToSpot,
                            onEditNotes = { editingRecord = it },
                            onDeleteRecord = { pendingDeleteRecord = it },
                            onOpenOfflineMaps = onOpenOfflineMaps,
                            onUpdateLocation = { target ->
                                if (canSaveGps) {
                                    val nextSource = if (gpsTelemetry.isLastKnownFallback || gpsTelemetry.status == MapsGpsStatus.SIGNAL_LOST) {
                                        ParkingRecordSource.GPS_LAST_KNOWN
                                    } else {
                                        ParkingRecordSource.GPS_FIX
                                    }
                                    onUpdateRecord(
                                        target.copy(
                                            source = nextSource,
                                            latitude = gpsTelemetry.latitude,
                                            longitude = gpsTelemetry.longitude,
                                            accuracyMeters = gpsTelemetry.accuracyMeters,
                                            altitudeMeters = gpsTelemetry.altitudeMeters,
                                            savedAtEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                } else {
                                    editingRecord = target
                                }
                            }
                        )
                    } else {
                        ParkingEmptyDetailPlaceholder(
                            onAddManualClick = { showManualDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ParkingFilterChipRow(
                        selectedFilter = selectedFilter,
                        onSelectFilter = { selectedFilter = it }
                    )

                    filteredRecords.forEachIndexed { idx, rec ->
                        ParkingRecordListItem(
                            record = rec,
                            isLatest = records.firstOrNull()?.id == rec.id,
                            isSelected = activeRecord?.id == rec.id,
                            onClick = { selectedRecordId = rec.id },
                            onDeleteClick = { pendingDeleteRecord = rec }
                        )
                    }
                }
            }
        }
    }

    if (showSaveGpsDialog) {
        SaveParkingSpotDialog(
            gpsTelemetry = gpsTelemetry,
            preferManualNotesOnly = false,
            onDismiss = { showSaveGpsDialog = false },
            onSave = { rec ->
                onSaveRecord(rec)
                selectedRecordId = rec.id
                showSaveGpsDialog = false
            }
        )
    }

    if (showManualDialog) {
        SaveParkingSpotDialog(
            gpsTelemetry = gpsTelemetry,
            preferManualNotesOnly = true,
            onDismiss = { showManualDialog = false },
            onSave = { rec ->
                onSaveRecord(rec)
                selectedRecordId = rec.id
                showManualDialog = false
            }
        )
    }

    editingRecord?.let { target ->
        EditParkingNotesDialog(
            record = target,
            gpsTelemetry = gpsTelemetry,
            onDismiss = { editingRecord = null },
            onSave = { updated ->
                onUpdateRecord(updated)
                editingRecord = null
            }
        )
    }

    pendingDeleteRecord?.let { target ->
        ConfirmDeleteParkingDialog(
            record = target,
            onDismiss = { pendingDeleteRecord = null },
            onConfirm = {
                onDeleteRecord(target.id)
                if (selectedRecordId == target.id) selectedRecordId = null
                pendingDeleteRecord = null
            }
        )
    }

    if (showClearConfirm) {
        ConfirmClearParkingHistoryDialog(
            count = records.size,
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                onClearAllRecords()
                selectedRecordId = null
                showClearConfirm = false
            }
        )
    }
}

@Composable
private fun ParkingGpsStatusStrip(
    gpsTelemetry: MapsGpsTelemetry,
    isOnline: Boolean,
    hasOfflineMap: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val (statusTitle, accentColor) = when (gpsTelemetry.status) {
        MapsGpsStatus.LIVE -> "GPS Locked" to palette.statusGreen
        MapsGpsStatus.SEARCHING -> {
            if (gpsTelemetry.isLastKnownFallback && gpsTelemetry.hasLocationFix) {
                "Last Known GPS" to palette.warningAmber
            } else {
                "Searching for GPS…" to palette.warningAmber
            }
        }
        MapsGpsStatus.PERMISSION_REQUIRED -> "Location Permission Needed" to palette.warningAmber
        MapsGpsStatus.GPS_DISABLED -> "Location / GPS Off" to palette.errorCoral
        MapsGpsStatus.GPS_UNAVAILABLE -> "GPS Unavailable" to palette.errorCoral
        MapsGpsStatus.SIGNAL_LOST -> "GPS Signal Lost" to palette.warningAmber
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelElevated.copy(alpha = 0.55f))
            .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("parking_gps_status_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (gpsTelemetry.status == MapsGpsStatus.LIVE) {
                AutoDeckKiaNavGlyphs.locationPin(filled = true)
            } else {
                AutoDeckKiaNavGlyphs.info()
            },
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                if (gpsTelemetry.hasLocationFix && gpsTelemetry.accuracyMeters != null) {
                    Text(
                        text = "±${gpsTelemetry.accuracyMeters.toInt()} m",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                Text(
                    text = if (isOnline) "Online" else "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) palette.statusGreen else palette.textSecondary
                )
                if (!hasOfflineMap) {
                    Text(
                        text = "• No offline map",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            Text(
                text = stringResource(R.string.parking_memory_no_auto_detect_note),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        when (gpsTelemetry.status) {
            MapsGpsStatus.PERMISSION_REQUIRED -> {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onRequestLocationPermission()
                    },
                    border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parking_grant_location_button")
                ) {
                    Text(stringResource(R.string.parking_memory_grant_location), maxLines = 1)
                }
            }
            MapsGpsStatus.GPS_DISABLED -> {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenLocationSettings()
                    },
                    border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parking_open_location_settings_button")
                ) {
                    Text(stringResource(R.string.parking_memory_open_location_settings), maxLines = 1)
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun ParkingRecordListColumn(
    records: List<ParkingSpotRecord>,
    totalRecordCount: Int,
    selectedFilter: ParkingRecordFilter,
    selectedRecordId: String?,
    onSelectFilter: (ParkingRecordFilter) -> Unit,
    onSelectRecord: (ParkingSpotRecord) -> Unit,
    onQuickDelete: (ParkingSpotRecord) -> Unit,
    onAddManualClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ParkingFilterChipRow(
            selectedFilter = selectedFilter,
            onSelectFilter = onSelectFilter
        )

        if (records.isEmpty()) {
            OemPanelCard(
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parking_memory_empty_list")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (totalRecordCount == 0) {
                            stringResource(R.string.parking_memory_empty_title)
                        } else {
                            stringResource(R.string.parking_memory_empty_filtered_title)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (totalRecordCount == 0) {
                            stringResource(R.string.parking_memory_empty_desc)
                        } else {
                            stringResource(R.string.parking_memory_empty_filtered_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (totalRecordCount == 0) {
                        OutlinedButton(
                            onClick = onAddManualClick,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.parking_memory_manual_note_cta))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("parking_records_list")
            ) {
                items(records, key = { it.id }) { rec ->
                    ParkingRecordListItem(
                        record = rec,
                        isLatest = records.firstOrNull()?.id == rec.id && selectedFilter == ParkingRecordFilter.ALL,
                        isSelected = selectedRecordId == rec.id,
                        onClick = { onSelectRecord(rec) },
                        onDeleteClick = { onQuickDelete(rec) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ParkingFilterChipRow(
    selectedFilter: ParkingRecordFilter,
    onSelectFilter: (ParkingRecordFilter) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ParkingRecordFilter.entries.forEach { filter ->
            FilterChip(
                selected = selectedFilter == filter,
                onClick = {
                    playUiClick()
                    onSelectFilter(filter)
                },
                label = { Text(filter.label, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accentContainer,
                    selectedLabelColor = palette.textPrimary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_filter_${filter.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun ParkingRecordListItem(
    record: ParkingSpotRecord,
    isLatest: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) palette.accentContainer.copy(alpha = 0.65f) else palette.panelMid,
        border = BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                playUiClick()
                onClick()
            }
            .testTag("parking_record_card_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (record.hasValidCoordinates) {
                    AutoDeckKiaNavGlyphs.locationPin(filled = record.source == ParkingRecordSource.GPS_FIX)
                } else {
                    AutoDeckKiaNavGlyphs.edit()
                },
                contentDescription = null,
                tint = if (record.source == ParkingRecordSource.GPS_FIX) palette.statusGreen else palette.accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = record.displayTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLatest) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accent.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.parking_memory_latest_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = ParkingMemoryMath.formatDateTime(record.savedAtEpochMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
                val meta = record.summaryLocationLine.ifBlank { record.notes }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = {
                    playUiClick()
                    onDeleteClick()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_quick_delete_${record.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.delete(),
                    contentDescription = stringResource(R.string.parking_memory_delete_cta),
                    tint = palette.errorCoral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ParkingEmptyDetailPlaceholder(
    onAddManualClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.parking(),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.parking_memory_empty_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.parking_memory_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onAddManualClick,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("parking_empty_add_manual_button")
            ) {
                Text(stringResource(R.string.parking_memory_manual_note_cta))
            }
        }
    }
}
