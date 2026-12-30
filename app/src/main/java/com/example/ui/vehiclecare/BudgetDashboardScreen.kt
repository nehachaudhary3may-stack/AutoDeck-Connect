package com.example.ui.vehiclecare

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BudgetCategory
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.YearMonth

/**
 * AutoDeck Vehicle Expense Manager (offline-first).
 * Tracks fuel, service, repairs, insurance, accessories, and miscellaneous expenses locally,
 * automatically incorporates Service History costs without double-counting, and renders
 * genuine monthly/yearly reports, category shares, grouped timeline, and SAF CSV/JSON export.
 */
@Composable
fun BudgetDashboardScreen(
    vehicleProfile: VehicleProfile,
    manualExpenses: List<VehicleExpenseRecord>,
    onSaveExpense: (VehicleExpenseRecord) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onOpenServiceHistory: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val palette = LocalAutoDeckTheme.current
    val context = LocalContext.current
    val playUiClick = LocalUiSoundFeedback.current

    var selectedCategoryFilter by remember { mutableStateOf<BudgetCategory?>(null) }
    var selectedYearFilter by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var editingExpense by remember { mutableStateOf<VehicleExpenseRecord?>(null) }
    var pendingDeleteExpense by remember { mutableStateOf<VehicleExpenseRecord?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }
    var exportStatusIsError by remember { mutableStateOf(false) }

    val summary = remember(manualExpenses, vehicleProfile.maintenanceRecords, today) {
        VehicleFinanceEngine.buildBudgetSummary(
            manualExpenses = manualExpenses,
            serviceRecords = vehicleProfile.maintenanceRecords,
            today = today
        )
    }

    val reportYear = selectedYearFilter ?: today.year
    val report = remember(summary.effectiveRecords, reportYear, today) {
        VehicleFinanceEngine.buildExpenseReport(
            effectiveRecords = summary.effectiveRecords,
            selectedYear = reportYear,
            today = today
        )
    }

    val yearScopedRecords = remember(summary.effectiveRecords, selectedYearFilter) {
        VehicleFinanceEngine.filterExpenses(
            records = summary.effectiveRecords,
            yearFilter = selectedYearFilter
        )
    }

    val categoryShares = remember(yearScopedRecords) {
        VehicleFinanceEngine.buildCategoryShares(yearScopedRecords)
    }

    val filteredRecords = remember(summary.effectiveRecords, selectedCategoryFilter, selectedYearFilter, searchQuery) {
        VehicleFinanceEngine.filterExpenses(
            records = summary.effectiveRecords,
            category = selectedCategoryFilter,
            yearFilter = selectedYearFilter,
            query = searchQuery
        )
    }

    val timelineGroups = remember(filteredRecords) {
        VehicleFinanceEngine.groupExpensesByMonth(filteredRecords)
    }

    val filteredTotal = remember(filteredRecords) {
        filteredRecords.sumOf { it.amountInr.coerceAtLeast(0.0) }
    }

    val exportSuccessCsvTemplate = stringResource(R.string.budget_export_success_csv)
    val exportSuccessJsonTemplate = stringResource(R.string.budget_export_success_json)
    val exportFailedMessage = stringResource(R.string.budget_export_failed)

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val csv = VehicleFinanceEngine.exportExpensesToCsv(filteredRecords)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csv.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            } ?: error("Output stream unavailable")
        }.onSuccess {
            exportStatusIsError = false
            exportStatusMessage = String.format(exportSuccessCsvTemplate, filteredRecords.size)
        }.onFailure {
            exportStatusIsError = true
            exportStatusMessage = exportFailedMessage
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val json = VehicleFinanceEngine.exportExpensesToJson(filteredRecords, today = today)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            } ?: error("Output stream unavailable")
        }.onSuccess {
            exportStatusIsError = false
            exportStatusMessage = String.format(exportSuccessJsonTemplate, filteredRecords.size)
        }.onFailure {
            exportStatusIsError = true
            exportStatusMessage = exportFailedMessage
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("budget_dashboard_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.budget_dashboard_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${vehicleProfile.displayVehicleTitle} • ${stringResource(R.string.budget_no_double_count_note)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { playUiClick(); showExportDialog = true },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_export_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.download(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.budget_export_button))
                }

                OutlinedButton(
                    onClick = { playUiClick(); onOpenServiceHistory() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_open_service_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.wrench(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.creta_studio_action_service))
                }

                Button(
                    onClick = { playUiClick(); editingExpense = null; showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("budget_add_expense_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.budget_add_expense))
                }
            }

            OemHorizontalAccentDivider()

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .testTag("budget_lazy_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Export status feedback banner
                exportStatusMessage?.let { msg ->
                    item(key = "export_banner") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (exportStatusIsError) palette.errorCoral.copy(alpha = 0.14f) else palette.statusGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, if (exportStatusIsError) palette.errorCoral else palette.statusGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("budget_export_status_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (exportStatusIsError) AutoDeckKiaNavGlyphs.warning() else AutoDeckKiaNavGlyphs.checkCircle(),
                                    contentDescription = null,
                                    tint = if (exportStatusIsError) palette.errorCoral else palette.statusGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { exportStatusMessage = null },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.close(),
                                        contentDescription = "Dismiss message",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // KPI Strip
                item(key = "kpi_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FinanceKpiCard(
                            label = stringResource(R.string.budget_this_month),
                            value = VehicleFinanceEngine.formatInr(summary.thisMonthTotal),
                            supportingText = today.month.name.lowercase().replaceFirstChar(Char::uppercase) + " ${today.year}",
                            accent = true,
                            testTag = "budget_kpi_month",
                            modifier = Modifier.weight(1f)
                        )
                        FinanceKpiCard(
                            label = selectedYearFilter?.let { "Year $it" } ?: stringResource(R.string.budget_this_year),
                            value = VehicleFinanceEngine.formatInr(
                                selectedYearFilter?.let { report.selectedYearTotal } ?: summary.thisYearTotal
                            ),
                            supportingText = "${report.selectedYearCount} recorded in $reportYear",
                            testTag = "budget_kpi_year",
                            modifier = Modifier.weight(1f)
                        )
                        FinanceKpiCard(
                            label = stringResource(R.string.budget_all_time),
                            value = VehicleFinanceEngine.formatInr(summary.allTimeTotal),
                            supportingText = if (summary.linkedServiceCount > 0) "${summary.linkedServiceCount} synced from Service" else "All local records",
                            testTag = "budget_kpi_total",
                            modifier = Modifier.weight(1f)
                        )
                        FinanceKpiCard(
                            label = stringResource(R.string.budget_record_count),
                            value = summary.effectiveRecords.size.toString(),
                            supportingText = "Fuel ${VehicleFinanceEngine.formatInr(report.selectedYearFuelTotal)}",
                            testTag = "budget_kpi_count",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Year selector chips + Honest local-data disclaimer
                item(key = "year_and_disclaimer") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.calendar(),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            BudgetFilterChip(
                                label = stringResource(R.string.budget_filter_all_years),
                                selected = selectedYearFilter == null,
                                onClick = { playUiClick(); selectedYearFilter = null }
                            )
                            report.availableYears.forEach { yr ->
                                BudgetFilterChip(
                                    label = yr.toString(),
                                    selected = selectedYearFilter == yr,
                                    onClick = { playUiClick(); selectedYearFilter = yr }
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.panelMid.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("budget_honest_note")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.info(),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.budget_honest_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                // Charts & Category Summary (responsive two-column on wide head units)
                item(key = "charts_and_categories") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val scopeLabel = selectedYearFilter?.toString() ?: "All Years"
                        if (maxWidth >= 820.dp && categoryShares.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                MonthlyTrendChartCard(
                                    report = report,
                                    currentYearMonth = YearMonth.from(today),
                                    modifier = Modifier.weight(1.15f)
                                )
                                CategorySummaryCard(
                                    categoryShares = categoryShares,
                                    scopeLabel = scopeLabel,
                                    selectedCategory = selectedCategoryFilter,
                                    onSelectCategory = { playUiClick(); selectedCategoryFilter = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                MonthlyTrendChartCard(
                                    report = report,
                                    currentYearMonth = YearMonth.from(today),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (categoryShares.isNotEmpty()) {
                                    CategorySummaryCard(
                                        categoryShares = categoryShares,
                                        scopeLabel = scopeLabel,
                                        selectedCategory = selectedCategoryFilter,
                                        onSelectCategory = { playUiClick(); selectedCategoryFilter = it },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // Yearly Summary table when at least one dated year exists
                if (report.yearlySummaries.isNotEmpty()) {
                    item(key = "yearly_summary") {
                        YearlySummaryCard(
                            summaries = report.yearlySummaries,
                            selectedYearFilter = selectedYearFilter,
                            onSelectYear = { playUiClick(); selectedYearFilter = it }
                        )
                    }
                }

                // Search & Category Filter Controls
                item(key = "search_and_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.take(64) },
                            placeholder = { Text(stringResource(R.string.budget_search_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.search(),
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { playUiClick(); searchQuery = "" },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("budget_search_clear_button")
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("budget_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BudgetFilterChip(
                                label = stringResource(R.string.budget_filter_all),
                                selected = selectedCategoryFilter == null,
                                onClick = { playUiClick(); selectedCategoryFilter = null }
                            )
                            BudgetCategory.entries.forEach { cat ->
                                BudgetFilterChip(
                                    label = cat.label,
                                    selected = selectedCategoryFilter == cat,
                                    onClick = { playUiClick(); selectedCategoryFilter = cat }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.budget_timeline_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Showing ${filteredRecords.size} entries • ${VehicleFinanceEngine.formatInr(filteredTotal)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // Empty State vs Grouped Expense Timeline
                if (timelineGroups.isEmpty()) {
                    item(key = "empty_state") {
                        val isFiltered = summary.effectiveRecords.isNotEmpty()
                        OemPanelCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isFiltered) R.string.budget_empty_filtered_title else R.string.budget_empty_title
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = stringResource(
                                        if (isFiltered) R.string.budget_empty_filtered_desc else R.string.budget_empty_desc
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    timelineGroups.forEach { group ->
                        item(key = "hdr_${group.headerLabel}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(palette.accent, CircleShape)
                                )
                                Text(
                                    text = group.headerLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = palette.accentContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${group.records.size} • ${VehicleFinanceEngine.formatInr(group.subtotalInr)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        items(group.records, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Subtle vertical timeline rail aligned under the month dot
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height(58.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(58.dp)
                                            .background(palette.borderSubtle.copy(alpha = 0.7f))
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                BudgetExpenseRowCard(
                                    record = item,
                                    onEdit = {
                                        playUiClick()
                                        if (!item.isFromServiceHistory) {
                                            editingExpense = item
                                            showAddDialog = true
                                        } else {
                                            onOpenServiceHistory()
                                        }
                                    },
                                    onDelete = {
                                        playUiClick()
                                        pendingDeleteExpense = item
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ExpenseEditorDialog(
            initial = editingExpense,
            existingExpenses = manualExpenses,
            defaultOdometerKm = vehicleProfile.odometerKm,
            onSave = { saved ->
                onSaveExpense(saved)
                showAddDialog = false
                editingExpense = null
            },
            onDismiss = {
                showAddDialog = false
                editingExpense = null
            }
        )
    }

    pendingDeleteExpense?.let { target ->
        DeleteExpenseConfirmDialog(
            record = target,
            onConfirm = {
                playUiClick()
                onDeleteExpense(target.id)
                pendingDeleteExpense = null
            },
            onDismiss = { pendingDeleteExpense = null }
        )
    }

    if (showExportDialog) {
        ExportExpensesDialog(
            recordCount = filteredRecords.size,
            onExportCsv = {
                playUiClick()
                showExportDialog = false
                csvExportLauncher.launch(VehicleFinanceEngine.exportFilename("csv", today))
            },
            onExportJson = {
                playUiClick()
                showExportDialog = false
                jsonExportLauncher.launch(VehicleFinanceEngine.exportFilename("json", today))
            },
            onDismiss = { showExportDialog = false }
        )
    }
}

@Composable
private fun BudgetExpenseRowCard(
    record: VehicleExpenseRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val catColor = categoryAccentColor(record.category, palette)
    OemPanelCard(cornerRadius = 14.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .background(catColor, RoundedCornerShape(50))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (record.isFromServiceHistory) {
                        Surface(
                            color = palette.accentContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = stringResource(R.string.budget_linked_service_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = listOfNotNull(
                        record.category.label,
                        record.dateText.takeIf { it.isNotBlank() },
                        record.odometerKm.takeIf { it > 0 }?.let { "$it km" },
                        record.notes.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = VehicleFinanceEngine.formatInr(record.amountInr),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("expense_edit_${record.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = "Edit expense",
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (!record.isFromServiceHistory) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("expense_delete_${record.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = "Delete expense",
                        tint = palette.errorCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
