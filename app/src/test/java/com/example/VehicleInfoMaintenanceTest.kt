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
import com.example.data.FuelType
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleMaintenanceTracker
import com.example.data.VehicleProfile
import com.example.data.VehicleProfileStorageCodec
import com.example.data.VehicleReminder
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.VehicleInfoMaintenanceScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class VehicleInfoMaintenanceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "10:15",
        formattedDate = "Fri, 18/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = false
    )

    @Test
    fun vehicleProfileStorageCodec_persistsMaintenanceScheduleNotesAndEntryTypes() {
        val original = VehicleProfile(
            isConfigured = true,
            driverName = "Kapil Deol",
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "SX (O)",
            manufacturingYear = "2023",
            vehicleColour = "Warm Beige",
            fuelType = FuelType.DIESEL,
            registrationNumber = "MH12AB1234",
            rtoRegistrationCode = "MH12",
            rtoRegistrationCity = "Pune",
            purchaseDate = "10/01/2023",
            registrationDate = "18/01/2023",
            odometerKm = 32_500,
            lastServiceDate = "14/10/2026",
            nextServiceDate = "14/04/2027",
            maintenanceNotes = "Use 5W-30 ACEA C3 synthetic oil; 33 PSI cold tyres.",
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "rec_srv_1",
                    title = "30k Periodic Service",
                    serviceDate = "14/10/2026",
                    odometerKm = 30_100,
                    nextDueKm = 40_000,
                    notes = "Replaced engine oil & cabin filter",
                    isCompleted = true,
                    entryType = VehicleMaintenanceEntryType.SERVICE,
                    serviceCenter = "Hyundai Baner",
                    costAmount = "₹6,800"
                ),
                VehicleMaintenanceRecord(
                    id = "rec_rep_1",
                    title = "Front Brake Pad Replacement",
                    serviceDate = "02/11/2026",
                    odometerKm = 31_400,
                    nextDueKm = 55_000,
                    notes = "OEM front pads installed",
                    isCompleted = true,
                    entryType = VehicleMaintenanceEntryType.REPAIR,
                    serviceCenter = "Hyundai Baner",
                    costAmount = "₹4,200"
                )
            )
        )

        val encoded = VehicleProfileStorageCodec.encode(original)
        val decoded = VehicleProfileStorageCodec.decode(encoded)

        assertEquals("14/10/2026", decoded.lastServiceDate)
        assertEquals("14/04/2027", decoded.nextServiceDate)
        assertEquals("Use 5W-30 ACEA C3 synthetic oil; 33 PSI cold tyres.", decoded.maintenanceNotes)
        assertEquals(2, decoded.maintenanceRecords.size)
        assertEquals(VehicleMaintenanceEntryType.SERVICE, decoded.maintenanceRecords[0].entryType)
        assertEquals("Hyundai Baner", decoded.maintenanceRecords[0].serviceCenter)
        assertEquals("₹6,800", decoded.maintenanceRecords[0].costAmount)
        assertEquals(VehicleMaintenanceEntryType.REPAIR, decoded.maintenanceRecords[1].entryType)
    }

    @Test
    fun maintenanceTracker_separatesServiceRepairHistoryAndOilBatteryTyreReminders() {
        val profile = VehicleProfile(
            isConfigured = true,
            lastServiceDate = "",
            nextServiceDate = "12/06/2027",
            maintenanceNotes = "Check battery terminals before monsoon",
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "s1",
                    title = "20,000 km Service",
                    serviceDate = "05/12/2026",
                    odometerKm = 20_400,
                    isCompleted = true,
                    entryType = VehicleMaintenanceEntryType.SERVICE
                ),
                VehicleMaintenanceRecord(
                    id = "r1",
                    title = "Alternator Belt Repair",
                    serviceDate = "09/12/2026",
                    odometerKm = 20_800,
                    isCompleted = true,
                    entryType = VehicleMaintenanceEntryType.REPAIR
                ),
                VehicleMaintenanceRecord(
                    id = "i1",
                    title = "Tyre Alignment Check",
                    serviceDate = "11/12/2026",
                    odometerKm = 21_000,
                    isCompleted = true,
                    entryType = VehicleMaintenanceEntryType.INSPECTION
                )
            ),
            reminders = listOf(
                VehicleReminder(id = "rem_oil", title = "Synthetic Oil Change", dueDate = "30,000 km", category = "Oil Change"),
                VehicleReminder(id = "rem_bat", title = "Battery Voltage Test", dueDate = "15/02/2027", category = "Battery"),
                VehicleReminder(id = "rem_tyr", title = "Tyre Rotation", dueDate = "25,000 km", category = "Tyres")
            )
        )

        val snapshot = VehicleMaintenanceTracker.buildSnapshot(profile)
        assertEquals("05/12/2026", snapshot.lastServiceDate)
        assertEquals("12/06/2027", snapshot.nextServiceDate)
        assertEquals(1, snapshot.serviceHistory.size)
        assertEquals(1, snapshot.repairHistory.size)
        assertEquals(1, snapshot.inspectionHistory.size)
        assertEquals(1, snapshot.oilChangeReminders.size)
        assertEquals(1, snapshot.batteryInspectionReminders.size)
        assertEquals(1, snapshot.tyreInspectionReminders.size)
        assertTrue(snapshot.maintenanceNotes.contains("monsoon"))
    }

    @Test
    fun vehicleInfoMaintenanceScreen_displaysAllTwelveVehicleFieldsDisclosureAndSections() {
        val profile = VehicleProfile(
            isConfigured = true,
            driverName = "Kapil Deol",
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "SX (O)",
            manufacturingYear = "2023",
            vehicleColour = "Warm Beige",
            fuelType = FuelType.DIESEL,
            registrationNumber = "MH12AB1234",
            rtoRegistrationCode = "MH12",
            rtoRegistrationCity = "Pune",
            purchaseDate = "10/01/2023",
            registrationDate = "18/01/2023",
            odometerKm = 32_500,
            lastServiceDate = "14/10/2026",
            nextServiceDate = "14/04/2027",
            maintenanceNotes = "Keep 33 PSI cold pressure on all four tyres.",
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "s_10k",
                    title = "30k Periodic Service",
                    serviceDate = "14/10/2026",
                    odometerKm = 30_000,
                    entryType = VehicleMaintenanceEntryType.SERVICE
                ),
                VehicleMaintenanceRecord(
                    id = "r_ac",
                    title = "AC Blower Resistor Repair",
                    serviceDate = "20/11/2026",
                    odometerKm = 31_200,
                    entryType = VehicleMaintenanceEntryType.REPAIR
                )
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VehicleInfoMaintenanceScreen(
                        systemStatus = sampleSystemStatus,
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
        composeTestRule.onNodeWithTag("vehicle_info_maintenance_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_info_no_fabricated_diag_notice").assertIsDisplayed()

        // Verify all key vehicle info fields rendered
        composeTestRule.onNodeWithText("Kapil Deol").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("MH12AB1234").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("MH12").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Pune").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Hyundai").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Creta").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("SX (O)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("2023").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Warm Beige").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Diesel").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("10/01/2023").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("18/01/2023").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_info_odometer_value").performScrollTo().assertIsDisplayed()

        // Verify Maintenance Notes
        composeTestRule.onNodeWithTag("maint_notes_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Keep 33 PSI cold pressure on all four tyres.").assertIsDisplayed()

        // Verify Schedule, Oil / Battery / Tyre buckets, and Service/Repair filters
        composeTestRule.onNodeWithTag("maint_schedule_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_last_service_value").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_next_service_value").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_bucket_oil").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_bucket_battery").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_bucket_tyres").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("maint_filter_repair").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("AC Blower Resistor Repair").performScrollTo().assertIsDisplayed()
    }
}
