package com.example.ui.dashboardstudio

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Widget types supported by AutoDeck 2.0 Dashboard Studio.
 * Every widget binds strictly to real AutoDeck state or shows an honest offline placeholder.
 */
enum class DashboardStudioWidgetType(
    val key: String,
    val title: String,
    val subtitle: String,
    val defaultSize: DashboardWidgetSize,
    val supportedSizes: List<DashboardWidgetSize> = listOf(
        DashboardWidgetSize.SMALL,
        DashboardWidgetSize.MEDIUM,
        DashboardWidgetSize.WIDE,
        DashboardWidgetSize.FULL,
        DashboardWidgetSize.LARGE
    )
) {
    CLOCK(
        key = "clock",
        title = "Clock & Date",
        subtitle = "Live real-time digital clock & day",
        defaultSize = DashboardWidgetSize.MEDIUM
    ),
    MUSIC_PLAYER(
        key = "music_player",
        title = "Music Player",
        subtitle = "Live playback info & media controls",
        defaultSize = DashboardWidgetSize.MEDIUM
    ),
    VEHICLE_INFO(
        key = "vehicle_info",
        title = "Vehicle Information",
        subtitle = "Model, registration, odometer & alerts",
        defaultSize = DashboardWidgetSize.MEDIUM
    ),
    CONNECTIVITY(
        key = "connectivity",
        title = "Connectivity Status",
        subtitle = "Bluetooth, Wi-Fi & Hotspot status",
        defaultSize = DashboardWidgetSize.SMALL
    ),
    WEATHER(
        key = "weather",
        title = "Weather",
        subtitle = "Live forecast or offline placeholder",
        defaultSize = DashboardWidgetSize.SMALL
    ),
    SHORTCUTS(
        key = "shortcuts",
        title = "Quick Shortcuts",
        subtitle = "Android Auto, CarPlay, Radio, Phone & Maps",
        defaultSize = DashboardWidgetSize.MEDIUM
    ),
    QUICK_CONTROLS(
        key = "quick_controls",
        title = "Quick Controls",
        subtitle = "Wi-Fi, Bluetooth, Mute & Day/Night toggles",
        defaultSize = DashboardWidgetSize.MEDIUM
    ),
    TRIP_MILEAGE(
        key = "trip_mileage",
        title = "Trip & Mileage",
        subtitle = "Real average km/L from logged fuel entries",
        defaultSize = DashboardWidgetSize.SMALL
    ),
    REMINDERS(
        key = "reminders",
        title = "Reminders & Care",
        subtitle = "Vehicle Care & driving check alerts",
        defaultSize = DashboardWidgetSize.MEDIUM
    );

    companion object {
        fun fromKey(key: String?): DashboardStudioWidgetType? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

/**
 * Adaptive 4-column head-unit widget sizes.
 * Automatically clamps cleanly to 2 columns on medium/compact resolutions.
 */
enum class DashboardWidgetSize(
    val key: String,
    val label: String,
    val shortLabel: String,
    val colSpan: Int,
    val rowSpan: Int
) {
    SMALL("small", "Small", "1×1", colSpan = 1, rowSpan = 1),
    MEDIUM("medium", "Medium", "2×1", colSpan = 2, rowSpan = 1),
    WIDE("wide", "Wide", "3×1", colSpan = 3, rowSpan = 1),
    FULL("full", "Full", "4×1", colSpan = 4, rowSpan = 1),
    LARGE("large", "Large", "2×2", colSpan = 2, rowSpan = 2);

    fun next(supported: List<DashboardWidgetSize> = entries): DashboardWidgetSize {
        val list = supported.ifEmpty { entries }
        val idx = list.indexOf(this)
        return list[(idx + 1).mod(list.size)]
    }

    companion object {
        fun fromKey(key: String?): DashboardWidgetSize =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class DashboardStudioPresetId(
    val key: String,
    val label: String,
    val subtitle: String,
    val description: String
) {
    MINIMAL(
        key = "minimal",
        label = "Minimal",
        subtitle = "Calm, distraction-free cockpit",
        description = "Generous live clock beside clean music controls and essential driving shortcuts."
    ),
    CLASSIC(
        key = "classic",
        label = "Classic",
        subtitle = "Balanced OEM infotainment layout",
        description = "Clock and Music across the top with wide Quick Shortcuts and live Connectivity status below."
    ),
    PREMIUM(
        key = "premium",
        label = "Premium",
        subtitle = "Signature Hyundai / Kia hero grid",
        description = "Tall hero Clock paired with Music, Vehicle Info, Weather, Connectivity, and Shortcuts."
    ),
    INFORMATION(
        key = "information",
        label = "Information",
        subtitle = "Rich at-a-glance status cockpit",
        description = "Combines Clock, Weather, Vehicle Info, Music, Connectivity, Mileage, Reminders, and Shortcuts."
    ),
    CUSTOM(
        key = "custom",
        label = "Custom",
        subtitle = "Tailored layout",
        description = "Your personalized widget arrangement saved persistently on this head unit."
    );

    companion object {
        fun fromKey(key: String?): DashboardStudioPresetId =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

@Immutable
data class DashboardStudioItem(
    val id: String,
    val type: DashboardStudioWidgetType,
    val size: DashboardWidgetSize = type.defaultSize
)

@Immutable
data class DashboardStudioPreset(
    val id: DashboardStudioPresetId,
    val widgets: List<DashboardStudioItem>,
    val compactDensity: Boolean = false
)

@Immutable
data class DashboardStudioConfig(
    /**
     * When true, Main Dashboard Page 1 renders this custom Dashboard Studio grid.
     * Defaults to false so existing Classic 5-card Home Screen behavior stays 100% intact
     * until the user saves/enables a Dashboard Studio layout.
     */
    val isEnabled: Boolean = false,
    val presetId: String = DashboardStudioPresetId.CLASSIC.key,
    val widgets: List<DashboardStudioItem> = DashboardStudioPresets.classicWidgets,
    val compactDensity: Boolean = false,
    val showWidgetTitles: Boolean = true
) {
    fun sanitized(): DashboardStudioConfig {
        val cleanWidgets = widgets
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .map { item ->
                val validSize = if (item.size in item.type.supportedSizes) item.size else item.type.defaultSize
                item.copy(size = validSize)
            }
            .take(MAX_WIDGETS)
            .ifEmpty { DashboardStudioPresets.classicWidgets }
        val resolvedPreset = DashboardStudioOperations.matchingPresetId(cleanWidgets).key
        return copy(
            presetId = resolvedPreset,
            widgets = cleanWidgets
        )
    }

    companion object {
        const val MAX_WIDGETS = 12
    }
}

object DashboardStudioPresets {

    val minimalWidgets: List<DashboardStudioItem> = listOf(
        DashboardStudioItem("ds_min_clock", DashboardStudioWidgetType.CLOCK, DashboardWidgetSize.LARGE),
        DashboardStudioItem("ds_min_music", DashboardStudioWidgetType.MUSIC_PLAYER, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_min_shortcuts", DashboardStudioWidgetType.SHORTCUTS, DashboardWidgetSize.MEDIUM)
    )

    val classicWidgets: List<DashboardStudioItem> = listOf(
        DashboardStudioItem("ds_cls_clock", DashboardStudioWidgetType.CLOCK, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_cls_music", DashboardStudioWidgetType.MUSIC_PLAYER, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_cls_shortcuts", DashboardStudioWidgetType.SHORTCUTS, DashboardWidgetSize.WIDE),
        DashboardStudioItem("ds_cls_conn", DashboardStudioWidgetType.CONNECTIVITY, DashboardWidgetSize.SMALL)
    )

    val premiumWidgets: List<DashboardStudioItem> = listOf(
        DashboardStudioItem("ds_prm_clock", DashboardStudioWidgetType.CLOCK, DashboardWidgetSize.LARGE),
        DashboardStudioItem("ds_prm_music", DashboardStudioWidgetType.MUSIC_PLAYER, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_prm_vehicle", DashboardStudioWidgetType.VEHICLE_INFO, DashboardWidgetSize.SMALL),
        DashboardStudioItem("ds_prm_weather", DashboardStudioWidgetType.WEATHER, DashboardWidgetSize.SMALL),
        DashboardStudioItem("ds_prm_conn", DashboardStudioWidgetType.CONNECTIVITY, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_prm_shortcuts", DashboardStudioWidgetType.SHORTCUTS, DashboardWidgetSize.MEDIUM)
    )

    val informationWidgets: List<DashboardStudioItem> = listOf(
        DashboardStudioItem("ds_inf_clock", DashboardStudioWidgetType.CLOCK, DashboardWidgetSize.SMALL),
        DashboardStudioItem("ds_inf_weather", DashboardStudioWidgetType.WEATHER, DashboardWidgetSize.SMALL),
        DashboardStudioItem("ds_inf_vehicle", DashboardStudioWidgetType.VEHICLE_INFO, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_inf_music", DashboardStudioWidgetType.MUSIC_PLAYER, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_inf_conn", DashboardStudioWidgetType.CONNECTIVITY, DashboardWidgetSize.SMALL),
        DashboardStudioItem("ds_inf_mileage", DashboardStudioWidgetType.TRIP_MILEAGE, DashboardWidgetSize.SMALL),
        DashboardStudioItem("ds_inf_reminders", DashboardStudioWidgetType.REMINDERS, DashboardWidgetSize.MEDIUM),
        DashboardStudioItem("ds_inf_shortcuts", DashboardStudioWidgetType.SHORTCUTS, DashboardWidgetSize.MEDIUM)
    )

    val selectablePresets: List<DashboardStudioPreset> = listOf(
        DashboardStudioPreset(DashboardStudioPresetId.MINIMAL, minimalWidgets, compactDensity = false),
        DashboardStudioPreset(DashboardStudioPresetId.CLASSIC, classicWidgets, compactDensity = false),
        DashboardStudioPreset(DashboardStudioPresetId.PREMIUM, premiumWidgets, compactDensity = false),
        DashboardStudioPreset(DashboardStudioPresetId.INFORMATION, informationWidgets, compactDensity = true)
    )

    fun byId(id: DashboardStudioPresetId): DashboardStudioPreset =
        selectablePresets.firstOrNull { it.id == id } ?: selectablePresets[1]
}

@Immutable
data class PackedGridItem(
    val item: DashboardStudioItem,
    val effectiveColSpan: Int,
    val effectiveRowSpan: Int
)

@Immutable
data class PackedGridRow(
    val items: List<PackedGridItem>,
    val rowUnits: Int
)

/**
 * Pure operations & deterministic adaptive grid packer shared between the Live Preview
 * and the real Main Dashboard so edits match rendered output 1:1.
 */
object DashboardStudioOperations {

    fun defaultConfig(): DashboardStudioConfig = DashboardStudioConfig(
        isEnabled = false,
        presetId = DashboardStudioPresetId.CLASSIC.key,
        widgets = DashboardStudioPresets.classicWidgets,
        compactDensity = false,
        showWidgetTitles = true
    )

    fun restoreDefaultConfig(keepEnabled: Boolean): DashboardStudioConfig = DashboardStudioConfig(
        isEnabled = keepEnabled,
        presetId = DashboardStudioPresetId.CLASSIC.key,
        widgets = DashboardStudioPresets.classicWidgets,
        compactDensity = false,
        showWidgetTitles = true
    )

    fun applyPreset(config: DashboardStudioConfig, presetId: DashboardStudioPresetId): DashboardStudioConfig {
        if (presetId == DashboardStudioPresetId.CUSTOM) return config.sanitized()
        val preset = DashboardStudioPresets.byId(presetId)
        return config.copy(
            presetId = preset.id.key,
            widgets = preset.widgets,
            compactDensity = preset.compactDensity
        ).sanitized()
    }

    fun addWidget(
        config: DashboardStudioConfig,
        type: DashboardStudioWidgetType,
        size: DashboardWidgetSize = type.defaultSize
    ): DashboardStudioConfig {
        val clean = config.sanitized()
        if (clean.widgets.size >= DashboardStudioConfig.MAX_WIDGETS) return clean
        val validSize = if (size in type.supportedSizes) size else type.defaultSize
        val newItem = DashboardStudioItem(
            id = "ds_${type.key}_${UUID.randomUUID().toString().take(8)}",
            type = type,
            size = validSize
        )
        return clean.copy(widgets = clean.widgets + newItem).sanitized()
    }

    fun removeWidget(config: DashboardStudioConfig, widgetId: String): DashboardStudioConfig {
        val clean = config.sanitized()
        if (clean.widgets.size <= 1) return clean
        val updated = clean.widgets.filterNot { it.id == widgetId }
        if (updated.isEmpty()) return clean
        return clean.copy(widgets = updated).sanitized()
    }

    fun moveWidget(config: DashboardStudioConfig, widgetId: String, delta: Int): DashboardStudioConfig {
        val clean = config.sanitized()
        val list = clean.widgets.toMutableList()
        val idx = list.indexOfFirst { it.id == widgetId }
        if (idx < 0) return clean
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return clean
        val moved = list.removeAt(idx)
        list.add(target, moved)
        return clean.copy(widgets = list).sanitized()
    }

    fun resizeWidget(
        config: DashboardStudioConfig,
        widgetId: String,
        size: DashboardWidgetSize
    ): DashboardStudioConfig {
        val clean = config.sanitized()
        val updated = clean.widgets.map { item ->
            if (item.id == widgetId) {
                val valid = if (size in item.type.supportedSizes) size else item.type.defaultSize
                item.copy(size = valid)
            } else {
                item
            }
        }
        return clean.copy(widgets = updated).sanitized()
    }

    fun matchingPresetId(widgets: List<DashboardStudioItem>): DashboardStudioPresetId {
        val signature = widgets.map { it.type to it.size }
        val matched = DashboardStudioPresets.selectablePresets.firstOrNull { preset ->
            preset.widgets.map { it.type to it.size } == signature
        }
        return matched?.id ?: DashboardStudioPresetId.CUSTOM
    }

    /**
     * Resolves how many grid columns suit the current head-unit viewport width.
     * - >= 780.dp (1024x600, 1280x720, tablets): 4 columns
     * - >= 480.dp (compact landscape / split-pane): 2 columns
     * - < 480.dp (narrow portrait): 1 column
     */
    fun columnsForWidthDp(widthDp: Float): Int = when {
        widthDp >= 780f -> 4
        widthDp >= 480f -> 2
        else -> 1
    }

    /**
     * Packs widgets into balanced horizontal rows for any column count without dropping items.
     */
    fun packIntoRows(
        widgets: List<DashboardStudioItem>,
        maxColumns: Int
    ): List<PackedGridRow> {
        val cols = maxColumns.coerceAtLeast(1)
        if (widgets.isEmpty()) return emptyList()
        val rows = mutableListOf<PackedGridRow>()
        val currentRow = mutableListOf<PackedGridItem>()
        var usedCols = 0

        widgets.forEach { item ->
            val clampedCol = item.size.colSpan.coerceIn(1, cols)
            val clampedRow = if (cols == 1) 1 else item.size.rowSpan.coerceIn(1, 2)
            if (usedCols > 0 && usedCols + clampedCol > cols) {
                rows.add(
                    PackedGridRow(
                        items = currentRow.toList(),
                        rowUnits = currentRow.maxOfOrNull { it.effectiveRowSpan } ?: 1
                    )
                )
                currentRow.clear()
                usedCols = 0
            }
            currentRow.add(
                PackedGridItem(
                    item = item,
                    effectiveColSpan = clampedCol,
                    effectiveRowSpan = clampedRow
                )
            )
            usedCols += clampedCol
            if (usedCols >= cols) {
                rows.add(
                    PackedGridRow(
                        items = currentRow.toList(),
                        rowUnits = currentRow.maxOfOrNull { it.effectiveRowSpan } ?: 1
                    )
                )
                currentRow.clear()
                usedCols = 0
            }
        }
        if (currentRow.isNotEmpty()) {
            rows.add(
                PackedGridRow(
                    items = currentRow.toList(),
                    rowUnits = currentRow.maxOfOrNull { it.effectiveRowSpan } ?: 1
                )
            )
        }
        return rows
    }
}

object DashboardStudioCodec {

    fun encode(config: DashboardStudioConfig): String {
        val clean = config.sanitized()
        val widgetsArr = JSONArray().apply {
            clean.widgets.forEach { item ->
                put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("type", item.type.key)
                        put("size", item.size.key)
                    }
                )
            }
        }
        return JSONObject().apply {
            put("isEnabled", clean.isEnabled)
            put("presetId", clean.presetId)
            put("compactDensity", clean.compactDensity)
            put("showWidgetTitles", clean.showWidgetTitles)
            put("widgets", widgetsArr)
        }.toString()
    }

    fun decode(rawJson: String?): DashboardStudioConfig {
        if (rawJson.isNullOrBlank()) return DashboardStudioOperations.defaultConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("widgets")
            val parsedWidgets = buildList<DashboardStudioItem> {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val wObj = arr.optJSONObject(i) ?: continue
                        val type = DashboardStudioWidgetType.fromKey(wObj.optString("type")) ?: continue
                        val id = wObj.optString("id").ifBlank { "ds_${type.key}_$i" }
                        val size = DashboardWidgetSize.fromKey(wObj.optString("size"))
                        add(DashboardStudioItem(id = id, type = type, size = size))
                    }
                }
            }.ifEmpty { DashboardStudioPresets.classicWidgets }

            DashboardStudioConfig(
                isEnabled = obj.optBoolean("isEnabled", false),
                presetId = obj.optString("presetId").ifBlank { DashboardStudioPresetId.CLASSIC.key },
                widgets = parsedWidgets,
                compactDensity = obj.optBoolean("compactDensity", false),
                showWidgetTitles = obj.optBoolean("showWidgetTitles", true)
            ).sanitized()
        }.getOrDefault(DashboardStudioOperations.defaultConfig())
    }
}
