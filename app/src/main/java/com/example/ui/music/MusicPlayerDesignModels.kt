package com.example.ui.music

import androidx.compose.runtime.Immutable
import com.example.ui.widgets.ClockAccentChoice
import org.json.JSONArray
import org.json.JSONObject

/**
 * The 5 selectable visual deck designs in Music Player Studio.
 * Switching between designs changes ONLY rendering—never interrupts playback or resets position.
 */
enum class MusicPlayerDesign(
    val key: String,
    val displayName: String,
    val subtitle: String
) {
    PREMIUM_WAVEFORM(
        key = "premium_waveform",
        displayName = "Premium Waveform",
        subtitle = "Clean artwork with animated harmonic bars"
    ),
    ALBUM_FOCUS(
        key = "album_focus",
        displayName = "Album Focus",
        subtitle = "Large centered cover art with minimal chrome"
    ),
    VIOLET_GLASS(
        key = "violet_glass",
        displayName = "Violet Glass",
        subtitle = "Translucent tinted glass deck with luminous halo"
    ),
    MINIMAL_PLAYER(
        key = "minimal_player",
        displayName = "Minimal Player",
        subtitle = "Distraction-free road typography & bold controls"
    ),
    IMMERSIVE_PLAYER(
        key = "immersive_player",
        displayName = "Immersive Player",
        subtitle = "Edge-to-edge tinted backdrop & studio meters"
    );

    companion object {
        fun fromKey(key: String?): MusicPlayerDesign =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PREMIUM_WAVEFORM
    }
}

enum class MusicArtworkShape(val key: String, val label: String) {
    ROUNDED("rounded", "Rounded"),
    CIRCLE("circle", "Circle"),
    SQUARE("square", "Square");

    companion object {
        fun fromKey(key: String?): MusicArtworkShape =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ROUNDED
    }
}

enum class MusicBackgroundStyle(val key: String, val label: String) {
    THEME_DEFAULT("theme_default", "Theme"),
    GLASS("glass", "Glass"),
    SOLID_DARK("solid_dark", "Obsidian"),
    ACCENT_TINT("accent_tint", "Tinted");

    companion object {
        fun fromKey(key: String?): MusicBackgroundStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: THEME_DEFAULT
    }
}

enum class MusicControlLayout(val key: String, val label: String) {
    CENTERED("centered", "Centered"),
    SPLIT("split", "Split"),
    COMPACT_ROW("compact_row", "Compact");

    companion object {
        fun fromKey(key: String?): MusicControlLayout =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CENTERED
    }
}

enum class MusicProgressStyle(val key: String, val label: String) {
    LINEAR("linear", "Linear"),
    CIRCULAR("circular", "Circular"),
    BOTH("both", "Both");

    companion object {
        fun fromKey(key: String?): MusicProgressStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: LINEAR
    }
}

@Immutable
data class MusicPlayerPreset(
    val name: String,
    val design: MusicPlayerDesign,
    val showWaveform: Boolean = true,
    val accentGlow: Boolean = true,
    val compactControls: Boolean = false
)

@Immutable
data class MusicPlayerCustomization(
    val selectedDesign: MusicPlayerDesign = MusicPlayerDesign.PREMIUM_WAVEFORM,
    val showWaveform: Boolean = true,
    val accentGlow: Boolean = true,
    val compactControls: Boolean = false,
    val artworkShape: MusicArtworkShape = MusicArtworkShape.ROUNDED,
    val artworkSizePercent: Int = 100,
    val backgroundStyle: MusicBackgroundStyle = MusicBackgroundStyle.THEME_DEFAULT,
    val controlLayout: MusicControlLayout = MusicControlLayout.CENTERED,
    val progressStyle: MusicProgressStyle = MusicProgressStyle.LINEAR,
    val showLyricsPreview: Boolean = false,
    val accentColorChoice: ClockAccentChoice = ClockAccentChoice.THEME_ACCENT,
    val showMetadata: Boolean = true,
    val animationIntensity: Int = 80,
    val savedPresets: List<MusicPlayerPreset> = emptyList()
) {
    fun sanitized(): MusicPlayerCustomization = copy(
        artworkSizePercent = artworkSizePercent.coerceIn(75, 125),
        animationIntensity = animationIntensity.coerceIn(0, 100)
    )
}

object MusicPlayerStyleCodec {

    fun encode(config: MusicPlayerCustomization): String {
        val c = config.sanitized()
        val presetsArr = JSONArray()
        c.savedPresets.take(12).forEach { p ->
            presetsArr.put(
                JSONObject().apply {
                    put("name", p.name.trim().take(32))
                    put("design", p.design.key)
                    put("waveform", p.showWaveform)
                    put("glow", p.accentGlow)
                    put("compact", p.compactControls)
                }
            )
        }
        return JSONObject().apply {
            put("design", c.selectedDesign.key)
            put("waveform", c.showWaveform)
            put("glow", c.accentGlow)
            put("compact", c.compactControls)
            put("artworkShape", c.artworkShape.key)
            put("artworkSizePct", c.artworkSizePercent)
            put("bgStyle", c.backgroundStyle.key)
            put("controlLayout", c.controlLayout.key)
            put("progressStyle", c.progressStyle.key)
            put("showLyrics", c.showLyricsPreview)
            put("accentColor", c.accentColorChoice.key)
            put("showMetadata", c.showMetadata)
            put("animIntensity", c.animationIntensity)
            put("presets", presetsArr)
        }.toString()
    }

    fun decode(rawJson: String?): MusicPlayerCustomization {
        if (rawJson.isNullOrBlank()) return MusicPlayerCustomization()
        return runCatching {
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("presets")
            val presets = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        val name = p.optString("name").trim()
                        if (name.isBlank()) continue
                        add(
                            MusicPlayerPreset(
                                name = name.take(32),
                                design = MusicPlayerDesign.fromKey(p.optString("design")),
                                showWaveform = p.optBoolean("waveform", true),
                                accentGlow = p.optBoolean("glow", true),
                                compactControls = p.optBoolean("compact", false)
                            )
                        )
                    }
                }
            }
            MusicPlayerCustomization(
                selectedDesign = MusicPlayerDesign.fromKey(obj.optString("design")),
                showWaveform = obj.optBoolean("waveform", true),
                accentGlow = obj.optBoolean("glow", true),
                compactControls = obj.optBoolean("compact", false),
                artworkShape = MusicArtworkShape.fromKey(obj.optString("artworkShape")),
                artworkSizePercent = obj.optInt("artworkSizePct", 100),
                backgroundStyle = MusicBackgroundStyle.fromKey(obj.optString("bgStyle")),
                controlLayout = MusicControlLayout.fromKey(obj.optString("controlLayout")),
                progressStyle = MusicProgressStyle.fromKey(obj.optString("progressStyle")),
                showLyricsPreview = obj.optBoolean("showLyrics", false),
                accentColorChoice = ClockAccentChoice.fromKey(obj.optString("accentColor")),
                showMetadata = obj.optBoolean("showMetadata", true),
                animationIntensity = obj.optInt("animIntensity", 80),
                savedPresets = presets
            ).sanitized()
        }.getOrDefault(MusicPlayerCustomization())
    }
}
