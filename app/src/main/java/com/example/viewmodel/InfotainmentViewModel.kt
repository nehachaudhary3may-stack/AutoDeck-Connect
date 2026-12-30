package com.example.viewmodel

import android.Manifest
import android.app.Activity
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
import com.example.camera.VehicleCameraController
import com.example.connectivity.ActiveCallState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivityActionResult
import com.example.connectivity.ConnectivityCoordinator
import com.example.connectivity.ConnectivitySection
import com.example.connectivity.ConnectivityTransportSummary
import com.example.connectivity.ContactsUiState
import com.example.connectivity.RecentCallsUiState
import com.example.data.CoreDocumentKind
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.CustomVehicleDocument
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentRenewalEngine
import com.example.data.DocumentRenewalSubmission
import com.example.data.LauncherPreferences
import com.example.data.LauncherPreferencesRepository
import com.example.data.ResolvedVideoSource
import com.example.data.ShortcutSlot
import com.example.data.TrackedVehicleDocument
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleDocumentAttachmentStore
import com.example.data.VehicleProfile
import com.example.data.VideoImportResult
import com.example.menu.InstalledAppMenuCustomization
import com.example.menu.MenuReorderHelper
import com.example.menu.MenuShortcutCustomization
import com.example.menu.QuietModeConfig
import com.example.menu.ValetAuthMode
import com.example.menu.ValetCredentialHasher
import com.example.menu.ValetLockoutConfig
import com.example.menu.ValetModeConfig
import com.example.menu.ValetPinHasher
import com.example.menu.ValetSecurityEngine
import com.example.menu.ValetVerificationResult
import com.example.menu.VehicleShortcutId
import com.example.ui.icons.CustomShortcutIconCache
import com.example.ui.icons.UniversalIconMode
import com.example.data.VideoScaleMode
import com.example.data.WallpaperImportResult
import com.example.data.WelcomeTriggerReason
import com.example.data.WelcomeVideoSource
import com.example.launcher.AppLauncherRepository
import com.example.launcher.HomePage2TileId
import com.example.launcher.InstalledApp
import com.example.launcher.LaunchResult
import com.example.launcher.PackageChangeMonitor
import com.example.launcher.PersonalAppShortcut
import com.example.launcher.ShortcutIconKey
import com.example.maps.AutoDeckMapsController
import com.example.maps.AutoDeckMapsUiState
import com.example.media.AutoDeckNotificationListenerService
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.UsbMusicEngine
import com.example.music.UsbMusicUiState
import com.example.video.VideoLibraryRepository
import com.example.video.VideoSourceOrigin
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.SmartNotificationEngine
import com.example.notifications.SmartNotificationUiState
import com.example.reminders.SmartReminderCoordinator
import com.example.reminders.SmartReminderSnapshot
import com.example.reminders.SmartReminderTrigger
import com.example.startup.AndroidSystemClockProvider
import com.example.startup.DirectBootFlagStore
import com.example.startup.PlayableVideoCandidate
import com.example.startup.StartupVoiceAnnouncer
import com.example.startup.WelcomeTriggerDecision
import com.example.startup.WelcomeTriggerEngine
import com.example.system.BrightnessUiState
import com.example.system.MediaVolumeController
import com.example.system.SystemQuickControlHelper
import com.example.system.SystemStatusMonitor
import com.example.system.SystemStatusState
import com.example.system.UiSoundEngine
import com.example.system.VolumeUiState
import com.example.voice.OfflineRecognitionStatus
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.OfflineVoiceRecognizer
import com.example.voice.PhraseValidationResult
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandCustomizerConfig
import com.example.voice.VoiceCommandCustomizerValidator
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
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.DynamicClockThemeResolver
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.icons.AutoDeckIconBitmapCache
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.CalendarWidgetRepository
import com.example.widgets.WeatherWidgetRepository
import com.example.widgets.WidgetCalendarSnapshot
import com.example.widgets.WidgetThemeMode
import com.example.widgets.WidgetWeatherSnapshot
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
        val sequenceId: Long,
        val startupConfig: com.example.startup.StartupExperienceConfig = com.example.startup.StartupExperienceConfig()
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
        val sequenceId: Long,
        val customSafetyNote: String = ""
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
    data object OpenMaps : VoiceNavigationEvent
    data object OpenMusicSource : VoiceNavigationEvent
    data object OpenBluetooth : VoiceNavigationEvent
    data object OpenVideoPlayer : VoiceNavigationEvent
    data object OpenDriveMode : VoiceNavigationEvent
    data object OpenVehicleCare : VoiceNavigationEvent
    data object OpenConnectivity : VoiceNavigationEvent
    data object OpenParkingCentre : VoiceNavigationEvent
    data object OpenWidgetDashboard : VoiceNavigationEvent
    data object OpenKnowledgeCentre : VoiceNavigationEvent
}

enum class VehicleOnboardingMode {
    NONE,
    FIRST_TIME,
    EDIT_EXISTING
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
    val mapsController = AutoDeckMapsController(appContext, viewModelScope)
    val mapsState: StateFlow<AutoDeckMapsUiState> = mapsController.uiState
    val vehicleCameraController = VehicleCameraController(appContext)
    val documentAttachmentStore = VehicleDocumentAttachmentStore(appContext)
    private val weatherWidgetRepository = WeatherWidgetRepository(appContext)
    private val calendarWidgetRepository = CalendarWidgetRepository(appContext)
    private val journeyJournalRepository = com.example.journey.JourneyJournalRepository(
        java.io.File(appContext.filesDir, "journey_journal.json")
    )
    val journeyEntries: StateFlow<List<com.example.journey.JourneyEntry>> =
        journeyJournalRepository.journeys
    private val parkingMemoryRepository = com.example.parking.ParkingMemoryRepository(
        java.io.File(appContext.filesDir, "parking_memory.json")
    )
    val parkingRecords: StateFlow<List<com.example.parking.ParkingSpotRecord>> =
        parkingMemoryRepository.records
    val smartAutomationCoordinator = com.example.automation.SmartAutomationCoordinator(appContext)
    val automationState: StateFlow<com.example.automation.SmartAutomationUiState> =
        smartAutomationCoordinator.uiState
    private val _automationNavigationEvents = MutableSharedFlow<com.example.automation.AutomationScreenTarget>(extraBufferCapacity = 8)
    val automationNavigationEvents: SharedFlow<com.example.automation.AutomationScreenTarget> =
        _automationNavigationEvents.asSharedFlow()
    private var lastObservedOnlineState: Boolean? = null

    private val _hasLoadedPreferences = MutableStateFlow(false)
    val hasLoadedPreferences: StateFlow<Boolean> = _hasLoadedPreferences.asStateFlow()

    private val _isEditingVehicleProfile = MutableStateFlow(false)

    val preferences: StateFlow<LauncherPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = LauncherPreferences()
        )

    private val _primaryClockMusicState = MutableStateFlow(com.example.widgets.ClockMusicSlotState())
    val primaryClockMusicState: StateFlow<com.example.widgets.ClockMusicSlotState> =
        _primaryClockMusicState.asStateFlow()

    val vehicleOnboardingMode: StateFlow<VehicleOnboardingMode> = combine(
        _hasLoadedPreferences,
        preferences,
        _isEditingVehicleProfile
    ) { loaded, prefs, editing ->
        when {
            !loaded -> VehicleOnboardingMode.NONE
            !prefs.vehicleProfile.isConfigured -> VehicleOnboardingMode.FIRST_TIME
            editing -> VehicleOnboardingMode.EDIT_EXISTING
            else -> VehicleOnboardingMode.NONE
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = VehicleOnboardingMode.NONE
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
                albumName = usbTrack.album,
                albumArt = pb.currentArtwork,
                isPlaying = pb.isPlaying,
                positionMs = pb.positionMs,
                durationMs = pb.durationMs.coerceAtLeast(usbTrack.durationMs),
                shuffleEnabled = pb.shuffleEnabled,
                repeatMode = pb.repeatMode,
                activePackageName = appContext.packageName,
                activeAppLabel = when {
                    usbTrack.isDemoTrack -> "Demo Music"
                    usbTrack.origin == com.example.music.MusicSourceOrigin.INTERNAL_STORAGE ||
                        usbTrack.origin == com.example.music.MusicSourceOrigin.SINGLE_FILE -> "Local Music"
                    else -> "USB Music"
                }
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

    private var lastRecordedNotifSignature: String = ""

    val smartNotifications: StateFlow<SmartNotificationUiState> = combine(
        preferences,
        mediaState,
        AutoDeckNotificationListenerService.activeNotificationsFlow,
        systemStatus,
        usbMusicEngine.uiState
    ) { prefs, media, rawList, sysStatus, usbState ->
        val usbCount = usbState.detectedVolumes
            .count { it.isRemovableUsb && it.isMounted }
            .coerceAtLeast(usbState.storageRoots.count { it.isAvailable })
        val internalAlerts = SmartNotificationEngine.buildInternalAlerts(
            selfPackageName = appContext.packageName,
            vehicleProfile = prefs.vehicleProfile,
            systemStatus = sysStatus,
            mediaState = media,
            usbStorageCount = usbCount
        )
        val merged = SmartNotificationEngine.mergeAndDeduplicate(
            internalAlerts = internalAlerts,
            deviceNotifications = rawList,
            dismissedDedupKeys = prefs.dismissedNotificationKeys,
            selfPackageName = appContext.packageName,
            allowAllApps = prefs.notificationFilterAllApps,
            allowedPackages = prefs.notificationAllowedPackages,
            categoryPreferences = prefs.notificationCategoryPrefs
        ).let { items -> prefs.quietModeConfig.filterNotifications(items) }
        val sig = merged.joinToString("|") { it.effectiveDedupKey }
        if (sig.isNotEmpty() && sig != lastRecordedNotifSignature) {
            val updatedHistory = SmartNotificationEngine.recordToHistory(
                existing = prefs.notificationHistory,
                activeItems = merged
            )
            if (updatedHistory != prefs.notificationHistory) {
                lastRecordedNotifSignature = sig
                viewModelScope.launch {
                    preferencesRepository.saveNotificationHistory(updatedHistory)
                }
            }
        }
        SmartNotificationUiState(
            isEnabled = prefs.notificationPanelEnabled,
            hasNotificationAccess = media.hasNotificationAccess,
            hasPostNotificationsPermission = hasNotificationPermission(),
            hideSensitivePreviews = prefs.hideSensitiveNotificationPreviews,
            allowAllApps = prefs.notificationFilterAllApps,
            allowedPackages = prefs.notificationAllowedPackages,
            categoryPreferences = prefs.notificationCategoryPrefs,
            visibleNotifications = merged,
            rawNotificationCount = rawList.size + internalAlerts.size,
            history = prefs.notificationHistory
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

    private val videoLibraryRepository = VideoLibraryRepository(appContext)
    private val _videoHubSummary = MutableStateFlow(0 to false)
    val videoHubSummary: StateFlow<Pair<Int, Boolean>> = _videoHubSummary.asStateFlow()

    val connectivityTransportSummary: StateFlow<ConnectivityTransportSummary> = combine(
        systemStatus,
        usbMusicEngine.uiState,
        externalMediaState,
        preferences,
        _installedApps
    ) { sys, usb, extMedia, prefs, apps ->
        val removableDrives = usb.detectedVolumes.filter { it.isRemovableUsb && it.isMounted }
        val extSource = MediaSessionBridge.classifyExternalAudioSource(
            mediaState = extMedia,
            isBluetoothA2dpActive = bluetoothState.value.isA2dpActive,
            isBluetoothConnected = bluetoothState.value.connectedDevice != null
        )
        val aaLabel = appLauncherRepository.resolveLabelForSlot(ShortcutSlot.ANDROID_AUTO, prefs, apps)
        val cpLabel = appLauncherRepository.resolveLabelForSlot(ShortcutSlot.APPLE_CARPLAY, prefs, apps)
        ConnectivityTransportSummary(
            usbDriveLabels = removableDrives.map { it.label },
            usbDeviceNames = sys.connectedUsbDeviceNames,
            androidAutoInstalled = appLauncherRepository.isAndroidAutoAvailable(prefs, apps),
            androidAutoAppLabel = aaLabel,
            androidAutoActiveSession = extSource == ExternalAudioSourceType.ANDROID_AUTO,
            appleCarPlayInstalled = appLauncherRepository.isAppleCarPlayAvailable(prefs, apps),
            appleCarPlayAppLabel = cpLabel,
            appleCarPlayActiveSession = extSource == ExternalAudioSourceType.APPLE_CARPLAY
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ConnectivityTransportSummary()
    )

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
    val ttsEngineSnapshot: StateFlow<com.example.voice.TtsEngineSnapshot> =
        startupVoiceAnnouncer.engineSnapshot

    private val _voiceSessionState = MutableStateFlow<VoiceSessionState>(VoiceSessionState.Idle)
    val voiceSessionState: StateFlow<VoiceSessionState> = _voiceSessionState.asStateFlow()

    private val _voiceNavigationEvents = MutableSharedFlow<VoiceNavigationEvent>(extraBufferCapacity = 4)
    val voiceNavigationEvents: SharedFlow<VoiceNavigationEvent> = _voiceNavigationEvents.asSharedFlow()

    private val _wakeWordUiState = MutableStateFlow(WakeWordUiState())
    val wakeWordUiState: StateFlow<WakeWordUiState> = _wakeWordUiState.asStateFlow()

    private val _brightnessState = MutableStateFlow(SystemQuickControlHelper.readBrightnessState(appContext))
    val brightnessState: StateFlow<BrightnessUiState> = _brightnessState.asStateFlow()

    private val _widgetWeather = MutableStateFlow(weatherWidgetRepository.readCachedSnapshot())
    val widgetWeather: StateFlow<WidgetWeatherSnapshot> = _widgetWeather.asStateFlow()

    private val _widgetCalendar = MutableStateFlow(WidgetCalendarSnapshot())
    val widgetCalendar: StateFlow<WidgetCalendarSnapshot> = _widgetCalendar.asStateFlow()

    val smartReminderSnapshot: StateFlow<SmartReminderSnapshot> = SmartReminderCoordinator.snapshot
    val drivingReminderHistory: StateFlow<List<com.example.reminders.DrivingReminderHistoryEntry>> =
        com.example.reminders.DrivingReminderCoordinator.history
    val drivingBreakTimerState: StateFlow<com.example.reminders.BreakTimerState> =
        com.example.reminders.DrivingReminderCoordinator.breakTimer

    private var isForegroundActive = false
    private var isEvaluatingStartup = false
    private var hasTriggeredInitialReminderCheck = false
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
        com.example.reminders.DrivingReminderCoordinator.hydrate(appContext)
        viewModelScope.launch {
            journeyJournalRepository.load()
            parkingMemoryRepository.load()
        }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _hasLoadedPreferences.value = true
                if (!hasTriggeredInitialReminderCheck &&
                    (prefs.vehicleProfile.isConfigured ||
                        com.example.data.VehicleDateHelper.hasAnyDocumentExpiryDates(prefs.vehicleProfile))
                ) {
                    hasTriggeredInitialReminderCheck = true
                    SmartReminderCoordinator.onAutoDeckStartedAsync(appContext, prefs.vehicleProfile)
                }
                uiSoundEngine.updateSettings(
                    enabled = prefs.uiSoundsEnabled && !prefs.quietModeConfig.shouldSilenceClickSounds(),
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
                startupVoiceAnnouncer.applyStudioConfig(prefs.voiceFeedbackStudioConfig)
                wakeWordEngine.updateCommandCustomizerConfig(prefs.voiceCommandCustomizerConfig)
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
            combine(usbMusicEngine.uiState, connectivity.bluetoothState) { usb, bt ->
                val resolvedOrigin = usb.playback.currentTrack?.origin ?: when (usb.sourceFilter) {
                    com.example.music.MusicSourceFilter.LOCAL_DEVICE ->
                        com.example.music.MusicSourceOrigin.INTERNAL_STORAGE
                    com.example.music.MusicSourceFilter.USB_DRIVE ->
                        com.example.music.MusicSourceOrigin.USB_DRIVE
                    com.example.music.MusicSourceFilter.ALL -> null
                }
                resolvedOrigin to bt.isA2dpActive
            }.collect { (origin, btAudio) ->
                audioEffectEngine.updateSourceContext(
                    nativeOrigin = origin,
                    bluetoothAudioConnected = btAudio
                )
            }
        }
        viewModelScope.launch {
            voskModelManager.installBundledModelFromAssetsIfPresent()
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
        refreshQuickControls()
        vehicleCameraController.refreshCameras()
        mediaSessionBridge.start()
        audioEffectEngine.startMonitoring()
        usbMusicEngine.refreshDetectedVolumesOnly()
        refreshVideoHubSummary()
        AutoDeckNotificationListenerService.refreshFromSystem()
        refreshVoiceAvailability()
        viewModelScope.launch {
            refreshVoskModelInfo()
            val prefs = preferencesRepository.currentPreferences()
            syncWakeWordService(prefs)
            if (prefs.vehicleProfile.isConfigured ||
                com.example.data.VehicleDateHelper.hasAnyDocumentExpiryDates(prefs.vehicleProfile)
            ) {
                hasTriggeredInitialReminderCheck = true
                SmartReminderCoordinator.onAutoDeckStartedAsync(appContext, prefs.vehicleProfile)
            } else {
                SmartReminderCoordinator.ensurePeriodicWorkScheduled(appContext)
            }
        }
        evaluateWelcomeTrigger()
    }

    fun onActivityResumed() {
        viewModelScope.launch {
            val prefs = preferencesRepository.currentPreferences()
            if (prefs.vehicleProfile.isConfigured ||
                com.example.data.VehicleDateHelper.hasAnyDocumentExpiryDates(prefs.vehicleProfile)
            ) {
                SmartReminderCoordinator.onAutoDeckStartedAsync(appContext, prefs.vehicleProfile)
            }
        }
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
                SmartReminderCoordinator.onVehicleConnectionEventAsync(
                    context = appContext,
                    connectionDetail = "Vehicle ACC / ignition wake"
                )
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
            wakeWordEngine.updateInstalledAppPhrases(loaded.map { it.label })
        }
    }

    fun refreshVideoHubSummary() {
        viewModelScope.launch(Dispatchers.IO) {
            val scan = videoLibraryRepository.scanLibrary()
            val hasUsbVideo = scan.detectedVolumes.any { it.isRemovableUsb && it.isMounted } ||
                scan.videos.any { it.origin == VideoSourceOrigin.USB_DRIVE }
            _videoHubSummary.value = scan.videos.size to hasUsbVideo
        }
    }

    private fun evaluateWelcomeTrigger() {
        if (_startupSequenceState.value !is StartupSequenceState.Home || isEvaluatingStartup) return
        isEvaluatingStartup = true
        viewModelScope.launch {
            try {
                val prefs = preferencesRepository.currentPreferences()
                if (!prefs.vehicleProfile.isConfigured) {
                    return@launch
                }
                if (prefs.startupExperienceConfig.effectivePlaybackMode == com.example.startup.StartupAnimationPlaybackMode.SKIP) {
                    DirectBootFlagStore.clearScreenOff(appContext)
                    DirectBootFlagStore.clearExternalAppLaunch(appContext)
                    DirectBootFlagStore.recordLastAwakeCheckpoint(
                        context = appContext,
                        elapsedMs = SystemClock.elapsedRealtime(),
                        uptimeMs = SystemClock.uptimeMillis()
                    )
                    if (prefs.pendingWakeTimestampMs > 0L) {
                        preferencesRepository.clearPendingWake()
                    }
                    return@launch
                }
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
     * Previews an unsaved Startup Experience Studio draft through the full startup sequence
     * without mutating persisted DataStore boot preferences.
     */
    fun previewStartupExperience(
        config: com.example.startup.StartupExperienceConfig,
        driverName: String,
        welcomeVoiceEnabled: Boolean,
        safetyReminderEnabled: Boolean,
        safetyReminderVoiceEnabled: Boolean,
        videoSource: WelcomeVideoSource
    ) {
        viewModelScope.launch {
            val current = preferencesRepository.currentPreferences()
            val previewPrefs = current.copy(
                driverName = driverName.trim().take(40),
                welcomeAnnouncementEnabled = welcomeVoiceEnabled,
                safetyReminderEnabled = safetyReminderEnabled,
                safetyReminderVoiceEnabled = safetyReminderVoiceEnabled,
                videoSource = videoSource,
                welcomeVideoEnabled = videoSource != WelcomeVideoSource.NONE,
                startupExperienceConfig = config.sanitized()
            )
            beginFourStageStartupSequence(previewPrefs, WelcomeTriggerReason.MANUAL_PREVIEW)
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

        val isDayTheme = com.example.ui.theme.AutoDeckThemeEngine
            .resolvePalette(prefs.themeId)
            .isLightTheme
        val effectiveConfig = prefs.startupExperienceConfig.resolvedForTheme(isDayTheme)

        val effectiveDriverName = effectiveConfig.resolvedDisplayName(prefs.driverName)
        _startupSequenceState.value = StartupSequenceState.HyundaiWelcome(
            driverName = effectiveDriverName,
            reason = reason,
            announcementEnabled = prefs.welcomeAnnouncementEnabled,
            sequenceId = seqId,
            startupConfig = effectiveConfig
        )

        stageCoordinatorJob = viewModelScope.launch {
            val playbackMode = effectiveConfig.effectivePlaybackMode
            val minVisualHoldMs = when (playbackMode) {
                com.example.startup.StartupAnimationPlaybackMode.SKIP -> 0L
                com.example.startup.StartupAnimationPlaybackMode.DISABLED -> 350L
                com.example.startup.StartupAnimationPlaybackMode.REDUCED ->
                    effectiveConfig.effectiveAnimationDurationMs().toLong().coerceAtLeast(350L)
                com.example.startup.StartupAnimationPlaybackMode.FULL ->
                    effectiveConfig.effectiveAnimationDurationMs().toLong().coerceAtLeast(800L)
            }
            val startedAt = System.currentTimeMillis()

            if (prefs.welcomeAnnouncementEnabled && playbackMode != com.example.startup.StartupAnimationPlaybackMode.SKIP) {
                val speechDone = CompletableDeferred<Unit>()
                val greetingText = if (prefs.voiceFeedbackStudioConfig.hasCustomGreeting &&
                    !effectiveConfig.dayNightExperienceEnabled
                ) {
                    com.example.voice.VoiceFeedbackTemplates.resolveGreeting(
                        prefs.voiceFeedbackStudioConfig.greetingTemplate,
                        prefs.driverName
                    )
                } else {
                    effectiveConfig.resolvedSpeech(prefs.driverName)
                }
                val greetingVol = (prefs.voiceResponseVolumePercent.coerceIn(0, 100) / 100f)
                    .takeIf { it > 0f } ?: 1.0f
                startupVoiceAnnouncer.speak(
                    text = greetingText,
                    utteranceId = "autodeck_stage1_$seqId",
                    volumeFraction = greetingVol,
                    onCompleted = { speechDone.complete(Unit) }
                )
                withTimeoutOrNull(STAGE_1_TTS_TIMEOUT_MS) {
                    speechDone.await()
                }
                // Ensure the full Hyundai fade-in visual always finishes gracefully
                val elapsed = System.currentTimeMillis() - startedAt
                val remaining = (minVisualHoldMs - elapsed).coerceAtLeast(STAGE_TRANSITION_BREATH_MS)
                delay(remaining)
            } else if (minVisualHoldMs > 0L) {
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

    fun skipStartupToHome() {
        stageCoordinatorJob?.cancel()
        startupVoiceAnnouncer.stop()
        activeSequenceId += 1L
        _startupSequenceState.value = StartupSequenceState.Home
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

        val isDayTheme = com.example.ui.theme.AutoDeckThemeEngine
            .resolvePalette(prefs.themeId)
            .isLightTheme
        val shouldPlayVideo = prefs.startupExperienceConfig.shouldPlayWelcomeVideoForTheme(
            isDayTheme = isDayTheme,
            globalVideoEnabled = prefs.welcomeVideoEnabled && prefs.videoSource != WelcomeVideoSource.NONE
        )
        if (!shouldPlayVideo) {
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
            sequenceId = seqId,
            customSafetyNote = prefs.startupExperienceConfig.safetyReminderCustomNote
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
    fun onExternalMediaToggleShuffle() = mediaSessionBridge.toggleShuffle()
    fun onExternalMediaCycleRepeat() = mediaSessionBridge.cycleRepeat()
    fun selectExternalMediaSession(packageName: String?) = mediaSessionBridge.selectSession(packageName)

    // --- Real Android Media Volume Controls ---

    fun onVolumePercentChange(percent: Int) = volumeController.setVolumePercent(percent)
    fun onToggleVolumeMute() = volumeController.toggleMute()
    fun refreshVolume() = volumeController.refresh()

    // --- Quick Controls (Brightness, Wi-Fi, Hotspot, Bluetooth) ---

    fun refreshQuickControls() {
        _brightnessState.value = SystemQuickControlHelper.readBrightnessState(appContext)
        systemStatusMonitor.refreshConnectivitySnapshot()
        volumeController.refresh()
    }

    fun setScreenBrightnessPercent(percent: Int, activity: Activity?) {
        _brightnessState.value = SystemQuickControlHelper.applyBrightnessPercent(appContext, activity, percent)
    }

    fun openWriteSettingsPermission() {
        if (SystemQuickControlHelper.openWriteSettingsPermission(appContext)) {
            markExternalAppLaunched()
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, "System Brightness Settings")
                )
            )
        }
    }

    fun toggleWifiQuickControl() {
        if (!SystemQuickControlHelper.toggleWifiOrOpenSettings(appContext)) {
            openWifiSettings()
        } else {
            systemStatusMonitor.refreshConnectivitySnapshot()
        }
    }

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

    fun setScreensaverClockStyle(style: DynamicClockStyle) {
        viewModelScope.launch { preferencesRepository.setScreensaverClockStyle(style) }
    }

    fun setScreensaverThemeMode(mode: ScreensaverThemeMode) {
        viewModelScope.launch { preferencesRepository.setScreensaverThemeMode(mode) }
    }

    fun toggleScreensaverDarkBeigeTheme(isAppLightTheme: Boolean) {
        val currentMode = preferences.value.screensaverThemeMode
        val currentlyBeige = when (currentMode) {
            ScreensaverThemeMode.BEIGE -> true
            ScreensaverThemeMode.DARK -> false
            ScreensaverThemeMode.AUTO_FOLLOW -> isAppLightTheme
        }
        val next = if (currentlyBeige) ScreensaverThemeMode.DARK else ScreensaverThemeMode.BEIGE
        viewModelScope.launch { preferencesRepository.setScreensaverThemeMode(next) }
    }

    fun setScreensaverTapToExit(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScreensaverTapToExit(enabled) }
    }

    fun setScreensaverShowSeconds(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setScreensaverShowSeconds(enabled) }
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
        if (slot == ShortcutSlot.ANDROID_AUTO || slot == ShortcutSlot.APPLE_CARPLAY) {
            val slotName = if (slot == ShortcutSlot.ANDROID_AUTO) "Android Auto" else "Apple CarPlay"
            SmartReminderCoordinator.onVehicleConnectionEventAsync(
                context = appContext,
                connectionDetail = "$slotName projection launch"
            )
        }
        val result = appLauncherRepository.launchSlot(
            slot = slot,
            prefs = preferences.value,
            installedApps = _installedApps.value
        )
        handleLaunchResult(result)
    }

    fun launchInstalledApp(app: InstalledApp) {
        val result = appLauncherRepository.launchInstalledApp(app)
        handleLaunchResult(result)
        if (result is LaunchResult.Launched) {
            recordRecentAppLaunch(app.packageName, app.label, app.activityName)
            viewModelScope.launch {
                if (preferences.value.recentActivityConfig.historyEnabled) {
                    preferencesRepository.recordRecentApp(app.packageName)
                }
                preferencesRepository.incrementAppLaunchCount(app.packageName)
            }
        }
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
        viewModelScope.launch {
            val prefs = preferencesRepository.currentPreferences()
            if (prefs.vehicleProfile.isConfigured ||
                com.example.data.VehicleDateHelper.hasAnyDocumentExpiryDates(prefs.vehicleProfile)
            ) {
                SmartReminderCoordinator.onAutoDeckStartedAsync(appContext, prefs.vehicleProfile)
            }
        }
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

    fun setTtsMaleVoicePreferred(enabled: Boolean) {
        val current = preferences.value.voiceFeedbackStudioConfig
        val updated = current.copy(
            genderFilter = if (enabled) {
                com.example.voice.VoiceGenderFilter.MALE
            } else {
                com.example.voice.VoiceGenderFilter.AUTO
            },
            preferredVoiceName = null
        )
        setVoiceFeedbackStudioConfig(updated)
    }

    fun setVoiceFeedbackStudioConfig(config: com.example.voice.VoiceFeedbackStudioConfig) {
        startupVoiceAnnouncer.applyStudioConfig(config)
        viewModelScope.launch {
            preferencesRepository.setVoiceFeedbackStudioConfig(config)
        }
    }

    fun setDisplayCalibrationConfig(config: com.example.display.DisplayCalibrationConfig) {
        viewModelScope.launch {
            preferencesRepository.setDisplayCalibrationConfig(config)
        }
    }

    fun createDriverProfile(
        name: String,
        icon: com.example.profiles.DriverProfileIcon,
        accent: com.example.profiles.DriverProfileAccent,
        copyCurrentSetup: Boolean
    ) {
        val currentPrefs = preferences.value
        val snapshot = if (copyCurrentSetup) {
            com.example.profiles.DriverProfileSnapshot.captureFrom(currentPrefs)
        } else {
            com.example.profiles.DriverProfileSnapshot()
        }
        val currentState = com.example.profiles.DriverProfileOps.ensureDefault(
            state = currentPrefs.driverProfilesState,
            seedName = currentPrefs.driverName.ifBlank {
                com.example.profiles.DriverProfilesStoreState.DEFAULT_PROFILE_NAME
            },
            seedSnapshot = com.example.profiles.DriverProfileSnapshot.captureFrom(currentPrefs)
        )
        com.example.profiles.DriverProfileOps.createProfile(
            state = currentState,
            name = name,
            icon = icon,
            accent = accent,
            snapshot = snapshot
        ).onSuccess { (nextState, created) ->
            viewModelScope.launch {
                preferencesRepository.saveDriverProfilesState(nextState)
                _snackbarEvents.tryEmit(
                    LauncherSnackbarEvent(message = "Created driver profile \"${created.name}\"")
                )
            }
        }.onFailure { err ->
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = err.message ?: "Unable to create driver profile")
            )
        }
    }

    fun updateDriverProfileMeta(
        profileId: String,
        name: String,
        icon: com.example.profiles.DriverProfileIcon,
        accent: com.example.profiles.DriverProfileAccent
    ) {
        val currentPrefs = preferences.value
        com.example.profiles.DriverProfileOps.updateProfileMeta(
            state = currentPrefs.driverProfilesState,
            profileId = profileId,
            name = name,
            icon = icon,
            accent = accent
        ).onSuccess { nextState ->
            viewModelScope.launch {
                if (profileId == nextState.activeProfileId) {
                    val active = nextState.activeProfile()
                    preferencesRepository.applyDriverProfileAtomically(active, nextState)
                } else {
                    preferencesRepository.saveDriverProfilesState(nextState)
                }
            }
        }.onFailure { err ->
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = err.message ?: "Unable to update driver profile")
            )
        }
    }

    fun updateDriverProfileSnapshot(
        profileId: String,
        snapshot: com.example.profiles.DriverProfileSnapshot
    ) {
        val currentPrefs = preferences.value
        val nextState = com.example.profiles.DriverProfileOps.updateProfileSnapshot(
            state = currentPrefs.driverProfilesState,
            profileId = profileId,
            snapshot = snapshot
        )
        viewModelScope.launch {
            if (profileId == nextState.activeProfileId) {
                preferencesRepository.applyDriverProfileAtomically(nextState.activeProfile(), nextState)
            } else {
                preferencesRepository.saveDriverProfilesState(nextState)
            }
        }
    }

    fun saveCurrentSettingsToDriverProfile(profileId: String) {
        val currentPrefs = preferences.value
        val currentSnap = com.example.profiles.DriverProfileSnapshot.captureFrom(currentPrefs)
        val nextState = com.example.profiles.DriverProfileOps.updateProfileSnapshot(
            state = currentPrefs.driverProfilesState,
            profileId = profileId,
            snapshot = currentSnap
        )
        val targetName = nextState.profiles.firstOrNull { it.id == profileId }?.name ?: "profile"
        viewModelScope.launch {
            preferencesRepository.saveDriverProfilesState(nextState)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = "Saved current cockpit setup into \"$targetName\"")
            )
        }
    }

    fun switchDriverProfile(profileId: String) {
        val currentPrefs = preferences.value
        val outgoingSnap = com.example.profiles.DriverProfileSnapshot.captureFrom(currentPrefs)
        com.example.profiles.DriverProfileOps.switchActiveProfile(
            state = currentPrefs.driverProfilesState,
            targetProfileId = profileId,
            outgoingSnapshot = outgoingSnap
        ).onSuccess { (nextState, targetProfile) ->
            viewModelScope.launch {
                preferencesRepository.applyDriverProfileAtomically(targetProfile, nextState)
                _snackbarEvents.tryEmit(
                    LauncherSnackbarEvent(message = "Switched cockpit to ${targetProfile.name}")
                )
            }
        }.onFailure { err ->
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = err.message ?: "Unable to switch driver profile")
            )
        }
    }

    fun deleteDriverProfile(profileId: String) {
        val currentPrefs = preferences.value
        com.example.profiles.DriverProfileOps.deleteProfile(
            state = currentPrefs.driverProfilesState,
            profileId = profileId
        ).onSuccess { (nextState, wasActive) ->
            viewModelScope.launch {
                if (wasActive) {
                    preferencesRepository.applyDriverProfileAtomically(nextState.activeProfile(), nextState)
                } else {
                    preferencesRepository.saveDriverProfilesState(nextState)
                }
                _snackbarEvents.tryEmit(
                    LauncherSnackbarEvent(message = "Driver profile deleted")
                )
            }
        }.onFailure { err ->
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = err.message ?: "Unable to delete driver profile")
            )
        }
    }

    fun setDriverProfileAutoSaveOnSwitch(enabled: Boolean) {
        val nextState = preferences.value.driverProfilesState.copy(autoSaveOnSwitch = enabled).sanitized()
        viewModelScope.launch {
            preferencesRepository.saveDriverProfilesState(nextState)
        }
    }

    fun refreshTtsVoices() {
        startupVoiceAnnouncer.refreshVoices()
    }

    fun previewVoiceFeedback(text: String) {
        val prefs = preferences.value
        val sample = text.trim().ifBlank { appContext.getString(R.string.voice_response_preview_sample) }
        val volumePercent = prefs.voiceResponseVolumePercent.coerceIn(0, 100).let {
            if (it <= 0) 75 else it
        }
        wakeWordEngine.suppressWakeDetectionFor(3_500L)
        voiceResponseCounter += 1L
        startupVoiceAnnouncer.speak(
            text = sample,
            utteranceId = "autodeck_voice_preview_$voiceResponseCounter",
            volumeFraction = volumePercent / 100f,
            onCompleted = { wakeWordEngine.suppressWakeDetectionFor(450L) }
        )
    }

    fun stopVoiceFeedbackPreview() {
        startupVoiceAnnouncer.stop()
    }

    fun resolveNotificationAnnouncementSpeech(appName: String, title: String): String? {
        val prefs = preferences.value
        val studio = prefs.voiceFeedbackStudioConfig
        if (!prefs.voiceResponseEnabled || !studio.notificationAnnouncementsEnabled) return null
        return com.example.voice.VoiceFeedbackTemplates.resolveNotification(
            template = studio.notificationTemplate,
            appName = appName,
            title = title,
            hideSensitive = prefs.hideSensitiveNotificationPreviews
        )
    }

    fun currentTtsVoiceSummary(): String = startupVoiceAnnouncer.activeVoiceSummary()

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

    fun saveVoiceCommandCustomizerConfig(config: VoiceCommandCustomizerConfig) {
        val clean = config.sanitized()
        wakeWordEngine.updateCommandCustomizerConfig(clean)
        viewModelScope.launch {
            preferencesRepository.saveVoiceCommandCustomizerConfig(clean)
        }
    }

    fun setVoiceCommandEnabled(commandId: String, enabled: Boolean) {
        saveVoiceCommandCustomizerConfig(
            preferences.value.voiceCommandCustomizerConfig.withCommandEnabled(commandId, enabled)
        )
    }

    fun addCustomVoicePhrase(commandId: String, rawPhrase: String): PhraseValidationResult {
        val current = preferences.value.voiceCommandCustomizerConfig
        val validation = VoiceCommandCustomizerValidator.validateNewPhrase(commandId, rawPhrase, current)
        if (validation is PhraseValidationResult.Valid) {
            saveVoiceCommandCustomizerConfig(
                current.withAddedCustomPhrase(commandId, validation.normalizedPhrase)
            )
        }
        return validation
    }

    fun removeCustomVoicePhrase(commandId: String, phrase: String) {
        saveVoiceCommandCustomizerConfig(
            preferences.value.voiceCommandCustomizerConfig.withRemovedCustomPhrase(commandId, phrase)
        )
    }

    fun resetVoiceCommand(commandId: String) {
        saveVoiceCommandCustomizerConfig(
            preferences.value.voiceCommandCustomizerConfig.withResetCommand(commandId)
        )
    }

    fun resetAllVoiceCommands() {
        saveVoiceCommandCustomizerConfig(
            preferences.value.voiceCommandCustomizerConfig.withResetAll()
        )
    }

    fun savePassengerModeConfig(config: com.example.menu.PassengerModeConfig) {
        val clean = config.sanitized()
        viewModelScope.launch {
            preferencesRepository.savePassengerModeConfig(clean)
        }
    }

    fun enterPassengerMode() {
        savePassengerModeConfig(preferences.value.passengerModeConfig.copy(isActive = true))
    }

    fun exitPassengerMode() {
        savePassengerModeConfig(preferences.value.passengerModeConfig.copy(isActive = false))
    }

    fun saveDrivingReminderCentreConfig(config: com.example.reminders.DrivingReminderCentreConfig) {
        val clean = config.sanitized()
        viewModelScope.launch {
            preferencesRepository.saveDrivingReminderCentreConfig(clean)
            com.example.reminders.DrivingReminderCoordinator.syncAndReschedule(appContext, clean)
        }
    }

    fun setDrivingRemindersEnabled(enabled: Boolean) {
        saveDrivingReminderCentreConfig(
            preferences.value.drivingReminderCentreConfig.copy(drivingRemindersEnabled = enabled)
        )
    }

    fun setDrivingSuppressAlertsWhileMoving(enabled: Boolean) {
        saveDrivingReminderCentreConfig(
            preferences.value.drivingReminderCentreConfig.copy(suppressInteractiveAlertsWhileMoving = enabled)
        )
    }

    fun toggleDrivingReminder(reminderId: String, enabled: Boolean) {
        val current = preferences.value.drivingReminderCentreConfig
        val updated = current.copy(
            reminders = current.reminders.map {
                if (it.id == reminderId) it.copy(enabled = enabled) else it
            }
        )
        saveDrivingReminderCentreConfig(updated)
        val item = updated.reminders.firstOrNull { it.id == reminderId }
        if (item != null) {
            com.example.reminders.DrivingReminderCoordinator.recordHistory(
                context = appContext,
                reminderId = item.id,
                title = item.title,
                category = item.category,
                outcome = com.example.reminders.DrivingReminderHistoryOutcome.UPDATED,
                detail = if (enabled) "Enabled" else "Paused"
            )
        }
    }

    fun upsertDrivingReminder(item: com.example.reminders.DrivingReminderItem) {
        val cleanItem = item.sanitized()
        val current = preferences.value.drivingReminderCentreConfig
        val exists = current.reminders.any { it.id == cleanItem.id }
        val nextList = if (exists) {
            current.reminders.map { if (it.id == cleanItem.id) cleanItem else it }
        } else {
            listOf(cleanItem) + current.reminders
        }
        saveDrivingReminderCentreConfig(current.copy(reminders = nextList))
        com.example.reminders.DrivingReminderCoordinator.recordHistory(
            context = appContext,
            reminderId = cleanItem.id,
            title = cleanItem.title,
            category = cleanItem.category,
            outcome = com.example.reminders.DrivingReminderHistoryOutcome.UPDATED,
            detail = if (exists) "Edited reminder" else "Added reminder"
        )
    }

    fun deleteDrivingReminder(reminderId: String) {
        val current = preferences.value.drivingReminderCentreConfig
        val target = current.reminders.firstOrNull { it.id == reminderId }
        val updated = current.copy(
            reminders = current.reminders.filterNot { it.id == reminderId }
        )
        saveDrivingReminderCentreConfig(updated)
        if (target != null) {
            com.example.reminders.DrivingReminderCoordinator.recordHistory(
                context = appContext,
                reminderId = target.id,
                title = target.title,
                category = target.category,
                outcome = com.example.reminders.DrivingReminderHistoryOutcome.UPDATED,
                detail = "Removed reminder"
            )
        }
    }

    fun completeDrivingReminder(reminderId: String) {
        val now = System.currentTimeMillis()
        val current = preferences.value.drivingReminderCentreConfig
        val target = current.reminders.firstOrNull { it.id == reminderId } ?: return
        val updated = current.copy(
            reminders = current.reminders.map {
                if (it.id == reminderId) {
                    it.copy(lastCompletedEpochMs = now, snoozedUntilEpochMs = 0L)
                } else it
            }
        )
        saveDrivingReminderCentreConfig(updated)
        com.example.reminders.DrivingReminderCoordinator.recordHistory(
            context = appContext,
            reminderId = target.id,
            title = target.title,
            category = target.category,
            outcome = com.example.reminders.DrivingReminderHistoryOutcome.COMPLETED,
            detail = "Marked done",
            timestampEpochMs = now
        )
    }

    fun snoozeDrivingReminder(reminderId: String, durationMinutes: Int = 60) {
        val now = System.currentTimeMillis()
        val current = preferences.value.drivingReminderCentreConfig
        val target = current.reminders.firstOrNull { it.id == reminderId } ?: return
        val until = now + durationMinutes.coerceAtLeast(5) * 60_000L
        val updated = current.copy(
            reminders = current.reminders.map {
                if (it.id == reminderId) it.copy(snoozedUntilEpochMs = until) else it
            }
        )
        saveDrivingReminderCentreConfig(updated)
        com.example.reminders.DrivingReminderCoordinator.recordHistory(
            context = appContext,
            reminderId = target.id,
            title = target.title,
            category = target.category,
            outcome = com.example.reminders.DrivingReminderHistoryOutcome.SNOOZED,
            detail = "Snoozed for ${durationMinutes} min",
            timestampEpochMs = now
        )
    }

    fun startOrResumeBreakTimer(intervalMinutes: Int) {
        val cleanInterval = intervalMinutes.coerceIn(15, 360)
        com.example.reminders.DrivingReminderCoordinator.startOrResumeBreakTimer(appContext, cleanInterval)
        if (preferences.value.drivingReminderCentreConfig.breakIntervalMinutes != cleanInterval) {
            saveDrivingReminderCentreConfig(
                preferences.value.drivingReminderCentreConfig.copy(breakIntervalMinutes = cleanInterval)
            )
        }
    }

    fun pauseBreakTimer() {
        com.example.reminders.DrivingReminderCoordinator.pauseBreakTimer(appContext)
    }

    fun resetBreakTimer(intervalMinutes: Int? = null) {
        com.example.reminders.DrivingReminderCoordinator.resetBreakTimer(appContext, intervalMinutes)
        if (intervalMinutes != null) {
            saveDrivingReminderCentreConfig(
                preferences.value.drivingReminderCentreConfig.copy(
                    breakIntervalMinutes = intervalMinutes.coerceIn(15, 360)
                )
            )
        }
    }

    fun evaluateDrivingRemindersNow(isVehicleMoving: Boolean) {
        val current = preferences.value.drivingReminderCentreConfig
        val updated = com.example.reminders.DrivingReminderCoordinator.evaluateDueDrivingReminders(
            context = appContext,
            config = current,
            isVehicleMoving = isVehicleMoving
        )
        if (updated != current) {
            saveDrivingReminderCentreConfig(updated)
        }
        com.example.reminders.DrivingReminderCoordinator.checkBreakTimerDue(
            context = appContext,
            isVehicleMoving = isVehicleMoving
        )
    }

    fun clearDrivingReminderHistory() {
        com.example.reminders.DrivingReminderCoordinator.clearHistory(appContext)
    }

    private fun handleVoiceRecognitionResults(
        matches: List<String>,
        confidences: FloatArray?,
        languageTag: String,
        isTestMode: Boolean,
        fromWakeWord: Boolean = false
    ) {
        when (
            val parsed = VoiceCommandParser.parse(
                candidates = matches,
                confidences = confidences,
                languageTag = languageTag,
                customizerConfig = preferences.value.voiceCommandCustomizerConfig
            )
        ) {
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
            is VoiceParseResult.Disabled -> {
                _voiceSessionState.value = VoiceSessionState.Failure(
                    recognizedTranscript = parsed.bestTranscript,
                    title = appContext.getString(R.string.voice_command_disabled_title),
                    detailMessage = appContext.getString(
                        R.string.voice_command_disabled_detail,
                        parsed.command.canonicalLabel
                    ),
                    showVoiceSettingsAction = false,
                    showRetryAction = false,
                    isTestMode = isTestMode
                )
                if (fromWakeWord) scheduleVoiceFailureAutoDismiss(3000L)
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
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenMaps)
                successMessage = "Opening AutoDeck Maps"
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
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenMusicSource)
                successMessage = "Opening Music Sources"
            }
            VoiceCommand.OpenBluetooth -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenBluetooth)
                successMessage = "Opening Bluetooth"
            }
            VoiceCommand.OpenVideoPlayer -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenVideoPlayer)
                successMessage = "Opening Video Player"
            }
            VoiceCommand.OpenDriveMode -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenDriveMode)
                successMessage = "Opening Drive Mode"
            }
            VoiceCommand.OpenVehicleCare -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenVehicleCare)
                successMessage = "Opening Vehicle Care"
            }
            VoiceCommand.OpenConnectivity -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenConnectivity)
                successMessage = "Opening Connectivity Centre"
            }
            VoiceCommand.OpenParkingCentre -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenParkingCentre)
                successMessage = "Opening Parking Centre"
            }
            VoiceCommand.OpenWidgetDashboard -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenWidgetDashboard)
                successMessage = "Opening Widget Dashboard"
            }
            VoiceCommand.OpenKnowledgeCentre -> {
                _isAmbientModeActive.value = false
                _voiceNavigationEvents.tryEmit(VoiceNavigationEvent.OpenKnowledgeCentre)
                successMessage = "Opening Offline Knowledge Centre"
            }
            VoiceCommand.CheckDocumentExpiry -> {
                val summary = VehicleCareHealthCalculator.computeLocalSummary(preferences.value.vehicleProfile)
                val alerts = summary.activeAlerts
                successMessage = when {
                    alerts.isNotEmpty() -> {
                        val headline = alerts.take(2).joinToString(". ") { it.message.trimEnd('.') }
                        headline
                    }
                    summary.nextUpcomingFutureExpiry != null -> {
                        val next = summary.nextUpcomingFutureExpiry
                        "All ${summary.validCount} tracked documents are valid. Next expiry: ${next.title} on ${next.expiryDate}"
                    }
                    else -> {
                        "All ${summary.validCount} tracked vehicle documents are valid"
                    }
                }
            }
            VoiceCommand.ReadVehicleReminders -> {
                val docHeadlines = smartReminderSnapshot.value.activeHeadlineMessages
                val maintenanceOpen = com.example.data.VehicleMaintenanceTracker
                    .buildSnapshot(preferences.value.vehicleProfile)
                    .allReminders
                    .filterNot { it.isCompleted }
                    .map { "${it.title} (${it.dueDate})" }
                val combined = (docHeadlines + maintenanceOpen).distinct()
                successMessage = if (combined.isEmpty()) {
                    "You have no pending vehicle or document reminders"
                } else {
                    "Vehicle reminders: " + combined.take(3).joinToString(". ")
                }
            }
            is VoiceCommand.OpenAppByName -> {
                val query = command.spokenAppName.trim()
                val normalizedQuery = query.lowercase().replace(Regex("[^a-z0-9]"), "")
                val apps = _installedApps.value
                val match = apps.firstOrNull { it.label.equals(query, ignoreCase = true) }
                    ?: apps.firstOrNull {
                        it.label.lowercase().replace(Regex("[^a-z0-9]"), "") == normalizedQuery &&
                            normalizedQuery.isNotBlank()
                    }
                    ?: apps.firstOrNull {
                        normalizedQuery.length >= 2 &&
                            (it.label.contains(query, ignoreCase = true) ||
                                it.label.lowercase().replace(Regex("[^a-z0-9]"), "").contains(normalizedQuery))
                    }
                if (match != null) {
                    val res = appLauncherRepository.launchInstalledApp(match)
                    handleLaunchResult(res)
                    if (res is LaunchResult.Launched) {
                        viewModelScope.launch { preferencesRepository.recordRecentApp(match.packageName) }
                        successMessage = "Opening ${match.label}"
                    } else {
                        failureTitle = "Unable to Open ${match.label}"
                        failureDetail = appContext.getString(R.string.msg_launch_failed, match.label)
                    }
                } else {
                    failureTitle = "App Not Found"
                    failureDetail = appContext.getString(R.string.msg_app_not_found, query)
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
                if (shouldRouteToNativeUsbMusic()) {
                    usbMusicEngine.play()
                } else {
                    mediaSessionBridge.play()
                }
                successMessage = "Playing music"
            }
            VoiceCommand.PauseMusic -> {
                if (shouldRouteToNativeUsbMusic()) {
                    usbMusicEngine.pause()
                } else {
                    mediaSessionBridge.pause()
                }
                successMessage = "Music paused"
            }
            VoiceCommand.NextSong -> {
                onMediaNext()
                successMessage = "Skipping to next song"
            }
            VoiceCommand.PreviousSong -> {
                onMediaPrevious()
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
            if (command != VoiceCommand.Mute && preferences.value.voiceFeedbackStudioConfig.commandConfirmationsEnabled) {
                val spoken = successMessage.substringBefore(" •")
                val templated = com.example.voice.VoiceFeedbackTemplates.resolveConfirmation(
                    template = preferences.value.voiceFeedbackStudioConfig.confirmationTemplate,
                    actionText = spoken
                )
                speakShortVoiceResponse(templated)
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

    fun openVehicleProfileEditor() {
        _isEditingVehicleProfile.value = true
    }

    fun dismissVehicleProfileEditor() {
        _isEditingVehicleProfile.value = false
    }

    fun saveVehicleProfile(profile: VehicleProfile) {
        val wasFirstTime = !preferences.value.vehicleProfile.isConfigured
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(profile)
            SmartReminderCoordinator.onProfileSavedAsync(appContext, profile)
            _isEditingVehicleProfile.value = false
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.vehicle_profile_saved_msg)
                )
            )
            if (wasFirstTime && isForegroundActive) {
                evaluateWelcomeTrigger()
            }
        }
    }

    fun resetVehicleProfile() {
        viewModelScope.launch {
            _isEditingVehicleProfile.value = false
            preferencesRepository.resetVehicleProfile()
            SmartReminderCoordinator.onProfileResetAsync(appContext)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.vehicle_profile_reset_msg)
                )
            )
        }
    }

    fun updateVehicleDocumentExpiry(doc: TrackedVehicleDocument, newExpiryDate: String) {
        val current = preferences.value.vehicleProfile
        val submission = DocumentRenewalSubmission(
            targetDocument = doc,
            previousExpiryDate = doc.expiryDate,
            newIssueDate = doc.issueDate,
            newExpiryDate = newExpiryDate,
            newDocumentNumber = doc.documentNumber,
            attachmentName = doc.attachmentName,
            attachmentLocalPath = doc.attachmentLocalPath,
            attachmentMimeType = doc.attachmentMimeType,
            notes = doc.notes,
            userConfirmedExpiryUpdate = true
        )
        val updated = DocumentRenewalEngine.applyRenewal(
            profile = current,
            submission = submission
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onDocumentRenewedOrUpdatedAsync(appContext, updated, doc.id)
        }
    }

    fun renewOrUpdateVehicleDocument(submission: DocumentRenewalSubmission) {
        val current = preferences.value.vehicleProfile
        val updated = DocumentRenewalEngine.applyRenewal(
            profile = current,
            submission = submission
        )
        val validityText = VehicleCareHealthCalculator.formatValidityPeriod(
            submission.newIssueDate,
            submission.newExpiryDate
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onDocumentRenewedOrUpdatedAsync(
                context = appContext,
                updatedProfile = updated,
                renewedDocumentId = submission.targetDocument.id
            )
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(
                        R.string.doc_renewal_saved_banner,
                        submission.targetDocument.title,
                        validityText
                    )
                )
            )
        }
    }

    fun addCustomVehicleDocument(name: String, expiryDate: String) {
        addTrackedCustomDocument(
            CustomDocumentCreationSubmission(
                documentName = name,
                issueDate = "",
                expiryDate = expiryDate,
                documentNumber = "",
                attachmentName = "",
                attachmentLocalPath = "",
                attachmentMimeType = "",
                notes = "",
                userConfirmedValidity = true
            )
        )
    }

    fun addTrackedCustomDocument(submission: CustomDocumentCreationSubmission) {
        val current = preferences.value.vehicleProfile
        val updated = DocumentRenewalEngine.addCustomDocumentWithTracking(
            profile = current,
            submission = submission
        )
        if (updated == current) return
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onProfileSavedAsync(appContext, updated)
        }
    }

    suspend fun importDocumentAttachment(uri: Uri): DocumentAttachmentImportResult {
        val result = documentAttachmentStore.importDocument(uri)
        if (result is DocumentAttachmentImportResult.Error) {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.doc_attachment_import_error, result.message)
                )
            )
        }
        return result
    }

    fun applyReplacedDocumentAttachment(
        doc: TrackedVehicleDocument,
        imported: DocumentAttachmentImportResult.Success
    ) {
        val current = preferences.value.vehicleProfile
        val oldPath = doc.attachmentLocalPath.trim()
        val updated = DocumentRenewalEngine.updateAttachmentOnly(
            profile = current,
            target = doc,
            attachmentName = imported.displayName,
            attachmentLocalPath = imported.localPath,
            attachmentMimeType = imported.mimeType
        )
        if (oldPath.isNotBlank() &&
            oldPath != imported.localPath.trim() &&
            !DocumentRenewalEngine.isAttachmentPathReferenced(updated, oldPath)
        ) {
            documentAttachmentStore.deleteAttachmentIfOwned(oldPath)
        }
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.glovebox_file_replaced_banner, doc.title)
                )
            )
        }
    }

    fun removeDocumentAttachment(doc: TrackedVehicleDocument) {
        val current = preferences.value.vehicleProfile
        val oldPath = doc.attachmentLocalPath.trim()
        val updated = DocumentRenewalEngine.updateAttachmentOnly(
            profile = current,
            target = doc,
            attachmentName = "",
            attachmentLocalPath = "",
            attachmentMimeType = ""
        )
        if (oldPath.isNotBlank() && !DocumentRenewalEngine.isAttachmentPathReferenced(updated, oldPath)) {
            documentAttachmentStore.deleteAttachmentIfOwned(oldPath)
        }
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.glovebox_file_removed_banner, doc.title)
                )
            )
        }
    }

    fun deleteCustomVehicleDocument(customDocId: String) {
        val current = preferences.value.vehicleProfile
        val removed = current.customDocuments.firstOrNull { it.id == customDocId }
        val deletedDocKey = "doc_custom_$customDocId"
        val updatedReminders = DocumentRenewalEngine.removeRemindersForDocument(
            existingReminders = current.reminders,
            documentId = deletedDocKey
        )
        val updated = current.copy(
            customDocuments = current.customDocuments.filterNot { it.id == customDocId },
            reminders = updatedReminders
        )
        val oldPath = removed?.attachmentLocalPath?.trim().orEmpty()
        if (oldPath.isNotBlank() && !DocumentRenewalEngine.isAttachmentPathReferenced(updated, oldPath)) {
            documentAttachmentStore.deleteAttachmentIfOwned(oldPath)
        }
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onDocumentDeletedAsync(appContext, updated, deletedDocKey)
        }
    }

    fun checkSmartRemindersNow() {
        viewModelScope.launch {
            val profile = preferences.value.vehicleProfile
            SmartReminderCoordinator.evaluateAndSchedule(
                context = appContext,
                profile = profile,
                trigger = SmartReminderTrigger.STARTUP,
                triggerDetail = "Manual check from Document Centre"
            )
        }
    }

    fun snoozeDocumentReminder(documentId: String) {
        SmartReminderCoordinator.snoozeDocument(
            context = appContext,
            documentId = documentId
        )
    }

    fun setGlobalExpiryRemindersEnabled(enabled: Boolean) {
        val current = preferences.value.vehicleProfile
        if (current.globalExpiryRemindersEnabled == enabled) return
        val updated = current.copy(globalExpiryRemindersEnabled = enabled)
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onProfileSavedAsync(appContext, updated)
        }
    }

    fun setDefaultExpiryReminderDays(days: Int) {
        val clamped = days.coerceIn(
            VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
            VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
        )
        val current = preferences.value.vehicleProfile
        if (current.defaultReminderDaysBefore == clamped) return
        val updated = current.copy(defaultReminderDaysBefore = clamped)
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onProfileSavedAsync(appContext, updated)
        }
    }

    fun setDocumentExpiryReminderDays(documentId: String, days: Int?) {
        val current = preferences.value.vehicleProfile
        val updatedOverrides = current.documentReminderDaysOverrides.toMutableMap()
        if (days == null) {
            updatedOverrides.remove(documentId)
        } else {
            updatedOverrides[documentId] = days.coerceIn(
                VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
                VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
            )
        }
        val updated = current.copy(documentReminderDaysOverrides = updatedOverrides)
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            SmartReminderCoordinator.onProfileSavedAsync(appContext, updated)
        }
    }

    fun updateVehicleColour(colourName: String) {
        val current = preferences.value.vehicleProfile
        val updated = current.copy(
            vehicleColour = colourName.trim().take(36),
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
        }
    }

    fun updateVehicleOdometer(odometerKm: Int) {
        val current = preferences.value.vehicleProfile
        val updated = current.copy(
            odometerKm = odometerKm.coerceIn(0, 2_000_000),
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
        }
    }

    fun updateVehicleServiceDates(lastServiceDate: String, nextServiceDate: String) {
        val current = preferences.value.vehicleProfile
        val updated = current.copy(
            lastServiceDate = lastServiceDate.trim().take(24),
            nextServiceDate = nextServiceDate.trim().take(24),
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            com.example.reminders.SmartReminderCoordinator.onProfileSavedAsync(getApplication(), updated)
        }
    }

    fun updateVehicleMaintenanceNotes(notes: String) {
        val current = preferences.value.vehicleProfile
        val updated = current.copy(
            maintenanceNotes = notes.trim().take(500),
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
        }
    }

    fun addMaintenanceRecord(
        title: String,
        serviceDate: String,
        odometerKm: Int,
        nextDueKm: Int,
        notes: String
    ) {
        addDetailedMaintenanceRecord(
            title = title,
            serviceDate = serviceDate,
            odometerKm = odometerKm,
            nextDueKm = nextDueKm,
            notes = notes,
            entryType = com.example.data.VehicleMaintenanceEntryType.SERVICE,
            serviceCenter = "",
            costAmount = ""
        )
    }

    fun addDetailedMaintenanceRecord(
        title: String,
        serviceDate: String,
        odometerKm: Int,
        nextDueKm: Int,
        notes: String,
        entryType: com.example.data.VehicleMaintenanceEntryType,
        serviceCenter: String,
        costAmount: String
    ) {
        val cleanTitle = title.trim().take(64)
        if (cleanTitle.isBlank()) return
        val cleanDate = serviceDate.trim().take(24)
        val current = preferences.value.vehicleProfile
        val baseRecords = current.maintenanceRecords.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_MAINTENANCE_RECORDS
        }
        val newRecord = com.example.data.VehicleMaintenanceRecord(
            title = cleanTitle,
            serviceDate = cleanDate,
            odometerKm = odometerKm.coerceIn(0, 2_000_000),
            nextDueKm = nextDueKm.coerceIn(0, 2_000_000),
            notes = notes.trim().take(160),
            isCompleted = true,
            entryType = entryType,
            serviceCenter = serviceCenter.trim().take(64),
            costAmount = costAmount.trim().take(24)
        )
        val effectiveOdo = maxOf(current.odometerKm, newRecord.odometerKm)
        val updatedLastService = if (
            entryType == com.example.data.VehicleMaintenanceEntryType.SERVICE &&
            cleanDate.isNotBlank() &&
            !cleanDate.equals("Scheduled", ignoreCase = true)
        ) {
            cleanDate
        } else {
            current.lastServiceDate
        }
        val updated = current.copy(
            odometerKm = effectiveOdo,
            lastServiceDate = updatedLastService,
            maintenanceRecords = listOf(newRecord) + baseRecords,
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
        }
    }

    fun saveMaintenanceRecord(record: com.example.data.VehicleMaintenanceRecord) {
        val cleanTitle = record.title.trim().take(64)
        if (cleanTitle.isBlank()) return
        val cleanDate = record.serviceDate.trim().take(24)
        val sanitized = record.copy(
            id = record.id.ifBlank { java.util.UUID.randomUUID().toString() },
            title = cleanTitle,
            serviceDate = cleanDate,
            odometerKm = record.odometerKm.coerceIn(0, 2_000_000),
            nextDueKm = record.nextDueKm.coerceIn(0, 2_000_000),
            notes = record.notes.trim().take(160),
            serviceCenter = record.serviceCenter.trim().take(64),
            costAmount = record.costAmount.trim().take(24),
            partsSummary = record.partsSummary.trim().take(180),
            workPerformed = record.workPerformed.trim().take(240),
            invoiceAttachmentName = record.invoiceAttachmentName.trim().take(96),
            invoiceAttachmentLocalPath = record.invoiceAttachmentLocalPath.trim().take(260)
        )
        val current = preferences.value.vehicleProfile
        val baseRecords = current.maintenanceRecords.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_MAINTENANCE_RECORDS
        }
        val exists = baseRecords.any { it.id == sanitized.id }
        val nextRecords = if (exists) {
            baseRecords.map { if (it.id == sanitized.id) sanitized else it }
        } else {
            listOf(sanitized) + baseRecords
        }
        val effectiveOdo = maxOf(current.odometerKm, sanitized.odometerKm)
        val updatedLastService = if (
            sanitized.entryType == com.example.data.VehicleMaintenanceEntryType.SERVICE &&
            cleanDate.isNotBlank() &&
            !cleanDate.equals("Scheduled", ignoreCase = true)
        ) {
            cleanDate
        } else {
            current.lastServiceDate
        }
        // Keep Vehicle Care reminders synchronized with nextDueKm without duplicates
        val reminderId = "svc_rem_${sanitized.id}"
        val baseReminders = current.reminders.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_REMINDERS
        }.filterNot { it.id == reminderId }
        val nextReminders = if (sanitized.nextDueKm > 0) {
            val linkedRem = com.example.data.VehicleReminder(
                id = reminderId,
                title = "${sanitized.title} due @ ${"%,d".format(sanitized.nextDueKm)} km",
                dueDate = "${"%,d".format(sanitized.nextDueKm)} km",
                category = "Service",
                isCompleted = false
            )
            listOf(linkedRem) + baseReminders
        } else {
            baseReminders
        }
        val updated = current.copy(
            odometerKm = effectiveOdo,
            lastServiceDate = updatedLastService,
            maintenanceRecords = nextRecords,
            reminders = nextReminders,
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
        }
    }

    fun deleteMaintenanceRecord(recordId: String) {
        val current = preferences.value.vehicleProfile
        val baseRecords = current.maintenanceRecords.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_MAINTENANCE_RECORDS
        }
        val linkedRemId = "svc_rem_$recordId"
        val updatedReminders = current.reminders.filterNot { it.id == linkedRemId }
        val updated = current.copy(
            maintenanceRecords = baseRecords.filterNot { it.id == recordId },
            reminders = updatedReminders,
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
        }
    }

    fun replaceDashboardWidget(widgetId: String, newType: com.example.widgets.AutoDeckWidgetType) {
        viewModelScope.launch {
            preferencesRepository.replaceDashboardWidget(widgetId, newType)
        }
    }

    fun saveWidgetDashboardLayout(placements: List<com.example.widgets.DashboardWidgetPlacement>) {
        viewModelScope.launch {
            preferencesRepository.saveWidgetDashboardLayout(placements)
        }
    }

    fun updateWidgetClockMusicPolicy(policy: com.example.widgets.WidgetClockMusicPolicy) {
        viewModelScope.launch {
            preferencesRepository.saveWidgetClockMusicPolicy(policy)
        }
        if (!policy.autoSwapEnabled) {
            val targetMode = policy.manualPrimaryMode ?: _primaryClockMusicState.value.displayMode
            _primaryClockMusicState.value = _primaryClockMusicState.value.copy(
                displayMode = targetMode,
                manualOverride = targetMode,
                stoppedAtMs = 0L
            )
        }
    }

    fun advancePrimaryClockMusicSlot(nowMs: Long = System.currentTimeMillis()) {
        val currentMedia = mediaState.value
        val usbPlayback = usbMusicState.value.playback
        val isPlaying = currentMedia.isPlaying || usbPlayback.isPlaying
        val hasActiveTrack = currentMedia.isActiveSession ||
            currentMedia.trackTitle.isNotBlank() ||
            usbPlayback.currentTrack != null
        val policy = preferences.value.widgetClockMusicPolicy
        _primaryClockMusicState.value = com.example.widgets.ClockMusicSwapEngine.advance(
            previous = _primaryClockMusicState.value,
            policy = policy,
            isPlaying = isPlaying,
            hasActiveTrack = hasActiveTrack,
            nowMs = nowMs
        )
    }

    fun selectManualPrimaryWidgetMode(mode: com.example.widgets.ClockMusicSlotMode) {
        _primaryClockMusicState.value = com.example.widgets.ClockMusicSwapEngine.applyManualSelection(
            previous = _primaryClockMusicState.value,
            selection = mode
        )
        val policy = preferences.value.widgetClockMusicPolicy
        if (!policy.autoSwapEnabled) {
            viewModelScope.launch {
                preferencesRepository.saveWidgetClockMusicPolicy(policy.copy(manualPrimaryMode = mode))
            }
        }
    }

    fun updateAnalogClockStyleConfig(config: com.example.ui.widgets.AnalogClockStyleConfig) {
        viewModelScope.launch {
            preferencesRepository.saveAnalogClockStyleConfig(config.sanitized())
        }
    }

    fun updateClockGalleryConfig(config: com.example.ui.widgets.ClockGalleryConfig) {
        viewModelScope.launch {
            preferencesRepository.saveClockGalleryConfig(config.sanitized())
        }
    }

    fun updateSmartSplitScreenConfig(config: com.example.splitscreen.SmartSplitScreenConfig) {
        viewModelScope.launch {
            preferencesRepository.saveSmartSplitScreenConfig(config.sanitized())
        }
    }

    fun updateSmartDrivingModesConfig(config: com.example.drivemode.SmartDrivingModesConfig) {
        viewModelScope.launch {
            preferencesRepository.saveSmartDrivingModesConfig(config.sanitized())
        }
    }

    fun saveDrivingModeProfile(profile: com.example.drivemode.DrivingModeProfile) {
        val current = preferences.value.smartDrivingModesConfig
        val updated = current.withProfile(profile.sanitized())
        viewModelScope.launch {
            preferencesRepository.saveSmartDrivingModesConfig(updated)
        }
    }

    fun resetDrivingModeProfile(modeId: com.example.drivemode.DrivingModeId) {
        val current = preferences.value.smartDrivingModesConfig
        val defaults = com.example.drivemode.SmartDrivingModesDefaults.defaultProfile(modeId)
        viewModelScope.launch {
            preferencesRepository.saveSmartDrivingModesConfig(current.withProfile(defaults))
        }
    }

    /**
     * Activates a Smart Driving Mode by applying only supported AutoDeck launcher preferences.
     * Returns whether system brightness write succeeded (or false if permission was missing while enabled).
     */
    fun applyDrivingMode(
        modeId: com.example.drivemode.DrivingModeId,
        activity: Activity?,
        sourceLabel: String = "Manual",
        isVehicleMoving: Boolean = false
    ): Boolean {
        val prefsSnapshot = preferences.value
        val modesConfig = prefsSnapshot.smartDrivingModesConfig
        val profile = modesConfig.profileFor(modeId)
        val updatedConfig = modesConfig.copy(
            activeMode = modeId,
            lastSwitchSource = sourceLabel,
            lastSwitchedAtEpochMs = System.currentTimeMillis()
        ).sanitized()

        var brightnessApplied = true
        if (profile.applyBrightness) {
            brightnessApplied = brightnessState.value.canWriteSystemSettings
            setScreenBrightnessPercent(profile.brightnessPercent, activity)
        }
        if (profile.applyTheme) {
            setThemeId(profile.themeId)
        }
        if (profile.applyWidgetTheme) {
            setWidgetThemeMode(profile.widgetThemeMode)
        }
        if (profile.applyClockStyle) {
            setScreensaverClockStyle(profile.clockStyle)
            setScreensaverThemeMode(profile.clockThemeMode)
        }
        if (profile.applyDashboardLayout) {
            updateHomePage1Layout(
                prefsSnapshot.homePage1Layout.copy(
                    primaryWidgetMode = profile.primaryWidgetMode,
                    primaryWidgetSize = profile.primaryWidgetSize
                )
            )
        }
        if (profile.applyPreferredWidgets && profile.preferredWidgetTypes.isNotEmpty()) {
            val newPlacements = profile.preferredWidgetTypes.mapIndexed { idx, type ->
                com.example.widgets.DashboardWidgetPlacement(
                    id = "dm_${modeId.key}_${type.key}_$idx",
                    type = type,
                    spanSize = type.defaultSpan
                )
            }
            saveWidgetDashboardLayout(newPlacements)
        }
        if (profile.applySoundPreferences) {
            setUiSoundsEnabled(profile.uiSoundsEnabled)
            setUiSoundVolumePercent(profile.uiSoundVolumePercent)
            profile.soundPreset?.let { preset ->
                selectEqualizerPreset(preset)
            }
        }
        viewModelScope.launch {
            preferencesRepository.saveSmartDrivingModesConfig(updatedConfig)
        }
        val notice = if (com.example.drivemode.SmartDrivingModesEngine.isDistractingMediaBlocked(modeId, isVehicleMoving)) {
            "Passenger Mode active — video and distracting media browsing stay locked while moving"
        } else {
            "Activated ${modeId.title} Experience"
        }
        _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = notice))
        return brightnessApplied
    }

    fun showDrivingSafetyNotice(message: String) {
        _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = message))
    }

    fun saveJourney(entry: com.example.journey.JourneyEntry) {
        viewModelScope.launch {
            journeyJournalRepository.saveJourney(entry)
        }
    }

    fun deleteJourney(id: String) {
        viewModelScope.launch {
            journeyJournalRepository.deleteJourney(id)
        }
    }

    fun clearJourneyHistory() {
        viewModelScope.launch {
            journeyJournalRepository.clearAll()
        }
    }

    fun saveParkingRecord(record: com.example.parking.ParkingSpotRecord) {
        viewModelScope.launch {
            parkingMemoryRepository.saveRecord(record)
        }
    }

    fun deleteParkingRecord(id: String) {
        viewModelScope.launch {
            parkingMemoryRepository.deleteRecord(id)
        }
    }

    fun clearParkingHistory() {
        viewModelScope.launch {
            parkingMemoryRepository.clearAll()
        }
    }

    fun applyAmbientThemeStudioConfig(
        config: com.example.ui.theme.AmbientThemeStudioConfig,
        targetThemeId: AutoDeckThemeId? = null
    ) {
        val clean = config.sanitized()
        if (targetThemeId != null) {
            setThemeId(targetThemeId)
        }
        viewModelScope.launch {
            preferencesRepository.saveAmbientThemeStudioConfig(clean)
        }
    }

    fun saveCustomAmbientPreset(preset: com.example.ui.theme.AmbientPreset) {
        val current = preferences.value.ambientThemeStudioConfig
        val nextList = (current.customPresets.filterNot { it.id == preset.id } + preset.sanitized()).take(16)
        val updated = current.copy(customPresets = nextList, activePresetId = preset.id).sanitized()
        viewModelScope.launch {
            preferencesRepository.saveAmbientThemeStudioConfig(updated)
        }
    }

    fun deleteCustomAmbientPreset(presetId: String) {
        val current = preferences.value.ambientThemeStudioConfig
        val nextList = current.customPresets.filterNot { it.id == presetId }
        val updated = current.copy(
            customPresets = nextList,
            activePresetId = if (current.activePresetId == presetId) null else current.activePresetId
        ).sanitized()
        viewModelScope.launch {
            preferencesRepository.saveAmbientThemeStudioConfig(updated)
        }
    }

    fun applyAmbientPreset(preset: com.example.ui.theme.AmbientPreset) {
        val updated = preferences.value.ambientThemeStudioConfig.applyPreset(preset)
        setThemeId(preset.themeId)
        viewModelScope.launch {
            preferencesRepository.saveAmbientThemeStudioConfig(updated)
        }
    }

    fun restoreDefaultAmbientStudio() {
        val current = preferences.value.ambientThemeStudioConfig
        val reset = com.example.ui.theme.AmbientThemeStudioConfig(customPresets = current.customPresets)
        viewModelScope.launch {
            preferencesRepository.saveAmbientThemeStudioConfig(reset)
        }
    }

    fun toggleFavoriteClock(faceId: com.example.ui.widgets.ClockFaceId) {
        val updated = preferences.value.clockGalleryConfig.toggleFavorite(faceId)
        viewModelScope.launch {
            preferencesRepository.saveClockGalleryConfig(updated)
        }
    }

    fun updateHomePage1Layout(config: com.example.ui.dashboard.HomePage1LayoutConfig) {
        viewModelScope.launch {
            preferencesRepository.saveHomePage1Layout(config.sanitized())
        }
    }

    fun resetHomePage1Layout() {
        viewModelScope.launch {
            preferencesRepository.saveHomePage1Layout(com.example.ui.dashboard.HomePage1LayoutConfig())
        }
    }

    fun saveDashboardStudioConfig(config: com.example.ui.dashboardstudio.DashboardStudioConfig) {
        viewModelScope.launch {
            preferencesRepository.saveDashboardStudioConfig(config.sanitized())
        }
    }

    fun resetDashboardStudioConfig(keepEnabled: Boolean = true) {
        viewModelScope.launch {
            preferencesRepository.saveDashboardStudioConfig(
                com.example.ui.dashboardstudio.DashboardStudioOperations.restoreDefaultConfig(keepEnabled)
            )
        }
    }

    fun saveSmartAppDockConfig(config: com.example.dock.SmartAppDockConfig) {
        viewModelScope.launch {
            preferencesRepository.saveSmartAppDockConfig(config.sanitized())
        }
    }

    fun ensureSmartAppDockInitialized(apps: List<InstalledApp>) {
        val current = preferences.value.smartAppDockConfig
        if (current.hasInitializedDefaults || apps.isEmpty()) return
        val seeded = com.example.dock.SmartAppDockEngine.resetToDefaults(current, apps)
        viewModelScope.launch {
            preferencesRepository.saveSmartAppDockConfig(seeded)
        }
    }

    fun toggleAppInSmartDock(app: InstalledApp) {
        val current = preferences.value.smartAppDockConfig
        val next = com.example.dock.SmartAppDockEngine.toggleApp(current, app)
        saveSmartAppDockConfig(next)
    }

    fun resetSmartAppDockDefaults() {
        val current = preferences.value.smartAppDockConfig
        val next = com.example.dock.SmartAppDockEngine.resetToDefaults(current, installedApps.value)
        saveSmartAppDockConfig(next)
    }

    fun launchSmartDockApp(item: com.example.dock.ResolvedSmartDockApp) {
        val app = item.installedApp
        if (app != null) {
            launchInstalledApp(app)
            return
        }
        val result = appLauncherRepository.launchPackage(item.entry.packageName, item.label)
        if (result is LaunchResult.Launched) {
            recordRecentAppLaunch(item.entry.packageName, item.label, item.entry.activityName)
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = "${item.label} is not installed on this device"
                )
            )
        }
    }

    fun recordRecentAppLaunch(
        packageName: String,
        appLabel: String,
        activityName: String = ""
    ) {
        val current = preferences.value.recentActivityConfig
        if (!current.historyEnabled) return
        val next = com.example.activity.RecentActivityEngine.recordAppLaunch(
            config = current,
            packageName = packageName,
            appLabel = appLabel,
            activityName = activityName
        )
        if (next != current) {
            viewModelScope.launch { preferencesRepository.saveRecentActivityConfig(next) }
        }
    }

    fun recordRecentScreenVisit(route: String?) {
        val meta = com.example.activity.RecentActivityEngine.describeRoute(route) ?: return
        val current = preferences.value.recentActivityConfig
        if (!current.historyEnabled) return
        val next = com.example.activity.RecentActivityEngine.recordScreenVisit(
            config = current,
            routeKey = meta.routeKey,
            title = meta.title,
            subtitle = meta.subtitle
        )
        if (next != current) {
            viewModelScope.launch { preferencesRepository.saveRecentActivityConfig(next) }
        }
    }

    fun recordRecentMediaTrack(
        title: String,
        artist: String = "",
        album: String = "",
        sourceLabel: String = "",
        packageName: String = "",
        isUsbMedia: Boolean = false
    ) {
        val current = preferences.value.recentActivityConfig
        if (!current.historyEnabled || title.isBlank()) return
        val next = com.example.activity.RecentActivityEngine.recordMediaActivity(
            config = current,
            title = title,
            artist = artist,
            album = album,
            sourceLabel = sourceLabel,
            packageName = packageName,
            isUsbMedia = isUsbMedia
        )
        if (next != current) {
            viewModelScope.launch { preferencesRepository.saveRecentActivityConfig(next) }
        }
    }

    fun removeRecentActivityEntry(entryId: String) {
        val current = preferences.value.recentActivityConfig
        val next = com.example.activity.RecentActivityEngine.removeEntry(current, entryId)
        viewModelScope.launch { preferencesRepository.saveRecentActivityConfig(next) }
    }

    fun clearRecentActivityHistory() {
        viewModelScope.launch { preferencesRepository.clearAllRecentActivityHistory() }
    }

    fun setRecentActivityHistoryEnabled(enabled: Boolean) {
        val current = preferences.value.recentActivityConfig
        val next = com.example.activity.RecentActivityEngine.setHistoryEnabled(current, enabled)
        viewModelScope.launch { preferencesRepository.saveRecentActivityConfig(next) }
    }

    fun reopenRecentActivityApp(entry: com.example.activity.RecentActivityEntry) {
        val match = installedApps.value.firstOrNull {
            it.packageName.equals(entry.targetKey, ignoreCase = true)
        }
        if (match != null) {
            launchInstalledApp(match)
            return
        }
        val result = appLauncherRepository.launchPackage(entry.targetKey, entry.title)
        if (result !is LaunchResult.Launched) {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = "${entry.title} is not installed on this device"
                )
            )
        } else {
            recordRecentAppLaunch(entry.targetKey, entry.title, entry.secondaryTarget)
        }
    }

    fun updateSmartShortcutManagerConfig(config: com.example.launcher.SmartShortcutManagerConfig) {
        viewModelScope.launch {
            preferencesRepository.saveSmartShortcutManagerConfig(config.sanitized())
        }
    }

    fun saveScreensaverStudioConfig(config: com.example.ui.ambient.ScreensaverStudioConfig) {
        viewModelScope.launch {
            preferencesRepository.saveScreensaverStudioConfig(config.sanitized())
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = "Screensaver Studio settings saved")
            )
        }
    }

    fun importScreensaverPhoto(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = preferencesRepository.importScreensaverPhoto(uri)) {
                is WallpaperImportResult.Success -> {
                    onImported(res.path)
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(message = "Screensaver photo imported — tap Save to apply")
                    )
                }
                is WallpaperImportResult.Error -> {
                    _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = res.reason))
                }
            }
        }
    }

    fun clearScreensaverPhoto() {
        viewModelScope.launch {
            preferencesRepository.clearScreensaverPhoto()
        }
    }

    fun saveStartupExperienceConfig(
        config: com.example.startup.StartupExperienceConfig,
        driverName: String,
        welcomeAnnouncementEnabled: Boolean,
        safetyReminderEnabled: Boolean,
        safetyReminderVoiceEnabled: Boolean,
        videoSource: WelcomeVideoSource
    ) {
        viewModelScope.launch {
            preferencesRepository.saveStartupExperienceConfig(
                config = config.sanitized(),
                driverName = driverName,
                welcomeAnnouncementEnabled = welcomeAnnouncementEnabled,
                safetyReminderEnabled = safetyReminderEnabled,
                safetyReminderVoiceEnabled = safetyReminderVoiceEnabled,
                videoSource = videoSource,
                welcomeVideoEnabled = videoSource != WelcomeVideoSource.NONE
            )
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = appContext.getString(R.string.startup_studio_saved_msg))
            )
        }
    }

    fun importStartupBackgroundPhoto(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = preferencesRepository.importStartupBackgroundPhoto(uri)) {
                is WallpaperImportResult.Success -> {
                    onImported(res.path)
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(message = appContext.getString(R.string.startup_studio_bg_imported_msg))
                    )
                }
                is WallpaperImportResult.Error -> {
                    _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = res.reason))
                }
            }
        }
    }

    fun clearStartupBackgroundPhoto() {
        viewModelScope.launch {
            preferencesRepository.clearStartupBackgroundPhoto()
        }
    }

    fun launchManagedAppShortcut(shortcut: com.example.launcher.ManagedShortcut) {
        val pkg = shortcut.targetId.trim()
        val match = _installedApps.value.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        if (match == null) {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = "${shortcut.label} is no longer installed on this device."
                )
            )
            return
        }
        val result = appLauncherRepository.launchPackage(match.packageName, shortcut.label)
        if (result is LaunchResult.Launched) {
            markExternalAppLaunched()
            viewModelScope.launch {
                preferencesRepository.incrementAppLaunchCount(match.packageName)
            }
        } else {
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    message = appContext.getString(R.string.msg_launch_failed, shortcut.label)
                )
            )
        }
    }

    fun updateMusicPlayerCustomization(config: com.example.ui.music.MusicPlayerCustomization) {
        viewModelScope.launch {
            preferencesRepository.saveMusicPlayerCustomization(config.sanitized())
        }
    }

    fun saveBudgetExpense(record: com.example.data.VehicleExpenseRecord) {
        val current = preferences.value.budgetExpenses
        if (com.example.data.VehicleFinanceEngine.hasDuplicateExpense(current, record, excludeId = record.id)) {
            return
        }
        val exists = current.any { it.id == record.id }
        val next = if (exists) {
            current.map { if (it.id == record.id) record else it }
        } else {
            listOf(record) + current
        }
        viewModelScope.launch {
            preferencesRepository.saveBudgetExpenses(next)
        }
    }

    fun deleteBudgetExpense(recordId: String) {
        val next = preferences.value.budgetExpenses.filterNot { it.id == recordId }
        viewModelScope.launch {
            preferencesRepository.saveBudgetExpenses(next)
        }
    }

    fun saveMileageRecord(record: com.example.data.FuelMileageRecord) {
        val current = preferences.value.mileageRecords
        val exists = current.any { it.id == record.id }
        val next = if (exists) {
            current.map { if (it.id == record.id) record else it }
        } else {
            listOf(record) + current
        }
        viewModelScope.launch {
            preferencesRepository.saveMileageRecords(next)
        }
        // Keep vehicle profile odometer synchronized when a higher valid reading is logged
        if (record.odometerKm > preferences.value.vehicleProfile.odometerKm) {
            updateVehicleOdometer(record.odometerKm)
        }
    }

    fun deleteMileageRecord(recordId: String) {
        val next = preferences.value.mileageRecords.filterNot { it.id == recordId }
        viewModelScope.launch {
            preferencesRepository.saveMileageRecords(next)
        }
    }

    fun addVehicleReminder(title: String, dueDate: String, category: String) {
        val cleanTitle = title.trim().take(64)
        if (cleanTitle.isBlank()) return
        val current = preferences.value.vehicleProfile
        val baseReminders = current.reminders.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_REMINDERS
        }
        val newReminder = com.example.data.VehicleReminder(
            title = cleanTitle,
            dueDate = dueDate.trim().take(24),
            category = category.trim().ifBlank { "Service" }.take(24),
            isCompleted = false
        )
        val updated = current.copy(
            reminders = listOf(newReminder) + baseReminders,
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            com.example.reminders.SmartReminderCoordinator.onProfileSavedAsync(getApplication(), updated)
        }
    }

    fun toggleVehicleReminder(reminderId: String) {
        val current = preferences.value.vehicleProfile
        val baseReminders = current.reminders.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_REMINDERS
        }
        val updated = current.copy(
            reminders = baseReminders.map { rem ->
                if (rem.id == reminderId) rem.copy(isCompleted = !rem.isCompleted) else rem
            },
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            com.example.reminders.SmartReminderCoordinator.onProfileSavedAsync(getApplication(), updated)
        }
    }

    fun deleteVehicleReminder(reminderId: String) {
        val current = preferences.value.vehicleProfile
        val baseReminders = current.reminders.ifEmpty {
            com.example.data.VehicleCareHealthCalculator.DEFAULT_REMINDERS
        }
        val updated = current.copy(
            reminders = baseReminders.filterNot { it.id == reminderId },
            isConfigured = true
        )
        viewModelScope.launch {
            preferencesRepository.saveVehicleProfile(updated)
            com.example.reminders.SmartReminderCoordinator.onProfileSavedAsync(getApplication(), updated)
        }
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

    fun setPreferredDayNightTheme(themeId: AutoDeckThemeId, isDay: Boolean) {
        viewModelScope.launch {
            val current = preferencesRepository.currentPreferences().ambientThemeStudioConfig
            val updated = if (isDay) {
                current.copy(dayThemeId = themeId).sanitized()
            } else {
                current.copy(nightThemeId = themeId).sanitized()
            }
            preferencesRepository.saveAmbientThemeStudioConfig(updated)
            val msgRes = if (isDay) {
                R.string.theme_gallery_saved_day_msg
            } else {
                R.string.theme_gallery_saved_night_msg
            }
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = appContext.getString(msgRes, themeId.displayName))
            )
        }
    }

    fun updateAutoDayNightConfig(config: com.example.ui.theme.AutoDayNightConfig) {
        viewModelScope.launch {
            val current = preferencesRepository.currentPreferences().ambientThemeStudioConfig
            val updated = current.copy(autoDayNightConfig = config.sanitized()).sanitized()
            preferencesRepository.saveAmbientThemeStudioConfig(updated)
        }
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

    fun importCustomWallpaper(uri: Uri) {
        viewModelScope.launch {
            when (val res = preferencesRepository.importCustomWallpaper(uri)) {
                is WallpaperImportResult.Success -> {
                    _snackbarEvents.tryEmit(
                        LauncherSnackbarEvent(message = appContext.getString(R.string.theme_wallpaper_active))
                    )
                }
                is WallpaperImportResult.Error -> {
                    _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = res.reason))
                }
            }
        }
    }

    fun clearCustomWallpaper() {
        viewModelScope.launch { preferencesRepository.clearCustomWallpaper() }
    }

    fun setWallpaperDimPercent(percent: Int) {
        viewModelScope.launch { preferencesRepository.setWallpaperDimPercent(percent) }
    }

    private val _isWallpaperImporting = MutableStateFlow(false)
    val isWallpaperImporting: StateFlow<Boolean> = _isWallpaperImporting.asStateFlow()

    fun saveWallpaperStudioConfig(config: com.example.wallpaper.WallpaperStudioConfig) {
        viewModelScope.launch {
            preferencesRepository.saveWallpaperStudioConfig(config)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = appContext.getString(R.string.wallpaper_studio_saved))
            )
        }
    }

    fun importWallpaperForSlot(
        uri: Uri,
        slot: com.example.wallpaper.WallpaperSlot,
        onImported: (com.example.wallpaper.WallpaperSlotConfig) -> Unit
    ) {
        if (_isWallpaperImporting.value) return
        viewModelScope.launch {
            _isWallpaperImporting.value = true
            try {
                when (val res = preferencesRepository.importWallpaperForSlot(uri, slot)) {
                    is com.example.data.ScopedWallpaperImportResult.Success -> {
                        val defaultScrim = if (slot == com.example.wallpaper.WallpaperSlot.DAY) {
                            com.example.wallpaper.WallpaperSlotConfig.DEFAULT_DAY_SCRIM
                        } else {
                            com.example.wallpaper.WallpaperSlotConfig.DEFAULT_NIGHT_SCRIM
                        }
                        val nextSlot = com.example.wallpaper.WallpaperSlotConfig(
                            kind = com.example.wallpaper.WallpaperSourceKind.CUSTOM_FILE,
                            customFilePath = res.path,
                            customWidth = res.width,
                            customHeight = res.height,
                            scaleMode = com.example.wallpaper.WallpaperScaleMode.CROP,
                            zoom = 1f,
                            panX = 0f,
                            panY = 0f,
                            scrimPercent = defaultScrim
                        )
                        onImported(nextSlot)
                        _snackbarEvents.tryEmit(
                            LauncherSnackbarEvent(message = "${slot.label} wallpaper imported — tap Save to apply")
                        )
                    }
                    is com.example.data.ScopedWallpaperImportResult.Error -> {
                        _snackbarEvents.tryEmit(LauncherSnackbarEvent(message = res.reason))
                    }
                }
            } finally {
                _isWallpaperImporting.value = false
            }
        }
    }

    fun resetWallpaperStudioConfig() {
        viewModelScope.launch {
            preferencesRepository.resetWallpaperStudioConfig()
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = appContext.getString(R.string.wallpaper_studio_restored))
            )
        }
    }

    fun resetThemeToDefault() {
        viewModelScope.launch {
            preferencesRepository.resetThemeToDefault()
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(message = appContext.getString(R.string.theme_reset_default))
            )
        }
    }

    fun toggleFavoriteApp(packageName: String) {
        viewModelScope.launch { preferencesRepository.toggleFavoriteApp(packageName) }
    }

    fun moveFavoriteApp(packageName: String, delta: Int) {
        viewModelScope.launch { preferencesRepository.moveFavoriteApp(packageName, delta) }
    }

    fun toggleHideApp(packageName: String) {
        viewModelScope.launch { preferencesRepository.toggleHideApp(packageName) }
    }

    fun savePersonalShortcut(
        packageName: String,
        customName: String,
        iconKey: ShortcutIconKey
    ) {
        viewModelScope.launch {
            preferencesRepository.upsertPersonalShortcut(packageName, customName, iconKey)
        }
    }

    fun removePersonalShortcut(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.removePersonalShortcut(packageName)
        }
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

    fun setNotificationCategoryEnabled(category: NotificationSourceCategory, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationCategoryEnabled(category, enabled)
        }
    }

    fun clearNotificationHistory() {
        viewModelScope.launch {
            preferencesRepository.clearNotificationHistory()
        }
    }

    // --- AutoDeck Widget Dashboard ---

    fun refreshWidgetDashboardData() {
        refreshWidgetWeather()
        refreshWidgetCalendar()
    }

    fun refreshWidgetWeather() {
        viewModelScope.launch {
            _widgetWeather.value = weatherWidgetRepository.refreshWeather()
        }
    }

    fun refreshWidgetCalendar() {
        viewModelScope.launch {
            _widgetCalendar.value = calendarWidgetRepository.loadUpcomingEvents()
        }
    }

    fun addDashboardWidget(
        type: AutoDeckWidgetType,
        spanSize: com.example.widgets.WidgetSpanSize = type.defaultSpan
    ) {
        viewModelScope.launch { preferencesRepository.addDashboardWidget(type, spanSize) }
    }

    fun saveSmartStackConfig(config: com.example.widgets.SmartStackConfig) {
        viewModelScope.launch { preferencesRepository.saveSmartStackConfig(config) }
    }

    fun removeDashboardWidget(widgetId: String) {
        viewModelScope.launch { preferencesRepository.removeDashboardWidget(widgetId) }
    }

    fun moveDashboardWidget(widgetId: String, delta: Int) {
        viewModelScope.launch { preferencesRepository.moveDashboardWidget(widgetId, delta) }
    }

    fun cycleDashboardWidgetSize(widgetId: String) {
        viewModelScope.launch { preferencesRepository.cycleDashboardWidgetSize(widgetId) }
    }

    fun setWidgetThemeMode(mode: WidgetThemeMode) {
        viewModelScope.launch { preferencesRepository.setWidgetThemeMode(mode) }
    }

    fun resetWidgetLayout() {
        viewModelScope.launch { preferencesRepository.resetWidgetLayout() }
    }

    fun dismissNotification(key: String) {
        val matched = smartNotifications.value.visibleNotifications.firstOrNull { it.key == key }
        if (matched != null && matched.isInternalAutoDeck) {
            viewModelScope.launch {
                preferencesRepository.addDismissedNotificationKeys(listOf(matched.effectiveDedupKey))
            }
        } else {
            AutoDeckNotificationListenerService.dismissNotification(key)
        }
    }

    fun dismissAllNotifications() {
        AutoDeckNotificationListenerService.dismissAllClearable()
        val internalDedupKeys = smartNotifications.value.visibleNotifications
            .filter { it.isInternalAutoDeck && it.isClearable }
            .map { it.effectiveDedupKey }
        if (internalDedupKeys.isNotEmpty()) {
            viewModelScope.launch {
                preferencesRepository.addDismissedNotificationKeys(internalDedupKeys)
            }
        }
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
                masterEnabled = true,
                selectedPreset = SoundPreset.CUSTOM,
                activeCustomProfileId = "",
                bandLevelsDb = updated
            )
        }
    }

    fun setEqualizerTone(bassDb: Float, midDb: Float, trebleDb: Float) {
        updateEqualizerConfig { current ->
            current.copy(
                masterEnabled = true,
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

    fun setEqualizerFader(fader: Float) {
        updateEqualizerConfig { current ->
            current.copy(fader = fader.coerceIn(-1f, 1f))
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
            bassIntensityPercent = current.bassIntensityPercent,
            balance = current.balance,
            fader = current.fader,
            loudnessEnabled = current.loudnessEnabled,
            loudnessPercent = current.loudnessPercent,
            soundstageWidthPercent = current.soundstageWidthPercent,
            musicClarityPercent = current.musicClarityPercent,
            vocalClarityPercent = current.vocalClarityPercent,
            controlledBassPercent = current.controlledBassPercent,
            lowFrequencyControlPercent = current.lowFrequencyControlPercent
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
                balance = profile.balance.coerceIn(-1f, 1f),
                fader = profile.fader.coerceIn(-1f, 1f),
                loudnessEnabled = profile.loudnessEnabled,
                loudnessPercent = profile.loudnessPercent.coerceIn(0, 100),
                concertModeEnabled = profile.concertModeEnabled,
                concertSpace = profile.concertSpace,
                soundstageWidthPercent = profile.soundstageWidthPercent.coerceIn(0, 100),
                musicClarityPercent = profile.musicClarityPercent.coerceIn(0, 100),
                vocalClarityPercent = profile.vocalClarityPercent.coerceIn(0, 100),
                controlledBassPercent = profile.controlledBassPercent.coerceIn(0, 100),
                bassBoostEnabled = profile.bassBoostEnabled,
                bassMode = profile.bassMode,
                bassIntensityPercent = profile.bassIntensityPercent.coerceIn(0, 100),
                lowFrequencyControlPercent = profile.lowFrequencyControlPercent.coerceIn(0, 100)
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

    // --- Premium Vehicle & Apps Menu Actions ---

    fun moveVehicleMenuShortcut(shortcutKey: String, delta: Int) {
        val current = VehicleShortcutId.normalizeOrder(preferences.value.vehicleMenuOrder).map { it.key }
        val updated = MenuReorderHelper.moveKeyByDelta(current, shortcutKey, delta)
        if (updated != current) {
            viewModelScope.launch { preferencesRepository.saveVehicleMenuOrder(updated) }
        }
    }

    fun reorderVehicleMenuShortcut(fromKey: String, toKey: String) {
        val current = VehicleShortcutId.normalizeOrder(preferences.value.vehicleMenuOrder).map { it.key }
        val fromIdx = current.indexOf(fromKey)
        val toIdx = current.indexOf(toKey)
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return
        val updated = MenuReorderHelper.moveItem(current, fromIdx, toIdx)
        viewModelScope.launch { preferencesRepository.saveVehicleMenuOrder(updated) }
    }

    fun saveVehicleShortcutCustomization(
        shortcutKey: String,
        customName: String,
        iconKey: String,
        iconModeOverride: UniversalIconMode?,
        isHidden: Boolean,
        isPinned: Boolean,
        clearCustomImage: Boolean = false
    ) {
        val current = preferences.value.vehicleMenuCustomizations.toMutableMap()
        val existing = current[shortcutKey]
        val nextImagePath = if (clearCustomImage) {
            CustomShortcutIconCache.evict(existing?.customImagePath)
            ""
        } else {
            existing?.customImagePath.orEmpty()
        }
        current[shortcutKey] = MenuShortcutCustomization(
            shortcutKey = shortcutKey,
            customName = customName.trim().take(36),
            iconKey = iconKey.trim(),
            customImagePath = nextImagePath,
            iconModeOverride = iconModeOverride,
            isHidden = isHidden,
            isPinned = isPinned
        )
        viewModelScope.launch { preferencesRepository.saveVehicleMenuCustomizations(current) }
    }

    fun toggleVehicleShortcutPin(shortcutKey: String) {
        val current = preferences.value.vehicleMenuCustomizations.toMutableMap()
        val existing = current[shortcutKey] ?: MenuShortcutCustomization(shortcutKey = shortcutKey)
        current[shortcutKey] = existing.copy(isPinned = !existing.isPinned)
        viewModelScope.launch { preferencesRepository.saveVehicleMenuCustomizations(current) }
    }

    fun toggleVehicleShortcutHidden(shortcutKey: String) {
        val current = preferences.value.vehicleMenuCustomizations.toMutableMap()
        val existing = current[shortcutKey] ?: MenuShortcutCustomization(shortcutKey = shortcutKey)
        current[shortcutKey] = existing.copy(isHidden = !existing.isHidden)
        viewModelScope.launch { preferencesRepository.saveVehicleMenuCustomizations(current) }
    }

    fun importVehicleShortcutIcon(shortcutKey: String, uri: Uri) {
        viewModelScope.launch {
            val savedPath = preferencesRepository.importCustomShortcutIcon(uri, "veh_$shortcutKey")
            if (savedPath != null) {
                CustomShortcutIconCache.evict(savedPath)
                val current = preferences.value.vehicleMenuCustomizations.toMutableMap()
                val existing = current[shortcutKey] ?: MenuShortcutCustomization(shortcutKey = shortcutKey)
                current[shortcutKey] = existing.copy(
                    customImagePath = savedPath,
                    iconModeOverride = UniversalIconMode.CUSTOM
                )
                preferencesRepository.saveVehicleMenuCustomizations(current)
                _snackbarEvents.tryEmit(LauncherSnackbarEvent("Custom shortcut icon saved"))
            } else {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent("Could not load selected image"))
            }
        }
    }

    fun moveInstalledAppInMenu(packageName: String, delta: Int, visibleOrder: List<String>) {
        val updated = MenuReorderHelper.moveKeyByDelta(visibleOrder, packageName, delta)
        if (updated != visibleOrder) {
            viewModelScope.launch { preferencesRepository.saveInstalledAppOrder(updated) }
        }
    }

    fun saveInstalledAppCustomization(
        packageName: String,
        customName: String,
        iconKey: String,
        iconModeOverride: UniversalIconMode?,
        clearCustomImage: Boolean = false
    ) {
        val current = preferences.value.installedAppCustomizations.toMutableMap()
        val existing = current[packageName]
        val nextImagePath = if (clearCustomImage) {
            CustomShortcutIconCache.evict(existing?.customImagePath)
            ""
        } else {
            existing?.customImagePath.orEmpty()
        }
        current[packageName] = InstalledAppMenuCustomization(
            packageName = packageName,
            customName = customName.trim().take(36),
            iconKey = iconKey.trim(),
            customImagePath = nextImagePath,
            iconModeOverride = iconModeOverride
        )
        viewModelScope.launch { preferencesRepository.saveInstalledAppCustomizations(current) }
    }

    fun importInstalledAppIcon(packageName: String, uri: Uri) {
        viewModelScope.launch {
            val savedPath = preferencesRepository.importCustomShortcutIcon(uri, "app_$packageName")
            if (savedPath != null) {
                CustomShortcutIconCache.evict(savedPath)
                val current = preferences.value.installedAppCustomizations.toMutableMap()
                val existing = current[packageName] ?: InstalledAppMenuCustomization(packageName = packageName)
                current[packageName] = existing.copy(
                    customImagePath = savedPath,
                    iconModeOverride = UniversalIconMode.CUSTOM
                )
                preferencesRepository.saveInstalledAppCustomizations(current)
                _snackbarEvents.tryEmit(LauncherSnackbarEvent("Custom app icon saved"))
            } else {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent("Could not load selected image"))
            }
        }
    }

    fun resetVehicleAndAppsMenu() {
        viewModelScope.launch {
            preferencesRepository.resetVehicleAndAppsMenuToDefault()
            _snackbarEvents.tryEmit(LauncherSnackbarEvent("Vehicle & Apps menu restored to default"))
        }
    }

    // --- Valet Mode (separate from Quiet Mode) ---

    @Volatile
    private var latestValetConfigCache: ValetModeConfig? = null

    private fun currentValetConfig(): ValetModeConfig =
        latestValetConfigCache ?: preferences.value.valetModeConfig

    private fun persistValetConfig(updated: ValetModeConfig, snackbar: String? = null) {
        latestValetConfigCache = updated
        viewModelScope.launch {
            preferencesRepository.saveValetModeConfig(updated)
            if (snackbar != null) {
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(snackbar))
            }
        }
    }

    /**
     * Activates Valet Mode with the owner-selected authentication mode.
     * Never stores or logs plaintext PINs, phone numbers, or recovery codes.
     * Returns a newly generated 8-digit Owner Recovery Key once if none was configured yet.
     */
    fun activateValetMode(authMode: ValetAuthMode, rawCredential: String): String? {
        val current = currentValetConfig()
        val envelope = if (authMode == ValetAuthMode.DISABLED) {
            ""
        } else {
            val sealed = ValetSecurityEngine.sealCredentialForMode(rawCredential, authMode)
            if (sealed.isBlank()) return null
            sealed
        }

        var oneTimeRecoveryCode: String? = null
        val (recoverySalt, recoveryHash) = if (!current.hasRecoveryConfigured && authMode != ValetAuthMode.DISABLED) {
            val code = ValetCredentialHasher.generateRecoveryCode()
            oneTimeRecoveryCode = code
            ValetSecurityEngine.sealRecoveryCode(code)
        } else {
            current.recoverySaltHex to current.recoveryHashHex
        }

        val updated = current.copy(
            isEnabled = true,
            authMode = authMode,
            credentialEnvelope = envelope,
            pinHashHex = "",
            pinSaltHex = "",
            recoverySaltHex = recoverySalt,
            recoveryHashHex = recoveryHash,
            lockoutState = current.lockoutState.copy(consecutiveFailures = 0)
        )
        persistValetConfig(updated, "Valet Mode activated")
        return oneTimeRecoveryCode
    }

    fun attemptExitValetMode(rawCredential: String): ValetVerificationResult {
        val current = currentValetConfig()
        val result = ValetSecurityEngine.verifyAndRecordExitAttempt(
            config = current,
            rawInput = rawCredential,
            nowEpochMs = System.currentTimeMillis()
        )
        when (result) {
            is ValetVerificationResult.Success ->
                persistValetConfig(result.updatedConfig, "Valet Mode disabled")
            is ValetVerificationResult.Failure ->
                persistValetConfig(result.updatedConfig)
            is ValetVerificationResult.LockedOut ->
                persistValetConfig(result.updatedConfig)
        }
        return result
    }

    fun attemptValetRecovery(rawRecoveryCode: String): ValetVerificationResult {
        val current = currentValetConfig()
        val result = ValetSecurityEngine.verifyRecoveryAndRecord(
            config = current,
            rawRecoveryCode = rawRecoveryCode,
            nowEpochMs = System.currentTimeMillis()
        )
        when (result) {
            is ValetVerificationResult.Success ->
                persistValetConfig(result.updatedConfig, "Valet Mode unlocked via Owner Recovery Key")
            is ValetVerificationResult.Failure ->
                persistValetConfig(result.updatedConfig)
            is ValetVerificationResult.LockedOut ->
                persistValetConfig(result.updatedConfig)
        }
        return result
    }

    fun updateValetLockoutConfig(lockoutConfig: ValetLockoutConfig) {
        val updated = currentValetConfig().copy(lockoutConfig = lockoutConfig.normalized())
        persistValetConfig(updated)
    }

    fun regenerateValetRecoveryCode(): String {
        val code = ValetCredentialHasher.generateRecoveryCode()
        val (salt, hash) = ValetSecurityEngine.sealRecoveryCode(code)
        val updated = currentValetConfig().copy(
            recoverySaltHex = salt,
            recoveryHashHex = hash
        )
        persistValetConfig(updated, "New Owner Recovery Key generated")
        return code
    }

    fun verifyValetOwnerCredential(rawCredential: String): Boolean {
        val current = currentValetConfig()
        if (!current.requiresExitVerification) return true
        return ValetSecurityEngine.verifyCredential(current, rawCredential)
    }

    fun clearValetSecurityHistory(rawCredential: String): Boolean {
        val current = currentValetConfig()
        val cleared = if (!current.requiresExitVerification) {
            current.copy(securityHistory = com.example.menu.ValetSecurityHistoryState())
        } else {
            ValetSecurityEngine.clearHistoryAuthenticated(current, rawCredential)
        } ?: return false
        persistValetConfig(cleared, "Valet security history cleared")
        return true
    }

    // Legacy 4-digit PIN API preserved for backward compatibility
    fun enableValetMode(pin: String): Boolean {
        if (!ValetPinHasher.isValidPinFormat(pin)) return false
        val salt = ValetPinHasher.generateSaltHex()
        val hash = ValetPinHasher.hashPin(pin, salt)
        val updated = currentValetConfig().copy(
            isEnabled = true,
            pinHashHex = hash,
            pinSaltHex = salt,
            credentialEnvelope = "",
            authMode = ValetAuthMode.PIN_6
        )
        persistValetConfig(updated, "Valet Mode activated")
        return true
    }

    fun tryExitValetMode(pin: String): Boolean {
        val current = currentValetConfig()
        if (!current.isEnabled) return true
        val res = attemptExitValetMode(pin)
        return res is ValetVerificationResult.Success
    }

    fun updateValetPrivacyConfig(
        hiddenVehicleShortcutKeys: Set<String>,
        hiddenAppPackages: Set<String>,
        hideOwnerAndRegistration: Boolean,
        hideVehicleDocuments: Boolean,
        hideRecentCallsAndShortcuts: Boolean
    ) {
        val updated = currentValetConfig().copy(
            hiddenVehicleShortcutKeys = hiddenVehicleShortcutKeys,
            hiddenAppPackages = hiddenAppPackages,
            hideOwnerAndRegistration = hideOwnerAndRegistration,
            hideVehicleDocuments = hideVehicleDocuments,
            hideRecentCallsAndShortcuts = hideRecentCallsAndShortcuts
        )
        persistValetConfig(updated)
    }

    // --- Quiet Mode (separate from Valet Mode) ---

    fun toggleQuietMode() {
        val current = preferences.value.quietModeConfig
        val next = current.copy(isEnabled = !current.isEnabled)
        viewModelScope.launch {
            preferencesRepository.saveQuietModeConfig(next)
            _snackbarEvents.tryEmit(
                LauncherSnackbarEvent(
                    if (next.isEnabled) "Quiet Mode on — essential vehicle warnings stay visible"
                    else "Quiet Mode off"
                )
            )
        }
    }

    fun updateQuietModeConfig(config: QuietModeConfig) {
        viewModelScope.launch { preferencesRepository.saveQuietModeConfig(config) }
    }

    fun showInfoSnackbar(message: String) {
        _snackbarEvents.tryEmit(LauncherSnackbarEvent(message))
    }

    fun startAutomationEngine() {
        smartAutomationCoordinator.setActionExecutor { rule, source ->
            executeAutomationRule(rule, source)
        }
        smartAutomationCoordinator.startMonitoring()
        smartAutomationCoordinator.onAppStarted()
        viewModelScope.launch {
            systemStatusMonitor.state.collect { status ->
                val isOnline = status.isWifiConnected || status.cellularNetworkConnected
                val prev = lastObservedOnlineState
                lastObservedOnlineState = isOnline
                if (prev == false && isOnline) {
                    smartAutomationCoordinator.onNetworkTransition(true)
                }
            }
        }
    }

    private fun executeAutomationRule(
        rule: com.example.automation.AutomationRule,
        source: String
    ): com.example.automation.AutomationExecutionResult {
        return when (rule.actionType) {
            com.example.automation.AutomationActionType.OPEN_SCREEN -> {
                val target = com.example.automation.AutomationScreenTarget.fromKey(rule.actionParam)
                _automationNavigationEvents.tryEmit(target)
                com.example.automation.AutomationExecutionResult(true, "Opened ${target.label}.")
            }
            com.example.automation.AutomationActionType.APPLY_THEME -> {
                val themeId = AutoDeckThemeId.fromKey(rule.actionParam)
                setThemeId(themeId)
                com.example.automation.AutomationExecutionResult(true, "Switched theme to ${themeId.displayName}.")
            }
            com.example.automation.AutomationActionType.APPLY_DRIVING_MODE -> {
                val modeId = com.example.drivemode.DrivingModeId.fromKey(rule.actionParam)
                val brightnessOk = applyDrivingMode(modeId, activity = null, sourceLabel = "Automation ($source)")
                if (brightnessOk) {
                    com.example.automation.AutomationExecutionResult(true, "Activated ${modeId.title} mode.")
                } else {
                    com.example.automation.AutomationExecutionResult(false, "Mode ${modeId.title} applied, but brightness requires Modify System Settings permission.")
                }
            }
            com.example.automation.AutomationActionType.REFRESH_USB_MEDIA -> {
                usbMusicEngine.refreshLibrary(userInitiatedRefresh = true)
                com.example.automation.AutomationExecutionResult(true, "Triggered USB music library rescan.")
            }
            com.example.automation.AutomationActionType.SHOW_CONNECTIVITY_STATUS -> {
                val s = systemStatus.value
                val bt = if (s.isBluetoothConnected) "BT connected" else if (s.isBluetoothEnabled) "BT on" else "BT off"
                val wifi = if (s.isWifiConnected) "Wi-Fi connected" else if (s.isWifiEnabled) "Wi-Fi on" else "Wi-Fi off"
                val usb = if (s.connectedUsbDeviceCount > 0) "USB connected (${s.connectedUsbDeviceCount})" else "No USB"
                val summary = "$bt • $wifi • $usb"
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(summary))
                com.example.automation.AutomationExecutionResult(true, "Displayed: $summary")
            }
            com.example.automation.AutomationActionType.SET_BRIGHTNESS -> {
                val pct = rule.actionParam.toIntOrNull()?.coerceIn(10, 100) ?: 70
                if (!brightnessState.value.canWriteSystemSettings) {
                    com.example.automation.AutomationExecutionResult(false, "Cannot adjust brightness: grant Modify System Settings permission first.")
                } else {
                    setScreenBrightnessPercent(pct, activity = null)
                    com.example.automation.AutomationExecutionResult(true, "Set screen brightness to $pct%.")
                }
            }
            com.example.automation.AutomationActionType.SHOW_NOTICE -> {
                val msg = rule.actionMessage.ifBlank { rule.name }
                _snackbarEvents.tryEmit(LauncherSnackbarEvent(msg))
                com.example.automation.AutomationExecutionResult(true, "Shown notice: $msg")
            }
        }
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
        mapsController.onDestroy()
        smartAutomationCoordinator.stopMonitoring()
        vehicleCameraController.release()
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
