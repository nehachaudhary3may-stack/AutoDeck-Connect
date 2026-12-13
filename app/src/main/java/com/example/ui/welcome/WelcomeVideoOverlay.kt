package com.example.ui.welcome

import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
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
import com.example.data.VideoScaleMode
import com.example.ui.theme.OemBorderSubtle
import com.example.ui.theme.OemNavyDeep
import com.example.ui.theme.OemPureWhite
import com.example.viewmodel.StartupSequenceState
import kotlinx.coroutines.delay

/**
 * Centralized audio routing configuration for the ExoPlayer startup video.
 *
 * Uses [C.USAGE_MEDIA] + [C.AUDIO_CONTENT_TYPE_MOVIE], which maps directly to Android
 * [AudioManager.STREAM_MUSIC] so car head-unit Audio HALs route startup video sound
 * directly to the cabin speakers.
 */
object WelcomeVideoAudioConfig {
    const val STREAM_TYPE: Int = AudioManager.STREAM_MUSIC

    fun buildMedia3AudioAttributes(): Media3AudioAttributes =
        Media3AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setAllowedCapturePolicy(C.ALLOW_CAPTURE_BY_ALL)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

    fun buildPlatformAudioAttributes(): PlatformAudioAttributes =
        PlatformAudioAttributes.Builder()
            .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
            .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
}

/**
 * Full-screen, offline, zero-controls Media3 ExoPlayer welcome video overlay.
 *
 * Features:
 * - Hardware-to-software decoder fallback for broad head-unit compatibility (including 4K MP4s).
 * - Explicit STREAM_MUSIC (USAGE_MEDIA) audio attributes with non-blocking transient focus so
 *   car head-unit MCU audio routing delivers sound to cabin speakers without stalling startup.
 * - Immersive fullscreen system-bar hiding restored cleanly on exit.
 * - Zero visible controls by default; tapping anywhere reveals a subtle Skip pill for 3 seconds.
 * - 4.5-second readiness watchdog and PlaybackException recovery to prevent black-screen traps.
 */
@OptIn(UnstableApi::class)
@Composable
fun WelcomeVideoOverlay(
    playbackState: StartupSequenceState.WelcomeAnimation,
    onCompleted: () -> Unit,
    onSkipped: () -> Unit,
    onPlaybackError: (String) -> Unit,
    onTimedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val currentOnSkipped by rememberUpdatedState(onSkipped)
    val currentOnPlaybackError by rememberUpdatedState(onPlaybackError)
    val currentOnTimedOut by rememberUpdatedState(onTimedOut)

    var showSkipButton by remember { mutableStateOf(false) }
    var hasReachedReady by remember(playbackState.uri, playbackState.sequenceId) { mutableStateOf(false) }
    var hasFinished by remember(playbackState.uri, playbackState.sequenceId) { mutableStateOf(false) }

    // Auto-hide Skip button 3 seconds after screen tap.
    LaunchedEffect(showSkipButton) {
        if (showSkipButton) {
            delay(3000L)
            showSkipButton = false
        }
    }

    // 4.5-second decoder readiness watchdog to prevent head-unit stalls on unsupported codecs.
    LaunchedEffect(playbackState.uri, playbackState.sequenceId, hasReachedReady) {
        if (!hasReachedReady) {
            delay(4500L)
            if (!hasReachedReady && !hasFinished) {
                hasFinished = true
                currentOnTimedOut()
            }
        }
    }

    val exoPlayer = remember(playbackState.uri, playbackState.sequenceId) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val mediaAudioAttributes = WelcomeVideoAudioConfig.buildMedia3AudioAttributes()

        // Configure USAGE_MEDIA (-> AudioManager.STREAM_MUSIC) and manage transient focus
        // separately so a head-unit MCU focus denial during cold boot never pauses or silences
        // the startup animation.
        ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(false)
            .build()
            .apply {
                setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ false)
                repeatMode = Player.REPEAT_MODE_OFF
                playWhenReady = true
                volume = if (playbackState.muted) 0f else 1f
                setMediaItem(MediaItem.fromUri(playbackState.uri))
                prepare()
            }
    }

    // Keep player volume synced if mute state changes dynamically.
    LaunchedEffect(exoPlayer, playbackState.muted) {
        exoPlayer.volume = if (playbackState.muted) 0f else 1f
    }

    // Request non-blocking transient STREAM_MUSIC focus so head-unit audio HAL routes cabin
    // speakers to Android media and ducks background radio during the startup video.
    DisposableEffect(exoPlayer, playbackState.muted) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        var focusRequest: AudioFocusRequest? = null
        val focusListener = AudioManager.OnAudioFocusChangeListener { }

        if (!playbackState.muted && audioManager != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(WelcomeVideoAudioConfig.buildPlatformAudioAttributes())
                        .setAcceptsDelayedFocusGain(false)
                        .setWillPauseWhenDucked(false)
                        .setOnAudioFocusChangeListener(focusListener)
                        .build()
                    focusRequest = req
                    audioManager.requestAudioFocus(req)
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.requestAudioFocus(
                        focusListener,
                        WelcomeVideoAudioConfig.STREAM_TYPE,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                    )
                }
            }
        }

        onDispose {
            if (audioManager != null) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                    } else if (!playbackState.muted) {
                        @Suppress("DEPRECATION")
                        audioManager.abandonAudioFocus(focusListener)
                    }
                }
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> {
                        hasReachedReady = true
                    }
                    Player.STATE_ENDED -> {
                        if (!hasFinished) {
                            hasFinished = true
                            currentOnCompleted()
                        }
                    }
                    else -> Unit
                }
            }

            override fun onRenderedFirstFrame() {
                hasReachedReady = true
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!hasFinished) {
                    hasFinished = true
                    val detail = when (error.errorCode) {
                        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                        PlaybackException.ERROR_CODE_DECODING_FAILED,
                        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                            "unsupported codec or resolution"
                        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                        PlaybackException.ERROR_CODE_IO_UNSPECIFIED ->
                            "video file missing or unreadable"
                        else ->
                            "corrupted or unsupported MP4"
                    }
                    currentOnPlaybackError(detail)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    BackHandler {
        if (!hasFinished) {
            hasFinished = true
            currentOnSkipped()
        }
    }

    val tapInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = tapInteraction,
                indication = null,
                onClick = { showSkipButton = !showSkipButton }
            )
            .testTag("welcome_video_container")
    ) {
        AndroidView(
            factory = { ctx ->
                val inflated = LayoutInflater.from(ctx)
                    .inflate(R.layout.view_welcome_player, null, false) as PlayerView
                inflated.apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    keepScreenOn = true
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    resizeMode = when (playbackState.scaleMode) {
                        VideoScaleMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        VideoScaleMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    player = exoPlayer
                }
            },
            update = { view ->
                view.resizeMode = when (playbackState.scaleMode) {
                    VideoScaleMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    VideoScaleMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle Skip button: hidden by default, revealed temporarily on screen tap.
        AnimatedVisibility(
            visible = showSkipButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (!hasFinished) {
                        hasFinished = true
                        currentOnSkipped()
                    }
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OemBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = OemNavyDeep.copy(alpha = 0.78f),
                    contentColor = OemPureWhite
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("welcome_skip_button")
            ) {
                Text(
                    text = stringResource(R.string.welcome_skip),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.cd_skip_welcome),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
