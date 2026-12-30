package com.example.ui.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.connectivity.BluetoothConnectivityState
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.MusicSourceOrigin
import com.example.music.UsbMusicUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * AutoDeck 2.0 Universal Media Centre.
 *
 * Presents FOUR vertical portrait source cards matching AutoDeck's signature Page 1
 * vertical card language so all offline and wireless media sources live in one central hub:
 *  - USB / Pendrive  -> Native USB Music Player
 *  - Bluetooth       -> Native Bluetooth A2DP / Android Auto / Apple CarPlay Audio
 *  - Local Device    -> Native Local Storage Music inside AutoDeck Music Player
 *  - Video Player    -> Native Offline USB / Internal Video Player
 */
@Composable
fun MusicSourceSelectionScreen(
    systemStatus: SystemStatusState,
    usbMusicState: UsbMusicUiState,
    btState: BluetoothConnectivityState,
    externalMediaState: MediaUiState,
    onSelectUsb: () -> Unit,
    onSelectBluetooth: () -> Unit,
    onSelectLocalDevice: () -> Unit = onSelectUsb,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectVideo: () -> Unit = {},
    videoCount: Int = 0,
    usbVideoConnected: Boolean = false,
    mediaErrorNotice: String? = null,
    onOpenMediaLibrary: (() -> Unit)? = null,
    onOpenVisualizer: (() -> Unit)? = null,
    onOpenAmbientStudio: (() -> Unit)? = null,
    onOpenLiquidGlassMedia: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var dismissedPlaybackError by remember(usbMusicState.playback.playbackError, mediaErrorNotice) {
        mutableStateOf(false)
    }

    BackHandler(onBack = onBack)

    // --- Smart Real-Time Source Detection (USB / Pendrive) ---
    val removableDrives = usbMusicState.detectedVolumes.filter { it.isRemovableUsb && it.isMounted }
    val activeUsbRoots = usbMusicState.storageRoots.filter {
        it.isAvailable && it.origin == MusicSourceOrigin.USB_DRIVE
    }
    val usbNowPlaying = usbMusicState.playback.currentTrack?.takeIf {
        it.origin == MusicSourceOrigin.USB_DRIVE || it.isDemoTrack
    }

    val usbConnected = removableDrives.isNotEmpty() || activeUsbRoots.isNotEmpty()
    val usbDemoActive = usbMusicState.isDemoModeActive
    val usbTrackCount = usbMusicState.allTracks.count {
        it.origin == MusicSourceOrigin.USB_DRIVE || it.isDemoTrack
    }
    val usbStatusPillText = when {
        removableDrives.size > 1 -> stringResource(
            R.string.music_source_status_usb_multi,
            removableDrives.size
        )
        removableDrives.size == 1 -> stringResource(
            R.string.music_source_status_usb_connected,
            removableDrives.first().label
        )
        usbDemoActive -> stringResource(R.string.music_source_status_usb_demo_active)
        usbTrackCount > 0 -> stringResource(
            R.string.music_source_status_usb_library,
            usbTrackCount
        )
        else -> stringResource(R.string.music_source_status_usb_not_connected)
    }
    val usbStatusAccent = when {
        removableDrives.isNotEmpty() || (activeUsbRoots.isNotEmpty() && !usbDemoActive) -> Color(0xFF4CD97B)
        usbDemoActive -> Color(0xFFF5A623)
        else -> palette.textSecondary
    }
    val usbDetailText = when {
        usbNowPlaying != null -> {
            val prefix = if (usbNowPlaying.isDemoTrack) "DEMO • " else ""
            val artistPart = usbNowPlaying.artist.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
            "$prefix${usbNowPlaying.title}$artistPart"
        }
        usbConnected -> stringResource(R.string.music_source_usb_desc_connected)
        usbMusicState.isEmulatorEnvironment -> stringResource(R.string.music_source_usb_desc_emulator)
        else -> stringResource(R.string.music_source_usb_desc_empty)
    }
    val isUsbPlayingNow = usbNowPlaying != null && usbMusicState.playback.isPlaying

    // --- Smart Real-Time Source Detection (Bluetooth / Android Auto / Apple CarPlay) ---
    val externalSourceType = MediaSessionBridge.classifyExternalAudioSource(
        mediaState = externalMediaState,
        isBluetoothA2dpActive = btState.isA2dpActive,
        isBluetoothConnected = btState.connectedDevice != null
    )
    val btDeviceName = btState.connectedDevice?.displayName
    val btHasActiveConnection = externalSourceType != ExternalAudioSourceType.NONE

    val btStatusPillText = when (externalSourceType) {
        ExternalAudioSourceType.ANDROID_AUTO -> stringResource(R.string.music_source_status_android_auto)
        ExternalAudioSourceType.APPLE_CARPLAY -> stringResource(R.string.music_source_status_apple_carplay)
        ExternalAudioSourceType.BLUETOOTH_AUDIO -> when {
            !btDeviceName.isNullOrBlank() -> stringResource(
                R.string.music_source_status_bt_connected,
                btDeviceName
            )
            else -> stringResource(R.string.music_source_status_bt_ready)
        }
        ExternalAudioSourceType.NONE -> if (!btState.isEnabled && btState.isSupported) {
            stringResource(R.string.music_source_status_bt_off)
        } else {
            stringResource(R.string.music_source_status_bt_not_connected)
        }
    }
    val btStatusAccent = when (externalSourceType) {
        ExternalAudioSourceType.BLUETOOTH_AUDIO -> Color(0xFF4CD97B)
        ExternalAudioSourceType.ANDROID_AUTO -> palette.accent
        ExternalAudioSourceType.APPLE_CARPLAY -> palette.accent
        ExternalAudioSourceType.NONE -> palette.textSecondary
    }
    val btIcon: ImageVector = when (externalSourceType) {
        ExternalAudioSourceType.ANDROID_AUTO -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
        ExternalAudioSourceType.APPLE_CARPLAY -> AutoDeckKiaVehicleMediaGlyphs.smartphone(filled = true)
        ExternalAudioSourceType.BLUETOOTH_AUDIO -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true)
        ExternalAudioSourceType.NONE -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = false)
    }
    val btDetailText = when {
        btHasActiveConnection && externalMediaState.isActiveSession && externalMediaState.hasTrackMetadata -> {
            val artistPart = externalMediaState.artistName.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
            "${externalMediaState.trackTitle}$artistPart"
        }
        externalSourceType == ExternalAudioSourceType.ANDROID_AUTO ->
            stringResource(R.string.music_source_bt_desc_aa)
        externalSourceType == ExternalAudioSourceType.APPLE_CARPLAY ->
            stringResource(R.string.music_source_bt_desc_carplay)
        externalSourceType == ExternalAudioSourceType.BLUETOOTH_AUDIO ->
            stringResource(R.string.music_source_bt_desc_connected)
        else -> stringResource(R.string.music_source_bt_desc_empty)
    }
    val isBtPlayingNow = btHasActiveConnection && externalMediaState.isActiveSession && externalMediaState.isPlaying

    // --- Smart Real-Time Source Detection (Local Device Storage) ---
    val localTracksCount = usbMusicState.localTrackCount
    val localNowPlaying = usbMusicState.playback.currentTrack?.takeIf {
        it.origin == MusicSourceOrigin.INTERNAL_STORAGE || it.origin == MusicSourceOrigin.SINGLE_FILE
    }
    val localStatusPillText = if (localTracksCount > 0) {
        stringResource(R.string.music_source_status_local_songs, localTracksCount)
    } else {
        stringResource(R.string.music_source_status_local_ready)
    }
    val localStatusAccent = if (localTracksCount > 0) Color(0xFF4CD97B) else palette.accent
    val localDetailText = if (localNowPlaying != null) {
        val artistPart = localNowPlaying.artist.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
        "${localNowPlaying.title}$artistPart"
    } else {
        stringResource(R.string.music_source_local_desc)
    }
    val isLocalPlayingNow = localNowPlaying != null && usbMusicState.playback.isPlaying

    // --- Smart Real-Time Source Detection (Video Player) ---
    val videoStatusPillText = when {
        usbVideoConnected && videoCount > 0 -> stringResource(R.string.music_source_status_video_usb, videoCount)
        videoCount > 0 -> stringResource(R.string.music_source_status_video_ready, videoCount)
        usbConnected -> stringResource(R.string.music_source_status_video_usb_ready, removableDrives.firstOrNull()?.label ?: "USB")
        else -> stringResource(R.string.music_source_status_video_empty)
    }
    val videoStatusAccent = if (videoCount > 0 || usbVideoConnected) Color(0xFF4CD97B) else palette.accent
    val videoDetailText = if (usbConnected || usbVideoConnected) {
        stringResource(R.string.music_source_video_desc_usb)
    } else {
        stringResource(R.string.music_source_video_desc)
    }

    val usbPlaybackErrorText = usbMusicState.playback.playbackError?.let { err ->
        listOf(err.title, err.detail).filter { it.isNotBlank() }.joinToString(": ")
    }
    val activeErrorBanner = if (!dismissedPlaybackError) {
        mediaErrorNotice?.takeIf { it.isNotBlank() }
            ?: usbPlaybackErrorText?.takeIf { it.isNotBlank() }
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("music_source_selection_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
        ) {
            MusicSourceHeaderBar(
                systemStatus = systemStatus,
                onBack = {
                    playUiClick()
                    onBack()
                },
                onOpenMediaLibrary = onOpenMediaLibrary?.let { cb ->
                    {
                        playUiClick()
                        cb()
                    }
                },
                onOpenVisualizer = onOpenVisualizer?.let { cb ->
                    {
                        playUiClick()
                        cb()
                    }
                },
                onOpenAmbientStudio = onOpenAmbientStudio?.let { cb ->
                    {
                        playUiClick()
                        cb()
                    }
                },
                onOpenLiquidGlassMedia = onOpenLiquidGlassMedia?.let { cb ->
                    {
                        playUiClick()
                        cb()
                    }
                }
            )

            OemHorizontalAccentDivider()

            if (activeErrorBanner != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.errorCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .testTag("media_hub_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.warning(),
                            contentDescription = null,
                            tint = palette.errorCoral,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = activeErrorBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = { dismissedPlaybackError = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Dismiss", color = palette.errorCoral)
                        }
                    }
                }
            }

            // Main Centered Stage: Four Vertical Portrait Cards (USB | Bluetooth | Local Device | Video Player)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                val isWide = maxWidth >= 760.dp
                if (isWide) {
                    val cardGap = 16.dp
                    val cardHeight = maxHeight.coerceAtMost(470.dp).coerceAtLeast(180.dp)
                        .coerceAtMost(maxHeight)
                    val maxQuadWidth = ((maxWidth - cardGap * 3) / 4f).coerceAtLeast(150.dp)
                    val idealPortraitWidth = (cardHeight * 0.62f).coerceIn(170.dp, 285.dp)
                    val cardWidth = minOf(idealPortraitWidth, maxQuadWidth, cardHeight * 0.85f)
                    val isCompactCard = cardHeight < 360.dp || cardWidth < 225.dp

                    Row(
                        modifier = Modifier.testTag("music_source_cards_row"),
                        horizontalArrangement = Arrangement.spacedBy(cardGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VerticalMusicSourceCard(
                            title = stringResource(R.string.music_source_usb_title),
                            statusText = usbStatusPillText,
                            statusColor = usbStatusAccent,
                            detailText = usbDetailText,
                            ctaLabel = stringResource(R.string.music_source_usb_cta),
                            icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                            isHighlighted = usbConnected || usbDemoActive,
                            isPlayingNow = isUsbPlayingNow,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            isCompact = isCompactCard,
                            cardTag = "music_source_card_usb",
                            statusTag = "music_source_usb_status",
                            onClick = {
                                playUiClick()
                                onSelectUsb()
                            }
                        )

                        VerticalMusicSourceCard(
                            title = stringResource(R.string.music_source_bluetooth_title),
                            statusText = btStatusPillText,
                            statusColor = btStatusAccent,
                            detailText = btDetailText,
                            ctaLabel = stringResource(R.string.music_source_bt_cta),
                            icon = btIcon,
                            isHighlighted = btHasActiveConnection,
                            isPlayingNow = isBtPlayingNow,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            isCompact = isCompactCard,
                            cardTag = "music_source_card_bluetooth",
                            statusTag = "music_source_bluetooth_status",
                            onClick = {
                                playUiClick()
                                onSelectBluetooth()
                            }
                        )

                        VerticalMusicSourceCard(
                            title = stringResource(R.string.music_source_local_title),
                            statusText = localStatusPillText,
                            statusColor = localStatusAccent,
                            detailText = localDetailText,
                            ctaLabel = stringResource(R.string.music_source_local_cta),
                            icon = AutoDeckKiaVehicleMediaGlyphs.smartphone(),
                            isHighlighted = localTracksCount > 0 || isLocalPlayingNow,
                            isPlayingNow = isLocalPlayingNow,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            isCompact = isCompactCard,
                            cardTag = "music_source_card_local",
                            statusTag = "music_source_local_status",
                            onClick = {
                                playUiClick()
                                onSelectLocalDevice()
                            }
                        )

                        VerticalMusicSourceCard(
                            title = stringResource(R.string.music_source_video_title),
                            statusText = videoStatusPillText,
                            statusColor = videoStatusAccent,
                            detailText = videoDetailText,
                            ctaLabel = stringResource(R.string.music_source_video_cta),
                            icon = AutoDeckKiaVehicleMediaGlyphs.video(),
                            isHighlighted = videoCount > 0 || usbVideoConnected,
                            isPlayingNow = false,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            isCompact = isCompactCard,
                            cardTag = "music_source_card_video",
                            statusTag = "music_source_video_status",
                            onClick = {
                                playUiClick()
                                onSelectVideo()
                            }
                        )
                    }
                } else {
                    val cardGap = 10.dp
                    val halfHeight = ((maxHeight - cardGap) / 2f).coerceAtLeast(120.dp)
                    val rowHeight = halfHeight.coerceAtMost(280.dp)
                    val cardWidth = ((maxWidth - cardGap) / 2f).coerceAtMost(rowHeight * 0.85f)
                    Column(
                        modifier = Modifier.testTag("music_source_cards_row"),
                        verticalArrangement = Arrangement.spacedBy(cardGap),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(cardGap)) {
                            VerticalMusicSourceCard(
                                title = stringResource(R.string.music_source_usb_title),
                                statusText = usbStatusPillText,
                                statusColor = usbStatusAccent,
                                detailText = usbDetailText,
                                ctaLabel = stringResource(R.string.music_source_usb_cta),
                                icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                                isHighlighted = usbConnected || usbDemoActive,
                                isPlayingNow = isUsbPlayingNow,
                                cardWidth = cardWidth,
                                cardHeight = rowHeight,
                                isCompact = true,
                                cardTag = "music_source_card_usb",
                                statusTag = "music_source_usb_status",
                                onClick = {
                                    playUiClick()
                                    onSelectUsb()
                                }
                            )
                            VerticalMusicSourceCard(
                                title = stringResource(R.string.music_source_bluetooth_title),
                                statusText = btStatusPillText,
                                statusColor = btStatusAccent,
                                detailText = btDetailText,
                                ctaLabel = stringResource(R.string.music_source_bt_cta),
                                icon = btIcon,
                                isHighlighted = btHasActiveConnection,
                                isPlayingNow = isBtPlayingNow,
                                cardWidth = cardWidth,
                                cardHeight = rowHeight,
                                isCompact = true,
                                cardTag = "music_source_card_bluetooth",
                                statusTag = "music_source_bluetooth_status",
                                onClick = {
                                    playUiClick()
                                    onSelectBluetooth()
                                }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(cardGap)) {
                            VerticalMusicSourceCard(
                                title = stringResource(R.string.music_source_local_title),
                                statusText = localStatusPillText,
                                statusColor = localStatusAccent,
                                detailText = localDetailText,
                                ctaLabel = stringResource(R.string.music_source_local_cta),
                                icon = AutoDeckKiaVehicleMediaGlyphs.smartphone(),
                                isHighlighted = localTracksCount > 0 || isLocalPlayingNow,
                                isPlayingNow = isLocalPlayingNow,
                                cardWidth = cardWidth,
                                cardHeight = rowHeight,
                                isCompact = true,
                                cardTag = "music_source_card_local",
                                statusTag = "music_source_local_status",
                                onClick = {
                                    playUiClick()
                                    onSelectLocalDevice()
                                }
                            )
                            VerticalMusicSourceCard(
                                title = stringResource(R.string.music_source_video_title),
                                statusText = videoStatusPillText,
                                statusColor = videoStatusAccent,
                                detailText = videoDetailText,
                                ctaLabel = stringResource(R.string.music_source_video_cta),
                                icon = AutoDeckKiaVehicleMediaGlyphs.video(),
                                isHighlighted = videoCount > 0 || usbVideoConnected,
                                isPlayingNow = false,
                                cardWidth = cardWidth,
                                cardHeight = rowHeight,
                                isCompact = true,
                                cardTag = "music_source_card_video",
                                statusTag = "music_source_video_status",
                                onClick = {
                                    playUiClick()
                                    onSelectVideo()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicSourceHeaderBar(
    systemStatus: SystemStatusState,
    onBack: () -> Unit,
    onOpenMediaLibrary: (() -> Unit)? = null,
    onOpenVisualizer: (() -> Unit)? = null,
    onOpenAmbientStudio: (() -> Unit)? = null,
    onOpenLiquidGlassMedia: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val useSingleRow = maxWidth >= 900.dp
        val isTightDesktop = maxWidth < 1120.dp
        val pillHPad = if (isTightDesktop) 10.dp else 12.dp
        val pillGap = if (isTightDesktop) 8.dp else 10.dp

        val actionButtons: @Composable () -> Unit = {
            if (onOpenLiquidGlassMedia != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accent,
                    onClick = onOpenLiquidGlassMedia,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_source_liquid_glass_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = pillHPad, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                            contentDescription = stringResource(R.string.liquid_media_open_cta),
                            tint = palette.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.liquid_media_short_label),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.onAccent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onOpenVisualizer != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accentContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    onClick = onOpenVisualizer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_source_visualizer_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = pillHPad, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                            contentDescription = stringResource(R.string.cd_visualizer_button),
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.visualizer_short),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (onOpenAmbientStudio != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.buttonSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    onClick = onOpenAmbientStudio,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_source_ambient_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = pillHPad, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.headphones(filled = true),
                            contentDescription = stringResource(R.string.cd_ambient_sound_studio_button),
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.ambient_sound_studio_short),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (onOpenMediaLibrary != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accentContainer,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    onClick = onOpenMediaLibrary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("music_source_library_manager_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = pillHPad, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.media_lib_short),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        val clockBlock: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = systemStatus.formattedTime,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = systemStatus.formattedDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        val titleBlock: @Composable (Modifier) -> Unit = { titleModifier ->
            Row(
                modifier = titleModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isTightDesktop) 10.dp else 12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(palette.buttonSurface.copy(alpha = 0.85f))
                        .border(1.dp, palette.borderSubtle, CircleShape)
                        .testTag("music_source_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(if (isTightDesktop) 40.dp else 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accent.copy(alpha = 0.16f))
                        .border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(12.dp)),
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
                        text = stringResource(R.string.music_source_screen_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = if (isTightDesktop) 20.sp else 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.music_source_screen_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (useSingleRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isTightDesktop) 16.dp else 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                titleBlock(Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(pillGap)
                ) {
                    actionButtons()
                    clockBlock()
                }
            }
        } else {
            val hasActions = onOpenLiquidGlassMedia != null ||
                onOpenVisualizer != null ||
                onOpenAmbientStudio != null ||
                onOpenMediaLibrary != null
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    titleBlock(Modifier.weight(1f))
                    clockBlock()
                }
                if (hasActions) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(pillGap)
                    ) {
                        actionButtons()
                    }
                }
            }
        }
    }
}

/**
 * Large vertical OEM AutoDeck source card matching Page 1's signature vertical card geometry,
 * bevel border, elevated glass-panel surface, centered luminous emblem, and bold typography.
 */
@Composable
private fun VerticalMusicSourceCard(
    title: String,
    statusText: String,
    statusColor: Color,
    detailText: String,
    ctaLabel: String,
    icon: ImageVector,
    isHighlighted: Boolean,
    isPlayingNow: Boolean,
    cardWidth: Dp,
    cardHeight: Dp,
    isCompact: Boolean,
    cardTag: String,
    statusTag: String,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val emblemOuterSize = if (isCompact) 84.dp else 112.dp
    val iconSize = if (isCompact) 42.dp else 56.dp

    OemPanelCard(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .then(
                if (isHighlighted) {
                    Modifier.border(
                        BorderStroke(1.4.dp, statusColor.copy(alpha = 0.55f)),
                        RoundedCornerShape(18.dp)
                    )
                } else {
                    Modifier
                }
            )
            .testTag(cardTag),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isCompact) 16.dp else 22.dp,
                    vertical = if (isCompact) 16.dp else 22.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Live Availability / Connection Status Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(
                        BorderStroke(1.dp, statusColor.copy(alpha = 0.42f)),
                        RoundedCornerShape(999.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag(statusTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isPlayingNow) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Center Hero Emblem + Title + Live Info
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(emblemOuterSize)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    (if (isHighlighted) statusColor else palette.accent).copy(alpha = 0.22f),
                                    palette.panelElevated.copy(alpha = 0.55f)
                                )
                            )
                        )
                        .border(
                            BorderStroke(
                                width = if (isHighlighted) 1.6.dp else 1.2.dp,
                                color = if (isHighlighted) {
                                    statusColor.copy(alpha = 0.65f)
                                } else {
                                    palette.accent.copy(alpha = 0.45f)
                                }
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (isHighlighted) palette.iconPrimary else palette.accent,
                        modifier = Modifier.size(iconSize)
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 20.dp))

                Text(
                    text = title,
                    style = if (isCompact) {
                        MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp
                        )
                    } else {
                        MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 24.sp
                        )
                    },
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = if (isCompact) 12.sp else 14.sp,
                        lineHeight = if (isCompact) 16.sp else 20.sp
                    ),
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom Action Bar inside the vertical card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accent.copy(alpha = if (isHighlighted) 0.18f else 0.11f))
                    .border(
                        BorderStroke(1.dp, palette.accent.copy(alpha = if (isHighlighted) 0.50f else 0.28f)),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = if (isCompact) 9.dp else 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
