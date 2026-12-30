package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.CustomVehicleDocument
import com.example.data.DocumentExpiryStatus
import com.example.data.FuelType
import com.example.data.LauncherPreferencesRepository
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.data.VehicleProfileStorageCodec
import com.example.ui.onboarding.VehicleOnboardingScreen
import com.example.ui.settings.VehicleProfileSettingsSection
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class VehicleProfileOnboardingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun storageCodec_roundTripsFullVehicleProfileAndHandlesCorruptJsonSafely() {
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
            purchaseDate = "14/03/2023",
            registrationDate = "20/03/2023",
            pucExpiryDate = "15/11/2027",
            insuranceExpiryDate = "20/03/2027",
            rcInformation = "Smart Card RC / Owner 1",
            rcFitnessExpiryDate = "19/03/2038",
            customDocuments = listOf(
                CustomVehicleDocument(id = "doc_1", documentName = "FASTag", expiryDate = "31/12/2028"),
                CustomVehicleDocument(id = "doc_2", documentName = "Extended Warranty", expiryDate = "14/03/2028")
            ),
            configuredAtEpochMs = 1_700_000_000_000L,
            updatedAtEpochMs = 1_700_000_500_000L
        )

        val encoded = VehicleProfileStorageCodec.encode(original)
        val decoded = VehicleProfileStorageCodec.decode(encoded)

        assertEquals(original, decoded)
        assertFalse(VehicleProfileStorageCodec.decode(null).isConfigured)
        assertFalse(VehicleProfileStorageCodec.decode("{broken-json").isConfigured)
    }

    @Test
    fun dateAndRtoHelpers_extractRtoAndClassifyExpiryAccurately() {
        assertEquals("MH12", VehicleDateHelper.extractRtoCodeFromRegistration("mh 12 ab 1234"))
        assertEquals("DL1", VehicleDateHelper.extractRtoCodeFromRegistration("DL1CAF4321"))

        val millis = VehicleDateHelper.parseToUtcMillis("15/06/2026")!!
        assertEquals("15/06/2026", VehicleDateHelper.formatUtcMillis(millis))

        assertEquals(
            DocumentExpiryStatus.EXPIRED,
            VehicleDateHelper.classifyExpiryStatus("10/06/2026", nowUtcMillis = millis)
        )
        assertEquals(
            DocumentExpiryStatus.EXPIRING_SOON,
            VehicleDateHelper.classifyExpiryStatus("25/06/2026", nowUtcMillis = millis)
        )
        assertEquals(
            DocumentExpiryStatus.VALID,
            VehicleDateHelper.classifyExpiryStatus("15/06/2027", nowUtcMillis = millis)
        )
    }

    @Test
    fun repository_persistsVehicleProfileAndResetsCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherPreferencesRepository(context)
        repo.resetVehicleProfile()

        val initial = repo.currentPreferences()
        assertFalse(initial.vehicleProfile.isConfigured)

        val profileToSave = VehicleProfile(
            driverName = "Aarav Sharma",
            manufacturer = "Hyundai",
            model = "Creta",
            variant = "SX",
            manufacturingYear = "2024",
            vehicleColour = "Warm Beige",
            fuelType = FuelType.PETROL,
            registrationNumber = "HR26DQ5555",
            rtoRegistrationCode = "HR26",
            rtoRegistrationCity = "Gurugram",
            pucExpiryDate = "01/01/2028",
            customDocuments = listOf(
                CustomVehicleDocument(id = "ft1", documentName = "FASTag", expiryDate = "01/01/2030")
            )
        )

        repo.saveVehicleProfile(profileToSave)
        val afterSave = repo.currentPreferences()
        assertTrue(afterSave.vehicleProfile.isConfigured)
        assertEquals("Aarav Sharma", afterSave.driverName)
        assertEquals("HR26DQ5555", afterSave.vehicleProfile.registrationNumber)
        assertEquals("FASTag", afterSave.vehicleProfile.customDocuments.first().documentName)

        repo.resetVehicleProfile()
        val afterReset = repo.currentPreferences()
        assertFalse(afterReset.vehicleProfile.isConfigured)
    }

    @Test
    fun onboardingWizard_supportsFullEntryBackEditCustomDocumentsAndSave() {
        var savedProfile: VehicleProfile? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VehicleOnboardingScreen(
                        initialProfile = VehicleProfile(),
                        isEditMode = false,
                        onSaveProfile = { savedProfile = it },
                        onDismissEdit = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Step 1: Driver Information
        composeTestRule.onNodeWithTag("onboarding_step_progress_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_driver_name_input").performTextInput("Kapil Deol")
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 2: Vehicle Information
        composeTestRule.onNodeWithTag("onboarding_make_chip_hyundai").performClick()
        composeTestRule.onNodeWithTag("onboarding_model_input").performTextInput("Creta")
        composeTestRule.onNodeWithTag("onboarding_variant_input").performTextInput("SX (O)")
        composeTestRule.onNodeWithTag("onboarding_year_input").performTextInput("2023")
        composeTestRule.onNodeWithTag("onboarding_colour_chip_warm_beige").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_fuel_chip_diesel").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 3: Registration & RTO Details + test Go Back preserves state
        composeTestRule.onNodeWithTag("onboarding_reg_number_input").performTextInput("MH12AB1234")
        composeTestRule.onNodeWithTag("onboarding_rto_city_input").performTextInput("Pune")
        composeTestRule.onNodeWithTag("onboarding_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Creta").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 4: Document Information + Custom Document
        composeTestRule.onNodeWithTag("onboarding_puc_expiry_input").performTextInput("15/11/2027")
        composeTestRule.onNodeWithTag("onboarding_rc_info_input").performTextInput("Smart Card RC")
        composeTestRule.onNodeWithTag("onboarding_preset_doc_fastag").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_custom_doc_expiry_0").performScrollTo().performTextInput("31/12/2028")
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 5: Review & Edit jump + Save & Complete
        composeTestRule.onNodeWithText("MH12AB1234").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_review_edit_driver").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Kapil Deol").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_step_pill_5").assertIsDisplayed()
        // Step forward again to Review and save
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_finish_button").performClick()
        composeTestRule.waitForIdle()

        val result = savedProfile!!
        assertTrue(result.isConfigured)
        assertEquals("Kapil Deol", result.driverName)
        assertEquals("Hyundai", result.manufacturer)
        assertEquals("Creta", result.model)
        assertEquals("SX (O)", result.variant)
        assertEquals("2023", result.manufacturingYear)
        assertEquals("Warm Beige", result.vehicleColour)
        assertEquals(FuelType.DIESEL, result.fuelType)
        assertEquals("MH12AB1234", result.registrationNumber)
        assertEquals("MH12", result.rtoRegistrationCode)
        assertEquals("Pune", result.rtoRegistrationCity)
        assertEquals("15/11/2027", result.pucExpiryDate)
        assertEquals("Smart Card RC", result.rcInformation)
        assertEquals(1, result.customDocuments.size)
        assertEquals("FASTag", result.customDocuments.first().documentName)
        assertEquals("31/12/2028", result.customDocuments.first().expiryDate)
    }

    @Test
    fun onboardingWizard_allowsSkippingOptionalStepsCleanly() {
        var savedProfile: VehicleProfile? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    VehicleOnboardingScreen(
                        initialProfile = VehicleProfile(),
                        isEditMode = false,
                        onSaveProfile = { savedProfile = it },
                        onDismissEdit = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        repeat(4) {
            composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag("onboarding_finish_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(savedProfile != null)
        assertTrue(savedProfile!!.isConfigured)
    }

    @Test
    fun settingsVehicleSection_rendersSummaryAndTriggersEditAndResetConfirmation() {
        var editClicks = 0
        var resetClicks = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.BEIGE) {
                Box(modifier = Modifier.size(width = 760.dp, height = 720.dp)) {
                    VehicleProfileSettingsSection(
                        vehicleProfile = VehicleProfile(
                            isConfigured = true,
                            driverName = "Kapil Deol",
                            manufacturer = "Hyundai",
                            model = "Creta",
                            variant = "SX (O)",
                            manufacturingYear = "2023",
                            vehicleColour = "Warm Beige",
                            fuelType = FuelType.PETROL,
                            registrationNumber = "MH12AB1234",
                            rtoRegistrationCode = "MH12",
                            rtoRegistrationCity = "Pune",
                            pucExpiryDate = "15/11/2027"
                        ),
                        onEditVehicleProfileClick = { editClicks++ },
                        onResetVehicleProfileClick = { resetClicks++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hyundai Creta SX (O)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_vehicle_edit_button").performClick()
        composeTestRule.onNodeWithTag("settings_vehicle_reset_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_vehicle_reset_confirm_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, editClicks)
        assertEquals(1, resetClicks)
    }
}
