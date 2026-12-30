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
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.FuelMileageRecord
import com.example.data.VehicleFinanceEngine
import com.example.data.VehicleFinanceStorageCodec
import com.example.data.VehicleProfile
import com.example.journey.JourneyEntry
import com.example.journey.JourneySource
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.MileageStudioScreen
import com.example.ui.vehiclecare.computeTripFuelEstimate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class MileageLogbookTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun partialTopUpsAccumulateIntoNextFullTankAndComputeSummaries() {
        val today = LocalDate.of(2026, 12, 27)
        val records = listOf(
            FuelMileageRecord(id = "f1", dateText = "2026-11-20", odometerKm = 10_000, fuelLitres = 40.0, totalCostInr = 4_000.0, isFullTank = true),
            FuelMileageRecord(id = "f2", dateText = "2026-12-05", odometerKm = 10_200, fuelLitres = 10.0, totalCostInr = 1_000.0, isFullTank = false),
            FuelMileageRecord(id = "f3", dateText = "2026-12-15", odometerKm = 10_600, fuelLitres = 30.0, totalCostInr = 3_000.0, isFullTank = true),
            FuelMileageRecord(id = "f4", dateText = "2026-12-26", odometerKm = 11_050, fuelLitres = 25.0, totalCostInr = 2_625.0, isFullTank = true)
        )

        val analytics = VehicleFinanceEngine.computeMileageAnalytics(records, today = today)

        // Interval 1: 600 km / (10 + 30 = 40 L) = 15.0 km/L, cost (1000+3000)/600 = 6.6667/km
        // Interval 2: 450 km / 25 L = 18.0 km/L, cost 2625/450 = 5.8333/km
        assertEquals(2, analytics.validIntervalCount)
        assertEquals(1050, analytics.totalTrackedDistanceKm)
        assertEquals(1050.0 / 65.0, analytics.averageKmPerLitre!!, 0.01)
        assertEquals(18.0, analytics.bestKmPerLitre!!, 0.01)
        assertEquals(15.0, analytics.worstKmPerLitre!!, 0.01)
        assertEquals(3, analytics.fullTankCount)
        assertEquals(1, analytics.partialFillCount)
        assertEquals(3, analytics.thisMonthFillCount)
        assertEquals(65.0, analytics.thisMonthFuelLitres, 0.01)
        assertEquals(6625.0, analytics.thisMonthFuelCostInr, 0.01)
        assertEquals(10625.0 / 105.0, analytics.averagePricePerLitreInr!!, 0.01)
        assertEquals(2, analytics.trendPointsOldestFirst.size)

        val partialEntry = analytics.entriesNewestFirst.first { it.record.id == "f2" }
        assertNull(partialEntry.kmPerLitre)
        assertEquals(100.0, partialEntry.pricePerLitreInr!!, 0.01)

        val fullMerged = analytics.entriesNewestFirst.first { it.record.id == "f3" }
        assertEquals(600, fullMerged.distanceDeltaKm)
        assertEquals(40.0, fullMerged.accumulatedLitres!!, 0.01)
        assertEquals(15.0, fullMerged.kmPerLitre!!, 0.01)

        // Codec preserves full/partial flag
        val decoded = VehicleFinanceStorageCodec.decodeMileageRecords(
            VehicleFinanceStorageCodec.encodeMileageRecords(records)
        )
        assertEquals(4, decoded.size)
        assertFalse(decoded.first { it.id == "f2" }.isFullTank)
        assertTrue(decoded.first { it.id == "f3" }.isFullTank)
    }

    @Test
    fun tripFuelEstimateUsesOnlyRealLoggedAverageAndHonorsMissingData() {
        val trips = listOf(
            JourneyEntry(
                id = "j1",
                title = "Highway Drive",
                dateEpochMs = 1000L,
                durationMs = 3_600_000L,
                distanceKm = 150.0,
                averageSpeedKmh = 60.0,
                source = JourneySource.GPS_RECORDED
            )
        )

        assertNull(computeTripFuelEstimate(VehicleFinanceEngine.computeMileageAnalytics(emptyList()), emptyList()))

        val noAvgEstimate = computeTripFuelEstimate(VehicleFinanceEngine.computeMileageAnalytics(emptyList()), trips)
        assertNotNull(noAvgEstimate)
        assertNull(noAvgEstimate!!.estimatedLitres)

        val recs = listOf(
            FuelMileageRecord(id = "m1", dateText = "2026-12-01", odometerKm = 1000, fuelLitres = 30.0, totalCostInr = 3000.0),
            FuelMileageRecord(id = "m2", dateText = "2026-12-10", odometerKm = 1450, fuelLitres = 30.0, totalCostInr = 3000.0)
        )
        val est = computeTripFuelEstimate(VehicleFinanceEngine.computeMileageAnalytics(recs), trips)!!
        assertEquals(10.0, est.estimatedLitres!!, 0.01) // 150 / 15.0
        assertEquals(1000.0, est.estimatedCostInr!!, 0.01) // 150 * (3000/450)
    }

    @Test
    fun screenAddsValidatesEditsAndConfirmsDeleteWithConnectedLinks() {
        var records by mutableStateOf(
            listOf(
                FuelMileageRecord(id = "r1", dateText = "2026-12-01", odometerKm = 20_000, fuelLitres = 35.0, totalCostInr = 3_500.0, isFullTank = true, stationName = "Shell"),
                FuelMileageRecord(id = "r2", dateText = "2026-12-12", odometerKm = 20_525, fuelLitres = 35.0, totalCostInr = 3_570.0, isFullTank = true, stationName = "IOCL")
            )
        )
        var openedVehicleCare = false
        var openedTrip = false

        val journeys = listOf(
            JourneyEntry(
                id = "t1",
                title = "Pune Express",
                dateEpochMs = 5000L,
                durationMs = 5_400_000L,
                distanceKm = 90.0,
                averageSpeedKmh = 60.0,
                source = JourneySource.GPS_RECORDED
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    MileageStudioScreen(
                        vehicleProfile = VehicleProfile(isConfigured = true, manufacturer = "Hyundai", model = "Creta", odometerKm = 20_525),
                        mileageRecords = records,
                        onSaveRecord = { saved ->
                            records = if (records.any { it.id == saved.id }) {
                                records.map { if (it.id == saved.id) saved else it }
                            } else {
                                listOf(saved) + records
                            }
                        },
                        onDeleteRecord = { id -> records = records.filterNot { it.id == id } },
                        onBack = {},
                        journeyEntries = journeys,
                        onOpenVehicleCare = { openedVehicleCare = true },
                        onOpenBudget = {},
                        onOpenTripComputer = { openedTrip = true },
                        onOpenJourneyJournal = {}
                    )
                }
            }
        }

        // Summaries, trip estimate & connections are visible
        composeTestRule.onNodeWithTag("mileage_summary_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mileage_trend_chart_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mileage_trip_estimate_box").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mileage_open_vehicle_care_button").performClick()
        composeTestRule.onNodeWithTag("mileage_open_trip_computer_button").performClick()
        assertTrue(openedVehicleCare)
        assertTrue(openedTrip)

        // Add new Partial Top-Up with invalid date guard
        composeTestRule.onNodeWithTag("mileage_add_button").performClick()
        composeTestRule.onNodeWithTag("mileage_partial_tank_chip").performClick()
        composeTestRule.onNodeWithTag("mileage_odo_input").performTextClearance()
        composeTestRule.onNodeWithTag("mileage_odo_input").performTextInput("20700")
        composeTestRule.onNodeWithTag("mileage_litres_input").performTextInput("10")
        composeTestRule.onNodeWithTag("mileage_cost_input").performTextInput("1020")
        composeTestRule.onNodeWithTag("mileage_date_input").performTextClearance()
        composeTestRule.onNodeWithTag("mileage_date_input").performTextInput("bad-date")
        composeTestRule.onNodeWithTag("mileage_save_button").performClick()
        composeTestRule.onNodeWithTag("mileage_editor_error").assertIsDisplayed()

        // Fix date and save
        composeTestRule.onNodeWithTag("mileage_date_input").performTextClearance()
        composeTestRule.onNodeWithTag("mileage_date_input").performTextInput("2026-12-20")
        composeTestRule.onNodeWithTag("mileage_save_button").performClick()
        assertEquals(3, records.size)
        assertFalse(records.first { it.odometerKm == 20_700 }.isFullTank)

        // Delete confirmation dialog requires confirm
        composeTestRule.onNodeWithTag("mileage_history_list").performScrollToKey("r2")
        composeTestRule.onNodeWithTag("mileage_delete_r2").performClick()
        composeTestRule.onNodeWithTag("mileage_delete_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()
        assertEquals(3, records.size)

        composeTestRule.onNodeWithTag("mileage_history_list").performScrollToKey("r2")
        composeTestRule.onNodeWithTag("mileage_delete_r2").performClick()
        composeTestRule.onNodeWithTag("mileage_delete_confirm_button").performClick()
        assertEquals(2, records.size)
    }
}
