package com.example.visualizer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.min

/**
 * Real-time audio visualizer engine backed strictly by Android's [Visualizer] API.
 *
 * - Attaches to the exact ExoPlayer audio session for USB/Local playback when available.
 * - Falls back to global output mix session (0) for Bluetooth A2DP / external media when permitted.
 * - Never fabricates fake bouncing animations when permissions, hardware, or audio data are unavailable.
 */
class MusicVisualizerEngine(context: Context) {
    private val appContext = context.applicationContext
    private val store = MusicVisualizerStore(appContext)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _state = MutableStateFlow(
        MusicVisualizerUiState(config = store.loadConfig())
    )
    val state: StateFlow<MusicVisualizerUiState> = _state.asStateFlow()

    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = -1
    private var screenVisible = false
    private var smoothedBins = FloatArray(MusicVisualizerFrame.BIN_COUNT)
    private var peakBins = FloatArray(MusicVisualizerFrame.BIN_COUNT)
    private var latestWaveform: List<Float> = MusicVisualizerFrame.emptyWaveform
    private var waveformHasSignal = false
    private var failedSessionIds = mutableSetOf<Int>()

    private var lastNativePlaying = false
    private var lastNativeSessionId = -1
    private var lastNativeSource = VisualizerSourceKind.NONE
    private var lastExternalPlaying = false
    private var lastExternalBluetooth = false

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun updateConfig(config: MusicVisualizerConfig) {
        store.saveConfig(config)
        _state.value = _state.value.copy(config = config)
        if (!config.effectsEnabled) {
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.DISABLED,
                statusDetail = "Visual effects disabled for performance.",
                frame = MusicVisualizerFrame.ZERO
            )
        } else {
            failedSessionIds.clear()
            reconcile()
        }
    }

    fun setScreenVisible(visible: Boolean) {
        screenVisible = visible
        if (!visible) {
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(frame = MusicVisualizerFrame.ZERO)
        } else {
            failedSessionIds.clear()
            reconcile()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            failedSessionIds.clear()
        }
        reconcile()
    }

    fun updatePlaybackContext(
        nativePlaying: Boolean,
        nativeSessionId: Int,
        nativeSource: VisualizerSourceKind,
        externalPlaying: Boolean,
        isBluetoothActive: Boolean
    ) {
        lastNativePlaying = nativePlaying
        lastNativeSessionId = nativeSessionId
        lastNativeSource = nativeSource
        lastExternalPlaying = externalPlaying
        lastExternalBluetooth = isBluetoothActive
        reconcile()
    }

    fun retryCapture() {
        failedSessionIds.clear()
        reconcile()
    }

    private fun reconcile() {
        val cfg = _state.value.config
        if (!cfg.effectsEnabled) {
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.DISABLED,
                activeSource = resolvePreferredSource().first,
                statusDetail = "Visual effects disabled for performance.",
                frame = MusicVisualizerFrame.ZERO
            )
            return
        }

        if (!screenVisible) {
            releaseVisualizer()
            return
        }

        val (sourceKind, targetSessionId, isPlayingNow) = resolvePreferredSource()
        if (!hasAudioPermission()) {
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.PERMISSION_REQUIRED,
                activeSource = sourceKind,
                attachedSessionId = -1,
                statusDetail = "Microphone / audio permission is required by Android to read live audio waves.",
                frame = MusicVisualizerFrame.ZERO
            )
            return
        }

        if (!isPlayingNow || targetSessionId < 0) {
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.WAITING_FOR_PLAYBACK,
                activeSource = sourceKind,
                attachedSessionId = -1,
                statusDetail = "Start playback from USB, Local Storage, or Bluetooth to see live visualization.",
                frame = MusicVisualizerFrame.ZERO
            )
            return
        }

        if (visualizer != null && attachedSessionId == targetSessionId) {
            _state.value = _state.value.copy(
                activeSource = sourceKind,
                attachedSessionId = targetSessionId
            )
            return
        }

        if (targetSessionId in failedSessionIds) {
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.UNAVAILABLE,
                activeSource = sourceKind,
                attachedSessionId = -1,
                statusDetail = unavailableMessageFor(sourceKind),
                frame = MusicVisualizerFrame.ZERO
            )
            return
        }

        attachVisualizer(targetSessionId, sourceKind)
    }

    private fun resolvePreferredSource(): Triple<VisualizerSourceKind, Int, Boolean> {
        val systemMusicActive = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
        return when {
            lastNativePlaying && lastNativeSessionId > 0 -> {
                Triple(lastNativeSource, lastNativeSessionId, true)
            }
            lastExternalPlaying && lastExternalBluetooth -> {
                Triple(VisualizerSourceKind.BLUETOOTH, 0, true)
            }
            lastExternalPlaying -> {
                Triple(VisualizerSourceKind.SYSTEM_OUTPUT, 0, true)
            }
            systemMusicActive && lastExternalBluetooth -> {
                Triple(VisualizerSourceKind.BLUETOOTH, 0, true)
            }
            systemMusicActive -> {
                Triple(VisualizerSourceKind.SYSTEM_OUTPUT, 0, true)
            }
            else -> Triple(lastNativeSource.takeIf { it != VisualizerSourceKind.NONE } ?: VisualizerSourceKind.NONE, -1, false)
        }
    }

    private fun attachVisualizer(sessionId: Int, sourceKind: VisualizerSourceKind) {
        releaseVisualizer()
        try {
            val vis = Visualizer(sessionId)
            val range = Visualizer.getCaptureSizeRange()
            val targetSize = range.last().coerceIn(range.first(), 512)
            vis.captureSize = targetSize
            val captureRate = min(Visualizer.getMaxCaptureRate(), 20_000)
            vis.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (waveform == null || waveform.isEmpty()) return
                        val (samples, hasSignal) = MusicVisualizerMath.processWaveformBytes(
                            waveform = waveform,
                            sensitivity = _state.value.config.sensitivity
                        )
                        latestWaveform = samples
                        waveformHasSignal = hasSignal
                    }

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (fft == null || fft.size < 4) return
                        val frame = MusicVisualizerMath.processFftBytes(
                            fft = fft,
                            prevBins = smoothedBins,
                            prevPeaks = peakBins,
                            sensitivity = _state.value.config.sensitivity,
                            prevWaveform = latestWaveform,
                            nowMs = System.currentTimeMillis()
                        )
                        smoothedBins = frame.bins.toFloatArray()
                        peakBins = frame.peaks.toFloatArray()
                        val combined = frame.copy(
                            hasLiveSignal = frame.hasLiveSignal || waveformHasSignal
                        )
                        _state.value = _state.value.copy(
                            captureState = VisualizerCaptureState.LIVE,
                            activeSource = sourceKind,
                            attachedSessionId = sessionId,
                            statusDetail = "Live audio capture active (${sourceKind.label}).",
                            frame = combined
                        )
                    }
                },
                captureRate,
                true,
                true
            )
            vis.enabled = true
            visualizer = vis
            attachedSessionId = sessionId
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.LIVE,
                activeSource = sourceKind,
                attachedSessionId = sessionId,
                statusDetail = "Connected to ${sourceKind.label}. Listening for audio data..."
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Android Visualizer unavailable on session $sessionId ($sourceKind): ${t.message}")
            failedSessionIds.add(sessionId)
            releaseVisualizer()
            clearBuffers()
            _state.value = _state.value.copy(
                captureState = VisualizerCaptureState.UNAVAILABLE,
                activeSource = sourceKind,
                attachedSessionId = -1,
                statusDetail = unavailableMessageFor(sourceKind),
                frame = MusicVisualizerFrame.ZERO
            )
        }
    }

    private fun unavailableMessageFor(sourceKind: VisualizerSourceKind): String = when (sourceKind) {
        VisualizerSourceKind.BLUETOOTH ->
            "This head unit restricts live waveform capture for Bluetooth/external audio streams. USB and Local Storage playback usually allow direct visualization."
        VisualizerSourceKind.SYSTEM_OUTPUT ->
            "Live capture of external system audio is restricted on this Android device."
        else ->
            "Android audio visualizer capture is unavailable on this session or head unit."
    }

    private fun clearBuffers() {
        smoothedBins = FloatArray(MusicVisualizerFrame.BIN_COUNT)
        peakBins = FloatArray(MusicVisualizerFrame.BIN_COUNT)
        latestWaveform = MusicVisualizerFrame.emptyWaveform
        waveformHasSignal = false
    }

    fun release() {
        screenVisible = false
        releaseVisualizer()
        clearBuffers()
    }

    private fun releaseVisualizer() {
        visualizer?.let { vis ->
            runCatching { vis.enabled = false }
            runCatching { vis.setDataCaptureListener(null, 0, false, false) }
            runCatching { vis.release() }
        }
        visualizer = null
        attachedSessionId = -1
    }

    companion object {
        private const val TAG = "MusicVisualizerEngine"
    }
}
