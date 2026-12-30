package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AmbientAppearanceMode(val key: String, val label: String) {
    DAY("day", "Day"),
    NIGHT("night", "Night");

    companion object {
        fun fromKey(key: String?): AmbientAppearanceMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: NIGHT
    }
}

enum class AmbientBackgroundStyle(
    val key: String,
    val label: String,
    val subtitle: String
) {
    THEME_DEFAULT("theme_default", "Theme Default", "Clean native theme gradient"),
    OBSIDIAN_MESH("obsidian_mesh", "Obsidian Mesh", "Subtle architectural mesh pattern"),
    AURORA_BANDS("aurora_bands", "Aurora Bands", "Soft horizontal cabin light ribbons"),
    RADIAL_HALO("radial_halo", "Radial Halo", "Balanced outer-edge ambient halo"),
    HORIZON_GLOW("horizon_glow", "Horizon Glow", "Low-glare lower dashboard glow"),
    CARBON_GRAIN("carbon_grain", "Carbon Grain", "Fine diagonal brushed line texture");

    companion object {
        fun fromKey(key: String?): AmbientBackgroundStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: THEME_DEFAULT
    }
}

enum class AmbientEffectType(
    val key: String,
    val label: String,
    val subtitle: String
) {
    NONE("none", "Off", "Static background only"),
    BREATHING_GLOW("breathing_glow", "Breathing Glow", "Calm ambient pulse in corners"),
    EDGE_STRIP("edge_strip", "Cabin Strip", "OEM LED trim along top & bottom"),
    DRIFTING_ORBS("drifting_orbs", "Slow Drift", "Gentle drifting accent halos"),
    SUBTLE_PARTICLES("subtle_particles", "Mist Dots", "12 low-alpha drifting specks");

    companion object {
        fun fromKey(key: String?): AmbientEffectType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: NONE
    }
}

/**
 * Curated OEM automotive ambient accent colours.
 * Color hex constants live exclusively inside this theme model file so UI Composables
 * never hardcode hex strings.
 */
enum class AmbientAccentOption(
    val key: String,
    val label: String,
    val argb: Long?,
    val softArgb: Long?,
    val containerArgb: Long?,
    val lightOnAccent: Boolean = false
) {
    FOLLOW_THEME("follow_theme", "Theme Default", null, null, null),
    COBALT_BLUE("cobalt_blue", "Cobalt", 0xFF4C8EFFL, 0xFF84B4FFL, 0xFF172C52L),
    ICE_CYAN("ice_cyan", "Ice Cyan", 0xFF3FD5E6L, 0xFF8DEAF5L, 0xFF123642L, lightOnAccent = true),
    CHAMPAGNE_GOLD("champagne_gold", "Gold", 0xFFD9B26FL, 0xFFEDD29CL, 0xFF382C18L, lightOnAccent = true),
    EMERALD_TEAL("emerald_teal", "Emerald", 0xFF3CCB96L, 0xFF8BE4C2L, 0xFF12382CL, lightOnAccent = true),
    AMBER_SUNSET("amber_sunset", "Amber", 0xFFF29C4BL, 0xFFFAC692L, 0xFF402511L, lightOnAccent = true),
    CRIMSON_SPORT("crimson_sport", "Crimson", 0xFFE55966L, 0xFFF29AA3L, 0xFF42171EL),
    LAVENDER_MIST("lavender_mist", "Lavender", 0xFFA994FFL, 0xFFCEC2FFL, 0xFF281F52L, lightOnAccent = true),
    PURE_SILVER("pure_silver", "Silver", 0xFFC5CDD8L, 0xFFE2E7EEL, 0xFF29303AL, lightOnAccent = true);

    val swatchColor: Color? get() = argb?.let { Color(it.toInt()) }

    companion object {
        fun fromKey(key: String?): AmbientAccentOption =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: FOLLOW_THEME
    }
}

@Immutable
data class AmbientPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isBuiltIn: Boolean = false,
    val themeId: AutoDeckThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
    val appearanceMode: AmbientAppearanceMode = AmbientAppearanceMode.NIGHT,
    val backgroundStyle: AmbientBackgroundStyle = AmbientBackgroundStyle.THEME_DEFAULT,
    val accentOption: AmbientAccentOption = AmbientAccentOption.FOLLOW_THEME,
    val effectType: AmbientEffectType = AmbientEffectType.NONE,
    val effectIntensityPercent: Int = 55,
    val animationsEnabled: Boolean = true,
    val glowSpeedPercent: Int = 70
) {
    fun sanitized(): AmbientPreset = copy(
        name = name.trim().take(36).ifBlank { "Custom Preset" },
        effectIntensityPercent = effectIntensityPercent.coerceIn(10, 100),
        glowSpeedPercent = glowSpeedPercent.coerceIn(25, 150)
    )
}

@Immutable
data class AmbientThemeStudioConfig(
    val activeBackgroundStyle: AmbientBackgroundStyle = AmbientBackgroundStyle.THEME_DEFAULT,
    val activeAccentOption: AmbientAccentOption = AmbientAccentOption.FOLLOW_THEME,
    val activeEffectType: AmbientEffectType = AmbientEffectType.NONE,
    val effectIntensityPercent: Int = 55,
    val animationsEnabled: Boolean = true,
    val glowSpeedPercent: Int = 70,
    val preferredAppearance: AmbientAppearanceMode = AmbientAppearanceMode.NIGHT,
    val dayThemeId: AutoDeckThemeId = AutoDeckThemeId.WHITE_MODE,
    val nightThemeId: AutoDeckThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
    val autoDayNightConfig: AutoDayNightConfig = AutoDayNightConfig(),
    val customPresets: List<AmbientPreset> = emptyList(),
    val activePresetId: String? = null
) {
    fun sanitized(): AmbientThemeStudioConfig = copy(
        effectIntensityPercent = effectIntensityPercent.coerceIn(10, 100),
        glowSpeedPercent = glowSpeedPercent.coerceIn(25, 150),
        autoDayNightConfig = autoDayNightConfig.sanitized(),
        customPresets = customPresets.map { it.sanitized() }.take(16)
    )

    fun toPreset(name: String, themeId: AutoDeckThemeId, id: String = UUID.randomUUID().toString()): AmbientPreset =
        AmbientPreset(
            id = id,
            name = name.trim().take(36).ifBlank { "Custom Ambient" },
            isBuiltIn = false,
            themeId = themeId,
            appearanceMode = preferredAppearance,
            backgroundStyle = activeBackgroundStyle,
            accentOption = activeAccentOption,
            effectType = activeEffectType,
            effectIntensityPercent = effectIntensityPercent,
            animationsEnabled = animationsEnabled,
            glowSpeedPercent = glowSpeedPercent
        ).sanitized()

    fun applyPreset(preset: AmbientPreset): AmbientThemeStudioConfig {
        val clean = preset.sanitized()
        return copy(
            activeBackgroundStyle = clean.backgroundStyle,
            activeAccentOption = clean.accentOption,
            activeEffectType = clean.effectType,
            effectIntensityPercent = clean.effectIntensityPercent,
            animationsEnabled = clean.animationsEnabled,
            glowSpeedPercent = clean.glowSpeedPercent,
            preferredAppearance = clean.appearanceMode,
            dayThemeId = if (clean.appearanceMode == AmbientAppearanceMode.DAY) clean.themeId else dayThemeId,
            nightThemeId = if (clean.appearanceMode == AmbientAppearanceMode.NIGHT) clean.themeId else nightThemeId,
            activePresetId = clean.id
        ).sanitized()
    }
}

object AmbientThemeStudioDefaults {
    val builtInPresets: List<AmbientPreset> = listOf(
        AmbientPreset(
            id = "builtin_obsidian_night",
            name = "Obsidian Night",
            isBuiltIn = true,
            themeId = AutoDeckThemeId.OBSIDIAN_COBALT,
            appearanceMode = AmbientAppearanceMode.NIGHT,
            backgroundStyle = AmbientBackgroundStyle.HORIZON_GLOW,
            accentOption = AmbientAccentOption.COBALT_BLUE,
            effectType = AmbientEffectType.EDGE_STRIP,
            effectIntensityPercent = 60,
            animationsEnabled = true,
            glowSpeedPercent = 65
        ),
        AmbientPreset(
            id = "builtin_daylight_cabin",
            name = "Daylight Cabin",
            isBuiltIn = true,
            themeId = AutoDeckThemeId.WHITE_MODE,
            appearanceMode = AmbientAppearanceMode.DAY,
            backgroundStyle = AmbientBackgroundStyle.THEME_DEFAULT,
            accentOption = AmbientAccentOption.FOLLOW_THEME,
            effectType = AmbientEffectType.NONE,
            effectIntensityPercent = 35,
            animationsEnabled = false,
            glowSpeedPercent = 60
        ),
        AmbientPreset(
            id = "builtin_executive_midnight",
            name = "Executive Gold",
            isBuiltIn = true,
            themeId = AutoDeckThemeId.MIDNIGHT_BLUE,
            appearanceMode = AmbientAppearanceMode.NIGHT,
            backgroundStyle = AmbientBackgroundStyle.RADIAL_HALO,
            accentOption = AmbientAccentOption.CHAMPAGNE_GOLD,
            effectType = AmbientEffectType.BREATHING_GLOW,
            effectIntensityPercent = 50,
            animationsEnabled = true,
            glowSpeedPercent = 55
        ),
        AmbientPreset(
            id = "builtin_sport_carbon",
            name = "Sport Carbon",
            isBuiltIn = true,
            themeId = AutoDeckThemeId.GRAPHITE_BLACK,
            appearanceMode = AmbientAppearanceMode.NIGHT,
            backgroundStyle = AmbientBackgroundStyle.CARBON_GRAIN,
            accentOption = AmbientAccentOption.CRIMSON_SPORT,
            effectType = AmbientEffectType.EDGE_STRIP,
            effectIntensityPercent = 65,
            animationsEnabled = true,
            glowSpeedPercent = 85
        )
    )
}

object AmbientThemeStudioEngine {
    fun resolveEffectivePalette(
        basePalette: AutoDeckPalette,
        studioConfig: AmbientThemeStudioConfig
    ): AutoDeckPalette {
        val option = studioConfig.activeAccentOption
        val accentArgb = option.argb ?: return basePalette
        val softArgb = option.softArgb ?: accentArgb
        val containerArgb = option.containerArgb ?: accentArgb
        val accentColor = Color(accentArgb.toInt())
        val softColor = Color(softArgb.toInt())
        val containerColor = if (basePalette.isLightTheme) {
            accentColor.copy(alpha = 0.14f)
        } else {
            Color(containerArgb.toInt())
        }
        val onAccent = if (option.lightOnAccent) Color(0xFF0A0D12) else Color.White
        return basePalette.copy(
            accent = accentColor,
            accentSoft = softColor,
            accentContainer = containerColor,
            onAccent = onAccent
        )
    }

    fun isLightThemeId(themeId: AutoDeckThemeId): Boolean =
        themeId == AutoDeckThemeId.WHITE_MODE || themeId == AutoDeckThemeId.BEIGE
}

object AmbientThemeStudioCodec {

    fun encode(config: AmbientThemeStudioConfig): String {
        val clean = config.sanitized()
        val presetsArr = JSONArray()
        clean.customPresets.forEach { preset ->
            presetsArr.put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("themeId", preset.themeId.key)
                    put("appearance", preset.appearanceMode.key)
                    put("bgStyle", preset.backgroundStyle.key)
                    put("accent", preset.accentOption.key)
                    put("effect", preset.effectType.key)
                    put("intensity", preset.effectIntensityPercent)
                    put("animate", preset.animationsEnabled)
                    put("speed", preset.glowSpeedPercent)
                }
            )
        }
        return JSONObject().apply {
            put("bgStyle", clean.activeBackgroundStyle.key)
            put("accent", clean.activeAccentOption.key)
            put("effect", clean.activeEffectType.key)
            put("intensity", clean.effectIntensityPercent)
            put("animate", clean.animationsEnabled)
            put("speed", clean.glowSpeedPercent)
            put("appearance", clean.preferredAppearance.key)
            put("dayTheme", clean.dayThemeId.key)
            put("nightTheme", clean.nightThemeId.key)
            put("autoDayNight", AutoDayNightCodec.encode(clean.autoDayNightConfig))
            put("activePresetId", clean.activePresetId ?: "")
            put("presets", presetsArr)
        }.toString()
    }

    fun decode(rawJson: String?): AmbientThemeStudioConfig {
        if (rawJson.isNullOrBlank()) return AmbientThemeStudioConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val presetsArr = obj.optJSONArray("presets")
            val presets = if (presetsArr != null) {
                buildList {
                    for (i in 0 until presetsArr.length()) {
                        val p = presetsArr.optJSONObject(i) ?: continue
                        add(
                            AmbientPreset(
                                id = p.optString("id").ifBlank { UUID.randomUUID().toString() },
                                name = p.optString("name", "Custom Preset"),
                                isBuiltIn = false,
                                themeId = AutoDeckThemeId.fromKey(p.optString("themeId")),
                                appearanceMode = AmbientAppearanceMode.fromKey(p.optString("appearance")),
                                backgroundStyle = AmbientBackgroundStyle.fromKey(p.optString("bgStyle")),
                                accentOption = AmbientAccentOption.fromKey(p.optString("accent")),
                                effectType = AmbientEffectType.fromKey(p.optString("effect")),
                                effectIntensityPercent = p.optInt("intensity", 55),
                                animationsEnabled = p.optBoolean("animate", true),
                                glowSpeedPercent = p.optInt("speed", 70)
                            ).sanitized()
                        )
                    }
                }
            } else {
                emptyList()
            }
            val activeId = obj.optString("activePresetId").takeIf { it.isNotBlank() }
            AmbientThemeStudioConfig(
                activeBackgroundStyle = AmbientBackgroundStyle.fromKey(obj.optString("bgStyle")),
                activeAccentOption = AmbientAccentOption.fromKey(obj.optString("accent")),
                activeEffectType = AmbientEffectType.fromKey(obj.optString("effect")),
                effectIntensityPercent = obj.optInt("intensity", 55),
                animationsEnabled = obj.optBoolean("animate", true),
                glowSpeedPercent = obj.optInt("speed", 70),
                preferredAppearance = AmbientAppearanceMode.fromKey(obj.optString("appearance")),
                dayThemeId = if (obj.has("dayTheme")) AutoDeckThemeId.fromKey(obj.optString("dayTheme")) else AutoDeckThemeId.WHITE_MODE,
                nightThemeId = if (obj.has("nightTheme")) AutoDeckThemeId.fromKey(obj.optString("nightTheme")) else AutoDeckThemeId.OBSIDIAN_COBALT,
                autoDayNightConfig = AutoDayNightCodec.decode(obj.optJSONObject("autoDayNight")),
                customPresets = presets,
                activePresetId = activeId
            ).sanitized()
        }.getOrDefault(AmbientThemeStudioConfig())
    }
}
