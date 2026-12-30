package com.example.ui.dashboard

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cards displayed on the first Main Dashboard home screen (Page 1).
 * Persisted order lets Edit Layout drag/reorder cards and restore them across restarts.
 */
enum class HomePage1CardId(
    val key: String,
    val displayName: String,
    val canRemove: Boolean
) {
    PRIMARY_WIDGET("primary_widget", "Clock / Music Widget", canRemove = false),
    ANDROID_AUTO("android_auto", "Android Auto", canRemove = true),
    APPLE_CARPLAY("apple_carplay", "Apple CarPlay", canRemove = true),
    RADIO("radio", "Radio", canRemove = true),
    PHONE("phone", "Phone", canRemove = true);

    companion object {
        val defaultOrder: List<HomePage1CardId> = listOf(
            PRIMARY_WIDGET,
            ANDROID_AUTO,
            APPLE_CARPLAY,
            RADIO,
            PHONE
        )

        fun fromKey(key: String?): HomePage1CardId? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class HomePrimaryWidgetMode(val key: String, val label: String) {
    AUTO_CLOCK_MUSIC("auto_clock_music", "Auto Clock ↔ Music"),
    CLOCK_ONLY("clock_only", "Analog Clock"),
    MUSIC_ONLY("music_only", "Music Player");

    companion object {
        fun fromKey(key: String?): HomePrimaryWidgetMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTO_CLOCK_MUSIC
    }
}

enum class HomePrimaryWidgetSize(val key: String, val label: String, val weight: Float) {
    COMPACT("compact", "Compact", 0.26f),
    STANDARD("standard", "Standard", 0.32f),
    WIDE("wide", "Wide", 0.40f);

    fun next(): HomePrimaryWidgetSize = when (this) {
        COMPACT -> STANDARD
        STANDARD -> WIDE
        WIDE -> COMPACT
    }

    companion object {
        fun fromKey(key: String?): HomePrimaryWidgetSize =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: STANDARD
    }
}

@Immutable
data class HomePage1LayoutConfig(
    val cardOrder: List<HomePage1CardId> = HomePage1CardId.defaultOrder,
    val hiddenCards: Set<HomePage1CardId> = emptySet(),
    val primaryWidgetMode: HomePrimaryWidgetMode = HomePrimaryWidgetMode.AUTO_CLOCK_MUSIC,
    val primaryWidgetSize: HomePrimaryWidgetSize = HomePrimaryWidgetSize.STANDARD,
    val presetKey: String = "classic"
) {
    fun visibleCards(): List<HomePage1CardId> =
        sanitized().cardOrder.filterNot { it in hiddenCards && it.canRemove }

    fun sanitized(): HomePage1LayoutConfig {
        val deduped = cardOrder.distinct().toMutableList()
        HomePage1CardId.defaultOrder.forEach { card ->
            if (card !in deduped) deduped.add(card)
        }
        val cleanHidden = hiddenCards.filter { it.canRemove }.toSet()
        return copy(
            cardOrder = deduped,
            hiddenCards = cleanHidden,
            presetKey = presetKey.ifBlank { "classic" }
        )
    }
}

object HomePage1LayoutCodec {

    fun encode(config: HomePage1LayoutConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("order", JSONArray().apply { clean.cardOrder.forEach { put(it.key) } })
            put("hidden", JSONArray().apply { clean.hiddenCards.forEach { put(it.key) } })
            put("primaryMode", clean.primaryWidgetMode.key)
            put("primarySize", clean.primaryWidgetSize.key)
            put("presetKey", clean.presetKey)
        }.toString()
    }

    fun decode(rawJson: String?): HomePage1LayoutConfig {
        if (rawJson.isNullOrBlank()) return HomePage1LayoutConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            val orderArr = obj.optJSONArray("order")
            val parsedOrder = buildList {
                if (orderArr != null) {
                    for (i in 0 until orderArr.length()) {
                        HomePage1CardId.fromKey(orderArr.optString(i))?.let { add(it) }
                    }
                }
            }.ifEmpty { HomePage1CardId.defaultOrder }

            val hiddenArr = obj.optJSONArray("hidden")
            val parsedHidden = buildSet {
                if (hiddenArr != null) {
                    for (i in 0 until hiddenArr.length()) {
                        HomePage1CardId.fromKey(hiddenArr.optString(i))?.let {
                            if (it.canRemove) add(it)
                        }
                    }
                }
            }

            HomePage1LayoutConfig(
                cardOrder = parsedOrder,
                hiddenCards = parsedHidden,
                primaryWidgetMode = HomePrimaryWidgetMode.fromKey(obj.optString("primaryMode")),
                primaryWidgetSize = HomePrimaryWidgetSize.fromKey(obj.optString("primarySize")),
                presetKey = obj.optString("presetKey").ifBlank { "classic" }
            ).sanitized()
        }.getOrDefault(HomePage1LayoutConfig())
    }
}
