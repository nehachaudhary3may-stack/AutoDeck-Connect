package com.example.ui.visualizer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.connectivity.BluetoothConnectivityState
import com.example.media.MediaUiState
import com.example.music.MusicSourceOrigin
import com.example.music.UsbMusicUiState
import com.example.visualizer.MusicVisualizerEngine
import com.example.visualizer.VisualizerSourceKind

/**
 * Stateful route connecting AutoDeck Music Visualizer Studio to the real Android [Visualizer]
 * audio engine, USB/Local ExoPlayer audio session, and Bluetooth/external media transport.
 */
@Composable
fun MusicVisualizerStudioRoute(
    usbMusicState: UsbMusicUiState,
    bluetoothState: BluetoothConnectivityState,
    externalMediaState: MediaUiState,
    onNativePlayPause: () -> Unit,
    onNativePrevious: () -> Unit,
    onNativeNext: () -> Unit,
    onExternalPlayPause: () -> Unit,
    onExternalPrevious: () -> Unit,
    onExternalNext: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val engine = remember(context.applicationContext) {
        MusicVisualizerEngine(context.applicationContext)
    }
    val state by engine.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        engine.onPermissionResult(granted)
    }

    DisposableEffect(engine) {
        engine.setScreenVisible(true)
        onDispose {
            engine.release()
        }
    }

    val nativeTrack = usbMusicState.playback.currentTrack
    val nativePlaying = usbMusicState.playback.isPlaying
    val nativeSource = when (nativeTrack?.origin) {
        MusicSourceOrigin.USB_DRIVE -> VisualizerSourceKind.USB
        MusicSourceOrigin.INTERNAL_STORAGE, MusicSourceOrigin.SINGLE_FILE -> VisualizerSourceKind.LOCAL
        else -> if (nativePlaying) VisualizerSourceKind.LOCAL else VisualizerSourceKind.NONE
    }
    val externalPlaying = externalMediaState.isActiveSession && externalMediaState.isPlaying
    val isBluetoothActive = bluetoothState.isA2dpActive || bluetoothState.connectedDevice != null

    LaunchedEffect(
        nativePlaying,
        usbMusicState.playback.audioSessionId,
        nativeSource,
        externalPlaying,
        isBluetoothActive
    ) {
        engine.updatePlaybackContext(
            nativePlaying = nativePlaying,
            nativeSessionId = usbMusicState.playback.audioSessionId,
            nativeSource = nativeSource,
            externalPlaying = externalPlaying,
            isBluetoothActive = isBluetoothActive
        )
    }

    val useExternalDeck = !nativePlaying && (
        externalPlaying || (nativeTrack == null && (externalMediaState.isActiveSession || isBluetoothActive))
    )

    val trackInfo = if (useExternalDeck) {
        VisualizerTrackInfo(
            title = externalMediaState.trackTitle.ifBlank { "Bluetooth / External Media" },
            artist = externalMediaState.artistName.ifBlank {
                bluetoothState.connectedDevice?.displayName ?: "Connected Audio"
            },
            sourceLabel = if (isBluetoothActive) "Bluetooth" else "External Media",
            isPlaying = externalMediaState.isPlaying
        )
    } else {
        VisualizerTrackInfo(
            title = nativeTrack?.title ?: "No Track Playing",
            artist = nativeTrack?.artist?.ifBlank { "AutoDeck Music" } ?: "Start USB, Local, or Bluetooth audio",
            sourceLabel = when (nativeSource) {
                VisualizerSourceKind.USB -> "USB Audio"
                VisualizerSourceKind.LOCAL -> "Local Storage"
                else -> "AutoDeck Player"
            },
            isPlaying = nativePlaying
        )
    }

    MusicVisualizerStudioContent(
        state = state,
        trackInfo = trackInfo,
        onUpdateConfig = { engine.updateConfig(it) },
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        onRetryCapture = { engine.retryCapture() },
        onPlayPause = if (useExternalDeck) onExternalPlayPause else onNativePlayPause,
        onPrevious = if (useExternalDeck) onExternalPrevious else onNativePrevious,
        onNext = if (useExternalDeck) onExternalNext else onNativeNext,
        onOpenSoundStudio = onOpenSoundStudio,
        onBack = onBack
    )
}
