package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.connectivity.ConnectivityActionResult
import com.example.data.VehicleProfile
import com.example.emergency.EmergencyCallCapability
import com.example.emergency.EmergencyCallHelper
import com.example.emergency.EmergencyCallOutcome
import com.example.emergency.EmergencyConfig
import com.example.emergency.EmergencyContact
import com.example.emergency.EmergencyRepository
import com.example.emergency.EmergencySanitizer
import com.example.emergency.EmergencyStorageCodec
import com.example.emergency.IndiaEmergencyNumbers
import com.example.ui.emergency.EmergencyInfoScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class EmergencyInfoTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun sanitizerAndCodec_defaultToIndia112AndRecoverFromCorruptJson() {
        assertEquals("+919876543210", EmergencySanitizer.sanitizePhoneNumber("+91 98765-43210"))
        assertFalse(EmergencySanitizer.isValidPhoneNumber("12"))
        assertTrue(EmergencySanitizer.isValidPhoneNumber("112"))
        assertTrue(EmergencySanitizer.isKnownEmergencyNumber("112"))
        assertEquals(3, EmergencySanitizer.normalizeCountdown(1))
        assertEquals(5, EmergencySanitizer.normalizeCountdown(6))
        assertEquals(10, EmergencySanitizer.normalizeCountdown(15))

        val corruptDecoded = EmergencyStorageCodec.decode("{broken json")
        assertEquals(IndiaEmergencyNumbers.DEFAULT_PRIMARY_NUMBER, corruptDecoded.primaryEmergencyNumber)
        assertTrue(corruptDecoded.contacts.isEmpty())

        val config = EmergencyConfig(
            primaryEmergencyNumber = "108",
            primaryEmergencyLabel = "Ambulance (108)",
            countdownSeconds = 10,
            demoModeEnabled = true,
            bloodGroup = "O+",
            medicalNotes = "No known allergies",
            insuranceHelpline = "1800-103-0033",
            roadsideAssistanceNumber = "1800-11-4645",
            contacts = listOf(
                EmergencyContact(id = "c1", name = "Anita Sharma", relationship = "Family", phoneNumber = "+91 98111 22233")
            )
        )
        val roundTripped = EmergencyStorageCodec.decode(EmergencyStorageCodec.encode(config))
        assertEquals("108", roundTripped.primaryEmergencyNumber)
        assertEquals(10, roundTripped.countdownSeconds)
        assertTrue(roundTripped.demoModeEnabled)
        assertEquals("O+", roundTripped.bloodGroup)
        assertEquals("18001030033", roundTripped.insuranceHelpline)
        assertEquals("1800114645", roundTripped.roadsideAssistanceNumber)
        assertEquals(1, roundTripped.contacts.size)
        assertEquals("+919811122233", roundTripped.contacts.first().phoneNumber)
    }

    @Test
    fun repository_persistsChangesAcrossReload() = runTest {
        val dir = Files.createTempDirectory("emergency_repo_test").toFile()
        try {
            val file = File(dir, "emergency_info.json")
            val repo = EmergencyRepository(file)
            assertEquals("112", repo.load().primaryEmergencyNumber)

            repo.setDemoMode(true)
            repo.saveContact(
                EmergencyContact(id = "fam_1", name = "Rajesh", relationship = "Brother", phoneNumber = "9876543210")
            )

            val reloaded = EmergencyRepository(file).load()
            assertTrue(reloaded.demoModeEnabled)
            assertEquals(1, reloaded.contacts.size)
            assertEquals("Rajesh", reloaded.contacts.first().name)

            repo.deleteContact("fam_1")
            assertTrue(EmergencyRepository(file).load().contacts.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun dispatchConfirmedCall_neverPlacesRealCallInDemoModeOrWhenUnavailable() {
        var callInvocations = 0
        val readyCapability = EmergencyCallCapability(
            hasHfpConnection = true,
            connectedPhoneName = "Pixel 9",
            hasCallPhonePermission = true,
            hasTelephonyHardware = true,
            hasDialerHandler = true
        )
        val offlineCapability = EmergencyCallCapability(
            hasHfpConnection = false,
            connectedPhoneName = "",
            hasCallPhonePermission = false,
            hasTelephonyHardware = false,
            hasDialerHandler = false
        )

        // Demo Mode MUST never invoke placeCallFn
        val demoResult = EmergencyCallHelper.dispatchConfirmedCall(
            rawNumber = "112",
            displayLabel = "India Unified Emergency (112)",
            demoMode = true,
            isEmergencySos = true,
            capability = readyCapability,
            placeCallFn = { _, _ ->
                callInvocations++
                ConnectivityActionResult.Success("SHOULD NOT HAPPEN")
            }
        )
        assertTrue(demoResult is EmergencyCallOutcome.DemoSimulated)
        assertEquals(0, callInvocations)

        // Unavailable head unit MUST report honestly without calling placeCallFn
        val unavailableResult = EmergencyCallHelper.dispatchConfirmedCall(
            rawNumber = "112",
            displayLabel = "India Unified Emergency (112)",
            demoMode = false,
            isEmergencySos = true,
            capability = offlineCapability,
            placeCallFn = { _, _ ->
                callInvocations++
                ConnectivityActionResult.Success("SHOULD NOT HAPPEN")
            }
        )
        assertTrue(unavailableResult is EmergencyCallOutcome.Unavailable)
        assertEquals(0, callInvocations)

        // System dialer handoff MUST NOT claim a call was placed
        val handoffResult = EmergencyCallHelper.dispatchConfirmedCall(
            rawNumber = "112",
            displayLabel = "India Unified Emergency (112)",
            demoMode = false,
            isEmergencySos = true,
            capability = readyCapability,
            placeCallFn = { _, _ ->
                callInvocations++
                ConnectivityActionResult.SystemHandoff("Opened dialer")
            }
        )
        assertTrue(handoffResult is EmergencyCallOutcome.DialerHandoff)
        assertTrue((handoffResult as EmergencyCallOutcome.DialerHandoff).message.contains("No call was placed"))
        assertEquals(1, callInvocations)
    }

    @Test
    fun emergencyInfoScreen_supportsCountdownCancelDemoSimulationAndContactEditor() {
        val configState = mutableStateOf(EmergencyConfig(demoModeEnabled = true, countdownSeconds = 5))
        var realCallCalls = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    EmergencyInfoScreen(
                        config = configState.value,
                        vehicleProfile = VehicleProfile(
                            manufacturer = "Hyundai",
                            model = "Creta",
                            variant = "E",
                            manufacturingYear = "2020",
                            registrationNumber = "MH12AB1234"
                        ),
                        capability = EmergencyCallCapability(
                            hasHfpConnection = false,
                            connectedPhoneName = "",
                            hasCallPhonePermission = false,
                            hasTelephonyHardware = false,
                            hasDialerHandler = true
                        ),
                        onSaveConfig = { configState.value = it },
                        onSetDemoMode = { configState.value = configState.value.copy(demoModeEnabled = it) },
                        onSaveContact = { rec ->
                            configState.value = configState.value.copy(
                                contacts = configState.value.contacts.filterNot { it.id == rec.id } + rec
                            )
                        },
                        onDeleteContact = { id ->
                            configState.value = configState.value.copy(
                                contacts = configState.value.contacts.filterNot { it.id == id }
                            )
                        },
                        onRequestPhonePermission = {},
                        onOpenConnectivity = {},
                        placeCallFn = { _, _ ->
                            realCallCalls++
                            ConnectivityActionResult.Success("Mocked")
                        },
                        onBack = {}
                    )
                }
            }
        }

        // Verify Demo Mode badge, default 112 suggestion, and contact shortcut distinction
        composeTestRule.onNodeWithTag("emergency_demo_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_sos_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contact Shortcut • Normal Call").assertIsDisplayed()

        // Press SOS -> countdown appears -> Cancel aborts safely
        composeTestRule.onNodeWithTag("emergency_sos_button").performClick()
        composeTestRule.onNodeWithTag("emergency_countdown_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_cancel_sos_button").performClick()
        assertEquals(0, realCallCalls)

        // Press SOS -> Simulate Now in Demo Mode -> status banner shows without calling placeCallFn
        composeTestRule.onNodeWithTag("emergency_sos_button").performClick()
        composeTestRule.onNodeWithTag("emergency_confirm_now_button").performClick()
        composeTestRule.onNodeWithTag("emergency_status_banner").assertIsDisplayed()
        assertEquals(0, realCallCalls)

        // Edit emergency primary number and blood group
        composeTestRule.onNodeWithTag("emergency_edit_info_button").performClick()
        composeTestRule.onNodeWithTag("emergency_primary_number_input").performTextClearance()
        composeTestRule.onNodeWithTag("emergency_primary_number_input").performTextInput("108")
        composeTestRule.onNodeWithTag("emergency_blood_group_input").performTextInput("B+")
        composeTestRule.onNodeWithTag("emergency_info_save_button").performClick()
        assertEquals("108", configState.value.primaryEmergencyNumber)
        assertEquals("B+", configState.value.bloodGroup)

        // Add additional emergency contact and verify normal call confirmation dialog
        composeTestRule.onNodeWithTag("emergency_add_contact_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("emergency_contact_name_input").performTextInput("Suresh Kumar")
        composeTestRule.onNodeWithTag("emergency_contact_phone_input").performTextInput("9822011223")
        composeTestRule.onNodeWithTag("emergency_contact_save_button").performClick()
        assertEquals(1, configState.value.contacts.size)

        val contactId = configState.value.contacts.first().id
        composeTestRule.onNodeWithTag("emergency_contact_call_$contactId").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("emergency_contact_call_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_contact_call_confirm_button").performClick()
        assertEquals(0, realCallCalls) // Still Demo Mode -> ZERO real calls!
    }
}
