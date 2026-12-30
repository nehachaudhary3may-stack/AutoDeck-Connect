package com.example

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import com.example.notifications.SmartNotificationEngine
import com.example.notifications.SmartNotificationItem
import com.example.ui.icons.AutoDeckIconPackEngine
import com.example.ui.icons.IconFrameMotif
import com.example.ui.theme.AutoDeckIconPackConfig
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.ui.theme.ThemeDecorativeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ThemeAndNotificationTest {

    @Test
    fun allTenThemesResolveWithReadableContrast() {
        assertEquals(13, AutoDeckThemeId.entries.size)
        assertEquals(9, AutoDeckThemeId.permanentThemes.size)
        assertEquals(4, AutoDeckThemeId.specialEditionThemes.size)

        AutoDeckThemeId.entries.forEach { themeId ->
            val palette = AutoDeckThemeEngine.resolvePalette(themeId)
            assertEquals(themeId, palette.id)

            val panelContrast = AutoDeckThemeEngine.contrastRatio(palette.textPrimary, palette.panelMid)
            assertTrue(
                "Theme ${themeId.displayName} textPrimary/panelMid contrast $panelContrast should be >= 4.2",
                panelContrast >= 4.2f
            )

            val notifContrast = AutoDeckThemeEngine.contrastRatio(
                palette.notificationTextPrimary,
                palette.notificationPanelBg
            )
            assertTrue(
                "Theme ${themeId.displayName} notification contrast $notifContrast should be >= 4.2",
                notifContrast >= 4.2f
            )
        }
    }

    @Test
    fun defaultThemeIsOriginalPurpleAndBeigeIsLightTheme() {
        assertEquals(AutoDeckThemeId.ORIGINAL_PURPLE, AutoDeckThemeId.fromKey(null))
        assertEquals(AutoDeckThemeId.ORIGINAL_PURPLE, AutoDeckThemeId.fromKey("unknown_key"))

        val defaultPalette = AutoDeckThemeEngine.defaultPalette()
        assertEquals(AutoDeckThemeId.ORIGINAL_PURPLE, defaultPalette.id)
        assertFalse(defaultPalette.isLightTheme)
        assertEquals(ThemeDecorativeStyle.NONE, defaultPalette.decorativeStyle)

        val beigePalette = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.BEIGE)
        assertTrue(beigePalette.isLightTheme)
        assertEquals(ThemeDecorativeStyle.NONE, beigePalette.decorativeStyle)

        val spiderPalette = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.SPIDER_MAN)
        assertEquals(ThemeDecorativeStyle.SPIDER_WEB, spiderPalette.decorativeStyle)
    }

    @Test
    fun customThemeAutoFixAndBuilderEnforceReadableContrast() {
        // Deliberately illegible dark text on dark card
        val poorCustom = CustomThemeColors(
            backgroundArgb = 0xFF101018L,
            cardArgb = 0xFF181822L,
            accentArgb = 0xFF20202AL,
            buttonArgb = 0xFF181822L,
            textArgb = 0xFF1A1A24L,
            iconArgb = 0xFF1A1A24L,
            notificationPanelArgb = 0xFF161620L
        )

        val resolved = AutoDeckThemeEngine.buildCustomPalette(poorCustom)
        val builtContrast = AutoDeckThemeEngine.contrastRatio(resolved.textPrimary, resolved.panelMid)
        assertTrue("Built custom theme should auto-protect contrast, got $builtContrast", builtContrast >= 4.2f)

        val fixed = AutoDeckThemeEngine.autoFixCustomContrast(poorCustom)
        val fixedContrast = AutoDeckThemeEngine.contrastRatio(fixed.textColor, fixed.cardColor)
        assertTrue("Auto-fixed custom text contrast should be >= 5.0, got $fixedContrast", fixedContrast >= 5.0f)

        val fixedAccentContrast = AutoDeckThemeEngine.contrastRatio(fixed.accentColor, fixed.cardColor)
        assertTrue("Auto-fixed accent contrast should be >= 3.2, got $fixedAccentContrast", fixedAccentContrast >= 3.2f)
    }

    @Test
    fun recommendedIconStylesCoordinateWithThemes() {
        assertEquals(11, AutoDeckIconStyle.entries.size)
        assertEquals(AutoDeckIconStyle.OUTLINE_MINIMAL, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.WHITE_MODE))
        assertEquals(AutoDeckIconStyle.FILLED_SOLID, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.VIOLET_MODE))
        assertEquals(AutoDeckIconStyle.ORIGINAL, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.ORIGINAL_PURPLE))
        assertEquals(AutoDeckIconStyle.MINIMAL_MONOCHROME, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.GRAPHITE_BLACK))
        assertEquals(AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.MIDNIGHT_BLUE))
        assertEquals(AutoDeckIconStyle.PREMIUM_GOLD_WHITE, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.BURGUNDY))
        assertEquals(AutoDeckIconStyle.BEIGE_PREMIUM, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.BEIGE))
        assertEquals(AutoDeckIconStyle.FESTIVAL_THEMED, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.DIWALI))
        assertEquals(AutoDeckIconStyle.FESTIVAL_THEMED, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.CHRISTMAS))
        assertEquals(AutoDeckIconStyle.FESTIVAL_THEMED, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.HALLOWEEN))
        assertEquals(AutoDeckIconStyle.SPIDER_MAN, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.SPIDER_MAN))

        assertTrue(AutoDeckThemeEngine.suggestedIconPackLabel(AutoDeckThemeId.DIWALI).contains("Diwali"))
        assertTrue(AutoDeckThemeEngine.suggestedIconPackLabel(AutoDeckThemeId.CHRISTMAS).contains("Christmas"))
        assertTrue(AutoDeckThemeEngine.suggestedIconPackLabel(AutoDeckThemeId.HALLOWEEN).contains("Halloween"))
        assertEquals("Spider-Man-Inspired", AutoDeckThemeEngine.suggestedIconPackLabel(AutoDeckThemeId.SPIDER_MAN))
    }

    @Test
    fun iconPackEngineResolvesAllEightStylesShapesAndFestivalMotifs() {
        val defaultPalette = AutoDeckThemeEngine.defaultPalette()

        // Original Icons preserve unmodified artwork and ignore shape overrides
        val originalSpec = AutoDeckIconPackEngine.resolveFrameSpec(
            iconStyle = AutoDeckIconStyle.ORIGINAL,
            palette = defaultPalette,
            shapePreset = IconShapePreset.CIRCLE
        )
        assertEquals(0.dp, originalSpec.borderWidth)
        assertEquals(0.dp, originalSpec.innerPadding)
        assertNull(originalSpec.colorFilter)
        assertFalse(originalSpec.isCircular)
        assertFalse(AutoDeckIconPackConfig(style = AutoDeckIconStyle.ORIGINAL).supportsCustomShape)

        // Minimal, Premium Gold, Midnight Blue, Beige Premium apply balanced color filters & frames
        listOf(
            AutoDeckIconStyle.MINIMAL_MONOCHROME,
            AutoDeckIconStyle.PREMIUM_GOLD_WHITE,
            AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE,
            AutoDeckIconStyle.BEIGE_PREMIUM
        ).forEach { styledPack ->
            val spec = AutoDeckIconPackEngine.resolveFrameSpec(styledPack, defaultPalette)
            assertTrue("${styledPack.displayName} should have a frame border", spec.borderWidth > 0.dp)
            assertNotNull("${styledPack.displayName} should apply a color filter", spec.colorFilter)
        }

        // Rounded Icons use uniform rounded-square frames by default and support Circle override
        val roundedDefault = AutoDeckIconPackEngine.resolveFrameSpec(
            AutoDeckIconStyle.ROUNDED,
            defaultPalette,
            IconShapePreset.THEME_DEFAULT
        )
        assertFalse(roundedDefault.isCircular)
        assertTrue(roundedDefault.borderWidth > 0.dp)

        val roundedCircle = AutoDeckIconPackEngine.resolveFrameSpec(
            AutoDeckIconStyle.ROUNDED,
            defaultPalette,
            IconShapePreset.CIRCLE
        )
        assertTrue(roundedCircle.isCircular)
        assertEquals(CircleShape, roundedCircle.shape)

        // Festival Icons coordinate motifs with Diwali, Christmas, and Halloween
        assertEquals(
            IconFrameMotif.DIWALI_SPARKS,
            AutoDeckIconPackEngine.resolveFrameSpec(
                AutoDeckIconStyle.FESTIVAL_THEMED,
                AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.DIWALI)
            ).motif
        )
        assertEquals(
            IconFrameMotif.CHRISTMAS_RIM,
            AutoDeckIconPackEngine.resolveFrameSpec(
                AutoDeckIconStyle.FESTIVAL_THEMED,
                AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.CHRISTMAS)
            ).motif
        )
        assertEquals(
            IconFrameMotif.HALLOWEEN_GLOW,
            AutoDeckIconPackEngine.resolveFrameSpec(
                AutoDeckIconStyle.FESTIVAL_THEMED,
                AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.HALLOWEEN)
            ).motif
        )

        // Spider-Man-Inspired Icons use procedural geometric web motif
        val spiderSpec = AutoDeckIconPackEngine.resolveFrameSpec(
            AutoDeckIconStyle.SPIDER_MAN,
            AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.SPIDER_MAN)
        )
        assertEquals(IconFrameMotif.SPIDER_WEB, spiderSpec.motif)
        assertTrue(AutoDeckIconPackConfig(style = AutoDeckIconStyle.SPIDER_MAN).supportsCustomShape)

        // Size & shape key round-tripping
        IconSizePreset.entries.forEach { preset ->
            assertEquals(preset, IconSizePreset.fromKey(preset.key))
        }
        assertEquals(IconSizePreset.STANDARD, IconSizePreset.fromKey("invalid"))
        IconShapePreset.entries.forEach { preset ->
            assertEquals(preset, IconShapePreset.fromKey(preset.key))
        }
        assertEquals(IconShapePreset.THEME_DEFAULT, IconShapePreset.fromKey(null))
    }

    @Test
    fun smartNotificationFilterRespectsSelfExclusionBlankRemovalAndAppSelection() {
        val raw = listOf(
            SmartNotificationItem("k1", "com.aistudio.autodeck.vnkxqr", "AutoDeck", "Wake Word", "Listening", 5000L, false, true),
            SmartNotificationItem("k2", "com.whatsapp", "WhatsApp", "Arjun", "See you at 7", 3000L, true, false),
            SmartNotificationItem("k3", "com.google.android.apps.maps", "Maps", "Navigation", "Turn left in 200m", 4000L, false, true),
            SmartNotificationItem("k4", "com.empty.app", "Empty", "   ", "", 6000L, true, false)
        )

        val allAppsFiltered = SmartNotificationEngine.filterNotifications(
            raw = raw,
            selfPackageName = "com.aistudio.autodeck.vnkxqr",
            allowAllApps = true,
            allowedPackages = emptySet()
        )
        assertEquals(2, allAppsFiltered.size)
        // Newest first (4000L before 3000L)
        assertEquals("k3", allAppsFiltered[0].key)
        assertEquals("k2", allAppsFiltered[1].key)

        val selectiveFiltered = SmartNotificationEngine.filterNotifications(
            raw = raw,
            selfPackageName = "com.aistudio.autodeck.vnkxqr",
            allowAllApps = false,
            allowedPackages = setOf("com.whatsapp")
        )
        assertEquals(1, selectiveFiltered.size)
        assertEquals("com.whatsapp", selectiveFiltered[0].packageName)
    }

    @Test
    fun smartNotificationPrivacyAndTimestampFormattingWorkCorrectly() {
        val item = SmartNotificationItem(
            key = "k1",
            packageName = "com.whatsapp",
            appName = "WhatsApp",
            title = "Kapil",
            text = "OTP is 482910",
            postTimeMs = 1_700_000_000_000L,
            isClearable = true,
            isOngoing = false
        )

        assertEquals(
            "OTP is 482910",
            SmartNotificationEngine.resolveMessagePreview(item, hideSensitivePreviews = false, hiddenPlaceholder = "Hidden")
        )
        assertEquals(
            "Hidden",
            SmartNotificationEngine.resolveMessagePreview(item, hideSensitivePreviews = true, hiddenPlaceholder = "Hidden")
        )

        val now = 1_700_000_000_000L
        assertEquals(
            "Just now",
            SmartNotificationEngine.formatNotificationTime(postTimeMs = now - 20_000L, nowMs = now, locale = Locale.US)
        )
        assertEquals(
            "12m ago",
            SmartNotificationEngine.formatNotificationTime(postTimeMs = now - (12 * 60_000L), nowMs = now, locale = Locale.US)
        )
        assertTrue(
            SmartNotificationEngine.formatNotificationTime(postTimeMs = now - (3 * 3_600_000L), nowMs = now, locale = Locale.US)
                .contains(":")
        )
    }
}
