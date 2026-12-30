package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.LauncherPreferences
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeGalleryCatalog
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.ThemeGalleryCategory
import com.example.ui.theme.ThemeGalleryScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class ThemeGalleryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogIncludesEveryRealThemeAndObsidianCobaltFeatured() {
        val all = AutoDeckThemeGalleryCatalog.allItems
        assertEquals(AutoDeckThemeId.entries.size, all.size)
        assertEquals(AutoDeckThemeId.entries.toSet(), all.map { it.themeId }.toSet())

        val obsidian = all.first { it.themeId == AutoDeckThemeId.OBSIDIAN_COBALT }
        assertTrue(obsidian.isFeaturedObsidian)
        assertTrue(!obsidian.isDayTheme)
    }

    @Test
    fun dayNightAndSeasonalFilteringAndSuggestionsWork() {
        val dayItems = AutoDeckThemeGalleryCatalog.filter(ThemeGalleryCategory.DAY)
        assertTrue(dayItems.any { it.themeId == AutoDeckThemeId.WHITE_MODE })
        assertTrue(dayItems.any { it.themeId == AutoDeckThemeId.BEIGE })
        assertTrue(dayItems.all { it.isDayTheme })

        val nightItems = AutoDeckThemeGalleryCatalog.filter(ThemeGalleryCategory.NIGHT)
        assertTrue(nightItems.any { it.themeId == AutoDeckThemeId.OBSIDIAN_COBALT })
        assertTrue(nightItems.all { !it.isDayTheme })

        val seasonalItems = AutoDeckThemeGalleryCatalog.filter(ThemeGalleryCategory.SEASONAL)
        assertEquals(
            setOf(
                AutoDeckThemeId.DIWALI,
                AutoDeckThemeId.CHRISTMAS,
                AutoDeckThemeId.HALLOWEEN,
                AutoDeckThemeId.SPIDER_MAN
            ),
            seasonalItems.map { it.themeId }.toSet()
        )

        val decemberSuggestion = AutoDeckThemeGalleryCatalog.activeSeasonalSuggestion(12)
        assertNotNull(decemberSuggestion)
        assertEquals(AutoDeckThemeId.CHRISTMAS, decemberSuggestion?.themeId)

        val novemberSuggestion = AutoDeckThemeGalleryCatalog.activeSeasonalSuggestion(11)
        assertEquals(AutoDeckThemeId.DIWALI, novemberSuggestion?.themeId)

        assertNull(AutoDeckThemeGalleryCatalog.activeSeasonalSuggestion(5))
    }

    @Test
    fun toggleDayNightHonorsPreferredDayAndNightThemesWithSafeFallbacks() {
        // Dark -> preferred light (Beige)
        assertEquals(
            AutoDeckThemeId.BEIGE,
            AutoDeckThemeEngine.toggleDayNightTheme(
                currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                preferredNightTheme = AutoDeckThemeId.MIDNIGHT_BLUE,
                preferredDayTheme = AutoDeckThemeId.BEIGE
            )
        )
        // Light -> preferred dark (Midnight Blue)
        assertEquals(
            AutoDeckThemeId.MIDNIGHT_BLUE,
            AutoDeckThemeEngine.toggleDayNightTheme(
                currentThemeId = AutoDeckThemeId.BEIGE,
                preferredNightTheme = AutoDeckThemeId.MIDNIGHT_BLUE,
                preferredDayTheme = AutoDeckThemeId.BEIGE
            )
        )
        // Guardrail: passing light as night falls back to Obsidian Cobalt
        assertEquals(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeEngine.toggleDayNightTheme(
                currentThemeId = AutoDeckThemeId.WHITE_MODE,
                preferredNightTheme = AutoDeckThemeId.BEIGE,
                preferredDayTheme = AutoDeckThemeId.WHITE_MODE
            )
        )
        // Guardrail: passing dark as day falls back to White Mode
        assertEquals(
            AutoDeckThemeId.WHITE_MODE,
            AutoDeckThemeEngine.toggleDayNightTheme(
                currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                preferredNightTheme = AutoDeckThemeId.OBSIDIAN_COBALT,
                preferredDayTheme = AutoDeckThemeId.MIDNIGHT_BLUE
            )
        )
    }

    @Test
    fun allBuiltInThemePalettesPassWcagReadabilityCheck() {
        AutoDeckThemeId.entries
            .filter { it != AutoDeckThemeId.CUSTOM }
            .forEach { themeId ->
                val palette = AutoDeckThemeEngine.resolvePalette(themeId)
                assertTrue(
                    "Theme ${themeId.displayName} failed WCAG contrast check: ${AutoDeckThemeGalleryCatalog.contrastRatioLabel(palette)}",
                    AutoDeckThemeGalleryCatalog.isWcagReadable(palette)
                )
            }
    }

    @Test
    fun galleryUiPreviewsFiltersAppliesObsidianAndSetsNightDefault() {
        var appliedTheme: AutoDeckThemeId? = null
        var appliedAutoIcons: Boolean? = null
        var savedNightTheme: AutoDeckThemeId? = null
        var savedNightIsDay: Boolean? = null
        var toggledDayNight = false

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    ThemeGalleryScreen(
                        preferences = LauncherPreferences(themeId = AutoDeckThemeId.ORIGINAL_PURPLE),
                        onApplyTheme = { id, autoIcons ->
                            appliedTheme = id
                            appliedAutoIcons = autoIcons
                        },
                        onApplyCustomTheme = {},
                        onToggleAutoCoordinateIcons = {},
                        onSetPreferredDayNightTheme = { id, isDay ->
                            savedNightTheme = id
                            savedNightIsDay = isDay
                        },
                        onToggleDayNightNow = { toggledDayNight = true },
                        onOpenAmbientStudio = {},
                        onBack = {},
                        currentMonthOneBased = 12
                    )
                }
            }
        }

        composeRule.onNodeWithTag("theme_gallery_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_gallery_seasonal_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_gallery_live_preview").assertIsDisplayed()

        // Filter Night and select Obsidian Cobalt
        composeRule.onNodeWithTag("theme_gallery_filter_night").performClick()
        composeRule.onNodeWithTag("theme_gallery_card_obsidian_cobalt").performScrollTo().performClick()
        composeRule.onNodeWithTag("theme_gallery_inspector_title")
            .assertTextContains("Obsidian Cobalt")

        // Apply Obsidian Cobalt
        composeRule.onNodeWithTag("theme_gallery_apply_button").performScrollTo().performClick()
        assertEquals(AutoDeckThemeId.OBSIDIAN_COBALT, appliedTheme)
        assertEquals(true, appliedAutoIcons)

        // Toggle day/night button
        composeRule.onNodeWithTag("theme_gallery_day_night_toggle").performClick()
        assertTrue(toggledDayNight)

        // Preview seasonal Christmas banner, verify Set as Night works
        composeRule.onNodeWithTag("theme_gallery_preview_seasonal_button").performClick()
        composeRule.onNodeWithTag("theme_gallery_inspector_title")
            .assertTextContains("Christmas Theme")
        composeRule.onNodeWithTag("theme_gallery_set_day_night_button").performScrollTo().performClick()
        assertEquals(AutoDeckThemeId.CHRISTMAS, savedNightTheme)
        assertEquals(false, savedNightIsDay)
    }
}
