package com.example.profiles

import androidx.compose.runtime.Immutable
import com.example.audio.BassModePreset
import com.example.audio.ConcertSpacePreset
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerStorageCodec
import com.example.audio.SoundPreset
import com.example.data.LauncherPreferences
import com.example.dock.SmartAppDockCodec
import com.example.dock.SmartAppDockConfig
import com.example.launcher.HomePage2TileId
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverStudioCodec
import com.example.ui.ambient.ScreensaverStudioConfig
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.dashboard.HomePage1LayoutCodec
import com.example.ui.dashboard.HomePage1LayoutConfig
import com.example.ui.dashboardstudio.DashboardStudioCodec
import com.example.ui.dashboardstudio.DashboardStudioConfig
import com.example.ui.dashboardstudio.DashboardStudioOperations
import com.example.ui.theme.AmbientThemeStudioCodec
import com.example.ui.theme.AmbientThemeStudioConfig
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.ui.widgets.AnalogClockStyleCodec
import com.example.ui.widgets.AnalogClockStyleConfig
import com.example.ui.widgets.ClockGalleryCodec
import com.example.ui.widgets.ClockGalleryConfig
import com.example.wallpaper.WallpaperStudioCodec
import com.example.wallpaper.WallpaperStudioConfig
import com.example.widgets.WidgetStorageCodec
import com.example.widgets.WidgetThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Curated automotive profile icon keys rendered using AutoDeck's crisp OEM-inspired vector library.
 */
enum class DriverProfileIcon(
    val key: String,
    val label: String
) {
    DRIVER("driver", "Driver"),
    CAR("car", "Sedan / SUV"),
    STAR("star", "Primary"),
    COMPASS("compass", "Navigator"),
    MUSIC("music", "Audiophile"),
    CLOCK("clock", "Commuter"),
    SHIELD("shield", "Guest / Safe"),
    SUN("sun", "Day Cruiser"),
    MOON("moon", "Night Owl"),
    SPARKLES("sparkles", "Custom");

    companion object {
        fun fromKey(key: String?): DriverProfileIcon =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: DRIVER
    }
}

/**
 * Visual accent preset used to quickly tell driver profiles apart in the switcher.
 */
enum class DriverProfileAccent(
    val key: String,
    val label: String
) {
    THEME_ACCENT("theme", "Theme"),
    COBALT("cobalt", "Cobalt"),
    EMERALD("emerald", "Emerald"),
    AMBER("amber", "Amber"),
    ROSE("rose", "Rose"),
    SLATE("slate", "Slate");

    companion object {
        fun fromKey(key: String?): DriverProfileAccent =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: THEME_ACCENT
    }
}

/**
 * Complete non-sensitive snapshot of a driver's personalized cockpit settings across all
 * six AutoDeck domains:
 * 1. Dashboard layouts
 * 2. Themes & icons
 * 3. Wallpaper preferences
 * 4. Audio profiles
 * 5. Clock preferences
 * 6. App dock configurations
 *
 * Intentionally excludes credentials, PINs, valet locks, expenses, and notification logs.
 */
@Immutable
data class DriverProfileSnapshot(
    // 1. Dashboard Layouts
    val homePage1LayoutJson: String = HomePage1LayoutCodec.encode(HomePage1LayoutConfig()),
    val homePage2OrderKeys: List<String> = HomePage2TileId.defaultOrderKeys,
    val dashboardStudioJson: String = DashboardStudioCodec.encode(DashboardStudioOperations.defaultConfig()),
    val widgetLayoutJson: String = WidgetStorageCodec.encodeLayout(WidgetStorageCodec.defaultLayout()),
    val widgetThemeModeKey: String = WidgetThemeMode.FOLLOW_APP.key,
    val smartStackConfigJson: String = WidgetStorageCodec.encodeSmartStackConfig(com.example.widgets.SmartStackConfig()),
    // 2. Themes & Icons
    val themeIdKey: String = AutoDeckThemeId.ORIGINAL_PURPLE.key,
    val customThemeBgArgb: Long = CustomThemeColors().backgroundArgb,
    val customThemeCardArgb: Long = CustomThemeColors().cardArgb,
    val customThemeAccentArgb: Long = CustomThemeColors().accentArgb,
    val customThemeButtonArgb: Long = CustomThemeColors().buttonArgb,
    val customThemeTextArgb: Long = CustomThemeColors().textArgb,
    val customThemeIconArgb: Long = CustomThemeColors().iconArgb,
    val customThemeNotifArgb: Long = CustomThemeColors().notificationPanelArgb,
    val iconStyleKey: String = AutoDeckIconStyle.ORIGINAL.key,
    val iconSizePresetKey: String = IconSizePreset.STANDARD.key,
    val iconShapePresetKey: String = IconShapePreset.THEME_DEFAULT.key,
    val autoCoordinateIcons: Boolean = LauncherPreferences.DEFAULT_AUTO_COORDINATE_ICONS,
    val ambientThemeStudioJson: String = AmbientThemeStudioCodec.encode(AmbientThemeStudioConfig()),
    // 3. Wallpaper Preferences
    val customWallpaperPath: String = "",
    val wallpaperDimPercent: Int = LauncherPreferences.DEFAULT_WALLPAPER_DIM_PERCENT,
    val wallpaperStudioJson: String = WallpaperStudioCodec.encode(WallpaperStudioConfig()),
    // 4. Audio Profiles
    val eqMasterEnabled: Boolean = false,
    val eqPresetKey: String = SoundPreset.AUTODECK_ORIGINAL.key,
    val eqActiveCustomId: String = "",
    val eqBandsCsv: String = EqualizerStorageCodec.encodeBands(SoundPreset.AUTODECK_ORIGINAL.tenBandDb),
    val eqBassToneDb: Float = 0f,
    val eqMidToneDb: Float = 0f,
    val eqTrebleToneDb: Float = 0f,
    val eqBalance: Float = 0f,
    val eqFader: Float = 0f,
    val eqLoudnessEnabled: Boolean = false,
    val eqLoudnessPercent: Int = 25,
    val eqConcertEnabled: Boolean = false,
    val eqConcertSpaceKey: String = ConcertSpacePreset.CONCERT_HALL.key,
    val eqSoundstageWidth: Int = ConcertSpacePreset.CONCERT_HALL.defaultWidthPercent,
    val eqMusicClarity: Int = ConcertSpacePreset.CONCERT_HALL.defaultMusicClarity,
    val eqVocalClarity: Int = ConcertSpacePreset.CONCERT_HALL.defaultVocalClarity,
    val eqControlledBass: Int = ConcertSpacePreset.CONCERT_HALL.defaultControlledBass,
    val eqBassBoostEnabled: Boolean = false,
    val eqBassModeKey: String = BassModePreset.BALANCED_BASS.key,
    val eqBassIntensity: Int = BassModePreset.BALANCED_BASS.defaultIntensity,
    val eqLowFreqControl: Int = BassModePreset.BALANCED_BASS.defaultLowFreqFocus,
    val eqCustomProfilesRaw: String = "",
    val uiSoundsEnabled: Boolean = LauncherPreferences.DEFAULT_UI_SOUNDS_ENABLED,
    val uiSoundVolumePercent: Int = LauncherPreferences.DEFAULT_UI_SOUND_VOLUME_PERCENT,
    val voiceResponseEnabled: Boolean = LauncherPreferences.DEFAULT_VOICE_RESPONSE_ENABLED,
    val voiceResponseVolumePercent: Int = LauncherPreferences.DEFAULT_VOICE_RESPONSE_VOLUME_PERCENT,
    val ttsMaleVoicePreferred: Boolean = true,
    // 5. Clock Preferences
    val screensaverClockStyleKey: String = DynamicClockStyle.HYUNDAI_HORIZON.key,
    val screensaverThemeModeKey: String = ScreensaverThemeMode.AUTO_FOLLOW.key,
    val screensaverTapToExit: Boolean = true,
    val screensaverShowSeconds: Boolean = true,
    val analogClockStyleJson: String = AnalogClockStyleCodec.encode(AnalogClockStyleConfig()),
    val clockGalleryConfigJson: String = ClockGalleryCodec.encode(ClockGalleryConfig()),
    val screensaverStudioJson: String = ScreensaverStudioCodec.encode(ScreensaverStudioConfig()),
    // 6. App Dock Configurations
    val smartAppDockJson: String = SmartAppDockCodec.encode(SmartAppDockConfig())
) {
    val resolvedThemeId: AutoDeckThemeId get() = AutoDeckThemeId.fromKey(themeIdKey)
    val resolvedIconStyle: AutoDeckIconStyle get() = AutoDeckIconStyle.fromKey(iconStyleKey)
    val resolvedAudioPreset: SoundPreset get() = SoundPreset.fromKey(eqPresetKey)
    val resolvedClockStyle: DynamicClockStyle get() = DynamicClockStyle.fromKey(screensaverClockStyleKey)
    val resolvedClockThemeMode: ScreensaverThemeMode get() = ScreensaverThemeMode.fromKey(screensaverThemeModeKey)
    val resolvedWidgetThemeMode: WidgetThemeMode get() = WidgetThemeMode.fromKey(widgetThemeModeKey)

    val decodedHomePage1Layout: HomePage1LayoutConfig
        get() = HomePage1LayoutCodec.decode(homePage1LayoutJson)

    val decodedDashboardStudio: DashboardStudioConfig
        get() = DashboardStudioCodec.decode(dashboardStudioJson)

    val decodedSmartAppDock: SmartAppDockConfig
        get() = SmartAppDockCodec.decode(smartAppDockJson)

    val decodedWallpaperStudio: WallpaperStudioConfig
        get() = WallpaperStudioCodec.decode(wallpaperStudioJson)

    val decodedClockGallery: ClockGalleryConfig
        get() = ClockGalleryCodec.decode(clockGalleryConfigJson)

    val decodedAnalogClock: AnalogClockStyleConfig
        get() = AnalogClockStyleCodec.decode(analogClockStyleJson)

    val decodedScreensaverStudio: ScreensaverStudioConfig
        get() = ScreensaverStudioCodec.decode(screensaverStudioJson)

    val decodedAmbientThemeStudio: AmbientThemeStudioConfig
        get() = AmbientThemeStudioCodec.decode(ambientThemeStudioJson)

    val customThemeColors: CustomThemeColors
        get() = CustomThemeColors(
            backgroundArgb = customThemeBgArgb,
            cardArgb = customThemeCardArgb,
            accentArgb = customThemeAccentArgb,
            buttonArgb = customThemeButtonArgb,
            textArgb = customThemeTextArgb,
            iconArgb = customThemeIconArgb,
            notificationPanelArgb = customThemeNotifArgb
        )

    val equalizerConfig: EqualizerConfig
        get() = EqualizerConfig(
            masterEnabled = eqMasterEnabled,
            selectedPreset = resolvedAudioPreset,
            activeCustomProfileId = eqActiveCustomId,
            bandLevelsDb = EqualizerStorageCodec.decodeBands(eqBandsCsv),
            bassToneDb = eqBassToneDb.coerceIn(-6f, 6f),
            midToneDb = eqMidToneDb.coerceIn(-6f, 6f),
            trebleToneDb = eqTrebleToneDb.coerceIn(-6f, 6f),
            balance = eqBalance.coerceIn(-1f, 1f),
            fader = eqFader.coerceIn(-1f, 1f),
            loudnessEnabled = eqLoudnessEnabled,
            loudnessPercent = eqLoudnessPercent.coerceIn(0, 100),
            concertModeEnabled = eqConcertEnabled,
            concertSpace = ConcertSpacePreset.fromKey(eqConcertSpaceKey),
            soundstageWidthPercent = eqSoundstageWidth.coerceIn(0, 100),
            musicClarityPercent = eqMusicClarity.coerceIn(0, 100),
            vocalClarityPercent = eqVocalClarity.coerceIn(0, 100),
            controlledBassPercent = eqControlledBass.coerceIn(0, 100),
            bassBoostEnabled = eqBassBoostEnabled,
            bassMode = BassModePreset.fromKey(eqBassModeKey),
            bassIntensityPercent = eqBassIntensity.coerceIn(0, 100),
            lowFrequencyControlPercent = eqLowFreqControl.coerceIn(0, 100)
        )

    fun withTheme(themeId: AutoDeckThemeId): DriverProfileSnapshot =
        copy(themeIdKey = themeId.key)

    fun withIconStyle(style: AutoDeckIconStyle): DriverProfileSnapshot =
        copy(iconStyleKey = style.key)

    fun withWallpaperDim(dimPercent: Int): DriverProfileSnapshot =
        copy(wallpaperDimPercent = dimPercent.coerceIn(0, 85))

    fun withAudioPreset(preset: SoundPreset): DriverProfileSnapshot = copy(
        eqMasterEnabled = preset != SoundPreset.NORMAL,
        eqPresetKey = preset.key,
        eqActiveCustomId = "",
        eqBandsCsv = EqualizerStorageCodec.encodeBands(preset.tenBandDb),
        eqBassBoostEnabled = preset.suggestedBassIntensity > 0,
        eqBassIntensity = preset.suggestedBassIntensity.coerceIn(0, 100),
        eqConcertEnabled = preset.suggestedConcertMode
    )

    fun withClockStyle(style: DynamicClockStyle): DriverProfileSnapshot =
        copy(screensaverClockStyleKey = style.key)

    fun withClockThemeMode(mode: ScreensaverThemeMode): DriverProfileSnapshot =
        copy(screensaverThemeModeKey = mode.key)

    fun withShowSeconds(show: Boolean): DriverProfileSnapshot =
        copy(screensaverShowSeconds = show)

    fun withSmartAppDock(config: SmartAppDockConfig): DriverProfileSnapshot =
        copy(smartAppDockJson = SmartAppDockCodec.encode(config.sanitized()))

    fun withHomePage1Layout(config: HomePage1LayoutConfig): DriverProfileSnapshot =
        copy(homePage1LayoutJson = HomePage1LayoutCodec.encode(config.sanitized()))

    fun sanitized(): DriverProfileSnapshot {
        val cleanPage2 = HomePage2TileId.decodeOrderKeys(
            homePage2OrderKeys.joinToString(",")
        )
        return copy(
            homePage2OrderKeys = cleanPage2,
            themeIdKey = resolvedThemeId.key,
            iconStyleKey = resolvedIconStyle.key,
            iconSizePresetKey = IconSizePreset.fromKey(iconSizePresetKey).key,
            iconShapePresetKey = IconShapePreset.fromKey(iconShapePresetKey).key,
            widgetThemeModeKey = resolvedWidgetThemeMode.key,
            wallpaperDimPercent = wallpaperDimPercent.coerceIn(0, 85),
            eqPresetKey = resolvedAudioPreset.key,
            eqBandsCsv = EqualizerStorageCodec.encodeBands(EqualizerStorageCodec.decodeBands(eqBandsCsv)),
            eqBassToneDb = eqBassToneDb.coerceIn(-6f, 6f),
            eqMidToneDb = eqMidToneDb.coerceIn(-6f, 6f),
            eqTrebleToneDb = eqTrebleToneDb.coerceIn(-6f, 6f),
            eqBalance = eqBalance.coerceIn(-1f, 1f),
            eqFader = eqFader.coerceIn(-1f, 1f),
            eqLoudnessPercent = eqLoudnessPercent.coerceIn(0, 100),
            eqConcertSpaceKey = ConcertSpacePreset.fromKey(eqConcertSpaceKey).key,
            eqSoundstageWidth = eqSoundstageWidth.coerceIn(0, 100),
            eqMusicClarity = eqMusicClarity.coerceIn(0, 100),
            eqVocalClarity = eqVocalClarity.coerceIn(0, 100),
            eqControlledBass = eqControlledBass.coerceIn(0, 100),
            eqBassModeKey = BassModePreset.fromKey(eqBassModeKey).key,
            eqBassIntensity = eqBassIntensity.coerceIn(0, 100),
            eqLowFreqControl = eqLowFreqControl.coerceIn(0, 100),
            uiSoundVolumePercent = uiSoundVolumePercent.coerceIn(0, 100),
            voiceResponseVolumePercent = voiceResponseVolumePercent.coerceIn(0, 100),
            screensaverClockStyleKey = resolvedClockStyle.key,
            screensaverThemeModeKey = resolvedClockThemeMode.key
        )
    }

    companion object {
        fun captureFrom(prefs: LauncherPreferences): DriverProfileSnapshot = DriverProfileSnapshot(
            homePage1LayoutJson = HomePage1LayoutCodec.encode(prefs.homePage1Layout),
            homePage2OrderKeys = prefs.homePage2Order,
            dashboardStudioJson = DashboardStudioCodec.encode(prefs.dashboardStudioConfig),
            widgetLayoutJson = WidgetStorageCodec.encodeLayout(prefs.widgetDashboardLayout),
            widgetThemeModeKey = prefs.widgetThemeMode.key,
            smartStackConfigJson = WidgetStorageCodec.encodeSmartStackConfig(prefs.smartStackConfig),
            themeIdKey = prefs.themeId.key,
            customThemeBgArgb = prefs.customThemeColors.backgroundArgb,
            customThemeCardArgb = prefs.customThemeColors.cardArgb,
            customThemeAccentArgb = prefs.customThemeColors.accentArgb,
            customThemeButtonArgb = prefs.customThemeColors.buttonArgb,
            customThemeTextArgb = prefs.customThemeColors.textArgb,
            customThemeIconArgb = prefs.customThemeColors.iconArgb,
            customThemeNotifArgb = prefs.customThemeColors.notificationPanelArgb,
            iconStyleKey = prefs.iconStyle.key,
            iconSizePresetKey = prefs.iconSizePreset.key,
            iconShapePresetKey = prefs.iconShapePreset.key,
            autoCoordinateIcons = prefs.autoCoordinateIcons,
            ambientThemeStudioJson = AmbientThemeStudioCodec.encode(prefs.ambientThemeStudioConfig),
            customWallpaperPath = prefs.customWallpaperPath,
            wallpaperDimPercent = prefs.wallpaperDimPercent,
            wallpaperStudioJson = WallpaperStudioCodec.encode(prefs.wallpaperStudioConfig),
            eqMasterEnabled = prefs.equalizerConfig.masterEnabled,
            eqPresetKey = prefs.equalizerConfig.selectedPreset.key,
            eqActiveCustomId = prefs.equalizerConfig.activeCustomProfileId,
            eqBandsCsv = EqualizerStorageCodec.encodeBands(prefs.equalizerConfig.bandLevelsDb),
            eqBassToneDb = prefs.equalizerConfig.bassToneDb,
            eqMidToneDb = prefs.equalizerConfig.midToneDb,
            eqTrebleToneDb = prefs.equalizerConfig.trebleToneDb,
            eqBalance = prefs.equalizerConfig.balance,
            eqFader = prefs.equalizerConfig.fader,
            eqLoudnessEnabled = prefs.equalizerConfig.loudnessEnabled,
            eqLoudnessPercent = prefs.equalizerConfig.loudnessPercent,
            eqConcertEnabled = prefs.equalizerConfig.concertModeEnabled,
            eqConcertSpaceKey = prefs.equalizerConfig.concertSpace.key,
            eqSoundstageWidth = prefs.equalizerConfig.soundstageWidthPercent,
            eqMusicClarity = prefs.equalizerConfig.musicClarityPercent,
            eqVocalClarity = prefs.equalizerConfig.vocalClarityPercent,
            eqControlledBass = prefs.equalizerConfig.controlledBassPercent,
            eqBassBoostEnabled = prefs.equalizerConfig.bassBoostEnabled,
            eqBassModeKey = prefs.equalizerConfig.bassMode.key,
            eqBassIntensity = prefs.equalizerConfig.bassIntensityPercent,
            eqLowFreqControl = prefs.equalizerConfig.lowFrequencyControlPercent,
            eqCustomProfilesRaw = EqualizerStorageCodec.encodeCustomProfiles(prefs.customEqualizerProfiles),
            uiSoundsEnabled = prefs.uiSoundsEnabled,
            uiSoundVolumePercent = prefs.uiSoundVolumePercent,
            voiceResponseEnabled = prefs.voiceResponseEnabled,
            voiceResponseVolumePercent = prefs.voiceResponseVolumePercent,
            ttsMaleVoicePreferred = prefs.ttsMaleVoicePreferred,
            screensaverClockStyleKey = prefs.screensaverClockStyle.key,
            screensaverThemeModeKey = prefs.screensaverThemeMode.key,
            screensaverTapToExit = prefs.screensaverTapToExit,
            screensaverShowSeconds = prefs.screensaverShowSeconds,
            analogClockStyleJson = AnalogClockStyleCodec.encode(prefs.analogClockStyleConfig),
            clockGalleryConfigJson = ClockGalleryCodec.encode(prefs.clockGalleryConfig),
            screensaverStudioJson = ScreensaverStudioCodec.encode(prefs.screensaverStudioConfig),
            smartAppDockJson = SmartAppDockCodec.encode(prefs.smartAppDockConfig)
        ).sanitized()
    }
}

@Immutable
data class DriverProfile(
    val id: String,
    val name: String,
    val icon: DriverProfileIcon = DriverProfileIcon.DRIVER,
    val accent: DriverProfileAccent = DriverProfileAccent.THEME_ACCENT,
    val isDefault: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
    val lastUsedAtEpochMs: Long = 0L,
    val snapshot: DriverProfileSnapshot = DriverProfileSnapshot()
) {
    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "D"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }

    fun sanitized(): DriverProfile {
        val cleanId = if (isDefault) {
            DriverProfilesStoreState.DEFAULT_PROFILE_ID
        } else {
            id.trim().ifBlank { "drv_${UUID.randomUUID().toString().take(8)}" }
        }
        val fallbackName = if (isDefault) DriverProfilesStoreState.DEFAULT_PROFILE_NAME else "Driver"
        return copy(
            id = cleanId,
            name = name.trim().ifBlank { fallbackName }.take(DriverProfilesStoreState.MAX_NAME_LENGTH),
            snapshot = snapshot.sanitized()
        )
    }

    fun summaryLabels(): List<String> {
        val dock = snapshot.decodedSmartAppDock
        val dockSummary = if (dock.isVisible) {
            "${dock.position.label} dock (${dock.pinnedApps.size})"
        } else {
            "Dock hidden"
        }
        return listOf(
            snapshot.resolvedThemeId.displayName,
            snapshot.resolvedAudioPreset.displayName,
            snapshot.resolvedClockStyle.displayName,
            dockSummary
        )
    }
}

@Immutable
data class DriverProfilesStoreState(
    val profiles: List<DriverProfile> = listOf(defaultProfile()),
    val activeProfileId: String = DEFAULT_PROFILE_ID,
    val autoSaveOnSwitch: Boolean = true,
    val lastSwitchedAtEpochMs: Long = 0L
) {
    fun activeProfile(): DriverProfile =
        profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull { it.isDefault }
            ?: defaultProfile()

    fun defaultProfileOrNull(): DriverProfile? =
        profiles.firstOrNull { it.isDefault }

    fun sanitized(): DriverProfilesStoreState {
        val cleanList = profiles
            .map { it.sanitized() }
            .distinctBy { it.id }
            .toMutableList()
        if (cleanList.none { it.isDefault }) {
            cleanList.add(0, defaultProfile())
        }
        val ordered = (cleanList.filter { it.isDefault } + cleanList.filterNot { it.isDefault })
            .take(MAX_PROFILES)
        val validActive = if (ordered.any { it.id == activeProfileId }) {
            activeProfileId
        } else {
            ordered.first().id
        }
        return copy(
            profiles = ordered,
            activeProfileId = validActive
        )
    }

    companion object {
        const val DEFAULT_PROFILE_ID = "default_driver"
        const val DEFAULT_PROFILE_NAME = "Default Driver"
        const val MAX_PROFILES = 8
        const val MAX_NAME_LENGTH = 32

        fun defaultProfile(
            name: String = DEFAULT_PROFILE_NAME,
            snapshot: DriverProfileSnapshot = DriverProfileSnapshot(),
            nowEpochMs: Long = 0L
        ): DriverProfile = DriverProfile(
            id = DEFAULT_PROFILE_ID,
            name = name.trim().ifBlank { DEFAULT_PROFILE_NAME }.take(MAX_NAME_LENGTH),
            icon = DriverProfileIcon.STAR,
            accent = DriverProfileAccent.THEME_ACCENT,
            isDefault = true,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
            lastUsedAtEpochMs = nowEpochMs,
            snapshot = snapshot.sanitized()
        )

        fun initial(seedSnapshot: DriverProfileSnapshot = DriverProfileSnapshot()): DriverProfilesStoreState =
            DriverProfilesStoreState(
                profiles = listOf(defaultProfile(snapshot = seedSnapshot)),
                activeProfileId = DEFAULT_PROFILE_ID
            )
    }
}

object DriverProfileOps {

    fun ensureDefault(
        state: DriverProfilesStoreState,
        seedName: String = DriverProfilesStoreState.DEFAULT_PROFILE_NAME,
        seedSnapshot: DriverProfileSnapshot = DriverProfileSnapshot(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): DriverProfilesStoreState {
        if (state.profiles.none { it.isDefault }) {
            val defaultItem = DriverProfilesStoreState.defaultProfile(
                name = seedName,
                snapshot = seedSnapshot,
                nowEpochMs = nowEpochMs
            )
            return state.copy(
                profiles = listOf(defaultItem) + state.profiles,
                activeProfileId = state.activeProfileId.ifBlank { defaultItem.id }
            ).sanitized()
        }
        return state.sanitized()
    }

    fun createProfile(
        state: DriverProfilesStoreState,
        name: String,
        icon: DriverProfileIcon,
        accent: DriverProfileAccent,
        snapshot: DriverProfileSnapshot,
        nowEpochMs: Long = System.currentTimeMillis(),
        profileId: String = "drv_${UUID.randomUUID().toString().take(8)}"
    ): Result<Pair<DriverProfilesStoreState, DriverProfile>> {
        val safeState = state.sanitized()
        if (safeState.profiles.size >= DriverProfilesStoreState.MAX_PROFILES) {
            return Result.failure(
                IllegalStateException("Maximum of ${DriverProfilesStoreState.MAX_PROFILES} driver profiles reached.")
            )
        }
        val cleanName = name.trim().take(DriverProfilesStoreState.MAX_NAME_LENGTH)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a profile name."))
        }
        val created = DriverProfile(
            id = profileId.trim().ifBlank { "drv_${UUID.randomUUID().toString().take(8)}" },
            name = cleanName,
            icon = icon,
            accent = accent,
            isDefault = false,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
            lastUsedAtEpochMs = 0L,
            snapshot = snapshot.sanitized()
        ).sanitized()
        val updated = safeState.copy(
            profiles = safeState.profiles + created
        ).sanitized()
        return Result.success(updated to created)
    }

    fun updateProfileMeta(
        state: DriverProfilesStoreState,
        profileId: String,
        name: String,
        icon: DriverProfileIcon,
        accent: DriverProfileAccent,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<DriverProfilesStoreState> {
        val safeState = state.sanitized()
        val cleanName = name.trim().take(DriverProfilesStoreState.MAX_NAME_LENGTH)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Profile name cannot be empty."))
        }
        val index = safeState.profiles.indexOfFirst { it.id == profileId }
        if (index < 0) {
            return Result.failure(IllegalArgumentException("Driver profile not found."))
        }
        val target = safeState.profiles[index]
        val updatedList = safeState.profiles.toMutableList()
        updatedList[index] = target.copy(
            name = cleanName,
            icon = icon,
            accent = accent,
            updatedAtEpochMs = nowEpochMs
        ).sanitized()
        return Result.success(safeState.copy(profiles = updatedList).sanitized())
    }

    fun updateProfileSnapshot(
        state: DriverProfilesStoreState,
        profileId: String,
        snapshot: DriverProfileSnapshot,
        nowEpochMs: Long = System.currentTimeMillis()
    ): DriverProfilesStoreState {
        val safeState = state.sanitized()
        val updatedList = safeState.profiles.map { profile ->
            if (profile.id == profileId) {
                profile.copy(
                    snapshot = snapshot.sanitized(),
                    updatedAtEpochMs = nowEpochMs
                )
            } else {
                profile
            }
        }
        return safeState.copy(profiles = updatedList).sanitized()
    }

    fun switchActiveProfile(
        state: DriverProfilesStoreState,
        targetProfileId: String,
        outgoingSnapshot: DriverProfileSnapshot? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<Pair<DriverProfilesStoreState, DriverProfile>> {
        val safeState = state.sanitized()
        val target = safeState.profiles.firstOrNull { it.id == targetProfileId }
            ?: return Result.failure(IllegalArgumentException("Selected driver profile no longer exists."))

        val updatedList = safeState.profiles.map { profile ->
            when (profile.id) {
                safeState.activeProfileId -> {
                    val savedOutgoing = if (
                        safeState.autoSaveOnSwitch &&
                        outgoingSnapshot != null &&
                        profile.id != targetProfileId
                    ) {
                        outgoingSnapshot.sanitized()
                    } else {
                        profile.snapshot
                    }
                    if (profile.id == targetProfileId) {
                        profile.copy(
                            snapshot = savedOutgoing,
                            lastUsedAtEpochMs = nowEpochMs
                        )
                    } else {
                        profile.copy(
                            snapshot = savedOutgoing,
                            updatedAtEpochMs = if (safeState.autoSaveOnSwitch && outgoingSnapshot != null) {
                                nowEpochMs
                            } else {
                                profile.updatedAtEpochMs
                            }
                        )
                    }
                }
                targetProfileId -> profile.copy(lastUsedAtEpochMs = nowEpochMs)
                else -> profile
            }
        }
        val nextState = safeState.copy(
            profiles = updatedList,
            activeProfileId = targetProfileId,
            lastSwitchedAtEpochMs = nowEpochMs
        ).sanitized()
        return Result.success(nextState to nextState.activeProfile())
    }

    fun deleteProfile(
        state: DriverProfilesStoreState,
        profileId: String
    ): Result<Pair<DriverProfilesStoreState, Boolean>> {
        val safeState = state.sanitized()
        val target = safeState.profiles.firstOrNull { it.id == profileId }
            ?: return Result.failure(IllegalArgumentException("Driver profile not found."))
        if (target.isDefault) {
            return Result.failure(IllegalStateException("The default driver profile cannot be deleted."))
        }
        val remaining = safeState.profiles.filterNot { it.id == profileId }
        val wasActive = safeState.activeProfileId == profileId
        val nextActiveId = if (wasActive) {
            remaining.firstOrNull { it.isDefault }?.id ?: remaining.first().id
        } else {
            safeState.activeProfileId
        }
        return Result.success(
            safeState.copy(
                profiles = remaining,
                activeProfileId = nextActiveId
            ).sanitized() to wasActive
        )
    }

    fun mergeImportedProfiles(
        existing: DriverProfilesStoreState,
        imported: DriverProfilesStoreState
    ): DriverProfilesStoreState {
        val safeImported = imported.sanitized()
        val safeExisting = existing.sanitized()
        val byId = LinkedHashMap<String, DriverProfile>()
        safeImported.profiles.forEach { byId[it.id] = it }
        safeExisting.profiles.forEach { profile ->
            if (profile.id !in byId && byId.size < DriverProfilesStoreState.MAX_PROFILES) {
                byId[profile.id] = profile
            }
        }
        val mergedList = byId.values.toList()
        val nextActive = if (mergedList.any { it.id == safeImported.activeProfileId }) {
            safeImported.activeProfileId
        } else {
            mergedList.first().id
        }
        return DriverProfilesStoreState(
            profiles = mergedList,
            activeProfileId = nextActive,
            autoSaveOnSwitch = safeImported.autoSaveOnSwitch,
            lastSwitchedAtEpochMs = safeImported.lastSwitchedAtEpochMs
        ).sanitized()
    }
}

object DriverProfileCodec {
    private const val SCHEMA_VERSION = 1

    fun encode(state: DriverProfilesStoreState): String {
        val safe = state.sanitized()
        val arr = JSONArray()
        safe.profiles.forEach { arr.put(encodeProfile(it)) }
        return JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("activeProfileId", safe.activeProfileId)
            put("autoSaveOnSwitch", safe.autoSaveOnSwitch)
            put("lastSwitchedAtEpochMs", safe.lastSwitchedAtEpochMs)
            put("profiles", arr)
        }.toString()
    }

    fun decode(
        rawJson: String?,
        fallbackSnapshot: DriverProfileSnapshot = DriverProfileSnapshot()
    ): DriverProfilesStoreState {
        if (rawJson.isNullOrBlank()) {
            return DriverProfilesStoreState.initial(seedSnapshot = fallbackSnapshot)
        }
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return DriverProfilesStoreState.initial(seedSnapshot = fallbackSnapshot)
        val arr = root.optJSONArray("profiles")
            ?: return DriverProfilesStoreState.initial(seedSnapshot = fallbackSnapshot)
        val parsed = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                decodeProfile(obj)?.let { add(it) }
            }
        }
        if (parsed.isEmpty()) {
            return DriverProfilesStoreState.initial(seedSnapshot = fallbackSnapshot)
        }
        return DriverProfilesStoreState(
            profiles = parsed,
            activeProfileId = root.optString("activeProfileId", DriverProfilesStoreState.DEFAULT_PROFILE_ID),
            autoSaveOnSwitch = root.optBoolean("autoSaveOnSwitch", true),
            lastSwitchedAtEpochMs = root.optLong("lastSwitchedAtEpochMs", 0L)
        ).sanitized()
    }

    fun encodeProfile(profile: DriverProfile): JSONObject {
        val safe = profile.sanitized()
        return JSONObject().apply {
            put("id", safe.id)
            put("name", safe.name)
            put("icon", safe.icon.key)
            put("accent", safe.accent.key)
            put("isDefault", safe.isDefault)
            put("createdAtEpochMs", safe.createdAtEpochMs)
            put("updatedAtEpochMs", safe.updatedAtEpochMs)
            put("lastUsedAtEpochMs", safe.lastUsedAtEpochMs)
            put("snapshot", encodeSnapshot(safe.snapshot))
        }
    }

    fun decodeProfile(obj: JSONObject): DriverProfile? {
        val id = obj.optString("id", "").trim()
        val name = obj.optString("name", "").trim()
        if (id.isEmpty() && name.isEmpty()) return null
        val snapshotObj = obj.optJSONObject("snapshot")
        return DriverProfile(
            id = id.ifBlank { "drv_${UUID.randomUUID().toString().take(8)}" },
            name = name.ifBlank { "Driver" },
            icon = DriverProfileIcon.fromKey(obj.optString("icon", "")),
            accent = DriverProfileAccent.fromKey(obj.optString("accent", "")),
            isDefault = obj.optBoolean("isDefault", false),
            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
            updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L),
            lastUsedAtEpochMs = obj.optLong("lastUsedAtEpochMs", 0L),
            snapshot = if (snapshotObj != null) decodeSnapshot(snapshotObj) else DriverProfileSnapshot()
        ).sanitized()
    }

    fun encodeSnapshot(snapshot: DriverProfileSnapshot): JSONObject {
        val safe = snapshot.sanitized()
        val page2Arr = JSONArray().apply { safe.homePage2OrderKeys.forEach { put(it) } }
        return JSONObject().apply {
            // Dashboard Layouts
            put("homePage1LayoutJson", safe.homePage1LayoutJson)
            put("homePage2OrderKeys", page2Arr)
            put("dashboardStudioJson", safe.dashboardStudioJson)
            put("widgetLayoutJson", safe.widgetLayoutJson)
            put("widgetThemeModeKey", safe.widgetThemeModeKey)
            put("smartStackConfigJson", safe.smartStackConfigJson)
            // Themes & Icons
            put("themeIdKey", safe.themeIdKey)
            put("customThemeBgArgb", safe.customThemeBgArgb)
            put("customThemeCardArgb", safe.customThemeCardArgb)
            put("customThemeAccentArgb", safe.customThemeAccentArgb)
            put("customThemeButtonArgb", safe.customThemeButtonArgb)
            put("customThemeTextArgb", safe.customThemeTextArgb)
            put("customThemeIconArgb", safe.customThemeIconArgb)
            put("customThemeNotifArgb", safe.customThemeNotifArgb)
            put("iconStyleKey", safe.iconStyleKey)
            put("iconSizePresetKey", safe.iconSizePresetKey)
            put("iconShapePresetKey", safe.iconShapePresetKey)
            put("autoCoordinateIcons", safe.autoCoordinateIcons)
            put("ambientThemeStudioJson", safe.ambientThemeStudioJson)
            // Wallpaper Preferences
            put("customWallpaperPath", safe.customWallpaperPath)
            put("wallpaperDimPercent", safe.wallpaperDimPercent)
            put("wallpaperStudioJson", safe.wallpaperStudioJson)
            // Audio Profiles
            put("eqMasterEnabled", safe.eqMasterEnabled)
            put("eqPresetKey", safe.eqPresetKey)
            put("eqActiveCustomId", safe.eqActiveCustomId)
            put("eqBandsCsv", safe.eqBandsCsv)
            put("eqBassToneDb", safe.eqBassToneDb.toDouble())
            put("eqMidToneDb", safe.eqMidToneDb.toDouble())
            put("eqTrebleToneDb", safe.eqTrebleToneDb.toDouble())
            put("eqBalance", safe.eqBalance.toDouble())
            put("eqFader", safe.eqFader.toDouble())
            put("eqLoudnessEnabled", safe.eqLoudnessEnabled)
            put("eqLoudnessPercent", safe.eqLoudnessPercent)
            put("eqConcertEnabled", safe.eqConcertEnabled)
            put("eqConcertSpaceKey", safe.eqConcertSpaceKey)
            put("eqSoundstageWidth", safe.eqSoundstageWidth)
            put("eqMusicClarity", safe.eqMusicClarity)
            put("eqVocalClarity", safe.eqVocalClarity)
            put("eqControlledBass", safe.eqControlledBass)
            put("eqBassBoostEnabled", safe.eqBassBoostEnabled)
            put("eqBassModeKey", safe.eqBassModeKey)
            put("eqBassIntensity", safe.eqBassIntensity)
            put("eqLowFreqControl", safe.eqLowFreqControl)
            put("eqCustomProfilesRaw", safe.eqCustomProfilesRaw)
            put("uiSoundsEnabled", safe.uiSoundsEnabled)
            put("uiSoundVolumePercent", safe.uiSoundVolumePercent)
            put("voiceResponseEnabled", safe.voiceResponseEnabled)
            put("voiceResponseVolumePercent", safe.voiceResponseVolumePercent)
            put("ttsMaleVoicePreferred", safe.ttsMaleVoicePreferred)
            // Clock Preferences
            put("screensaverClockStyleKey", safe.screensaverClockStyleKey)
            put("screensaverThemeModeKey", safe.screensaverThemeModeKey)
            put("screensaverTapToExit", safe.screensaverTapToExit)
            put("screensaverShowSeconds", safe.screensaverShowSeconds)
            put("analogClockStyleJson", safe.analogClockStyleJson)
            put("clockGalleryConfigJson", safe.clockGalleryConfigJson)
            put("screensaverStudioJson", safe.screensaverStudioJson)
            // App Dock
            put("smartAppDockJson", safe.smartAppDockJson)
        }
    }

    fun decodeSnapshot(obj: JSONObject): DriverProfileSnapshot {
        val defaults = DriverProfileSnapshot()
        val page2Keys = buildList {
            val arr = obj.optJSONArray("homePage2OrderKeys")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.ifEmpty { defaults.homePage2OrderKeys }
        return DriverProfileSnapshot(
            homePage1LayoutJson = obj.optString("homePage1LayoutJson", defaults.homePage1LayoutJson),
            homePage2OrderKeys = page2Keys,
            dashboardStudioJson = obj.optString("dashboardStudioJson", defaults.dashboardStudioJson),
            widgetLayoutJson = obj.optString("widgetLayoutJson", defaults.widgetLayoutJson),
            widgetThemeModeKey = obj.optString("widgetThemeModeKey", defaults.widgetThemeModeKey),
            smartStackConfigJson = obj.optString("smartStackConfigJson", defaults.smartStackConfigJson),
            themeIdKey = obj.optString("themeIdKey", defaults.themeIdKey),
            customThemeBgArgb = obj.optLong("customThemeBgArgb", defaults.customThemeBgArgb),
            customThemeCardArgb = obj.optLong("customThemeCardArgb", defaults.customThemeCardArgb),
            customThemeAccentArgb = obj.optLong("customThemeAccentArgb", defaults.customThemeAccentArgb),
            customThemeButtonArgb = obj.optLong("customThemeButtonArgb", defaults.customThemeButtonArgb),
            customThemeTextArgb = obj.optLong("customThemeTextArgb", defaults.customThemeTextArgb),
            customThemeIconArgb = obj.optLong("customThemeIconArgb", defaults.customThemeIconArgb),
            customThemeNotifArgb = obj.optLong("customThemeNotifArgb", defaults.customThemeNotifArgb),
            iconStyleKey = obj.optString("iconStyleKey", defaults.iconStyleKey),
            iconSizePresetKey = obj.optString("iconSizePresetKey", defaults.iconSizePresetKey),
            iconShapePresetKey = obj.optString("iconShapePresetKey", defaults.iconShapePresetKey),
            autoCoordinateIcons = obj.optBoolean("autoCoordinateIcons", defaults.autoCoordinateIcons),
            ambientThemeStudioJson = obj.optString("ambientThemeStudioJson", defaults.ambientThemeStudioJson),
            customWallpaperPath = obj.optString("customWallpaperPath", defaults.customWallpaperPath),
            wallpaperDimPercent = obj.optInt("wallpaperDimPercent", defaults.wallpaperDimPercent),
            wallpaperStudioJson = obj.optString("wallpaperStudioJson", defaults.wallpaperStudioJson),
            eqMasterEnabled = obj.optBoolean("eqMasterEnabled", defaults.eqMasterEnabled),
            eqPresetKey = obj.optString("eqPresetKey", defaults.eqPresetKey),
            eqActiveCustomId = obj.optString("eqActiveCustomId", defaults.eqActiveCustomId),
            eqBandsCsv = obj.optString("eqBandsCsv", defaults.eqBandsCsv),
            eqBassToneDb = obj.optDouble("eqBassToneDb", defaults.eqBassToneDb.toDouble()).toFloat(),
            eqMidToneDb = obj.optDouble("eqMidToneDb", defaults.eqMidToneDb.toDouble()).toFloat(),
            eqTrebleToneDb = obj.optDouble("eqTrebleToneDb", defaults.eqTrebleToneDb.toDouble()).toFloat(),
            eqBalance = obj.optDouble("eqBalance", defaults.eqBalance.toDouble()).toFloat(),
            eqFader = obj.optDouble("eqFader", defaults.eqFader.toDouble()).toFloat(),
            eqLoudnessEnabled = obj.optBoolean("eqLoudnessEnabled", defaults.eqLoudnessEnabled),
            eqLoudnessPercent = obj.optInt("eqLoudnessPercent", defaults.eqLoudnessPercent),
            eqConcertEnabled = obj.optBoolean("eqConcertEnabled", defaults.eqConcertEnabled),
            eqConcertSpaceKey = obj.optString("eqConcertSpaceKey", defaults.eqConcertSpaceKey),
            eqSoundstageWidth = obj.optInt("eqSoundstageWidth", defaults.eqSoundstageWidth),
            eqMusicClarity = obj.optInt("eqMusicClarity", defaults.eqMusicClarity),
            eqVocalClarity = obj.optInt("eqVocalClarity", defaults.eqVocalClarity),
            eqControlledBass = obj.optInt("eqControlledBass", defaults.eqControlledBass),
            eqBassBoostEnabled = obj.optBoolean("eqBassBoostEnabled", defaults.eqBassBoostEnabled),
            eqBassModeKey = obj.optString("eqBassModeKey", defaults.eqBassModeKey),
            eqBassIntensity = obj.optInt("eqBassIntensity", defaults.eqBassIntensity),
            eqLowFreqControl = obj.optInt("eqLowFreqControl", defaults.eqLowFreqControl),
            eqCustomProfilesRaw = obj.optString("eqCustomProfilesRaw", defaults.eqCustomProfilesRaw),
            uiSoundsEnabled = obj.optBoolean("uiSoundsEnabled", defaults.uiSoundsEnabled),
            uiSoundVolumePercent = obj.optInt("uiSoundVolumePercent", defaults.uiSoundVolumePercent),
            voiceResponseEnabled = obj.optBoolean("voiceResponseEnabled", defaults.voiceResponseEnabled),
            voiceResponseVolumePercent = obj.optInt("voiceResponseVolumePercent", defaults.voiceResponseVolumePercent),
            ttsMaleVoicePreferred = obj.optBoolean("ttsMaleVoicePreferred", defaults.ttsMaleVoicePreferred),
            screensaverClockStyleKey = obj.optString("screensaverClockStyleKey", defaults.screensaverClockStyleKey),
            screensaverThemeModeKey = obj.optString("screensaverThemeModeKey", defaults.screensaverThemeModeKey),
            screensaverTapToExit = obj.optBoolean("screensaverTapToExit", defaults.screensaverTapToExit),
            screensaverShowSeconds = obj.optBoolean("screensaverShowSeconds", defaults.screensaverShowSeconds),
            analogClockStyleJson = obj.optString("analogClockStyleJson", defaults.analogClockStyleJson),
            clockGalleryConfigJson = obj.optString("clockGalleryConfigJson", defaults.clockGalleryConfigJson),
            screensaverStudioJson = obj.optString("screensaverStudioJson", defaults.screensaverStudioJson),
            smartAppDockJson = obj.optString("smartAppDockJson", defaults.smartAppDockJson)
        ).sanitized()
    }
}
