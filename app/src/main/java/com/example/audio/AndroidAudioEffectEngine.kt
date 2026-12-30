package com.example.audio

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Visualizer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.music.MusicSourceOrigin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure conflict-detection classifier for head-unit audio sources so AutoDeck's Equalizer
 * never interferes with phone calls, Android Auto, Apple CarPlay, or hardware Radio tuners.
 */
object AudioConflictDetector {

    private val ANDROID_AUTO_TOKENS = listOf(
        "projection.gearhead",
        "gb.xxy.hr",
        "headunit",
        "androidauto"
    )

    private val APPLE_CARPLAY_TOKENS = listOf(
        "speedplay",
        "carlink",
        "zlink",
        "tlink",
        "autokit",
        "carplay",
        "carbit"
    )

    private val RADIO_TUNER_TOKENS = listOf(
        "navradio",
        "fmradio",
        "android.fm",
        "car.radio",
        "mcu.radio",
        "fyt.radio",
        "mtc.radio",
        "tw.radio",
        "syu.radio"
    )

    fun evaluateConflict(
        audioMode: Int,
        activePackageName: String
    ): AudioConflictReason {
        if (audioMode == AudioManager.MODE_IN_CALL ||
            audioMode == AudioManager.MODE_IN_COMMUNICATION ||
            audioMode == AudioManager.MODE_RINGTONE
        ) {
            return AudioConflictReason.PHONE_CALL
        }
        val pkg = activePackageName.lowercase()
        if (pkg.isBlank()) return AudioConflictReason.NONE
        if (ANDROID_AUTO_TOKENS.any { pkg.contains(it) }) {
            return AudioConflictReason.ANDROID_AUTO
        }
        if (APPLE_CARPLAY_TOKENS.any { pkg.contains(it) }) {
            return AudioConflictReason.APPLE_CARPLAY
        }
        if (RADIO_TUNER_TOKENS.any { pkg.contains(it) }) {
            return AudioConflictReason.RADIO_TUNER
        }
        return AudioConflictReason.NONE
    }
}

/**
 * Real Android AudioEffect & Visualizer engine for AutoDeck 2.0 (Android 9+ / API 28+ optimized,
 * with graceful fallback down to API 24).
 *
 * - Queries real system AudioEffect descriptors before creating effects.
 * - Uses DynamicsProcessing (API 28+) for true 10-band EQ, stereo L/R balance, and anti-clipping limiter.
 * - Falls back cleanly to standard Android Equalizer when DynamicsProcessing is unavailable.
 * - Integrates real BassBoost, Virtualizer (stereo soundstage), PresetReverb, LoudnessEnhancer, and Visualizer.
 * - Automatically bypasses/releases during calls, Android Auto, Apple CarPlay, and Radio tuner playback.
 * - Never alters system stream volume.
 */
class AndroidAudioEffectEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    private var currentConfig: EqualizerConfig = EqualizerConfig.defaultConfig()
    private var currentProfiles: List<CustomEqualizerProfile> = emptyList()
    private var activeMediaPackage: String = ""
    private var isMediaSessionPlaying: Boolean = false
    private var isEqualizerScreenOpen: Boolean = false

    // External music player audio session discovered via Android's standard broadcast
    private var externalAudioSessionId: Int = AudioManager.AUDIO_SESSION_ID_GENERATE
    private var externalAudioPackage: String = ""
    // Dedicated native AutoDeck USB Music Player ExoPlayer audio session ID (highest priority when active)
    private var nativeMusicSessionId: Int = AudioManager.AUDIO_SESSION_ID_GENERATE
    private var isNativeMusicPlaying: Boolean = false
    private var nativeMusicOrigin: MusicSourceOrigin? = null
    private var isBluetoothAudioConnected: Boolean = false
    private var lastProbedSessionId: Int = -1
    private var isReceiverRegistered: Boolean = false

    // Attached Android AudioEffect instances
    private var attachedSessionId: Int = -1
    private var dynamicsProcessing: Any? = null // DynamicsProcessing on API 28+
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: CompatVirtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var visualizer: Visualizer? = null

    private var smoothedBars = FloatArray(EqualizerUiState.SPECTRUM_BAR_COUNT)
    private var peakBars = FloatArray(EqualizerUiState.SPECTRUM_BAR_COUNT)
    private var visualizerUnsupportedOnSession = false

    private val audioSessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, AudioManager.AUDIO_SESSION_ID_GENERATE)
            val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME).orEmpty()
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                    if (sessionId > 0) {
                        externalAudioSessionId = sessionId
                        externalAudioPackage = pkg
                        syncEngineState()
                    }
                }
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> {
                    if (sessionId == externalAudioSessionId) {
                        externalAudioSessionId = AudioManager.AUDIO_SESSION_ID_GENERATE
                        externalAudioPackage = ""
                        syncEngineState()
                    }
                }
            }
        }
    }

    fun startMonitoring() {
        if (!_state.value.capabilities.probed) {
            probeHardwareCapabilities()
        }
        registerAudioSessionReceiver()
        syncEngineState()
    }

    fun stopMonitoring() {
        unregisterAudioSessionReceiver()
        releaseVisualizer()
        if (!isPlaybackActive()) {
            releaseAllEffects()
        }
    }

    fun setEqualizerScreenVisible(visible: Boolean) {
        isEqualizerScreenOpen = visible
        if (visible && !_state.value.capabilities.probed) {
            probeHardwareCapabilities()
        }
        syncEngineState()
    }

    fun updateMediaContext(isPlaying: Boolean, activePackageName: String) {
        val changed = (isMediaSessionPlaying != isPlaying) || (activeMediaPackage != activePackageName)
        isMediaSessionPlaying = isPlaying
        activeMediaPackage = activePackageName
        if (changed) {
            syncEngineState()
        }
    }

    /**
     * Connects AutoDeck's native USB Music Player [ExoPlayer.audioSessionId] directly to Advanced
     * Sound Studio. On Android 9 head units that lock global session `0`, probing the app's own
     * audio session enables real 10-band DynamicsProcessing, BassBoost, Virtualizer, Reverb, and
     * LoudnessEnhancer while still honestly reporting any effect unsupported by the hardware.
     */
    fun updateNativeMusicSession(sessionId: Int, isPlaying: Boolean) {
        val normalizedId = if (sessionId > 0) sessionId else AudioManager.AUDIO_SESSION_ID_GENERATE
        val changed = (nativeMusicSessionId != normalizedId) || (isNativeMusicPlaying != isPlaying)
        nativeMusicSessionId = normalizedId
        isNativeMusicPlaying = isPlaying
        if (normalizedId > 0 && lastProbedSessionId != normalizedId) {
            probeHardwareCapabilities(preferredSessionId = normalizedId)
        }
        if (changed) {
            syncEngineState()
        }
    }

    fun updateSourceContext(
        nativeOrigin: MusicSourceOrigin?,
        bluetoothAudioConnected: Boolean
    ) {
        val changed = (nativeMusicOrigin != nativeOrigin) ||
            (isBluetoothAudioConnected != bluetoothAudioConnected)
        nativeMusicOrigin = nativeOrigin
        isBluetoothAudioConnected = bluetoothAudioConnected
        if (changed) {
            syncEngineState()
        }
    }

    fun updateConfig(config: EqualizerConfig, customProfiles: List<CustomEqualizerProfile>) {
        currentConfig = config
        currentProfiles = customProfiles
        _state.value = _state.value.copy(
            config = config,
            customProfiles = customProfiles
        )
        syncEngineState()
    }

    fun refreshCapabilitiesAndPermissions() {
        visualizerUnsupportedOnSession = false
        probeHardwareCapabilities()
        syncEngineState()
    }

    fun hasVisualizerPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Queries Android's real AudioEffect framework descriptors and verifies whether
     * audio effect attachment is permitted on this device.
     */
    fun probeHardwareCapabilities(preferredSessionId: Int = -1): AudioHardwareCapabilities {
        val descriptors = runCatching { AudioEffect.queryEffects().orEmpty() }.getOrElse { emptyArray() }
        val types = descriptors.mapNotNull { it.type }.toSet()

        val hasDynamicsDescriptor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            types.contains(AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING)
        val hasEqDescriptor = types.contains(AudioEffect.EFFECT_TYPE_EQUALIZER)
        val hasBassDescriptor = types.contains(AudioEffect.EFFECT_TYPE_BASS_BOOST)
        val hasVirtDescriptor = types.contains(AudioEffect.EFFECT_TYPE_VIRTUALIZER)
        val hasReverbDescriptor = types.contains(AudioEffect.EFFECT_TYPE_PRESET_REVERB)
        val hasLoudnessDescriptor = types.contains(AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER)

        // Probe real session attachment safely on AutoDeck's native session, active external session, or 0
        val probeSession = when {
            preferredSessionId > 0 -> preferredSessionId
            nativeMusicSessionId > 0 -> nativeMusicSessionId
            externalAudioSessionId > 0 -> externalAudioSessionId
            else -> 0
        }
        lastProbedSessionId = probeSession
        var eqBackend = EqBackendKind.UNAVAILABLE
        var bandCount = 0
        var bandFreqs = EqualizerConfig.CANONICAL_FREQUENCIES_HZ
        var minBandDb = EqualizerConfig.MIN_SAFE_BAND_DB
        var maxBandDb = EqualizerConfig.MAX_SAFE_BAND_DB
        var supportsBalance = false
        var globalPermitted = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasDynamicsDescriptor) {
            val probeDp = createDynamicsProcessingSafely(probeSession)
            if (probeDp != null) {
                eqBackend = EqBackendKind.DYNAMICS_PROCESSING_10_BAND
                bandCount = 10
                bandFreqs = EqualizerConfig.CANONICAL_FREQUENCIES_HZ
                supportsBalance = true
                globalPermitted = true
                runCatching { probeDp.release() }
            }
        }

        if (eqBackend == EqBackendKind.UNAVAILABLE && hasEqDescriptor) {
            val probeEq = runCatching { Equalizer(0, probeSession) }.getOrNull()
            if (probeEq != null) {
                try {
                    val count = probeEq.numberOfBands.toInt().coerceAtLeast(0)
                    val range = probeEq.bandLevelRange
                    val freqs = (0 until count).map { idx ->
                        (probeEq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
                    }
                    if (count > 0) {
                        eqBackend = EqBackendKind.LEGACY_EQUALIZER
                        bandCount = count
                        bandFreqs = freqs
                        if (range != null && range.size >= 2) {
                            minBandDb = max(range[0] / 100f, EqualizerConfig.MIN_SAFE_BAND_DB)
                            maxBandDb = min(range[1] / 100f, EqualizerConfig.MAX_SAFE_BAND_DB)
                        }
                        globalPermitted = true
                    }
                } catch (_: Throwable) {
                    // Leave unavailable if driver throws on query
                } finally {
                    runCatching { probeEq.release() }
                }
            }
        }

        val bassSupported = if (hasBassDescriptor) {
            probeEffectAvailable {
                val bb = BassBoost(0, probeSession)
                val ok = bb.strengthSupported
                bb.release()
                ok
            }
        } else {
            false
        }

        val virtSupported = if (hasVirtDescriptor) {
            probeEffectAvailable {
                val v = CompatVirtualizer.create(0, probeSession) ?: return@probeEffectAvailable false
                val ok = v.strengthSupported
                v.release()
                ok
            }
        } else {
            false
        }

        val reverbSupported = if (hasReverbDescriptor) {
            probeEffectAvailable {
                val r = PresetReverb(0, probeSession)
                r.release()
                true
            }
        } else {
            false
        }

        val loudnessSupported = if (hasLoudnessDescriptor) {
            probeEffectAvailable {
                val l = LoudnessEnhancer(probeSession)
                l.release()
                true
            }
        } else {
            false
        }

        if (bassSupported || virtSupported || reverbSupported || loudnessSupported) {
            globalPermitted = true
        }

        val visualizerSupported = runCatching { Visualizer.getCaptureSizeRange() }.getOrNull() != null
        val outputChannelCount = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.flatMap { it.channelCounts.toList() }
                ?.maxOrNull()
                ?.coerceAtLeast(2)
                ?: 2
        }.getOrDefault(2)
        val supportsFader = outputChannelCount >= 4 && eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND
        val isStereoOnly = outputChannelCount < 4

        val channelLabel = if (isStereoOnly) "Stereo processing" else "$outputChannelCount-ch processing"
        val statusSummary = when {
            eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND ->
                "10-Band Android DSP active ($channelLabel)"
            eqBackend == EqBackendKind.LEGACY_EQUALIZER ->
                "$bandCount-Band Hardware Equalizer detected ($channelLabel)"
            bassSupported || virtSupported || loudnessSupported ->
                "Limited Android AudioFX detected on this head unit"
            else ->
                "This head unit's audio driver does not permit third-party Android AudioFX attachment"
        }

        val caps = AudioHardwareCapabilities(
            probed = true,
            eqBackend = eqBackend,
            supportedBandCount = bandCount,
            bandCenterFrequenciesHz = bandFreqs,
            minBandDb = minBandDb,
            maxBandDb = maxBandDb,
            supportsTenBandEq = eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND || bandCount >= 10,
            supportsBalance = supportsBalance,
            supportsBassBoost = bassSupported,
            supportsVirtualizer = virtSupported,
            supportsReverb = reverbSupported,
            supportsLoudnessEnhancer = loudnessSupported,
            supportsVisualizer = visualizerSupported,
            isStereoProcessingOnly = isStereoOnly,
            outputChannelCount = outputChannelCount,
            supportsFader = supportsFader,
            globalSessionPermitted = globalPermitted,
            statusDetail = statusSummary
        )

        _state.value = _state.value.copy(capabilities = caps)
        return caps
    }

    /**
     * Synchronizes attached Android AudioEffects and Visualizer with current config,
     * playback activity, screen visibility, and conflict rules.
     */
    @Synchronized
    fun syncEngineState() {
        val caps = _state.value.capabilities
        val effectivePkg = when {
            isNativeMusicPlaying -> context.packageName
            externalAudioPackage.isNotBlank() -> externalAudioPackage
            else -> activeMediaPackage
        }
        val audioMode = runCatching { audioManager?.mode ?: AudioManager.MODE_NORMAL }
            .getOrDefault(AudioManager.MODE_NORMAL)
        val playing = isPlaybackActive()
        val conflict = AudioConflictDetector.evaluateConflict(audioMode, effectivePkg)
        val (activePlaybackSource, routingEntries) = PlaybackSourceClassifier.classifySources(
            activePackage = effectivePkg,
            selfPackage = context.packageName,
            isNativeMusicPlaying = isNativeMusicPlaying,
            nativeMusicOrigin = nativeMusicOrigin,
            isBluetoothAudioConnected = isBluetoothAudioConnected,
            capabilities = caps,
            conflictReason = conflict,
            hasExternalSession = externalAudioSessionId > 0
        )

        // If there is a conflict (phone call, Android Auto, Apple CarPlay, Radio), immediately release effects
        if (conflict != AudioConflictReason.NONE) {
            releaseAllEffects()
            releaseVisualizer()
            _state.value = _state.value.copy(
                isEngineAttached = false,
                attachedSessionId = -1,
                activeSourcePackage = effectivePkg,
                conflictReason = conflict,
                isAudioPlaying = playing,
                antiClippingReductionDb = 0f,
                visualizerStatus = VisualizerStatus.INACTIVE,
                spectrumBars = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                spectrumPeaks = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                activePlaybackSource = activePlaybackSource,
                sourceRoutingEntries = routingEntries
            )
            return
        }

        val targetSessionId = when {
            nativeMusicSessionId > 0 && (isNativeMusicPlaying || externalAudioSessionId <= 0) -> nativeMusicSessionId
            externalAudioSessionId > 0 -> externalAudioSessionId
            else -> 0
        }

        // Visualizer runs ONLY while Equalizer screen is visible
        syncVisualizer(targetSessionId = targetSessionId, isPlaying = playing, caps = caps)

        // Effects attach ONLY when Master EQ is enabled AND (music is playing OR Equalizer screen is open)
        val shouldAttachEffects = currentConfig.masterEnabled &&
            caps.hasAnySupportedEffect &&
            (playing || isEqualizerScreenOpen)

        if (!shouldAttachEffects) {
            releaseAllEffects()
            val reason = if (currentConfig.masterEnabled && caps.probed && !caps.globalSessionPermitted) {
                AudioConflictReason.SESSION_NOT_PERMITTED
            } else {
                AudioConflictReason.NONE
            }
            _state.value = _state.value.copy(
                isEngineAttached = false,
                attachedSessionId = -1,
                activeSourcePackage = effectivePkg,
                conflictReason = reason,
                isAudioPlaying = playing,
                antiClippingReductionDb = 0f,
                activePlaybackSource = activePlaybackSource,
                sourceRoutingEntries = routingEntries
            )
            return
        }

        // Re-attach if session changed or not yet attached
        if (attachedSessionId != targetSessionId) {
            releaseAllEffects()
            attachEffectsToSession(targetSessionId, caps)
        }

        val attached = (dynamicsProcessing != null ||
            legacyEqualizer != null ||
            bassBoost != null ||
            virtualizer != null ||
            presetReverb != null ||
            loudnessEnhancer != null)

        val antiClipDb = if (attached) {
            applyConfigToAttachedEffects(currentConfig, caps)
        } else {
            0f
        }

        val finalConflict = if (!attached && currentConfig.masterEnabled) {
            AudioConflictReason.SESSION_NOT_PERMITTED
        } else {
            AudioConflictReason.NONE
        }

        _state.value = _state.value.copy(
            isEngineAttached = attached,
            attachedSessionId = if (attached) attachedSessionId else -1,
            activeSourcePackage = effectivePkg,
            conflictReason = finalConflict,
            isAudioPlaying = playing,
            antiClippingReductionDb = antiClipDb,
            activePlaybackSource = activePlaybackSource,
            sourceRoutingEntries = routingEntries
        )
    }

    private fun attachEffectsToSession(sessionId: Int, caps: AudioHardwareCapabilities) {
        attachedSessionId = sessionId

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            caps.eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND
        ) {
            val targetChannels = if (caps.supportsFader) 4 else 2
            dynamicsProcessing = createDynamicsProcessingSafely(sessionId, targetChannels)
                ?: if (targetChannels > 2) createDynamicsProcessingSafely(sessionId, 2) else null
        }

        if (dynamicsProcessing == null &&
            (caps.eqBackend == EqBackendKind.LEGACY_EQUALIZER ||
                caps.eqBackend == EqBackendKind.DYNAMICS_PROCESSING_10_BAND)
        ) {
            legacyEqualizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        }

        if (caps.supportsBassBoost) {
            bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
        }
        if (caps.supportsVirtualizer) {
            virtualizer = CompatVirtualizer.create(0, sessionId)
        }
        if (caps.supportsReverb) {
            presetReverb = runCatching { PresetReverb(0, sessionId) }.getOrNull()
        }
        if (caps.supportsLoudnessEnhancer) {
            loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        }
    }

    private fun applyConfigToAttachedEffects(
        config: EqualizerConfig,
        caps: AudioHardwareCapabilities
    ): Float {
        val compositeTenBand = EqualizerDspMath.computeCompositeTenBandDb(
            config = config,
            minDb = caps.minBandDb,
            maxDb = caps.maxBandDb
        )
        val safeBassStrength = EqualizerDspMath.computeSafeBassBoostStrength(config)
        val safeVirtStrength = EqualizerDspMath.computeSafeVirtualizerStrength(config)
        val safeLoudnessMb = EqualizerDspMath.computeSafeLoudnessGainMb(config)
        val antiClipPreGainDb = EqualizerDspMath.computeAntiClippingPreGainDb(
            effectiveBandDb = compositeTenBand,
            bassBoostStrength = safeBassStrength
        )

        // 1. Apply 10-band DynamicsProcessing (EQ + Stereo/4-ch Balance & Fade + Anti-Clipping Limiter) on Android 9+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dp = dynamicsProcessing as? DynamicsProcessing
            if (dp != null) {
                applyToDynamicsProcessing(
                    dp = dp,
                    tenBandDb = compositeTenBand,
                    antiClipPreGainDb = antiClipPreGainDb,
                    balance = config.balance,
                    fader = config.fader,
                    supportsFader = caps.supportsFader,
                    enabled = config.masterEnabled
                )
            }
        }

        // 2. Fallback Legacy Equalizer
        legacyEqualizer?.let { eq ->
            runCatching {
                val bandCount = eq.numberOfBands.toInt()
                val deviceFreqs = (0 until bandCount).map { idx ->
                    (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
                }
                val range = eq.bandLevelRange
                val minDb = max((range?.getOrNull(0) ?: -1000) / 100f, EqualizerConfig.MIN_SAFE_BAND_DB)
                val maxDb = min((range?.getOrNull(1) ?: 1000) / 100f, EqualizerConfig.MAX_SAFE_BAND_DB)
                val resampled = EqualizerDspMath.resampleToDeviceBands(
                    tenBandDb = compositeTenBand,
                    deviceFrequenciesHz = deviceFreqs,
                    minDb = minDb,
                    maxDb = maxDb
                )
                for (i in 0 until bandCount) {
                    // Fold anti-clipping trim evenly across bands when hardware limiter is absent
                    val compensatedDb = (resampled[i] + antiClipPreGainDb * 0.5f).coerceIn(minDb, maxDb)
                    val mB = (compensatedDb * 100f).roundToInt().toShort()
                    eq.setBandLevel(i.toShort(), mB)
                }
                eq.enabled = config.masterEnabled
            }
        }

        // 3. Real BassBoost
        bassBoost?.let { bb ->
            runCatching {
                val active = config.masterEnabled && safeBassStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(safeBassStrength.toShort())
                }
                bb.enabled = active
            }
        }

        // 4. Real Virtualizer (Stereo Soundstage / Virtual Surround)
        virtualizer?.let { virt ->
            runCatching {
                val active = config.masterEnabled && config.concertModeEnabled && safeVirtStrength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(safeVirtStrength.toShort())
                }
                virt.setEnabled(active)
            }
        }

        // 5. Real PresetReverb (3D Concert acoustic spaces)
        presetReverb?.let { reverb ->
            runCatching {
                val active = config.masterEnabled && config.concertModeEnabled
                if (active) {
                    val presetCode = when (config.concertSpace) {
                        ConcertSpacePreset.CONCERT_HALL -> PresetReverb.PRESET_LARGEHALL
                        ConcertSpacePreset.STUDIO -> PresetReverb.PRESET_SMALLROOM
                        ConcertSpacePreset.CINEMA -> PresetReverb.PRESET_PLATE
                        ConcertSpacePreset.LIVE_STAGE -> PresetReverb.PRESET_LARGEROOM
                    }
                    reverb.preset = presetCode
                } else {
                    reverb.preset = PresetReverb.PRESET_NONE
                }
                reverb.enabled = active
            }
        }

        // 6. Real LoudnessEnhancer (hard capped at +6 dB)
        loudnessEnhancer?.let { le ->
            runCatching {
                val active = config.masterEnabled && config.loudnessEnabled && safeLoudnessMb > 0
                le.setTargetGain(safeLoudnessMb)
                le.enabled = active
            }
        }

        return antiClipPreGainDb
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessingSafely(
        sessionId: Int,
        channelCount: Int = 2
    ): DynamicsProcessing? {
        return try {
            val builder = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                channelCount.coerceIn(2, 4),
                true, 10, // Pre-EQ: 10 bands
                false, 0, // MBC disabled to keep latency & CPU low on Android 9 head units
                false, 0, // Post-EQ not needed
                true // Hardware Limiter enabled for clean anti-clipping
            )
            val dpConfig = builder.build()
            DynamicsProcessing(0, sessionId, dpConfig)
        } catch (t: Throwable) {
            Log.w(TAG, "DynamicsProcessing (${channelCount}ch) unavailable on session $sessionId: ${t.message}")
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyToDynamicsProcessing(
        dp: DynamicsProcessing,
        tenBandDb: List<Float>,
        antiClipPreGainDb: Float,
        balance: Float,
        fader: Float,
        supportsFader: Boolean,
        enabled: Boolean
    ) {
        runCatching {
            val cutoffFreqs = floatArrayOf(
                45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f
            )

            // Apply per-channel gain (anti-clipping pre-gain + L/R balance + Front/Rear fade on 4ch)
            val channelsToConfigure = if (supportsFader) 4 else 2
            if (channelsToConfigure >= 4) {
                val fourChAtten = EqualizerDspMath.computeFourChannelAttenuationDb(balance, fader)
                for (ch in 0 until 4) {
                    runCatching {
                        dp.setInputGainbyChannel(ch, antiClipPreGainDb + fourChAtten[ch])
                    }
                }
            } else {
                val (leftBalDb, rightBalDb) = EqualizerDspMath.computeStereoBalanceAttenuationDb(balance)
                dp.setInputGainbyChannel(0, antiClipPreGainDb + leftBalDb)
                dp.setInputGainbyChannel(1, antiClipPreGainDb + rightBalDb)
            }

            // Apply 10-band graphic EQ curve
            val eq = DynamicsProcessing.Eq(true, enabled, 10)
            for (i in 0 until 10) {
                val band = DynamicsProcessing.EqBand(
                    true,
                    cutoffFreqs[i],
                    tenBandDb.getOrElse(i) { 0f }
                )
                eq.setBand(i, band)
            }
            dp.setPreEqAllChannelsTo(eq)

            // Apply protective anti-clipping Limiter stage (-1.0 dB ceiling, 10:1 ratio)
            val limiter = DynamicsProcessing.Limiter(
                true,
                enabled,
                0,
                2.0f, // attack ms
                60.0f, // release ms
                10.0f, // ratio
                -1.0f, // threshold dB
                0.0f // postGain dB (never auto-boosts system volume)
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = enabled
        }.onFailure { t ->
            Log.w(TAG, "Failed applying DynamicsProcessing parameters: ${t.message}")
        }
    }

    private fun syncVisualizer(
        targetSessionId: Int,
        isPlaying: Boolean,
        caps: AudioHardwareCapabilities
    ) {
        if (!isEqualizerScreenOpen) {
            releaseVisualizer()
            _state.value = _state.value.copy(
                visualizerStatus = VisualizerStatus.INACTIVE,
                spectrumBars = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                spectrumPeaks = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f }
            )
            return
        }

        if (!caps.supportsVisualizer || visualizerUnsupportedOnSession) {
            releaseVisualizer()
            _state.value = _state.value.copy(
                visualizerStatus = VisualizerStatus.UNSUPPORTED_ON_DEVICE,
                spectrumBars = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                spectrumPeaks = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f }
            )
            return
        }

        if (!hasVisualizerPermission()) {
            releaseVisualizer()
            _state.value = _state.value.copy(
                visualizerStatus = VisualizerStatus.PERMISSION_REQUIRED,
                spectrumBars = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                spectrumPeaks = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f }
            )
            return
        }

        if (!isPlaying) {
            releaseVisualizer()
            smoothedBars = FloatArray(EqualizerUiState.SPECTRUM_BAR_COUNT)
            peakBars = FloatArray(EqualizerUiState.SPECTRUM_BAR_COUNT)
            _state.value = _state.value.copy(
                visualizerStatus = VisualizerStatus.WAITING_FOR_PLAYBACK,
                spectrumBars = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                spectrumPeaks = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f }
            )
            return
        }

        if (visualizer != null) {
            _state.value = _state.value.copy(visualizerStatus = VisualizerStatus.ACTIVE_LIVE)
            return
        }

        try {
            val vis = Visualizer(targetSessionId)
            val range = Visualizer.getCaptureSizeRange()
            val captureSize = range.first().coerceIn(128, range.last())
            vis.captureSize = captureSize
            val captureRate = min(Visualizer.getMaxCaptureRate(), 16_000) // ~16 Hz low CPU
            vis.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (fft != null && fft.size >= 4) {
                            processRealFftFrame(fft)
                        }
                    }
                },
                captureRate,
                false,
                true
            )
            vis.enabled = true
            visualizer = vis
            _state.value = _state.value.copy(visualizerStatus = VisualizerStatus.ACTIVE_LIVE)
        } catch (t: Throwable) {
            Log.w(TAG, "Hardware Visualizer unavailable on session $targetSessionId: ${t.message}")
            visualizerUnsupportedOnSession = true
            releaseVisualizer()
            _state.value = _state.value.copy(
                visualizerStatus = VisualizerStatus.UNSUPPORTED_ON_DEVICE,
                spectrumBars = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f },
                spectrumPeaks = List(EqualizerUiState.SPECTRUM_BAR_COUNT) { 0f }
            )
        }
    }

    private fun processRealFftFrame(fft: ByteArray) {
        val barCount = EqualizerUiState.SPECTRUM_BAR_COUNT
        val binCount = fft.size / 2
        if (binCount <= 2) return

        val nextBars = FloatArray(barCount)
        val nextPeaks = FloatArray(barCount)

        for (i in 0 until barCount) {
            // Logarithmic frequency spacing from bass (left) to treble (right)
            val startRatio = i.toFloat() / barCount.toFloat()
            val endRatio = (i + 1).toFloat() / barCount.toFloat()
            val startBin = (1 + ((binCount - 2) * startRatio * startRatio).toInt()).coerceIn(1, binCount - 1)
            val endBin = max(startBin + 1, (1 + ((binCount - 2) * endRatio * endRatio).toInt()).coerceIn(startBin + 1, binCount))

            var maxMag = 0f
            for (b in startBin until endBin) {
                val re = fft[b * 2].toFloat()
                val im = fft[b * 2 + 1].toFloat()
                val mag = hypot(re, im)
                if (mag > maxMag) maxMag = mag
            }
            // Convert magnitude to clean perceptual 0..1 level
            val normalized = if (maxMag <= 1f) {
                0f
            } else {
                (ln(1f + maxMag) / ln(128f)).coerceIn(0f, 1f)
            }
            val prev = smoothedBars[i]
            val smooth = if (normalized > prev) {
                prev * 0.35f + normalized * 0.65f
            } else {
                prev * 0.72f + normalized * 0.28f
            }
            nextBars[i] = smooth
            nextPeaks[i] = max(smooth, (peakBars[i] - 0.035f).coerceAtLeast(0f))
        }

        smoothedBars = nextBars
        peakBars = nextPeaks
        _state.value = _state.value.copy(
            visualizerStatus = VisualizerStatus.ACTIVE_LIVE,
            spectrumBars = nextBars.toList(),
            spectrumPeaks = nextPeaks.toList()
        )
    }

    private fun isPlaybackActive(): Boolean {
        val systemMusicActive = runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)
        return isNativeMusicPlaying || isMediaSessionPlaying || systemMusicActive
    }

    private fun probeEffectAvailable(block: () -> Boolean): Boolean {
        return try {
            block()
        } catch (_: Throwable) {
            false
        }
    }

    private fun registerAudioSessionReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(audioSessionReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(audioSessionReceiver, filter)
            }
            isReceiverRegistered = true
        }
    }

    private fun unregisterAudioSessionReceiver() {
        if (!isReceiverRegistered) return
        runCatching { context.unregisterReceiver(audioSessionReceiver) }
        isReceiverRegistered = false
    }

    private fun releaseVisualizer() {
        visualizer?.let { vis ->
            runCatching { vis.enabled = false }
            runCatching { vis.release() }
        }
        visualizer = null
    }

    @Synchronized
    fun releaseAllEffects() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (dynamicsProcessing as? DynamicsProcessing)?.let { dp ->
                runCatching { dp.enabled = false }
                runCatching { dp.release() }
            }
        }
        dynamicsProcessing = null

        legacyEqualizer?.let { eq ->
            runCatching { eq.enabled = false }
            runCatching { eq.release() }
        }
        legacyEqualizer = null

        bassBoost?.let { bb ->
            runCatching { bb.enabled = false }
            runCatching { bb.release() }
        }
        bassBoost = null

        virtualizer?.let { v ->
            runCatching { v.setEnabled(false) }
            runCatching { v.release() }
        }
        virtualizer = null

        presetReverb?.let { r ->
            runCatching { r.enabled = false }
            runCatching { r.release() }
        }
        presetReverb = null

        loudnessEnhancer?.let { le ->
            runCatching { le.enabled = false }
            runCatching { le.release() }
        }
        loudnessEnhancer = null

        attachedSessionId = -1
    }

    fun release() {
        unregisterAudioSessionReceiver()
        releaseVisualizer()
        releaseAllEffects()
    }

    companion object {
        private const val TAG = "AutoDeckAudioFX"
    }
}

/**
 * Runtime compatibility wrapper for Android's framework Virtualizer effect
 * (`android.media.audiofx.Virtualizer`), which is present on Android 9+ car head units
 * even though newer compileSdk stubs removed direct compile-time bindings.
 */
private class CompatVirtualizer private constructor(private val instance: Any) {

    val strengthSupported: Boolean
        get() = runCatching {
            instance.javaClass.getMethod("getStrengthSupported").invoke(instance) as? Boolean ?: false
        }.getOrDefault(false)

    fun setStrength(strength: Short) {
        runCatching {
            instance.javaClass.getMethod("setStrength", java.lang.Short.TYPE).invoke(instance, strength)
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching {
            instance.javaClass.getMethod("setEnabled", java.lang.Boolean.TYPE).invoke(instance, enabled)
        }
    }

    fun release() {
        runCatching {
            instance.javaClass.getMethod("release").invoke(instance)
        }
    }

    companion object {
        fun create(priority: Int, audioSession: Int): CompatVirtualizer? {
            return runCatching {
                val clazz = Class.forName("android.media.audiofx.Virtualizer")
                val ctor = clazz.getConstructor(Integer.TYPE, Integer.TYPE)
                val obj = ctor.newInstance(priority, audioSession)
                CompatVirtualizer(obj)
            }.getOrNull()
        }
    }
}
