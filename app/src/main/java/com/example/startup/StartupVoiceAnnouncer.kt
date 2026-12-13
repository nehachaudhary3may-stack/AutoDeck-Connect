package com.example.startup

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/**
 * 100% offline Android Text-to-Speech announcer for all AutoDeck spoken announcements
 * (personalized welcome, driving-safety guidelines, and voice assistant confirmations).
 *
 * - Selects an actual installed offline male [Voice], preferring Indian English (en-IN)
 *   and falling back cleanly to another installed offline English male voice without
 *   depending on internet access or artificially pitch-shifting a female voice.
 * - Uses USAGE_MEDIA + STREAM_MUSIC so announcements route through the head unit's
 *   media channel cleanly.
 * - Uses transient ducking audio focus and yields immediately on focus loss or active calls
 *   so essential navigation or car safety audio is never interrupted.
 */
class StartupVoiceAnnouncer(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val speechAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var isInitializing = false
    private var isShutdown = false
    private var appliedOfflineVoiceName: String? = null
    private var appliedConfirmedMaleVoice: Boolean = false

    private var activeUtteranceId: String? = null
    private var activeOnCompleted: (() -> Unit)? = null
    private var activeFocusRequest: AudioFocusRequest? = null

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        // Yield politely if essential navigation guidance, safety alerts, or a phone call take priority.
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            mainHandler.post {
                val cb = activeOnCompleted
                activeUtteranceId = null
                activeOnCompleted = null
                abandonSpeechAudioFocus()
                runCatching { tts?.stop() }
                cb?.invoke()
            }
        }
    }

    private var pendingText: String? = null
    private var pendingUtteranceId: String? = null
    private var pendingVolumeFraction: Float = 1.0f
    private var pendingOnCompleted: (() -> Unit)? = null

    private fun ensureInitialized() {
        if (isInitialized || isInitializing || isShutdown) return
        isInitializing = true
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    isInitializing = false
                    if (isShutdown) return@post
                    if (status == TextToSpeech.SUCCESS) {
                        isInitialized = true
                        configureEngine(tts)
                        val text = pendingText
                        val id = pendingUtteranceId
                        val vol = pendingVolumeFraction
                        val cb = pendingOnCompleted
                        pendingText = null
                        pendingUtteranceId = null
                        pendingVolumeFraction = 1.0f
                        pendingOnCompleted = null
                        if (text != null && id != null && cb != null) {
                            speakInternal(text, id, vol, cb)
                        }
                    } else {
                        // Release failed instance so a subsequent stage (e.g. Stage 3) can retry
                        // if the TTS service wasn't ready yet during early head-unit cold boot.
                        runCatching { tts?.shutdown() }
                        tts = null
                        isInitialized = false
                        val cb = pendingOnCompleted
                        pendingText = null
                        pendingUtteranceId = null
                        pendingOnCompleted = null
                        cb?.invoke()
                    }
                }
            }
        }.onFailure {
            isInitializing = false
            tts = null
            isInitialized = false
            val cb = pendingOnCompleted
            pendingText = null
            pendingUtteranceId = null
            pendingOnCompleted = null
            cb?.invoke()
        }
    }

    private fun configureEngine(engine: TextToSpeech?) {
        engine ?: return
        runCatching {
            applyBestOfflineMaleVoice(engine)

            // Calm, confident automotive infotainment cadence with clear pronunciation
            // of driver names and driving-safety instructions.
            engine.setSpeechRate(MALE_ANNOUNCEMENT_SPEECH_RATE)
            // Keep natural voice timbre: gentle warmth on a genuine male voice,
            // never artificially bass-shifting a fallback female voice.
            engine.setPitch(
                if (appliedConfirmedMaleVoice) {
                    CONFIRMED_MALE_PITCH
                } else {
                    FALLBACK_NEUTRAL_PITCH
                }
            )
            engine.setAudioAttributes(speechAudioAttributes)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    notifyUtteranceFinished(utteranceId)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    notifyUtteranceFinished(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    notifyUtteranceFinished(utteranceId)
                }
            })
        }
    }

    /**
     * Queries installed Android TTS [Voice] instances and binds the highest-ranked
     * 100% offline Indian English male voice (or another installed offline male voice).
     */
    private fun applyBestOfflineMaleVoice(engine: TextToSpeech) {
        val installedVoices: Set<Voice> = runCatching { engine.voices }.getOrNull().orEmpty()
        if (installedVoices.isNotEmpty()) {
            val byName = installedVoices.associateBy { it.name }
            val descriptors = installedVoices.map { voice ->
                TtsVoiceDescriptor(
                    name = voice.name,
                    language = voice.locale?.language.orEmpty(),
                    country = voice.locale?.country.orEmpty(),
                    quality = voice.quality,
                    isNetworkRequired = voice.isNetworkConnectionRequired,
                    features = voice.features.orEmpty()
                )
            }

            val rankedCandidates = OfflineMaleVoiceSelector.rankOfflineCandidates(descriptors)
            for (candidate in rankedCandidates) {
                val androidVoice = byName[candidate.descriptor.name] ?: continue
                val setResult = runCatching { engine.setVoice(androidVoice) }
                    .getOrDefault(TextToSpeech.ERROR)
                if (setResult == TextToSpeech.SUCCESS) {
                    appliedOfflineVoiceName = androidVoice.name
                    appliedConfirmedMaleVoice = candidate.gender == VoiceGenderHint.MALE
                    Log.i(
                        TAG,
                        "Selected offline TTS voice: ${androidVoice.name} " +
                            "(${androidVoice.locale}, ${candidate.tierDescription})"
                    )
                    return
                }
            }
        }

        // Fallback only if engine.voices is empty or inaccessible on this head unit
        appliedOfflineVoiceName = null
        appliedConfirmedMaleVoice = false
        val indianEnglish = Locale("en", "IN")
        val candidateLocales = buildList {
            add(indianEnglish)
            val sysLocale = Locale.getDefault()
            if (sysLocale.language.equals("en", ignoreCase = true)) {
                add(sysLocale)
            }
            add(Locale.UK)
            add(Locale.US)
            add(Locale.ENGLISH)
            add(sysLocale)
            engine.defaultVoice?.locale?.let { add(it) }
        }.distinct()

        for (locale in candidateLocales) {
            val res = engine.setLanguage(locale)
            if (res != TextToSpeech.LANG_MISSING_DATA &&
                res != TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                break
            }
        }
    }

    fun warmUp() {
        mainHandler.post {
            if (!isShutdown) ensureInitialized()
        }
    }

    fun speak(
        text: String,
        utteranceId: String,
        volumeFraction: Float = 1.0f,
        onCompleted: () -> Unit
    ) {
        val clampedVolume = volumeFraction.coerceIn(0f, 1f)
        mainHandler.post {
            if (isShutdown || text.isBlank() || clampedVolume <= 0f) {
                onCompleted()
                return@post
            }
            if (!isInitialized) {
                pendingText = text
                pendingUtteranceId = utteranceId
                pendingVolumeFraction = clampedVolume
                pendingOnCompleted = onCompleted
                ensureInitialized()
            } else {
                speakInternal(text, utteranceId, clampedVolume, onCompleted)
            }
        }
    }

    private fun speakInternal(
        text: String,
        utteranceId: String,
        volumeFraction: Float,
        onCompleted: () -> Unit
    ) {
        val engine = tts
        if (engine == null || !isInitialized || isShutdown) {
            onCompleted()
            return
        }

        // Never talk over an active phone call or voice communication session.
        val audioMode = runCatching { audioManager?.mode }.getOrNull()
        if (audioMode == AudioManager.MODE_IN_CALL ||
            audioMode == AudioManager.MODE_IN_COMMUNICATION
        ) {
            onCompleted()
            return
        }

        // Retry offline voice binding if voices were still loading during early cold boot.
        if (appliedOfflineVoiceName == null) {
            runCatching {
                applyBestOfflineMaleVoice(engine)
                engine.setSpeechRate(MALE_ANNOUNCEMENT_SPEECH_RATE)
                engine.setPitch(
                    if (appliedConfirmedMaleVoice) CONFIRMED_MALE_PITCH else FALLBACK_NEUTRAL_PITCH
                )
            }
        }

        // Request polite transient ducking focus; if higher-priority navigation or safety audio
        // denies audio focus, skip speaking rather than interrupting essential audio.
        if (!requestSpeechAudioFocus()) {
            onCompleted()
            return
        }

        activeUtteranceId = utteranceId
        activeOnCompleted = onCompleted

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volumeFraction.coerceIn(0f, 1f))
        }
        val result = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result == TextToSpeech.ERROR) {
            abandonSpeechAudioFocus()
            activeUtteranceId = null
            activeOnCompleted = null
            onCompleted()
        }
    }

    private fun notifyUtteranceFinished(utteranceId: String?) {
        mainHandler.post {
            if (utteranceId != null && utteranceId == activeUtteranceId) {
                abandonSpeechAudioFocus()
                val cb = activeOnCompleted
                activeUtteranceId = null
                activeOnCompleted = null
                cb?.invoke()
            }
        }
    }

    private fun requestSpeechAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return runCatching {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(speechAudioAttributes)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                activeFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
            result != AudioManager.AUDIOFOCUS_REQUEST_FAILED
        }.getOrDefault(true)
    }

    private fun abandonSpeechAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusChangeListener)
            }
        }
    }

    fun stop() {
        mainHandler.post {
            pendingText = null
            pendingUtteranceId = null
            pendingOnCompleted = null
            activeUtteranceId = null
            activeOnCompleted = null
            abandonSpeechAudioFocus()
            runCatching { tts?.stop() }
        }
    }

    fun shutdown() {
        isShutdown = true
        mainHandler.post {
            pendingText = null
            pendingUtteranceId = null
            pendingOnCompleted = null
            activeUtteranceId = null
            activeOnCompleted = null
            abandonSpeechAudioFocus()
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
            isInitialized = false
            isInitializing = false
        }
    }

    companion object {
        private const val TAG = "StartupVoiceAnnouncer"
        private const val MALE_ANNOUNCEMENT_SPEECH_RATE = 0.92f
        private const val CONFIRMED_MALE_PITCH = 0.94f
        private const val FALLBACK_NEUTRAL_PITCH = 0.98f

        fun buildDriverWelcomeSpeech(driverName: String): String {
            val clean = driverName.trim()
            return if (clean.isNotEmpty()) {
                "Welcome, $clean, to the Hyundai Creta. Have a nice drive."
            } else {
                "Welcome to the Hyundai Creta. Have a nice drive."
            }
        }
    }
}
