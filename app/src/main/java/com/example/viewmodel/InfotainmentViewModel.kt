package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.AndroidAudioEffectEngine
import com.example.audio.BassModePreset
import com.example.audio.ConcertSpacePreset
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerDspMath
import com.example.audio.EqualizerUiState
import com.example.audio.SoundPreset
import com.example.connectivity.ActiveCallState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivityActionResult
import com.example.connectivity.ConnectivityCoordinator
import com.example.connectivity.ConnectivitySection
import com.example.connectivity.ContactsUiState
import com.example.connectivity.RecentCallsUiState
import com.example.data.LauncherPreferences
import com.example.data.LauncherPreferencesRepository
import com.example.data.ResolvedVideoSource
import com.example.data.ShortcutSlot
import com.example.data.VideoImportResult
import com.example.data.VideoScaleMode
import com.example.data.WelcomeTriggerReason
import com.example.data.WelcomeVideoSource
import com.example.launcher.AppLauncherRepository
import com.example.launcher.HomePage2TileId
import com.example.launcher.InstalledApp
import com.example.launcher.LaunchResult
import com.example.launcher.PackageChangeMonitor
import com.example.media.AutoDeckNotificationListenerService
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.UsbMusicEngine
import com.example.music.UsbMusicUiState
import com.example.notifications.SmartNotificationEngine
import com.example.notifications.SmartNotificationUiState
import com.example.startup.AndroidSystemClockProvider
import com.example.startup.DirectBootFlagStore
import com.example.startup.PlayableVideoCandidate
import com.example.startup.StartupVoiceAnnouncer
import com.example.startup.WelcomeTriggerDecision
import com.example.startup.WelcomeTriggerEngine
import com.example.system.MediaVolumeController
import com.example.system.SystemStatusMonitor
import com.example.system.SystemStatusState
import com.example.system.UiSoundEngine
import com.example.system.VolumeUiState
import com.example.voice.OfflineRecognitionStatus
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.OfflineVoiceRecognizer
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceLanguageRegistry
import com.example.voice.VoiceParseResult
import com.example.voice.VoiceSessionState
import com.example.voice.VoskModelImportResult
import com.example.voice.VoskModelManager
import com.example.voice.WakeWordEngineStatus
import com.example.voice.WakeWordEvent
import com.example.voice.WakeWordServiceCoordinator
import com.example.voice.WakeWordUiState
import com.example.ui.icons.AutoDeckIconBitmapCache
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Strict 4-stage AutoDeck startup sequence:
 * Stage 1 (HyundaiWelcome) -> Stage 2 (WelcomeAnimation) -> Stage 3 (SafetyReminder, if enabled) -> Stage 4 (Home).
 */
sealed interface StartupSequenceState {
    data object Home : StartupSequenceState

    data class HyundaiWelcome(
        val driverName: String,
        val reason: WelcomeTriggerReason,
        val announcementEnabled: Boolean,
        val sequenceId: Long
    ) : StartupSequenceState

    data class WelcomeAnimation(
        val candidates: List<PlayableVideoCandidate>,
        val activeIndex: Int = 0,
        val reason: WelcomeTriggerReason,
        val scaleMode: VideoScaleMode,
        val muted: Boolean,
        val sequenceId: Long,
        val continueToStage3OnFinish: Boolean = true
    ) : StartupSequenceState {
        val activeCandidate: PlayableVideoCandidate
            get() = candidates[activeIndex.coerceIn(0, candidates.lastIndex)]
        val uri: Uri get() = activeCandidate.uri
        val displayName: String get() = activeCandidate.displayName
    }

    data class SafetyReminder(
        val voiceEnabled: Boolean,
        val isSpeakingAloud: Boolean,
        val reason: WelcomeTriggerReason,
        val sequenceId: Long
    ) : StartupSequenceState
}

sealed interface SnackbarAction {
    data class AssignSlot(val slot: ShortcutSlot) : SnackbarAction
    data object OpenLauncherSettings : SnackbarAction
}

data class LauncherSnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val action: SnackbarAction? = null
)

sealed interface VoiceNavigationEvent {
    data object GoHome : VoiceNavigationEvent
    data object OpenAppDrawer : VoiceNavigationEvent
    data object OpenAutoDeckSettings : VoiceNavigationEvent
}

class InfotainmentViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferencesRepository = LauncherPreferencesRepository(appContext)
    private val appLauncherRepository = AppLauncherRepository(appContext)
    private val mediaSessionBridge = MediaSessionBridge(appContext)
    private val systemStatusMonitor = SystemStatusMonitor(appContext)
    private val volumeController = MediaVolumeController(appContext)
    private val uiSoundEngine = UiSoundEngine()
    private val startupVoiceAnnouncer = StartupVoiceAnnouncer(appContext)
    private val offlineVoiceRecognizer = OfflineVoiceRecognizer(appContext)
    private val voskModelManager = VoskModelManager(appContext)
    private val wakeWordEngine = WakeWordServiceCoordinator.engine(appContext)
    private val triggerEngine = WelcomeTriggerEngine(AndroidSystemClockProvider(appContext))
    private val audioEffectEngine = AndroidAudioEffectEngine(appContext)
    val usbMusicEngine: UsbMusicEngine = UsbMusicEngine.getInstance(appContext)
    val connectivity = ConnectivityCoordinator(appContext, viewModelScope)

    val preferences: StateFlow<LauncherPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = LauncherPreferences()
        )

    val usbMusicState: StateFlow<UsbMusicUiState> = usbMusicEngine.uiState

    /**
     * Pure external MediaSession stream (Bluetooth A2DP/AVRCP, Android Auto, Apple CarPlay).
     * Kept strictly separate from native USB Music so both players coexist cleanly.
     */
    val externalMediaState: StateFlow<MediaUiState> = mediaSessionBridge.state

    val mediaState: StateFlow<MediaUiState> = combine(
        mediaSessionBridge.state,
        usbMusicEngine.uiState
    ) { external, usb ->
        val pb = usb.playback
        val usbTrack = pb.currentTrack
        val externalActivelyPlaying = external.isPlaying &&
            external.activePackageName.isNotBlank() &&
            external.activePackageName != appContext.packageName
        if (usbTrack != null && (pb.isPlaying || !externalActivelyPlaying)) {
            MediaUiState(
                hasNotificationAccess = true,
                isActiveSession = true,
                trackTitle = usbTrack.title,
                artistName = usbTrack.artist,
                albumArt = pb.currentArtwork,
                isPlaying = pb.isPlaying,
                positionMs = pb.positionMs,
                durationMs = pb.durationMs.coerceAtLeast(usbTrack.durationMs),
                shuffleEnabled = pb.shuffleEnabled,
                repeatMode = pb.repeatMode,
                activePackageName = appContext.packageName,
                activeAppLabel = if (usbTrack.isDemoTrack) "Demo Music" else "USB Music"
            )
        } else {
            external
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MediaUiState()
    )
    val systemStatus: StateFlow<SystemStatusState> = systemStatusMonitor.state
    val volumeState: StateFlow<VolumeUiState> = volumeController.state
    val equalizerState: StateFlow<EqualizerUiState> = audioEffectEngine.state
    val bluetoothState: StateFlow<BluetoothConnectivityState> = connectivity.bluetoothState
    val activeCallState: StateFlow<ActiveCallState> = connectivity.activeCallState
    val contactsState: StateFlow<ContactsUiState> = connectivity.contactsState
    val recentCallsState: StateFlow<RecentCallsUiState> = connectivity.recentCallsState
    val hasPhonePermission: StateFlow<Boolean> = connectivity.hasPhonePermission

    val smartNotifications: StateFlow<SmartNotificationUiState> = combine(
        preferences,
        mediaState,
        AutoDeckNotificationListenerService.activeNotificationsFlow
    ) { prefs, media, rawList ->
        val filtered = SmartNotificationEngine.filterNotifications(
            raw = rawList,
            selfPackageName = appContext.packageName,
            allowAllApps = prefs.notificationFilterAllApps,
            allowedPackages = prefs.notificationAllowedPackages
        )
        SmartNotificationUiState(
            isEnabled = prefs.notificationPanelEnabled,
            hasNotificationAccess = media.hasNotificationAccess,
            hideSensitivePreviews = prefs.hideSensitiveNotificationPreviews,
            allowAllApps = prefs.notificationFilterAllApps,
            allowedPackages = prefs.notificationAllowedPackages,
            visibleNotifications = filtered,
            rawNotificationCount = rawList.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SmartNotificationUiState()
    )

    private val _isAmbientModeActive = MutableStateFlow(false)
    val isAmbientModeActive: StateFlow<Boolean> = _isAmbientModeActive.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val packageChangeMonitor = PackageChangeMonitor(appContext) {
        AutoDeckIconBitmapCache.clear()
        refreshInstalledApps()
    }

    private val _isDefaultHomeLauncher = MutableStateFlow(false)
    val isDefaultHomeLauncher: StateFlow<Boolean> = _isDefaultHomeLauncher.asStateFlow()

    private val _startupSequenceState =
        MutableStateFlow<StartupSequenceState>(StartupSequenceState.Home)
    val startupSequenceState: StateFlow<StartupSequenceState> = _startupSequenceState.asStateFlow()

    private val _isImportingVideo = MutableStateFlow(false)
    val isImportingVideo: StateFlow<Boolean> = _isImportingVideo.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<LauncherSnackbarEvent>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<LauncherSnackbarEvent> = _snackbarEvents.asSharedFlow()

    private val _voiceAvailability = MutableStateFlow(OfflineVoiceAvailability())
    val voiceAvailability: StateFlow<OfflineVoiceAvailability> = _voiceAvailability.asStateFlow()

    private val _voiceSessionState = MutableStateFlow<VoiceSessionState>(VoiceSessionState.Idle)
    val voiceSessionState: StateFlow<VoiceSessionState> = _voiceSessionState.asStateFlow()

    private val _voiceNavigationEvents = MutableSharedFlow<VoiceNavigationEvent>(extraBufferCapacity = 4)
    val voiceNavigationEvents: SharedFlow<VoiceNavigationEvent> = _voiceNavigationEvents.asSharedFlow()

    private val _wakeWordUiState = MutableStateFlow(WakeWordUiState())
    val wakeWordUiState: StateFlow<WakeWordUiState> = _wakeWordUiState.asStateFlow()

    private var isForegroundActive = false
    private var isEvaluatingStartup = false
    private var activeSequenceId = 0L
    private var stageCoordinatorJob: Job? = null
    private var voiceAutoDismissJob: Job? = null
    private var micTestTimeoutJob: Job? = null
    private var lastVoiceLanguageChecked: String? = null
    private var activeVoskTestMode: Boolean = false
    private var voiceResponseCounter: Long = 0L

    init {
        systemStatusMonitor.start()
        volumeController.start()
        mediaSessionBridge.start()
        packageChangeMonitor.start()
        audioEffectEngine.startMonitoring()
        usbMusicEngine.initializeIfNeeded()
        connectivity.start()
        observeWakeWordEngine()
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                uiSoundEngine.updateSettings(
                    enabled = prefs.uiSoundsEnabled,
                    volumePercent = prefs.uiSoundVolumePercent
                )
                audioEffectEngine.updateConfig(
                    config = prefs.equalizerConfig,
                    customProfiles = prefs.customEqualizerProfiles
                )
                if (lastVoiceLanguageChecked != prefs.voiceLanguageTag) {
                    lastVoiceLanguageChecked = prefs.voiceLanguageTag
                    refreshVoiceAvailability(prefs.voiceLanguageTag)
                }
                if (isForegroundActive) {
                    syncWakeWordService(prefs)
                }
            }
        }
        viewModelScope.launch {
            mediaSessionBridge.state.collect { media ->
                audioEffectEngine.updateMediaContext(
                    isPlaying = media.isPlaying,
                    activePackageName = media.activePackageName
                )
            }
        }
        viewModelScope.launch {
            usbMusicEngine.uiState.collect { usb ->
                audioEffectEngine.updateNativeMusicSession(
                    sessionId = usb.playback.audioSessionId,
                    isPlaying = usb.playback.isPlaying
                )
            }
        }
        viewModelScope.launch {
            refreshVoskModelInfo()
        }
        viewModelScope.launch {
            preferencesRepository.ensureBundledMetadataPopulated()
        }
        viewModelScope.launch {
            // Defer TTS binder warm-up slightly past the first frame so it never stalls SurfaceSyncGroup.
            delay(400L)
            startupVoiceAnnouncer.warmUp()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                mediaSessionBridge.tickPosition()
                audioEffectEngine.syncEngineState()
                connectivity.tick()
            }
        }
    }

    fun onActivityStarted() {
        isForegroundActive = true
        refreshAppsAndSystemFlags()
        systemStatusMonitor.refreshConnectivitySnapshot()
        connectivity.refreshPermissionsAndSnapshots()
        volumeController.refresh()
        mediaSessionBridge.start()
        audioEffectEngine.startMonitoring()
        usbMusicEngine.refreshDetectedVolumesOnly()
        AutoDeckNotificationListenerService.refreshFromSystem()
        refreshVoiceAvailability()
        viewModelScope.launch {
            refreshVoskModelInfo()
            syncWakeWordService(preferencesRepository.currentPreferences())
        }
        evaluateWelcomeTrigger()
    }

    fun onActivityStopped() {
        isForegroundActive = false
        stopMicrophoneOrWakeWordTest()
        cancelVoiceSession()
        if (!usbMusicEngine.uiState.value.playback.isPlaying) {
            audioEffectEngine.stopMonitoring()
        }
        DirectBootFlagStore.recordLastAwakeCheckpoint(
            context = appContext,
            elapsedMs = SystemClock.elapsedRealtime(),
            uptimeMs = SystemClock.uptimeMillis()
        )
    }

    fun onScreenOff() {
        val elapsedMs = triggerEngine.onScreenOff()
        DirectBootFlagStore.recordScreenOff(appContext, elapsedMs)
        DirectBootFlagStore.recordLastAwakeCheckpoint(
            context = appContext,
            elapsedMs = elapsedMs,
            uptimeMs = SystemClock.uptimeMillis()
        )
    }

    fun onScreenOn() {
        viewModelScope.launch {
            val prefs = preferencesRepository.currentPreferences()
            val persistedScreenOff = DirectBootFlagStore.readScreenOffElapsedMs(appContext)
            val wakeArmedAt = triggerEngine.onScreenOn(
                prefs = prefs,
                persistedScreenOffElapsedMs = persistedScreenOff
            )
            DirectBootFlagStore.clearScreenOff(appContext)
            if (wakeArmedAt != null) {
                // Persist pending wake timestamp for Tier-3 fallback if another app was on top
                preferencesRepository.recordPendingWake(wakeArmedAt)
                if (isForegroundActive) {
                    evaluateWelcomeTrigger()
                }
            }
        }
    }

    fun refreshAppsAndSystemFlags() {
        viewModelScope.launch {
            val defaultHome = withContext(Dispatchers.IO) {
                appLauncherRepository.isDefaultHomeLauncher()
            }
            _isDefaultHomeLauncher.value = defaultHome
        }
        mediaSessionBridge.refreshSessions()
        refreshInstalledApps()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val loaded = appLauncherRepository.loadInstalledApps()
            _installedApps.value = loaded
            _isLoadingApps.value = false
        }
    }

    private fun evaluateWelcomeTrigger() {
        if (_startupSequenceState.value !is StartupSequenceState.Home || isEvaluatingStartup) return
        isEvaluatingStartup = true
        viewModelScope.launch {
            try {
                val prefs = preferencesRepository.currentPreferences()
                val hasDirectBoot = DirectBootFlagStore.hasPendingBoot(appContext)
                val persistedScreenOff = DirectBootFlagStore.readScreenOffElapsedMs(appContext)
                val lastAwakeCheckpoint = DirectBootFlagStore.readLastAwakeCheckpoint(appContext)
                val lastExternalAppLaunch = DirectBootFlagStore.readExternalAppLaunchElapsedMs(appContext)

                val decision = triggerEngine.evaluateOnForeground(
                    prefs = prefs,
                    hasDirectBootFlag = hasDirectBoot,
                    persistedScreenOffElapsedMs = persistedScreenOff,
                    lastAwakeCheckpoint = lastAwakeCheckpoint,
                    lastExternalAppLaunchElapsedMs = lastExternalAppLaunch
                )

                // Clear one-shot sleep/app-return markers and refresh awake checkpoint now that we are foreground.
                DirectBootFlagStore.clearScreenOff(appContext)
                DirectBootFlagStore.clearExternalAppLaunch(appContext)
                DirectBootFlagStore.recordLastAwakeCheckpoint(
                    context = appContext,
                    elapsedMs = SystemClock.elapsedRealtime(),
                    uptimeMs = SystemClock.uptimeMillis()
                )

                when (decision) {
                    is WelcomeTriggerDecision.Play -> {
                        beginFourStageStartupSequence(prefs, decision.reason)
                    }
                    WelcomeTriggerDecision.Skip -> {
                        if (prefs.pendingWakeTimestampMs > 0L) {
                            preferencesRepository.clearPendingWake()
                        }
                    }
                }
            } finally {
                isEvaluatingStartup = false
            }
        }
    }

    /**
     * Previews the complete 4-stage Hyundai startup sequence from AutoDeck Settings:
     * Stage 1 (Hyundai Welcome) -> Stage 2 (Welcome Animation) -> Stage 3 (Safety Reminder) -> Stage 4 (Home).
     */
    fun previewStartupSequence() {
        viewModelScope.launch {
            val prefs = preferencesRepository.currentPreferences()
            beginFourStageStartupSequence(prefs, WelcomeTriggerReason.MANUAL_PREVIEW)
        }
    }

    /**
     * Previews only Stage 2 (Welcome Animation) directly from Custom Welcome Video settings.
     */
    fun previewWelcomeVideo() {
        viewModelScope.launch {
            val prefs = preferencesRepository.currentPreferences()
            stageCoordinatorJob?.cancel()
            startupVoiceAnnouncer.stop()
            activeSequenceId += 1L
            val seqId = activeSequenceId
            when (val resolved = preferencesRepository.resolvePlayableVideoSource(prefs)) {
                is ResolvedVideoSource.Valid -> {
                    _startupSequenceState.value = StartupSequenceState.WelcomeAnimation(
                        candidates = resolved.candidates,
                        activeIndex = 0,
                        reason = WelcomeTriggerReason.MANUAL_PREVIEW,
                        scaleMode = prefs.scaleMode,
                        muted = prefs.muted,
                        sequenceId = seqId,
                        continueToStage3OnFinish = false
                    )
                }
                is ResolvedVideoSource.Incompatible -> {
                    _startupSequenceState.value = StartupSequenceState.Home
                    emitIncompatibleWarningOnce(
                        prefs = prefs,
                        warningKey = resolved.warningKey,
                        message = appContext.getString(R.string.welcome_video_error_fallback, resolved.reason),
                        reason = WelcomeTriggerReason.MANUAL_PREVIEW
                    )
                }
                is ResolvedVideoSource.Missing -> {
                    _startupSequenceState.value = StartupSequenceState.Home
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(
                            message = appContext.getString(R.string.welcome_video_missing_fallback),
                            actionLabel = appContext.getString(R.string.action_open_settings),
                            action = SnackbarAction.OpenLauncherSettings
                        )
                    )
                }
            }
        }
    }

    /**
     * STAGE 1 — HYUNDAI WELCOME SCREEN
     * Displays the personalized Hyundai welcome screen first (without any safety warning),
     * optionally speaks the personalized driver greeting once if enabled, and transitions cleanly
     * into Stage 2 (Welcome Animation) after finishing naturally.
     */
    private suspend fun beginFourStageStartupSequence(
        prefs: LauncherPreferences,
        reason: WelcomeTriggerReason
    ) {
        // Atomically consume boot/wake triggers before Stage 1 starts to prevent repeat loops
        if (reason != WelcomeTriggerReason.MANUAL_PREVIEW) {
            val snapshot = triggerEngine.consumeAndSnapshotBoot()
            preferencesRepository.markWelcomePlaybackConsumed(snapshot)
        }

        stageCoordinatorJob?.cancel()
        startupVoiceAnnouncer.stop()
        _isAmbientModeActive.value = false

        activeSequenceId += 1L
        val seqId = activeSequenceId

        _startupSequenceState.value = StartupSequenceState.HyundaiWelcome(
            driverName = prefs.driverName,
            reason = reason,
            announcementEnabled = prefs.welcomeAnnouncementEnabled,
            sequenceId = seqId
        )

        stageCoordinatorJob = viewModelScope.launch {
            val minVisualHoldMs = STAGE_1_MIN_DISPLAY_MS
            val startedAt = System.currentTimeMillis()

            if (prefs.welcomeAnnouncementEnabled) {
                val speechDone = CompletableDeferred<Unit>()
                val greetingText = StartupVoiceAnnouncer.buildDriverWelcomeSpeech(prefs.driverName)
                startupVoiceAnnouncer.speak(
                    text = greetingText,
                    utteranceId = "autodeck_stage1_$seqId",
                    onCompleted = { speechDone.complete(Unit) }
                )
                withTimeoutOrNull(STAGE_1_TTS_TIMEOUT_MS) {
                    speechDone.await()
                }
                // Ensure the full Hyundai fade-in visual always finishes gracefully
                val elapsed = System.currentTimeMillis() - startedAt
                val remaining = (minVisualHoldMs - elapsed).coerceAtLeast(STAGE_TRANSITION_BREATH_MS)
                delay(remaining)
            } else {
                delay(minVisualHoldMs)
            }

            if (seqId == activeSequenceId &&
                _startupSequenceState.value is StartupSequenceState.HyundaiWelcome
            ) {
                enterStage2WelcomeAnimation(seqId = seqId, reason = reason)
            }
        }
    }

    fun onHyundaiWelcomeContinueEarly() {
        val current = _startupSequenceState.value as? StartupSequenceState.HyundaiWelcome ?: return
        stageCoordinatorJob?.cancel()
        startupVoiceAnnouncer.stop()
        viewModelScope.launch {
            enterStage2WelcomeAnimation(seqId = current.sequenceId, reason = current.reason)
        }
    }

    /**
     * STAGE 2 — WELCOME ANIMATION
     * Plays the existing Media3 ExoPlayer welcome video untouched and allows it to finish naturally.
     */
    private suspend fun enterStage2WelcomeAnimation(
        seqId: Long,
        reason: WelcomeTriggerReason
    ) {
        if (seqId != activeSequenceId) return
        val prefs = preferencesRepository.currentPreferences()

        if (!prefs.welcomeVideoEnabled || prefs.videoSource == WelcomeVideoSource.NONE) {
            enterStage3SafetyOrHome(seqId = seqId, reason = reason)
            return
        }

        when (val resolved = preferencesRepository.resolvePlayableVideoSource(prefs)) {
            is ResolvedVideoSource.Valid -> {
                _startupSequenceState.value = StartupSequenceState.WelcomeAnimation(
                    candidates = resolved.candidates,
                    activeIndex = 0,
                    reason = reason,
                    scaleMode = prefs.scaleMode,
                    muted = prefs.muted,
                    sequenceId = seqId,
                    continueToStage3OnFinish = true
                )
            }
            is ResolvedVideoSource.Incompatible -> {
                emitIncompatibleWarningOnce(
                    prefs = prefs,
                    warningKey = resolved.warningKey,
                    message = appContext.getString(R.string.welcome_video_error_fallback, resolved.reason),
                    reason = reason
                )
                enterStage3SafetyOrHome(seqId = seqId, reason = reason)
            }
            is ResolvedVideoSource.Missing -> {
                emitIncompatibleWarningOnce(
                    prefs = prefs,
                    warningKey = "missing:${prefs.videoSource.key}:${prefs.customVideoPath}",
                    message = appContext.getString(R.string.welcome_video_missing_fallback),
                    reason = reason
                )
                enterStage3SafetyOrHome(seqId = seqId, reason = reason)
            }
        }
    }

    fun onWelcomeVideoCompleted() {
        val current = _startupSequenceState.value as? StartupSequenceState.WelcomeAnimation ?: return
        finishStage2(current)
    }

    fun onWelcomeVideoSkipped() {
        val current = _startupSequenceState.value as? StartupSequenceState.WelcomeAnimation ?: return
        finishStage2(current)
    }

    fun onWelcomeVideoPlaybackError(errorDetail: String) {
        val current = _startupSequenceState.value as? StartupSequenceState.WelcomeAnimation
        if (current == null) {
            _startupSequenceState.value = StartupSequenceState.Home
            return
        }
        handleWelcomeCandidateFailure(
            current = current,
            warningMessage = appContext.getString(R.string.welcome_video_error_fallback, errorDetail)
        )
    }

    fun onWelcomeVideoTimedOut() {
        val current = _startupSequenceState.value as? StartupSequenceState.WelcomeAnimation
        if (current == null) {
            _startupSequenceState.value = StartupSequenceState.Home
            return
        }
        handleWelcomeCandidateFailure(
            current = current,
            warningMessage = appContext.getString(R.string.welcome_video_timeout_fallback)
        )
    }

    private fun handleWelcomeCandidateFailure(
        current: StartupSequenceState.WelcomeAnimation,
        warningMessage: String
    ) {
        val failedCandidate = current.activeCandidate
        viewModelScope.launch {
            preferencesRepository.recordFailedVideoTier(failedCandidate.tierKey)

            // Guard against stale callbacks if sequence already moved on
            val latest = _startupSequenceState.value as? StartupSequenceState.WelcomeAnimation
            if (latest == null || latest.sequenceId != current.sequenceId ||
                latest.activeIndex != current.activeIndex
            ) {
                return@launch
            }

            val nextIndex = latest.activeIndex + 1
            if (nextIndex < latest.candidates.size) {
                // Automatically and silently fall back to the next compatible video rendition.
                _startupSequenceState.value = latest.copy(activeIndex = nextIndex)
                return@launch
            }

            // No compatible rendition succeeded: show warning at most once, skip gracefully,
            // and continue the startup sequence so Stage 3 safety reminder & voice still run.
            val prefs = preferencesRepository.currentPreferences()
            emitIncompatibleWarningOnce(
                prefs = prefs,
                warningKey = "failed:${failedCandidate.tierKey}",
                message = warningMessage,
                reason = latest.reason
            )
            finishStage2(latest)
        }
    }

    private fun finishStage2(current: StartupSequenceState.WelcomeAnimation) {
        if (!current.continueToStage3OnFinish) {
            _startupSequenceState.value = StartupSequenceState.Home
            return
        }
        viewModelScope.launch {
            enterStage3SafetyOrHome(seqId = current.sequenceId, reason = current.reason)
        }
    }

    private suspend fun emitIncompatibleWarningOnce(
        prefs: LauncherPreferences,
        warningKey: String,
        message: String,
        reason: WelcomeTriggerReason
    ) {
        val shouldShow = reason == WelcomeTriggerReason.MANUAL_PREVIEW ||
            warningKey != prefs.lastWarnedIncompatibleVideoKey
        if (!shouldShow) return
        if (reason != WelcomeTriggerReason.MANUAL_PREVIEW) {
            preferencesRepository.markIncompatibleVideoWarned(warningKey)
        }
        _snackbarEvents.tryEmit(
            LauncherSnackbarEvent(
                message = message,
                actionLabel = appContext.getString(R.string.action_open_settings),
                action = SnackbarAction.OpenLauncherSettings
            )
        )
    }

    /**
     * STAGE 3 — DRIVER SAFETY REMINDER (or direct to STAGE 4 HOME if Safety Reminder is OFF).
     * Entered ONLY after Stage 2 (Welcome Animation) has completely finished.
     */
    private suspend fun enterStage3SafetyOrHome(
        seqId: Long,
        reason: WelcomeTriggerReason
    ) {
        if (seqId != activeSequenceId) return
        val prefs = preferencesRepository.currentPreferences()

        if (!prefs.safetyReminderEnabled) {
            _startupSequenceState.value = StartupSequenceState.Home
            return
        }

        val voiceEnabled = prefs.safetyReminderVoiceEnabled
        _startupSequenceState.value = StartupSequenceState.SafetyReminder(
            voiceEnabled = voiceEnabled,
            isSpeakingAloud = voiceEnabled,
            reason = reason,
            sequenceId = seqId
        )

        stageCoordinatorJob?.cancel()
        stageCoordinatorJob = viewModelScope.launch {
            if (voiceEnabled) {
                val speechDone = CompletableDeferred<Unit>()
                val safetySpeech = listOf(
                    appContext.getString(R.string.safety_reminder_paragraph_1),
                    appContext.getString(R.string.safety_reminder_paragraph_2),
                    appContext.getString(R.string.safety_reminder_paragraph_3)
                ).joinToString(" ")

                startupVoiceAnnouncer.speak(
                    text = safetySpeech,
                    utteranceId = "autodeck_stage3_$seqId",
                    onCompleted = { speechDone.complete(Unit) }
                )

                withTimeoutOrNull(STAGE_3_TTS_TIMEOUT_MS) {
                    speechDone.await()
                }
                if (seqId == activeSequenceId) {
                    val state = _startupSequenceState.value
                    if (state is StartupSequenceState.SafetyReminder && state.sequenceId == seqId) {
                        _startupSequenceState.value = state.copy(isSpeakingAloud = false)
                    }
                    delay(STAGE_3_POST_SPEECH_HOLD_MS)
                }
            } else {
                delay(STAGE_3_SILENT_DISPLAY_MS)
            }

            if (seqId == activeSequenceId &&
                _startupSequenceState.value is StartupSequenceState.SafetyReminder
            ) {
                _startupSequenceState.value = StartupSequenceState.Home
            }
        }
    }

    fun onSafetyReminderContinueToHome() {
        if (_startupSequenceState.value !is StartupSequenceState.SafetyReminder) return
        stageCoordinatorJob?.cancel()
        startupVoiceAnnouncer.stop()
        _startupSequenceState.value = StartupSequenceState.Home
    }

    // --- Media Transport Actions (Native USB Music Player + External MediaSession fallback) ---

    private fun shouldRouteToNativeUsbMusic(): Boolean {
        val usbPb = usbMusicEngine.uiState.value.playback
        val external = mediaSessionBridge.state.value
        val externalPlaying = external.isPlaying &&
            external.activePackageName.isNotBlank() &&
            external.activePackageName != appContext.packageName
        if (usbPb.isPlaying) return true
        if (externalPlaying) return false
        return usbPb.currentTrack != null || usbMusicEngine.uiState.value.allTracks.isNotEmpty()
    }

    fun onMediaPlayPause() {
        if (shouldRouteToNativeUsbMusic()) {
            usbMusicEngine.togglePlayPause()
        } else {
            mediaSessionBridge.playPause()
        }
    }

    fun onMediaNext() {
        if (shouldRouteToNativeUsbMusic()) {
            usbMusicEngine.skipNext(userInitiated = true)
        } else {
            mediaSessionBridge.next()
        }
    }

    fun onMediaPrevious() {
        if (shouldRouteToNativeUsbMusic()) {
            usbMusicEngine.skipPrevious()
        } else {
            mediaSessionBridge.previous()
        }
    }

    fun onMediaSeekTo(positionMs: Long) {
        if (shouldRouteToNativeUsbMusic()) {
            usbMusicEngine.seekTo(positionMs)
        } else {
            mediaSessionBridge.seekTo(positionMs)
        }
    }

    fun onMediaToggleShuffle() {
        if (shouldRouteToNativeUsbMusic()) {
            usbMusicEngine.toggleShuffle()
        } else {
            mediaSessionBridge.toggleShuffle()
        }
    }

    fun onMediaCycleRepeat() {
        if (shouldRouteToNativeUsbMusic()) {
            usbMusicEngine.cycleRepeatMode()
        } else {
            mediaSessionBridge.cycleRepeat()
        }
    }

    // --- Dedicated External Audio Controls (Bluetooth A2DP / Android Auto / Apple CarPlay) ---

    fun onExternalMediaPlayPause() = mediaSessionBridge.playPause()
    fun onExternalMediaNext() = mediaSessionBridge.next()
    fun onExternalMediaPrevious() = mediaSessionBridge.previous()
    fun onExternalMediaSeekTo(positionMs: Long) = mediaSessionBridge.seekTo(positionMs)

    // --- Real Android Media Volume Controls ---

    fun onVolumePercentChange(percent: Int) = volumeController.setVolumePercent(percent)
    fun onToggleVolumeMute() = volumeController.toggleMute()
    fun refreshVolume() = volumeController.refresh()

    // --- Isolated AutoDeck UI Click Sounds ---

    fun playUiClick() {
        uiSoundEngine.playClick()
    }

    fun setUiSoundsEnabled(enabled: Boolean) {
        val currentVol = preferences.value.uiSoundVolumePercent
        // Apply immediately so the master toggle takes effect without delay or restart
        uiSoundEngine.updateSettings(enabled = enabled, volumePercent = currentVol)
        if (enabled) {
            uiSoundEngine.playClick()
        }
        viewModelScope.launch {
            preferencesRepository.setUiSoundsEnabled(enabled)
        }
    }

    fun setUiSoundVolumePercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        uiSoundEngine.updateSettings(
            enabled = preferences.value.uiSoundsEnabled,
            volumePercent = clamped
        )
        viewModelScope.launch {
            preferencesRepository.setUiSoundVolumePercent(clamped)
        }
    }

    fun previewUiSoundVolume() {
        uiSoundEngine.playClick()
    }

    // --- Ambient Mode Screensaver Controls ---

    fun enterAmbientMode() {
        _isAmbientModeActive.value = true
    }

    fun exitAmbientMode() {
        _isAmbientModeActive.value = false
    }

    fun onMediaHeaderClicked() {
        val current = mediaState.value
        when {
            current.isActiveSession && current.activePackageName.isNotBlank() -> {
                handleLaunchResult(
                    appLauncherRepository.launchPackage(
                        current.activePackageName,
                        current.activeAppLabel.ifBlank { "Music" }
                    )
                )
            }
            !current.hasNotificationAccess -> {
                openNotificationAccessSettings()
            }
            else -> {
                launchShortcut(ShortcutSlot.MUSIC)
            }
        }
    }

    // --- Shortcut & Navigation Launches ---

    fun launchShortcut(slot: ShortcutSlot) {
        val result = appLauncherRepository.launchSlot(
            slot = slot,
            prefs = preferences.value,
            installedApps = _installedApps.value
        )
        handleLaunchResult(result)
    }

    fun launchInstalledApp(app: InstalledApp) {
        handleLaunchResult(appLauncherRepository.launchInstalledApp(app))
    }

    fun openBluetoothSettings() {
        if (appLauncherRepository.openBluetoothSettings()) {
            markExternalAppLaunched()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, "Bluetooth Settings")
                )
            )
        }
    }

    fun openWifiSettings() {
        if (appLauncherRepository.openWifiSettings()) {
            markExternalAppLaunched()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, "Wi-Fi Settings")
                )
            )
        }
    }

    fun openHotspotSettings() {
        if (appLauncherRepository.openHotspotSettings()) {
            markExternalAppLaunched()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, "Hotspot Settings")
                )
            )
        }
    }

    fun openAndroidSettings() {
        if (appLauncherRepository.openAndroidSettings()) {
            markExternalAppLaunched()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, "Android Settings")
                )
            )
        }
    }

    fun openLocationSettings() {
        if (appLauncherRepository.openLocationSettings()) {
            markExternalAppLaunched()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, "Location Settings")
                )
            )
        }
    }

    fun resolvePage2InstalledApp(tileId: HomePage2TileId): InstalledApp? {
        return appLauncherRepository.findInstalledAppForPage2Tile(
            tileId = tileId,
            prefs = preferences.value,
            installedApps = _installedApps.value
        )
    }

    fun launchPage2AppTile(tileId: HomePage2TileId) {
        val result = appLauncherRepository.launchPage2AppTile(
            tileId = tileId,
            prefs = preferences.value,
            installedApps = _installedApps.value
        )
        handleLaunchResult(result)
    }

    fun setHomePage2Order(tiles: List<HomePage2TileId>) {
        viewModelScope.launch {
            preferencesRepository.setHomePage2Order(tiles.map { it.key })
        }
    }

    fun resetHomePage2Order() {
        viewModelScope.launch {
            preferencesRepository.resetHomePage2Order()
        }
    }

    fun openDefaultHomeSettings() {
        markExternalAppLaunched()
        appLauncherRepository.openDefaultHomeSettings()
    }

    fun openNotificationAccessSettings() {
        markExternalAppLaunched()
        appLauncherRepository.openNotificationAccessSettings()
    }

    fun openVoiceInputSettings() {
        markExternalAppLaunched()
        appLauncherRepository.openVoiceInputSettings()
    }

    fun openAppPermissionSettings() {
        markExternalAppLaunched()
        appLauncherRepository.openAppDetailsSettings()
    }

    // --- Offline Voice Assistant & "Creta" Wake-Word System ---

    fun hasMicrophonePermission(): Boolean = offlineVoiceRecognizer.hasMicrophonePermission()

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _wakeWordUiState.value = _wakeWordUiState.value.copy(hasNotificationPermission = granted)
    }

    private fun observeWakeWordEngine() {
        viewModelScope.launch {
            wakeWordEngine.engineStatus.collect { status ->
                val wasMicTest = _wakeWordUiState.value.isTestingMic
                val micTestEnded = wasMicTest && status != WakeWordEngineStatus.PAUSED_FOR_EXCLUSIVE_MIC
                val wakeTestEnded = _wakeWordUiState.value.isTestingWakeWord &&
                    status != WakeWordEngineStatus.TESTING_WAKE_WORD
                _wakeWordUiState.value = _wakeWordUiState.value.copy(
                    status = status,
                    isTestingMic = if (micTestEnded) false else _wakeWordUiState.value.isTestingMic,
                    isTestingWakeWord = if (wakeTestEnded) false else _wakeWordUiState.value.isTestingWakeWord,
                    hasNotificationPermission = hasNotificationPermission()
                )
            }
        }
        viewModelScope.launch {
            wakeWordEngine.statusMessage.collect { msg ->
                _wakeWordUiState.value = _wakeWordUiState.value.copy(statusMessage = msg)
            }
        }
        viewModelScope.launch {
            wakeWordEngine.liveAudioLevel.collect { level ->
                val cur = _wakeWordUiState.value
                val updatedMicMsg = if (cur.isTestingMic && level > 0.08f) {
                    appContext.getString(R.string.settings_voice_mic_test_signal_ok)
                } else {
                    cur.micTestMessage
                }
                _wakeWordUiState.value = cur.copy(
                    liveAudioLevel = level,
                    micTestMessage = updatedMicMsg
                )
            }
        }
        viewModelScope.launch {
            wakeWordEngine.events.collect { event ->
                handleWakeWordEngineEvent(event)
            }
        }
        viewModelScope.launch {
            WakeWordServiceCoordinator.userDisabledFromNotification.collect {
                preferencesRepository.setWakeWordEnabled(false)
                _wakeWordUiState.value = _wakeWordUiState.value.copy(
                    status = WakeWordEngineStatus.OFF,
                    statusMessage = "Wake word turned off from notification."
                )
            }
        }
    }

    private fun handleWakeWordEngineEvent(event: WakeWordEvent) {
        when (event) {
            is WakeWordEvent.WakeWordDetected -> {
                // Never interrupt the 4-stage Hyundai startup sequence
                if (_startupSequenceState.value !is StartupSequenceState.Home) {
                    wakeWordEngine.stopActiveTestOrCommand()
                    return
                }
                activeVoskTestMode = false
                voiceAutoDismissJob?.cancel()
                startupVoiceAnnouncer.stop()
                uiSoundEngine.playWakeWordChime(preferences.value.voiceResponseVolumePercent)
                _voiceSessionState.value = VoiceSessionState.Listening(
                    partialTranscript = "",
                    rmsDb = 0f,
                    isTestMode = false,
                    isWakeWordTriggered = true
                )
            }
            is WakeWordEvent.CommandListeningStarted -> {
                if (_startupSequenceState.value !is StartupSequenceState.Home) return
                _voiceSessionState.value = VoiceSessionState.Listening(
                    partialTranscript = "",
                    rmsDb = 0f,
                    isTestMode = if (event.wakeTriggered) false else activeVoskTestMode,
                    isWakeWordTriggered = event.wakeTriggered
                )
            }
            is WakeWordEvent.CommandPartialResult -> {
                val cur = _voiceSessionState.value
                if (cur is VoiceSessionState.Listening) {
                    _voiceSessionState.value = cur.copy(partialTranscript = event.partialText)
                }
            }
            is WakeWordEvent.CommandRmsUpdated -> {
                val cur = _voiceSessionState.value
                if (cur is VoiceSessionState.Listening) {
                    _voiceSessionState.value = cur.copy(rmsDb = event.rmsDb)
                }
            }
            is WakeWordEvent.CommandFinalResult -> {
                val isTest = !event.wakeTriggered && activeVoskTestMode
                activeVoskTestMode = false
                handleVoiceRecognitionResults(
                    matches = listOf(event.transcript),
                    confidences = null,
                    languageTag = preferences.value.voiceLanguageTag,
                    isTestMode = isTest,
                    fromWakeWord = event.wakeTriggered
                )
            }
            is WakeWordEvent.CommandTimeout -> {
                val isTest = !event.wakeTriggered && activeVoskTestMode
                activeVoskTestMode = false
                _voiceSessionState.value = VoiceSessionState.Failure(
                    title = appContext.getString(R.string.voice_no_speech_title),
                    detailMessage = appContext.getString(R.string.voice_no_speech_detail),
                    showVoiceSettingsAction = false,
                    showRetryAction = !event.wakeTriggered,
                    isTestMode = isTest
                )
                if (event.wakeTriggered) {
                    scheduleVoiceFailureAutoDismiss(2400L)
                }
            }
            is WakeWordEvent.WakeWordTestDetected -> {
                uiSoundEngine.playWakeWordChime(preferences.value.voiceResponseVolumePercent)
                _wakeWordUiState.value = _wakeWordUiState.value.copy(
                    isTestingWakeWord = false,
                    wakeWordTestResult = appContext.getString(
                        R.string.settings_voice_wake_test_success,
                        event.matchedPhrase
                    )
                )
            }
            is WakeWordEvent.EngineError -> {
                activeVoskTestMode = false
                val cur = _wakeWordUiState.value
                _wakeWordUiState.value = cur.copy(
                    isTestingMic = false,
                    isTestingWakeWord = false,
                    wakeWordTestResult = if (cur.isTestingWakeWord) event.message else cur.wakeWordTestResult,
                    micTestMessage = if (cur.isTestingMic) event.message else cur.micTestMessage
                )
            }
        }
    }

    private suspend fun refreshVoskModelInfo() {
        val info = withContext(Dispatchers.IO) { voskModelManager.inspectInstalledModel() }
        val hasNotif = hasNotificationPermission()
        val cur = _wakeWordUiState.value
        val updatedStatus = when {
            !preferences.value.wakeWordEnabled && !cur.isTestingMic && !cur.isTestingWakeWord ->
                WakeWordEngineStatus.OFF
            !hasMicrophonePermission() && preferences.value.wakeWordEnabled ->
                WakeWordEngineStatus.MISSING_PERMISSION
            !info.isInstalled && preferences.value.wakeWordEnabled ->
                WakeWordEngineStatus.MISSING_MODEL
            else -> cur.status
        }
        val updatedMessage = when (updatedStatus) {
            WakeWordEngineStatus.OFF -> "Wake word is turned off."
            WakeWordEngineStatus.MISSING_PERMISSION ->
                "Microphone permission is required for \"Creta\" wake-word detection."
            WakeWordEngineStatus.MISSING_MODEL ->
                "Import an offline Vosk model (.zip) below to enable \"Creta\"."
            else -> cur.statusMessage
        }
        _wakeWordUiState.value = cur.copy(
            modelInfo = info,
            status = updatedStatus,
            statusMessage = updatedMessage,
            hasNotificationPermission = hasNotif
        )
    }

    private fun syncWakeWordService(prefs: LauncherPreferences) {
        val modelInfo = _wakeWordUiState.value.modelInfo
        if (!prefs.wakeWordEnabled) {
            if (!_wakeWordUiState.value.isTestingMic && !_wakeWordUiState.value.isTestingWakeWord) {
                WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = false)
            }
            return
        }
        if (!hasMicrophonePermission()) {
            WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = false)
            _wakeWordUiState.value = _wakeWordUiState.value.copy(
                status = WakeWordEngineStatus.MISSING_PERMISSION,
                statusMessage = "Grant microphone permission to activate \"Creta\" wake word."
            )
            return
        }
        if (!modelInfo.isInstalled || modelInfo.modelDirPath.isBlank()) {
            WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = false)
            _wakeWordUiState.value = _wakeWordUiState.value.copy(
                status = WakeWordEngineStatus.MISSING_MODEL,
                statusMessage = "Import an offline Vosk model (.zip) to activate \"Creta\" wake word."
            )
            return
        }

        val started = WakeWordServiceCoordinator.startForegroundWakeWord(
            context = appContext,
            modelDirPath = modelInfo.modelDirPath,
            languageTag = prefs.voiceLanguageTag
        )
        if (!started) {
            _wakeWordUiState.value = _wakeWordUiState.value.copy(
                status = WakeWordEngineStatus.ERROR,
                statusMessage = "Unable to start foreground microphone service while AutoDeck is in the background."
            )
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWakeWordEnabled(enabled)
            refreshVoskModelInfo()
            if (enabled) {
                val modelInfo = _wakeWordUiState.value.modelInfo
                if (!modelInfo.isInstalled) {
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(
                            message = appContext.getString(R.string.msg_vosk_model_required)
                        )
                    )
                }
                syncWakeWordService(preferencesRepository.currentPreferences())
            } else {
                WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = true)
            }
        }
    }

    fun setVoiceResponseEnabled(enabled: Boolean) {
        if (!enabled) {
            startupVoiceAnnouncer.stop()
        }
        viewModelScope.launch {
            preferencesRepository.setVoiceResponseEnabled(enabled)
        }
    }

    fun setVoiceResponseVolumePercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        viewModelScope.launch {
            preferencesRepository.setVoiceResponseVolumePercent(clamped)
        }
    }

    fun previewVoiceResponseVolume() {
        val prefs = preferences.value
        if (!prefs.voiceResponseEnabled || prefs.voiceResponseVolumePercent <= 0) return
        speakShortVoiceResponse(appContext.getString(R.string.voice_response_preview_sample))
    }

    fun importVoskModelZip(uri: Uri) {
        viewModelScope.launch {
            stopMicrophoneOrWakeWordTest()
            WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = true)
            _wakeWordUiState.value = _wakeWordUiState.value.copy(
                isImportingModel = true,
                importProgressPercent = 5,
                wakeWordTestResult = ""
            )
            when (val result = voskModelManager.importModelFromZip(uri) { pct ->
                _wakeWordUiState.value = _wakeWordUiState.value.copy(importProgressPercent = pct)
            }) {
                is VoskModelImportResult.Success -> {
                    _wakeWordUiState.value = _wakeWordUiState.value.copy(
                        isImportingModel = false,
                        importProgressPercent = 100,
                        modelInfo = result.info
                    )
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(
                            message = appContext.getString(
                                R.string.msg_vosk_model_imported,
                                result.info.displayName
                            )
                        )
                    )
                    syncWakeWordService(preferencesRepository.currentPreferences())
                }
                is VoskModelImportResult.Error -> {
                    _wakeWordUiState.value = _wakeWordUiState.value.copy(
                        isImportingModel = false,
                        importProgressPercent = 0
                    )
                    refreshVoskModelInfo()
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(message = result.reason)
                    )
                }
            }
        }
    }

    fun removeVoskModel() {
        viewModelScope.launch {
            stopMicrophoneOrWakeWordTest()
            WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = true)
            voskModelManager.removeInstalledModel()
            refreshVoskModelInfo()
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_vosk_model_removed)
                )
            )
        }
    }

    fun toggleMicrophoneTest() {
        val cur = _wakeWordUiState.value
        if (cur.isTestingMic) {
            stopMicrophoneOrWakeWordTest()
            return
        }
        if (!hasMicrophonePermission()) {
            _wakeWordUiState.value = cur.copy(
                micTestMessage = appContext.getString(R.string.voice_permission_required_detail)
            )
            return
        }
        offlineVoiceRecognizer.cancel()
        _wakeWordUiState.value = cur.copy(
            isTestingMic = true,
            isTestingWakeWord = false,
            micTestMessage = appContext.getString(R.string.settings_voice_mic_test_listening)
        )
        wakeWordEngine.startMicrophoneTest()
        micTestTimeoutJob?.cancel()
        micTestTimeoutJob = viewModelScope.launch {
            delay(5_200L)
            val latest = _wakeWordUiState.value
            if (latest.isTestingMic) {
                val msg = if (latest.micTestMessage == appContext.getString(R.string.settings_voice_mic_test_signal_ok)) {
                    latest.micTestMessage
                } else {
                    appContext.getString(R.string.settings_voice_mic_test_low_signal)
                }
                _wakeWordUiState.value = latest.copy(
                    isTestingMic = false,
                    micTestMessage = msg
                )
            }
        }
    }

    fun toggleWakeWordTest() {
        val cur = _wakeWordUiState.value
        if (cur.isTestingWakeWord) {
            stopMicrophoneOrWakeWordTest()
            return
        }
        if (!hasMicrophonePermission()) {
            _wakeWordUiState.value = cur.copy(
                wakeWordTestResult = appContext.getString(R.string.voice_permission_required_detail)
            )
            return
        }
        if (!cur.modelInfo.isInstalled) {
            _wakeWordUiState.value = cur.copy(
                wakeWordTestResult = appContext.getString(R.string.msg_vosk_model_required)
            )
            return
        }
        offlineVoiceRecognizer.cancel()
        _wakeWordUiState.value = cur.copy(
            isTestingWakeWord = true,
            isTestingMic = false,
            wakeWordTestResult = appContext.getString(R.string.settings_voice_wake_test_prompt)
        )
        wakeWordEngine.startWakeWordTest(cur.modelInfo.modelDirPath)
    }

    fun stopMicrophoneOrWakeWordTest() {
        micTestTimeoutJob?.cancel()
        val cur = _wakeWordUiState.value
        if (cur.isTestingMic || cur.isTestingWakeWord) {
            wakeWordEngine.stopActiveTestOrCommand()
            _wakeWordUiState.value = cur.copy(
                isTestingMic = false,
                isTestingWakeWord = false
            )
        }
    }

    private fun speakShortVoiceResponse(text: String) {
        val prefs = preferences.value
        if (!prefs.voiceResponseEnabled) return
        val volumePercent = prefs.voiceResponseVolumePercent.coerceIn(0, 100)
        if (volumePercent <= 0 || text.isBlank()) return
        // Suppress wake word while TTS plays so speaker audio never triggers "Creta"
        wakeWordEngine.suppressWakeDetectionFor(2_800L)
        voiceResponseCounter += 1L
        startupVoiceAnnouncer.speak(
            text = text,
            utteranceId = "autodeck_voice_resp_$voiceResponseCounter",
            volumeFraction = volumePercent / 100f,
            onCompleted = {
                wakeWordEngine.suppressWakeDetectionFor(450L)
            }
        )
    }

    fun refreshVoiceAvailability(languageTag: String = preferences.value.voiceLanguageTag) {
        val resolvedTag = VoiceLanguageRegistry.resolve(languageTag).bcp47Tag
        _voiceAvailability.value = _voiceAvailability.value.copy(
            status = OfflineRecognitionStatus.CHECKING,
            hasMicPermission = offlineVoiceRecognizer.hasMicrophonePermission(),
            selectedLanguageTag = resolvedTag,
            statusMessage = appContext.getString(R.string.settings_voice_offline_checking)
        )
        offlineVoiceRecognizer.checkAvailability(resolvedTag) { availability ->
            _voiceAvailability.value = availability
        }
    }

    fun onMicrophonePermissionResult(
        granted: Boolean,
        startListeningIfGranted: Boolean,
        isTestMode: Boolean,
        enableWakeWordIfGranted: Boolean = false
    ) {
        refreshVoiceAvailability()
        viewModelScope.launch {
            refreshVoskModelInfo()
            if (granted) {
                if (enableWakeWordIfGranted) {
                    setWakeWordEnabled(true)
                } else if (preferences.value.wakeWordEnabled) {
                    syncWakeWordService(preferences.value)
                }
                if (startListeningIfGranted) {
                    startVoiceListening(isTestMode = isTestMode)
                }
            } else {
                voiceAutoDismissJob?.cancel()
                if (enableWakeWordIfGranted) {
                    preferencesRepository.setWakeWordEnabled(false)
                }
                _voiceSessionState.value = VoiceSessionState.Failure(
                    title = appContext.getString(R.string.voice_permission_required_title),
                    detailMessage = appContext.getString(R.string.voice_permission_required_detail),
                    showVoiceSettingsAction = false,
                    showRetryAction = false,
                    isTestMode = isTestMode
                )
            }
        }
    }

    fun startVoiceListening(isTestMode: Boolean = false) {
        val prefs = preferences.value
        if (!isTestMode && !prefs.voiceCommandsEnabled) {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.voice_disabled_message),
                    actionLabel = appContext.getString(R.string.action_open_settings),
                    action = SnackbarAction.OpenLauncherSettings
                )
            )
            return
        }

        stopMicrophoneOrWakeWordTest()
        voiceAutoDismissJob?.cancel()
        startupVoiceAnnouncer.stop()

        // Prefer locally imported Vosk model for instant, 100% offline command recognition
        // with zero microphone handoff conflict when wake word is active.
        val voskModel = _wakeWordUiState.value.modelInfo
        if (voskModel.isInstalled && hasMicrophonePermission()) {
            activeVoskTestMode = isTestMode
            uiSoundEngine.playWakeWordChime(prefs.voiceResponseVolumePercent)
            wakeWordEngine.startManualVoskCommandCapture(
                modelDirPath = voskModel.modelDirPath,
                languageTag = prefs.voiceLanguageTag
            )
            return
        }

        val languageTag = prefs.voiceLanguageTag
        offlineVoiceRecognizer.checkAvailability(languageTag) { availability ->
            _voiceAvailability.value = availability

            if (!availability.hasMicPermission) {
                _voiceSessionState.value = VoiceSessionState.Failure(
                    title = appContext.getString(R.string.voice_permission_required_title),
                    detailMessage = appContext.getString(R.string.voice_permission_required_detail),
                    showVoiceSettingsAction = false,
                    showRetryAction = false,
                    isTestMode = isTestMode
                )
                return@checkAvailability
            }

            if (!availability.canListenOffline) {
                val isPackMissing = availability.status == OfflineRecognitionStatus.LANGUAGE_PACK_MISSING
                _voiceSessionState.value = VoiceSessionState.Failure(
                    title = appContext.getString(
                        if (isPackMissing) {
                            R.string.voice_language_pack_missing_title
                        } else {
                            R.string.voice_engine_unavailable_title
                        }
                    ),
                    detailMessage = availability.statusMessage.ifBlank {
                        appContext.getString(R.string.voice_engine_unavailable_detail)
                    },
                    showVoiceSettingsAction = true,
                    showRetryAction = false,
                    isTestMode = isTestMode
                )
                return@checkAvailability
            }

            // Guarantee single microphone ownership before Android SpeechRecognizer opens mic
            wakeWordEngine.pauseForExclusiveMicrophoneUse()

            _voiceSessionState.value = VoiceSessionState.Listening(
                partialTranscript = "",
                rmsDb = 0f,
                isTestMode = isTestMode
            )

            offlineVoiceRecognizer.startListening(
                languageTag = languageTag,
                availability = availability,
                listener = object : OfflineVoiceRecognizer.Listener {
                    override fun onReadyForSpeech() {
                        val cur = _voiceSessionState.value
                        if (cur !is VoiceSessionState.Listening) {
                            _voiceSessionState.value = VoiceSessionState.Listening(isTestMode = isTestMode)
                        }
                    }

                    override fun onRmsChanged(rmsDb: Float) {
                        val cur = _voiceSessionState.value
                        if (cur is VoiceSessionState.Listening) {
                            _voiceSessionState.value = cur.copy(rmsDb = rmsDb)
                        }
                    }

                    override fun onPartialTranscript(text: String) {
                        val cur = _voiceSessionState.value
                        if (cur is VoiceSessionState.Listening) {
                            _voiceSessionState.value = cur.copy(partialTranscript = text)
                        }
                    }

                    override fun onProcessing() {
                        val partial = (_voiceSessionState.value as? VoiceSessionState.Listening)
                            ?.partialTranscript
                            .orEmpty()
                        _voiceSessionState.value = VoiceSessionState.Processing(
                            transcript = partial,
                            isTestMode = isTestMode
                        )
                    }

                    override fun onResults(matches: List<String>, confidences: FloatArray?) {
                        wakeWordEngine.resumeFromExclusiveMicrophoneUse()
                        handleVoiceRecognitionResults(
                            matches = matches,
                            confidences = confidences,
                            languageTag = languageTag,
                            isTestMode = isTestMode,
                            fromWakeWord = false
                        )
                    }

                    override fun onError(
                        title: String,
                        detailMessage: String,
                        showVoiceSettingsAction: Boolean,
                        showRetryAction: Boolean
                    ) {
                        wakeWordEngine.resumeFromExclusiveMicrophoneUse()
                        _voiceSessionState.value = VoiceSessionState.Failure(
                            title = title,
                            detailMessage = detailMessage,
                            showVoiceSettingsAction = showVoiceSettingsAction,
                            showRetryAction = showRetryAction,
                            isTestMode = isTestMode
                        )
                    }
                }
            )
        }
    }

    fun confirmPendingVoiceCommand() {
        val pending = _voiceSessionState.value as? VoiceSessionState.NeedsConfirmation ?: return
        executeVoiceCommand(pending.command, pending.recognizedTranscript)
    }

    fun cancelVoiceSession() {
        voiceAutoDismissJob?.cancel()
        activeVoskTestMode = false
        offlineVoiceRecognizer.cancel()
        wakeWordEngine.stopActiveTestOrCommand()
        wakeWordEngine.resumeFromExclusiveMicrophoneUse()
        _voiceSessionState.value = VoiceSessionState.Idle
    }

    fun setVoiceCommandsEnabled(enabled: Boolean) {
        if (!enabled) {
            cancelVoiceSession()
        }
        viewModelScope.launch {
            preferencesRepository.setVoiceCommandsEnabled(enabled)
        }
    }

    fun setVoiceLanguageTag(languageTag: String) {
        viewModelScope.launch {
            preferencesRepository.setVoiceLanguageTag(languageTag)
        }
        refreshVoiceAvailability(languageTag)
    }

    private fun handleVoiceRecognitionResults(
        matches: List<String>,
        confidences: FloatArray?,
        languageTag: String,
        isTestMode: Boolean,
        fromWakeWord: Boolean = false
    ) {
        when (val parsed = VoiceCommandParser.parse(matches, confidences, languageTag)) {
            is VoiceParseResult.Matched -> {
                if (isTestMode) {
                    _voiceSessionState.value = VoiceSessionState.Success(
                        recognizedTranscript = parsed.transcript,
                        confirmationMessage = appContext.getString(
                            R.string.voice_test_matched,
                            parsed.transcript,
                            parsed.command.canonicalLabel
                        ),
                        isTestMode = true
                    )
                    scheduleVoiceAutoDismiss(2800L)
                } else if (parsed.requiresConfirmation) {
                    val title = if (parsed.isSafetyConfirmation) {
                        appContext.getString(R.string.voice_youtube_safety_title)
                    } else {
                        appContext.getString(R.string.voice_confirm_title)
                    }
                    val message = if (parsed.isSafetyConfirmation) {
                        appContext.getString(R.string.voice_youtube_safety_message)
                    } else {
                        appContext.getString(
                            R.string.voice_uncertain_command_message,
                            parsed.command.canonicalLabel
                        )
                    }
                    _voiceSessionState.value = VoiceSessionState.NeedsConfirmation(
                        command = parsed.command,
                        recognizedTranscript = parsed.transcript,
                        title = title,
                        message = message,
                        isSafetyWarning = parsed.isSafetyConfirmation
                    )
                } else {
                    executeVoiceCommand(parsed.command, parsed.transcript)
                }
            }
            is VoiceParseResult.Uncertain -> {
                _voiceSessionState.value = VoiceSessionState.Failure(
                    recognizedTranscript = parsed.bestTranscript,
                    title = appContext.getString(R.string.voice_unrecognized_title),
                    detailMessage = "Spoken command was not clear enough to execute safely. Please speak clearly and try again.",
                    showVoiceSettingsAction = false,
                    showRetryAction = !fromWakeWord,
                    isTestMode = isTestMode
                )
                if (fromWakeWord) scheduleVoiceFailureAutoDismiss(2600L)
            }
            is VoiceParseResult.Unrecognized -> {
                _voiceSessionState.value = VoiceSessionState.Failure(
                    recognizedTranscript = parsed.bestTranscript.takeIf { it.isNotBlank() },
                    title = appContext.getString(R.string.voice_unrecognized_title),
                    detailMessage = appContext.getString(R.string.voice_unrecognized_detail),
                    showVoiceSettingsAction = false,
                    showRetryAction = !fromWakeWord,
                    isTestMode = isTestMode
                )
                if (fromWakeWord) scheduleVoiceFailureAutoDismiss(2600L)
            }
        }
    }

    private fun executeVoiceCommand(command: VoiceCommand, transcript: String) {
        var successMessage: String? = null
        var failureTitle: String? = null
        var failureDetail: String? = null

        when (command) {
            VoiceCommand.OpenMaps -> {
                val res = appLauncherRepository.launchSlot(ShortcutSlot.MAPS, preferences.value, _installedApps.value)
                handleLaunchResult(res)
                if (res is LaunchResult.Launched) successMessage = "Opening ${res.appLabel}"
                else {
                    failureTitle = "Maps App Not Found"
                    failureDetail = appContext.getString(R.string.msg_app_not_found, "Maps")
                }
            }
            VoiceCommand.OpenAndroidAuto -> {
                val res = appLauncherRepository.launchSlot(ShortcutSlot.ANDROID_AUTO, preferences.value, _installedApps.value)
                handleLaunchResult(res)
                if (res is LaunchResult.Launched) successMessage = "Opening ${res.appLabel}"
                else {
                    failureTitle = "Android Auto Not Found"
                    failureDetail = appContext.getString(R.string.msg_app_not_found, "Android Auto")
                }
            }
            VoiceCommand.OpenPhone -> {
                val res = appLauncherRepository.launchSlot(ShortcutSlot.PHONE, preferences.value, _installedApps.value)
                handleLaunchResult(res)
                if (res is LaunchResult.Launched) successMessage = "Opening ${res.appLabel}"
                else {
                    failureTitle = "Phone App Not Found"
                    failureDetail = appContext.getString(R.string.msg_app_not_found, "Phone")
                }
            }
            VoiceCommand.OpenRadio -> {
                val res = appLauncherRepository.launchSlot(ShortcutSlot.RADIO, preferences.value, _installedApps.value)
                handleLaunchResult(res)
                if (res is LaunchResult.Launched) successMessage = "Opening ${res.appLabel}"
                else {
                    failureTitle = "Radio App Not Found"
                    failureDetail = appContext.getString(R.string.msg_app_not_found, "Radio")
                }
            }
            VoiceCommand.OpenMusic -> {
                val currentMedia = mediaState.value
                val res = if (currentMedia.isActiveSession && currentMedia.activePackageName.isNotBlank()) {
                    appLauncherRepository.launchPackage(
                        currentMedia.activePackageName,
                        currentMedia.activeAppLabel.ifBlank { "Music" }
                    )
                } else {
                    appLauncherRepository.launchSlot(ShortcutSlot.MUSIC, preferences.value, _installedApps.value)
                }
                handleLaunchResult(res)
                if (res is LaunchResult.Launched) successMessage = "Opening ${res.appLabel}"
                else {
                    failureTitle = "Music App Not Found"
                    failureDetail = appContext.getString(R.string.msg_app_not_found, "Music")
                }
            }
            VoiceCommand.OpenYouTube -> {
                val res = appLauncherRepository.launchYouTube(_installedApps.value)
                handleLaunchResult(res)
                if (res is LaunchResult.Launched) successMessage = "Opening ${res.appLabel}"
                else {
                    failureTitle = "YouTube Not Installed"
                    failureDetail = "YouTube was not found on this head unit."
                }
            }
            VoiceCommand.OpenSettings -> {
                if (appLauncherRepository.openAndroidSettings()) {
                    markExternalAppLaunched()
                    successMessage = "Opening Android Settings"
                } else {
                    failureTitle = "Unable to Open Settings"
                    failureDetail = appContext.getString(R.string.msg_launch_failed, "Android Settings")
                }
            }
            VoiceCommand.OpenAutoDeckSettings -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenAutoDeckSettings)
                successMessage = "Opening AutoDeck Settings"
            }
            VoiceCommand.OpenApplications,
            VoiceCommand.OpenAppDrawer -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenAppDrawer)
                successMessage = "Opening App Drawer"
            }
            VoiceCommand.PlayMusic -> {
                mediaSessionBridge.play()
                successMessage = "Playing music"
            }
            VoiceCommand.PauseMusic -> {
                mediaSessionBridge.pause()
                successMessage = "Music paused"
            }
            VoiceCommand.NextSong -> {
                mediaSessionBridge.next()
                successMessage = "Skipping to next song"
            }
            VoiceCommand.PreviousSong -> {
                mediaSessionBridge.previous()
                successMessage = "Going to previous song"
            }
            VoiceCommand.VolumeUp -> {
                val updated = volumeController.stepVolumeUp()
                successMessage = "Volume up • ${updated.volumePercent}%"
            }
            VoiceCommand.VolumeDown -> {
                val updated = volumeController.stepVolumeDown()
                successMessage = "Volume down • ${updated.volumePercent}%"
            }
            VoiceCommand.Mute -> {
                volumeController.mute()
                successMessage = "Audio muted"
            }
            VoiceCommand.Unmute -> {
                val updated = volumeController.unmute()
                successMessage = "Audio unmuted • ${updated.volumePercent}%"
            }
            VoiceCommand.GoHome -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.GoHome)
                successMessage = "Returning to AutoDeck Home"
            }
            VoiceCommand.OpenAmbientMode -> {
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.GoHome)
                _isAmbientModeActive.value = true
                successMessage = "Opening Ambient Mode"
            }
            VoiceCommand.ExitAmbientMode -> {
                _isAmbientModeActive.value = false
                successMessage = "Exited Ambient Mode"
            }
            VoiceCommand.ExitVoiceAssistant -> {
                voiceAutoDismissJob?.cancel()
                _voiceSessionState.value = VoiceSessionState.Idle
                speakShortVoiceResponse("Voice assistant closed")
                return
            }
        }

        if (successMessage != null) {
            uiSoundEngine.playClick()
            _voiceSessionState.value = VoiceSessionState.Success(
                recognizedTranscript = transcript,
                confirmationMessage = successMessage,
                isTestMode = false
            )
            // Speak concise offline voice confirmation when Voice Response is enabled
            // (skip speaking right after Mute so we never break silence).
            if (command != VoiceCommand.Mute) {
                val spoken = successMessage.substringBefore(" •")
                speakShortVoiceResponse(spoken)
            }
            scheduleVoiceAutoDismiss(1800L)
        } else {
            _voiceSessionState.value = VoiceSessionState.Failure(
                recognizedTranscript = transcript,
                title = failureTitle ?: appContext.getString(R.string.voice_unrecognized_title),
                detailMessage = failureDetail ?: appContext.getString(R.string.voice_unrecognized_detail),
                showVoiceSettingsAction = false,
                showRetryAction = false,
                isTestMode = false
            )
        }
    }

    private fun scheduleVoiceAutoDismiss(delayMs: Long) {
        voiceAutoDismissJob?.cancel()
        voiceAutoDismissJob = viewModelScope.launch {
            delay(delayMs)
            val current = _voiceSessionState.value
            if (current is VoiceSessionState.Success) {
                _voiceSessionState.value = VoiceSessionState.Idle
            }
        }
    }

    private fun scheduleVoiceFailureAutoDismiss(delayMs: Long) {
        voiceAutoDismissJob?.cancel()
        voiceAutoDismissJob = viewModelScope.launch {
            delay(delayMs)
            val current = _voiceSessionState.value
            if (current is VoiceSessionState.Failure) {
                _voiceSessionState.value = VoiceSessionState.Idle
            }
        }
    }

    private fun markExternalAppLaunched() {
        val nowElapsed = SystemClock.elapsedRealtime()
        DirectBootFlagStore.recordExternalAppLaunch(appContext, nowElapsed)
        DirectBootFlagStore.recordLastAwakeCheckpoint(
            context = appContext,
            elapsedMs = nowElapsed,
            uptimeMs = SystemClock.uptimeMillis()
        )
    }

    fun resolvedLabelForSlot(slot: ShortcutSlot): String? {
        return appLauncherRepository.resolveLabelForSlot(
            slot = slot,
            prefs = preferences.value,
            installedApps = _installedApps.value
        )
    }

    private fun handleLaunchResult(result: LaunchResult) {
        when (result) {
            is LaunchResult.Launched -> markExternalAppLaunched()
            is LaunchResult.NotFound -> {
                val message = when {
                    result.slot == ShortcutSlot.APPLE_CARPLAY -> {
                        appContext.getString(R.string.msg_carplay_not_configured)
                    }
                    result.slot == null -> {
                        appContext.getString(R.string.msg_utility_not_installed, result.slotLabel)
                    }
                    else -> {
                        appContext.getString(R.string.msg_app_not_found, result.slotLabel)
                    }
                }
                _snackbarEvents.tryEmit(
                    LauncherSnackbarEvent(
                        message = message,
                        actionLabel = result.slot?.let { appContext.getString(R.string.action_assign) },
                        action = result.slot?.let { SnackbarAction.AssignSlot(it) }
                    )
                )
            }
            is LaunchResult.Failed -> {
                _snackbarEvents.tryEmit(
                    LauncherSnackbarEvent(
                        message = appContext.getString(R.string.msg_launch_failed, result.targetLabel)
                    )
                )
            }
        }
    }

    // --- Launcher Settings Mutations ---

    fun setDriverName(name: String) {
        viewModelScope.launch { preferencesRepository.setDriverName(name) }
    }

    fun setWelcomeAnnouncementEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWelcomeAnnouncementEnabled(enabled) }
    }

    fun setSafetyReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSafetyReminderEnabled(enabled) }
    }

    fun setSafetyReminderVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSafetyReminderVoiceEnabled(enabled) }
    }

    fun setWelcomeVideoEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWelcomeVideoEnabled(enabled) }
    }

    fun setVideoScaleMode(mode: VideoScaleMode) {
        viewModelScope.launch { preferencesRepository.setScaleMode(mode) }
    }

    fun setVideoMuted(muted: Boolean) {
        viewModelScope.launch { preferencesRepository.setMuted(muted) }
    }

    fun setPlayOnWakeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPlayOnWakeEnabled(enabled) }
    }

    fun setMinSleepSecondsForWake(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setMinSleepSecondsForWake(seconds) }
    }

    fun importCustomWelcomeVideo(uri: Uri) {
        viewModelScope.launch {
            _isImportingVideo.value = true
            when (val result = preferencesRepository.importCustomWelcomeVideo(uri)) {
                is VideoImportResult.Success -> {
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(
                            message = appContext.getString(
                                R.string.msg_video_imported,
                                result.displayName
                            )
                        )
                    )
                }
                is VideoImportResult.Error -> {
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(
                            message = result.reason.ifBlank {
                                appContext.getString(R.string.msg_video_import_failed)
                            }
                        )
                    )
                }
            }
            _isImportingVideo.value = false
        }
    }

    fun resetToBundledDefaultVideo() {
        viewModelScope.launch {
            preferencesRepository.resetToBundledDefault()
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_video_reset_default)
                )
            )
        }
    }

    fun clearWelcomeVideo() {
        viewModelScope.launch {
            preferencesRepository.clearWelcomeVideo()
        }
    }

    fun assignShortcutPackage(slot: ShortcutSlot, packageName: String, appLabel: String?) {
        viewModelScope.launch {
            preferencesRepository.setShortcutPackage(slot, packageName)
            val slotTitle = when (slot) {
                ShortcutSlot.ANDROID_AUTO -> appContext.getString(R.string.panel_android_auto)
                ShortcutSlot.APPLE_CARPLAY -> appContext.getString(R.string.panel_apple_carplay)
                ShortcutSlot.PHONE -> appContext.getString(R.string.panel_phone)
                ShortcutSlot.MAPS -> appContext.getString(R.string.panel_maps)
                ShortcutSlot.RADIO -> appContext.getString(R.string.nav_radio)
                ShortcutSlot.MUSIC -> appContext.getString(R.string.settings_shortcut_music)
            }
            val msg = if (packageName.isBlank() || appLabel.isNullOrBlank()) {
                appContext.getString(R.string.msg_shortcut_reset, slotTitle)
            } else {
                appContext.getString(R.string.msg_shortcut_saved, slotTitle, appLabel)
            }
            _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = msg))
        }
    }

    // --- Theme Customization, Icon Packs & Smart Notification Panel ---

    fun setThemeId(themeId: AutoDeckThemeId, applySuggestedIcons: Boolean? = null) {
        viewModelScope.launch { preferencesRepository.setThemeId(themeId, applySuggestedIcons) }
    }

    fun setCustomThemeColors(colors: CustomThemeColors) {
        viewModelScope.launch {
            preferencesRepository.setCustomThemeColors(colors, alsoActivateCustomTheme = true)
        }
    }

    fun setIconStyle(style: AutoDeckIconStyle) {
        viewModelScope.launch { preferencesRepository.setIconStyle(style) }
    }

    fun setIconSizePreset(sizePreset: IconSizePreset) {
        viewModelScope.launch { preferencesRepository.setIconSizePreset(sizePreset) }
    }

    fun setIconShapePreset(shapePreset: IconShapePreset) {
        viewModelScope.launch { preferencesRepository.setIconShapePreset(shapePreset) }
    }

    fun applyIconPackConfig(
        style: AutoDeckIconStyle,
        sizePreset: IconSizePreset,
        shapePreset: IconShapePreset
    ) {
        viewModelScope.launch {
            preferencesRepository.applyIconPackConfig(style, sizePreset, shapePreset)
        }
    }

    fun restoreOriginalIcons() {
        viewModelScope.launch { preferencesRepository.restoreOriginalIcons() }
    }

    fun setAutoCoordinateIcons(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoCoordinateIcons(enabled) }
    }

    fun setNotificationPanelEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationPanelEnabled(enabled) }
    }

    fun setHideSensitiveNotificationPreviews(hide: Boolean) {
        viewModelScope.launch { preferencesRepository.setHideSensitiveNotificationPreviews(hide) }
    }

    fun setNotificationAppFilter(allowAll: Boolean, allowedPackages: Set<String>) {
        viewModelScope.launch {
            preferencesRepository.setNotificationAppFilter(allowAll, allowedPackages)
        }
    }

    fun dismissNotification(key: String) {
        AutoDeckNotificationListenerService.dismissNotification(key)
    }

    fun dismissAllNotifications() {
        AutoDeckNotificationListenerService.dismissAllClearable()
    }

    fun refreshSmartNotifications() {
        AutoDeckNotificationListenerService.refreshFromSystem()
    }

    // --- 3D Audio Equalizer & Sound Experience ---

    fun setEqualizerScreenVisible(visible: Boolean) {
        audioEffectEngine.setEqualizerScreenVisible(visible)
    }

    fun onVisualizerPermissionResult(granted: Boolean) {
        if (granted) {
            audioEffectEngine.refreshCapabilitiesAndPermissions()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.eq_visualizer_permission_needed)
                )
            )
        }
    }

    fun setEqualizerMasterEnabled(enabled: Boolean) {
        updateEqualizerConfig { it.copy(masterEnabled = enabled) }
    }

    fun selectEqualizerPreset(preset: SoundPreset) {
        updateEqualizerConfig { current ->
            if (preset == SoundPreset.CUSTOM) {
                current.copy(selectedPreset = SoundPreset.CUSTOM)
            } else {
                current.copy(
                    masterEnabled = true,
                    selectedPreset = preset,
                    activeCustomProfileId = "",
                    bandLevelsDb = preset.tenBandDb,
                    bassToneDb = 0f,
                    midToneDb = 0f,
                    trebleToneDb = 0f,
                    concertModeEnabled = if (preset == SoundPreset.CONCERT_3D) true else current.concertModeEnabled,
                    bassBoostEnabled = if (preset == SoundPreset.DEEP_BASS || preset == SoundPreset.POWERFUL_BASS) {
                        true
                    } else {
                        current.bassBoostEnabled
                    },
                    bassIntensityPercent = if (preset.suggestedBassIntensity > 0 &&
                        (preset == SoundPreset.DEEP_BASS || preset == SoundPreset.POWERFUL_BASS)
                    ) {
                        preset.suggestedBassIntensity
                    } else {
                        current.bassIntensityPercent
                    }
                )
            }
        }
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelDb: Float) {
        if (bandIndex !in 0..9) return
        updateEqualizerConfig { current ->
            val updated = EqualizerDspMath.normalizeTenBands(current.bandLevelsDb).toMutableList()
            updated[bandIndex] = levelDb.coerceIn(
                EqualizerConfig.MIN_SAFE_BAND_DB,
                EqualizerConfig.MAX_SAFE_BAND_DB
            )
            current.copy(
                selectedPreset = SoundPreset.CUSTOM,
                activeCustomProfileId = "",
                bandLevelsDb = updated
            )
        }
    }

    fun setEqualizerTone(bassDb: Float, midDb: Float, trebleDb: Float) {
        updateEqualizerConfig { current ->
            current.copy(
                bassToneDb = bassDb.coerceIn(-6f, 6f),
                midToneDb = midDb.coerceIn(-6f, 6f),
                trebleToneDb = trebleDb.coerceIn(-6f, 6f)
            )
        }
    }

    fun setEqualizerBalance(balance: Float) {
        updateEqualizerConfig { current ->
            current.copy(balance = balance.coerceIn(-1f, 1f))
        }
    }

    fun setEqualizerLoudness(enabled: Boolean, percent: Int) {
        updateEqualizerConfig { current ->
            current.copy(
                loudnessEnabled = enabled,
                loudnessPercent = percent.coerceIn(0, 100)
            )
        }
    }

    fun setEqualizerConcertModeEnabled(enabled: Boolean) {
        updateEqualizerConfig { current ->
            current.copy(
                masterEnabled = if (enabled) true else current.masterEnabled,
                concertModeEnabled = enabled
            )
        }
    }

    fun selectEqualizerConcertSpace(space: ConcertSpacePreset) {
        updateEqualizerConfig { current ->
            current.copy(
                masterEnabled = true,
                concertModeEnabled = true,
                concertSpace = space,
                soundstageWidthPercent = space.defaultWidthPercent,
                musicClarityPercent = space.defaultMusicClarity,
                vocalClarityPercent = space.defaultVocalClarity,
                controlledBassPercent = space.defaultControlledBass
            )
        }
    }

    fun setEqualizerConcertParams(
        widthPercent: Int,
        musicClarityPercent: Int,
        vocalClarityPercent: Int,
        controlledBassPercent: Int
    ) {
        updateEqualizerConfig { current ->
            current.copy(
                soundstageWidthPercent = widthPercent.coerceIn(0, 100),
                musicClarityPercent = musicClarityPercent.coerceIn(0, 100),
                vocalClarityPercent = vocalClarityPercent.coerceIn(0, 100),
                controlledBassPercent = controlledBassPercent.coerceIn(0, 100)
            )
        }
    }

    fun setEqualizerBassBoostEnabled(enabled: Boolean) {
        updateEqualizerConfig { current ->
            current.copy(
                masterEnabled = if (enabled) true else current.masterEnabled,
                bassBoostEnabled = enabled
            )
        }
    }

    fun selectEqualizerBassMode(mode: BassModePreset) {
        updateEqualizerConfig { current ->
            current.copy(
                masterEnabled = true,
                bassBoostEnabled = true,
                bassMode = mode,
                bassIntensityPercent = mode.defaultIntensity,
                lowFrequencyControlPercent = mode.defaultLowFreqFocus
            )
        }
    }

    fun setEqualizerBassParams(intensityPercent: Int, lowFreqFocusPercent: Int) {
        updateEqualizerConfig { current ->
            current.copy(
                bassIntensityPercent = intensityPercent.coerceIn(0, 100),
                lowFrequencyControlPercent = lowFreqFocusPercent.coerceIn(0, 100)
            )
        }
    }

    fun saveCustomEqualizerProfile(name: String) {
        val cleanName = name.trim().take(28)
        if (cleanName.isEmpty()) return
        val current = preferences.value.equalizerConfig
        val profile = CustomEqualizerProfile(
            id = "custom_${System.currentTimeMillis()}",
            name = cleanName,
            bandLevelsDb = EqualizerDspMath.normalizeTenBands(current.bandLevelsDb),
            bassToneDb = current.bassToneDb,
            midToneDb = current.midToneDb,
            trebleToneDb = current.trebleToneDb,
            concertModeEnabled = current.concertModeEnabled,
            concertSpace = current.concertSpace,
            bassBoostEnabled = current.bassBoostEnabled,
            bassMode = current.bassMode,
            bassIntensityPercent = current.bassIntensityPercent
        )
        viewModelScope.launch {
            preferencesRepository.saveCustomEqualizerProfile(profile)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_eq_profile_saved, cleanName)
                )
            )
        }
    }

    fun loadCustomEqualizerProfile(profile: CustomEqualizerProfile) {
        updateEqualizerConfig { current ->
            current.copy(
                masterEnabled = true,
                selectedPreset = SoundPreset.CUSTOM,
                activeCustomProfileId = profile.id,
                bandLevelsDb = EqualizerDspMath.normalizeTenBands(profile.bandLevelsDb),
                bassToneDb = profile.bassToneDb,
                midToneDb = profile.midToneDb,
                trebleToneDb = profile.trebleToneDb,
                concertModeEnabled = profile.concertModeEnabled,
                concertSpace = profile.concertSpace,
                bassBoostEnabled = profile.bassBoostEnabled,
                bassMode = profile.bassMode,
                bassIntensityPercent = profile.bassIntensityPercent
            )
        }
    }

    fun deleteCustomEqualizerProfile(profileId: String) {
        viewModelScope.launch {
            preferencesRepository.deleteCustomEqualizerProfile(profileId)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_eq_profile_deleted)
                )
            )
        }
    }

    fun resetEqualizerToDefaults() {
        val defaults = EqualizerConfig.defaultConfig()
        audioEffectEngine.updateConfig(defaults, preferences.value.customEqualizerProfiles)
        viewModelScope.launch {
            preferencesRepository.resetEqualizerToDefaults()
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_eq_reset_done)
                )
            )
        }
    }

    private fun updateEqualizerConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        val updated = transform(preferences.value.equalizerConfig)
        audioEffectEngine.updateConfig(updated, preferences.value.customEqualizerProfiles)
        viewModelScope.launch {
            preferencesRepository.setEqualizerConfig(updated)
        }
    }

    // --- Connectivity Center Feedback & Vendor Launch Helpers ---

    fun handleConnectivityResult(
        result: ConnectivityActionResult,
        onNeedPermissions: (List<String>) -> Unit = {},
        openSystemBluetoothOnHandoff: Boolean = false
    ) {
        when (result) {
            is ConnectivityActionResult.Success -> {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = result.message))
            }
            is ConnectivityActionResult.SystemHandoff -> {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = result.message))
                if (openSystemBluetoothOnHandoff) {
                    openBluetoothSettings()
                }
            }
            is ConnectivityActionResult.PermissionNeeded -> {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = result.rationale))
                onNeedPermissions(result.permissions)
            }
            is ConnectivityActionResult.Unavailable -> {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = result.message))
            }
        }
    }

    fun launchVendorBluetoothApp(packageName: String) {
        handleLaunchResult(appLauncherRepository.launchPackage(packageName, "Head-Unit Bluetooth"))
    }

    override fun onCleared() {
        super.onCleared()
        stageCoordinatorJob?.cancel()
        voiceAutoDismissJob?.cancel()
        micTestTimeoutJob?.cancel()
        WakeWordServiceCoordinator.stopForegroundWakeWord(appContext, releaseModel = true)
        offlineVoiceRecognizer.shutdown()
        startupVoiceAnnouncer.shutdown()
        packageChangeMonitor.stop()
        systemStatusMonitor.stop()
        volumeController.stop()
        mediaSessionBridge.stop()
        connectivity.stop()
        audioEffectEngine.release()
        uiSoundEngine.release()
    }

    companion object {
        private const val STAGE_1_MIN_DISPLAY_MS = 4_200L
        private const val STAGE_1_TTS_TIMEOUT_MS = 10_000L
        private const val STAGE_TRANSITION_BREATH_MS = 450L
        private const val STAGE_3_SILENT_DISPLAY_MS = 9_000L
        private const val STAGE_3_TTS_TIMEOUT_MS = 28_000L
        private const val STAGE_3_POST_SPEECH_HOLD_MS = 1_500L
    }
}
