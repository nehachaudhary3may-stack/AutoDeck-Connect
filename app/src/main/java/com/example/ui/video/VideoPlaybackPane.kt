package com.example.ui.video

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.VolumeUiState
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.video.DrivingSafetyState
import com.example.video.VideoAspectMode
import com.example.video.VideoLibraryItem
import com.example.video.VideoPlaybackError
import com.example.video.VideoResumeStore
import com.example.video.VideoSourceOrigin
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Full automotive native video playback surface powered by Media3 [ExoPlayer].
 *
 * Features:
 * - Hardware + software fallback decoders for broad head-unit format compatibility.
 * - Automatic resume from last saved playback position + periodic persistence.
 * - Large touch-friendly seek, -10s/+10s, prev/next, play/pause, volume, aspect, fullscreen.
 * - Strict driving safety restriction: immediately pauses & shields video when moving (>= 5 km/h).
 * - Graceful USB removal & unsupported format error overlay.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlaybackPane(
    video: VideoLibraryItem,
    hasPlaylistNavigation: Boolean,
    aspectMode: VideoAspectMode,
    isFullscreen: Boolean,
    volumeState: VolumeUiState,
    drivingSafety: DrivingSafetyState,
    playbackError: VideoPlaybackError?,
    onBackToLibrary: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleAspectMode: () -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onConfirmParked: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onSaveProgress: (uriString: String, positionMs: Long, durationMs: Long) -> Unit,
    onVideoCompleted: (uriString: String) -> Unit,
    onPlaybackError: (PlaybackException) -> Unit,
    modifier: Modifier = Modifier,
    enableNativePlayerSurface: Boolean = true
) {
    val palette = LocalAutoDeckTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val playUiClick = LocalUiSoundFeedback.current

    var isPlaying by remember(video.uriString) { mutableStateOf(false) }
    var isBuffering by remember(video.uriString) { mutableStateOf(enableNativePlayerSurface) }
    var positionMs by remember(video.uriString) { mutableLongStateOf(video.resumePositionMs) }
    var durationMs by remember(video.uriString) { mutableLongStateOf(video.durationMs) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableFloatStateOf(0f) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionToken by remember { mutableLongStateOf(0L) }

    val exoPlayer: ExoPlayer? = remember(video.uriString, enableNativePlayerSurface) {
        if (!enableNativePlayerSurface) {
            null
        } else {
            runCatching {
                val renderersFactory = DefaultRenderersFactory(context)
                    .setEnableDecoderFallback(true)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()
                ExoPlayer.Builder(context, renderersFactory)
                    .setAudioAttributes(audioAttrs, true)
                    .setHandleAudioBecomingNoisy(true)
                    .build()
            }.getOrNull()
        }
    }

    // Load video into ExoPlayer & seek to saved resume position
    DisposableEffect(exoPlayer, video.uriString) {
        val player = exoPlayer
        if (player != null) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = state == Player.STATE_BUFFERING
                    val dur = player.duration
                    if (dur > 0L) durationMs = dur
                    if (state == Player.STATE_ENDED) {
                        onVideoCompleted(video.uriString)
                        controlsVisible = true
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    isPlaying = false
                    controlsVisible = true
                    onPlaybackError(error)
                }
            }
            player.addListener(listener)
            runCatching {
                player.setMediaItem(MediaItem.fromUri(Uri.parse(video.uriString)))
                if (video.resumePositionMs > 0L) {
                    player.seekTo(video.resumePositionMs)
                }
                player.playWhenReady = drivingSafety.isPlaybackAllowed
                player.prepare()
            }
            onDispose {
                val finalPos = runCatching { player.currentPosition }.getOrDefault(positionMs)
                val finalDur = runCatching { player.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                onSaveProgress(video.uriString, finalPos, finalDur)
                player.removeListener(listener)
                runCatching {
                    player.stop()
                    player.release()
                }
            }
        } else {
            onDispose { }
        }
    }

    // Pause cleanly on Activity pause/stop and save resume position
    DisposableEffect(lifecycleOwner, exoPlayer, video.uriString) {
        val observer = LifecycleEventObserver { _, event ->
            val player = exoPlayer ?: return@LifecycleEventObserver
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val pos = runCatching { player.currentPosition }.getOrDefault(positionMs)
                val dur = runCatching { player.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                onSaveProgress(video.uriString, pos, dur)
                runCatching { player.pause() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Strictly enforce driving motion restriction on the live player
    LaunchedEffect(drivingSafety.isVehicleMoving, drivingSafety.isPlaybackAllowed, exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (drivingSafety.isVehicleMoving || !drivingSafety.isPlaybackAllowed) {
            if (player.isPlaying || player.playWhenReady) {
                val pos = runCatching { player.currentPosition }.getOrDefault(positionMs)
                val dur = runCatching { player.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                onSaveProgress(video.uriString, pos, dur)
                runCatching { player.pause() }
            }
        } else if (playbackError == null && player.playbackState != Player.STATE_ENDED) {
            runCatching { player.play() }
        }
    }

    // Poll playback position and periodically persist resume progress
    LaunchedEffect(exoPlayer, video.uriString) {
        val player = exoPlayer ?: return@LaunchedEffect
        var tick = 0
        while (true) {
            delay(400L)
            if (!isUserSeeking) {
                val pos = runCatching { player.currentPosition }.getOrDefault(positionMs)
                val dur = runCatching { player.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                positionMs = pos
                if (dur > 0L) durationMs = dur
                tick++
                if (tick % 8 == 0 && pos > 0L && dur > 0L) {
                    onSaveProgress(video.uriString, pos, dur)
                }
            }
        }
    }

    // Auto-hide controls after 4.5s while actively playing
    LaunchedEffect(controlsVisible, isPlaying, lastInteractionToken, isUserSeeking, playbackError) {
        if (controlsVisible && isPlaying && !isUserSeeking && playbackError == null && drivingSafety.isPlaybackAllowed) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("video_playback_pane")
    ) {
        // Real Media3 video surface (hidden behind safety overlay while vehicle is moving)
        if (exoPlayer != null && drivingSafety.isPlaybackAllowed && playbackError == null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("video_player_surface"),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        setKeepContentOnPlayerReset(false)
                        player = exoPlayer
                        resizeMode = if (aspectMode == VideoAspectMode.FILL) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                    view.resizeMode = if (aspectMode == VideoAspectMode.FILL) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                }
            )
        }

        if (drivingSafety.isPlaybackAllowed && playbackError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        controlsVisible = !controlsVisible
                        lastInteractionToken++
                    }
            )
        }

        if (isBuffering && drivingSafety.isPlaybackAllowed && playbackError == null) {
            CircularProgressIndicator(
                color = palette.accent,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
            )
        }

        // Automotive Controls Overlay (only shown when allowed and no fatal error overlay)
        AnimatedVisibility(
            visible = (controlsVisible || !isPlaying) && drivingSafety.isPlaybackAllowed && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val safeInsets = if (isFullscreen) {
                WindowInsets.displayCutout
            } else {
                WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.displayCutout)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.78f),
                            0.28f to Color.Black.copy(alpha = 0.20f),
                            0.68f to Color.Black.copy(alpha = 0.22f),
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
                    .windowInsetsPadding(safeInsets)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Top Bar: Back + Title + Source Badge + Aspect + Fullscreen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = {
                            playUiClick()
                            onBackToLibrary()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("video_player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = video.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("video_player_title")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (video.origin == VideoSourceOrigin.USB_DRIVE) {
                                Icon(
                                    imageVector = Icons.Rounded.Usb,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = video.folderName,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.76f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (drivingSafety.hasGpsSpeedLock) {
                                Text(
                                    text = "• ${stringResource(R.string.video_safety_parked_badge)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF66E0A3)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            playUiClick()
                            lastInteractionToken++
                            onToggleAspectMode()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("video_aspect_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = stringResource(R.string.video_cd_aspect_ratio),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            playUiClick()
                            lastInteractionToken++
                            onToggleFullscreen()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("video_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) {
                                Icons.Rounded.FullscreenExit
                            } else {
                                Icons.Rounded.Fullscreen
                            },
                            contentDescription = stringResource(R.string.video_cd_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Center Large Automotive Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    if (hasPlaylistNavigation) {
                        TransportCircleButton(
                            onClick = {
                                playUiClick()
                                lastInteractionToken++
                                onPreviousVideo()
                            },
                            sizeDp = 54,
                            testTag = "video_prev_button"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.video_cd_previous),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    TransportCircleButton(
                        onClick = {
                            playUiClick()
                            lastInteractionToken++
                            val target = (positionMs - 10_000L).coerceAtLeast(0L)
                            exoPlayer?.seekTo(target)
                            positionMs = target
                        },
                        sizeDp = 58,
                        testTag = "video_rewind_10_button"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.video_cd_rewind_10),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    // Primary Play / Pause button
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)), CircleShape)
                            .clickable {
                                playUiClick()
                                lastInteractionToken++
                                val player = exoPlayer
                                if (player != null) {
                                    if (player.playbackState == Player.STATE_ENDED) {
                                        player.seekTo(0L)
                                        player.play()
                                    } else if (player.isPlaying) {
                                        player.pause()
                                        onSaveProgress(video.uriString, player.currentPosition, player.duration.coerceAtLeast(0L))
                                    } else {
                                        player.play()
                                    }
                                } else {
                                    isPlaying = !isPlaying
                                }
                            }
                            .testTag("video_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = palette.onAccent,
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    TransportCircleButton(
                        onClick = {
                            playUiClick()
                            lastInteractionToken++
                            val maxPos = if (durationMs > 0L) durationMs else positionMs + 10_000L
                            val target = (positionMs + 10_000L).coerceAtMost(maxPos)
                            exoPlayer?.seekTo(target)
                            positionMs = target
                        },
                        sizeDp = 58,
                        testTag = "video_forward_10_button"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.video_cd_forward_10),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    if (hasPlaylistNavigation) {
                        TransportCircleButton(
                            onClick = {
                                playUiClick()
                                lastInteractionToken++
                                onNextVideo()
                            },
                            sizeDp = 54,
                            testTag = "video_next_button"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.video_cd_next),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // Bottom Bar: Seek Slider + Time + Volume Slider & Mute
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val effectiveDuration = durationMs.coerceAtLeast(1L)
                    val sliderVal = if (isUserSeeking) {
                        seekPreviewMs
                    } else {
                        positionMs.coerceIn(0L, effectiveDuration).toFloat()
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = VideoResumeStore.formatVideoDuration(sliderVal.toLong()),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            modifier = Modifier.testTag("video_elapsed_text")
                        )

                        Slider(
                            value = sliderVal,
                            onValueChange = { value ->
                                isUserSeeking = true
                                seekPreviewMs = value
                                lastInteractionToken++
                            },
                            onValueChangeFinished = {
                                val target = seekPreviewMs.toLong().coerceIn(0L, effectiveDuration)
                                exoPlayer?.seekTo(target)
                                positionMs = target
                                isUserSeeking = false
                                onSaveProgress(video.uriString, target, durationMs)
                            },
                            valueRange = 0f..effectiveDuration.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_seek_slider")
                        )

                        Text(
                            text = VideoResumeStore.formatVideoDuration(durationMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.testTag("video_duration_text")
                        )
                    }

                    // Bottom secondary row: Volume control + Aspect badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.width(260.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    lastInteractionToken++
                                    onToggleVolumeMute()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("video_volume_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (volumeState.isMuted || volumeState.volumePercent == 0) {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    },
                                    contentDescription = stringResource(R.string.cd_volume_mute),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Slider(
                                value = volumeState.volumePercent.toFloat(),
                                onValueChange = { pct ->
                                    lastInteractionToken++
                                    onVolumePercentChange(pct.roundToInt())
                                },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.26f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("video_volume_slider")
                            )

                            Text(
                                text = "${volumeState.volumePercent}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.width(38.dp)
                            )
                        }

                        Text(
                            text = if (aspectMode == VideoAspectMode.FILL) {
                                stringResource(R.string.video_aspect_fill)
                            } else {
                                stringResource(R.string.video_aspect_fit)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 1. STRICT DRIVING SAFETY LOCK OVERLAY (vehicle moving >= 5 km/h)
        if (drivingSafety.isVehicleMoving) {
            DrivingMotionBlockedOverlay(
                speedKmh = drivingSafety.speedKmh,
                onBackToLibrary = onBackToLibrary
            )
        } else if (!drivingSafety.isPlaybackAllowed) {
            // 2. PARKED CONFIRMATION GATE (when GPS speed lock is unavailable / not yet acquired)
            ParkedConfirmationOverlay(
                hasLocationPermission = drivingSafety.hasLocationPermission,
                videoTitle = video.displayName,
                onConfirmParked = onConfirmParked,
                onRequestLocationPermission = onRequestLocationPermission,
                onBackToLibrary = onBackToLibrary
            )
        } else if (playbackError != null) {
            // 3. GRACEFUL USB REMOVAL / UNSUPPORTED CODEC ERROR OVERLAY
            PlaybackErrorOverlay(
                error = playbackError,
                hasNextVideo = hasPlaylistNavigation && !playbackError.isStorageRemoved,
                onNextVideo = onNextVideo,
                onBackToLibrary = onBackToLibrary
            )
        }
    }
}

@Composable
private fun TransportCircleButton(
    onClick: () -> Unit,
    sizeDp: Int,
    testTag: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun DrivingMotionBlockedOverlay(
    speedKmh: Float,
    onBackToLibrary: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundTop.copy(alpha = 0.97f))
            .testTag("video_driving_lock_overlay")
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        OemPanelCard(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .padding(8.dp),
            cornerRadius = 22.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935).copy(alpha = 0.18f))
                        .border(1.5.dp, Color(0xFFE53935).copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = Color(0xFFFF6E6E),
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.video_driving_lock_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.video_driving_lock_detail, speedKmh.roundToInt()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onBackToLibrary,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("video_driving_lock_back_button")
                ) {
                    Text(
                        text = stringResource(R.string.video_back_to_library),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun ParkedConfirmationOverlay(
    hasLocationPermission: Boolean,
    videoTitle: String,
    onConfirmParked: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onBackToLibrary: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundTop.copy(alpha = 0.95f))
            .testTag("video_parked_confirm_overlay")
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        OemPanelCard(
            modifier = Modifier.fillMaxWidth(0.74f),
            cornerRadius = 22.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.18f))
                        .border(1.5.dp, palette.accent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.video_parked_confirm_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.video_parked_confirm_detail, videoTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onBackToLibrary,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("video_parked_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.video_back_to_library),
                            color = palette.textPrimary
                        )
                    }

                    if (!hasLocationPermission) {
                        OutlinedButton(
                            onClick = onRequestLocationPermission,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("video_enable_gps_guard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.video_enable_speed_monitor),
                                color = palette.accent
                            )
                        }
                    }

                    Button(
                        onClick = onConfirmParked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("video_confirm_parked_button")
                    ) {
                        Text(
                            text = stringResource(R.string.video_confirm_parked_action),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackErrorOverlay(
    error: VideoPlaybackError,
    hasNextVideo: Boolean,
    onNextVideo: () -> Unit,
    onBackToLibrary: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundTop.copy(alpha = 0.96f))
            .testTag("video_playback_error_overlay")
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        OemPanelCard(
            modifier = Modifier.fillMaxWidth(0.70f),
            cornerRadius = 22.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (error.isStorageRemoved) Icons.Rounded.Usb else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFFFB74D),
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = error.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = error.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onBackToLibrary,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("video_error_back_button")
                    ) {
                        Text(text = stringResource(R.string.video_back_to_library))
                    }

                    if (hasNextVideo) {
                        OutlinedButton(
                            onClick = onNextVideo,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("video_error_next_button")
                        ) {
                            Text(
                                text = stringResource(R.string.video_try_next),
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
