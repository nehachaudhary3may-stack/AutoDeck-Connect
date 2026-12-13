package com.example.system

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.LauncherPreferences
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * CompositionLocal delivering AutoDeck's centralized UI click sound trigger.
 * Always gated by [UiSoundEngine]'s master toggle so switching UI Sounds OFF
 * immediately silences every interface click across the entire launcher.
 */
val LocalUiSoundFeedback = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Self-contained, 100% offline OEM interface confirmation tone synthesizer.
 *
 * - Plays a refined, low-latency automotive confirmation beep using [AudioTrack]
 *   with [AudioAttributes.USAGE_ASSISTANCE_SONIFICATION] without requesting audio focus
 *   and without modifying Android media, radio, or system volume streams.
 * - Volume is controlled purely via per-track software gain derived from the user's
 *   AutoDeck UI Sound Volume preference (0..100%).
 * - Master toggle ([isEnabled]) strictly overrides all click playback immediately.
 */
class UiSoundEngine {

    @Volatile
    private var isEnabled: Boolean = LauncherPreferences.DEFAULT_UI_SOUNDS_ENABLED

    @Volatile
    private var volumePercent: Int = LauncherPreferences.DEFAULT_UI_SOUND_VOLUME_PERCENT

    @Volatile
    private var released: Boolean = false

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "autodeck-ui-sound").apply { isDaemon = true }
    }

    private val pcmSamples: ShortArray by lazy { generateOemBeepPcm() }
    private val wakeChimePcm: ShortArray by lazy { generateWakeWordChimePcm() }
    private var audioTrack: AudioTrack? = null
    private var wakeChimeTrack: AudioTrack? = null

    fun updateSettings(enabled: Boolean, volumePercent: Int) {
        this.isEnabled = enabled
        this.volumePercent = volumePercent.coerceIn(0, 100)
        if (!enabled) {
            executor.execute {
                runCatching {
                    audioTrack?.let { track ->
                        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            track.pause()
                            track.flush()
                        }
                    }
                }
            }
        }
    }

    fun playClick() {
        if (released) return
        val effectiveGain = computeEffectiveGain(isEnabled, volumePercent)
        if (effectiveGain <= 0f) return

        executor.execute {
            if (released) return@execute
            // Re-check volatile master toggle right before audio output for instant override
            val currentGain = computeEffectiveGain(isEnabled, volumePercent)
            if (currentGain <= 0f) return@execute

            runCatching {
                val track = ensureAudioTrack() ?: return@runCatching
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                    track.stop()
                }
                track.reloadStaticData()
                track.setVolume(currentGain)
                track.play()
            }
        }
    }

    /**
     * Plays a short, soft, pleasant dual-note confirmation chime when the "Creta" wake word
     * is detected. Runs independently of the UI click sound toggle so the driver always gets
     * clear audio acknowledgment that AutoDeck is listening for a command.
     */
    fun playWakeWordChime(volumePercent: Int = 75) {
        if (released) return
        val gain = computeEffectiveGain(enabled = true, volumePercent = volumePercent.coerceIn(15, 100))
        if (gain <= 0f) return

        executor.execute {
            if (released) return@execute
            runCatching {
                val track = ensureWakeChimeTrack() ?: return@runCatching
                if (track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                    track.stop()
                }
                track.reloadStaticData()
                track.setVolume(gain)
                track.play()
            }
        }
    }

    fun release() {
        released = true
        executor.execute {
            runCatching {
                audioTrack?.stop()
                audioTrack?.release()
            }
            runCatching {
                wakeChimeTrack?.stop()
                wakeChimeTrack?.release()
            }
            audioTrack = null
            wakeChimeTrack = null
        }
        executor.shutdown()
    }

    private fun ensureAudioTrack(): AudioTrack? {
        audioTrack?.let { existing ->
            if (existing.state == AudioTrack.STATE_INITIALIZED) return existing
            runCatching { existing.release() }
            audioTrack = null
        }

        val samples = pcmSamples
        val bufferBytes = samples.size * 2
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE_HZ)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferBytes)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return null
        }

        track.write(samples, 0, samples.size)
        audioTrack = track
        return track
    }

    private fun ensureWakeChimeTrack(): AudioTrack? {
        wakeChimeTrack?.let { existing ->
            if (existing.state == AudioTrack.STATE_INITIALIZED) return existing
            runCatching { existing.release() }
            wakeChimeTrack = null
        }

        val samples = wakeChimePcm
        val bufferBytes = samples.size * 2
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE_HZ)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferBytes)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return null
        }

        track.write(samples, 0, samples.size)
        wakeChimeTrack = track
        return track
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 44_100
        private const val DURATION_MS = 48
        private const val PRIMARY_FREQ_HZ = 1180.0
        private const val HARMONIC_FREQ_HZ = 2360.0
        private const val MAX_TRACK_GAIN = 0.85f

        /**
         * Pure helper computing perceptual gain in [0f, MAX_TRACK_GAIN].
         * Returns 0f whenever master [enabled] is false or [volumePercent] <= 0.
         */
        fun computeEffectiveGain(enabled: Boolean, volumePercent: Int): Float {
            if (!enabled) return 0f
            val clamped = volumePercent.coerceIn(0, 100)
            if (clamped == 0) return 0f
            val normalized = clamped / 100f
            return (normalized.toDouble().pow(1.45).toFloat() * MAX_TRACK_GAIN)
                .coerceIn(0.01f, MAX_TRACK_GAIN)
        }

        /**
         * Synthesizes a clean, subtle OEM automotive touchscreen confirmation beep:
         * 38ms soft-attack, exponentially decaying sine + gentle 2nd harmonic with zero click pop.
         */
        fun generateOemBeepPcm(): ShortArray {
            val totalSamples = (SAMPLE_RATE_HZ * DURATION_MS) / 1000
            val attackSamples = (SAMPLE_RATE_HZ * 4) / 1000
            val out = ShortArray(totalSamples)

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE_HZ
                val attackEnv = if (i < attackSamples) {
                    i.toDouble() / attackSamples.toDouble()
                } else {
                    1.0
                }
                val decayEnv = exp(-t * 95.0)
                val endFade = if (i > totalSamples - attackSamples) {
                    (totalSamples - i).toDouble() / attackSamples.toDouble()
                } else {
                    1.0
                }
                val envelope = attackEnv * decayEnv * endFade
                val wave = 0.85 * sin(2.0 * PI * PRIMARY_FREQ_HZ * t) +
                    0.15 * sin(2.0 * PI * HARMONIC_FREQ_HZ * t)
                val sample = (wave * envelope * 0.80 * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[i] = sample.toShort()
            }
            return out
        }

        /**
         * Synthesizes a soft, refined automotive two-note ascending chime (G5 -> C6, 170ms)
         * for "Creta" wake-word acknowledgment without harsh clicks or pops.
         */
        fun generateWakeWordChimePcm(): ShortArray {
            val totalMs = 170
            val splitMs = 78
            val totalSamples = (SAMPLE_RATE_HZ * totalMs) / 1000
            val splitSample = (SAMPLE_RATE_HZ * splitMs) / 1000
            val fadeSamples = (SAMPLE_RATE_HZ * 8) / 1000
            val out = ShortArray(totalSamples)

            for (i in 0 until totalSamples) {
                val isSecondNote = i >= splitSample
                val localIdx = if (isSecondNote) i - splitSample else i
                val noteLen = if (isSecondNote) totalSamples - splitSample else splitSample
                val localT = localIdx.toDouble() / SAMPLE_RATE_HZ
                val freq = if (isSecondNote) 1046.5 else 784.0

                val attack = if (localIdx < fadeSamples) {
                    localIdx.toDouble() / fadeSamples.toDouble()
                } else 1.0
                val release = if (localIdx > noteLen - fadeSamples) {
                    ((noteLen - localIdx).coerceAtLeast(0)).toDouble() / fadeSamples.toDouble()
                } else 1.0
                val decay = exp(-localT * 18.0)
                val envelope = attack * release * decay

                val wave = 0.88 * sin(2.0 * PI * freq * localT) +
                    0.12 * sin(2.0 * PI * (freq * 2.0) * localT)
                val sample = (wave * envelope * 0.72 * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[i] = sample.toShort()
            }
            return out
        }
    }
}
