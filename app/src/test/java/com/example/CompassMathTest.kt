package com.example

import android.hardware.SensorManager
import android.view.Surface
import com.example.compass.CircularHeadingSmoother
import com.example.compass.CompassAccuracyLevel
import com.example.compass.CompassAvailability
import com.example.compass.CompassMath
import com.example.compass.CompassUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassMathTest {

    @Test
    fun normalizeAzimuthDegrees_wrapsNegativesAndMultiplesAndNonFinite() {
        assertEquals(0f, CompassMath.normalizeAzimuthDegrees(0f), 0.001f)
        assertEquals(0f, CompassMath.normalizeAzimuthDegrees(360f), 0.001f)
        assertEquals(350f, CompassMath.normalizeAzimuthDegrees(-10f), 0.001f)
        assertEquals(180f, CompassMath.normalizeAzimuthDegrees(-180f), 0.001f)
        assertEquals(90f, CompassMath.normalizeAzimuthDegrees(450f), 0.001f)
        assertEquals(0f, CompassMath.normalizeAzimuthDegrees(Float.NaN), 0.001f)
        assertEquals(0f, CompassMath.normalizeAzimuthDegrees(Float.POSITIVE_INFINITY), 0.001f)
    }

    @Test
    fun toDisplayDegrees_staysWithin0To359AndWraps359Point7ToZero() {
        assertEquals(0, CompassMath.toDisplayDegrees(0f))
        assertEquals(0, CompassMath.toDisplayDegrees(359.7f))
        assertEquals(359, CompassMath.toDisplayDegrees(359.2f))
        assertEquals(90, CompassMath.toDisplayDegrees(90.4f))
        assertEquals(180, CompassMath.toDisplayDegrees(179.6f))
    }

    @Test
    fun directionForDegrees_mapsAllEightSectorsAndExactBoundaries() {
        assertEquals("North" to "N", CompassMath.directionForDegrees(0))
        assertEquals("North" to "N", CompassMath.directionForDegrees(22))
        assertEquals("North-East" to "NE", CompassMath.directionForDegrees(23))
        assertEquals("North-East" to "NE", CompassMath.directionForDegrees(45))
        assertEquals("North-East" to "NE", CompassMath.directionForDegrees(67))
        assertEquals("East" to "E", CompassMath.directionForDegrees(68))
        assertEquals("East" to "E", CompassMath.directionForDegrees(90))
        assertEquals("East" to "E", CompassMath.directionForDegrees(112))
        assertEquals("South-East" to "SE", CompassMath.directionForDegrees(113))
        assertEquals("South-East" to "SE", CompassMath.directionForDegrees(135))
        assertEquals("South-East" to "SE", CompassMath.directionForDegrees(157))
        assertEquals("South" to "S", CompassMath.directionForDegrees(158))
        assertEquals("South" to "S", CompassMath.directionForDegrees(180))
        assertEquals("South" to "S", CompassMath.directionForDegrees(202))
        assertEquals("South-West" to "SW", CompassMath.directionForDegrees(203))
        assertEquals("South-West" to "SW", CompassMath.directionForDegrees(225))
        assertEquals("South-West" to "SW", CompassMath.directionForDegrees(247))
        assertEquals("West" to "W", CompassMath.directionForDegrees(248))
        assertEquals("West" to "W", CompassMath.directionForDegrees(270))
        assertEquals("West" to "W", CompassMath.directionForDegrees(292))
        assertEquals("North-West" to "NW", CompassMath.directionForDegrees(293))
        assertEquals("North-West" to "NW", CompassMath.directionForDegrees(315))
        assertEquals("North-West" to "NW", CompassMath.directionForDegrees(337))
        assertEquals("North" to "N", CompassMath.directionForDegrees(338))
        assertEquals("North" to "N", CompassMath.directionForDegrees(359))
    }

    @Test
    fun circularHeadingSmoother_wrapsShortestPathAcrossNorthWithoutBackspin() {
        val smoother = CircularHeadingSmoother(alpha = 0.25f, deadbandDegrees = 0.2f)
        assertEquals(355f, smoother.update(355f), 0.001f)

        // Shortest delta from 355 to 5 is +10°, so 25% step lands at 357.5° (moving forward toward 0°)
        val step1 = smoother.update(5f)
        assertEquals(357.5f, step1, 0.01f)

        // Reverse crossing from 5° to 355° should move backward through 0°
        smoother.reset()
        assertEquals(5f, smoother.update(5f), 0.001f)
        val backStep = smoother.update(355f)
        assertEquals(2.5f, backStep, 0.01f)
    }

    @Test
    fun circularHeadingSmoother_suppressesMicroJitterWithinDeadband() {
        val smoother = CircularHeadingSmoother(alpha = 0.20f, deadbandDegrees = 0.5f)
        assertEquals(120f, smoother.update(120f), 0.001f)
        assertEquals(120f, smoother.update(120.3f), 0.001f)
        assertEquals(120f, smoother.update(119.7f), 0.001f)
    }

    @Test
    fun remapAxesForDisplayRotation_handlesAllFourOrientations() {
        assertEquals(
            SensorManager.AXIS_X to SensorManager.AXIS_Y,
            CompassMath.remapAxesForDisplayRotation(Surface.ROTATION_0)
        )
        assertEquals(
            SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X,
            CompassMath.remapAxesForDisplayRotation(Surface.ROTATION_90)
        )
        assertEquals(
            SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y,
            CompassMath.remapAxesForDisplayRotation(Surface.ROTATION_180)
        )
        assertEquals(
            SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X,
            CompassMath.remapAxesForDisplayRotation(Surface.ROTATION_270)
        )
    }

    @Test
    fun magneticFieldAnomaly_detectsNormalEarthFieldVsInterference() {
        // Typical geomagnetic field magnitude ~45 µT
        assertFalse(CompassMath.isMagneticFieldAnomalous(20f, 30f, 27f))
        // Too weak (<15 µT)
        assertTrue(CompassMath.isMagneticFieldAnomalous(3f, 4f, 0f))
        // Strong speaker/dashboard magnetic distortion (>110 µT)
        assertTrue(CompassMath.isMagneticFieldAnomalous(90f, 80f, 60f))
    }

    @Test
    fun compassUiState_honestlyRepresentsUnavailableAndCalibrationWarningStates() {
        val unavailable = CompassUiState(availability = CompassAvailability.UNAVAILABLE)
        assertFalse(unavailable.hasReading)
        assertFalse(unavailable.needsCalibrationWarning)

        val highAccuracy = CompassUiState(
            availability = CompassAvailability.AVAILABLE,
            hasReading = true,
            accuracy = CompassAccuracyLevel.HIGH,
            hasMagneticInterference = false
        )
        assertFalse(highAccuracy.needsCalibrationWarning)

        val lowAccuracy = highAccuracy.copy(accuracy = CompassAccuracyLevel.LOW)
        assertTrue(lowAccuracy.needsCalibrationWarning)

        val unreliable = highAccuracy.copy(accuracy = CompassAccuracyLevel.UNRELIABLE)
        assertTrue(unreliable.needsCalibrationWarning)

        val interference = highAccuracy.copy(hasMagneticInterference = true)
        assertTrue(interference.needsCalibrationWarning)
    }
}
