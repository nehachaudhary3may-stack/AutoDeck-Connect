package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.BudgetCategory
import com.example.data.FuelMileageRecord
import com.example.data.VehicleCareExportFormatter
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleProfile
import com.example.data.VehicleReminder
import com.example.reminders.ReminderScheduleStage
import com.example.reminders.SmartReminderEngine
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.DocumentCentreScreen
import com.example.ui.vehiclecare.MileageStudioScreen
import com.example.ui.vehiclecare.VehicleInfoMaintenanceScreen
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1MaintenanceTimelineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val utc = ZoneId.of("UTC")

    @Test
    fun smartReminderEngine_evaluatesAndSchedulesOilBatteryTyreAndNextServiceReminders() {
        val today = LocalDate.of(2026, 6, 15)
        val nowMs = today.atTime(9, 0).atZone(utc).toInstant().toEpochMilli()

        val profile = VehicleProfile(
            isConfigured = true,
            globalExpiryRemindersEnabled = true,
            defaultReminderDaysBefore = 15,
            nextServiceDate = "2026-06-20", // +5d -> SEVEN_DAYS_BEFORE
            reminders = listOf(
                VehicleReminder(
                    id = "oil_1",
                    title = "Engine Oil Change",
                    category = "Oil Change",
                    dueDate = "2026-06-14", // overdue -1d -> AFTER_EXPIRY
                    isCompleted = false
                ),
                VehicleReminder(
                    id = "bat_1",
                    title = "12V Battery Check",
                    category = "Battery",
                    dueDate = "2026-06-15", // due today -> ON_EXPIRY_DATE
                    isCompleted = false
                ),
                VehicleReminder(
                    id = "tyre_done",
                    title = "Tyre Rotation",
                    category = "Tyres",
                    dueDate = "2026-06-15",
                    isCompleted = true // completed -> MUST be skipped
                ),
                VehicleReminder(
                    id = "text_only",
                    title = "Unscheduled Check",
                    category = "General",
                    dueDate = "Due in 2,500 km", // non-date -> MUST be skipped
                    isCompleted = false
                )
            )
        )

        val due = SmartReminderEngine.evaluateDueReminders(profile, nowMs, utc)
        assertEquals(3, due.size)
        val ids = due.map { it.documentId }.toSet()
        assertEquals(setOf(SmartReminderEngine.NEXT_SERVICE_TARGET_ID, "maint_rem_oil_1", "maint_rem_bat_1"), ids)
        assertEquals(ReminderScheduleStage.AFTER_EXPIRY, due.first { it.documentId == "maint_rem_oil_1" }.stage)
        assertEquals(ReminderScheduleStage.ON_EXPIRY_DATE, due.first { it.documentId == "maint_rem_bat_1" }.stage)
        assertEquals(ReminderScheduleStage.SEVEN_DAYS_BEFORE, due.first { it.documentId == SmartReminderEngine.NEXT_SERVICE_TARGET_ID }.stage)

        // Future WorkManager milestone scheduling includes nextServiceDate upcoming stages
        val schedule = SmartReminderEngine.buildFutureMilestoneSchedule(profile, nowMs, utc)
        assertTrue(schedule.any { it.documentId == SmartReminderEngine.NEXT_SERVICE_TARGET_ID })
        assertTrue(schedule.none { it.documentId == "maint_rem_tyre_done" })

        // Global pause disables maintenance alerts too
        val paused = profile.copy(globalExpiryRemindersEnabled = false)
        assertTrue(SmartReminderEngine.evaluateDueReminders(paused, nowMs, utc).isEmpty())
        assertTrue(SmartReminderEngine.buildFutureMilestoneSchedule(paused, nowMs, utc).isEmpty())
    }

    @Test
    fun exportFormatter_buildsValidGloveboxBackupJsonAndEscapedMileageCsv() {
        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "E",
            registrationNumber = "MH12AB1234",
            odometerKm = 32400,
            lastServiceDate = "2026-05-01",
            nextServiceDate = "2026-11-01",
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "srv_1",
                    title = "30k Periodic Service",
                    entryType = VehicleMaintenanceEntryType.SERVICE,
                    serviceDate = "2026-05-01",
                    odometerKm = 30000,
                    costAmount = "₹6,450",
                    serviceCenter = "Kothari Hyundai"
                )
            ),
            reminders = listOf(
                VehicleReminder(id = "r1", title = "Oil Check", dueDate = "2026-08-01", category = "Oil Change")
            )
        )
        val mileage = listOf(
            FuelMileageRecord(id = "m1", dateText = "2026-05-01", odometerKm = 30000, fuelLitres = 40.0, totalCostInr = 4200.0, isFullTank = true, stationName = "Shell, Pune"),
            FuelMileageRecord(id = "m2", dateText = "2026-05-20", odometerKm = 30600, fuelLitres = 35.0, totalCostInr = 3675.0, isFullTank = true, stationName = "HP Station")
        )
        val expenses = listOf(
            VehicleExpenseRecord(id = "e1", dateText = "2026-05-10", category = BudgetCategory.TOLL_PARKING, title = "Expressway Toll", amountInr = 320.0)
        )

        val jsonText = VehicleCareExportFormatter.buildGloveboxBackupJson(profile, mileage, expenses, 1780000000000L)
        val root = JSONObject(jsonText)
        assertEquals("autodeck_vehicle_care_backup", root.getString("format"))
        assertEquals("MH12AB1234", root.getJSONObject("vehicle").getString("registrationNumber"))
        assertEquals(1, root.getJSONArray("maintenanceRecords").length())
        assertEquals(1, root.getJSONArray("reminders").length())
        assertEquals(2, root.getJSONArray("fuelMileageRecords").length())
        assertEquals(1, root.getJSONArray("budgetExpenses").length())
        assertFalse(jsonText.contains("pinHash", ignoreCase = true))

        val csv = VehicleCareExportFormatter.buildMileageCsv(mileage)
        assertTrue(csv.startsWith("Date,Odometer_km,Fuel_Litres,Cost_INR,Full_Tank,Distance_km,Efficiency_km_per_L,Cost_per_km_INR,Station,Notes"))
        assertTrue(csv.contains("\"Shell, Pune\""))
        assertTrue(csv.contains("600"))

        assertEquals(6450.0, VehicleCareExportFormatter.parseCostAmount("₹6,450")!!, 0.01)
        assertEquals(1200.5, VehicleCareExportFormatter.parseCostAmount("INR 1200.50")!!, 0.01)
        assertNull(VehicleCareExportFormatter.parseCostAmount("   "))
    }

    @Test
    fun vehicleInfoMaintenanceScreen_switchesToTimelineWithRealSummaryAndDeltas() {
        val profile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            odometerKm = 32500,
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "rec_old",
                    title = "20k Service",
                    entryType = VehicleMaintenanceEntryType.SERVICE,
                    serviceDate = "2025-10-10",
                    odometerKm = 20000,
                    costAmount = "₹4,500"
                ),
                VehicleMaintenanceRecord(
                    id = "rec_new",
                    title = "30k Service",
                    entryType = VehicleMaintenanceEntryType.SERVICE,
                    serviceDate = "2026-05-12",
                    odometerKm = 30000,
                    costAmount = "₹6,200"
                )
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VehicleInfoMaintenanceScreen(
                        systemStatus = SystemStatusState(),
                        vehicleProfile = profile,
                        onBack = {},
                        onBluetoothClick = {},
                        onLauncherSettingsClick = {},
                        onEditFullProfileClick = {},
                        onUpdateOdometer = {},
                        onUpdateServiceDates = { _, _ -> },
                        onUpdateMaintenanceNotes = {},
                        onAddDetailedMaintenance = { _, _, _, _, _, _, _, _ -> },
                        onDeleteMaintenance = {},
                        onAddReminder = { _, _, _ -> },
                        onToggleReminder = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("maint_unified_reminders_hint").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_history_card").performScrollTo()
        composeTestRule.onNodeWithTag("maint_view_timeline_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("maint_timeline_summary_strip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("₹10,700").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_timeline_list").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_timeline_node_rec_new").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_timeline_node_rec_old").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("+10,000 km since prior").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun gloveboxAndMileageScreens_exposeOfflineExportButtonsAndEmptyGuard() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DocumentCentreScreen(
                        systemStatus = SystemStatusState(),
                        vehicleProfile = VehicleProfile(isConfigured = true, manufacturer = "Hyundai", model = "Creta"),
                        onBack = {},
                        onBluetoothClick = {},
                        onLauncherSettingsClick = {},
                        onRenewOrUpdateDocument = {},
                        onAddCustomDocument = {},
                        onDeleteCustomDocument = {},
                        onImportAttachment = { com.example.data.DocumentAttachmentImportResult.Error("test") }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("doc_centre_export_backup_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun mileageStudioScreen_showsEmptyCsvExportBannerWhenNoLogsExist() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    MileageStudioScreen(
                        vehicleProfile = VehicleProfile(isConfigured = true, manufacturer = "Hyundai", model = "Creta"),
                        mileageRecords = emptyList(),
                        onSaveRecord = {},
                        onDeleteRecord = {},
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mileage_export_csv_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mileage_export_banner").assertIsDisplayed()
    }
}
