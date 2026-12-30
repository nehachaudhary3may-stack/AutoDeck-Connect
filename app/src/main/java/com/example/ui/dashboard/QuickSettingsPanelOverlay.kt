package com.example.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.drivemode.DrivingModeId
import com.example.system.BrightnessUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Control Centre 2.0 — OEM-styled quick-settings overlay reflecting live Android device states,
 * respecting OS restrictions/permissions, and preserving one-tap access to system settings.
 */
@Composable
fun QuickSettingsPanelOverlay(
    visible: Boolean,
    systemStatus: SystemStatusState,
    volumeState: VolumeUiState,
    brightnessState: BrightnessUiState,
    currentThemeId: AutoDeckThemeId,
    onDismiss: () -> Unit,
    onToggleDayNightTheme: () -> Unit,
    onSelectObsidianTheme: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onToggleWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenHotspot: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenWidgets: () -> Unit,
    onTriggerVoice: () -> Unit,
    onOpenScreensaver: () -> Unit,
    onOpenAutoDeckSettings: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onOpenSplitScreen: (() -> Unit)? = null,
    onOpenWidgetStudio: (() -> Unit)? = null,
    onOpenDrivingModes: (() -> Unit)? = null,
    activeDrivingModeLabel: String = "",
    onOpenJourneyJournal: (() -> Unit)? = null,
    onOpenAmbientStudio: (() -> Unit)? = null,
    onOpenUsbFileCentre: (() -> Unit)? = null,
    onOpenAutomationStudio: (() -> Unit)? = null,
    onOpenLayoutSwitcher: (() -> Unit)? = null,
    onVolumePercentChange: ((Int) -> Unit)? = null,
    onSelectTheme: ((AutoDeckThemeId) -> Unit)? = null,
    activeDrivingModeId: DrivingModeId = DrivingModeId.NORMAL,
    onSelectDrivingMode: ((DrivingModeId) -> Unit)? = null,
    screensaverStatusLabel: String = "Start",
    onOpenDisplaySettings: (() -> Unit)? = null,
    onOpenSoundSettings: (() -> Unit)? = null,
    onOpenSystemBluetoothSettings: (() -> Unit)? = null,
    onOpenMapsShortcut: (() -> Unit)? = null,
    onOpenMusicShortcut: (() -> Unit)? = null,
    onOpenPhoneShortcut: (() -> Unit)? = null,
    onOpenRadioShortcut: (() -> Unit)? = null,
    onOpenShortcutManager: (() -> Unit)? = null,
    onOpenScreensaverStudio: (() -> Unit)? = null,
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
    controlCentreShortcuts: List<com.example.launcher.ManagedShortcut> = emptyList(),
    installedApps: List<com.example.launcher.InstalledApp> = emptyList(),
    onLaunchManagedShortcut: ((com.example.launcher.ManagedShortcut) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 6 },
        exit = fadeOut() + slideOutVertically { -it / 6 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("quick_settings_overlay"),
            contentAlignment = Alignment.TopEnd
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.panelMid,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(min = 320.dp, max = 660.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("quick_settings_panel")
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.control_centre_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            val metaParts = buildList {
                                if (systemStatus.formattedTime.isNotBlank()) add(systemStatus.formattedTime)
                                add(if (palette.isLightTheme) "Day Appearance" else "Night Appearance")
                                add(currentThemeId.displayName)
                                if (activeDrivingModeLabel.isNotBlank()) add(activeDrivingModeLabel)
                            }
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { playUiClick(); onDismiss() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("quick_settings_close_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.close(),
                                contentDescription = "Close Control Centre",
                                tint = palette.textPrimary
                            )
                        }
                    }

                    // Brightness & Media Volume Sliders (side-by-side on wide displays)
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth >= 520.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ControlCentreBrightnessCard(
                                    brightnessState = brightnessState,
                                    onBrightnessChange = onBrightnessChange,
                                    onRequestWriteSettings = onRequestWriteSettings,
                                    onOpenDisplaySettings = onOpenDisplaySettings?.let { cb ->
                                        { onDismiss(); cb() }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ControlCentreVolumeCard(
                                    volumeState = volumeState,
                                    onVolumePercentChange = onVolumePercentChange,
                                    onToggleMute = onToggleMute,
                                    onOpenSoundSettings = onOpenSoundSettings?.let { cb ->
                                        { onDismiss(); cb() }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ControlCentreBrightnessCard(
                                    brightnessState = brightnessState,
                                    onBrightnessChange = onBrightnessChange,
                                    onRequestWriteSettings = onRequestWriteSettings,
                                    onOpenDisplaySettings = onOpenDisplaySettings?.let { cb ->
                                        { onDismiss(); cb() }
                                    }
                                )
                                ControlCentreVolumeCard(
                                    volumeState = volumeState,
                                    onVolumePercentChange = onVolumePercentChange,
                                    onToggleMute = onToggleMute,
                                    onOpenSoundSettings = onOpenSoundSettings?.let { cb ->
                                        { onDismiss(); cb() }
                                    }
                                )
                            }
                        }
                    }

                    // Live Connectivity & Audio Quick Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickToggleTile(
                            label = "Wi-Fi",
                            subtitle = wifiStatusSubtitle(systemStatus),
                            icon = AutoDeckKiaVehicleMediaGlyphs.wifi(connected = systemStatus.isWifiConnected),
                            active = systemStatus.hasWifiHardware && (systemStatus.isWifiConnected || systemStatus.isWifiEnabled),
                            available = systemStatus.hasWifiHardware,
                            testTag = "quick_settings_wifi",
                            onClick = { playUiClick(); onDismiss(); onToggleWifi() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToggleTile(
                            label = "Bluetooth",
                            subtitle = bluetoothStatusSubtitle(systemStatus),
                            icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = systemStatus.isBluetoothConnected),
                            active = systemStatus.hasBluetoothAdapter && systemStatus.bluetoothPermissionGranted &&
                                (systemStatus.isBluetoothConnected || systemStatus.isBluetoothEnabled),
                            available = systemStatus.hasBluetoothAdapter,
                            testTag = "quick_settings_bluetooth",
                            onClick = { playUiClick(); onDismiss(); onOpenBluetooth() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToggleTile(
                            label = "Hotspot",
                            subtitle = if (systemStatus.isHotspotEnabled) "Active" else "Settings",
                            icon = AutoDeckKiaVehicleMediaGlyphs.hotspot(active = systemStatus.isHotspotEnabled),
                            active = systemStatus.isHotspotEnabled,
                            available = systemStatus.hasWifiHardware,
                            testTag = "quick_settings_hotspot",
                            onClick = { playUiClick(); onDismiss(); onOpenHotspot() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToggleTile(
                            label = if (volumeState.isMuted) "Muted" else "Sound",
                            subtitle = if (volumeState.isVolumeFixed) "Fixed" else "${volumeState.volumePercent}%",
                            icon = AutoDeckKiaVehicleMediaGlyphs.volume(muted = volumeState.isMuted),
                            active = !volumeState.isMuted && !volumeState.isVolumeFixed,
                            available = !volumeState.isVolumeFixed,
                            testTag = "quick_settings_mute",
                            onClick = { playUiClick(); onToggleMute() },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Screen Appearance & Screensaver row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickToggleTile(
                            label = if (palette.isLightTheme) "Day Mode" else "Night Mode",
                            subtitle = if (palette.isLightTheme) "Tap for Night" else "Tap for Day",
                            icon = if (palette.isLightTheme) {
                                AutoDeckKiaVehicleMediaGlyphs.sun(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.moon(filled = true)
                            },
                            active = true,
                            available = true,
                            testTag = "quick_settings_day_night_toggle",
                            onClick = { playUiClick(); onToggleDayNightTheme() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToggleTile(
                            label = "Screensaver",
                            subtitle = screensaverStatusLabel,
                            icon = AutoDeckKiaNavGlyphs.power(),
                            active = false,
                            available = true,
                            testTag = "quick_settings_screensaver_button",
                            onClick = { playUiClick(); onDismiss(); onOpenScreensaver() },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Theme Swatch Strip
                    ControlCentreThemeStrip(
                        currentThemeId = currentThemeId,
                        onSelectObsidianTheme = onSelectObsidianTheme,
                        onSelectTheme = onSelectTheme
                    )

                    // Driving Mode Inline Selector
                    if (onSelectDrivingMode != null || onOpenDrivingModes != null) {
                        ControlCentreDrivingModeStrip(
                            activeDrivingModeId = activeDrivingModeId,
                            activeDrivingModeLabel = activeDrivingModeLabel,
                            onSelectDrivingMode = onSelectDrivingMode,
                            onOpenDrivingModes = onOpenDrivingModes?.let { cb ->
                                { onDismiss(); cb() }
                            }
                        )
                    }

                    // Quick App Shortcuts (Maps, Music, Phone, Radio)
                    if (onOpenMapsShortcut != null || onOpenMusicShortcut != null ||
                        onOpenPhoneShortcut != null || onOpenRadioShortcut != null
                    ) {
                        ControlCentreQuickAppsRow(
                            onOpenMaps = onOpenMapsShortcut,
                            onOpenMusic = onOpenMusicShortcut,
                            onOpenPhone = onOpenPhoneShortcut,
                            onOpenRadio = onOpenRadioShortcut,
                            onDismiss = onDismiss
                        )
                    }

                    if (controlCentreShortcuts.isNotEmpty() && onLaunchManagedShortcut != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Pinned Shortcuts",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            com.example.ui.shortcuts.DashboardPinnedShortcutStrip(
                                shortcuts = controlCentreShortcuts,
                                installedApps = installedApps,
                                testTagPrefix = "control_centre_pinned",
                                onLaunchShortcut = { shortcut ->
                                    onDismiss()
                                    onLaunchManagedShortcut(shortcut)
                                }
                            )
                        }
                    }

                    // AutoDeck Tools Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickShortcutButton(
                            label = "Apps",
                            icon = AutoDeckKiaNavGlyphs.gridApps(),
                            testTag = "quick_settings_apps_button",
                            onClick = { playUiClick(); onDismiss(); onOpenInstalledApps() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Widgets",
                            icon = AutoDeckKiaNavGlyphs.widgets(),
                            testTag = "quick_settings_widgets_button",
                            onClick = { playUiClick(); onDismiss(); onOpenWidgets() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Voice",
                            icon = AutoDeckKiaVehicleMediaGlyphs.mic(),
                            testTag = "quick_settings_voice_button",
                            onClick = { playUiClick(); onDismiss(); onTriggerVoice() },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (onOpenSplitScreen != null || onOpenWidgetStudio != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenWidgetStudio != null) {
                                QuickShortcutButton(
                                    label = "Widget Studio",
                                    icon = AutoDeckKiaNavGlyphs.widgets(),
                                    testTag = "quick_settings_widget_studio_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenWidgetStudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenSplitScreen != null) {
                                QuickShortcutButton(
                                    label = "Smart Split Screen",
                                    icon = AutoDeckKiaNavGlyphs.layers(),
                                    testTag = "quick_settings_split_screen_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenSplitScreen() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenDrivingModes != null || onOpenJourneyJournal != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenDrivingModes != null) {
                                QuickShortcutButton(
                                    label = if (activeDrivingModeLabel.isNotBlank()) {
                                        "Modes • $activeDrivingModeLabel"
                                    } else {
                                        "Driving Modes"
                                    },
                                    icon = AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                                    testTag = "quick_settings_driving_modes_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenDrivingModes() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenJourneyJournal != null) {
                                QuickShortcutButton(
                                    label = "Journey Journal",
                                    icon = AutoDeckKiaNavGlyphs.history(),
                                    testTag = "quick_settings_journey_journal_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenJourneyJournal() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenAmbientStudio != null || onOpenUsbFileCentre != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenAmbientStudio != null) {
                                QuickShortcutButton(
                                    label = "Ambient Theme Studio",
                                    icon = AutoDeckKiaNavGlyphs.palette(filled = true),
                                    testTag = "quick_settings_ambient_studio_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenAmbientStudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenUsbFileCentre != null) {
                                QuickShortcutButton(
                                    label = "USB File Centre",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                                    testTag = "quick_settings_usb_file_centre_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenUsbFileCentre() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenAutomationStudio != null || onOpenLayoutSwitcher != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenAutomationStudio != null) {
                                QuickShortcutButton(
                                    label = "Automation Studio",
                                    icon = AutoDeckKiaNavGlyphs.layers(filled = true),
                                    testTag = "quick_settings_automation_studio_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenAutomationStudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenLayoutSwitcher != null) {
                                QuickShortcutButton(
                                    label = "Layout Switcher",
                                    icon = AutoDeckKiaNavGlyphs.gridApps(),
                                    testTag = "quick_settings_layout_switcher_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenLayoutSwitcher() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenDashboardStudio != null) {
                                QuickShortcutButton(
                                    label = "Dashboard Studio",
                                    icon = AutoDeckKiaNavGlyphs.layers(),
                                    testTag = "quick_settings_dashboard_studio_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenDashboardStudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenShortcutManager != null || onOpenScreensaverStudio != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenShortcutManager != null) {
                                QuickShortcutButton(
                                    label = "Shortcut Manager",
                                    icon = AutoDeckKiaNavGlyphs.star(filled = true),
                                    testTag = "quick_settings_shortcut_manager_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenShortcutManager() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenScreensaverStudio != null) {
                                QuickShortcutButton(
                                    label = "Screensaver Studio",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.clock(),
                                    testTag = "quick_settings_screensaver_studio_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenScreensaverStudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenParkingMemory != null || onOpenPhotoGallery != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenParkingMemory != null) {
                                QuickShortcutButton(
                                    label = "Parking Memory",
                                    icon = AutoDeckKiaNavGlyphs.locationPin(filled = true),
                                    testTag = "quick_settings_parking_memory_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenParkingMemory() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenPhotoGallery != null) {
                                QuickShortcutButton(
                                    label = "Photo Gallery",
                                    icon = AutoDeckKiaNavGlyphs.image(filled = true),
                                    testTag = "quick_settings_photo_gallery_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenPhotoGallery() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenMediaLibrary != null || onOpenStartupStudio != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenMediaLibrary != null) {
                                QuickShortcutButton(
                                    label = "Media Library",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                                    testTag = "quick_settings_media_library_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenMediaLibrary() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenStartupStudio != null) {
                                QuickShortcutButton(
                                    label = "Startup Studio",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                                    testTag = "quick_settings_startup_studio_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenStartupStudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenThemeGallery != null || onOpenPerformanceCentre != null || onOpenPermissionCentre != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenThemeGallery != null) {
                                QuickShortcutButton(
                                    label = "Theme Gallery",
                                    icon = AutoDeckKiaNavGlyphs.palette(filled = true),
                                    testTag = "quick_settings_theme_gallery_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenThemeGallery() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenPerformanceCentre != null) {
                                QuickShortcutButton(
                                    label = "System Health",
                                    icon = AutoDeckKiaNavGlyphs.info(filled = true),
                                    testTag = "quick_settings_performance_centre_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenPerformanceCentre() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenPermissionCentre != null) {
                                QuickShortcutButton(
                                    label = "Permissions",
                                    icon = AutoDeckKiaNavGlyphs.shield(filled = true),
                                    testTag = "quick_settings_permission_centre_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenPermissionCentre() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenVoiceCustomizer != null || onOpenPassengerMode != null || onOpenDrivingReminders != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenVoiceCustomizer != null) {
                                QuickShortcutButton(
                                    label = "Voice Commands",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.mic(),
                                    testTag = "quick_settings_voice_customizer_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenVoiceCustomizer() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenPassengerMode != null) {
                                QuickShortcutButton(
                                    label = "Passenger Mode",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                                    testTag = "quick_settings_passenger_mode_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenPassengerMode() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenDrivingReminders != null) {
                                QuickShortcutButton(
                                    label = "Reminders",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.bell(muted = false),
                                    testTag = "quick_settings_driving_reminders_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenDrivingReminders() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenBackupCentre != null || onOpenDisplayCalibration != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onOpenBackupCentre != null) {
                                QuickShortcutButton(
                                    label = "Device Backup",
                                    icon = AutoDeckKiaNavGlyphs.restore(),
                                    testTag = "quick_settings_backup_centre_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenBackupCentre() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenDisplayCalibration != null) {
                                QuickShortcutButton(
                                    label = "Display Cal.",
                                    icon = AutoDeckKiaNavGlyphs.tune(),
                                    testTag = "quick_settings_display_calibration_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenDisplayCalibration() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenUpdateCentre != null) {
                        QuickShortcutButton(
                            label = "System Updates",
                            icon = AutoDeckKiaNavGlyphs.download(),
                            testTag = "quick_settings_update_centre_button",
                            onClick = { playUiClick(); onDismiss(); onOpenUpdateCentre() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Honest device/OS restriction notice strip
                    ControlCentreStatusLimitsStrip(
                        systemStatus = systemStatus,
                        brightnessState = brightnessState,
                        volumeState = volumeState
                    )

                    // Direct System Settings Access (never broken)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickShortcutButton(
                            label = "AutoDeck Settings",
                            icon = AutoDeckKiaNavGlyphs.settings(filled = true),
                            testTag = "quick_settings_autodeck_settings",
                            onClick = { playUiClick(); onDismiss(); onOpenAutoDeckSettings() },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Android Settings",
                            icon = AutoDeckKiaNavGlyphs.externalOpen(),
                            testTag = "quick_settings_android_settings",
                            onClick = { playUiClick(); onDismiss(); onOpenAndroidSettings() },
                            modifier = Modifier.weight(1f)
                        )
                        if (onOpenSearch != null) {
                            QuickShortcutButton(
                                label = "Search",
                                icon = AutoDeckKiaNavGlyphs.search(),
                                testTag = "quick_settings_search_button",
                                onClick = { playUiClick(); onDismiss(); onOpenSearch() },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (onOpenAppUsageDashboard != null || onOpenDeviceManager != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onOpenAppUsageDashboard != null) {
                                QuickShortcutButton(
                                    label = "App Usage",
                                    icon = AutoDeckKiaNavGlyphs.history(),
                                    testTag = "quick_settings_app_usage_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenAppUsageDashboard() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenDeviceManager != null) {
                                QuickShortcutButton(
                                    label = "Device Manager",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                                    testTag = "quick_settings_device_manager_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenDeviceManager() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenWearableManager != null) {
                                QuickShortcutButton(
                                    label = "Wearables",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.clock(filled = false),
                                    testTag = "quick_settings_wearable_manager_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenWearableManager() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenDriverProfiles != null) {
                                QuickShortcutButton(
                                    label = "Profiles",
                                    icon = AutoDeckKiaNavGlyphs.person(filled = false),
                                    testTag = "quick_settings_driver_profiles_button",
                                    onClick = { playUiClick(); onDismiss(); onOpenDriverProfiles() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onOpenDisplaySettings != null || onOpenSoundSettings != null || onOpenSystemBluetoothSettings != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onOpenDisplaySettings != null) {
                                QuickShortcutButton(
                                    label = "Display",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.sun(),
                                    testTag = "quick_settings_display_settings",
                                    onClick = { playUiClick(); onDismiss(); onOpenDisplaySettings() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenSoundSettings != null) {
                                QuickShortcutButton(
                                    label = "Sound",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.volume(),
                                    testTag = "quick_settings_sound_settings",
                                    onClick = { playUiClick(); onDismiss(); onOpenSoundSettings() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (onOpenSystemBluetoothSettings != null) {
                                QuickShortcutButton(
                                    label = "System BT",
                                    icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(),
                                    testTag = "quick_settings_system_bt_settings",
                                    onClick = { playUiClick(); onDismiss(); onOpenSystemBluetoothSettings() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickToggleTile(
    label: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    available: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        enabled = available,
        shape = RoundedCornerShape(14.dp),
        color = if (available && active) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(
            1.dp,
            if (available && active) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (available) 1f else 0.5f)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (available) label else "$label unavailable",
                tint = if (available && active) palette.accent else palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (available) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickShortcutButton(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
