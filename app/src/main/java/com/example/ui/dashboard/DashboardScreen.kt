package com.example.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import android.net.Uri
import com.example.data.CustomDocumentCreationSubmission
import com.example.data.DocumentAttachmentImportResult
import com.example.data.DocumentRenewalSubmission
import com.example.data.VehicleProfile
import com.example.launcher.HomePage2TileId
import com.example.launcher.InstalledApp
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.UsbMusicPlaybackState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.components.AutoDeck2Header
import com.example.ui.components.LocalAutoDeckSosTrigger
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.components.OemAndroidAutoEmblem
import com.example.ui.components.OemAppleCarPlayEmblem
import com.example.ui.components.OemPanelCard
import com.example.ui.components.OemPhoneEmblem
import com.example.ui.components.OemRadioEmblem
import com.example.ui.components.VolumePopupOverlay
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.music.MusicPlayerStudioDialog
import com.example.ui.music.NowPlayingMiniPlayerBar
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.ClockGalleryConfig
import com.example.ui.widgets.ClockGalleryDialog
import com.example.ui.widgets.ClockStudioDialog
import com.example.ui.widgets.WidgetDashboardActions
import com.example.ui.widgets.WidgetDashboardDataSnapshot
import com.example.ui.widgets.WidgetDashboardScreen
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.ClockMusicSlotMode
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.SmartStackConfig
import com.example.widgets.WidgetClockMusicPolicy
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * AutoDeck 2.0 Four-Page Swipe Home Screen:
 * - Header: Live Time | Live Date | Power, Phone, Wi-Fi, Bluetooth, Hamburger Menu
 * - Page 1 (Home): Music | Android Auto | Apple CarPlay | Radio | Phone (preserved unchanged)
 * - Page 2 (My Creta 3D Studio): Coming Soon placeholder (no fake 3D viewer or controls)
 * - Page 3 (Additional Apps): 6 vertical portrait cards matching Page 1's card design
 * - Page 4 (Car Information): Vehicle Details + Insurance/PUC/Fitness/Custom Document Management
 * - Page Indicator Dots: Smooth animated 4-dot indicator supporting swipe and tap navigation
 * - Bottom section: Voice Mic, Compass, Notifications | Centered slogan | Equalizer & Volume
 */
@Composable
fun DashboardScreen(
    systemStatus: SystemStatusState,
    mediaState: MediaUiState,
    volumeState: VolumeUiState,
    androidAutoSubLabel: String?,
    radioSubLabel: String?,
    phoneSubLabel: String?,
    appleCarPlaySubLabel: String? = null,
    onPowerClick: () -> Unit,
    onHeaderBluetoothClick: () -> Unit,
    onHeaderMenuClick: () -> Unit,
    onMediaHeaderClick: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onAndroidAutoClick: () -> Unit,
    onRadioClick: () -> Unit,
    onPhoneClick: () -> Unit,
    onAppleCarPlayClick: () -> Unit = {},
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onRefreshVolume: () -> Unit,
    voiceCommandsEnabled: Boolean = true,
    isVoiceListening: Boolean = false,
    onVoiceMicClick: () -> Unit = {},
    onCompassClick: () -> Unit = {},
    notificationPanelEnabled: Boolean = true,
    notificationCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    isEqualizerActive: Boolean = false,
    onEqualizerClick: () -> Unit = {},
    resolvePage2InstalledApp: (HomePage2TileId) -> InstalledApp? = { null },
    onPage2TileClick: (HomePage2TileId) -> Unit = {},
    usbMusicPlayback: UsbMusicPlaybackState = UsbMusicPlaybackState(),
    onOpenMusicSources: () -> Unit = onMediaHeaderClick,
    onOpenUsbMusicPlayer: () -> Unit = onMediaHeaderClick,
    onMiniPlayerPlayPause: () -> Unit = onMediaPlayPause,
    onMiniPlayerNext: () -> Unit = onMediaNext,
    onDriveModeClick: (() -> Unit)? = null,
    homeReturnTrigger: Int = 0,
    vehicleProfile: VehicleProfile = VehicleProfile(),
    onOpenVehicleCare: () -> Unit = {},
    onOpenVehicleMaintenance: () -> Unit = onOpenVehicleCare,
    onOpenDocumentCentre: () -> Unit = onOpenVehicleCare,
    onEditVehicleProfile: () -> Unit = onOpenVehicleCare,
    onOpenBudgetDashboard: () -> Unit = onOpenVehicleCare,
    onOpenMileageStudio: () -> Unit = onOpenVehicleCare,
    onOpenExpiryReminderSettings: () -> Unit = onHeaderMenuClick,
    onRenewOrUpdateDocument: (DocumentRenewalSubmission) -> Unit = {},
    onAddCustomDocument: (CustomDocumentCreationSubmission) -> Unit = {},
    onImportDocumentAttachment: suspend (Uri) -> DocumentAttachmentImportResult = {
        DocumentAttachmentImportResult.Error("Attachment storage unavailable")
    },
    onSetDocumentReminderDays: (documentId: String, daysBefore: Int?) -> Unit = { _, _ -> },
    onWidgetsClick: (() -> Unit)? = null,
    onOpenSplitScreen: (() -> Unit)? = null,
    onOpenWidgetStudio: (() -> Unit)? = null,
    onOpenDrivingModes: (() -> Unit)? = null,
    activeDrivingModeLabel: String = "",
    onOpenJourneyJournal: (() -> Unit)? = null,
    onOpenAmbientStudio: (() -> Unit)? = null,
    onOpenUsbFileCentre: (() -> Unit)? = null,
    onOpenAutomationStudio: (() -> Unit)? = null,
    onOpenLayoutSwitcher: (() -> Unit)? = null,
    onOpenParkingMemory: (() -> Unit)? = null,
    onOpenPhotoGallery: (() -> Unit)? = null,
    onOpenMediaLibrary: (() -> Unit)? = null,
    onOpenStartupStudio: (() -> Unit)? = null,
    onOpenThemeGallery: (() -> Unit)? = null,
    onOpenPerformanceCentre: (() -> Unit)? = null,
    onOpenPermissionCentre: (() -> Unit)? = null,
    onOpenBackupCentre: (() -> Unit)? = null,
    onOpenDisplayCalibration: (() -> Unit)? = null,
    onOpenUpdateCentre: (() -> Unit)? = null,
    onOpenVoiceCustomizer: (() -> Unit)? = null,
    onOpenPassengerMode: (() -> Unit)? = null,
    onOpenDrivingReminders: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    onOpenAppUsageDashboard: (() -> Unit)? = null,
    onOpenDeviceManager: (() -> Unit)? = null,
    onOpenWearableManager: (() -> Unit)? = null,
    onOpenDriverProfiles: (() -> Unit)? = null,
    onOpenDashboardStudio: (() -> Unit)? = null,
    onOpenWeatherCentre: (() -> Unit)? = null,
    dashboardStudioConfig: com.example.ui.dashboardstudio.DashboardStudioConfig =
        com.example.ui.dashboardstudio.DashboardStudioOperations.defaultConfig(),
    mileageRecords: List<com.example.data.FuelMileageRecord> = emptyList(),
    primaryWidgetMode: ClockMusicSlotMode = ClockMusicSlotMode.CLOCK,
    clockMusicPolicy: WidgetClockMusicPolicy = WidgetClockMusicPolicy(),
    analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    musicPlayerCustomization: MusicPlayerCustomization = MusicPlayerCustomization(),
    homePage1Layout: HomePage1LayoutConfig = HomePage1LayoutConfig(),
    onManualPrimaryWidgetToggle: (ClockMusicSlotMode) -> Unit = {},
    onUpdateClockMusicPolicy: (WidgetClockMusicPolicy) -> Unit = {},
    onUpdateAnalogClockStyleConfig: (AnalogClockStyleConfig) -> Unit = {},
    onUpdateClockGalleryConfig: (ClockGalleryConfig) -> Unit = {},
    onUpdateMusicPlayerCustomization: (MusicPlayerCustomization) -> Unit = {},
    onUpdateHomePage1Layout: (HomePage1LayoutConfig) -> Unit = {},
    onResetHomePage1Layout: () -> Unit = {},
    currentThemeId: com.example.ui.theme.AutoDeckThemeId = com.example.ui.theme.AutoDeckThemeId.ORIGINAL_PURPLE,
    brightnessState: com.example.system.BrightnessUiState = com.example.system.BrightnessUiState(),
    onBrightnessChange: (Int) -> Unit = {},
    onRequestWriteSettings: () -> Unit = {},
    onToggleWifiQuickControl: () -> Unit = {},
    onOpenHotspotSettings: () -> Unit = {},
    onToggleDayNightTheme: (() -> Unit)? = null,
    onSelectObsidianTheme: (() -> Unit)? = null,
    onSelectTheme: ((com.example.ui.theme.AutoDeckThemeId) -> Unit)? = null,
    activeDrivingModeId: com.example.drivemode.DrivingModeId = com.example.drivemode.DrivingModeId.NORMAL,
    onSelectDrivingMode: ((com.example.drivemode.DrivingModeId) -> Unit)? = null,
    screensaverStatusLabel: String = "Tap to start",
    onOpenDisplaySettings: (() -> Unit)? = null,
    onOpenSoundSettings: (() -> Unit)? = null,
    onOpenSystemBluetoothSettings: (() -> Unit)? = null,
    onOpenMapsShortcut: (() -> Unit)? = null,
    onOpenShortcutManager: (() -> Unit)? = null,
    onOpenScreensaverStudio: (() -> Unit)? = null,
    smartShortcutConfig: com.example.launcher.SmartShortcutManagerConfig = com.example.launcher.SmartShortcutManagerConfig(),
    installedApps: List<com.example.launcher.InstalledApp> = emptyList(),
    onLaunchManagedShortcut: ((com.example.launcher.ManagedShortcut) -> Unit)? = null,
    onOpenAutoDeckSettings: () -> Unit = onOpenExpiryReminderSettings,
    onOpenAndroidSettings: (() -> Unit)? = null,
    widgetDashboardPlacements: List<DashboardWidgetPlacement> = WidgetStorageCodec.defaultLayout(),
    widgetDashboardThemeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    widgetDashboardData: WidgetDashboardDataSnapshot? = null,
    widgetDashboardActions: WidgetDashboardActions = WidgetDashboardActions(),
    onAddDashboardWidget: (AutoDeckWidgetType, WidgetSpanSize) -> Unit = { _, _ -> },
    onRemoveDashboardWidget: (String) -> Unit = {},
    onMoveDashboardWidget: (String, Int) -> Unit = { _, _ -> },
    onCycleDashboardWidgetSize: (String) -> Unit = {},
    onSelectWidgetThemeMode: (WidgetThemeMode) -> Unit = {},
    onResetWidgetLayout: () -> Unit = {},
    onReplaceDashboardWidget: (String, AutoDeckWidgetType) -> Unit = { _, _ -> },
    onSaveWidgetLayout: (List<DashboardWidgetPlacement>) -> Unit = {},
    onSaveSmartStackConfig: (SmartStackConfig) -> Unit = {},
    onEmergencySosClick: (() -> Unit)? = LocalAutoDeckSosTrigger.current,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var showVolumePopup by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var showWidgetSettingsDialog by remember { mutableStateOf(false) }
    var showClockStudioDialog by remember { mutableStateOf(false) }
    var showClockGalleryDialog by remember { mutableStateOf(false) }
    var showMusicStudioDialog by remember { mutableStateOf(false) }
    var isHomeEditMode by remember { mutableStateOf(false) }
    var isWidgetPageEditing by remember { mutableStateOf(false) }
    var draftPage1Layout by remember(homePage1Layout) { mutableStateOf(homePage1Layout.sanitized()) }
    var selectedEditCard by remember { mutableStateOf<HomePage1CardId?>(null) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var draggingCard by remember { mutableStateOf<HomePage1CardId?>(null) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })

    LaunchedEffect(homeReturnTrigger) {
        if (homeReturnTrigger > 0) {
            showVolumePopup = false
            if (pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        showVolumePopup = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
    ) {
        ThemeDecorativeBackground(palette = palette)

        val isCompactHeight = maxHeight < 460.dp
        val isCompactWidth = maxWidth < 760.dp
        val outerHorizontalPad = if (isCompactWidth) 14.dp else 20.dp
        val cardGap = when {
            maxWidth < 760.dp -> 10.dp
            maxWidth < 960.dp -> 12.dp
            else -> 14.dp
        }

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // HEADER matching IMAGE 1
            AutoDeck2Header(
                systemStatus = systemStatus,
                horizontalPadding = outerHorizontalPad,
                isCompactHeight = isCompactHeight,
                onPowerClick = {
                    showVolumePopup = false
                    onPowerClick()
                },
                onBluetoothClick = onHeaderBluetoothClick,
                onMenuClick = {
                    showVolumePopup = false
                    onHeaderMenuClick()
                },
                onDriveModeClick = onDriveModeClick?.let { callback ->
                    {
                        showVolumePopup = false
                        callback()
                    }
                },
                onWidgetsClick = onWidgetsClick?.let { callback ->
                    {
                        showVolumePopup = false
                        showQuickSettings = false
                        callback()
                    }
                },
                onQuickSettingsClick = if (onToggleDayNightTheme != null || onOpenAndroidSettings != null) {
                    {
                        showVolumePopup = false
                        showQuickSettings = !showQuickSettings
                    }
                } else {
                    null
                },
                onSearchClick = onOpenSearch?.let { callback ->
                    {
                        showVolumePopup = false
                        showQuickSettings = false
                        callback()
                    }
                },
                onSosClick = onEmergencySosClick?.let { callback ->
                    {
                        showVolumePopup = false
                        showQuickSettings = false
                        callback()
                    }
                }
            )

            // FIVE-PAGE SWIPEABLE HOME AREA
            // Page 0: Main Home Screen (Live Analog Clock↔Music | Android Auto | Apple CarPlay | Radio | Phone)
            // Page 1: Widget Dashboard (swipe LEFT from Home -> Live Widgets + Smart Stack + EDIT WIDGETS Gallery)
            // Page 2: My Creta 3D Studio (Coming Soon placeholder — paused)
            // Page 3: Additional Apps (6 vertical OEM cards)
            // Page 4: Car Information (Vehicle details + Document management)
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isHomeEditMode && !isWidgetPageEditing,
                beyondViewportPageCount = 0,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapPositionalThreshold = 0.35f
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("home_horizontal_pager")
            ) { pageIndex ->
                val pageOffset = abs(
                    (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                ).coerceIn(0f, 1f)
                val pageScale = 1f - (pageOffset * 0.03f)
                val pageAlpha = 1f - (pageOffset * 0.22f)

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pageScale
                            scaleY = pageScale
                            alpha = pageAlpha
                        }
                        .padding(
                            horizontal = outerHorizontalPad,
                            vertical = if (isCompactHeight) 4.dp else 8.dp
                        )
                ) {
                    if (pageIndex == 0) {
                        if (dashboardStudioConfig.isEnabled && !isHomeEditMode) {
                            val studioSnapshot = remember(
                                systemStatus,
                                volumeState,
                                mediaState,
                                vehicleProfile,
                                widgetDashboardData?.weather,
                                mileageRecords,
                                currentThemeId
                            ) {
                                com.example.ui.dashboardstudio.DashboardStudioLiveSnapshot(
                                    systemStatus = systemStatus,
                                    volumeState = volumeState,
                                    mediaState = mediaState,
                                    vehicleProfile = vehicleProfile,
                                    weatherSnapshot = widgetDashboardData?.weather ?: com.example.widgets.WidgetWeatherSnapshot(),
                                    mileageRecords = mileageRecords,
                                    isDarkTheme = !com.example.ui.theme.AutoDeckThemeEngine.resolvePalette(currentThemeId).isLightTheme
                                )
                            }
                            val studioActions = remember(
                                onOpenMusicSources,
                                onMediaPlayPause,
                                onMediaPrevious,
                                onMediaNext,
                                onOpenVehicleCare,
                                onHeaderBluetoothClick,
                                onAndroidAutoClick,
                                onAppleCarPlayClick,
                                onRadioClick,
                                onPhoneClick,
                                onOpenMapsShortcut,
                                onHeaderMenuClick,
                                onToggleWifiQuickControl,
                                onToggleVolumeMute,
                                onToggleDayNightTheme,
                                onOpenMileageStudio,
                                onOpenDrivingReminders,
                                onOpenWeatherCentre,
                                widgetDashboardActions.onRefreshWeather
                            ) {
                                com.example.ui.dashboardstudio.DashboardStudioWidgetActions(
                                    onOpenClockGallery = { showClockGalleryDialog = true },
                                    onOpenMusic = onOpenMusicSources,
                                    onPlayPause = onMediaPlayPause,
                                    onPreviousTrack = onMediaPrevious,
                                    onNextTrack = onMediaNext,
                                    onOpenVehicleCare = onOpenVehicleCare,
                                    onOpenConnectivity = onHeaderBluetoothClick,
                                    onOpenWeather = { onOpenWeatherCentre?.invoke() ?: widgetDashboardActions.onRefreshWeather() },
                                    onAndroidAuto = onAndroidAutoClick,
                                    onAppleCarPlay = onAppleCarPlayClick,
                                    onRadio = onRadioClick,
                                    onPhone = onPhoneClick,
                                    onMaps = { onOpenMapsShortcut?.invoke() },
                                    onApps = onHeaderMenuClick,
                                    onToggleWifi = onToggleWifiQuickControl,
                                    onToggleMute = onToggleVolumeMute,
                                    onToggleDayNight = { onToggleDayNightTheme?.invoke() },
                                    onOpenMileage = onOpenMileageStudio,
                                    onOpenReminders = { onOpenDrivingReminders?.invoke() }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("home_page1_container")
                            ) {
                                com.example.ui.dashboardstudio.DashboardStudioAdaptiveGrid(
                                    config = dashboardStudioConfig,
                                    snapshot = studioSnapshot,
                                    actions = studioActions,
                                    isPreview = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                        val contentWidth = maxWidth
                        val contentHeight = maxHeight
                        val activeLayout = if (isHomeEditMode) draftPage1Layout else homePage1Layout.sanitized()
                        val visibleCards = activeLayout.visibleCards()
                        val effectivePrimaryMode = when (activeLayout.primaryWidgetMode) {
                            HomePrimaryWidgetMode.CLOCK_ONLY -> ClockMusicSlotMode.CLOCK
                            HomePrimaryWidgetMode.MUSIC_ONLY -> ClockMusicSlotMode.MUSIC
                            HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC -> primaryWidgetMode
                        }
                        val useSingleRow = contentWidth >= 680.dp

                        val secondaryWeightSum = (visibleCards.count { it != HomePage1CardId.PRIMARY_WIDGET }).coerceAtLeast(1)
                        val primaryWeight = activeLayout.primaryWidgetSize.weight
                        val remainingWeight = (1f - primaryWeight).coerceAtLeast(0.45f)
                        val secondaryWeight = remainingWeight / secondaryWeightSum.toFloat()

                        val reorderByDelta: (HomePage1CardId, Int) -> Unit = { cardId, delta ->
                            val order = draftPage1Layout.cardOrder.toMutableList()
                            val idx = order.indexOf(cardId)
                            if (idx >= 0) {
                                val target = (idx + delta).coerceIn(0, order.lastIndex)
                                if (target != idx) {
                                    val moved = order.removeAt(idx)
                                    order.add(target, moved)
                                    draftPage1Layout = draftPage1Layout.copy(cardOrder = order).sanitized()
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_page1_container"),
                            verticalArrangement = Arrangement.spacedBy(if (isHomeEditMode) 6.dp else 0.dp)
                        ) {
                            if (isHomeEditMode) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.panelElevated.copy(alpha = 0.94f))
                                        .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("home_edit_layout_toolbar"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Edit Layout",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.accent,
                                        maxLines = 1
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            playUiClick()
                                            draftPage1Layout = draftPage1Layout.copy(
                                                primaryWidgetSize = draftPage1Layout.primaryWidgetSize.next()
                                            )
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("home_edit_resize_primary")
                                    ) {
                                        Text("Size: ${draftPage1Layout.primaryWidgetSize.label}", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            playUiClick()
                                            val nextMode = when (draftPage1Layout.primaryWidgetMode) {
                                                HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC -> HomePrimaryWidgetMode.CLOCK_ONLY
                                                HomePrimaryWidgetMode.CLOCK_ONLY -> HomePrimaryWidgetMode.MUSIC_ONLY
                                                HomePrimaryWidgetMode.MUSIC_ONLY -> HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC
                                            }
                                            draftPage1Layout = draftPage1Layout.copy(primaryWidgetMode = nextMode)
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("home_edit_replace_primary")
                                    ) {
                                        Text(draftPage1Layout.primaryWidgetMode.label, maxLines = 1)
                                    }
                                    if (draftPage1Layout.hiddenCards.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                playUiClick()
                                                draftPage1Layout = draftPage1Layout.copy(hiddenCards = emptySet())
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("home_edit_restore_cards")
                                        ) {
                                            Text("Restore (${draftPage1Layout.hiddenCards.size})", maxLines = 1)
                                        }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    OutlinedButton(
                                        onClick = {
                                            playUiClick()
                                            draftPage1Layout = homePage1Layout.sanitized()
                                            selectedEditCard = null
                                            isHomeEditMode = false
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("home_edit_cancel_layout")
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            playUiClick()
                                            onUpdateHomePage1Layout(draftPage1Layout.sanitized())
                                            selectedEditCard = null
                                            isHomeEditMode = false
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("home_edit_save_layout")
                                    ) {
                                        Text("Save Layout")
                                    }
                                }
                            }

                            val cardsAreaHeight = if (isHomeEditMode) (contentHeight - 58.dp).coerceAtLeast(180.dp) else contentHeight

                            if (useSingleRow) {
                                val totalGaps = cardGap * (visibleCards.size - 1).coerceAtLeast(0)
                                val usableWidth = (contentWidth - totalGaps).coerceAtLeast(320.dp)
                                val primaryCardWidth = usableWidth * primaryWeight
                                val shortcutCardWidth = usableWidth * secondaryWeight
                                val tightPrimary = cardsAreaHeight < 300.dp || primaryCardWidth < 300.dp
                                val tightShortcut = cardsAreaHeight < 300.dp || shortcutCardWidth < 140.dp

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(cardGap)
                                ) {
                                    visibleCards.forEach { cardId ->
                                        val isPrimary = cardId == HomePage1CardId.PRIMARY_WIDGET
                                        val cardWeight = if (isPrimary) primaryWeight else secondaryWeight
                                        val isDragging = draggingCard == cardId
                                        val isSelected = isHomeEditMode && selectedEditCard == cardId

                                        Box(
                                            modifier = Modifier
                                                .weight(cardWeight)
                                                .fillMaxHeight()
                                                .zIndex(if (isDragging) 4f else 0f)
                                                .graphicsLayer {
                                                    if (isDragging) {
                                                        translationX = dragAccumX
                                                        scaleX = 1.03f
                                                        scaleY = 1.03f
                                                    }
                                                }
                                                .then(
                                                    if (isHomeEditMode) {
                                                        Modifier
                                                            .border(
                                                                BorderStroke(
                                                                    width = if (isSelected || isDragging) 2.2.dp else 1.dp,
                                                                    color = if (isSelected || isDragging) palette.accent else palette.accent.copy(alpha = 0.45f)
                                                                ),
                                                                RoundedCornerShape(18.dp)
                                                            )
                                                            .pointerInput(cardId, visibleCards.size) {
                                                                detectHorizontalDragGestures(
                                                                    onDragStart = {
                                                                        selectedEditCard = cardId
                                                                        draggingCard = cardId
                                                                        dragAccumX = 0f
                                                                    },
                                                                    onDragEnd = {
                                                                        draggingCard = null
                                                                        dragAccumX = 0f
                                                                    },
                                                                    onDragCancel = {
                                                                        draggingCard = null
                                                                        dragAccumX = 0f
                                                                    },
                                                                    onHorizontalDrag = { change, dragAmount ->
                                                                        change.consume()
                                                                        dragAccumX += dragAmount
                                                                        val threshold = 110f
                                                                        if (dragAccumX > threshold) {
                                                                            reorderByDelta(cardId, 1)
                                                                            dragAccumX = 0f
                                                                        } else if (dragAccumX < -threshold) {
                                                                            reorderByDelta(cardId, -1)
                                                                            dragAccumX = 0f
                                                                        }
                                                                    }
                                                                )
                                                            }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            when (cardId) {
                                                HomePage1CardId.PRIMARY_WIDGET -> PrimaryDashboardWidgetCard(
                                                    displayMode = effectivePrimaryMode,
                                                    analogClockStyleConfig = analogClockStyleConfig,
                                                    musicCustomization = musicPlayerCustomization,
                                                    mediaState = mediaState,
                                                    availableWidth = primaryCardWidth,
                                                    availableHeight = cardsAreaHeight,
                                                    isCompact = tightPrimary,
                                                    isEditMode = isHomeEditMode,
                                                    onManualToggleMode = { nextMode ->
                                                        if (activeLayout.primaryWidgetMode != HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC) {
                                                            val nextLayout = activeLayout.copy(
                                                                primaryWidgetMode = if (nextMode == ClockMusicSlotMode.CLOCK) {
                                                                    HomePrimaryWidgetMode.CLOCK_ONLY
                                                                } else {
                                                                    HomePrimaryWidgetMode.MUSIC_ONLY
                                                                }
                                                            )
                                                            onUpdateHomePage1Layout(nextLayout)
                                                        }
                                                        onManualPrimaryWidgetToggle(nextMode)
                                                    },
                                                    onOpenWidgetSettings = { showWidgetSettingsDialog = true },
                                                    onHeaderClick = onMediaHeaderClick,
                                                    onPlayPause = onMediaPlayPause,
                                                    onPrevious = onMediaPrevious,
                                                    onNext = onMediaNext,
                                                    onSeekTo = onMediaSeekTo,
                                                    modifier = Modifier.fillMaxSize(),
                                                    clockGalleryConfig = widgetDashboardData?.clockGalleryConfig,
                                                    weatherSnapshot = widgetDashboardData?.weather ?: com.example.widgets.WidgetWeatherSnapshot()
                                                )

                                                HomePage1CardId.ANDROID_AUTO -> AndroidAutoHomeCard(
                                                    subLabel = androidAutoSubLabel,
                                                    availableWidth = shortcutCardWidth,
                                                    availableHeight = cardsAreaHeight,
                                                    isCompact = tightShortcut,
                                                    onClick = { if (!isHomeEditMode) onAndroidAutoClick() else selectedEditCard = cardId },
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                HomePage1CardId.APPLE_CARPLAY -> AppleCarPlayHomeCard(
                                                    subLabel = appleCarPlaySubLabel,
                                                    availableWidth = shortcutCardWidth,
                                                    availableHeight = cardsAreaHeight,
                                                    isCompact = tightShortcut,
                                                    onClick = { if (!isHomeEditMode) onAppleCarPlayClick() else selectedEditCard = cardId },
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                HomePage1CardId.RADIO -> RadioHomeCard(
                                                    subLabel = radioSubLabel,
                                                    availableWidth = shortcutCardWidth,
                                                    availableHeight = cardsAreaHeight,
                                                    isCompact = tightShortcut,
                                                    onClick = { if (!isHomeEditMode) onRadioClick() else selectedEditCard = cardId },
                                                    modifier = Modifier.fillMaxSize()
                                                )

                                                HomePage1CardId.PHONE -> PhoneHomeCard(
                                                    subLabel = phoneSubLabel,
                                                    availableWidth = shortcutCardWidth,
                                                    availableHeight = cardsAreaHeight,
                                                    isCompact = tightShortcut,
                                                    onClick = { if (!isHomeEditMode) onPhoneClick() else selectedEditCard = cardId },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            if (isHomeEditMode) {
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.TopCenter)
                                                        .padding(top = 6.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(palette.panelTop.copy(alpha = 0.94f))
                                                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(50)),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    IconButton(
                                                        onClick = { playUiClick(); reorderByDelta(cardId, -1) },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("home_edit_move_left_${cardId.key}")
                                                    ) {
                                                        Icon(AutoDeckKiaNavGlyphs.chevronLeft(), contentDescription = "Move left", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                                                    }
                                                    if (cardId.canRemove) {
                                                        IconButton(
                                                            onClick = {
                                                                playUiClick()
                                                                draftPage1Layout = draftPage1Layout.copy(
                                                                    hiddenCards = draftPage1Layout.hiddenCards + cardId
                                                                )
                                                            },
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("home_edit_remove_${cardId.key}")
                                                        ) {
                                                            Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Remove card", tint = palette.errorCoral, modifier = Modifier.size(15.dp))
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = { playUiClick(); reorderByDelta(cardId, 1) },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("home_edit_move_right_${cardId.key}")
                                                    ) {
                                                        Icon(AutoDeckKiaNavGlyphs.chevronRight(), contentDescription = "Move right", tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Adaptive two-tier layout for narrow or portrait aspect ratios
                                val rowHeight = ((cardsAreaHeight - cardGap) / 2f).coerceAtLeast(130.dp)
                                val secondaryCards = visibleCards.filterNot { it == HomePage1CardId.PRIMARY_WIDGET }
                                val shortcutWidth = ((contentWidth - cardGap * (secondaryCards.size - 1).coerceAtLeast(0)) / secondaryCards.size.coerceAtLeast(1).toFloat()).coerceAtLeast(72.dp)
                                val tightShortcut = rowHeight < 220.dp || shortcutWidth < 130.dp

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(cardGap)
                                ) {
                                    PrimaryDashboardWidgetCard(
                                        displayMode = effectivePrimaryMode,
                                        analogClockStyleConfig = analogClockStyleConfig,
                                        musicCustomization = musicPlayerCustomization,
                                        mediaState = mediaState,
                                        availableWidth = contentWidth,
                                        availableHeight = rowHeight,
                                        isCompact = true,
                                        isEditMode = isHomeEditMode,
                                        onManualToggleMode = onManualPrimaryWidgetToggle,
                                        onOpenWidgetSettings = { showWidgetSettingsDialog = true },
                                        onHeaderClick = onMediaHeaderClick,
                                        onPlayPause = onMediaPlayPause,
                                        onPrevious = onMediaPrevious,
                                        onNext = onMediaNext,
                                        onSeekTo = onMediaSeekTo,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(0.52f),
                                        clockGalleryConfig = widgetDashboardData?.clockGalleryConfig,
                                        weatherSnapshot = widgetDashboardData?.weather ?: com.example.widgets.WidgetWeatherSnapshot()
                                    )

                                    if (secondaryCards.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(0.48f),
                                            horizontalArrangement = Arrangement.spacedBy(cardGap)
                                        ) {
                                            secondaryCards.forEach { cardId ->
                                                val w = 1f / secondaryCards.size.toFloat()
                                                when (cardId) {
                                                    HomePage1CardId.ANDROID_AUTO -> AndroidAutoHomeCard(
                                                        subLabel = androidAutoSubLabel, availableWidth = shortcutWidth, availableHeight = rowHeight, isCompact = tightShortcut, onClick = onAndroidAutoClick, modifier = Modifier.weight(w).fillMaxHeight()
                                                    )
                                                    HomePage1CardId.APPLE_CARPLAY -> AppleCarPlayHomeCard(
                                                        subLabel = appleCarPlaySubLabel, availableWidth = shortcutWidth, availableHeight = rowHeight, isCompact = tightShortcut, onClick = onAppleCarPlayClick, modifier = Modifier.weight(w).fillMaxHeight()
                                                    )
                                                    HomePage1CardId.RADIO -> RadioHomeCard(
                                                        subLabel = radioSubLabel, availableWidth = shortcutWidth, availableHeight = rowHeight, isCompact = tightShortcut, onClick = onRadioClick, modifier = Modifier.weight(w).fillMaxHeight()
                                                    )
                                                    HomePage1CardId.PHONE -> PhoneHomeCard(
                                                        subLabel = phoneSubLabel, availableWidth = shortcutWidth, availableHeight = rowHeight, isCompact = tightShortcut, onClick = onPhoneClick, modifier = Modifier.weight(w).fillMaxHeight()
                                                    )
                                                    HomePage1CardId.PRIMARY_WIDGET -> Unit
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    } else if (pageIndex == 1) {
                        val effectiveWidgetData = widgetDashboardData ?: WidgetDashboardDataSnapshot(
                            systemStatus = systemStatus,
                            volumeState = volumeState,
                            mediaState = mediaState,
                            vehicleProfile = vehicleProfile
                        )
                        val effectiveWidgetActions = if (widgetDashboardData != null) {
                            widgetDashboardActions
                        } else {
                            WidgetDashboardActions(
                                onOpenVehicleCare = onOpenVehicleCare,
                                onOpenDocumentCentre = onOpenDocumentCentre,
                                onOpenInfoMaintenance = onOpenVehicleMaintenance,
                                onOpenMusic = onOpenMusicSources,
                                onPlayPauseMusic = onMediaPlayPause,
                                onNextTrack = onMediaNext,
                                onOpenConnectivity = onHeaderBluetoothClick,
                                onToggleWifi = onToggleWifiQuickControl,
                                onOpenHotspot = onOpenHotspotSettings,
                                onToggleMute = onToggleVolumeMute,
                                onTriggerVoice = onVoiceMicClick,
                                onOpenNotifications = onNotificationsClick
                            )
                        }
                        WidgetDashboardScreen(
                            placements = widgetDashboardPlacements,
                            themeMode = widgetDashboardThemeMode,
                            data = effectiveWidgetData,
                            actions = effectiveWidgetActions,
                            onBack = {
                                coroutineScope.launch { pagerState.animateScrollToPage(0) }
                            },
                            onAddWidget = { type -> onAddDashboardWidget(type, type.defaultSpan) },
                            onAddWidgetWithSize = onAddDashboardWidget,
                            onRemoveWidget = onRemoveDashboardWidget,
                            onMoveWidget = onMoveDashboardWidget,
                            onCycleWidgetSize = onCycleDashboardWidgetSize,
                            onSelectThemeMode = onSelectWidgetThemeMode,
                            onResetLayout = onResetWidgetLayout,
                            onReplaceWidget = onReplaceDashboardWidget,
                            onSaveLayout = onSaveWidgetLayout,
                            clockMusicPolicy = clockMusicPolicy,
                            onUpdateClockMusicPolicy = onUpdateClockMusicPolicy,
                            analogClockStyleConfig = analogClockStyleConfig,
                            onUpdateAnalogClockStyleConfig = onUpdateAnalogClockStyleConfig,
                            musicPlayerCustomization = musicPlayerCustomization,
                            onUpdateMusicPlayerCustomization = onUpdateMusicPlayerCustomization,
                            sharedClockMusicSlotMode = primaryWidgetMode,
                            onSharedClockMusicToggle = onManualPrimaryWidgetToggle,
                            onSaveSmartStackConfig = onSaveSmartStackConfig,
                            isEmbeddedInPager = true,
                            onDragActiveChange = { isWidgetPageEditing = it },
                            modifier = Modifier.fillMaxSize(),
                            clockGalleryConfig = effectiveWidgetData.clockGalleryConfig,
                            onUpdateClockGalleryConfig = onUpdateClockGalleryConfig,
                            onOpenWidgetStudio = onOpenWidgetStudio
                        )
                    } else if (pageIndex == 2) {
                        MyCretaStudioComingSoonPage(
                            vehicleProfile = vehicleProfile,
                            isCompactHeight = isCompactHeight,
                            onOpenVehicleCare = {
                                showVolumePopup = false
                                onOpenVehicleCare()
                            },
                            onOpenServiceHistory = {
                                showVolumePopup = false
                                onOpenVehicleMaintenance()
                            },
                            onOpenDocuments = {
                                showVolumePopup = false
                                onOpenDocumentCentre()
                            },
                            onEditProfile = {
                                showVolumePopup = false
                                onEditVehicleProfile()
                            },
                            onOpenBudget = {
                                showVolumePopup = false
                                onOpenBudgetDashboard()
                            },
                            onOpenMileage = {
                                showVolumePopup = false
                                onOpenMileageStudio()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (pageIndex == 3) {
                        val utilShortcuts = remember(smartShortcutConfig) {
                            smartShortcutConfig.shortcutsForArea(com.example.launcher.DashboardShortcutArea.UTILITIES_BAR)
                        }
                        if (utilShortcuts.isEmpty() || onLaunchManagedShortcut == null) {
                            HomePage2UtilitiesGrid(
                                resolveInstalledApp = resolvePage2InstalledApp,
                                onTileClick = { tileId ->
                                    showVolumePopup = false
                                    onPage2TileClick(tileId)
                                },
                                cardGap = cardGap,
                                isEqualizerActive = isEqualizerActive,
                                isVoiceListening = isVoiceListening,
                                isCompactHeight = isCompactHeight,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HomePage2UtilitiesGrid(
                                    resolveInstalledApp = resolvePage2InstalledApp,
                                    onTileClick = { tileId ->
                                        showVolumePopup = false
                                        onPage2TileClick(tileId)
                                    },
                                    cardGap = cardGap,
                                    isEqualizerActive = isEqualizerActive,
                                    isVoiceListening = isVoiceListening,
                                    isCompactHeight = isCompactHeight,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                                com.example.ui.shortcuts.DashboardPinnedShortcutStrip(
                                    shortcuts = utilShortcuts,
                                    installedApps = installedApps,
                                    testTagPrefix = "apps_page_pinned",
                                    onLaunchShortcut = onLaunchManagedShortcut
                                )
                            }
                        }
                    } else {
                        CarInformationHomePage(
                            vehicleProfile = vehicleProfile,
                            isCompactHeight = isCompactHeight,
                            onEditVehicleProfile = {
                                showVolumePopup = false
                                onEditVehicleProfile()
                            },
                            onOpenMaintenance = {
                                showVolumePopup = false
                                onOpenVehicleMaintenance()
                            },
                            onOpenDocumentCentre = {
                                showVolumePopup = false
                                onOpenDocumentCentre()
                            },
                            onOpenReminderSettings = {
                                showVolumePopup = false
                                onOpenExpiryReminderSettings()
                            },
                            onRenewOrUpdateDocument = onRenewOrUpdateDocument,
                            onAddCustomDocument = onAddCustomDocument,
                            onImportAttachment = onImportDocumentAttachment,
                            onSetDocumentReminderDays = onSetDocumentReminderDays,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Optional pinned Home Strip (rendered strictly when user pins shortcuts to HOME_DOCK)
            val homeDockShortcuts = remember(smartShortcutConfig) {
                smartShortcutConfig.shortcutsForArea(com.example.launcher.DashboardShortcutArea.HOME_DOCK)
            }
            if (pagerState.currentPage == 0 && homeDockShortcuts.isNotEmpty() && onLaunchManagedShortcut != null) {
                com.example.ui.shortcuts.DashboardPinnedShortcutStrip(
                    shortcuts = homeDockShortcuts,
                    installedApps = installedApps,
                    testTagPrefix = "home_dock_pinned",
                    onLaunchShortcut = onLaunchManagedShortcut,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            // ELEGANT PAGE INDICATOR DOTS (swipe or tap to navigate across Pages 0..4)
            val docAlertCount = remember(vehicleProfile) {
                com.example.data.VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile).attentionCount
            }
            HomePageIndicatorRow(
                currentPage = pagerState.currentPage,
                pageCount = 5,
                page4HasAlert = docAlertCount > 0,
                onSelectPage = { targetPage ->
                    if (targetPage != pagerState.currentPage) {
                        playUiClick()
                        showVolumePopup = false
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(targetPage)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isCompactHeight) 2.dp else 4.dp)
            )

            // BOTTOM SECTION: Bottom-Left Voice Mic, Compass & Notifications + Centered Slogan + Bottom-Right Speaker / Volume Icon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = outerHorizontalPad,
                        vertical = if (isCompactHeight) 6.dp else 12.dp
                    )
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (voiceCommandsEnabled) {
                        val micInteraction = remember { MutableInteractionSource() }
                        val micPressed by micInteraction.collectIsPressedAsState()
                        val micScale by animateFloatAsState(
                            targetValue = if (micPressed) 0.90f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "voice_mic_btn_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .minimumInteractiveComponentSize()
                                .graphicsLayer {
                                    scaleX = micScale
                                    scaleY = micScale
                                }
                                .clip(CircleShape)
                                .background(
                                    if (isVoiceListening) {
                                        palette.accentContainer
                                    } else {
                                        palette.buttonSurface.copy(alpha = 0.88f)
                                    }
                                )
                                .border(
                                    BorderStroke(
                                        width = if (isVoiceListening) 1.6.dp else 1.dp,
                                        color = if (isVoiceListening) {
                                            palette.accent
                                        } else {
                                            palette.accent.copy(alpha = 0.45f)
                                        }
                                    ),
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = micInteraction,
                                    indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                    onClick = {
                                        playUiClick()
                                        showVolumePopup = false
                                        onVoiceMicClick()
                                    }
                                )
                                .testTag("home_voice_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                                contentDescription = stringResource(R.string.cd_voice_mic_button),
                                tint = if (isVoiceListening) palette.accent else palette.onButtonSurface,
                                modifier = Modifier.size(if (isCompactHeight) 24.dp else 26.dp)
                            )
                        }
                    }

                    val compassInteraction = remember { MutableInteractionSource() }
                    val compassPressed by compassInteraction.collectIsPressedAsState()
                    val compassScale by animateFloatAsState(
                        targetValue = if (compassPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "compass_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = compassScale
                                scaleY = compassScale
                            }
                            .clip(CircleShape)
                            .background(palette.buttonSurface.copy(alpha = 0.88f))
                            .border(
                                BorderStroke(
                                    width = 1.dp,
                                    color = palette.accent.copy(alpha = 0.45f)
                                ),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = compassInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                onClick = {
                                    playUiClick()
                                    showVolumePopup = false
                                    onCompassClick()
                                }
                            )
                            .testTag("home_compass_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.compass(),
                            contentDescription = stringResource(R.string.cd_compass_button),
                            tint = palette.onButtonSurface,
                            modifier = Modifier.size(if (isCompactHeight) 24.dp else 26.dp)
                        )
                    }

                    if (notificationPanelEnabled) {
                        val notifInteraction = remember { MutableInteractionSource() }
                        val notifPressed by notifInteraction.collectIsPressedAsState()
                        val notifScale by animateFloatAsState(
                            targetValue = if (notifPressed) 0.90f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "notif_btn_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .minimumInteractiveComponentSize()
                                .graphicsLayer {
                                    scaleX = notifScale
                                    scaleY = notifScale
                                }
                                .testTag("home_notifications_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(palette.buttonSurface.copy(alpha = 0.88f))
                                    .border(
                                        BorderStroke(
                                            width = if (notificationCount > 0) 1.4.dp else 1.dp,
                                            color = if (notificationCount > 0) {
                                                palette.accent
                                            } else {
                                                palette.accent.copy(alpha = 0.45f)
                                            }
                                        ),
                                        CircleShape
                                    )
                                    .clickable(
                                        interactionSource = notifInteraction,
                                        indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                        onClick = {
                                            playUiClick()
                                            showVolumePopup = false
                                            onNotificationsClick()
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = false),
                                    contentDescription = stringResource(R.string.cd_notifications_button),
                                    tint = palette.onButtonSurface,
                                    modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp)
                                )
                            }
                            if (notificationCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (notificationCount > 9) "9+" else notificationCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.onAccent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (usbMusicPlayback.currentTrack != null) {
                    NowPlayingMiniPlayerBar(
                        playback = usbMusicPlayback,
                        onOpenFullPlayer = {
                            showVolumePopup = false
                            onOpenUsbMusicPlayer()
                        },
                        onPlayPause = onMiniPlayerPlayPause,
                        onNext = onMiniPlayerNext,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = if (isCompactWidth) 164.dp else 174.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.home_slogan),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (isCompactHeight) 16.sp else 20.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp
                        ),
                        color = palette.textPrimary.copy(alpha = 0.94f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = if (isCompactWidth) 164.dp else 174.dp)
                            .testTag("home_slogan_text")
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val musicBtnInteraction = remember { MutableInteractionSource() }
                    val musicBtnPressed by musicBtnInteraction.collectIsPressedAsState()
                    val musicBtnScale by animateFloatAsState(
                        targetValue = if (musicBtnPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "music_btn_scale"
                    )
                    val isMusicActive = usbMusicPlayback.isPlaying
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = musicBtnScale
                                scaleY = musicBtnScale
                            }
                            .clip(CircleShape)
                            .background(
                                if (isMusicActive) {
                                    palette.accentContainer
                                } else {
                                    palette.buttonSurface.copy(alpha = 0.88f)
                                }
                            )
                            .border(
                                BorderStroke(
                                    width = if (isMusicActive) 1.5.dp else 1.dp,
                                    color = if (isMusicActive) {
                                        palette.accent
                                    } else {
                                        palette.accent.copy(alpha = 0.45f)
                                    }
                                ),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = musicBtnInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                onClick = {
                                    playUiClick()
                                    showVolumePopup = false
                                    onOpenMusicSources()
                                }
                            )
                            .testTag("home_music_player_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                            contentDescription = stringResource(R.string.cd_open_usb_music_player),
                            tint = if (isMusicActive) palette.accent else palette.onButtonSurface,
                            modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp)
                        )
                    }

                    val eqInteraction = remember { MutableInteractionSource() }
                    val eqPressed by eqInteraction.collectIsPressedAsState()
                    val eqScale by animateFloatAsState(
                        targetValue = if (eqPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "eq_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = eqScale
                                scaleY = eqScale
                            }
                            .clip(CircleShape)
                            .background(
                                if (isEqualizerActive) {
                                    palette.accentContainer
                                } else {
                                    palette.buttonSurface.copy(alpha = 0.88f)
                                }
                            )
                            .border(
                                BorderStroke(
                                    width = if (isEqualizerActive) 1.5.dp else 1.dp,
                                    color = if (isEqualizerActive) {
                                        palette.accent
                                    } else {
                                        palette.accent.copy(alpha = 0.45f)
                                    }
                                ),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = eqInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                onClick = {
                                    playUiClick()
                                    showVolumePopup = false
                                    onEqualizerClick()
                                }
                            )
                            .testTag("home_equalizer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                            contentDescription = stringResource(R.string.cd_equalizer_button),
                            tint = if (isEqualizerActive) palette.accent else palette.onButtonSurface,
                            modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp)
                        )
                    }

                    val volInteraction = remember { MutableInteractionSource() }
                    val volPressed by volInteraction.collectIsPressedAsState()
                    val volScale by animateFloatAsState(
                        targetValue = if (volPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "volume_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = volScale
                                scaleY = volScale
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = volInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.25f)),
                                onClick = {
                                    playUiClick()
                                    onRefreshVolume()
                                    showVolumePopup = !showVolumePopup
                                }
                            )
                            .testTag("bottom_volume_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val speakerIcon = when {
                            volumeState.isMuted || volumeState.volumePercent == 0 ->
                                AutoDeckKiaVehicleMediaGlyphs.volume(muted = true)
                            volumeState.volumePercent < 45 ->
                                AutoDeckKiaVehicleMediaGlyphs.volume(muted = false)
                            else ->
                                AutoDeckKiaVehicleMediaGlyphs.volume(muted = false)
                        }
                        Icon(
                            imageVector = speakerIcon,
                            contentDescription = stringResource(R.string.cd_volume_button),
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(if (isCompactHeight) 28.dp else 32.dp)
                        )
                    }
                }
            }
        }

        // Floating Volume Popup Overlay (real Android media volume)
        VolumePopupOverlay(
            visible = showVolumePopup,
            volumeState = volumeState,
            onVolumePercentChange = onVolumePercentChange,
            onToggleMute = onToggleVolumeMute,
            onDismiss = { showVolumePopup = false }
        )

        if (showWidgetSettingsDialog) {
            HomeWidgetSettingsDialog(
                clockMusicPolicy = clockMusicPolicy,
                layoutConfig = homePage1Layout,
                onOpenClockStudio = { showClockStudioDialog = true },
                onOpenMusicStudio = { showMusicStudioDialog = true },
                onEnterEditLayout = {
                    draftPage1Layout = homePage1Layout.sanitized()
                    isHomeEditMode = true
                },
                onOpenWidgetLibrary = { onWidgetsClick?.invoke() },
                onUpdateClockMusicPolicy = onUpdateClockMusicPolicy,
                onRestoreHiddenCards = {
                    onUpdateHomePage1Layout(homePage1Layout.copy(hiddenCards = emptySet()))
                },
                onResetDefaultLayout = {
                    draftPage1Layout = HomePage1LayoutConfig()
                    onResetHomePage1Layout()
                },
                onDismiss = { showWidgetSettingsDialog = false },
                onOpenLayoutSwitcher = onOpenLayoutSwitcher,
                onOpenDashboardStudio = onOpenDashboardStudio
            )
        }

        if (showClockStudioDialog) {
            ClockStudioDialog(
                initialConfig = analogClockStyleConfig,
                onApply = { cfg ->
                    onUpdateAnalogClockStyleConfig(cfg)
                    showClockStudioDialog = false
                },
                onDismiss = { showClockStudioDialog = false },
                onOpenClockGallery = {
                    showClockStudioDialog = false
                    showClockGalleryDialog = true
                }
            )
        }

        if (showClockGalleryDialog) {
            ClockGalleryDialog(
                initialConfig = widgetDashboardData?.clockGalleryConfig ?: ClockGalleryConfig(),
                weatherSnapshot = widgetDashboardData?.weather ?: com.example.widgets.WidgetWeatherSnapshot(),
                onApply = { cfg ->
                    onUpdateClockGalleryConfig(cfg)
                    showClockGalleryDialog = false
                },
                onDismiss = { showClockGalleryDialog = false }
            )
        }

        if (showMusicStudioDialog) {
            MusicPlayerStudioDialog(
                initialCustomization = musicPlayerCustomization,
                liveMediaState = mediaState,
                onApply = { cfg ->
                    onUpdateMusicPlayerCustomization(cfg)
                    showMusicStudioDialog = false
                },
                onDismiss = { showMusicStudioDialog = false }
            )
        }

        QuickSettingsPanelOverlay(
            visible = showQuickSettings,
            systemStatus = systemStatus,
            volumeState = volumeState,
            brightnessState = brightnessState,
            currentThemeId = currentThemeId,
            onDismiss = { showQuickSettings = false },
            onToggleDayNightTheme = { onToggleDayNightTheme?.invoke() },
            onSelectObsidianTheme = { onSelectObsidianTheme?.invoke() },
            onBrightnessChange = onBrightnessChange,
            onRequestWriteSettings = onRequestWriteSettings,
            onToggleWifi = onToggleWifiQuickControl,
            onOpenBluetooth = onHeaderBluetoothClick,
            onOpenHotspot = onOpenHotspotSettings,
            onToggleMute = onToggleVolumeMute,
            onOpenInstalledApps = onHeaderMenuClick,
            onOpenWidgets = { onWidgetsClick?.invoke() },
            onTriggerVoice = onVoiceMicClick,
            onOpenScreensaver = onPowerClick,
            onOpenAutoDeckSettings = onOpenAutoDeckSettings,
            onOpenAndroidSettings = { onOpenAndroidSettings?.invoke() },
            onOpenSplitScreen = onOpenSplitScreen,
            onOpenWidgetStudio = onOpenWidgetStudio,
            onOpenDrivingModes = onOpenDrivingModes,
            activeDrivingModeLabel = activeDrivingModeLabel,
            onOpenJourneyJournal = onOpenJourneyJournal,
            onOpenAmbientStudio = onOpenAmbientStudio,
            onOpenUsbFileCentre = onOpenUsbFileCentre,
            onOpenAutomationStudio = onOpenAutomationStudio,
            onOpenLayoutSwitcher = onOpenLayoutSwitcher,
            onVolumePercentChange = onVolumePercentChange,
            onSelectTheme = onSelectTheme,
            activeDrivingModeId = activeDrivingModeId,
            onSelectDrivingMode = onSelectDrivingMode,
            screensaverStatusLabel = screensaverStatusLabel,
            onOpenDisplaySettings = onOpenDisplaySettings,
            onOpenSoundSettings = onOpenSoundSettings,
            onOpenSystemBluetoothSettings = onOpenSystemBluetoothSettings,
            onOpenMapsShortcut = onOpenMapsShortcut,
            onOpenMusicShortcut = onOpenMusicSources,
            onOpenPhoneShortcut = onPhoneClick,
            onOpenRadioShortcut = onRadioClick,
            onOpenShortcutManager = onOpenShortcutManager,
            onOpenScreensaverStudio = onOpenScreensaverStudio,
            onOpenParkingMemory = onOpenParkingMemory,
            onOpenPhotoGallery = onOpenPhotoGallery,
            onOpenMediaLibrary = onOpenMediaLibrary,
            onOpenStartupStudio = onOpenStartupStudio,
            onOpenThemeGallery = onOpenThemeGallery,
            onOpenPerformanceCentre = onOpenPerformanceCentre,
            onOpenPermissionCentre = onOpenPermissionCentre,
            onOpenBackupCentre = onOpenBackupCentre,
            onOpenDisplayCalibration = onOpenDisplayCalibration,
            onOpenUpdateCentre = onOpenUpdateCentre,
            onOpenVoiceCustomizer = onOpenVoiceCustomizer,
            onOpenPassengerMode = onOpenPassengerMode,
            onOpenDrivingReminders = onOpenDrivingReminders,
            onOpenSearch = onOpenSearch,
            onOpenAppUsageDashboard = onOpenAppUsageDashboard,
            onOpenDeviceManager = onOpenDeviceManager,
            onOpenWearableManager = onOpenWearableManager,
            onOpenDriverProfiles = onOpenDriverProfiles,
            onOpenDashboardStudio = onOpenDashboardStudio,
            controlCentreShortcuts = remember(smartShortcutConfig) {
                smartShortcutConfig.shortcutsForArea(com.example.launcher.DashboardShortcutArea.CONTROL_CENTRE)
            },
            installedApps = installedApps,
            onLaunchManagedShortcut = onLaunchManagedShortcut
        )
    }
}

@Composable
private fun HomePageIndicatorRow(
    currentPage: Int,
    pageCount: Int,
    page4HasAlert: Boolean = false,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    Row(
        modifier = modifier.testTag("home_page_indicator_row"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val isSelected = currentPage == index
            val dotWidth by animateDpAsState(
                targetValue = if (isSelected) 24.dp else 8.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "page_indicator_width_$index"
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    isSelected -> palette.accent
                    index == 4 && page4HasAlert -> palette.warningAmber.copy(alpha = 0.85f)
                    else -> palette.textSecondary.copy(alpha = 0.42f)
                },
                label = "page_indicator_color_$index"
            )
            val contentDesc = when (index) {
                0 -> stringResource(R.string.cd_home_page_dashboard)
                1 -> stringResource(R.string.cd_home_page_widgets)
                2 -> stringResource(R.string.cd_home_page_creta_studio)
                3 -> stringResource(R.string.cd_home_page_utilities)
                else -> stringResource(R.string.cd_home_page_vehicle_care)
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(
                        onClickLabel = contentDesc,
                        onClick = { onSelectPage(index) }
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("home_page_indicator_$index"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                if (index == 4 && page4HasAlert && !isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(palette.errorCoral)
                            .testTag("home_page_indicator_4_alert_badge")
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicPlayerCard(
    mediaState: MediaUiState,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onHeaderClick: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val tightVertical = availableHeight < 205.dp
    val cardPadH = if (isCompact) 14.dp else 18.dp
    val cardPadV = when {
        tightVertical -> 8.dp
        isCompact -> 12.dp
        else -> 18.dp
    }
    val artworkSize = minOf(availableHeight * 0.34f, availableWidth * 0.34f)
        .coerceIn(if (tightVertical) 44.dp else 60.dp, 124.dp)
    val playButtonSize = when {
        tightVertical -> 48.dp
        isCompact -> 50.dp
        else -> 62.dp
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(mediaState.progressFraction) }

    LaunchedEffect(mediaState.progressFraction, isScrubbing) {
        if (!isScrubbing) {
            scrubFraction = mediaState.progressFraction
        }
    }

    OemPanelCard(
        modifier = modifier.testTag("media_panel_card"),
        cornerRadius = 18.dp,
        onClick = onHeaderClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = cardPadH, vertical = cardPadV),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Album Artwork + USB Music Pill + Song Title & Artist
            val headerInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = headerInteraction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                        onClick = {
                            playUiClick()
                            onHeaderClick()
                        }
                    )
                    .padding(2.dp)
                    .testTag("media_header_area"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(artworkSize)
                        .clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
                ) {
                    AnimatedContent(
                        targetState = mediaState.albumArt,
                        transitionSpec = {
                            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                        },
                        label = "album_art_crossfade"
                    ) { bitmap ->
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            OemAlbumArtPlaceholder()
                        }
                    }
                }

                Spacer(modifier = Modifier.width(if (isCompact) 12.dp else 16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    val isDemoLabel = mediaState.activeAppLabel.equals("Demo Music", ignoreCase = true)
                    val isUsbLabel = mediaState.activeAppLabel.equals("USB Music", ignoreCase = true)
                    val isLocalLabel = mediaState.activeAppLabel.equals("Local Music", ignoreCase = true)
                    val detectedExternalType = MediaSessionBridge.classifyExternalAudioSource(
                        mediaState = mediaState,
                        isBluetoothA2dpActive = false,
                        isBluetoothConnected = false
                    )
                    val sourceBadgeLabel = when {
                        isDemoLabel -> stringResource(R.string.media_open_demo_music_badge)
                        isLocalLabel -> stringResource(R.string.media_open_local_music_badge)
                        isUsbLabel -> stringResource(R.string.media_open_usb_music_badge)
                        detectedExternalType == ExternalAudioSourceType.ANDROID_AUTO ->
                            stringResource(R.string.media_open_android_auto_badge)
                        detectedExternalType == ExternalAudioSourceType.APPLE_CARPLAY ->
                            stringResource(R.string.media_open_apple_carplay_badge)
                        detectedExternalType == ExternalAudioSourceType.BLUETOOTH_AUDIO ->
                            stringResource(R.string.media_open_bt_music_badge)
                        else -> stringResource(R.string.media_open_music_sources_badge)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("media_open_usb_music_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = sourceBadgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 5.dp))

                    val primaryTitle = mediaState.trackTitle.ifBlank {
                        stringResource(R.string.media_usb_music_idle_title)
                    }
                    val secondarySubtitle = when {
                        mediaState.artistName.isNotBlank() && mediaState.albumName.isNotBlank() ->
                            "${mediaState.artistName} • ${mediaState.albumName}"
                        mediaState.artistName.isNotBlank() -> mediaState.artistName
                        mediaState.albumName.isNotBlank() -> mediaState.albumName
                        mediaState.isActiveSession && mediaState.activeAppLabel.isNotBlank() ->
                            mediaState.activeAppLabel
                        else -> stringResource(R.string.media_open_usb_music_hint)
                    }

                    Text(
                        text = primaryTitle,
                        style = if (isCompact) {
                            MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp
                            )
                        } else {
                            MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp
                            )
                        },
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("media_track_title")
                    )

                    Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 6.dp))

                    Text(
                        text = secondarySubtitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = if (isCompact) 13.sp else 15.sp
                        ),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("media_artist_subtitle")
                    )
                }
            }

            // Middle: Progress Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                val canSeek = mediaState.isActiveSession && mediaState.durationMs > 0L
                Slider(
                    value = if (canSeek) scrubFraction else 0f,
                    onValueChange = { fraction ->
                        if (canSeek) {
                            isScrubbing = true
                            scrubFraction = fraction
                        }
                    },
                    onValueChangeFinished = {
                        if (canSeek) {
                            onSeekTo((scrubFraction * mediaState.durationMs).toLong())
                            isScrubbing = false
                        }
                    },
                    enabled = canSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.iconPrimary,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.sliderTrackBg,
                        disabledThumbColor = palette.iconPrimary.copy(alpha = 0.80f),
                        disabledActiveTrackColor = palette.accent.copy(alpha = 0.45f),
                        disabledInactiveTrackColor = palette.sliderTrackBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (tightVertical) Modifier.height(28.dp) else Modifier)
                        .testTag("media_progress_slider")
                )

                if (mediaState.durationMs > 0L && !tightVertical) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val shownMs = if (isScrubbing) {
                            (scrubFraction * mediaState.durationMs).toLong()
                        } else {
                            mediaState.positionMs
                        }
                        Text(
                            text = formatDurationMmSs(shownMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                        Text(
                            text = formatDurationMmSs(mediaState.durationMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // Bottom: Previous | Circled Play/Pause | Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onPrevious()
                    },
                    modifier = Modifier
                        .size(if (isCompact) 48.dp else 56.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_previous_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.fastRewind(),
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                    )
                }

                val playInteraction = remember { MutableInteractionSource() }
                val isPlayPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (isPlayPressed) 0.92f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "play_button_scale"
                )
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .clip(CircleShape)
                        .border(BorderStroke(2.2.dp, palette.iconPrimary.copy(alpha = 0.94f)), CircleShape)
                        .background(palette.iconPrimary.copy(alpha = 0.06f))
                        .clickable(
                            interactionSource = playInteraction,
                            indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                            onClick = {
                                playUiClick()
                                onPlayPause()
                            }
                        )
                        .testTag("media_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = mediaState.isPlaying,
                        transitionSpec = {
                            fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                        },
                        label = "play_pause_icon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onNext()
                    },
                    modifier = Modifier
                        .size(if (isCompact) 48.dp else 56.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_next_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.fastForward(),
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AndroidAutoHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.35f, availableWidth * 0.62f).coerceIn(54.dp, 118.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_android_auto),
        subLabel = subLabel?.takeUnless { it.equals("Android Auto", ignoreCase = true) },
        isCompact = isCompact,
        testTag = "panel_android_auto_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemAndroidAutoEmblem(modifier = Modifier.size(emblemSize))
    }
}

@Composable
private fun RadioHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.35f, availableWidth * 0.62f).coerceIn(54.dp, 118.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_radio),
        subLabel = subLabel?.takeUnless { it.equals("Radio", ignoreCase = true) },
        isCompact = isCompact,
        testTag = "panel_radio_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemRadioEmblem(modifier = Modifier.size(emblemSize))
    }
}

@Composable
private fun PhoneHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.33f, availableWidth * 0.58f).coerceIn(52.dp, 112.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_phone),
        subLabel = subLabel?.takeUnless { it.equals("Phone", ignoreCase = true) },
        isCompact = isCompact,
        testTag = "panel_phone_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemPhoneEmblem(size = emblemSize)
    }
}

@Composable
private fun AppleCarPlayHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.33f, availableWidth * 0.58f).coerceIn(52.dp, 112.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_apple_carplay),
        subLabel = subLabel?.takeUnless {
            it.equals("Apple CarPlay", ignoreCase = true) || it.equals("CarPlay", ignoreCase = true)
        },
        isCompact = isCompact,
        testTag = "panel_apple_carplay_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemAppleCarPlayEmblem(size = emblemSize)
    }
}

@Composable
internal fun OemShortcutTileCard(
    title: String,
    subLabel: String?,
    isCompact: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleMaxLines: Int = 2,
    titleOverflow: TextOverflow = TextOverflow.Ellipsis,
    iconContent: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(
        modifier = modifier.testTag(testTag),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = if (isCompact) 12.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                iconContent()
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = if (isCompact) 15.sp else 18.sp,
                        lineHeight = if (isCompact) 19.sp else 22.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = titleMaxLines,
                    overflow = titleOverflow,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!subLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatDurationMmSs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
