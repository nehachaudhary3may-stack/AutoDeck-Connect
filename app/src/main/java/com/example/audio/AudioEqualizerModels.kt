package com.example.audio

import com.example.music.MusicSourceOrigin
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 13 curated automotive & audiophile sound presets.
 * Band curves are expressed in decibels (dB) across 10 ISO octave bands:
 * 31 Hz, 62 Hz, 125 Hz, 250 Hz, 500 Hz, 1 kHz, 2 kHz, 4 kHz, 8 kHz, 16 kHz.
 * All curves stay well within anti-clipping headroom [-8 dB, +8 dB].
 */
enum class SoundPreset(
    val key: String,
    val displayName: String,
    val tenBandDb: List<Float>,
    val suggestedBassIntensity: Int = 0,
    val suggestedConcertMode: Boolean = false
) {
    AUTODECK_ORIGINAL(
        key = "autodeck_original",
        displayName = "AutoDeck Original",
        tenBandDb = listOf(0.8f, 0.5f, 0.2f, 0f, 0f, 0.2f, 0.6f, 1.0f, 1.0f, 0.6f),
        suggestedBassIntensity = 15,
        suggestedConcertMode = false
    ),
    NORMAL(
        key = "normal",
        displayName = "Normal",
        tenBandDb = List(10) { 0f },
        suggestedBassIntensity = 0,
        suggestedConcertMode = false
    ),
    BALANCED(
        key = "balanced",
        displayName = "Balanced",
        tenBandDb = listOf(0.5f, 0.2f, 0f, 0f, 0.2f, 0.2f, 0f, 0.2f, 0.4f, 0.2f),
        suggestedBassIntensity = 12,
        suggestedConcertMode = false
    ),
    CONCERT_3D(
        key = "3d_concert",
        displayName = "3D Concert",
        tenBandDb = listOf(2.0f, 2.5f, 1.5f, 0.2f, -0.5f, 0.8f, 2.0f, 3.0f, 3.5f, 2.8f),
        suggestedBassIntensity = 35,
        suggestedConcertMode = true
    ),
    DEEP_BASS(
        key = "deep_bass",
        displayName = "Deep Bass",
        tenBandDb = listOf(5.5f, 4.8f, 3.0f, 0.8f, -0.8f, -0.5f, 0.5f, 1.2f, 1.5f, 1.0f),
        suggestedBassIntensity = 65,
        suggestedConcertMode = false
    ),
    POWERFUL_BASS(
        key = "powerful_bass",
        displayName = "Powerful Bass",
        tenBandDb = listOf(4.8f, 5.5f, 4.2f, 1.5f, -0.5f, 0f, 1.0f, 2.0f, 2.2f, 1.4f),
        suggestedBassIntensity = 75,
        suggestedConcertMode = false
    ),
    VOCAL_CLARITY(
        key = "vocal_clarity",
        displayName = "Vocal Clarity",
        tenBandDb = listOf(-1.5f, -1.0f, -0.5f, 0.8f, 2.2f, 3.5f, 3.8f, 2.5f, 1.0f, 0.4f),
        suggestedBassIntensity = 0,
        suggestedConcertMode = false
    ),
    ROCK(
        key = "rock",
        displayName = "Rock",
        tenBandDb = listOf(3.8f, 3.0f, 1.8f, -0.5f, -1.2f, 0.5f, 2.4f, 3.5f, 3.8f, 2.8f),
        suggestedBassIntensity = 40,
        suggestedConcertMode = false
    ),
    POP(
        key = "pop",
        displayName = "Pop",
        tenBandDb = listOf(1.5f, 2.5f, 2.0f, 0.5f, -0.6f, 0.4f, 1.8f, 2.8f, 2.5f, 1.5f),
        suggestedBassIntensity = 30,
        suggestedConcertMode = false
    ),
    CLASSICAL(
        key = "classical",
        displayName = "Classical",
        tenBandDb = listOf(2.2f, 1.6f, 0.8f, 0f, -0.4f, 0f, 0.8f, 1.8f, 2.8f, 3.4f),
        suggestedBassIntensity = 10,
        suggestedConcertMode = true
    ),
    JAZZ(
        key = "jazz",
        displayName = "Jazz",
        tenBandDb = listOf(2.4f, 1.8f, 1.0f, 1.2f, -0.6f, -0.4f, 1.0f, 2.2f, 2.6f, 2.0f),
        suggestedBassIntensity = 20,
        suggestedConcertMode = false
    ),
    ELECTRONIC(
        key = "electronic",
        displayName = "Electronic",
        tenBandDb = listOf(5.0f, 4.2f, 2.0f, -0.6f, -1.0f, 0.6f, 1.8f, 3.4f, 4.2f, 3.6f),
        suggestedBassIntensity = 60,
        suggestedConcertMode = false
    ),
    ACOUSTIC(
        key = "acoustic",
        displayName = "Acoustic",
        tenBandDb = listOf(1.4f, 1.2f, 0.8f, 1.0f, 1.4f, 1.6f, 2.0f, 2.4f, 2.2f, 1.4f),
        suggestedBassIntensity = 10,
        suggestedConcertMode = false
    ),
    CUSTOM(
        key = "custom",
        displayName = "Custom",
        tenBandDb = List(10) { 0f },
        suggestedBassIntensity = 0,
        suggestedConcertMode = false
    );

    val summary: String
        get() = when (this) {
            AUTODECK_ORIGINAL -> "Warm factory cabin tuning"
            NORMAL -> "Flat zero-dB reference response"
            BALANCED -> "Even everyday cabin balance"
            CONCERT_3D -> "Wide stage with airy treble"
            DEEP_BASS -> "Rich sub-bass focus for highways"
            POWERFUL_BASS -> "High-impact low-end punch"
            VOCAL_CLARITY -> "Clear mids for podcasts & voices"
            ROCK -> "Crisp guitars and strong kick"
            POP -> "Bright modern curve with tight bass"
            CLASSICAL -> "Smooth orchestral highs & space"
            JAZZ -> "Warm upright bass and brass detail"
            ELECTRONIC -> "Deep lows and sparkling top end"
            ACOUSTIC -> "Natural vocals and string warmth"
            CUSTOM -> "Manually tuned equalizer curve"
        }

    companion object {
        fun fromKey(key: String?): SoundPreset =
            entries.firstOrNull { it.key == key } ?: AUTODECK_ORIGINAL
    }
}

enum class ConcertSpacePreset(
    val key: String,
    val displayName: String,
    val subtitle: String,
    val defaultWidthPercent: Int,
    val defaultMusicClarity: Int,
    val defaultVocalClarity: Int,
    val defaultControlledBass: Int
) {
    CONCERT_HALL(
        key = "concert_hall",
        displayName = "Concert Hall",
        subtitle = "Spacious orchestral hall depth",
        defaultWidthPercent = 72,
        defaultMusicClarity = 45,
        defaultVocalClarity = 35,
        defaultControlledBass = 35
    ),
    STUDIO(
        key = "studio",
        displayName = "Studio",
        subtitle = "Tight reference clarity",
        defaultWidthPercent = 32,
        defaultMusicClarity = 60,
        defaultVocalClarity = 55,
        defaultControlledBass = 20
    ),
    CINEMA(
        key = "cinema",
        displayName = "Cinema",
        subtitle = "Wide theater stage & dialogue focus",
        defaultWidthPercent = 82,
        defaultMusicClarity = 40,
        defaultVocalClarity = 65,
        defaultControlledBass = 55
    ),
    LIVE_STAGE(
        key = "live_stage",
        displayName = "Live Stage",
        subtitle = "Energetic front-row presence",
        defaultWidthPercent = 64,
        defaultMusicClarity = 55,
        defaultVocalClarity = 48,
        defaultControlledBass = 45
    );

    companion object {
        fun fromKey(key: String?): ConcertSpacePreset =
            entries.firstOrNull { it.key == key } ?: CONCERT_HALL
    }
}

enum class BassModePreset(
    val key: String,
    val displayName: String,
    val subtitle: String,
    val defaultIntensity: Int,
    val defaultLowFreqFocus: Int
) {
    DEEP_BASS(
        key = "deep_bass",
        displayName = "Deep Bass",
        subtitle = "Rich sub-bass extension (31–62 Hz)",
        defaultIntensity = 65,
        defaultLowFreqFocus = 78
    ),
    PUNCHY_BASS(
        key = "punchy_bass",
        displayName = "Punchy Bass",
        subtitle = "Tight kick & mid-bass impact (62–125 Hz)",
        defaultIntensity = 55,
        defaultLowFreqFocus = 42
    ),
    BALANCED_BASS(
        key = "balanced_bass",
        displayName = "Balanced Bass",
        subtitle = "Warm controlled low-end support",
        defaultIntensity = 35,
        defaultLowFreqFocus = 55
    );

    companion object {
        fun fromKey(key: String?): BassModePreset =
            entries.firstOrNull { it.key == key } ?: BALANCED_BASS
    }
}

data class CustomEqualizerProfile(
    val id: String,
    val name: String,
    val bandLevelsDb: List<Float>,
    val bassToneDb: Float = 0f,
    val midToneDb: Float = 0f,
    val trebleToneDb: Float = 0f,
    val concertModeEnabled: Boolean = false,
    val concertSpace: ConcertSpacePreset = ConcertSpacePreset.CONCERT_HALL,
    val bassBoostEnabled: Boolean = false,
    val bassMode: BassModePreset = BassModePreset.BALANCED_BASS,
    val bassIntensityPercent: Int = 35,
    val balance: Float = 0f,
    val fader: Float = 0f,
    val loudnessEnabled: Boolean = false,
    val loudnessPercent: Int = 25,
    val soundstageWidthPercent: Int = concertSpace.defaultWidthPercent,
    val musicClarityPercent: Int = concertSpace.defaultMusicClarity,
    val vocalClarityPercent: Int = concertSpace.defaultVocalClarity,
    val controlledBassPercent: Int = concertSpace.defaultControlledBass,
    val lowFrequencyControlPercent: Int = bassMode.defaultLowFreqFocus
)

/**
 * Full persisted Equalizer & 3D Sound configuration stored locally offline.
 */
data class EqualizerConfig(
    val masterEnabled: Boolean = false,
    val selectedPreset: SoundPreset = SoundPreset.AUTODECK_ORIGINAL,
    val activeCustomProfileId: String = "",
    /** Always stored as 10 canonical ISO band values in dB [-10f, +10f]. */
    val bandLevelsDb: List<Float> = SoundPreset.AUTODECK_ORIGINAL.tenBandDb,
    /** Tone macro controls in dB [-6f, +6f]. */
    val bassToneDb: Float = 0f,
    val midToneDb: Float = 0f,
    val trebleToneDb: Float = 0f,
    /** Stereo L/R balance [-1.0f = full left, 0f = center, +1.0f = full right]. */
    val balance: Float = 0f,
    /** Front/Rear fader [-1.0f = full front, 0f = center, +1.0f = full rear] on >= 4-ch outputs. */
    val fader: Float = 0f,
    /** Loudness enhancement [0..100], mapped safely to max +600 mB (+6 dB). */
    val loudnessEnabled: Boolean = false,
    val loudnessPercent: Int = 25,
    /** 3D Concert Sound section. */
    val concertModeEnabled: Boolean = false,
    val concertSpace: ConcertSpacePreset = ConcertSpacePreset.CONCERT_HALL,
    val soundstageWidthPercent: Int = ConcertSpacePreset.CONCERT_HALL.defaultWidthPercent,
    val musicClarityPercent: Int = ConcertSpacePreset.CONCERT_HALL.defaultMusicClarity,
    val vocalClarityPercent: Int = ConcertSpacePreset.CONCERT_HALL.defaultVocalClarity,
    val controlledBassPercent: Int = ConcertSpacePreset.CONCERT_HALL.defaultControlledBass,
    /** Deep Bass Experience section. */
    val bassBoostEnabled: Boolean = false,
    val bassMode: BassModePreset = BassModePreset.BALANCED_BASS,
    val bassIntensityPercent: Int = BassModePreset.BALANCED_BASS.defaultIntensity,
    /** 0 = mid-bass punch focus (125 Hz), 100 = deep sub focus (31-62 Hz). */
    val lowFrequencyControlPercent: Int = BassModePreset.BALANCED_BASS.defaultLowFreqFocus
) {
    companion object {
        val CANONICAL_FREQUENCIES_HZ = listOf(
            31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
        )

        val CANONICAL_LABELS = listOf(
            "31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz"
        )

        const val MAX_SAFE_BAND_DB = 10f
        const val MIN_SAFE_BAND_DB = -10f
        const val MAX_SAFE_LOUDNESS_MB = 600 // +6.0 dB hard cap to avoid clipping/distortion
        const val MAX_SAFE_BASS_STRENGTH = 800 // 800/1000 cap for clean controlled bass

        fun defaultConfig(): EqualizerConfig = EqualizerConfig()
    }
}

enum class EqBackendKind {
    DYNAMICS_PROCESSING_10_BAND,
    LEGACY_EQUALIZER,
    UNAVAILABLE
}

data class AudioHardwareCapabilities(
    val probed: Boolean = false,
    val eqBackend: EqBackendKind = EqBackendKind.UNAVAILABLE,
    val supportedBandCount: Int = 0,
    val bandCenterFrequenciesHz: List<Int> = EqualizerConfig.CANONICAL_FREQUENCIES_HZ,
    val minBandDb: Float = EqualizerConfig.MIN_SAFE_BAND_DB,
    val maxBandDb: Float = EqualizerConfig.MAX_SAFE_BAND_DB,
    val supportsTenBandEq: Boolean = false,
    val supportsBalance: Boolean = false,
    val supportsBassBoost: Boolean = false,
    val supportsVirtualizer: Boolean = false,
    val supportsReverb: Boolean = false,
    val supportsLoudnessEnhancer: Boolean = false,
    val supportsVisualizer: Boolean = false,
    /** Honest disclosure: Android automotive head units typically process stereo (2-ch) DSP. */
    val isStereoProcessingOnly: Boolean = true,
    val outputChannelCount: Int = 2,
    val supportsFader: Boolean = false,
    val globalSessionPermitted: Boolean = false,
    val statusDetail: String = ""
) {
    val hasAnySupportedEffect: Boolean
        get() = eqBackend != EqBackendKind.UNAVAILABLE ||
            supportsBassBoost ||
            supportsVirtualizer ||
            supportsReverb ||
            supportsLoudnessEnhancer
}

enum class VisualizerStatus {
    INACTIVE,
    ACTIVE_LIVE,
    WAITING_FOR_PLAYBACK,
    PERMISSION_REQUIRED,
    UNSUPPORTED_ON_DEVICE
}

enum class AudioConflictReason(val label: String) {
    NONE(""),
    PHONE_CALL("Paused during active voice call"),
    ANDROID_AUTO("Bypassed to avoid conflict with Android Auto"),
    APPLE_CARPLAY("Bypassed to avoid conflict with Apple CarPlay"),
    RADIO_TUNER("Bypassed for hardware Radio tuner audio"),
    SESSION_NOT_PERMITTED("Device restricts global audio-effect attachment")
}

enum class AudioPlaybackSource(
    val key: String,
    val displayName: String,
    val shortLabel: String
) {
    USB_AUDIO("usb_audio", "USB Audio", "USB"),
    LOCAL_MUSIC("local_music", "Local Music", "Local"),
    BLUETOOTH_A2DP("bluetooth_a2dp", "Bluetooth Audio", "Bluetooth"),
    ANDROID_AUTO("android_auto", "Android Auto", "Android Auto"),
    APPLE_CARPLAY("apple_carplay", "Apple CarPlay", "CarPlay"),
    SYSTEM_GLOBAL("system_global", "System Mix", "System Mix");

    companion object {
        val ALL_USER_SOURCES: List<AudioPlaybackSource> = listOf(
            USB_AUDIO,
            LOCAL_MUSIC,
            BLUETOOTH_A2DP,
            ANDROID_AUTO,
            APPLE_CARPLAY
        )
    }
}

enum class SourceRoutingSupport(val badgeLabel: String) {
    DIRECT_SESSION_DSP("Full Session DSP"),
    MIX_OR_SESSION_DSP("Session / Mix DSP"),
    PROJECTION_BYPASSED("Projection Bypassed"),
    HARDWARE_UNAVAILABLE("Driver Restricted")
}

data class AudioSourceRoutingEntry(
    val source: AudioPlaybackSource,
    val isActive: Boolean,
    val support: SourceRoutingSupport,
    val detail: String
)

object PlaybackSourceClassifier {

    private val BLUETOOTH_PACKAGE_TOKENS = listOf(
        "android.bluetooth",
        "btmusic",
        "bt.a2dp",
        "a2dp",
        "bluetoothaudio"
    )

    fun classifySources(
        activePackage: String,
        selfPackage: String,
        isNativeMusicPlaying: Boolean,
        nativeMusicOrigin: MusicSourceOrigin?,
        isBluetoothAudioConnected: Boolean,
        capabilities: AudioHardwareCapabilities,
        conflictReason: AudioConflictReason,
        hasExternalSession: Boolean
    ): Pair<AudioPlaybackSource, List<AudioSourceRoutingEntry>> {
        val pkgLower = activePackage.lowercase()
        val isNativePkg = activePackage.isBlank() || activePackage == selfPackage

        val activeSource = when {
            conflictReason == AudioConflictReason.ANDROID_AUTO -> AudioPlaybackSource.ANDROID_AUTO
            conflictReason == AudioConflictReason.APPLE_CARPLAY -> AudioPlaybackSource.APPLE_CARPLAY
            isNativeMusicPlaying -> when (nativeMusicOrigin) {
                MusicSourceOrigin.INTERNAL_STORAGE, MusicSourceOrigin.SINGLE_FILE -> AudioPlaybackSource.LOCAL_MUSIC
                MusicSourceOrigin.USB_DRIVE, MusicSourceOrigin.DEMO_TEST, null -> AudioPlaybackSource.USB_AUDIO
            }
            BLUETOOTH_PACKAGE_TOKENS.any { pkgLower.contains(it) } ||
                (isBluetoothAudioConnected && isNativePkg) -> AudioPlaybackSource.BLUETOOTH_A2DP
            hasExternalSession && isBluetoothAudioConnected -> AudioPlaybackSource.BLUETOOTH_A2DP
            nativeMusicOrigin == MusicSourceOrigin.INTERNAL_STORAGE ||
                nativeMusicOrigin == MusicSourceOrigin.SINGLE_FILE -> AudioPlaybackSource.LOCAL_MUSIC
            nativeMusicOrigin == MusicSourceOrigin.USB_DRIVE -> AudioPlaybackSource.USB_AUDIO
            else -> AudioPlaybackSource.SYSTEM_GLOBAL
        }

        val hasAnyDsp = capabilities.hasAnySupportedEffect
        val globalOrSessionOk = capabilities.globalSessionPermitted

        val entries = listOf(
            AudioSourceRoutingEntry(
                source = AudioPlaybackSource.USB_AUDIO,
                isActive = activeSource == AudioPlaybackSource.USB_AUDIO,
                support = if (hasAnyDsp) SourceRoutingSupport.DIRECT_SESSION_DSP else SourceRoutingSupport.HARDWARE_UNAVAILABLE,
                detail = if (hasAnyDsp) {
                    "Attaches directly to AutoDeck's USB audio player session for full 10-band EQ, Bass, Treble, Balance & Spatial DSP."
                } else {
                    "This head unit driver does not expose Android AudioEffect processing."
                }
            ),
            AudioSourceRoutingEntry(
                source = AudioPlaybackSource.LOCAL_MUSIC,
                isActive = activeSource == AudioPlaybackSource.LOCAL_MUSIC,
                support = if (hasAnyDsp) SourceRoutingSupport.DIRECT_SESSION_DSP else SourceRoutingSupport.HARDWARE_UNAVAILABLE,
                detail = if (hasAnyDsp) {
                    "Attaches directly to AutoDeck's on-device music session with full Graphic EQ, Bass, Treble & Spatial Audio."
                } else {
                    "Local playback runs without Android AudioFX due to head-unit driver restrictions."
                }
            ),
            AudioSourceRoutingEntry(
                source = AudioPlaybackSource.BLUETOOTH_A2DP,
                isActive = activeSource == AudioPlaybackSource.BLUETOOTH_A2DP,
                support = if (hasAnyDsp && globalOrSessionOk) {
                    SourceRoutingSupport.MIX_OR_SESSION_DSP
                } else {
                    SourceRoutingSupport.HARDWARE_UNAVAILABLE
                },
                detail = if (hasAnyDsp && globalOrSessionOk) {
                    if (isBluetoothAudioConnected) {
                        "Bluetooth A2DP connected; DSP attaches when player audio routes through the Android audio mix."
                    } else {
                        "Ready for Bluetooth A2DP streams routed through Android AudioFX sessions."
                    }
                } else {
                    "Head unit routes Bluetooth A2DP through external MCU hardware outside Android AudioFX."
                }
            ),
            AudioSourceRoutingEntry(
                source = AudioPlaybackSource.ANDROID_AUTO,
                isActive = activeSource == AudioPlaybackSource.ANDROID_AUTO,
                support = SourceRoutingSupport.PROJECTION_BYPASSED,
                detail = "Android Auto manages its own protected media & navigation audio pipeline; AutoDeck DSP steps aside to prevent distortion or call interference."
            ),
            AudioSourceRoutingEntry(
                source = AudioPlaybackSource.APPLE_CARPLAY,
                isActive = activeSource == AudioPlaybackSource.APPLE_CARPLAY,
                support = if (hasAnyDsp && globalOrSessionOk && activeSource != AudioPlaybackSource.APPLE_CARPLAY) {
                    SourceRoutingSupport.MIX_OR_SESSION_DSP
                } else {
                    SourceRoutingSupport.PROJECTION_BYPASSED
                },
                detail = "Where bridge routing permits standard Android audio sessions, Sound Studio attaches safely; during active CarPlay projection streams DSP automatically bypasses to avoid conflicts."
            )
        )
        return activeSource to entries
    }
}

data class EqualizerUiState(
    val config: EqualizerConfig = EqualizerConfig.defaultConfig(),
    val customProfiles: List<CustomEqualizerProfile> = emptyList(),
    val capabilities: AudioHardwareCapabilities = AudioHardwareCapabilities(),
    val isEngineAttached: Boolean = false,
    val attachedSessionId: Int = -1,
    val activeSourcePackage: String = "",
    val conflictReason: AudioConflictReason = AudioConflictReason.NONE,
    val antiClippingReductionDb: Float = 0f,
    val visualizerStatus: VisualizerStatus = VisualizerStatus.INACTIVE,
    val spectrumBars: List<Float> = List(SPECTRUM_BAR_COUNT) { 0f },
    val spectrumPeaks: List<Float> = List(SPECTRUM_BAR_COUNT) { 0f },
    val isAudioPlaying: Boolean = false,
    val activePlaybackSource: AudioPlaybackSource = AudioPlaybackSource.SYSTEM_GLOBAL,
    val sourceRoutingEntries: List<AudioSourceRoutingEntry> = emptyList()
) {
    val activeCustomProfile: CustomEqualizerProfile?
        get() = config.activeCustomProfileId.takeIf { it.isNotBlank() }?.let { id ->
            customProfiles.firstOrNull { it.id == id }
        }

    val isCustomProfileActive: Boolean
        get() = config.selectedPreset == SoundPreset.CUSTOM && activeCustomProfile != null

    val activeProfileDisplayName: String
        get() = activeCustomProfile?.name ?: config.selectedPreset.displayName

    companion object {
        const val SPECTRUM_BAR_COUNT = 24
    }
}

/**
 * Pure, deterministic DSP math for combining graphic bands, tone macros,
 * 3D Concert clarity contouring, Deep Bass low-frequency shaping, and automatic
 * anti-clipping headroom calculation. Tested directly in JVM unit tests.
 */
object EqualizerDspMath {

    /**
     * Computes the final 10-band composite EQ curve (in dB) after layering:
     * 1. Base 10-band graphic sliders
     * 2. Bass / Midrange / Treble tone shelves
     * 3. 3D Concert clarity & controlled bass contours (when concertModeEnabled)
     * 4. Deep Bass low-frequency contour (when bassBoostEnabled)
     * Clamped strictly to [minDb, maxDb] to prevent distortion.
     */
    fun computeCompositeTenBandDb(
        config: EqualizerConfig,
        minDb: Float = EqualizerConfig.MIN_SAFE_BAND_DB,
        maxDb: Float = EqualizerConfig.MAX_SAFE_BAND_DB
    ): List<Float> {
        val base = normalizeTenBands(config.bandLevelsDb)
        val bassWeights = floatArrayOf(1.0f, 0.85f, 0.50f, 0.15f, 0f, 0f, 0f, 0f, 0f, 0f)
        val midWeights = floatArrayOf(0f, 0f, 0.15f, 0.65f, 1.0f, 1.0f, 0.65f, 0.15f, 0f, 0f)
        val trebleWeights = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0.20f, 0.65f, 0.95f, 1.0f)

        val vocalWeights = floatArrayOf(0f, 0f, -0.10f, 0.15f, 0.45f, 0.85f, 1.0f, 0.55f, 0.10f, 0f)
        val musicClarityWeights = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0.10f, 0.35f, 0.75f, 1.0f, 0.80f)
        val concertBassWeights = floatArrayOf(0.85f, 1.0f, 0.55f, 0.10f, 0f, 0f, 0f, 0f, 0f, 0f)

        // Low-frequency focus shifts energy cleanly between sub (31-62Hz) and punch (62-125Hz)
        val subFocus = (config.lowFrequencyControlPercent.coerceIn(0, 100) / 100f)
        val bassCurveGain = if (config.bassBoostEnabled) {
            val intensity = config.bassIntensityPercent.coerceIn(0, 100) / 100f
            when (config.bassMode) {
                BassModePreset.DEEP_BASS -> 3.6f * intensity
                BassModePreset.PUNCHY_BASS -> 3.2f * intensity
                BassModePreset.BALANCED_BASS -> 2.2f * intensity
            }
        } else {
            0f
        }

        val lowWeights = when (config.bassMode) {
            BassModePreset.DEEP_BASS -> floatArrayOf(
                0.70f + 0.30f * subFocus,
                0.85f,
                0.35f + 0.25f * (1f - subFocus),
                0.05f, 0f, 0f, 0f, 0f, 0f, 0f
            )
            BassModePreset.PUNCHY_BASS -> floatArrayOf(
                0.40f + 0.30f * subFocus,
                0.95f,
                0.85f - 0.25f * subFocus,
                0.20f, 0f, 0f, 0f, 0f, 0f, 0f
            )
            BassModePreset.BALANCED_BASS -> floatArrayOf(
                0.55f + 0.25f * subFocus,
                0.75f,
                0.55f - 0.15f * subFocus,
                0.10f, 0f, 0f, 0f, 0f, 0f, 0f
            )
        }

        val clampedMin = max(minDb, EqualizerConfig.MIN_SAFE_BAND_DB)
        val clampedMax = minOf(maxDb, EqualizerConfig.MAX_SAFE_BAND_DB)

        return List(10) { idx ->
            var gain = base[idx]
            gain += config.bassToneDb.coerceIn(-6f, 6f) * bassWeights[idx]
            gain += config.midToneDb.coerceIn(-6f, 6f) * midWeights[idx]
            gain += config.trebleToneDb.coerceIn(-6f, 6f) * trebleWeights[idx]

            if (config.concertModeEnabled) {
                val musicBoost = (config.musicClarityPercent.coerceIn(0, 100) / 100f) * 3.0f
                val vocalBoost = (config.vocalClarityPercent.coerceIn(0, 100) / 100f) * 3.2f
                val ctrlBass = (config.controlledBassPercent.coerceIn(0, 100) / 100f) * 2.4f
                gain += musicBoost * musicClarityWeights[idx]
                gain += vocalBoost * vocalWeights[idx]
                gain += ctrlBass * concertBassWeights[idx]
            }

            if (config.bassBoostEnabled) {
                gain += bassCurveGain * lowWeights[idx]
            }

            gain.coerceIn(clampedMin, clampedMax)
        }
    }

    /**
     * Maps the 10 canonical bands onto an arbitrary N-band legacy Android Equalizer
     * by matching each hardware band's center frequency in log-frequency space.
     */
    fun resampleToDeviceBands(
        tenBandDb: List<Float>,
        deviceFrequenciesHz: List<Int>,
        minDb: Float,
        maxDb: Float
    ): List<Float> {
        if (deviceFrequenciesHz.isEmpty()) return emptyList()
        val canonical = normalizeTenBands(tenBandDb)
        val canonicalFreqs = EqualizerConfig.CANONICAL_FREQUENCIES_HZ
        if (deviceFrequenciesHz.size == canonical.size) {
            return canonical.map { it.coerceIn(minDb, maxDb) }
        }
        return deviceFrequenciesHz.map { targetHz ->
            val hz = targetHz.coerceAtLeast(20)
            var lowerIdx = 0
            var upperIdx = canonicalFreqs.lastIndex
            for (i in canonicalFreqs.indices) {
                if (canonicalFreqs[i] <= hz) lowerIdx = i
                if (canonicalFreqs[i] >= hz) {
                    upperIdx = i
                    break
                }
            }
            val interpolated = if (lowerIdx == upperIdx) {
                canonical[lowerIdx]
            } else {
                val fLow = canonicalFreqs[lowerIdx].toFloat()
                val fHigh = canonicalFreqs[upperIdx].toFloat()
                val t = ((hz - fLow) / (fHigh - fLow)).coerceIn(0f, 1f)
                canonical[lowerIdx] + (canonical[upperIdx] - canonical[lowerIdx]) * t
            }
            interpolated.coerceIn(minDb, maxDb)
        }
    }

    /**
     * Computes safe negative pre-gain compensation (in dB, <= 0f) so stacked EQ/Bass boosts
     * never push digital output into clipping/distortion.
     */
    fun computeAntiClippingPreGainDb(
        effectiveBandDb: List<Float>,
        bassBoostStrength: Int
    ): Float {
        val peakBoost = effectiveBandDb.maxOrNull()?.coerceAtLeast(0f) ?: 0f
        val bassHeadroom = (bassBoostStrength.coerceIn(0, EqualizerConfig.MAX_SAFE_BASS_STRENGTH) / 1000f) * 2.5f
        val totalBoost = peakBoost + bassHeadroom
        if (totalBoost <= 1.5f) return 0f
        // Apply gentle 0.55x headroom trim capped at -6.0 dB so audio stays clean without sounding quiet
        return -((totalBoost - 1.5f) * 0.55f).coerceIn(0f, 6.0f)
    }

    /**
     * Computes left & right channel attenuation (in dB, <= 0f) for stereo balance.
     * Attenuates the opposite channel rather than boosting, guaranteeing zero clipping.
     */
    fun computeStereoBalanceAttenuationDb(balance: Float): Pair<Float, Float> {
        val clamped = balance.coerceIn(-1f, 1f)
        if (abs(clamped) < 0.02f) return 0f to 0f
        val maxAttenDb = 12f
        return if (clamped < 0f) {
            // Pan left: attenuate right channel
            0f to -(abs(clamped) * maxAttenDb)
        } else {
            // Pan right: attenuate left channel
            -(clamped * maxAttenDb) to 0f
        }
    }

    /**
     * Computes Front-Left, Front-Right, Rear-Left, Rear-Right attenuation (in dB, <= 0f)
     * for 4-channel automotive speaker stage outputs (Balance + Fade).
     */
    fun computeFourChannelAttenuationDb(balance: Float, fader: Float): List<Float> {
        val (leftDb, rightDb) = computeStereoBalanceAttenuationDb(balance)
        val clampedFader = fader.coerceIn(-1f, 1f)
        val maxAttenDb = 12f
        val frontDb = if (clampedFader > 0.02f) -(clampedFader * maxAttenDb) else 0f
        val rearDb = if (clampedFader < -0.02f) -(abs(clampedFader) * maxAttenDb) else 0f
        return listOf(
            leftDb + frontDb,
            rightDb + frontDb,
            leftDb + rearDb,
            rightDb + rearDb
        )
    }

    /**
     * Safe BassBoost strength [0..800] (never pushes 1000 to avoid speaker clipping on car head units).
     */
    fun computeSafeBassBoostStrength(config: EqualizerConfig): Int {
        if (!config.masterEnabled) return 0
        var percent = 0
        if (config.bassBoostEnabled) {
            percent = max(percent, config.bassIntensityPercent.coerceIn(0, 100))
        }
        if (config.concertModeEnabled) {
            percent = max(percent, (config.controlledBassPercent.coerceIn(0, 100) * 0.65f).roundToInt())
        }
        return ((percent / 100f) * EqualizerConfig.MAX_SAFE_BASS_STRENGTH)
            .roundToInt()
            .coerceIn(0, EqualizerConfig.MAX_SAFE_BASS_STRENGTH)
    }

    /**
     * Safe Virtualizer strength [0..900] when 3D Concert mode is active.
     */
    fun computeSafeVirtualizerStrength(config: EqualizerConfig): Int {
        if (!config.masterEnabled || !config.concertModeEnabled) return 0
        val width = config.soundstageWidthPercent.coerceIn(0, 100)
        return ((width / 100f) * 900f).roundToInt().coerceIn(0, 900)
    }

    /**
     * Safe LoudnessEnhancer target gain in millibels [0..600 mB] (+6 dB max).
     */
    fun computeSafeLoudnessGainMb(config: EqualizerConfig): Int {
        if (!config.masterEnabled || !config.loudnessEnabled) return 0
        val pct = config.loudnessPercent.coerceIn(0, 100)
        return ((pct / 100f) * EqualizerConfig.MAX_SAFE_LOUDNESS_MB)
            .roundToInt()
            .coerceIn(0, EqualizerConfig.MAX_SAFE_LOUDNESS_MB)
    }

    fun normalizeTenBands(bands: List<Float>): List<Float> = List(10) { idx ->
        bands.getOrElse(idx) { 0f }
            .coerceIn(EqualizerConfig.MIN_SAFE_BAND_DB, EqualizerConfig.MAX_SAFE_BAND_DB)
    }

    fun formatFrequencyLabel(hz: Int): String = when {
        hz >= 1000 && hz % 1000 == 0 -> "${hz / 1000}kHz"
        hz >= 1000 -> String.format("%.1fkHz", hz / 1000f)
        else -> "${hz}Hz"
    }
}

/**
 * Compact offline serialization for persisting EqualizerConfig and CustomEqualizerProfiles
 * inside DataStore without needing extra dependencies.
 */
object EqualizerStorageCodec {

    fun encodeBands(bands: List<Float>): String =
        EqualizerDspMath.normalizeTenBands(bands).joinToString(",") {
            String.format(java.util.Locale.US, "%.1f", it)
        }

    fun decodeBands(raw: String?, fallback: List<Float> = SoundPreset.AUTODECK_ORIGINAL.tenBandDb): List<Float> {
        if (raw.isNullOrBlank()) return EqualizerDspMath.normalizeTenBands(fallback)
        val parsed = raw.split(",").mapNotNull { it.trim().toFloatOrNull() }
        if (parsed.size != 10) return EqualizerDspMath.normalizeTenBands(fallback)
        return EqualizerDspMath.normalizeTenBands(parsed)
    }

    fun encodeCustomProfiles(profiles: List<CustomEqualizerProfile>): String {
        return profiles.take(12).joinToString("\n") { p ->
            val safeName = p.name.replace("|", " ").replace("\n", " ").trim().take(28)
            listOf(
                p.id.replace("|", ""),
                safeName,
                encodeBands(p.bandLevelsDb),
                String.format(java.util.Locale.US, "%.1f", p.bassToneDb),
                String.format(java.util.Locale.US, "%.1f", p.midToneDb),
                String.format(java.util.Locale.US, "%.1f", p.trebleToneDb),
                if (p.concertModeEnabled) "1" else "0",
                p.concertSpace.key,
                if (p.bassBoostEnabled) "1" else "0",
                p.bassMode.key,
                p.bassIntensityPercent.coerceIn(0, 100).toString(),
                String.format(java.util.Locale.US, "%.2f", p.balance.coerceIn(-1f, 1f)),
                String.format(java.util.Locale.US, "%.2f", p.fader.coerceIn(-1f, 1f)),
                if (p.loudnessEnabled) "1" else "0",
                p.loudnessPercent.coerceIn(0, 100).toString(),
                p.soundstageWidthPercent.coerceIn(0, 100).toString(),
                p.musicClarityPercent.coerceIn(0, 100).toString(),
                p.vocalClarityPercent.coerceIn(0, 100).toString(),
                p.controlledBassPercent.coerceIn(0, 100).toString(),
                p.lowFrequencyControlPercent.coerceIn(0, 100).toString()
            ).joinToString("|")
        }
    }

    fun decodeCustomProfiles(raw: String?): List<CustomEqualizerProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 3) return@mapNotNull null
                val id = parts[0].trim()
                val name = parts[1].trim()
                if (id.isEmpty() || name.isEmpty()) return@mapNotNull null
                val concertSpace = ConcertSpacePreset.fromKey(parts.getOrNull(7))
                val bassMode = BassModePreset.fromKey(parts.getOrNull(9))
                CustomEqualizerProfile(
                    id = id,
                    name = name,
                    bandLevelsDb = decodeBands(parts[2]),
                    bassToneDb = parts.getOrNull(3)?.toFloatOrNull()?.coerceIn(-6f, 6f) ?: 0f,
                    midToneDb = parts.getOrNull(4)?.toFloatOrNull()?.coerceIn(-6f, 6f) ?: 0f,
                    trebleToneDb = parts.getOrNull(5)?.toFloatOrNull()?.coerceIn(-6f, 6f) ?: 0f,
                    concertModeEnabled = parts.getOrNull(6) == "1",
                    concertSpace = concertSpace,
                    bassBoostEnabled = parts.getOrNull(8) == "1",
                    bassMode = bassMode,
                    bassIntensityPercent = parts.getOrNull(10)?.toIntOrNull()?.coerceIn(0, 100) ?: 35,
                    balance = parts.getOrNull(11)?.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f,
                    fader = parts.getOrNull(12)?.toFloatOrNull()?.coerceIn(-1f, 1f) ?: 0f,
                    loudnessEnabled = parts.getOrNull(13) == "1",
                    loudnessPercent = parts.getOrNull(14)?.toIntOrNull()?.coerceIn(0, 100) ?: 25,
                    soundstageWidthPercent = parts.getOrNull(15)?.toIntOrNull()?.coerceIn(0, 100)
                        ?: concertSpace.defaultWidthPercent,
                    musicClarityPercent = parts.getOrNull(16)?.toIntOrNull()?.coerceIn(0, 100)
                        ?: concertSpace.defaultMusicClarity,
                    vocalClarityPercent = parts.getOrNull(17)?.toIntOrNull()?.coerceIn(0, 100)
                        ?: concertSpace.defaultVocalClarity,
                    controlledBassPercent = parts.getOrNull(18)?.toIntOrNull()?.coerceIn(0, 100)
                        ?: concertSpace.defaultControlledBass,
                    lowFrequencyControlPercent = parts.getOrNull(19)?.toIntOrNull()?.coerceIn(0, 100)
                        ?: bassMode.defaultLowFreqFocus
                )
            }
            .toList()
    }
}
