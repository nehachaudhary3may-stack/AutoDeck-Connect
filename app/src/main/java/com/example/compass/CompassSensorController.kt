package com.example.compass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Real Android hardware compass sensor controller supporting Android 9+ (API 24+).
 *
 * - Zero permissions required (uses standard Android [SensorManager] APIs only).
 * - Requires a real hardware magnetometer ([Sensor.TYPE_MAGNETIC_FIELD]); never fakes
 *   or substitutes GPS bearing when stationary.
 * - Prefers [Sensor.TYPE_ROTATION_VECTOR] when available alongside the magnetometer for
 *   fused gyro-stabilized heading, falling back cleanly to [Sensor.TYPE_ACCELEROMETER] +
 *   [Sensor.TYPE_MAGNETIC_FIELD] on head units without a gyroscope.
 * - Remaps axes for current screen rotation and upright dashboard mounting.
 * - Registers/unregisters strictly with Compass screen visibility to save battery/CPU.
 */
class CompassSensorController(
    context: Context,
    private val displayRotationProvider: () -> Int = { resolveFallbackDisplayRotation(context) }
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val magnetometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val rotationVectorSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val useRotationVector: Boolean =
        magnetometer != null && rotationVectorSensor != null
    private val useAccelMagFallback: Boolean =
        !useRotationVector && magnetometer != null && accelerometer != null

    val isCompassHardwareAvailable: Boolean = useRotationVector || useAccelMagFallback

    private val smoother = CircularHeadingSmoother()

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val uprightMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val filteredGravity = FloatArray(3)
    private val filteredMagnet = FloatArray(3)

    private var hasGravitySample = false
    private var hasMagnetSample = false
    private var isStarted = false
    private var latestMagnetAccuracy = CompassAccuracyLevel.HIGH
    private var latestMagneticInterference = false

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<CompassUiState> = _state.asStateFlow()

    private fun buildInitialState(): CompassUiState {
        if (!isCompassHardwareAvailable) {
            return CompassUiState(
                availability = CompassAvailability.UNAVAILABLE,
                hasReading = false,
                sensorSourceLabel = ""
            )
        }
        val sourceLabel = if (useRotationVector) {
            "Rotation Vector + Magnetometer"
        } else {
            "Magnetometer + Accelerometer"
        }
        return CompassUiState(
            availability = CompassAvailability.AVAILABLE,
            hasReading = false,
            accuracy = CompassAccuracyLevel.HIGH,
            sensorSourceLabel = sourceLabel
        )
    }

    fun start() {
        if (isStarted) return
        val sm = sensorManager
        if (sm == null || !isCompassHardwareAvailable) {
            _state.value = CompassUiState(
                availability = CompassAvailability.UNAVAILABLE,
                hasReading = false
            )
            return
        }

        smoother.reset()
        hasGravitySample = false
        hasMagnetSample = false
        isStarted = true

        // SENSOR_DELAY_UI (~60ms) keeps updates responsive yet lightweight and battery-conscious.
        val registered = if (useRotationVector) {
            val rvOk = sm.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
            // Also listen to magnetometer at normal rate so accuracy & field interference stay accurate.
            magnetometer?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
            rvOk
        } else {
            val magOk = sm.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI)
            val accOk = sm.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            magOk && accOk
        }

        if (!registered) {
            stop()
            _state.value = CompassUiState(
                availability = CompassAvailability.UNAVAILABLE,
                hasReading = false
            )
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        runCatching { sensorManager?.unregisterListener(this) }
        smoother.reset()
        hasGravitySample = false
        hasMagnetSample = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!isStarted) return
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                publishHeadingFromRotationMatrix(rotationMatrix)
            }

            Sensor.TYPE_MAGNETIC_FIELD -> {
                val mx = event.values[0]
                val my = event.values[1]
                val mz = event.values[2]
                latestMagneticInterference = CompassMath.isMagneticFieldAnomalous(mx, my, mz)

                if (useAccelMagFallback) {
                    if (!hasMagnetSample) {
                        filteredMagnet[0] = mx
                        filteredMagnet[1] = my
                        filteredMagnet[2] = mz
                        hasMagnetSample = true
                    } else {
                        lowPassVec(event.values, filteredMagnet, ACCEL_MAG_ALPHA)
                    }
                    tryComputeAccelMagHeading()
                } else {
                    // Refresh interference flag even when Rotation Vector drives heading
                    val cur = _state.value
                    if (cur.hasMagneticInterference != latestMagneticInterference) {
                        _state.value = cur.copy(hasMagneticInterference = latestMagneticInterference)
                    }
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (!useAccelMagFallback) return
                if (!hasGravitySample) {
                    filteredGravity[0] = event.values[0]
                    filteredGravity[1] = event.values[1]
                    filteredGravity[2] = event.values[2]
                    hasGravitySample = true
                } else {
                    lowPassVec(event.values, filteredGravity, ACCEL_MAG_ALPHA)
                }
                tryComputeAccelMagHeading()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor == null) return
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD ||
            sensor.type == Sensor.TYPE_ROTATION_VECTOR
        ) {
            val mapped = CompassMath.mapSensorAccuracy(accuracy)
            if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD || !useRotationVector) {
                latestMagnetAccuracy = mapped
            } else if (mapped == CompassAccuracyLevel.UNRELIABLE ||
                mapped == CompassAccuracyLevel.LOW ||
                mapped == CompassAccuracyLevel.NO_CONTACT
            ) {
                latestMagnetAccuracy = mapped
            }
            val cur = _state.value
            if (cur.availability == CompassAvailability.AVAILABLE) {
                _state.value = cur.copy(accuracy = latestMagnetAccuracy)
            }
        }
    }

    private fun tryComputeAccelMagHeading() {
        if (!hasGravitySample || !hasMagnetSample) return
        val ok = SensorManager.getRotationMatrix(
            rotationMatrix,
            null,
            filteredGravity,
            filteredMagnet
        )
        if (ok) {
            publishHeadingFromRotationMatrix(rotationMatrix)
        }
    }

    private fun publishHeadingFromRotationMatrix(rawMatrix: FloatArray) {
        val rotation = runCatching { displayRotationProvider() }.getOrDefault(Surface.ROTATION_0)
        val (axisX, axisY) = CompassMath.remapAxesForDisplayRotation(rotation)

        val activeMatrix = if (SensorManager.remapCoordinateSystem(rawMatrix, axisX, axisY, remappedMatrix)) {
            remappedMatrix
        } else {
            rawMatrix
        }

        // If the head unit or phone is mounted nearly upright (like a car dashboard screen),
        // remap Z onto Y to prevent azimuth instability near vertical pitch.
        val finalMatrix = if (abs(activeMatrix[8]) < UPRIGHT_Z_THRESHOLD) {
            if (SensorManager.remapCoordinateSystem(
                    activeMatrix,
                    SensorManager.AXIS_X,
                    SensorManager.AXIS_Z,
                    uprightMatrix
                )
            ) {
                uprightMatrix
            } else {
                activeMatrix
            }
        } else {
            activeMatrix
        }

        SensorManager.getOrientation(finalMatrix, orientationAngles)
        val rawAzimuthDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        val smoothedHeading = smoother.update(rawAzimuthDeg)
        val displayDeg = CompassMath.toDisplayDegrees(smoothedHeading)
        val (fullName, shortCode) = CompassMath.directionForDegrees(displayDeg)

        val current = _state.value
        _state.value = current.copy(
            availability = CompassAvailability.AVAILABLE,
            hasReading = true,
            headingDegrees = smoothedHeading,
            displayDegrees = displayDeg,
            directionFullName = fullName,
            directionShortCode = shortCode,
            accuracy = latestMagnetAccuracy,
            hasMagneticInterference = latestMagneticInterference
        )
    }

    private fun lowPassVec(input: FloatArray, output: FloatArray, alpha: Float) {
        for (i in 0..2) {
            output[i] = output[i] + alpha * (input[i] - output[i])
        }
    }

    companion object {
        private const val ACCEL_MAG_ALPHA = 0.20f
        // cos(~60°) ≈ 0.5; below ~0.42 the device is held/mounted upright (dash screen)
        private const val UPRIGHT_Z_THRESHOLD = 0.42f

        private fun resolveFallbackDisplayRotation(context: Context): Int {
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.rotation ?: Surface.ROTATION_0
                } else {
                    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    @Suppress("DEPRECATION")
                    wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }
            }.getOrDefault(Surface.ROTATION_0)
        }
    }
}
