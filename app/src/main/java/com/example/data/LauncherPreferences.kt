package com.example.data

import android.net.Uri
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqualizerConfig
import com.example.launcher.HomePage2TileId
import com.example.launcher.PersonalAppShortcut
import com.example.launcher.SmartShortcutManagerConfig
import com.example.menu.InstalledAppMenuCustomization
import com.example.menu.MenuShortcutCustomization
import com.example.menu.PassengerModeConfig
import com.example.menu.QuietModeConfig
import com.example.menu.ValetModeConfig
import com.example.menu.VehicleShortcutId
import com.example.notifications.NotificationCategoryPreferences
import com.example.notifications.NotificationHistoryEntry
import com.example.reminders.DrivingReminderCentreConfig
import com.example.startup.PlayableVideoCandidate
import com.example.startup.StartupExperienceConfig
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverStudioConfig
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.theme.AmbientThemeStudioConfig
import com.example.ui.theme.AutoDeckIconPackConfig
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.voice.VoiceCommandCustomizerConfig
import com.example.voice.VoiceLanguageRegistry
import com.example.ui.dashboard.HomePage1LayoutConfig
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.ClockGalleryConfig
import com.example.widgets.DashboardWidgetPlacement
import com.example.widgets.SmartStackConfig
import com.example.widgets.WidgetClockMusicPolicy
import com.example.widgets.WidgetStorageCodec
import com.example.splitscreen.SmartSplitScreenConfig
import com.example.drivemode.SmartDrivingModesConfig
import com.example.widgets.WidgetThemeMode

enum class WelcomeVideoSource(val key: String) {
    BUNDLED_DEFAULT("bundled_default"),
    CUSTOM_INTERNAL("custom_internal"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): WelcomeVideoSource =
            entries.firstOrNull { it.key == key } ?: BUNDLED_DEFAULT
    }
}

enum class VideoScaleMode(val key: String) {
    FILL("fill"),
    FIT("fit");

    companion object {
        fun fromKey(key: String?): VideoScaleMode =
            entries.firstOrNull { it.key == key } ?: FIT
    }
}

enum class WelcomeTriggerReason {
    NONE,
    COLD_BOOT,
    ACC_WAKE,
    MANUAL_PREVIEW
}

enum class ShortcutSlot(val key: String) {
    ANDROID_AUTO("android_auto"),
    APPLE_CARPLAY("apple_carplay"),
    PHONE("phone"),
    MAPS("maps"),
    RADIO("radio"),
    MUSIC("music")
}

data class LauncherPreferences(
    val welcomeVideoEnabled: Boolean = true,
    val videoSource: WelcomeVideoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
    val customVideoPath: String = "",
    val videoDisplayName: String = "Bundled Welcome (Hello)",
    val videoDurationMs: Long = 0L,
    val videoResolutionLabel: String = "",
    val scaleMode: VideoScaleMode = VideoScaleMode.FIT,
    val muted: Boolean = false,
    val playOnWakeEnabled: Boolean = true,
    val minSleepSecondsForWake: Int = 30,
    val lastConsumedBootCount: Int = -1,
    val lastConsumedBootEpochMs: Long = 0L,
    val pendingBootTrigger: Boolean = false,
    val pendingWakeTimestampMs: Long = 0L,
    val failedVideoTierKeys: Set<String> = emptySet(),
    val lastWarnedIncompatibleVideoKey: String = "",
    val androidAutoPackage: String = "",
    val appleCarPlayPackage: String = "",
    val phonePackage: String = "",
    val mapsPackage: String = "",
    val radioPackage: String = "",
    val musicPackage: String = "",
    val uiSoundsEnabled: Boolean = DEFAULT_UI_SOUNDS_ENABLED,
    val uiSoundVolumePercent: Int = DEFAULT_UI_SOUND_VOLUME_PERCENT,
    val driverName: String = DEFAULT_DRIVER_NAME,
    val welcomeAnnouncementEnabled: Boolean = true,
    val safetyReminderEnabled: Boolean = true,
    val safetyReminderVoiceEnabled: Boolean = true,
    val voiceCommandsEnabled: Boolean = DEFAULT_VOICE_COMMANDS_ENABLED,
    val voiceLanguageTag: String = VoiceLanguageRegistry.DEFAULT_LANGUAGE_TAG,
    val wakeWordEnabled: Boolean = DEFAULT_WAKE_WORD_ENABLED,
    val voiceResponseEnabled: Boolean = DEFAULT_VOICE_RESPONSE_ENABLED,
    val voiceResponseVolumePercent: Int = DEFAULT_VOICE_RESPONSE_VOLUME_PERCENT,
    val ttsMaleVoicePreferred: Boolean = true,
    val themeId: AutoDeckThemeId = AutoDeckThemeId.ORIGINAL_PURPLE,
    val customThemeColors: CustomThemeColors = CustomThemeColors(),
    val iconStyle: AutoDeckIconStyle = AutoDeckIconStyle.ORIGINAL,
    val iconSizePreset: IconSizePreset = IconSizePreset.STANDARD,
    val iconShapePreset: IconShapePreset = IconShapePreset.THEME_DEFAULT,
    val autoCoordinateIcons: Boolean = DEFAULT_AUTO_COORDINATE_ICONS,
    val notificationPanelEnabled: Boolean = DEFAULT_NOTIFICATION_PANEL_ENABLED,
    val hideSensitiveNotificationPreviews: Boolean = DEFAULT_HIDE_SENSITIVE_NOTIFICATIONS,
    val notificationFilterAllApps: Boolean = true,
    val notificationAllowedPackages: Set<String> = emptySet(),
    val notificationCategoryPrefs: NotificationCategoryPreferences = NotificationCategoryPreferences(),
    val dismissedNotificationKeys: Set<String> = emptySet(),
    val notificationHistory: List<NotificationHistoryEntry> = emptyList(),
    val equalizerConfig: EqualizerConfig = EqualizerConfig.defaultConfig(),
    val customEqualizerProfiles: List<CustomEqualizerProfile> = emptyList(),
    val homePage2Order: List<String> = HomePage2TileId.defaultOrderKeys,
    val favoriteAppPackages: List<String> = emptyList(),
    val personalShortcuts: List<PersonalAppShortcut> = emptyList(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val recentAppPackages: List<String> = emptyList(),
    val hiddenAppPackages: Set<String> = emptySet(),
    val customWallpaperPath: String = "",
    val wallpaperDimPercent: Int = DEFAULT_WALLPAPER_DIM_PERCENT,
    val screensaverClockStyle: DynamicClockStyle = DynamicClockStyle.HYUNDAI_HORIZON,
    val screensaverThemeMode: ScreensaverThemeMode = ScreensaverThemeMode.AUTO_FOLLOW,
    val screensaverTapToExit: Boolean = true,
    val screensaverShowSeconds: Boolean = true,
    val vehicleProfile: VehicleProfile = VehicleProfile(),
    val widgetDashboardLayout: List<DashboardWidgetPlacement> = WidgetStorageCodec.defaultLayout(),
    val widgetThemeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    val vehicleMenuOrder: List<String> = VehicleShortcutId.defaultOrderKeys,
    val vehicleMenuCustomizations: Map<String, MenuShortcutCustomization> = emptyMap(),
    val installedAppOrder: List<String> = emptyList(),
    val installedAppCustomizations: Map<String, InstalledAppMenuCustomization> = emptyMap(),
    val valetModeConfig: ValetModeConfig = ValetModeConfig(),
    val quietModeConfig: QuietModeConfig = QuietModeConfig(),
    val widgetClockMusicPolicy: WidgetClockMusicPolicy = WidgetClockMusicPolicy(),
    val analogClockStyleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    val homePage1Layout: HomePage1LayoutConfig = HomePage1LayoutConfig(),
    val musicPlayerCustomization: MusicPlayerCustomization = MusicPlayerCustomization(),
    val budgetExpenses: List<VehicleExpenseRecord> = emptyList(),
    val mileageRecords: List<FuelMileageRecord> = emptyList(),
    val smartStackConfig: SmartStackConfig = SmartStackConfig(),
    val clockGalleryConfig: ClockGalleryConfig = ClockGalleryConfig(),
    val smartSplitScreenConfig: SmartSplitScreenConfig = SmartSplitScreenConfig(),
    val smartDrivingModesConfig: SmartDrivingModesConfig = SmartDrivingModesConfig(),
    val ambientThemeStudioConfig: AmbientThemeStudioConfig = AmbientThemeStudioConfig(),
    val smartShortcutManagerConfig: SmartShortcutManagerConfig = SmartShortcutManagerConfig(),
    val screensaverStudioConfig: ScreensaverStudioConfig = ScreensaverStudioConfig(),
    val startupExperienceConfig: StartupExperienceConfig = StartupExperienceConfig(),
    val voiceCommandCustomizerConfig: VoiceCommandCustomizerConfig = VoiceCommandCustomizerConfig(),
    val passengerModeConfig: PassengerModeConfig = PassengerModeConfig(),
    val drivingReminderCentreConfig: DrivingReminderCentreConfig = DrivingReminderCentreConfig(),
    val dashboardStudioConfig: com.example.ui.dashboardstudio.DashboardStudioConfig =
        com.example.ui.dashboardstudio.DashboardStudioOperations.defaultConfig(),
    val smartAppDockConfig: com.example.dock.SmartAppDockConfig =
        com.example.dock.SmartAppDockConfig(),
    val recentActivityConfig: com.example.activity.RecentActivityConfig =
        com.example.activity.RecentActivityConfig(),
    val wallpaperStudioConfig: com.example.wallpaper.WallpaperStudioConfig =
        com.example.wallpaper.WallpaperStudioConfig(),
    val voiceFeedbackStudioConfig: com.example.voice.VoiceFeedbackStudioConfig =
        com.example.voice.VoiceFeedbackStudioConfig(),
    val displayCalibrationConfig: com.example.display.DisplayCalibrationConfig =
        com.example.display.DisplayCalibrationConfig(),
    val driverProfilesState: com.example.profiles.DriverProfilesStoreState =
        com.example.profiles.DriverProfilesStoreState.initial()
) {
    val iconPackConfig: AutoDeckIconPackConfig
        get() = AutoDeckIconPackConfig(
            style = iconStyle,
            sizePreset = iconSizePreset,
            shapePreset = iconShapePreset
        )

    fun shortcutPackageFor(slot: ShortcutSlot): String = when (slot) {
        ShortcutSlot.ANDROID_AUTO -> androidAutoPackage
        ShortcutSlot.APPLE_CARPLAY -> appleCarPlayPackage
        ShortcutSlot.PHONE -> phonePackage
        ShortcutSlot.MAPS -> mapsPackage
        ShortcutSlot.RADIO -> radioPackage
        ShortcutSlot.MUSIC -> musicPackage
    }

    companion object {
        const val DEFAULT_UI_SOUNDS_ENABLED = true
        const val DEFAULT_UI_SOUND_VOLUME_PERCENT = 35
        const val DEFAULT_DRIVER_NAME = "Kapil Deol"
        const val DEFAULT_VOICE_COMMANDS_ENABLED = true
        const val DEFAULT_WAKE_WORD_ENABLED = false
        const val DEFAULT_VOICE_RESPONSE_ENABLED = true
        const val DEFAULT_VOICE_RESPONSE_VOLUME_PERCENT = 75
        const val DEFAULT_AUTO_COORDINATE_ICONS = true
        const val DEFAULT_NOTIFICATION_PANEL_ENABLED = true
        const val DEFAULT_HIDE_SENSITIVE_NOTIFICATIONS = false
        const val DEFAULT_WALLPAPER_DIM_PERCENT = 55
    }
}

sealed interface WallpaperImportResult {
    data class Success(val path: String) : WallpaperImportResult
    data class Error(val reason: String) : WallpaperImportResult
}

sealed interface ScopedWallpaperImportResult {
    data class Success(val path: String, val width: Int, val height: Int) : ScopedWallpaperImportResult
    data class Error(val reason: String) : ScopedWallpaperImportResult
}

sealed interface VideoImportResult {
    data class Success(
        val displayName: String,
        val durationMs: Long,
        val resolutionLabel: String
    ) : VideoImportResult

    data class Error(val reason: String) : VideoImportResult
}

sealed interface ResolvedVideoSource {
    data class Valid(val candidates: List<PlayableVideoCandidate>) : ResolvedVideoSource {
        val primary: PlayableVideoCandidate get() = candidates.first()
        val uri: Uri get() = primary.uri
        val displayName: String get() = primary.displayName
    }

    data class Incompatible(
        val warningKey: String,
        val reason: String
    ) : ResolvedVideoSource

    data class Missing(val reason: String) : ResolvedVideoSource
}
