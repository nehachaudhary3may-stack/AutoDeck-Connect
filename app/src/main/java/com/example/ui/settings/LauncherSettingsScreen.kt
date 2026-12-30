package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.SoundPreset
import com.example.data.LauncherPreferences
import com.example.data.ShortcutSlot
import com.example.data.VideoScaleMode
import com.example.data.WelcomeVideoSource
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.components.OemPanelCard
import com.example.ui.components.OemTopStatusBar
import com.example.ui.drawer.AppDrawableIcon
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.WakeWordUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LauncherSettingsScreen(
    systemStatus: SystemStatusState,
    preferences: LauncherPreferences,
    isDefaultHomeLauncher: Boolean,
    hasNotificationAccess: Boolean,
    isImportingVideo: Boolean,
    installedApps: List<InstalledApp>,
    initialPickerSlot: ShortcutSlot?,
    resolvedSlotLabel: (ShortcutSlot) -> String?,
    onBackToHome: () -> Unit,
    onBluetoothClick: () -> Unit,
    onDriverNameChange: (String) -> Unit,
    onWelcomeAnnouncementEnabledChange: (Boolean) -> Unit,
    onSafetyReminderEnabledChange: (Boolean) -> Unit,
    onSafetyReminderVoiceEnabledChange: (Boolean) -> Unit,
    onPreviewStartupSequenceClick: () -> Unit,
    onWelcomeVideoEnabledChange: (Boolean) -> Unit,
    onImportVideoSelected: (Uri) -> Unit,
    onPreviewVideoClick: () -> Unit,
    onResetDefaultVideoClick: () -> Unit,
    onClearVideoClick: () -> Unit,
    onScaleModeChange: (VideoScaleMode) -> Unit,
    onMutedChange: (Boolean) -> Unit,
    onPlayOnWakeChange: (Boolean) -> Unit,
    onMinSleepSecondsChange: (Int) -> Unit,
    onUiSoundsEnabledChange: (Boolean) -> Unit,
    onUiSoundVolumeChange: (Int) -> Unit,
    onUiSoundVolumePreview: () -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onConfigureMediaAccessClick: () -> Unit,
    onOpenInstalledAppsClick: () -> Unit,
    onOpenAndroidSettingsClick: () -> Unit,
    onAssignShortcut: (ShortcutSlot, String, String?) -> Unit,
    voiceAvailability: OfflineVoiceAvailability = OfflineVoiceAvailability(),
    wakeWordState: WakeWordUiState = WakeWordUiState(),
    onWakeWordEnabledChange: (Boolean) -> Unit = {},
    onImportVoskModelSelected: (Uri) -> Unit = {},
    onRemoveVoskModelClick: () -> Unit = {},
    onToggleMicTestClick: () -> Unit = {},
    onToggleWakeWordTestClick: () -> Unit = {},
    onVoiceResponseEnabledChange: (Boolean) -> Unit = {},
    onVoiceResponseVolumeChange: (Int) -> Unit = {},
    onVoiceResponseVolumePreview: () -> Unit = {},
    onVoiceCommandsEnabledChange: (Boolean) -> Unit = {},
    onVoiceLanguageSelected: (String) -> Unit = {},
    onRequestMicPermissionClick: () -> Unit = {},
    onRequestNotificationPermissionClick: () -> Unit = {},
    onOpenAppSettingsClick: () -> Unit = {},
    onRefreshVoiceAvailabilityClick: () -> Unit = {},
    onOpenVoiceInputSettingsClick: () -> Unit = {},
    onTestVoiceRecognitionClick: () -> Unit = {},
    activeTtsVoiceLabel: String = "",
    onMaleVoicePreferredChange: (Boolean) -> Unit = {},
    onOpenVoiceCustomizerClick: (() -> Unit)? = null,
    onOpenVoiceFeedbackStudioClick: (() -> Unit)? = null,
    onApplyTheme: (AutoDeckThemeId, Boolean) -> Unit = { _, _ -> },
    onApplyCustomTheme: (CustomThemeColors) -> Unit = {},
    onImportWallpaper: (Uri) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onWallpaperDimChange: (Int) -> Unit = {},
    onResetThemeToDefault: () -> Unit = {},
    onApplyIconPack: (AutoDeckIconStyle, IconSizePreset, IconShapePreset) -> Unit = { _, _, _ -> },
    onSelectIconSize: (IconSizePreset) -> Unit = {},
    onSelectIconShape: (IconShapePreset) -> Unit = {},
    onRestoreOriginalIcons: () -> Unit = {},
    onAutoCoordinateIconsChange: (Boolean) -> Unit = {},
    onNotificationPanelEnabledChange: (Boolean) -> Unit = {},
    onHideSensitiveNotificationsChange: (Boolean) -> Unit = {},
    onUpdateNotificationAppFilter: (allowAll: Boolean, allowedPackages: Set<String>) -> Unit = { _, _ -> },
    audioCapabilities: AudioHardwareCapabilities = AudioHardwareCapabilities(),
    onEqMasterEnabledChange: (Boolean) -> Unit = {},
    onEqConcertModeEnabledChange: (Boolean) -> Unit = {},
    onEqBassBoostEnabledChange: (Boolean) -> Unit = {},
    onEqPresetSelected: (SoundPreset) -> Unit = {},
    onEqBandLevelChange: (Int, Float) -> Unit = { _, _ -> },
    onEqToneChange: (Float, Float, Float) -> Unit = { _, _, _ -> },
    onOpenEqualizerClick: () -> Unit = {},
    onEqRestoreDefaultsClick: () -> Unit = {},
    onEditVehicleProfileClick: () -> Unit = {},
    onResetVehicleProfileClick: () -> Unit = {},
    onScreensaverClockStyleChange: (DynamicClockStyle) -> Unit = {},
    onScreensaverThemeModeChange: (ScreensaverThemeMode) -> Unit = {},
    onScreensaverTapToExitChange: (Boolean) -> Unit = {},
    onScreensaverShowSecondsChange: (Boolean) -> Unit = {},
    onPreviewScreensaverClick: () -> Unit = {},
    onOpenScreensaverStudioClick: (() -> Unit)? = null,
    onOpenStartupStudioClick: (() -> Unit)? = null,
    onOpenThemeGalleryClick: (() -> Unit)? = null,
    onOpenPerformanceCentreClick: (() -> Unit)? = null,
    onOpenPermissionCentreClick: (() -> Unit)? = null,
    onOpenBackupCentreClick: (() -> Unit)? = null,
    onOpenDisplayCalibrationClick: (() -> Unit)? = null,
    onOpenUpdateCentreClick: (() -> Unit)? = null,
    onOpenWearableManagerClick: (() -> Unit)? = null,
    onOpenDriverProfilesClick: (() -> Unit)? = null,
    onGlobalExpiryRemindersChange: (Boolean) -> Unit = {},
    onDefaultExpiryReminderDaysChange: (Int) -> Unit = {},
    onDocumentExpiryReminderDaysChange: (documentId: String, days: Int?) -> Unit = { _, _ -> },
    onOpenValetMode: () -> Unit = {},
    onToggleQuietMode: () -> Unit = {},
    onUpdateQuietModeConfig: (com.example.menu.QuietModeConfig) -> Unit = {},
    onOpenPassengerMode: (() -> Unit)? = null,
    onOpenDrivingReminders: (() -> Unit)? = null,
    onOpenSmartAppDockClick: (() -> Unit)? = null,
    onOpenRecentActivityClick: (() -> Unit)? = null,
    onOpenWallpaperStudioClick: (() -> Unit)? = null,
    motionConfig: com.example.ui.motion.AutoDeckMotionConfig = com.example.ui.motion.AutoDeckMotionConfig(),
    onMotionConfigChange: (com.example.ui.motion.AutoDeckMotionConfig) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current
    val palette = LocalAutoDeckTheme.current
    var activePickerSlot by remember(initialPickerSlot) { mutableStateOf(initialPickerSlot) }

    val openMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportVideoSelected(uri)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
    ) {
        ThemeDecorativeBackground(
            palette = palette,
            intensity = 0.65f,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            OemTopStatusBar(
                systemStatus = systemStatus,
                onHomeClick = onBackToHome,
                onLauncherSettingsClick = {},
                onBluetoothClick = onBluetoothClick,
                isHomeHighlighted = false
            )

            // Screen Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBackToHome()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenInstalledAppsClick()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("settings_open_apps_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.gridApps(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_open_installed_apps), maxLines = 1)
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenAndroidSettingsClick()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("settings_open_android_settings_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.settings(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_open_android_settings), maxLines = 1)
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                val useTwoColumns = maxWidth >= 680.dp

                if (useTwoColumns) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ThemeCustomizationSection(
                                preferences = preferences,
                                onApplyTheme = onApplyTheme,
                                onApplyCustomTheme = onApplyCustomTheme,
                                onImportWallpaper = onImportWallpaper,
                                onClearWallpaper = onClearWallpaper,
                                onWallpaperDimChange = onWallpaperDimChange,
                                onResetThemeToDefault = onResetThemeToDefault,
                                onOpenThemeGallery = onOpenThemeGalleryClick
                            )
                            com.example.ui.motion.MotionSettingsSection(
                                config = motionConfig,
                                onConfigChange = onMotionConfigChange
                            )
                            IconPackSettingsSection(
                                preferences = preferences,
                                installedApps = installedApps,
                                onApplyIconPack = onApplyIconPack,
                                onSelectIconSize = onSelectIconSize,
                                onSelectIconShape = onSelectIconShape,
                                onRestoreOriginalIcons = onRestoreOriginalIcons,
                                onAutoCoordinateIconsChange = onAutoCoordinateIconsChange
                            )
                            ValetQuietModesSection(
                                preferences = preferences,
                                onOpenValetMode = onOpenValetMode,
                                onToggleQuietMode = onToggleQuietMode,
                                onUpdateQuietModeConfig = onUpdateQuietModeConfig,
                                onOpenPassengerMode = onOpenPassengerMode
                            )
                            VehicleProfileSettingsSection(
                                vehicleProfile = preferences.vehicleProfile,
                                onEditVehicleProfileClick = onEditVehicleProfileClick,
                                onResetVehicleProfileClick = onResetVehicleProfileClick
                            )
                            DriverWelcomeAndSafetySection(
                                preferences = preferences,
                                onDriverNameChange = onDriverNameChange,
                                onWelcomeAnnouncementEnabledChange = onWelcomeAnnouncementEnabledChange,
                                onSafetyReminderEnabledChange = onSafetyReminderEnabledChange,
                                onSafetyReminderVoiceEnabledChange = onSafetyReminderVoiceEnabledChange,
                                onPreviewStartupSequenceClick = onPreviewStartupSequenceClick,
                                onOpenStartupStudioClick = onOpenStartupStudioClick
                            )
                            WelcomeVideoSettingsSection(
                                preferences = preferences,
                                isImportingVideo = isImportingVideo,
                                onEnabledChange = onWelcomeVideoEnabledChange,
                                onSelectMp4Click = { openMp4Launcher.launch(arrayOf("video/mp4", "video/*")) },
                                onPreviewClick = onPreviewVideoClick,
                                onResetDefaultClick = onResetDefaultVideoClick,
                                onClearClick = onClearVideoClick,
                                onScaleModeChange = onScaleModeChange,
                                onMutedChange = onMutedChange,
                                onPlayOnWakeChange = onPlayOnWakeChange,
                                onMinSleepSecondsChange = onMinSleepSecondsChange
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.9f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            EqualizerSettingsSection(
                                config = preferences.equalizerConfig,
                                capabilities = audioCapabilities,
                                onMasterEnabledChange = onEqMasterEnabledChange,
                                onConcertModeEnabledChange = onEqConcertModeEnabledChange,
                                onBassBoostEnabledChange = onEqBassBoostEnabledChange,
                                onSelectPreset = onEqPresetSelected,
                                onBandLevelChange = onEqBandLevelChange,
                                onToneChange = onEqToneChange,
                                onOpenEqualizerClick = onOpenEqualizerClick,
                                onRestoreDefaultsClick = onEqRestoreDefaultsClick
                            )
                            ScreensaverSettingsSection(
                                preferences = preferences,
                                onSelectClockStyle = onScreensaverClockStyleChange,
                                onSelectThemeMode = onScreensaverThemeModeChange,
                                onTapToExitChange = onScreensaverTapToExitChange,
                                onShowSecondsChange = onScreensaverShowSecondsChange,
                                onPreviewScreensaverClick = onPreviewScreensaverClick,
                                onOpenScreensaverStudioClick = onOpenScreensaverStudioClick
                            )
                            NotificationSettingsSection(
                                preferences = preferences,
                                hasNotificationAccess = hasNotificationAccess,
                                installedApps = installedApps,
                                onEnabledChange = onNotificationPanelEnabledChange,
                                onHideSensitiveChange = onHideSensitiveNotificationsChange,
                                onUpdateAppFilter = onUpdateNotificationAppFilter,
                                onOpenNotificationAccessSettings = onConfigureMediaAccessClick
                            )
                            ExpiryReminderSettingsSection(
                                vehicleProfile = preferences.vehicleProfile,
                                onGlobalEnabledChange = onGlobalExpiryRemindersChange,
                                onDefaultReminderDaysChange = onDefaultExpiryReminderDaysChange,
                                onDocumentReminderDaysChange = onDocumentExpiryReminderDaysChange,
                                onOpenDrivingReminderCentre = onOpenDrivingReminders
                            )
                            OfflineVoiceSettingsSection(
                                preferences = preferences,
                                availability = voiceAvailability,
                                wakeWordState = wakeWordState,
                                onWakeWordEnabledChange = onWakeWordEnabledChange,
                                onImportVoskModelSelected = onImportVoskModelSelected,
                                onRemoveVoskModelClick = onRemoveVoskModelClick,
                                onToggleMicTestClick = onToggleMicTestClick,
                                onToggleWakeWordTestClick = onToggleWakeWordTestClick,
                                onVoiceResponseEnabledChange = onVoiceResponseEnabledChange,
                                onVoiceResponseVolumeChange = onVoiceResponseVolumeChange,
                                onVoiceResponseVolumePreview = onVoiceResponseVolumePreview,
                                onVoiceCommandsEnabledChange = onVoiceCommandsEnabledChange,
                                onVoiceLanguageSelected = onVoiceLanguageSelected,
                                onRequestMicPermissionClick = onRequestMicPermissionClick,
                                onRequestNotificationPermissionClick = onRequestNotificationPermissionClick,
                                onOpenAppSettingsClick = onOpenAppSettingsClick,
                                onRefreshAvailabilityClick = onRefreshVoiceAvailabilityClick,
                                onOpenVoiceInputSettingsClick = onOpenVoiceInputSettingsClick,
                                onTestVoiceRecognitionClick = onTestVoiceRecognitionClick,
                                activeTtsVoiceLabel = activeTtsVoiceLabel,
                                onMaleVoicePreferredChange = onMaleVoicePreferredChange,
                                onOpenVoiceCustomizerClick = onOpenVoiceCustomizerClick,
                                onOpenVoiceFeedbackStudioClick = onOpenVoiceFeedbackStudioClick
                            )
                            InterfaceSoundsSection(
                                enabled = preferences.uiSoundsEnabled,
                                volumePercent = preferences.uiSoundVolumePercent,
                                onEnabledChange = onUiSoundsEnabledChange,
                                onVolumePercentChange = onUiSoundVolumeChange,
                                onVolumePreview = onUiSoundVolumePreview
                            )
                            StartupAndHeadUnitSection(
                                isDefaultHomeLauncher = isDefaultHomeLauncher,
                                hasNotificationAccess = hasNotificationAccess,
                                onSetDefaultHomeClick = onSetDefaultHomeClick,
                                onConfigureMediaAccessClick = onConfigureMediaAccessClick,
                                onOpenPerformanceCentreClick = onOpenPerformanceCentreClick,
                                onOpenPermissionCentreClick = onOpenPermissionCentreClick,
                                onOpenBackupCentreClick = onOpenBackupCentreClick,
                                onOpenDisplayCalibrationClick = onOpenDisplayCalibrationClick,
                                onOpenUpdateCentreClick = onOpenUpdateCentreClick,
                                onOpenWearableManagerClick = onOpenWearableManagerClick,
                                onOpenDriverProfilesClick = onOpenDriverProfilesClick,
                                onOpenSmartAppDockClick = onOpenSmartAppDockClick,
                                onOpenRecentActivityClick = onOpenRecentActivityClick,
                                onOpenWallpaperStudioClick = onOpenWallpaperStudioClick
                            )
                            ShortcutMappingSection(
                                preferences = preferences,
                                resolvedSlotLabel = resolvedSlotLabel,
                                onSlotClick = {
                                    playUiClick()
                                    activePickerSlot = it
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ThemeCustomizationSection(
                            preferences = preferences,
                            onApplyTheme = onApplyTheme,
                            onApplyCustomTheme = onApplyCustomTheme,
                            onImportWallpaper = onImportWallpaper,
                            onClearWallpaper = onClearWallpaper,
                            onWallpaperDimChange = onWallpaperDimChange,
                            onResetThemeToDefault = onResetThemeToDefault,
                            onOpenThemeGallery = onOpenThemeGalleryClick
                        )
                        com.example.ui.motion.MotionSettingsSection(
                            config = motionConfig,
                            onConfigChange = onMotionConfigChange
                        )
                        IconPackSettingsSection(
                            preferences = preferences,
                            installedApps = installedApps,
                            onApplyIconPack = onApplyIconPack,
                            onSelectIconSize = onSelectIconSize,
                            onSelectIconShape = onSelectIconShape,
                            onRestoreOriginalIcons = onRestoreOriginalIcons,
                            onAutoCoordinateIconsChange = onAutoCoordinateIconsChange
                        )
                        ValetQuietModesSection(
                            preferences = preferences,
                            onOpenValetMode = onOpenValetMode,
                            onToggleQuietMode = onToggleQuietMode,
                            onUpdateQuietModeConfig = onUpdateQuietModeConfig,
                            onOpenPassengerMode = onOpenPassengerMode
                        )
                        EqualizerSettingsSection(
                            config = preferences.equalizerConfig,
                            capabilities = audioCapabilities,
                            onMasterEnabledChange = onEqMasterEnabledChange,
                            onConcertModeEnabledChange = onEqConcertModeEnabledChange,
                            onBassBoostEnabledChange = onEqBassBoostEnabledChange,
                            onSelectPreset = onEqPresetSelected,
                            onBandLevelChange = onEqBandLevelChange,
                            onToneChange = onEqToneChange,
                            onOpenEqualizerClick = onOpenEqualizerClick,
                            onRestoreDefaultsClick = onEqRestoreDefaultsClick
                        )
                        ScreensaverSettingsSection(
                            preferences = preferences,
                            onSelectClockStyle = onScreensaverClockStyleChange,
                            onSelectThemeMode = onScreensaverThemeModeChange,
                            onTapToExitChange = onScreensaverTapToExitChange,
                            onShowSecondsChange = onScreensaverShowSecondsChange,
                            onPreviewScreensaverClick = onPreviewScreensaverClick,
                            onOpenScreensaverStudioClick = onOpenScreensaverStudioClick
                        )
                        NotificationSettingsSection(
                            preferences = preferences,
                            hasNotificationAccess = hasNotificationAccess,
                            installedApps = installedApps,
                            onEnabledChange = onNotificationPanelEnabledChange,
                            onHideSensitiveChange = onHideSensitiveNotificationsChange,
                            onUpdateAppFilter = onUpdateNotificationAppFilter,
                            onOpenNotificationAccessSettings = onConfigureMediaAccessClick
                        )
                        ExpiryReminderSettingsSection(
                            vehicleProfile = preferences.vehicleProfile,
                            onGlobalEnabledChange = onGlobalExpiryRemindersChange,
                            onDefaultReminderDaysChange = onDefaultExpiryReminderDaysChange,
                            onDocumentReminderDaysChange = onDocumentExpiryReminderDaysChange,
                            onOpenDrivingReminderCentre = onOpenDrivingReminders
                        )
                        VehicleProfileSettingsSection(
                            vehicleProfile = preferences.vehicleProfile,
                            onEditVehicleProfileClick = onEditVehicleProfileClick,
                            onResetVehicleProfileClick = onResetVehicleProfileClick
                        )
                        DriverWelcomeAndSafetySection(
                            preferences = preferences,
                            onDriverNameChange = onDriverNameChange,
                            onWelcomeAnnouncementEnabledChange = onWelcomeAnnouncementEnabledChange,
                            onSafetyReminderEnabledChange = onSafetyReminderEnabledChange,
                            onSafetyReminderVoiceEnabledChange = onSafetyReminderVoiceEnabledChange,
                            onPreviewStartupSequenceClick = onPreviewStartupSequenceClick,
                            onOpenStartupStudioClick = onOpenStartupStudioClick
                        )
                        OfflineVoiceSettingsSection(
                            preferences = preferences,
                            availability = voiceAvailability,
                            wakeWordState = wakeWordState,
                            onWakeWordEnabledChange = onWakeWordEnabledChange,
                            onImportVoskModelSelected = onImportVoskModelSelected,
                            onRemoveVoskModelClick = onRemoveVoskModelClick,
                            onToggleMicTestClick = onToggleMicTestClick,
                            onToggleWakeWordTestClick = onToggleWakeWordTestClick,
                            onVoiceResponseEnabledChange = onVoiceResponseEnabledChange,
                            onVoiceResponseVolumeChange = onVoiceResponseVolumeChange,
                            onVoiceResponseVolumePreview = onVoiceResponseVolumePreview,
                            onVoiceCommandsEnabledChange = onVoiceCommandsEnabledChange,
                            onVoiceLanguageSelected = onVoiceLanguageSelected,
                            onRequestMicPermissionClick = onRequestMicPermissionClick,
                            onRequestNotificationPermissionClick = onRequestNotificationPermissionClick,
                            onOpenAppSettingsClick = onOpenAppSettingsClick,
                            onRefreshAvailabilityClick = onRefreshVoiceAvailabilityClick,
                            onOpenVoiceInputSettingsClick = onOpenVoiceInputSettingsClick,
                            onTestVoiceRecognitionClick = onTestVoiceRecognitionClick,
                            activeTtsVoiceLabel = activeTtsVoiceLabel,
                            onMaleVoicePreferredChange = onMaleVoicePreferredChange,
                            onOpenVoiceCustomizerClick = onOpenVoiceCustomizerClick,
                            onOpenVoiceFeedbackStudioClick = onOpenVoiceFeedbackStudioClick
                        )
                        InterfaceSoundsSection(
                            enabled = preferences.uiSoundsEnabled,
                            volumePercent = preferences.uiSoundVolumePercent,
                            onEnabledChange = onUiSoundsEnabledChange,
                            onVolumePercentChange = onUiSoundVolumeChange,
                            onVolumePreview = onUiSoundVolumePreview
                        )
                        WelcomeVideoSettingsSection(
                            preferences = preferences,
                            isImportingVideo = isImportingVideo,
                            onEnabledChange = onWelcomeVideoEnabledChange,
                            onSelectMp4Click = { openMp4Launcher.launch(arrayOf("video/mp4", "video/*")) },
                            onPreviewClick = onPreviewVideoClick,
                            onResetDefaultClick = onResetDefaultVideoClick,
                            onClearClick = onClearVideoClick,
                            onScaleModeChange = onScaleModeChange,
                            onMutedChange = onMutedChange,
                            onPlayOnWakeChange = onPlayOnWakeChange,
                            onMinSleepSecondsChange = onMinSleepSecondsChange
                        )
                        StartupAndHeadUnitSection(
                            isDefaultHomeLauncher = isDefaultHomeLauncher,
                            hasNotificationAccess = hasNotificationAccess,
                            onSetDefaultHomeClick = onSetDefaultHomeClick,
                            onConfigureMediaAccessClick = onConfigureMediaAccessClick,
                            onOpenPerformanceCentreClick = onOpenPerformanceCentreClick,
                            onOpenPermissionCentreClick = onOpenPermissionCentreClick,
                            onOpenBackupCentreClick = onOpenBackupCentreClick,
                            onOpenDisplayCalibrationClick = onOpenDisplayCalibrationClick,
                            onOpenUpdateCentreClick = onOpenUpdateCentreClick,
                            onOpenWearableManagerClick = onOpenWearableManagerClick,
                            onOpenDriverProfilesClick = onOpenDriverProfilesClick,
                            onOpenSmartAppDockClick = onOpenSmartAppDockClick,
                            onOpenRecentActivityClick = onOpenRecentActivityClick,
                            onOpenWallpaperStudioClick = onOpenWallpaperStudioClick
                        )
                        ShortcutMappingSection(
                            preferences = preferences,
                            resolvedSlotLabel = resolvedSlotLabel,
                            onSlotClick = {
                                playUiClick()
                                activePickerSlot = it
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }

    activePickerSlot?.let { slot ->
        ShortcutAppPickerDialog(
            slot = slot,
            currentPackage = preferences.shortcutPackageFor(slot),
            installedApps = installedApps,
            onDismiss = { activePickerSlot = null },
            onSelectAutoDetect = {
                onAssignShortcut(slot, "", null)
                activePickerSlot = null
            },
            onSelectApp = { app ->
                onAssignShortcut(slot, app.packageName, app.label)
                activePickerSlot = null
            }
        )
    }
}

@Composable
private fun DriverWelcomeAndSafetySection(
    preferences: LauncherPreferences,
    onDriverNameChange: (String) -> Unit,
    onWelcomeAnnouncementEnabledChange: (Boolean) -> Unit,
    onSafetyReminderEnabledChange: (Boolean) -> Unit,
    onSafetyReminderVoiceEnabledChange: (Boolean) -> Unit,
    onPreviewStartupSequenceClick: () -> Unit,
    onOpenStartupStudioClick: (() -> Unit)? = null
) {
    val playUiClick = LocalUiSoundFeedback.current
    val palette = LocalAutoDeckTheme.current
    var draftName by remember { mutableStateOf(preferences.driverName) }

    LaunchedEffect(preferences.driverName) {
        if (draftName.trim() != preferences.driverName) {
            draftName = preferences.driverName
        }
    }

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = Modifier.testTag("settings_driver_welcome_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionTitle(
                icon = AutoDeckKiaNavGlyphs.shield(filled = true),
                title = stringResource(R.string.settings_section_driver_welcome)
            )

            OutlinedTextField(
                value = draftName,
                onValueChange = { updated ->
                    val sanitized = updated.replace("\n", "").take(48)
                    draftName = sanitized
                    onDriverNameChange(sanitized)
                },
                label = {
                    Text(text = stringResource(R.string.settings_driver_name_label))
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.settings_driver_name_hint),
                        color = palette.textSecondary.copy(alpha = 0.7f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.person(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accent,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.panelElevated.copy(alpha = 0.65f),
                    unfocusedContainerColor = palette.panelElevated.copy(alpha = 0.45f),
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_driver_name_input")
            )

            SettingsToggleRow(
                title = stringResource(R.string.settings_welcome_announcement),
                subtitle = stringResource(R.string.settings_welcome_announcement_desc),
                checked = preferences.welcomeAnnouncementEnabled,
                onCheckedChange = { enabled ->
                    playUiClick()
                    onWelcomeAnnouncementEnabledChange(enabled)
                },
                testTag = "settings_welcome_announcement_toggle"
            )

            HorizontalDivider(color = palette.borderSubtle)

            SettingsToggleRow(
                title = stringResource(R.string.settings_safety_reminder),
                subtitle = stringResource(R.string.settings_safety_reminder_desc),
                checked = preferences.safetyReminderEnabled,
                onCheckedChange = { enabled ->
                    playUiClick()
                    onSafetyReminderEnabledChange(enabled)
                },
                testTag = "settings_safety_reminder_toggle"
            )

            SettingsToggleRow(
                title = stringResource(R.string.settings_safety_reminder_voice),
                subtitle = stringResource(R.string.settings_safety_reminder_voice_desc),
                checked = preferences.safetyReminderVoiceEnabled,
                onCheckedChange = { enabled ->
                    playUiClick()
                    onSafetyReminderVoiceEnabledChange(enabled)
                },
                testTag = "settings_safety_voice_toggle"
            )

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onPreviewStartupSequenceClick()
                },
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.75f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_preview_startup_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.play(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_preview_startup_sequence),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onOpenStartupStudioClick != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenStartupStudioClick()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_startup_studio_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.startup_studio_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InterfaceSoundsSection(
    enabled: Boolean,
    volumePercent: Int,
    onEnabledChange: (Boolean) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onVolumePreview: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var sliderValue by remember { mutableFloatStateOf(volumePercent.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(volumePercent, isDragging) {
        if (!isDragging) {
            sliderValue = volumePercent.toFloat()
        }
    }

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = Modifier.testTag("settings_interface_sounds_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionTitle(
                icon = AutoDeckKiaVehicleMediaGlyphs.volume(muted = !enabled),
                title = stringResource(R.string.settings_section_interface_sounds)
            )

            // 1. Master UI Sounds Toggle with unmistakable ON/OFF status badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panelElevated.copy(alpha = 0.55f))
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
                    .clickable { onEnabledChange(!enabled) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_ui_sounds_title),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary
                        )
                        Surface(
                            color = if (enabled) {
                                palette.statusGreen.copy(alpha = 0.18f)
                            } else {
                                palette.textSecondary.copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                1.dp,
                                if (enabled) palette.statusGreen.copy(alpha = 0.55f) else palette.borderSubtle
                            )
                        ) {
                            Text(
                                text = stringResource(
                                    if (enabled) R.string.settings_status_on else R.string.settings_status_off
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (enabled) palette.statusGreen else palette.textSecondary,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("settings_ui_sounds_status")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.settings_ui_sounds_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelMid,
                        uncheckedBorderColor = palette.borderSubtle
                    ),
                    modifier = Modifier.testTag("settings_ui_sounds_toggle")
                )
            }

            // 2. Isolated UI Sound Volume Slider
            Surface(
                color = palette.panelElevated.copy(alpha = if (enabled) 0.65f else 0.35f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val displayedPercent = sliderValue.roundToInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.settings_ui_sound_volume_title),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (enabled) palette.textPrimary else palette.textSecondary
                        )
                        Text(
                            text = when {
                                !enabled -> stringResource(R.string.settings_status_off)
                                displayedPercent == 0 -> stringResource(R.string.settings_ui_sound_muted)
                                else -> "$displayedPercent%"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (enabled) palette.accent else palette.textSecondary,
                            modifier = Modifier.testTag("settings_ui_sound_volume_value")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                            contentDescription = null,
                            tint = if (enabled) palette.textSecondary else palette.textSecondary.copy(alpha = 0.45f),
                            modifier = Modifier.size(22.dp)
                        )
                        Slider(
                            value = sliderValue,
                            onValueChange = { value ->
                                isDragging = true
                                sliderValue = value
                                onVolumePercentChange(value.roundToInt().coerceIn(0, 100))
                            },
                            onValueChangeFinished = {
                                isDragging = false
                                onVolumePreview()
                            },
                            valueRange = 0f..100f,
                            enabled = enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.sliderTrackBg,
                                disabledThumbColor = palette.textSecondary.copy(alpha = 0.55f),
                                disabledActiveTrackColor = palette.textSecondary.copy(alpha = 0.30f),
                                disabledInactiveTrackColor = palette.sliderTrackBg.copy(alpha = 0.50f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_ui_sound_volume_slider")
                        )
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                            contentDescription = null,
                            tint = if (enabled) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.45f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Text(
                        text = stringResource(
                            if (enabled) {
                                R.string.settings_ui_sound_volume_note
                            } else {
                                R.string.settings_ui_sound_volume_disabled
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeVideoSettingsSection(
    preferences: LauncherPreferences,
    isImportingVideo: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onSelectMp4Click: () -> Unit,
    onPreviewClick: () -> Unit,
    onResetDefaultClick: () -> Unit,
    onClearClick: () -> Unit,
    onScaleModeChange: (VideoScaleMode) -> Unit,
    onMutedChange: (Boolean) -> Unit,
    onPlayOnWakeChange: (Boolean) -> Unit,
    onMinSleepSecondsChange: (Int) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionTitle(
                icon = AutoDeckKiaVehicleMediaGlyphs.video(),
                title = stringResource(R.string.settings_section_welcome)
            )

            // Master Enable/Disable Switch
            SettingsToggleRow(
                title = stringResource(R.string.settings_welcome_enabled),
                subtitle = stringResource(R.string.settings_welcome_enabled_desc),
                checked = preferences.welcomeVideoEnabled,
                onCheckedChange = onEnabledChange,
                testTag = "settings_welcome_toggle"
            )

            // Current Video File Card
            Surface(
                color = palette.panelElevated.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val titleText = when (preferences.videoSource) {
                                WelcomeVideoSource.NONE -> "No welcome video selected"
                                else -> preferences.videoDisplayName.ifBlank {
                                    stringResource(R.string.welcome_video_default_name)
                                }
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val metaParts = buildList {
                                when (preferences.videoSource) {
                                    WelcomeVideoSource.BUNDLED_DEFAULT -> add("Offline Bundled")
                                    WelcomeVideoSource.CUSTOM_INTERNAL -> add("Offline Local Copy")
                                    WelcomeVideoSource.NONE -> add("Disabled")
                                }
                                if (preferences.videoDurationMs > 0L) {
                                    val secs = (preferences.videoDurationMs / 1000L).coerceAtLeast(1L)
                                    add(String.format(Locale.US, "%ds", secs))
                                }
                                if (preferences.videoResolutionLabel.isNotBlank()) {
                                    add(preferences.videoResolutionLabel)
                                }
                            }
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }

                        if (isImportingVideo) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSelectMp4Click,
                            enabled = !isImportingVideo,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_import_mp4_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.upload(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_import_mp4),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onPreviewClick,
                            enabled = !isImportingVideo && preferences.videoSource != WelcomeVideoSource.NONE,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("settings_preview_video_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.play(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.settings_preview_video), maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = onResetDefaultClick,
                            enabled = !isImportingVideo,
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                            modifier = Modifier.testTag("settings_reset_default_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.restore(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.settings_reset_default_video))
                        }

                        TextButton(
                            onClick = onClearClick,
                            enabled = !isImportingVideo && preferences.videoSource != WelcomeVideoSource.NONE,
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                            modifier = Modifier.testTag("settings_clear_video_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.delete(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.settings_clear_video))
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Video Scaling Mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_scale_mode),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OemChoiceChip(
                        label = stringResource(R.string.settings_scale_fill),
                        selected = preferences.scaleMode == VideoScaleMode.FILL,
                        onClick = { onScaleModeChange(VideoScaleMode.FILL) }
                    )
                    OemChoiceChip(
                        label = stringResource(R.string.settings_scale_fit),
                        selected = preferences.scaleMode == VideoScaleMode.FIT,
                        onClick = { onScaleModeChange(VideoScaleMode.FIT) }
                    )
                }
            }

            SettingsToggleRow(
                title = stringResource(R.string.settings_mute_audio),
                subtitle = null,
                checked = preferences.muted,
                onCheckedChange = onMutedChange,
                testTag = "settings_mute_toggle"
            )

            HorizontalDivider(color = palette.borderSubtle)

            // ACC Wake Settings
            SettingsToggleRow(
                title = stringResource(R.string.settings_play_on_wake),
                subtitle = stringResource(R.string.settings_play_on_wake_desc),
                checked = preferences.playOnWakeEnabled,
                onCheckedChange = onPlayOnWakeChange,
                testTag = "settings_wake_toggle"
            )

            if (preferences.playOnWakeEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_sleep_threshold),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presets = listOf(15 to "15s", 30 to "30s", 60 to "1m", 120 to "2m", 300 to "5m")
                        presets.forEach { (sec, label) ->
                            OemChoiceChip(
                                label = label,
                                selected = preferences.minSleepSecondsForWake == sec,
                                onClick = { onMinSleepSecondsChange(sec) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupAndHeadUnitSection(
    isDefaultHomeLauncher: Boolean,
    hasNotificationAccess: Boolean,
    onSetDefaultHomeClick: () -> Unit,
    onConfigureMediaAccessClick: () -> Unit,
    onOpenPerformanceCentreClick: (() -> Unit)? = null,
    onOpenPermissionCentreClick: (() -> Unit)? = null,
    onOpenBackupCentreClick: (() -> Unit)? = null,
    onOpenDisplayCalibrationClick: (() -> Unit)? = null,
    onOpenUpdateCentreClick: (() -> Unit)? = null,
    onOpenWearableManagerClick: (() -> Unit)? = null,
    onOpenDriverProfilesClick: (() -> Unit)? = null,
    onOpenSmartAppDockClick: (() -> Unit)? = null,
    onOpenRecentActivityClick: (() -> Unit)? = null,
    onOpenWallpaperStudioClick: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionTitle(
                icon = AutoDeckKiaNavGlyphs.home(),
                title = stringResource(R.string.settings_section_startup)
            )

            // Default Home Launcher Status
            StatusActionCard(
                title = stringResource(R.string.settings_default_home_title),
                subtitle = stringResource(
                    if (isDefaultHomeLauncher) {
                        R.string.settings_default_home_active
                    } else {
                        R.string.settings_default_home_inactive
                    }
                ),
                isHealthy = isDefaultHomeLauncher,
                actionLabel = stringResource(R.string.settings_set_default_home),
                actionTestTag = "settings_set_default_home_button",
                onActionClick = onSetDefaultHomeClick
            )

            // Notification Access / MediaSession Status
            StatusActionCard(
                title = stringResource(R.string.settings_media_access_title),
                subtitle = stringResource(
                    if (hasNotificationAccess) {
                        R.string.settings_media_access_granted
                    } else {
                        R.string.settings_media_access_denied
                    }
                ),
                isHealthy = hasNotificationAccess,
                actionLabel = stringResource(R.string.settings_grant_media_access),
                actionTestTag = "settings_media_access_button",
                onActionClick = onConfigureMediaAccessClick
            )

            if (onOpenPerformanceCentreClick != null) {
                OutlinedButton(
                    onClick = onOpenPerformanceCentreClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_performance_centre_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.perf_centre_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenPermissionCentreClick != null) {
                OutlinedButton(
                    onClick = onOpenPermissionCentreClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_permission_centre_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.permission_centre_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenBackupCentreClick != null) {
                OutlinedButton(
                    onClick = onOpenBackupCentreClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_backup_centre_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.backup_centre_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenDisplayCalibrationClick != null) {
                OutlinedButton(
                    onClick = onOpenDisplayCalibrationClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_display_calibration_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.tune(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.display_cal_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenUpdateCentreClick != null) {
                OutlinedButton(
                    onClick = onOpenUpdateCentreClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_update_centre_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.download(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.update_centre_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenWearableManagerClick != null) {
                OutlinedButton(
                    onClick = onOpenWearableManagerClick,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_wearable_manager_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(filled = false),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.wearable_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenDriverProfilesClick != null) {
                OutlinedButton(
                    onClick = onOpenDriverProfilesClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_driver_profiles_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.person(filled = false),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.driver_profile_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenSmartAppDockClick != null) {
                OutlinedButton(
                    onClick = onOpenSmartAppDockClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_smart_app_dock_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.smart_app_dock_open_settings_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenRecentActivityClick != null) {
                OutlinedButton(
                    onClick = onOpenRecentActivityClick,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_recent_activity_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.history(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.recent_activity_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenWallpaperStudioClick != null) {
                OutlinedButton(
                    onClick = onOpenWallpaperStudioClick,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_wallpaper_studio_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.image(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.wallpaper_studio_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = stringResource(R.string.settings_bal_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun ShortcutMappingSection(
    preferences: LauncherPreferences,
    resolvedSlotLabel: (ShortcutSlot) -> String?,
    onSlotClick: (ShortcutSlot) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionTitle(
                icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                title = stringResource(R.string.settings_section_shortcuts)
            )

            val slots = listOf(
                Triple(ShortcutSlot.ANDROID_AUTO, R.string.settings_shortcut_android_auto, AutoDeckKiaVehicleMediaGlyphs.car()),
                Triple(ShortcutSlot.APPLE_CARPLAY, R.string.settings_shortcut_apple_carplay, AutoDeckKiaVehicleMediaGlyphs.play()),
                Triple(ShortcutSlot.PHONE, R.string.settings_shortcut_phone, AutoDeckKiaVehicleMediaGlyphs.phone()),
                Triple(ShortcutSlot.MAPS, R.string.settings_shortcut_maps, AutoDeckKiaNavGlyphs.map()),
                Triple(ShortcutSlot.RADIO, R.string.settings_shortcut_radio, AutoDeckKiaVehicleMediaGlyphs.radio()),
                Triple(ShortcutSlot.MUSIC, R.string.settings_shortcut_music, AutoDeckKiaVehicleMediaGlyphs.musicNote())
            )

            slots.forEachIndexed { idx, (slot, titleRes, icon) ->
                val configuredPkg = preferences.shortcutPackageFor(slot)
                val resolvedName = resolvedSlotLabel(slot)
                val valueLabel = when {
                    configuredPkg.isNotBlank() -> resolvedName ?: configuredPkg
                    resolvedName != null -> "${stringResource(R.string.settings_auto_detect)} ($resolvedName)"
                    else -> stringResource(R.string.settings_auto_detect)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSlotClick(slot) }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .testTag("settings_shortcut_${slot.key}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                        contentDescription = null,
                        tint = palette.textSecondary
                    )
                }

                if (idx < slots.lastIndex) {
                    HorizontalDivider(color = palette.borderSubtle)
                }
            }
        }
    }
}

@Composable
private fun ShortcutAppPickerDialog(
    slot: ShortcutSlot,
    currentPackage: String,
    installedApps: List<InstalledApp>,
    onDismiss: () -> Unit,
    onSelectAutoDetect: () -> Unit,
    onSelectApp: (InstalledApp) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val slotTitle = when (slot) {
        ShortcutSlot.ANDROID_AUTO -> stringResource(R.string.settings_shortcut_android_auto)
        ShortcutSlot.APPLE_CARPLAY -> stringResource(R.string.settings_shortcut_apple_carplay)
        ShortcutSlot.PHONE -> stringResource(R.string.settings_shortcut_phone)
        ShortcutSlot.MAPS -> stringResource(R.string.settings_shortcut_maps)
        ShortcutSlot.RADIO -> stringResource(R.string.settings_shortcut_radio)
        ShortcutSlot.MUSIC -> stringResource(R.string.settings_shortcut_music)
    }

    val detectedBridges = remember(installedApps, slot) {
        if (slot == ShortcutSlot.ANDROID_AUTO || slot == ShortcutSlot.APPLE_CARPLAY) {
            installedApps.filter { it.isDetectedBridgeApp }
        } else {
            emptyList()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .fillMaxHeight(0.84f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = slotTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    TextButton(onClick = onDismiss) {
                        Text(text = "Close", color = palette.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        PickerOptionRow(
                            title = stringResource(R.string.settings_auto_detect),
                            subtitle = when (slot) {
                                ShortcutSlot.ANDROID_AUTO ->
                                    "Automatically detects ZLink, TLink, CarLink, AutoKit, Headunit Reloaded, or Android Auto"
                                ShortcutSlot.APPLE_CARPLAY ->
                                    "Automatically detects CarPlay, SpeedPlay, CarLink, ZLink, TLink, or AutoKit bridge apps"
                                ShortcutSlot.PHONE ->
                                    "Automatically detects head-unit Bluetooth Phone or Android system Dialer"
                                else ->
                                    "Automatically picks the best installed app"
                            },
                            selected = currentPackage.isBlank(),
                            iconContent = {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.accentContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            onClick = onSelectAutoDetect
                        )
                    }

                    if (detectedBridges.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.settings_detected_bridges),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                        items(detectedBridges, key = { "bridge_${it.uniqueKey}" }) { app ->
                            PickerOptionRow(
                                title = app.label,
                                subtitle = app.packageName,
                                selected = currentPackage == app.packageName,
                                iconContent = {
                                    AppDrawableIcon(
                                        drawable = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(36.dp)
                                    )
                                },
                                onClick = { onSelectApp(app) }
                            )
                        }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.settings_all_installed_apps),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                        )
                    }

                    items(installedApps, key = { it.uniqueKey }) { app ->
                        PickerOptionRow(
                            title = app.label,
                            subtitle = app.packageName,
                            selected = currentPackage == app.packageName,
                            iconContent = {
                                AppDrawableIcon(
                                    drawable = app.icon,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(36.dp)
                                )
                            },
                            onClick = { onSelectApp(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    iconContent: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.accentContainer.copy(alpha = 0.65f) else palette.panelElevated.copy(alpha = 0.45f))
            .border(
                width = 1.dp,
                color = if (selected) palette.accent else palette.borderSubtle,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        iconContent()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    val palette = LocalAutoDeckTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.panelElevated,
                uncheckedBorderColor = palette.borderSubtle
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StatusActionCard(
    title: String,
    subtitle: String,
    isHealthy: Boolean,
    actionLabel: String,
    actionTestTag: String,
    onActionClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        color = palette.panelElevated.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isHealthy) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.warning(),
                contentDescription = null,
                tint = if (isHealthy) palette.statusGreen else palette.warningAmber,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            OutlinedButton(
                onClick = onActionClick,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag(actionTestTag)
            ) {
                Text(text = actionLabel, maxLines = 1)
            }
        }
    }
}

@Composable
private fun OemChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.accentContainer,
            selectedLabelColor = palette.textPrimary,
            containerColor = palette.panelElevated.copy(alpha = 0.5f),
            labelColor = palette.textSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = palette.borderSubtle,
            selectedBorderColor = palette.accent
        )
    )
}
