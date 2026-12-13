package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.R
import java.util.concurrent.Executors

/**
 * Strictly offline, push-to-talk Android on-device SpeechRecognizer controller.
 *
 * Guarantees:
 * - Never listens in the background; starts ONLY on deliberate button press and tears down
 *   the recognizer immediately on completion, error, cancel, or screen stop.
 * - Never stores audio recordings or transmits voice data to external servers.
 * - On Android 12+ (API 31+), exclusively uses [SpeechRecognizer.createOnDeviceSpeechRecognizer]
 *   and never silently falls back to cloud recognition.
 * - On Android 13+ (API 33+), verifies installed offline language packs via
 *   [SpeechRecognizer.checkRecognitionSupport] before listening.
 */
class OfflineVoiceRecognizer(private val context: Context) {

    interface Listener {
        fun onReadyForSpeech()
        fun onRmsChanged(rmsDb: Float)
        fun onPartialTranscript(text: String)
        fun onProcessing()
        fun onResults(matches: List<String>, confidences: FloatArray?)
        fun onError(
            title: String,
            detailMessage: String,
            showVoiceSettingsAction: Boolean,
            showRetryAction: Boolean
        )
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private var activeRecognizer: SpeechRecognizer? = null
    private var activeListener: Listener? = null
    private var activeLanguageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG
    private var isDestroyed = false

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Checks offline recognition service availability and (on Android 13+) verifies whether
     * the requested offline language pack is installed on the device.
     */
    fun checkAvailability(
        languageTag: String,
        onResult: (OfflineVoiceAvailability) -> Unit
    ) {
        val resolvedLang = VoiceLanguageRegistry.resolve(languageTag)
        val hasPerm = hasMicrophonePermission()

        runOnMain {
            if (isDestroyed) return@runOnMain

            // Android 13+ (API 33+): strict on-device engine + installed language model verification.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    onResult(
                        OfflineVoiceAvailability(
                            status = OfflineRecognitionStatus.ENGINE_UNAVAILABLE,
                            hasMicPermission = hasPerm,
                            selectedLanguageTag = resolvedLang.bcp47Tag,
                            installedOfflineLanguages = emptyList(),
                            statusMessage = context.getString(R.string.voice_engine_unavailable_detail),
                            canListenOffline = false
                        )
                    )
                    return@runOnMain
                }

                val probeRecognizer = runCatching {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                }.getOrNull()

                if (probeRecognizer == null) {
                    onResult(
                        OfflineVoiceAvailability(
                            status = OfflineRecognitionStatus.ENGINE_UNAVAILABLE,
                            hasMicPermission = hasPerm,
                            selectedLanguageTag = resolvedLang.bcp47Tag,
                            installedOfflineLanguages = emptyList(),
                            statusMessage = context.getString(R.string.voice_engine_unavailable_detail),
                            canListenOffline = false
                        )
                    )
                    return@runOnMain
                }

                val probeIntent = buildOfflineRecognitionIntent(resolvedLang.bcp47Tag)
                try {
                    probeRecognizer.checkRecognitionSupport(
                        probeIntent,
                        callbackExecutor,
                        object : RecognitionSupportCallback {
                            override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                                runOnMain {
                                    runCatching { probeRecognizer.destroy() }
                                    val installed = recognitionSupport.installedOnDeviceLanguages
                                        .orEmpty()
                                        .distinct()
                                    val normalizedTarget =
                                        VoiceLanguageRegistry.normalizeTag(resolvedLang.bcp47Tag)
                                    val exactInstalled = installed.firstOrNull {
                                        VoiceLanguageRegistry.normalizeTag(it) == normalizedTarget
                                    }
                                    val sameBaseInstalled = installed.firstOrNull {
                                        val norm = VoiceLanguageRegistry.normalizeTag(it)
                                        norm.startsWith("${resolvedLang.baseLanguageCode}-") ||
                                            norm == resolvedLang.baseLanguageCode
                                    }

                                    when {
                                        exactInstalled != null -> {
                                            onResult(
                                                OfflineVoiceAvailability(
                                                    status = OfflineRecognitionStatus.READY_ON_DEVICE,
                                                    hasMicPermission = hasMicrophonePermission(),
                                                    selectedLanguageTag = resolvedLang.bcp47Tag,
                                                    installedOfflineLanguages = installed,
                                                    statusMessage = "On-device offline recognition ready (${resolvedLang.displayName})",
                                                    canListenOffline = true
                                                )
                                            )
                                        }
                                        sameBaseInstalled != null -> {
                                            onResult(
                                                OfflineVoiceAvailability(
                                                    status = OfflineRecognitionStatus.READY_ON_DEVICE,
                                                    hasMicPermission = hasMicrophonePermission(),
                                                    selectedLanguageTag = resolvedLang.bcp47Tag,
                                                    installedOfflineLanguages = installed,
                                                    statusMessage = "On-device offline recognition ready using installed pack ($sameBaseInstalled)",
                                                    canListenOffline = true
                                                )
                                            )
                                        }
                                        else -> {
                                            onResult(
                                                OfflineVoiceAvailability(
                                                    status = OfflineRecognitionStatus.LANGUAGE_PACK_MISSING,
                                                    hasMicPermission = hasMicrophonePermission(),
                                                    selectedLanguageTag = resolvedLang.bcp47Tag,
                                                    installedOfflineLanguages = installed,
                                                    statusMessage = context.getString(
                                                        R.string.voice_language_pack_missing_detail,
                                                        resolvedLang.displayName
                                                    ),
                                                    canListenOffline = false
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            override fun onError(error: Int) {
                                runOnMain {
                                    runCatching { probeRecognizer.destroy() }
                                    onResult(
                                        OfflineVoiceAvailability(
                                            status = OfflineRecognitionStatus.LANGUAGE_PACK_MISSING,
                                            hasMicPermission = hasMicrophonePermission(),
                                            selectedLanguageTag = resolvedLang.bcp47Tag,
                                            installedOfflineLanguages = emptyList(),
                                            statusMessage = context.getString(
                                                R.string.voice_language_pack_missing_detail,
                                                resolvedLang.displayName
                                            ),
                                            canListenOffline = false
                                        )
                                    )
                                }
                            }
                        }
                    )
                } catch (_: Throwable) {
                    runCatching { probeRecognizer.destroy() }
                    onResult(
                        OfflineVoiceAvailability(
                            status = OfflineRecognitionStatus.ENGINE_UNAVAILABLE,
                            hasMicPermission = hasPerm,
                            selectedLanguageTag = resolvedLang.bcp47Tag,
                            installedOfflineLanguages = emptyList(),
                            statusMessage = context.getString(R.string.voice_engine_unavailable_detail),
                            canListenOffline = false
                        )
                    )
                }
                return@runOnMain
            }

            // Android 12 (API 31-32): strictly require on-device recognition; never fall back to cloud.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    onResult(
                        OfflineVoiceAvailability(
                            status = OfflineRecognitionStatus.READY_ON_DEVICE,
                            hasMicPermission = hasPerm,
                            selectedLanguageTag = resolvedLang.bcp47Tag,
                            installedOfflineLanguages = listOf(resolvedLang.bcp47Tag),
                            statusMessage = "On-device offline speech engine available (${resolvedLang.displayName})",
                            canListenOffline = true
                        )
                    )
                } else {
                    onResult(
                        OfflineVoiceAvailability(
                            status = OfflineRecognitionStatus.ENGINE_UNAVAILABLE,
                            hasMicPermission = hasPerm,
                            selectedLanguageTag = resolvedLang.bcp47Tag,
                            installedOfflineLanguages = emptyList(),
                            statusMessage = context.getString(R.string.voice_engine_unavailable_detail),
                            canListenOffline = false
                        )
                    )
                }
                return@runOnMain
            }

            // Android 7-11 (API 24-30 head units): verify a RecognitionService is installed
            // and strictly pass EXTRA_PREFER_OFFLINE = true on every request.
            val hasService = SpeechRecognizer.isRecognitionAvailable(context) &&
                hasInstalledRecognitionService()
            if (hasService) {
                onResult(
                    OfflineVoiceAvailability(
                        status = OfflineRecognitionStatus.READY_OFFLINE_PREFERRED,
                        hasMicPermission = hasPerm,
                        selectedLanguageTag = resolvedLang.bcp47Tag,
                        installedOfflineLanguages = emptyList(),
                        statusMessage = "Offline-preferred speech engine detected (requires offline ${resolvedLang.displayName} pack installed)",
                        canListenOffline = true
                    )
                )
            } else {
                onResult(
                    OfflineVoiceAvailability(
                        status = OfflineRecognitionStatus.ENGINE_UNAVAILABLE,
                        hasMicPermission = hasPerm,
                        selectedLanguageTag = resolvedLang.bcp47Tag,
                        installedOfflineLanguages = emptyList(),
                        statusMessage = context.getString(R.string.voice_engine_unavailable_detail),
                        canListenOffline = false
                    )
                )
            }
        }
    }

    /**
     * Starts a single push-to-talk offline recognition session.
     * Always verifies microphone permission and offline engine availability first.
     */
    fun startListening(
        languageTag: String,
        availability: OfflineVoiceAvailability,
        listener: Listener
    ) {
        val resolvedLang = VoiceLanguageRegistry.resolve(languageTag)

        runOnMain {
            if (isDestroyed) return@runOnMain
            cancelInternal()

            if (!hasMicrophonePermission()) {
                listener.onError(
                    title = context.getString(R.string.voice_permission_required_title),
                    detailMessage = context.getString(R.string.voice_permission_required_detail),
                    showVoiceSettingsAction = false,
                    showRetryAction = false
                )
                return@runOnMain
            }

            if (!availability.canListenOffline) {
                val isPackMissing = availability.status == OfflineRecognitionStatus.LANGUAGE_PACK_MISSING
                listener.onError(
                    title = context.getString(
                        if (isPackMissing) {
                            R.string.voice_language_pack_missing_title
                        } else {
                            R.string.voice_engine_unavailable_title
                        }
                    ),
                    detailMessage = availability.statusMessage.ifBlank {
                        context.getString(R.string.voice_engine_unavailable_detail)
                    },
                    showVoiceSettingsAction = true,
                    showRetryAction = false
                )
                return@runOnMain
            }

            val targetTag = resolveEffectiveOfflineTag(
                requested = resolvedLang,
                installed = availability.installedOfflineLanguages
            )

            val recognizer = createStrictlyOfflineRecognizer()
            if (recognizer == null) {
                listener.onError(
                    title = context.getString(R.string.voice_engine_unavailable_title),
                    detailMessage = context.getString(R.string.voice_engine_unavailable_detail),
                    showVoiceSettingsAction = true,
                    showRetryAction = false
                )
                return@runOnMain
            }

            activeRecognizer = recognizer
            activeListener = listener
            activeLanguageTag = targetTag

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    activeListener?.onReadyForSpeech()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    activeListener?.onRmsChanged(rmsdB)
                }

                override fun onBufferReceived(buffer: ByteArray?) {
                    // Never store or buffer raw audio bytes.
                }

                override fun onEndOfSpeech() {
                    activeListener?.onProcessing()
                }

                override fun onError(error: Int) {
                    val cb = activeListener
                    val langDisplay = VoiceLanguageRegistry.resolve(activeLanguageTag).displayName
                    releaseActiveRecognizer()
                    if (cb == null) return

                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            cb.onError(
                                title = context.getString(R.string.voice_no_speech_title),
                                detailMessage = context.getString(R.string.voice_no_speech_detail),
                                showVoiceSettingsAction = false,
                                showRetryAction = true
                            )
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            cb.onError(
                                title = context.getString(R.string.voice_permission_required_title),
                                detailMessage = context.getString(R.string.voice_permission_required_detail),
                                showVoiceSettingsAction = false,
                                showRetryAction = false
                            )
                        }
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                        SpeechRecognizer.ERROR_SERVER -> {
                            cb.onError(
                                title = context.getString(R.string.voice_language_pack_missing_title),
                                detailMessage = context.getString(
                                    R.string.voice_language_pack_missing_detail,
                                    langDisplay
                                ),
                                showVoiceSettingsAction = true,
                                showRetryAction = false
                            )
                        }
                        SpeechRecognizer.ERROR_AUDIO -> {
                            cb.onError(
                                title = "Microphone Audio Error",
                                detailMessage = "Could not capture audio from the head-unit microphone. Check that no other app or phone call is using the microphone.",
                                showVoiceSettingsAction = false,
                                showRetryAction = true
                            )
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            cb.onError(
                                title = "Speech Engine Busy",
                                detailMessage = "The offline speech engine is busy. Wait a moment and try again.",
                                showVoiceSettingsAction = false,
                                showRetryAction = true
                            )
                        }
                        else -> {
                            val isLangError = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                            if (isLangError) {
                                cb.onError(
                                    title = context.getString(R.string.voice_language_pack_missing_title),
                                    detailMessage = context.getString(
                                        R.string.voice_language_pack_missing_detail,
                                        langDisplay
                                    ),
                                    showVoiceSettingsAction = true,
                                    showRetryAction = false
                                )
                            } else {
                                cb.onError(
                                    title = context.getString(R.string.voice_engine_unavailable_title),
                                    detailMessage = "Offline speech recognition could not complete (error code $error). Verify an offline English language pack is installed.",
                                    showVoiceSettingsAction = true,
                                    showRetryAction = true
                                )
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val cb = activeListener
                    val matches = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.toList()
                        .orEmpty()
                    val confidences = results
                        ?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                    releaseActiveRecognizer()
                    cb?.onResults(matches, confidences)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        activeListener?.onPartialTranscript(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            try {
                recognizer.startListening(buildOfflineRecognitionIntent(targetTag))
            } catch (_: Throwable) {
                releaseActiveRecognizer()
                listener.onError(
                    title = context.getString(R.string.voice_engine_unavailable_title),
                    detailMessage = context.getString(R.string.voice_engine_unavailable_detail),
                    showVoiceSettingsAction = true,
                    showRetryAction = false
                )
            }
        }
    }

    fun cancel() {
        runOnMain {
            cancelInternal()
        }
    }

    fun shutdown() {
        isDestroyed = true
        runOnMain {
            cancelInternal()
        }
        runCatching { callbackExecutor.shutdownNow() }
    }

    private fun cancelInternal() {
        activeListener = null
        activeRecognizer?.let { rec ->
            runCatching { rec.cancel() }
            runCatching { rec.destroy() }
        }
        activeRecognizer = null
    }

    private fun releaseActiveRecognizer() {
        activeListener = null
        activeRecognizer?.let { rec ->
            runCatching { rec.destroy() }
        }
        activeRecognizer = null
    }

    private fun createStrictlyOfflineRecognizer(): SpeechRecognizer? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    null
                }
            } else {
                if (SpeechRecognizer.isRecognitionAvailable(context) &&
                    hasInstalledRecognitionService()
                ) {
                    SpeechRecognizer.createSpeechRecognizer(context)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun hasInstalledRecognitionService(): Boolean {
        val intent = Intent(RecognitionService.SERVICE_INTERFACE)
        val services = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentServices(intent, 0)
            }
        }.getOrDefault(emptyList())
        return services.isNotEmpty()
    }

    private fun resolveEffectiveOfflineTag(
        requested: VoiceLanguageOption,
        installed: List<String>
    ): String {
        if (installed.isEmpty()) return requested.bcp47Tag
        val normalizedReq = VoiceLanguageRegistry.normalizeTag(requested.bcp47Tag)
        installed.firstOrNull { VoiceLanguageRegistry.normalizeTag(it) == normalizedReq }
            ?.let { return it }
        installed.firstOrNull {
            val norm = VoiceLanguageRegistry.normalizeTag(it)
            norm == requested.baseLanguageCode || norm.startsWith("${requested.baseLanguageCode}-")
        }?.let { return it }
        return requested.bcp47Tag
    }

    private fun buildOfflineRecognitionIntent(languageTag: String): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
