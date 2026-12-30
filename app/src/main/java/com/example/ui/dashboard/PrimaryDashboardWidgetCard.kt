package com.example.ui.dashboard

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.media.MediaUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.music.MusicArtworkShape
import com.example.ui.music.MusicBackgroundStyle
import com.example.ui.music.MusicControlLayout
import com.example.ui.music.MusicHarmonicWaveform
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.music.MusicPlayerDesign
import com.example.ui.music.MusicProgressStyle
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.AnalogClockWidgetFace
import com.example.ui.widgets.ClockGalleryConfig
import com.example.ui.widgets.ClockGalleryFace
import com.example.widgets.ClockMusicSlotMode
import com.example.widgets.WidgetWeatherSnapshot
import java.util.Locale

/**
 * Primary dashboard widget card displayed on the FIRST AutoDeck home screen (Page 1).
 *
 * - Default state: large live Analog Clock using [analogClockStyleConfig] and real device time.
 * - Playback state: smoothly transitions to the customized Music Player using [musicCustomization]
 *   and real Android media-session metadata without interrupting playback or faking data.
 */
@Composable
fun PrimaryDashboardWidgetCard(
    displayMode: ClockMusicSlotMode,
    analogClockStyleConfig: AnalogClockStyleConfig,
    musicCustomization: MusicPlayerCustomization,
    mediaState: MediaUiState,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    isEditMode: Boolean,
    onManualToggleMode: (ClockMusicSlotMode) -> Unit,
    onOpenWidgetSettings: () -> Unit,
    onHeaderClick: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    clockGalleryConfig: ClockGalleryConfig? = null,
    weatherSnapshot: WidgetWeatherSnapshot = WidgetWeatherSnapshot()
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val musicAccent = musicCustomization.accentColorChoice.toColorOrNull() ?: palette.accent

    val musicBgModifier = if (displayMode == ClockMusicSlotMode.MUSIC) {
        when (musicCustomization.backgroundStyle) {
            MusicBackgroundStyle.SOLID_DARK -> Modifier.background(Color(0xFF0A0C12))
            MusicBackgroundStyle.GLASS -> Modifier.background(
                Brush.verticalGradient(
                    listOf(musicAccent.copy(alpha = 0.22f), palette.panelMid.copy(alpha = 0.90f))
                )
            )
            MusicBackgroundStyle.ACCENT_TINT -> Modifier.background(
                Brush.verticalGradient(
                    listOf(musicAccent.copy(alpha = 0.30f), palette.panelBottom)
                )
            )
            MusicBackgroundStyle.THEME_DEFAULT -> Modifier
        }
    } else {
        Modifier
    }

    OemPanelCard(
        modifier = modifier
            .testTag("media_panel_card"),
        cornerRadius = 18.dp,
        onClick = if (displayMode == ClockMusicSlotMode.MUSIC && !isEditMode) onHeaderClick else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(musicBgModifier)
                .padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = if (isCompact) 6.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Compact top bar: Clock <-> Music toggle pill + Widget Settings button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = {
                        playUiClick()
                        val next = if (displayMode == ClockMusicSlotMode.CLOCK) {
                            ClockMusicSlotMode.MUSIC
                        } else {
                            ClockMusicSlotMode.CLOCK
                        }
                        onManualToggleMode(next)
                    },
                    shape = RoundedCornerShape(50),
                    color = palette.panelElevated.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("primary_widget_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (displayMode == ClockMusicSlotMode.CLOCK) {
                                AutoDeckKiaVehicleMediaGlyphs.clock(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
                            },
                            contentDescription = "Switch between Clock and Music",
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (displayMode == ClockMusicSlotMode.CLOCK) {
                                if (clockGalleryConfig != null && clockGalleryConfig.displayTargets.showOnHome) {
                                    clockGalleryConfig.selectedFaceId.title
                                } else {
                                    "Analog Clock"
                                }
                            } else {
                                "Now Playing"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (displayMode == ClockMusicSlotMode.MUSIC && !isCompact) {
                        Surface(
                            onClick = { playUiClick(); onHeaderClick() },
                            shape = RoundedCornerShape(50),
                            color = palette.accentContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_open_usb_music_badge")
                        ) {
                            Text(
                                text = "Sources",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            playUiClick()
                            onOpenWidgetSettings()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("primary_widget_settings_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.tune(),
                            contentDescription = "Widget Settings",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Animated Primary Content: Analog Clock OR Customized Music Player
            AnimatedContent(
                targetState = displayMode,
                transitionSpec = {
                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "primary_widget_clock_music_swap",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { mode ->
                when (mode) {
                    ClockMusicSlotMode.CLOCK -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_primary_analog_clock"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (clockGalleryConfig != null && clockGalleryConfig.displayTargets.showOnHome) {
                                ClockGalleryFace(
                                    config = clockGalleryConfig,
                                    weatherSnapshot = weatherSnapshot,
                                    heroLayout = true,
                                    compactMode = availableHeight < 175.dp,
                                    enableSmoothSweep = true
                                )
                            } else {
                                AnalogClockWidgetFace(
                                    showDigitalReadout = availableHeight >= 210.dp,
                                    styleConfig = analogClockStyleConfig,
                                    heroLayout = true
                                )
                            }
                        }
                    }

                    ClockMusicSlotMode.MUSIC -> {
                        CustomizedHomeMusicContent(
                            customization = musicCustomization,
                            mediaState = mediaState,
                            accent = musicAccent,
                            availableWidth = availableWidth,
                            availableHeight = (availableHeight - 54.dp).coerceAtLeast(110.dp),
                            isCompact = isCompact,
                            onHeaderClick = onHeaderClick,
                            onPlayPause = onPlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onSeekTo = onSeekTo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizedHomeMusicContent(
    customization: MusicPlayerCustomization,
    mediaState: MediaUiState,
    accent: Color,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onHeaderClick: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val tightVertical = availableHeight < 175.dp
    val baseArt = minOf(availableHeight * 0.36f, availableWidth * 0.34f)
        .coerceIn(if (tightVertical) 44.dp else 56.dp, 114.dp)
    val artworkSize = (baseArt * (customization.artworkSizePercent / 100f))
        .coerceIn(44.dp, 128.dp)
    val artShape = when (customization.artworkShape) {
        MusicArtworkShape.CIRCLE -> CircleShape
        MusicArtworkShape.SQUARE -> RoundedCornerShape(4.dp)
        MusicArtworkShape.ROUNDED -> RoundedCornerShape(14.dp)
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(mediaState.progressFraction) }
    LaunchedEffect(mediaState.progressFraction, isScrubbing) {
        if (!isScrubbing) scrubFraction = mediaState.progressFraction
    }

    val hasTrack = mediaState.isActiveSession || mediaState.trackTitle.isNotBlank()
    val titleText = mediaState.trackTitle.ifBlank { stringResource(R.string.media_usb_music_idle_title) }
    val artistSubtitle = when {
        !customization.showMetadata -> ""
        mediaState.artistName.isNotBlank() && mediaState.albumName.isNotBlank() ->
            "${mediaState.artistName} • ${mediaState.albumName}"
        mediaState.artistName.isNotBlank() -> mediaState.artistName
        mediaState.albumName.isNotBlank() -> mediaState.albumName
        hasTrack && mediaState.activeAppLabel.isNotBlank() -> mediaState.activeAppLabel
        else -> stringResource(R.string.media_open_usb_music_hint)
    }
    val designTag = "home_music_design_${customization.selectedDesign.key}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(designTag),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Track Header (varies across all 5 designs)
        if (customization.selectedDesign == MusicPlayerDesign.ALBUM_FOCUS && !tightVertical) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = { playUiClick(); onHeaderClick() })
                    .testTag("media_header_area"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (customization.progressStyle == MusicProgressStyle.CIRCULAR || customization.progressStyle == MusicProgressStyle.BOTH) {
                        CircularProgressIndicator(
                            progress = { if (hasTrack) scrubFraction else 0f },
                            color = accent,
                            trackColor = palette.sliderTrackBg,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(artworkSize + 10.dp)
                        )
                    }
                    ArtworkImage(mediaState = mediaState, size = artworkSize, shape = artShape, accent = accent, glow = customization.accentGlow)
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("media_track_title")
                )
                if (artistSubtitle.isNotBlank()) {
                    Text(
                        text = artistSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("media_artist_subtitle")
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = { playUiClick(); onHeaderClick() })
                    .testTag("media_header_area"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 12.dp)
            ) {
                if (customization.selectedDesign != MusicPlayerDesign.MINIMAL_PLAYER) {
                    Box(contentAlignment = Alignment.Center) {
                        if (customization.progressStyle == MusicProgressStyle.CIRCULAR || customization.progressStyle == MusicProgressStyle.BOTH) {
                            CircularProgressIndicator(
                                progress = { if (hasTrack) scrubFraction else 0f },
                                color = accent,
                                trackColor = palette.sliderTrackBg,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(artworkSize + 8.dp)
                            )
                        }
                        ArtworkImage(mediaState = mediaState, size = artworkSize, shape = artShape, accent = accent, glow = customization.accentGlow)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (customization.showMetadata && mediaState.activeAppLabel.isNotBlank()) {
                        Text(
                            text = mediaState.activeAppLabel.uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = accent,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompact) 16.sp else 18.sp
                        ),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("media_track_title")
                    )
                    if (artistSubtitle.isNotBlank()) {
                        Text(
                            text = artistSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("media_artist_subtitle")
                        )
                    }
                }
            }
        }

        // Optional Waveform (animated only when playing & animationIntensity > 0)
        if (customization.showWaveform && !tightVertical && customization.selectedDesign != MusicPlayerDesign.MINIMAL_PLAYER) {
            MusicHarmonicWaveform(
                isPlaying = mediaState.isPlaying && customization.animationIntensity > 0,
                barCount = if (isCompact) 14 else 18,
                color = accent,
                modifier = Modifier.height(if (isCompact) 18.dp else 22.dp)
            )
        }

        // Linear Progress Bar / Slider
        if (customization.progressStyle == MusicProgressStyle.LINEAR || customization.progressStyle == MusicProgressStyle.BOTH) {
            val canSeek = mediaState.isActiveSession && mediaState.durationMs > 0L
            Column(modifier = Modifier.fillMaxWidth()) {
                if (canSeek && !tightVertical) {
                    Slider(
                        value = scrubFraction.coerceIn(0f, 1f),
                        onValueChange = {
                            isScrubbing = true
                            scrubFraction = it
                        },
                        onValueChangeFinished = {
                            onSeekTo((scrubFraction * mediaState.durationMs).toLong())
                            isScrubbing = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = palette.iconPrimary,
                            activeTrackColor = accent,
                            inactiveTrackColor = palette.sliderTrackBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .testTag("media_progress_slider")
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { if (hasTrack) scrubFraction.coerceIn(0f, 1f) else 0f },
                        color = accent,
                        trackColor = palette.sliderTrackBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .testTag("media_progress_slider")
                    )
                }
                if (mediaState.durationMs > 0L && !tightVertical) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val shownMs = if (isScrubbing) (scrubFraction * mediaState.durationMs).toLong() else mediaState.positionMs
                        Text(formatMmSs(shownMs), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = palette.textSecondary)
                        Text(formatMmSs(mediaState.durationMs), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = palette.textSecondary)
                    }
                }
            }
        }

        // Transport Controls (respects controlLayout & compactControls)
        val playSize = if (customization.compactControls || tightVertical) 48.dp else 54.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = when (customization.controlLayout) {
                MusicControlLayout.SPLIT -> Arrangement.SpaceBetween
                MusicControlLayout.COMPACT_ROW -> Arrangement.spacedBy(8.dp, Alignment.End)
                MusicControlLayout.CENTERED -> Arrangement.SpaceEvenly
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { playUiClick(); onPrevious() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_previous_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.fastRewind(),
                    contentDescription = stringResource(R.string.cd_previous_track),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(if (customization.compactControls) 24.dp else 28.dp)
                )
            }

            Surface(
                onClick = { playUiClick(); onPlayPause() },
                shape = CircleShape,
                color = accent.copy(alpha = if (mediaState.isPlaying) 0.18f else 0.08f),
                border = BorderStroke(2.dp, accent),
                modifier = Modifier
                    .size(playSize)
                    .minimumInteractiveComponentSize()
                    .testTag("media_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) {
                            AutoDeckKiaVehicleMediaGlyphs.pause()
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.play()
                        },
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(if (customization.compactControls) 24.dp else 28.dp)
                    )
                }
            }

            IconButton(
                onClick = { playUiClick(); onNext() },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_next_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.fastForward(),
                    contentDescription = stringResource(R.string.cd_next_track),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(if (customization.compactControls) 24.dp else 28.dp)
                )
            }
        }
    }
}

@Composable
private fun ArtworkImage(
    mediaState: MediaUiState,
    size: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    accent: Color,
    glow: Boolean
) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .border(
                BorderStroke(
                    width = if (glow && mediaState.isPlaying) 1.8.dp else 1.dp,
                    color = if (glow && mediaState.isPlaying) accent.copy(alpha = 0.78f) else palette.borderSubtle
                ),
                shape
            )
    ) {
        if (mediaState.albumArt != null) {
            Image(
                bitmap = mediaState.albumArt.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            OemAlbumArtPlaceholder()
        }
    }
}

private fun formatMmSs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
