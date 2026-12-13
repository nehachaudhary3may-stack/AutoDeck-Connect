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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.music.UsbMusicUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * AutoDeck 2.0 OEM Music Source Selection Screen.
 *
 * Presents exactly TWO large vertical portrait cards matching AutoDeck's signature Page 1
 * vertical card language so both USB Music and Bluetooth Music coexist harmoniously:
 *  - USB / Pendrive  -> Native USB Music Player (with Emulator Demo Music Library when on emulator)
 *  - Bluetooth       -> Native Bluetooth A2DP / Android Auto / Apple CarPlay Music Player
 */
@Composable
fun MusicSourceSelectionScreen(
    systemStatus: SystemStatusState,
    usbMusicState: UsbMusicUiState,
    btState: BluetoothConnectivityState,
    externalMediaState: MediaUiState,
    onSelectUsb: () -> Unit,
    onSelectBluetooth: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    // --- Smart Real-Time Source Detection (USB / Pendrive) ---
    val removableDrives = usbMusicState.detectedVolumes.filter { it.isRemovableUsb && it.isMounted }
    val activeUsbRoots = usbMusicState.storageRoots.filter { it.isAvailable }
    val usbNowPlaying = usbMusicState.playback.currentTrack

    val usbConnected = removableDrives.isNotEmpty() || activeUsbRoots.isNotEmpty()
    val usbDemoActive = usbMusicState.isDemoModeActive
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
        usbMusicState.allTracks.isNotEmpty() -> stringResource(
            R.string.music_source_status_usb_library,
            usbMusicState.allTracks.size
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
        ExternalAudioSourceType.ANDROID_AUTO -> Icons.Rounded.DirectionsCar
        ExternalAudioSourceType.APPLE_CARPLAY -> Icons.Rounded.PhoneIphone
        ExternalAudioSourceType.BLUETOOTH_AUDIO -> Icons.Rounded.BluetoothAudio
        ExternalAudioSourceType.NONE -> if (!btState.isEnabled && btState.isSupported) {
            Icons.Rounded.BluetoothDisabled
        } else {
            Icons.Rounded.BluetoothAudio
        }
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
        ) {
            // Top OEM Header matching AutoDeck 2.0 sub-screens
            MusicSourceHeaderBar(
                systemStatus = systemStatus,
                onBack = {
                    playUiClick()
                    onBack()
                }
            )

            OemHorizontalAccentDivider()

            // Main Centered Stage: Exactly TWO Large Vertical Portrait Cards
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                val cardGap = if (maxWidth < 680.dp) 18.dp else 28.dp
                // Enforce strict vertical portrait card proportions (height > width) matching Page 1 cards
                val cardHeight = maxHeight.coerceIn(280.dp, 500.dp)
                val maxPairCardWidth = ((maxWidth - cardGap) / 2f).coerceAtLeast(150.dp)
                val idealPortraitWidth = (cardHeight * 0.72f).coerceIn(190.dp, 340.dp)
                val cardWidth = minOf(idealPortraitWidth, maxPairCardWidth)
                val isCompactCard = cardHeight < 360.dp || cardWidth < 230.dp

                Row(
                    modifier = Modifier.testTag("music_source_cards_row"),
                    horizontalArrangement = Arrangement.spacedBy(cardGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // VERTICAL CARD 1: USB / Pendrive
                    VerticalMusicSourceCard(
                        title = stringResource(R.string.music_source_usb_title),
                        statusText = usbStatusPillText,
                        statusColor = usbStatusAccent,
                        detailText = usbDetailText,
                        ctaLabel = stringResource(R.string.music_source_usb_cta),
                        icon = Icons.Rounded.Usb,
                        isHighlighted = usbConnected || usbDemoActive,
                        isPlayingNow = isUsbPlayingNow,
                        cardWidth = cardWidth,
                        cardHeight = cardHeight,
                        isCompact = isCompactCard,
                        cardTag = "music_source_card_usb",
                        statusTag = "music_source_usb_status",
                        onClick = onSelectUsb
                    )

                    // VERTICAL CARD 2: Bluetooth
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
                        onClick = onSelectBluetooth
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicSourceHeaderBar(
    systemStatus: SystemStatusState,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accent.copy(alpha = 0.16f))
                    .border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.music_source_screen_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp
                    ),
                    color = palette.textPrimary
                )
                Text(
                    text = stringResource(R.string.music_source_screen_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = systemStatus.formattedTime,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            Text(
                text = systemStatus.formattedDate,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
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
                        imageVector = Icons.Rounded.GraphicEq,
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
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
