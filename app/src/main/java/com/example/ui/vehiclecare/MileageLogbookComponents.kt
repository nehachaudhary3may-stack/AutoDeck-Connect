package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FuelMileageRecord
import com.example.data.MileageAnalytics
import com.example.data.VehicleDateHelper
import com.example.data.VehicleFinanceEngine
import com.example.journey.JourneyEntry
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

@Immutable
data class TripFuelEstimate(
    val journeyCount: Int,
    val totalTripDistanceKm: Double,
    val estimatedLitres: Double?,
    val estimatedCostInr: Double?
)

/**
 * Links real recorded Journey Journal trip distances with the user's genuine logged
 * average fuel economy. Returns null estimates when average mileage is unavailable.
 */
fun computeTripFuelEstimate(
    analytics: MileageAnalytics,
    journeyEntries: List<JourneyEntry>
): TripFuelEstimate? {
    val validTrips = journeyEntries.filter { it.distanceKm.isFinite() && it.distanceKm > 0.0 }
    if (validTrips.isEmpty()) return null
    val totalKm = validTrips.sumOf { it.distanceKm }
    val avgKmpl = analytics.averageKmPerLitre?.takeIf { it.isFinite() && it > 0.0 }
    val estLitres = avgKmpl?.let { totalKm / it }
    val estCost = analytics.averageCostPerKmInr?.takeIf { it.isFinite() && it > 0.0 }?.let { totalKm * it }
    return TripFuelEstimate(
        journeyCount = validTrips.size,
        totalTripDistanceKm = totalKm,
        estimatedLitres = estLitres,
        estimatedCostInr = estCost
    )
}

@Composable
fun MileageSummaryRow(
    analytics: MileageAnalytics,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mileage_summary_row"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CompactSummaryCard(
            label = stringResource(R.string.mileage_this_month_label),
            primary = if (analytics.thisMonthFuelCostInr > 0.0) {
                VehicleFinanceEngine.formatInr(analytics.thisMonthFuelCostInr)
            } else {
                "₹0"
            },
            secondary = "${String.format(Locale.US, "%.1f", analytics.thisMonthFuelLitres)} L • ${analytics.thisMonthFillCount} fill(s)",
            testTag = "mileage_summary_month",
            modifier = Modifier.weight(1f)
        )
        CompactSummaryCard(
            label = stringResource(R.string.mileage_total_spend_label),
            primary = if (analytics.totalFuelCostInr > 0.0) {
                VehicleFinanceEngine.formatInr(analytics.totalFuelCostInr)
            } else {
                "₹0"
            },
            secondary = "${analytics.fullTankCount} full • ${analytics.partialFillCount} partial",
            testTag = "mileage_summary_all_time",
            modifier = Modifier.weight(1f)
        )
        CompactSummaryCard(
            label = stringResource(R.string.mileage_avg_price_label),
            primary = analytics.averagePricePerLitreInr?.let {
                String.format(Locale.US, "₹%.2f/L", it)
            } ?: "—",
            secondary = if (analytics.validIntervalCount > 0) {
                "${analytics.validIntervalCount} valid interval(s)"
            } else {
                "No intervals yet"
            },
            testTag = "mileage_summary_price",
            modifier = Modifier.weight(1f)
        )
        CompactSummaryCard(
            label = stringResource(R.string.mileage_best_worst_label),
            primary = analytics.bestKmPerLitre?.let { best ->
                val worst = analytics.worstKmPerLitre ?: best
                if (analytics.validIntervalCount <= 1) {
                    String.format(Locale.US, "%.1f km/L", best)
                } else {
                    String.format(Locale.US, "%.1f / %.1f", best, worst)
                }
            } ?: "—",
            secondary = if (analytics.validIntervalCount > 1) "km/L range" else "Need 2+ intervals",
            accentText = palette.accent,
            testTag = "mileage_summary_range",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CompactSummaryCard(
    label: String,
    primary: String,
    secondary: String,
    testTag: String,
    modifier: Modifier = Modifier,
    accentText: Color? = null
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 14.dp, modifier = modifier.testTag(testTag)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = primary,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = accentText ?: palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MileageTrendChartCard(
    analytics: MileageAnalytics,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val points = analytics.trendPointsOldestFirst

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("mileage_trend_chart_card")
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.mileage_trend_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                if (points.size >= 2) {
                    val avg = analytics.averageKmPerLitre
                    Text(
                        text = buildString {
                            append("${points.size} intervals")
                            if (avg != null) {
                                append(" • Avg ")
                                append(String.format(Locale.US, "%.2f km/L", avg))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.accent
                    )
                }
            }

            if (points.size < 2) {
                Text(
                    text = stringResource(R.string.mileage_trend_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                val values = points.mapNotNull { it.kmPerLitre }
                val rawMin = values.minOrNull() ?: 0.0
                val rawMax = values.maxOrNull() ?: 1.0
                val pad = ((rawMax - rawMin) * 0.25).coerceAtLeast(1.0)
                val chartMin = (rawMin - pad).coerceAtLeast(0.0)
                val chartMax = rawMax + pad
                val avgLine = analytics.averageKmPerLitre
                val accentColor = palette.accent
                val gridColor = palette.borderSubtle.copy(alpha = 0.55f)
                val fillTop = palette.accent.copy(alpha = 0.28f)
                val fillBottom = Color.Transparent

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 10.dp)) {
                        val w = size.width
                        val h = size.height
                        val span = (chartMax - chartMin).coerceAtLeast(0.5)

                        // Baseline & mid gridlines
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, h),
                            end = Offset(w, h),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = gridColor.copy(alpha = 0.35f),
                            start = Offset(0f, h / 2f),
                            end = Offset(w, h / 2f),
                            strokeWidth = 1.dp.toPx()
                        )

                        // Dashed average guide
                        if (avgLine != null) {
                            val avgY = h - (((avgLine - chartMin) / span).toFloat() * h)
                            drawLine(
                                color = accentColor.copy(alpha = 0.45f),
                                start = Offset(0f, avgY),
                                end = Offset(w, avgY),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        }

                        val coords = values.mapIndexed { idx, v ->
                            val x = if (values.size == 1) w / 2f else (idx.toFloat() / (values.size - 1)) * w
                            val y = h - (((v - chartMin) / span).toFloat() * h)
                            Offset(x, y)
                        }

                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }
                        val areaPath = Path().apply {
                            addPath(linePath)
                            lineTo(coords.last().x, h)
                            lineTo(coords.first().x, h)
                            close()
                        }

                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
                        )
                        drawPath(
                            path = linePath,
                            color = accentColor,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        coords.forEach { pt ->
                            drawCircle(color = accentColor, radius = 4.5.dp.toPx(), center = pt)
                            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = pt)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = points.first().record.dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "Range: ${String.format(Locale.US, "%.1f", rawMin)} – ${String.format(Locale.US, "%.1f", rawMax)} km/L",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                    Text(
                        text = points.last().record.dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MileageConnectionsCard(
    vehicleOdometerKm: Int,
    tripFuelEstimate: TripFuelEstimate?,
    onOpenVehicleCare: (() -> Unit)?,
    onOpenBudget: (() -> Unit)?,
    onOpenTripComputer: (() -> Unit)?,
    onOpenJourneyJournal: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val hasAnyAction = onOpenVehicleCare != null || onOpenBudget != null ||
        onOpenTripComputer != null || onOpenJourneyJournal != null

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("mileage_connections_card")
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Connected Vehicle & Trip Data",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                if (vehicleOdometerKm > 0) {
                    Surface(
                        color = palette.accentContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Vehicle Odo: ${String.format(Locale.US, "%,d km", vehicleOdometerKm)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (tripFuelEstimate != null) {
                Surface(
                    color = palette.panelMid.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mileage_trip_estimate_box")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Journey Journal (${tripFuelEstimate.journeyCount} trips • ${String.format(Locale.US, "%.1f km", tripFuelEstimate.totalTripDistanceKm)})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        val estText = if (tripFuelEstimate.estimatedLitres != null) {
                            buildString {
                                append("Estimated fuel: ~")
                                append(String.format(Locale.US, "%.1f L", tripFuelEstimate.estimatedLitres))
                                tripFuelEstimate.estimatedCostInr?.let { c ->
                                    append(" (")
                                    append(VehicleFinanceEngine.formatInr(c))
                                    append(")")
                                }
                                append(" from your logged average — not live fuel telemetry.")
                            }
                        } else {
                            "Log at least 2 valid full-tank fill-ups to estimate fuel used across saved journeys."
                        }
                        Text(
                            text = estText,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            if (hasAnyAction) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    onOpenVehicleCare?.let { open ->
                        OutlinedButton(
                            onClick = open,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mileage_open_vehicle_care_button")
                        ) {
                            Text("Vehicle Care", maxLines = 1)
                        }
                    }
                    onOpenBudget?.let { open ->
                        OutlinedButton(
                            onClick = open,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mileage_open_budget_button")
                        ) {
                            Text("Budget & Spend", maxLines = 1)
                        }
                    }
                    onOpenTripComputer?.let { open ->
                        OutlinedButton(
                            onClick = open,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mileage_open_trip_computer_button")
                        ) {
                            Text("Trip Computer", maxLines = 1)
                        }
                    }
                    onOpenJourneyJournal?.let { open ->
                        OutlinedButton(
                            onClick = open,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mileage_open_journey_journal_button")
                        ) {
                            Text("Journey Journal", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MileageHardwareNoticeCard(modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mileage_hardware_notice_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.info(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.mileage_hardware_notice),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
fun FuelLogEditorDialog(
    initial: FuelMileageRecord?,
    defaultOdometerKm: Int,
    onSave: (FuelMileageRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var dateText by remember { mutableStateOf(initial?.dateText ?: LocalDate.now().toString()) }
    var odometerText by remember {
        mutableStateOf((initial?.odometerKm ?: defaultOdometerKm).takeIf { it > 0 }?.toString().orEmpty())
    }
    var litresText by remember {
        mutableStateOf(initial?.fuelLitres?.let { String.format(Locale.US, "%.2f", it) }.orEmpty())
    }
    var costText by remember {
        mutableStateOf(initial?.totalCostInr?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2f", it) }.orEmpty())
    }
    var isFullTank by remember { mutableStateOf(initial?.isFullTank ?: true) }
    var station by remember { mutableStateOf(initial?.stationName.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val invalidOdoError = stringResource(R.string.mileage_invalid_odo_error)
    val invalidFuelError = stringResource(R.string.mileage_invalid_fuel_error)
    val invalidDateError = stringResource(R.string.mileage_invalid_date_error)
    val invalidCostError = stringResource(R.string.mileage_invalid_cost_error)

    val parsedLitresPreview = litresText.replace(",", "").trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    val parsedCostPreview = VehicleFinanceEngine.parseCurrencyAmount(costText)
    val livePricePerLitre = if (parsedLitresPreview != null && parsedCostPreview != null) {
        parsedCostPreview / parsedLitresPreview
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(if (initial == null) R.string.mileage_add_fill else R.string.mileage_edit_fill),
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = isFullTank,
                        onClick = { isFullTank = true },
                        label = { Text(stringResource(R.string.mileage_full_tank_label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mileage_full_tank_chip")
                    )
                    FilterChip(
                        selected = !isFullTank,
                        onClick = { isFullTank = false },
                        label = { Text(stringResource(R.string.mileage_partial_tank_label)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mileage_partial_tank_chip")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = odometerText,
                        onValueChange = { odometerText = it.filter(Char::isDigit).take(7); errorMessage = null },
                        label = { Text("Odometer (km) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mileage_odo_input")
                    )
                    OutlinedTextField(
                        value = litresText,
                        onValueChange = { litresText = it.take(10); errorMessage = null },
                        label = { Text("Litres *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mileage_litres_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it.take(12); errorMessage = null },
                        label = { Text("Amount Paid (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mileage_cost_input")
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it.take(16); errorMessage = null },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("mileage_date_input")
                    )
                }

                if (livePricePerLitre != null) {
                    Surface(
                        color = palette.accentContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Unit price: ${String.format(Locale.US, "₹%.2f / L", livePricePerLitre)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else if (!isFullTank) {
                    Text(
                        text = "Partial top-ups are added to the next Full Tank fill-up for accurate km/L.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                OutlinedTextField(
                    value = station,
                    onValueChange = { station = it.take(64) },
                    label = { Text("Fuel station (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.errorCoral,
                        modifier = Modifier.testTag("mileage_editor_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val odo = odometerText.toIntOrNull()
                    if (odo == null || odo <= 0) {
                        errorMessage = invalidOdoError
                        return@Button
                    }
                    val litres = litresText.replace(",", "").trim().toDoubleOrNull()
                    if (litres == null || !litres.isFinite() || litres <= 0.0) {
                        errorMessage = invalidFuelError
                        return@Button
                    }
                    val cleanDate = dateText.trim().ifBlank { LocalDate.now().toString() }
                    if (VehicleDateHelper.parseLocalDate(cleanDate) == null) {
                        errorMessage = invalidDateError
                        return@Button
                    }
                    val costRaw = costText.trim()
                    val cost = if (costRaw.isBlank()) {
                        0.0
                    } else {
                        val parsed = costRaw
                            .replace("₹", "")
                            .replace(",", "")
                            .trim()
                            .toDoubleOrNull()
                        if (parsed == null || !parsed.isFinite() || parsed < 0.0) {
                            errorMessage = invalidCostError
                            return@Button
                        }
                        parsed
                    }
                    onSave(
                        FuelMileageRecord(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            dateText = cleanDate,
                            odometerKm = odo,
                            fuelLitres = litres,
                            totalCostInr = cost,
                            isFullTank = isFullTank,
                            stationName = station.trim(),
                            notes = notes.trim(),
                            createdAtEpochMs = initial?.createdAtEpochMs ?: System.currentTimeMillis()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                modifier = Modifier.testTag("mileage_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun DeleteFuelLogDialog(
    record: FuelMileageRecord,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.mileage_delete_confirm_title),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.mileage_delete_confirm_desc,
                    record.dateText,
                    record.odometerKm,
                    record.fuelLitres
                ),
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("mileage_delete_confirm_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("mileage_delete_confirm_dialog")
    )
}
