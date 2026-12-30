package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.BudgetCategory
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleFinanceStorageCodec
import com.example.data.VehicleProfile
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.BudgetDashboardScreen
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class VehicleExpenseManagerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val fixedToday = LocalDate.of(2026, 12, 28)

    @Test
    fun buildExpenseReport_aggregatesMonthlyAndYearlyHonesty() {
        val emptyReport = VehicleFinanceEngine.buildExpenseReport(emptyList(), selectedYear = 2026, today = fixedToday)
        assertEquals(12, emptyReport.monthlySeries.size)
        assertEquals(0.0, emptyReport.selectedYearTotal, 0.001)
        assertEquals(0, emptyReport.selectedYearCount)
        assertTrue(emptyReport.yearlySummaries.isEmpty())
        assertEquals(listOf(2026), emptyReport.availableYears)

        val records = listOf(
            VehicleExpenseRecord(id = "e1", title = "Fuel Jan", category = BudgetCategory.FUEL, amountInr = 3200.0, dateText = "2026-01-12"),
            VehicleExpenseRecord(id = "e2", title = "Fuel Dec", category = BudgetCategory.FUEL, amountInr = 2800.0, dateText = "2026-12-05"),
            VehicleExpenseRecord(id = "e3", title = "Periodic Service", category = BudgetCategory.SERVICE, amountInr = 7500.0, dateText = "2026-12-15"),
            VehicleExpenseRecord(id = "e4", title = "Insurance 2025", category = BudgetCategory.INSURANCE, amountInr = 18000.0, dateText = "2025-06-20"),
            VehicleExpenseRecord(id = "e5", title = "Old Entry", category = BudgetCategory.OTHER, amountInr = 500.0, dateText = "bad-date")
        )

        val report2026 = VehicleFinanceEngine.buildExpenseReport(records, selectedYear = 2026, today = fixedToday)
        assertEquals(listOf(2026, 2025), report2026.availableYears)
        assertEquals(13500.0, report2026.selectedYearTotal, 0.001)
        assertEquals(3, report2026.selectedYearCount)
        assertEquals(6000.0, report2026.selectedYearFuelTotal, 0.001)
        assertEquals(7500.0, report2026.selectedYearServiceRepairTotal, 0.001)
        assertEquals(3200.0, report2026.monthlySeries[0].totalInr, 0.001) // Jan
        assertEquals(10300.0, report2026.monthlySeries[11].totalInr, 0.001) // Dec
        assertEquals(2, report2026.monthlySeries[11].count)
        assertEquals(500.0, report2026.undatedTotalInr, 0.001)
        assertEquals(1, report2026.undatedCount)
        assertEquals(2, report2026.yearlySummaries.size)
        assertEquals(2026, report2026.yearlySummaries[0].year)
        assertEquals(18000.0, report2026.yearlySummaries[1].totalInr, 0.001)
    }

    @Test
    fun buildCategoryShares_keepsAllCategoriesWithoutTruncation() {
        val allCats = BudgetCategory.entries.mapIndexed { idx, cat ->
            VehicleExpenseRecord(
                id = "c_$idx",
                title = "Item ${cat.label}",
                category = cat,
                amountInr = 1000.0,
                dateText = "2026-12-01"
            )
        }
        val shares = VehicleFinanceEngine.buildCategoryShares(allCats)
        assertEquals(BudgetCategory.entries.size, shares.size)
        val totalPct = shares.sumOf { it.percentOfTotal.toDouble() }
        assertEquals(100.0, totalPct, 0.5)
    }

    @Test
    fun filterAndGroupExpenses_filtersByCategoryYearQueryAndOrdersDescending() {
        val records = listOf(
            VehicleExpenseRecord(id = "1", title = "Shell V-Power", category = BudgetCategory.FUEL, amountInr = 3500.0, dateText = "2026-12-20", odometerKm = 45200, notes = "Highway"),
            VehicleExpenseRecord(id = "2", title = "Brake Pads", category = BudgetCategory.REPAIR, amountInr = 4200.0, dateText = "2026-11-10", odometerKm = 44500),
            VehicleExpenseRecord(id = "3", title = "Dashcam", category = BudgetCategory.ACCESSORIES, amountInr = 6500.0, dateText = "2025-10-05"),
            VehicleExpenseRecord(id = "4", title = "Misc Wash", category = BudgetCategory.WASH_CARE, amountInr = 450.0, dateText = "not-a-date")
        )

        val fuelOnly = VehicleFinanceEngine.filterExpenses(records, category = BudgetCategory.FUEL)
        assertEquals(1, fuelOnly.size)
        assertEquals("1", fuelOnly.first().id)

        val year2025 = VehicleFinanceEngine.filterExpenses(records, yearFilter = 2025)
        assertEquals(1, year2025.size)
        assertEquals("3", year2025.first().id)

        val queryHit = VehicleFinanceEngine.filterExpenses(records, query = "highway")
        assertEquals(1, queryHit.size)
        assertEquals("1", queryHit.first().id)

        val odoHit = VehicleFinanceEngine.filterExpenses(records, query = "44500")
        assertEquals(1, odoHit.size)
        assertEquals("2", odoHit.first().id)

        val groups = VehicleFinanceEngine.groupExpensesByMonth(records)
        assertEquals(4, groups.size)
        assertEquals("December 2026", groups[0].headerLabel)
        assertEquals("November 2026", groups[1].headerLabel)
        assertEquals("October 2025", groups[2].headerLabel)
        assertEquals("Undated Records", groups[3].headerLabel)
        assertEquals(3500.0, groups[0].subtotalInr, 0.001)
    }

    @Test
    fun exportExpenses_escapesCsvQuotesFormulasAndBuildsValidJson() {
        val records = listOf(
            VehicleExpenseRecord(
                id = "x1",
                title = "Refill, \"Express\"",
                category = BudgetCategory.FUEL,
                amountInr = 2500.5,
                dateText = "2026-12-22",
                odometerKm = 45500,
                notes = "=SUM(A1:A2)"
            ),
            VehicleExpenseRecord(
                id = "x2",
                title = "Service Check",
                category = BudgetCategory.SERVICE,
                amountInr = 4000.0,
                dateText = "2026-12-10",
                linkedServiceRecordId = "svc_9"
            )
        )

        val csv = VehicleFinanceEngine.exportExpensesToCsv(records)
        assertTrue(csv.startsWith("Date,Category,Description,Amount (INR),Odometer (km),Notes,Source"))
        assertTrue(csv.contains("\"Refill, \"\"Express\"\"\""))
        assertTrue(csv.contains("'=SUM(A1:A2)"))
        assertTrue(csv.contains("Service History"))
        assertTrue(csv.contains("Manual Entry"))

        val json = VehicleFinanceEngine.exportExpensesToJson(records, today = fixedToday)
        val parsed = JSONObject(json)
        assertEquals("autodeck_vehicle_expenses_v1", parsed.getString("format"))
        assertEquals("2026-12-28", parsed.getString("exportedDate"))
        assertEquals(2, parsed.getInt("exportedCount"))
        assertEquals(6500.5, parsed.getDouble("totalInr"), 0.001)
        assertEquals(2, VehicleFinanceStorageCodec.decodeExpenses(parsed.getJSONArray("expenses").toString()).size)
    }

    @Test
    fun budgetDashboardScreen_rendersEmptyHonestStateAndAllowsAddExportAndConfirmedDelete() {
        val expensesState = mutableStateOf(emptyList<VehicleExpenseRecord>())
        val savedIds = mutableListOf<String>()

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    BudgetDashboardScreen(
                        vehicleProfile = VehicleProfile(
                            manufacturer = "Hyundai",
                            model = "Creta",
                            variant = "E",
                            manufacturingYear = "2020",
                            odometerKm = 45000
                        ),
                        manualExpenses = expensesState.value,
                        onSaveExpense = { rec ->
                            savedIds.add(rec.id)
                            expensesState.value = expensesState.value.filterNot { it.id == rec.id } + rec
                        },
                        onDeleteExpense = { id ->
                            expensesState.value = expensesState.value.filterNot { it.id == id }
                        },
                        onBack = {},
                        today = fixedToday
                    )
                }
            }
        }

        // Honest disclaimer & zeroed KPIs
        composeTestRule.onNodeWithText("Vehicle Expense Manager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_honest_note").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_monthly_trend_card").assertIsDisplayed()

        // Open export dialog and verify CSV/JSON actions exist
        composeTestRule.onNodeWithTag("budget_export_button").performClick()
        composeTestRule.onNodeWithTag("budget_export_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_export_csv_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_export_json_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()

        // Add a real fuel expense
        composeTestRule.onNodeWithTag("budget_add_expense_button").performClick()
        composeTestRule.onNodeWithTag("expense_title_input").performTextInput("IndianOil Petrol")
        composeTestRule.onNodeWithTag("expense_amount_input").performTextInput("3200")
        composeTestRule.onNodeWithTag("expense_save_button").performClick()

        assertEquals(1, expensesState.value.size)
        val createdId = expensesState.value.first().id
        assertFalse(savedIds.isEmpty())

        // Verify category summary and delete confirmation dialog (not immediate silent delete!)
        composeTestRule.onNodeWithTag("budget_category_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_lazy_list")
            .performScrollToNode(hasTestTag("expense_delete_$createdId"))
        composeTestRule.onNodeWithTag("expense_delete_$createdId").performClick()
        composeTestRule.onNodeWithTag("budget_delete_confirm_dialog").assertIsDisplayed()
        assertEquals(1, expensesState.value.size) // Still present until confirmed!

        composeTestRule.onNodeWithTag("budget_confirm_delete_button").performClick()
        assertTrue(expensesState.value.isEmpty())
    }
}
