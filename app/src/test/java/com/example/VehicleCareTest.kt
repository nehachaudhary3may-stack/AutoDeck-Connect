package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.CustomVehicleDocument
import com.example.data.FuelType
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleCareOverallStatus
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.vehiclecare.VehicleCareScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class VehicleCareTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "14:20",
        formattedDate = "Thu, 17/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleMediaState = MediaUiState(
        trackTitle = "Creta Horizon",
        artistName = "AutoDeck Audio",
        isPlaying = false,
        isActiveSession = true,
        hasNotificationAccess = true,
        positionMs = 15_000L,
        durationMs = 180_000L
    )

    private val sampleVolumeState = VolumeUiState(
        currentIndex = 7,
        maxIndex = 15,
        volumePercent = 47,
        isMuted = false
    )

    @Test
    fun healthCalculator_computesStatusAttentionCountAndMostImportantUpcomingExpiry() {
        val nowMillis = VehicleDateHelper.parseToUtcMillis("17/12/2026")!!

        val mixedProfile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "SX (O)",
            manufacturingYear = "2023",
            defaultReminderDaysBefore = 15,
            pucExpiryDate = "28/12/2026", // 11 days -> EXPIRING_SOON (<= 15d)
            insuranceExpiryDate = "01/12/2026", // -16 days -> EXPIRED
            rcFitnessExpiryDate = "15/06/2038", // VALID
            customDocuments = listOf(
                CustomVehicleDocument(id = "c1", documentName = "FASTag", expiryDate = "05/01/2027") // 19 days -> VALID under 15d default
            )
        )

        val summary = VehicleCareHealthCalculator.computeSummary(mixedProfile, nowUtcMillis = nowMillis)
        assertEquals("Hyundai Creta", summary.vehicleName)
        assertEquals("Creta • SX (O) • 2023", summary.vehicleModel)
        assertEquals(VehicleCareOverallStatus.EXPIRED, summary.overallStatus)
        assertEquals(2, summary.attentionCount)
        assertEquals(1, summary.expiredCount)
        assertEquals(1, summary.expiringSoonCount)
        assertEquals(2, summary.validCount)
        assertEquals("Vehicle Insurance", summary.mostImportantUpcomingExpiry?.title)
        assertEquals("PUC Certificate", summary.nextUpcomingFutureExpiry?.title)

        // When user switches default lead time to 30d, 19-day FASTag becomes EXPIRING_SOON
        val thirtyDaySummary = VehicleCareHealthCalculator.computeSummary(
            mixedProfile.copy(defaultReminderDaysBefore = 30),
            nowUtcMillis = nowMillis
        )
        assertEquals(3, thirtyDaySummary.attentionCount)
        assertEquals(2, thirtyDaySummary.expiringSoonCount)
        assertEquals(1, thirtyDaySummary.validCount)

        val healthyProfile = VehicleProfile(
            isConfigured = true,
            manufacturer = "Hyundai",
            model = "Creta",
            pucExpiryDate = "20/10/2027",
            insuranceExpiryDate = "15/05/2027"
        )
        val healthySummary = VehicleCareHealthCalculator.computeSummary(healthyProfile, nowUtcMillis = nowMillis)
        assertEquals(VehicleCareOverallStatus.HEALTHY, healthySummary.overallStatus)
        assertEquals(0, healthySummary.attentionCount)
        assertEquals("Vehicle Insurance", healthySummary.mostImportantUpcomingExpiry?.title)
    }

    @Test
    fun dashboardPage3_displaysVehicleCareCardMatchingHomeDimensionsAndOpensModuleOnTap() {
        var openedVehicleCareCount = 0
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
            pucExpiryDate = "28/12/2026",
            insuranceExpiryDate = "20/08/2027"
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleSystemStatus,
                        mediaState = sampleMediaState,
                        volumeState = sampleVolumeState,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
                        appleCarPlaySubLabel = null,
                        onPowerClick = {},
                        onHeaderBluetoothClick = {},
                        onHeaderMenuClick = {},
                        onMediaHeaderClick = {},
                        onMediaPlayPause = {},
                        onMediaPrevious = {},
                        onMediaNext = {},
                        onMediaSeekTo = {},
                        onAndroidAutoClick = {},
                        onRadioClick = {},
                        onPhoneClick = {},
                        onAppleCarPlayClick = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {},
                        vehicleProfile = profile,
                        onOpenVehicleCare = { openedVehicleCareCount++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val page1Bounds = composeTestRule.onNodeWithTag("media_panel_card").assertIsDisplayed().getBoundsInRoot()
        val page1Height = page1Bounds.bottom.value - page1Bounds.top.value

        // Navigate to Page 5 (Car Information) via 5th page indicator dot
        composeTestRule.onNodeWithTag("home_page_indicator_4").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        val pageNode = composeTestRule.onNodeWithTag("car_information_page").assertIsDisplayed()
        val cardBounds = pageNode.getBoundsInRoot()
        val cardHeight = cardBounds.bottom.value - cardBounds.top.value

        assertEquals("Page 4 Car Information top must align with Page 1 cards", page1Bounds.top.value, cardBounds.top.value, 2f)
        assertEquals("Page 4 Car Information height must match Page 1 cards", page1Height, cardHeight, 2f)

        composeTestRule.onNodeWithTag("car_info_vehicle_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("car_info_documents_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kapil Deol").assertIsDisplayed()
        composeTestRule.onNodeWithText("MH12AB1234").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vehicle Insurance").assertIsDisplayed()
        composeTestRule.onNodeWithText("PUC Certificate").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fitness Certificate").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("car_info_doc_reminder_badge_doc_insurance").assertIsDisplayed()

        composeTestRule.onNodeWithTag("car_info_document_centre_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, openedVehicleCareCount)
    }

    @Test
    fun vehicleCareScreen_displaysTrackedDocumentsAndSupportsAddAndEditActions() {
        var editProfileClicks = 0
        var addedDocName = ""
        var addedDocDate = ""
        var deletedDocId = ""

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
            pucExpiryDate = "15/11/2027",
            insuranceExpiryDate = "20/03/2027",
            rcInformation = "Smart Card RC / Owner 1",
            customDocuments = listOf(
                CustomVehicleDocument(id = "doc_fastag", documentName = "FASTag", expiryDate = "31/12/2028")
            )
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VehicleCareScreen(
                        systemStatus = sampleSystemStatus,
                        vehicleProfile = profile,
                        onBack = {},
                        onBluetoothClick = {},
                        onLauncherSettingsClick = {},
                        onEditFullProfileClick = { editProfileClicks++ },
                        onUpdateDocumentExpiry = { _, _ -> },
                        onAddCustomDocument = { name, date ->
                            addedDocName = name
                            addedDocDate = date
                        },
                        onDeleteCustomDocument = { deletedDocId = it }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vehicle_care_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("PUC Certificate").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vehicle Insurance").assertIsDisplayed()
        composeTestRule.onNodeWithText("FASTag").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("vehicle_care_edit_profile_button").performClick()
        composeTestRule.onNodeWithTag("vehicle_care_delete_doc_custom_doc_fastag").performScrollTo().performClick()

        composeTestRule.onNodeWithTag("vehicle_care_add_doc_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vehicle_care_dialog_doc_name").performTextInput("Roadside Assist")
        composeTestRule.onNodeWithTag("vehicle_care_dialog_doc_expiry").performTextInput("01/05/2028")
        composeTestRule.onNodeWithTag("vehicle_care_dialog_save_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, editProfileClicks)
        assertEquals("doc_fastag", deletedDocId)
        assertEquals("Roadside Assist", addedDocName)
        assertEquals("01/05/2028", addedDocDate)
    }

    @Test
    fun creta3dGlbAsset_isBundledOfflineWithValidGltfHeaderAndCarPaintMaterial() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val bytes = context.assets.open("models/hyundai_creta_e_2020.glb").use { it.readBytes() }
        // glTF 2.0 binary magic "glTF" (0x46546C67 little-endian) and version 2
        org.junit.Assert.assertTrue("GLB file should be non-trivial size", bytes.size > 10_000)
        assertEquals('g'.code.toByte(), bytes[0])
        assertEquals('l'.code.toByte(), bytes[1])
        assertEquals('T'.code.toByte(), bytes[2])
        assertEquals('F'.code.toByte(), bytes[3])
        assertEquals(2, bytes[4].toInt())
        val contentAscii = String(bytes, Charsets.UTF_8)
        org.junit.Assert.assertTrue("GLB must contain CarPaint PBR material", contentAscii.contains("CarPaint"))
    }

    @Test
    fun cameraMathPaintCatalogAndDefaultShowcase_match2020CretaEWhiteSpec() {
        assertEquals(0f, com.example.ui.vehiclecare.VehicleCameraPreset.FRONT.azimuthDeg, 0.01f)
        assertEquals(180f, com.example.ui.vehiclecare.VehicleCameraPreset.REAR.azimuthDeg, 0.01f)
        assertEquals(90f, com.example.ui.vehiclecare.VehicleCameraPreset.LEFT.azimuthDeg, 0.01f)
        assertEquals(270f, com.example.ui.vehiclecare.VehicleCameraPreset.RIGHT.azimuthDeg, 0.01f)

        assertEquals(
            20f,
            com.example.ui.vehiclecare.Vehicle3DCameraMath.shortestAngleDeltaDeg(350f, 10f),
            0.01f
        )
        assertEquals(
            com.example.ui.vehiclecare.Vehicle3DCameraMath.MAX_ZOOM,
            com.example.ui.vehiclecare.Vehicle3DCameraMath.clampZoom(4.5f),
            0.001f
        )
        assertEquals(
            com.example.ui.vehiclecare.Vehicle3DCameraMath.MIN_PITCH_DEG,
            com.example.ui.vehiclecare.Vehicle3DCameraMath.clampPitchDeg(-5f),
            0.01f
        )

        val (leftX, _, _) = com.example.ui.vehiclecare.Vehicle3DCameraMath.computeEyePosition(
            azimuthDeg = 90f,
            pitchDeg = 10f,
            zoomFactor = 1.0f
        )
        val (rightX, _, _) = com.example.ui.vehiclecare.Vehicle3DCameraMath.computeEyePosition(
            azimuthDeg = 270f,
            pitchDeg = 10f,
            zoomFactor = 1.0f
        )
        org.junit.Assert.assertTrue("Left view should be +X", leftX > 0.5)
        org.junit.Assert.assertTrue("Right view should be -X", rightX < -0.5)

        assertEquals("Polar White", com.example.ui.vehiclecare.VehiclePaintCatalog.resolveFromName(null).displayName)
        assertEquals("Warm Beige", com.example.ui.vehiclecare.VehiclePaintCatalog.resolveFromName("Warm Beige").displayName)

        val defaultShowcase = VehicleCareHealthCalculator.resolveShowcaseDisplay(VehicleProfile())
        assertEquals("2020 Hyundai Creta E", defaultShowcase.fullTitle)
        assertEquals("Polar White", defaultShowcase.colour)
        assertEquals(28_450, defaultShowcase.odometerKm)
        org.junit.Assert.assertTrue(defaultShowcase.maintenanceRecords.isNotEmpty())
        org.junit.Assert.assertTrue(defaultShowcase.reminders.isNotEmpty())
    }

    @Test
    fun vehicleCareScreen_displays3dCretaControlsAndAllFiveSurroundingCards() {
        var selectedColour = ""
        var updatedOdo = 0
        var openedDocCentre = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VehicleCareScreen(
                        systemStatus = sampleSystemStatus,
                        vehicleProfile = VehicleProfile(),
                        onBack = {},
                        onBluetoothClick = {},
                        onLauncherSettingsClick = {},
                        onEditFullProfileClick = {},
                        onUpdateDocumentExpiry = { _, _ -> },
                        onAddCustomDocument = { _, _ -> },
                        onDeleteCustomDocument = {},
                        onUpdateColour = { selectedColour = it },
                        onUpdateOdometer = { updatedOdo = it },
                        onOpenDocumentCentreClick = { openedDocCentre++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vehicle_care_3d_viewport").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_care_card_details").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_care_card_ownership").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_care_card_documents").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_care_card_maintenance").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("vehicle_care_card_reminders").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("vehicle_3d_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("2020 Hyundai Creta E").assertIsDisplayed()

        // Test 3D preset views & zoom
        composeTestRule.onNodeWithTag("vehicle_3d_preset_front").performClick()
        composeTestRule.onNodeWithTag("vehicle_3d_preset_rear").performClick()
        composeTestRule.onNodeWithTag("vehicle_3d_preset_left").performClick()
        composeTestRule.onNodeWithTag("vehicle_3d_preset_right").performClick()
        composeTestRule.onNodeWithTag("vehicle_3d_zoom_in").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("118%").assertIsDisplayed()

        // Test colour customization
        composeTestRule.onNodeWithTag("vehicle_paint_swatch_warm_beige").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Warm Beige", selectedColour)

        // Test odometer dialog
        composeTestRule.onNodeWithTag("vehicle_care_edit_odometer_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("vehicle_care_dialog_odometer_input").performTextInput("1")
        composeTestRule.onNodeWithTag("vehicle_care_dialog_odometer_save").performClick()
        composeTestRule.waitForIdle()
        org.junit.Assert.assertTrue(updatedOdo > 0)

        // Test open Document Centre button
        composeTestRule.onNodeWithTag("vehicle_care_header_doc_centre_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, openedDocCentre)
    }
}
