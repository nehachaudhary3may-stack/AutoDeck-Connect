package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivityActionResult
import com.example.data.VehicleProfile
import com.example.emergency.EmergencyCallCapability
import com.example.emergency.EmergencyCallHelper
import com.example.emergency.EmergencyCallOutcome
import com.example.emergency.EmergencyConfig
import com.example.emergency.EmergencyContact
import com.example.emergency.EmergencyLocationHelper
import com.example.emergency.EmergencyLocationSnapshot
import com.example.emergency.EmergencyLocationStatus
import com.example.emergency.EmergencyRegion
import com.example.emergency.EmergencyShareOutcome
import com.example.emergency.EmergencySimState
import com.example.emergency.EmergencyStorageCodec
import com.example.media.MediaUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.components.LocalAutoDeckSosTrigger
import com.example.ui.components.OemTopStatusBar
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.emergency.EmergencyInfoScreen
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class EmergencySosDashboardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleStatus = SystemStatusState(
        formattedTime = "10:42",
        formattedDate = "Wed, 30/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val sampleMedia = MediaUiState(
        trackTitle = "Highway Horizon",
        artistName = "AutoDeck Audio",
        isPlaying = false,
        isActiveSession = false,
        hasNotificationAccess = false
    )

    private val sampleVolume = VolumeUiState(
        currentIndex = 8,
        maxIndex = 15,
        volumePercent = 53,
        isMuted = false
    )

    private val sampleVehicle = VehicleProfile(
        manufacturer = "Hyundai",
        model = "Creta",
        variant = "SX",
        manufacturingYear = "2023",
        registrationNumber = "MH12CD5678",
        driverName = "Aarav Mehta"
    )

    @Test
    fun dashboardHeader_sosButtonVisibleAndUnclipped_darkAndLightThemes() {
        var sosClicks = 0
        val useLight = mutableStateOf(false)

        composeTestRule.setContent {
            AutoDeckTheme(
                themeId = if (useLight.value) AutoDeckThemeId.WHITE_MODE else AutoDeckThemeId.OBSIDIAN_COBALT
            ) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    DashboardScreen(
                        systemStatus = sampleStatus,
                        mediaState = sampleMedia,
                        volumeState = sampleVolume,
                        androidAutoSubLabel = null,
                        radioSubLabel = null,
                        phoneSubLabel = null,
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
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onRefreshVolume = {},
                        onDriveModeClick = {},
                        onWidgetsClick = {},
                        onOpenSearch = {},
                        onToggleDayNightTheme = {},
                        onEmergencySosClick = { sosClicks++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val darkSos = composeTestRule.onNodeWithTag("header_sos_button")
        darkSos.assertIsDisplayed()
        val darkBounds = darkSos.getBoundsInRoot()
        assertTrue("SOS clipped on right: $darkBounds", darkBounds.right <= 1280.dp + 0.5.dp)
        assertTrue("SOS not on right side: $darkBounds", darkBounds.left > 1000.dp)
        val menuBounds = composeTestRule.onNodeWithTag("header_menu_button").getBoundsInRoot()
        assertTrue("SOS overlaps menu icon: menu=$menuBounds sos=$darkBounds", darkBounds.left >= menuBounds.right)
        saveScreenshot("sos_dashboard_dark_1280x720.png")

        darkSos.performClick()
        assertEquals(1, sosClicks)

        // Switch to light theme
        useLight.value = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("header_sos_button").assertIsDisplayed().performClick()
        assertEquals(2, sosClicks)
        saveScreenshot("sos_dashboard_light_1280x720.png")
    }

    @Test
    fun dashboardToEmergencyCentre_openAndReturnToDashboard() {
        var showEmergency by mutableStateOf(false)
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                CompositionLocalProvider(
                    LocalAutoDeckSosTrigger provides { showEmergency = true }
                ) {
                    Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                        if (!showEmergency) {
                            DashboardScreen(
                                systemStatus = sampleStatus,
                                mediaState = sampleMedia,
                                volumeState = sampleVolume,
                                androidAutoSubLabel = null,
                                radioSubLabel = null,
                                phoneSubLabel = null,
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
                                onVolumePercentChange = {},
                                onToggleVolumeMute = {},
                                onRefreshVolume = {},
                                onEmergencySosClick = { showEmergency = true }
                            )
                        } else {
                            EmergencyInfoScreen(
                                config = EmergencyConfig(
                                    region = EmergencyRegion.INDIA,
                                    primaryEmergencyNumber = "112",
                                    primaryEmergencyLabel = "India Unified Emergency (112)",
                                    demoModeEnabled = true,
                                    bloodGroup = "O+",
                                    contacts = listOf(
                                        EmergencyContact(
                                            id = "c1",
                                            name = "Priya Mehta",
                                            relationship = "Spouse",
                                            phoneNumber = "+919820011223"
                                        )
                                    )
                                ),
                                vehicleProfile = sampleVehicle,
                                capability = EmergencyCallCapability(
                                    hasHfpConnection = false,
                                    connectedPhoneName = "",
                                    hasCallPhonePermission = false,
                                    hasTelephonyHardware = false,
                                    hasDialerHandler = true,
                                    simState = EmergencySimState.NO_CELLULAR,
                                    hasNetworkConnectivity = false,
                                    hasSmsHandler = false,
                                    hasLocationPermission = false
                                ),
                                onSaveConfig = {},
                                onSetDemoMode = {},
                                onSaveContact = {},
                                onDeleteContact = {},
                                onRequestPhonePermission = {},
                                onOpenConnectivity = {},
                                placeCallFn = { _, _ -> ConnectivityActionResult.Unavailable("No phone") },
                                onBack = { showEmergency = false },
                                onReturnToDashboard = { showEmergency = false }
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("header_sos_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("emergency_info_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_location_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_grant_permission_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_restrictions_card").performScrollTo().assertIsDisplayed()
        saveScreenshot("sos_emergency_centre_dark_1280x720.png")

        // Preview location share in Demo Mode -> must show unavailable warning honestly
        composeTestRule.onNodeWithTag("emergency_location_share_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("emergency_location_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_location_confirm_share_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("emergency_share_status_banner").assertIsDisplayed()

        // Return cleanly to dashboard
        composeTestRule.onNodeWithTag("emergency_return_dashboard_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("header_sos_button").assertIsDisplayed()
    }

    @Test
    fun emergencyCentre_lightTheme_rendersClearlyWithLiquidGlass() {
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.WHITE_MODE) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    EmergencyInfoScreen(
                        config = EmergencyConfig(
                            region = EmergencyRegion.US_CANADA,
                            primaryEmergencyNumber = "911",
                            primaryEmergencyLabel = "Emergency Services (911)",
                            demoModeEnabled = false
                        ),
                        vehicleProfile = sampleVehicle,
                        capability = EmergencyCallCapability(
                            hasHfpConnection = false,
                            connectedPhoneName = "",
                            hasCallPhonePermission = false,
                            hasTelephonyHardware = true,
                            hasDialerHandler = true,
                            simState = EmergencySimState.ABSENT,
                            hasNetworkConnectivity = false,
                            hasSmsHandler = true,
                            hasLocationPermission = true
                        ),
                        locationSnapshot = EmergencyLocationSnapshot(
                            status = EmergencyLocationStatus.FRESH,
                            latitude = 19.0760,
                            longitude = 72.8777,
                            accuracyMeters = 8f,
                            provider = "GPS",
                            fixTimestampMs = System.currentTimeMillis() - 10_000L,
                            isOnline = false,
                            statusDetail = "Current fix via GPS (±8 m)"
                        ),
                        onSaveConfig = {},
                        onSetDemoMode = {},
                        onSaveContact = {},
                        onDeleteContact = {},
                        onRequestPhonePermission = {},
                        onOpenConnectivity = {},
                        placeCallFn = { _, _ -> ConnectivityActionResult.SystemHandoff("Dialer") },
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Current Fix").assertIsDisplayed()
        composeTestRule.onNodeWithTag("emergency_location_connectivity_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("No SIM Detected").performScrollTo().assertIsDisplayed()
        saveScreenshot("sos_emergency_centre_light_1280x720.png")
    }

    @Test
    fun topStatusBar_showsPermanentSosShortcutWhenProvided() {
        var clicks = 0
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                CompositionLocalProvider(
                    LocalAutoDeckSosTrigger provides { clicks++ }
                ) {
                    OemTopStatusBar(
                        systemStatus = sampleStatus,
                        onHomeClick = {},
                        onLauncherSettingsClick = {},
                        onBluetoothClick = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("top_bar_sos_button").assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun locationClassifier_marksStaleFixesAndNeverReportsThemAsCurrent() {
        val now = 1_700_000_000_000L
        val fresh = EmergencyLocationHelper.classifyLocation(
            latitude = 28.6139,
            longitude = 77.2090,
            accuracyMeters = 12f,
            provider = "gps",
            fixTimestampMs = now - 60_000L,
            nowEpochMs = now,
            isOnline = true
        )
        assertTrue(fresh.hasFreshCoordinates)
        assertEquals(EmergencyLocationStatus.FRESH, fresh.status)

        val stale = EmergencyLocationHelper.classifyLocation(
            latitude = 28.6139,
            longitude = 77.2090,
            accuracyMeters = 12f,
            provider = "gps",
            fixTimestampMs = now - (10L * 60_000L),
            nowEpochMs = now,
            isOnline = false
        )
        assertFalse(stale.hasFreshCoordinates)
        assertEquals(EmergencyLocationStatus.STALE, stale.status)

        val freshMsg = EmergencyLocationHelper.formatShareMessage(fresh, sampleVehicle, EmergencyConfig())
        assertTrue(freshMsg.contains("28.613900, 77.209000"))
        assertTrue(freshMsg.contains("MH12CD5678"))

        val staleMsg = EmergencyLocationHelper.formatShareMessage(stale, sampleVehicle, EmergencyConfig())
        assertFalse("Stale coords must not be formatted as current: $staleMsg", staleMsg.contains("28.613900"))
        assertTrue(staleMsg.contains("UNAVAILABLE"))
        assertTrue(staleMsg.contains("offline"))
    }

    @Test
    fun regionCodecAndMissingSimOutcome_roundTripAndStayHonest() {
        val cfg = EmergencyConfig(
            region = EmergencyRegion.UK,
            primaryEmergencyNumber = "999",
            primaryEmergencyLabel = "UK Emergency Services (999)"
        )
        val decoded = EmergencyStorageCodec.decode(EmergencyStorageCodec.encode(cfg))
        assertEquals(EmergencyRegion.UK, decoded.region)
        assertEquals("999", decoded.primaryEmergencyNumber)

        val handoff = EmergencyCallHelper.mapActionResult(
            result = ConnectivityActionResult.SystemHandoff("Dialer"),
            cleanedNumber = "999",
            isEmergencySos = true,
            simState = EmergencySimState.ABSENT
        )
        assertTrue(handoff is EmergencyCallOutcome.DialerHandoff)
        val msg = (handoff as EmergencyCallOutcome.DialerHandoff).message
        assertTrue(msg.contains("No call was placed automatically"))
        assertTrue(msg.contains("No SIM card detected"))

        val siren = AutoDeckKiaNavGlyphs.emergencySiren(filled = true)
        assertEquals(24f, siren.viewportWidth, 0.01f)
    }

    @Test
    @Config(sdk = [29], qualifiers = "w1024dp-h600dp-land")
    fun api29Compatibility_capabilityAndLocationInspectSafelyWithoutCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cap = EmergencyCallHelper.inspectCapability(context, BluetoothConnectivityState())
        val loc = EmergencyLocationHelper.inspectCurrentSnapshot(context)
        assertFalse(cap.hasCallPhonePermission)
        assertEquals(EmergencyLocationStatus.PERMISSION_REQUIRED, loc.status)
    }

    private fun saveScreenshot(filename: String) {
        runCatching {
            val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
            val dir = File("build/test-screenshots").apply { mkdirs() }
            val out = File(dir, filename)
            FileOutputStream(out).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
        }
    }
}
