package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetCategory
import com.example.data.ExpenseCategoryShare
import com.example.data.ExpenseReportSnapshot
import com.example.data.VehicleDateHelper
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleFinanceEngine
import com.example.data.YearlySpendSummary
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.LocalAutoDeckTheme
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.UUID

internal fun categoryAccentColor(category: BudgetCategory, palette: AutoDeckPalette): Color = when (category) {
    BudgetCategory.FUEL -> palette.accent
    BudgetCategory.SERVICE -> palette.statusGreen
    BudgetCategory.REPAIR -> palette.errorCoral
    BudgetCategory.INSURANCE -> palette.warningAmber
    BudgetCategory.PUC_RTO -> palette.accent.copy(alpha = 0.78f)
    BudgetCategory.TOLL_PARKING -> palette.textSecondary
    BudgetCategory.ACCESSORIES -> palette.accentSoft
    BudgetCategory.WASH_CARE -> palette.statusGreen.copy(alpha = 0.80f)
    BudgetCategory.OTHER -> palette.textSecondary.copy(alpha = 0.82f)
}

@Composable
internal fun FinanceKpiCard(
    label: String,
    value: String,
    supportingText: String? = null,
    accent: Boolean = false,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (accent) palette.accent else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun BudgetFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) palette.accentContainer else palette.panelMid,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) palette.accent else palette.textPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            maxLines = 1
        )
    }
}

@Composable
internal fun MonthlyTrendChartCard(
    report: ExpenseReportSnapshot,
    currentYearMonth: YearMonth = YearMonth.now(),
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val peakMonth = remember(report.monthlySeries) {
        report.monthlySeries.maxByOrNull { it.totalInr }?.takeIf { it.totalInr > 0.0 }
    }
    val maxVal = (peakMonth?.totalInr ?: 0.0).coerceAtLeast(1.0)

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("budget_monthly_trend_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.budget_monthly_trend_title, report.selectedYear),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (report.selectedYearCount > 0) {
                            "${report.selectedYearCount} recorded • ${VehicleFinanceEngine.formatInr(report.selectedYearTotal)}"
                        } else {
                            stringResource(R.string.budget_monthly_trend_empty, report.selectedYear)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (peakMonth != null) {
                    Surface(
                        color = palette.accentContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Peak ${peakMonth.monthLabel}: ${VehicleFinanceEngine.formatInr(peakMonth.totalInr)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            // 12-Month rounded OEM bars
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
            ) {
                val count = report.monthlySeries.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.56f).coerceIn(8f, 34f)
                val chartHeight = size.height - 6f

                // Subtle horizontal baseline & mid guide
                drawLine(
                    color = palette.borderSubtle.copy(alpha = 0.6f),
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 2f
                )
                drawLine(
                    color = palette.borderSubtle.copy(alpha = 0.25f),
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1f
                )

                report.monthlySeries.forEachIndexed { idx, point ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val left = centerX - barWidth / 2f

                    // Track background pill
                    drawRoundRect(
                        color = palette.panelElevated.copy(alpha = 0.55f),
                        topLeft = Offset(left, 2f),
                        size = Size(barWidth, chartHeight - 2f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )

                    if (point.totalInr > 0.0) {
                        val fraction = (point.totalInr / maxVal).toFloat().coerceIn(0.06f, 1f)
                        val barHeight = (chartHeight - 4f) * fraction
                        val isPeakOrCurrent = point.yearMonth == peakMonth?.yearMonth ||
                            point.yearMonth == currentYearMonth
                        drawRoundRect(
                            color = if (isPeakOrCurrent) palette.accent else palette.accent.copy(alpha = 0.58f),
                            topLeft = Offset(left, chartHeight - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                report.monthlySeries.forEach { point ->
                    val isCurrent = point.yearMonth == currentYearMonth
                    Text(
                        text = point.monthLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isCurrent || point.totalInr > 0.0) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = when {
                            isCurrent -> palette.accent
                            point.totalInr > 0.0 -> palette.textPrimary
                            else -> palette.textSecondary.copy(alpha = 0.72f)
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CategorySummaryCard(
    categoryShares: List<ExpenseCategoryShare>,
    scopeLabel: String,
    selectedCategory: BudgetCategory?,
    onSelectCategory: (BudgetCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("budget_category_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.budget_category_breakdown),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = scopeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            val maxVal = categoryShares.maxOfOrNull { it.totalInr }?.coerceAtLeast(1.0) ?: 1.0
            categoryShares.forEach { share ->
                val isSelected = selectedCategory == share.category
                val barColor = categoryAccentColor(share.category, palette)
                val fraction = (share.totalInr / maxVal).toFloat().coerceIn(0.03f, 1f)
                val percentText = if (share.percentOfTotal >= 1f) {
                    "${share.percentOfTotal.toInt()}%"
                } else {
                    "<1%"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) palette.accentContainer.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable { onSelectCategory(if (isSelected) null else share.category) }
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(barColor, CircleShape)
                    )
                    Text(
                        text = "${share.category.label} (${share.count})",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) palette.accent else palette.textPrimary,
                        modifier = Modifier.width(120.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                    ) {
                        drawRoundRect(
                            color = palette.panelElevated,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(size.width * fraction, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                    Text(
                        text = percentText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(34.dp),
                        maxLines = 1
                    )
                    Text(
                        text = VehicleFinanceEngine.formatInr(share.totalInr),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(78.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun YearlySummaryCard(
    summaries: List<YearlySpendSummary>,
    selectedYearFilter: Int?,
    onSelectYear: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("budget_yearly_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.budget_yearly_summary_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            summaries.forEach { row ->
                val active = selectedYearFilter == row.year
                Surface(
                    onClick = { onSelectYear(if (active) null else row.year) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) palette.accentContainer else palette.panelElevated.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = row.year.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (active) palette.accent else palette.textPrimary,
                            modifier = Modifier.width(56.dp)
                        )
                        Text(
                            text = "${row.count} entries",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                            modifier = Modifier.width(68.dp)
                        )
                        Text(
                            text = "Fuel ${VehicleFinanceEngine.formatInr(row.fuelTotalInr)}  •  Service/Repairs ${VehicleFinanceEngine.formatInr(row.serviceRepairTotalInr)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = VehicleFinanceEngine.formatInr(row.totalInr),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeleteExpenseConfirmDialog(
    record: VehicleExpenseRecord,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.budget_delete_confirm_title),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.budget_delete_confirm_body,
                    record.title,
                    VehicleFinanceEngine.formatInr(record.amountInr)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("budget_confirm_delete_button")
            ) {
                Text(stringResource(R.string.budget_delete_confirm_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.budget_cancel_action), color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("budget_delete_confirm_dialog")
    )
}

@Composable
internal fun ExportExpensesDialog(
    recordCount: Int,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.budget_export_dialog_title),
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.budget_export_dialog_body, recordCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Button(
                    onClick = onExportCsv,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("budget_export_csv_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.download(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.budget_export_csv))
                }
                OutlinedButton(
                    onClick = onExportJson,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("budget_export_json_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.document(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.budget_export_json), color = palette.textPrimary)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.budget_cancel_action), color = palette.textSecondary)
            }
        },
        modifier = Modifier.testTag("budget_export_dialog")
    )
}

@Composable
internal fun ExpenseEditorDialog(
    initial: VehicleExpenseRecord?,
    existingExpenses: List<VehicleExpenseRecord>,
    defaultOdometerKm: Int,
    onSave: (VehicleExpenseRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var amountText by remember {
        mutableStateOf(initial?.amountInr?.let { String.format(Locale.US, "%.2f", it) }.orEmpty())
    }
    var dateText by remember { mutableStateOf(initial?.dateText ?: LocalDate.now().toString()) }
    var odometerText by remember {
        mutableStateOf(
            (initial?.odometerKm ?: defaultOdometerKm).takeIf { it > 0 }?.toString().orEmpty()
        )
    }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: BudgetCategory.FUEL) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val duplicateErrorText = stringResource(R.string.budget_duplicate_warning)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(if (initial == null) R.string.budget_add_expense else R.string.budget_edit_expense),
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80); errorMessage = null },
                    label = { Text("Description *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.take(14); errorMessage = null },
                        label = { Text("Amount (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("expense_amount_input")
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it.take(16); errorMessage = null },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("expense_date_input")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick date:", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    val todayStr = LocalDate.now().toString()
                    val yesterdayStr = LocalDate.now().minusDays(1).toString()
                    BudgetFilterChip(
                        label = "Today",
                        selected = dateText.trim() == todayStr,
                        onClick = { dateText = todayStr; errorMessage = null }
                    )
                    BudgetFilterChip(
                        label = "Yesterday",
                        selected = dateText.trim() == yesterdayStr,
                        onClick = { dateText = yesterdayStr; errorMessage = null }
                    )
                }
                OutlinedTextField(
                    value = odometerText,
                    onValueChange = { odometerText = it.filter(Char::isDigit).take(7) },
                    label = { Text("Odometer (km, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_odometer_input")
                )
                Text("Category", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BudgetCategory.entries.forEach { cat ->
                        BudgetFilterChip(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat; errorMessage = null }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(240) },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("expense_notes_input")
                )
                errorMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.errorCoral)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val parsedAmount = VehicleFinanceEngine.parseCurrencyAmount(amountText)
                    val cleanDate = dateText.trim().ifBlank { LocalDate.now().toString() }
                    if (cleanTitle.isBlank()) {
                        errorMessage = "Please enter an expense description."
                        return@Button
                    }
                    if (parsedAmount == null) {
                        errorMessage = "Please enter a valid positive amount."
                        return@Button
                    }
                    if (VehicleDateHelper.parseLocalDate(cleanDate) == null) {
                        errorMessage = "Use a valid date format such as YYYY-MM-DD."
                        return@Button
                    }
                    val candidate = VehicleExpenseRecord(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        title = cleanTitle,
                        category = category,
                        amountInr = parsedAmount,
                        dateText = cleanDate,
                        odometerKm = odometerText.toIntOrNull() ?: 0,
                        notes = notes.trim(),
                        linkedServiceRecordId = initial?.linkedServiceRecordId,
                        createdAtEpochMs = initial?.createdAtEpochMs ?: System.currentTimeMillis()
                    )
                    if (VehicleFinanceEngine.hasDuplicateExpense(existingExpenses, candidate, excludeId = initial?.id)) {
                        errorMessage = duplicateErrorText
                        return@Button
                    }
                    onSave(candidate)
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("expense_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.budget_cancel_action), color = palette.textSecondary)
            }
        }
    )
}
