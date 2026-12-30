package com.example.wallpaper

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import org.json.JSONArray
import org.json.JSONObject

enum class WallpaperSourceKind(val key: String) {
    NONE("none"),
    BUILTIN_PHOTO("builtin_photo"),
    GRADIENT("gradient"),
    SOLID("solid"),
    CUSTOM_FILE("custom_file");

    companion object {
        fun fromKey(key: String?): WallpaperSourceKind =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NONE
    }
}

enum class WallpaperScaleMode(val key: String, val label: String) {
    CROP("crop", "Fill & Crop"),
    FIT("fit", "Fit Whole Image");

    companion object {
        fun fromKey(key: String?): WallpaperScaleMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CROP
    }
}

enum class WallpaperSlot(val key: String, val label: String) {
    DAY("day", "Day"),
    NIGHT("night", "Night");

    companion object {
        fun fromKey(key: String?): WallpaperSlot =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NIGHT
    }
}

enum class WallpaperScopeTarget(val key: String, val label: String) {
    DASHBOARD("dashboard", "Dashboard"),
    APP_DRAWER("app_drawer", "Apps Menu"),
    MEDIA("media", "Music & Media"),
    VEHICLE("vehicle", "Vehicle & Trips"),
    SETTINGS("settings", "Settings & Studios");

    companion object {
        val defaultScopes: Set<WallpaperScopeTarget> = entries.toSet()

        fun fromKey(key: String?): WallpaperScopeTarget? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class WallpaperGalleryFilter(val key: String, val label: String) {
    ALL("all", "All"),
    AUTOMOTIVE("automotive", "Automotive"),
    GRADIENTS("gradients", "Gradients"),
    SOLIDS("solids", "Solid Colours");

    fun matches(kind: WallpaperSourceKind): Boolean = when (this) {
        ALL -> true
        AUTOMOTIVE -> kind == WallpaperSourceKind.BUILTIN_PHOTO
        GRADIENTS -> kind == WallpaperSourceKind.GRADIENT
        SOLIDS -> kind == WallpaperSourceKind.SOLID
    }
}

data class WallpaperPresetItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: WallpaperSourceKind,
    val recommendedForDay: Boolean,
    @DrawableRes val drawableResId: Int? = null,
    val colorStartHex: Long = 0xFF0E1420L,
    val colorEndHex: Long = 0xFF1A2538L
) {
    val startColor: Color get() = Color(colorStartHex)
    val endColor: Color get() = Color(colorEndHex)
}

object WallpaperCatalog {
    val builtinPhotos: List<WallpaperPresetItem> = listOf(
        WallpaperPresetItem(
            id = "photo_night_highway",
            title = "Midnight Coastal Pass",
            subtitle = "Night road & starlight horizon",
            kind = WallpaperSourceKind.BUILTIN_PHOTO,
            recommendedForDay = false,
            drawableResId = R.drawable.img_wallpaper_night_highway_1798462471227,
            colorStartHex = 0xFF0B1424L,
            colorEndHex = 0xFF1A2B45L
        ),
        WallpaperPresetItem(
            id = "photo_day_horizon",
            title = "Alpine Morning Mist",
            subtitle = "Bright coastal ridge for Day Mode",
            kind = WallpaperSourceKind.BUILTIN_PHOTO,
            recommendedForDay = true,
            drawableResId = R.drawable.img_wallpaper_day_horizon_1798462473359,
            colorStartHex = 0xFFDCE7F2L,
            colorEndHex = 0xFFEEF3F7L
        ),
        WallpaperPresetItem(
            id = "photo_carbon_cockpit",
            title = "Carbon Aero Contour",
            subtitle = "Minimal matte obsidian weave",
            kind = WallpaperSourceKind.BUILTIN_PHOTO,
            recommendedForDay = false,
            drawableResId = R.drawable.img_wallpaper_carbon_cockpit_1798462474783,
            colorStartHex = 0xFF0C1016L,
            colorEndHex = 0xFF1D2430L
        ),
        WallpaperPresetItem(
            id = "photo_twilight_dunes",
            title = "Twilight Dunes",
            subtitle = "Calm indigo & muted copper dusk",
            kind = WallpaperSourceKind.BUILTIN_PHOTO,
            recommendedForDay = false,
            drawableResId = R.drawable.img_wallpaper_twilight_dunes_1798462474196,
            colorStartHex = 0xFF1E2233L,
            colorEndHex = 0xFF5A4038L
        )
    )

    val gradients: List<WallpaperPresetItem> = listOf(
        WallpaperPresetItem(
            id = "grad_midnight_cobalt",
            title = "Midnight Cobalt",
            subtitle = "Deep navy to slate blue",
            kind = WallpaperSourceKind.GRADIENT,
            recommendedForDay = false,
            colorStartHex = 0xFF080D17L,
            colorEndHex = 0xFF172D4AL
        ),
        WallpaperPresetItem(
            id = "grad_glacier_day",
            title = "Glacier Daylight",
            subtitle = "Soft pearl to pale sky",
            kind = WallpaperSourceKind.GRADIENT,
            recommendedForDay = true,
            colorStartHex = 0xFFF2F5F9L,
            colorEndHex = 0xFFD3E1EFL
        ),
        WallpaperPresetItem(
            id = "grad_obsidian_aurora",
            title = "Obsidian Aurora",
            subtitle = "Charcoal with subtle teal wash",
            kind = WallpaperSourceKind.GRADIENT,
            recommendedForDay = false,
            colorStartHex = 0xFF0B0F14L,
            colorEndHex = 0xFF132D36L
        ),
        WallpaperPresetItem(
            id = "grad_warm_sand",
            title = "Warm Sand Mist",
            subtitle = "Airy beige daylight gradient",
            kind = WallpaperSourceKind.GRADIENT,
            recommendedForDay = true,
            colorStartHex = 0xFFF7F2EBL,
            colorEndHex = 0xFFE3D5C3L
        )
    )

    val solids: List<WallpaperPresetItem> = listOf(
        WallpaperPresetItem(
            id = "solid_obsidian",
            title = "Obsidian Black",
            subtitle = "Ultra-low night glare",
            kind = WallpaperSourceKind.SOLID,
            recommendedForDay = false,
            colorStartHex = 0xFF0B0E14L,
            colorEndHex = 0xFF0B0E14L
        ),
        WallpaperPresetItem(
            id = "solid_graphite",
            title = "Matte Graphite",
            subtitle = "OEM neutral cockpit tone",
            kind = WallpaperSourceKind.SOLID,
            recommendedForDay = false,
            colorStartHex = 0xFF171B22L,
            colorEndHex = 0xFF171B22L
        ),
        WallpaperPresetItem(
            id = "solid_pearl_day",
            title = "Pearl White",
            subtitle = "Crisp minimal daytime canvas",
            kind = WallpaperSourceKind.SOLID,
            recommendedForDay = true,
            colorStartHex = 0xFFEFF3F7L,
            colorEndHex = 0xFFEFF3F7L
        ),
        WallpaperPresetItem(
            id = "solid_midnight_indigo",
            title = "Deep Indigo",
            subtitle = "Calm evening driving tone",
            kind = WallpaperSourceKind.SOLID,
            recommendedForDay = false,
            colorStartHex = 0xFF11182BL,
            colorEndHex = 0xFF11182BL
        )
    )

    val allPresets: List<WallpaperPresetItem> = builtinPhotos + gradients + solids

    fun findById(id: String?): WallpaperPresetItem? =
        if (id.isNullOrBlank()) null else allPresets.firstOrNull { it.id == id }
}

data class WallpaperSlotConfig(
    val kind: WallpaperSourceKind = WallpaperSourceKind.NONE,
    val presetId: String = "",
    val customFilePath: String = "",
    val customWidth: Int = 0,
    val customHeight: Int = 0,
    val scaleMode: WallpaperScaleMode = WallpaperScaleMode.CROP,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val scrimPercent: Int = DEFAULT_NIGHT_SCRIM
) {
    fun sanitized(): WallpaperSlotConfig = copy(
        presetId = presetId.trim(),
        customFilePath = customFilePath.trim(),
        customWidth = customWidth.coerceAtLeast(0),
        customHeight = customHeight.coerceAtLeast(0),
        zoom = zoom.coerceIn(1f, 2.2f),
        panX = panX.coerceIn(-1f, 1f),
        panY = panY.coerceIn(-1f, 1f),
        scrimPercent = scrimPercent.coerceIn(0, 85)
    )

    val isConfigured: Boolean
        get() = when (kind) {
            WallpaperSourceKind.NONE -> false
            WallpaperSourceKind.BUILTIN_PHOTO, WallpaperSourceKind.GRADIENT, WallpaperSourceKind.SOLID ->
                WallpaperCatalog.findById(presetId) != null
            WallpaperSourceKind.CUSTOM_FILE -> customFilePath.isNotBlank()
        }

    val isPortraitSource: Boolean
        get() = kind == WallpaperSourceKind.CUSTOM_FILE && customWidth > 0 && customHeight > 0 && customHeight > customWidth

    companion object {
        const val DEFAULT_DAY_SCRIM = 38
        const val DEFAULT_NIGHT_SCRIM = 44
        const val MIN_READABLE_SCRIM_PHOTO = 20
    }
}

data class WallpaperStudioConfig(
    val daySlot: WallpaperSlotConfig = WallpaperSlotConfig(scrimPercent = WallpaperSlotConfig.DEFAULT_DAY_SCRIM),
    val nightSlot: WallpaperSlotConfig = WallpaperSlotConfig(scrimPercent = WallpaperSlotConfig.DEFAULT_NIGHT_SCRIM),
    val enabledScopes: Set<WallpaperScopeTarget> = WallpaperScopeTarget.defaultScopes
) {
    fun slot(slot: WallpaperSlot): WallpaperSlotConfig = when (slot) {
        WallpaperSlot.DAY -> daySlot
        WallpaperSlot.NIGHT -> nightSlot
    }

    fun withSlot(slot: WallpaperSlot, value: WallpaperSlotConfig): WallpaperStudioConfig = when (slot) {
        WallpaperSlot.DAY -> copy(daySlot = value.sanitized())
        WallpaperSlot.NIGHT -> copy(nightSlot = value.sanitized())
    }

    fun sanitized(): WallpaperStudioConfig = copy(
        daySlot = daySlot.sanitized(),
        nightSlot = nightSlot.sanitized()
    )
}

object WallpaperStudioCodec {
    private const val KEY_DAY = "day"
    private const val KEY_NIGHT = "night"
    private const val KEY_SCOPES = "scopes"
    private const val KEY_KIND = "kind"
    private const val KEY_PRESET = "presetId"
    private const val KEY_PATH = "customFilePath"
    private const val KEY_WIDTH = "customWidth"
    private const val KEY_HEIGHT = "customHeight"
    private const val KEY_SCALE = "scaleMode"
    private const val KEY_ZOOM = "zoom"
    private const val KEY_PAN_X = "panX"
    private const val KEY_PAN_Y = "panY"
    private const val KEY_SCRIM = "scrimPercent"

    fun encode(config: WallpaperStudioConfig): String {
        val safe = config.sanitized()
        val scopesArr = JSONArray()
        safe.enabledScopes.forEach { scopesArr.put(it.key) }
        return JSONObject().apply {
            put(KEY_DAY, encodeSlot(safe.daySlot))
            put(KEY_NIGHT, encodeSlot(safe.nightSlot))
            put(KEY_SCOPES, scopesArr)
        }.toString()
    }

    private fun encodeSlot(slot: WallpaperSlotConfig): JSONObject = JSONObject().apply {
        put(KEY_KIND, slot.kind.key)
        put(KEY_PRESET, slot.presetId)
        put(KEY_PATH, slot.customFilePath)
        put(KEY_WIDTH, slot.customWidth)
        put(KEY_HEIGHT, slot.customHeight)
        put(KEY_SCALE, slot.scaleMode.key)
        put(KEY_ZOOM, slot.zoom.toDouble())
        put(KEY_PAN_X, slot.panX.toDouble())
        put(KEY_PAN_Y, slot.panY.toDouble())
        put(KEY_SCRIM, slot.scrimPercent)
    }

    fun decode(raw: String?): WallpaperStudioConfig {
        if (raw.isNullOrBlank()) return WallpaperStudioConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val scopes = mutableSetOf<WallpaperScopeTarget>()
            val scopesArr = obj.optJSONArray(KEY_SCOPES)
            if (scopesArr != null) {
                for (i in 0 until scopesArr.length()) {
                    WallpaperScopeTarget.fromKey(scopesArr.optString(i, null))?.let { scopes.add(it) }
                }
            }
            WallpaperStudioConfig(
                daySlot = decodeSlot(obj.optJSONObject(KEY_DAY), WallpaperSlotConfig.DEFAULT_DAY_SCRIM),
                nightSlot = decodeSlot(obj.optJSONObject(KEY_NIGHT), WallpaperSlotConfig.DEFAULT_NIGHT_SCRIM),
                enabledScopes = if (scopesArr == null) WallpaperScopeTarget.defaultScopes else scopes
            ).sanitized()
        }.getOrElse { WallpaperStudioConfig() }
    }

    private fun decodeSlot(obj: JSONObject?, defaultScrim: Int): WallpaperSlotConfig {
        if (obj == null) return WallpaperSlotConfig(scrimPercent = defaultScrim)
        return WallpaperSlotConfig(
            kind = WallpaperSourceKind.fromKey(obj.optString(KEY_KIND, null)),
            presetId = obj.optString(KEY_PRESET, ""),
            customFilePath = obj.optString(KEY_PATH, ""),
            customWidth = obj.optInt(KEY_WIDTH, 0),
            customHeight = obj.optInt(KEY_HEIGHT, 0),
            scaleMode = WallpaperScaleMode.fromKey(obj.optString(KEY_SCALE, null)),
            zoom = obj.optDouble(KEY_ZOOM, 1.0).toFloat(),
            panX = obj.optDouble(KEY_PAN_X, 0.0).toFloat(),
            panY = obj.optDouble(KEY_PAN_Y, 0.0).toFloat(),
            scrimPercent = obj.optInt(KEY_SCRIM, defaultScrim)
        ).sanitized()
    }
}

object WallpaperStudioEngine {

    fun scopeForRoute(route: String?): WallpaperScopeTarget? {
        if (route.isNullOrBlank()) return WallpaperScopeTarget.DASHBOARD
        return when {
            route == "dashboard" || route == "widget_dashboard" || route == "smart_split_screen" ->
                WallpaperScopeTarget.DASHBOARD
            route == "app_drawer" || route == "autodeck_search" || route == "recent_activity_centre" || route == "app_usage_dashboard" ->
                WallpaperScopeTarget.APP_DRAWER
            route == "usb_music" || route == "music_source_selection" || route == "video_player" ||
                route == "media_library_manager" || route == "photo_gallery_studio" || route == "equalizer_settings" ||
                route == "passenger_mode" ->
                WallpaperScopeTarget.MEDIA
            route == "vehicle_care" || route == "vehicle_info_maintenance" || route == "document_centre" ||
                route == "trip_computer" || route == "journey_journal" || route == "mileage_studio" ||
                route == "budget_dashboard" || route == "parking_centre" || route == "parking_memory" ||
                route == "driving_reminders" || route == "weather_centre" || route == "digital_compass" ||
                route == "fuel_station_finder" || route == "emergency_info" ->
                WallpaperScopeTarget.VEHICLE
            else -> WallpaperScopeTarget.SETTINGS
        }
    }

    fun isScopeEnabledForRoute(config: WallpaperStudioConfig, route: String?): Boolean {
        val target = scopeForRoute(route) ?: return true
        return target in config.enabledScopes
    }

    fun resolveActiveSlot(
        config: WallpaperStudioConfig,
        isLightTheme: Boolean,
        legacyCustomPath: String = "",
        legacyDimPercent: Int = 55
    ): WallpaperSlotConfig {
        val primary = if (isLightTheme) config.daySlot else config.nightSlot
        if (primary.isConfigured) return primary
        if (legacyCustomPath.isNotBlank()) {
            return WallpaperSlotConfig(
                kind = WallpaperSourceKind.CUSTOM_FILE,
                customFilePath = legacyCustomPath,
                scrimPercent = legacyDimPercent.coerceIn(0, 85)
            )
        }
        return WallpaperSlotConfig(
            kind = WallpaperSourceKind.NONE,
            scrimPercent = if (isLightTheme) WallpaperSlotConfig.DEFAULT_DAY_SCRIM else WallpaperSlotConfig.DEFAULT_NIGHT_SCRIM
        )
    }

    fun effectiveReadableScrimPercent(slot: WallpaperSlotConfig): Int = when (slot.kind) {
        WallpaperSourceKind.NONE -> 0
        WallpaperSourceKind.SOLID -> slot.scrimPercent.coerceIn(0, 35)
        WallpaperSourceKind.GRADIENT -> slot.scrimPercent.coerceIn(0, 60)
        WallpaperSourceKind.BUILTIN_PHOTO, WallpaperSourceKind.CUSTOM_FILE ->
            slot.scrimPercent.coerceIn(WallpaperSlotConfig.MIN_READABLE_SCRIM_PHOTO, 85)
    }

    fun selectPreset(
        config: WallpaperStudioConfig,
        slot: WallpaperSlot,
        preset: WallpaperPresetItem
    ): WallpaperStudioConfig {
        val current = config.slot(slot)
        val recommendedScrim = when (preset.kind) {
            WallpaperSourceKind.SOLID -> 0
            WallpaperSourceKind.GRADIENT -> 12
            else -> if (slot == WallpaperSlot.DAY) WallpaperSlotConfig.DEFAULT_DAY_SCRIM else WallpaperSlotConfig.DEFAULT_NIGHT_SCRIM
        }
        return config.withSlot(
            slot,
            current.copy(
                kind = preset.kind,
                presetId = preset.id,
                scaleMode = WallpaperScaleMode.CROP,
                zoom = 1f,
                panX = 0f,
                panY = 0f,
                scrimPercent = recommendedScrim
            )
        )
    }

    fun copySlotToOther(config: WallpaperStudioConfig, sourceSlot: WallpaperSlot): WallpaperStudioConfig {
        val targetSlot = if (sourceSlot == WallpaperSlot.DAY) WallpaperSlot.NIGHT else WallpaperSlot.DAY
        return config.withSlot(targetSlot, config.slot(sourceSlot))
    }

    fun removeSlot(config: WallpaperStudioConfig, slot: WallpaperSlot): WallpaperStudioConfig =
        config.withSlot(
            slot,
            WallpaperSlotConfig(
                kind = WallpaperSourceKind.NONE,
                scrimPercent = if (slot == WallpaperSlot.DAY) WallpaperSlotConfig.DEFAULT_DAY_SCRIM else WallpaperSlotConfig.DEFAULT_NIGHT_SCRIM
            )
        )

    fun toggleScope(config: WallpaperStudioConfig, scope: WallpaperScopeTarget): WallpaperStudioConfig {
        val next = config.enabledScopes.toMutableSet()
        if (!next.add(scope)) {
            next.remove(scope)
        }
        return config.copy(enabledScopes = next)
    }

    fun restoreDefaults(): WallpaperStudioConfig = WallpaperStudioConfig()
}
