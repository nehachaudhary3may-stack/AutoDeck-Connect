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
import com.example.startup.BootSnapshot
import com.example.startup.DirectBootFlagStore
import com.example.startup.MediaCodecDeviceCapabilities
import com.example.startup.PlayableVideoCandidate
import com.example.startup.WelcomeVideoCompatibilitySelector
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.voice.VoiceLanguageRegistry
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
        val EQ_CUSTOM_PROFILES = stringPreferencesKey("eq_custom_profiles")
        val HOME_PAGE2_ORDER = stringPreferencesKey("home_page2_order")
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
                        ?: BassModePreset.BALANCED_BASS.defaultLowFreqFocus).coerceIn(0, 100)
                ),
                customEqualizerProfiles = EqualizerStorageCodec.decodeCustomProfiles(
                    prefs[Keys.EQ_CUSTOM_PROFILES]
                ),
                homePage2Order = HomePage2TileId.decodeOrderKeys(prefs[Keys.HOME_PAGE2_ORDER])
            )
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
        context.autodeckDataStore.edit { it[Keys.DRIVER_NAME] = name.trim().take(48) }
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

    companion object {
        private const val CUSTOM_VIDEO_FILENAME = "welcome_video.mp4"
        private const val STAGING_VIDEO_FILENAME = "welcome_video_staging.mp4"
    }
}
