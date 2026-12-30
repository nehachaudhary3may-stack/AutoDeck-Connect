package com.example.ui.theme

import java.util.Calendar
import java.util.Locale

enum class ThemeGalleryCategory(val key: String, val label: String) {
    ALL("all", "All"),
    DAY("day", "Day"),
    NIGHT("night", "Night"),
    PERMANENT("permanent", "Core"),
    SEASONAL("seasonal", "Seasonal")
}

data class ThemeGalleryItem(
    val themeId: AutoDeckThemeId,
    val isDayTheme: Boolean,
    val isFeaturedObsidian: Boolean = false,
    val seasonLabel: String = "",
    val activeMonths: Set<Int> = emptySet(),
    val suggestedIconPack: String
) {
    val isSeasonalOrSpecial: Boolean get() = themeId.isSpecialEdition

    fun isInSeason(monthOneBased: Int): Boolean =
        activeMonths.isNotEmpty() && monthOneBased in activeMonths
}

object AutoDeckThemeGalleryCatalog {

    val allItems: List<ThemeGalleryItem> by lazy {
        AutoDeckThemeId.entries.map { id ->
            val palette = AutoDeckThemeEngine.resolvePalette(id)
            val (seasonLabel, activeMonths) = when (id) {
                AutoDeckThemeId.DIWALI -> "Festival • Oct–Nov" to setOf(10, 11)
                AutoDeckThemeId.CHRISTMAS -> "Winter • Dec" to setOf(12)
                AutoDeckThemeId.HALLOWEEN -> "Autumn • Oct" to setOf(10)
                AutoDeckThemeId.SPIDER_MAN -> "Special Edition" to emptySet()
                else -> "" to emptySet()
            }
            ThemeGalleryItem(
                themeId = id,
                isDayTheme = palette.isLightTheme,
                isFeaturedObsidian = id == AutoDeckThemeId.OBSIDIAN_COBALT,
                seasonLabel = seasonLabel,
                activeMonths = activeMonths,
                suggestedIconPack = AutoDeckThemeEngine.suggestedIconPackLabel(id)
            )
        }
    }

    fun filter(
        category: ThemeGalleryCategory,
        customColors: CustomThemeColors = CustomThemeColors()
    ): List<ThemeGalleryItem> {
        val items = allItems.map { item ->
            if (item.themeId == AutoDeckThemeId.CUSTOM) {
                item.copy(isDayTheme = AutoDeckThemeEngine.resolvePalette(item.themeId, customColors).isLightTheme)
            } else {
                item
            }
        }
        return when (category) {
            ThemeGalleryCategory.ALL -> items
            ThemeGalleryCategory.DAY -> items.filter { it.isDayTheme }
            ThemeGalleryCategory.NIGHT -> items.filter { !it.isDayTheme }
            ThemeGalleryCategory.PERMANENT -> items.filter { !it.isSeasonalOrSpecial }
            ThemeGalleryCategory.SEASONAL -> items.filter { it.isSeasonalOrSpecial }
        }
    }

    fun currentMonthOneBased(): Int = Calendar.getInstance().get(Calendar.MONTH) + 1

    fun activeSeasonalSuggestion(monthOneBased: Int = currentMonthOneBased()): ThemeGalleryItem? =
        allItems.firstOrNull { it.isInSeason(monthOneBased) }

    fun countFor(
        category: ThemeGalleryCategory,
        customColors: CustomThemeColors = CustomThemeColors()
    ): Int = filter(category, customColors).size

    fun contrastRatioLabel(palette: AutoDeckPalette): String {
        val ratio = AutoDeckThemeEngine.contrastRatio(palette.textPrimary, palette.panelMid)
        return String.format(Locale.US, "%.1f:1", ratio)
    }

    fun isWcagReadable(palette: AutoDeckPalette): Boolean =
        AutoDeckThemeEngine.contrastRatio(palette.textPrimary, palette.panelMid) >= 4.5f
}
