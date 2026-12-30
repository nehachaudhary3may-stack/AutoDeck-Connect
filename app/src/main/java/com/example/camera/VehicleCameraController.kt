package com.example.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import android.view.Surface
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AvailableCameraInfo(
    val cameraId: String,
    val lensFacing: Int,
    val label: String
)

data class VehicleCameraUiState(
    val hasCameraPermission: Boolean = false,
    val availableCameras: List<AvailableCameraInfo> = emptyList(),
    val selectedCameraId: String? = null,
    val isPreviewActive: Boolean = false,
    val isOpening: Boolean = false,
    val errorMessage: String? = null
) {
    val hasAnyCamera: Boolean get() = availableCameras.isNotEmpty()
    val selectedCamera: AvailableCameraInfo?
        get() = availableCameras.firstOrNull { it.cameraId == selectedCameraId } ?: availableCameras.firstOrNull()
}

/**
 * Real Android Camera2 / USB UVC preview controller for AutoDeck Drive Mode.
 * - Never simulates fake camera feeds; probes real CameraManager devices.
 * - Prefers external USB UVC / vehicle cameras (`LENS_FACING_EXTERNAL`), then Rear, then Front.
 * - Releases the CameraDevice and CaptureSession immediately on pause/exit so hardware
 *   reverse-gear triggers handled by the vehicle MCU are never blocked.
 */
class VehicleCameraController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(VehicleCameraUiState())
    val state: StateFlow<VehicleCameraUiState> = _state.asStateFlow()

    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewSurface: Surface? = null

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshCameras() {
        val permGranted = hasCameraPermission()
        val manager = cameraManager
        if (manager == null) {
            _state.value = _state.value.copy(
                hasCameraPermission = permGranted,
                availableCameras = emptyList(),
                selectedCameraId = null
            )
            return
        }

        val discovered = runCatching {
            val ids = manager.cameraIdList
            ids.map { id ->
                val chars = manager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                    ?: CameraCharacteristics.LENS_FACING_BACK
                val label = when (facing) {
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "USB / External Camera ($id)"
                    CameraCharacteristics.LENS_FACING_BACK -> "Rear / Vehicle Camera ($id)"
                    CameraCharacteristics.LENS_FACING_FRONT -> "Front Camera ($id)"
                    else -> "Camera $id"
                }
                AvailableCameraInfo(
                    cameraId = id,
                    lensFacing = facing,
                    label = label
                )
            }.sortedBy { info ->
                when (info.lensFacing) {
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> 0
                    CameraCharacteristics.LENS_FACING_BACK -> 1
                    CameraCharacteristics.LENS_FACING_FRONT -> 2
                    else -> 3
                }
            }
        }.getOrElse { emptyList() }

        val currentSelected = _state.value.selectedCameraId
        val nextSelected = if (currentSelected != null && discovered.any { it.cameraId == currentSelected }) {
            currentSelected
        } else {
            discovered.firstOrNull()?.cameraId
        }

        _state.value = _state.value.copy(
            hasCameraPermission = permGranted,
            availableCameras = discovered,
            selectedCameraId = nextSelected,
            errorMessage = if (discovered.isEmpty()) null else _state.value.errorMessage
        )
    }

    fun selectNextCamera(activeSurfaceTexture: SurfaceTexture? = null) {
        val cams = _state.value.availableCameras
        if (cams.size <= 1) return
        val curIdx = cams.indexOfFirst { it.cameraId == _state.value.selectedCameraId }
        val next = cams[(curIdx + 1) % cams.size]
        val wasActive = _state.value.isPreviewActive || _state.value.isOpening
        stopPreview()
        _state.value = _state.value.copy(selectedCameraId = next.cameraId, errorMessage = null)
        if (wasActive && activeSurfaceTexture != null) {
            startPreview(activeSurfaceTexture)
        }
    }

    @SuppressLint("MissingPermission")
    fun startPreview(surfaceTexture: SurfaceTexture) {
        refreshCameras()
        if (!hasCameraPermission()) {
            _state.value = _state.value.copy(
                hasCameraPermission = false,
                isPreviewActive = false,
                isOpening = false
            )
            return
        }
        val manager = cameraManager
        val cameraId = _state.value.selectedCameraId
        if (manager == null || cameraId == null) {
            _state.value = _state.value.copy(
                isPreviewActive = false,
                isOpening = false,
                errorMessage = "No Android Camera2 or USB UVC camera detected."
            )
            return
        }

        stopPreview()
        ensureBackgroundThread()
        _state.value = _state.value.copy(
            isOpening = true,
            isPreviewActive = false,
            errorMessage = null
        )

        val previewSize = resolveBestPreviewSize(manager, cameraId)
        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)

        try {
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(device: CameraDevice) {
                        cameraDevice = device
                        createPreviewSession(device, surfaceTexture)
                    }

                    override fun onDisconnected(device: CameraDevice) {
                        runCatching { device.close() }
                        if (cameraDevice === device) {
                            cameraDevice = null
                        }
                        mainHandler.post {
                            _state.value = _state.value.copy(
                                isPreviewActive = false,
                                isOpening = false
                            )
                        }
                    }

                    override fun onError(device: CameraDevice, error: Int) {
                        runCatching { device.close() }
                        if (cameraDevice === device) {
                            cameraDevice = null
                        }
                        mainHandler.post {
                            _state.value = _state.value.copy(
                                isPreviewActive = false,
                                isOpening = false,
                                errorMessage = "Camera input unavailable (code $error)."
                            )
                        }
                    }
                },
                backgroundHandler
            )
        } catch (se: SecurityException) {
            _state.value = _state.value.copy(
                hasCameraPermission = false,
                isPreviewActive = false,
                isOpening = false,
                errorMessage = se.localizedMessage ?: "Camera permission denied."
            )
        } catch (cae: CameraAccessException) {
            _state.value = _state.value.copy(
                isPreviewActive = false,
                isOpening = false,
                errorMessage = cae.localizedMessage ?: "Camera access failed."
            )
        } catch (t: Throwable) {
            _state.value = _state.value.copy(
                isPreviewActive = false,
                isOpening = false,
                errorMessage = t.localizedMessage ?: "Unable to start camera preview."
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun createPreviewSession(device: CameraDevice, surfaceTexture: SurfaceTexture) {
        try {
            val surface = Surface(surfaceTexture)
            previewSurface = surface
            val requestBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }
            device.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) {
                            runCatching { session.close() }
                            return
                        }
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(requestBuilder.build(), null, backgroundHandler)
                            mainHandler.post {
                                _state.value = _state.value.copy(
                                    isPreviewActive = true,
                                    isOpening = false,
                                    errorMessage = null
                                )
                            }
                        }.onFailure { err ->
                            mainHandler.post {
                                _state.value = _state.value.copy(
                                    isPreviewActive = false,
                                    isOpening = false,
                                    errorMessage = err.localizedMessage ?: "Camera stream error."
                                )
                            }
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        runCatching { session.close() }
                        mainHandler.post {
                            _state.value = _state.value.copy(
                                isPreviewActive = false,
                                isOpening = false,
                                errorMessage = "Unable to configure camera preview stream."
                            )
                        }
                    }
                },
                backgroundHandler
            )
        } catch (t: Throwable) {
            mainHandler.post {
                _state.value = _state.value.copy(
                    isPreviewActive = false,
                    isOpening = false,
                    errorMessage = t.localizedMessage ?: "Camera preview setup failed."
                )
            }
        }
    }

    fun stopPreview() {
        runCatching { captureSession?.stopRepeating() }
        runCatching { captureSession?.close() }
        captureSession = null

        runCatching { cameraDevice?.close() }
        cameraDevice = null

        runCatching { previewSurface?.release() }
        previewSurface = null

        stopBackgroundThread()

        _state.value = _state.value.copy(
            isPreviewActive = false,
            isOpening = false
        )
    }

    fun release() {
        stopPreview()
    }

    private fun resolveBestPreviewSize(manager: CameraManager, cameraId: String): Size {
        return runCatching {
            val chars = manager.getCameraCharacteristics(cameraId)
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(SurfaceTexture::class.java).orEmpty()
            sizes
                .filter { it.width <= 1280 && it.height <= 720 }
                .maxByOrNull { it.width * it.height }
                ?: sizes.minByOrNull { it.width * it.height }
                ?: Size(1280, 720)
        }.getOrDefault(Size(1280, 720))
    }

    private fun ensureBackgroundThread() {
        if (backgroundThread != null) return
        val thread = HandlerThread("AutoDeckVehicleCam").apply { start() }
        backgroundThread = thread
        backgroundHandler = Handler(thread.looper)
    }

    private fun stopBackgroundThread() {
        val thread = backgroundThread ?: return
        runCatching {
            thread.quitSafely()
        }
        backgroundThread = null
        backgroundHandler = null
    }
}
