package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.MapsGpsStatus
import com.example.maps.MapsGpsTelemetry
import com.example.parking.ParkingMemoryCodec
import com.example.parking.ParkingMemoryMath
import com.example.parking.ParkingMemoryRepository
import com.example.parking.ParkingRecordSource
import com.example.parking.ParkingSpotRecord
import com.example.ui.parking.ParkingMemoryScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.test.runTest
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
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class ParkingMemoryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun parkingMemoryCodec_roundTripsGpsAndManualAndHandlesCorruptJson() {
        val records = listOf(
            ParkingSpotRecord(
                id = "gps_1",
                label = "Phoenix Mall",
                floorLevel = "B2",
                bayOrPillar = "P-14",
                notes = "Near elevator lobby",
                savedAtEpochMs = 1_766_800_000_000L,
                source = ParkingRecordSource.GPS_FIX,
                latitude = 18.5621,
                longitude = 73.9168,
                accuracyMeters = 6.5f
            ),
            ParkingSpotRecord(
                id = "manual_1",
                label = "Home Basement",
                floorLevel = "B1",
                bayOrPillar = "Slot 8",
                notes = "Left corner",
                savedAtEpochMs = 1_766_700_000_000L,
                source = ParkingRecordSource.MANUAL_NOTES
            ),
            ParkingSpotRecord(
                id = "bad_coords",
                label = "Corrupt Spot",
                savedAtEpochMs = 1_766_600_000_000L,
                source = ParkingRecordSource.GPS_FIX,
                latitude = 999.0,
                longitude = Double.NaN
            )
        )

        val decoded = ParkingMemoryCodec.decodeRecords(ParkingMemoryCodec.encodeRecords(records))
        assertEquals(3, decoded.size)
        assertEquals("Phoenix Mall", decoded[0].label)
        assertEquals(ParkingRecordSource.GPS_FIX, decoded[0].source)
        assertTrue(decoded[0].hasValidCoordinates)
        assertEquals(18.5621, decoded[0].latitude!!, 0.0001)
        assertEquals(73.9168, decoded[0].longitude!!, 0.0001)

        assertEquals(ParkingRecordSource.MANUAL_NOTES, decoded[1].source)
        assertFalse(decoded[1].hasValidCoordinates)

        // Invalid coordinates normalize safely to MANUAL_NOTES without crashing
        assertEquals(ParkingRecordSource.MANUAL_NOTES, decoded[2].source)
        assertNull(decoded[2].latitude)
        assertNull(decoded[2].longitude)

        assertTrue(ParkingMemoryCodec.decodeRecords("{not valid json").isEmpty())
        assertTrue(ParkingMemoryCodec.decodeRecords(null).isEmpty())
    }

    @Test
    fun parkingMemoryMath_computesDistanceBearingAndGeoUriSafely() {
        val dist = ParkingMemoryMath.distanceMeters(18.5204, 73.8567, 18.5304, 73.8567)
        assertTrue("Expected ~1111m, got $dist", dist in 1050.0..1180.0)
        assertEquals("1.11 km", ParkingMemoryMath.formatDistance(dist))
        assertEquals("250 m", ParkingMemoryMath.formatDistance(250.0))

        val bearingNorth = ParkingMemoryMath.bearingDegrees(18.5204, 73.8567, 18.5304, 73.8567)
        assertEquals("N", ParkingMemoryMath.cardinalDirection(bearingNorth))

        val bearingEast = ParkingMemoryMath.bearingDegrees(18.5204, 73.8567, 18.5204, 73.8667)
        assertEquals("E", ParkingMemoryMath.cardinalDirection(bearingEast))

        val gpsSpot = ParkingSpotRecord(
            label = "Creta (Basement)",
            latitude = 18.5204,
            longitude = 73.8567,
            source = ParkingRecordSource.GPS_FIX
        )
        val uri = ParkingMemoryMath.buildGeoNavigationUriString(gpsSpot)
        assertNotNull(uri)
        assertTrue(uri!!.startsWith("geo:18.520400,73.856700?q=18.520400,73.856700("))

        val manualSpot = ParkingSpotRecord(label = "No GPS")
        assertNull(ParkingMemoryMath.buildGeoNavigationUriString(manualSpot))
        assertNull(ParkingMemoryMath.createNavigateIntent(manualSpot))
    }

    @Test
    fun parkingMemoryRepository_savesUpdatesDeletesAndClearsAtomically() = runTest {
        val tempDir = Files.createTempDirectory("parking_mem_test").toFile()
        val file = File(tempDir, "parking_memory.json")
        try {
            val repo = ParkingMemoryRepository(file)
            assertTrue(repo.load().isEmpty())

            val rec1 = ParkingSpotRecord(id = "p1", label = "Office", savedAtEpochMs = 1000L)
            val rec2 = ParkingSpotRecord(id = "p2", label = "Airport", savedAtEpochMs = 2000L)
            repo.saveRecord(rec1)
            repo.saveRecord(rec2)

            val loaded = repo.load()
            assertEquals(listOf("p2", "p1"), loaded.map { it.id })

            repo.saveRecord(rec1.copy(notes = "Level 3"))
            assertEquals("Level 3", repo.records.value.first { it.id == "p1" }.notes)

            repo.deleteRecord("p2")
            assertEquals(listOf("p1"), repo.records.value.map { it.id })

            repo.clearAll()
            assertTrue(repo.records.value.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parkingMemoryScreen_handlesUnavailableGpsManualSaveEditAndDelete() {
        val recordsState = mutableStateOf<List<ParkingSpotRecord>>(emptyList())
        val gpsDisabled = MapsGpsTelemetry(
            status = MapsGpsStatus.GPS_DISABLED,
            hasLocationPermission = true,
            isGpsProviderEnabled = false,
            hasLocationFix = false
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ParkingMemoryScreen(
                        records = recordsState.value,
                        gpsTelemetry = gpsDisabled,
                        mapsState = AutoDeckMapsUiState(),
                        isOnline = false,
                        hasExternalNavApp = false,
                        onRequestLocationPermission = {},
                        onOpenLocationSettings = {},
                        onSaveRecord = { rec -> recordsState.value = listOf(rec) + recordsState.value },
                        onUpdateRecord = { updated ->
                            recordsState.value = recordsState.value.map { if (it.id == updated.id) updated else it }
                        },
                        onDeleteRecord = { id ->
                            recordsState.value = recordsState.value.filterNot { it.id == id }
                        },
                        onClearAllRecords = { recordsState.value = emptyList() },
                        onNavigateBackToSpot = {},
                        onOpenOfflineMaps = {},
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_memory_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_save_gps_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("parking_open_location_settings_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_memory_empty_list").assertIsDisplayed()
        composeTestRule.onNodeWithText("does not automatically detect parking", substring = true).assertIsDisplayed()

        // Add manual note-only spot
        composeTestRule.onNodeWithTag("parking_add_manual_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_save_confirm_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("parking_save_label_input").performScrollTo().performTextInput("City Mall")
        composeTestRule.onNodeWithTag("parking_save_floor_input").performScrollTo().performTextInput("B2")
        composeTestRule.onNodeWithTag("parking_save_bay_input").performScrollTo().performTextInput("P-09")
        composeTestRule.onNodeWithTag("parking_save_notes_input").performScrollTo().performTextInput("Near Gate 3")
        composeTestRule.onNodeWithTag("parking_save_confirm_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, recordsState.value.size)
        val saved = recordsState.value.first()
        assertEquals(ParkingRecordSource.MANUAL_NOTES, saved.source)
        assertFalse(saved.hasValidCoordinates)
        composeTestRule.onNodeWithTag("parking_memory_no_coords_placeholder").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_navigate_back_button").assertIsNotEnabled()

        // Edit notes
        composeTestRule.onNodeWithTag("parking_edit_notes_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_edit_notes_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("parking_edit_notes_input").performTextInput("Updated near lift")
        composeTestRule.onNodeWithTag("parking_edit_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Updated near lift", recordsState.value.first().notes)

        // Delete with confirmation
        composeTestRule.onNodeWithTag("parking_delete_record_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_confirm_delete_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(recordsState.value.isEmpty())
    }

    @Test
    fun parkingMemoryScreen_showsGpsSpotWithOfflineRadarAndDisabledNavWhenNoNavApp() {
        val recordsState = mutableStateOf<List<ParkingSpotRecord>>(emptyList())
        val gpsLive = MapsGpsTelemetry(
            status = MapsGpsStatus.LIVE,
            hasLocationPermission = true,
            isGpsProviderEnabled = true,
            hasLocationFix = true,
            latitude = 18.5204,
            longitude = 73.8567,
            accuracyMeters = 5f
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ParkingMemoryScreen(
                        records = recordsState.value,
                        gpsTelemetry = gpsLive,
                        mapsState = AutoDeckMapsUiState(),
                        isOnline = false,
                        hasExternalNavApp = false,
                        onRequestLocationPermission = {},
                        onOpenLocationSettings = {},
                        onSaveRecord = { rec -> recordsState.value = listOf(rec) + recordsState.value },
                        onUpdateRecord = {},
                        onDeleteRecord = {},
                        onClearAllRecords = {},
                        onNavigateBackToSpot = {},
                        onOpenOfflineMaps = {},
                        onBack = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_save_gps_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_save_label_input").performScrollTo().performTextInput("Station Lot")
        composeTestRule.onNodeWithTag("parking_save_confirm_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, recordsState.value.size)
        assertEquals(ParkingRecordSource.GPS_FIX, recordsState.value.first().source)
        assertTrue(recordsState.value.first().hasValidCoordinates)

        composeTestRule.onNodeWithTag("parking_memory_offline_radar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_no_nav_app_notice").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("parking_navigate_back_button").assertIsNotEnabled()
    }

    @Test
    fun findMyParking_persistsAddressValidatesManualCoordsAndBuildsAddressGeoUri() {
        assertNull(ParkingMemoryMath.parseManualCoordinates("", ""))
        assertNull(ParkingMemoryMath.parseManualCoordinates("28.6139", ""))
        assertNull(ParkingMemoryMath.parseManualCoordinates("95.0", "77.2"))
        assertTrue(ParkingMemoryMath.hasPartialOrInvalidCoordinates("28.6139", ""))
        assertTrue(ParkingMemoryMath.hasPartialOrInvalidCoordinates("abc", "77.2"))
        assertFalse(ParkingMemoryMath.hasPartialOrInvalidCoordinates("", ""))

        val validPair = ParkingMemoryMath.parseManualCoordinates("28.6139", "77.2090")
        assertNotNull(validPair)
        assertEquals(28.6139, validPair!!.first, 0.0001)
        assertEquals(77.2090, validPair.second, 0.0001)

        val addressOnly = ParkingSpotRecord(
            id = "addr_1",
            label = "Metro Lot",
            address = "24 MG Road, Gate 2",
            source = ParkingRecordSource.MANUAL_NOTES
        )
        assertTrue(addressOnly.canNavigate)
        assertEquals("geo:0,0?q=24%20MG%20Road%2C%20Gate%202", ParkingMemoryMath.buildGeoNavigationUriString(addressOnly))

        val decoded = ParkingMemoryCodec.decodeRecords(ParkingMemoryCodec.encodeRecords(listOf(addressOnly)))
        assertEquals("24 MG Road, Gate 2", decoded.first().address)
        assertEquals(ParkingRecordSource.MANUAL_NOTES, decoded.first().source)
    }

    @Test
    fun findMyParkingScreen_manualAddressAndCoordsKeepManualBadgeAndUpdateWithGps() {
        val recordsState = mutableStateOf<List<ParkingSpotRecord>>(emptyList())
        val gpsState = mutableStateOf(
            MapsGpsTelemetry(
                status = MapsGpsStatus.GPS_DISABLED,
                hasLocationPermission = true,
                isGpsProviderEnabled = false,
                hasLocationFix = false
            )
        )
        var navigatedSpot: ParkingSpotRecord? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    ParkingMemoryScreen(
                        records = recordsState.value,
                        gpsTelemetry = gpsState.value,
                        mapsState = AutoDeckMapsUiState(),
                        isOnline = false,
                        hasExternalNavApp = true,
                        onRequestLocationPermission = {},
                        onOpenLocationSettings = {},
                        onSaveRecord = { rec -> recordsState.value = listOf(rec) + recordsState.value },
                        onUpdateRecord = { updated ->
                            recordsState.value = recordsState.value.map { if (it.id == updated.id) updated else it }
                        },
                        onDeleteRecord = { id ->
                            recordsState.value = recordsState.value.filterNot { it.id == id }
                        },
                        onClearAllRecords = { recordsState.value = emptyList() },
                        onNavigateBackToSpot = { navigatedSpot = it },
                        onOpenOfflineMaps = {},
                        onBack = {}
                    )
                }
            }
        }

        // Open manual entry, enter address + valid manual coordinates
        composeTestRule.onNodeWithTag("parking_add_manual_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_save_address_input").performScrollTo().performTextInput("Connaught Place Block B")
        composeTestRule.onNodeWithTag("parking_save_lat_input").performScrollTo().performTextInput("28.6315")
        composeTestRule.onNodeWithTag("parking_save_lon_input").performScrollTo().performTextInput("77.2167")
        composeTestRule.onNodeWithTag("parking_save_confirm_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        val saved = recordsState.value.first()
        assertEquals(ParkingRecordSource.MANUAL_NOTES, saved.source)
        assertEquals("Connaught Place Block B", saved.address)
        assertTrue(saved.hasValidCoordinates)
        composeTestRule.onNodeWithTag("parking_memory_address_text").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manual Entry • Coords").assertIsDisplayed()

        // Navigate Back works via coordinates/address
        composeTestRule.onNodeWithTag("parking_navigate_back_button").assertIsEnabled().performClick()
        assertEquals(saved.id, navigatedSpot?.id)

        // When GPS becomes available, Update Location switches record to GPS_FIX
        gpsState.value = MapsGpsTelemetry(
            status = MapsGpsStatus.LIVE,
            hasLocationPermission = true,
            isGpsProviderEnabled = true,
            hasLocationFix = true,
            latitude = 28.6320,
            longitude = 77.2175,
            accuracyMeters = 4f
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parking_update_location_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val updated = recordsState.value.first()
        assertEquals(ParkingRecordSource.GPS_FIX, updated.source)
        assertEquals(28.6320, updated.latitude!!, 0.0001)
    }
}
