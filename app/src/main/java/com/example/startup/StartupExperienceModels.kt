package com.example.startup

import com.example.data.WelcomeVideoSource
import org.json.JSONArray
import org.json.JSONObject

enum class StartupAnimationStyle(
    val key: String,
    val displayName: String,
    val description: String,
    val durationMs: Int
) {
    CINEMATIC_FADE(
        key = "cinematic_fade",
        displayName = "Cinematic Fade",
        description = "Smooth OEM-style fade-in reveal",
        durationMs = 1550
    ),
    RISE_REVEAL(
        key = "rise_reveal",
        displayName = "Rise Reveal",
        description = "Gentle upward slide with soft fade",
        durationMs = 1200
    ),
    ZOOM_HORIZON(
        key = "zoom_horizon",
        displayName = "Zoom Horizon",
        description = "Subtle forward zoom settling into place",
        durationMs = 1400
    ),
    PULSE_GLOW(
        key = "pulse_glow",
        displayName = "Pulse Glow",
        description = "Crisp reveal with soft accent glow pulse",
        durationMs = 1350
    );

    companion object {
        fun fromKey(key: String?): StartupAnimationStyle =
            entries.firstOrNull { it.key == key } ?: CINEMATIC_FADE
    }
}

enum class StartupAnimationSpeed(
    val key: String,
    val displayName: String,
    val multiplier: Float
) {
    QUICK("quick", "Quick", 0.6f),
    NORMAL("normal", "Normal", 1.0f),
    RELAXED("relaxed", "Relaxed", 1.35f);

    companion object {
        fun fromKey(key: String?): StartupAnimationSpeed =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

/**
 * Controls whether startup animations play in full, run in a fast minimal mode,
 * display instantly without motion delay, or skip straight to the dashboard.
 */
enum class StartupAnimationPlaybackMode(
    val key: String,
    val displayName: String,
    val description: String
) {
    FULL("full", "Enabled", "Full welcome reveal and transitions"),
    REDUCED("reduced", "Minimal", "Short fade for faster startup"),
    DISABLED("disabled", "Disabled", "Instant welcome card without animation"),
    SKIP("skip", "Skip Startup", "Jump directly to the main dashboard");

    companion object {
        fun fromKey(key: String?): StartupAnimationPlaybackMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: FULL
    }
}

/**
 * Smooth exit transition applied when leaving startup stages for the main dashboard.
 */
enum class StartupDashboardTransitionStyle(
    val key: String,
    val displayName: String,
    val description: String,
    val durationMs: Int
) {
    SMOOTH_FADE("smooth_fade", "Smooth Fade", "Gentle OEM cross-fade to dashboard", 300),
    SCALE_SETTLE("scale_settle", "Scale Settle", "Subtle zoom-out revealing cockpit", 340),
    SLIDE_UP("slide_up", "Soft Lift", "Clean upward glide into home", 320),
    INSTANT("instant", "Instant", "No transition delay for fastest boot", 0);

    companion object {
        fun fromKey(key: String?): StartupDashboardTransitionStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SMOOTH_FADE
    }
}

/**
 * Per-theme startup experience allowing distinct Hyundai/Kia-inspired welcome
 * styling, greeting copy, voice greeting, and video playback for Day vs Night themes.
 */
data class StartupThemeExperienceProfile(
    val animationStyle: StartupAnimationStyle = StartupAnimationStyle.CINEMATIC_FADE,
    val backgroundStyle: StartupBackgroundStyle = StartupBackgroundStyle.CRETA_MIDNIGHT,
    val welcomeMessage: String = "",
    val subtitleMessage: String = "",
    val welcomeSpeechTemplate: String = "",
    val showVehicleHero: Boolean = true,
    val playWelcomeVideo: Boolean = true
) {
    fun sanitized(): StartupThemeExperienceProfile = copy(
        welcomeMessage = welcomeMessage.trim().take(StartupExperienceConfig.MAX_MESSAGE_LENGTH),
        subtitleMessage = subtitleMessage.trim().take(StartupExperienceConfig.MAX_SUBTITLE_LENGTH),
        welcomeSpeechTemplate = welcomeSpeechTemplate.trim().take(StartupExperienceConfig.MAX_SPEECH_LENGTH)
    )

    companion object {
        fun defaultDay(): StartupThemeExperienceProfile = StartupThemeExperienceProfile(
            animationStyle = StartupAnimationStyle.RISE_REVEAL,
            backgroundStyle = StartupBackgroundStyle.DAYLIGHT_TITANIUM,
            welcomeMessage = "Good Day, {name}",
            subtitleMessage = "Hyundai Creta • Day Cockpit",
            welcomeSpeechTemplate = "Good day, {name}. Welcome to your Hyundai Creta.",
            showVehicleHero = true,
            playWelcomeVideo = true
        )

        fun defaultNight(): StartupThemeExperienceProfile = StartupThemeExperienceProfile(
            animationStyle = StartupAnimationStyle.CINEMATIC_FADE,
            backgroundStyle = StartupBackgroundStyle.CRETA_MIDNIGHT,
            welcomeMessage = "Good Evening, {name}",
            subtitleMessage = "Hyundai Creta • Night Cockpit",
            welcomeSpeechTemplate = "Good evening, {name}. Starting your Hyundai Creta.",
            showVehicleHero = true,
            playWelcomeVideo = true
        )
    }
}

/**
 * Household driver profile allowing personalized startup greeting, subtitle,
 * and optional spoken welcome announcement per driver.
 */
data class StartupDriverProfile(
    val id: String,
    val displayName: String,
    val roleLabel: String = "",
    val welcomeMessage: String = "",
    val subtitleMessage: String = "",
    val welcomeSpeechTemplate: String = "",
    val createdAtEpochMs: Long = 0L
) {
    val initials: String
        get() {
            val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "D"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }

    fun sanitized(): StartupDriverProfile = copy(
        id = id.trim().ifBlank { "drv_${System.currentTimeMillis()}" },
        displayName = displayName.trim().take(StartupExperienceConfig.MAX_PROFILE_NAME_LENGTH),
        roleLabel = roleLabel.trim().take(24),
        welcomeMessage = welcomeMessage.trim().take(StartupExperienceConfig.MAX_MESSAGE_LENGTH),
        subtitleMessage = subtitleMessage.trim().take(StartupExperienceConfig.MAX_SUBTITLE_LENGTH),
        welcomeSpeechTemplate = welcomeSpeechTemplate.trim().take(StartupExperienceConfig.MAX_SPEECH_LENGTH)
    )
}

enum class StartupBackgroundStyle(
    val key: String,
    val displayName: String,
    val description: String
) {
    CRETA_MIDNIGHT(
        key = "creta_midnight",
        displayName = "Creta Midnight",
        description = "Classic deep midnight canvas (#00001A)"
    ),
    OBSIDIAN_STUDIO(
        key = "obsidian_studio",
        displayName = "Obsidian Studio",
        description = "Minimalist dark slate gradient"
    ),
    OCEAN_AURORA(
        key = "ocean_aurora",
        displayName = "Ocean Aurora",
        description = "Deep navy with cool blue horizon"
    ),
    AMBER_HORIZON(
        key = "amber_horizon",
        displayName = "Amber Horizon",
        description = "Warm dusk cockpit backdrop"
    ),
    DAYLIGHT_TITANIUM(
        key = "daylight_titanium",
        displayName = "Daylight Titanium",
        description = "Crisp Hyundai/Kia bright silver cockpit"
    ),
    CUSTOM_PHOTO(
        key = "custom_photo",
        displayName = "Custom Photo",
        description = "Selected photo from device picker"
    );

    val isLightBackdrop: Boolean
        get() = this == DAYLIGHT_TITANIUM

    companion object {
        fun fromKey(key: String?): StartupBackgroundStyle =
            entries.firstOrNull { it.key == key } ?: CRETA_MIDNIGHT
    }
}

data class StartupPreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val welcomeMessage: String = "",
    val subtitleMessage: String = "",
    val welcomeSpeechTemplate: String = "",
    val animationStyle: StartupAnimationStyle = StartupAnimationStyle.CINEMATIC_FADE,
    val backgroundStyle: StartupBackgroundStyle = StartupBackgroundStyle.CRETA_MIDNIGHT,
    val videoSource: WelcomeVideoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
    val showVehicleHero: Boolean = true,
    val welcomeVoiceEnabled: Boolean = true,
    val safetyReminderEnabled: Boolean = true,
    val safetyReminderVoiceEnabled: Boolean = true,
    val safetyReminderCustomNote: String = ""
) {
    fun sanitized(): StartupPreset = copy(
        id = id.trim().ifBlank { "custom_${System.currentTimeMillis()}" },
        name = name.trim().take(StartupExperienceConfig.MAX_PRESET_NAME_LENGTH)
            .ifBlank { "Custom Preset" },
        welcomeMessage = welcomeMessage.trim().take(StartupExperienceConfig.MAX_MESSAGE_LENGTH),
        subtitleMessage = subtitleMessage.trim().take(StartupExperienceConfig.MAX_SUBTITLE_LENGTH),
        welcomeSpeechTemplate = welcomeSpeechTemplate.trim()
            .take(StartupExperienceConfig.MAX_SPEECH_LENGTH),
        safetyReminderCustomNote = safetyReminderCustomNote.trim()
            .take(StartupExperienceConfig.MAX_SAFETY_NOTE_LENGTH)
    )
}

data class StartupExperienceConfig(
    val activePresetId: String = BUILTIN_CLASSIC_ID,
    val welcomeMessage: String = "",
    val subtitleMessage: String = "",
    val welcomeSpeechTemplate: String = "",
    val animationStyle: StartupAnimationStyle = StartupAnimationStyle.CINEMATIC_FADE,
    val backgroundStyle: StartupBackgroundStyle = StartupBackgroundStyle.CRETA_MIDNIGHT,
    val customBackgroundPath: String = "",
    val showVehicleHero: Boolean = true,
    val safetyReminderCustomNote: String = "",
    val customPresets: List<StartupPreset> = emptyList(),
    val driverProfiles: List<StartupDriverProfile> = emptyList(),
    val activeDriverProfileId: String = "",
    val skipStartupEnabled: Boolean = false,
    val animationSpeed: StartupAnimationSpeed = StartupAnimationSpeed.NORMAL,
    val animationPlaybackMode: StartupAnimationPlaybackMode = StartupAnimationPlaybackMode.FULL,
    val dashboardTransitionStyle: StartupDashboardTransitionStyle = StartupDashboardTransitionStyle.SMOOTH_FADE,
    val dayNightExperienceEnabled: Boolean = false,
    val dayProfile: StartupThemeExperienceProfile = StartupThemeExperienceProfile.defaultDay(),
    val nightProfile: StartupThemeExperienceProfile = StartupThemeExperienceProfile.defaultNight()
) {
    /** Effective playback mode, honoring legacy [skipStartupEnabled] automatically. */
    val effectivePlaybackMode: StartupAnimationPlaybackMode
        get() = if (skipStartupEnabled) StartupAnimationPlaybackMode.SKIP else animationPlaybackMode

    fun sanitized(): StartupExperienceConfig {
        val cleanCustom = customPresets
            .filter { !it.isBuiltIn && it.id.isNotBlank() && it.name.isNotBlank() }
            .distinctBy { it.id }
            .take(MAX_CUSTOM_PRESETS)
            .map { it.sanitized() }
        val cleanProfiles = driverProfiles
            .filter { it.id.isNotBlank() && it.displayName.isNotBlank() }
            .distinctBy { it.id }
            .take(MAX_DRIVER_PROFILES)
            .map { it.sanitized() }
        val validActiveProfileId = if (cleanProfiles.any { it.id == activeDriverProfileId.trim() }) {
            activeDriverProfileId.trim()
        } else {
            ""
        }
        val resolvedBg = if (
            backgroundStyle == StartupBackgroundStyle.CUSTOM_PHOTO && customBackgroundPath.isBlank()
        ) {
            StartupBackgroundStyle.CRETA_MIDNIGHT
        } else {
            backgroundStyle
        }
        val syncedSkip = skipStartupEnabled || animationPlaybackMode == StartupAnimationPlaybackMode.SKIP
        val syncedMode = if (syncedSkip) StartupAnimationPlaybackMode.SKIP else animationPlaybackMode
        return copy(
            activePresetId = activePresetId.trim(),
            welcomeMessage = welcomeMessage.trim().take(MAX_MESSAGE_LENGTH),
            subtitleMessage = subtitleMessage.trim().take(MAX_SUBTITLE_LENGTH),
            welcomeSpeechTemplate = welcomeSpeechTemplate.trim().take(MAX_SPEECH_LENGTH),
            backgroundStyle = resolvedBg,
            customBackgroundPath = customBackgroundPath.trim(),
            safetyReminderCustomNote = safetyReminderCustomNote.trim().take(MAX_SAFETY_NOTE_LENGTH),
            customPresets = cleanCustom,
            driverProfiles = cleanProfiles,
            activeDriverProfileId = validActiveProfileId,
            skipStartupEnabled = syncedSkip,
            animationPlaybackMode = syncedMode,
            dayProfile = dayProfile.sanitized(),
            nightProfile = nightProfile.sanitized()
        )
    }

    /**
     * Applies the matching Day or Night theme profile when [dayNightExperienceEnabled] is true.
     */
    fun resolvedForTheme(isDayTheme: Boolean): StartupExperienceConfig {
        if (!dayNightExperienceEnabled) return this
        val themeProfile = if (isDayTheme) dayProfile else nightProfile
        val resolvedBg = if (
            themeProfile.backgroundStyle == StartupBackgroundStyle.CUSTOM_PHOTO &&
            customBackgroundPath.isBlank()
        ) {
            if (isDayTheme) StartupBackgroundStyle.DAYLIGHT_TITANIUM else StartupBackgroundStyle.CRETA_MIDNIGHT
        } else {
            themeProfile.backgroundStyle
        }
        return copy(
            animationStyle = themeProfile.animationStyle,
            backgroundStyle = resolvedBg,
            welcomeMessage = themeProfile.welcomeMessage.ifBlank { welcomeMessage },
            subtitleMessage = themeProfile.subtitleMessage.ifBlank { subtitleMessage },
            welcomeSpeechTemplate = themeProfile.welcomeSpeechTemplate.ifBlank { welcomeSpeechTemplate },
            showVehicleHero = themeProfile.showVehicleHero
        )
    }

    fun shouldPlayWelcomeVideoForTheme(isDayTheme: Boolean, globalVideoEnabled: Boolean): Boolean {
        if (!globalVideoEnabled) return false
        if (effectivePlaybackMode == StartupAnimationPlaybackMode.SKIP ||
            effectivePlaybackMode == StartupAnimationPlaybackMode.DISABLED
        ) {
            return false
        }
        if (!dayNightExperienceEnabled) return true
        return if (isDayTheme) dayProfile.playWelcomeVideo else nightProfile.playWelcomeVideo
    }

    fun activeProfile(): StartupDriverProfile? =
        driverProfiles.firstOrNull { it.id == activeDriverProfileId }

    fun resolvedDisplayName(fallbackDriverName: String): String =
        activeProfile()?.displayName?.takeIf { it.isNotBlank() } ?: fallbackDriverName.trim()

    fun effectiveAnimationDurationMs(): Int = when (effectivePlaybackMode) {
        StartupAnimationPlaybackMode.DISABLED -> 0
        StartupAnimationPlaybackMode.REDUCED ->
            (animationStyle.durationMs * 0.35f).toInt().coerceIn(240, 480)
        StartupAnimationPlaybackMode.FULL,
        StartupAnimationPlaybackMode.SKIP ->
            (animationStyle.durationMs * animationSpeed.multiplier).toInt().coerceIn(450, 2600)
    }

    /**
     * Resolves the headline text displayed in Stage 1.
     * Prefers the active driver profile's custom greeting template and display name when set.
     * Supports `{name}` token replacement; when blank returns the classic default greeting.
     */
    fun resolvedHeadline(driverName: String): String {
        val active = activeProfile()
        val cleanDriver = (active?.displayName?.takeIf { it.isNotBlank() } ?: driverName).trim()
        val template = (active?.welcomeMessage?.takeIf { it.isNotBlank() } ?: welcomeMessage).trim()
        if (template.isEmpty()) {
            return if (cleanDriver.isNotEmpty()) "Welcome, $cleanDriver" else "Welcome"
        }
        return if (template.contains("{name}", ignoreCase = true)) {
            if (cleanDriver.isNotEmpty()) {
                template.replace(NAME_TOKEN_REGEX, cleanDriver)
            } else {
                template.replace(NAME_TOKEN_WITH_COMMA_REGEX, "")
                    .replace(NAME_TOKEN_REGEX, "")
                    .replace(MULTI_SPACE_REGEX, " ")
                    .trim()
                    .ifBlank { "Welcome" }
            }
        } else {
            template
        }
    }

    /**
     * Resolves the subtitle displayed below the headline in Stage 1, preferring the active
     * driver profile's custom subtitle if configured.
     */
    fun resolvedSubtitle(): String {
        val profileSubtitle = activeProfile()?.subtitleMessage?.trim().orEmpty()
        if (profileSubtitle.isNotBlank()) return profileSubtitle
        return subtitleMessage.trim().ifBlank { DEFAULT_SUBTITLE }
    }

    /**
     * Resolves the TTS speech string spoken during Stage 1 when voice announcement is enabled.
     * Prefers the active driver profile's name and custom speech template when configured.
     */
    fun resolvedSpeech(driverName: String): String {
        val active = activeProfile()
        val effectiveName = active?.displayName?.takeIf { it.isNotBlank() } ?: driverName
        val effectiveTemplate = active?.welcomeSpeechTemplate?.takeIf { it.isNotBlank() } ?: welcomeSpeechTemplate
        return StartupVoiceAnnouncer.buildDriverWelcomeSpeech(effectiveName, effectiveTemplate)
    }

    /**
     * Resolves the full list of presets (built-in first, then saved custom presets).
     */
    fun allPresets(): List<StartupPreset> = builtInPresets + customPresets

    companion object {
        const val MAX_MESSAGE_LENGTH = 60
        const val MAX_SUBTITLE_LENGTH = 80
        const val MAX_SPEECH_LENGTH = 160
        const val MAX_SAFETY_NOTE_LENGTH = 120
        const val MAX_PRESET_NAME_LENGTH = 36
        const val MAX_CUSTOM_PRESETS = 12
        const val MAX_PROFILE_NAME_LENGTH = 40
        const val MAX_DRIVER_PROFILES = 8
        const val DEFAULT_SUBTITLE = "To The Hyundai Creta"

        const val BUILTIN_CLASSIC_ID = "builtin_creta_classic"
        const val BUILTIN_QUICK_SILENT_ID = "builtin_quick_silent"
        const val BUILTIN_NIGHT_EXECUTIVE_ID = "builtin_night_executive"
        const val BUILTIN_FAMILY_SAFETY_ID = "builtin_family_safety"

        private val NAME_TOKEN_REGEX = Regex("\\{name\\}", RegexOption.IGNORE_CASE)
        private val NAME_TOKEN_WITH_COMMA_REGEX = Regex(",?\\s*\\{name\\}", RegexOption.IGNORE_CASE)
        private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

        val builtInPresets: List<StartupPreset> = listOf(
            StartupPreset(
                id = BUILTIN_CLASSIC_ID,
                name = "Creta Classic",
                isBuiltIn = true,
                welcomeMessage = "",
                subtitleMessage = "",
                welcomeSpeechTemplate = "",
                animationStyle = StartupAnimationStyle.CINEMATIC_FADE,
                backgroundStyle = StartupBackgroundStyle.CRETA_MIDNIGHT,
                videoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
                showVehicleHero = true,
                welcomeVoiceEnabled = true,
                safetyReminderEnabled = true,
                safetyReminderVoiceEnabled = true,
                safetyReminderCustomNote = ""
            ),
            StartupPreset(
                id = BUILTIN_QUICK_SILENT_ID,
                name = "Quick Silent",
                isBuiltIn = true,
                welcomeMessage = "Ready to Drive, {name}",
                subtitleMessage = "AutoDeck Ready",
                welcomeSpeechTemplate = "",
                animationStyle = StartupAnimationStyle.RISE_REVEAL,
                backgroundStyle = StartupBackgroundStyle.OBSIDIAN_STUDIO,
                videoSource = WelcomeVideoSource.NONE,
                showVehicleHero = false,
                welcomeVoiceEnabled = false,
                safetyReminderEnabled = false,
                safetyReminderVoiceEnabled = false,
                safetyReminderCustomNote = ""
            ),
            StartupPreset(
                id = BUILTIN_NIGHT_EXECUTIVE_ID,
                name = "Night Aurora",
                isBuiltIn = true,
                welcomeMessage = "Good to see you, {name}",
                subtitleMessage = "Hyundai Creta Cockpit",
                welcomeSpeechTemplate = "Good to see you, {name}. Starting your Hyundai Creta.",
                animationStyle = StartupAnimationStyle.PULSE_GLOW,
                backgroundStyle = StartupBackgroundStyle.OCEAN_AURORA,
                videoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
                showVehicleHero = true,
                welcomeVoiceEnabled = true,
                safetyReminderEnabled = true,
                safetyReminderVoiceEnabled = false,
                safetyReminderCustomNote = "Keep cabin brightness comfortable for night driving."
            ),
            StartupPreset(
                id = BUILTIN_FAMILY_SAFETY_ID,
                name = "Safety First",
                isBuiltIn = true,
                welcomeMessage = "Welcome aboard, {name}",
                subtitleMessage = "Buckle up for a safe trip",
                welcomeSpeechTemplate = "Welcome aboard, {name}. Please buckle up before driving.",
                animationStyle = StartupAnimationStyle.ZOOM_HORIZON,
                backgroundStyle = StartupBackgroundStyle.AMBER_HORIZON,
                videoSource = WelcomeVideoSource.BUNDLED_DEFAULT,
                showVehicleHero = true,
                welcomeVoiceEnabled = true,
                safetyReminderEnabled = true,
                safetyReminderVoiceEnabled = true,
                safetyReminderCustomNote = "Check seatbelts for all front and rear passengers."
            )
        )
    }
}

data class StartupExperienceApplyResult(
    val config: StartupExperienceConfig,
    val welcomeVoiceEnabled: Boolean,
    val safetyReminderEnabled: Boolean,
    val safetyReminderVoiceEnabled: Boolean,
    val videoSource: WelcomeVideoSource,
    val welcomeVideoEnabled: Boolean
)

object StartupExperiencePresetOps {
    fun applyPreset(
        current: StartupExperienceConfig,
        preset: StartupPreset
    ): StartupExperienceApplyResult {
        val nextConfig = current.copy(
            activePresetId = preset.id,
            welcomeMessage = preset.welcomeMessage,
            subtitleMessage = preset.subtitleMessage,
            welcomeSpeechTemplate = preset.welcomeSpeechTemplate,
            animationStyle = preset.animationStyle,
            backgroundStyle = if (
                preset.backgroundStyle == StartupBackgroundStyle.CUSTOM_PHOTO &&
                current.customBackgroundPath.isBlank()
            ) {
                StartupBackgroundStyle.CRETA_MIDNIGHT
            } else {
                preset.backgroundStyle
            },
            showVehicleHero = preset.showVehicleHero,
            safetyReminderCustomNote = preset.safetyReminderCustomNote
        ).sanitized()
        return StartupExperienceApplyResult(
            config = nextConfig,
            welcomeVoiceEnabled = preset.welcomeVoiceEnabled,
            safetyReminderEnabled = preset.safetyReminderEnabled,
            safetyReminderVoiceEnabled = preset.safetyReminderVoiceEnabled,
            videoSource = preset.videoSource,
            welcomeVideoEnabled = preset.videoSource != WelcomeVideoSource.NONE
        )
    }

    fun saveAsCustomPreset(
        current: StartupExperienceConfig,
        name: String,
        videoSource: WelcomeVideoSource,
        welcomeVoiceEnabled: Boolean,
        safetyReminderEnabled: Boolean,
        safetyReminderVoiceEnabled: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): StartupExperienceConfig {
        val cleanName = name.trim().take(StartupExperienceConfig.MAX_PRESET_NAME_LENGTH)
        if (cleanName.isBlank()) return current
        val existingByName = current.customPresets.firstOrNull {
            it.name.equals(cleanName, ignoreCase = true)
        }
        val presetId = existingByName?.id ?: "custom_$nowMs"
        val preset = StartupPreset(
            id = presetId,
            name = cleanName,
            isBuiltIn = false,
            welcomeMessage = current.welcomeMessage,
            subtitleMessage = current.subtitleMessage,
            welcomeSpeechTemplate = current.welcomeSpeechTemplate,
            animationStyle = current.animationStyle,
            backgroundStyle = current.backgroundStyle,
            videoSource = videoSource,
            showVehicleHero = current.showVehicleHero,
            welcomeVoiceEnabled = welcomeVoiceEnabled,
            safetyReminderEnabled = safetyReminderEnabled,
            safetyReminderVoiceEnabled = safetyReminderVoiceEnabled,
            safetyReminderCustomNote = current.safetyReminderCustomNote
        ).sanitized()
        val updatedList = current.customPresets
            .filterNot { it.id == presetId }
            .toMutableList()
            .apply { add(0, preset) }
            .take(StartupExperienceConfig.MAX_CUSTOM_PRESETS)
        return current.copy(
            activePresetId = preset.id,
            customPresets = updatedList
        ).sanitized()
    }

    fun deleteCustomPreset(
        current: StartupExperienceConfig,
        presetId: String
    ): StartupExperienceConfig {
        if (StartupExperienceConfig.builtInPresets.any { it.id == presetId }) {
            return current
        }
        val remaining = current.customPresets.filterNot { it.id == presetId }
        val nextActive = if (current.activePresetId == presetId) "" else current.activePresetId
        return current.copy(
            activePresetId = nextActive,
            customPresets = remaining
        ).sanitized()
    }

    fun resetToDefault(keepCustomPresets: List<StartupPreset>): StartupExperienceConfig =
        StartupExperienceConfig(customPresets = keepCustomPresets).sanitized()
}

object StartupDriverProfileOps {
    fun upsertProfile(
        current: StartupExperienceConfig,
        profile: StartupDriverProfile
    ): StartupExperienceConfig {
        val clean = profile.sanitized()
        if (clean.displayName.isBlank()) return current
        val replaced = current.driverProfiles
            .filterNot { it.id == clean.id } + clean
        val nextActive = if (current.activeDriverProfileId.isBlank() || current.activeDriverProfileId == clean.id) {
            clean.id
        } else {
            current.activeDriverProfileId
        }
        return current.copy(
            driverProfiles = replaced.sortedBy { it.createdAtEpochMs }.take(StartupExperienceConfig.MAX_DRIVER_PROFILES),
            activeDriverProfileId = nextActive
        ).sanitized()
    }

    fun selectProfile(
        current: StartupExperienceConfig,
        profileId: String
    ): StartupExperienceConfig {
        val trimmed = profileId.trim()
        val exists = current.driverProfiles.any { it.id == trimmed }
        return current.copy(activeDriverProfileId = if (exists) trimmed else "").sanitized()
    }

    fun deleteProfile(
        current: StartupExperienceConfig,
        profileId: String
    ): StartupExperienceConfig {
        val remaining = current.driverProfiles.filterNot { it.id == profileId }
        val nextActive = if (current.activeDriverProfileId == profileId) {
            remaining.firstOrNull()?.id.orEmpty()
        } else {
            current.activeDriverProfileId
        }
        return current.copy(
            driverProfiles = remaining,
            activeDriverProfileId = nextActive
        ).sanitized()
    }
}

object StartupExperienceCodec {
    private const val KEY_ACTIVE_PRESET_ID = "activePresetId"
    private const val KEY_WELCOME_MESSAGE = "welcomeMessage"
    private const val KEY_SUBTITLE_MESSAGE = "subtitleMessage"
    private const val KEY_SPEECH_TEMPLATE = "welcomeSpeechTemplate"
    private const val KEY_ANIMATION = "animationStyle"
    private const val KEY_BACKGROUND = "backgroundStyle"
    private const val KEY_CUSTOM_BG_PATH = "customBackgroundPath"
    private const val KEY_SHOW_HERO = "showVehicleHero"
    private const val KEY_SAFETY_NOTE = "safetyReminderCustomNote"
    private const val KEY_CUSTOM_PRESETS = "customPresets"
    private const val KEY_DRIVER_PROFILES = "driverProfiles"
    private const val KEY_ACTIVE_DRIVER_PROFILE_ID = "activeDriverProfileId"
    private const val KEY_SKIP_STARTUP = "skipStartupEnabled"
    private const val KEY_ANIMATION_SPEED = "animationSpeed"
    private const val KEY_PLAYBACK_MODE = "animationPlaybackMode"
    private const val KEY_DASHBOARD_TRANSITION = "dashboardTransitionStyle"
    private const val KEY_DAY_NIGHT_ENABLED = "dayNightExperienceEnabled"
    private const val KEY_DAY_PROFILE = "dayProfile"
    private const val KEY_NIGHT_PROFILE = "nightProfile"

    fun encode(config: StartupExperienceConfig): String {
        val clean = config.sanitized()
        val root = JSONObject().apply {
            put(KEY_ACTIVE_PRESET_ID, clean.activePresetId)
            put(KEY_WELCOME_MESSAGE, clean.welcomeMessage)
            put(KEY_SUBTITLE_MESSAGE, clean.subtitleMessage)
            put(KEY_SPEECH_TEMPLATE, clean.welcomeSpeechTemplate)
            put(KEY_ANIMATION, clean.animationStyle.key)
            put(KEY_BACKGROUND, clean.backgroundStyle.key)
            put(KEY_CUSTOM_BG_PATH, clean.customBackgroundPath)
            put(KEY_SHOW_HERO, clean.showVehicleHero)
            put(KEY_SAFETY_NOTE, clean.safetyReminderCustomNote)
            val presetsArr = JSONArray()
            clean.customPresets.forEach { preset ->
                presetsArr.put(encodePreset(preset))
            }
            put(KEY_CUSTOM_PRESETS, presetsArr)
            val profilesArr = JSONArray()
            clean.driverProfiles.forEach { profile ->
                profilesArr.put(encodeDriverProfile(profile))
            }
            put(KEY_DRIVER_PROFILES, profilesArr)
            put(KEY_ACTIVE_DRIVER_PROFILE_ID, clean.activeDriverProfileId)
            put(KEY_SKIP_STARTUP, clean.skipStartupEnabled)
            put(KEY_ANIMATION_SPEED, clean.animationSpeed.key)
            put(KEY_PLAYBACK_MODE, clean.animationPlaybackMode.key)
            put(KEY_DASHBOARD_TRANSITION, clean.dashboardTransitionStyle.key)
            put(KEY_DAY_NIGHT_ENABLED, clean.dayNightExperienceEnabled)
            put(KEY_DAY_PROFILE, encodeThemeProfile(clean.dayProfile))
            put(KEY_NIGHT_PROFILE, encodeThemeProfile(clean.nightProfile))
        }
        return root.toString()
    }

    fun decode(rawJson: String?): StartupExperienceConfig {
        if (rawJson.isNullOrBlank()) return StartupExperienceConfig()
        return runCatching {
            val root = JSONObject(rawJson)
            val presets = mutableListOf<StartupPreset>()
            val arr = root.optJSONArray(KEY_CUSTOM_PRESETS)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    decodePreset(obj)?.let { presets.add(it) }
                }
            }
            val profiles = mutableListOf<StartupDriverProfile>()
            val profilesArr = root.optJSONArray(KEY_DRIVER_PROFILES)
            if (profilesArr != null) {
                for (i in 0 until profilesArr.length()) {
                    val obj = profilesArr.optJSONObject(i) ?: continue
                    decodeDriverProfile(obj)?.let { profiles.add(it) }
                }
            }
            val legacySkip = root.optBoolean(KEY_SKIP_STARTUP, false)
            val decodedMode = if (root.has(KEY_PLAYBACK_MODE)) {
                StartupAnimationPlaybackMode.fromKey(root.optString(KEY_PLAYBACK_MODE))
            } else if (legacySkip) {
                StartupAnimationPlaybackMode.SKIP
            } else {
                StartupAnimationPlaybackMode.FULL
            }
            StartupExperienceConfig(
                activePresetId = root.optString(KEY_ACTIVE_PRESET_ID, StartupExperienceConfig.BUILTIN_CLASSIC_ID),
                welcomeMessage = root.optString(KEY_WELCOME_MESSAGE, ""),
                subtitleMessage = root.optString(KEY_SUBTITLE_MESSAGE, ""),
                welcomeSpeechTemplate = root.optString(KEY_SPEECH_TEMPLATE, ""),
                animationStyle = StartupAnimationStyle.fromKey(root.optString(KEY_ANIMATION)),
                backgroundStyle = StartupBackgroundStyle.fromKey(root.optString(KEY_BACKGROUND)),
                customBackgroundPath = root.optString(KEY_CUSTOM_BG_PATH, ""),
                showVehicleHero = root.optBoolean(KEY_SHOW_HERO, true),
                safetyReminderCustomNote = root.optString(KEY_SAFETY_NOTE, ""),
                customPresets = presets,
                driverProfiles = profiles,
                activeDriverProfileId = root.optString(KEY_ACTIVE_DRIVER_PROFILE_ID, ""),
                skipStartupEnabled = legacySkip || decodedMode == StartupAnimationPlaybackMode.SKIP,
                animationSpeed = StartupAnimationSpeed.fromKey(root.optString(KEY_ANIMATION_SPEED)),
                animationPlaybackMode = decodedMode,
                dashboardTransitionStyle = StartupDashboardTransitionStyle.fromKey(
                    root.optString(KEY_DASHBOARD_TRANSITION)
                ),
                dayNightExperienceEnabled = root.optBoolean(KEY_DAY_NIGHT_ENABLED, false),
                dayProfile = root.optJSONObject(KEY_DAY_PROFILE)?.let {
                    decodeThemeProfile(it, StartupThemeExperienceProfile.defaultDay())
                } ?: StartupThemeExperienceProfile.defaultDay(),
                nightProfile = root.optJSONObject(KEY_NIGHT_PROFILE)?.let {
                    decodeThemeProfile(it, StartupThemeExperienceProfile.defaultNight())
                } ?: StartupThemeExperienceProfile.defaultNight()
            ).sanitized()
        }.getOrElse { StartupExperienceConfig() }
    }

    private fun encodeThemeProfile(profile: StartupThemeExperienceProfile): JSONObject = JSONObject().apply {
        put("animationStyle", profile.animationStyle.key)
        put("backgroundStyle", profile.backgroundStyle.key)
        put("welcomeMessage", profile.welcomeMessage)
        put("subtitleMessage", profile.subtitleMessage)
        put("welcomeSpeechTemplate", profile.welcomeSpeechTemplate)
        put("showVehicleHero", profile.showVehicleHero)
        put("playWelcomeVideo", profile.playWelcomeVideo)
    }

    private fun decodeThemeProfile(
        obj: JSONObject,
        fallback: StartupThemeExperienceProfile
    ): StartupThemeExperienceProfile = StartupThemeExperienceProfile(
        animationStyle = StartupAnimationStyle.fromKey(obj.optString("animationStyle", fallback.animationStyle.key)),
        backgroundStyle = StartupBackgroundStyle.fromKey(obj.optString("backgroundStyle", fallback.backgroundStyle.key)),
        welcomeMessage = obj.optString("welcomeMessage", fallback.welcomeMessage),
        subtitleMessage = obj.optString("subtitleMessage", fallback.subtitleMessage),
        welcomeSpeechTemplate = obj.optString("welcomeSpeechTemplate", fallback.welcomeSpeechTemplate),
        showVehicleHero = obj.optBoolean("showVehicleHero", fallback.showVehicleHero),
        playWelcomeVideo = obj.optBoolean("playWelcomeVideo", fallback.playWelcomeVideo)
    ).sanitized()

    private fun encodeDriverProfile(profile: StartupDriverProfile): JSONObject = JSONObject().apply {
        put("id", profile.id)
        put("displayName", profile.displayName)
        put("roleLabel", profile.roleLabel)
        put("welcomeMessage", profile.welcomeMessage)
        put("subtitleMessage", profile.subtitleMessage)
        put("welcomeSpeechTemplate", profile.welcomeSpeechTemplate)
        put("createdAtEpochMs", profile.createdAtEpochMs)
    }

    private fun decodeDriverProfile(obj: JSONObject): StartupDriverProfile? {
        val id = obj.optString("id", "").trim()
        val displayName = obj.optString("displayName", "").trim()
        if (id.isBlank() || displayName.isBlank()) return null
        return StartupDriverProfile(
            id = id,
            displayName = displayName,
            roleLabel = obj.optString("roleLabel", ""),
            welcomeMessage = obj.optString("welcomeMessage", ""),
            subtitleMessage = obj.optString("subtitleMessage", ""),
            welcomeSpeechTemplate = obj.optString("welcomeSpeechTemplate", ""),
            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
        ).sanitized()
    }

    private fun encodePreset(preset: StartupPreset): JSONObject = JSONObject().apply {
        put("id", preset.id)
        put("name", preset.name)
        put("welcomeMessage", preset.welcomeMessage)
        put("subtitleMessage", preset.subtitleMessage)
        put("welcomeSpeechTemplate", preset.welcomeSpeechTemplate)
        put("animationStyle", preset.animationStyle.key)
        put("backgroundStyle", preset.backgroundStyle.key)
        put("videoSource", preset.videoSource.key)
        put("showVehicleHero", preset.showVehicleHero)
        put("welcomeVoiceEnabled", preset.welcomeVoiceEnabled)
        put("safetyReminderEnabled", preset.safetyReminderEnabled)
        put("safetyReminderVoiceEnabled", preset.safetyReminderVoiceEnabled)
        put("safetyReminderCustomNote", preset.safetyReminderCustomNote)
    }

    private fun decodePreset(obj: JSONObject): StartupPreset? {
        val id = obj.optString("id").trim()
        val name = obj.optString("name").trim()
        if (id.isBlank() || name.isBlank()) return null
        return StartupPreset(
            id = id,
            name = name,
            isBuiltIn = false,
            welcomeMessage = obj.optString("welcomeMessage", ""),
            subtitleMessage = obj.optString("subtitleMessage", ""),
            welcomeSpeechTemplate = obj.optString("welcomeSpeechTemplate", ""),
            animationStyle = StartupAnimationStyle.fromKey(obj.optString("animationStyle")),
            backgroundStyle = StartupBackgroundStyle.fromKey(obj.optString("backgroundStyle")),
            videoSource = WelcomeVideoSource.fromKey(obj.optString("videoSource")),
            showVehicleHero = obj.optBoolean("showVehicleHero", true),
            welcomeVoiceEnabled = obj.optBoolean("welcomeVoiceEnabled", true),
            safetyReminderEnabled = obj.optBoolean("safetyReminderEnabled", true),
            safetyReminderVoiceEnabled = obj.optBoolean("safetyReminderVoiceEnabled", true),
            safetyReminderCustomNote = obj.optString("safetyReminderCustomNote", "")
        ).sanitized()
    }
}
