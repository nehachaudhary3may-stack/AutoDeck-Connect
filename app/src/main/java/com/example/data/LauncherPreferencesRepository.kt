package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.audio.BassModePreset
import com.example.audio.ConcertSpacePreset
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerDspMath
import com.example.audio.EqualizerStorageCodec
import com.example.audio.SoundPreset
import com.example.launcher.HomePage2TileId
import com.example.launcher.PersonalAppShortcut
import com.example.launcher.PersonalShortcutStorageCodec
import com.example.launcher.ShortcutIconKey
import com.example.menu.InstalledAppMenuCustomization
import com.example.menu.MenuShortcutCustomization
import com.example.menu.QuietModeConfig
import com.example.menu.ValetModeConfig
import com.example.menu.VehicleMenuStorageCodec
import com.example.menu.VehicleShortcutId
import com.example.notifications.NotificationCategoryPreferences
import com.example.notifications.NotificationHistoryEntry
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.NotificationStorageCodec
import com.example.drivemode.SmartDrivingModesCodec
import com.example.drivemode.SmartDrivingModesConfig
import com.example.splitscreen.SmartSplitScreenCodec
import com.example.splitscreen.SmartSplitScreenConfig
import com.example.ui.theme.AmbientThemeStudioCodec
import com.example.ui.theme.AmbientThemeStudioConfig
import com.example.startup.BootSnapshot
import com.example.startup.DirectBootFlagStore
import com.example.startup.MediaCodecDeviceCapabilities
import com.example.startup.PlayableVideoCandidate
import com.example.startup.WelcomeVideoCompatibilitySelector
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.voice.VoiceLanguageRegistry
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.DashboardWidgetPlacement
import com.example.ui.dashboard.HomePage1LayoutCodec
import com.example.ui.dashboard.HomePage1LayoutConfig
import com.example.ui.music.MusicPlayerCustomization
import com.example.ui.music.MusicPlayerStyleCodec
import com.example.ui.widgets.AnalogClockStyleCodec
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.ClockGalleryCodec
import com.example.ui.widgets.ClockGalleryConfig
import com.example.widgets.SmartStackConfig
import com.example.widgets.WidgetClockMusicPolicy
import com.example.widgets.WidgetSpanSize
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private val Context.autodeckDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "autodeck_preferences"
)

class LauncherPreferencesRepository(private val context: Context) {

    private val deviceCapabilities by lazy { MediaCodecDeviceCapabilities(context) }

    private object Keys {
        val WELCOME_VIDEO_ENABLED = booleanPreferencesKey("welcome_video_enabled")
        val VIDEO_SOURCE = stringPreferencesKey("welcome_video_source")
        val CUSTOM_VIDEO_PATH = stringPreferencesKey("custom_video_path")
        val VIDEO_DISPLAY_NAME = stringPreferencesKey("video_display_name")
        val VIDEO_DURATION_MS = longPreferencesKey("video_duration_ms")
        val VIDEO_RESOLUTION_LABEL = stringPreferencesKey("video_resolution_label")
        val SCALE_MODE = stringPreferencesKey("video_scale_mode")
        val MUTED = booleanPreferencesKey("welcome_video_muted")
        val PLAY_ON_WAKE = booleanPreferencesKey("play_on_wake_enabled")
        val MIN_SLEEP_SECONDS = intPreferencesKey("min_sleep_seconds_for_wake")
        val LAST_CONSUMED_BOOT_COUNT = intPreferencesKey("last_consumed_boot_count")
        val LAST_CONSUMED_BOOT_EPOCH = longPreferencesKey("last_consumed_boot_epoch_ms")
        val PENDING_BOOT_TRIGGER = booleanPreferencesKey("pending_boot_trigger")
        val PENDING_WAKE_TIMESTAMP = longPreferencesKey("pending_wake_timestamp_ms")
        val FAILED_VIDEO_TIERS = stringSetPreferencesKey("failed_video_tier_keys")
        val LAST_WARNED_INCOMPATIBLE_VIDEO = stringPreferencesKey("last_warned_incompatible_video_key")
        val ANDROID_AUTO_PACKAGE = stringPreferencesKey("shortcut_android_auto_pkg")
        val APPLE_CARPLAY_PACKAGE = stringPreferencesKey("shortcut_apple_carplay_pkg")
        val PHONE_PACKAGE = stringPreferencesKey("shortcut_phone_pkg")
        val MAPS_PACKAGE = stringPreferencesKey("shortcut_maps_pkg")
        val RADIO_PACKAGE = stringPreferencesKey("shortcut_radio_pkg")
        val MUSIC_PACKAGE = stringPreferencesKey("shortcut_music_pkg")
        val UI_SOUNDS_ENABLED = booleanPreferencesKey("ui_sounds_enabled")
        val UI_SOUND_VOLUME_PERCENT = intPreferencesKey("ui_sound_volume_percent")
        val DRIVER_NAME = stringPreferencesKey("driver_name")
        val WELCOME_ANNOUNCEMENT_ENABLED = booleanPreferencesKey("welcome_announcement_enabled")
        val SAFETY_REMINDER_ENABLED = booleanPreferencesKey("safety_reminder_enabled")
        val SAFETY_REMINDER_VOICE_ENABLED = booleanPreferencesKey("safety_reminder_voice_enabled")
        val VOICE_COMMANDS_ENABLED = booleanPreferencesKey("voice_commands_enabled")
        val VOICE_LANGUAGE_TAG = stringPreferencesKey("voice_language_tag")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val VOICE_RESPONSE_ENABLED = booleanPreferencesKey("voice_response_enabled")
        val VOICE_RESPONSE_VOLUME_PERCENT = intPreferencesKey("voice_response_volume_percent")
        val TTS_MALE_VOICE_PREFERRED = booleanPreferencesKey("tts_male_voice_preferred")
        val VOICE_FEEDBACK_STUDIO_JSON = stringPreferencesKey("voice_feedback_studio_json")
        val DISPLAY_CALIBRATION_JSON = stringPreferencesKey("display_calibration_json")
        val THEME_ID = stringPreferencesKey("theme_id")
        val CUSTOM_BG_ARGB = longPreferencesKey("custom_theme_bg_argb")
        val CUSTOM_CARD_ARGB = longPreferencesKey("custom_theme_card_argb")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_theme_accent_argb")
        val CUSTOM_BUTTON_ARGB = longPreferencesKey("custom_theme_button_argb")
        val CUSTOM_TEXT_ARGB = longPreferencesKey("custom_theme_text_argb")
        val CUSTOM_ICON_ARGB = longPreferencesKey("custom_theme_icon_argb")
        val CUSTOM_NOTIF_ARGB = longPreferencesKey("custom_theme_notif_argb")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val ICON_SIZE_PRESET = stringPreferencesKey("icon_size_preset")
        val ICON_SHAPE_PRESET = stringPreferencesKey("icon_shape_preset")
        val AUTO_COORDINATE_ICONS = booleanPreferencesKey("auto_coordinate_icons")
        val NOTIFICATION_PANEL_ENABLED = booleanPreferencesKey("notification_panel_enabled")
        val HIDE_SENSITIVE_NOTIFICATIONS = booleanPreferencesKey("hide_sensitive_notifications")
        val NOTIFICATION_FILTER_ALL_APPS = booleanPreferencesKey("notification_filter_all_apps")
        val NOTIFICATION_ALLOWED_PACKAGES = stringSetPreferencesKey("notification_allowed_packages")
        val NOTIF_CAT_DOCUMENT = booleanPreferencesKey("notif_cat_document")
        val NOTIF_CAT_MAINTENANCE = booleanPreferencesKey("notif_cat_maintenance")
        val NOTIF_CAT_CONNECTIVITY = booleanPreferencesKey("notif_cat_connectivity")
        val NOTIF_CAT_MUSIC = booleanPreferencesKey("notif_cat_music")
        val NOTIF_CAT_SYSTEM = booleanPreferencesKey("notif_cat_system")
        val NOTIF_CAT_APP = booleanPreferencesKey("notif_cat_app")
        val NOTIF_DISMISSED_KEYS = stringSetPreferencesKey("notif_dismissed_keys")
        val NOTIF_HISTORY_JSON = stringPreferencesKey("notif_history_json")
        val PERSONAL_SHORTCUTS_JSON = stringPreferencesKey("personal_shortcuts_json")
        val APP_LAUNCH_COUNTS_JSON = stringPreferencesKey("app_launch_counts_json")
        val EQ_MASTER_ENABLED = booleanPreferencesKey("eq_master_enabled")
        val EQ_PRESET_KEY = stringPreferencesKey("eq_preset_key")
        val EQ_ACTIVE_CUSTOM_ID = stringPreferencesKey("eq_active_custom_id")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val EQ_BASS_TONE_DB = floatPreferencesKey("eq_bass_tone_db")
        val EQ_MID_TONE_DB = floatPreferencesKey("eq_mid_tone_db")
        val EQ_TREBLE_TONE_DB = floatPreferencesKey("eq_treble_tone_db")
        val EQ_BALANCE = floatPreferencesKey("eq_balance")
        val EQ_LOUDNESS_ENABLED = booleanPreferencesKey("eq_loudness_enabled")
        val EQ_LOUDNESS_PERCENT = intPreferencesKey("eq_loudness_percent")
        val EQ_CONCERT_ENABLED = booleanPreferencesKey("eq_concert_enabled")
        val EQ_CONCERT_SPACE = stringPreferencesKey("eq_concert_space")
        val EQ_SOUNDSTAGE_WIDTH = intPreferencesKey("eq_soundstage_width")
        val EQ_MUSIC_CLARITY = intPreferencesKey("eq_music_clarity")
        val EQ_VOCAL_CLARITY = intPreferencesKey("eq_vocal_clarity")
        val EQ_CONTROLLED_BASS = intPreferencesKey("eq_controlled_bass")
        val EQ_BASS_BOOST_ENABLED = booleanPreferencesKey("eq_bass_boost_enabled")
        val EQ_BASS_MODE = stringPreferencesKey("eq_bass_mode")
        val EQ_BASS_INTENSITY = intPreferencesKey("eq_bass_intensity")
        val EQ_LOW_FREQ_CONTROL = intPreferencesKey("eq_low_freq_control")
        val EQ_FADER = floatPreferencesKey("eq_fader")
        val EQ_CUSTOM_PROFILES = stringPreferencesKey("eq_custom_profiles")
        val HOME_PAGE2_ORDER = stringPreferencesKey("home_page2_order")
        val FAVORITE_APPS_ORDER = stringPreferencesKey("favorite_apps_order")
        val RECENT_APPS_ORDER = stringPreferencesKey("recent_apps_order")
        val HIDDEN_APP_PACKAGES = stringSetPreferencesKey("hidden_app_packages")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val WALLPAPER_DIM_PERCENT = intPreferencesKey("wallpaper_dim_percent")
        val SCREENSAVER_CLOCK_STYLE = stringPreferencesKey("screensaver_clock_style")
        val SCREENSAVER_THEME_MODE = stringPreferencesKey("screensaver_theme_mode")
        val SCREENSAVER_TAP_TO_EXIT = booleanPreferencesKey("screensaver_tap_to_exit")
        val SCREENSAVER_SHOW_SECONDS = booleanPreferencesKey("screensaver_show_seconds")
        val VEHICLE_PROFILE_JSON = stringPreferencesKey("vehicle_profile_json")
        val WIDGET_LAYOUT_JSON = stringPreferencesKey("widget_layout_json")
        val WIDGET_THEME_MODE = stringPreferencesKey("widget_theme_mode")
        val VEHICLE_MENU_ORDER = stringPreferencesKey("vehicle_menu_order")
        val VEHICLE_MENU_CUSTOMIZATIONS_JSON = stringPreferencesKey("vehicle_menu_customizations_json")
        val INSTALLED_APP_ORDER = stringPreferencesKey("installed_app_order")
        val INSTALLED_APP_CUSTOMIZATIONS_JSON = stringPreferencesKey("installed_app_customizations_json")
        val VALET_MODE_JSON = stringPreferencesKey("valet_mode_json")
        val QUIET_MODE_JSON = stringPreferencesKey("quiet_mode_json")
        val WIDGET_CLOCK_MUSIC_POLICY_JSON = stringPreferencesKey("widget_clock_music_policy_json")
        val ANALOG_CLOCK_STYLE_JSON = stringPreferencesKey("analog_clock_style_json")
        val HOME_PAGE1_LAYOUT_JSON = stringPreferencesKey("home_page1_layout_json")
        val MUSIC_PLAYER_STYLE_JSON = stringPreferencesKey("music_player_style_json")
        val BUDGET_EXPENSES_JSON = stringPreferencesKey("budget_expenses_json")
        val MILEAGE_RECORDS_JSON = stringPreferencesKey("mileage_records_json")
        val SMART_STACK_CONFIG_JSON = stringPreferencesKey("smart_stack_config_json")
        val CLOCK_GALLERY_CONFIG_JSON = stringPreferencesKey("clock_gallery_config_json")
        val SPLIT_SCREEN_CONFIG_JSON = stringPreferencesKey("split_screen_config_json")
        val SMART_DRIVING_MODES_JSON = stringPreferencesKey("smart_driving_modes_json")
        val AMBIENT_THEME_STUDIO_JSON = stringPreferencesKey("ambient_theme_studio_json")
        val SMART_SHORTCUT_MANAGER_JSON = stringPreferencesKey("smart_shortcut_manager_json")
        val SCREENSAVER_STUDIO_JSON = stringPreferencesKey("screensaver_studio_json")
        val STARTUP_STUDIO_JSON = stringPreferencesKey("startup_studio_json")
        val VOICE_COMMAND_CUSTOMIZER_JSON = stringPreferencesKey("voice_command_customizer_json")
        val PASSENGER_MODE_CONFIG_JSON = stringPreferencesKey("passenger_mode_config_json")
        val DRIVING_REMINDER_CENTRE_JSON = stringPreferencesKey("driving_reminder_centre_json")
        val DASHBOARD_STUDIO_JSON = stringPreferencesKey("dashboard_studio_json")
        val SMART_APP_DOCK_JSON = stringPreferencesKey("smart_app_dock_json")
        val RECENT_ACTIVITY_JSON = stringPreferencesKey("recent_activity_json")
        val WALLPAPER_STUDIO_JSON = stringPreferencesKey("wallpaper_studio_json")
        val DRIVER_PROFILES_STUDIO_JSON = stringPreferencesKey("driver_profiles_studio_json")
    }

    val preferencesFlow: Flow<LauncherPreferences> = context.autodeckDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            LauncherPreferences(
                welcomeVideoEnabled = prefs[Keys.WELCOME_VIDEO_ENABLED] ?: true,
                videoSource = WelcomeVideoSource.fromKey(prefs[Keys.VIDEO_SOURCE]),
                customVideoPath = prefs[Keys.CUSTOM_VIDEO_PATH] ?: "",
                videoDisplayName = prefs[Keys.VIDEO_DISPLAY_NAME]
                    ?: context.getString(R.string.welcome_video_default_name),
                videoDurationMs = prefs[Keys.VIDEO_DURATION_MS] ?: 0L,
                videoResolutionLabel = prefs[Keys.VIDEO_RESOLUTION_LABEL] ?: "",
                scaleMode = VideoScaleMode.fromKey(prefs[Keys.SCALE_MODE]),
                muted = prefs[Keys.MUTED] ?: false,
                playOnWakeEnabled = prefs[Keys.PLAY_ON_WAKE] ?: true,
                minSleepSecondsForWake = prefs[Keys.MIN_SLEEP_SECONDS] ?: 30,
                lastConsumedBootCount = prefs[Keys.LAST_CONSUMED_BOOT_COUNT] ?: -1,
                lastConsumedBootEpochMs = prefs[Keys.LAST_CONSUMED_BOOT_EPOCH] ?: 0L,
                pendingBootTrigger = prefs[Keys.PENDING_BOOT_TRIGGER] ?: false,
                pendingWakeTimestampMs = prefs[Keys.PENDING_WAKE_TIMESTAMP] ?: 0L,
                failedVideoTierKeys = prefs[Keys.FAILED_VIDEO_TIERS] ?: emptySet(),
                lastWarnedIncompatibleVideoKey = prefs[Keys.LAST_WARNED_INCOMPATIBLE_VIDEO] ?: "",
                androidAutoPackage = prefs[Keys.ANDROID_AUTO_PACKAGE] ?: "",
                appleCarPlayPackage = prefs[Keys.APPLE_CARPLAY_PACKAGE] ?: "",
                phonePackage = prefs[Keys.PHONE_PACKAGE] ?: "",
                mapsPackage = prefs[Keys.MAPS_PACKAGE] ?: "",
                radioPackage = prefs[Keys.RADIO_PACKAGE] ?: "",
                musicPackage = prefs[Keys.MUSIC_PACKAGE] ?: "",
                uiSoundsEnabled = prefs[Keys.UI_SOUNDS_ENABLED]
                    ?: LauncherPreferences.DEFAULT_UI_SOUNDS_ENABLED,
                uiSoundVolumePercent = (prefs[Keys.UI_SOUND_VOLUME_PERCENT]
                    ?: LauncherPreferences.DEFAULT_UI_SOUND_VOLUME_PERCENT).coerceIn(0, 100),
                driverName = prefs[Keys.DRIVER_NAME] ?: LauncherPreferences.DEFAULT_DRIVER_NAME,
                welcomeAnnouncementEnabled = prefs[Keys.WELCOME_ANNOUNCEMENT_ENABLED] ?: true,
                safetyReminderEnabled = prefs[Keys.SAFETY_REMINDER_ENABLED] ?: true,
                safetyReminderVoiceEnabled = prefs[Keys.SAFETY_REMINDER_VOICE_ENABLED] ?: true,
                voiceCommandsEnabled = prefs[Keys.VOICE_COMMANDS_ENABLED]
                    ?: LauncherPreferences.DEFAULT_VOICE_COMMANDS_ENABLED,
                voiceLanguageTag = VoiceLanguageRegistry.resolve(prefs[Keys.VOICE_LANGUAGE_TAG]).bcp47Tag,
                wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED]
                    ?: LauncherPreferences.DEFAULT_WAKE_WORD_ENABLED,
                voiceResponseEnabled = prefs[Keys.VOICE_RESPONSE_ENABLED]
                    ?: LauncherPreferences.DEFAULT_VOICE_RESPONSE_ENABLED,
                voiceResponseVolumePercent = (prefs[Keys.VOICE_RESPONSE_VOLUME_PERCENT]
                    ?: LauncherPreferences.DEFAULT_VOICE_RESPONSE_VOLUME_PERCENT).coerceIn(0, 100),
                ttsMaleVoicePreferred = prefs[Keys.TTS_MALE_VOICE_PREFERRED] ?: true,
                voiceFeedbackStudioConfig = com.example.voice.VoiceFeedbackCodec.decode(
                    prefs[Keys.VOICE_FEEDBACK_STUDIO_JSON]
                ),
                displayCalibrationConfig = com.example.display.DisplayCalibrationCodec.decode(
                    prefs[Keys.DISPLAY_CALIBRATION_JSON]
                ),
                themeId = AutoDeckThemeId.fromKey(prefs[Keys.THEME_ID]),
                customThemeColors = CustomThemeColors(
                    backgroundArgb = prefs[Keys.CUSTOM_BG_ARGB] ?: CustomThemeColors().backgroundArgb,
                    cardArgb = prefs[Keys.CUSTOM_CARD_ARGB] ?: CustomThemeColors().cardArgb,
                    accentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: CustomThemeColors().accentArgb,
                    buttonArgb = prefs[Keys.CUSTOM_BUTTON_ARGB] ?: CustomThemeColors().buttonArgb,
                    textArgb = prefs[Keys.CUSTOM_TEXT_ARGB] ?: CustomThemeColors().textArgb,
                    iconArgb = prefs[Keys.CUSTOM_ICON_ARGB] ?: CustomThemeColors().iconArgb,
                    notificationPanelArgb = prefs[Keys.CUSTOM_NOTIF_ARGB]
                        ?: CustomThemeColors().notificationPanelArgb
                ),
                iconStyle = AutoDeckIconStyle.fromKey(prefs[Keys.ICON_STYLE]),
                iconSizePreset = IconSizePreset.fromKey(prefs[Keys.ICON_SIZE_PRESET]),
                iconShapePreset = IconShapePreset.fromKey(prefs[Keys.ICON_SHAPE_PRESET]),
                autoCoordinateIcons = prefs[Keys.AUTO_COORDINATE_ICONS]
                    ?: LauncherPreferences.DEFAULT_AUTO_COORDINATE_ICONS,
                notificationPanelEnabled = prefs[Keys.NOTIFICATION_PANEL_ENABLED]
                    ?: LauncherPreferences.DEFAULT_NOTIFICATION_PANEL_ENABLED,
                hideSensitiveNotificationPreviews = prefs[Keys.HIDE_SENSITIVE_NOTIFICATIONS]
                    ?: LauncherPreferences.DEFAULT_HIDE_SENSITIVE_NOTIFICATIONS,
                notificationFilterAllApps = prefs[Keys.NOTIFICATION_FILTER_ALL_APPS] ?: true,
                notificationAllowedPackages = prefs[Keys.NOTIFICATION_ALLOWED_PACKAGES] ?: emptySet(),
                notificationCategoryPrefs = NotificationCategoryPreferences(
                    showDocumentAlerts = prefs[Keys.NOTIF_CAT_DOCUMENT] ?: true,
                    showMaintenanceAlerts = prefs[Keys.NOTIF_CAT_MAINTENANCE] ?: true,
                    showConnectivityAlerts = prefs[Keys.NOTIF_CAT_CONNECTIVITY] ?: true,
                    showMusicAlerts = prefs[Keys.NOTIF_CAT_MUSIC] ?: true,
                    showSystemAlerts = prefs[Keys.NOTIF_CAT_SYSTEM] ?: true,
                    showAppAlerts = prefs[Keys.NOTIF_CAT_APP] ?: true
                ),
                dismissedNotificationKeys = prefs[Keys.NOTIF_DISMISSED_KEYS] ?: emptySet(),
                notificationHistory = NotificationStorageCodec.decodeHistory(prefs[Keys.NOTIF_HISTORY_JSON]),
                equalizerConfig = EqualizerConfig(
                    masterEnabled = prefs[Keys.EQ_MASTER_ENABLED] ?: false,
                    selectedPreset = SoundPreset.fromKey(prefs[Keys.EQ_PRESET_KEY]),
                    activeCustomProfileId = prefs[Keys.EQ_ACTIVE_CUSTOM_ID] ?: "",
                    bandLevelsDb = EqualizerStorageCodec.decodeBands(prefs[Keys.EQ_BANDS_CSV]),
                    bassToneDb = (prefs[Keys.EQ_BASS_TONE_DB] ?: 0f).coerceIn(-6f, 6f),
                    midToneDb = (prefs[Keys.EQ_MID_TONE_DB] ?: 0f).coerceIn(-6f, 6f),
                    trebleToneDb = (prefs[Keys.EQ_TREBLE_TONE_DB] ?: 0f).coerceIn(-6f, 6f),
                    balance = (prefs[Keys.EQ_BALANCE] ?: 0f).coerceIn(-1f, 1f),
                    loudnessEnabled = prefs[Keys.EQ_LOUDNESS_ENABLED] ?: false,
                    loudnessPercent = (prefs[Keys.EQ_LOUDNESS_PERCENT] ?: 25).coerceIn(0, 100),
                    concertModeEnabled = prefs[Keys.EQ_CONCERT_ENABLED] ?: false,
                    concertSpace = ConcertSpacePreset.fromKey(prefs[Keys.EQ_CONCERT_SPACE]),
                    soundstageWidthPercent = (prefs[Keys.EQ_SOUNDSTAGE_WIDTH]
                        ?: ConcertSpacePreset.CONCERT_HALL.defaultWidthPercent).coerceIn(0, 100),
                    musicClarityPercent = (prefs[Keys.EQ_MUSIC_CLARITY]
                        ?: ConcertSpacePreset.CONCERT_HALL.defaultMusicClarity).coerceIn(0, 100),
                    vocalClarityPercent = (prefs[Keys.EQ_VOCAL_CLARITY]
                        ?: ConcertSpacePreset.CONCERT_HALL.defaultVocalClarity).coerceIn(0, 100),
                    controlledBassPercent = (prefs[Keys.EQ_CONTROLLED_BASS]
                        ?: ConcertSpacePreset.CONCERT_HALL.defaultControlledBass).coerceIn(0, 100),
                    bassBoostEnabled = prefs[Keys.EQ_BASS_BOOST_ENABLED] ?: false,
                    bassMode = BassModePreset.fromKey(prefs[Keys.EQ_BASS_MODE]),
                    bassIntensityPercent = (prefs[Keys.EQ_BASS_INTENSITY]
                        ?: BassModePreset.BALANCED_BASS.defaultIntensity).coerceIn(0, 100),
                    lowFrequencyControlPercent = (prefs[Keys.EQ_LOW_FREQ_CONTROL]
                        ?: BassModePreset.BALANCED_BASS.defaultLowFreqFocus).coerceIn(0, 100),
                    fader = (prefs[Keys.EQ_FADER] ?: 0f).coerceIn(-1f, 1f)
                ),
                customEqualizerProfiles = EqualizerStorageCodec.decodeCustomProfiles(
                    prefs[Keys.EQ_CUSTOM_PROFILES]
                ),
                homePage2Order = HomePage2TileId.decodeOrderKeys(prefs[Keys.HOME_PAGE2_ORDER]),
                favoriteAppPackages = decodeOrderedPackages(prefs[Keys.FAVORITE_APPS_ORDER]),
                personalShortcuts = PersonalShortcutStorageCodec.decodeShortcuts(prefs[Keys.PERSONAL_SHORTCUTS_JSON]),
                appLaunchCounts = PersonalShortcutStorageCodec.decodeLaunchCounts(prefs[Keys.APP_LAUNCH_COUNTS_JSON]),
                recentAppPackages = decodeOrderedPackages(prefs[Keys.RECENT_APPS_ORDER]),
                hiddenAppPackages = prefs[Keys.HIDDEN_APP_PACKAGES] ?: emptySet(),
                customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH] ?: "",
                wallpaperDimPercent = (prefs[Keys.WALLPAPER_DIM_PERCENT]
                    ?: LauncherPreferences.DEFAULT_WALLPAPER_DIM_PERCENT).coerceIn(0, 85),
                screensaverClockStyle = DynamicClockStyle.fromKey(prefs[Keys.SCREENSAVER_CLOCK_STYLE]),
                screensaverThemeMode = ScreensaverThemeMode.fromKey(prefs[Keys.SCREENSAVER_THEME_MODE]),
                screensaverTapToExit = prefs[Keys.SCREENSAVER_TAP_TO_EXIT] ?: true,
                screensaverShowSeconds = prefs[Keys.SCREENSAVER_SHOW_SECONDS] ?: true,
                vehicleProfile = VehicleProfileStorageCodec.decode(prefs[Keys.VEHICLE_PROFILE_JSON]),
                widgetDashboardLayout = WidgetStorageCodec.decodeLayout(prefs[Keys.WIDGET_LAYOUT_JSON]),
                widgetThemeMode = WidgetThemeMode.fromKey(prefs[Keys.WIDGET_THEME_MODE]),
                vehicleMenuOrder = VehicleMenuStorageCodec.decodeOrder(prefs[Keys.VEHICLE_MENU_ORDER])
                    .ifEmpty { VehicleShortcutId.defaultOrderKeys },
                vehicleMenuCustomizations = VehicleMenuStorageCodec.decodeVehicleCustomizations(
                    prefs[Keys.VEHICLE_MENU_CUSTOMIZATIONS_JSON]
                ),
                installedAppOrder = VehicleMenuStorageCodec.decodeOrder(prefs[Keys.INSTALLED_APP_ORDER]),
                installedAppCustomizations = VehicleMenuStorageCodec.decodeAppCustomizations(
                    prefs[Keys.INSTALLED_APP_CUSTOMIZATIONS_JSON]
                ),
                valetModeConfig = VehicleMenuStorageCodec.decodeValetConfig(prefs[Keys.VALET_MODE_JSON]),
                quietModeConfig = VehicleMenuStorageCodec.decodeQuietConfig(prefs[Keys.QUIET_MODE_JSON]),
                widgetClockMusicPolicy = WidgetStorageCodec.decodeClockMusicPolicy(prefs[Keys.WIDGET_CLOCK_MUSIC_POLICY_JSON]),
                analogClockStyleConfig = AnalogClockStyleCodec.decode(prefs[Keys.ANALOG_CLOCK_STYLE_JSON]),
                homePage1Layout = HomePage1LayoutCodec.decode(prefs[Keys.HOME_PAGE1_LAYOUT_JSON]),
                musicPlayerCustomization = MusicPlayerStyleCodec.decode(prefs[Keys.MUSIC_PLAYER_STYLE_JSON]),
                budgetExpenses = VehicleFinanceStorageCodec.decodeExpenses(prefs[Keys.BUDGET_EXPENSES_JSON]),
                mileageRecords = VehicleFinanceStorageCodec.decodeMileageRecords(prefs[Keys.MILEAGE_RECORDS_JSON]),
                smartStackConfig = WidgetStorageCodec.decodeSmartStackConfig(prefs[Keys.SMART_STACK_CONFIG_JSON]),
                clockGalleryConfig = ClockGalleryCodec.decode(prefs[Keys.CLOCK_GALLERY_CONFIG_JSON]),
                smartSplitScreenConfig = SmartSplitScreenCodec.decode(prefs[Keys.SPLIT_SCREEN_CONFIG_JSON]),
                smartDrivingModesConfig = SmartDrivingModesCodec.decode(prefs[Keys.SMART_DRIVING_MODES_JSON]),
                ambientThemeStudioConfig = AmbientThemeStudioCodec.decode(prefs[Keys.AMBIENT_THEME_STUDIO_JSON]),
                smartShortcutManagerConfig = com.example.launcher.SmartShortcutManagerCodec.decode(
                    prefs[Keys.SMART_SHORTCUT_MANAGER_JSON]
                ),
                screensaverStudioConfig = com.example.ui.ambient.ScreensaverStudioCodec.decode(
                    prefs[Keys.SCREENSAVER_STUDIO_JSON]
                ),
                startupExperienceConfig = com.example.startup.StartupExperienceCodec.decode(
                    prefs[Keys.STARTUP_STUDIO_JSON]
                ),
                voiceCommandCustomizerConfig = com.example.voice.VoiceCommandCustomizerCodec.decode(
                    prefs[Keys.VOICE_COMMAND_CUSTOMIZER_JSON]
                ),
                passengerModeConfig = com.example.menu.PassengerModeCodec.decode(
                    prefs[Keys.PASSENGER_MODE_CONFIG_JSON]
                ),
                drivingReminderCentreConfig = com.example.reminders.DrivingReminderCodec.decodeConfig(
                    prefs[Keys.DRIVING_REMINDER_CENTRE_JSON]
                ),
                dashboardStudioConfig = com.example.ui.dashboardstudio.DashboardStudioCodec.decode(
                    prefs[Keys.DASHBOARD_STUDIO_JSON]
                ),
                smartAppDockConfig = com.example.dock.SmartAppDockCodec.decode(
                    prefs[Keys.SMART_APP_DOCK_JSON]
                ),
                recentActivityConfig = com.example.activity.RecentActivityCodec.decode(
                    prefs[Keys.RECENT_ACTIVITY_JSON]
                ),
                wallpaperStudioConfig = com.example.wallpaper.WallpaperStudioCodec.decode(
                    prefs[Keys.WALLPAPER_STUDIO_JSON]
                )
            ).let { base ->
                val seedSnapshot = com.example.profiles.DriverProfileSnapshot.captureFrom(base)
                val rawProfiles = prefs[Keys.DRIVER_PROFILES_STUDIO_JSON]
                val decodedProfiles = if (rawProfiles.isNullOrBlank()) {
                    com.example.profiles.DriverProfilesStoreState(
                        profiles = listOf(
                            com.example.profiles.DriverProfilesStoreState.defaultProfile(
                                name = base.driverName.ifBlank {
                                    com.example.profiles.DriverProfilesStoreState.DEFAULT_PROFILE_NAME
                                },
                                snapshot = seedSnapshot
                            )
                        ),
                        activeProfileId = com.example.profiles.DriverProfilesStoreState.DEFAULT_PROFILE_ID
                    ).sanitized()
                } else {
                    com.example.profiles.DriverProfileCodec.decode(
                        rawJson = rawProfiles,
                        fallbackSnapshot = seedSnapshot
                    )
                }
                base.copy(driverProfilesState = decodedProfiles)
            }
        }

    suspend fun currentPreferences(): LauncherPreferences = preferencesFlow.first()

    suspend fun ensureBundledMetadataPopulated() = withContext(Dispatchers.IO) {
        val current = currentPreferences()
        if (current.videoSource == WelcomeVideoSource.BUNDLED_DEFAULT) {
            val bestTier = WelcomeVideoCompatibilitySelector.selectCompatibleBundledTiers(
                capabilities = deviceCapabilities,
                failedTierKeys = current.failedVideoTierKeys
            ).firstOrNull()
            val targetRawId = bestTier?.rawResId ?: R.raw.default_welcome_video_1080p
            val (durationMs, inspectedRes) = inspectBundledVideoMetadata(targetRawId)
            val resolvedRes = inspectedRes.ifBlank { bestTier?.resolutionLabel.orEmpty() }
            if (current.videoDurationMs <= 0L || current.videoResolutionLabel != resolvedRes) {
                context.autodeckDataStore.edit { prefs ->
                    prefs[Keys.VIDEO_DISPLAY_NAME] =
                        context.getString(R.string.welcome_video_default_name)
                    prefs[Keys.VIDEO_DURATION_MS] = durationMs
                    prefs[Keys.VIDEO_RESOLUTION_LABEL] = resolvedRes
                }
            }
        }
    }

    suspend fun recordFailedVideoTier(tierKey: String) {
        if (tierKey.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val updated = (prefs[Keys.FAILED_VIDEO_TIERS] ?: emptySet()) + tierKey
            prefs[Keys.FAILED_VIDEO_TIERS] = updated
        }
        // Update displayed bundled resolution metadata if we fell back to a lower compatible tier
        ensureBundledMetadataPopulated()
    }

    suspend fun markIncompatibleVideoWarned(warningKey: String) {
        if (warningKey.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.LAST_WARNED_INCOMPATIBLE_VIDEO] = warningKey
        }
    }

    suspend fun setWelcomeVideoEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.WELCOME_VIDEO_ENABLED] = enabled }
    }

    suspend fun setScaleMode(mode: VideoScaleMode) {
        context.autodeckDataStore.edit { it[Keys.SCALE_MODE] = mode.key }
    }

    suspend fun setMuted(muted: Boolean) {
        context.autodeckDataStore.edit { it[Keys.MUTED] = muted }
    }

    suspend fun setPlayOnWakeEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.PLAY_ON_WAKE] = enabled }
    }

    suspend fun setMinSleepSecondsForWake(seconds: Int) {
        context.autodeckDataStore.edit { it[Keys.MIN_SLEEP_SECONDS] = seconds.coerceIn(5, 600) }
    }

    suspend fun setShortcutPackage(slot: ShortcutSlot, packageName: String) {
        context.autodeckDataStore.edit { prefs ->
            when (slot) {
                ShortcutSlot.ANDROID_AUTO -> prefs[Keys.ANDROID_AUTO_PACKAGE] = packageName
                ShortcutSlot.APPLE_CARPLAY -> prefs[Keys.APPLE_CARPLAY_PACKAGE] = packageName
                ShortcutSlot.PHONE -> prefs[Keys.PHONE_PACKAGE] = packageName
                ShortcutSlot.MAPS -> prefs[Keys.MAPS_PACKAGE] = packageName
                ShortcutSlot.RADIO -> prefs[Keys.RADIO_PACKAGE] = packageName
                ShortcutSlot.MUSIC -> prefs[Keys.MUSIC_PACKAGE] = packageName
            }
        }
    }

    suspend fun setUiSoundsEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.UI_SOUNDS_ENABLED] = enabled }
    }

    suspend fun setUiSoundVolumePercent(percent: Int) {
        context.autodeckDataStore.edit { it[Keys.UI_SOUND_VOLUME_PERCENT] = percent.coerceIn(0, 100) }
    }

    suspend fun setDriverName(name: String) {
        val cleanName = name.trim().take(48)
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.DRIVER_NAME] = cleanName
            val existingRaw = prefs[Keys.VEHICLE_PROFILE_JSON]
            if (!existingRaw.isNullOrBlank()) {
                val decoded = VehicleProfileStorageCodec.decode(existingRaw)
                if (decoded.isConfigured) {
                    prefs[Keys.VEHICLE_PROFILE_JSON] = VehicleProfileStorageCodec.encode(
                        decoded.copy(
                            driverName = cleanName,
                            updatedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    suspend fun saveVehicleProfile(profile: VehicleProfile) {
        val now = System.currentTimeMillis()
        context.autodeckDataStore.edit { prefs ->
            val current = VehicleProfileStorageCodec.decode(prefs[Keys.VEHICLE_PROFILE_JSON])
            val configuredAt = current.configuredAtEpochMs.takeIf { it > 0L }
                ?: profile.configuredAtEpochMs.takeIf { it > 0L }
                ?: now
            val sanitized = profile.sanitized().copy(
                isConfigured = true,
                configuredAtEpochMs = configuredAt,
                updatedAtEpochMs = now
            )
            prefs[Keys.VEHICLE_PROFILE_JSON] = VehicleProfileStorageCodec.encode(sanitized)
            if (sanitized.driverName.isNotBlank()) {
                prefs[Keys.DRIVER_NAME] = sanitized.driverName
            }
        }
    }

    suspend fun resetVehicleProfile() {
        context.autodeckDataStore.edit { prefs ->
            prefs.remove(Keys.VEHICLE_PROFILE_JSON)
        }
    }

    suspend fun setWelcomeAnnouncementEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.WELCOME_ANNOUNCEMENT_ENABLED] = enabled }
    }

    suspend fun setSafetyReminderEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.SAFETY_REMINDER_ENABLED] = enabled }
    }

    suspend fun setSafetyReminderVoiceEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.SAFETY_REMINDER_VOICE_ENABLED] = enabled }
    }

    suspend fun setVoiceCommandsEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.VOICE_COMMANDS_ENABLED] = enabled }
    }

    suspend fun setVoiceLanguageTag(languageTag: String) {
        val resolved = VoiceLanguageRegistry.resolve(languageTag).bcp47Tag
        context.autodeckDataStore.edit { it[Keys.VOICE_LANGUAGE_TAG] = resolved }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setVoiceResponseEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { it[Keys.VOICE_RESPONSE_ENABLED] = enabled }
    }

    suspend fun setVoiceResponseVolumePercent(percent: Int) {
        context.autodeckDataStore.edit {
            it[Keys.VOICE_RESPONSE_VOLUME_PERCENT] = percent.coerceIn(0, 100)
        }
    }

    suspend fun setTtsMaleVoicePreferred(enabled: Boolean) {
        context.autodeckDataStore.edit {
            it[Keys.TTS_MALE_VOICE_PREFERRED] = enabled
        }
    }

    suspend fun setVoiceFeedbackStudioConfig(config: com.example.voice.VoiceFeedbackStudioConfig) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VOICE_FEEDBACK_STUDIO_JSON] = com.example.voice.VoiceFeedbackCodec.encode(config)
            prefs[Keys.TTS_MALE_VOICE_PREFERRED] = config.genderFilter == com.example.voice.VoiceGenderFilter.MALE
        }
    }

    suspend fun setDisplayCalibrationConfig(config: com.example.display.DisplayCalibrationConfig) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_CALIBRATION_JSON] = com.example.display.DisplayCalibrationCodec.encode(config)
        }
    }

    suspend fun setThemeId(themeId: AutoDeckThemeId, applySuggestedIcons: Boolean? = null) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = themeId.key
            val shouldApplyIcons = applySuggestedIcons
                ?: (prefs[Keys.AUTO_COORDINATE_ICONS]
                    ?: LauncherPreferences.DEFAULT_AUTO_COORDINATE_ICONS)
            if (shouldApplyIcons) {
                prefs[Keys.ICON_STYLE] = AutoDeckThemeEngine.recommendedIconStyleForTheme(themeId).key
            }
        }
    }

    suspend fun setCustomThemeColors(colors: CustomThemeColors, alsoActivateCustomTheme: Boolean = true) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_BG_ARGB] = colors.backgroundArgb
            prefs[Keys.CUSTOM_CARD_ARGB] = colors.cardArgb
            prefs[Keys.CUSTOM_ACCENT_ARGB] = colors.accentArgb
            prefs[Keys.CUSTOM_BUTTON_ARGB] = colors.buttonArgb
            prefs[Keys.CUSTOM_TEXT_ARGB] = colors.textArgb
            prefs[Keys.CUSTOM_ICON_ARGB] = colors.iconArgb
            prefs[Keys.CUSTOM_NOTIF_ARGB] = colors.notificationPanelArgb
            if (alsoActivateCustomTheme) {
                prefs[Keys.THEME_ID] = AutoDeckThemeId.CUSTOM.key
            }
        }
    }

    suspend fun setIconStyle(style: AutoDeckIconStyle) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.ICON_STYLE] = style.key
        }
    }

    suspend fun setIconSizePreset(sizePreset: IconSizePreset) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.ICON_SIZE_PRESET] = sizePreset.key
        }
    }

    suspend fun setIconShapePreset(shapePreset: IconShapePreset) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.ICON_SHAPE_PRESET] = shapePreset.key
        }
    }

    suspend fun applyIconPackConfig(
        style: AutoDeckIconStyle,
        sizePreset: IconSizePreset,
        shapePreset: IconShapePreset
    ) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.ICON_STYLE] = style.key
            prefs[Keys.ICON_SIZE_PRESET] = sizePreset.key
            prefs[Keys.ICON_SHAPE_PRESET] = shapePreset.key
        }
    }

    suspend fun restoreOriginalIcons() {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.ICON_STYLE] = AutoDeckIconStyle.ORIGINAL.key
            prefs[Keys.ICON_SIZE_PRESET] = IconSizePreset.STANDARD.key
            prefs[Keys.ICON_SHAPE_PRESET] = IconShapePreset.THEME_DEFAULT.key
        }
    }

    suspend fun setAutoCoordinateIcons(enabled: Boolean) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.AUTO_COORDINATE_ICONS] = enabled
            if (enabled) {
                val activeTheme = AutoDeckThemeId.fromKey(prefs[Keys.THEME_ID])
                prefs[Keys.ICON_STYLE] = AutoDeckThemeEngine.recommendedIconStyleForTheme(activeTheme).key
            }
        }
    }

    suspend fun setNotificationPanelEnabled(enabled: Boolean) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PANEL_ENABLED] = enabled
        }
    }

    suspend fun setHideSensitiveNotificationPreviews(hide: Boolean) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.HIDE_SENSITIVE_NOTIFICATIONS] = hide
        }
    }

    suspend fun setNotificationAppFilter(allowAllApps: Boolean, allowedPackages: Set<String>) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_FILTER_ALL_APPS] = allowAllApps
            prefs[Keys.NOTIFICATION_ALLOWED_PACKAGES] = allowedPackages
        }
    }

    suspend fun setNotificationCategoryEnabled(category: NotificationSourceCategory, enabled: Boolean) {
        context.autodeckDataStore.edit { prefs ->
            when (category) {
                NotificationSourceCategory.DOCUMENT -> prefs[Keys.NOTIF_CAT_DOCUMENT] = enabled
                NotificationSourceCategory.MAINTENANCE -> prefs[Keys.NOTIF_CAT_MAINTENANCE] = enabled
                NotificationSourceCategory.CONNECTIVITY -> prefs[Keys.NOTIF_CAT_CONNECTIVITY] = enabled
                NotificationSourceCategory.MUSIC -> prefs[Keys.NOTIF_CAT_MUSIC] = enabled
                NotificationSourceCategory.SYSTEM -> prefs[Keys.NOTIF_CAT_SYSTEM] = enabled
                NotificationSourceCategory.APP -> prefs[Keys.NOTIF_CAT_APP] = enabled
            }
        }
    }

    suspend fun addDismissedNotificationKeys(dedupKeys: Collection<String>) {
        val clean = dedupKeys.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return
        context.autodeckDataStore.edit { prefs ->
            val updated = ((prefs[Keys.NOTIF_DISMISSED_KEYS] ?: emptySet()) + clean)
                .toList()
                .takeLast(80)
                .toSet()
            prefs[Keys.NOTIF_DISMISSED_KEYS] = updated
        }
    }

    suspend fun saveNotificationHistory(entries: List<NotificationHistoryEntry>) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.NOTIF_HISTORY_JSON] = NotificationStorageCodec.encodeHistory(entries)
        }
    }

    suspend fun clearNotificationHistory() {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.NOTIF_HISTORY_JSON] = ""
        }
    }

    suspend fun upsertPersonalShortcut(
        packageName: String,
        customName: String,
        iconKey: ShortcutIconKey
    ) {
        if (packageName.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val existingShortcuts = PersonalShortcutStorageCodec
                .decodeShortcuts(prefs[Keys.PERSONAL_SHORTCUTS_JSON])
                .toMutableList()
            val idx = existingShortcuts.indexOfFirst { it.packageName == packageName }
            val updatedShortcut = PersonalAppShortcut(
                packageName = packageName,
                customName = customName.trim().take(40),
                iconKey = iconKey
            )
            if (idx >= 0) {
                existingShortcuts[idx] = updatedShortcut
            } else {
                existingShortcuts.add(updatedShortcut)
            }
            prefs[Keys.PERSONAL_SHORTCUTS_JSON] =
                PersonalShortcutStorageCodec.encodeShortcuts(existingShortcuts.take(24))

            val favs = decodeOrderedPackages(prefs[Keys.FAVORITE_APPS_ORDER]).toMutableList()
            if (packageName !in favs) {
                favs.add(packageName)
                prefs[Keys.FAVORITE_APPS_ORDER] = encodeOrderedPackages(favs.take(24))
            }
        }
    }

    suspend fun removePersonalShortcut(packageName: String) {
        if (packageName.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val updatedShortcuts = PersonalShortcutStorageCodec
                .decodeShortcuts(prefs[Keys.PERSONAL_SHORTCUTS_JSON])
                .filterNot { it.packageName == packageName }
            prefs[Keys.PERSONAL_SHORTCUTS_JSON] =
                PersonalShortcutStorageCodec.encodeShortcuts(updatedShortcuts)

            val updatedFavs = decodeOrderedPackages(prefs[Keys.FAVORITE_APPS_ORDER])
                .filterNot { it == packageName }
            prefs[Keys.FAVORITE_APPS_ORDER] = encodeOrderedPackages(updatedFavs)
        }
    }

    suspend fun incrementAppLaunchCount(packageName: String) {
        if (packageName.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val counts = PersonalShortcutStorageCodec
                .decodeLaunchCounts(prefs[Keys.APP_LAUNCH_COUNTS_JSON])
                .toMutableMap()
            counts[packageName] = (counts[packageName] ?: 0) + 1
            prefs[Keys.APP_LAUNCH_COUNTS_JSON] =
                PersonalShortcutStorageCodec.encodeLaunchCounts(counts)
        }
    }

    suspend fun addDashboardWidget(
        type: AutoDeckWidgetType,
        spanSize: WidgetSpanSize = type.defaultSpan
    ) {
        context.autodeckDataStore.edit { prefs ->
            val current = WidgetStorageCodec.decodeLayout(prefs[Keys.WIDGET_LAYOUT_JSON]).toMutableList()
            val uniqueId = "w_${type.key}_${System.currentTimeMillis()}"
            current.add(DashboardWidgetPlacement(id = uniqueId, type = type, spanSize = spanSize))
            prefs[Keys.WIDGET_LAYOUT_JSON] = WidgetStorageCodec.encodeLayout(current.take(24))
        }
    }

    suspend fun saveSmartStackConfig(config: SmartStackConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SMART_STACK_CONFIG_JSON] = WidgetStorageCodec.encodeSmartStackConfig(config)
        }
    }

    suspend fun removeDashboardWidget(widgetId: String) {
        context.autodeckDataStore.edit { prefs ->
            val updated = WidgetStorageCodec.decodeLayout(prefs[Keys.WIDGET_LAYOUT_JSON])
                .filterNot { it.id == widgetId }
            prefs[Keys.WIDGET_LAYOUT_JSON] = if (updated.isEmpty()) "[]" else WidgetStorageCodec.encodeLayout(updated)
        }
    }

    suspend fun moveDashboardWidget(widgetId: String, delta: Int) {
        if (delta == 0) return
        context.autodeckDataStore.edit { prefs ->
            val list = WidgetStorageCodec.decodeLayout(prefs[Keys.WIDGET_LAYOUT_JSON]).toMutableList()
            val idx = list.indexOfFirst { it.id == widgetId }
            if (idx < 0) return@edit
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (targetIdx != idx) {
                val item = list.removeAt(idx)
                list.add(targetIdx, item)
                prefs[Keys.WIDGET_LAYOUT_JSON] = WidgetStorageCodec.encodeLayout(list)
            }
        }
    }

    suspend fun cycleDashboardWidgetSize(widgetId: String) {
        context.autodeckDataStore.edit { prefs ->
            val updated = WidgetStorageCodec.decodeLayout(prefs[Keys.WIDGET_LAYOUT_JSON]).map { item ->
                if (item.id == widgetId) item.copy(spanSize = item.spanSize.next()) else item
            }
            prefs[Keys.WIDGET_LAYOUT_JSON] = WidgetStorageCodec.encodeLayout(updated)
        }
    }

    suspend fun setWidgetThemeMode(mode: WidgetThemeMode) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.WIDGET_THEME_MODE] = mode.key
        }
    }

    suspend fun resetWidgetLayout() {
        context.autodeckDataStore.edit { prefs ->
            prefs.remove(Keys.WIDGET_LAYOUT_JSON)
        }
    }

    suspend fun replaceDashboardWidget(widgetId: String, newType: AutoDeckWidgetType) {
        context.autodeckDataStore.edit { prefs ->
            val updated = WidgetStorageCodec.decodeLayout(prefs[Keys.WIDGET_LAYOUT_JSON]).map { item ->
                if (item.id == widgetId) item.copy(type = newType) else item
            }
            prefs[Keys.WIDGET_LAYOUT_JSON] = WidgetStorageCodec.encodeLayout(updated)
        }
    }

    suspend fun saveWidgetDashboardLayout(placements: List<DashboardWidgetPlacement>) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.WIDGET_LAYOUT_JSON] = if (placements.isEmpty()) "[]" else WidgetStorageCodec.encodeLayout(placements.take(24))
        }
    }

    suspend fun saveWidgetClockMusicPolicy(policy: WidgetClockMusicPolicy) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.WIDGET_CLOCK_MUSIC_POLICY_JSON] = WidgetStorageCodec.encodeClockMusicPolicy(policy)
        }
    }

    suspend fun saveAnalogClockStyleConfig(config: AnalogClockStyleConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.ANALOG_CLOCK_STYLE_JSON] = AnalogClockStyleCodec.encode(config)
        }
    }

    suspend fun saveClockGalleryConfig(config: ClockGalleryConfig) = withContext(Dispatchers.IO) {
        val sanitized = config.sanitized()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.CLOCK_GALLERY_CONFIG_JSON] = ClockGalleryCodec.encode(sanitized)
            prefs[Keys.ANALOG_CLOCK_STYLE_JSON] = AnalogClockStyleCodec.encode(sanitized.toLegacyAnalogStyleConfig())
        }
    }

    suspend fun saveSmartSplitScreenConfig(config: SmartSplitScreenConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SPLIT_SCREEN_CONFIG_JSON] = SmartSplitScreenCodec.encode(config.sanitized())
        }
    }

    suspend fun saveSmartDrivingModesConfig(config: SmartDrivingModesConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SMART_DRIVING_MODES_JSON] = SmartDrivingModesCodec.encode(config.sanitized())
        }
    }

    suspend fun saveAmbientThemeStudioConfig(config: AmbientThemeStudioConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.AMBIENT_THEME_STUDIO_JSON] = AmbientThemeStudioCodec.encode(config.sanitized())
        }
    }

    suspend fun saveSmartShortcutManagerConfig(
        config: com.example.launcher.SmartShortcutManagerConfig
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SMART_SHORTCUT_MANAGER_JSON] =
                com.example.launcher.SmartShortcutManagerCodec.encode(config.sanitized())
        }
    }

    suspend fun saveScreensaverStudioConfig(
        config: com.example.ui.ambient.ScreensaverStudioConfig
    ) = withContext(Dispatchers.IO) {
        val clean = config.sanitized()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SCREENSAVER_STUDIO_JSON] =
                com.example.ui.ambient.ScreensaverStudioCodec.encode(clean)
            prefs[Keys.SCREENSAVER_CLOCK_STYLE] = clean.digitalClockStyle.key
            prefs[Keys.SCREENSAVER_THEME_MODE] = clean.appearanceMode.toLegacyThemeMode().key
            prefs[Keys.SCREENSAVER_TAP_TO_EXIT] = clean.tapToExitEnabled
            prefs[Keys.SCREENSAVER_SHOW_SECONDS] = clean.showSeconds
        }
    }

    suspend fun importScreensaverPhoto(sourceUri: Uri): WallpaperImportResult =
        withContext(Dispatchers.IO) {
            val stagingFile = File(context.filesDir, STAGING_SCREENSAVER_PHOTO_FILENAME)
            val targetFile = File(context.filesDir, SCREENSAVER_PHOTO_FILENAME)
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: return@withContext WallpaperImportResult.Error("Unable to read selected photo.")
                inputStream.use { input ->
                    stagingFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
                if (!stagingFile.exists() || stagingFile.length() == 0L) {
                    stagingFile.delete()
                    return@withContext WallpaperImportResult.Error("Selected photo file is empty.")
                }

                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    stagingFile.delete()
                    return@withContext WallpaperImportResult.Error("Selected file is not a valid image.")
                }

                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > 1920 || (bounds.outHeight / sampleSize) > 1200) {
                    sampleSize *= 2
                }
                val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, decodeOpts)
                    ?: run {
                        stagingFile.delete()
                        return@withContext WallpaperImportResult.Error("Unable to decode selected photo.")
                    }

                try {
                    if (targetFile.exists()) targetFile.delete()
                    targetFile.outputStream().use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                    }
                } finally {
                    bitmap.recycle()
                    stagingFile.delete()
                }
                WallpaperImportResult.Success(targetFile.absolutePath)
            } catch (e: Exception) {
                stagingFile.delete()
                WallpaperImportResult.Error(e.localizedMessage ?: "Failed to save screensaver photo.")
            }
        }

    suspend fun clearScreensaverPhoto() = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, SCREENSAVER_PHOTO_FILENAME)
        if (file.exists()) {
            runCatching { file.delete() }
        }
    }

    suspend fun saveStartupExperienceConfig(
        config: com.example.startup.StartupExperienceConfig,
        driverName: String? = null,
        welcomeAnnouncementEnabled: Boolean? = null,
        safetyReminderEnabled: Boolean? = null,
        safetyReminderVoiceEnabled: Boolean? = null,
        videoSource: WelcomeVideoSource? = null,
        welcomeVideoEnabled: Boolean? = null
    ) = withContext(Dispatchers.IO) {
        val clean = config.sanitized()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.STARTUP_STUDIO_JSON] =
                com.example.startup.StartupExperienceCodec.encode(clean)
            if (driverName != null) {
                prefs[Keys.DRIVER_NAME] = driverName.trim().take(40)
            }
            if (welcomeAnnouncementEnabled != null) {
                prefs[Keys.WELCOME_ANNOUNCEMENT_ENABLED] = welcomeAnnouncementEnabled
            }
            if (safetyReminderEnabled != null) {
                prefs[Keys.SAFETY_REMINDER_ENABLED] = safetyReminderEnabled
            }
            if (safetyReminderVoiceEnabled != null) {
                prefs[Keys.SAFETY_REMINDER_VOICE_ENABLED] = safetyReminderVoiceEnabled
            }
            if (videoSource != null) {
                prefs[Keys.VIDEO_SOURCE] = videoSource.key
            }
            if (welcomeVideoEnabled != null) {
                prefs[Keys.WELCOME_VIDEO_ENABLED] = welcomeVideoEnabled
            }
        }
    }

    suspend fun saveVoiceCommandCustomizerConfig(
        config: com.example.voice.VoiceCommandCustomizerConfig
    ) = withContext(Dispatchers.IO) {
        val clean = config.sanitized()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VOICE_COMMAND_CUSTOMIZER_JSON] =
                com.example.voice.VoiceCommandCustomizerCodec.encode(clean)
        }
    }

    suspend fun savePassengerModeConfig(
        config: com.example.menu.PassengerModeConfig
    ) = withContext(Dispatchers.IO) {
        val clean = config.sanitized()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.PASSENGER_MODE_CONFIG_JSON] =
                com.example.menu.PassengerModeCodec.encode(clean)
        }
    }

    suspend fun saveDrivingReminderCentreConfig(
        config: com.example.reminders.DrivingReminderCentreConfig
    ) = withContext(Dispatchers.IO) {
        val clean = config.sanitized()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.DRIVING_REMINDER_CENTRE_JSON] =
                com.example.reminders.DrivingReminderCodec.encodeConfig(clean)
        }
    }

    suspend fun importStartupBackgroundPhoto(sourceUri: Uri): WallpaperImportResult =
        withContext(Dispatchers.IO) {
            val stagingFile = File(context.filesDir, STAGING_STARTUP_BG_FILENAME)
            val targetFile = File(context.filesDir, STARTUP_BG_FILENAME)
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: return@withContext WallpaperImportResult.Error("Unable to read selected image.")
                inputStream.use { input ->
                    stagingFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
                if (!stagingFile.exists() || stagingFile.length() == 0L) {
                    stagingFile.delete()
                    return@withContext WallpaperImportResult.Error("Selected image file is empty.")
                }

                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    stagingFile.delete()
                    return@withContext WallpaperImportResult.Error("Selected file is not a valid image.")
                }

                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > 1920 || (bounds.outHeight / sampleSize) > 1200) {
                    sampleSize *= 2
                }
                val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, decodeOpts)
                    ?: run {
                        stagingFile.delete()
                        return@withContext WallpaperImportResult.Error("Unable to decode selected image.")
                    }

                try {
                    if (targetFile.exists()) targetFile.delete()
                    targetFile.outputStream().use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                    }
                } finally {
                    bitmap.recycle()
                    stagingFile.delete()
                }
                WallpaperImportResult.Success(targetFile.absolutePath)
            } catch (e: Exception) {
                stagingFile.delete()
                WallpaperImportResult.Error(e.localizedMessage ?: "Failed to save startup background.")
            }
        }

    suspend fun clearStartupBackgroundPhoto() = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, STARTUP_BG_FILENAME)
        if (file.exists()) {
            runCatching { file.delete() }
        }
    }

    suspend fun saveHomePage1Layout(config: HomePage1LayoutConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.HOME_PAGE1_LAYOUT_JSON] = HomePage1LayoutCodec.encode(config)
        }
    }

    suspend fun saveDashboardStudioConfig(
        config: com.example.ui.dashboardstudio.DashboardStudioConfig
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.DASHBOARD_STUDIO_JSON] =
                com.example.ui.dashboardstudio.DashboardStudioCodec.encode(config.sanitized())
        }
    }

    suspend fun saveSmartAppDockConfig(
        config: com.example.dock.SmartAppDockConfig
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SMART_APP_DOCK_JSON] =
                com.example.dock.SmartAppDockCodec.encode(config.sanitized())
        }
    }

    suspend fun saveRecentActivityConfig(
        config: com.example.activity.RecentActivityConfig
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.RECENT_ACTIVITY_JSON] =
                com.example.activity.RecentActivityCodec.encode(config.sanitized())
        }
    }

    suspend fun clearAllRecentActivityHistory() = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            val current = com.example.activity.RecentActivityCodec.decode(prefs[Keys.RECENT_ACTIVITY_JSON])
            prefs[Keys.RECENT_ACTIVITY_JSON] = com.example.activity.RecentActivityCodec.encode(
                com.example.activity.RecentActivityEngine.clearHistory(current)
            )
            prefs.remove(Keys.RECENT_APPS_ORDER)
        }
    }

    suspend fun saveMusicPlayerCustomization(config: MusicPlayerCustomization) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.MUSIC_PLAYER_STYLE_JSON] = MusicPlayerStyleCodec.encode(config)
        }
    }

    suspend fun saveBudgetExpenses(records: List<VehicleExpenseRecord>) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.BUDGET_EXPENSES_JSON] = VehicleFinanceStorageCodec.encodeExpenses(records)
        }
    }

    suspend fun saveMileageRecords(records: List<FuelMileageRecord>) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.MILEAGE_RECORDS_JSON] = VehicleFinanceStorageCodec.encodeMileageRecords(records)
        }
    }

    suspend fun setEqualizerConfig(config: EqualizerConfig) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.EQ_MASTER_ENABLED] = config.masterEnabled
            prefs[Keys.EQ_PRESET_KEY] = config.selectedPreset.key
            prefs[Keys.EQ_ACTIVE_CUSTOM_ID] = config.activeCustomProfileId
            prefs[Keys.EQ_BANDS_CSV] = EqualizerStorageCodec.encodeBands(config.bandLevelsDb)
            prefs[Keys.EQ_BASS_TONE_DB] = config.bassToneDb.coerceIn(-6f, 6f)
            prefs[Keys.EQ_MID_TONE_DB] = config.midToneDb.coerceIn(-6f, 6f)
            prefs[Keys.EQ_TREBLE_TONE_DB] = config.trebleToneDb.coerceIn(-6f, 6f)
            prefs[Keys.EQ_BALANCE] = config.balance.coerceIn(-1f, 1f)
            prefs[Keys.EQ_LOUDNESS_ENABLED] = config.loudnessEnabled
            prefs[Keys.EQ_LOUDNESS_PERCENT] = config.loudnessPercent.coerceIn(0, 100)
            prefs[Keys.EQ_CONCERT_ENABLED] = config.concertModeEnabled
            prefs[Keys.EQ_CONCERT_SPACE] = config.concertSpace.key
            prefs[Keys.EQ_SOUNDSTAGE_WIDTH] = config.soundstageWidthPercent.coerceIn(0, 100)
            prefs[Keys.EQ_MUSIC_CLARITY] = config.musicClarityPercent.coerceIn(0, 100)
            prefs[Keys.EQ_VOCAL_CLARITY] = config.vocalClarityPercent.coerceIn(0, 100)
            prefs[Keys.EQ_CONTROLLED_BASS] = config.controlledBassPercent.coerceIn(0, 100)
            prefs[Keys.EQ_BASS_BOOST_ENABLED] = config.bassBoostEnabled
            prefs[Keys.EQ_BASS_MODE] = config.bassMode.key
            prefs[Keys.EQ_BASS_INTENSITY] = config.bassIntensityPercent.coerceIn(0, 100)
            prefs[Keys.EQ_LOW_FREQ_CONTROL] = config.lowFrequencyControlPercent.coerceIn(0, 100)
            prefs[Keys.EQ_FADER] = config.fader.coerceIn(-1f, 1f)
        }
    }

    suspend fun saveCustomEqualizerProfile(profile: CustomEqualizerProfile) {
        context.autodeckDataStore.edit { prefs ->
            val existing = EqualizerStorageCodec.decodeCustomProfiles(prefs[Keys.EQ_CUSTOM_PROFILES])
                .filterNot { it.id == profile.id || it.name.equals(profile.name, ignoreCase = true) }
            val normalized = profile.copy(
                bandLevelsDb = EqualizerDspMath.normalizeTenBands(profile.bandLevelsDb)
            )
            val updated = (listOf(normalized) + existing).take(12)
            prefs[Keys.EQ_CUSTOM_PROFILES] = EqualizerStorageCodec.encodeCustomProfiles(updated)
            prefs[Keys.EQ_PRESET_KEY] = SoundPreset.CUSTOM.key
            prefs[Keys.EQ_ACTIVE_CUSTOM_ID] = normalized.id
        }
    }

    suspend fun deleteCustomEqualizerProfile(profileId: String) {
        context.autodeckDataStore.edit { prefs ->
            val updated = EqualizerStorageCodec.decodeCustomProfiles(prefs[Keys.EQ_CUSTOM_PROFILES])
                .filterNot { it.id == profileId }
            prefs[Keys.EQ_CUSTOM_PROFILES] = EqualizerStorageCodec.encodeCustomProfiles(updated)
            if (prefs[Keys.EQ_ACTIVE_CUSTOM_ID] == profileId) {
                prefs[Keys.EQ_ACTIVE_CUSTOM_ID] = ""
            }
        }
    }

    suspend fun resetEqualizerToDefaults() {
        setEqualizerConfig(EqualizerConfig.defaultConfig())
    }

    suspend fun setHomePage2Order(orderKeys: List<String>) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.HOME_PAGE2_ORDER] = HomePage2TileId.encodeOrderKeys(orderKeys)
        }
    }

    suspend fun resetHomePage2Order() {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.HOME_PAGE2_ORDER] = HomePage2TileId.encodeOrderKeys(HomePage2TileId.defaultOrderKeys)
        }
    }

    suspend fun toggleFavoriteApp(packageName: String) {
        if (packageName.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val current = decodeOrderedPackages(prefs[Keys.FAVORITE_APPS_ORDER]).toMutableList()
            if (packageName in current) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.FAVORITE_APPS_ORDER] = encodeOrderedPackages(current.take(24))
        }
    }

    suspend fun moveFavoriteApp(packageName: String, delta: Int) {
        if (packageName.isBlank() || delta == 0) return
        context.autodeckDataStore.edit { prefs ->
            val current = decodeOrderedPackages(prefs[Keys.FAVORITE_APPS_ORDER]).toMutableList()
            val idx = current.indexOf(packageName)
            if (idx >= 0) {
                val target = (idx + delta).coerceIn(0, current.lastIndex)
                if (target != idx) {
                    val item = current.removeAt(idx)
                    current.add(target, item)
                    prefs[Keys.FAVORITE_APPS_ORDER] = encodeOrderedPackages(current)
                }
            }
        }
    }

    suspend fun recordRecentApp(packageName: String) {
        if (packageName.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val existing = decodeOrderedPackages(prefs[Keys.RECENT_APPS_ORDER])
                .filterNot { it == packageName }
            val updated = (listOf(packageName) + existing).take(10)
            prefs[Keys.RECENT_APPS_ORDER] = encodeOrderedPackages(updated)
        }
    }

    suspend fun toggleHideApp(packageName: String) {
        if (packageName.isBlank()) return
        context.autodeckDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_APP_PACKAGES] ?: emptySet()).toMutableSet()
            if (packageName in current) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.HIDDEN_APP_PACKAGES] = current
        }
    }

    suspend fun setWallpaperDimPercent(percent: Int) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_DIM_PERCENT] = percent.coerceIn(0, 85)
        }
    }

    suspend fun setScreensaverClockStyle(style: DynamicClockStyle) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SCREENSAVER_CLOCK_STYLE] = style.key
        }
    }

    suspend fun setScreensaverThemeMode(mode: ScreensaverThemeMode) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SCREENSAVER_THEME_MODE] = mode.key
        }
    }

    suspend fun setScreensaverTapToExit(enabled: Boolean) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SCREENSAVER_TAP_TO_EXIT] = enabled
        }
    }

    suspend fun setScreensaverShowSeconds(enabled: Boolean) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.SCREENSAVER_SHOW_SECONDS] = enabled
        }
    }

    suspend fun importCustomWallpaper(sourceUri: Uri): WallpaperImportResult =
        withContext(Dispatchers.IO) {
            val stagingFile = File(context.filesDir, STAGING_WALLPAPER_FILENAME)
            val targetFile = File(context.filesDir, CUSTOM_WALLPAPER_FILENAME)
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: return@withContext WallpaperImportResult.Error("Unable to read selected image.")
                inputStream.use { input ->
                    stagingFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
                if (!stagingFile.exists() || stagingFile.length() == 0L) {
                    stagingFile.delete()
                    return@withContext WallpaperImportResult.Error("Selected image file is empty.")
                }

                val bounds = android.graphics.BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    stagingFile.delete()
                    return@withContext WallpaperImportResult.Error("Selected file is not a valid image.")
                }

                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > 1920 || (bounds.outHeight / sampleSize) > 1200) {
                    sampleSize *= 2
                }
                val decodeOpts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val bitmap = android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, decodeOpts)
                    ?: run {
                        stagingFile.delete()
                        return@withContext WallpaperImportResult.Error("Unable to decode selected wallpaper.")
                    }

                try {
                    if (targetFile.exists()) targetFile.delete()
                    targetFile.outputStream().use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                    }
                } finally {
                    bitmap.recycle()
                    stagingFile.delete()
                }

                context.autodeckDataStore.edit { prefs ->
                    prefs[Keys.CUSTOM_WALLPAPER_PATH] = targetFile.absolutePath
                }
                WallpaperImportResult.Success(targetFile.absolutePath)
            } catch (e: Exception) {
                stagingFile.delete()
                WallpaperImportResult.Error(e.localizedMessage ?: "Failed to save wallpaper.")
            }
        }

    suspend fun clearCustomWallpaper() = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, CUSTOM_WALLPAPER_FILENAME)
        if (file.exists()) {
            runCatching { file.delete() }
        }
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = ""
        }
    }

    suspend fun saveWallpaperStudioConfig(config: com.example.wallpaper.WallpaperStudioConfig) =
        withContext(Dispatchers.IO) {
            val safe = config.sanitized()
            context.autodeckDataStore.edit { prefs ->
                prefs[Keys.WALLPAPER_STUDIO_JSON] = com.example.wallpaper.WallpaperStudioCodec.encode(safe)
            }
            // Delete slot image files only when no slot references them anymore.
            val referenced = setOf(safe.daySlot.customFilePath, safe.nightSlot.customFilePath)
            listOf(DAY_WALLPAPER_FILENAME, NIGHT_WALLPAPER_FILENAME).forEach { name ->
                val f = File(context.filesDir, name)
                if (f.exists() && f.absolutePath !in referenced) {
                    runCatching { f.delete() }
                }
            }
        }

    suspend fun resetWallpaperStudioConfig() = withContext(Dispatchers.IO) {
        listOf(DAY_WALLPAPER_FILENAME, NIGHT_WALLPAPER_FILENAME, CUSTOM_WALLPAPER_FILENAME).forEach { name ->
            val f = File(context.filesDir, name)
            if (f.exists()) runCatching { f.delete() }
        }
        val defaults = com.example.wallpaper.WallpaperStudioEngine.restoreDefaults()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_STUDIO_JSON] = com.example.wallpaper.WallpaperStudioCodec.encode(defaults)
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = ""
            prefs[Keys.WALLPAPER_DIM_PERCENT] = LauncherPreferences.DEFAULT_WALLPAPER_DIM_PERCENT
        }
    }

    suspend fun importWallpaperForSlot(
        sourceUri: Uri,
        slot: com.example.wallpaper.WallpaperSlot
    ): ScopedWallpaperImportResult = withContext(Dispatchers.IO) {
        val stagingFile = File(context.filesDir, STAGING_WALLPAPER_FILENAME)
        val targetName = if (slot == com.example.wallpaper.WallpaperSlot.DAY) {
            DAY_WALLPAPER_FILENAME
        } else {
            NIGHT_WALLPAPER_FILENAME
        }
        val targetFile = File(context.filesDir, targetName)
        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext ScopedWallpaperImportResult.Error("Unable to read selected image.")
            inputStream.use { input ->
                stagingFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            }
            if (!stagingFile.exists() || stagingFile.length() == 0L) {
                stagingFile.delete()
                return@withContext ScopedWallpaperImportResult.Error("Selected image file is empty.")
            }

            val bounds = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, bounds)
            val originalWidth = bounds.outWidth
            val originalHeight = bounds.outHeight
            if (originalWidth <= 0 || originalHeight <= 0) {
                stagingFile.delete()
                return@withContext ScopedWallpaperImportResult.Error("Selected file is not a valid image.")
            }

            var sampleSize = 1
            while ((originalWidth / sampleSize) > 1920 || (originalHeight / sampleSize) > 1200) {
                sampleSize *= 2
            }
            val decodeOpts = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            val bitmap = android.graphics.BitmapFactory.decodeFile(stagingFile.absolutePath, decodeOpts)
                ?: run {
                    stagingFile.delete()
                    return@withContext ScopedWallpaperImportResult.Error("Unable to decode selected wallpaper.")
                }

            try {
                if (targetFile.exists()) targetFile.delete()
                targetFile.outputStream().use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                }
            } finally {
                bitmap.recycle()
                stagingFile.delete()
            }

            ScopedWallpaperImportResult.Success(
                path = targetFile.absolutePath,
                width = originalWidth,
                height = originalHeight
            )
        } catch (e: Exception) {
            stagingFile.delete()
            ScopedWallpaperImportResult.Error(e.localizedMessage ?: "Failed to import wallpaper.")
        }
    }

    suspend fun resetThemeToDefault() = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, CUSTOM_WALLPAPER_FILENAME)
        if (file.exists()) {
            runCatching { file.delete() }
        }
        val defaults = CustomThemeColors()
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = AutoDeckThemeId.ORIGINAL_PURPLE.key
            prefs[Keys.CUSTOM_BG_ARGB] = defaults.backgroundArgb
            prefs[Keys.CUSTOM_CARD_ARGB] = defaults.cardArgb
            prefs[Keys.CUSTOM_ACCENT_ARGB] = defaults.accentArgb
            prefs[Keys.CUSTOM_BUTTON_ARGB] = defaults.buttonArgb
            prefs[Keys.CUSTOM_TEXT_ARGB] = defaults.textArgb
            prefs[Keys.CUSTOM_ICON_ARGB] = defaults.iconArgb
            prefs[Keys.CUSTOM_NOTIF_ARGB] = defaults.notificationPanelArgb
            prefs[Keys.ICON_STYLE] = AutoDeckIconStyle.ORIGINAL.key
            prefs[Keys.ICON_SIZE_PRESET] = IconSizePreset.STANDARD.key
            prefs[Keys.ICON_SHAPE_PRESET] = IconShapePreset.THEME_DEFAULT.key
            prefs[Keys.AUTO_COORDINATE_ICONS] = LauncherPreferences.DEFAULT_AUTO_COORDINATE_ICONS
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = ""
            prefs[Keys.WALLPAPER_DIM_PERCENT] = LauncherPreferences.DEFAULT_WALLPAPER_DIM_PERCENT
        }
    }

    private fun decodeOrderedPackages(encoded: String?): List<String> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split('|').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    private fun encodeOrderedPackages(packages: List<String>): String =
        packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")

    suspend fun recordPendingWake(timestampMs: Long) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.PENDING_WAKE_TIMESTAMP] = timestampMs
        }
    }

    suspend fun clearPendingWake() {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.PENDING_WAKE_TIMESTAMP] = 0L
        }
    }

    suspend fun markWelcomePlaybackConsumed(bootSnapshot: BootSnapshot) {
        DirectBootFlagStore.clearPendingBoot(context)
        context.autodeckDataStore.edit { prefs ->
            if (bootSnapshot.bootCount > 0) {
                prefs[Keys.LAST_CONSUMED_BOOT_COUNT] = bootSnapshot.bootCount
            }
            prefs[Keys.LAST_CONSUMED_BOOT_EPOCH] = bootSnapshot.bootEpochMs
            prefs[Keys.PENDING_BOOT_TRIGGER] = false
            prefs[Keys.PENDING_WAKE_TIMESTAMP] = 0L
        }
    }

    /**
     * Copies a user-selected SAF MP4 into app-private internal storage and validates
     * its video track & metadata before committing. Guarantees instant offline playback
     * at cold boot before external USB/SD mounts and protects against corrupt files.
     */
    suspend fun importCustomWelcomeVideo(sourceUri: Uri): VideoImportResult =
        withContext(Dispatchers.IO) {
            val stagingFile = File(context.filesDir, STAGING_VIDEO_FILENAME)
            val targetFile = File(context.filesDir, CUSTOM_VIDEO_FILENAME)
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: return@withContext VideoImportResult.Error("Unable to read selected file.")

                inputStream.use { input ->
                    stagingFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }

                if (!stagingFile.exists() || stagingFile.length() == 0L) {
                    stagingFile.delete()
                    return@withContext VideoImportResult.Error("Selected file is empty.")
                }

                val inspectedSpec = WelcomeVideoCompatibilitySelector.inspectVideoFileSpec(stagingFile)
                val validation = if (inspectedSpec != null) {
                    val (spec, durationMs) = inspectedSpec
                    if (!deviceCapabilities.supportsVideo(spec, requireHardware = false)) {
                        stagingFile.delete()
                        return@withContext VideoImportResult.Error(
                            "This device does not support ${spec.width}×${spec.height} (${spec.mimeType}). Please select an H.264/AAC MP4."
                        )
                    }
                    durationMs to "${spec.width}×${spec.height}"
                } else {
                    validateVideoFile(stagingFile)
                }

                if (validation == null) {
                    stagingFile.delete()
                    return@withContext VideoImportResult.Error(
                        "File is corrupted or has no supported video track."
                    )
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!stagingFile.renameTo(targetFile)) {
                    stagingFile.copyTo(targetFile, overwrite = true)
                    stagingFile.delete()
                }

                val displayName = resolveDisplayName(sourceUri) ?: "custom_welcome.mp4"
                val (durationMs, resolutionLabel) = validation

                context.autodeckDataStore.edit { prefs ->
                    prefs[Keys.VIDEO_SOURCE] = WelcomeVideoSource.CUSTOM_INTERNAL.key
                    prefs[Keys.CUSTOM_VIDEO_PATH] = targetFile.absolutePath
                    prefs[Keys.VIDEO_DISPLAY_NAME] = displayName
                    prefs[Keys.VIDEO_DURATION_MS] = durationMs
                    prefs[Keys.VIDEO_RESOLUTION_LABEL] = resolutionLabel
                    prefs[Keys.WELCOME_VIDEO_ENABLED] = true
                    prefs[Keys.FAILED_VIDEO_TIERS] = emptySet()
                    prefs[Keys.LAST_WARNED_INCOMPATIBLE_VIDEO] = ""
                }

                VideoImportResult.Success(
                    displayName = displayName,
                    durationMs = durationMs,
                    resolutionLabel = resolutionLabel
                )
            } catch (e: Exception) {
                stagingFile.delete()
                VideoImportResult.Error(e.localizedMessage ?: "Failed to import MP4 video.")
            }
        }

    suspend fun resetToBundledDefault(): Unit = withContext(Dispatchers.IO) {
        val customFile = File(context.filesDir, CUSTOM_VIDEO_FILENAME)
        if (customFile.exists()) {
            customFile.delete()
        }
        val bestTier = WelcomeVideoCompatibilitySelector.selectCompatibleBundledTiers(
            capabilities = deviceCapabilities,
            failedTierKeys = emptySet()
        ).firstOrNull()
        val targetRawId = bestTier?.rawResId ?: R.raw.default_welcome_video_1080p
        val (durationMs, inspectedRes) = inspectBundledVideoMetadata(targetRawId)
        val resolutionLabel = inspectedRes.ifBlank { bestTier?.resolutionLabel.orEmpty() }
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VIDEO_SOURCE] = WelcomeVideoSource.BUNDLED_DEFAULT.key
            prefs[Keys.CUSTOM_VIDEO_PATH] = ""
            prefs[Keys.VIDEO_DISPLAY_NAME] = context.getString(R.string.welcome_video_default_name)
            prefs[Keys.VIDEO_DURATION_MS] = durationMs
            prefs[Keys.VIDEO_RESOLUTION_LABEL] = resolutionLabel
            prefs[Keys.WELCOME_VIDEO_ENABLED] = true
            prefs[Keys.FAILED_VIDEO_TIERS] = emptySet()
            prefs[Keys.LAST_WARNED_INCOMPATIBLE_VIDEO] = ""
        }
    }

    suspend fun clearWelcomeVideo(): Unit = withContext(Dispatchers.IO) {
        val customFile = File(context.filesDir, CUSTOM_VIDEO_FILENAME)
        if (customFile.exists()) {
            customFile.delete()
        }
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VIDEO_SOURCE] = WelcomeVideoSource.NONE.key
            prefs[Keys.CUSTOM_VIDEO_PATH] = ""
            prefs[Keys.VIDEO_DISPLAY_NAME] = ""
            prefs[Keys.VIDEO_DURATION_MS] = 0L
            prefs[Keys.VIDEO_RESOLUTION_LABEL] = ""
            prefs[Keys.WELCOME_VIDEO_ENABLED] = false
            prefs[Keys.FAILED_VIDEO_TIERS] = emptySet()
            prefs[Keys.LAST_WARNED_INCOMPATIBLE_VIDEO] = ""
        }
    }

    fun resolvePlayableVideoSource(prefs: LauncherPreferences): ResolvedVideoSource {
        return when (prefs.videoSource) {
            WelcomeVideoSource.BUNDLED_DEFAULT -> {
                val displayName = prefs.videoDisplayName.ifBlank {
                    context.getString(R.string.welcome_video_default_name)
                }
                val candidates = WelcomeVideoCompatibilitySelector.resolveBundledCandidates(
                    context = context,
                    displayName = displayName,
                    capabilities = deviceCapabilities,
                    failedTierKeys = prefs.failedVideoTierKeys
                )
                if (candidates.isNotEmpty()) {
                    ResolvedVideoSource.Valid(candidates)
                } else {
                    ResolvedVideoSource.Incompatible(
                        warningKey = "bundled_all_tiers_failed",
                        reason = "device decoder does not support welcome video"
                    )
                }
            }

            WelcomeVideoSource.CUSTOM_INTERNAL -> {
                val path = prefs.customVideoPath
                if (path.isBlank()) {
                    return ResolvedVideoSource.Missing("No custom MP4 file configured.")
                }
                val file = File(path)
                if (!file.exists() || !file.canRead() || file.length() <= 0L) {
                    return ResolvedVideoSource.Missing("Imported MP4 file is missing or unreadable.")
                }
                val customTierKey = "custom:${file.absolutePath}:${file.lastModified()}:${file.length()}"
                val inspected = WelcomeVideoCompatibilitySelector.inspectVideoFileSpec(file)
                val customSupported = inspected == null ||
                    deviceCapabilities.supportsVideo(inspected.first, requireHardware = false)

                val candidates = mutableListOf<PlayableVideoCandidate>()
                if (customSupported && customTierKey !in prefs.failedVideoTierKeys) {
                    val resLabel = inspected?.let { "${it.first.width}×${it.first.height}" }
                        ?: prefs.videoResolutionLabel
                    candidates.add(
                        PlayableVideoCandidate(
                            uri = Uri.fromFile(file),
                            displayName = prefs.videoDisplayName.ifBlank { file.name },
                            resolutionLabel = resLabel,
                            tierKey = customTierKey,
                            durationMs = inspected?.second ?: prefs.videoDurationMs
                        )
                    )
                }

                // Append device-compatible bundled renditions so playback falls back cleanly
                // if a custom MP4 turns out to be unsupported on this head unit.
                val bundledFallbacks = WelcomeVideoCompatibilitySelector.resolveBundledCandidates(
                    context = context,
                    displayName = context.getString(R.string.welcome_video_default_name),
                    capabilities = deviceCapabilities,
                    failedTierKeys = prefs.failedVideoTierKeys
                )
                candidates.addAll(bundledFallbacks)

                if (candidates.isNotEmpty()) {
                    ResolvedVideoSource.Valid(candidates)
                } else {
                    ResolvedVideoSource.Incompatible(
                        warningKey = customTierKey,
                        reason = "unsupported codec or resolution on this head unit"
                    )
                }
            }

            WelcomeVideoSource.NONE -> {
                ResolvedVideoSource.Missing("Welcome video is cleared.")
            }
        }
    }

    private fun validateVideoFile(file: File): Pair<Long, String>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
            )?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
            )?.toIntOrNull() ?: 0

            if (hasVideo != "yes" || durationMs <= 0L || width <= 0 || height <= 0) {
                null
            } else {
                durationMs to "${width}×${height}"
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun inspectBundledVideoMetadata(rawResId: Int): Pair<Long, String> {
        val retriever = MediaMetadataRetriever()
        return try {
            context.resources.openRawResourceFd(rawResId).use { afd ->
                retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                val width = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull() ?: 0
                val height = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull() ?: 0
                val res = if (width > 0 && height > 0) "${width}×${height}" else ""
                durationMs to res
            }
        } catch (_: Throwable) {
            0L to ""
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun saveVehicleMenuOrder(orderKeys: List<String>) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VEHICLE_MENU_ORDER] = VehicleMenuStorageCodec.encodeOrder(orderKeys)
        }
    }

    suspend fun saveVehicleMenuCustomizations(
        customizations: Map<String, MenuShortcutCustomization>
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VEHICLE_MENU_CUSTOMIZATIONS_JSON] =
                VehicleMenuStorageCodec.encodeVehicleCustomizations(customizations)
        }
    }

    suspend fun saveInstalledAppOrder(packages: List<String>) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.INSTALLED_APP_ORDER] = VehicleMenuStorageCodec.encodeOrder(packages)
        }
    }

    suspend fun saveInstalledAppCustomizations(
        customizations: Map<String, InstalledAppMenuCustomization>
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.INSTALLED_APP_CUSTOMIZATIONS_JSON] =
                VehicleMenuStorageCodec.encodeAppCustomizations(customizations)
        }
    }

    suspend fun saveValetModeConfig(config: ValetModeConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.VALET_MODE_JSON] = VehicleMenuStorageCodec.encodeValetConfig(config)
        }
    }

    suspend fun saveQuietModeConfig(config: QuietModeConfig) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.QUIET_MODE_JSON] = VehicleMenuStorageCodec.encodeQuietConfig(config)
        }
    }

    suspend fun resetVehicleAndAppsMenuToDefault() = withContext(Dispatchers.IO) {
        val iconDir = File(context.filesDir, SHORTCUT_ICONS_DIR)
        runCatching {
            if (iconDir.exists()) iconDir.deleteRecursively()
        }
        context.autodeckDataStore.edit { prefs ->
            prefs.remove(Keys.VEHICLE_MENU_ORDER)
            prefs.remove(Keys.VEHICLE_MENU_CUSTOMIZATIONS_JSON)
            prefs.remove(Keys.INSTALLED_APP_ORDER)
            prefs.remove(Keys.INSTALLED_APP_CUSTOMIZATIONS_JSON)
        }
    }

    /**
     * Imports a user-selected image from Android's zero-permission Photo Picker into
     * app-private storage, downscaled to <=256px for memory-safe car head-unit rendering.
     */
    suspend fun importCustomShortcutIcon(uri: Uri, targetKey: String): String? = withContext(Dispatchers.IO) {
        val sanitized = targetKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
        if (sanitized.isBlank()) return@withContext null
        val iconDir = File(context.filesDir, SHORTCUT_ICONS_DIR).apply { mkdirs() }
        val destFile = File(iconDir, "icon_${sanitized}.png")
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                sample *= 2
            }
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return@withContext null
            destFile.outputStream().use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 92, out)
            }
            bitmap.recycle()
            destFile.absolutePath
        }.getOrNull()
    }

    suspend fun saveDriverProfilesState(
        state: com.example.profiles.DriverProfilesStoreState
    ) = withContext(Dispatchers.IO) {
        context.autodeckDataStore.edit { prefs ->
            prefs[Keys.DRIVER_PROFILES_STUDIO_JSON] =
                com.example.profiles.DriverProfileCodec.encode(state.sanitized())
        }
    }

    /**
     * Atomically applies all six cockpit domains from [profile] along with the updated
     * [nextState] in a single DataStore transaction so profile switching never leaves
     * mixed or half-applied settings.
     */
    suspend fun applyDriverProfileAtomically(
        profile: com.example.profiles.DriverProfile,
        nextState: com.example.profiles.DriverProfilesStoreState
    ) = withContext(Dispatchers.IO) {
        val snap = profile.snapshot.sanitized()
        context.autodeckDataStore.edit { prefs ->
            // Identity
            prefs[Keys.DRIVER_NAME] = profile.name.trim().take(40)
            // 1. Dashboard Layouts
            prefs[Keys.HOME_PAGE1_LAYOUT_JSON] = snap.homePage1LayoutJson
            prefs[Keys.HOME_PAGE2_ORDER] = snap.homePage2OrderKeys.joinToString(",")
            prefs[Keys.DASHBOARD_STUDIO_JSON] = snap.dashboardStudioJson
            prefs[Keys.WIDGET_LAYOUT_JSON] = snap.widgetLayoutJson
            prefs[Keys.WIDGET_THEME_MODE] = snap.widgetThemeModeKey
            prefs[Keys.SMART_STACK_CONFIG_JSON] = snap.smartStackConfigJson
            // 2. Themes & Icons
            prefs[Keys.THEME_ID] = snap.themeIdKey
            prefs[Keys.CUSTOM_BG_ARGB] = snap.customThemeBgArgb
            prefs[Keys.CUSTOM_CARD_ARGB] = snap.customThemeCardArgb
            prefs[Keys.CUSTOM_ACCENT_ARGB] = snap.customThemeAccentArgb
            prefs[Keys.CUSTOM_BUTTON_ARGB] = snap.customThemeButtonArgb
            prefs[Keys.CUSTOM_TEXT_ARGB] = snap.customThemeTextArgb
            prefs[Keys.CUSTOM_ICON_ARGB] = snap.customThemeIconArgb
            prefs[Keys.CUSTOM_NOTIF_ARGB] = snap.customThemeNotifArgb
            prefs[Keys.ICON_STYLE] = snap.iconStyleKey
            prefs[Keys.ICON_SIZE_PRESET] = snap.iconSizePresetKey
            prefs[Keys.ICON_SHAPE_PRESET] = snap.iconShapePresetKey
            prefs[Keys.AUTO_COORDINATE_ICONS] = snap.autoCoordinateIcons
            prefs[Keys.AMBIENT_THEME_STUDIO_JSON] = snap.ambientThemeStudioJson
            // 3. Wallpaper Preferences
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = snap.customWallpaperPath
            prefs[Keys.WALLPAPER_DIM_PERCENT] = snap.wallpaperDimPercent.coerceIn(0, 85)
            prefs[Keys.WALLPAPER_STUDIO_JSON] = snap.wallpaperStudioJson
            // 4. Audio Profiles
            prefs[Keys.EQ_MASTER_ENABLED] = snap.eqMasterEnabled
            prefs[Keys.EQ_PRESET_KEY] = snap.eqPresetKey
            prefs[Keys.EQ_ACTIVE_CUSTOM_ID] = snap.eqActiveCustomId
            prefs[Keys.EQ_BANDS_CSV] = snap.eqBandsCsv
            prefs[Keys.EQ_BASS_TONE_DB] = snap.eqBassToneDb
            prefs[Keys.EQ_MID_TONE_DB] = snap.eqMidToneDb
            prefs[Keys.EQ_TREBLE_TONE_DB] = snap.eqTrebleToneDb
            prefs[Keys.EQ_BALANCE] = snap.eqBalance
            prefs[Keys.EQ_FADER] = snap.eqFader
            prefs[Keys.EQ_LOUDNESS_ENABLED] = snap.eqLoudnessEnabled
            prefs[Keys.EQ_LOUDNESS_PERCENT] = snap.eqLoudnessPercent
            prefs[Keys.EQ_CONCERT_ENABLED] = snap.eqConcertEnabled
            prefs[Keys.EQ_CONCERT_SPACE] = snap.eqConcertSpaceKey
            prefs[Keys.EQ_SOUNDSTAGE_WIDTH] = snap.eqSoundstageWidth
            prefs[Keys.EQ_MUSIC_CLARITY] = snap.eqMusicClarity
            prefs[Keys.EQ_VOCAL_CLARITY] = snap.eqVocalClarity
            prefs[Keys.EQ_CONTROLLED_BASS] = snap.eqControlledBass
            prefs[Keys.EQ_BASS_BOOST_ENABLED] = snap.eqBassBoostEnabled
            prefs[Keys.EQ_BASS_MODE] = snap.eqBassModeKey
            prefs[Keys.EQ_BASS_INTENSITY] = snap.eqBassIntensity
            prefs[Keys.EQ_LOW_FREQ_CONTROL] = snap.eqLowFreqControl
            prefs[Keys.EQ_CUSTOM_PROFILES] = snap.eqCustomProfilesRaw
            prefs[Keys.UI_SOUNDS_ENABLED] = snap.uiSoundsEnabled
            prefs[Keys.UI_SOUND_VOLUME_PERCENT] = snap.uiSoundVolumePercent
            prefs[Keys.VOICE_RESPONSE_ENABLED] = snap.voiceResponseEnabled
            prefs[Keys.VOICE_RESPONSE_VOLUME_PERCENT] = snap.voiceResponseVolumePercent
            prefs[Keys.TTS_MALE_VOICE_PREFERRED] = snap.ttsMaleVoicePreferred
            // 5. Clock Preferences
            prefs[Keys.SCREENSAVER_CLOCK_STYLE] = snap.screensaverClockStyleKey
            prefs[Keys.SCREENSAVER_THEME_MODE] = snap.screensaverThemeModeKey
            prefs[Keys.SCREENSAVER_TAP_TO_EXIT] = snap.screensaverTapToExit
            prefs[Keys.SCREENSAVER_SHOW_SECONDS] = snap.screensaverShowSeconds
            prefs[Keys.ANALOG_CLOCK_STYLE_JSON] = snap.analogClockStyleJson
            prefs[Keys.CLOCK_GALLERY_CONFIG_JSON] = snap.clockGalleryConfigJson
            prefs[Keys.SCREENSAVER_STUDIO_JSON] = snap.screensaverStudioJson
            // 6. App Dock Configurations
            prefs[Keys.SMART_APP_DOCK_JSON] = snap.smartAppDockJson
            // Updated Profile Store
            prefs[Keys.DRIVER_PROFILES_STUDIO_JSON] =
                com.example.profiles.DriverProfileCodec.encode(nextState.sanitized())
        }
    }

    /**
     * Exports a strictly allowlisted snapshot of non-sensitive AutoDeck settings from DataStore.
     * Excludes PINs/passwords, valet mode, notification history, expenses, and vehicle logs.
     */
    suspend fun exportBackupPayload(
        sections: Set<com.example.backup.BackupSection>
    ): org.json.JSONObject = withContext(Dispatchers.IO) {
        val prefs = context.autodeckDataStore.data
            .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }
            .first()
        val payload = org.json.JSONObject()

        if (com.example.backup.BackupSection.THEMES in sections) {
            payload.put(
                com.example.backup.BackupSection.THEMES.key,
                org.json.JSONObject().apply {
                    prefs[Keys.THEME_ID]?.let { put("theme_id", it) }
                    prefs[Keys.CUSTOM_BG_ARGB]?.let { put("custom_theme_bg_argb", it) }
                    prefs[Keys.CUSTOM_CARD_ARGB]?.let { put("custom_theme_card_argb", it) }
                    prefs[Keys.CUSTOM_ACCENT_ARGB]?.let { put("custom_theme_accent_argb", it) }
                    prefs[Keys.CUSTOM_BUTTON_ARGB]?.let { put("custom_theme_button_argb", it) }
                    prefs[Keys.CUSTOM_TEXT_ARGB]?.let { put("custom_theme_text_argb", it) }
                    prefs[Keys.CUSTOM_ICON_ARGB]?.let { put("custom_theme_icon_argb", it) }
                    prefs[Keys.CUSTOM_NOTIF_ARGB]?.let { put("custom_theme_notif_argb", it) }
                    prefs[Keys.ICON_STYLE]?.let { put("icon_style", it) }
                    prefs[Keys.ICON_SIZE_PRESET]?.let { put("icon_size_preset", it) }
                    prefs[Keys.ICON_SHAPE_PRESET]?.let { put("icon_shape_preset", it) }
                    prefs[Keys.AUTO_COORDINATE_ICONS]?.let { put("auto_coordinate_icons", it) }
                    prefs[Keys.AMBIENT_THEME_STUDIO_JSON]?.let { put("ambient_theme_studio_json", it) }
                    prefs[Keys.DISPLAY_CALIBRATION_JSON]?.let { put("display_calibration_json", it) }
                }
            )
        }

        if (com.example.backup.BackupSection.DASHBOARD_LAYOUTS in sections) {
            payload.put(
                com.example.backup.BackupSection.DASHBOARD_LAYOUTS.key,
                org.json.JSONObject().apply {
                    prefs[Keys.HOME_PAGE1_LAYOUT_JSON]?.let { put("home_page1_layout_json", it) }
                    prefs[Keys.HOME_PAGE2_ORDER]?.let { put("home_page2_order", it) }
                    prefs[Keys.WIDGET_LAYOUT_JSON]?.let { put("widget_layout_json", it) }
                    prefs[Keys.WIDGET_THEME_MODE]?.let { put("widget_theme_mode", it) }
                    prefs[Keys.WIDGET_CLOCK_MUSIC_POLICY_JSON]?.let { put("widget_clock_music_policy_json", it) }
                    prefs[Keys.SMART_STACK_CONFIG_JSON]?.let { put("smart_stack_config_json", it) }
                    prefs[Keys.DASHBOARD_STUDIO_JSON]?.let { put("dashboard_studio_json", it) }
                    prefs[Keys.SMART_APP_DOCK_JSON]?.let { put("smart_app_dock_json", it) }
                    prefs[Keys.SMART_SHORTCUT_MANAGER_JSON]?.let { put("smart_shortcut_manager_json", it) }
                    prefs[Keys.VEHICLE_MENU_ORDER]?.let { put("vehicle_menu_order", it) }
                    prefs[Keys.MUSIC_PLAYER_STYLE_JSON]?.let { put("music_player_style_json", it) }
                }
            )
        }

        if (com.example.backup.BackupSection.WALLPAPERS in sections) {
            payload.put(
                com.example.backup.BackupSection.WALLPAPERS.key,
                org.json.JSONObject().apply {
                    prefs[Keys.WALLPAPER_DIM_PERCENT]?.let { put("wallpaper_dim_percent", it) }
                    prefs[Keys.WALLPAPER_STUDIO_JSON]?.let { put("wallpaper_studio_json", it) }
                }
            )
        }

        if (com.example.backup.BackupSection.CLOCK_PREFERENCES in sections) {
            payload.put(
                com.example.backup.BackupSection.CLOCK_PREFERENCES.key,
                org.json.JSONObject().apply {
                    prefs[Keys.SCREENSAVER_CLOCK_STYLE]?.let { put("screensaver_clock_style", it) }
                    prefs[Keys.SCREENSAVER_THEME_MODE]?.let { put("screensaver_theme_mode", it) }
                    prefs[Keys.SCREENSAVER_TAP_TO_EXIT]?.let { put("screensaver_tap_to_exit", it) }
                    prefs[Keys.SCREENSAVER_SHOW_SECONDS]?.let { put("screensaver_show_seconds", it) }
                    prefs[Keys.ANALOG_CLOCK_STYLE_JSON]?.let { put("analog_clock_style_json", it) }
                    prefs[Keys.CLOCK_GALLERY_CONFIG_JSON]?.let { put("clock_gallery_config_json", it) }
                    prefs[Keys.SCREENSAVER_STUDIO_JSON]?.let { put("screensaver_studio_json", it) }
                }
            )
        }

        if (com.example.backup.BackupSection.AUDIO_PROFILES in sections) {
            payload.put(
                com.example.backup.BackupSection.AUDIO_PROFILES.key,
                org.json.JSONObject().apply {
                    prefs[Keys.EQ_MASTER_ENABLED]?.let { put("eq_master_enabled", it) }
                    prefs[Keys.EQ_PRESET_KEY]?.let { put("eq_preset_key", it) }
                    prefs[Keys.EQ_ACTIVE_CUSTOM_ID]?.let { put("eq_active_custom_id", it) }
                    prefs[Keys.EQ_BANDS_CSV]?.let { put("eq_bands_csv", it) }
                    prefs[Keys.EQ_BASS_TONE_DB]?.let { put("eq_bass_tone_db", it.toDouble()) }
                    prefs[Keys.EQ_MID_TONE_DB]?.let { put("eq_mid_tone_db", it.toDouble()) }
                    prefs[Keys.EQ_TREBLE_TONE_DB]?.let { put("eq_treble_tone_db", it.toDouble()) }
                    prefs[Keys.EQ_BALANCE]?.let { put("eq_balance", it.toDouble()) }
                    prefs[Keys.EQ_FADER]?.let { put("eq_fader", it.toDouble()) }
                    prefs[Keys.EQ_LOUDNESS_ENABLED]?.let { put("eq_loudness_enabled", it) }
                    prefs[Keys.EQ_LOUDNESS_PERCENT]?.let { put("eq_loudness_percent", it) }
                    prefs[Keys.EQ_CONCERT_ENABLED]?.let { put("eq_concert_enabled", it) }
                    prefs[Keys.EQ_CONCERT_SPACE]?.let { put("eq_concert_space", it) }
                    prefs[Keys.EQ_SOUNDSTAGE_WIDTH]?.let { put("eq_soundstage_width", it) }
                    prefs[Keys.EQ_MUSIC_CLARITY]?.let { put("eq_music_clarity", it) }
                    prefs[Keys.EQ_VOCAL_CLARITY]?.let { put("eq_vocal_clarity", it) }
                    prefs[Keys.EQ_CONTROLLED_BASS]?.let { put("eq_controlled_bass", it) }
                    prefs[Keys.EQ_BASS_BOOST_ENABLED]?.let { put("eq_bass_boost_enabled", it) }
                    prefs[Keys.EQ_BASS_MODE]?.let { put("eq_bass_mode", it) }
                    prefs[Keys.EQ_BASS_INTENSITY]?.let { put("eq_bass_intensity", it) }
                    prefs[Keys.EQ_LOW_FREQ_CONTROL]?.let { put("eq_low_freq_control", it) }
                    prefs[Keys.EQ_CUSTOM_PROFILES]?.let { put("eq_custom_profiles", it) }
                    prefs[Keys.UI_SOUNDS_ENABLED]?.let { put("ui_sounds_enabled", it) }
                    prefs[Keys.UI_SOUND_VOLUME_PERCENT]?.let { put("ui_sound_volume_percent", it) }
                    prefs[Keys.VOICE_RESPONSE_ENABLED]?.let { put("voice_response_enabled", it) }
                    prefs[Keys.VOICE_RESPONSE_VOLUME_PERCENT]?.let { put("voice_response_volume_percent", it) }
                    prefs[Keys.TTS_MALE_VOICE_PREFERRED]?.let { put("tts_male_voice_preferred", it) }
                    prefs[Keys.VOICE_FEEDBACK_STUDIO_JSON]?.let { put("voice_feedback_studio_json", it) }
                }
            )
        }

        if (com.example.backup.BackupSection.DRIVER_PROFILES in sections) {
            payload.put(
                com.example.backup.BackupSection.DRIVER_PROFILES.key,
                org.json.JSONObject().apply {
                    prefs[Keys.DRIVER_NAME]?.let { put("driver_name", it) }
                    prefs[Keys.WELCOME_ANNOUNCEMENT_ENABLED]?.let { put("welcome_announcement_enabled", it) }
                    prefs[Keys.SAFETY_REMINDER_ENABLED]?.let { put("safety_reminder_enabled", it) }
                    prefs[Keys.SAFETY_REMINDER_VOICE_ENABLED]?.let { put("safety_reminder_voice_enabled", it) }
                    prefs[Keys.STARTUP_STUDIO_JSON]?.let { put("startup_studio_json", it) }
                    prefs[Keys.DRIVER_PROFILES_STUDIO_JSON]?.let { put("driver_profiles_studio_json", it) }
                }
            )
        }
        payload
    }

    /**
     * Atomically restores validated, allowlisted backup keys into DataStore.
     * Never writes unknown keys or sensitive/PIN fields.
     */
    suspend fun restoreBackupPayload(
        payload: org.json.JSONObject,
        sections: Set<com.example.backup.BackupSection>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var restoredCount = 0
            context.autodeckDataStore.edit { prefs ->
                fun putStr(obj: org.json.JSONObject, jsonKey: String, dsKey: androidx.datastore.preferences.core.Preferences.Key<String>) {
                    if (obj.has(jsonKey) && !obj.isNull(jsonKey)) {
                        prefs[dsKey] = obj.getString(jsonKey)
                        restoredCount++
                    }
                }
                fun putBool(obj: org.json.JSONObject, jsonKey: String, dsKey: androidx.datastore.preferences.core.Preferences.Key<Boolean>) {
                    if (obj.has(jsonKey) && !obj.isNull(jsonKey)) {
                        prefs[dsKey] = obj.getBoolean(jsonKey)
                        restoredCount++
                    }
                }
                fun putInt(obj: org.json.JSONObject, jsonKey: String, dsKey: androidx.datastore.preferences.core.Preferences.Key<Int>) {
                    if (obj.has(jsonKey) && !obj.isNull(jsonKey)) {
                        prefs[dsKey] = obj.getInt(jsonKey)
                        restoredCount++
                    }
                }
                fun putLong(obj: org.json.JSONObject, jsonKey: String, dsKey: androidx.datastore.preferences.core.Preferences.Key<Long>) {
                    if (obj.has(jsonKey) && !obj.isNull(jsonKey)) {
                        prefs[dsKey] = obj.getLong(jsonKey)
                        restoredCount++
                    }
                }
                fun putFloat(obj: org.json.JSONObject, jsonKey: String, dsKey: androidx.datastore.preferences.core.Preferences.Key<Float>) {
                    if (obj.has(jsonKey) && !obj.isNull(jsonKey)) {
                        prefs[dsKey] = obj.getDouble(jsonKey).toFloat()
                        restoredCount++
                    }
                }

                if (com.example.backup.BackupSection.THEMES in sections) {
                    payload.optJSONObject(com.example.backup.BackupSection.THEMES.key)?.let { o ->
                        putStr(o, "theme_id", Keys.THEME_ID)
                        putLong(o, "custom_theme_bg_argb", Keys.CUSTOM_BG_ARGB)
                        putLong(o, "custom_theme_card_argb", Keys.CUSTOM_CARD_ARGB)
                        putLong(o, "custom_theme_accent_argb", Keys.CUSTOM_ACCENT_ARGB)
                        putLong(o, "custom_theme_button_argb", Keys.CUSTOM_BUTTON_ARGB)
                        putLong(o, "custom_theme_text_argb", Keys.CUSTOM_TEXT_ARGB)
                        putLong(o, "custom_theme_icon_argb", Keys.CUSTOM_ICON_ARGB)
                        putLong(o, "custom_theme_notif_argb", Keys.CUSTOM_NOTIF_ARGB)
                        putStr(o, "icon_style", Keys.ICON_STYLE)
                        putStr(o, "icon_size_preset", Keys.ICON_SIZE_PRESET)
                        putStr(o, "icon_shape_preset", Keys.ICON_SHAPE_PRESET)
                        putBool(o, "auto_coordinate_icons", Keys.AUTO_COORDINATE_ICONS)
                        putStr(o, "ambient_theme_studio_json", Keys.AMBIENT_THEME_STUDIO_JSON)
                        putStr(o, "display_calibration_json", Keys.DISPLAY_CALIBRATION_JSON)
                    }
                }

                if (com.example.backup.BackupSection.DASHBOARD_LAYOUTS in sections) {
                    payload.optJSONObject(com.example.backup.BackupSection.DASHBOARD_LAYOUTS.key)?.let { o ->
                        putStr(o, "home_page1_layout_json", Keys.HOME_PAGE1_LAYOUT_JSON)
                        putStr(o, "home_page2_order", Keys.HOME_PAGE2_ORDER)
                        putStr(o, "widget_layout_json", Keys.WIDGET_LAYOUT_JSON)
                        putStr(o, "widget_theme_mode", Keys.WIDGET_THEME_MODE)
                        putStr(o, "widget_clock_music_policy_json", Keys.WIDGET_CLOCK_MUSIC_POLICY_JSON)
                        putStr(o, "smart_stack_config_json", Keys.SMART_STACK_CONFIG_JSON)
                        putStr(o, "dashboard_studio_json", Keys.DASHBOARD_STUDIO_JSON)
                        putStr(o, "smart_app_dock_json", Keys.SMART_APP_DOCK_JSON)
                        putStr(o, "smart_shortcut_manager_json", Keys.SMART_SHORTCUT_MANAGER_JSON)
                        putStr(o, "vehicle_menu_order", Keys.VEHICLE_MENU_ORDER)
                        putStr(o, "music_player_style_json", Keys.MUSIC_PLAYER_STYLE_JSON)
                    }
                }

                if (com.example.backup.BackupSection.WALLPAPERS in sections) {
                    payload.optJSONObject(com.example.backup.BackupSection.WALLPAPERS.key)?.let { o ->
                        if (o.has("wallpaper_dim_percent") && !o.isNull("wallpaper_dim_percent")) {
                            prefs[Keys.WALLPAPER_DIM_PERCENT] = o.getInt("wallpaper_dim_percent").coerceIn(0, 85)
                            restoredCount++
                        }
                        putStr(o, "wallpaper_studio_json", Keys.WALLPAPER_STUDIO_JSON)
                    }
                }

                if (com.example.backup.BackupSection.CLOCK_PREFERENCES in sections) {
                    payload.optJSONObject(com.example.backup.BackupSection.CLOCK_PREFERENCES.key)?.let { o ->
                        putStr(o, "screensaver_clock_style", Keys.SCREENSAVER_CLOCK_STYLE)
                        putStr(o, "screensaver_theme_mode", Keys.SCREENSAVER_THEME_MODE)
                        putBool(o, "screensaver_tap_to_exit", Keys.SCREENSAVER_TAP_TO_EXIT)
                        putBool(o, "screensaver_show_seconds", Keys.SCREENSAVER_SHOW_SECONDS)
                        putStr(o, "analog_clock_style_json", Keys.ANALOG_CLOCK_STYLE_JSON)
                        putStr(o, "clock_gallery_config_json", Keys.CLOCK_GALLERY_CONFIG_JSON)
                        putStr(o, "screensaver_studio_json", Keys.SCREENSAVER_STUDIO_JSON)
                    }
                }

                if (com.example.backup.BackupSection.AUDIO_PROFILES in sections) {
                    payload.optJSONObject(com.example.backup.BackupSection.AUDIO_PROFILES.key)?.let { o ->
                        putBool(o, "eq_master_enabled", Keys.EQ_MASTER_ENABLED)
                        putStr(o, "eq_preset_key", Keys.EQ_PRESET_KEY)
                        putStr(o, "eq_active_custom_id", Keys.EQ_ACTIVE_CUSTOM_ID)
                        putStr(o, "eq_bands_csv", Keys.EQ_BANDS_CSV)
                        putFloat(o, "eq_bass_tone_db", Keys.EQ_BASS_TONE_DB)
                        putFloat(o, "eq_mid_tone_db", Keys.EQ_MID_TONE_DB)
                        putFloat(o, "eq_treble_tone_db", Keys.EQ_TREBLE_TONE_DB)
                        putFloat(o, "eq_balance", Keys.EQ_BALANCE)
                        putFloat(o, "eq_fader", Keys.EQ_FADER)
                        putBool(o, "eq_loudness_enabled", Keys.EQ_LOUDNESS_ENABLED)
                        putInt(o, "eq_loudness_percent", Keys.EQ_LOUDNESS_PERCENT)
                        putBool(o, "eq_concert_enabled", Keys.EQ_CONCERT_ENABLED)
                        putStr(o, "eq_concert_space", Keys.EQ_CONCERT_SPACE)
                        putInt(o, "eq_soundstage_width", Keys.EQ_SOUNDSTAGE_WIDTH)
                        putInt(o, "eq_music_clarity", Keys.EQ_MUSIC_CLARITY)
                        putInt(o, "eq_vocal_clarity", Keys.EQ_VOCAL_CLARITY)
                        putInt(o, "eq_controlled_bass", Keys.EQ_CONTROLLED_BASS)
                        putBool(o, "eq_bass_boost_enabled", Keys.EQ_BASS_BOOST_ENABLED)
                        putStr(o, "eq_bass_mode", Keys.EQ_BASS_MODE)
                        putInt(o, "eq_bass_intensity", Keys.EQ_BASS_INTENSITY)
                        putInt(o, "eq_low_freq_control", Keys.EQ_LOW_FREQ_CONTROL)
                        putStr(o, "eq_custom_profiles", Keys.EQ_CUSTOM_PROFILES)
                        putBool(o, "ui_sounds_enabled", Keys.UI_SOUNDS_ENABLED)
                        putInt(o, "ui_sound_volume_percent", Keys.UI_SOUND_VOLUME_PERCENT)
                        putBool(o, "voice_response_enabled", Keys.VOICE_RESPONSE_ENABLED)
                        putInt(o, "voice_response_volume_percent", Keys.VOICE_RESPONSE_VOLUME_PERCENT)
                        putBool(o, "tts_male_voice_preferred", Keys.TTS_MALE_VOICE_PREFERRED)
                        putStr(o, "voice_feedback_studio_json", Keys.VOICE_FEEDBACK_STUDIO_JSON)
                    }
                }

                if (com.example.backup.BackupSection.DRIVER_PROFILES in sections) {
                    payload.optJSONObject(com.example.backup.BackupSection.DRIVER_PROFILES.key)?.let { o ->
                        putStr(o, "driver_name", Keys.DRIVER_NAME)
                        putBool(o, "welcome_announcement_enabled", Keys.WELCOME_ANNOUNCEMENT_ENABLED)
                        putBool(o, "safety_reminder_enabled", Keys.SAFETY_REMINDER_ENABLED)
                        putBool(o, "safety_reminder_voice_enabled", Keys.SAFETY_REMINDER_VOICE_ENABLED)
                        putStr(o, "startup_studio_json", Keys.STARTUP_STUDIO_JSON)
                        if (o.has("driver_profiles_studio_json") && !o.isNull("driver_profiles_studio_json")) {
                            val importedRaw = o.getString("driver_profiles_studio_json")
                            val decodedImported = com.example.profiles.DriverProfileCodec.decode(importedRaw)
                            val existingDecoded = com.example.profiles.DriverProfileCodec.decode(
                                prefs[Keys.DRIVER_PROFILES_STUDIO_JSON]
                            )
                            val merged = com.example.profiles.DriverProfileOps.mergeImportedProfiles(
                                existing = existingDecoded,
                                imported = decodedImported
                            )
                            prefs[Keys.DRIVER_PROFILES_STUDIO_JSON] =
                                com.example.profiles.DriverProfileCodec.encode(merged)
                            restoredCount++
                        }
                    }
                }
            }
            restoredCount
        }
    }

    companion object {
        private const val CUSTOM_VIDEO_FILENAME = "welcome_video.mp4"
        private const val STAGING_VIDEO_FILENAME = "welcome_video_staging.mp4"
        private const val CUSTOM_WALLPAPER_FILENAME = "custom_wallpaper.jpg"
        private const val DAY_WALLPAPER_FILENAME = "wallpaper_day.jpg"
        private const val NIGHT_WALLPAPER_FILENAME = "wallpaper_night.jpg"
        private const val STAGING_WALLPAPER_FILENAME = "custom_wallpaper_staging.tmp"
        private const val SCREENSAVER_PHOTO_FILENAME = "screensaver_custom_photo.jpg"
        private const val STAGING_SCREENSAVER_PHOTO_FILENAME = "screensaver_custom_photo.tmp"
        private const val STARTUP_BG_FILENAME = "startup_custom_background.jpg"
        private const val STAGING_STARTUP_BG_FILENAME = "startup_custom_background.tmp"
        private const val SHORTCUT_ICONS_DIR = "shortcut_icons"
    }
}
