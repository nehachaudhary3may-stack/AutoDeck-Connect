package com.example

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmbientThemeStudioCodec
import com.example.ui.theme.AmbientThemeStudioConfig
import com.example.ui.theme.AutoDayNightConfig
import com.example.ui.theme.AutoDayNightEngine
import com.example.ui.theme.AutoDayNightMode
import com.example.ui.theme.AutoDayNightSettingsDialog
import com.example.ui.theme.AutoDayNightTarget
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.SolarScheduleCalculator
import com.example.ui.theme.VehicleNightFlagState
import com.example.ui.theme.VehicleNightModeMonitor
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
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDayNightModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun solarScheduleCalculatorComputesPlausibleTimesForNewDelhi() {
        val zone = ZoneId.of("Asia/Kolkata")
        val times = SolarScheduleCalculator.calculate(
            date = LocalDate.of(2026, 6, 21),
            latitudeDeg = 28.6139,
            longitudeDeg = 77.2090,
            zoneId = zone
        )
        assertNotNull(times)
        // New Delhi summer solstice sunrise ~05:24, sunset ~19:22
        assertTrue("Sunrise ${times!!.sunriseMinutes} should be between 05:00 and 06:00", times.sunriseMinutes in 300..360)
        assertTrue("Sunset ${times.sunsetMinutes} should be between 18:45 and 20:00", times.sunsetMinutes in 1125..1200)
    }

    @Test
    fun engineRespectsModesHeadlightPriorityAndFallbackSchedule() {
        val zone = ZoneId.of("Asia/Kolkata")
        val noonMs = ZonedDateTime.of(2026, 6, 21, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val midnightMs = ZonedDateTime.of(2026, 6, 21, 23, 30, 0, 0, zone).toInstant().toEpochMilli()

        // OFF always returns NO_CHANGE
        assertEquals(
            AutoDayNightTarget.NO_CHANGE,
            AutoDayNightEngine.resolveTarget(AutoDayNightConfig(mode = AutoDayNightMode.OFF), noonMs, zone, true).target
        )

        // Headlight Priority overrides daytime sun when headlights turn ON (e.g., tunnel/rain)
        val tunnelRes = AutoDayNightEngine.resolveTarget(
            config = AutoDayNightConfig(mode = AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY, lastKnownLatitude = 28.61, lastKnownLongitude = 77.20),
            nowEpochMs = noonMs,
            zoneId = zone,
            headlightOn = true
        )
        assertEquals(AutoDayNightTarget.NIGHT, tunnelRes.target)
        assertTrue(tunnelRes.isHeadlightSignalAvailable)

        // When headlight flag is unavailable, BOTH falls back to solar schedule
        val solarDayRes = AutoDayNightEngine.resolveTarget(
            config = AutoDayNightConfig(mode = AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY, lastKnownLatitude = 28.61, lastKnownLongitude = 77.20),
            nowEpochMs = noonMs,
            zoneId = zone,
            headlightOn = null
        )
        assertEquals(AutoDayNightTarget.DAY, solarDayRes.target)
        assertFalse(solarDayRes.usedFallbackSchedule)

        val solarNightRes = AutoDayNightEngine.resolveTarget(
            config = AutoDayNightConfig(mode = AutoDayNightMode.SUNRISE_SUNSET, lastKnownLatitude = 28.61, lastKnownLongitude = 77.20),
            nowEpochMs = midnightMs,
            zoneId = zone,
            headlightOn = null
        )
        assertEquals(AutoDayNightTarget.NIGHT, solarNightRes.target)

        // Without GPS or headlight flag, manual fallback schedule is used when enabled
        val fallbackRes = AutoDayNightEngine.resolveTarget(
            config = AutoDayNightConfig(
                mode = AutoDayNightMode.SUNRISE_SUNSET,
                manualFallbackEnabled = true,
                fallbackSunriseMinutes = 7 * 60,
                fallbackSunsetMinutes = 19 * 60
            ),
            nowEpochMs = noonMs,
            zoneId = zone,
            headlightOn = null
        )
        assertEquals(AutoDayNightTarget.DAY, fallbackRes.target)
        assertTrue(fallbackRes.usedFallbackSchedule)

        // Theme resolver enforces light theme for DAY and dark theme for NIGHT
        assertEquals(AutoDeckThemeId.WHITE_MODE, AutoDayNightEngine.resolveThemeForTarget(AutoDayNightTarget.DAY, AutoDeckThemeId.OBSIDIAN_COBALT, AutoDeckThemeId.GRAPHITE_BLACK))
        assertEquals(AutoDeckThemeId.OBSIDIAN_COBALT, AutoDayNightEngine.resolveThemeForTarget(AutoDayNightTarget.NIGHT, AutoDeckThemeId.WHITE_MODE, AutoDeckThemeId.WHITE_MODE))
    }

    @Test
    fun codecRoundTripsAndPreservesBackwardsCompatibility() {
        // Legacy JSON without autoDayNight field defaults to OFF cleanly
        val legacyDecoded = AmbientThemeStudioCodec.decode("""{"dayTheme":"white_mode","nightTheme":"obsidian_cobalt"}""")
        assertEquals(AutoDayNightMode.OFF, legacyDecoded.autoDayNightConfig.mode)

        val original = AmbientThemeStudioConfig(
            autoDayNightConfig = AutoDayNightConfig(
                mode = AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY,
                manualFallbackEnabled = true,
                fallbackSunriseMinutes = 360,
                fallbackSunsetMinutes = 1140,
                lastKnownLatitude = 28.6139,
                lastKnownLongitude = 77.2090,
                lastKnownLocationLabel = "28.61°, 77.21°"
            )
        )
        val roundTripped = AmbientThemeStudioCodec.decode(AmbientThemeStudioCodec.encode(original))
        assertEquals(AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY, roundTripped.autoDayNightConfig.mode)
        assertEquals(360, roundTripped.autoDayNightConfig.fallbackSunriseMinutes)
        assertEquals(1140, roundTripped.autoDayNightConfig.fallbackSunsetMinutes)
        assertEquals("28.61°, 77.21°", roundTripped.autoDayNightConfig.lastKnownLocationLabel)
    }

    @Test
    fun monitorExtractsBooleanFlagsFromHeadUnitBroadcasts() {
        assertEquals(true, VehicleNightModeMonitor.extractBooleanFlag(Intent("com.fyt.ill.change").putExtra("ill", 1)))
        assertEquals(false, VehicleNightModeMonitor.extractBooleanFlag(Intent("com.tw.ill.change").putExtra("state", 0)))
        assertEquals(true, VehicleNightModeMonitor.extractBooleanFlag(Intent("com.ts.ill.change").putExtra("headlight", true)))
        assertEquals(false, VehicleNightModeMonitor.extractBooleanFlag(Intent("com.microntek.ill.change").putExtra("night", "off")))
        assertNull(VehicleNightModeMonitor.extractBooleanFlag(Intent("com.unknown.action")))
    }

    @Test
    fun settingsDialogUpdatesModeFallbackAndLocationCallback() {
        var configState = androidx.compose.runtime.mutableStateOf(AutoDayNightConfig(mode = AutoDayNightMode.OFF))
        var locationRefreshed = false

        composeRule.setContent {
            val config = configState.value
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AutoDayNightSettingsDialog(
                        config = config,
                        resolution = AutoDayNightEngine.resolveTarget(config, 1_700_000_000_000L, ZoneId.of("UTC"), null),
                        headlightFlagState = VehicleNightFlagState(null, "No headlight flag exposed"),
                        dayThemeId = AutoDeckThemeId.WHITE_MODE,
                        nightThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                        onUpdateConfig = { configState.value = it },
                        onRefreshLocation = { locationRefreshed = true },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("auto_day_night_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("auto_day_night_mode_both").performScrollTo().performClick()
        assertEquals(AutoDayNightMode.BOTH_HEADLIGHT_PRIORITY, configState.value.mode)

        composeRule.onNodeWithTag("auto_day_night_refresh_location_button").performScrollTo().performClick()
        assertTrue(locationRefreshed)
    }

    @Test
    fun automaticAlwaysDayAlwaysNightAndSensorHysteresisWorkCorrectly() {
        val zone = ZoneId.of("Asia/Kolkata")
        val noonMs = ZonedDateTime.of(2026, 6, 21, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        // Always Day / Always Night overrides
        assertEquals(
            AutoDayNightTarget.DAY,
            AutoDayNightEngine.resolveTarget(AutoDayNightConfig(mode = AutoDayNightMode.ALWAYS_DAY), noonMs, zone, headlightOn = true).target
        )
        assertEquals(
            AutoDayNightTarget.NIGHT,
            AutoDayNightEngine.resolveTarget(AutoDayNightConfig(mode = AutoDayNightMode.ALWAYS_NIGHT), noonMs, zone, headlightOn = false).target
        )

        // Verified light sensor switches NIGHT below threshold and holds hysteresis band
        val autoCfg = AutoDayNightConfig(
            mode = AutoDayNightMode.AUTO_SMART,
            useLightSensor = true,
            lightSensorThresholdLux = 25f
        )
        val darkRes = AutoDayNightEngine.resolveTarget(
            autoCfg, noonMs, zone, headlightOn = null, ambientLux = 12f, hasLightSensor = true
        )
        assertEquals(AutoDayNightTarget.NIGHT, darkRes.target)
        assertTrue(darkRes.usedLightSensor)

        // In hysteresis band (30 lx between 25 and 40), keeps previous target NIGHT
        val holdRes = AutoDayNightEngine.resolveTarget(
            autoCfg, noonMs, zone, headlightOn = null, ambientLux = 30f, hasLightSensor = true, previousTarget = AutoDayNightTarget.NIGHT
        )
        assertEquals(AutoDayNightTarget.NIGHT, holdRes.target)

        // Above 40 lx switches back to DAY
        val brightRes = AutoDayNightEngine.resolveTarget(
            autoCfg, noonMs, zone, headlightOn = null, ambientLux = 65f, hasLightSensor = true, previousTarget = AutoDayNightTarget.NIGHT
        )
        assertEquals(AutoDayNightTarget.DAY, brightRes.target)

        // Missing light sensor ignores lux value and falls back cleanly to custom schedule
        val noSensorRes = AutoDayNightEngine.resolveTarget(
            autoCfg.copy(preferCustomSchedule = true, fallbackSunriseMinutes = 7 * 60, fallbackSunsetMinutes = 19 * 60),
            noonMs, zone, headlightOn = null, ambientLux = 1f, hasLightSensor = false
        )
        assertEquals(AutoDayNightTarget.DAY, noSensorRes.target)
        assertFalse(noSensorRes.usedLightSensor)
        assertTrue(noSensorRes.usedCustomSchedule)
    }

    @Test
    fun systemBrightnessTriggerAndNewCodecFieldsRoundTrip() {
        val zone = ZoneId.of("Asia/Kolkata")
        val noonMs = ZonedDateTime.of(2026, 6, 21, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        val cfg = AutoDayNightConfig(
            mode = AutoDayNightMode.AUTO_SMART,
            useLightSensor = false,
            useSystemBrightness = true,
            brightnessThresholdPercent = 30,
            preferCustomSchedule = true,
            smoothTransitionEnabled = true,
            transitionDurationMs = 700
        )

        val dimRes = AutoDayNightEngine.resolveTarget(
            cfg, noonMs, zone, headlightOn = null, systemBrightnessPercent = 20
        )
        assertEquals(AutoDayNightTarget.NIGHT, dimRes.target)
        assertTrue(dimRes.usedSystemBrightness)

        val brightRes = AutoDayNightEngine.resolveTarget(
            cfg, noonMs, zone, headlightOn = null, systemBrightnessPercent = 65, previousTarget = AutoDayNightTarget.NIGHT
        )
        assertEquals(AutoDayNightTarget.DAY, brightRes.target)

        val encoded = AmbientThemeStudioCodec.encode(AmbientThemeStudioConfig(autoDayNightConfig = cfg))
        val decoded = AmbientThemeStudioCodec.decode(encoded).autoDayNightConfig
        assertEquals(AutoDayNightMode.AUTO_SMART, decoded.mode)
        assertFalse(decoded.useLightSensor)
        assertTrue(decoded.useSystemBrightness)
        assertEquals(30, decoded.brightnessThresholdPercent)
        assertTrue(decoded.preferCustomSchedule)
        assertTrue(decoded.smoothTransitionEnabled)
        assertEquals(700, decoded.transitionDurationMs)
    }

    @Test
    fun dialogShowsAutomaticAlwaysDayAlwaysNightAndCustomControls() {
        val configState = androidx.compose.runtime.mutableStateOf(AutoDayNightConfig(mode = AutoDayNightMode.OFF))

        composeRule.setContent {
            val config = configState.value
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT, animateTransitions = false) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AutoDayNightSettingsDialog(
                        config = config,
                        resolution = AutoDayNightEngine.resolveTarget(
                            config, 1_700_000_000_000L, ZoneId.of("UTC"), null,
                            hasLightSensor = false, systemBrightnessPercent = 50
                        ),
                        headlightFlagState = VehicleNightFlagState(
                            isHeadlightOrNightOn = null,
                            signalSource = "No headlight flag",
                            hasLightSensor = false,
                            lightSensorStatus = "No ambient light sensor — using schedule",
                            systemBrightnessPercent = 50,
                            systemBrightnessStatus = "50% (Android system)"
                        ),
                        dayThemeId = AutoDeckThemeId.WHITE_MODE,
                        nightThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                        onUpdateConfig = { configState.value = it },
                        onRefreshLocation = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("auto_day_night_mode_auto_smart").performClick()
        assertEquals(AutoDayNightMode.AUTO_SMART, configState.value.mode)

        composeRule.onNodeWithTag("auto_day_night_mode_always_day").performClick()
        assertEquals(AutoDayNightMode.ALWAYS_DAY, configState.value.mode)

        composeRule.onNodeWithTag("auto_day_night_mode_always_night").performClick()
        assertEquals(AutoDayNightMode.ALWAYS_NIGHT, configState.value.mode)

        composeRule.onNodeWithTag("auto_day_night_smooth_transition_switch").performScrollTo().performClick()
        assertFalse(configState.value.smoothTransitionEnabled)
    }
}

