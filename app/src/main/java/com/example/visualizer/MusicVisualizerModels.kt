package com.example.visualizer

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AutoDeckPalette
import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

enum class VisualizerStyle(
    val key: String,
    val displayName: String,
    val shortName: String,
    val description: String
) {
    SPECTRUM_BARS(
        key = "spectrum_bars",
        displayName = "Spectrum Bars",
        shortName = "Bars",
        description = "Precision multi-band equalizer bars with peak hold caps"
    ),
    WAVEFORM(
        key = "waveform",
        displayName = "Waveform",
        shortName = "Wave",
        description = "Smooth dual-layer audio waveform ribbon"
    ),
    CIRCULAR_SPECTRUM(
        key = "circular_spectrum",
        displayName = "Circular Spectrum",
        shortName = "Circular",
        description = "Radial acoustic ring inspired by luxury gauge clusters"
    ),
    PARTICLES(
        key = "particles",
        displayName = "Particles",
        shortName = "Particles",
        description = "Lightweight ambient field driven by real frequency energy"
    ),
    MINIMAL(
        key = "minimal",
        displayName = "Minimal Visualization",
        shortName = "Minimal",
        description = "Clean low-distraction hairline meter for night driving"
    );

    companion object {
        fun fromKey(key: String?): VisualizerStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SPECTRUM_BARS
    }
}

enum class VisualizerSensitivity(
    val key: String,
    val displayName: String,
    val gainMultiplier: Float,
    val attackFactor: Float,
    val releaseFactor: Float
) {
    LOW(
        key = "low",
        displayName = "Low",
        gainMultiplier = 0.68f,
        attackFactor = 0.45f,
        releaseFactor = 0.80f
    ),
    MEDIUM(
        key = "medium",
        displayName = "Balanced",
        gainMultiplier = 1.0f,
        attackFactor = 0.65f,
        releaseFactor = 0.72f
    ),
    HIGH(
        key = "high",
        displayName = "High",
        gainMultiplier = 1.42f,
        attackFactor = 0.82f,
        releaseFactor = 0.62f
    );

    companion object {
        fun fromKey(key: String?): VisualizerSensitivity =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class VisualizerColorPreset(
    val key: String,
    val displayName: String,
    val primaryHex: Long?,
    val secondaryHex: Long?,
    val peakHex: Long?
) {
    THEME_SYNC("theme_sync", "AutoDeck Theme", null, null, null),
    AURORA_CYAN("aurora_cyan", "Aurora Cyan", 0xFF38BDF8, 0xFF818CF8, 0xFFE0F2FE),
    SUNSET_AMBER("sunset_amber", "Sunset Amber", 0xFFF59E0B, 0xFFFB7185, 0xFFFEF3C7),
    CRIMSON_SPORT("crimson_sport", "Crimson Sport", 0xFFEF4444, 0xFFF97316, 0xFFFEE2E2),
    EMERALD_PULSE("emerald_pulse", "Emerald Pulse", 0xFF10B981, 0xFF06B6D4, 0xFFD1FAE5),
    PLATINUM_MONO("platinum_mono", "Platinum Mono", 0xFFE2E8F0, 0xFF94A3B8, 0xFFFFFFFF);

    companion object {
        fun fromKey(key: String?): VisualizerColorPreset =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: THEME_SYNC
    }
}

data class VisualizerResolvedColors(
    val primary: Color,
    val secondary: Color,
    val peak: Color,
    val glow: Color
)

enum class VisualizerSourceKind(val label: String) {
    USB("USB Audio"),
    LOCAL("Local Storage"),
    BLUETOOTH("Bluetooth Audio"),
    SYSTEM_OUTPUT("System Audio"),
    NONE("No Active Source")
}

enum class VisualizerCaptureState {
    DISABLED,
    PERMISSION_REQUIRED,
    WAITING_FOR_PLAYBACK,
    UNAVAILABLE,
    LIVE
}

data class MusicVisualizerConfig(
    val style: VisualizerStyle = VisualizerStyle.SPECTRUM_BARS,
    val sensitivity: VisualizerSensitivity = VisualizerSensitivity.MEDIUM,
    val colorPreset: VisualizerColorPreset = VisualizerColorPreset.THEME_SYNC,
    val effectsEnabled: Boolean = true,
    val showTrackOverlay: Boolean = true
)

data class MusicVisualizerFrame(
    val bins: List<Float> = emptyBins,
    val peaks: List<Float> = emptyBins,
    val waveform: List<Float> = emptyWaveform,
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val trebleEnergy: Float = 0f,
    val overallEnergy: Float = 0f,
    val hasLiveSignal: Boolean = false,
    val timestampMs: Long = 0L
) {
    companion object {
        const val BIN_COUNT = 32
        const val WAVEFORM_SAMPLE_COUNT = 64
        val emptyBins: List<Float> = List(BIN_COUNT) { 0f }
        val emptyWaveform: List<Float> = List(WAVEFORM_SAMPLE_COUNT) { 0f }
        val ZERO = MusicVisualizerFrame()
    }
}

data class MusicVisualizerUiState(
    val config: MusicVisualizerConfig = MusicVisualizerConfig(),
    val captureState: VisualizerCaptureState = VisualizerCaptureState.WAITING_FOR_PLAYBACK,
    val activeSource: VisualizerSourceKind = VisualizerSourceKind.NONE,
    val attachedSessionId: Int = -1,
    val statusDetail: String = "",
    val frame: MusicVisualizerFrame = MusicVisualizerFrame.ZERO
)

object MusicVisualizerCodec {
    private const val KEY_STYLE = "style"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_COLOR_PRESET = "colorPreset"
    private const val KEY_EFFECTS_ENABLED = "effectsEnabled"
    private const val KEY_SHOW_TRACK_OVERLAY = "showTrackOverlay"

    fun encode(config: MusicVisualizerConfig): String = JSONObject().apply {
        put(KEY_STYLE, config.style.key)
        put(KEY_SENSITIVITY, config.sensitivity.key)
        put(KEY_COLOR_PRESET, config.colorPreset.key)
        put(KEY_EFFECTS_ENABLED, config.effectsEnabled)
        put(KEY_SHOW_TRACK_OVERLAY, config.showTrackOverlay)
    }.toString()

    fun decode(rawJson: String?): MusicVisualizerConfig {
        if (rawJson.isNullOrBlank()) return MusicVisualizerConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            MusicVisualizerConfig(
                style = VisualizerStyle.fromKey(obj.optString(KEY_STYLE, VisualizerStyle.SPECTRUM_BARS.key)),
                sensitivity = VisualizerSensitivity.fromKey(obj.optString(KEY_SENSITIVITY, VisualizerSensitivity.MEDIUM.key)),
                colorPreset = VisualizerColorPreset.fromKey(obj.optString(KEY_COLOR_PRESET, VisualizerColorPreset.THEME_SYNC.key)),
                effectsEnabled = obj.optBoolean(KEY_EFFECTS_ENABLED, true),
                showTrackOverlay = obj.optBoolean(KEY_SHOW_TRACK_OVERLAY, true)
            )
        }.getOrElse { MusicVisualizerConfig() }
    }
}

object MusicVisualizerMath {
    fun resolveColors(
        preset: VisualizerColorPreset,
        palette: AutoDeckPalette
    ): VisualizerResolvedColors {
        if (preset == VisualizerColorPreset.THEME_SYNC ||
            preset.primaryHex == null ||
            preset.secondaryHex == null ||
            preset.peakHex == null
        ) {
            return VisualizerResolvedColors(
                primary = palette.accent,
                secondary = palette.statusGreen,
                peak = palette.textPrimary,
                glow = palette.accent.copy(alpha = 0.42f)
            )
        }
        val primary = Color(preset.primaryHex)
        val secondary = Color(preset.secondaryHex)
        val peak = Color(preset.peakHex)
        return VisualizerResolvedColors(
            primary = primary,
            secondary = secondary,
            peak = peak,
            glow = primary.copy(alpha = 0.40f)
        )
    }

    /**
     * Converts raw Android Visualizer FFT bytes into smoothed perceptual 0..1 frequency bins.
     * Strictly returns zeroed energy and [hasLiveSignal] = false when input is silent.
     */
    fun processFftBytes(
        fft: ByteArray,
        prevBins: FloatArray,
        prevPeaks: FloatArray,
        sensitivity: VisualizerSensitivity,
        prevWaveform: List<Float>,
        nowMs: Long
    ): MusicVisualizerFrame {
        val barCount = MusicVisualizerFrame.BIN_COUNT
        val binCount = fft.size / 2
        if (binCount <= 2) return MusicVisualizerFrame.ZERO.copy(timestampMs = nowMs)

        val nextBins = FloatArray(barCount)
        val nextPeaks = FloatArray(barCount)
        var maxRawNormalized = 0f

        for (i in 0 until barCount) {
            val startRatio = i.toFloat() / barCount.toFloat()
            val endRatio = (i + 1).toFloat() / barCount.toFloat()
            val startBin = (1 + ((binCount - 2) * startRatio * startRatio).toInt()).coerceIn(1, binCount - 1)
            val endBin = max(
                startBin + 1,
                (1 + ((binCount - 2) * endRatio * endRatio).toInt()).coerceIn(startBin + 1, binCount)
            )

            var maxMag = 0f
            for (b in startBin until endBin) {
                val re = fft[b * 2].toFloat()
                val im = fft[b * 2 + 1].toFloat()
                val mag = hypot(re, im)
                if (mag > maxMag) maxMag = mag
            }

            val rawNorm = if (maxMag <= 1.2f) {
                0f
            } else {
                ((ln(1f + maxMag) / ln(128f)) * sensitivity.gainMultiplier).coerceIn(0f, 1f)
            }
            if (rawNorm > maxRawNormalized) maxRawNormalized = rawNorm

            val prev = if (i < prevBins.size) prevBins[i] else 0f
            val prevPeak = if (i < prevPeaks.size) prevPeaks[i] else 0f
            val smoothed = if (rawNorm > prev) {
                prev * (1f - sensitivity.attackFactor) + rawNorm * sensitivity.attackFactor
            } else {
                prev * sensitivity.releaseFactor + rawNorm * (1f - sensitivity.releaseFactor)
            }
            val cleaned = if (smoothed < 0.008f) 0f else smoothed.coerceIn(0f, 1f)
            nextBins[i] = cleaned
            nextPeaks[i] = max(cleaned, (prevPeak - 0.028f).coerceAtLeast(0f))
        }

        val bass = averageRange(nextBins, 0, min(6, barCount))
        val mid = averageRange(nextBins, min(6, barCount), min(18, barCount))
        val treble = averageRange(nextBins, min(18, barCount), barCount)
        val overall = (bass * 0.45f + mid * 0.35f + treble * 0.20f).coerceIn(0f, 1f)
        val liveSignal = maxRawNormalized > 0.01f || overall > 0.012f

        return MusicVisualizerFrame(
            bins = nextBins.toList(),
            peaks = nextPeaks.toList(),
            waveform = prevWaveform,
            bassEnergy = bass,
            midEnergy = mid,
            trebleEnergy = treble,
            overallEnergy = overall,
            hasLiveSignal = liveSignal,
            timestampMs = nowMs
        )
    }

    /**
     * Converts raw Android Visualizer unsigned 8-bit waveform bytes (centered at 128)
     * into normalized -1..1 samples. Silent bytes remain flat at 0.
     */
    fun processWaveformBytes(
        waveform: ByteArray,
        sensitivity: VisualizerSensitivity,
        targetCount: Int = MusicVisualizerFrame.WAVEFORM_SAMPLE_COUNT
    ): Pair<List<Float>, Boolean> {
        if (waveform.isEmpty() || targetCount <= 0) {
            return List(targetCount.coerceAtLeast(0)) { 0f } to false
        }
        val out = FloatArray(targetCount)
        val step = waveform.size.toFloat() / targetCount.toFloat()
        var maxAbs = 0f
        for (i in 0 until targetCount) {
            val idx = (i * step).toInt().coerceIn(0, waveform.lastIndex)
            val unsigned = waveform[idx].toInt() and 0xFF
            val centered = (unsigned - 128) / 128f
            val scaled = (centered * sensitivity.gainMultiplier).coerceIn(-1f, 1f)
            val cleaned = if (kotlin.math.abs(centered) < 0.012f) 0f else scaled
            out[i] = cleaned
            val absVal = kotlin.math.abs(cleaned)
            if (absVal > maxAbs) maxAbs = absVal
        }
        return out.toList() to (maxAbs > 0.015f)
    }

    private fun averageRange(values: FloatArray, startInclusive: Int, endExclusive: Int): Float {
        if (endExclusive <= startInclusive) return 0f
        var sum = 0f
        for (i in startInclusive until endExclusive) {
            sum += values[i]
        }
        return (sum / (endExclusive - startInclusive)).coerceIn(0f, 1f)
    }
}
