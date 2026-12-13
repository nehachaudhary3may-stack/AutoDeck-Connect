package com.example.ui.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerUiState
import com.example.media.MediaRepeatMode
import com.example.music.MusicSourceOrigin
import com.example.music.UsbMusicPlaybackState
import com.example.music.UsbMusicStore
import com.example.system.LocalUiSoundFeedback
import com.example.system.VolumeUiState
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.roundToInt

/**
 * Left-hand Now Playing console of the native AutoDeck USB Music Player.
 *
 * Includes album art, title/artist/album, favourite toggle, seek bar with duration,
 * Shuffle / Previous / Play-Pause / Next / Repeat (Off, All, One), real media volume control,
 * and an honest AutoDeck Advanced Sound Studio status chip.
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
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val track = playback.currentTrack

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableFloatStateOf(playback.positionMs.toFloat()) }

    LaunchedEffect(playback.positionMs, isScrubbing) {
        if (!isScrubbing) {
            scrubMs = playback.positionMs.toFloat()
        }
    }

    OemPanelCard(
        cornerRadius = 20.dp,
        modifier = modifier
            .fillMaxHeight()
            .testTag("usb_music_now_playing_pane")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Artwork + Track Metadata + Favourite Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
                ) {
                    AnimatedContent(
                        targetState = playback.currentArtwork,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "usb_now_playing_art"
                    ) { bitmap ->
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            OemAlbumArtPlaceholder()
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (track?.isDemoTrack == true) {
                            Text(
                                text = stringResource(R.string.music_demo_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.onAccent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accent)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .testTag("usb_now_playing_demo_badge")
                            )
                        } else if (track?.origin == MusicSourceOrigin.USB_DRIVE) {
                            Icon(
                                imageVector = Icons.Rounded.Usb,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = when {
                                track?.isDemoTrack == true ->
                                    stringResource(R.string.music_demo_now_playing_label, track.folderName)
                                track != null -> track.folderName
                                else -> stringResource(R.string.music_usb_badge)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = track?.title ?: stringResource(R.string.music_no_track_selected),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("usb_now_playing_title")
                    )

                    Text(
                        text = track?.artist ?: stringResource(R.string.music_select_song_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("usb_now_playing_artist")
                    )

                    if (!track?.album.isNullOrBlank()) {
                        Text(
                            text = track!!.album,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (track != null) {
                    IconButton(
                        onClick = {
                            playUiClick()
                            onToggleFavourite()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_now_playing_favourite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.music_cd_favourite),
                            tint = if (isFavourite) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Middle: Seek Bar & Elapsed / Duration
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val effectiveDuration = playback.durationMs.coerceAtLeast(1L)
                val canSeek = track != null && playback.durationMs > 0L
                val sliderValue = if (canSeek) {
                    scrubMs.coerceIn(0f, effectiveDuration.toFloat())
                } else {
                    0f
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { value ->
                        if (canSeek) {
                            isScrubbing = true
                            scrubMs = value
                        }
                    },
                    onValueChangeFinished = {
                        if (canSeek) {
                            isScrubbing = false
                            onSeekTo(scrubMs.toLong())
                        }
                    },
                    valueRange = 0f..effectiveDuration.toFloat(),
                    enabled = canSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = UsbMusicStore.formatDuration(playback.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("usb_music_duration_text")
                    )
                }
            }

            // Transport Controls: Shuffle | Previous | Play/Pause | Next | Repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onToggleShuffle()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("usb_music_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (playback.shuffleEnabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onPrevious()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(palette.buttonSurface)
                        .border(1.dp, palette.borderSubtle, CircleShape)
                        .testTag("usb_music_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = palette.onButtonSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                        .clickable {
                            playUiClick()
                            onPlayPause()
                        }
                        .testTag("usb_music_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = palette.onAccent,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onNext()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(palette.buttonSurface)
                        .border(1.dp, palette.borderSubtle, CircleShape)
                        .testTag("usb_music_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = palette.onButtonSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onCycleRepeat()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("usb_music_repeat_button")
                ) {
                    val repeatIcon = if (playback.repeatMode == MediaRepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    }
                    Icon(
                        imageVector = repeatIcon,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (playback.repeatMode != MediaRepeatMode.OFF) {
                            palette.accent
                        } else {
                            palette.textSecondary
                        },
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Bottom: Volume Slider + Honest Advanced Sound Studio Status Bar
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            playUiClick()
                            onToggleVolumeMute()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("usb_music_volume_mute_button")
                    ) {
                        Icon(
                            imageVector = if (volumeState.isMuted || volumeState.volumePercent == 0) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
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
                            .testTag("usb_music_volume_slider")
                    )

                    Text(
                        text = "${volumeState.volumePercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
                        modifier = Modifier.width(38.dp)
                    )
                }

                // Honest AutoDeck Advanced Sound Studio Integration Chip
                SoundStudioStatusChip(
                    equalizerState = equalizerState,
                    onClick = {
                        playUiClick()
                        onOpenSoundStudio()
                    }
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
    val statusText = when {
        caps.probed && !caps.hasAnySupportedEffect ->
            stringResource(R.string.music_sound_studio_unsupported)
        isAttached && caps.eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND ->
            stringResource(R.string.music_sound_studio_active_10band, equalizerState.config.selectedPreset.displayName)
        isAttached && caps.eqBackend == EqBackendKind.LEGACY_EQUALIZER ->
            stringResource(R.string.music_sound_studio_active_bands, caps.supportedBandCount, equalizerState.config.selectedPreset.displayName)
        isAttached ->
            stringResource(R.string.music_sound_studio_active_basic)
        equalizerState.config.masterEnabled ->
            stringResource(R.string.music_sound_studio_ready, equalizerState.config.selectedPreset.displayName)
        else ->
            stringResource(R.string.music_sound_studio_off)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            imageVector = Icons.Rounded.GraphicEq,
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
