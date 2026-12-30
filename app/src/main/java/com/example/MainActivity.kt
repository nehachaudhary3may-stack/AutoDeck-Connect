package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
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
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.connectivity.ConnectivitySection
import com.example.data.ShortcutSlot
import com.example.launcher.HomePage2TileId
import com.example.music.MusicSourceFilter
import com.example.music.UsbMusicPlaybackService
import com.example.reminders.DocumentReminderNotifier
import com.example.startup.ScreenStateReceiver
import com.example.system.LocalUiSoundFeedback
import com.example.ui.ambient.AmbientModeOverlay
import com.example.ui.ambient.ScreensaverStudioScreen
import com.example.ui.compass.CompassScreen
import com.example.ui.connectivity.ConnectivityCenterScreen
import com.example.ui.connectivity.IncomingCallOverlay
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.drawer.AppDrawerScreen
import com.example.drivemode.DrivingModeShortcut
import com.example.ui.drivemode.DriveModeScreen
import com.example.ui.drivemode.SmartDrivingModesScreen
import com.example.ui.equalizer.EqualizerScreen
import com.example.ui.maps.AutoDeckMapsScreen
import com.example.ui.music.MusicSourceSelectionScreen
import com.example.ui.music.UsbMusicPlayerScreen
import com.example.ui.notifications.SmartNotificationPanelOverlay
import com.example.ui.onboarding.VehicleOnboardingScreen
import com.example.ui.parking.ParkingCentreScreen
import com.example.ui.reminders.VehicleExpiryAlertOverlay
import com.example.ui.settings.LauncherSettingsScreen
import com.example.ui.theme.AmbientThemeStudioScreen
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckWallpaperConfig
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.LocalAutoDeckWallpaper
import com.example.ui.journey.JourneyJournalScreen
import com.example.launcher.AutoDeckShortcutScreen
import com.example.launcher.ManagedShortcut
import com.example.launcher.ManagedShortcutKind
import com.example.ui.automation.SmartAutomationStudioScreen
import com.example.ui.dashboard.DashboardLayoutPresets
import com.example.ui.dashboard.DashboardLayoutSwitcherScreen
import com.example.ui.shortcuts.SmartShortcutManagerScreen
import com.example.ui.trip.TripComputerScreen
import com.example.ui.usb.UsbFileCentreScreen
import com.example.ui.vehiclecare.DocumentCentreScreen
import com.example.ui.vehiclecare.VehicleCareScreen
import com.example.ui.vehiclecare.VehicleInfoMaintenanceScreen
import com.example.ui.video.VideoPlayerScreen
import com.example.ui.voice.VoiceCommandOverlay
import com.example.ui.welcome.HyundaiWelcomeOverlay
import com.example.ui.welcome.SafetyReminderOverlay
import com.example.ui.welcome.WelcomeVideoOverlay
import com.example.menu.VehicleShortcutId
import com.example.ui.climate.ClimateCentreScreen
import com.example.ui.menu.VehicleAndAppsMenuScreen
import com.example.ui.projection.PhoneProjectionScreen
import com.example.ui.valet.ValetModeActivatedOverlay
import com.example.ui.valet.ValetModeScreen
import com.example.ui.voicememo.VoiceMemoScreen
import com.example.ui.weather.WeatherCentreScreen
import com.example.ui.widgets.WidgetDashboardActions
import com.example.ui.widgets.WidgetDashboardDataSnapshot
import com.example.ui.widgets.WidgetDashboardScreen
import com.example.viewmodel.InfotainmentViewModel
import com.example.viewmodel.SnackbarAction
import com.example.viewmodel.StartupSequenceState
import com.example.viewmodel.VehicleOnboardingMode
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
const val ROUTE_LIQUID_GLASS_MEDIA = "universal_media_centre"
const val ROUTE_USB_MUSIC = "usb_music"
const val ROUTE_MAPS = "autodeck_maps"
const val ROUTE_DRIVE_MODE = "drive_mode"
const val ROUTE_PARKING_CENTRE = "parking_centre"
const val ROUTE_VEHICLE_CARE = "vehicle_care"
const val ROUTE_VEHICLE_INFO_MAINTENANCE = "vehicle_info_maintenance"
const val ROUTE_DOCUMENT_CENTRE = "document_centre"
const val ROUTE_CONNECTIVITY = "connectivity/{section}"
const val ROUTE_WIDGET_DASHBOARD = "widget_dashboard"
const val ROUTE_VOICE_MEMO = "voice_memo"
const val ROUTE_CLIMATE = "climate_centre"
const val ROUTE_VALET_MODE = "valet_mode"
const val ROUTE_PHONE_PROJECTION = "phone_projection"
const val ROUTE_WEATHER_CENTRE = "weather_centre"
const val ROUTE_BUDGET_DASHBOARD = "budget_dashboard"
const val ROUTE_MILEAGE_STUDIO = "mileage_studio"
const val ROUTE_SPLIT_SCREEN = "smart_split_screen"
const val ROUTE_WIDGET_STUDIO = "widget_studio"
const val ROUTE_DRIVING_MODES = "smart_driving_modes"
const val ROUTE_JOURNEY_JOURNAL = "journey_journal"
const val ROUTE_AMBIENT_THEME_STUDIO = "ambient_theme_studio"
const val ROUTE_USB_FILE_CENTRE = "usb_file_centre"
const val ROUTE_AUTOMATION_STUDIO = "smart_automation_studio"
const val ROUTE_LAYOUT_SWITCHER = "dashboard_layout_switcher"
const val ROUTE_SHORTCUT_MANAGER = "smart_shortcut_manager"
const val ROUTE_SCREENSAVER_STUDIO = "screensaver_studio"
const val ROUTE_PARKING_MEMORY = "parking_memory"
const val ROUTE_PHOTO_GALLERY = "photo_gallery_studio"
const val ROUTE_MEDIA_LIBRARY = "media_library_manager"
const val ROUTE_STARTUP_STUDIO = "startup_experience_studio"
const val ROUTE_THEME_GALLERY = "theme_gallery"
const val ROUTE_PERFORMANCE_CENTRE = "system_performance_centre"
const val ROUTE_VOICE_CUSTOMIZER = "voice_command_customizer"
const val ROUTE_PASSENGER_MODE = "passenger_mode"
const val ROUTE_DRIVING_REMINDERS = "driving_reminders"
const val ROUTE_GLOBAL_SEARCH = "autodeck_search"
const val ROUTE_APP_USAGE_DASHBOARD = "app_usage_dashboard"
const val ROUTE_DEVICE_MANAGER = "smart_device_manager"
const val ROUTE_DASHBOARD_STUDIO = "dashboard_studio"
const val ROUTE_RECENT_ACTIVITY = "recent_activity_centre"
const val ROUTE_WALLPAPER_STUDIO = "wallpaper_studio"
const val ROUTE_FUEL_FINDER = "fuel_station_finder"
const val ROUTE_EMERGENCY_INFO = "emergency_info"
const val ROUTE_MUSIC_VISUALIZER = "music_visualizer_studio"
const val ROUTE_AMBIENT_SOUND_STUDIO = "ambient_sound_studio"
const val ROUTE_CLOCK_COLLECTION = "clock_collection"
const val ROUTE_BOOT_MANAGER = "smart_boot_manager"
const val ROUTE_KNOWLEDGE_CENTRE = "offline_knowledge_centre"
const val ROUTE_PERMISSION_CENTRE = "app_permission_centre"
const val ROUTE_BACKUP_CENTRE = "device_backup_centre"
const val ROUTE_VOICE_FEEDBACK_STUDIO = "voice_feedback_studio"
const val ROUTE_DISPLAY_CALIBRATION = "display_calibration_studio"
const val ROUTE_SYSTEM_UPDATE = "system_update_centre"
const val ROUTE_WEARABLE_MANAGER = "wearable_manager"
const val ROUTE_DRIVER_PROFILES = "driver_profile_studio"

fun connectivityRoute(section: ConnectivitySection): String = "connectivity/${section.routeKey}"

class MainActivity : ComponentActivity() {

    private val viewModel: InfotainmentViewModel by viewModels()
    private var screenStateReceiver: ScreenStateReceiver? = null
    private var homeReturnSignal = mutableStateOf(0)
    private var openUsbMusicSignal = mutableStateOf(0)
    private var openDocumentCentreSignal = mutableStateOf(0)
    private var openDrivingRemindersSignal = mutableStateOf(0)
    private var lastUserInteractionMillis = mutableStateOf(System.currentTimeMillis())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.getBooleanExtra(UsbMusicPlaybackService.EXTRA_OPEN_USB_MUSIC, false) == true) {
            openUsbMusicSignal.value += 1
        } else if (intent?.getBooleanExtra(DocumentReminderNotifier.EXTRA_OPEN_DOCUMENT_CENTRE, false) == true) {
            openDocumentCentreSignal.value += 1
        } else if (intent?.getBooleanExtra(com.example.reminders.DrivingReminderCoordinator.EXTRA_OPEN_DRIVING_REMINDERS, false) == true) {
            openDrivingRemindersSignal.value += 1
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
                iconPackConfig = rootPreferences.iconPackConfig,
                wallpaperConfig = AutoDeckWallpaperConfig(
                    filePath = rootPreferences.customWallpaperPath,
                    dimPercent = rootPreferences.wallpaperDimPercent
                ),
                ambientStudioConfig = rootPreferences.ambientThemeStudioConfig,
                displayCalibrationConfig = rootPreferences.displayCalibrationConfig,
                animateTransitions = rootPreferences.ambientThemeStudioConfig.autoDayNightConfig.smoothTransitionEnabled,
                transitionDurationMs = rootPreferences.ambientThemeStudioConfig.autoDayNightConfig.transitionDurationMs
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
                        openDocumentCentreTrigger = openDocumentCentreSignal.value,
                        openDrivingRemindersTrigger = openDrivingRemindersSignal.value,
                        lastUserInteractionMillis = lastUserInteractionMillis.value,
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

    override fun onResume() {
        super.onResume()
        viewModel.onActivityResumed()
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
        } else if (intent.getBooleanExtra(DocumentReminderNotifier.EXTRA_OPEN_DOCUMENT_CENTRE, false)) {
            openDocumentCentreSignal.value += 1
        } else if (intent.getBooleanExtra(com.example.reminders.DrivingReminderCoordinator.EXTRA_OPEN_DRIVING_REMINDERS, false)) {
            openDrivingRemindersSignal.value += 1
        } else if (intent.hasCategory(Intent.CATEGORY_HOME) || intent.action == Intent.ACTION_MAIN) {
            homeReturnSignal.value += 1
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        lastUserInteractionMillis.value = System.currentTimeMillis()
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
    openDocumentCentreTrigger: Int,
    openDrivingRemindersTrigger: Int,
    lastUserInteractionMillis: Long,
    onImmersiveOverlayChanged: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val rootContext = androidx.compose.ui.platform.LocalContext.current
    val bootManagerStore = remember(rootContext) { com.example.boot.BootManagerStore(rootContext.applicationContext) }
    androidx.compose.runtime.DisposableEffect(navController, bootManagerStore) {
        val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, _ ->
            bootManagerStore.recordLastScreen(destination.route)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    LaunchedEffect(bootManagerStore) {
        val bootCfg = bootManagerStore.load()
        val bootCount = com.example.boot.BootManagerCoordinator.readBootCount(rootContext)
        if (bootCfg.lastBootTimestampMs > 0L &&
            bootCfg.behaviorMode == com.example.boot.BootBehaviorMode.AUTO_OPEN &&
            bootCfg.autoOpenAutoDeckOnBoot &&
            !bootManagerStore.hasExecutedSessionQueueForBoot(bootCount)
        ) {
            bootManagerStore.markSessionQueueExecuted(bootCount)
            if (bootCfg.startupDelaySeconds > 0) {
                kotlinx.coroutines.delay(bootCfg.startupDelaySeconds * 1000L)
            }
            val enabledEntries = com.example.boot.sortedEnabledBootEntries(bootCfg.startupEntries)
            if (enabledEntries.isNotEmpty()) {
                enabledEntries.forEach { entry ->
                    if (entry.delaySeconds > 0) {
                        kotlinx.coroutines.delay(entry.delaySeconds * 1000L)
                    }
                    com.example.boot.BootManagerCoordinator.launchStartupEntry(
                        context = rootContext,
                        entry = entry,
                        store = bootManagerStore,
                        manualTrigger = false,
                        onOpenAutoDeckScreen = { route -> navController.navigateSingleTop(route) }
                    )
                }
            } else if (bootCfg.resumeLastScreen && bootCfg.lastScreenRoute.isNotBlank() && bootCfg.lastScreenRoute != ROUTE_DASHBOARD) {
                navController.navigateSingleTop(bootCfg.lastScreenRoute)
            }
        }
    }
    val rootLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val globalMotionGuard = remember(rootContext) { com.example.video.DrivingMotionGuard(rootContext) }
    val nightModeMonitor = remember(rootContext) { com.example.ui.theme.VehicleNightModeMonitor(rootContext) }
    val vehicleNightFlagState by nightModeMonitor.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.DisposableEffect(globalMotionGuard, nightModeMonitor, rootLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    globalMotionGuard.startMonitoring()
                    nightModeMonitor.start()
                }
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    globalMotionGuard.stopMonitoring()
                    nightModeMonitor.stop()
                }
                else -> Unit
            }
        }
        rootLifecycleOwner.lifecycle.addObserver(observer)
        globalMotionGuard.startMonitoring()
        nightModeMonitor.start()
        onDispose {
            rootLifecycleOwner.lifecycle.removeObserver(observer)
            globalMotionGuard.stopMonitoring()
            nightModeMonitor.stop()
        }
    }
    val globalDrivingSafety by globalMotionGuard.state.collectAsStateWithLifecycle()

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val currentThemeIdState by androidx.compose.runtime.rememberUpdatedState(preferences.themeId)
    val autoDayNightConfig = preferences.ambientThemeStudioConfig.autoDayNightConfig
    var lastAutoTarget by remember { androidx.compose.runtime.mutableStateOf<com.example.ui.theme.AutoDayNightTarget?>(null) }
    LaunchedEffect(
        autoDayNightConfig,
        vehicleNightFlagState.isHeadlightOrNightOn,
        vehicleNightFlagState.ambientLux,
        vehicleNightFlagState.hasLightSensor,
        vehicleNightFlagState.systemBrightnessPercent,
        preferences.ambientThemeStudioConfig.dayThemeId,
        preferences.ambientThemeStudioConfig.nightThemeId
    ) {
        if (autoDayNightConfig.mode == com.example.ui.theme.AutoDayNightMode.OFF) {
            lastAutoTarget = null
            return@LaunchedEffect
        }
        while (true) {
            val resolution = com.example.ui.theme.AutoDayNightEngine.resolveTarget(
                config = autoDayNightConfig,
                nowEpochMs = System.currentTimeMillis(),
                zoneId = java.time.ZoneId.systemDefault(),
                headlightOn = vehicleNightFlagState.isHeadlightOrNightOn,
                ambientLux = vehicleNightFlagState.ambientLux,
                hasLightSensor = vehicleNightFlagState.hasLightSensor,
                systemBrightnessPercent = vehicleNightFlagState.systemBrightnessPercent,
                previousTarget = lastAutoTarget
            )
            if (resolution.target == com.example.ui.theme.AutoDayNightTarget.DAY ||
                resolution.target == com.example.ui.theme.AutoDayNightTarget.NIGHT
            ) {
                lastAutoTarget = resolution.target
            }
            val desiredTheme = com.example.ui.theme.AutoDayNightEngine.resolveThemeForTarget(
                target = resolution.target,
                preferredDayTheme = preferences.ambientThemeStudioConfig.dayThemeId,
                preferredNightTheme = preferences.ambientThemeStudioConfig.nightThemeId
            )
            if (desiredTheme != null && desiredTheme != currentThemeIdState) {
                viewModel.setThemeId(desiredTheme, preferences.autoCoordinateIcons)
            }
            kotlinx.coroutines.delay(60_000L)
        }
    }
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
    val mapsState by viewModel.mapsState.collectAsStateWithLifecycle()
    val brightnessState by viewModel.brightnessState.collectAsStateWithLifecycle()
    val vehicleOnboardingMode by viewModel.vehicleOnboardingMode.collectAsStateWithLifecycle()
    val smartReminderSnapshot by viewModel.smartReminderSnapshot.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current
    val activity = context as? Activity
    val palette = LocalAutoDeckTheme.current

    var showNotificationPanel by remember { mutableStateOf(false) }
    var pendingVideoUriToOpen by remember { mutableStateOf<android.net.Uri?>(null) }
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
    var showDockCustomizer by remember { mutableStateOf(false) }
    var showDockAppPicker by remember { mutableStateOf(false) }
    var dockViewportWidthDp by remember { mutableStateOf(1024) }

    LaunchedEffect(installedApps, preferences.smartAppDockConfig.hasInitializedDefaults) {
        if (!preferences.smartAppDockConfig.hasInitializedDefaults && installedApps.isNotEmpty()) {
            viewModel.ensureSmartAppDockInitialized(installedApps)
        }
    }

    LaunchedEffect(currentRoute, startupState) {
        if (startupState is StartupSequenceState.Home) {
            viewModel.recordRecentScreenVisit(currentRoute)
        }
    }

    LaunchedEffect(
        usbMusicState.playback.currentTrack?.uriString,
        usbMusicState.playback.isPlaying
    ) {
        val track = usbMusicState.playback.currentTrack
        if (track != null && usbMusicState.playback.isPlaying && !track.isDemoTrack) {
            viewModel.recordRecentMediaTrack(
                title = track.title.ifBlank { track.displayName },
                artist = track.artist,
                album = track.album,
                sourceLabel = "USB Music",
                packageName = "",
                isUsbMedia = true
            )
        }
    }

    LaunchedEffect(
        mediaState.hasNotificationAccess,
        mediaState.isActiveSession,
        mediaState.isPlaying,
        mediaState.trackTitle,
        mediaState.artistName,
        mediaState.albumName,
        mediaState.activePackageName
    ) {
        if (
            mediaState.hasNotificationAccess &&
            mediaState.isActiveSession &&
            mediaState.isPlaying &&
            mediaState.trackTitle.isNotBlank()
        ) {
            viewModel.recordRecentMediaTrack(
                title = mediaState.trackTitle,
                artist = mediaState.artistName,
                album = mediaState.albumName,
                sourceLabel = mediaState.activeAppLabel.ifBlank { "Media Session" },
                packageName = mediaState.activePackageName,
                isUsbMedia = false
            )
        }
    }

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

    LaunchedEffect(openDocumentCentreTrigger) {
        if (openDocumentCentreTrigger > 0) {
            pendingSettingsPickerSlot = null
            showNotificationPanel = false
            viewModel.exitAmbientMode()
            navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE)
        }
    }

    LaunchedEffect(openDrivingRemindersTrigger) {
        if (openDrivingRemindersTrigger > 0) {
            pendingSettingsPickerSlot = null
            showNotificationPanel = false
            viewModel.exitAmbientMode()
            navController.navigateSingleTop(ROUTE_DRIVING_REMINDERS)
        }
    }

    LaunchedEffect(isAmbientModeActive, startupState) {
        if (isAmbientModeActive || startupState !is StartupSequenceState.Home) {
            showNotificationPanel = false
        }
    }

    // Zero-polling inactivity timer driven by Activity.onUserInteraction()
    val screensaverTimeoutSec = preferences.screensaverStudioConfig.inactivityTimeout.seconds
    LaunchedEffect(
        lastUserInteractionMillis,
        screensaverTimeoutSec,
        isAmbientModeActive,
        startupState,
        isVideoFullscreen,
        preferences.valetModeConfig.isEnabled,
        currentRoute
    ) {
        if (screensaverTimeoutSec > 0 &&
            startupState is StartupSequenceState.Home &&
            !isAmbientModeActive &&
            !isVideoFullscreen &&
            !preferences.valetModeConfig.isEnabled &&
            currentRoute == ROUTE_DASHBOARD
        ) {
            val timeoutMs = screensaverTimeoutSec * 1000L
            val elapsedMs = (System.currentTimeMillis() - lastUserInteractionMillis).coerceAtLeast(0L)
            val remainingMs = (timeoutMs - elapsedMs).coerceAtLeast(0L)
            if (remainingMs > 0L) {
                kotlinx.coroutines.delay(remainingMs)
            }
            viewModel.enterAmbientMode()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.startAutomationEngine()
    }

    LaunchedEffect(viewModel) {
        viewModel.automationNavigationEvents.collect { target ->
            showNotificationPanel = false
            viewModel.exitAmbientMode()
            val route = when (target) {
                com.example.automation.AutomationScreenTarget.DASHBOARD -> ROUTE_DASHBOARD
                com.example.automation.AutomationScreenTarget.WIDGET_DASHBOARD -> ROUTE_WIDGET_DASHBOARD
                com.example.automation.AutomationScreenTarget.MAPS -> ROUTE_MAPS
                com.example.automation.AutomationScreenTarget.USB_MUSIC -> ROUTE_USB_MUSIC
                com.example.automation.AutomationScreenTarget.USB_FILE_CENTRE -> ROUTE_USB_FILE_CENTRE
                com.example.automation.AutomationScreenTarget.CONNECTIVITY -> connectivityRoute(ConnectivitySection.BLUETOOTH)
                com.example.automation.AutomationScreenTarget.DRIVE_MODE -> ROUTE_DRIVE_MODE
                com.example.automation.AutomationScreenTarget.TRIP_COMPUTER -> ROUTE_TRIP_COMPUTER
                com.example.automation.AutomationScreenTarget.JOURNEY_JOURNAL -> ROUTE_JOURNEY_JOURNAL
                com.example.automation.AutomationScreenTarget.AMBIENT_STUDIO -> ROUTE_AMBIENT_THEME_STUDIO
            }
            if (route == ROUTE_DASHBOARD) {
                navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
            } else {
                navController.navigateSingleTop(route)
            }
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
                VoiceNavigationEvent.OpenMaps -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_MAPS)
                }
                VoiceNavigationEvent.OpenMusicSource -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                }
                VoiceNavigationEvent.OpenBluetooth -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                }
                VoiceNavigationEvent.OpenVideoPlayer -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                }
                VoiceNavigationEvent.OpenDriveMode -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_DRIVE_MODE)
                }
                VoiceNavigationEvent.OpenVehicleCare -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_VEHICLE_CARE)
                }
                VoiceNavigationEvent.OpenConnectivity -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                }
                VoiceNavigationEvent.OpenParkingCentre -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_PARKING_CENTRE)
                }
                VoiceNavigationEvent.OpenWidgetDashboard -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_WIDGET_DASHBOARD)
                }
                VoiceNavigationEvent.OpenKnowledgeCentre -> {
                    pendingSettingsPickerSlot = null
                    navController.navigateSingleTop(ROUTE_KNOWLEDGE_CENTRE)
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
            val resolveShortcutRoute: (AutoDeckShortcutScreen?) -> String? = { screen ->
                when (screen) {
                    AutoDeckShortcutScreen.MAPS -> ROUTE_MAPS
                    AutoDeckShortcutScreen.USB_MUSIC -> ROUTE_USB_MUSIC
                    AutoDeckShortcutScreen.VIDEO_PLAYER -> ROUTE_VIDEO_PLAYER
                    AutoDeckShortcutScreen.TRIP_COMPUTER -> ROUTE_TRIP_COMPUTER
                    AutoDeckShortcutScreen.JOURNEY_JOURNAL -> ROUTE_JOURNEY_JOURNAL
                    AutoDeckShortcutScreen.COMPASS -> ROUTE_COMPASS
                    AutoDeckShortcutScreen.EQUALIZER -> ROUTE_EQUALIZER
                    AutoDeckShortcutScreen.VEHICLE_CARE -> ROUTE_VEHICLE_CARE
                    AutoDeckShortcutScreen.DOCUMENT_CENTRE -> ROUTE_DOCUMENT_CENTRE
                    AutoDeckShortcutScreen.MILEAGE_STUDIO -> ROUTE_MILEAGE_STUDIO
                    AutoDeckShortcutScreen.BUDGET_DASHBOARD -> ROUTE_BUDGET_DASHBOARD
                    AutoDeckShortcutScreen.WEATHER_CENTRE -> ROUTE_WEATHER_CENTRE
                    AutoDeckShortcutScreen.PARKING_CENTRE -> ROUTE_PARKING_CENTRE
                    AutoDeckShortcutScreen.PARKING_MEMORY -> ROUTE_PARKING_MEMORY
                    AutoDeckShortcutScreen.PHOTO_GALLERY -> ROUTE_PHOTO_GALLERY
                    AutoDeckShortcutScreen.MEDIA_LIBRARY -> ROUTE_MEDIA_LIBRARY
                    AutoDeckShortcutScreen.STARTUP_STUDIO -> ROUTE_STARTUP_STUDIO
                    AutoDeckShortcutScreen.THEME_GALLERY -> ROUTE_THEME_GALLERY
                    AutoDeckShortcutScreen.PERFORMANCE_CENTRE -> ROUTE_PERFORMANCE_CENTRE
                    AutoDeckShortcutScreen.VOICE_CUSTOMIZER -> ROUTE_VOICE_CUSTOMIZER
                    AutoDeckShortcutScreen.PASSENGER_MODE -> ROUTE_PASSENGER_MODE
                    AutoDeckShortcutScreen.DRIVING_REMINDERS -> ROUTE_DRIVING_REMINDERS
                    AutoDeckShortcutScreen.GLOBAL_SEARCH -> ROUTE_GLOBAL_SEARCH
                    AutoDeckShortcutScreen.APP_USAGE_DASHBOARD -> ROUTE_APP_USAGE_DASHBOARD
                    AutoDeckShortcutScreen.DEVICE_MANAGER -> ROUTE_DEVICE_MANAGER
                    AutoDeckShortcutScreen.SPLIT_SCREEN -> ROUTE_SPLIT_SCREEN
                    AutoDeckShortcutScreen.WIDGET_STUDIO -> ROUTE_WIDGET_STUDIO
                    AutoDeckShortcutScreen.DRIVING_MODES -> ROUTE_DRIVING_MODES
                    AutoDeckShortcutScreen.AMBIENT_STUDIO -> ROUTE_AMBIENT_THEME_STUDIO
                    AutoDeckShortcutScreen.USB_FILE_CENTRE -> ROUTE_USB_FILE_CENTRE
                    AutoDeckShortcutScreen.AUTOMATION_STUDIO -> ROUTE_AUTOMATION_STUDIO
                    AutoDeckShortcutScreen.LAYOUT_SWITCHER -> ROUTE_LAYOUT_SWITCHER
                    AutoDeckShortcutScreen.DASHBOARD_STUDIO -> ROUTE_DASHBOARD_STUDIO
                    AutoDeckShortcutScreen.RECENT_ACTIVITY -> ROUTE_RECENT_ACTIVITY
                    AutoDeckShortcutScreen.WALLPAPER_STUDIO -> ROUTE_WALLPAPER_STUDIO
                    AutoDeckShortcutScreen.FUEL_FINDER -> ROUTE_FUEL_FINDER
                    AutoDeckShortcutScreen.EMERGENCY_INFO -> ROUTE_EMERGENCY_INFO
                    AutoDeckShortcutScreen.LAUNCHER_SETTINGS -> ROUTE_LAUNCHER_SETTINGS
                    null -> null
                }
            }
            val launchManagedShortcut: (ManagedShortcut) -> Unit = { shortcut ->
                if (shortcut.kind == ManagedShortcutKind.INSTALLED_APP) {
                    viewModel.launchManagedAppShortcut(shortcut)
                } else {
                    val targetRoute = resolveShortcutRoute(AutoDeckShortcutScreen.fromKey(shortcut.targetId))
                    if (targetRoute != null) {
                        navController.navigateSingleTop(targetRoute)
                    }
                }
            }
            val shouldShowSmartAppDock =
                preferences.smartAppDockConfig.isVisible &&
                    startupState is StartupSequenceState.Home &&
                    !isAmbientModeActive &&
                    !isVideoFullscreen &&
                    !preferences.valetModeConfig.isEnabled &&
                    vehicleOnboardingMode == VehicleOnboardingMode.NONE &&
                    currentRoute != ROUTE_PASSENGER_MODE &&
                    currentRoute != ROUTE_LIQUID_GLASS_MEDIA

            val resolvedWallpaperConfig = remember(
                preferences.wallpaperStudioConfig,
                palette.isLightTheme,
                preferences.customWallpaperPath,
                preferences.wallpaperDimPercent,
                currentRoute
            ) {
                val activeSlot = com.example.wallpaper.WallpaperStudioEngine.resolveActiveSlot(
                    config = preferences.wallpaperStudioConfig,
                    isLightTheme = palette.isLightTheme,
                    legacyCustomPath = preferences.customWallpaperPath,
                    legacyDimPercent = preferences.wallpaperDimPercent
                )
                AutoDeckWallpaperConfig(
                    filePath = preferences.customWallpaperPath,
                    dimPercent = preferences.wallpaperDimPercent,
                    slotConfig = activeSlot,
                    applyToCurrentScreen = com.example.wallpaper.WallpaperStudioEngine.isScopeEnabledForRoute(
                        config = preferences.wallpaperStudioConfig,
                        route = currentRoute
                    )
                )
            }

            val motionRepository = remember(context) {
                com.example.ui.motion.AutoDeckMotionRepository(context.applicationContext)
            }
            val motionConfig by motionRepository.config.collectAsStateWithLifecycle()
            val parallaxOffset by com.example.ui.motion.rememberAutoDeckParallaxOffset(
                enabled = motionConfig.effectiveParallax
            )

            CompositionLocalProvider(
                LocalAutoDeckWallpaper provides resolvedWallpaperConfig,
                com.example.ui.motion.LocalAutoDeckMotion provides motionConfig,
                com.example.ui.motion.LocalParallaxOffset provides parallaxOffset,
                com.example.ui.components.LocalAutoDeckSosTrigger provides {
                    showNotificationPanel = false
                    viewModel.exitAmbientMode()
                    navController.navigateSingleTop(ROUTE_EMERGENCY_INFO)
                }
            ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val measuredWidthDp = maxWidth.value.toInt()
                LaunchedEffect(measuredWidthDp) {
                    if (measuredWidthDp > 0) dockViewportWidthDp = measuredWidthDp
                }
                val effectiveDockPosition = remember(
                    preferences.smartAppDockConfig.position,
                    measuredWidthDp
                ) {
                    com.example.dock.SmartAppDockEngine.resolveEffectivePosition(
                        requested = preferences.smartAppDockConfig.position,
                        maxWidthDp = measuredWidthDp
                    )
                }

                com.example.ui.dock.SmartAppDockScaffoldLayout(
                    showDock = shouldShowSmartAppDock,
                    effectivePosition = effectiveDockPosition,
                    dockContent = {
                        com.example.ui.dock.SmartAppDockBar(
                            config = preferences.smartAppDockConfig,
                            effectivePosition = effectiveDockPosition,
                            installedApps = installedApps,
                            onLaunchDockApp = { dockItem ->
                                viewModel.launchSmartDockApp(dockItem)
                            },
                            onAddAppClick = { showDockAppPicker = true },
                            onCustomizeClick = { showDockCustomizer = true }
                        )
                    }
                ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_DASHBOARD,
                enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) },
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
                            if (tileId == HomePage2TileId.VIDEO_PLAYER ||
                                tileId == HomePage2TileId.GOOGLE_MAPS
                            ) {
                                null
                            } else {
                                viewModel.resolvePage2InstalledApp(tileId)
                            }
                        }
                    }

                    val isUsbPrimaryActive = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.isNativeUsbSourceActive(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val effectiveHomeMediaState = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.resolveEffectiveMediaState(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val homeWidgetWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val homeWidgetCalendar by viewModel.widgetCalendar.collectAsStateWithLifecycle()
                    val homeCalendarPermLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) {
                        viewModel.refreshWidgetCalendar()
                    }
                    val homeWeatherLocLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) {
                        viewModel.refreshWidgetWeather()
                    }
                    LaunchedEffect(Unit) {
                        viewModel.refreshWidgetDashboardData()
                    }
                    val homeUsbCount = usbMusicState.detectedVolumes
                        .count { it.isRemovableUsb && it.isMounted }
                        .coerceAtLeast(usbMusicState.storageRoots.count { it.isAvailable })
                    val primaryClockMusicState by viewModel.primaryClockMusicState.collectAsStateWithLifecycle()
                    val isAnyPlaying = effectiveHomeMediaState.isPlaying
                    val hasAnyTrack = effectiveHomeMediaState.isActiveSession ||
                        effectiveHomeMediaState.trackTitle.isNotBlank()
                    LaunchedEffect(isAnyPlaying, hasAnyTrack, preferences.widgetClockMusicPolicy) {
                        viewModel.advancePrimaryClockMusicSlot()
                        while (viewModel.primaryClockMusicState.value.stoppedAtMs > 0L) {
                            kotlinx.coroutines.delay(1000L)
                            viewModel.advancePrimaryClockMusicSlot()
                        }
                    }

                    DashboardScreen(
                        systemStatus = systemStatus,
                        mediaState = effectiveHomeMediaState,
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
                            navController.navigateSingleTop(ROUTE_LIQUID_GLASS_MEDIA)
                        },
                        onMediaPlayPause = {
                            val hasUsbOrDemo = usbMusicState.playback.currentTrack != null ||
                                usbMusicState.allTracks.isNotEmpty()
                            if (isUsbPrimaryActive) {
                                viewModel.usbMusicEngine.togglePlayPause()
                            } else if (!hasUsbOrDemo && !mediaState.isActiveSession) {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                            } else {
                                viewModel.onMediaPlayPause()
                            }
                        },
                        onMediaPrevious = {
                            if (isUsbPrimaryActive) {
                                viewModel.usbMusicEngine.skipPrevious()
                            } else {
                                viewModel.onMediaPrevious()
                            }
                        },
                        onMediaNext = {
                            if (isUsbPrimaryActive) {
                                viewModel.usbMusicEngine.skipNext(userInitiated = true)
                            } else {
                                viewModel.onMediaNext()
                            }
                        },
                        onMediaSeekTo = { posMs ->
                            if (isUsbPrimaryActive) {
                                viewModel.usbMusicEngine.seekTo(posMs)
                            } else {
                                viewModel.onMediaSeekTo(posMs)
                            }
                        },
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
                                HomePage2TileId.GOOGLE_MAPS -> {
                                    showNotificationPanel = false
                                    navController.navigateSingleTop(ROUTE_MAPS)
                                }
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
                            viewModel.usbMusicEngine.selectSourceFilter(MusicSourceFilter.ALL)
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onMiniPlayerPlayPause = { viewModel.usbMusicEngine.togglePlayPause() },
                        onMiniPlayerNext = { viewModel.usbMusicEngine.skipNext(userInitiated = true) },
                        onDriveModeClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DRIVE_MODE)
                        },
                        homeReturnTrigger = homeReturnTrigger,
                        vehicleProfile = preferences.vehicleProfile,
                        onOpenVehicleCare = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_VEHICLE_CARE)
                        },
                        onOpenVehicleMaintenance = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE)
                        },
                        onOpenDocumentCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE)
                        },
                        onEditVehicleProfile = {
                            showNotificationPanel = false
                            viewModel.openVehicleProfileEditor()
                        },
                        onOpenBudgetDashboard = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_BUDGET_DASHBOARD)
                        },
                        onOpenMileageStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_MILEAGE_STUDIO)
                        },
                        onOpenExpiryReminderSettings = {
                            showNotificationPanel = false
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        },
                        onRenewOrUpdateDocument = { submission ->
                            viewModel.renewOrUpdateVehicleDocument(submission)
                        },
                        onAddCustomDocument = { submission ->
                            viewModel.addTrackedCustomDocument(submission)
                        },
                        onImportDocumentAttachment = { uri ->
                            viewModel.importDocumentAttachment(uri)
                        },
                        onSetDocumentReminderDays = { docId, days ->
                            viewModel.setDocumentExpiryReminderDays(docId, days)
                        },
                        onWidgetsClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_WIDGET_DASHBOARD)
                        },
                        onOpenSplitScreen = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_SPLIT_SCREEN)
                        },
                        onOpenWidgetStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_WIDGET_STUDIO)
                        },
                        onOpenDrivingModes = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DRIVING_MODES)
                        },
                        onOpenJourneyJournal = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_JOURNEY_JOURNAL)
                        },
                        onOpenAmbientStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_AMBIENT_THEME_STUDIO)
                        },
                        onOpenUsbFileCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_USB_FILE_CENTRE)
                        },
                        onOpenAutomationStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_AUTOMATION_STUDIO)
                        },
                        onOpenLayoutSwitcher = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_LAYOUT_SWITCHER)
                        },
                        onOpenShortcutManager = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_SHORTCUT_MANAGER)
                        },
                        onOpenScreensaverStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_SCREENSAVER_STUDIO)
                        },
                        onOpenParkingMemory = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_PARKING_MEMORY)
                        },
                        onOpenPhotoGallery = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_PHOTO_GALLERY)
                        },
                        onOpenMediaLibrary = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY)
                        },
                        onOpenStartupStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_STARTUP_STUDIO)
                        },
                        onOpenThemeGallery = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_THEME_GALLERY)
                        },
                        onOpenPerformanceCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_PERFORMANCE_CENTRE)
                        },
                        onOpenPermissionCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_PERMISSION_CENTRE)
                        },
                        onOpenBackupCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_BACKUP_CENTRE)
                        },
                        onOpenDisplayCalibration = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DISPLAY_CALIBRATION)
                        },
                        onOpenUpdateCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_SYSTEM_UPDATE)
                        },
                        onOpenVoiceCustomizer = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_VOICE_CUSTOMIZER)
                        },
                        onOpenPassengerMode = {
                            showNotificationPanel = false
                            viewModel.enterPassengerMode()
                            navController.navigateSingleTop(ROUTE_PASSENGER_MODE)
                        },
                        onOpenDrivingReminders = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DRIVING_REMINDERS)
                        },
                        onOpenSearch = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_GLOBAL_SEARCH)
                        },
                        onOpenAppUsageDashboard = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_APP_USAGE_DASHBOARD)
                        },
                        onOpenDeviceManager = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DEVICE_MANAGER)
                        },
                        onOpenWearableManager = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_WEARABLE_MANAGER)
                        },
                        onOpenDriverProfiles = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DRIVER_PROFILES)
                        },
                        onOpenDashboardStudio = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_DASHBOARD_STUDIO)
                        },
                        onOpenWeatherCentre = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_WEATHER_CENTRE)
                        },
                        onEmergencySosClick = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_EMERGENCY_INFO)
                        },
                        dashboardStudioConfig = preferences.dashboardStudioConfig,
                        mileageRecords = preferences.mileageRecords,
                        smartShortcutConfig = preferences.smartShortcutManagerConfig,
                        installedApps = installedApps,
                        onLaunchManagedShortcut = launchManagedShortcut,
                        activeDrivingModeLabel = preferences.smartDrivingModesConfig.activeMode.title,
                        primaryWidgetMode = primaryClockMusicState.displayMode,
                        clockMusicPolicy = preferences.widgetClockMusicPolicy,
                        analogClockStyleConfig = preferences.analogClockStyleConfig,
                        musicPlayerCustomization = preferences.musicPlayerCustomization,
                        homePage1Layout = preferences.homePage1Layout,
                        onManualPrimaryWidgetToggle = { mode -> viewModel.selectManualPrimaryWidgetMode(mode) },
                        onUpdateClockMusicPolicy = { policy -> viewModel.updateWidgetClockMusicPolicy(policy) },
                        onUpdateAnalogClockStyleConfig = { cfg -> viewModel.updateAnalogClockStyleConfig(cfg) },
                        onUpdateClockGalleryConfig = { cfg -> viewModel.updateClockGalleryConfig(cfg) },
                        onUpdateMusicPlayerCustomization = { cfg -> viewModel.updateMusicPlayerCustomization(cfg) },
                        onUpdateHomePage1Layout = { cfg -> viewModel.updateHomePage1Layout(cfg) },
                        onResetHomePage1Layout = { viewModel.resetHomePage1Layout() },
                        currentThemeId = preferences.themeId,
                        brightnessState = brightnessState,
                        onBrightnessChange = { percent -> viewModel.setScreenBrightnessPercent(percent, activity) },
                        onRequestWriteSettings = { com.example.system.SystemQuickControlHelper.openWriteSettingsPermission(context) },
                        onToggleWifiQuickControl = { viewModel.toggleWifiQuickControl() },
                        onOpenHotspotSettings = { viewModel.openHotspotSettings() },
                        onToggleDayNightTheme = {
                            val next = com.example.ui.theme.AutoDeckThemeEngine.toggleDayNightTheme(
                                currentThemeId = preferences.themeId,
                                preferredNightTheme = preferences.ambientThemeStudioConfig.nightThemeId,
                                preferredDayTheme = preferences.ambientThemeStudioConfig.dayThemeId
                            )
                            if (preferences.ambientThemeStudioConfig.autoDayNightConfig.mode != com.example.ui.theme.AutoDayNightMode.OFF) {
                                viewModel.updateAutoDayNightConfig(
                                    preferences.ambientThemeStudioConfig.autoDayNightConfig.copy(
                                        mode = com.example.ui.theme.AutoDayNightMode.OFF
                                    )
                                )
                            }
                            viewModel.setThemeId(next)
                        },
                        onSelectObsidianTheme = {
                            if (preferences.ambientThemeStudioConfig.autoDayNightConfig.mode != com.example.ui.theme.AutoDayNightMode.OFF) {
                                viewModel.updateAutoDayNightConfig(
                                    preferences.ambientThemeStudioConfig.autoDayNightConfig.copy(
                                        mode = com.example.ui.theme.AutoDayNightMode.OFF
                                    )
                                )
                            }
                            viewModel.setThemeId(com.example.ui.theme.AutoDeckThemeId.OBSIDIAN_COBALT)
                        },
                        onSelectTheme = { themeId ->
                            if (preferences.ambientThemeStudioConfig.autoDayNightConfig.mode != com.example.ui.theme.AutoDayNightMode.OFF) {
                                viewModel.updateAutoDayNightConfig(
                                    preferences.ambientThemeStudioConfig.autoDayNightConfig.copy(
                                        mode = com.example.ui.theme.AutoDayNightMode.OFF
                                    )
                                )
                            }
                            viewModel.setThemeId(themeId)
                        },
                        activeDrivingModeId = preferences.smartDrivingModesConfig.activeMode,
                        onSelectDrivingMode = { modeId ->
                            val brightnessOk = viewModel.applyDrivingMode(
                                modeId = modeId,
                                activity = activity,
                                sourceLabel = "Control Centre"
                            )
                            val msg = if (brightnessOk) {
                                "Driving mode: ${modeId.title}"
                            } else {
                                "Driving mode: ${modeId.title} (window brightness only)"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        screensaverStatusLabel = preferences.screensaverClockStyle.displayName,
                        onOpenDisplaySettings = {
                            if (!com.example.system.SystemQuickControlHelper.openDisplaySettings(context)) {
                                Toast.makeText(context, "Unable to open Display Settings", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenSoundSettings = {
                            if (!com.example.system.SystemQuickControlHelper.openSoundSettings(context)) {
                                Toast.makeText(context, "Unable to open Sound Settings", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenSystemBluetoothSettings = {
                            viewModel.openBluetoothSettings()
                        },
                        onOpenMapsShortcut = {
                            showNotificationPanel = false
                            navController.navigateSingleTop(ROUTE_MAPS)
                        },
                        onOpenAutoDeckSettings = {
                            showNotificationPanel = false
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        },
                        onOpenAndroidSettings = { viewModel.openAndroidSettings() },
                        widgetDashboardPlacements = preferences.widgetDashboardLayout,
                        widgetDashboardThemeMode = preferences.widgetThemeMode,
                        widgetDashboardData = WidgetDashboardDataSnapshot(
                            systemStatus = systemStatus,
                            volumeState = volumeState,
                            mediaState = effectiveHomeMediaState,
                            usbStorageCount = homeUsbCount,
                            vehicleProfile = preferences.vehicleProfile,
                            mapsState = mapsState,
                            wakeWordState = wakeWordState,
                            weather = homeWidgetWeather,
                            calendar = homeWidgetCalendar,
                            notificationsState = smartNotifications,
                            smartStackConfig = preferences.smartStackConfig,
                            clockGalleryConfig = preferences.clockGalleryConfig,
                            mileageRecords = preferences.mileageRecords
                        ),
                        widgetDashboardActions = WidgetDashboardActions(
                            onOpenVehicleCare = {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_VEHICLE_CARE)
                            },
                            onOpenDocumentCentre = {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE)
                            },
                            onOpenInfoMaintenance = {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE)
                            },
                            onOpenMusic = {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                            },
                            onPlayPauseMusic = {
                                if (isUsbPrimaryActive) viewModel.usbMusicEngine.togglePlayPause()
                                else viewModel.onMediaPlayPause()
                            },
                            onNextTrack = {
                                if (isUsbPrimaryActive) viewModel.usbMusicEngine.skipNext(userInitiated = true)
                                else viewModel.onMediaNext()
                            },
                            onOpenConnectivity = {
                                showNotificationPanel = false
                                navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                            },
                            onToggleWifi = { viewModel.toggleWifiQuickControl() },
                            onOpenHotspot = { viewModel.openHotspotSettings() },
                            onToggleMute = { viewModel.onToggleVolumeMute() },
                            onOpenMaps = {
                                showNotificationPanel = false
                                navController.navigateSingleTop(ROUTE_MAPS)
                            },
                            onTriggerVoice = { activateVoiceRecognition(false) },
                            onRefreshWeather = { viewModel.refreshWidgetWeather() },
                            onRequestCalendarPermission = {
                                homeCalendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                            },
                            onRequestLocationPermission = {
                                homeWeatherLocLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onOpenNotifications = {
                                viewModel.refreshSmartNotifications()
                                showNotificationPanel = true
                            }
                        ),
                        onAddDashboardWidget = { type, span -> viewModel.addDashboardWidget(type, span) },
                        onRemoveDashboardWidget = { id -> viewModel.removeDashboardWidget(id) },
                        onMoveDashboardWidget = { id, delta -> viewModel.moveDashboardWidget(id, delta) },
                        onCycleDashboardWidgetSize = { id -> viewModel.cycleDashboardWidgetSize(id) },
                        onSelectWidgetThemeMode = { mode -> viewModel.setWidgetThemeMode(mode) },
                        onResetWidgetLayout = { viewModel.resetWidgetLayout() },
                        onReplaceDashboardWidget = { id, newType -> viewModel.replaceDashboardWidget(id, newType) },
                        onSaveWidgetLayout = { layout -> viewModel.saveWidgetDashboardLayout(layout) },
                        onSaveSmartStackConfig = { cfg -> viewModel.saveSmartStackConfig(cfg) }
                    )
                }

                composable(
                    route = ROUTE_VEHICLE_CARE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    VehicleCareScreen(
                        systemStatus = systemStatus,
                        vehicleProfile = preferences.vehicleProfile,
                        onBack = { navController.popBackStack() },
                        onBluetoothClick = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onLauncherSettingsClick = {
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        },
                        onEditFullProfileClick = { viewModel.openVehicleProfileEditor() },
                        onUpdateDocumentExpiry = { doc, date ->
                            viewModel.updateVehicleDocumentExpiry(doc, date)
                        },
                        onAddCustomDocument = { name, expiry ->
                            viewModel.addCustomVehicleDocument(name, expiry)
                        },
                        onDeleteCustomDocument = { id ->
                            viewModel.deleteCustomVehicleDocument(id)
                        },
                        onUpdateColour = { colour ->
                            viewModel.updateVehicleColour(colour)
                        },
                        onUpdateOdometer = { km ->
                            viewModel.updateVehicleOdometer(km)
                        },
                        onAddMaintenance = { title, date, odo, nextKm, notes ->
                            viewModel.addMaintenanceRecord(title, date, odo, nextKm, notes)
                        },
                        onDeleteMaintenance = { id ->
                            viewModel.deleteMaintenanceRecord(id)
                        },
                        onAddReminder = { title, dueDate, category ->
                            viewModel.addVehicleReminder(title, dueDate, category)
                        },
                        onToggleReminder = { id ->
                            viewModel.toggleVehicleReminder(id)
                        },
                        onDeleteReminder = { id ->
                            viewModel.deleteVehicleReminder(id)
                        },
                        onOpenDocumentCentreClick = {
                            navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE)
                        },
                        onOpenInfoMaintenanceClick = {
                            navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE)
                        },
                        onOpenBudgetClick = {
                            navController.navigateSingleTop(ROUTE_BUDGET_DASHBOARD)
                        },
                        onOpenMileageClick = {
                            navController.navigateSingleTop(ROUTE_MILEAGE_STUDIO)
                        }
                    )
                }

                composable(
                    route = ROUTE_VEHICLE_INFO_MAINTENANCE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    VehicleInfoMaintenanceScreen(
                        systemStatus = systemStatus,
                        vehicleProfile = preferences.vehicleProfile,
                        onBack = { navController.popBackStack() },
                        onBluetoothClick = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onLauncherSettingsClick = {
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        },
                        onEditFullProfileClick = { viewModel.openVehicleProfileEditor() },
                        onUpdateOdometer = { km -> viewModel.updateVehicleOdometer(km) },
                        onUpdateServiceDates = { lastDate, nextDate ->
                            viewModel.updateVehicleServiceDates(lastDate, nextDate)
                        },
                        onUpdateMaintenanceNotes = { notes ->
                            viewModel.updateVehicleMaintenanceNotes(notes)
                        },
                        onAddDetailedMaintenance = { title, date, odo, nextKm, notes, type, center, cost ->
                            viewModel.addDetailedMaintenanceRecord(
                                title = title,
                                serviceDate = date,
                                odometerKm = odo,
                                nextDueKm = nextKm,
                                notes = notes,
                                entryType = type,
                                serviceCenter = center,
                                costAmount = cost
                            )
                        },
                        onDeleteMaintenance = { id -> viewModel.deleteMaintenanceRecord(id) },
                        onAddReminder = { title, dueDate, category ->
                            viewModel.addVehicleReminder(title, dueDate, category)
                        },
                        onToggleReminder = { id -> viewModel.toggleVehicleReminder(id) },
                        onSaveMaintenanceRecord = { rec -> viewModel.saveMaintenanceRecord(rec) },
                        onImportInvoiceAttachment = { uri -> viewModel.importDocumentAttachment(uri) }
                    )
                }

                composable(
                    route = ROUTE_BUDGET_DASHBOARD,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.vehiclecare.BudgetDashboardScreen(
                        vehicleProfile = preferences.vehicleProfile,
                        manualExpenses = preferences.budgetExpenses,
                        onSaveExpense = { rec -> viewModel.saveBudgetExpense(rec) },
                        onDeleteExpense = { id -> viewModel.deleteBudgetExpense(id) },
                        onOpenServiceHistory = { navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_MILEAGE_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val journalEntries by viewModel.journeyEntries.collectAsStateWithLifecycle()
                    com.example.ui.vehiclecare.MileageStudioScreen(
                        vehicleProfile = preferences.vehicleProfile,
                        mileageRecords = preferences.mileageRecords,
                        onSaveRecord = { rec -> viewModel.saveMileageRecord(rec) },
                        onDeleteRecord = { id -> viewModel.deleteMileageRecord(id) },
                        onBack = { navController.popBackStack() },
                        journeyEntries = journalEntries,
                        onOpenVehicleCare = { navController.navigateSingleTop(ROUTE_VEHICLE_CARE) },
                        onOpenBudget = { navController.navigateSingleTop(ROUTE_BUDGET_DASHBOARD) },
                        onOpenTripComputer = { navController.navigateSingleTop(ROUTE_TRIP_COMPUTER) },
                        onOpenJourneyJournal = { navController.navigateSingleTop(ROUTE_JOURNEY_JOURNAL) }
                    )
                }

                composable(
                    route = ROUTE_DOCUMENT_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    DocumentCentreScreen(
                        systemStatus = systemStatus,
                        vehicleProfile = preferences.vehicleProfile,
                        onBack = { navController.popBackStack() },
                        onBluetoothClick = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onLauncherSettingsClick = {
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        },
                        onRenewOrUpdateDocument = { submission ->
                            viewModel.renewOrUpdateVehicleDocument(submission)
                        },
                        onAddCustomDocument = { submission ->
                            viewModel.addTrackedCustomDocument(submission)
                        },
                        onDeleteCustomDocument = { id ->
                            viewModel.deleteCustomVehicleDocument(id)
                        },
                        onImportAttachment = { uri ->
                            viewModel.importDocumentAttachment(uri)
                        },
                        reminderSnapshot = smartReminderSnapshot,
                        hasNotificationPermission = wakeWordState.hasNotificationPermission,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onCheckRemindersNow = {
                            viewModel.checkSmartRemindersNow()
                        },
                        onSetDocumentReminderDays = { docId, days ->
                            viewModel.setDocumentExpiryReminderDays(docId, days)
                        },
                        mileageRecords = preferences.mileageRecords,
                        budgetExpenses = preferences.budgetExpenses,
                        onReplaceAttachment = { doc, imported ->
                            viewModel.applyReplacedDocumentAttachment(doc, imported)
                        },
                        onRemoveAttachment = { doc ->
                            viewModel.removeDocumentAttachment(doc)
                        },
                        onOpenVehicleCareMaintenance = {
                            navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE)
                        }
                    )
                }

                composable(
                    route = ROUTE_EQUALIZER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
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
                        onFaderChange = { viewModel.setEqualizerFader(it) },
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
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    CompassScreen(
                        systemStatus = systemStatus,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_TRIP_COMPUTER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    TripComputerScreen(
                        systemStatus = systemStatus,
                        onBack = { navController.popBackStack() },
                        onOpenLocationSettings = { viewModel.openLocationSettings() },
                        onOpenDriveMode = { navController.navigateSingleTop(ROUTE_DRIVE_MODE) },
                        onOpenJourneyJournal = { navController.navigateSingleTop(ROUTE_JOURNEY_JOURNAL) },
                        onSaveTripToJournal = { entry ->
                            viewModel.saveJourney(entry)
                            Toast.makeText(context, "Saved to Journey Journal", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                composable(
                    route = ROUTE_JOURNEY_JOURNAL,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val journalEntries by viewModel.journeyEntries.collectAsStateWithLifecycle()
                    val journalTripController = remember(context) {
                        com.example.trip.TripComputerController(context)
                    }
                    val journalLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    val journalPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (granted) {
                            journalTripController.start()
                        } else {
                            journalTripController.refreshStatus()
                        }
                    }

                    DisposableEffect(journalLifecycleOwner, journalTripController) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> journalTripController.start()
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> journalTripController.stop()
                                else -> Unit
                            }
                        }
                        journalLifecycleOwner.lifecycle.addObserver(observer)
                        if (journalLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            journalTripController.start()
                        }
                        onDispose {
                            journalLifecycleOwner.lifecycle.removeObserver(observer)
                            journalTripController.stop()
                        }
                    }

                    LaunchedEffect(journalTripController) {
                        while (true) {
                            kotlinx.coroutines.delay(1000L)
                            journalTripController.tickElapsed()
                        }
                    }

                    val journalTelemetry by journalTripController.state.collectAsStateWithLifecycle()

                    JourneyJournalScreen(
                        journeys = journalEntries,
                        telemetry = journalTelemetry,
                        onToggleRecording = { journalTripController.toggleTracking() },
                        onResetRecording = { journalTripController.resetTrip() },
                        onRequestLocationPermission = {
                            journalPermLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                        },
                        onOpenLocationSettings = { viewModel.openLocationSettings() },
                        onSaveJourney = { entry, resetAfterSave ->
                            viewModel.saveJourney(entry)
                            if (resetAfterSave) {
                                journalTripController.resetTrip()
                            }
                            Toast.makeText(context, "Journey saved locally", Toast.LENGTH_SHORT).show()
                        },
                        onDeleteJourney = { id ->
                            viewModel.deleteJourney(id)
                        },
                        onClearAllJourneys = {
                            viewModel.clearJourneyHistory()
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_AMBIENT_THEME_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    AmbientThemeStudioScreen(
                        currentThemeId = preferences.themeId,
                        customThemeColors = preferences.customThemeColors,
                        studioConfig = preferences.ambientThemeStudioConfig,
                        formattedTime = systemStatus.formattedTime,
                        onApplyConfig = { config, targetTheme ->
                            viewModel.applyAmbientThemeStudioConfig(config, targetTheme)
                            Toast.makeText(context, "Ambient theme applied", Toast.LENGTH_SHORT).show()
                        },
                        onSaveCustomPreset = { preset ->
                            viewModel.saveCustomAmbientPreset(preset)
                            Toast.makeText(context, "Saved \"${preset.name}\"", Toast.LENGTH_SHORT).show()
                        },
                        onDeleteCustomPreset = { presetId ->
                            viewModel.deleteCustomAmbientPreset(presetId)
                        },
                        onApplyPreset = { preset ->
                            viewModel.applyAmbientPreset(preset)
                            Toast.makeText(context, "Applied \"${preset.name}\"", Toast.LENGTH_SHORT).show()
                        },
                        onRestoreDefaults = {
                            viewModel.restoreDefaultAmbientStudio()
                            Toast.makeText(context, "Ambient defaults restored", Toast.LENGTH_SHORT).show()
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_USB_FILE_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    UsbFileCentreScreen(
                        onOpenMusicFile = { uri ->
                            viewModel.usbMusicEngine.onSingleAudioSelected(uri)
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onOpenVideoFile = { uri ->
                            pendingVideoUriToOpen = uri
                            navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                        },
                        onOpenDocumentCentre = {
                            navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE)
                        },
                        onOpenMediaCenter = {
                            navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_AUTOMATION_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val automationState by viewModel.automationState.collectAsStateWithLifecycle()
                    SmartAutomationStudioScreen(
                        uiState = automationState,
                        onSaveRule = { rule -> viewModel.smartAutomationCoordinator.saveRule(rule) },
                        onToggleRuleEnabled = { id, enabled -> viewModel.smartAutomationCoordinator.setRuleEnabled(id, enabled) },
                        onDeleteRule = { id -> viewModel.smartAutomationCoordinator.deleteRule(id) },
                        onTestRunRule = { rule -> viewModel.smartAutomationCoordinator.testRunRule(rule) },
                        onClearHistory = { viewModel.smartAutomationCoordinator.clearHistory() },
                        onDismissBanner = { viewModel.smartAutomationCoordinator.dismissBanner() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_LAYOUT_SWITCHER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    DashboardLayoutSwitcherScreen(
                        currentLayout = preferences.homePage1Layout,
                        onApplyLayout = { nextLayout ->
                            viewModel.updateHomePage1Layout(nextLayout)
                            val label = DashboardLayoutPresets.matchingPresetId(nextLayout).label
                            Toast.makeText(
                                context,
                                "Dashboard layout applied: $label",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onRestoreDefault = {
                            viewModel.resetHomePage1Layout()
                            Toast.makeText(
                                context,
                                "Restored Classic dashboard layout",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onOpenWidgetStudio = {
                            navController.navigateSingleTop(ROUTE_WIDGET_STUDIO)
                        },
                        onOpenDashboardStudio = {
                            navController.navigateSingleTop(ROUTE_DASHBOARD_STUDIO)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_DASHBOARD_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val studioWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val studioEffectiveMedia = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.resolveEffectiveMediaState(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val studioSnapshot = remember(
                        systemStatus,
                        volumeState,
                        studioEffectiveMedia,
                        preferences.vehicleProfile,
                        studioWeather,
                        preferences.mileageRecords,
                        preferences.themeId
                    ) {
                        com.example.ui.dashboardstudio.DashboardStudioLiveSnapshot(
                            systemStatus = systemStatus,
                            volumeState = volumeState,
                            mediaState = studioEffectiveMedia,
                            vehicleProfile = preferences.vehicleProfile,
                            weatherSnapshot = studioWeather,
                            mileageRecords = preferences.mileageRecords,
                            isDarkTheme = !com.example.ui.theme.AutoDeckThemeEngine.resolvePalette(preferences.themeId).isLightTheme
                        )
                    }
                    com.example.ui.dashboardstudio.DashboardStudioScreen(
                        savedConfig = preferences.dashboardStudioConfig,
                        liveSnapshot = studioSnapshot,
                        onSaveConfig = { next ->
                            viewModel.saveDashboardStudioConfig(next)
                            val label = com.example.ui.dashboardstudio.DashboardStudioOperations
                                .matchingPresetId(next.widgets).label
                            Toast.makeText(
                                context,
                                "Dashboard Studio saved: $label",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onRestoreDefault = {
                            viewModel.resetDashboardStudioConfig(keepEnabled = true)
                            Toast.makeText(
                                context,
                                "Restored Classic Dashboard Studio layout",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onOpenLayoutSwitcher = {
                            navController.navigateSingleTop(ROUTE_LAYOUT_SWITCHER)
                        },
                        onOpenWidgetStudio = {
                            navController.navigateSingleTop(ROUTE_WIDGET_STUDIO)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_SHORTCUT_MANAGER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    SmartShortcutManagerScreen(
                        config = preferences.smartShortcutManagerConfig,
                        installedApps = installedApps,
                        onUpdateConfig = { viewModel.updateSmartShortcutManagerConfig(it) },
                        onLaunchShortcut = launchManagedShortcut,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_SCREENSAVER_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val studioWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val vp = preferences.vehicleProfile
                    val vLabel = if (vp.isConfigured) {
                        listOfNotNull(
                            vp.manufacturingYear.takeIf { it.isNotBlank() },
                            vp.manufacturer.takeIf { it.isNotBlank() },
                            vp.model.takeIf { it.isNotBlank() }
                        ).joinToString(" ")
                    } else ""
                    ScreensaverStudioScreen(
                        savedConfig = preferences.screensaverStudioConfig,
                        systemStatus = systemStatus,
                        vehicleLabel = vLabel,
                        clockGalleryConfig = preferences.clockGalleryConfig,
                        weatherSnapshot = studioWeather,
                        onSaveConfig = { viewModel.saveScreensaverStudioConfig(it) },
                        onImportPhoto = { uri, onImported ->
                            viewModel.importScreensaverPhoto(uri, onImported)
                        },
                        onClearPhoto = { viewModel.clearScreensaverPhoto() },
                        onOpenAndroidDisplaySettings = {
                            if (!com.example.system.SystemQuickControlHelper.openDisplaySettings(context)) {
                                Toast.makeText(context, "Unable to open Display Settings", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenClockCollection = { navController.navigateSingleTop(ROUTE_CLOCK_COLLECTION) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_CLOCK_COLLECTION,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val studioWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val vp = preferences.vehicleProfile
                    val vLabel = if (vp.isConfigured) {
                        listOfNotNull(
                            vp.manufacturingYear.takeIf { it.isNotBlank() },
                            vp.manufacturer.takeIf { it.isNotBlank() },
                            vp.model.takeIf { it.isNotBlank() }
                        ).joinToString(" ")
                    } else ""
                    com.example.ui.ambient.ClockCollectionScreen(
                        savedConfig = preferences.screensaverStudioConfig,
                        systemStatus = systemStatus,
                        vehicleLabel = vLabel,
                        clockGalleryConfig = preferences.clockGalleryConfig,
                        weatherSnapshot = studioWeather,
                        onSaveConfig = { viewModel.saveScreensaverStudioConfig(it) },
                        onImportPhoto = { uri, onImported ->
                            viewModel.importScreensaverPhoto(uri, onImported)
                        },
                        onClearPhoto = { viewModel.clearScreensaverPhoto() },
                        onOpenScreensaverStudio = { navController.navigateSingleTop(ROUTE_SCREENSAVER_STUDIO) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_DRIVE_MODE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    DriveModeScreen(
                        systemStatus = systemStatus,
                        mediaState = mediaState,
                        brightnessState = brightnessState,
                        cameraController = viewModel.vehicleCameraController,
                        onBack = { navController.popBackStack() },
                        onOpenMaps = { navController.navigateSingleTop(ROUTE_MAPS) },
                        onOpenMusicSources = { navController.navigateSingleTop(ROUTE_MUSIC_SOURCE) },
                        onOpenBluetoothDialer = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.PHONE))
                        },
                        onMediaPlayPause = { viewModel.onMediaPlayPause() },
                        onMediaPrevious = { viewModel.onMediaPrevious() },
                        onMediaNext = { viewModel.onMediaNext() },
                        onBrightnessPercentChange = { viewModel.setScreenBrightnessPercent(it, activity) },
                        onOpenParkingCentre = { navController.navigateSingleTop(ROUTE_PARKING_CENTRE) },
                        onOpenDrivingModes = { navController.navigateSingleTop(ROUTE_DRIVING_MODES) }
                    )
                }

                composable(
                    route = ROUTE_DRIVING_MODES,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val modesTripController = remember(context) {
                        com.example.trip.TripComputerController(context)
                    }
                    val modesLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    DisposableEffect(modesLifecycleOwner, modesTripController) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> modesTripController.start()
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> modesTripController.stop()
                                else -> Unit
                            }
                        }
                        modesLifecycleOwner.lifecycle.addObserver(observer)
                        if (modesLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            modesTripController.start()
                        }
                        onDispose {
                            modesLifecycleOwner.lifecycle.removeObserver(observer)
                            modesTripController.stop()
                        }
                    }
                    val modesTripTelemetry by modesTripController.state.collectAsStateWithLifecycle()

                    val isVehicleMoving = globalDrivingSafety.isVehicleMoving
                    SmartDrivingModesScreen(
                        config = preferences.smartDrivingModesConfig,
                        brightnessState = brightnessState,
                        tripTelemetry = modesTripTelemetry,
                        driverProfilesState = preferences.driverProfilesState,
                        isVehicleMoving = isVehicleMoving,
                        onActivateMode = { modeId, sourceLabel ->
                            viewModel.applyDrivingMode(
                                modeId = modeId,
                                activity = activity,
                                sourceLabel = sourceLabel,
                                isVehicleMoving = isVehicleMoving
                            )
                        },
                        onSaveProfile = { profile ->
                            viewModel.saveDrivingModeProfile(profile)
                        },
                        onResetProfile = { modeId ->
                            viewModel.resetDrivingModeProfile(modeId)
                        },
                        onUpdateAutomation = { auto ->
                            viewModel.updateSmartDrivingModesConfig(
                                preferences.smartDrivingModesConfig.copy(automation = auto)
                            )
                        },
                        onShortcutClick = { shortcut ->
                            if (com.example.drivemode.SmartDrivingModesEngine.isShortcutRestrictedWhileMoving(shortcut, isVehicleMoving)) {
                                viewModel.showDrivingSafetyNotice(
                                    "${shortcut.label} is restricted while the vehicle is moving. Use quick audio controls or park first."
                                )
                            } else {
                                when (shortcut) {
                                    DrivingModeShortcut.MAPS -> navController.navigateSingleTop(ROUTE_MAPS)
                                    DrivingModeShortcut.MUSIC -> navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                                    DrivingModeShortcut.PHONE -> navController.navigateSingleTop(connectivityRoute(ConnectivitySection.PHONE))
                                    DrivingModeShortcut.PARKING -> navController.navigateSingleTop(ROUTE_PARKING_CENTRE)
                                    DrivingModeShortcut.TRIP_COMPUTER -> navController.navigateSingleTop(ROUTE_TRIP_COMPUTER)
                                    DrivingModeShortcut.JOURNEY_JOURNAL -> navController.navigateSingleTop(ROUTE_JOURNEY_JOURNAL)
                                    DrivingModeShortcut.FUEL_FINDER -> navController.navigateSingleTop(ROUTE_FUEL_FINDER)
                                    DrivingModeShortcut.VEHICLE_CARE -> navController.navigateSingleTop(ROUTE_VEHICLE_CARE)
                                    DrivingModeShortcut.MEDIA_LIBRARY -> navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY)
                                    DrivingModeShortcut.AMBIENT_SOUND -> navController.navigateSingleTop(ROUTE_AMBIENT_SOUND_STUDIO)
                                    DrivingModeShortcut.PASSENGER_DASHBOARD -> navController.navigateSingleTop(ROUTE_PASSENGER_MODE)
                                    DrivingModeShortcut.SPLIT_SCREEN -> navController.navigateSingleTop(ROUTE_SPLIT_SCREEN)
                                    DrivingModeShortcut.WIDGET_STUDIO -> navController.navigateSingleTop(ROUTE_WIDGET_STUDIO)
                                    DrivingModeShortcut.WEATHER -> navController.navigateSingleTop(ROUTE_WEATHER_CENTRE)
                                    DrivingModeShortcut.CONNECTIVITY -> navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                                }
                            }
                        },
                        onRequestWriteSettings = {
                            com.example.system.SystemQuickControlHelper.openWriteSettingsPermission(context)
                        },
                        onOpenDriveModeCockpit = {
                            navController.navigateSingleTop(ROUTE_DRIVE_MODE)
                        },
                        onOpenDriverProfiles = {
                            navController.navigateSingleTop(ROUTE_DRIVER_PROFILES)
                        },
                        onOpenPassengerDashboard = {
                            if (isVehicleMoving) {
                                viewModel.showDrivingSafetyNotice(
                                    "Passenger Dashboard video and distracting media remain locked while moving."
                                )
                            } else {
                                navController.navigateSingleTop(ROUTE_PASSENGER_MODE)
                            }
                        },
                        onApplyDriverProfileLink = { driverProfileId ->
                            viewModel.switchDriverProfile(driverProfileId)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_PARKING_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    ParkingCentreScreen(
                        systemStatus = systemStatus,
                        volumeState = volumeState,
                        cameraController = viewModel.vehicleCameraController,
                        onBack = { navController.popBackStack() },
                        onToggleMute = { viewModel.onToggleVolumeMute() },
                        onOpenDriveMode = { navController.navigateSingleTop(ROUTE_DRIVE_MODE) },
                        onOpenVehicleCare = { navController.navigateSingleTop(ROUTE_VEHICLE_CARE) },
                        onOpenParkingMemory = { navController.navigateSingleTop(ROUTE_PARKING_MEMORY) }
                    )
                }

                composable(
                    route = ROUTE_PHOTO_GALLERY,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.gallery.PhotoGalleryStudioScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_MEDIA_LIBRARY,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.medialibrary.MediaLibraryManagerScreen(
                        onPlayTracks = { track, queue ->
                            viewModel.usbMusicEngine.playTrack(
                                track = track,
                                queue = queue,
                                autoPlay = true
                            )
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onPlayVideo = { video ->
                            pendingVideoUriToOpen = android.net.Uri.parse(video.uriString)
                            navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                        },
                        onOpenMusicPlayer = {
                            viewModel.usbMusicEngine.selectSourceFilter(MusicSourceFilter.ALL)
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onOpenVideoPlayer = {
                            navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_STARTUP_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.welcome.StartupExperienceStudioScreen(
                        preferences = preferences,
                        onBack = { navController.popBackStack() },
                        onSaveConfig = { config, driverName, welcomeVoice, safetyEnabled, safetyVoice, videoSource ->
                            viewModel.saveStartupExperienceConfig(
                                config = config,
                                driverName = driverName,
                                welcomeAnnouncementEnabled = welcomeVoice,
                                safetyReminderEnabled = safetyEnabled,
                                safetyReminderVoiceEnabled = safetyVoice,
                                videoSource = videoSource
                            )
                        },
                        onPreviewFullStartup = { config, driverName, welcomeVoice, safetyEnabled, safetyVoice, videoSource ->
                            viewModel.previewStartupExperience(
                                config = config,
                                driverName = driverName,
                                welcomeVoiceEnabled = welcomeVoice,
                                safetyReminderEnabled = safetyEnabled,
                                safetyReminderVoiceEnabled = safetyVoice,
                                videoSource = videoSource
                            )
                        },
                        onPreviewVideoOnly = { viewModel.previewWelcomeVideo() },
                        onImportBackgroundPhoto = { uri, onImported ->
                            viewModel.importStartupBackgroundPhoto(uri, onImported)
                        },
                        onClearBackgroundPhoto = { viewModel.clearStartupBackgroundPhoto() },
                        onOpenBootManager = { navController.navigateSingleTop(ROUTE_BOOT_MANAGER) },
                        currentThemeIsDay = com.example.ui.theme.AutoDeckThemeEngine
                            .resolvePalette(preferences.themeId)
                            .isLightTheme
                    )
                }

                composable(
                    route = ROUTE_BOOT_MANAGER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val appChoices = remember(installedApps) {
                        installedApps.map {
                            com.example.ui.boot.BootInstalledAppChoice(
                                packageName = it.packageName,
                                label = it.label
                            )
                        }
                    }
                    com.example.ui.boot.SmartBootManagerRoute(
                        installedApps = appChoices,
                        onOpenAutoDeckScreen = { route -> navController.navigateSingleTop(route) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_KNOWLEDGE_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.knowledge.OfflineKnowledgeCentreRoute(
                        onOpenAutoDeckScreen = { route -> navController.navigateSingleTop(route) },
                        onOpenCretaVoice = { navController.navigateSingleTop(ROUTE_VOICE_CUSTOMIZER) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_PERMISSION_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.permissions.AppPermissionCentreRoute(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_BACKUP_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.backup.DeviceBackupCentreRoute(
                        onOpenDriverProfiles = { navController.navigateSingleTop(ROUTE_DRIVER_PROFILES) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_THEME_GALLERY,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.theme.ThemeGalleryScreen(
                        preferences = preferences,
                        onApplyTheme = { themeId, applySuggestedIcons ->
                            if (preferences.ambientThemeStudioConfig.autoDayNightConfig.mode != com.example.ui.theme.AutoDayNightMode.OFF) {
                                viewModel.updateAutoDayNightConfig(
                                    preferences.ambientThemeStudioConfig.autoDayNightConfig.copy(
                                        mode = com.example.ui.theme.AutoDayNightMode.OFF
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    "Manual theme applied (Auto Night Mode paused)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            viewModel.setThemeId(themeId, applySuggestedIcons)
                        },
                        onApplyCustomTheme = { colors ->
                            viewModel.setCustomThemeColors(colors)
                        },
                        onToggleAutoCoordinateIcons = { enabled ->
                            viewModel.setAutoCoordinateIcons(enabled)
                        },
                        onSetPreferredDayNightTheme = { themeId, isDay ->
                            viewModel.setPreferredDayNightTheme(themeId, isDay)
                        },
                        onToggleDayNightNow = {
                            val next = com.example.ui.theme.AutoDeckThemeEngine.toggleDayNightTheme(
                                currentThemeId = preferences.themeId,
                                preferredNightTheme = preferences.ambientThemeStudioConfig.nightThemeId,
                                preferredDayTheme = preferences.ambientThemeStudioConfig.dayThemeId
                            )
                            if (preferences.ambientThemeStudioConfig.autoDayNightConfig.mode != com.example.ui.theme.AutoDayNightMode.OFF) {
                                viewModel.updateAutoDayNightConfig(
                                    preferences.ambientThemeStudioConfig.autoDayNightConfig.copy(
                                        mode = com.example.ui.theme.AutoDayNightMode.OFF
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    "Switched manually (Auto Night Mode paused)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            viewModel.setThemeId(next, preferences.autoCoordinateIcons)
                        },
                        onOpenAmbientStudio = {
                            navController.navigateSingleTop(ROUTE_AMBIENT_THEME_STUDIO)
                        },
                        headlightFlagState = vehicleNightFlagState,
                        onUpdateAutoDayNightConfig = { cfg ->
                            viewModel.updateAutoDayNightConfig(cfg)
                        },
                        onRefreshAutoDayNightLocation = {
                            val coords = nightModeMonitor.readLastKnownCoordinates()
                            if (coords != null) {
                                val currentCfg = preferences.ambientThemeStudioConfig.autoDayNightConfig
                                viewModel.updateAutoDayNightConfig(
                                    currentCfg.copy(
                                        lastKnownLatitude = coords.first.first,
                                        lastKnownLongitude = coords.first.second,
                                        lastKnownLocationLabel = coords.second
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    "Updated solar location: ${coords.second}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.auto_day_night_location_missing),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_PERFORMANCE_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.performance.SystemPerformanceCentreScreen(
                        onBack = { navController.popBackStack() },
                        onShowMessage = { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                composable(
                    route = ROUTE_VOICE_CUSTOMIZER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val customVoiceAvailability by viewModel.voiceAvailability.collectAsStateWithLifecycle()
                    val customWakeWordState by viewModel.wakeWordUiState.collectAsStateWithLifecycle()
                    com.example.ui.voice.VoiceCommandCustomizerScreen(
                        config = preferences.voiceCommandCustomizerConfig,
                        wakeWordEnabled = preferences.wakeWordEnabled,
                        voiceLanguageTag = preferences.voiceLanguageTag,
                        wakeWordState = customWakeWordState,
                        voiceAvailability = customVoiceAvailability,
                        onBack = { navController.popBackStack() },
                        onToggleCommandEnabled = { id, enabled ->
                            viewModel.setVoiceCommandEnabled(id, enabled)
                        },
                        onAddCustomPhrase = { id, phrase ->
                            viewModel.addCustomVoicePhrase(id, phrase)
                        },
                        onRemoveCustomPhrase = { id, phrase ->
                            viewModel.removeCustomVoicePhrase(id, phrase)
                        },
                        onResetCommand = { id ->
                            viewModel.resetVoiceCommand(id)
                        },
                        onResetAllCommands = {
                            viewModel.resetAllVoiceCommands()
                        },
                        onStartLiveMicTest = {
                            viewModel.startVoiceListening(isTestMode = true)
                        },
                        onOpenVoiceFeedbackStudio = {
                            navController.navigateSingleTop(ROUTE_VOICE_FEEDBACK_STUDIO)
                        }
                    )
                }

                composable(
                    route = ROUTE_VOICE_FEEDBACK_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val ttsSnapshot by viewModel.ttsEngineSnapshot.collectAsStateWithLifecycle()
                    com.example.ui.voice.VoiceFeedbackStudioRoute(
                        config = preferences.voiceFeedbackStudioConfig,
                        ttsSnapshot = ttsSnapshot,
                        speechEnabled = preferences.voiceResponseEnabled,
                        welcomeAnnouncementEnabled = preferences.welcomeAnnouncementEnabled,
                        volumePercent = preferences.voiceResponseVolumePercent,
                        driverName = preferences.driverName,
                        hideSensitiveNotifications = preferences.hideSensitiveNotificationPreviews,
                        onConfigChange = { viewModel.setVoiceFeedbackStudioConfig(it) },
                        onSpeechEnabledChange = { viewModel.setVoiceResponseEnabled(it) },
                        onWelcomeEnabledChange = { viewModel.setWelcomeAnnouncementEnabled(it) },
                        onVolumePercentChange = { viewModel.setVoiceResponseVolumePercent(it) },
                        onPreviewText = { viewModel.previewVoiceFeedback(it) },
                        onStopPreview = { viewModel.stopVoiceFeedbackPreview() },
                        onRefreshVoices = { viewModel.refreshTtsVoices() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_DISPLAY_CALIBRATION,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val activePal = com.example.ui.theme.LocalAutoDeckTheme.current
                    com.example.ui.display.DisplayCalibrationStudioRoute(
                        config = preferences.displayCalibrationConfig,
                        isCurrentThemeLight = activePal.isLightTheme,
                        onConfigChange = { viewModel.setDisplayCalibrationConfig(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_SYSTEM_UPDATE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.updates.SystemUpdateCentreRoute(
                        onOpenBackupCentre = { navController.navigateSingleTop(ROUTE_BACKUP_CENTRE) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_WEARABLE_MANAGER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.wearables.WearableManagerRoute(
                        connectivity = viewModel.connectivity,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_DRIVER_PROFILES,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.profiles.DriverProfileStudioScreen(
                        storeState = preferences.driverProfilesState,
                        onCreateProfile = { name, icon, accent, copyCurrent ->
                            viewModel.createDriverProfile(name, icon, accent, copyCurrent)
                        },
                        onUpdateProfileMeta = { id, name, icon, accent ->
                            viewModel.updateDriverProfileMeta(id, name, icon, accent)
                        },
                        onUpdateProfileSnapshot = { id, snap ->
                            viewModel.updateDriverProfileSnapshot(id, snap)
                        },
                        onSaveCurrentSetupToProfile = { id ->
                            viewModel.saveCurrentSettingsToDriverProfile(id)
                        },
                        onSwitchProfile = { id ->
                            viewModel.switchDriverProfile(id)
                        },
                        onDeleteProfile = { id ->
                            viewModel.deleteDriverProfile(id)
                        },
                        onToggleAutoSaveOnSwitch = { enabled ->
                            viewModel.setDriverProfileAutoSaveOnSwitch(enabled)
                        },
                        onOpenBackupCentre = { navController.navigateSingleTop(ROUTE_BACKUP_CENTRE) },
                        onOpenDashboardStudio = { navController.navigateSingleTop(ROUTE_DASHBOARD_STUDIO) },
                        onOpenWallpaperStudio = { navController.navigateSingleTop(ROUTE_WALLPAPER_STUDIO) },
                        onOpenSoundStudio = { navController.navigateSingleTop(ROUTE_EQUALIZER) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_PASSENGER_MODE,
                    enterTransition = { fadeIn(animationSpec = tween(220)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = { fadeOut(animationSpec = tween(220)) }
                ) {
                    val passengerLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    val motionGuard = remember(context) { com.example.video.DrivingMotionGuard(context) }
                    DisposableEffect(motionGuard, passengerLifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_START -> motionGuard.startMonitoring()
                                androidx.lifecycle.Lifecycle.Event.ON_STOP -> motionGuard.stopMonitoring()
                                else -> Unit
                            }
                        }
                        passengerLifecycleOwner.lifecycle.addObserver(observer)
                        if (passengerLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                            motionGuard.startMonitoring()
                        }
                        onDispose {
                            passengerLifecycleOwner.lifecycle.removeObserver(observer)
                            motionGuard.stopMonitoring()
                        }
                    }
                    val passengerSafety by motionGuard.state.collectAsStateWithLifecycle()
                    val usbPlayback = usbMusicState.playback
                    val isUsbActive = usbPlayback.isPlaying || (!mediaState.isPlaying && usbPlayback.currentTrack != null)
                    val passengerMedia = remember(usbPlayback, mediaState, volumeState, isUsbActive) {
                        if (isUsbActive && usbPlayback.currentTrack != null) {
                            val track = usbPlayback.currentTrack
                            val frac = if (usbPlayback.durationMs > 0L) {
                                usbPlayback.positionMs.toFloat() / usbPlayback.durationMs.toFloat()
                            } else 0f
                            com.example.ui.passenger.PassengerMediaDisplayState(
                                title = track.title,
                                subtitle = track.artist,
                                sourceLabel = "USB Music",
                                isPlaying = usbPlayback.isPlaying,
                                hasActiveTrack = true,
                                progressFraction = frac,
                                volumePercent = volumeState.volumePercent,
                                isMuted = volumeState.isMuted
                            )
                        } else {
                            val frac = if (mediaState.durationMs > 0L) {
                                mediaState.positionMs.toFloat() / mediaState.durationMs.toFloat()
                            } else 0f
                            com.example.ui.passenger.PassengerMediaDisplayState(
                                title = mediaState.trackTitle,
                                subtitle = mediaState.artistName,
                                sourceLabel = mediaState.activeAppLabel,
                                isPlaying = mediaState.isPlaying,
                                hasActiveTrack = mediaState.isActiveSession,
                                progressFraction = frac,
                                volumePercent = volumeState.volumePercent,
                                isMuted = volumeState.isMuted
                            )
                        }
                    }
                    com.example.ui.passenger.PassengerModeScreen(
                        config = preferences.passengerModeConfig,
                        drivingSafety = passengerSafety,
                        media = passengerMedia,
                        essentialAlertHeadline = smartReminderSnapshot.activeHeadlineMessages.firstOrNull(),
                        installedApps = installedApps,
                        onExitPassengerMode = {
                            viewModel.exitPassengerMode()
                            navController.popBackStack()
                        },
                        onSaveConfig = { updated ->
                            viewModel.savePassengerModeConfig(updated)
                        },
                        onOpenShortcut = { shortcut ->
                            when (shortcut) {
                                com.example.menu.PassengerShortcutId.MUSIC_SOURCES -> navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                                com.example.menu.PassengerShortcutId.USB_MUSIC -> navController.navigateSingleTop(ROUTE_USB_MUSIC)
                                com.example.menu.PassengerShortcutId.MEDIA_LIBRARY -> navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY)
                                com.example.menu.PassengerShortcutId.PHOTO_GALLERY -> navController.navigateSingleTop(ROUTE_PHOTO_GALLERY)
                                com.example.menu.PassengerShortcutId.EQUALIZER -> navController.navigateSingleTop(ROUTE_EQUALIZER)
                                com.example.menu.PassengerShortcutId.MAPS -> navController.navigateSingleTop(ROUTE_MAPS)
                                com.example.menu.PassengerShortcutId.WEATHER -> navController.navigateSingleTop(ROUTE_WEATHER_CENTRE)
                                com.example.menu.PassengerShortcutId.VIDEO_PLAYER -> navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                            }
                        },
                        onLaunchInstalledApp = { app ->
                            viewModel.launchInstalledApp(app)
                        },
                        onOpenVehicleCare = {
                            navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE)
                        },
                        onMediaPlayPause = {
                            if (isUsbActive) viewModel.usbMusicEngine.togglePlayPause()
                            else viewModel.onMediaPlayPause()
                        },
                        onMediaPrevious = {
                            if (isUsbActive) viewModel.usbMusicEngine.skipPrevious()
                            else viewModel.onMediaPrevious()
                        },
                        onMediaNext = {
                            if (isUsbActive) viewModel.usbMusicEngine.skipNext(userInitiated = true)
                            else viewModel.onMediaNext()
                        },
                        onVolumeDown = {
                            viewModel.onVolumePercentChange((volumeState.volumePercent - 8).coerceIn(0, 100))
                        },
                        onVolumeUp = {
                            viewModel.onVolumePercentChange((volumeState.volumePercent + 8).coerceIn(0, 100))
                        },
                        onToggleMute = {
                            viewModel.onToggleVolumeMute()
                        },
                        onShowMessage = { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                composable(
                    route = ROUTE_DRIVING_REMINDERS,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val reminderHistory by viewModel.drivingReminderHistory.collectAsStateWithLifecycle()
                    val breakTimer by viewModel.drivingBreakTimerState.collectAsStateWithLifecycle()
                    val context = LocalContext.current
                    com.example.ui.reminders.DrivingReminderCentreScreen(
                        config = preferences.drivingReminderCentreConfig,
                        vehicleProfile = preferences.vehicleProfile,
                        smartReminderSnapshot = smartReminderSnapshot,
                        breakTimer = breakTimer,
                        history = reminderHistory,
                        drivingSafety = globalDrivingSafety,
                        onBack = { navController.popBackStack() },
                        onSetDrivingRemindersEnabled = { viewModel.setDrivingRemindersEnabled(it) },
                        onSetGlobalExpiryRemindersEnabled = { viewModel.setGlobalExpiryRemindersEnabled(it) },
                        onToggleReminder = { id, enabled -> viewModel.toggleDrivingReminder(id, enabled) },
                        onUpsertReminder = { item -> viewModel.upsertDrivingReminder(item) },
                        onDeleteReminder = { id -> viewModel.deleteDrivingReminder(id) },
                        onCompleteReminder = { id -> viewModel.completeDrivingReminder(id) },
                        onSnoozeReminder = { id -> viewModel.snoozeDrivingReminder(id) },
                        onStartOrResumeBreakTimer = { min -> viewModel.startOrResumeBreakTimer(min) },
                        onPauseBreakTimer = { viewModel.pauseBreakTimer() },
                        onResetBreakTimer = { min -> viewModel.resetBreakTimer(min) },
                        onCheckNow = {
                            viewModel.checkSmartRemindersNow()
                            viewModel.evaluateDrivingRemindersNow(globalDrivingSafety.isVehicleMoving)
                        },
                        onSnoozeVehicleCareAlert = { docId -> viewModel.snoozeDocumentReminder(docId) },
                        onOpenDocumentCentre = { navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE) },
                        onOpenMaintenance = { navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE) },
                        onClearHistory = { viewModel.clearDrivingReminderHistory() },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenNotificationSettings = {
                            runCatching {
                                val settingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                } else {
                                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = android.net.Uri.fromParts("package", context.packageName, null)
                                    }
                                }
                                settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(settingsIntent)
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_PARKING_MEMORY,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val parkingRecords by viewModel.parkingRecords.collectAsStateWithLifecycle()
                    val mapsUiState by viewModel.mapsState.collectAsStateWithLifecycle()
                    val parkingGpsTracker = remember(context) {
                        com.example.maps.NavigationGpsTracker(context)
                    }
                    val parkingLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    val parkingPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                    ) { _ ->
                        parkingGpsTracker.refreshAvailabilityAndStartIfReady()
                    }

                    DisposableEffect(parkingLifecycleOwner, parkingGpsTracker) {
                        viewModel.mapsController.reloadInstalledPackages()
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> parkingGpsTracker.start()
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> parkingGpsTracker.stop()
                                else -> Unit
                            }
                        }
                        parkingLifecycleOwner.lifecycle.addObserver(observer)
                        if (parkingLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            parkingGpsTracker.start()
                        }
                        onDispose {
                            parkingLifecycleOwner.lifecycle.removeObserver(observer)
                            parkingGpsTracker.stop()
                        }
                    }

                    val parkingGps by parkingGpsTracker.telemetry.collectAsStateWithLifecycle()
                    val parkingScope = androidx.compose.runtime.rememberCoroutineScope()
                    val hasExternalNavApp = remember(context, systemStatus) {
                        com.example.parking.ParkingMemoryMath.canHandleAnyGeoNavigationApp(context)
                    }

                    val saveWithOptionalAddressLookup: (com.example.parking.ParkingSpotRecord, String) -> Unit =
                        { rec, toastMsg ->
                            viewModel.saveParkingRecord(rec)
                            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                            if (rec.hasValidCoordinates && rec.address.isBlank()) {
                                val lat = rec.latitude
                                val lon = rec.longitude
                                if (lat != null && lon != null) {
                                    parkingScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        val resolved = com.example.parking.ParkingMemoryMath
                                            .resolveAddressBestEffort(context, lat, lon)
                                        if (resolved.isNotBlank()) {
                                            viewModel.saveParkingRecord(rec.copy(address = resolved))
                                        }
                                    }
                                }
                            }
                        }

                    com.example.ui.parking.ParkingMemoryScreen(
                        records = parkingRecords,
                        gpsTelemetry = parkingGps,
                        mapsState = mapsUiState,
                        isOnline = systemStatus.isWifiConnected || mapsUiState.isOnlineNetworkAvailable,
                        hasExternalNavApp = hasExternalNavApp,
                        onRequestLocationPermission = {
                            parkingPermLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                        },
                        onOpenLocationSettings = { viewModel.openLocationSettings() },
                        onSaveRecord = { rec ->
                            saveWithOptionalAddressLookup(rec, "Parking spot saved locally")
                        },
                        onUpdateRecord = { rec ->
                            saveWithOptionalAddressLookup(rec, "Parking location updated")
                        },
                        onDeleteRecord = { id ->
                            viewModel.deleteParkingRecord(id)
                        },
                        onClearAllRecords = {
                            viewModel.clearParkingHistory()
                        },
                        onNavigateBackToSpot = { rec ->
                            val navIntent = com.example.parking.ParkingMemoryMath.createNavigateIntent(rec)
                            if (navIntent != null) {
                                try {
                                    context.startActivity(navIntent)
                                } catch (_: android.content.ActivityNotFoundException) {
                                    Toast.makeText(
                                        context,
                                        "No navigation app found to open coordinates",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } catch (_: SecurityException) {
                                    Toast.makeText(
                                        context,
                                        "Unable to open navigation app",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onOpenOfflineMaps = { navController.navigateSingleTop(ROUTE_MAPS) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_WIDGET_DASHBOARD,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val widgetWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val widgetCalendar by viewModel.widgetCalendar.collectAsStateWithLifecycle()
                    val calendarPermLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) {
                        viewModel.refreshWidgetCalendar()
                    }
                    val weatherLocLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) {
                        viewModel.refreshWidgetWeather()
                    }
                    LaunchedEffect(Unit) {
                        viewModel.refreshWidgetDashboardData()
                    }
                    val usbCount = usbMusicState.detectedVolumes
                        .count { it.isRemovableUsb && it.isMounted }
                        .coerceAtLeast(usbMusicState.storageRoots.count { it.isAvailable })
                    val sharedPrimarySlot by viewModel.primaryClockMusicState.collectAsStateWithLifecycle()
                    val routeEffectiveMedia = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.resolveEffectiveMediaState(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val routeIsUsbActive = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.isNativeUsbSourceActive(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val widgetTripController = remember(context) {
                        com.example.trip.TripComputerController(context)
                    }
                    val widgetLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    DisposableEffect(widgetLifecycleOwner, widgetTripController) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> widgetTripController.start()
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> widgetTripController.stop()
                                else -> Unit
                            }
                        }
                        widgetLifecycleOwner.lifecycle.addObserver(observer)
                        if (widgetLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            widgetTripController.start()
                        }
                        onDispose {
                            widgetLifecycleOwner.lifecycle.removeObserver(observer)
                            widgetTripController.stop()
                        }
                    }
                    LaunchedEffect(widgetTripController) {
                        while (true) {
                            kotlinx.coroutines.delay(1000L)
                            widgetTripController.tickElapsed()
                        }
                    }
                    val widgetTripTelemetry by widgetTripController.state.collectAsStateWithLifecycle()
                    WidgetDashboardScreen(
                        placements = preferences.widgetDashboardLayout,
                        themeMode = preferences.widgetThemeMode,
                        data = WidgetDashboardDataSnapshot(
                            systemStatus = systemStatus,
                            volumeState = volumeState,
                            mediaState = routeEffectiveMedia,
                            usbStorageCount = usbCount,
                            vehicleProfile = preferences.vehicleProfile,
                            mapsState = mapsState,
                            wakeWordState = wakeWordState,
                            weather = widgetWeather,
                            calendar = widgetCalendar,
                            notificationsState = smartNotifications,
                            smartStackConfig = preferences.smartStackConfig,
                            clockGalleryConfig = preferences.clockGalleryConfig,
                            mileageRecords = preferences.mileageRecords,
                            tripTelemetry = widgetTripTelemetry
                        ),
                        actions = WidgetDashboardActions(
                            onOpenVehicleCare = { navController.navigateSingleTop(ROUTE_VEHICLE_CARE) },
                            onOpenDocumentCentre = { navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE) },
                            onOpenInfoMaintenance = { navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE) },
                            onOpenMusic = { navController.navigateSingleTop(ROUTE_MUSIC_SOURCE) },
                            onPlayPauseMusic = {
                                if (routeIsUsbActive) viewModel.usbMusicEngine.togglePlayPause()
                                else viewModel.onMediaPlayPause()
                            },
                            onNextTrack = {
                                if (routeIsUsbActive) viewModel.usbMusicEngine.skipNext(userInitiated = true)
                                else viewModel.onMediaNext()
                            },
                            onOpenConnectivity = {
                                navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                            },
                            onToggleWifi = { viewModel.toggleWifiQuickControl() },
                            onOpenHotspot = { viewModel.openHotspotSettings() },
                            onToggleMute = { viewModel.onToggleVolumeMute() },
                            onOpenMaps = { navController.navigateSingleTop(ROUTE_MAPS) },
                            onTriggerVoice = { activateVoiceRecognition(false) },
                            onRefreshWeather = { viewModel.refreshWidgetWeather() },
                            onRequestCalendarPermission = {
                                calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                            },
                            onRequestLocationPermission = {
                                weatherLocLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onOpenNotifications = {
                                viewModel.refreshSmartNotifications()
                                showNotificationPanel = true
                            },
                            onOpenMileageStudio = { navController.navigateSingleTop(ROUTE_MILEAGE_STUDIO) },
                            onOpenTripComputer = { navController.navigateSingleTop(ROUTE_TRIP_COMPUTER) }
                        ),
                        onBack = { navController.popBackStack() },
                        onAddWidget = { type -> viewModel.addDashboardWidget(type) },
                        onAddWidgetWithSize = { type, span -> viewModel.addDashboardWidget(type, span) },
                        onRemoveWidget = { id -> viewModel.removeDashboardWidget(id) },
                        onMoveWidget = { id, delta -> viewModel.moveDashboardWidget(id, delta) },
                        onCycleWidgetSize = { id -> viewModel.cycleDashboardWidgetSize(id) },
                        onSelectThemeMode = { mode -> viewModel.setWidgetThemeMode(mode) },
                        onResetLayout = { viewModel.resetWidgetLayout() },
                        onReplaceWidget = { id, newType -> viewModel.replaceDashboardWidget(id, newType) },
                        onSaveLayout = { layout -> viewModel.saveWidgetDashboardLayout(layout) },
                        clockMusicPolicy = preferences.widgetClockMusicPolicy,
                        onUpdateClockMusicPolicy = { policy -> viewModel.updateWidgetClockMusicPolicy(policy) },
                        analogClockStyleConfig = preferences.analogClockStyleConfig,
                        onUpdateAnalogClockStyleConfig = { cfg -> viewModel.updateAnalogClockStyleConfig(cfg) },
                        musicPlayerCustomization = preferences.musicPlayerCustomization,
                        onUpdateMusicPlayerCustomization = { cfg -> viewModel.updateMusicPlayerCustomization(cfg) },
                        sharedClockMusicSlotMode = sharedPrimarySlot.displayMode,
                        onSharedClockMusicToggle = { mode -> viewModel.selectManualPrimaryWidgetMode(mode) },
                        onSaveSmartStackConfig = { cfg -> viewModel.saveSmartStackConfig(cfg) },
                        clockGalleryConfig = preferences.clockGalleryConfig,
                        onUpdateClockGalleryConfig = { cfg -> viewModel.updateClockGalleryConfig(cfg) },
                        onOpenWidgetStudio = { navController.navigateSingleTop(ROUTE_WIDGET_STUDIO) }
                    )
                }

                composable(
                    route = ROUTE_WIDGET_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val studioWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val studioCalendar by viewModel.widgetCalendar.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) {
                        viewModel.refreshWidgetDashboardData()
                    }
                    val studioUsbCount = usbMusicState.detectedVolumes
                        .count { it.isRemovableUsb && it.isMounted }
                        .coerceAtLeast(usbMusicState.storageRoots.count { it.isAvailable })
                    val studioEffectiveMedia = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.resolveEffectiveMediaState(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val studioIsUsbActive = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.isNativeUsbSourceActive(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val studioTripController = remember(context) {
                        com.example.trip.TripComputerController(context)
                    }
                    val studioLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    DisposableEffect(studioLifecycleOwner, studioTripController) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> studioTripController.start()
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> studioTripController.stop()
                                else -> Unit
                            }
                        }
                        studioLifecycleOwner.lifecycle.addObserver(observer)
                        if (studioLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            studioTripController.start()
                        }
                        onDispose {
                            studioLifecycleOwner.lifecycle.removeObserver(observer)
                            studioTripController.stop()
                        }
                    }
                    LaunchedEffect(studioTripController) {
                        while (true) {
                            kotlinx.coroutines.delay(1000L)
                            studioTripController.tickElapsed()
                        }
                    }
                    val studioTripTelemetry by studioTripController.state.collectAsStateWithLifecycle()
                    com.example.ui.widgets.WidgetStudioScreen(
                        placements = preferences.widgetDashboardLayout,
                        themeMode = preferences.widgetThemeMode,
                        data = WidgetDashboardDataSnapshot(
                            systemStatus = systemStatus,
                            volumeState = volumeState,
                            mediaState = studioEffectiveMedia,
                            usbStorageCount = studioUsbCount,
                            vehicleProfile = preferences.vehicleProfile,
                            mapsState = mapsState,
                            wakeWordState = wakeWordState,
                            weather = studioWeather,
                            calendar = studioCalendar,
                            notificationsState = smartNotifications,
                            smartStackConfig = preferences.smartStackConfig,
                            clockGalleryConfig = preferences.clockGalleryConfig,
                            mileageRecords = preferences.mileageRecords,
                            tripTelemetry = studioTripTelemetry
                        ),
                        actions = WidgetDashboardActions(
                            onOpenVehicleCare = { navController.navigateSingleTop(ROUTE_VEHICLE_CARE) },
                            onOpenDocumentCentre = { navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE) },
                            onOpenInfoMaintenance = { navController.navigateSingleTop(ROUTE_VEHICLE_INFO_MAINTENANCE) },
                            onOpenMusic = { navController.navigateSingleTop(ROUTE_MUSIC_SOURCE) },
                            onPlayPauseMusic = {
                                if (studioIsUsbActive) viewModel.usbMusicEngine.togglePlayPause()
                                else viewModel.onMediaPlayPause()
                            },
                            onNextTrack = {
                                if (studioIsUsbActive) viewModel.usbMusicEngine.skipNext(userInitiated = true)
                                else viewModel.onMediaNext()
                            },
                            onOpenConnectivity = {
                                navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                            },
                            onToggleWifi = { viewModel.toggleWifiQuickControl() },
                            onOpenHotspot = { viewModel.openHotspotSettings() },
                            onToggleMute = { viewModel.onToggleVolumeMute() },
                            onOpenMaps = { navController.navigateSingleTop(ROUTE_MAPS) },
                            onTriggerVoice = { activateVoiceRecognition(false) },
                            onRefreshWeather = { viewModel.refreshWidgetWeather() },
                            onOpenNotifications = {
                                viewModel.refreshSmartNotifications()
                                showNotificationPanel = true
                            },
                            onOpenMileageStudio = { navController.navigateSingleTop(ROUTE_MILEAGE_STUDIO) },
                            onOpenTripComputer = { navController.navigateSingleTop(ROUTE_TRIP_COMPUTER) }
                        ),
                        analogClockStyleConfig = preferences.analogClockStyleConfig,
                        clockGalleryConfig = preferences.clockGalleryConfig,
                        onSaveLayout = { layout -> viewModel.saveWidgetDashboardLayout(layout) },
                        onResetLayout = { viewModel.resetWidgetLayout() },
                        onSelectThemeMode = { mode -> viewModel.setWidgetThemeMode(mode) },
                        onUpdateClockGalleryConfig = { cfg -> viewModel.updateClockGalleryConfig(cfg) },
                        onOpenWidgetDashboard = { navController.navigateSingleTop(ROUTE_WIDGET_DASHBOARD) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_MAPS,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val mapsLocationPermLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) {
                        viewModel.mapsController.onPermissionResult()
                    }
                    val mapsUsbZipLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            viewModel.mapsController.importPackageArchiveFromUsb(uri)
                        }
                    }
                    val mapsUsbFolderLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) { res ->
                        if (res.resultCode == Activity.RESULT_OK) {
                            val treeUri = res.data?.data
                            if (treeUri != null) {
                                viewModel.mapsController.importPackageFolderFromUsb(treeUri)
                            }
                        }
                    }

                    DisposableEffect(Unit) {
                        viewModel.mapsController.onScreenEntered()
                        onDispose {
                            viewModel.mapsController.onScreenExited()
                        }
                    }

                    val externalMapsLabel = remember(installedApps, preferences.mapsPackage) {
                        viewModel.resolvePage2InstalledApp(HomePage2TileId.GOOGLE_MAPS)?.label
                    }

                    AutoDeckMapsScreen(
                        uiState = mapsState,
                        externalMapsAppLabel = externalMapsLabel,
                        onBack = { navController.popBackStack() },
                        onMapMovedManually = { lat, lon, zoom, byUser ->
                            viewModel.mapsController.onMapMovedManually(lat, lon, zoom, byUser)
                        },
                        onSearchQueryChange = { viewModel.mapsController.updateSearchQuery(it) },
                        onSelectCategory = { viewModel.mapsController.selectCategory(it) },
                        onSelectDestination = { viewModel.mapsController.selectDestination(it) },
                        onToggleSavePlace = { viewModel.mapsController.toggleSavePlace(it) },
                        onSelectRouteOption = { viewModel.mapsController.selectRouteOption(it) },
                        onStartNavigation = { viewModel.mapsController.startNavigation() },
                        onStopNavigation = { viewModel.mapsController.stopNavigation() },
                        onRecenterGps = { viewModel.mapsController.recenterOnCurrentLocation() },
                        onZoomIn = { viewModel.mapsController.zoomIn() },
                        onZoomOut = { viewModel.mapsController.zoomOut() },
                        onToggle3dPerspective = { viewModel.mapsController.toggle3dPerspective() },
                        onToggleHeadingUp = { viewModel.mapsController.toggleHeadingUp() },
                        onToggleVoiceMuted = { viewModel.mapsController.toggleVoiceMuted() },
                        onSetThemeMode = { viewModel.mapsController.setThemePreference(it) },
                        onRequestLocationPermission = {
                            mapsLocationPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        onOpenLocationSettings = { viewModel.openLocationSettings() },
                        onOpenExternalMapsApp = {
                            viewModel.launchPage2AppTile(HomePage2TileId.GOOGLE_MAPS)
                        },
                        onRefreshEnvironment = { viewModel.mapsController.refreshEnvironmentStatus() },
                        onImportUsbZipClick = {
                            mapsUsbZipLauncher.launch(
                                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                            )
                        },
                        onImportUsbFolderClick = { volId ->
                            mapsUsbFolderLauncher.launch(
                                viewModel.mapsController.createUsbTreeAccessIntent(volId)
                            )
                        },
                        onStartDownload = { entry, url ->
                            viewModel.mapsController.startRegionalDownload(entry, url)
                        },
                        onCancelInstallOrDownload = {
                            viewModel.mapsController.cancelActiveInstallOrDownload()
                        },
                        onClearResumeState = { id ->
                            viewModel.mapsController.clearDownloadResumeState(id)
                        },
                        onDismissOutcome = { viewModel.mapsController.dismissInstallOutcome() },
                        onActivatePackage = { id ->
                            viewModel.mapsController.activatePackage(id)
                        },
                        onDeletePackage = { id ->
                            viewModel.mapsController.deletePackage(id)
                        },
                        onClearRecentDestinations = {
                            viewModel.mapsController.clearRecentDestinations()
                        }
                    )
                }

                composable(
                    route = ROUTE_VIDEO_PLAYER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    VideoPlayerScreen(
                        systemStatus = systemStatus,
                        volumeState = volumeState,
                        onVolumePercentChange = { viewModel.onVolumePercentChange(it) },
                        onToggleVolumeMute = { viewModel.onToggleVolumeMute() },
                        onFullscreenChanged = { fullscreen -> isVideoFullscreen = fullscreen },
                        initialVideoUri = pendingVideoUriToOpen,
                        onInitialVideoConsumed = { pendingVideoUriToOpen = null },
                        onOpenMediaLibrary = { navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY) },
                        onBack = {
                            isVideoFullscreen = false
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = ROUTE_MUSIC_SOURCE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val videoHubSummary by viewModel.videoHubSummary.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { viewModel.refreshVideoHubSummary() }
                    MusicSourceSelectionScreen(
                        systemStatus = systemStatus,
                        usbMusicState = usbMusicState,
                        btState = bluetoothState,
                        externalMediaState = externalMediaState,
                        onSelectUsb = {
                            viewModel.usbMusicEngine.selectSourceFilter(MusicSourceFilter.USB_DRIVE)
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onSelectBluetooth = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onSelectLocalDevice = {
                            viewModel.usbMusicEngine.selectSourceFilter(MusicSourceFilter.LOCAL_DEVICE)
                            navController.navigateSingleTop(ROUTE_USB_MUSIC)
                        },
                        onSelectVideo = {
                            navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                        },
                        videoCount = videoHubSummary.first,
                        usbVideoConnected = videoHubSummary.second,
                        onOpenMediaLibrary = { navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY) },
                        onOpenVisualizer = { navController.navigateSingleTop(ROUTE_MUSIC_VISUALIZER) },
                        onOpenAmbientStudio = { navController.navigateSingleTop(ROUTE_AMBIENT_SOUND_STUDIO) },
                        onOpenLiquidGlassMedia = { navController.navigateSingleTop(ROUTE_LIQUID_GLASS_MEDIA) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_USB_MUSIC,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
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
                        onSelectSourceFilter = { filter ->
                            viewModel.usbMusicEngine.selectSourceFilter(filter)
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
                        onBack = { navController.popBackStack() },
                        btState = bluetoothState,
                        externalMediaState = externalMediaState,
                        onExternalPlayPause = { viewModel.onExternalMediaPlayPause() },
                        onExternalPrevious = { viewModel.onExternalMediaPrevious() },
                        onExternalNext = { viewModel.onExternalMediaNext() },
                        onExternalSeekTo = { pos -> viewModel.onExternalMediaSeekTo(pos) },
                        onExternalToggleShuffle = { viewModel.onExternalMediaToggleShuffle() },
                        onExternalCycleRepeat = { viewModel.onExternalMediaCycleRepeat() },
                        onOpenBluetoothSettings = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        musicPlayerCustomization = preferences.musicPlayerCustomization,
                        onUpdateMusicPlayerCustomization = { config ->
                            viewModel.updateMusicPlayerCustomization(config)
                        },
                        onOpenVisualizer = { navController.navigateSingleTop(ROUTE_MUSIC_VISUALIZER) },
                        onQuickSelectPreset = { preset -> viewModel.selectEqualizerPreset(preset) },
                        onQuickLoadCustomProfile = { profile -> viewModel.loadCustomEqualizerProfile(profile) }
                    )
                }

                composable(
                    route = ROUTE_CONNECTIVITY,
                    arguments = listOf(navArgument("section") { type = NavType.StringType }),
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) { backStackEntry ->
                    val section = ConnectivitySection.fromKey(backStackEntry.arguments?.getString("section"))
                    val transportSummary by viewModel.connectivityTransportSummary.collectAsStateWithLifecycle()
                    ConnectivityCenterScreen(
                        initialSection = section,
                        systemStatus = systemStatus,
                        btState = bluetoothState,
                        mediaState = externalMediaState,
                        contactsState = contactsState,
                        recentCallsState = recentCallsState,
                        activeCallState = activeCallState,
                        hasPhonePermission = hasPhonePermission,
                        transportSummary = transportSummary,
                        onToggleWifiClick = { viewModel.toggleWifiQuickControl() },
                        onOpenHotspotClick = { viewModel.openHotspotSettings() },
                        onOpenAndroidAutoClick = { viewModel.launchShortcut(ShortcutSlot.ANDROID_AUTO) },
                        onOpenAppleCarPlayClick = { viewModel.launchShortcut(ShortcutSlot.APPLE_CARPLAY) },
                        onOpenDeviceManager = { navController.navigateSingleTop(ROUTE_DEVICE_MANAGER) },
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
                    val connectivitySummary by viewModel.connectivityTransportSummary.collectAsStateWithLifecycle()
                    VehicleAndAppsMenuScreen(
                        systemStatus = systemStatus,
                        connectivitySummary = connectivitySummary,
                        preferences = preferences,
                        installedApps = installedApps,
                        isLoadingApps = isLoadingApps,
                        onBackToHome = {
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                        },
                        onVehicleShortcutClick = { shortcutId ->
                            when (shortcutId) {
                                VehicleShortcutId.AUTODECK_MAPS -> navController.navigateSingleTop(ROUTE_MAPS)
                                VehicleShortcutId.NAVIGATION -> {
                                    if (preferences.mapsPackage.isNotBlank()) {
                                        viewModel.launchShortcut(ShortcutSlot.MAPS)
                                    } else {
                                        navController.navigateSingleTop(ROUTE_MAPS)
                                    }
                                }
                                VehicleShortcutId.PHONE -> navController.navigateSingleTop(connectivityRoute(ConnectivitySection.PHONE))
                                VehicleShortcutId.PHONE_PROJECTION -> navController.navigateSingleTop(ROUTE_PHONE_PROJECTION)
                                VehicleShortcutId.VOICE_MEMO -> navController.navigateSingleTop(ROUTE_VOICE_MEMO)
                                VehicleShortcutId.CLIMATE -> navController.navigateSingleTop(ROUTE_CLIMATE)
                                VehicleShortcutId.VALET_MODE -> navController.navigateSingleTop(ROUTE_VALET_MODE)
                                VehicleShortcutId.QUIET_MODE -> viewModel.toggleQuietMode()
                                VehicleShortcutId.RADIO -> viewModel.launchShortcut(ShortcutSlot.RADIO)
                                VehicleShortcutId.MEDIA -> navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                                VehicleShortcutId.VEHICLE_CARE -> navController.navigateSingleTop(ROUTE_VEHICLE_CARE)
                                VehicleShortcutId.SOUND_STUDIO -> navController.navigateSingleTop(ROUTE_EQUALIZER)
                                VehicleShortcutId.PARKING -> navController.navigateSingleTop(ROUTE_PARKING_CENTRE)
                                VehicleShortcutId.TRIP_COMPUTER -> navController.navigateSingleTop(ROUTE_TRIP_COMPUTER)
                                VehicleShortcutId.CRETA_VOICE -> activateVoiceRecognition(false)
                                VehicleShortcutId.CONNECTIVITY_CENTRE -> navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                                VehicleShortcutId.WEATHER_CENTRE -> navController.navigateSingleTop(ROUTE_WEATHER_CENTRE)
                                VehicleShortcutId.CLOCK_STUDIO -> {
                                    navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                                    viewModel.enterAmbientMode()
                                }
                            }
                        },
                        onAppClick = { app -> viewModel.launchInstalledApp(app) },
                        onRefreshApps = { viewModel.refreshInstalledApps() },
                        onAutoDeckSettingsClick = {
                            pendingSettingsPickerSlot = null
                            navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                        },
                        onMoveVehicleShortcut = { key, delta -> viewModel.moveVehicleMenuShortcut(key, delta) },
                        onSaveVehicleCustomization = { key, name, iconKey, mode, hidden, pinned, clearImg ->
                            viewModel.saveVehicleShortcutCustomization(key, name, iconKey, mode, hidden, pinned, clearImg)
                        },
                        onImportVehicleIcon = { key, uri -> viewModel.importVehicleShortcutIcon(key, uri) },
                        onMoveInstalledApp = { pkg, delta, visibleOrder ->
                            viewModel.moveInstalledAppInMenu(pkg, delta, visibleOrder)
                        },
                        onToggleFavoriteApp = { pkg -> viewModel.toggleFavoriteApp(pkg) },
                        onToggleHideApp = { pkg -> viewModel.toggleHideApp(pkg) },
                        onSaveAppCustomization = { pkg, name, iconKey, mode, clearImg ->
                            viewModel.saveInstalledAppCustomization(pkg, name, iconKey, mode, clearImg)
                        },
                        onImportAppIcon = { pkg, uri -> viewModel.importInstalledAppIcon(pkg, uri) },
                        onResetMenuToDefault = { viewModel.resetVehicleAndAppsMenu() },
                        onOpenSplitScreen = { navController.navigateSingleTop(ROUTE_SPLIT_SCREEN) },
                        onOpenDrivingModes = { navController.navigateSingleTop(ROUTE_DRIVING_MODES) },
                        onOpenJourneyJournal = { navController.navigateSingleTop(ROUTE_JOURNEY_JOURNAL) },
                        onOpenAmbientStudio = { navController.navigateSingleTop(ROUTE_AMBIENT_THEME_STUDIO) },
                        onOpenUsbFileCentre = { navController.navigateSingleTop(ROUTE_USB_FILE_CENTRE) },
                        onOpenAutomationStudio = { navController.navigateSingleTop(ROUTE_AUTOMATION_STUDIO) },
                        onOpenLayoutSwitcher = { navController.navigateSingleTop(ROUTE_LAYOUT_SWITCHER) },
                        onOpenShortcutManager = { navController.navigateSingleTop(ROUTE_SHORTCUT_MANAGER) },
                        onOpenScreensaverStudio = { navController.navigateSingleTop(ROUTE_SCREENSAVER_STUDIO) },
                        onOpenParkingMemory = { navController.navigateSingleTop(ROUTE_PARKING_MEMORY) },
                        onOpenPhotoGallery = { navController.navigateSingleTop(ROUTE_PHOTO_GALLERY) },
                        onOpenMediaLibrary = { navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY) },
                        onOpenStartupStudio = { navController.navigateSingleTop(ROUTE_STARTUP_STUDIO) },
                        onOpenThemeGallery = { navController.navigateSingleTop(ROUTE_THEME_GALLERY) },
                        onOpenPerformanceCentre = { navController.navigateSingleTop(ROUTE_PERFORMANCE_CENTRE) },
                        onOpenVoiceCustomizer = { navController.navigateSingleTop(ROUTE_VOICE_CUSTOMIZER) },
                        onOpenPassengerMode = {
                            viewModel.enterPassengerMode()
                            navController.navigateSingleTop(ROUTE_PASSENGER_MODE)
                        },
                        onOpenDrivingReminders = {
                            navController.navigateSingleTop(ROUTE_DRIVING_REMINDERS)
                        },
                        onOpenSearch = {
                            navController.navigateSingleTop(ROUTE_GLOBAL_SEARCH)
                        },
                        onOpenAppUsageDashboard = {
                            navController.navigateSingleTop(ROUTE_APP_USAGE_DASHBOARD)
                        },
                        onOpenDeviceManager = {
                            navController.navigateSingleTop(ROUTE_DEVICE_MANAGER)
                        },
                        onOpenDashboardStudio = {
                            navController.navigateSingleTop(ROUTE_DASHBOARD_STUDIO)
                        },
                        onOpenSmartAppDock = {
                            showDockCustomizer = true
                        },
                        onOpenRecentActivity = {
                            navController.navigateSingleTop(ROUTE_RECENT_ACTIVITY)
                        },
                        onOpenWallpaperStudio = {
                            navController.navigateSingleTop(ROUTE_WALLPAPER_STUDIO)
                        },
                        onOpenFuelFinder = {
                            navController.navigateSingleTop(ROUTE_FUEL_FINDER)
                        },
                        onOpenEmergencyInfo = {
                            navController.navigateSingleTop(ROUTE_EMERGENCY_INFO)
                        },
                        onOpenKnowledgeCentre = {
                            navController.navigateSingleTop(ROUTE_KNOWLEDGE_CENTRE)
                        },
                        onOpenPermissionCentre = {
                            navController.navigateSingleTop(ROUTE_PERMISSION_CENTRE)
                        },
                        onOpenBackupCentre = {
                            navController.navigateSingleTop(ROUTE_BACKUP_CENTRE)
                        },
                        onOpenDisplayCalibration = {
                            navController.navigateSingleTop(ROUTE_DISPLAY_CALIBRATION)
                        },
                        onOpenUpdateCentre = {
                            navController.navigateSingleTop(ROUTE_SYSTEM_UPDATE)
                        },
                        onOpenWearableManager = {
                            navController.navigateSingleTop(ROUTE_WEARABLE_MANAGER)
                        },
                        onOpenDriverProfiles = {
                            navController.navigateSingleTop(ROUTE_DRIVER_PROFILES)
                        }
                    )
                }

                composable(
                    route = ROUTE_SPLIT_SCREEN,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val splitWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
                    val splitEffectiveMedia = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.resolveEffectiveMediaState(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val splitIsUsbActive = remember(mediaState, usbMusicState.playback) {
                        com.example.ui.dashboard.HomeMediaSourceResolver.isNativeUsbSourceActive(
                            externalMedia = mediaState,
                            usbPlayback = usbMusicState.playback
                        )
                    }
                    val tripController = remember(context) {
                        com.example.trip.TripComputerController(context)
                    }
                    val splitLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    DisposableEffect(splitLifecycleOwner, tripController) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> tripController.start()
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> tripController.stop()
                                else -> Unit
                            }
                        }
                        splitLifecycleOwner.lifecycle.addObserver(observer)
                        if (splitLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                            tripController.start()
                        }
                        onDispose {
                            splitLifecycleOwner.lifecycle.removeObserver(observer)
                            tripController.stop()
                        }
                    }
                    LaunchedEffect(tripController) {
                        while (true) {
                            kotlinx.coroutines.delay(1000L)
                            tripController.tickElapsed()
                        }
                    }
                    val splitTripTelemetry by tripController.state.collectAsStateWithLifecycle()
                    com.example.ui.splitscreen.SmartSplitScreen(
                        config = preferences.smartSplitScreenConfig,
                        liveData = com.example.ui.splitscreen.SplitPaneLiveData(
                            systemStatus = systemStatus,
                            volumeState = volumeState,
                            mediaState = splitEffectiveMedia,
                            tripTelemetry = splitTripTelemetry,
                            weather = splitWeather,
                            vehicleProfile = preferences.vehicleProfile,
                            clockGalleryConfig = preferences.clockGalleryConfig,
                            installedApps = installedApps
                        ),
                        actions = com.example.ui.splitscreen.SplitPaneActions(
                            onMediaPrevious = {
                                if (splitIsUsbActive) viewModel.usbMusicEngine.skipPrevious()
                                else viewModel.onMediaPrevious()
                            },
                            onMediaPlayPause = {
                                if (splitIsUsbActive) viewModel.usbMusicEngine.togglePlayPause()
                                else viewModel.onMediaPlayPause()
                            },
                            onMediaNext = {
                                if (splitIsUsbActive) viewModel.usbMusicEngine.skipNext(userInitiated = true)
                                else viewModel.onMediaNext()
                            },
                            onToggleMute = { viewModel.onToggleVolumeMute() },
                            onToggleDayNightTheme = {
                                val next = com.example.ui.theme.AutoDeckThemeEngine.toggleDayNightTheme(
                                    currentThemeId = preferences.themeId,
                                    preferredNightTheme = preferences.ambientThemeStudioConfig.nightThemeId,
                                    preferredDayTheme = preferences.ambientThemeStudioConfig.dayThemeId
                                )
                                if (preferences.ambientThemeStudioConfig.autoDayNightConfig.mode != com.example.ui.theme.AutoDayNightMode.OFF) {
                                    viewModel.updateAutoDayNightConfig(
                                        preferences.ambientThemeStudioConfig.autoDayNightConfig.copy(
                                            mode = com.example.ui.theme.AutoDayNightMode.OFF
                                        )
                                    )
                                }
                                viewModel.setThemeId(next)
                            },
                            onTriggerVoice = { activateVoiceRecognition(false) },
                            onOpenScreensaver = { viewModel.enterAmbientMode() },
                            onLaunchApp = { app -> viewModel.launchInstalledApp(app) },
                            onOpenLocationSettings = { viewModel.openLocationSettings() },
                            onRefreshWeather = { viewModel.refreshWidgetWeather() },
                            onOpenFullModule = { module ->
                                when (module) {
                                    com.example.splitscreen.SplitPaneModule.CLOCK -> viewModel.enterAmbientMode()
                                    com.example.splitscreen.SplitPaneModule.MUSIC -> navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                                    com.example.splitscreen.SplitPaneModule.TRIP -> navController.navigateSingleTop(ROUTE_TRIP_COMPUTER)
                                    com.example.splitscreen.SplitPaneModule.WEATHER -> navController.navigateSingleTop(ROUTE_WEATHER_CENTRE)
                                    com.example.splitscreen.SplitPaneModule.VEHICLE_CARE -> navController.navigateSingleTop(ROUTE_VEHICLE_CARE)
                                    com.example.splitscreen.SplitPaneModule.CONNECTIVITY -> navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                                    com.example.splitscreen.SplitPaneModule.QUICK_CONTROLS -> navController.navigateSingleTop(ROUTE_LAUNCHER_SETTINGS)
                                    com.example.splitscreen.SplitPaneModule.APP_SHORTCUTS -> navController.navigateSingleTop(ROUTE_APP_DRAWER)
                                }
                            }
                        ),
                        isInMultiWindowMode = com.example.splitscreen.SmartSplitScreenController.isInMultiWindowMode(activity),
                        onUpdateConfig = { viewModel.updateSmartSplitScreenConfig(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_VOICE_MEMO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    VoiceMemoScreen(onBack = { navController.popBackStack() })
                }

                composable(
                    route = ROUTE_CLIMATE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    ClimateCentreScreen(onBack = { navController.popBackStack() })
                }

                composable(
                    route = ROUTE_VALET_MODE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    ValetModeScreen(
                        config = preferences.valetModeConfig,
                        installedApps = installedApps,
                        onBack = { navController.popBackStack() },
                        onActivateValetMode = { mode, credential ->
                            viewModel.activateValetMode(mode, credential)
                        },
                        onAttemptExitValetMode = { credential ->
                            viewModel.attemptExitValetMode(credential)
                        },
                        onUpdateLockoutConfig = { lockoutCfg ->
                            viewModel.updateValetLockoutConfig(lockoutCfg)
                        },
                        onRegenerateRecoveryCode = {
                            viewModel.regenerateValetRecoveryCode()
                        },
                        onVerifyOwnerCredential = { credential ->
                            viewModel.verifyValetOwnerCredential(credential)
                        },
                        onClearSecurityHistory = { credential ->
                            viewModel.clearValetSecurityHistory(credential)
                        },
                        onUpdatePrivacyConfig = { hiddenVeh, hiddenApps, hideOwner, hideDocs, hideRecent ->
                            viewModel.updateValetPrivacyConfig(
                                hiddenVehicleShortcutKeys = hiddenVeh,
                                hiddenAppPackages = hiddenApps,
                                hideOwnerAndRegistration = hideOwner,
                                hideVehicleDocuments = hideDocs,
                                hideRecentCallsAndShortcuts = hideRecent
                            )
                        }
                    )
                }

                composable(
                    route = ROUTE_PHONE_PROJECTION,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val connectivitySummary by viewModel.connectivityTransportSummary.collectAsStateWithLifecycle()
                    PhoneProjectionScreen(
                        summary = connectivitySummary,
                        onBack = { navController.popBackStack() },
                        onOpenAndroidAuto = { viewModel.launchShortcut(ShortcutSlot.ANDROID_AUTO) },
                        onOpenAppleCarPlay = { viewModel.launchShortcut(ShortcutSlot.APPLE_CARPLAY) },
                        onOpenConnectivitySettings = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.DASHBOARD))
                        }
                    )
                }

                composable(
                    route = ROUTE_WEATHER_CENTRE,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    WeatherCentreScreen(onBack = { navController.popBackStack() })
                }

                composable(
                    route = ROUTE_LAUNCHER_SETTINGS,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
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
                        activeTtsVoiceLabel = viewModel.currentTtsVoiceSummary(),
                        onMaleVoicePreferredChange = { viewModel.setTtsMaleVoicePreferred(it) },
                        onApplyTheme = { themeId, applySuggestedIcons ->
                            viewModel.setThemeId(themeId, applySuggestedIcons)
                        },
                        onApplyCustomTheme = { viewModel.setCustomThemeColors(it) },
                        onImportWallpaper = { uri -> viewModel.importCustomWallpaper(uri) },
                        onClearWallpaper = { viewModel.clearCustomWallpaper() },
                        onWallpaperDimChange = { pct -> viewModel.setWallpaperDimPercent(pct) },
                        onResetThemeToDefault = { viewModel.resetThemeToDefault() },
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
                        onEqBandLevelChange = { idx, db -> viewModel.setEqualizerBandLevel(idx, db) },
                        onEqToneChange = { b, m, t -> viewModel.setEqualizerTone(b, m, t) },
                        onOpenEqualizerClick = {
                            navController.navigateSingleTop(ROUTE_EQUALIZER)
                        },
                        onEqRestoreDefaultsClick = { viewModel.resetEqualizerToDefaults() },
                        onEditVehicleProfileClick = { viewModel.openVehicleProfileEditor() },
                        onResetVehicleProfileClick = {
                            viewModel.resetVehicleProfile()
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                        },
                        onScreensaverClockStyleChange = { viewModel.setScreensaverClockStyle(it) },
                        onScreensaverThemeModeChange = { viewModel.setScreensaverThemeMode(it) },
                        onScreensaverTapToExitChange = { viewModel.setScreensaverTapToExit(it) },
                        onScreensaverShowSecondsChange = { viewModel.setScreensaverShowSeconds(it) },
                        onPreviewScreensaverClick = {
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                            viewModel.enterAmbientMode()
                        },
                        onOpenScreensaverStudioClick = {
                            navController.navigateSingleTop(ROUTE_SCREENSAVER_STUDIO)
                        },
                        onOpenStartupStudioClick = {
                            navController.navigateSingleTop(ROUTE_STARTUP_STUDIO)
                        },
                        onOpenThemeGalleryClick = {
                            navController.navigateSingleTop(ROUTE_THEME_GALLERY)
                        },
                        onOpenPerformanceCentreClick = {
                            navController.navigateSingleTop(ROUTE_PERFORMANCE_CENTRE)
                        },
                        onOpenPermissionCentreClick = {
                            navController.navigateSingleTop(ROUTE_PERMISSION_CENTRE)
                        },
                        onOpenBackupCentreClick = {
                            navController.navigateSingleTop(ROUTE_BACKUP_CENTRE)
                        },
                        onOpenDisplayCalibrationClick = {
                            navController.navigateSingleTop(ROUTE_DISPLAY_CALIBRATION)
                        },
                        onOpenUpdateCentreClick = {
                            navController.navigateSingleTop(ROUTE_SYSTEM_UPDATE)
                        },
                        onOpenWearableManagerClick = {
                            navController.navigateSingleTop(ROUTE_WEARABLE_MANAGER)
                        },
                        onOpenDriverProfilesClick = {
                            navController.navigateSingleTop(ROUTE_DRIVER_PROFILES)
                        },
                        onOpenVoiceCustomizerClick = {
                            navController.navigateSingleTop(ROUTE_VOICE_CUSTOMIZER)
                        },
                        onOpenVoiceFeedbackStudioClick = {
                            navController.navigateSingleTop(ROUTE_VOICE_FEEDBACK_STUDIO)
                        },
                        onOpenSmartAppDockClick = {
                            showDockCustomizer = true
                        },
                        onOpenRecentActivityClick = {
                            navController.navigateSingleTop(ROUTE_RECENT_ACTIVITY)
                        },
                        onOpenWallpaperStudioClick = {
                            navController.navigateSingleTop(ROUTE_WALLPAPER_STUDIO)
                        },
                        onGlobalExpiryRemindersChange = { enabled ->
                            viewModel.setGlobalExpiryRemindersEnabled(enabled)
                        },
                        onDefaultExpiryReminderDaysChange = { days ->
                            viewModel.setDefaultExpiryReminderDays(days)
                        },
                        onDocumentExpiryReminderDaysChange = { docId, days ->
                            viewModel.setDocumentExpiryReminderDays(docId, days)
                        },
                        onOpenValetMode = {
                            navController.navigateSingleTop(ROUTE_VALET_MODE)
                        },
                        onToggleQuietMode = {
                            viewModel.toggleQuietMode()
                        },
                        onUpdateQuietModeConfig = { cfg ->
                            viewModel.updateQuietModeConfig(cfg)
                        },
                        onOpenPassengerMode = {
                            viewModel.enterPassengerMode()
                            navController.navigateSingleTop(ROUTE_PASSENGER_MODE)
                        },
                        onOpenDrivingReminders = {
                            navController.navigateSingleTop(ROUTE_DRIVING_REMINDERS)
                        },
                        motionConfig = motionConfig,
                        onMotionConfigChange = { updated -> motionRepository.update(updated) }
                    )
                }

                composable(
                    route = ROUTE_GLOBAL_SEARCH,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val context = LocalContext.current
                    val historyStore = remember(context) { com.example.search.AutoDeckSearchHistoryStore(context) }
                    val mediaStore = remember(context) { com.example.medialibrary.MediaLibraryStore(context) }
                    var recentQueries by remember { mutableStateOf(historyStore.readRecentQueries()) }
                    val cachedMedia = remember { mediaStore.loadCachedIndex() }
                    val cachedPlaylists = remember { mediaStore.loadPlaylists() }
                    val combinedAudio = remember(usbMusicState.allTracks, cachedMedia.audioTracks) {
                        (usbMusicState.allTracks + cachedMedia.audioTracks).distinctBy { it.uriString }
                    }
                    val searchIndex = remember(
                        installedApps,
                        combinedAudio,
                        cachedMedia.videos,
                        cachedPlaylists,
                        preferences.vehicleProfile,
                        preferences.drivingReminderCentreConfig.reminders,
                        preferences.mileageRecords,
                        preferences.budgetExpenses
                    ) {
                        com.example.search.AutoDeckSearchEngine.buildIndex(
                            installedApps = installedApps,
                            audioTracks = combinedAudio,
                            videos = cachedMedia.videos,
                            playlists = cachedPlaylists,
                            vehicleProfile = preferences.vehicleProfile,
                            drivingReminders = preferences.drivingReminderCentreConfig.reminders,
                            mileageRecords = preferences.mileageRecords,
                            budgetExpenses = preferences.budgetExpenses
                        )
                    }
                    com.example.ui.search.AutoDeckSearchScreen(
                        searchIndex = searchIndex,
                        recentQueries = recentQueries,
                        onBack = { navController.popBackStack() },
                        onSubmitQuery = { q ->
                            recentQueries = historyStore.recordQuery(q)
                        },
                        onRemoveRecentQuery = { q ->
                            recentQueries = historyStore.removeQuery(q)
                        },
                        onClearHistory = {
                            historyStore.clearAll()
                            recentQueries = emptyList()
                        },
                        onSelectResult = { item ->
                            when (val target = item.target) {
                                is com.example.search.SearchActionTarget.LaunchApp -> {
                                    viewModel.launchInstalledApp(target.app)
                                }
                                is com.example.search.SearchActionTarget.OpenScreen -> {
                                    val route = resolveShortcutRoute(target.screen)
                                    if (route != null) {
                                        if (target.screen == AutoDeckShortcutScreen.PASSENGER_MODE) {
                                            viewModel.enterPassengerMode()
                                        }
                                        navController.navigateSingleTop(route)
                                    }
                                }
                                is com.example.search.SearchActionTarget.OpenRoute -> {
                                    navController.navigateSingleTop(target.routeKey)
                                }
                                is com.example.search.SearchActionTarget.PlayAudioTrack -> {
                                    viewModel.usbMusicEngine.playTrack(
                                        track = target.track,
                                        queue = combinedAudio.ifEmpty { listOf(target.track) },
                                        autoPlay = true
                                    )
                                    navController.navigateSingleTop(ROUTE_USB_MUSIC)
                                }
                                is com.example.search.SearchActionTarget.OpenVideo -> {
                                    pendingVideoUriToOpen = android.net.Uri.parse(target.video.uriString)
                                    navController.navigateSingleTop(ROUTE_VIDEO_PLAYER)
                                }
                                is com.example.search.SearchActionTarget.OpenPlaylist -> {
                                    navController.navigateSingleTop(ROUTE_MEDIA_LIBRARY)
                                }
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_APP_USAGE_DASHBOARD,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    var selectedRange by remember { mutableStateOf(com.example.usage.AppUsageRange.LAST_7_DAYS) }
                    var refreshSignal by remember { mutableStateOf(0) }
                    var isLoadingUsage by remember { mutableStateOf(true) }
                    var usageSnapshot by remember {
                        mutableStateOf(
                            com.example.usage.AppUsageSnapshot(
                                hasUsageAccess = com.example.usage.AppUsageCollector.hasUsageAccess(context),
                                range = selectedRange
                            )
                        )
                    }

                    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                refreshSignal++
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    LaunchedEffect(installedApps, selectedRange, refreshSignal) {
                        isLoadingUsage = true
                        val collected = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.example.usage.AppUsageCollector.collectSnapshot(
                                context = context,
                                installedApps = installedApps,
                                range = selectedRange
                            )
                        }
                        usageSnapshot = collected
                        isLoadingUsage = false
                    }

                    com.example.ui.usage.AppUsageDashboardScreen(
                        snapshot = usageSnapshot,
                        isLoading = isLoadingUsage,
                        selectedRange = selectedRange,
                        onSelectRange = { selectedRange = it },
                        onRefresh = {
                            viewModel.refreshInstalledApps()
                            refreshSignal++
                        },
                        onOpenUsageAccessSettings = {
                            val intent = com.example.usage.AppUsageCollector.buildUsageAccessSettingsIntent(context)
                            if (intent != null) {
                                runCatching { context.startActivity(intent) }
                                    .onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.app_usage_no_settings_fallback),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            } else {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.app_usage_no_settings_fallback),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onOpenApp = { app ->
                            viewModel.launchInstalledApp(app)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_DEVICE_MANAGER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    val historyStore = remember(context) { com.example.devices.DeviceConnectionHistoryStore(context) }
                    var refreshSignal by remember { mutableStateOf(0) }
                    var usbDevices by remember { mutableStateOf<List<com.example.devices.SmartUsbDeviceInfo>>(emptyList()) }
                    var cameraInfo by remember { mutableStateOf(false to 0) }
                    var deviceHistory by remember { mutableStateOf(historyStore.readHistory()) }
                    var hasCapturedBaseline by remember { mutableStateOf(false) }
                    var prevBtAddr by remember { mutableStateOf<String?>(null) }
                    var prevBtName by remember { mutableStateOf<String?>(null) }
                    var prevUsbIds by remember { mutableStateOf<Set<String>>(emptySet()) }
                    var prevUsbLabels by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
                    var refreshedAtMs by remember { mutableStateOf(0L) }

                    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                                viewModel.connectivity.refreshPermissionsAndSnapshots()
                                refreshSignal++
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    LaunchedEffect(refreshSignal, bluetoothState.connectedDevice?.address) {
                        val (scannedUsb, scannedCam) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.example.devices.SmartDeviceInspector.inspectUsbDevices(context) to
                                com.example.devices.SmartDeviceInspector.inspectCameraHardware(context)
                        }
                        val nowMs = System.currentTimeMillis()
                        if (hasCapturedBaseline) {
                            val newEvents = com.example.devices.DeviceTransitionDetector.detectTransitions(
                                previousBtAddress = prevBtAddr,
                                previousBtName = prevBtName,
                                currentBt = bluetoothState,
                                previousUsbIds = prevUsbIds,
                                previousUsbLabels = prevUsbLabels,
                                currentUsb = scannedUsb,
                                nowMs = nowMs
                            )
                            if (newEvents.isNotEmpty()) {
                                deviceHistory = historyStore.appendEvents(newEvents)
                            }
                        }
                        hasCapturedBaseline = true
                        prevBtAddr = bluetoothState.connectedDevice?.address
                        prevBtName = bluetoothState.connectedDevice?.displayName
                        prevUsbIds = scannedUsb.map { it.id }.toSet()
                        prevUsbLabels = scannedUsb.associate { it.id to it.label }
                        usbDevices = scannedUsb
                        cameraInfo = scannedCam
                        refreshedAtMs = nowMs
                    }

                    val snapshot = remember(bluetoothState, usbDevices, cameraInfo, deviceHistory, refreshedAtMs) {
                        com.example.devices.SmartDeviceSnapshot(
                            bluetoothState = bluetoothState,
                            usbDevices = usbDevices,
                            hasCameraHardware = cameraInfo.first,
                            externalCameraCount = cameraInfo.second,
                            history = deviceHistory,
                            refreshedAtMs = refreshedAtMs
                        )
                    }

                    com.example.ui.devices.SmartDeviceManagerScreen(
                        snapshot = snapshot,
                        onRefresh = {
                            viewModel.connectivity.refreshPermissionsAndSnapshots()
                            refreshSignal++
                        },
                        onBack = { navController.popBackStack() },
                        onOpenConnectivityCentre = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onOpenUsbFileCentre = {
                            navController.navigateSingleTop(ROUTE_USB_FILE_CENTRE)
                        },
                        onOpenParkingCentre = {
                            navController.navigateSingleTop(ROUTE_PARKING_CENTRE)
                        },
                        onOpenSystemBluetoothSettings = {
                            viewModel.openBluetoothSettings()
                        },
                        onOpenSystemWifiSettings = {
                            val intent = com.example.devices.SmartDeviceInspector.buildSettingsIntent(
                                context = context,
                                action = android.provider.Settings.ACTION_WIFI_SETTINGS
                            )
                            if (intent != null) {
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        onRequestBluetoothPermissions = {
                            connectivityPermissionsLauncher.launch(
                                viewModel.connectivity.requiredBluetoothPermissions().toTypedArray()
                            )
                        },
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
                        onConnectBluetooth = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.connectDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onDisconnectBluetooth = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.disconnectDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onPairBluetooth = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.pairDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onForgetBluetooth = { addr ->
                            viewModel.handleConnectivityResult(
                                result = viewModel.connectivity.forgetDevice(addr),
                                onNeedPermissions = { perms -> connectivityPermissionsLauncher.launch(perms.toTypedArray()) }
                            )
                        },
                        onClearHistory = {
                            historyStore.clearAll()
                            deviceHistory = emptyList()
                        },
                        onOpenWearableManager = {
                            navController.navigateSingleTop(ROUTE_WEARABLE_MANAGER)
                        }
                    )
                }

                composable(
                    route = ROUTE_RECENT_ACTIVITY,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.activity.RecentActivityCentreScreen(
                        config = preferences.recentActivityConfig,
                        installedApps = installedApps,
                        hasNotificationAccess = mediaState.hasNotificationAccess,
                        onReopenEntry = { entry ->
                            when (entry.type) {
                                com.example.activity.RecentActivityType.APP -> {
                                    viewModel.reopenRecentActivityApp(entry)
                                }
                                com.example.activity.RecentActivityType.SCREEN -> {
                                    if (entry.targetKey.isNotBlank()) {
                                        navController.navigateSingleTop(entry.targetKey)
                                    }
                                }
                                com.example.activity.RecentActivityType.MEDIA -> {
                                    if (entry.isUsbMedia) {
                                        navController.navigateSingleTop(ROUTE_USB_MUSIC)
                                    } else if (entry.targetKey.isNotBlank()) {
                                        viewModel.reopenRecentActivityApp(entry)
                                    } else {
                                        navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
                                    }
                                }
                            }
                        },
                        onRemoveEntry = { id -> viewModel.removeRecentActivityEntry(id) },
                        onClearHistory = { viewModel.clearRecentActivityHistory() },
                        onToggleHistoryEnabled = { enabled ->
                            viewModel.setRecentActivityHistoryEnabled(enabled)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_WALLPAPER_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val isWallpaperImporting by viewModel.isWallpaperImporting.collectAsStateWithLifecycle()
                    com.example.ui.wallpaper.WallpaperStudioScreen(
                        savedConfig = preferences.wallpaperStudioConfig,
                        isCurrentlyLightTheme = palette.isLightTheme,
                        isImporting = isWallpaperImporting,
                        onSaveConfig = { nextConfig -> viewModel.saveWallpaperStudioConfig(nextConfig) },
                        onImportImage = { uri, slot, onImported ->
                            viewModel.importWallpaperForSlot(uri, slot, onImported)
                        },
                        onRestoreDefaults = { viewModel.resetWallpaperStudioConfig() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_FUEL_FINDER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val fuelContext = LocalContext.current
                    com.example.ui.fuel.FuelStationFinderRoute(
                        onBack = { navController.popBackStack() },
                        onShowMessage = { msg ->
                            Toast.makeText(fuelContext, msg, Toast.LENGTH_LONG).show()
                        }
                    )
                }

                composable(
                    route = ROUTE_EMERGENCY_INFO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val emergencyBluetoothState by viewModel.connectivity.bluetoothState.collectAsStateWithLifecycle()
                    com.example.ui.emergency.EmergencyInfoRoute(
                        vehicleProfile = preferences.vehicleProfile,
                        bluetoothState = emergencyBluetoothState,
                        placeCallFn = { number, label -> viewModel.connectivity.placeCall(number, label) },
                        onOpenConnectivity = {
                            navController.navigateSingleTop(connectivityRoute(ConnectivitySection.BLUETOOTH))
                        },
                        onBack = { navController.popBackStack() },
                        onReturnToDashboard = {
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                        }
                    )
                }

                composable(
                    route = ROUTE_MUSIC_VISUALIZER,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.visualizer.MusicVisualizerStudioRoute(
                        usbMusicState = usbMusicState,
                        bluetoothState = bluetoothState,
                        externalMediaState = externalMediaState,
                        onNativePlayPause = { viewModel.usbMusicEngine.togglePlayPause() },
                        onNativePrevious = { viewModel.usbMusicEngine.skipPrevious() },
                        onNativeNext = { viewModel.usbMusicEngine.skipNext(userInitiated = true) },
                        onExternalPlayPause = { viewModel.onExternalMediaPlayPause() },
                        onExternalPrevious = { viewModel.onExternalMediaPrevious() },
                        onExternalNext = { viewModel.onExternalMediaNext() },
                        onOpenSoundStudio = { navController.navigateSingleTop(ROUTE_EQUALIZER) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_AMBIENT_SOUND_STUDIO,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    com.example.ui.ambient.AmbientSoundStudioRoute(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = ROUTE_LIQUID_GLASS_MEDIA,
                    enterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.enter(motionConfig) },
                    exitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.exit(motionConfig) },
                    popEnterTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popEnter(motionConfig) },
                    popExitTransition = { com.example.ui.motion.AutoDeckScreenTransitions.popExit(motionConfig) }
                ) {
                    val isNativeMediaActive = com.example.ui.dashboard.HomeMediaSourceResolver.isNativeUsbSourceActive(
                        externalMedia = externalMediaState,
                        usbPlayback = usbMusicState.playback
                    )
                    com.example.ui.media.LiquidGlassMediaCentreScreen(
                        systemStatus = systemStatus,
                        externalMediaState = externalMediaState,
                        usbMusicState = usbMusicState,
                        bluetoothState = bluetoothState,
                        equalizerState = equalizerState,
                        dockConfig = preferences.smartAppDockConfig,
                        installedApps = installedApps,
                        onBack = { navController.popBackStack() },
                        onOpenHome = {
                            navController.popBackStack(ROUTE_DASHBOARD, inclusive = false)
                        },
                        onOpenSoundStudio = { navController.navigateSingleTop(ROUTE_EQUALIZER) },
                        onOpenVisualizer = { navController.navigateSingleTop(ROUTE_MUSIC_VISUALIZER) },
                        onOpenMusicSources = { navController.navigateSingleTop(ROUTE_MUSIC_SOURCE) },
                        onOpenNotificationAccessSettings = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        onOpenDockCustomizer = { showDockCustomizer = true },
                        onOpenDockAppPicker = { showDockAppPicker = true },
                        onUpdateDockConfig = { next -> viewModel.saveSmartAppDockConfig(next) },
                        onLaunchDockApp = { dockItem -> viewModel.launchSmartDockApp(dockItem) },
                        onLaunchAndroidAuto = { viewModel.launchShortcut(ShortcutSlot.ANDROID_AUTO) },
                        onLaunchAppleCarPlay = { viewModel.launchShortcut(ShortcutSlot.APPLE_CARPLAY) },
                        onSelectExternalSession = { pkg -> viewModel.selectExternalMediaSession(pkg) },
                        onPlayPause = {
                            if (isNativeMediaActive) {
                                viewModel.usbMusicEngine.togglePlayPause()
                            } else {
                                viewModel.onMediaPlayPause()
                            }
                        },
                        onPrevious = {
                            if (isNativeMediaActive) {
                                viewModel.usbMusicEngine.skipPrevious()
                            } else {
                                viewModel.onMediaPrevious()
                            }
                        },
                        onNext = {
                            if (isNativeMediaActive) {
                                viewModel.usbMusicEngine.skipNext(userInitiated = true)
                            } else {
                                viewModel.onMediaNext()
                            }
                        },
                        onSeekTo = { posMs ->
                            if (isNativeMediaActive) {
                                viewModel.usbMusicEngine.seekTo(posMs)
                            } else {
                                viewModel.onMediaSeekTo(posMs)
                            }
                        },
                        onToggleShuffle = {
                            if (isNativeMediaActive) {
                                viewModel.usbMusicEngine.toggleShuffle()
                            } else {
                                viewModel.onMediaToggleShuffle()
                            }
                        },
                        onCycleRepeat = {
                            if (isNativeMediaActive) {
                                viewModel.usbMusicEngine.cycleRepeatMode()
                            } else {
                                viewModel.onMediaCycleRepeat()
                            }
                        },
                        onToggleFavourite = { trackId -> viewModel.usbMusicEngine.toggleFavourite(trackId) },
                        onPlayNativeTrack = { track, queue ->
                            viewModel.usbMusicEngine.playTrack(track, queue)
                        }
                    )
                }
            }
                }
            }
            }
        }

        // Full-screen Dynamic Clock Screensaver (only active during Stage 4 Home)
        AnimatedVisibility(
            visible = isAmbientModeActive && startupState is StartupSequenceState.Home,
            enter = fadeIn(animationSpec = tween(360)),
            exit = fadeOut(animationSpec = tween(260))
        ) {
            val vehicleProfile = preferences.vehicleProfile
            val vehicleLabel = if (vehicleProfile.isConfigured) {
                listOfNotNull(
                    vehicleProfile.manufacturingYear.takeIf { it.isNotBlank() },
                    vehicleProfile.manufacturer.takeIf { it.isNotBlank() },
                    vehicleProfile.model.takeIf { it.isNotBlank() }
                ).joinToString(" ")
            } else {
                ""
            }
            val ambientWidgetWeather by viewModel.widgetWeather.collectAsStateWithLifecycle()
            AmbientModeOverlay(
                systemStatus = systemStatus,
                onBackToHome = { viewModel.exitAmbientMode() },
                voiceCommandsEnabled = preferences.voiceCommandsEnabled,
                onVoiceMicClick = { activateVoiceRecognition(false) },
                clockStyle = preferences.screensaverClockStyle,
                themeMode = preferences.screensaverThemeMode,
                tapToExitEnabled = preferences.screensaverTapToExit,
                showSeconds = preferences.screensaverShowSeconds,
                vehicleLabel = vehicleLabel,
                onSelectClockStyle = { viewModel.setScreensaverClockStyle(it) },
                onToggleThemeMode = {
                    viewModel.toggleScreensaverDarkBeigeTheme(isAppLightTheme = palette.isLightTheme)
                },
                clockGalleryConfig = preferences.clockGalleryConfig,
                weatherSnapshot = ambientWidgetWeather,
                studioConfig = preferences.screensaverStudioConfig,
                onOpenScreensaverStudio = {
                    viewModel.exitAmbientMode()
                    navController.navigateSingleTop(ROUTE_SCREENSAVER_STUDIO)
                }
            )
        }

        // Compact right-edge Smart Notification Panel (never interrupts startup or Ambient Mode)
        SmartNotificationPanelOverlay(
            visible = showNotificationPanel &&
                preferences.notificationPanelEnabled &&
                !preferences.valetModeConfig.isEnabled &&
                startupState is StartupSequenceState.Home &&
                !isAmbientModeActive,
            state = smartNotifications,
            installedApps = installedApps,
            onDismiss = { showNotificationPanel = false },
            onClearOne = { key -> viewModel.dismissNotification(key) },
            onClearAll = { viewModel.dismissAllNotifications() },
            onToggleHideSensitive = { hide -> viewModel.setHideSensitiveNotificationPreviews(hide) },
            onUpdateAppFilter = { allowAll, pkgs -> viewModel.setNotificationAppFilter(allowAll, pkgs) },
            onOpenNotificationAccessSettings = { viewModel.openNotificationAccessSettings() },
            systemStatus = systemStatus,
            brightnessState = brightnessState,
            volumeState = volumeState,
            usbStorageCount = usbMusicState.detectedVolumes
                .count { it.isRemovableUsb && it.isMounted }
                .coerceAtLeast(usbMusicState.storageRoots.count { it.isAvailable }),
            mediaState = mediaState,
            onBrightnessPercentChange = { pct -> viewModel.setScreenBrightnessPercent(pct, activity) },
            onRequestWriteSettings = { viewModel.openWriteSettingsPermission() },
            onToggleWifiClick = { viewModel.toggleWifiQuickControl() },
            onOpenHotspotSettingsClick = { viewModel.openHotspotSettings() },
            onOpenBluetoothSettingsClick = { viewModel.openBluetoothSettings() },
            onVolumePercentChange = { pct -> viewModel.onVolumePercentChange(pct) },
            onToggleVolumeMute = { viewModel.onToggleVolumeMute() },
            onMediaPlayPause = { viewModel.onMediaPlayPause() },
            onMediaNext = { viewModel.onMediaNext() },
            onOpenMusicSources = {
                showNotificationPanel = false
                navController.navigateSingleTop(ROUTE_MUSIC_SOURCE)
            },
            onToggleCategoryEnabled = { cat, enabled ->
                viewModel.setNotificationCategoryEnabled(cat, enabled)
            },
            onClearHistory = { viewModel.clearNotificationHistory() },
            onRequestPostNotificationsPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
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

        // Visible in-launcher Document Expiry Reminder Overlay (works even if OS notifications are blocked)
        val shouldShowExpiryOverlay =
            startupState is StartupSequenceState.Home &&
                !preferences.valetModeConfig.isEnabled &&
                !isAmbientModeActive &&
                !isVideoFullscreen &&
                vehicleOnboardingMode == VehicleOnboardingMode.NONE &&
                !showNotificationPanel &&
                currentRoute != ROUTE_DOCUMENT_CENTRE &&
                currentRoute != ROUTE_DRIVING_REMINDERS &&
                currentRoute != ROUTE_GLOBAL_SEARCH &&
                !com.example.reminders.DrivingReminderSafetyPolicy.shouldSuppressInteractiveAlert(
                    isVehicleMoving = globalDrivingSafety.isVehicleMoving,
                    suppressWhileMovingEnabled = preferences.drivingReminderCentreConfig.suppressInteractiveAlertsWhileMoving
                ) &&
                smartReminderSnapshot.inAppAlertItems.isNotEmpty()

        VehicleExpiryAlertOverlay(
            alerts = smartReminderSnapshot.inAppAlertItems,
            visible = shouldShowExpiryOverlay,
            hasNotificationPermission = smartReminderSnapshot.hasNotificationPermission,
            notificationsBlockedBySystem = smartReminderSnapshot.notificationsBlockedBySystem,
            onViewDocument = {
                showNotificationPanel = false
                viewModel.exitAmbientMode()
                navController.navigateSingleTop(ROUTE_DOCUMENT_CENTRE)
            },
            onRemindMeLater = { alert ->
                viewModel.snoozeDocumentReminder(alert.documentId)
            },
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onOpenNotificationSettings = {
                runCatching {
                    val settingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                    } else {
                        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = android.net.Uri.fromParts("package", context.packageName, null)
                        }
                    }
                    settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(settingsIntent)
                }
            }
        )

        // Full-screen Valet Mode Activated privacy shield (blocks dashboard/notifications/expiry bypasses)
        AnimatedVisibility(
            visible = preferences.valetModeConfig.isEnabled &&
                startupState is StartupSequenceState.Home,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(200))
        ) {
            ValetModeActivatedOverlay(
                config = preferences.valetModeConfig,
                onAttemptExit = { credential -> viewModel.attemptExitValetMode(credential) },
                onAttemptRecovery = { code -> viewModel.attemptValetRecovery(code) }
            )
        }

        val startupTransitionStyle = preferences.startupExperienceConfig.dashboardTransitionStyle
        val startupExitTransition = when (startupTransitionStyle) {
            com.example.startup.StartupDashboardTransitionStyle.SMOOTH_FADE ->
                fadeOut(animationSpec = tween(startupTransitionStyle.durationMs))
            com.example.startup.StartupDashboardTransitionStyle.SCALE_SETTLE ->
                fadeOut(animationSpec = tween(startupTransitionStyle.durationMs)) +
                    scaleOut(targetScale = 0.94f, animationSpec = tween(startupTransitionStyle.durationMs))
            com.example.startup.StartupDashboardTransitionStyle.SLIDE_UP ->
                fadeOut(animationSpec = tween(startupTransitionStyle.durationMs)) +
                    slideOutVertically(
                        targetOffsetY = { -it / 10 },
                        animationSpec = tween(startupTransitionStyle.durationMs)
                    )
            com.example.startup.StartupDashboardTransitionStyle.INSTANT ->
                fadeOut(animationSpec = tween(0))
        }
        val stage1EnterMs = if (preferences.startupExperienceConfig.effectivePlaybackMode ==
            com.example.startup.StartupAnimationPlaybackMode.DISABLED
        ) 0 else 220

        // STAGE 1 — HYUNDAI WELCOME SCREEN (strictly separate from Stage 2 & Stage 3)
        AnimatedVisibility(
            visible = startupState is StartupSequenceState.HyundaiWelcome,
            enter = fadeIn(animationSpec = tween(stage1EnterMs)),
            exit = startupExitTransition
        ) {
            val stage1 = startupState as? StartupSequenceState.HyundaiWelcome
            if (stage1 != null) {
                HyundaiWelcomeOverlay(
                    driverName = stage1.driverName,
                    sequenceId = stage1.sequenceId,
                    onContinueEarly = { viewModel.onHyundaiWelcomeContinueEarly() },
                    onSkipStartup = { viewModel.skipStartupToHome() },
                    config = stage1.startupConfig
                )
            }
        }

        // STAGE 2 — EXISTING WELCOME ANIMATION (plays completely before Stage 3)
        AnimatedVisibility(
            visible = startupState is StartupSequenceState.WelcomeAnimation,
            enter = fadeIn(animationSpec = tween(180)),
            exit = startupExitTransition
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
            enter = fadeIn(animationSpec = tween(240)),
            exit = startupExitTransition
        ) {
            val stage3 = startupState as? StartupSequenceState.SafetyReminder
            if (stage3 != null) {
                SafetyReminderOverlay(
                    isVoiceReading = stage3.isSpeakingAloud,
                    onContinueToHome = { viewModel.onSafetyReminderContinueToHome() },
                    customNote = stage3.customSafetyNote
                )
            }
        }

        // First-Time Vehicle Registration Onboarding OR Settings Vehicle Profile Editor
        AnimatedVisibility(
            visible = vehicleOnboardingMode != VehicleOnboardingMode.NONE,
            enter = fadeIn(animationSpec = tween(240)),
            exit = fadeOut(animationSpec = tween(220))
        ) {
            val isEditMode = vehicleOnboardingMode == VehicleOnboardingMode.EDIT_EXISTING
            val seedProfile = remember(vehicleOnboardingMode, preferences.vehicleProfile) {
                if (isEditMode) {
                    preferences.vehicleProfile
                } else {
                    preferences.vehicleProfile
                }
            }
            VehicleOnboardingScreen(
                initialProfile = seedProfile,
                isEditMode = isEditMode,
                onSaveProfile = { savedProfile ->
                    viewModel.saveVehicleProfile(savedProfile)
                },
                onDismissEdit = {
                    viewModel.dismissVehicleProfileEditor()
                }
            )
        }

        if (showDockCustomizer) {
            com.example.ui.dock.SmartAppDockCustomizerDialog(
                config = preferences.smartAppDockConfig,
                installedApps = installedApps,
                maxWidthDp = dockViewportWidthDp,
                onUpdateConfig = { next -> viewModel.saveSmartAppDockConfig(next) },
                onOpenAppPicker = { showDockAppPicker = true },
                onResetDefaults = { viewModel.resetSmartAppDockDefaults() },
                onDismiss = { showDockCustomizer = false }
            )
        }

        if (showDockAppPicker) {
            com.example.ui.dock.SmartAppDockPickerDialog(
                config = preferences.smartAppDockConfig,
                installedApps = installedApps,
                onToggleApp = { app -> viewModel.toggleAppInSmartDock(app) },
                onRefreshApps = { viewModel.refreshInstalledApps() },
                onDismiss = { showDockAppPicker = false }
            )
        }
    }
}

private fun NavHostController.navigateSingleTop(route: String) {
    navigate(route) {
        launchSingleTop = true
        restoreState = true
    }
}
