package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.fuel.FuelDataStatus
import com.example.fuel.FuelFinderUiState
import com.example.fuel.FuelLocationState
import com.example.fuel.FuelPriceInfo
import com.example.fuel.FuelStation
import com.example.fuel.FuelStationCachePayload
import com.example.fuel.FuelStationCodec
import com.example.fuel.FuelStationMath
import com.example.fuel.FuelStationSource
import com.example.fuel.FuelViewMode
import com.example.fuel.OverpassFuelParser
import com.example.ui.fuel.FuelStationFinderScreen
import com.example.ui.theme.AutoDeckTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class FuelStationFinderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun overpassParserExtractsRealFieldsAndNeverFabricatesMissingPricesOrHours() {
        val sampleOsmJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 1001,
                  "lat": 28.6139,
                  "lon": 77.2090,
                  "tags": {
                    "amenity": "fuel",
                    "name": "Highway IndianOil",
                    "brand": "IndianOil",
                    "addr:street": "NH 48 Service Road",
                    "addr:city": "Gurugram",
                    "fuel:petrol": "yes",
                    "fuel:diesel": "yes",
                    "opening_hours": "24/7"
                  }
                },
                {
                  "type": "way",
                  "id": 2002,
                  "center": { "lat": 28.6300, "lon": 77.2200 },
                  "tags": {
                    "amenity": "fuel",
                    "brand": "HP",
                    "fuel:cng": "yes",
                    "price:petrol": "₹94.72/L"
                  }
                },
                {
                  "type": "node",
                  "id": 3003,
                  "lat": 0.0,
                  "lon": 0.0,
                  "tags": { "amenity": "fuel", "name": "Invalid Zero Coords" }
                }
              ]
            }
        """.trimIndent()

        val parsed = OverpassFuelParser.parse(sampleOsmJson, userLat = 28.6129, userLon = 77.2080)
        assertEquals(2, parsed.size)

        val first = parsed[0]
        assertEquals("Highway IndianOil", first.displayTitle)
        assertEquals("NH 48 Service Road, Gurugram", first.displayAddress)
        assertEquals(listOf("Petrol", "Diesel"), first.fuelTypes)
        assertTrue(first.prices.isEmpty())
        assertEquals("24/7", first.openingHours)

        val second = parsed[1]
        assertEquals("HP", second.displayTitle)
        assertEquals(listOf("CNG"), second.fuelTypes)
        assertEquals(1, second.prices.size)
        assertEquals("₹94.72/L", second.prices.first().priceDisplay)
        assertNull(second.openingHours)
    }

    @Test
    fun cacheCodecRoundTripsAndRecoversFromCorruptJson() {
        val payload = FuelStationCachePayload(
            stations = listOf(
                FuelStation(
                    id = "node:99",
                    name = "Bharat Petroleum",
                    brand = "BPCL",
                    address = "Ring Road, Delhi",
                    latitude = 28.58,
                    longitude = 77.21,
                    distanceMeters = 1240.0,
                    fuelTypes = listOf("Petrol", "CNG"),
                    prices = listOf(FuelPriceInfo("Petrol", "95.0")),
                    openingHours = "06:00-23:00",
                    source = FuelStationSource.LIVE_OVERPASS
                )
            ),
            savedAtEpochMs = 1700000000000L,
            referenceLat = 28.57,
            referenceLon = 77.20,
            radiusMeters = 10_000
        )

        val decoded = FuelStationCodec.decode(FuelStationCodec.encode(payload))
        assertEquals(1, decoded.stations.size)
        assertEquals("Bharat Petroleum", decoded.stations.first().displayTitle)
        assertEquals(1700000000000L, decoded.savedAtEpochMs)
        assertEquals(10_000, decoded.radiusMeters)

        val corrupt = FuelStationCodec.decode("{invalid-json")
        assertTrue(corrupt.stations.isEmpty())
        assertEquals(0L, corrupt.savedAtEpochMs)
    }

    @Test
    fun mathFiltersSortsFormatsDistanceAndBuildsSafeGeoUri() {
        val stations = listOf(
            FuelStation(
                id = "far",
                name = "Express Shell",
                address = "Sector 56",
                latitude = 28.70,
                longitude = 77.20,
                fuelTypes = listOf("Petrol")
            ),
            FuelStation(
                id = "near",
                name = "City CNG Hub",
                brand = "IGL",
                address = "MG Road",
                latitude = 28.615,
                longitude = 77.209,
                fuelTypes = listOf("CNG")
            )
        )

        val sorted = FuelStationMath.filterAndSortStations(
            stations = stations,
            query = "",
            userLat = 28.613,
            userLon = 77.209
        )
        assertEquals("near", sorted.first().id)

        val filtered = FuelStationMath.filterAndSortStations(
            stations = stations,
            query = "cng",
            userLat = 28.613,
            userLon = 77.209
        )
        assertEquals(1, filtered.size)
        assertEquals("near", filtered.first().id)

        assertEquals("850 m", FuelStationMath.formatDistance(854.0))
        assertEquals("4.2 km", FuelStationMath.formatDistance(4210.0))
        assertEquals("14 km", FuelStationMath.formatDistance(14200.0))
        assertEquals("—", FuelStationMath.formatDistance(null))

        val geoUri = FuelStationMath.buildGeoNavigationUri(sorted.first())
        assertTrue(geoUri!!.startsWith("geo:28.615000,77.209000?q=28.615000,77.209000("))
        assertNull(
            FuelStationMath.buildGeoNavigationUri(
                FuelStation(id = "bad", name = "Bad", latitude = 0.0, longitude = 0.0)
            )
        )
    }

    @Test
    fun screenHandlesPermissionOfflineSearchViewToggleAndNavigateCallbacks() {
        var grantClicked = false
        var refreshClicked = false
        var navigatedStation: FuelStation? = null
        var viewMode = FuelViewMode.LIST
        var query = ""

        val station = FuelStation(
            id = "node:10",
            name = "Apex Fuel Point",
            address = "Main Bypass Rd",
            latitude = 28.62,
            longitude = 77.21,
            distanceMeters = 1500.0,
            fuelTypes = listOf("Petrol", "Diesel"),
            source = FuelStationSource.CACHED_LAST_KNOWN
        )

        composeTestRule.setContent {
            AutoDeckTheme {
                FuelStationFinderScreen(
                    state = FuelFinderUiState(
                        status = FuelDataStatus.OFFLINE_CACHED,
                        locationState = FuelLocationState.PermissionRequired,
                        isInternetAvailable = false,
                        viewMode = viewMode,
                        searchQuery = query,
                        stations = listOf(station),
                        selectedStationId = station.id,
                        lastUpdatedEpochMs = System.currentTimeMillis() - 120_000L,
                        statusMessage = "Offline mode — showing cached stations.",
                        hasNavigationApp = true
                    ),
                    onBack = {},
                    onRefresh = { refreshClicked = true },
                    onSearchQueryChange = { query = it },
                    onViewModeChange = { viewMode = it },
                    onRadiusChange = {},
                    onSelectStation = {},
                    onRequestLocationPermission = { grantClicked = true },
                    onOpenLocationSettings = {},
                    onNavigateToStation = { navigatedStation = it },
                    onOpenGenericNavSearch = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("fuel_finder_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fuel_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Apex Fuel Point").assertIsDisplayed()
        composeTestRule.onNodeWithText("Live fuel prices unavailable from current source").assertIsDisplayed()

        composeTestRule.onNodeWithTag("fuel_grant_location_button").performClick()
        assertTrue(grantClicked)

        composeTestRule.onNodeWithTag("fuel_finder_refresh_button").performClick()
        assertTrue(refreshClicked)

        composeTestRule.onNodeWithTag("fuel_search_input").performTextInput("Apex")
        assertEquals("Apex", query)

        composeTestRule.onNodeWithTag("fuel_navigate_node:10").performClick()
        assertEquals("node:10", navigatedStation?.id)

        composeTestRule.onNodeWithTag("fuel_view_map").performClick()
        assertEquals(FuelViewMode.MAP, viewMode)
    }

    @Test
    fun mapViewRendersRadarAndSelectedStationDetailCard() {
        val station = FuelStation(
            id = "node:55",
            name = "Creta Highway Fuel",
            address = "Expressway Exit 4",
            latitude = 28.625,
            longitude = 77.215,
            distanceMeters = 2300.0,
            fuelTypes = listOf("Petrol"),
            source = FuelStationSource.LIVE_OVERPASS
        )

        composeTestRule.setContent {
            AutoDeckTheme {
                FuelStationFinderScreen(
                    state = FuelFinderUiState(
                        status = FuelDataStatus.LIVE,
                        locationState = FuelLocationState.Available(28.613, 77.209),
                        isInternetAvailable = true,
                        viewMode = FuelViewMode.MAP,
                        stations = listOf(station),
                        selectedStationId = station.id,
                        hasNavigationApp = true
                    ),
                    onBack = {},
                    onRefresh = {},
                    onSearchQueryChange = {},
                    onViewModeChange = {},
                    onRadiusChange = {},
                    onSelectStation = {},
                    onRequestLocationPermission = {},
                    onOpenLocationSettings = {},
                    onNavigateToStation = {},
                    onOpenGenericNavSearch = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("fuel_radar_map").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fuel_selected_station_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fuel_navigate_selected_button").assertIsDisplayed()
    }
}
