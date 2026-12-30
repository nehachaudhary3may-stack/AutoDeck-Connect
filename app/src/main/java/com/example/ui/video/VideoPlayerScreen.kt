package com.example.ui.video

import android.Manifest
import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackException
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.video.DetectedStorageVolume
import com.example.video.VideoFolderFilter
import com.example.video.VideoFolderItem
import com.example.video.VideoLibraryItem
import com.example.video.VideoPlayerController
import com.example.video.VideoPlayerUiState
import com.example.video.VideoResumeStore
import com.example.video.VideoSourceOrigin
import com.example.video.VideoStorageRoot
import kotlin.math.roundToInt

/**
 * Stateful entry point for AutoDeck's native Video Player screen.
 * Connects Storage Access Framework (SAF) folder/file pickers, USB pen drive detection,
 * Media3 playback, and live GPS driving safety guard.
 */
@Composable
fun VideoPlayerScreen(
    systemStatus: SystemStatusState,
    volumeState: VolumeUiState,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialVideoUri: android.net.Uri? = null,
    onInitialVideoConsumed: () -> Unit = {},
    onOpenMediaLibrary: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val controller = remember(context.applicationContext) {
        VideoPlayerController(context.applicationContext)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()

    DisposableEffect(controller) {
        controller.start()
        onDispose {
            onFullscreenChanged(false)
            controller.destroy()
        }
    }

    LaunchedEffect(initialVideoUri) {
        if (initialVideoUri != null) {
            controller.onSingleVideoSelected(initialVideoUri)
            onInitialVideoConsumed()
        }
    }

    LaunchedEffect(uiState.isFullscreen) {
        onFullscreenChanged(uiState.isFullscreen)
    }

    // SAF folder picker (USB pen drive or internal folder — Android 9 through Android 16, zero broad permissions)
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        controller.onFolderTreeSelected(uri)
    }

    // Direct StorageVolume access launcher for plugged-in USB pen drives
    val volumeAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            controller.onFolderTreeSelected(result.data?.data)
        }
    }

    // Direct single-video document picker (video/* from USB or internal storage)
    val singleVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        controller.onSingleVideoSelected(uri)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        controller.onLocationPermissionUpdated()
    }

    BackHandler {
        when {
            uiState.isFullscreen -> controller.setFullscreen(false)
            uiState.activeVideo != null -> controller.closePlayer()
            else -> onBack()
        }
    }

    VideoPlayerScreenContent(
        systemStatus = systemStatus,
        volumeState = volumeState,
        uiState = uiState,
        onBack = onBack,
        onAddFolderClick = { folderTreeLauncher.launch(null) },
        onConnectVolumeClick = { volume ->
            runCatching {
                volumeAccessLauncher.launch(controller.createVolumeAccessIntent(volume.id))
            }.onFailure {
                folderTreeLauncher.launch(null)
            }
        },
        onOpenVideoFileClick = { singleVideoLauncher.launch(arrayOf("video/*")) },
        onRefreshClick = { controller.refreshLibrary() },
        onRemoveRootClick = { controller.onRemoveStorageRoot(it) },
        onSelectFolder = { controller.selectFolder(it) },
        onSelectVideo = { controller.selectVideoForPlayback(it) },
        onClosePlayer = { controller.closePlayer() },
        onToggleFullscreen = { controller.setFullscreen(!uiState.isFullscreen) },
        onToggleAspectMode = { controller.toggleAspectMode() },
        onPreviousVideo = { controller.playPreviousVideo() },
        onNextVideo = { controller.playNextVideo() },
        onVolumePercentChange = onVolumePercentChange,
        onToggleVolumeMute = onToggleVolumeMute,
        onConfirmParked = { controller.confirmVehicleParked() },
        onRequestLocationPermission = {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        },
        onDismissNotice = { controller.dismissStatusNotice() },
        onSaveProgress = { uri, pos, dur -> controller.savePlaybackProgress(uri, pos, dur) },
        onVideoCompleted = { uri -> controller.onVideoCompleted(uri) },
        onPlaybackError = { err -> controller.onPlaybackException(err) },
        thumbnailLoader = { uri -> controller.loadThumbnail(uri) },
        durationLoader = { uri -> controller.loadDurationMs(uri) },
        onOpenMediaLibrary = onOpenMediaLibrary,
        modifier = modifier
    )
}

/**
 * Pure UI composable for the native AutoDeck Video Player screen (library + active player),
 * allowing full deterministic UI testing without requiring external devices.
 */
@Composable
fun VideoPlayerScreenContent(
    systemStatus: SystemStatusState,
    volumeState: VolumeUiState,
    uiState: VideoPlayerUiState,
    onBack: () -> Unit,
    onAddFolderClick: () -> Unit,
    onConnectVolumeClick: (DetectedStorageVolume) -> Unit,
    onOpenVideoFileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onRemoveRootClick: (String) -> Unit,
    onSelectFolder: (String) -> Unit,
    onSelectVideo: (VideoLibraryItem) -> Unit,
    onClosePlayer: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleAspectMode: () -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onConfirmParked: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onDismissNotice: () -> Unit,
    onSaveProgress: (uriString: String, positionMs: Long, durationMs: Long) -> Unit,
    onVideoCompleted: (uriString: String) -> Unit,
    onPlaybackError: (PlaybackException) -> Unit,
    thumbnailLoader: suspend (String) -> Bitmap? = { null },
    durationLoader: suspend (String) -> Long = { 0L },
    enableNativePlayerSurface: Boolean = true,
    onOpenMediaLibrary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    // If a video is currently active, render the full native playback view
    val activeVideo = uiState.activeVideo
    if (activeVideo != null) {
        VideoPlaybackPane(
            video = activeVideo,
            hasPlaylistNavigation = uiState.filteredVideos.size > 1 || uiState.allVideos.size > 1,
            aspectMode = uiState.aspectMode,
            isFullscreen = uiState.isFullscreen,
            volumeState = volumeState,
            drivingSafety = uiState.drivingSafety,
            playbackError = uiState.playbackError,
            onBackToLibrary = onClosePlayer,
            onToggleFullscreen = onToggleFullscreen,
            onToggleAspectMode = onToggleAspectMode,
            onPreviousVideo = onPreviousVideo,
            onNextVideo = onNextVideo,
            onVolumePercentChange = onVolumePercentChange,
            onToggleVolumeMute = onToggleVolumeMute,
            onConfirmParked = onConfirmParked,
            onRequestLocationPermission = onRequestLocationPermission,
            onSaveProgress = onSaveProgress,
            onVideoCompleted = onVideoCompleted,
            onPlaybackError = onPlaybackError,
            enableNativePlayerSurface = enableNativePlayerSurface,
            modifier = modifier
        )
        return
    }

    // Library Browse Mode (matches AutoDeck OEM theme, header, cards, and spacing)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("video_player_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.statusBars
                        .union(WindowInsets.navigationBars)
                        .union(WindowInsets.displayCutout)
                )
        ) {
            VideoLibraryHeader(
                systemStatus = systemStatus,
                videoCount = uiState.allVideos.size,
                hasConnectedUsb = uiState.detectedVolumes.any { it.isRemovableUsb } ||
                    uiState.storageRoots.any { it.origin == VideoSourceOrigin.USB_DRIVE && it.isAvailable },
                isScanning = uiState.isScanning,
                onBack = onBack,
                onAddFolderClick = onAddFolderClick,
                onOpenVideoFileClick = onOpenVideoFileClick,
                onRefreshClick = onRefreshClick,
                onOpenMediaLibrary = onOpenMediaLibrary
            )

            OemHorizontalAccentDivider()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Driving safety notice banner if vehicle is moving
                if (uiState.drivingSafety.isVehicleMoving) {
                    DrivingRestrictedLibraryBanner(speedKmh = uiState.drivingSafety.speedKmh)
                }

                // Transient notice banner (e.g., USB connected / disconnected)
                uiState.statusNotice?.let { notice ->
                    StatusNoticeStrip(
                        message = notice,
                        onDismiss = onDismissNotice
                    )
                }

                // Detected unlinked USB pen drives quick-connect strip
                val unlinkedUsbVolumes = uiState.detectedVolumes.filter { it.isRemovableUsb && !it.isAlreadyLinked }
                if (unlinkedUsbVolumes.isNotEmpty()) {
                    DetectedUsbQuickConnectRow(
                        volumes = unlinkedUsbVolumes,
                        onConnectVolume = onConnectVolumeClick
                    )
                }

                // Linked SAF folder roots & folder filter strip
                if (uiState.storageRoots.isNotEmpty() || uiState.folders.isNotEmpty()) {
                    FolderAndSourceBar(
                        storageRoots = uiState.storageRoots,
                        folders = uiState.folders,
                        allVideosCount = uiState.allVideos.size,
                        usbCount = uiState.allVideos.count { it.origin == VideoSourceOrigin.USB_DRIVE },
                        selectedFolderKey = uiState.selectedFolderKey,
                        onSelectFolder = onSelectFolder,
                        onRemoveRoot = onRemoveRootClick
                    )
                }

                // Main Content: Scanning / Empty State / Video Thumbnail Grid
                when {
                    uiState.isScanning && uiState.allVideos.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = palette.accent)
                                Text(
                                    text = stringResource(R.string.video_scanning_storage),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    uiState.filteredVideos.isEmpty() -> {
                        VideoLibraryEmptyState(
                            hasAnyStorageRoot = uiState.storageRoots.isNotEmpty(),
                            detectedUsbVolumes = uiState.detectedVolumes.filter { it.isRemovableUsb },
                            onAddFolderClick = onAddFolderClick,
                            onConnectVolumeClick = onConnectVolumeClick,
                            onOpenVideoFileClick = onOpenVideoFileClick,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 240.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("video_library_grid"),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(
                                items = uiState.filteredVideos,
                                key = { it.uriString }
                            ) { item ->
                                VideoThumbnailCard(
                                    item = item,
                                    thumbnailLoader = thumbnailLoader,
                                    durationLoader = durationLoader,
                                    onClick = { onSelectVideo(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoLibraryHeader(
    systemStatus: SystemStatusState,
    videoCount: Int,
    hasConnectedUsb: Boolean,
    isScanning: Boolean,
    onBack: () -> Unit,
    onAddFolderClick: () -> Unit,
    onOpenVideoFileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenMediaLibrary: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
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
                .testTag("video_back_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.cd_back),
                tint = palette.iconPrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.video(),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(26.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.video_screen_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasConnectedUsb) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.video_usb_badge),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                }
            }
            Text(
                text = if (videoCount > 0) {
                    stringResource(R.string.video_count_subtitle, videoCount)
                } else {
                    stringResource(R.string.video_storage_subtitle)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Action: Browse USB / Folder via SAF
        Button(
            onClick = {
                playUiClick()
                onAddFolderClick()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .height(44.dp)
                .testTag("video_add_folder_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.video_action_add_usb_folder),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        // Action: Open Single Video File
        OutlinedButton(
            onClick = {
                playUiClick()
                onOpenVideoFileClick()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .height(44.dp)
                .testTag("video_open_file_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.video(),
                contentDescription = null,
                tint = palette.iconPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.video_action_open_file),
                color = palette.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (onOpenMediaLibrary != null) {
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenMediaLibrary()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("video_open_library_manager_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.media_lib_short),
                    color = palette.accent,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        IconButton(
            onClick = {
                playUiClick()
                onRefreshClick()
            },
            enabled = !isScanning,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("video_refresh_button")
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    color = palette.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = stringResource(R.string.video_cd_refresh),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Text(
            text = systemStatus.formattedTime.ifBlank { "--:--" },
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold
            ),
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun DrivingRestrictedLibraryBanner(speedKmh: Float) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFE53935).copy(alpha = 0.16f))
            .border(1.dp, Color(0xFFE53935).copy(alpha = 0.50f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("video_library_driving_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
            contentDescription = null,
            tint = Color(0xFFFF6E6E),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = stringResource(R.string.video_library_driving_banner, speedKmh.roundToInt()),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White
        )
    }
}

@Composable
private fun StatusNoticeStrip(
    message: String,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelElevated)
            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.close(),
                contentDescription = stringResource(R.string.voice_dismiss),
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DetectedUsbQuickConnectRow(
    volumes: List<DetectedStorageVolume>,
    onConnectVolume: (DetectedStorageVolume) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(volumes, key = { it.id }) { volume ->
            OemPanelCard(
                cornerRadius = 14.dp,
                onClick = { onConnectVolume(volume) },
                modifier = Modifier.testTag("video_connect_usb_${volume.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.video_usb_detected_title, volume.label),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.video_usb_detected_tap_to_browse),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderAndSourceBar(
    storageRoots: List<VideoStorageRoot>,
    folders: List<VideoFolderItem>,
    allVideosCount: Int,
    usbCount: Int,
    selectedFolderKey: String,
    onSelectFolder: (String) -> Unit,
    onRemoveRoot: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Folder filter chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_folder_filter_row")
        ) {
            item(key = VideoFolderFilter.ALL) {
                FolderFilterChip(
                    label = stringResource(R.string.video_filter_all, allVideosCount),
                    icon = AutoDeckKiaVehicleMediaGlyphs.video(),
                    selected = selectedFolderKey == VideoFolderFilter.ALL,
                    testTag = "video_filter_all",
                    onClick = {
                        playUiClick()
                        onSelectFolder(VideoFolderFilter.ALL)
                    }
                )
            }
            if (usbCount > 0) {
                item(key = VideoFolderFilter.USB_ONLY) {
                    FolderFilterChip(
                        label = stringResource(R.string.video_filter_usb, usbCount),
                        icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                        selected = selectedFolderKey == VideoFolderFilter.USB_ONLY,
                        testTag = "video_filter_usb",
                        onClick = {
                            playUiClick()
                            onSelectFolder(VideoFolderFilter.USB_ONLY)
                        }
                    )
                }
            }
            items(folders, key = { it.folderKey }) { folder ->
                FolderFilterChip(
                    label = "${folder.displayName} (${folder.videoCount})",
                    icon = if (folder.origin == VideoSourceOrigin.USB_DRIVE) {
                        AutoDeckKiaVehicleMediaGlyphs.usb()
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.folder()
                    },
                    selected = selectedFolderKey == folder.folderKey,
                    testTag = "video_folder_chip_${folder.displayName}",
                    onClick = {
                        playUiClick()
                        onSelectFolder(folder.folderKey)
                    }
                )
            }
        }

        // Linked storage roots strip (shows availability & allows removing disconnected roots)
        if (storageRoots.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(storageRoots, key = { it.treeUri }) { root ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.panelBottom.copy(alpha = 0.85f))
                            .border(
                                1.dp,
                                if (root.isAvailable) palette.borderSubtle else Color(0xFFFFB74D).copy(alpha = 0.6f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (root.origin == VideoSourceOrigin.USB_DRIVE) {
                                AutoDeckKiaVehicleMediaGlyphs.usb()
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.storage()
                            },
                            contentDescription = null,
                            tint = if (root.isAvailable) palette.textSecondary else Color(0xFFFFB74D),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (root.isAvailable) {
                                root.label
                            } else {
                                "${root.label} (${stringResource(R.string.video_storage_unplugged)})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (root.isAvailable) palette.textSecondary else Color(0xFFFFB74D)
                        )
                        IconButton(
                            onClick = { onRemoveRoot(root.treeUri) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.close(),
                                contentDescription = stringResource(R.string.video_cd_remove_folder),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderFilterChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) palette.accent.copy(alpha = 0.22f) else palette.panelTop
            )
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) palette.accent else palette.borderSubtle,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) palette.accent else palette.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) palette.textPrimary else palette.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun VideoThumbnailCard(
    item: VideoLibraryItem,
    thumbnailLoader: suspend (String) -> Bitmap?,
    durationLoader: suspend (String) -> Long,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = item.uriString) {
        value = thumbnailLoader(item.uriString)
    }
    var resolvedDurationMs by remember(item.uriString, item.durationMs) {
        mutableLongStateOf(item.durationMs)
    }
    LaunchedEffect(item.uriString, item.durationMs) {
        if (resolvedDurationMs <= 0L) {
            val loaded = durationLoader(item.uriString)
            if (loaded > 0L) resolvedDurationMs = loaded
        }
    }

    val progressFraction = VideoResumeStore.computeProgressFraction(
        positionMs = item.resumePositionMs,
        durationMs = resolvedDurationMs
    )

    OemPanelCard(
        cornerRadius = 16.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_card_${item.displayName}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 16:9 Thumbnail Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(palette.albumPlaceholderBg)
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail!!.asImageBitmap(),
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(palette.panelElevated, palette.albumPlaceholderBg)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.video(),
                            contentDescription = item.displayName,
                            tint = palette.accent.copy(alpha = 0.65f),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                // Subtle bottom scrim for duration & source pills
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )

                // Play emblem overlay
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.play(),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // USB / Storage Origin Badge (top-left)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (item.origin == VideoSourceOrigin.USB_DRIVE) {
                            AutoDeckKiaVehicleMediaGlyphs.usb()
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.storage()
                        },
                        contentDescription = null,
                        tint = if (item.origin == VideoSourceOrigin.USB_DRIVE) palette.accent else Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (item.origin == VideoSourceOrigin.USB_DRIVE) {
                            stringResource(R.string.video_usb_badge)
                        } else {
                            stringResource(R.string.video_internal_badge)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White
                    )
                }

                // Duration Pill (bottom-right)
                if (resolvedDurationMs > 0L) {
                    Text(
                        text = VideoResumeStore.formatVideoDuration(resolvedDurationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Saved Resume Badge (bottom-left)
                if (item.resumePositionMs >= VideoResumeStore.MIN_RESUME_SAVE_MS) {
                    Text(
                        text = stringResource(
                            R.string.video_resume_badge,
                            VideoResumeStore.formatVideoDuration(item.resumePositionMs)
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.onAccent,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.accent)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                // Resume progress bar along bottom edge of thumbnail
                if (progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(3.dp)
                                .background(palette.accent)
                        )
                    }
                }
            }

            // Metadata Footer: File Name + Folder + Size
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.folderName,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val formattedSize = VideoResumeStore.formatFileSize(item.sizeBytes)
                    if (formattedSize.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formattedSize,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoLibraryEmptyState(
    hasAnyStorageRoot: Boolean,
    detectedUsbVolumes: List<DetectedStorageVolume>,
    onAddFolderClick: () -> Unit,
    onConnectVolumeClick: (DetectedStorageVolume) -> Unit,
    onOpenVideoFileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        OemPanelCard(
            cornerRadius = 22.dp,
            modifier = Modifier.fillMaxWidth(0.76f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.16f))
                        .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.video(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = if (hasAnyStorageRoot) {
                        stringResource(R.string.video_empty_folder_title)
                    } else {
                        stringResource(R.string.video_empty_title)
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.video_empty_detail),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val firstUsb = detectedUsbVolumes.firstOrNull()
                    if (firstUsb != null) {
                        Button(
                            onClick = {
                                playUiClick()
                                onConnectVolumeClick(firstUsb)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("video_empty_connect_usb_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.video_connect_usb_action, firstUsb.label))
                        }
                    }

                    Button(
                        onClick = {
                            playUiClick()
                            onAddFolderClick()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("video_empty_add_folder_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.video_action_add_usb_folder))
                    }

                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenVideoFileClick()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("video_empty_open_file_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.video(),
                            contentDescription = null,
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.video_action_open_file),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}
