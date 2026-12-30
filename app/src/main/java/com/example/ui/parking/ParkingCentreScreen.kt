package com.example.ui.parking

import android.Manifest
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.camera.VehicleCameraController
import com.example.camera.VehicleCameraUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * Dedicated Parking Centre module:
 * - Shows genuine Camera2 / USB UVC availability & preview status.
 * - Releases camera immediately on Pause/Stop/Back so factory MCU reverse-gear video is never blocked.
 * - Provides visual-only parking guide lines without claiming obstacle/distance hardware telemetry.
 */
@Composable
fun ParkingCentreScreen(
    systemStatus: SystemStatusState,
    volumeState: VolumeUiState,
    cameraController: VehicleCameraController,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenVehicleCare: () -> Unit,
    onOpenParkingMemory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraState by cameraController.state.collectAsStateWithLifecycle()

    var previewRequested by remember { mutableStateOf(false) }
    var showVisualGuides by remember { mutableStateOf(true) }
    var mirrorPreview by remember { mutableStateOf(false) }
    var surfaceTextureRef by remember { mutableStateOf<SurfaceTexture?>(null) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraController.refreshCameras()
        if (granted) {
            previewRequested = true
            surfaceTextureRef?.let { cameraController.startPreview(it) }
        }
    }

    BackHandler {
        previewRequested = false
        cameraController.stopPreview()
        onBack()
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        cameraController.refreshCameras()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> cameraController.refreshCameras()
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    previewRequested = false
                    cameraController.stopPreview()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cameraController.stopPreview()
        }
    }

    ParkingCentreScreenContent(
        systemStatus = systemStatus,
        volumeState = volumeState,
        cameraState = cameraState,
        isPreviewRequested = previewRequested,
        showVisualGuides = showVisualGuides,
        mirrorPreview = mirrorPreview,
        onBack = {
            previewRequested = false
            cameraController.stopPreview()
            onBack()
        },
        onTogglePreview = {
            if (previewRequested) {
                previewRequested = false
                cameraController.stopPreview()
            } else if (!cameraState.hasCameraPermission) {
                cameraPermLauncher.launch(Manifest.permission.CAMERA)
            } else {
                previewRequested = true
                surfaceTextureRef?.let { cameraController.startPreview(it) }
            }
        },
        onSwitchCamera = {
            cameraController.selectNextCamera(surfaceTextureRef)
        },
        onToggleVisualGuides = { showVisualGuides = !showVisualGuides },
        onToggleMirror = { mirrorPreview = !mirrorPreview },
        onRequestCameraPermission = {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        },
        onToggleMute = onToggleMute,
        onOpenDriveMode = {
            previewRequested = false
            cameraController.stopPreview()
            onOpenDriveMode()
        },
        onOpenVehicleCare = {
            previewRequested = false
            cameraController.stopPreview()
            onOpenVehicleCare()
        },
        onOpenParkingMemory = onOpenParkingMemory?.let { callback ->
            {
                previewRequested = false
                cameraController.stopPreview()
                callback()
            }
        },
        cameraPreviewSurface = {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                surfaceTextureRef = st
                                if (previewRequested && cameraController.hasCameraPermission()) {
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
                    .graphicsLayer {
                        scaleX = if (mirrorPreview) -1f else 1f
                    }
                    .testTag("parking_camera_texture")
            )
        },
        modifier = modifier
    )
}

@Composable
fun ParkingCentreScreenContent(
    systemStatus: SystemStatusState,
    volumeState: VolumeUiState,
    cameraState: VehicleCameraUiState,
    isPreviewRequested: Boolean = false,
    showVisualGuides: Boolean = true,
    mirrorPreview: Boolean = false,
    onBack: () -> Unit,
    onTogglePreview: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleVisualGuides: () -> Unit,
    onToggleMirror: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenVehicleCare: () -> Unit,
    onOpenParkingMemory: (() -> Unit)? = null,
    cameraPreviewSurface: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("parking_centre_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.7f)
        val isWide = maxWidth >= 740.dp
        val isCompactHeight = maxHeight < 470.dp
        val horizontalPad = if (isWide) 20.dp else 14.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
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
                        .testTag("parking_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.parking(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.parking_centre_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isCompactHeight) {
                        Text(
                            text = stringResource(R.string.parking_centre_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = systemStatus.formattedTime.ifBlank { "--:--" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary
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
                    ParkingCameraCard(
                        cameraState = cameraState,
                        isPreviewRequested = isPreviewRequested,
                        showVisualGuides = showVisualGuides,
                        mirrorPreview = mirrorPreview,
                        onTogglePreview = onTogglePreview,
                        onSwitchCamera = onSwitchCamera,
                        onToggleVisualGuides = onToggleVisualGuides,
                        onToggleMirror = onToggleMirror,
                        onRequestCameraPermission = onRequestCameraPermission,
                        cameraPreviewSurface = cameraPreviewSurface,
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )

                    ParkingAssistanceAndShortcutsColumn(
                        cameraState = cameraState,
                        volumeState = volumeState,
                        onToggleMute = onToggleMute,
                        onOpenDriveMode = onOpenDriveMode,
                        onOpenVehicleCare = onOpenVehicleCare,
                        onOpenParkingMemory = onOpenParkingMemory,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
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
                    ParkingCameraCard(
                        cameraState = cameraState,
                        isPreviewRequested = isPreviewRequested,
                        showVisualGuides = showVisualGuides,
                        mirrorPreview = mirrorPreview,
                        onTogglePreview = onTogglePreview,
                        onSwitchCamera = onSwitchCamera,
                        onToggleVisualGuides = onToggleVisualGuides,
                        onToggleMirror = onToggleMirror,
                        onRequestCameraPermission = onRequestCameraPermission,
                        cameraPreviewSurface = cameraPreviewSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                    )

                    ParkingAssistanceAndShortcutsColumn(
                        cameraState = cameraState,
                        volumeState = volumeState,
                        onToggleMute = onToggleMute,
                        onOpenDriveMode = onOpenDriveMode,
                        onOpenVehicleCare = onOpenVehicleCare,
                        onOpenParkingMemory = onOpenParkingMemory,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ParkingCameraCard(
    cameraState: VehicleCameraUiState,
    isPreviewRequested: Boolean,
    showVisualGuides: Boolean,
    mirrorPreview: Boolean,
    onTogglePreview: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleVisualGuides: () -> Unit,
    onToggleMirror: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    cameraPreviewSurface: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val statusText = when {
        !cameraState.hasCameraPermission -> stringResource(R.string.parking_camera_status_permission)
        !cameraState.hasAnyCamera -> stringResource(R.string.parking_camera_status_unavailable)
        isPreviewRequested && cameraState.isPreviewActive -> stringResource(R.string.parking_camera_status_live)
        else -> stringResource(R.string.parking_camera_status_ready)
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier.testTag("parking_camera_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                        text = stringResource(R.string.parking_camera_feed_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = cameraState.selectedCamera?.label ?: statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isPreviewRequested && cameraState.hasAnyCamera) palette.statusGreen else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (cameraState.availableCameras.size > 1 && isPreviewRequested) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onSwitchCamera()
                            },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("parking_camera_switch_button")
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
                            onTogglePreview()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPreviewRequested) palette.buttonSurface else palette.accent,
                            contentColor = if (isPreviewRequested) palette.onButtonSurface else palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("parking_camera_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewRequested) AutoDeckKiaNavGlyphs.visibility(visible = false) else AutoDeckKiaNavGlyphs.camera(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isPreviewRequested) R.string.parking_camera_hide_preview
                                else R.string.parking_camera_show_preview
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            // Camera viewport + optional visual-only parking guidelines
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.backgroundBottom.copy(alpha = 0.85f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                    .testTag("parking_camera_preview"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !cameraState.hasCameraPermission -> {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.drive_mode_camera_perm_needed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onRequestCameraPermission()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("parking_camera_grant_perm")
                            ) {
                                Text(text = stringResource(R.string.drive_mode_camera_grant_perm))
                            }
                        }
                    }

                    !cameraState.hasAnyCamera -> {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.visibility(visible = false),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.drive_mode_camera_unavailable),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("parking_camera_unavailable_notice")
                            )
                        }
                    }

                    isPreviewRequested -> {
                        if (cameraPreviewSurface != null) {
                            cameraPreviewSurface()
                        }
                        if (showVisualGuides) {
                            ParkingVisualReferenceOverlay(modifier = Modifier.fillMaxSize())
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
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.camera(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.parking_mcu_preserve_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Secondary visual guide & mirror toggles + visual guide honesty label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onToggleVisualGuides()
                    },
                    border = BorderStroke(1.dp, if (showVisualGuides) palette.accent else palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parking_guidelines_toggle_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.gridApps(),
                        contentDescription = null,
                        tint = if (showVisualGuides) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (showVisualGuides) R.string.parking_camera_guides_on
                            else R.string.parking_camera_guides_off
                        ),
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onToggleMirror()
                    },
                    border = BorderStroke(1.dp, if (mirrorPreview) palette.accent else palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("parking_mirror_toggle_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowUpDown(),
                        contentDescription = null,
                        tint = if (mirrorPreview) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (mirrorPreview) R.string.parking_camera_mirror_on
                            else R.string.parking_camera_mirror_off
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ParkingVisualReferenceOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)

            // Outer trajectory reference trapezoid lines (visual framing only, not calibrated distance)
            drawLine(
                color = Color(0xFF4CD97B).copy(alpha = 0.78f),
                start = Offset(w * 0.24f, h * 0.42f),
                end = Offset(w * 0.14f, h * 0.94f),
                strokeWidth = 3.5.dp.toPx()
            )
            drawLine(
                color = Color(0xFF4CD97B).copy(alpha = 0.78f),
                start = Offset(w * 0.76f, h * 0.42f),
                end = Offset(w * 0.86f, h * 0.94f),
                strokeWidth = 3.5.dp.toPx()
            )
            drawLine(
                color = Color(0xFFFFB74D).copy(alpha = 0.75f),
                start = Offset(w * 0.20f, h * 0.64f),
                end = Offset(w * 0.80f, h * 0.64f),
                strokeWidth = 2.dp.toPx(),
                pathEffect = dash
            )
            drawLine(
                color = Color(0xFFFF6B6B).copy(alpha = 0.85f),
                start = Offset(w * 0.16f, h * 0.84f),
                end = Offset(w * 0.84f, h * 0.84f),
                strokeWidth = 2.5.dp.toPx()
            )
        }
        Surface(
            color = Color.Black.copy(alpha = 0.62f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(8.dp)
        ) {
            Text(
                text = stringResource(R.string.parking_visual_guide_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ParkingAssistanceAndShortcutsColumn(
    cameraState: VehicleCameraUiState,
    volumeState: VolumeUiState,
    onToggleMute: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenVehicleCare: () -> Unit,
    onOpenParkingMemory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Honest Camera Availability & Factory MCU Preservation Card
        OemPanelCard(
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("parking_mcu_disclaimer")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.parking_assist_card_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }

                Text(
                    text = stringResource(
                        R.string.parking_assist_cameras_found,
                        cameraState.availableCameras.size
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (cameraState.hasAnyCamera) palette.statusGreen else palette.warningAmber
                )

                Text(
                    text = stringResource(R.string.parking_mcu_preserve_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Text(
                    text = stringResource(R.string.parking_assist_no_distance_sensors),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary.copy(alpha = 0.85f)
                )
            }
        }

        // Parking Shortcuts Card
        OemPanelCard(
            cornerRadius = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.parking_shortcuts_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onToggleMute()
                    },
                    border = BorderStroke(1.dp, if (volumeState.isMuted) palette.accent else palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("parking_shortcut_mute")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = !volumeState.isMuted),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (volumeState.isMuted) R.string.parking_shortcut_unmute_audio
                            else R.string.parking_shortcut_mute_audio
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenDriveMode()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("parking_shortcut_drive_mode")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.parking_shortcut_drive_mode),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (onOpenParkingMemory != null) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenParkingMemory()
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("parking_shortcut_memory")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.locationPin(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.parking_shortcut_memory),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenVehicleCare()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("parking_shortcut_vehicle_care")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.shield(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.parking_shortcut_vehicle_care),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
