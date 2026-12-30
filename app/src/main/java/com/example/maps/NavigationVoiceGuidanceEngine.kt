package com.example.maps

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
import com.example.startup.OfflineMaleVoiceSelector
import com.example.startup.TtsVoiceDescriptor
import java.util.Locale

/**
 * 100% offline Android [TextToSpeech] voice guidance engine for AutoDeck Maps.
 *
 * Uses AutoDeck's offline Indian English preference (`OfflineMaleVoiceSelector`) and
 * transient ducking audio focus so spoken turn prompts softly lower cabin music without
 * interrupting Bluetooth/USB playback permanently.
 */
class NavigationVoiceGuidanceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val speechAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var isInitializing = false
    private var isMuted = false
    private var isShutdown = false
    private var activeFocusRequest: AudioFocusRequest? = null
    private var pendingUtterance: String? = null

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) {
            pendingUtterance = null
            runCatching { tts?.stop() }
            abandonFocus()
        }
    }

    fun speakInstruction(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || isMuted || isShutdown) return
        if (!isInitialized) {
            pendingUtterance = clean
            ensureInitialized()
            return
        }
        speakInternal(clean)
    }

    fun stopSpeaking() {
        pendingUtterance = null
        runCatching { tts?.stop() }
        abandonFocus()
    }

    fun shutdown() {
        isShutdown = true
        pendingUtterance = null
        abandonFocus()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isInitialized = false
    }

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
                        configureVoice(tts)
                        val queued = pendingUtterance
                        pendingUtterance = null
                        if (!queued.isNullOrBlank() && !isMuted) {
                            speakInternal(queued)
                        }
                    } else {
                        runCatching { tts?.shutdown() }
                        tts = null
                        isInitialized = false
                        pendingUtterance = null
                    }
                }
            }
        }.onFailure {
            isInitializing = false
            tts = null
        }
    }

    private fun configureVoice(engine: TextToSpeech?) {
        engine ?: return
        runCatching {
            val voices = runCatching { engine.voices }.getOrNull().orEmpty()
            val byName = voices.associateBy { it.name }
            val descriptors = voices.map { v ->
                TtsVoiceDescriptor(
                    name = v.name,
                    language = v.locale?.language.orEmpty(),
                    country = v.locale?.country.orEmpty(),
                    quality = v.quality,
                    isNetworkRequired = v.isNetworkConnectionRequired,
                    features = v.features.orEmpty()
                )
            }
            val best = OfflineMaleVoiceSelector.rankOfflineCandidates(descriptors).firstOrNull()
            if (best != null) {
                byName[best.descriptor.name]?.let { engine.setVoice(it) }
            } else {
                engine.language = Locale("en", "IN")
            }
            engine.setSpeechRate(0.95f)
            engine.setAudioAttributes(speechAttrs)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = abandonFocus()
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = abandonFocus()
                override fun onError(utteranceId: String?, errorCode: Int) = abandonFocus()
            })
        }
    }

    private fun speakInternal(text: String) {
        val engine = tts ?: return
        requestDuckFocus()
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.92f)
        }
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "nav_${System.currentTimeMillis()}")
        }.onFailure {
            abandonFocus()
        }
    }

    private fun requestDuckFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = activeFocusRequest ?: AudioFocusRequest.Builder(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
                .setAudioAttributes(speechAttrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
                .also { activeFocusRequest = it }
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activeFocusRequest?.let { req -> runCatching { am.abandonAudioFocusRequest(req) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(null) }
        }
    }
}
