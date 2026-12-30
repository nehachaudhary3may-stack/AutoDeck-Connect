package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Lightweight, 100% offline Vosk two-stage audio engine for AutoDeck's "Creta" wake word.
 *
 * Pipeline design (avoids continuous full-vocabulary LVCSR):
 * - Single synchronized 16kHz PCM16 [AudioRecord] session guarded by [sessionLock].
 * - Stage A (Wake-Word Mode): Low-power RMS energy/VAD gate skips silent cabin frames and
 *   feeds voiced frames into a strictly constrained Vosk grammar recognizer restricted to
 *   "Creta" + narrow phonetic matches + "[unk]".
 * - Stage B (Command Mode): Immediately after wake-word detection (and a brief settle window
 *   after the soft confirmation beep), switches to a constrained AutoDeck command-grammar
 *   Vosk recognizer with automatic silence-end and timeout handling, then returns cleanly
 *   to Stage A.
 * - Live Microphone Test & Wake-Word Test reuse the exact same synchronized audio loop so
 *   only ONE microphone session can ever run at a time.
 * - Zero audio recording storage, zero network transmission, full cleanup on stop/disable.
 */
class VoskWakeWordEngine(context: Context) {

    private val appContext = context.applicationContext
    private val sessionLock = ReentrantLock()
    private val cooldownGate = WakeWordCooldownGate(DEFAULT_WAKE_COOLDOWN_MS)

    private enum class LoopMode {
        STOPPED,
        WAKE_WORD,
        COMMAND_CAPTURE,
        TEST_WAKE_WORD,
        TEST_MIC
    }

    @Volatile
    private var mode: LoopMode = LoopMode.STOPPED

    @Volatile
    private var desiredWakeWordActive: Boolean = false

    @Volatile
    private var pausedForExclusiveMic: Boolean = false

    @Volatile
    private var pausedForVoiceResponseUntilMs: Long = 0L

    @Volatile
    private var activeModelPath: String = ""

    @Volatile
    private var commandLanguageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG

    @Volatile
    private var commandWakeTriggered: Boolean = false

    @Volatile
    private var commandStartElapsedMs: Long = 0L

    @Volatile
    private var commandAudioAcceptAfterMs: Long = 0L

    @Volatile
    private var commandSpeechDetected: Boolean = false

    @Volatile
    private var commandLastVoiceElapsedMs: Long = 0L

    @Volatile
    private var micTestStartElapsedMs: Long = 0L

    @Volatile
    private var micTestPeakLevel: Float = 0f

    @Volatile
    private var wakeTestStartElapsedMs: Long = 0L

    @Volatile
    private var extraCommandPhrases: List<String> = emptyList()

    @Volatile
    private var commandCustomizerConfig: VoiceCommandCustomizerConfig = VoiceCommandCustomizerConfig()

    @Volatile
    private var commandGrammarDirty: Boolean = false

    private var workerThread: Thread? = null
    private var loadedModel: Model? = null
    private var loadedModelPath: String = ""

    private val _engineStatus = MutableStateFlow(WakeWordEngineStatus.OFF)
    val engineStatus: StateFlow<WakeWordEngineStatus> = _engineStatus.asStateFlow()

    private val _statusMessage = MutableStateFlow("Wake word is turned off.")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _liveAudioLevel = MutableStateFlow(0f)
    val liveAudioLevel: StateFlow<Float> = _liveAudioLevel.asStateFlow()

    private val _events = MutableSharedFlow<WakeWordEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<WakeWordEvent> = _events.asSharedFlow()

    init {
        runCatching { LibVosk.setLogLevel(LogLevel.WARNINGS) }
    }

    fun hasMicrophonePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isRunning(): Boolean = mode != LoopMode.STOPPED

    fun updateInstalledAppPhrases(appLabels: Collection<String>) {
        extraCommandPhrases = appLabels
            .asSequence()
            .map { it.trim().lowercase() }
            .filter { it.length in 2..36 && !it.contains('"') }
            .distinct()
            .take(60)
            .map { "open $it" }
            .toList()
        commandGrammarDirty = true
    }

    fun updateCommandCustomizerConfig(config: VoiceCommandCustomizerConfig) {
        val clean = config.sanitized()
        if (clean != commandCustomizerConfig) {
            commandCustomizerConfig = clean
            commandGrammarDirty = true
        }
    }

    fun startWakeWordListening(modelDirPath: String, languageTag: String) {
        sessionLock.withLock {
            commandLanguageTag = languageTag
            activeModelPath = modelDirPath
            desiredWakeWordActive = true
            pausedForExclusiveMic = false

            if (!hasMicrophonePermission()) {
                _engineStatus.value = WakeWordEngineStatus.MISSING_PERMISSION
                _statusMessage.value = "Microphone permission is required for \"Creta\" wake-word detection."
                stopWorkerLocked(releaseModel = false)
                return
            }
            if (modelDirPath.isBlank() || !File(modelDirPath).isDirectory) {
                _engineStatus.value = WakeWordEngineStatus.MISSING_MODEL
                _statusMessage.value = "Import an offline Vosk model (.zip) in Settings to enable \"Creta\"."
                stopWorkerLocked(releaseModel = true)
                return
            }

            if (mode == LoopMode.WAKE_WORD && workerThread?.isAlive == true && loadedModelPath == modelDirPath) {
                _engineStatus.value = WakeWordEngineStatus.LISTENING_FOR_WAKE_WORD
                _statusMessage.value = "Listening locally for \"Creta\" (offline)"
                return
            }

            startWorkerLocked(LoopMode.WAKE_WORD)
        }
    }

    fun startManualVoskCommandCapture(modelDirPath: String, languageTag: String) {
        sessionLock.withLock {
            commandLanguageTag = languageTag
            activeModelPath = modelDirPath
            pausedForExclusiveMic = false

            if (!hasMicrophonePermission()) {
                _events.tryEmit(WakeWordEvent.EngineError("Microphone permission is required."))
                return
            }
            if (modelDirPath.isBlank() || !File(modelDirPath).isDirectory) {
                _events.tryEmit(WakeWordEvent.EngineError("Offline Vosk model is not installed."))
                return
            }

            prepareCommandWindow(wakeTriggered = false, settleDelayMs = 80L)
            if (workerThread?.isAlive == true && loadedModelPath == modelDirPath &&
                (mode == LoopMode.WAKE_WORD || mode == LoopMode.COMMAND_CAPTURE)
            ) {
                mode = LoopMode.COMMAND_CAPTURE
                _engineStatus.value = WakeWordEngineStatus.CAPTURING_COMMAND
                _statusMessage.value = "Listening for voice command…"
                _events.tryEmit(WakeWordEvent.CommandListeningStarted(wakeTriggered = false))
            } else {
                startWorkerLocked(LoopMode.COMMAND_CAPTURE)
            }
        }
    }

    fun startWakeWordTest(modelDirPath: String) {
        sessionLock.withLock {
            activeModelPath = modelDirPath
            if (!hasMicrophonePermission()) {
                _events.tryEmit(WakeWordEvent.EngineError("Grant microphone permission to test \"Creta\"."))
                return
            }
            if (modelDirPath.isBlank() || !File(modelDirPath).isDirectory) {
                _events.tryEmit(WakeWordEvent.EngineError("Import an offline Vosk model first to test \"Creta\"."))
                return
            }
            wakeTestStartElapsedMs = SystemClock.elapsedRealtime()
            cooldownGate.reset()
            startWorkerLocked(LoopMode.TEST_WAKE_WORD)
        }
    }

    fun startMicrophoneTest() {
        sessionLock.withLock {
            if (!hasMicrophonePermission()) {
                _events.tryEmit(WakeWordEvent.EngineError("Grant microphone permission before testing the microphone."))
                return
            }
            micTestStartElapsedMs = SystemClock.elapsedRealtime()
            micTestPeakLevel = 0f
            startWorkerLocked(LoopMode.TEST_MIC)
        }
    }

    fun stopActiveTestOrCommand() {
        sessionLock.withLock {
            if (mode == LoopMode.COMMAND_CAPTURE ||
                mode == LoopMode.TEST_WAKE_WORD ||
                mode == LoopMode.TEST_MIC
            ) {
                if (desiredWakeWordActive && !pausedForExclusiveMic &&
                    hasMicrophonePermission() && activeModelPath.isNotBlank() && File(activeModelPath).isDirectory
                ) {
                    mode = LoopMode.WAKE_WORD
                    _engineStatus.value = WakeWordEngineStatus.LISTENING_FOR_WAKE_WORD
                    _statusMessage.value = "Listening locally for \"Creta\" (offline)"
                    if (workerThread?.isAlive != true) {
                        startWorkerLocked(LoopMode.WAKE_WORD)
                    }
                } else {
                    stopWorkerLocked(releaseModel = false)
                    _engineStatus.value = WakeWordEngineStatus.OFF
                    _statusMessage.value = "Wake word is turned off."
                }
            }
        }
    }

    /**
     * Releases the microphone hardware immediately when another recognizer (such as Android
     * SpeechRecognizer fallback) needs exclusive microphone ownership.
     */
    fun pauseForExclusiveMicrophoneUse() {
        sessionLock.withLock {
            pausedForExclusiveMic = true
            stopWorkerLocked(releaseModel = false)
            if (desiredWakeWordActive) {
                _engineStatus.value = WakeWordEngineStatus.PAUSED_FOR_EXCLUSIVE_MIC
                _statusMessage.value = "Wake word paused while microphone is in use."
            }
        }
    }

    fun resumeFromExclusiveMicrophoneUse() {
        sessionLock.withLock {
            if (!pausedForExclusiveMic) return
            pausedForExclusiveMic = false
            if (desiredWakeWordActive && hasMicrophonePermission() &&
                activeModelPath.isNotBlank() && File(activeModelPath).isDirectory
            ) {
                startWorkerLocked(LoopMode.WAKE_WORD)
            }
        }
    }

    /**
     * Suppresses wake-word input briefly while AutoDeck speaks a TTS confirmation so the
     * head unit's speakers never echo back into the microphone.
     */
    fun suppressWakeDetectionFor(durationMs: Long) {
        val target = SystemClock.elapsedRealtime() + durationMs.coerceIn(0L, 12_000L)
        if (target > pausedForVoiceResponseUntilMs) {
            pausedForVoiceResponseUntilMs = target
        }
    }

    fun stopCompletely(releaseModel: Boolean = true) {
        sessionLock.withLock {
            desiredWakeWordActive = false
            pausedForExclusiveMic = false
            stopWorkerLocked(releaseModel = releaseModel)
            _engineStatus.value = WakeWordEngineStatus.OFF
            _statusMessage.value = "Wake word is turned off."
            _liveAudioLevel.value = 0f
        }
    }

    private fun prepareCommandWindow(wakeTriggered: Boolean, settleDelayMs: Long) {
        val now = SystemClock.elapsedRealtime()
        commandWakeTriggered = wakeTriggered
        commandStartElapsedMs = now
        commandAudioAcceptAfterMs = now + settleDelayMs
        commandSpeechDetected = false
        commandLastVoiceElapsedMs = now
    }

    private fun startWorkerLocked(targetMode: LoopMode) {
        stopWorkerLocked(releaseModel = false)
        mode = targetMode
        val thread = Thread({ runAudioLoop(targetMode) }, "autodeck-vosk-audio").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
        }
        workerThread = thread
        thread.start()
    }

    private fun stopWorkerLocked(releaseModel: Boolean) {
        mode = LoopMode.STOPPED
        val thread = workerThread
        workerThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            thread.interrupt()
            runCatching { thread.join(900L) }
        }
        if (releaseModel) {
            runCatching { loadedModel?.close() }
            loadedModel = null
            loadedModelPath = ""
        }
        _liveAudioLevel.value = 0f
    }

    @SuppressLint("MissingPermission")
    private fun runAudioLoop(initialMode: LoopMode) {
        var audioRecord: AudioRecord? = null
        var wakeRecognizer: Recognizer? = null
        var commandRecognizer: Recognizer? = null

        try {
            val needsVosk = initialMode != LoopMode.TEST_MIC
            val model: Model? = if (needsVosk) {
                ensureModelLoaded(activeModelPath)
            } else {
                null
            }

            if (needsVosk && model == null) {
                if (mode != LoopMode.STOPPED) {
                    _engineStatus.value = WakeWordEngineStatus.ERROR
                    _statusMessage.value = "Failed to load local Vosk model. Please re-import a valid model ZIP."
                    _events.tryEmit(WakeWordEvent.EngineError("Unable to load local Vosk language model."))
                    mode = LoopMode.STOPPED
                }
                return
            }

            if (model != null) {
                wakeRecognizer = Recognizer(
                    model,
                    SAMPLE_RATE_HZ.toFloat(),
                    CretaWakeWordMatcher.wakeWordGrammarJson
                )
                commandRecognizer = Recognizer(
                    model,
                    SAMPLE_RATE_HZ.toFloat(),
                    CretaWakeWordMatcher.buildCommandGrammarJson(
                        languageTag = commandLanguageTag,
                        extraCommandPhrases = extraCommandPhrases,
                        customizerConfig = commandCustomizerConfig
                    )
                )
                commandGrammarDirty = false
            }

            audioRecord = createHeadUnitAudioRecord()
            if (audioRecord == null) {
                _engineStatus.value = WakeWordEngineStatus.ERROR
                _statusMessage.value = "Unable to open head-unit microphone (16 kHz PCM)."
                _events.tryEmit(WakeWordEvent.EngineError("Unable to initialize Android microphone input."))
                mode = LoopMode.STOPPED
                return
            }

            audioRecord.startRecording()

            when (mode) {
                LoopMode.WAKE_WORD -> {
                    _engineStatus.value = WakeWordEngineStatus.LISTENING_FOR_WAKE_WORD
                    _statusMessage.value = "Listening locally for \"Creta\" (offline)"
                }
                LoopMode.COMMAND_CAPTURE -> {
                    _engineStatus.value = WakeWordEngineStatus.CAPTURING_COMMAND
                    _statusMessage.value = "Listening for voice command…"
                    _events.tryEmit(WakeWordEvent.CommandListeningStarted(wakeTriggered = commandWakeTriggered))
                }
                LoopMode.TEST_WAKE_WORD -> {
                    _engineStatus.value = WakeWordEngineStatus.TESTING_WAKE_WORD
                    _statusMessage.value = "Say \"Creta\" now to verify offline wake-word detection…"
                }
                LoopMode.TEST_MIC -> {
                    _engineStatus.value = WakeWordEngineStatus.PAUSED_FOR_EXCLUSIVE_MIC
                    _statusMessage.value = "Testing microphone input…"
                }
                LoopMode.STOPPED -> return
            }

            val pcmBuffer = ShortArray(FRAME_SAMPLES)
            var lastVadVoiceElapsedMs = 0L
            var activeModeTracker = mode

            while (mode != LoopMode.STOPPED && !Thread.currentThread().isInterrupted) {
                val readCount = audioRecord.read(pcmBuffer, 0, pcmBuffer.size)
                if (readCount <= 0) {
                    if (readCount == AudioRecord.ERROR_INVALID_OPERATION ||
                        readCount == AudioRecord.ERROR_BAD_VALUE ||
                        readCount == AudioRecord.ERROR_DEAD_OBJECT
                    ) {
                        break
                    }
                    continue
                }

                val nowMs = SystemClock.elapsedRealtime()
                val rms = computeRms(pcmBuffer, readCount)
                val normalizedLevel = normalizeRmsLevel(rms)
                _liveAudioLevel.value = normalizedLevel

                val currentMode = mode
                if (currentMode != activeModeTracker) {
                    activeModeTracker = currentMode
                    wakeRecognizer?.reset()
                    commandRecognizer?.reset()
                }

                // Safely rebuild only Stage-B command recognizer when custom commands change
                // so the "Creta" Stage-A wake-word detector stays uninterrupted.
                if (commandGrammarDirty && model != null && currentMode != LoopMode.COMMAND_CAPTURE) {
                    commandGrammarDirty = false
                    runCatching {
                        val rebuilt = Recognizer(
                            model,
                            SAMPLE_RATE_HZ.toFloat(),
                            CretaWakeWordMatcher.buildCommandGrammarJson(
                                languageTag = commandLanguageTag,
                                extraCommandPhrases = extraCommandPhrases,
                                customizerConfig = commandCustomizerConfig
                            )
                        )
                        runCatching { commandRecognizer?.close() }
                        commandRecognizer = rebuilt
                    }.onFailure { ex ->
                        Log.w(TAG, "Unable to refresh Stage-B command grammar: ${ex.message}")
                    }
                }

                when (currentMode) {
                    LoopMode.TEST_MIC -> {
                        if (normalizedLevel > micTestPeakLevel) {
                            micTestPeakLevel = normalizedLevel
                        }
                        if (nowMs - micTestStartElapsedMs >= MIC_TEST_DURATION_MS) {
                            finishTestAndRestoreWakeMode()
                        }
                    }

                    LoopMode.WAKE_WORD,
                    LoopMode.TEST_WAKE_WORD -> {
                        val isTest = currentMode == LoopMode.TEST_WAKE_WORD
                        if (isTest && nowMs - wakeTestStartElapsedMs >= WAKE_TEST_TIMEOUT_MS) {
                            _events.tryEmit(
                                WakeWordEvent.EngineError(
                                    "Did not hear \"Creta\" within 10 seconds. Check microphone level and try again."
                                )
                            )
                            finishTestAndRestoreWakeMode()
                            continue
                        }

                        // Skip decoding during TTS response echo-suppression window
                        if (!isTest && nowMs < pausedForVoiceResponseUntilMs) {
                            continue
                        }

                        // Low-power RMS VAD gate: only decode voiced audio + short hangover tail
                        val isVoiced = rms >= VAD_RMS_THRESHOLD
                        if (isVoiced) {
                            lastVadVoiceElapsedMs = nowMs
                        }
                        val withinHangover = (nowMs - lastVadVoiceElapsedMs) <= VAD_HANGOVER_MS
                        if (!isVoiced && !withinHangover) {
                            continue
                        }

                        val recognizer = wakeRecognizer ?: continue
                        val finalized = recognizer.acceptWaveForm(pcmBuffer, readCount)
                        val rawJson = if (finalized) recognizer.result else recognizer.partialResult
                        val hypothesis = CretaWakeWordMatcher.extractTextFromVoskJson(rawJson)
                        val matchedPhrase = CretaWakeWordMatcher.matchWakeWord(hypothesis)

                        if (matchedPhrase != null && cooldownGate.tryAcquire()) {
                            recognizer.reset()
                            if (isTest) {
                                _events.tryEmit(WakeWordEvent.WakeWordTestDetected(matchedPhrase))
                                finishTestAndRestoreWakeMode()
                            } else {
                                commandRecognizer?.reset()
                                prepareCommandWindow(
                                    wakeTriggered = true,
                                    settleDelayMs = POST_BEEP_SETTLE_MS
                                )
                                mode = LoopMode.COMMAND_CAPTURE
                                activeModeTracker = LoopMode.COMMAND_CAPTURE
                                _engineStatus.value = WakeWordEngineStatus.CAPTURING_COMMAND
                                _statusMessage.value = "\"Creta\" detected — listening for command…"
                                _events.tryEmit(WakeWordEvent.WakeWordDetected(matchedPhrase))
                                _events.tryEmit(WakeWordEvent.CommandListeningStarted(wakeTriggered = true))
                            }
                        }
                    }

                    LoopMode.COMMAND_CAPTURE -> {
                        val cmdRec = commandRecognizer ?: continue

                        // Let the soft confirmation chime settle before feeding frames into Stage B
                        if (nowMs < commandAudioAcceptAfterMs) {
                            continue
                        }

                        val rmsDb = rmsToDecibels(rms)
                        _events.tryEmit(WakeWordEvent.CommandRmsUpdated(rmsDb))

                        if (rms >= COMMAND_VOICE_RMS_THRESHOLD) {
                            commandSpeechDetected = true
                            commandLastVoiceElapsedMs = nowMs
                        }

                        val finalized = cmdRec.acceptWaveForm(pcmBuffer, readCount)
                        if (finalized) {
                            val transcript = CretaWakeWordMatcher.cleanCommandTranscript(
                                CretaWakeWordMatcher.extractTextFromVoskJson(cmdRec.result)
                            )
                            if (transcript.isNotBlank()) {
                                completeCommandCapture(transcript)
                                cmdRec.reset()
                                continue
                            }
                        } else {
                            val partial = CretaWakeWordMatcher.cleanCommandTranscript(
                                CretaWakeWordMatcher.extractTextFromVoskJson(cmdRec.partialResult)
                            )
                            if (partial.isNotBlank()) {
                                commandSpeechDetected = true
                                commandLastVoiceElapsedMs = nowMs
                                _events.tryEmit(WakeWordEvent.CommandPartialResult(partial))
                            }
                        }

                        val elapsedSinceStart = nowMs - commandStartElapsedMs
                        val silenceAfterSpeech = nowMs - commandLastVoiceElapsedMs
                        val speechEndedNaturally =
                            commandSpeechDetected && silenceAfterSpeech >= COMMAND_SILENCE_END_MS
                        val timedOut = elapsedSinceStart >= COMMAND_MAX_LISTEN_MS

                        if (speechEndedNaturally || timedOut) {
                            val finalText = CretaWakeWordMatcher.cleanCommandTranscript(
                                CretaWakeWordMatcher.extractTextFromVoskJson(cmdRec.finalResult)
                            )
                            cmdRec.reset()
                            if (finalText.isNotBlank()) {
                                completeCommandCapture(finalText)
                            } else {
                                val wasWake = commandWakeTriggered
                                transitionAfterCommand()
                                _events.tryEmit(WakeWordEvent.CommandTimeout(wakeTriggered = wasWake))
                            }
                        }
                    }

                    LoopMode.STOPPED -> break
                }
            }
        } catch (t: Throwable) {
            if (mode != LoopMode.STOPPED) {
                Log.w(TAG, "Vosk wake-word audio loop terminated: ${t.message}")
                _engineStatus.value = WakeWordEngineStatus.ERROR
                _statusMessage.value = t.localizedMessage ?: "Offline voice engine encountered an error."
                _events.tryEmit(
                    WakeWordEvent.EngineError(
                        t.localizedMessage ?: "Offline voice engine stopped unexpectedly."
                    )
                )
                mode = LoopMode.STOPPED
            }
        } finally {
            runCatching {
                if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            }
            runCatching { audioRecord?.release() }
            runCatching { wakeRecognizer?.close() }
            runCatching { commandRecognizer?.close() }
            _liveAudioLevel.value = 0f
        }
    }

    private fun completeCommandCapture(transcript: String) {
        val wasWake = commandWakeTriggered
        transitionAfterCommand()
        _events.tryEmit(
            WakeWordEvent.CommandFinalResult(
                transcript = transcript,
                wakeTriggered = wasWake
            )
        )
    }

    private fun transitionAfterCommand() {
        if (desiredWakeWordActive && !pausedForExclusiveMic) {
            mode = LoopMode.WAKE_WORD
            _engineStatus.value = WakeWordEngineStatus.LISTENING_FOR_WAKE_WORD
            _statusMessage.value = "Listening locally for \"Creta\" (offline)"
        } else {
            mode = LoopMode.STOPPED
            _engineStatus.value = WakeWordEngineStatus.OFF
            _statusMessage.value = "Wake word is turned off."
        }
    }

    private fun finishTestAndRestoreWakeMode() {
        if (desiredWakeWordActive && !pausedForExclusiveMic &&
            activeModelPath.isNotBlank() && File(activeModelPath).isDirectory
        ) {
            mode = LoopMode.WAKE_WORD
            _engineStatus.value = WakeWordEngineStatus.LISTENING_FOR_WAKE_WORD
            _statusMessage.value = "Listening locally for \"Creta\" (offline)"
        } else {
            mode = LoopMode.STOPPED
            _engineStatus.value = WakeWordEngineStatus.OFF
            _statusMessage.value = "Wake word is turned off."
        }
    }

    private fun ensureModelLoaded(path: String): Model? {
        if (path.isBlank() || !File(path).isDirectory) return null
        loadedModel?.let { existing ->
            if (loadedModelPath == path) return existing
            runCatching { existing.close() }
            loadedModel = null
            loadedModelPath = ""
        }
        _engineStatus.value = WakeWordEngineStatus.LOADING_MODEL
        _statusMessage.value = "Loading offline Vosk voice model…"
        return runCatching {
            val created = Model(path)
            loadedModel = created
            loadedModelPath = path
            created
        }.getOrElse { ex ->
            Log.e(TAG, "Failed to load Vosk model from $path", ex)
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun createHeadUnitAudioRecord(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null
        val bufferSize = maxOf(minBuf * 2, FRAME_SAMPLES * 4)

        val candidateSources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in candidateSources) {
            val record = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull()
            if (record != null && record.state == AudioRecord.STATE_INITIALIZED) {
                return record
            }
            runCatching { record?.release() }
        }
        return null
    }

    companion object {
        private const val TAG = "VoskWakeWordEngine"
        private const val SAMPLE_RATE_HZ = 16_000
        private const val FRAME_SAMPLES = 1_600 // 100ms chunks at 16 kHz

        private const val VAD_RMS_THRESHOLD = 175.0
        private const val COMMAND_VOICE_RMS_THRESHOLD = 210.0
        private const val VAD_HANGOVER_MS = 950L
        private const val DEFAULT_WAKE_COOLDOWN_MS = 2_200L
        private const val POST_BEEP_SETTLE_MS = 280L
        private const val COMMAND_SILENCE_END_MS = 1_350L
        private const val COMMAND_MAX_LISTEN_MS = 6_500L
        private const val MIC_TEST_DURATION_MS = 5_000L
        private const val WAKE_TEST_TIMEOUT_MS = 10_000L

        internal fun computeRms(samples: ShortArray, count: Int): Double {
            if (count <= 0) return 0.0
            var sumSq = 0.0
            for (i in 0 until count) {
                val s = samples[i].toDouble()
                sumSq += s * s
            }
            return sqrt(sumSq / count.toDouble())
        }

        internal fun normalizeRmsLevel(rms: Double): Float {
            if (rms <= 15.0) return 0f
            return ((rms - 15.0) / 3800.0).toFloat().coerceIn(0f, 1f)
        }

        internal fun rmsToDecibels(rms: Double): Float {
            if (rms <= 1.0) return -2f
            val db = 20.0 * log10(rms / 32768.0)
            // Map typical speech (-45dB..-5dB) cleanly into SpeechRecognizer-like [-2f..10f] range
            return (((db + 50.0) / 45.0) * 12.0 - 2.0).toFloat().coerceIn(-2f, 10f)
        }
    }
}
