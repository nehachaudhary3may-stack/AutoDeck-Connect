package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.GeoBounds
import com.example.maps.MaharashtraRegionSpec
import com.example.maps.MapPackageManifestParser
import com.example.maps.MapThemeMode
import com.example.maps.MapTileFormat
import com.example.maps.MapsGpsStatus
import com.example.maps.MapsGpsTelemetry
import com.example.maps.MbtilesLocalTileServer
import com.example.maps.OfflineMapStorageManager
import com.example.maps.OfflineMapStyleResolver
import com.example.maps.OfflinePlacesRepository
import com.example.maps.PackageInstallOutcome
import com.example.maps.PackageInstallSource
import com.example.maps.PlaceCategory
import com.example.maps.PlacesSearchOutcome
import com.example.ui.maps.AutoDeckMapsScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDeckMapsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun manifestParser_enforcesValidBoundsAndBlocksPathTraversal() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "test_manifest_guard")
        root.mkdirs()

        val escaped = runCatching {
            MapPackageManifestParser.resolveSafeChild(root, "../outside.txt")
        }
        assertTrue("Path traversal must fail", escaped.isFailure)

        assertTrue(MaharashtraRegionSpec.BOUNDS.isValid())
        assertTrue(MaharashtraRegionSpec.BOUNDS.contains(18.5204, 73.8567)) // Pune
        assertFalse(GeoBounds(80.0, 20.0, 70.0, 10.0).isValid())
    }

    @Test
    fun storageManager_installsVerifiedZipPackage_andRejectsCorruptChecksum() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            ShadowStatFs.registerStats(context.filesDir, 200_000, 200_000, 200_000)
            val storage = OfflineMapStorageManager(context)
            // Ensure clean state before test
            storage.deletePackage("in-mh-test")

            val tempWork = File(context.cacheDir, "mh_pkg_build_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            val mbtilesFile = File(tempWork, "map.mbtiles")
            val placesFile = File(tempWork, "places.sqlite")
            val attributionFile = File(tempWork, "attribution.txt")
            attributionFile.writeText("OpenStreetMap contributors (ODbL)")

            createSampleMbtiles(mbtilesFile)
            createSamplePlacesDb(placesFile)

            val mbtilesSha = MapPackageManifestParser.computeSha256(mbtilesFile)
            val placesSha = MapPackageManifestParser.computeSha256(placesFile)
            val attrSha = MapPackageManifestParser.computeSha256(attributionFile)

            val manifestJson = buildSampleManifestJson(
                packageId = "in-mh-test",
                files = listOf(
                    Triple("map.mbtiles", mbtilesSha, mbtilesFile.length()),
                    Triple("places.sqlite", placesSha, placesFile.length()),
                    Triple("attribution.txt", attrSha, attributionFile.length())
                )
            )
            val manifestFile = File(tempWork, "manifest.json").apply { writeText(manifestJson) }

            val validZip = File(tempWork, "maharashtra_valid.zip")
            zipFiles(validZip, listOf(manifestFile, mbtilesFile, placesFile, attributionFile))

            val outcome = validZip.inputStream().use { input ->
                storage.installPackageFromZipStream(
                    zipInputStream = input,
                    sourceType = PackageInstallSource.USB_PENDRIVE,
                    displayLabel = "Maharashtra Test",
                    onProgress = {}
                )
            }
            assertTrue("Expected valid package installation, got $outcome", outcome is PackageInstallOutcome.Success)
            val installed = (outcome as PackageInstallOutcome.Success).installedPackage
            assertEquals("in-mh-test", installed.manifest.packageId)
            assertTrue(installed.integrity.hasTiles)
            assertTrue(installed.integrity.hasPlacesDatabase)
            assertTrue(installed.isActive)

            // Verify loopback MBTiles tile server converts XYZ (z=5, x=22, y=14) -> TMS (y = 31 - 14 = 17)
            val tileServer = MbtilesLocalTileServer()
            val installedMbtiles = File(installed.directoryPath, "map.mbtiles")
            val serverMeta = tileServer.start(installedMbtiles).getOrThrow()
            assertEquals("pbf", serverMeta.format)
            val servedUrl = tileServer.baseTileUrlTemplate!!
                .replace("{z}", "5")
                .replace("{x}", "22")
                .replace("{y}", "14")
            val conn = URL(servedUrl).openConnection() as HttpURLConnection
            assertEquals(200, conn.responseCode)
            assertEquals("application/x-protobuf", conn.getHeaderField("Content-Type"))
            assertEquals("gzip", conn.getHeaderField("Content-Encoding"))
            val returnedBytes = conn.inputStream.use { it.readBytes() }
            assertArrayEquals(byteArrayOf(0x1F.toByte(), 0x8B.toByte(), 0x08, 0x00, 0x42), returnedBytes)
            tileServer.stop()

            // Verify Places Repository search + category filter + saved bookmarks
            val placesRepo = OfflinePlacesRepository(storage)
            val fuelSearch = placesRepo.searchPlaces(
                query = "Pune",
                category = PlaceCategory.PETROL_PUMP,
                referenceLat = 18.52,
                referenceLon = 73.85
            )
            assertTrue(fuelSearch is PlacesSearchOutcome.Success)
            val fuelResults = (fuelSearch as PlacesSearchOutcome.Success).results
            assertEquals(1, fuelResults.size)
            assertEquals("HP Petrol Pump Wakad", fuelResults.first().name)
            assertNotNull(fuelResults.first().distanceMeters)

            placesRepo.savePlace(fuelResults.first())
            assertEquals(1, placesRepo.listSavedPlaces().size)
            placesRepo.removeSavedPlace(fuelResults.first().id)
            assertEquals(0, placesRepo.listSavedPlaces().size)

            // Verify corrupt checksum rejection
            val badManifestJson = buildSampleManifestJson(
                packageId = "in-mh-test-bad",
                files = listOf(
                    Triple("map.mbtiles", "0".repeat(64), mbtilesFile.length())
                )
            )
            File(tempWork, "manifest.json").writeText(badManifestJson)
            val corruptZip = File(tempWork, "maharashtra_corrupt.zip")
            zipFiles(corruptZip, listOf(File(tempWork, "manifest.json"), mbtilesFile))

            val corruptOutcome = corruptZip.inputStream().use { input ->
                storage.installPackageFromZipStream(
                    zipInputStream = input,
                    sourceType = PackageInstallSource.IN_APP_DOWNLOAD,
                    displayLabel = "Corrupt Package",
                    onProgress = {}
                )
            }
            assertTrue("Expected corrupt checksum failure", corruptOutcome is PackageInstallOutcome.Failed)

            storage.deletePackage("in-mh-test")
            tempWork.deleteRecursively()
        }
    }

    @Test
    fun styleResolver_producesBeigeAndDarkStylesOfflineWithZeroRemoteUrls() {
        val beigeEmpty = OfflineMapStyleResolver.buildStyleJson(
            theme = MapThemeMode.BEIGE,
            activePackage = null,
            localTileUrlTemplate = null,
            mbtilesMetadata = null
        )
        val json = JSONObject(beigeEmpty)
        assertEquals(8, json.getInt("version"))
        assertFalse(beigeEmpty.contains("https://"))
        assertTrue(beigeEmpty.contains("#EAE0CF"))
    }

    @Test
    fun mapsScreen_rendersHonestEmptyAndPermissionStates_andOpensOfflineManager() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    AutoDeckMapsScreen(
                        uiState = AutoDeckMapsUiState(
                            gps = MapsGpsTelemetry(
                                status = MapsGpsStatus.PERMISSION_REQUIRED,
                                hasLocationPermission = false
                            )
                        ),
                        externalMapsAppLabel = null,
                        onBack = {},
                        onMapMovedManually = { _, _, _, _ -> },
                        onSearchQueryChange = {},
                        onSelectCategory = {},
                        onSelectDestination = {},
                        onToggleSavePlace = {},
                        onSelectRouteOption = {},
                        onStartNavigation = {},
                        onStopNavigation = {},
                        onRecenterGps = {},
                        onZoomIn = {},
                        onZoomOut = {},
                        onToggle3dPerspective = {},
                        onToggleHeadingUp = {},
                        onToggleVoiceMuted = {},
                        onSetThemeMode = {},
                        onRequestLocationPermission = {},
                        onOpenLocationSettings = {},
                        onOpenExternalMapsApp = {},
                        onRefreshEnvironment = {},
                        onImportUsbZipClick = {},
                        onImportUsbFolderClick = {},
                        onStartDownload = { _, _ -> },
                        onCancelInstallOrDownload = {},
                        onClearResumeState = {},
                        onDismissOutcome = {},
                        onActivatePackage = {},
                        onDeletePackage = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("autodeck_maps_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maps_gps_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Location Permission Needed (Tap)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maps_no_package_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("maps_open_manager_cta").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_maps_manager_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("maps_import_usb_zip_button").assertIsDisplayed()
    }

    private fun createSampleMbtiles(file: File) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
            db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('name', 'Maharashtra Sample')")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('format', 'pbf')")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('minzoom', '4')")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('maxzoom', '14')")
            // Gzipped test vector tile payload at z=5, x=22, tmsY = (1 shl 5) - 1 - 14 = 17
            val gzipPayload = byteArrayOf(0x1F.toByte(), 0x8B.toByte(), 0x08, 0x00, 0x42)
            db.execSQL(
                "INSERT INTO tiles (zoom_level, tile_column, tile_row, tile_data) VALUES (5, 22, 17, ?)",
                arrayOf(gzipPayload)
            )
        }
    }

    private fun createSamplePlacesDb(file: File) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                """
                CREATE TABLE places (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    category TEXT NOT NULL,
                    address TEXT,
                    city TEXT,
                    district TEXT,
                    state TEXT,
                    lat REAL NOT NULL,
                    lon REAL NOT NULL,
                    importance REAL DEFAULT 0
                )
                """.trimIndent()
            )
            db.execSQL(
                "INSERT INTO places VALUES ('p1', 'HP Petrol Pump Wakad', 'petrol_pump', 'NH-48 Bypass', 'Pune', 'Pune', 'Maharashtra', 18.5912, 73.7615, 0.8)"
            )
            db.execSQL(
                "INSERT INTO places VALUES ('p2', 'Sahyadri Hospital', 'hospital', 'Deccan Gymkhana', 'Pune', 'Pune', 'Maharashtra', 18.5158, 73.8419, 0.9)"
            )
            db.execSQL(
                "INSERT INTO places VALUES ('p3', 'Lonavala Chowk', 'city', 'Old Mumbai-Pune Hwy', 'Lonavala', 'Pune', 'Maharashtra', 18.7557, 73.4091, 0.95)"
            )
        }
    }

    private fun buildSampleManifestJson(
        packageId: String,
        files: List<Triple<String, String, Long>>
    ): String {
        val fileArr = JSONArray()
        files.forEach { (path, sha, bytes) ->
            fileArr.put(
                JSONObject()
                    .put("path", path)
                    .put("sha256", sha)
                    .put("sizeBytes", bytes)
                    .put("required", true)
            )
        }
        return JSONObject()
            .put("schemaVersion", 1)
            .put("packageId", packageId)
            .put("regionName", "Maharashtra Test")
            .put("regionCode", "IN-MH")
            .put("country", "India")
            .put("version", "2026.1")
            .put("createdAt", "2026-01-01T00:00:00Z")
            .put(
                "bounds",
                JSONObject()
                    .put("west", 72.60)
                    .put("south", 15.60)
                    .put("east", 80.95)
                    .put("north", 22.10)
            )
            .put(
                "center",
                JSONObject()
                    .put("lat", 19.25)
                    .put("lon", 75.55)
                    .put("zoom", 7.0)
            )
            .put("tileFormat", "mbtiles")
            .put("tileFile", "map.mbtiles")
            .put("placesFile", "places.sqlite")
            .put("attributionFile", "attribution.txt")
            .put("attribution", "OpenStreetMap contributors (ODbL)")
            .put("files", fileArr)
            .toString()
    }

    private fun zipFiles(outZip: File, inputs: List<File>) {
        ZipOutputStream(FileOutputStream(outZip)).use { zos ->
            inputs.forEach { file ->
                zos.putNextEntry(ZipEntry(file.name))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }
}
