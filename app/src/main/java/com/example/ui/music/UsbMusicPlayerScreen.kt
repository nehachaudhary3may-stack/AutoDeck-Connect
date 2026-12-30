package com.example.ui.music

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.EqualizerUiState
import com.example.music.DetectedUsbAudioVolume
import com.example.music.MusicAlbumGroup
import com.example.music.MusicArtistGroup
import com.example.music.MusicFolderGroup
import com.example.music.MusicLibrarySection
import com.example.music.MusicSourceFilter
import com.example.music.MusicSourceOrigin
import com.example.music.MusicStorageRoot
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicPlaybackError
import com.example.music.UsbMusicStore
import com.example.music.UsbMusicUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * Stateful entry point for AutoDeck's native USB Music Player screen.
 * Wires Android 9–16 Storage Access Framework folder/volume/file pickers to the process-scoped
 * [com.example.music.UsbMusicEngine].
 */
@Composable
fun UsbMusicPlayerScreen(
    systemStatus: SystemStatusState,
    uiState: UsbMusicUiState,
    volumeState: VolumeUiState,
    equalizerState: EqualizerUiState,
    createVolumeAccessIntent: (String) -> android.content.Intent,
    onFolderTreeSelected: (android.net.Uri?) -> Unit,
    onSingleAudioSelected: (android.net.Uri?) -> Unit,
    onRemoveStorageRoot: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onEnableDemoMode: () -> Unit = {},
    onDisableDemoMode: () -> Unit = {},
    onSelectSection: (MusicLibrarySection) -> Unit,
    onSelectSourceFilter: (MusicSourceFilter) -> Unit = {},
    onSelectGroup: (String?) -> Unit,
    onPlayTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavourite: (String) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    onDismissNotice: () -> Unit,
    loadTrackArtwork: suspend (String) -> Bitmap?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    btState: com.example.connectivity.BluetoothConnectivityState = com.example.connectivity.BluetoothConnectivityState(),
    externalMediaState: com.example.media.MediaUiState = com.example.media.MediaUiState(),
    onExternalPlayPause: () -> Unit = {},
    onExternalPrevious: () -> Unit = {},
    onExternalNext: () -> Unit = {},
    onExternalSeekTo: (Long) -> Unit = {},
    onExternalToggleShuffle: () -> Unit = {},
    onExternalCycleRepeat: () -> Unit = {},
    onOpenBluetoothSettings: () -> Unit = {},
    musicPlayerCustomization: MusicPlayerCustomization = MusicPlayerCustomization(),
    onUpdateMusicPlayerCustomization: (MusicPlayerCustomization) -> Unit = {},
    onOpenVisualizer: (() -> Unit)? = null,
    onQuickSelectPreset: ((com.example.audio.SoundPreset) -> Unit)? = null,
    onQuickLoadCustomProfile: ((com.example.audio.CustomEqualizerProfile) -> Unit)? = null
) {
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> onFolderTreeSelected(uri) }

    val volumeAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onFolderTreeSelected(result.data?.data)
        }
    }

    val singleAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> onSingleAudioSelected(uri) }

    BackHandler {
        if (uiState.selectedGroupKey != null) {
            onSelectGroup(null)
        } else {
            onBack()
        }
    }

    UsbMusicPlayerScreenContent(
        systemStatus = systemStatus,
        uiState = uiState,
        volumeState = volumeState,
        equalizerState = equalizerState,
        onBack = onBack,
        onAddFolderClick = { folderTreeLauncher.launch(null) },
        onConnectVolumeClick = { volume ->
            runCatching {
                volumeAccessLauncher.launch(createVolumeAccessIntent(volume.id))
            }.onFailure {
                folderTreeLauncher.launch(null)
            }
        },
        onOpenAudioFileClick = { singleAudioLauncher.launch(arrayOf("audio/*")) },
        onRemoveStorageRoot = onRemoveStorageRoot,
        onRefreshLibrary = onRefreshLibrary,
        onEnableDemoMode = onEnableDemoMode,
        onDisableDemoMode = onDisableDemoMode,
        onSelectSection = onSelectSection,
        onSelectSourceFilter = onSelectSourceFilter,
        onSelectGroup = onSelectGroup,
        onPlayTrack = onPlayTrack,
        onPlayPause = onPlayPause,
        onPrevious = onPrevious,
        onNext = onNext,
        onSeekTo = onSeekTo,
        onToggleShuffle = onToggleShuffle,
        onCycleRepeat = onCycleRepeat,
        onToggleFavourite = onToggleFavourite,
        onVolumePercentChange = onVolumePercentChange,
        onToggleVolumeMute = onToggleVolumeMute,
        onOpenSoundStudio = onOpenSoundStudio,
        onDismissNotice = onDismissNotice,
        loadTrackArtwork = loadTrackArtwork,
        modifier = modifier,
        btState = btState,
        externalMediaState = externalMediaState,
        onExternalPlayPause = onExternalPlayPause,
        onExternalPrevious = onExternalPrevious,
        onExternalNext = onExternalNext,
        onExternalSeekTo = onExternalSeekTo,
        onExternalToggleShuffle = onExternalToggleShuffle,
        onExternalCycleRepeat = onExternalCycleRepeat,
        onOpenBluetoothSettings = onOpenBluetoothSettings,
        musicPlayerCustomization = musicPlayerCustomization,
        onUpdateMusicPlayerCustomization = onUpdateMusicPlayerCustomization,
        onOpenVisualizer = onOpenVisualizer,
        onQuickSelectPreset = onQuickSelectPreset,
        onQuickLoadCustomProfile = onQuickLoadCustomProfile
    )
}

/**
 * Pure UI composable for the native AutoDeck USB Music Player so all 6 library sections,
 * multi-USB detection, playback controls, themes, and error states can be thoroughly verified.
 */
@Composable
fun UsbMusicPlayerScreenContent(
    systemStatus: SystemStatusState,
    uiState: UsbMusicUiState,
    volumeState: VolumeUiState,
    equalizerState: EqualizerUiState,
    onBack: () -> Unit,
    onAddFolderClick: () -> Unit,
    onConnectVolumeClick: (DetectedUsbAudioVolume) -> Unit,
    onOpenAudioFileClick: () -> Unit,
    onRemoveStorageRoot: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onEnableDemoMode: () -> Unit = {},
    onDisableDemoMode: () -> Unit = {},
    onSelectSection: (MusicLibrarySection) -> Unit,
    onSelectSourceFilter: (MusicSourceFilter) -> Unit = {},
    onSelectGroup: (String?) -> Unit,
    onPlayTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavourite: (String) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    onDismissNotice: () -> Unit,
    loadTrackArtwork: suspend (String) -> Bitmap? = { null },
    modifier: Modifier = Modifier,
    btState: com.example.connectivity.BluetoothConnectivityState = com.example.connectivity.BluetoothConnectivityState(),
    externalMediaState: com.example.media.MediaUiState = com.example.media.MediaUiState(),
    onExternalPlayPause: () -> Unit = {},
    onExternalPrevious: () -> Unit = {},
    onExternalNext: () -> Unit = {},
    onExternalSeekTo: (Long) -> Unit = {},
    onExternalToggleShuffle: () -> Unit = {},
    onExternalCycleRepeat: () -> Unit = {},
    onOpenBluetoothSettings: () -> Unit = {},
    musicPlayerCustomization: MusicPlayerCustomization = MusicPlayerCustomization(),
    onUpdateMusicPlayerCustomization: (MusicPlayerCustomization) -> Unit = {},
    onOpenVisualizer: (() -> Unit)? = null,
    onQuickSelectPreset: ((com.example.audio.SoundPreset) -> Unit)? = null,
    onQuickLoadCustomProfile: ((com.example.audio.CustomEqualizerProfile) -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val currentTrack = uiState.playback.currentTrack
    val usbDriveCount = uiState.detectedVolumes.count { it.isRemovableUsb }
        .coerceAtLeast(uiState.storageRoots.count { it.origin == MusicSourceOrigin.USB_DRIVE && it.isAvailable })

    val externalPlayingOnly = externalMediaState.isActiveSession &&
        externalMediaState.isPlaying &&
        !uiState.playback.isPlaying &&
        currentTrack == null
    var deckMode by remember {
        mutableStateOf(
            if (externalPlayingOnly) MusicDeckMode.BLUETOOTH else MusicDeckMode.LIBRARY
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("usb_music_player_screen")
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
            UsbMusicHeader(
                systemStatus = systemStatus,
                trackCount = uiState.allTracks.size,
                usbDriveCount = usbDriveCount,
                isDemoModeActive = uiState.isDemoModeActive,
                isScanning = uiState.isScanning,
                isEqActive = equalizerState.isEngineAttached && equalizerState.config.masterEnabled,
                onBack = onBack,
                onAddFolderClick = onAddFolderClick,
                onOpenAudioFileClick = onOpenAudioFileClick,
                onOpenSoundStudio = onOpenSoundStudio,
                onRefreshClick = onRefreshLibrary
            )

            OemHorizontalAccentDivider()

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                val useSplitLayout = maxWidth >= 740.dp

                if (useSplitLayout) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Left Pane (~42%): Premium OEM Now Playing Console
                        UsbMusicNowPlayingPane(
                            playback = uiState.playback,
                            isFavourite = currentTrack != null && currentTrack.uriString in uiState.favouriteUris,
                            volumeState = volumeState,
                            equalizerState = equalizerState,
                            onPlayPause = onPlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onSeekTo = onSeekTo,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleFavourite = {
                                currentTrack?.let { onToggleFavourite(it.uriString) }
                            },
                            onVolumePercentChange = onVolumePercentChange,
                            onToggleVolumeMute = onToggleVolumeMute,
                            onOpenSoundStudio = onOpenSoundStudio,
                            btState = btState,
                            externalMediaState = externalMediaState,
                            deckMode = deckMode,
                            onSelectDeckMode = { deckMode = it },
                            onExternalPlayPause = onExternalPlayPause,
                            onExternalPrevious = onExternalPrevious,
                            onExternalNext = onExternalNext,
                            onExternalSeekTo = onExternalSeekTo,
                            onExternalToggleShuffle = onExternalToggleShuffle,
                            onExternalCycleRepeat = onExternalCycleRepeat,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            customization = musicPlayerCustomization,
                            onUpdateCustomization = onUpdateMusicPlayerCustomization,
                            onOpenVisualizer = onOpenVisualizer,
                            onQuickSelectPreset = onQuickSelectPreset,
                            onQuickLoadCustomProfile = onQuickLoadCustomProfile,
                            modifier = Modifier.weight(0.42f)
                        )

                        // Right Pane (~58%): 6-Section USB & Local Music Library
                        UsbMusicLibraryPane(
                            uiState = uiState,
                            isBluetoothDeckSelected = deckMode == MusicDeckMode.BLUETOOTH,
                            isBluetoothConnected = btState.connectedDevice != null ||
                                btState.isA2dpActive ||
                                externalMediaState.isActiveSession,
                            onAddFolderClick = onAddFolderClick,
                            onConnectVolumeClick = onConnectVolumeClick,
                            onOpenAudioFileClick = onOpenAudioFileClick,
                            onRefreshUsbClick = onRefreshLibrary,
                            onEnableDemoMode = onEnableDemoMode,
                            onDisableDemoMode = onDisableDemoMode,
                            onRemoveStorageRoot = onRemoveStorageRoot,
                            onSelectSection = onSelectSection,
                            onSelectSourceFilter = { filter ->
                                deckMode = MusicDeckMode.LIBRARY
                                onSelectSourceFilter(filter)
                            },
                            onSelectBluetoothDeck = { deckMode = MusicDeckMode.BLUETOOTH },
                            onSelectGroup = onSelectGroup,
                            onPlayTrack = { track, queue ->
                                deckMode = MusicDeckMode.LIBRARY
                                onPlayTrack(track, queue)
                            },
                            onToggleFavourite = onToggleFavourite,
                            onDismissNotice = onDismissNotice,
                            loadTrackArtwork = loadTrackArtwork,
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UsbMusicNowPlayingPane(
                            playback = uiState.playback,
                            isFavourite = currentTrack != null && currentTrack.uriString in uiState.favouriteUris,
                            volumeState = volumeState,
                            equalizerState = equalizerState,
                            onPlayPause = onPlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onSeekTo = onSeekTo,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onToggleFavourite = {
                                currentTrack?.let { onToggleFavourite(it.uriString) }
                            },
                            onVolumePercentChange = onVolumePercentChange,
                            onToggleVolumeMute = onToggleVolumeMute,
                            onOpenSoundStudio = onOpenSoundStudio,
                            btState = btState,
                            externalMediaState = externalMediaState,
                            deckMode = deckMode,
                            onSelectDeckMode = { deckMode = it },
                            onExternalPlayPause = onExternalPlayPause,
                            onExternalPrevious = onExternalPrevious,
                            onExternalNext = onExternalNext,
                            onExternalSeekTo = onExternalSeekTo,
                            onExternalToggleShuffle = onExternalToggleShuffle,
                            onExternalCycleRepeat = onExternalCycleRepeat,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            customization = musicPlayerCustomization,
                            onUpdateCustomization = onUpdateMusicPlayerCustomization,
                            onOpenVisualizer = onOpenVisualizer,
                            onQuickSelectPreset = onQuickSelectPreset,
                            onQuickLoadCustomProfile = onQuickLoadCustomProfile,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.46f)
                        )

                        UsbMusicLibraryPane(
                            uiState = uiState,
                            isBluetoothDeckSelected = deckMode == MusicDeckMode.BLUETOOTH,
                            isBluetoothConnected = btState.connectedDevice != null ||
                                btState.isA2dpActive ||
                                externalMediaState.isActiveSession,
                            onAddFolderClick = onAddFolderClick,
                            onConnectVolumeClick = onConnectVolumeClick,
                            onOpenAudioFileClick = onOpenAudioFileClick,
                            onRefreshUsbClick = onRefreshLibrary,
                            onEnableDemoMode = onEnableDemoMode,
                            onDisableDemoMode = onDisableDemoMode,
                            onRemoveStorageRoot = onRemoveStorageRoot,
                            onSelectSection = onSelectSection,
                            onSelectSourceFilter = { filter ->
                                deckMode = MusicDeckMode.LIBRARY
                                onSelectSourceFilter(filter)
                            },
                            onSelectBluetoothDeck = { deckMode = MusicDeckMode.BLUETOOTH },
                            onSelectGroup = onSelectGroup,
                            onPlayTrack = { track, queue ->
                                deckMode = MusicDeckMode.LIBRARY
                                onPlayTrack(track, queue)
                            },
                            onToggleFavourite = onToggleFavourite,
                            onDismissNotice = onDismissNotice,
                            loadTrackArtwork = loadTrackArtwork,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.54f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsbMusicHeader(
    systemStatus: SystemStatusState,
    trackCount: Int,
    usbDriveCount: Int,
    isDemoModeActive: Boolean,
    isScanning: Boolean,
    isEqActive: Boolean,
    onBack: () -> Unit,
    onAddFolderClick: () -> Unit,
    onOpenAudioFileClick: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    onRefreshClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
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
                .testTag("usb_music_back_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.cd_back),
                tint = palette.iconPrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(24.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.music_screen_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isDemoModeActive) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = 0.20f))
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("usb_music_header_demo_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.music_demo_mode_badge),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF59E0B)
                        )
                    }
                } else if (usbDriveCount > 0) {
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
                            text = if (usbDriveCount > 1) {
                                stringResource(R.string.music_usb_multi_badge, usbDriveCount)
                            } else {
                                stringResource(R.string.music_usb_badge)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                }
            }
            Text(
                text = if (trackCount > 0) {
                    stringResource(R.string.music_track_count_subtitle, trackCount)
                } else {
                    stringResource(R.string.music_storage_subtitle)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .height(42.dp)
                .testTag("usb_music_add_folder_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.music_action_add_usb),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        OutlinedButton(
            onClick = {
                playUiClick()
                onOpenAudioFileClick()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .height(42.dp)
                .testTag("usb_music_open_file_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                contentDescription = null,
                tint = palette.iconPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.music_action_open_file),
                color = palette.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }

        IconButton(
            onClick = {
                playUiClick()
                onOpenSoundStudio()
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("usb_music_header_eq_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                contentDescription = stringResource(R.string.cd_equalizer_button),
                tint = if (isEqActive) palette.accent else palette.iconPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        OutlinedButton(
            onClick = {
                playUiClick()
                onRefreshClick()
            },
            enabled = !isScanning,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
            modifier = Modifier
                .height(42.dp)
                .testTag("usb_music_refresh_button")
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    color = palette.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = stringResource(R.string.music_refresh_usb_action),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.music_refresh_usb_short),
                color = palette.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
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
private fun UsbMusicLibraryPane(
    uiState: UsbMusicUiState,
    isBluetoothDeckSelected: Boolean,
    isBluetoothConnected: Boolean,
    onAddFolderClick: () -> Unit,
    onConnectVolumeClick: (DetectedUsbAudioVolume) -> Unit,
    onOpenAudioFileClick: () -> Unit,
    onRefreshUsbClick: () -> Unit,
    onEnableDemoMode: () -> Unit,
    onDisableDemoMode: () -> Unit,
    onRemoveStorageRoot: (String) -> Unit,
    onSelectSection: (MusicLibrarySection) -> Unit,
    onSelectSourceFilter: (MusicSourceFilter) -> Unit,
    onSelectBluetoothDeck: () -> Unit,
    onSelectGroup: (String?) -> Unit,
    onPlayTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onDismissNotice: () -> Unit,
    loadTrackArtwork: suspend (String) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Emulator-Only Demo Music Library Active Banner
        if (uiState.isDemoModeActive) {
            DemoModeActiveBanner(
                onExitDemo = {
                    playUiClick()
                    onDisableDemoMode()
                }
            )
        }

        // Playback / USB Removal Error Card
        uiState.playback.playbackError?.let { error ->
            MusicErrorBanner(error = error)
        }

        // Transient USB connect/disconnect notice
        uiState.statusNotice?.let { notice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panelElevated)
                    .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissNotice, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.close(),
                        contentDescription = stringResource(R.string.voice_dismiss),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Multi-USB Pen Drive Quick Connect Row
        val unlinkedUsb = uiState.detectedVolumes.filter { it.isRemovableUsb && !it.isAlreadyLinked }
        if (unlinkedUsb.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(unlinkedUsb, key = { it.id }) { vol ->
                    OemPanelCard(
                        cornerRadius = 14.dp,
                        onClick = { onConnectVolumeClick(vol) },
                        modifier = Modifier.testTag("usb_music_connect_vol_${vol.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.music_usb_detected_title, vol.label),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.music_usb_detected_sub),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6 Music Library Section Tabs
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("usb_music_section_tabs")
        ) {
            items(MusicLibrarySection.entries, key = { it.key }) { section ->
                val selected = uiState.selectedSection == section
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) palette.accent.copy(alpha = 0.22f) else palette.panelTop)
                        .border(
                            width = if (selected) 1.4.dp else 1.dp,
                            color = if (selected) palette.accent else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            playUiClick()
                            onSelectSection(section)
                        }
                        .padding(horizontal = 13.dp)
                        .testTag("usb_music_tab_${section.key}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = sectionIcon(section),
                        contentDescription = null,
                        tint = if (selected) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(sectionTitleRes(section)),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Source Filter Strip (All | USB Drive | Local Device | Bluetooth)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("usb_music_source_filter_row")
        ) {
            items(MusicSourceFilter.entries, key = { it.key }) { filter ->
                val isFilterSelected = !isBluetoothDeckSelected && uiState.sourceFilter == filter
                val filterLabelRes = when (filter) {
                    MusicSourceFilter.ALL -> R.string.music_filter_all
                    MusicSourceFilter.USB_DRIVE -> R.string.music_filter_usb
                    MusicSourceFilter.LOCAL_DEVICE -> R.string.music_filter_local
                }
                val filterTag = when (filter) {
                    MusicSourceFilter.ALL -> "usb_music_filter_all"
                    MusicSourceFilter.USB_DRIVE -> "usb_music_filter_usb"
                    MusicSourceFilter.LOCAL_DEVICE -> "usb_music_filter_local"
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isFilterSelected) palette.accentContainer else palette.buttonSurface.copy(alpha = 0.72f)
                        )
                        .border(
                            width = if (isFilterSelected) 1.2.dp else 1.dp,
                            color = if (isFilterSelected) palette.accent else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            playUiClick()
                            onSelectSourceFilter(filter)
                        }
                        .padding(horizontal = 12.dp)
                        .testTag(filterTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = when (filter) {
                            MusicSourceFilter.ALL -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
                            MusicSourceFilter.USB_DRIVE -> AutoDeckKiaVehicleMediaGlyphs.usb()
                            MusicSourceFilter.LOCAL_DEVICE -> AutoDeckKiaVehicleMediaGlyphs.storage()
                        },
                        contentDescription = null,
                        tint = if (isFilterSelected) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(filterLabelRes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isFilterSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isFilterSelected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }

            // Bluetooth Audio Source Pill
            item(key = "bluetooth") {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isBluetoothDeckSelected) palette.accentContainer else palette.buttonSurface.copy(alpha = 0.72f)
                        )
                        .border(
                            width = if (isBluetoothDeckSelected) 1.2.dp else 1.dp,
                            color = if (isBluetoothDeckSelected) palette.accent else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            playUiClick()
                            onSelectBluetoothDeck()
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("usb_music_filter_bluetooth"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        contentDescription = null,
                        tint = when {
                            isBluetoothDeckSelected -> palette.accent
                            isBluetoothConnected -> Color(0xFF4CD97B)
                            else -> palette.textSecondary
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.music_filter_bluetooth),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isBluetoothDeckSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isBluetoothDeckSelected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Linked USB / Storage Roots Chips
        if (uiState.storageRoots.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(uiState.storageRoots, key = { it.treeUri }) { root ->
                    LinkedMusicRootChip(
                        root = root,
                        onRemove = { onRemoveStorageRoot(root.treeUri) }
                    )
                }
            }
        }

        // Main Library Content Area
        OemPanelCard(
            cornerRadius = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                uiState.isScanning && uiState.allTracks.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                            Text(
                                text = stringResource(R.string.music_scanning_usb),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                uiState.allTracks.isEmpty() -> {
                    UsbMusicEmptyState(
                        isEmulatorEnvironment = uiState.isEmulatorEnvironment,
                        detectedUsb = uiState.detectedVolumes.filter { it.isRemovableUsb },
                        onConnectVolumeClick = onConnectVolumeClick,
                        onEnableDemoMode = onEnableDemoMode,
                        onRefreshUsbClick = onRefreshUsbClick,
                        onAddFolderClick = onAddFolderClick,
                        onOpenAudioFileClick = onOpenAudioFileClick
                    )
                }

                uiState.filteredTracks.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.music_empty_section_songs),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.sourceFilter != MusicSourceFilter.ALL) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onSelectSourceFilter(MusicSourceFilter.ALL)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = stringResource(R.string.music_filter_all),
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    LibrarySectionContent(
                        uiState = uiState,
                        onSelectGroup = onSelectGroup,
                        onPlayTrack = onPlayTrack,
                        onToggleFavourite = onToggleFavourite,
                        loadTrackArtwork = loadTrackArtwork
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySectionContent(
    uiState: UsbMusicUiState,
    onSelectGroup: (String?) -> Unit,
    onPlayTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    onToggleFavourite: (String) -> Unit,
    loadTrackArtwork: suspend (String) -> Bitmap?
) {
    val palette = LocalAutoDeckTheme.current
    val currentUri = uiState.playback.currentTrack?.uriString
    val groupKey = uiState.selectedGroupKey
    val scopedTracks = uiState.filteredTracks

    when (uiState.selectedSection) {
        MusicLibrarySection.ALL_SONGS -> {
            TrackListView(
                tracks = scopedTracks,
                currentTrackUri = currentUri,
                isPlaying = uiState.playback.isPlaying,
                favouriteUris = uiState.favouriteUris,
                onPlayTrack = onPlayTrack,
                onToggleFavourite = onToggleFavourite,
                loadTrackArtwork = loadTrackArtwork,
                emptyMessage = stringResource(R.string.music_empty_section_songs)
            )
        }

        MusicLibrarySection.RECENTLY_PLAYED -> {
            TrackListView(
                tracks = uiState.recentlyPlayedTracks,
                currentTrackUri = currentUri,
                isPlaying = uiState.playback.isPlaying,
                favouriteUris = uiState.favouriteUris,
                onPlayTrack = onPlayTrack,
                onToggleFavourite = onToggleFavourite,
                loadTrackArtwork = loadTrackArtwork,
                emptyMessage = stringResource(R.string.music_empty_section_recent)
            )
        }

        MusicLibrarySection.FAVOURITES -> {
            TrackListView(
                tracks = uiState.favouriteTracks,
                currentTrackUri = currentUri,
                isPlaying = uiState.playback.isPlaying,
                favouriteUris = uiState.favouriteUris,
                onPlayTrack = onPlayTrack,
                onToggleFavourite = onToggleFavourite,
                loadTrackArtwork = loadTrackArtwork,
                emptyMessage = stringResource(R.string.music_empty_section_favourites)
            )
        }

        MusicLibrarySection.FOLDERS -> {
            val folders = uiState.filteredFolders
            if (groupKey == null) {
                FolderGroupList(
                    folders = folders,
                    onSelectFolder = { onSelectGroup(it.folderKey) }
                )
            } else {
                val folderName = folders.firstOrNull { it.folderKey == groupKey }?.displayName ?: "Folder"
                val tracks = scopedTracks.filter { it.folderKey == groupKey }
                GroupDrilldownView(
                    groupTitle = folderName,
                    onBackToGroups = { onSelectGroup(null) },
                    tracks = tracks,
                    currentTrackUri = currentUri,
                    isPlaying = uiState.playback.isPlaying,
                    favouriteUris = uiState.favouriteUris,
                    onPlayTrack = onPlayTrack,
                    onToggleFavourite = onToggleFavourite,
                    loadTrackArtwork = loadTrackArtwork
                )
            }
        }

        MusicLibrarySection.ALBUMS -> {
            val albums = uiState.filteredAlbums
            if (groupKey == null) {
                AlbumGroupList(
                    albums = albums,
                    onSelectAlbum = { onSelectGroup(it.albumKey) }
                )
            } else {
                val albumName = albums.firstOrNull { it.albumKey == groupKey }?.albumName ?: "Album"
                val tracks = scopedTracks.filter { it.album.equals(albumName, ignoreCase = true) }
                GroupDrilldownView(
                    groupTitle = albumName,
                    onBackToGroups = { onSelectGroup(null) },
                    tracks = tracks,
                    currentTrackUri = currentUri,
                    isPlaying = uiState.playback.isPlaying,
                    favouriteUris = uiState.favouriteUris,
                    onPlayTrack = onPlayTrack,
                    onToggleFavourite = onToggleFavourite,
                    loadTrackArtwork = loadTrackArtwork
                )
            }
        }

        MusicLibrarySection.ARTISTS -> {
            val artists = uiState.filteredArtists
            if (groupKey == null) {
                ArtistGroupList(
                    artists = artists,
                    onSelectArtist = { onSelectGroup(it.artistKey) }
                )
            } else {
                val artistName = artists.firstOrNull { it.artistKey == groupKey }?.artistName ?: "Artist"
                val tracks = scopedTracks.filter { it.artist.equals(artistName, ignoreCase = true) }
                GroupDrilldownView(
                    groupTitle = artistName,
                    onBackToGroups = { onSelectGroup(null) },
                    tracks = tracks,
                    currentTrackUri = currentUri,
                    isPlaying = uiState.playback.isPlaying,
                    favouriteUris = uiState.favouriteUris,
                    onPlayTrack = onPlayTrack,
                    onToggleFavourite = onToggleFavourite,
                    loadTrackArtwork = loadTrackArtwork
                )
            }
        }
    }
}

@Composable
private fun GroupDrilldownView(
    groupTitle: String,
    onBackToGroups: () -> Unit,
    tracks: List<UsbAudioTrack>,
    currentTrackUri: String?,
    isPlaying: Boolean,
    favouriteUris: Set<String>,
    onPlayTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    onToggleFavourite: (String) -> Unit,
    loadTrackArtwork: suspend (String) -> Bitmap?
) {
    val palette = LocalAutoDeckTheme.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onBackToGroups)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("usb_music_group_back_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.cd_back),
                tint = palette.accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = groupTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.music_track_count_short, tracks.size),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
        }
        OemHorizontalAccentDivider()
        TrackListView(
            tracks = tracks,
            currentTrackUri = currentTrackUri,
            isPlaying = isPlaying,
            favouriteUris = favouriteUris,
            onPlayTrack = onPlayTrack,
            onToggleFavourite = onToggleFavourite,
            loadTrackArtwork = loadTrackArtwork,
            emptyMessage = stringResource(R.string.music_empty_section_songs)
        )
    }
}

@Composable
private fun FolderGroupList(
    folders: List<MusicFolderGroup>,
    onSelectFolder: (MusicFolderGroup) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    LazyColumn(
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("usb_music_folders_list")
    ) {
        items(folders, key = { it.folderKey }) { folder ->
            GroupRowCard(
                title = folder.displayName,
                subtitle = stringResource(R.string.music_track_count_short, folder.trackCount),
                icon = if (folder.origin == MusicSourceOrigin.USB_DRIVE) AutoDeckKiaVehicleMediaGlyphs.usb() else AutoDeckKiaVehicleMediaGlyphs.folder(),
                testTag = "usb_music_folder_${folder.displayName}",
                onClick = { onSelectFolder(folder) }
            )
        }
    }
}

@Composable
private fun AlbumGroupList(
    albums: List<MusicAlbumGroup>,
    onSelectAlbum: (MusicAlbumGroup) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("usb_music_albums_list")
    ) {
        items(albums, key = { it.albumKey }) { album ->
            GroupRowCard(
                title = album.albumName,
                subtitle = "${album.artistName} • ${stringResource(R.string.music_track_count_short, album.trackCount)}",
                icon = AutoDeckKiaVehicleMediaGlyphs.disc(),
                testTag = "usb_music_album_${album.albumName}",
                onClick = { onSelectAlbum(album) }
            )
        }
    }
}

@Composable
private fun ArtistGroupList(
    artists: List<MusicArtistGroup>,
    onSelectArtist: (MusicArtistGroup) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("usb_music_artists_list")
    ) {
        items(artists, key = { it.artistKey }) { artist ->
            GroupRowCard(
                title = artist.artistName,
                subtitle = stringResource(R.string.music_artist_summary, artist.trackCount, artist.albumCount),
                icon = AutoDeckKiaNavGlyphs.person(),
                testTag = "usb_music_artist_${artist.artistName}",
                onClick = { onSelectArtist(artist) }
            )
        }
    }
}

@Composable
private fun GroupRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelBottom.copy(alpha = 0.72f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .clickable {
                playUiClick()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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

@Composable
private fun TrackListView(
    tracks: List<UsbAudioTrack>,
    currentTrackUri: String?,
    isPlaying: Boolean,
    favouriteUris: Set<String>,
    onPlayTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    onToggleFavourite: (String) -> Unit,
    loadTrackArtwork: suspend (String) -> Bitmap?,
    emptyMessage: String
) {
    val palette = LocalAutoDeckTheme.current
    if (tracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("usb_music_track_list")
    ) {
        items(tracks, key = { it.uriString }) { track ->
            val isActive = track.uriString == currentTrackUri
            val isFav = track.uriString in favouriteUris
            TrackRowItem(
                track = track,
                isActive = isActive,
                isPlaying = isActive && isPlaying,
                isFavourite = isFav,
                loadTrackArtwork = loadTrackArtwork,
                onClick = { onPlayTrack(track, tracks) },
                onToggleFavourite = { onToggleFavourite(track.uriString) }
            )
        }
    }
}

@Composable
private fun TrackRowItem(
    track: UsbAudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavourite: Boolean,
    loadTrackArtwork: suspend (String) -> Bitmap?,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val art by produceState<Bitmap?>(initialValue = null, key1 = track.uriString) {
        value = loadTrackArtwork(track.uriString)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isActive) palette.accent.copy(alpha = 0.16f) else palette.panelBottom.copy(alpha = 0.65f)
            )
            .border(
                width = if (isActive) 1.3.dp else 1.dp,
                color = if (isActive) palette.accent else palette.borderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable {
                playUiClick()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("usb_music_track_${track.title}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
        ) {
            if (art != null) {
                Image(
                    bitmap = art!!.asImageBitmap(),
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                OemAlbumArtPlaceholder()
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isPlaying) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isActive) palette.accent else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (track.isDemoTrack) {
                    Text(
                        text = stringResource(R.string.music_demo_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF59E0B),
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                            .testTag("usb_music_track_demo_badge_${track.title}")
                    )
                } else if (track.origin == MusicSourceOrigin.USB_DRIVE) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                        contentDescription = null,
                        tint = palette.accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(12.dp)
                    )
                } else if (track.origin == MusicSourceOrigin.INTERNAL_STORAGE ||
                    track.origin == MusicSourceOrigin.SINGLE_FILE
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.storage(),
                        contentDescription = null,
                        tint = Color(0xFF4CD97B).copy(alpha = 0.88f),
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (track.durationMs > 0L) {
            Text(
                text = UsbMusicStore.formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }

        IconButton(
            onClick = {
                playUiClick()
                onToggleFavourite()
            },
            modifier = Modifier
                .size(40.dp)
                .testTag("usb_music_fav_${track.title}")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.star(filled = isFavourite),
                contentDescription = stringResource(R.string.music_cd_favourite),
                tint = if (isFavourite) palette.accent else palette.textSecondary.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LinkedMusicRootChip(
    root: MusicStorageRoot,
    onRemove: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panelBottom.copy(alpha = 0.82f))
            .border(
                1.dp,
                if (root.isAvailable) palette.borderSubtle else Color(0xFFFFB74D).copy(alpha = 0.65f),
                RoundedCornerShape(10.dp)
            )
            .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (root.origin == MusicSourceOrigin.USB_DRIVE) AutoDeckKiaVehicleMediaGlyphs.usb() else AutoDeckKiaVehicleMediaGlyphs.storage(),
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
        IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.close(),
                contentDescription = stringResource(R.string.video_cd_remove_folder),
                tint = palette.textSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun MusicErrorBanner(error: UsbMusicPlaybackError) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFFB74D).copy(alpha = 0.16f))
            .border(1.dp, Color(0xFFFFB74D).copy(alpha = 0.60f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("usb_music_error_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (error.isStorageRemoved) AutoDeckKiaVehicleMediaGlyphs.usb() else AutoDeckKiaNavGlyphs.warning(),
            contentDescription = null,
            tint = Color(0xFFFFB74D),
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = error.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = error.detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DemoModeActiveBanner(
    onExitDemo: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val amber = Color(0xFFF59E0B)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(amber.copy(alpha = 0.15f))
            .border(1.dp, amber.copy(alpha = 0.58f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag("usb_music_demo_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
            contentDescription = null,
            tint = amber,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.music_demo_banner_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.music_demo_banner_detail),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onExitDemo,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, amber.copy(alpha = 0.7f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier
                .height(36.dp)
                .testTag("usb_music_exit_demo_button")
        ) {
            Text(
                text = stringResource(R.string.music_demo_exit_action),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun UsbMusicEmptyState(
    isEmulatorEnvironment: Boolean,
    detectedUsb: List<DetectedUsbAudioVolume>,
    onConnectVolumeClick: (DetectedUsbAudioVolume) -> Unit,
    onEnableDemoMode: () -> Unit,
    onRefreshUsbClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    onOpenAudioFileClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val emptyTitle = when {
        detectedUsb.isNotEmpty() -> stringResource(R.string.music_empty_title)
        isEmulatorEnvironment -> stringResource(R.string.music_no_usb_emulator_title)
        else -> stringResource(R.string.music_no_usb_real_title)
    }
    val emptyDetail = when {
        detectedUsb.isNotEmpty() -> stringResource(R.string.music_empty_detail)
        isEmulatorEnvironment -> stringResource(R.string.music_no_usb_emulator_detail)
        else -> stringResource(R.string.music_no_usb_real_detail)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 18.dp)
            .testTag("usb_music_empty_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.16f))
                    .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = emptyTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = emptyDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )

            // Primary Action Row: Emulator Demo Music Library (only on emulator) or Connect Detected USB + Refresh USB Devices
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEmulatorEnvironment) {
                    Button(
                        onClick = {
                            playUiClick()
                            onEnableDemoMode()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("usb_music_demo_library_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.music_demo_library_action),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                detectedUsb.firstOrNull()?.let { firstUsb ->
                    Button(
                        onClick = {
                            playUiClick()
                            onConnectVolumeClick(firstUsb)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("usb_music_empty_connect_usb")
                    ) {
                        Icon(imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.video_connect_usb_action, firstUsb.label))
                    }
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onRefreshUsbClick()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(46.dp)
                        .testTag("usb_music_empty_refresh_usb_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.music_refresh_usb_action),
                        color = palette.textPrimary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Secondary Row: Direct Real Storage Access (Add USB / Folder & Open Audio)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        onAddFolderClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEmulatorEnvironment) palette.buttonSurface else palette.accent,
                        contentColor = if (isEmulatorEnvironment) palette.onButtonSurface else palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("usb_music_empty_add_folder")
                ) {
                    Icon(imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.music_action_add_usb))
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenAudioFileClick()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("usb_music_empty_open_file")
                ) {
                    Text(
                        text = stringResource(R.string.music_action_open_file),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

private fun sectionIcon(section: MusicLibrarySection): ImageVector = when (section) {
    MusicLibrarySection.ALL_SONGS -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    MusicLibrarySection.FOLDERS -> AutoDeckKiaVehicleMediaGlyphs.folder()
    MusicLibrarySection.ALBUMS -> AutoDeckKiaVehicleMediaGlyphs.disc()
    MusicLibrarySection.ARTISTS -> AutoDeckKiaNavGlyphs.person()
    MusicLibrarySection.RECENTLY_PLAYED -> AutoDeckKiaNavGlyphs.history()
    MusicLibrarySection.FAVOURITES -> AutoDeckKiaNavGlyphs.star(filled = true)
}

private fun sectionTitleRes(section: MusicLibrarySection): Int = when (section) {
    MusicLibrarySection.ALL_SONGS -> R.string.music_tab_all_songs
    MusicLibrarySection.FOLDERS -> R.string.music_tab_folders
    MusicLibrarySection.ALBUMS -> R.string.music_tab_albums
    MusicLibrarySection.ARTISTS -> R.string.music_tab_artists
    MusicLibrarySection.RECENTLY_PLAYED -> R.string.music_tab_recently_played
    MusicLibrarySection.FAVOURITES -> R.string.music_tab_favourites
}
