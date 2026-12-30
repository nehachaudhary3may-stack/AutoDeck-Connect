package com.example.ui.vehiclecare

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FuelMileageRecord
import com.example.data.MileageIntervalEntry
import com.example.data.VehicleCareExportFormatter
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleProfile
import com.example.journey.JourneyEntry
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

/**
 * Mileage & Fuel Logbook (offline-first).
 * Calculates real km/L efficiency, fuel price/L, and fuel cost/km strictly from valid
 * chronological odometer & fuel logs (accumulating partial top-ups until the next full tank).
 * Never invents fuel readings or claims live tank/OBD telemetry.
 */
@Composable
fun MileageStudioScreen(
    vehicleProfile: VehicleProfile,
    mileageRecords: List<FuelMileageRecord>,
    onSaveRecord: (FuelMileageRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    journeyEntries: List<JourneyEntry> = emptyList(),
    onOpenVehicleCare: (() -> Unit)? = null,
    onOpenBudget: (() -> Unit)? = null,
    onOpenTripComputer: (() -> Unit)? = null,
    onOpenJourneyJournal: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editingRecord by remember { mutableStateOf<FuelMileageRecord?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<FuelMileageRecord?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var exportBanner by remember { mutableStateOf<String?>(null) }

    val analytics = remember(mileageRecords) {
        VehicleFinanceEngine.computeMileageAnalytics(mileageRecords)
    }
    val tripFuelEstimate = remember(analytics, journeyEntries) {
        computeTripFuelEstimate(analytics, journeyEntries)
    }

    val exportFileName = remember { "autodeck_mileage_logbook_${LocalDate.now()}.csv" }
    val exportSuccessFmt = stringResource(R.string.mileage_export_success)
    val exportErrorText = stringResource(R.string.mileage_export_error)
    val exportEmptyText = stringResource(R.string.mileage_export_empty)
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { targetUri ->
        if (targetUri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val csv = VehicleCareExportFormatter.buildMileageCsv(mileageRecords)
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: return@runCatching false
                        true
                    }.getOrDefault(false)
                }
                exportBanner = if (ok) {
                    exportSuccessFmt.format(exportFileName)
                } else {
                    exportErrorText
                }
            }
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("mileage_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mileage_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mileage_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${vehicleProfile.displayVehicleTitle} • ${stringResource(R.string.mileage_studio_subtitle)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        if (mileageRecords.isEmpty()) {
                            exportBanner = exportEmptyText
                        } else {
                            csvLauncher.launch(exportFileName)
                        }
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mileage_export_csv_button")
                ) {
                    Text(stringResource(R.string.mileage_export_csv), maxLines = 1)
                }

                Button(
                    onClick = { playUiClick(); editingRecord = null; showEditor = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mileage_add_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.mileage_add_fill))
                }
            }

            OemHorizontalAccentDivider()

            exportBanner?.let { message ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accentContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("mileage_export_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { exportBanner = null }) {
                            Text(stringResource(R.string.cd_close))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .testTag("mileage_history_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Primary honest KPI cards
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MileageKpiCard(
                            label = stringResource(R.string.mileage_avg_label),
                            value = analytics.averageKmPerLitre?.let { String.format(Locale.US, "%.2f km/L", it) } ?: "—",
                            accent = true,
                            testTag = "mileage_kpi_avg",
                            modifier = Modifier.weight(1f)
                        )
                        MileageKpiCard(
                            label = stringResource(R.string.mileage_cost_per_km_label),
                            value = analytics.averageCostPerKmInr?.let { String.format(Locale.US, "₹%.2f/km", it) } ?: "—",
                            testTag = "mileage_kpi_cost_km",
                            modifier = Modifier.weight(1f)
                        )
                        MileageKpiCard(
                            label = stringResource(R.string.mileage_total_fuel_label),
                            value = if (analytics.totalFuelLitres > 0.0) String.format(Locale.US, "%.1f L", analytics.totalFuelLitres) else "0.0 L",
                            testTag = "mileage_kpi_fuel",
                            modifier = Modifier.weight(1f)
                        )
                        MileageKpiCard(
                            label = stringResource(R.string.mileage_total_distance_label),
                            value = if (analytics.totalTrackedDistanceKm > 0) "${analytics.totalTrackedDistanceKm} km" else "0 km",
                            testTag = "mileage_kpi_distance",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Secondary summary strip (Monthly spend, All-time spend, Avg ₹/L, Best/Worst)
                if (mileageRecords.isNotEmpty()) {
                    item {
                        MileageSummaryRow(analytics = analytics)
                    }
                }

                // Efficiency trend chart (real valid full-tank intervals only)
                item {
                    MileageTrendChartCard(analytics = analytics)
                }

                // Connected Vehicle Care / Budget / Trip Computer / Journey Journal panel
                item {
                    MileageConnectionsCard(
                        vehicleOdometerKm = vehicleProfile.odometerKm,
                        tripFuelEstimate = tripFuelEstimate,
                        onOpenVehicleCare = onOpenVehicleCare,
                        onOpenBudget = onOpenBudget,
                        onOpenTripComputer = onOpenTripComputer,
                        onOpenJourneyJournal = onOpenJourneyJournal
                    )
                }

                if (analytics.validIntervalCount == 0) {
                    item {
                        OemPanelCard(
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mileage_insufficient_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.mileage_empty_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.mileage_empty_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // History section label
                if (analytics.entriesNewestFirst.isNotEmpty()) {
                    item {
                        Text(
                            text = "Fuel History (${analytics.entriesNewestFirst.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                items(analytics.entriesNewestFirst, key = { it.record.id }) { entry ->
                    MileageHistoryRowCard(
                        entry = entry,
                        onEdit = {
                            playUiClick()
                            editingRecord = entry.record
                            showEditor = true
                        },
                        onDelete = {
                            playUiClick()
                            pendingDeleteRecord = entry.record
                        }
                    )
                }

                item {
                    MileageHardwareNoticeCard()
                }
            }
        }
    }

    if (showEditor) {
        FuelLogEditorDialog(
            initial = editingRecord,
            defaultOdometerKm = vehicleProfile.odometerKm,
            onSave = { saved ->
                onSaveRecord(saved)
                showEditor = false
                editingRecord = null
            },
            onDismiss = {
                showEditor = false
                editingRecord = null
            }
        )
    }

    pendingDeleteRecord?.let { target ->
        DeleteFuelLogDialog(
            record = target,
            onConfirmDelete = {
                onDeleteRecord(target.id)
                pendingDeleteRecord = null
            },
            onDismiss = { pendingDeleteRecord = null }
        )
    }
}

@Composable
private fun MileageKpiCard(
    label: String,
    value: String,
    accent: Boolean = false,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp, modifier = modifier.testTag(testTag)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (accent) palette.accent else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MileageHistoryRowCard(
    entry: MileageIntervalEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val rec = entry.record
    OemPanelCard(
        cornerRadius = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mileage_row_${rec.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%,d", rec.odometerKm)} km • ${String.format(Locale.US, "%.2f L", rec.fuelLitres)}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                    Surface(
                        color = if (rec.isFullTank) palette.accentContainer.copy(alpha = 0.65f) else palette.panelMid,
                        border = BorderStroke(1.dp, if (rec.isFullTank) palette.accent.copy(alpha = 0.35f) else palette.borderSubtle),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (rec.isFullTank) "Full" else "Partial",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (rec.isFullTank) palette.accent else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = buildString {
                        append(rec.dateText)
                        if (rec.totalCostInr > 0.0) {
                            append(" • ")
                            append(VehicleFinanceEngine.formatInr(rec.totalCostInr))
                        }
                        entry.pricePerLitreInr?.let { ppl ->
                            append(" (")
                            append(String.format(Locale.US, "₹%.2f/L", ppl))
                            append(")")
                        }
                        if (rec.stationName.isNotBlank()) {
                            append(" • ")
                            append(rec.stationName)
                        }
                        if (entry.distanceDeltaKm != null) {
                            append(" • +${entry.distanceDeltaKm} km")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (rec.notes.isNotBlank()) {
                    Text(
                        text = rec.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                if (entry.kmPerLitre != null) {
                    Surface(
                        color = palette.accentContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.2f km/L", entry.kmPerLitre),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    entry.costPerKmInr?.let { cpk ->
                        Text(
                            text = String.format(Locale.US, "₹%.2f/km", cpk),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                } else {
                    Text(
                        text = entry.statusNote.ifBlank { stringResource(R.string.mileage_no_delta_hint) },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.statusNote == "Check odometer") palette.errorCoral else palette.textSecondary,
                        maxLines = 2
                    )
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mileage_edit_${rec.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = "Edit fuel log",
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mileage_delete_${rec.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.delete(),
                    contentDescription = "Delete fuel log",
                    tint = palette.errorCoral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
