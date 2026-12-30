package com.example.ui.dashboard

import androidx.compose.runtime.Immutable

enum class DashboardLayoutPresetId(val key: String, val label: String) {
    CLASSIC("classic", "Classic"),
    MINIMAL("minimal", "Minimal"),
    MEDIA_FOCUS("media_focus", "Media Focus"),
    VEHICLE_FOCUS("vehicle_focus", "Vehicle Focus"),
    COMPACT_ALL("compact_all", "Compact Balanced"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromKey(key: String?): DashboardLayoutPresetId =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

@Immutable
data class DashboardLayoutPreset(
    val id: DashboardLayoutPresetId,
    val title: String,
    val subtitle: String,
    val description: String,
    val config: HomePage1LayoutConfig
)

/**
 * Curated OEM dashboard layouts backed directly by [HomePage1LayoutConfig] so every
 * preset, reorder, resize, and visibility change preserves all existing dashboard functions
 * and widgets while persisting across restarts.
 */
object DashboardLayoutPresets {

    val all: List<DashboardLayoutPreset> = listOf(
        DashboardLayoutPreset(
            id = DashboardLayoutPresetId.CLASSIC,
            title = "Classic",
            subtitle = "Balanced 5-card OEM cockpit",
            description = "Standard Auto Clock ↔ Music widget with Android Auto, CarPlay, Radio, and Phone side-by-side.",
            config = HomePage1LayoutConfig(
                cardOrder = HomePage1CardId.defaultOrder,
                hiddenCards = emptySet(),
                primaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
                primaryWidgetSize = HomePrimaryWidgetSize.STANDARD,
                presetKey = DashboardLayoutPresetId.CLASSIC.key
            )
        ),
        DashboardLayoutPreset(
            id = DashboardLayoutPresetId.MINIMAL,
            title = "Minimal",
            subtitle = "Calm, distraction-free drive",
            description = "Wide analog clock with only Radio and Phone shortcuts visible for uncluttered night or highway driving.",
            config = HomePage1LayoutConfig(
                cardOrder = listOf(
                    HomePage1CardId.PRIMARY_WIDGET,
                    HomePage1CardId.RADIO,
                    HomePage1CardId.PHONE,
                    HomePage1CardId.ANDROID_AUTO,
                    HomePage1CardId.APPLE_CARPLAY
                ),
                hiddenCards = setOf(HomePage1CardId.ANDROID_AUTO, HomePage1CardId.APPLE_CARPLAY),
                primaryWidgetMode = HomePrimaryWidgetMode.CLOCK_ONLY,
                primaryWidgetSize = HomePrimaryWidgetSize.WIDE,
                presetKey = DashboardLayoutPresetId.MINIMAL.key
            )
        ),
        DashboardLayoutPreset(
            id = DashboardLayoutPresetId.MEDIA_FOCUS,
            title = "Media Focus",
            subtitle = "Expanded music & audio deck",
            description = "Wide dedicated Music Player with Radio immediately beside it, keeping CarPlay, Android Auto, and Phone one tap away.",
            config = HomePage1LayoutConfig(
                cardOrder = listOf(
                    HomePage1CardId.PRIMARY_WIDGET,
                    HomePage1CardId.RADIO,
                    HomePage1CardId.ANDROID_AUTO,
                    HomePage1CardId.APPLE_CARPLAY,
                    HomePage1CardId.PHONE
                ),
                hiddenCards = emptySet(),
                primaryWidgetMode = HomePrimaryWidgetMode.MUSIC_ONLY,
                primaryWidgetSize = HomePrimaryWidgetSize.WIDE,
                presetKey = DashboardLayoutPresetId.MEDIA_FOCUS.key
            )
        ),
        DashboardLayoutPreset(
            id = DashboardLayoutPresetId.VEHICLE_FOCUS,
            title = "Vehicle Focus",
            subtitle = "Projection & calling front-and-centre",
            description = "Places Android Auto, Apple CarPlay, and Phone first with a compact Clock / Music card for quick navigation and calls.",
            config = HomePage1LayoutConfig(
                cardOrder = listOf(
                    HomePage1CardId.ANDROID_AUTO,
                    HomePage1CardId.APPLE_CARPLAY,
                    HomePage1CardId.PHONE,
                    HomePage1CardId.PRIMARY_WIDGET,
                    HomePage1CardId.RADIO
                ),
                hiddenCards = emptySet(),
                primaryWidgetMode = HomePrimaryWidgetMode.CLOCK_ONLY,
                primaryWidgetSize = HomePrimaryWidgetSize.COMPACT,
                presetKey = DashboardLayoutPresetId.VEHICLE_FOCUS.key
            )
        ),
        DashboardLayoutPreset(
            id = DashboardLayoutPresetId.COMPACT_ALL,
            title = "Compact Balanced",
            subtitle = "Even spacing for all 5 cards",
            description = "Compact primary widget gives Android Auto, CarPlay, Radio, and Phone extra touch room on smaller head units.",
            config = HomePage1LayoutConfig(
                cardOrder = HomePage1CardId.defaultOrder,
                hiddenCards = emptySet(),
                primaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
                primaryWidgetSize = HomePrimaryWidgetSize.COMPACT,
                presetKey = DashboardLayoutPresetId.COMPACT_ALL.key
            )
        )
    )

    fun moveCard(config: HomePage1LayoutConfig, cardId: HomePage1CardId, delta: Int): HomePage1LayoutConfig {
        val clean = config.sanitized()
        val list = clean.cardOrder.toMutableList()
        val index = list.indexOf(cardId)
        if (index < 0) return clean
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return clean
        val moved = list.removeAt(index)
        list.add(target, moved)
        return clean.copy(cardOrder = list, presetKey = DashboardLayoutPresetId.CUSTOM.key).sanitized()
    }

    fun toggleCardVisibility(config: HomePage1LayoutConfig, cardId: HomePage1CardId): HomePage1LayoutConfig {
        if (!cardId.canRemove) return config.sanitized()
        val clean = config.sanitized()
        val nextHidden = if (cardId in clean.hiddenCards) {
            clean.hiddenCards - cardId
        } else {
            clean.hiddenCards + cardId
        }
        return clean.copy(hiddenCards = nextHidden, presetKey = DashboardLayoutPresetId.CUSTOM.key).sanitized()
    }

    fun setPrimaryMode(config: HomePage1LayoutConfig, mode: HomePrimaryWidgetMode): HomePage1LayoutConfig =
        config.sanitized().copy(primaryWidgetMode = mode, presetKey = matchingPresetKey(
            config.sanitized().copy(primaryWidgetMode = mode)
        ))

    fun setPrimarySize(config: HomePage1LayoutConfig, size: HomePrimaryWidgetSize): HomePage1LayoutConfig =
        config.sanitized().copy(primaryWidgetSize = size, presetKey = matchingPresetKey(
            config.sanitized().copy(primaryWidgetSize = size)
        ))

    fun matchingPresetId(config: HomePage1LayoutConfig): DashboardLayoutPresetId {
        val clean = config.sanitized()
        val matched = all.firstOrNull { preset ->
            preset.config.cardOrder == clean.cardOrder &&
                preset.config.hiddenCards == clean.hiddenCards &&
                preset.config.primaryWidgetMode == clean.primaryWidgetMode &&
                preset.config.primaryWidgetSize == clean.primaryWidgetSize
        }
        return matched?.id ?: DashboardLayoutPresetId.CUSTOM
    }

    private fun matchingPresetKey(config: HomePage1LayoutConfig): String =
        matchingPresetId(config).key
}
