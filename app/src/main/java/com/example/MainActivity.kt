package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.connectivity.ConnectivitySection
import com.example.data.ShortcutSlot
import com.example.launcher.HomePage2TileId
import com.example.music.UsbMusicPlaybackService
import com.example.startup.ScreenStateReceiver
import com.example.system.LocalUiSoundFeedback
import com.example.ui.ambient.AmbientModeOverlay
import com.example.ui.compass.CompassScreen
import com.example.ui.connectivity.ConnectivityCenterScreen
import com.example.ui.connectivity.IncomingCallOverlay
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.drawer.AppDrawerScreen
import com.example.ui.equalizer.EqualizerScreen
import com.example.ui.music.MusicSourceSelectionScreen
import com.example.ui.music.UsbMusicPlayerScreen
import com.example.ui.notifications.SmartNotificationPanelOverlay
import com.example.ui.settings.LauncherSettingsScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.trip.TripComputerScreen
import com.example.ui.video.VideoPlayerScreen
import com.example.ui.voice.VoiceCommandOverlay
import com.example.ui.welcome.HyundaiWelcomeOverlay
import com.example.ui.welcome.SafetyReminderOverlay
import com.example.ui.welcome.WelcomeVideoOverlay
import com.example.viewmodel.InfotainmentViewModel
import com.example.viewmodel.SnackbarAction
import com.example.viewmodel.StartupSequenceState
import com.example.viewmodel.VoiceNavigationEvent
import com.example.voice.VoiceSessionState

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_APP_DRAWER = "app_drawer"
const val ROUTE_LAUNCHER_SETTINGS = "launcher_settings"
const val ROUTE_COMPASS = "compass"
const val ROUTE_EQUALIZER = "equalizer"
const val ROUTE_TRIP_COMPUTER = "trip_computer"
const val ROUTE_VIDEO_PLAYER = "video_player"
const val ROUTE_MUSIC_SOURCE = "music_source_selection"
const val ROUTE_USB_MUSIC = "usb_music"
const val ROUTE_CONNECTIVITY = "connectivity/{section}"

fun connectivityRoute(section: ConnectivitySection): String = "connectivity/${section.routeKey}"

class MainActivity : ComponentActivity() {

    private val viewModel: InfotainmentViewModel by viewModels()
    private var screenStateReceiver: ScreenStateReceiver? = null
    private var homeReturnSignal = mutableStateOf(0)
    private var openUsbMusicSignal = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.getBooleanExtra(UsbMusicPlaybackService.EXTRA_OPEN_USB_MUSIC, false) == true) {
            openUsbMusicSignal.value += 1
        }

        volumeControlStream = AudioManager.STREAM_MUSIC

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        screenStateReceiver = ScreenStateReceiver.register(
            context = this,
            onScreenOff = { viewModel.onScreenOff() },
            onScreenOn = { viewModel.onScreenOn() }
        )

        setContent {
            val rootPreferences by viewModel.preferences.collectAsStateWithLifecycle()
            AutoDeckTheme(
                themeId = rootPreferences.themeId,
                customThemeColors = rootPreferences.customThemeColors,
                iconStyle = rootPreferences.iconStyle,
                iconPackConfig = rootPreferences.iconPackConfig
            ) {
                val activePalette = LocalAutoDeckTheme.current
                LaunchedEffect(activePalette.isLightTheme) {
                    applySystemBarAppearance(isLightTheme = activePalette.isLightTheme)
                }
                CompositionLocalProvider(
                    LocalUiSoundFeedback provides { viewModel.playUiClick() }
                ) {
                    AutoDeckAppRoot(
                        viewModel = viewModel,
                        homeReturnTrigger = homeReturnSignal.value,
                        openUsbMusicTrigger = openUsbMusicSignal.value,
                        onImmersiveOverlayChanged = { immersive ->
                            applyImmersiveOverlayMode(immersive)
                        }
                    )
                }
            }
        }
    }

    private fun applySystemBarAppearance(isLightTheme: Boolean) {
        val decor = window.decorView
        decor.post {
            if (isDestroyed || isFinishing) return@post
            val controller = WindowCompat.getInsetsController(window, decor)
            controller.isAppearanceLightStatusBars = isLightTheme
            controller.isAppearanceLightNavigationBars = isLightTheme
        }
    }

    private var lastAppliedImmersiveMode: Boolean = false

    private fun applyImmersiveOverlayMode(immersive: Boolean) {
        if (lastAppliedImmersiveMode == immersive) return
        lastAppliedImmersiveMode = immersive
        val decor = window.decorView
        decor.post {
            if (isDestroyed || isFinishing) return@post
            val controller = WindowCompat.getInsetsController(window, decor)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (immersive) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onActivityStarted()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onActivityStopped()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(UsbMusicPlaybackService.EXTRA_OPEN_USB_MUSIC, false)) {
            openUsbMusicSignal.value += 1
        } else if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.action == Intent.ACTION_MAIN) {
            homeReturnSignal.value += 1
        }
    }

    override fun onDestroy() {
        screenStateReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        screenStateReceiver = null
        super.onDestroy()
    }
}

@Composable
private fun AutoDeckAppRoot(
    viewModel: InfotainmentViewModel,
    homeReturnTrigger: Int,
    openUsbMusicTrigger: Int,
    onImmersiveOverlayChanged: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val externalMediaState by viewModel.externalMediaState.collectAsStateWithLifecycle()
    val usbMusicState by viewModel.usbMusicState.collectAsStateWithLifecycle()
    val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
    val volumeState by viewModel.volumeState.collectAsStateWithLifecycle()
    val isAmbientModeActive by viewModel.isAmbientModeActive.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val isDefaultHome by viewModel.isDefaultHomeLauncher.collectAsStateWithLifecycle()
    val startupState by viewModel.startupSequenceState.collectAsStateWithLifecycle()
    val isImportingVideo by viewModel.isImportingVideo.collectAsStateWithLifecycle()
    val voiceAvailability by viewModel.voiceAvailability.collectAsStateWithLifecycle()
    val voiceSessionState by viewModel.voiceSessionState.collectAsStateWithLifecycle()
    val wakeWordState by viewModel.wakeWordUiState.collectAsStateWithLifecycle()
    val smartNotifications by viewModel.smartNotifications.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val activeCallState by viewModel.activeCallState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val recentCallsState by viewModel.recentCallsState.collectAsStateWithLifecycle()
    val hasPhonePermission by viewModel.hasPhonePermission.collectAsStateWithLifecycle()
    val palette = LocalAutoDeckTheme.current

    var showNotificationPanel by remember { mutableStateOf(false) }
    var pendingStartListeningAfterPerm by remember { mutableStateOf(false) }
    var pendingTestModeAfterPerm by remember { mutableStateOf(false) }
    var pendingEnableWakeWordAfterPerm by remember { mutableStateOf(false) }

    val connectivityPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.connectivity.refreshPermissionsAndSnapshots()
        if (results[Manifest.permission.READ_CONTACTS] == true) {
            viewModel.connectivity.refreshContacts()
        }
        if (results[Manifest.permission.READ_CALL_LOG] == true) {
            viewModel.connectivity.refreshRecentCalls()
        }
    }

    val visualizerPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onVisualizerPermissionResult(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onNotificationPermissionResult(granted)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val shouldStart = pendingStartListeningAfterPerm
        val isTest = pendingTestModeAfterPerm
        val shouldEnableWake = pendingEnableWakeWordAfterPerm
        pendingStartListeningAfterPerm = false
        pendingTestModeAfterPerm = false
        pendingEnableWakeWordAfterPerm = false
        viewModel.onMicrophonePermissionResult(
            granted = granted,
            startListeningIfGranted = shouldStart,
            isTestMode = isTest,
            enableWakeWordIfGranted = shouldEnableWake
        )
        if (granted && shouldEnableWake &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !viewModel.hasNotificationPermission()
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val activateVoiceRecognition: (Boolean) -> Unit = { isTestMode ->
        if (viewModel.hasMicrophonePermission()) {
            viewModel.startVoiceListening(isTestMode = isTestMode)
        } else {
            pendingStartListeningAfterPerm = true
            pendingTestModeAfterPerm = isTestMode
            pendingEnableWakeWordAfterPerm = false
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val toggleWakeWordEnabled: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.setWakeWordEnabled(false)
        } else if (viewModel.hasMicrophonePermission()) {
            viewModel.setWakeWordEnabled(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !viewModel.hasNotificationPermission()
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            pendingStartListeningAfterPerm = false
            pendingTestModeAfterPerm = false
            pendingEnableWakeWordAfterPerm = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    var isVideoFullscreen by remember { mutableStateOf(false) }

    val isImmersiveOverlayActive =
        startupState !is StartupSequenceState.Home || isAmbientModeActive || isVideoFullscreen

    LaunchedEffect(isImmersiveOverlayActive) {
        onImmersiveOverlayChanged(isImmersiveOverlayActive)
    }

    var pendingSettingsPickerSlot by remember { mutableStateOf<ShortcutSlot?>(null) }

    // Pressing physical/system Home button returns cleanly to Dashboard without replaying welcome video.
    LaunchedEffect(homeReturnTrigger) {
        if (homeReturnTrigger > 0) {
            pendingSettingsPickerSlot = null
            showNotificationPanel = false
            viewModel.exitAmbientMode()
            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
        }
    }

    LaunchedEffect(openUsbMusicTrigger) {
        if (openUsbMusicTrigger > 0) {
            showNotificationPanel = false
            viewModel.exitAmbientMode()
            navController.navigateSingleTop(ROUTE_USB_MUSIC)
        }
    }

    LaunchedEffect(isAmbientModeActive, startupState) {
        if (isAmbientModeActive || startupState !is StartupSequenceState.Home) {
            showNotificationPanel = false
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.voiceNavigationEvents.collect { event ->
            showNotificationPanel = false
            when (event) {
                VoiceNavigationEvent.GoHome -> {
                    pendingSettingsPickerSlot = null
                    navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                }
                VoiceNavigationEvent.OpenAppDrawer -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_APP_DRAWER)
                }
                VoiceNavigationEvent.OpenAutoDeckSettings -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                when (val action = event.action) {
                    is SnackbarAction.AssignSlot -> {
                        pendingSettingsPickerSlot = action.slot
                        navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                    }
                    SnackbarAction.OpenLauncherSettings -> {
                        pendingSettingsPickerSlot = null
                        navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                    }
                    null -> Unit
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = palette.backgroundTop,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        shape = RoundedCornerShape(12.dp),
                        containerColor = palette.panelElevated,
                        contentColor = palette.textPrimary,
                        action = {
                            data.visuals.actionLabel?.let { label ->
                                TextButton(onClick = { data.performAction() }) {
                                    Text(text = label, color = palette.accent)
                                }
                            }
                        }
                    ) {
                        Text(text = data.visuals.message, color = palette.textPrimary)
                    }
                }
            }
        ) { innerPadding ->
            // Note: Screens manage status/navigation bar insets cleanly for full-bleed OEM dark styling.
            val unused = innerPadding
            NavHost(
                navController = navController,
                startDestination = ROUTE_DASHBOARD,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(ROUTE_DASHBOARD) {
                    val configuredBridgeLabel = remember(preferences.androidAutoPackage, installedApps) {
                        if (preferences.androidAutoPackage.isNotBlank()) {
                            viewModel.resolvedLabelForSlot(ShortcutSlot.ANDROID_AUTO)
                        } else {
                            null
                        }
                    }
                    val configuredRadioLabel = remember(preferences.radioPackage, installedApps) {
                        if (preferences.radioPackage.isNotBlank()) {
                            viewModel.resolvedLabelForSlot(ShortcutSlot.RADIO)
                        } else {
                            null
                        }
                    }
                    val configuredPhoneLabel = remember(preferences.phonePackage, installedApps) {
                        if (preferences.phonePackage.isNotBlank()) {
                            viewModel.resolvedLabelForSlot(ShortcutSlot.PHONE)
                        } else {
                            null
                        }
                    }
                    val configuredCarPlayLabel = remember(preferences.appleCarPlayPackage, installedApps) {
                        if (preferences.appleCarPlayPackage.isNotBlank()) {
                            viewModel.resolvedLabelForSlot(ShortcutSlot.APPLE_CARPLAY)
                        } else {
                            null
                        }
                    }

                    val page2ResolvedApps = remember(installedApps, preferences.mapsPackage) {
                        HomePage2TileId.entries.associateWith { tileId ->
                            if (tileId == HomePage2TileId.VIDEO_PLAYER) {
                                null
                            } else {
                                viewModel.resolvePage2InstalledApp(tileId)
                            }
                        }
                    }

                    DashboardScreen(
                        systemStatus = systemStatus,
                        mediaState = mediaState,
                        volumeState = volumeState,
                        androidAutoSubLabel = configuredBridgeLabel,
                        radioSubLabel = configuredRadioLabel,
                        phoneSubLabel = configuredPhoneLabel,
                        appleCarPlaySubLabel = configuredCarPlayLabel,
                        onPowerClick = { viewModel.enterAmbientMode() },
                        onHeaderBluetoothClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                        },
                        onHeaderMenuClick = {
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_APP_DRAWER)
                        },
                        onMediaHeaderClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                        },
                        onMediaPlayPause = {
                            val hasUsbOrDemo = usbMusicState.playback.currentTrack != null ||
                                usbMusicState.allTracks.isNotEmpty()
                            if (!hasUsbOrDemo && !mediaState.isActiveSession) {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                            } else {
                                viewModel.onMediaPlayPause()
                            }
                        },
                        onMediaPrevious = { viewModel.onMediaPrevious() },
                        onMediaNext = { viewModel.onMediaNext() },
                        onMediaSeekTo = { viewModel.onMediaSeekTo(it) },
                        onAndroidAutoClick = { viewModel.launchShortcut(ShortcutSlot.ANDROID_AUTO) },
                        onRadioClick = { viewModel.launchShortcut(ShortcutSlot.RADIO) },
                        onPhoneClick = {
                            if (preferences.phonePackage.isNotBlank()) {
                                viewModel.launchShortcut(ShortcutSlot.PHONE)
                            } else {
                                showNotificationPanel = false
                                navController.navigateSingleTop(connectivityRoute(ConnectivitySection.PHONE))
                            }
                        },
                        onAppleCarPlayClick = { viewModel.launchShortcut(ShortcutSlot.APPLE_CARPLAY) },
                        onVolumePercentChange = { viewModel.onVolumePercentChange(it) },
                        onToggleVolumeMute = { viewModel.onToggleVolumeMute() },
                        onRefreshVolume = { viewModel.refreshVolume() },
                        voiceCommandsEnabled = preferences.voiceCommandsEnabled,
                        isVoiceListening = voiceSessionState is VoiceSessionState.Listening,
                        onVoiceMicClick = { activateVoiceRecognition(false) },
                        onCompassClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_COMPASS)
                        },
                        notificationPanelEnabled = preferences.notificationPanelEnabled,
                        notificationCount = smartNotifications.count,
                        onNotificationsClick = {
                            viewModel.refreshSmartNotifications()
                            showNotificationPanel = true
                        },
                        isEqualizerActive = preferences.equalizerConfig.masterEnabled,
                        onEqualizerClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_EQUALIZER)
                        },
                        resolvePage2InstalledApp = { tileId -> page2ResolvedApps[tileId] },
                        onPage2TileClick = { tileId ->
                            when (tileId) {
                                HomePage2TileId.GOOGLE_MAPS ->
                                    viewModel.launchPage2AppTile(HomePage2TileId.GOOGLE_MAPS)
                                HomePage2TileId.COMPASS -> {
                                    showNotificationPanel = false
                                    navController.navigateSingleTop(ROUTE_COMPASS)
                                }
                                HomePage2TileId.AUDIO_EQUALIZER -> {
                                    showNotificationPanel = false
                                    navController.navigateSingleTop(ROUTE_EQUALIZER)
                                }
                                HomePage2TileId.CRETA_VOICE -> {
                                    showNotificationPanel = false
                                    activateVoiceRecognition(false)
                                }
                                HomePage2TileId.TRIP_COMPUTER -> {
                                    showNotificationPanel = false
                                    navController.navigateSingleTop(ROUTE_TRIP_COMPUTER)
                                }
                                HomePage2TileId.VIDEO_PLAYER -> {
                                    showNotificationPanel = false
                                    navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                                }
                            }
                        },
                        usbMusicPlayback = usbMusicState.playback,
                        onOpenMusicSources = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                        },
                        onOpenUsbMusicPlayer = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onMiniPlayerPlayPause = { viewModel.usbMusicEngine.togglePlayPause() },
                        onMiniPlayerNext = { viewModel.usbMusicEngine.skipNext(userInitiated = true) },
                        homeReturnTrigger = homeReturnTrigger
                    )
                }

                composable(
                    route = ROUTE_EQUALIZER,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    EqualizerScreen(
                        systemStatus = systemStatus,
                        uiState = equalizerState,
                        onScreenVisibilityChanged = { visible ->
                            viewModel.setEqualizerScreenVisible(visible)
                        },
                        onBack = { navController.popBackStack() },
                        onMasterEnabledChange = { viewModel.setEqualizerMasterEnabled(it) },
                        onSelectPreset = { viewModel.selectEqualizerPreset(it) },
                        onBandLevelChange = { idx, db -> viewModel.setEqualizerBandLevel(idx, db) },
                        onToneChange = { b, m, t -> viewModel.setEqualizerTone(b, m, t) },
                        onBalanceChange = { viewModel.setEqualizerBalance(it) },
                        onLoudnessChange = { en, pct -> viewModel.setEqualizerLoudness(en, pct) },
                        onConcertModeEnabledChange = { viewModel.setEqualizerConcertModeEnabled(it) },
                        onSelectConcertSpace = { viewModel.selectEqualizerConcertSpace(it) },
                        onConcertParamsChange = { w, mc, vc, cb ->
                            viewModel.setEqualizerConcertParams(w, mc, vc, cb)
                        },
                        onBassBoostEnabledChange = { viewModel.setEqualizerBassBoostEnabled(it) },
                        onSelectBassMode = { viewModel.selectEqualizerBassMode(it) },
                        onBassParamsChange = { intensity, lowFreq ->
                            viewModel.setEqualizerBassParams(intensity, lowFreq)
                        },
                        onSaveCustomProfile = { viewModel.saveCustomEqualizerProfile(it) },
                        onLoadCustomProfile = { viewModel.loadCustomEqualizerProfile(it) },
                        onDeleteCustomProfile = { viewModel.deleteCustomEqualizerProfile(it) },
                        onResetToDefaults = { viewModel.resetEqualizerToDefaults() },
                        onRequestVisualizerPermission = {
                            visualizerPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                }

                composable(
                    route = ROUTE_COMPASS,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    CompassScreen(
                        systemStatus = systemStatus,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_TRIP_COMPUTER,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    TripComputerScreen(
                        systemStatus = systemStatus,
                        onBack = { navController.popBackStack() },
                        onOpenLocationSettings = { viewModel.openLocationSettings() }
                    )
                }

                composable(
                    route = ROUTE_VIDEO_PLAYER,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    VideoPlayerScreen(
                        systemStatus = systemStatus,
                        volumeState = volumeState,
                        onVolumePercentChange = { viewModel.onVolumePercentChange(it) },
                        onToggleVolumeMute = { viewModel.onToggleVolumeMute() },
                        onFullscreenChanged = { fullscreen -> isVideoFullscreen = fullscreen },
                        onBack = {
                            isVideoFullscreen = false
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = ROUTE_MUSIC_SOURCE,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    MusicSourceSelectionScreen(
                        systemStatus = systemStatus,
                        usbMusicState = usbMusicState,
                        btState = bluetoothState,
                        externalMediaState = externalMediaState,
                        onSelectUsb = {
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onSelectBluetooth = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_USB_MUSIC,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    UsbMusicPlayerScreen(
                        systemStatus = systemStatus,
                        uiState = usbMusicState,
                        volumeState = volumeState,
                        equalizerState = equalizerState,
                        createVolumeAccessIntent = { volId ->
                            viewModel.usbMusicEngine.repository.createVolumeAccessIntent(volId)
                        },
                        onFolderTreeSelected = { uri ->
                            viewModel.usbMusicEngine.onFolderTreeSelected(uri)
                        },
                        onSingleAudioSelected = { uri ->
                            viewModel.usbMusicEngine.onSingleAudioSelected(uri)
                        },
                        onRemoveStorageRoot = { rootUri ->
                            viewModel.usbMusicEngine.onRemoveStorageRoot(rootUri)
                        },
                        onRefreshLibrary = { viewModel.usbMusicEngine.refreshUsbDevices() },
                        onEnableDemoMode = { viewModel.usbMusicEngine.enableDemoMusicLibrary() },
                        onDisableDemoMode = { viewModel.usbMusicEngine.disableDemoMusicLibrary() },
                        onSelectSection = { section ->
                            viewModel.usbMusicEngine.selectSection(section)
                        },
                        onSelectGroup = { key ->
                            viewModel.usbMusicEngine.selectGroup(key)
                        },
                        onPlayTrack = { track, queue ->
                            viewModel.usbMusicEngine.playTrack(track, queue)
                        },
                        onPlayPause = { viewModel.usbMusicEngine.togglePlayPause() },
                        onPrevious = { viewModel.usbMusicEngine.skipPrevious() },
                        onNext = { viewModel.usbMusicEngine.skipNext(userInitiated = true) },
                        onSeekTo = { pos -> viewModel.usbMusicEngine.seekTo(pos) },
                        onToggleShuffle = { viewModel.usbMusicEngine.toggleShuffle() },
                        onCycleRepeat = { viewModel.usbMusicEngine.cycleRepeatMode() },
                        onToggleFavourite = { uri ->
                            viewModel.usbMusicEngine.toggleFavourite(uri)
                        },
                        onVolumePercentChange = { viewModel.onVolumePercentChange(it) },
                        onToggleVolumeMute = { viewModel.onToggleVolumeMute() },
                        onOpenSoundStudio = {
                            navController.navigateSingleTop(ROUTE_EQUALIZER)
                        },
                        onDismissNotice = { viewModel.usbMusicEngine.dismissStatusNotice() },
                        loadTrackArtwork = { uri ->
                            viewModel.usbMusicEngine.loadTrackArtwork(uri)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_CONNECTIVITY,
                    arguments = listOf(navArgument("section") { type = NavType.StringType }),
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) { backStackEntry ->
                    val section = ConnectivitySection.fromKey(backStackEntry.arguments?.getString("section"))
                    ConnectivityCenterScreen(
                        initialSection = section,
                        systemStatus = systemStatus,
                        btState = bluetoothState,
                        mediaState = externalMediaState,
                        contactsState = contactsState,
                        recentCallsState = recentCallsState,
                        activeCallState = activeCallState,
                        hasPhonePermission = hasPhonePermission,
                        onBack = { navController.popBackStack() },
                        onSectionEntered = { viewModel.connectivity.onSectionEntered(it) },
                        onToggleBluetooth = { enable ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.toggleBluetooth(enable),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) },
                                openSystemBluetoothOnHandoff = true
                            )
                        },
                        onStartScan = {
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.startScan(),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onStopScan = { viewModel.connectivity.stopScan() },
                        onPairDevice = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.pairDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onConnectDevice = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.connectDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onDisconnectDevice = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.disconnectDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onForgetDevice = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.forgetDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onCancelReconnect = { viewModel.connectivity.cancelReconnect() },
                        onRequestBluetoothPermissions = {
                            connectivityPermissionsLauncher.launch(
                                viewModel.connectivity.requiredBluetoothPermissions().toTypedArray()
                            )
                        },
                        onOpenSystemBluetooth = { viewModel.openBluetoothSettings() },
                        onOpenVendorBluetoothApp = { pkg -> viewModel.launchVendorBluetoothApp(pkg) },
                        onMediaPlayPause = { viewModel.onExternalMediaPlayPause() },
                        onMediaPrevious = { viewModel.onExternalMediaPrevious() },
                        onMediaNext = { viewModel.onExternalMediaNext() },
                        onConfigureMediaAccess = { viewModel.openNotificationAccessSettings() },
                        onPlaceCall = { number, name ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.placeCall(number, name),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onRequestPhonePermissions = {
                            connectivityPermissionsLauncher.launch(
                                viewModel.connectivity.requiredPhonePermissions().toTypedArray()
                            )
                        },
                        onReturnToActiveCall = { viewModel.connectivity.setCallMinimized(false) },
                        onContactsSearchChange = { viewModel.connectivity.setContactsSearchQuery(it) },
                        onContactsFavoritesOnlyChange = { viewModel.connectivity.setContactsFavoritesOnly(it) },
                        onRequestContactsPermission = {
                            connectivityPermissionsLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                        },
                        onRefreshContacts = { viewModel.connectivity.refreshContacts() },
                        onCallContact = { contact ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.placeCall(contact.phoneNumber, contact.displayName),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onRecentsMissedOnlyChange = { viewModel.connectivity.setRecentsMissedOnly(it) },
                        onRequestCallLogPermission = {
                            connectivityPermissionsLauncher.launch(arrayOf(Manifest.permission.READ_CALL_LOG))
                        },
                        onRefreshRecents = { viewModel.connectivity.refreshRecentCalls() },
                        onCallRecentEntry = { entry ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.placeCall(entry.phoneNumber, entry.callerName.ifBlank { null }),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        }
                    )
                }

                composable(
                    route = ROUTE_APP_DRAWER,
                    enterTransition = {
                        fadeIn(animationSpec = tween(220)) +
                            slideInVertically(animationSpec = tween(260)) { it / 10 }
                    },
                    exitTransition = {
                        fadeOut(animationSpec = tween(180))
                    },
                    popEnterTransition = {
                        fadeIn(animationSpec = tween(200))
                    },
                    popExitTransition = {
                        fadeOut(animationSpec = tween(200)) +
                            slideOutVertically(animationSpec = tween(220)) { it / 10 }
                    }
                ) {
                    AppDrawerScreen(
                        systemStatus = systemStatus,
                        installedApps = installedApps,
                        isLoadingApps = isLoadingApps,
                        onBackToHome = {
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                        },
                        onAppClick = { app -> viewModel.launchInstalledApp(app) },
                        onAndroidSettingsClick = { viewModel.openAndroidSettings() },
                        onAutoDeckSettingsClick = {
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        }
                    )
                }

                composable(
                    route = ROUTE_LAUNCHER_SETTINGS,
                    enterTransition = { fadeIn(animationSpec = tween(200)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(200)) }
                ) {
                    LauncherSettingsScreen(
                        systemStatus = systemStatus,
                        preferences = preferences,
                        isDefaultHomeLauncher = isDefaultHome,
                        hasNotificationAccess = mediaState.hasNotificationAccess,
                        isImportingVideo = isImportingVideo,
                        installedApps = installedApps,
                        initialPickerSlot = pendingSettingsPickerSlot,
                        resolvedSlotLabel = { slot -> viewModel.resolvedLabelForSlot(slot) },
                        onBackToHome = {
                            pendingSettingsPickerSlot = null
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                        },
                        onBluetoothClick = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onDriverNameChange = { viewModel.setDriverName(it) },
                        onWelcomeAnnouncementEnabledChange = { viewModel.setWelcomeAnnouncementEnabled(it) },
                        onSafetyReminderEnabledChange = { viewModel.setSafetyReminderEnabled(it) },
                        onSafetyReminderVoiceEnabledChange = { viewModel.setSafetyReminderVoiceEnabled(it) },
                        onPreviewStartupSequenceClick = { viewModel.previewStartupSequence() },
                        onWelcomeVideoEnabledChange = { viewModel.setWelcomeVideoEnabled(it) },
                        onImportVideoSelected = { viewModel.importCustomWelcomeVideo(it) },
                        onPreviewVideoClick = { viewModel.previewWelcomeVideo() },
                        onResetDefaultVideoClick = { viewModel.resetToBundledDefaultVideo() },
                        onClearVideoClick = { viewModel.clearWelcomeVideo() },
                        onScaleModeChange = { viewModel.setVideoScaleMode(it) },
                        onMutedChange = { viewModel.setVideoMuted(it) },
                        onPlayOnWakeChange = { viewModel.setPlayOnWakeEnabled(it) },
                        onMinSleepSecondsChange = { viewModel.setMinSleepSecondsForWake(it) },
                        onUiSoundsEnabledChange = { viewModel.setUiSoundsEnabled(it) },
                        onUiSoundVolumeChange = { viewModel.setUiSoundVolumePercent(it) },
                        onUiSoundVolumePreview = { viewModel.previewUiSoundVolume() },
                        onSetDefaultHomeClick = { viewModel.openDefaultHomeSettings() },
                        onConfigureMediaAccessClick = { viewModel.openNotificationAccessSettings() },
                        onOpenInstalledAppsClick = {
                            navController.navigateSingleTop(ROUTE_APP_DRAWER)
                        },
                        onOpenAndroidSettingsClick = { viewModel.openAndroidSettings() },
                        onAssignShortcut = { slot, pkg, label ->
                            viewModel.assignShortcutPackage(slot, pkg, label)
                        },
                        voiceAvailability = voiceAvailability,
                        wakeWordState = wakeWordState,
                        onWakeWordEnabledChange = toggleWakeWordEnabled,
                        onImportVoskModelSelected = { viewModel.importVoskModelZip(it) },
                        onRemoveVoskModelClick = { viewModel.removeVoskModel() },
                        onToggleMicTestClick = {
                            if (viewModel.hasMicrophonePermission()) {
                                viewModel.toggleMicrophoneTest()
                            } else {
                                pendingStartListeningAfterPerm = false
                                pendingTestModeAfterPerm = false
                                pendingEnableWakeWordAfterPerm = false
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onToggleWakeWordTestClick = {
                            if (viewModel.hasMicrophonePermission()) {
                                viewModel.toggleWakeWordTest()
                            } else {
                                pendingStartListeningAfterPerm = false
                                pendingTestModeAfterPerm = false
                                pendingEnableWakeWordAfterPerm = false
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onVoiceResponseEnabledChange = { viewModel.setVoiceResponseEnabled(it) },
                        onVoiceResponseVolumeChange = { viewModel.setVoiceResponseVolumePercent(it) },
                        onVoiceResponseVolumePreview = { viewModel.previewVoiceResponseVolume() },
                        onVoiceCommandsEnabledChange = { viewModel.setVoiceCommandsEnabled(it) },
                        onVoiceLanguageSelected = { viewModel.setVoiceLanguageTag(it) },
                        onRequestMicPermissionClick = {
                            pendingStartListeningAfterPerm = false
                            pendingTestModeAfterPerm = false
                            pendingEnableWakeWordAfterPerm = false
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onRequestNotificationPermissionClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenAppSettingsClick = { viewModel.openAppPermissionSettings() },
                        onRefreshVoiceAvailabilityClick = { viewModel.refreshVoiceAvailability() },
                        onOpenVoiceInputSettingsClick = { viewModel.openVoiceInputSettings() },
                        onTestVoiceRecognitionClick = { activateVoiceRecognition(true) },
                        onApplyTheme = { themeId, applySuggestedIcons ->
                            viewModel.setThemeId(themeId, applySuggestedIcons)
                        },
                        onApplyCustomTheme = { viewModel.setCustomThemeColors(it) },
                        onApplyIconPack = { style, size, shape ->
                            viewModel.applyIconPackConfig(style, size, shape)
                        },
                        onSelectIconSize = { viewModel.setIconSizePreset(it) },
                        onSelectIconShape = { viewModel.setIconShapePreset(it) },
                        onRestoreOriginalIcons = { viewModel.restoreOriginalIcons() },
                        onAutoCoordinateIconsChange = { viewModel.setAutoCoordinateIcons(it) },
                        onNotificationPanelEnabledChange = { viewModel.setNotificationPanelEnabled(it) },
                        onHideSensitiveNotificationsChange = { viewModel.setHideSensitiveNotificationPreviews(it) },
                        onUpdateNotificationAppFilter = { allowAll, pkgs ->
                            viewModel.setNotificationAppFilter(allowAll, pkgs)
                        },
                        audioCapabilities = equalizerState.capabilities,
                        onEqMasterEnabledChange = { viewModel.setEqualizerMasterEnabled(it) },
                        onEqConcertModeEnabledChange = { viewModel.setEqualizerConcertModeEnabled(it) },
                        onEqBassBoostEnabledChange = { viewModel.setEqualizerBassBoostEnabled(it) },
                        onEqPresetSelected = { viewModel.selectEqualizerPreset(it) },
                        onOpenEqualizerClick = {
                            navController.navigateSingleTop(ROUTE_EQUALIZER)
                        },
                        onEqRestoreDefaultsClick = { viewModel.resetEqualizerToDefaults() }
                    )
                }
            }
        }

        // Full-screen Ambient Mode Screensaver (only active during Stage 4 Home)
        AnimatedVisibility(
            visible = isAmbientModeActive && startupState is StartupSequenceState.Home,
            enter = fadeIn(animationSpec = tween(260)),
            exit = fadeOut(animationSpec = tween(220))
        ) {
            AmbientModeOverlay(
                systemStatus = systemStatus,
                onBackToHome = { viewModel.exitAmbientMode() },
                voiceCommandsEnabled = preferences.voiceCommandsEnabled,
                onVoiceMicClick = { activateVoiceRecognition(false) }
            )
        }

        // Compact right-edge Smart Notification Panel (never interrupts startup or Ambient Mode)
        SmartNotificationPanelOverlay(
            visible = showNotificationPanel &&
                preferences.notificationPanelEnabled &&
                startupState is StartupSequenceState.Home &&
                !isAmbientModeActive,
            state = smartNotifications,
            installedApps = installedApps,
            onDismiss = { showNotificationPanel = false },
            onClearOne = { key -> viewModel.dismissNotification(key) },
            onClearAll = { viewModel.dismissAllNotifications() },
            onToggleHideSensitive = { hide -> viewModel.setHideSensitiveNotificationPreviews(hide) },
            onUpdateAppFilter = { allowAll, pkgs -> viewModel.setNotificationAppFilter(allowAll, pkgs) },
            onOpenNotificationAccessSettings = { viewModel.openNotificationAccessSettings() }
        )

        // Minimal Automotive Offline Voice Command Listening & Feedback Popup
        VoiceCommandOverlay(
            sessionState = voiceSessionState,
            onCancel = { viewModel.cancelVoiceSession() },
            onConfirmPending = { viewModel.confirmPendingVoiceCommand() },
            onRetry = { isTestMode -> activateVoiceRecognition(isTestMode) },
            onOpenVoiceSettings = { viewModel.openVoiceInputSettings() }
        )

        // Automotive Incoming / Active Call Interface (real HFP Client / Telecom calls)
        if (startupState is StartupSequenceState.Home) {
            IncomingCallOverlay(
                callState = activeCallState,
                onAnswer = {
                    viewModel.handleConnectivityResult(
                        result = viewModel.connectivity.answerIncomingCall(),
                        onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                    )
                },
                onDeclineOrEnd = {
                    viewModel.handleConnectivityResult(
                        result = viewModel.connectivity.declineOrEndCall(),
                        onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                    )
                },
                onToggleMute = { viewModel.connectivity.toggleMicrophoneMute() },
                onToggleSpeaker = { viewModel.connectivity.toggleSpeakerphone() },
                onMinimize = { viewModel.connectivity.setCallMinimized(true) },
                onExpand = { viewModel.connectivity.setCallMinimized(false) }
            )
        }

        // STAGE 1 — HYUNDAI WELCOME SCREEN (strictly separate from Stage 2 & Stage 3)
        AnimatedVisibility(
            visible = startupState is StartupSequenceState.HyundaiWelcome,
            enter = fadeIn(animationSpec = tween(240)),
            exit = fadeOut(animationSpec = tween(280))
        ) {
            val stage1 = startupState as? StartupSequenceState.HyundaiWelcome
            if (stage1 != null) {
                HyundaiWelcomeOverlay(
                    driverName = stage1.driverName,
                    sequenceId = stage1.sequenceId,
                    onContinueEarly = { viewModel.onHyundaiWelcomeContinueEarly() }
                )
            }
        }

        // STAGE 2 — EXISTING WELCOME ANIMATION (plays completely before Stage 3)
        AnimatedVisibility(
            visible = startupState is StartupSequenceState.WelcomeAnimation,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(260))
        ) {
            val stage2 = startupState as? StartupSequenceState.WelcomeAnimation
            if (stage2 != null) {
                WelcomeVideoOverlay(
                    playbackState = stage2,
                    onCompleted = { viewModel.onWelcomeVideoCompleted() },
                    onSkipped = { viewModel.onWelcomeVideoSkipped() },
                    onPlaybackError = { detail -> viewModel.onWelcomeVideoPlaybackError(detail) },
                    onTimedOut = { viewModel.onWelcomeVideoTimedOut() }
                )
            }
        }

        // STAGE 3 — DRIVER SAFETY REMINDER (shown ONLY after Stage 2 has finished)
        AnimatedVisibility(
            visible = startupState is StartupSequenceState.SafetyReminder,
            enter = fadeIn(animationSpec = tween(280)),
            exit = fadeOut(animationSpec = tween(260))
        ) {
            val stage3 = startupState as? StartupSequenceState.SafetyReminder
            if (stage3 != null) {
                SafetyReminderOverlay(
                    isVoiceReading = stage3.isSpeakingAloud,
                    onContinueToHome = { viewModel.onSafetyReminderContinueToHome() }
                )
            }
        }
    }
}

private fun NavHostController.navigateSingleTop(route: String) {
    navigate(route) {
        launchSingleTop = true
        restoreState = true
    }
}
