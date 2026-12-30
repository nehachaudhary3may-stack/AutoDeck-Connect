package com.example.ui.drivemode

import android.Manifest
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.camera.VehicleCameraController
import com.example.camera.VehicleCameraUiState
import com.example.media.MediaUiState
import com.example.system.BrightnessUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.trip.TripComputerController
import com.example.trip.TripComputerMath
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt

enum class CameraAutoReturnMode(val seconds: Int) {
    AUTO_10S(10),
    AUTO_20S(20),
    MANUAL(0)
}

/**
 * Dedicated Hyundai Creta Drive Mode screen for AutoDeck 2.0:
 * - High-contrast navigation, media, and phone shortcuts.
 * - Real LocationManager GPS telemetry & trip progress.
 * - Optional temporary Camera2 / USB UVC preview with auto-return countdown timer
 *   and instant background release so native reverse-gear MCU video stays uninterrupted.
 */
@Composable
fun DriveModeScreen(
    systemStatus: SystemStatusState,
    mediaState: MediaUiState,
    brightnessState: BrightnessUiState,
    cameraController: VehicleCameraController,
    onBack: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenMusicSources: () -> Unit,
    onOpenBluetoothDialer: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onBrightnessPercentChange: (Int) -> Unit,
    onOpenParkingCentre: () -> Unit = {},
    onOpenDrivingModes: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tripController = remember(context) { TripComputerController(context) }

    val telemetry by tripController.state.collectAsStateWithLifecycle()
    val cameraState by cameraController.state.collectAsStateWithLifecycle()

    var cameraRequested by remember { mutableStateOf(false) }
    var autoReturnMode by remember { mutableStateOf(CameraAutoReturnMode.AUTO_10S) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var surfaceTextureRef by remember { mutableStateOf<SurfaceTexture?>(null) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraController.refreshCameras()
        if (granted) {
            cameraRequested = true
            remainingSeconds = autoReturnMode.seconds
            surfaceTextureRef?.let { cameraController.startPreview(it) }
        }
    }

    BackHandler {
        cameraRequested = false
        cameraController.stopPreview()
        onBack()
    }

    DisposableEffect(lifecycleOwner, tripController, cameraController) {
        cameraController.refreshCameras()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    tripController.start()
                    cameraController.refreshCameras()
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    tripController.stop()
                    cameraRequested = false
                    cameraController.stopPreview()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            tripController.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            tripController.stop()
            cameraController.stopPreview()
        }
    }

    LaunchedEffect(tripController) {
        while (isActive) {
            delay(1000L)
            tripController.tickElapsed()
        }
    }

    LaunchedEffect(cameraRequested, autoReturnMode) {
        if (cameraRequested && autoReturnMode != CameraAutoReturnMode.MANUAL) {
            remainingSeconds = autoReturnMode.seconds
            while (remainingSeconds > 0 && cameraRequested) {
                delay(1000L)
                remainingSeconds -= 1
            }
            if (cameraRequested && remainingSeconds <= 0) {
                cameraRequested = false
                cameraController.stopPreview()
            }
        } else {
            remainingSeconds = 0
        }
    }

    DriveModeScreenContent(
        systemStatus = systemStatus,
        mediaState = mediaState,
        brightnessState = brightnessState,
        telemetry = telemetry,
        cameraState = cameraState,
        isCameraPanelOpen = cameraRequested,
        autoReturnMode = autoReturnMode,
        remainingSeconds = remainingSeconds,
        onBack = {
            cameraRequested = false
            cameraController.stopPreview()
            onBack()
        },
        onOpenMaps = onOpenMaps,
        onOpenMusicSources = onOpenMusicSources,
        onOpenBluetoothDialer = onOpenBluetoothDialer,
        onMediaPlayPause = onMediaPlayPause,
        onMediaPrevious = onMediaPrevious,
        onMediaNext = onMediaNext,
        onBrightnessPercentChange = onBrightnessPercentChange,
        onOpenParkingCentre = onOpenParkingCentre,
        onOpenDrivingModes = onOpenDrivingModes,
        onToggleCameraPreview = {
            if (cameraRequested) {
                cameraRequested = false
                cameraController.stopPreview()
            } else if (!cameraState.hasCameraPermission) {
                cameraPermLauncher.launch(Manifest.permission.CAMERA)
            } else {
                cameraRequested = true
                remainingSeconds = autoReturnMode.seconds
                surfaceTextureRef?.let { cameraController.startPreview(it) }
            }
        },
        onRequestCameraPermission = {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        },
        onSwitchCamera = {
            remainingSeconds = autoReturnMode.seconds
            cameraController.selectNextCamera(surfaceTextureRef)
        },
        onSelectAutoReturnMode = { mode ->
            autoReturnMode = mode
            if (cameraRequested) {
                remainingSeconds = mode.seconds
            }
        },
        cameraPreviewSurface = {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                surfaceTextureRef = st
                                if (cameraRequested && cameraController.hasCameraPermission()) {
                                    cameraController.startPreview(st)
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                if (surfaceTextureRef === st) surfaceTextureRef = null
                                cameraController.stopPreview()
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("drive_mode_camera_texture")
            )
        },
        modifier = modifier
    )
}

@Composable
fun DriveModeScreenContent(
    systemStatus: SystemStatusState,
    mediaState: MediaUiState,
    brightnessState: BrightnessUiState,
    telemetry: TripTelemetryState,
    cameraState: VehicleCameraUiState,
    isCameraPanelOpen: Boolean = false,
    autoReturnMode: CameraAutoReturnMode = CameraAutoReturnMode.AUTO_10S,
    remainingSeconds: Int = 0,
    onBack: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenMusicSources: () -> Unit,
    onOpenBluetoothDialer: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onBrightnessPercentChange: (Int) -> Unit,
    onToggleCameraPreview: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onSwitchCamera: () -> Unit,
    onSelectAutoReturnMode: (CameraAutoReturnMode) -> Unit,
    cameraPreviewSurface: (@Composable () -> Unit)? = null,
    onOpenParkingCentre: () -> Unit = {},
    onOpenDrivingModes: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("drive_mode_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
        val isWide = maxWidth >= 740.dp
        val isCompactHeight = maxHeight < 470.dp
        val horizontalPad = if (isWide) 20.dp else 14.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // OEM Drive Mode Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompactHeight) 54.dp else 64.dp)
                    .padding(horizontal = horizontalPad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drive_mode_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )

                Text(
                    text = stringResource(R.string.drive_mode_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenParkingCentre()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drive_mode_parking_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.camera(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.drive_mode_open_parking_centre),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (onOpenDrivingModes != null) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenDrivingModes()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("drive_mode_open_profiles_button")
                    ) {
                        Text(
                            text = stringResource(R.string.driving_modes_short),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = "${systemStatus.formattedDate}  •  ${systemStatus.formattedTime}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }

            OemHorizontalAccentDivider(modifier = Modifier.padding(horizontal = horizontalPad))

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DriveShortcutsColumn(
                        mediaState = mediaState,
                        brightnessState = brightnessState,
                        onOpenMaps = onOpenMaps,
                        onOpenMusicSources = onOpenMusicSources,
                        onOpenBluetoothDialer = onOpenBluetoothDialer,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaPrevious = onMediaPrevious,
                        onMediaNext = onMediaNext,
                        onBrightnessPercentChange = onBrightnessPercentChange,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )

                    DriveTelemetryAndCameraColumn(
                        telemetry = telemetry,
                        cameraState = cameraState,
                        isCameraPanelOpen = isCameraPanelOpen,
                        autoReturnMode = autoReturnMode,
                        remainingSeconds = remainingSeconds,
                        onToggleCameraPreview = onToggleCameraPreview,
                        onRequestCameraPermission = onRequestCameraPermission,
                        onSwitchCamera = onSwitchCamera,
                        onSelectAutoReturnMode = onSelectAutoReturnMode,
                        cameraPreviewSurface = cameraPreviewSurface,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPad, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DriveShortcutsColumn(
                        mediaState = mediaState,
                        brightnessState = brightnessState,
                        onOpenMaps = onOpenMaps,
                        onOpenMusicSources = onOpenMusicSources,
                        onOpenBluetoothDialer = onOpenBluetoothDialer,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaPrevious = onMediaPrevious,
                        onMediaNext = onMediaNext,
                        onBrightnessPercentChange = onBrightnessPercentChange,
                        modifier = Modifier.fillMaxWidth()
                    )

                    DriveTelemetryAndCameraColumn(
                        telemetry = telemetry,
                        cameraState = cameraState,
                        isCameraPanelOpen = isCameraPanelOpen,
                        autoReturnMode = autoReturnMode,
                        remainingSeconds = remainingSeconds,
                        onToggleCameraPreview = onToggleCameraPreview,
                        onRequestCameraPermission = onRequestCameraPermission,
                        onSwitchCamera = onSwitchCamera,
                        onSelectAutoReturnMode = onSelectAutoReturnMode,
                        cameraPreviewSurface = cameraPreviewSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DriveShortcutsColumn(
    mediaState: MediaUiState,
    brightnessState: BrightnessUiState,
    onOpenMaps: () -> Unit,
    onOpenMusicSources: () -> Unit,
    onOpenBluetoothDialer: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onBrightnessPercentChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Large Primary Navigation & Phone Shortcuts Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DriveShortcutTile(
                title = stringResource(R.string.drive_mode_maps_cta),
                subtitle = stringResource(R.string.drive_mode_maps_sub),
                icon = AutoDeckKiaNavGlyphs.map(),
                accentFill = true,
                onClick = {
                    playUiClick()
                    onOpenMaps()
                },
                testTag = "drive_mode_maps_button",
                modifier = Modifier.weight(1.15f)
            )
            DriveShortcutTile(
                title = stringResource(R.string.drive_mode_phone_cta),
                subtitle = stringResource(R.string.cd_bluetooth_connected),
                icon = AutoDeckKiaVehicleMediaGlyphs.phone(),
                accentFill = false,
                onClick = {
                    playUiClick()
                    onOpenBluetoothDialer()
                },
                testTag = "drive_mode_phone_button",
                modifier = Modifier.weight(0.85f)
            )
        }

        // Media Shortcut & Now Playing Transport Card
        OemPanelCard(
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("drive_mode_music_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                playUiClick()
                                onOpenMusicSources()
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mediaState.trackTitle.ifBlank { stringResource(R.string.drive_mode_music_cta) },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mediaState.artistName.ifBlank { mediaState.activeAppLabel.ifBlank { "USB • Bluetooth • Local" } },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                playUiClick()
                                onMediaPrevious()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drive_mode_media_prev")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                                contentDescription = stringResource(R.string.cd_previous_track),
                                tint = palette.iconPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                playUiClick()
                                onMediaPlayPause()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drive_mode_media_play_pause")
                        ) {
                            Icon(
                                imageVector = if (mediaState.isPlaying) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = palette.accent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                playUiClick()
                                onMediaNext()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drive_mode_media_next")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = palette.iconPrimary
                            )
                        }
                    }
                }
            }
        }

        // Quick Driver Brightness Control
        OemPanelCard(
            cornerRadius = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.sun(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.quick_brightness_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = "${brightnessState.percent}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.accent
                    )
                }
                Slider(
                    value = brightnessState.percent.toFloat(),
                    onValueChange = { onBrightnessPercentChange(it.roundToInt()) },
                    valueRange = 5f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_mode_brightness_slider")
                )
            }
        }
    }
}

@Composable
private fun DriveShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentFill: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (accentFill) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(
            width = if (accentFill) 1.5.dp else 1.dp,
            color = if (accentFill) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .height(92.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DriveTelemetryAndCameraColumn(
    telemetry: TripTelemetryState,
    cameraState: VehicleCameraUiState,
    isCameraPanelOpen: Boolean,
    autoReturnMode: CameraAutoReturnMode,
    remainingSeconds: Int,
    onToggleCameraPreview: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onSwitchCamera: () -> Unit,
    onSelectAutoReturnMode: (CameraAutoReturnMode) -> Unit,
    cameraPreviewSurface: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Vehicle & Trip Telemetry Card
        OemPanelCard(
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("drive_mode_telemetry_card")
        ) {
            val (gpsText, gpsColor, gpsIcon) = when (telemetry.gpsStatus) {
                TripGpsStatus.LIVE -> Triple(
                    stringResource(R.string.drive_mode_gps_live),
                    Color(0xFF4CD97B),
                    AutoDeckKiaNavGlyphs.locationPin(filled = true)
                )
                TripGpsStatus.SEARCHING -> Triple(
                    stringResource(R.string.drive_mode_gps_waiting),
                    palette.accent,
                    AutoDeckKiaNavGlyphs.locationPin(filled = false)
                )
                else -> Triple(
                    stringResource(R.string.drive_mode_gps_off),
                    Color(0xFFFFB74D),
                    AutoDeckKiaNavGlyphs.warning()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.drive_mode_vehicle_info),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(gpsColor.copy(alpha = 0.16f))
                            .border(1.dp, gpsColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = gpsIcon,
                            contentDescription = null,
                            tint = gpsColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = gpsText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = gpsColor
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = telemetry.currentSpeedKmh.roundToInt().toString(),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent
                        )
                        Text(
                            text = stringResource(R.string.drive_mode_speed_unit),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }

                    TelemetryMiniStat(
                        label = stringResource(R.string.trip_distance_label),
                        value = String.format(Locale.US, "%.1f km", telemetry.distanceKm)
                    )
                    TelemetryMiniStat(
                        label = stringResource(R.string.trip_duration_label),
                        value = TripComputerMath.formatDurationHms(telemetry.elapsedMs)
                    )
                }
            }
        }

        // Optional Vehicle Camera Card
        OemPanelCard(
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("drive_mode_camera_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.drive_mode_camera_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (isCameraPanelOpen && remainingSeconds > 0) {
                                stringResource(R.string.drive_mode_camera_closing_in, remainingSeconds)
                            } else {
                                cameraState.selectedCamera?.label ?: stringResource(R.string.drive_mode_camera_reverse_note)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (cameraState.availableCameras.size > 1 && isCameraPanelOpen) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onSwitchCamera()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drive_mode_camera_switch_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                                    contentDescription = stringResource(R.string.drive_mode_camera_switch),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                playUiClick()
                                onToggleCameraPreview()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCameraPanelOpen) palette.buttonSurface else palette.accent,
                                contentColor = if (isCameraPanelOpen) palette.onButtonSurface else palette.onAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drive_mode_camera_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isCameraPanelOpen) AutoDeckKiaNavGlyphs.visibility(visible = false) else AutoDeckKiaNavGlyphs.camera(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isCameraPanelOpen) R.string.drive_mode_camera_hide
                                    else R.string.drive_mode_camera_show
                                ),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Auto-Return Timer Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CameraAutoReturnMode.entries.forEach { mode ->
                        val selected = autoReturnMode == mode
                        val labelRes = when (mode) {
                            CameraAutoReturnMode.AUTO_10S -> R.string.drive_mode_camera_auto_return_10
                            CameraAutoReturnMode.AUTO_20S -> R.string.drive_mode_camera_auto_return_20
                            CameraAutoReturnMode.MANUAL -> R.string.drive_mode_camera_auto_return_manual
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) palette.accentContainer else palette.buttonSurface
                                )
                                .border(
                                    width = if (selected) 1.2.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.borderSubtle,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    playUiClick()
                                    onSelectAutoReturnMode(mode)
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("drive_mode_camera_timer_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.accent else palette.textSecondary
                            )
                        }
                    }
                }

                // Honest Camera Surface / Permission / Hardware Unavailable Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.backgroundBottom.copy(alpha = 0.72f))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !cameraState.hasCameraPermission -> {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.drive_mode_camera_perm_needed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onRequestCameraPermission()
                                    },
                                    modifier = Modifier.testTag("drive_mode_camera_grant_perm")
                                ) {
                                    Text(text = stringResource(R.string.drive_mode_camera_grant_perm))
                                }
                            }
                        }

                        !cameraState.hasAnyCamera -> {
                            Text(
                                text = stringResource(R.string.drive_mode_camera_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier
                                    .padding(16.dp)
                                    .testTag("drive_mode_camera_unavailable_notice")
                            )
                        }

                        isCameraPanelOpen -> {
                            if (cameraPreviewSurface != null) {
                                cameraPreviewSurface()
                            }
                            cameraState.errorMessage?.let { err ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        else -> {
                            Text(
                                text = stringResource(R.string.drive_mode_camera_reverse_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniStat(
    label: String,
    value: String
) {
    val palette = LocalAutoDeckTheme.current
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary
        )
    }
}
