package com.example.ui.ambient

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ambient.AmbientSleepTimerPreset
import com.example.ambient.AmbientSoundTrack
import com.example.ambient.AmbientStudioUiState
import com.example.ambient.formatRemainingTimer
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlin.math.roundToInt

@Composable
fun AmbientSoundStudioContent(
    uiState: AmbientStudioUiState,
    onToggleTrack: (String) -> Unit,
    onTrackVolumeChange: (String, Float) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onToggleMasterPlayPause: () -> Unit,
    onStopAll: () -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onImportUsbAudio: () -> Unit,
    onRemoveImportedTrack: (String) -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var isFullScreen by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (isFullScreen) {
            isFullScreen = false
        } else {
            onBack()
        }
    }

    AnimatedContent(
        targetState = isFullScreen,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "ambient_studio_fullscreen_transition",
        modifier = modifier.fillMaxSize()
    ) { fullScreenActive ->
        if (fullScreenActive) {
            AmbientMinimalFullScreenPlayer(
                uiState = uiState,
                palette = palette,
                onToggleMasterPlayPause = {
                    playUiClick()
                    onToggleMasterPlayPause()
                },
                onStopAll = {
                    playUiClick()
                    onStopAll()
                },
                onMasterVolumeChange = onMasterVolumeChange,
                onExitFullScreen = {
                    playUiClick()
                    isFullScreen = false
                }
            )
        } else {
            AmbientStudioMixerView(
                uiState = uiState,
                palette = palette,
                onToggleTrack = { id ->
                    playUiClick()
                    onToggleTrack(id)
                },
                onTrackVolumeChange = onTrackVolumeChange,
                onMasterVolumeChange = onMasterVolumeChange,
                onToggleMasterPlayPause = {
                    playUiClick()
                    onToggleMasterPlayPause()
                },
                onStopAll = {
                    playUiClick()
                    onStopAll()
                },
                onSelectSleepTimer = { mins ->
                    playUiClick()
                    onSelectSleepTimer(mins)
                },
                onImportUsbAudio = {
                    playUiClick()
                    onImportUsbAudio()
                },
                onRemoveImportedTrack = { id ->
                    playUiClick()
                    onRemoveImportedTrack(id)
                },
                onEnterFullScreen = {
                    playUiClick()
                    isFullScreen = true
                },
                onDismissError = {
                    playUiClick()
                    onDismissError()
                },
                onBack = {
                    playUiClick()
                    onBack()
                }
            )
        }
    }
}

@Composable
private fun AmbientStudioMixerView(
    uiState: AmbientStudioUiState,
    palette: AutoDeckPalette,
    onToggleTrack: (String) -> Unit,
    onTrackVolumeChange: (String, Float) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onToggleMasterPlayPause: () -> Unit,
    onStopAll: () -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onImportUsbAudio: () -> Unit,
    onRemoveImportedTrack: (String) -> Unit,
    onEnterFullScreen: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("ambient_sound_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AmbientStudioHeaderBar(
                uiState = uiState,
                palette = palette,
                onImportUsbAudio = onImportUsbAudio,
                onEnterFullScreen = onEnterFullScreen,
                onStopAll = onStopAll,
                onBack = onBack
            )

            OemHorizontalAccentDivider()

            if (!uiState.errorNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.errorCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .testTag("ambient_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.warning(filled = true),
                            contentDescription = null,
                            tint = palette.errorCoral,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = uiState.errorNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.close(),
                                contentDescription = stringResource(R.string.cd_close),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 250.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("ambient_tracks_grid")
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "mixer_controls") {
                    AmbientMixerControlBar(
                        uiState = uiState,
                        palette = palette,
                        onToggleMasterPlayPause = onToggleMasterPlayPause,
                        onMasterVolumeChange = onMasterVolumeChange,
                        onSelectSleepTimer = onSelectSleepTimer
                    )
                }

                items(
                    items = uiState.allTracks,
                    key = { it.id }
                ) { track ->
                    val isSelected = track.id in uiState.playingTrackIds
                    val isAudible = isSelected && !uiState.isMasterPaused
                    AmbientSoundTrackCard(
                        track = track,
                        volume = uiState.volumeFor(track),
                        isSelected = isSelected,
                        isAudible = isAudible,
                        palette = palette,
                        onToggle = { onToggleTrack(track.id) },
                        onVolumeChange = { vol -> onTrackVolumeChange(track.id, vol) },
                        onRemove = if (!track.isBuiltIn) {
                            { onRemoveImportedTrack(track.id) }
                        } else {
                            null
                        }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }, key = "offline_note") {
                    Text(
                        text = stringResource(R.string.ambient_sound_studio_offline_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientStudioHeaderBar(
    uiState: AmbientStudioUiState,
    palette: AutoDeckPalette,
    onImportUsbAudio: () -> Unit,
    onEnterFullScreen: () -> Unit,
    onStopAll: () -> Unit,
    onBack: () -> Unit
) {
    val statusColor = when {
        uiState.isAudiblyPlaying -> palette.statusGreen
        uiState.hasActiveMix -> palette.warningAmber
        else -> palette.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(palette.buttonSurface.copy(alpha = 0.85f))
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .testTag("ambient_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(22.dp)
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
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.headphones(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ambient_sound_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("ambient_status_badge")
                    ) {
                        Text(
                            text = uiState.statusBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.ambient_sound_studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeaderPillButton(
                label = stringResource(R.string.ambient_sound_studio_import_usb),
                icon = AutoDeckKiaNavGlyphs.upload(),
                contentDescription = stringResource(R.string.ambient_sound_studio_import_usb_cd),
                containerColor = palette.buttonSurface,
                borderColor = palette.borderSubtle,
                contentColor = palette.textPrimary,
                testTag = "ambient_import_usb_button",
                onClick = onImportUsbAudio
            )
            HeaderPillButton(
                label = stringResource(R.string.ambient_sound_studio_fullscreen),
                icon = AutoDeckKiaNavGlyphs.expand(),
                contentDescription = stringResource(R.string.ambient_sound_studio_fullscreen_cd),
                containerColor = palette.accentContainer.copy(alpha = 0.78f),
                borderColor = palette.accent.copy(alpha = 0.55f),
                contentColor = palette.accent,
                testTag = "ambient_fullscreen_button",
                onClick = onEnterFullScreen
            )
            HeaderPillButton(
                label = stringResource(R.string.ambient_sound_studio_stop_all),
                icon = AutoDeckKiaVehicleMediaGlyphs.stop(filled = true),
                contentDescription = stringResource(R.string.ambient_sound_studio_stop_all_cd),
                containerColor = if (uiState.hasActiveMix) {
                    palette.errorCoral.copy(alpha = 0.16f)
                } else {
                    palette.buttonSurface.copy(alpha = 0.65f)
                },
                borderColor = if (uiState.hasActiveMix) {
                    palette.errorCoral.copy(alpha = 0.50f)
                } else {
                    palette.borderSubtle
                },
                contentColor = if (uiState.hasActiveMix) palette.errorCoral else palette.textSecondary,
                enabled = uiState.hasActiveMix,
                testTag = "ambient_stop_all_button",
                onClick = onStopAll
            )
        }
    }
}

@Composable
private fun HeaderPillButton(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    contentColor: Color,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AmbientMixerControlBar(
    uiState: AmbientStudioUiState,
    palette: AutoDeckPalette,
    onToggleMasterPlayPause: () -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onSelectSleepTimer: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.panelTop.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    onClick = onToggleMasterPlayPause,
                    shape = CircleShape,
                    color = palette.accent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(52.dp)
                        .testTag("ambient_master_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isAudiblyPlaying) {
                                AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                            },
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = palette.onAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = uiState.masterVolume <= 0.01f),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.ambient_sound_studio_master_volume),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                        Text(
                            text = "${(uiState.masterVolume * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                    }
                    Slider(
                        value = uiState.masterVolume,
                        onValueChange = onMasterVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.borderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ambient_master_volume_slider")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(filled = false),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.ambient_sound_studio_sleep_timer),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.textSecondary
                )
                AmbientSleepTimerPreset.entries.forEach { preset ->
                    val isSelected = uiState.sleepTimerMinutes == preset.minutes
                    Surface(
                        onClick = { onSelectSleepTimer(preset.minutes) },
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) palette.accent else palette.buttonSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) palette.accent else palette.borderSubtle
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_timer_chip_${preset.minutes}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) palette.onAccent else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
                if (uiState.sleepTimerRemainingSec > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.statusGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.statusGreen.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("ambient_timer_countdown")
                    ) {
                        Text(
                            text = formatRemainingTimer(uiState.sleepTimerRemainingSec),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.statusGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientSoundTrackCard(
    track: AmbientSoundTrack,
    volume: Float,
    isSelected: Boolean,
    isAudible: Boolean,
    palette: AutoDeckPalette,
    onToggle: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onRemove: (() -> Unit)?
) {
    val cardBorder = when {
        isAudible -> palette.accent.copy(alpha = 0.72f)
        isSelected -> palette.warningAmber.copy(alpha = 0.55f)
        else -> palette.borderSubtle
    }
    val cardBg = if (isSelected) {
        Brush.verticalGradient(
            listOf(
                palette.accentContainer.copy(alpha = 0.34f),
                palette.panelBottom.copy(alpha = 0.94f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                palette.panelTop.copy(alpha = 0.90f),
                palette.panelBottom.copy(alpha = 0.88f)
            )
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .testTag("ambient_track_card_${track.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isAudible) palette.accent.copy(alpha = 0.22f)
                            else palette.buttonSurface
                        )
                        .border(
                            1.dp,
                            if (isAudible) palette.accent.copy(alpha = 0.50f) else palette.borderSubtle,
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForAmbientTrack(track),
                        contentDescription = null,
                        tint = if (isAudible) palette.accent else palette.iconPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (track.isBuiltIn) {
                                palette.buttonSurface
                            } else {
                                palette.accent.copy(alpha = 0.16f)
                            },
                            modifier = Modifier.semantics(mergeDescendants = true) {}
                        ) {
                            Text(
                                text = if (track.isBuiltIn) {
                                    stringResource(R.string.ambient_sound_studio_badge_offline)
                                } else {
                                    stringResource(R.string.ambient_sound_studio_badge_usb)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (track.isBuiltIn) palette.textSecondary else palette.accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (isAudible) {
                            Text(
                                text = stringResource(R.string.ambient_sound_studio_playing_tag),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.statusGreen
                            )
                        }
                    }
                }

                if (onRemove != null) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_track_delete_${track.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = stringResource(R.string.ambient_sound_studio_remove_track_cd),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    onClick = onToggle,
                    shape = CircleShape,
                    color = if (isSelected) palette.accent else palette.buttonSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) palette.accent else palette.borderSubtle
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("ambient_track_toggle_${track.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isAudible) {
                                AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                            },
                            contentDescription = if (isAudible) {
                                stringResource(R.string.ambient_sound_studio_pause_track_cd, track.title)
                            } else {
                                stringResource(R.string.ambient_sound_studio_play_track_cd, track.title)
                            },
                            tint = if (isSelected) palette.onAccent else palette.iconPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Text(
                text = track.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = if (isSelected) palette.accent else palette.textSecondary,
                        activeTrackColor = if (isSelected) palette.accent else palette.textSecondary.copy(alpha = 0.7f),
                        inactiveTrackColor = palette.borderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ambient_track_volume_${track.id}")
                )
                Text(
                    text = "${(volume * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isSelected) palette.accent else palette.textSecondary,
                    modifier = Modifier.width(38.dp),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun AmbientMinimalFullScreenPlayer(
    uiState: AmbientStudioUiState,
    palette: AutoDeckPalette,
    onToggleMasterPlayPause: () -> Unit,
    onStopAll: () -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onExitFullScreen: () -> Unit
) {
    val activeMixTitle = if (uiState.activeTracks.isEmpty()) {
        stringResource(R.string.ambient_sound_studio_empty_mix)
    } else {
        uiState.activeTracks.joinToString(" • ") { it.title }
    }

    val breathScale = if (uiState.isAudiblyPlaying) {
        val transition = rememberInfiniteTransition(label = "ambient_breath")
        val value by transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_breath_scale"
        )
        value
    } else {
        1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = if (uiState.isAudiblyPlaying) 0.16f else 0.06f),
                        palette.backgroundTop,
                        palette.backgroundBottom
                    )
                )
            )
            .testTag("ambient_fullscreen_player")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.44f)
            val baseRadius = size.minDimension * 0.24f
            drawCircle(
                color = palette.accent.copy(alpha = if (uiState.isAudiblyPlaying) 0.16f else 0.08f),
                radius = baseRadius * breathScale,
                center = center
            )
            drawCircle(
                color = palette.accent.copy(alpha = if (uiState.isAudiblyPlaying) 0.34f else 0.18f),
                radius = baseRadius * 0.78f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.panelElevated.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.semantics(mergeDescendants = true) {}
                ) {
                    Text(
                        text = if (uiState.sleepTimerRemainingSec > 0) {
                            "${uiState.statusBadgeText}  •  ${formatRemainingTimer(uiState.sleepTimerRemainingSec)}"
                        } else {
                            uiState.statusBadgeText
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (uiState.isAudiblyPlaying) palette.statusGreen else palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                HeaderPillButton(
                    label = stringResource(R.string.ambient_sound_studio_exit_fullscreen),
                    icon = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = stringResource(R.string.ambient_sound_studio_exit_fullscreen_cd),
                    containerColor = palette.buttonSurface.copy(alpha = 0.85f),
                    borderColor = palette.borderSubtle,
                    contentColor = palette.textPrimary,
                    testTag = "ambient_exit_fullscreen_button",
                    onClick = onExitFullScreen
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.headphones(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = stringResource(R.string.ambient_sound_studio_title),
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textSecondary
                )
                Text(
                    text = activeMixTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.panelTop.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth(0.78f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        onClick = onToggleMasterPlayPause,
                        shape = CircleShape,
                        color = palette.accent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(56.dp)
                            .testTag("ambient_fullscreen_play_pause")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (uiState.isAudiblyPlaying) {
                                    AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                                } else {
                                    AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                                },
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = palette.onAccent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onStopAll,
                        enabled = uiState.hasActiveMix,
                        shape = CircleShape,
                        color = palette.buttonSurface,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("ambient_fullscreen_stop")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.stop(filled = true),
                                contentDescription = stringResource(R.string.ambient_sound_studio_stop_all_cd),
                                tint = if (uiState.hasActiveMix) palette.errorCoral else palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Slider(
                        value = uiState.masterVolume,
                        onValueChange = onMasterVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.borderSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ambient_fullscreen_volume_slider")
                    )

                    Text(
                        text = "${(uiState.masterVolume * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent,
                        modifier = Modifier.width(46.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

private fun iconForAmbientTrack(track: AmbientSoundTrack): ImageVector {
    if (!track.isBuiltIn) return AutoDeckKiaVehicleMediaGlyphs.usb()
    return when (track.id) {
        "rain" -> AutoDeckKiaVehicleMediaGlyphs.cloud(filled = true)
        "forest" -> AutoDeckKiaNavGlyphs.sparkles()
        "ocean" -> AutoDeckKiaVehicleMediaGlyphs.wind()
        "stream" -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
        "wind" -> AutoDeckKiaVehicleMediaGlyphs.airRecirculate()
        "fireplace" -> AutoDeckKiaVehicleMediaGlyphs.sun(filled = true)
        "white_noise" -> AutoDeckKiaVehicleMediaGlyphs.equalizer()
        else -> AutoDeckKiaVehicleMediaGlyphs.headphones(filled = false)
    }
}
