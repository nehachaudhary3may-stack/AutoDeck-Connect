package com.example.ui.visualizer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.visualizer.MusicVisualizerConfig
import com.example.visualizer.MusicVisualizerMath
import com.example.visualizer.MusicVisualizerUiState
import com.example.visualizer.VisualizerCaptureState
import com.example.visualizer.VisualizerColorPreset
import com.example.visualizer.VisualizerSensitivity
import com.example.visualizer.VisualizerSourceKind
import com.example.visualizer.VisualizerStyle

data class VisualizerTrackInfo(
    val title: String,
    val artist: String,
    val sourceLabel: String,
    val isPlaying: Boolean
)

/**
 * Pure UI composable for AutoDeck Music Visualizer Studio.
 * Designed for wide automotive landscape head units with luxury minimal glass panels
 * and honest real-time audio status reporting.
 */
@Composable
fun MusicVisualizerStudioContent(
    state: MusicVisualizerUiState,
    trackInfo: VisualizerTrackInfo,
    onUpdateConfig: (MusicVisualizerConfig) -> Unit,
    onRequestPermission: () -> Unit,
    onRetryCapture: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val resolvedColors = remember(state.config.colorPreset, palette) {
        MusicVisualizerMath.resolveColors(state.config.colorPreset, palette)
    }

    var isFullScreen by remember { mutableStateOf(false) }
    var showFullScreenChrome by remember { mutableStateOf(true) }
    var showSettingsPanel by remember { mutableStateOf(false) }

    BackHandler {
        if (isFullScreen) {
            isFullScreen = false
            showFullScreenChrome = true
        } else {
            onBack()
        }
    }

    val statusColor = when (state.captureState) {
        VisualizerCaptureState.LIVE -> if (state.frame.hasLiveSignal) palette.statusGreen else palette.warningAmber
        VisualizerCaptureState.PERMISSION_REQUIRED -> palette.warningAmber
        VisualizerCaptureState.UNAVAILABLE -> palette.errorCoral
        VisualizerCaptureState.DISABLED -> palette.textSecondary
        VisualizerCaptureState.WAITING_FOR_PLAYBACK -> palette.accent
    }

    val statusLabel = when (state.captureState) {
        VisualizerCaptureState.LIVE -> {
            val src = if (state.activeSource != VisualizerSourceKind.NONE) state.activeSource.label else "Audio"
            if (state.frame.hasLiveSignal) "LIVE • $src" else "SILENT • $src"
        }
        VisualizerCaptureState.PERMISSION_REQUIRED -> "PERMISSION NEEDED"
        VisualizerCaptureState.UNAVAILABLE -> "CAPTURE UNAVAILABLE"
        VisualizerCaptureState.DISABLED -> "EFFECTS OFF"
        VisualizerCaptureState.WAITING_FOR_PLAYBACK -> "WAITING FOR AUDIO"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("music_visualizer_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        if (isFullScreen) {
            val tapSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = tapSource, indication = null) {
                        showFullScreenChrome = !showFullScreenChrome
                    }
                    .testTag("visualizer_fullscreen_container")
            ) {
                MusicVisualizerCanvas(
                    style = state.config.style,
                    frame = state.frame,
                    captureState = state.captureState,
                    colors = resolvedColors,
                    effectsEnabled = state.config.effectsEnabled,
                    modifier = Modifier.fillMaxSize()
                )

                if (state.captureState != VisualizerCaptureState.LIVE || !state.frame.hasLiveSignal) {
                    HonestVisualizerOverlayMessage(
                        state = state,
                        onRequestPermission = onRequestPermission,
                        onRetryCapture = onRetryCapture,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showFullScreenChrome,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(20.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.align(Alignment.TopEnd),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPillBadge(label = statusLabel, dotColor = statusColor)
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    isFullScreen = false
                                    showFullScreenChrome = true
                                },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.panelTop.copy(alpha = 0.82f),
                                    contentColor = palette.textPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("visualizer_exit_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.visualizer_exit_fullscreen))
                            }
                        }

                        if (state.config.showTrackOverlay) {
                            TrackTransportBar(
                                trackInfo = trackInfo,
                                onPrevious = onPrevious,
                                onPlayPause = onPlayPause,
                                onNext = onNext,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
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
                            .testTag("visualizer_back_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.textPrimary
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.visualizer_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.visualizer_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    StatusPillBadge(label = statusLabel, dotColor = statusColor)

                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            showSettingsPanel = !showSettingsPanel
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (showSettingsPanel) palette.accent else palette.borderSubtle
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (showSettingsPanel) palette.accentContainer.copy(alpha = 0.7f) else Color.Transparent,
                            contentColor = if (showSettingsPanel) palette.accent else palette.textPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("visualizer_settings_toggle_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.tune(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.visualizer_studio_settings))
                    }

                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            isFullScreen = true
                            showFullScreenChrome = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.accentContainer.copy(alpha = 0.55f),
                            contentColor = palette.accent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("visualizer_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.expand(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.visualizer_fullscreen))
                    }
                }

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    val isWide = maxWidth >= 820.dp
                    val stageContent: @Composable (Modifier) -> Unit = { stageMod ->
                        Column(
                            modifier = stageMod,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = palette.panelBottom.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    MusicVisualizerCanvas(
                                        style = state.config.style,
                                        frame = state.frame,
                                        captureState = state.captureState,
                                        colors = resolvedColors,
                                        effectsEnabled = state.config.effectsEnabled,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    if (state.captureState != VisualizerCaptureState.LIVE || !state.frame.hasLiveSignal) {
                                        HonestVisualizerOverlayMessage(
                                            state = state,
                                            onRequestPermission = onRequestPermission,
                                            onRetryCapture = onRetryCapture,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .padding(20.dp)
                                        )
                                    }

                                    if (state.config.showTrackOverlay) {
                                        TrackTransportBar(
                                            trackInfo = trackInfo,
                                            onPrevious = onPrevious,
                                            onPlayPause = onPlayPause,
                                            onNext = onNext,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .padding(14.dp)
                                        )
                                    }
                                }
                            }

                            VisualizerStyleStrip(
                                activeStyle = state.config.style,
                                onSelectStyle = { style ->
                                    playUiClick()
                                    onUpdateConfig(state.config.copy(style = style))
                                }
                            )
                        }
                    }

                    if (showSettingsPanel && isWide) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            stageContent(
                                Modifier
                                    .weight(0.66f)
                                    .fillMaxHeight()
                            )
                            VisualizerSettingsPanel(
                                state = state,
                                onUpdateConfig = onUpdateConfig,
                                onOpenSoundStudio = onOpenSoundStudio,
                                modifier = Modifier
                                    .weight(0.34f)
                                    .fillMaxHeight()
                            )
                        }
                    } else if (showSettingsPanel) {
                        VisualizerSettingsPanel(
                            state = state,
                            onUpdateConfig = onUpdateConfig,
                            onOpenSoundStudio = onOpenSoundStudio,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        stageContent(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPillBadge(
    label: String,
    dotColor: Color
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = palette.panelTop.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .testTag("visualizer_status_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HonestVisualizerOverlayMessage(
    state: MusicVisualizerUiState,
    onRequestPermission: () -> Unit,
    onRetryCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val title = when (state.captureState) {
        VisualizerCaptureState.DISABLED -> stringResource(R.string.visualizer_state_disabled_title)
        VisualizerCaptureState.PERMISSION_REQUIRED -> stringResource(R.string.visualizer_state_perm_title)
        VisualizerCaptureState.UNAVAILABLE -> stringResource(R.string.visualizer_state_unavail_title)
        VisualizerCaptureState.WAITING_FOR_PLAYBACK -> stringResource(R.string.visualizer_state_waiting_title)
        VisualizerCaptureState.LIVE -> stringResource(R.string.visualizer_state_silent_title)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelTop.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.testTag("visualizer_honest_notice")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            if (state.statusDetail.isNotBlank()) {
                Text(
                    text = state.statusDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
            if (state.captureState == VisualizerCaptureState.PERMISSION_REQUIRED) {
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("visualizer_grant_permission_button")
                ) {
                    Text(stringResource(R.string.visualizer_grant_permission))
                }
            } else if (state.captureState == VisualizerCaptureState.UNAVAILABLE) {
                OutlinedButton(
                    onClick = onRetryCapture,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("visualizer_retry_button")
                ) {
                    Text(stringResource(R.string.visualizer_retry), color = palette.textPrimary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualizerStyleStrip(
    activeStyle: VisualizerStyle,
    onSelectStyle: (VisualizerStyle) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visualizer_style_strip")
    ) {
        VisualizerStyle.entries.forEach { style ->
            val selected = activeStyle == style
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) palette.accentContainer else palette.panelTop,
                border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectStyle(style) }
                    .testTag("visualizer_style_${style.key}")
            ) {
                Text(
                    text = style.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) palette.accent else palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackTransportBar(
    trackInfo: VisualizerTrackInfo,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelTop.copy(alpha = 0.80f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.testTag("visualizer_track_transport_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accent.copy(alpha = 0.18f))
                    .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trackInfo.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(trackInfo.artist, trackInfo.sourceLabel)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = {
                    playUiClick()
                    onPrevious()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("visualizer_prev_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                    contentDescription = stringResource(R.string.cd_prev_track),
                    tint = palette.textPrimary
                )
            }

            IconButton(
                onClick = {
                    playUiClick()
                    onPlayPause()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(palette.accent)
                    .testTag("visualizer_play_pause_button")
            ) {
                Icon(
                    imageVector = if (trackInfo.isPlaying) {
                        AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                    },
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = palette.backgroundBottom
                )
            }

            IconButton(
                onClick = {
                    playUiClick()
                    onNext()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("visualizer_next_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                    contentDescription = stringResource(R.string.cd_next_track),
                    tint = palette.textPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualizerSettingsPanel(
    state: MusicVisualizerUiState,
    onUpdateConfig: (MusicVisualizerConfig) -> Unit,
    onOpenSoundStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val cfg = state.config

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.testTag("visualizer_settings_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.visualizer_studio_settings),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            // Disable visual effects toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.visualizer_effects_enabled_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.visualizer_effects_enabled_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = cfg.effectsEnabled,
                    onCheckedChange = { enabled ->
                        playUiClick()
                        onUpdateConfig(cfg.copy(effectsEnabled = enabled))
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                    modifier = Modifier.testTag("visualizer_effects_switch")
                )
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            // Track overlay toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.visualizer_track_overlay_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.visualizer_track_overlay_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = cfg.showTrackOverlay,
                    onCheckedChange = { show ->
                        playUiClick()
                        onUpdateConfig(cfg.copy(showTrackOverlay = show))
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                    modifier = Modifier.testTag("visualizer_track_overlay_switch")
                )
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            // Animation Sensitivity
            Text(
                text = stringResource(R.string.visualizer_sensitivity_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisualizerSensitivity.entries.forEach { sens ->
                    val selected = cfg.sensitivity == sens
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.accentContainer else palette.panelElevated.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                playUiClick()
                                onUpdateConfig(cfg.copy(sensitivity = sens))
                            }
                            .testTag("visualizer_sensitivity_${sens.key}")
                    ) {
                        Text(
                            text = sens.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) palette.accent else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            // Color Customization (Theme-synced + Curated Presets)
            Text(
                text = stringResource(R.string.visualizer_color_theme_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisualizerColorPreset.entries.forEach { preset ->
                    val selected = cfg.colorPreset == preset
                    val swatchColor = preset.primaryHex?.let { Color(it) } ?: palette.accent
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.accentContainer else palette.panelElevated.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, if (selected) swatchColor else palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                playUiClick()
                                onUpdateConfig(cfg.copy(colorPreset = preset))
                            }
                            .testTag("visualizer_color_${preset.key}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                            )
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenSoundStudio()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("visualizer_open_eq_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.visualizer_open_sound_studio), color = palette.accent)
            }

            Text(
                text = stringResource(R.string.visualizer_honest_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}
