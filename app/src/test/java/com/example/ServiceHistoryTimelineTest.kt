package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.VehicleMaintenanceEntryType
import com.example.data.VehicleMaintenanceRecord
import com.example.data.VehicleMaintenanceTracker
import com.example.data.VehicleProfile
import com.example.data.VehicleReminder
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.ServiceTimelineBuilder
import com.example.ui.vehiclecare.UpcomingServiceStatus
import com.example.ui.vehiclecare.VehicleInfoMaintenanceScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class ServiceHistoryTimelineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun timelineBuilderOrdersOverdueDueSoonUpcomingAndOdometerIntervals() {
        val today = LocalDate.of(2026, 12, 27)
        val profile = VehicleProfile(
            isConfigured = true,
            odometerKm = 39_500,
            nextServiceDate = "2027-01-05", // +9d -> DUE_SOON
            reminders = listOf(
                VehicleReminder(id = "r_over", title = "Oil Filter", dueDate = "2026-12-20", category = "Oil Change", isCompleted = false),
                VehicleReminder(id = "r_done", title = "Completed Check", dueDate = "2026-12-22", category = "Battery", isCompleted = true),
                VehicleReminder(id = "r_far", title = "AC Sanitization", dueDate = "2027-03-01", category = "Service", isCompleted = false),
                VehicleReminder(id = "r_note", title = "Wheel Alignment", dueDate = "Check on highway", category = "Tyres", isCompleted = false)
            ),
            maintenanceRecords = listOf(
                VehicleMaintenanceRecord(
                    id = "m1",
                    title = "30k Periodic Service",
                    entryType = VehicleMaintenanceEntryType.SERVICE,
                    serviceDate = "2026-06-01",
                    odometerKm = 30_000,
                    nextDueKm = 40_000, // 500 km remaining -> DUE_SOON
                    serviceCenter = "Kothari Hyundai",
                    workPerformed = "Engine oil, filter, brake check",
                    costAmount = "₹6,500"
                )
            )
        )

        val snapshot = VehicleMaintenanceTracker.buildSnapshot(profile)
        val items = ServiceTimelineBuilder.buildUpcomingMilestones(snapshot, currentOdometerKm = 39_500, today = today)

        // Completed reminder excluded
        assertTrue(items.none { it.sourceReminderId == "r_done" })
        // Overdue comes first
        assertEquals("r_over", items.first().sourceReminderId)
        assertEquals(UpcomingServiceStatus.OVERDUE, items.first().status)
        // Due soon next service date & odometer interval included
        assertTrue(items.any { it.id == "upcoming_next_service" && it.status == UpcomingServiceStatus.DUE_SOON })
        assertTrue(items.any { it.id == "upcoming_odo_m1" && it.status == UpcomingServiceStatus.DUE_SOON && it.statusText.contains("500 km") })
        // Future dated reminder is UPCOMING; non-date text reminder is UNSCHEDULED
        assertEquals(UpcomingServiceStatus.UPCOMING, items.first { it.sourceReminderId == "r_far" }.status)
        assertEquals(UpcomingServiceStatus.UNSCHEDULED, items.first { it.sourceReminderId == "r_note" }.status)
    }

    @Test
    fun vehicleInfoTimelineDisplaysUpcomingAndPastRecordsWithReminderToggleAndDeleteConfirm() {
        var profile by mutableStateOf(
            VehicleProfile(
                isConfigured = true,
                manufacturer = "Hyundai",
                model = "Creta",
                odometerKm = 32_500,
                nextServiceDate = "2027-01-10",
                reminders = listOf(
                    VehicleReminder(
                        id = "rem_oil",
                        title = "Engine Oil Inspection",
                        dueDate = "2027-01-03",
                        category = "Oil Change",
                        isCompleted = false
                    )
                ),
                maintenanceRecords = listOf(
                    VehicleMaintenanceRecord(
                        id = "rec_old",
                        title = "20k Service",
                        entryType = VehicleMaintenanceEntryType.SERVICE,
                        serviceDate = "2025-11-10",
                        odometerKm = 20_000,
                        serviceCenter = "Apex Hyundai",
                        workPerformed = "Oil & air filter",
                        costAmount = "₹4,800"
                    ),
                    VehicleMaintenanceRecord(
                        id = "rec_new",
                        title = "30k Service",
                        entryType = VehicleMaintenanceEntryType.SERVICE,
                        serviceDate = "2026-06-15",
                        odometerKm = 30_000,
                        nextDueKm = 40_000,
                        serviceCenter = "Kothari Hyundai",
                        workPerformed = "Synthetic oil & coolant",
                        costAmount = "₹6,900"
                    )
                )
            )
        )
        var toggledId: String? = null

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
                        onDeleteMaintenance = { id ->
                            profile = profile.copy(maintenanceRecords = profile.maintenanceRecords.filterNot { it.id == id })
                        },
                        onAddReminder = { _, _, _ -> },
                        onToggleReminder = { id -> toggledId = id }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("maint_history_card").performScrollTo()
        composeTestRule.onNodeWithTag("maint_view_timeline_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Upcoming milestones appear above Today divider; past records below
        composeTestRule.onNodeWithTag("maint_upcoming_node_upcoming_next_service").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_upcoming_done_rem_oil").performScrollTo().performClick()
        assertEquals("rem_oil", toggledId)

        composeTestRule.onNodeWithTag("maint_timeline_today_divider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_timeline_node_rec_new").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("maint_timeline_node_rec_old").performScrollTo().assertIsDisplayed()

        // Delete requires confirmation
        composeTestRule.onNodeWithTag("maint_delete_rec_old").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("maint_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()
        assertEquals(2, profile.maintenanceRecords.size)

        composeTestRule.onNodeWithTag("maint_delete_rec_old").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("maint_delete_confirm_button").performClick()
        assertEquals(1, profile.maintenanceRecords.size)
    }
}
