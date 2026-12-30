package com.example.ui.music

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.music.UsbMusicPlaybackState
import com.example.music.UsbMusicStore
import com.example.system.LocalUiSoundFeedback
import com.example.system.VolumeUiState
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.roundToInt

/**
 * Premium OEM-inspired Now Playing console for AutoDeck 2.0.
 *
 * Presents hero album artwork with ambient halo, song title, artist, album,
 * explicit Playback Source Indicator (USB / Local Storage / Bluetooth / Demo),
 * interactive seek bar, Shuffle, Previous, Play/Pause, Next, Repeat (Off/All/One),
 * real system media volume control, and Advanced Sound Studio 2.0 DSP integration.
 */
@Composable
fun UsbMusicNowPlayingPane(
    playback: UsbMusicPlaybackState,
    isFavourite: Boolean,
    volumeState: VolumeUiState,
    equalizerState: EqualizerUiState,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavourite: () -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    modifier: Modifier = Modifier,
    btState: BluetoothConnectivityState = BluetoothConnectivityState(),
    externalMediaState: MediaUiState = MediaUiState(),
    deckMode: MusicDeckMode = MusicDeckMode.LIBRARY,
    onSelectDeckMode: (MusicDeckMode) -> Unit = {},
    onExternalPlayPause: () -> Unit = {},
    onExternalPrevious: () -> Unit = {},
    onExternalNext: () -> Unit = {},
    onExternalSeekTo: (Long) -> Unit = {},
    onExternalToggleShuffle: () -> Unit = {},
    onExternalCycleRepeat: () -> Unit = {},
    onOpenBluetoothSettings: () -> Unit = {},
    customization: MusicPlayerCustomization = MusicPlayerCustomization(),
    onUpdateCustomization: (MusicPlayerCustomization) -> Unit = {},
    onOpenVisualizer: (() -> Unit)? = null,
    onQuickSelectPreset: ((com.example.audio.SoundPreset) -> Unit)? = null,
    onQuickLoadCustomProfile: ((com.example.audio.CustomEqualizerProfile) -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val presentation = resolveNowPlayingPresentation(
        deckMode = deckMode,
        playback = playback,
        isFavourite = isFavourite,
        btState = btState,
        externalMediaState = externalMediaState,
        usbPillLabel = stringResource(R.string.music_source_usb_pill),
        localPillLabel = stringResource(R.string.music_source_local_pill),
        btPillLabel = stringResource(R.string.music_source_bt_pill),
        demoPillLabel = stringResource(R.string.music_source_demo_pill),
        readyPillLabel = stringResource(R.string.music_source_ready_pill),
        noTrackTitle = stringResource(R.string.music_no_track_selected),
        selectSongHint = stringResource(R.string.music_select_song_hint),
        unknownAlbumLabel = stringResource(R.string.music_unknown_album),
        btStreamAlbumLabel = stringResource(R.string.music_bt_stream_album),
        btConnectedWaitingLabel = stringResource(R.string.music_bt_connected_waiting),
        btDisconnectedTitle = stringResource(R.string.music_bt_disconnected_title),
        btDisconnectedHint = stringResource(R.string.music_bt_disconnected_hint),
        androidAutoLabel = stringResource(R.string.bt_music_source_android_auto),
        appleCarPlayLabel = stringResource(R.string.bt_music_source_apple_carplay)
    )

    val isBtDeck = presentation.deckMode == MusicDeckMode.BLUETOOTH
    val activePlayPause = if (isBtDeck) onExternalPlayPause else onPlayPause
    val activePrevious = if (isBtDeck) onExternalPrevious else onPrevious
    val activeNext = if (isBtDeck) onExternalNext else onNext
    val activeSeekTo = if (isBtDeck) onExternalSeekTo else onSeekTo
    val activeToggleShuffle = if (isBtDeck) onExternalToggleShuffle else onToggleShuffle
    val activeCycleRepeat = if (isBtDeck) onExternalCycleRepeat else onCycleRepeat

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableFloatStateOf(presentation.positionMs.toFloat()) }
    var showDesignPicker by remember { mutableStateOf(false) }
    var showQuickProfilePicker by remember { mutableStateOf(false) }

    LaunchedEffect(presentation.positionMs, isScrubbing, presentation.deckMode) {
        if (!isScrubbing) {
            scrubMs = presentation.positionMs.toFloat()
        }
    }

    OemPanelCard(
        cornerRadius = 22.dp,
        modifier = modifier
            .fillMaxHeight()
            .testTag("usb_music_now_playing_pane")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = if (presentation.isPlaying) 0.08f else 0.03f),
                            palette.panelBottom.copy(alpha = 0.0f)
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            val paneMaxWidth = maxWidth
            val useHeroVerticalStage = maxHeight >= 455.dp
            val heroArtSize = when {
                maxHeight >= 590.dp -> minOf(paneMaxWidth * 0.38f, maxHeight * 0.25f).coerceIn(112.dp, 156.dp)
                maxHeight >= 490.dp -> minOf(paneMaxWidth * 0.34f, maxHeight * 0.22f).coerceIn(96.dp, 132.dp)
                else -> minOf(paneMaxWidth * 0.28f, maxHeight * 0.19f).coerceIn(76.dp, 108.dp)
            }
            val compactArtSize = (maxHeight * 0.28f).coerceIn(68.dp, 100.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Playback Source Indicator, Source Switch Pill & Music Design Studio Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PlaybackSourceIndicatorBar(
                            presentation = presentation,
                            onToggleDeckMode = {
                                val nextMode = if (deckMode == MusicDeckMode.BLUETOOTH) {
                                    MusicDeckMode.LIBRARY
                                } else {
                                    MusicDeckMode.BLUETOOTH
                                }
                                onSelectDeckMode(nextMode)
                            }
                        )
                    }
                    androidx.compose.material3.Surface(
                        onClick = {
                            playUiClick()
                            showDesignPicker = true
                        },
                        shape = RoundedCornerShape(50),
                        color = palette.accentContainer.copy(alpha = 0.72f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_design_studio_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.palette(),
                                contentDescription = stringResource(R.string.music_design_picker_title),
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.music_design_picker_button),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                maxLines = 1
                            )
                        }
                    }

                    if (onOpenVisualizer != null) {
                        androidx.compose.material3.Surface(
                            onClick = {
                                playUiClick()
                                onOpenVisualizer()
                            },
                            shape = RoundedCornerShape(50),
                            color = palette.accentContainer.copy(alpha = 0.72f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("music_now_playing_visualizer_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                                    contentDescription = stringResource(R.string.cd_visualizer_button),
                                    tint = palette.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.visualizer_short),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 2. Hero Artwork + Metadata rendered via selected Music Player Studio design
                if (presentation.isBluetoothDisconnected) {
                    BluetoothDisconnectedHeroCard(
                        onOpenBluetoothSettings = onOpenBluetoothSettings
                    )
                } else {
                    val targetArtSize = if (useHeroVerticalStage) heroArtSize else compactArtSize
                    MusicDesignHeroSection(
                        presentation = presentation,
                        customization = customization,
                        artworkSize = targetArtSize,
                        onToggleFavourite = {
                            playUiClick()
                            onToggleFavourite()
                        }
                    )
                }

                // 3. Seekable Progress Bar & Tabular Timestamps
                NowPlayingProgressSection(
                    presentation = presentation,
                    scrubMs = scrubMs,
                    onScrubChange = { value ->
                        isScrubbing = true
                        scrubMs = value
                    },
                    onScrubFinish = {
                        isScrubbing = false
                        activeSeekTo(scrubMs.toLong())
                    }
                )

                // 4. Tactile OEM Transport Controls: Shuffle | Prev | Play/Pause | Next | Repeat
                NowPlayingTransportRow(
                    presentation = presentation,
                    enabled = !presentation.isBluetoothDisconnected,
                    onToggleShuffle = {
                        playUiClick()
                        activeToggleShuffle()
                    },
                    onPrevious = {
                        playUiClick()
                        activePrevious()
                    },
                    onPlayPause = {
                        playUiClick()
                        activePlayPause()
                    },
                    onNext = {
                        playUiClick()
                        activeNext()
                    },
                    onCycleRepeat = {
                        playUiClick()
                        activeCycleRepeat()
                    }
                )

                // 5. Volume Slider + Sound Studio 2.0 DSP Chip
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                playUiClick()
                                onToggleVolumeMute()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("usb_music_volume_mute_button")
                        ) {
                            Icon(
                                imageVector = if (volumeState.isMuted || volumeState.volumePercent == 0) {
                                    AutoDeckKiaVehicleMediaGlyphs.volume(muted = true)
                                } else {
                                    AutoDeckKiaVehicleMediaGlyphs.volume(muted = false)
                                },
                                contentDescription = stringResource(R.string.cd_volume_mute),
                                tint = palette.iconPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Slider(
                            value = volumeState.volumePercent.toFloat(),
                            onValueChange = { onVolumePercentChange(it.roundToInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.borderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .testTag("usb_music_volume_slider")
                        )

                        Text(
                            text = "${volumeState.volumePercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary,
                            modifier = Modifier.width(38.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SoundStudioStatusChip(
                                equalizerState = equalizerState,
                                onClick = {
                                    playUiClick()
                                    onOpenSoundStudio()
                                }
                            )
                        }
                        if (onQuickSelectPreset != null) {
                            androidx.compose.material3.Surface(
                                onClick = {
                                    playUiClick()
                                    showQuickProfilePicker = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.accentContainer.copy(alpha = 0.65f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, palette.accent.copy(alpha = 0.50f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("music_audio_profiles_quick_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.audio_profiles_button),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDesignPicker) {
        MusicPlayerDesignPickerDialog(
            customization = customization,
            onUpdateCustomization = onUpdateCustomization,
            onDismiss = { showDesignPicker = false }
        )
    }

    if (showQuickProfilePicker && onQuickSelectPreset != null) {
        com.example.ui.equalizer.AudioProfileQuickPickerDialog(
            uiState = equalizerState,
            onSelectPreset = onQuickSelectPreset,
            onLoadCustomProfile = { profile -> onQuickLoadCustomProfile?.invoke(profile) },
            onOpenSoundStudio = onOpenSoundStudio,
            onDismiss = { showQuickProfilePicker = false }
        )
    }
}

@Composable
private fun TrackMetadataHeaderRow(
    presentation: NowPlayingDeckPresentation,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = presentation.title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("usb_now_playing_title")
            )

            Text(
                text = presentation.artist,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("usb_now_playing_artist")
            )

            if (presentation.album.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.disc(),
                        contentDescription = null,
                        tint = palette.accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = presentation.album,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("usb_now_playing_album")
                    )
                    if (presentation.formatTag.isNotBlank()) {
                        Text(
                            text = presentation.formatTag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = palette.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.accent.copy(alpha = 0.14f))
                                .border(
                                    width = 0.8.dp,
                                    color = palette.accent.copy(alpha = 0.40f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .testTag("usb_now_playing_format_badge")
                        )
                    }
                }
            }
        }

        if (presentation.canFavourite) {
            IconButton(
                onClick = onToggleFavourite,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_now_playing_favourite_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.star(filled = presentation.isFavourite),
                    contentDescription = stringResource(R.string.music_cd_favourite),
                    tint = if (presentation.isFavourite) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingProgressSection(
    presentation: NowPlayingDeckPresentation,
    scrubMs: Float,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val effectiveDuration = presentation.durationMs.coerceAtLeast(1L)
    val sliderValue = if (presentation.canSeek) {
        scrubMs.coerceIn(0f, effectiveDuration.toFloat())
    } else {
        0f
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Slider(
            value = sliderValue,
            onValueChange = { value ->
                if (presentation.canSeek) {
                    onScrubChange(value)
                }
            },
            onValueChangeFinished = {
                if (presentation.canSeek) {
                    onScrubFinish()
                }
            },
            valueRange = 0f..effectiveDuration.toFloat(),
            enabled = presentation.canSeek,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.borderSubtle,
                disabledThumbColor = palette.textSecondary.copy(alpha = 0.45f),
                disabledActiveTrackColor = palette.accent.copy(alpha = 0.30f),
                disabledInactiveTrackColor = palette.borderSubtle.copy(alpha = 0.65f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag("usb_music_seek_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = UsbMusicStore.formatDuration(sliderValue.toLong()),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                modifier = Modifier.testTag("usb_music_elapsed_text")
            )
            Text(
                text = UsbMusicStore.formatDuration(presentation.durationMs),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary,
                modifier = Modifier.testTag("usb_music_duration_text")
            )
        }
    }
}

@Composable
private fun NowPlayingTransportRow(
    presentation: NowPlayingDeckPresentation,
    enabled: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "oem_play_pause_scale"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        // Shuffle Button + Active Indicator Dot
        Box(contentAlignment = Alignment.BottomCenter) {
            IconButton(
                onClick = onToggleShuffle,
                enabled = enabled,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_music_shuffle_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.shuffle(active = presentation.shuffleEnabled),
                    contentDescription = stringResource(R.string.cd_shuffle),
                    tint = when {
                        !enabled -> palette.textSecondary.copy(alpha = 0.45f)
                        presentation.shuffleEnabled -> palette.accent
                        else -> palette.textSecondary
                    },
                    modifier = Modifier.size(23.dp)
                )
            }
            if (presentation.shuffleEnabled && enabled) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }

        // Previous Track
        IconButton(
            onClick = onPrevious,
            enabled = enabled,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(50.dp)
                .clip(CircleShape)
                .background(palette.buttonSurface)
                .border(1.dp, palette.borderSubtle, CircleShape)
                .testTag("usb_music_prev_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                contentDescription = stringResource(R.string.cd_previous_track),
                tint = if (enabled) palette.onButtonSurface else palette.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(27.dp)
            )
        }

        // Hero Play / Pause Orb
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(64.dp)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .clip(CircleShape)
                .background(
                    if (enabled) palette.accent else palette.buttonSurface
                )
                .border(
                    width = 1.5.dp,
                    color = if (enabled) palette.onAccent.copy(alpha = 0.25f) else palette.borderSubtle,
                    shape = CircleShape
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = playInteraction,
                    indication = ripple(color = palette.onAccent.copy(alpha = 0.30f)),
                    onClick = onPlayPause
                )
                .testTag("usb_music_play_pause_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (presentation.isPlaying) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = if (enabled) palette.onAccent else palette.textSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(34.dp)
            )
        }

        // Next Track
        IconButton(
            onClick = onNext,
            enabled = enabled,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(50.dp)
                .clip(CircleShape)
                .background(palette.buttonSurface)
                .border(1.dp, palette.borderSubtle, CircleShape)
                .testTag("usb_music_next_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                contentDescription = stringResource(R.string.cd_next_track),
                tint = if (enabled) palette.onButtonSurface else palette.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(27.dp)
            )
        }

        // Repeat Button + Mode Indicator (Off / All / One)
        Box(contentAlignment = Alignment.BottomCenter) {
            IconButton(
                onClick = onCycleRepeat,
                enabled = enabled,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_music_repeat_button")
            ) {
                val repeatIcon = if (presentation.repeatMode == MediaRepeatMode.ONE) {
                    AutoDeckKiaVehicleMediaGlyphs.repeatOne()
                } else {
                    AutoDeckKiaVehicleMediaGlyphs.repeat(active = presentation.repeatMode != MediaRepeatMode.OFF)
                }
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = stringResource(R.string.cd_repeat),
                    tint = when {
                        !enabled -> palette.textSecondary.copy(alpha = 0.45f)
                        presentation.repeatMode != MediaRepeatMode.OFF -> palette.accent
                        else -> palette.textSecondary
                    },
                    modifier = Modifier.size(23.dp)
                )
            }
            if (presentation.repeatMode != MediaRepeatMode.OFF && enabled) {
                Text(
                    text = if (presentation.repeatMode == MediaRepeatMode.ONE) {
                        stringResource(R.string.music_repeat_one_badge)
                    } else {
                        stringResource(R.string.music_repeat_all_badge)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.accent,
                    modifier = Modifier.padding(bottom = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun SoundStudioStatusChip(
    equalizerState: EqualizerUiState,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val caps = equalizerState.capabilities
    val isAttached = equalizerState.isEngineAttached && equalizerState.config.masterEnabled
    val activeProfileName = equalizerState.activeProfileDisplayName
    val statusText = when {
        caps.probed && !caps.hasAnySupportedEffect ->
            stringResource(R.string.music_sound_studio_unsupported)
        isAttached && caps.eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND ->
            stringResource(R.string.music_sound_studio_active_10band, activeProfileName)
        isAttached && caps.eqBackend == EqBackendKind.LEGACY_EQUALIZER ->
            stringResource(R.string.music_sound_studio_active_bands, caps.supportedBandCount, activeProfileName)
        isAttached ->
            "$activeProfileName • DSP Active"
        equalizerState.config.masterEnabled ->
            stringResource(R.string.music_sound_studio_ready, activeProfileName)
        else ->
            stringResource(R.string.music_sound_studio_off)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isAttached) palette.accent.copy(alpha = 0.16f) else palette.panelBottom
            )
            .border(
                width = 1.dp,
                color = if (isAttached) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("usb_music_sound_studio_chip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
            contentDescription = null,
            tint = if (isAttached) palette.accent else palette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isAttached) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isAttached) palette.textPrimary else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.music_sound_studio_open),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.accent
        )
    }
}
