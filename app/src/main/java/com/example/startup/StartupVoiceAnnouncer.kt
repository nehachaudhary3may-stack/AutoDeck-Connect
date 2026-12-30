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
import com.example.voice.TtsAvailabilityStatus
import com.example.voice.TtsEngineSnapshot
import com.example.voice.VoiceFeedbackStudioConfig
import com.example.voice.VoiceFeedbackTemplates
import com.example.voice.VoiceGenderFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * 100% offline-capable Android Text-to-Speech announcer for all AutoDeck spoken announcements
 * (personalized welcome, driving-safety guidelines, Creta Voice confirmations, and previews).
 *
 * - Discovers and exposes only actually installed Android [Voice] instances.
 * - Supports Voice Feedback Studio selection (specific voice, Male/Female/Auto, speed, offline-only).
 * - Never fabricates voices or artificially pitch-shifts a female voice to simulate a male voice.
 * - Falls back gracefully when TTS or offline voice data is unavailable.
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

    private val _engineSnapshot = MutableStateFlow(readInitialSnapshot())
    val engineSnapshot: StateFlow<TtsEngineSnapshot> = _engineSnapshot.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var isInitializing = false
    private var isShutdown = false
    private var appliedOfflineVoiceName: String? = null
    private var appliedVoiceGender: VoiceGenderHint = VoiceGenderHint.UNKNOWN
    private var appliedVoiceIsOffline: Boolean = true
    private var appliedLocaleLabel: String = "en-IN"
    private var lastFallbackMessage: String? = null

    @Volatile
    private var studioConfig: VoiceFeedbackStudioConfig = VoiceFeedbackStudioConfig.DEFAULT

    private var activeUtteranceId: String? = null
    private var activeOnCompleted: (() -> Unit)? = null
    private var activeFocusRequest: AudioFocusRequest? = null

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            mainHandler.post {
                val cb = activeOnCompleted
                activeUtteranceId = null
                activeOnCompleted = null
                abandonSpeechAudioFocus()
                runCatching { tts?.stop() }
                updateSpeakingState(false)
                cb?.invoke()
            }
        }
    }

    private var pendingText: String? = null
    private var pendingUtteranceId: String? = null
    private var pendingVolumeFraction: Float = 1.0f
    private var pendingOnCompleted: (() -> Unit)? = null

    private fun readInitialSnapshot(): TtsEngineSnapshot {
        val current = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 0
        val max = runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 15
        return TtsEngineSnapshot(
            status = TtsAvailabilityStatus.CHECKING,
            mediaStreamVolume = current,
            mediaStreamMaxVolume = max.coerceAtLeast(1)
        )
    }

    fun setPreferMaleVoice(preferMale: Boolean) {
        val desiredGender = if (preferMale) VoiceGenderFilter.MALE else VoiceGenderFilter.AUTO
        if (studioConfig.genderFilter == desiredGender) return
        applyStudioConfig(studioConfig.copy(genderFilter = desiredGender, preferredVoiceName = null))
    }

    fun applyStudioConfig(config: VoiceFeedbackStudioConfig) {
        if (studioConfig == config) return
        studioConfig = config
        mainHandler.post {
            val engine = tts
            if (engine != null && isInitialized && !isShutdown) {
                runCatching {
                    applySelectedVoice(engine)
                    applyRateAndPitch(engine)
                    publishSnapshot(engine)
                }
            }
        }
    }

    fun refreshVoices() {
        mainHandler.post {
            if (isShutdown) return@post
            if (!isInitialized) {
                ensureInitialized()
            } else {
                val engine = tts
                if (engine != null) {
                    applySelectedVoice(engine)
                    applyRateAndPitch(engine)
                    publishSnapshot(engine)
                }
            }
        }
    }

    fun activeVoiceSummary(): String {
        val voiceName = appliedOfflineVoiceName
        val offlineTag = if (appliedVoiceIsOffline) "Offline" else "Network"
        return when {
            _engineSnapshot.value.status == TtsAvailabilityStatus.UNAVAILABLE ->
                "TTS Unavailable (Visual fallback active)"
            voiceName == null -> "System Default ($appliedLocaleLabel)"
            appliedVoiceGender == VoiceGenderHint.MALE -> "$offlineTag Male ($appliedLocaleLabel • $voiceName)"
            appliedVoiceGender == VoiceGenderHint.FEMALE -> "$offlineTag Female ($appliedLocaleLabel • $voiceName)"
            else -> "$offlineTag ($appliedLocaleLabel • $voiceName)"
        }
    }

    private fun ensureInitialized() {
        if (isInitialized || isInitializing || isShutdown) return
        isInitializing = true
        _engineSnapshot.update {
            it.copy(
                status = TtsAvailabilityStatus.CHECKING,
                statusDetail = "Initializing Android Text-to-Speech engine…"
            )
        }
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
                        runCatching { tts?.shutdown() }
                        tts = null
                        isInitialized = false
                        publishUnavailable("Android Text-to-Speech engine failed to initialize on this head unit.")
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
            publishUnavailable("Text-to-Speech service is unavailable on this device.")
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
            applySelectedVoice(engine)
            applyRateAndPitch(engine)
            engine.setAudioAttributes(speechAudioAttributes)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    updateSpeakingState(true)
                }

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
            publishSnapshot(engine)
        }.onFailure {
            publishUnavailable("Unable to configure Text-to-Speech voices.")
        }
    }

    private fun applyRateAndPitch(engine: TextToSpeech) {
        engine.setSpeechRate(studioConfig.normalizedSpeechRate)
        // Natural timbre only — gentle warmth on confirmed male voice, never pitch-shifting female voices
        val pitch = when (appliedVoiceGender) {
            VoiceGenderHint.MALE -> CONFIRMED_MALE_PITCH
            else -> FALLBACK_NEUTRAL_PITCH
        }
        engine.setPitch(pitch)
    }

    private fun collectDescriptors(engine: TextToSpeech): Pair<Map<String, Voice>, List<TtsVoiceDescriptor>> {
        val installedVoices: Set<Voice> = runCatching { engine.voices }.getOrNull().orEmpty()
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
        return byName to descriptors
    }

    private fun applySelectedVoice(engine: TextToSpeech) {
        val (byName, descriptors) = collectDescriptors(engine)
        lastFallbackMessage = null

        val chosenDescriptor = VoiceFeedbackTemplates.selectBestVoice(descriptors, studioConfig)
        if (chosenDescriptor != null) {
            val androidVoice = byName[chosenDescriptor.name]
            if (androidVoice != null) {
                val setResult = runCatching { engine.setVoice(androidVoice) }
                    .getOrDefault(TextToSpeech.ERROR)
                if (setResult == TextToSpeech.SUCCESS) {
                    appliedOfflineVoiceName = androidVoice.name
                    appliedVoiceGender = OfflineMaleVoiceSelector.classifyGender(chosenDescriptor)
                    appliedVoiceIsOffline = OfflineMaleVoiceSelector.isOfflineAvailable(chosenDescriptor)
                    appliedLocaleLabel = androidVoice.locale?.toLanguageTag() ?: "en-IN"

                    val requestedPref = studioConfig.preferredVoiceName
                    if (!requestedPref.isNullOrBlank() && requestedPref != androidVoice.name) {
                        lastFallbackMessage = "Saved voice is unavailable on this device. Using ${androidVoice.name}."
                    } else if (studioConfig.genderFilter == VoiceGenderFilter.MALE &&
                        appliedVoiceGender != VoiceGenderHint.MALE
                    ) {
                        lastFallbackMessage = "No installed male voice found. Using best available installed voice."
                    } else if (studioConfig.genderFilter == VoiceGenderFilter.FEMALE &&
                        appliedVoiceGender != VoiceGenderHint.FEMALE
                    ) {
                        lastFallbackMessage = "No installed female voice found. Using best available installed voice."
                    }
                    Log.i(TAG, "Selected TTS voice: ${androidVoice.name} ($appliedLocaleLabel, offline=$appliedVoiceIsOffline)")
                    return
                }
            }
        }

        // Fallback when zero matching offline/installed voices were returned
        appliedOfflineVoiceName = null
        appliedVoiceGender = VoiceGenderHint.UNKNOWN
        appliedVoiceIsOffline = true
        lastFallbackMessage = if (studioConfig.offlineOnly && descriptors.isNotEmpty()) {
            "No offline voice data matched. Install an offline voice in Android TTS Settings."
        } else {
            "Using system default speech language."
        }

        val indianEnglish = Locale("en", "IN")
        val candidateLocales = buildList {
            add(indianEnglish)
            val sysLocale = Locale.getDefault()
            if (sysLocale.language.equals("en", ignoreCase = true)) add(sysLocale)
            add(Locale.UK)
            add(Locale.US)
            add(Locale.ENGLISH)
            add(sysLocale)
            engine.defaultVoice?.locale?.let { add(it) }
        }.distinct()

        for (locale in candidateLocales) {
            val res = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                appliedLocaleLabel = locale.toLanguageTag()
                break
            }
        }
    }

    private fun publishSnapshot(engine: TextToSpeech) {
        val (_, descriptors) = collectDescriptors(engine)
        val classified = VoiceFeedbackTemplates.classifyInstalledVoices(descriptors)
        val offlineAvailable = classified.any { it.isOffline }
        val status = when {
            classified.isEmpty() && engine.defaultVoice == null -> TtsAvailabilityStatus.UNAVAILABLE
            studioConfig.offlineOnly && !offlineAvailable -> TtsAvailabilityStatus.NO_OFFLINE_VOICES
            else -> TtsAvailabilityStatus.READY
        }
        val enginePkg = runCatching { engine.defaultEngine }.getOrNull().orEmpty()
        val engineLabel = when {
            enginePkg.contains("google", ignoreCase = true) -> "Google Speech Services"
            enginePkg.contains("samsung", ignoreCase = true) -> "Samsung TTS"
            enginePkg.contains("pico", ignoreCase = true) -> "Pico TTS"
            enginePkg.contains("espeak", ignoreCase = true) -> "eSpeak NG"
            enginePkg.isNotBlank() -> enginePkg.substringAfterLast('.')
            else -> "Android TTS"
        }
        val activeOpt = classified.firstOrNull { it.name == appliedOfflineVoiceName }
        val detail = when (status) {
            TtsAvailabilityStatus.READY -> {
                val offCount = classified.count { it.isOffline }
                "$offCount offline voice${if (offCount == 1) "" else "s"} ready (${classified.size} installed)"
            }
            TtsAvailabilityStatus.NO_OFFLINE_VOICES ->
                "No compatible offline voices installed. Install an offline voice pack in Android Settings."
            TtsAvailabilityStatus.UNAVAILABLE ->
                "No usable text-to-speech voices found. AutoDeck will use visual confirmations."
            TtsAvailabilityStatus.CHECKING -> "Checking installed voices…"
        }
        val curVol = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 0
        val maxVol = runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 15

        _engineSnapshot.value = TtsEngineSnapshot(
            status = status,
            engineLabel = engineLabel,
            statusDetail = detail,
            availableVoices = classified,
            activeVoiceName = appliedOfflineVoiceName,
            activeVoiceLabel = activeOpt?.displayName ?: activeVoiceSummary(),
            activeVoiceIsOffline = appliedVoiceIsOffline,
            activeVoiceGender = appliedVoiceGender,
            isSpeaking = activeUtteranceId != null,
            mediaStreamVolume = curVol,
            mediaStreamMaxVolume = maxVol.coerceAtLeast(1),
            lastFallbackMessage = lastFallbackMessage
        )
    }

    private fun publishUnavailable(reason: String) {
        val curVol = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 0
        val maxVol = runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 15
        _engineSnapshot.value = TtsEngineSnapshot(
            status = TtsAvailabilityStatus.UNAVAILABLE,
            engineLabel = "Unavailable",
            statusDetail = reason,
            availableVoices = emptyList(),
            activeVoiceName = null,
            activeVoiceLabel = "Visual Fallback Active",
            activeVoiceIsOffline = false,
            activeVoiceGender = VoiceGenderHint.UNKNOWN,
            isSpeaking = false,
            mediaStreamVolume = curVol,
            mediaStreamMaxVolume = maxVol.coerceAtLeast(1),
            lastFallbackMessage = reason
        )
    }

    private fun updateSpeakingState(speaking: Boolean) {
        mainHandler.post {
            _engineSnapshot.update { it.copy(isSpeaking = speaking) }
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

        val audioMode = runCatching { audioManager?.mode }.getOrNull()
        if (audioMode == AudioManager.MODE_IN_CALL ||
            audioMode == AudioManager.MODE_IN_COMMUNICATION
        ) {
            onCompleted()
            return
        }

        if (appliedOfflineVoiceName == null) {
            runCatching {
                applySelectedVoice(engine)
                applyRateAndPitch(engine)
            }
        } else {
            runCatching { applyRateAndPitch(engine) }
        }

        if (!requestSpeechAudioFocus()) {
            onCompleted()
            return
        }

        activeUtteranceId = utteranceId
        activeOnCompleted = onCompleted
        updateSpeakingState(true)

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
            updateSpeakingState(false)
            _engineSnapshot.update {
                it.copy(lastFallbackMessage = "Speech playback failed. Visual confirmation used instead.")
            }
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
                updateSpeakingState(false)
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
            updateSpeakingState(false)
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
        private const val CONFIRMED_MALE_PITCH = 0.94f
        private const val FALLBACK_NEUTRAL_PITCH = 1.0f

        fun buildDriverWelcomeSpeech(driverName: String): String {
            return VoiceFeedbackTemplates.resolveGreeting(
                VoiceFeedbackStudioConfig.DEFAULT_GREETING_TEMPLATE,
                driverName
            )
        }

        fun buildDriverWelcomeSpeech(driverName: String, customMessage: String): String {
            return VoiceFeedbackTemplates.resolveGreeting(customMessage, driverName)
        }
    }
}
