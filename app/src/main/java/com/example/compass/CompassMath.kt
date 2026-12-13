package com.example.compass

import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class CompassAvailability {
    CHECKING,
    AVAILABLE,
    UNAVAILABLE
}

enum class CompassAccuracyLevel {
    NO_CONTACT,
    UNRELIABLE,
    LOW,
    MEDIUM,
    HIGH
}

/**
 * Immutable UI state for AutoDeck's Live Digital Compass.
 *
 * Notice [hasReading] stays false until a real hardware sensor event arrives;
 * AutoDeck never fabricates or hardcodes a compass heading.
 */
data class CompassUiState(
    val availability: CompassAvailability = CompassAvailability.CHECKING,
    val hasReading: Boolean = false,
    val headingDegrees: Float = 0f,
    val displayDegrees: Int = 0,
    val directionFullName: String = "",
    val directionShortCode: String = "",
    val accuracy: CompassAccuracyLevel = CompassAccuracyLevel.HIGH,
    val hasMagneticInterference: Boolean = false,
    val sensorSourceLabel: String = ""
) {
    val needsCalibrationWarning: Boolean
        get() = availability == CompassAvailability.AVAILABLE && (
            accuracy == CompassAccuracyLevel.UNRELIABLE ||
                accuracy == CompassAccuracyLevel.NO_CONTACT ||
                accuracy == CompassAccuracyLevel.LOW ||
                hasMagneticInterference
            )
}

/**
 * Pure Kotlin compass geometry, direction mapping, circular smoothing, and rotation remapping
 * helpers — 100% deterministic and JVM unit-testable.
 */
object CompassMath {

    /**
     * Normalizes any angle in degrees into [0f, 360f).
     */
    fun normalizeAzimuthDegrees(rawDegrees: Float): Float {
        if (!rawDegrees.isFinite()) return 0f
        val mod = rawDegrees % 360f
        val positive = if (mod < 0f) mod + 360f else mod
        return if (positive >= 360f) 0f else positive
    }

    /**
     * Converts a continuous heading in degrees into an integer 0..359 display readout,
     * wrapping 359.6° cleanly to 0° instead of displaying 360°.
     */
    fun toDisplayDegrees(normalizedDegrees: Float): Int {
        val norm = normalizeAzimuthDegrees(normalizedDegrees)
        val rounded = norm.roundToInt()
        return if (rounded >= 360) 0 else rounded
    }

    /**
     * Shortest signed angular delta from [fromDegrees] to [toDegrees] in [-180f, +180f].
     */
    fun shortestAngularDelta(fromDegrees: Float, toDegrees: Float): Float {
        val diff = ((toDegrees - fromDegrees + 540f) % 360f) - 180f
        return if (diff < -180f) diff + 360f else diff
    }

    /**
     * Maps integer degrees (0..359) to exact 8-point cardinal/intercardinal labels
     * so degree readout and direction text always agree.
     */
    fun directionForDegrees(degrees: Int): Pair<String, String> {
        val d = ((degrees % 360) + 360) % 360
        return when (d) {
            in 0..22, in 338..359 -> "North" to "N"
            in 23..67 -> "North-East" to "NE"
            in 68..112 -> "East" to "E"
            in 113..157 -> "South-East" to "SE"
            in 158..202 -> "South" to "S"
            in 203..247 -> "South-West" to "SW"
            in 248..292 -> "West" to "W"
            else -> "North-West" to "NW"
        }
    }

    /**
     * Maps Android [Surface] screen rotation constants to [SensorManager.remapCoordinateSystem]
     * axes so compass heading stays accurate in landscape, reverse-landscape, and portrait.
     */
    fun remapAxesForDisplayRotation(displayRotation: Int): Pair<Int, Int> {
        return when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
    }

    /**
     * Maps Android [SensorManager] accuracy constants into [CompassAccuracyLevel].
     */
    fun mapSensorAccuracy(sensorAccuracy: Int): CompassAccuracyLevel {
        return when (sensorAccuracy) {
            SensorManager.SENSOR_STATUS_NO_CONTACT -> CompassAccuracyLevel.NO_CONTACT
            SensorManager.SENSOR_STATUS_UNRELIABLE -> CompassAccuracyLevel.UNRELIABLE
            SensorManager.SENSOR_STATUS_ACCURACY_LOW -> CompassAccuracyLevel.LOW
            SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> CompassAccuracyLevel.MEDIUM
            SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> CompassAccuracyLevel.HIGH
            else -> CompassAccuracyLevel.UNRELIABLE
        }
    }

    /**
     * Checks raw geomagnetic field strength (µT) for abnormal cabin/speaker interference.
     * Earth's natural magnetic field ranges roughly 25–65 µT; values outside [15, 110] µT
     * indicate strong local magnetic distortion.
     */
    fun isMagneticFieldAnomalous(mx: Float, my: Float, mz: Float): Boolean {
        val magnitude = sqrt((mx * mx) + (my * my) + (mz * mz))
        if (!magnitude.isFinite()) return true
        return magnitude < 15f || magnitude > 110f
    }
}

/**
 * Circular exponential low-pass filter that smooths heading updates across the 359°/0° boundary
 * without wrap-around glitches or needle jitter.
 */
class CircularHeadingSmoother(
    private val alpha: Float = DEFAULT_ALPHA,
    private val deadbandDegrees: Float = DEFAULT_DEADBAND_DEGREES
) {
    private var currentHeading: Float? = null

    fun update(rawTargetDegrees: Float): Float {
        val target = CompassMath.normalizeAzimuthDegrees(rawTargetDegrees)
        val prev = currentHeading
        if (prev == null) {
            currentHeading = target
            return target
        }

        val delta = CompassMath.shortestAngularDelta(prev, target)
        if (abs(delta) < deadbandDegrees) {
            return prev
        }

        val next = CompassMath.normalizeAzimuthDegrees(prev + (delta * alpha))
        currentHeading = next
        return next
    }

    fun reset() {
        currentHeading = null
    }

    companion object {
        const val DEFAULT_ALPHA = 0.18f
        const val DEFAULT_DEADBAND_DEGREES = 0.30f
    }
}
