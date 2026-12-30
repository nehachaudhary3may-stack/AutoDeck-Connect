package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.wallpaper.WallpaperStudioScreen
import com.example.wallpaper.WallpaperCatalog
import com.example.wallpaper.WallpaperScaleMode
import com.example.wallpaper.WallpaperScopeTarget
import com.example.wallpaper.WallpaperSlot
import com.example.wallpaper.WallpaperSlotConfig
import com.example.wallpaper.WallpaperSourceKind
import com.example.wallpaper.WallpaperStudioCodec
import com.example.wallpaper.WallpaperStudioConfig
import com.example.wallpaper.WallpaperStudioEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class WallpaperStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun codecRoundTripAndCorruptJsonRecovery() {
        val original = WallpaperStudioConfig(
            daySlot = WallpaperSlotConfig(
                kind = WallpaperSourceKind.BUILTIN_PHOTO,
                presetId = "photo_day_horizon",
                scaleMode = WallpaperScaleMode.CROP,
                zoom = 1.35f,
                panX = -0.25f,
                panY = 0.4f,
                scrimPercent = 42
            ),
            nightSlot = WallpaperSlotConfig(
                kind = WallpaperSourceKind.CUSTOM_FILE,
                customFilePath = "/data/user/0/com.example/files/wallpaper_night.jpg",
                customWidth = 1080,
                customHeight = 1920,
                scaleMode = WallpaperScaleMode.FIT,
                zoom = 1.1f,
                panX = 0.1f,
                panY = -0.1f,
                scrimPercent = 50
            ),
            enabledScopes = setOf(WallpaperScopeTarget.DASHBOARD, WallpaperScopeTarget.MEDIA)
        )

        val decoded = WallpaperStudioCodec.decode(WallpaperStudioCodec.encode(original))
        assertEquals(original.daySlot, decoded.daySlot)
        assertEquals(original.nightSlot, decoded.nightSlot)
        assertEquals(original.enabledScopes, decoded.enabledScopes)
        assertTrue(decoded.nightSlot.isPortraitSource)
        assertFalse(decoded.daySlot.isPortraitSource)

        // Safe recovery from blank or corrupt payloads
        val fromNull = WallpaperStudioCodec.decode(null)
        assertEquals(WallpaperSourceKind.NONE, fromNull.daySlot.kind)
        assertEquals(WallpaperScopeTarget.defaultScopes, fromNull.enabledScopes)

        val fromCorrupt = WallpaperStudioCodec.decode("{not-valid-json")
        assertEquals(WallpaperSourceKind.NONE, fromCorrupt.nightSlot.kind)
        assertEquals(WallpaperScopeTarget.defaultScopes, fromCorrupt.enabledScopes)
    }

    @Test
    fun engineResolvesDayNightSlotsLegacyFallbackAndScrimFloor() {
        val dayPreset = WallpaperCatalog.findById("photo_day_horizon")!!
        val nightPreset = WallpaperCatalog.findById("grad_midnight_cobalt")!!
        val config = WallpaperStudioEngine.selectPreset(
            WallpaperStudioEngine.selectPreset(WallpaperStudioConfig(), WallpaperSlot.DAY, dayPreset),
            WallpaperSlot.NIGHT,
            nightPreset
        )

        val activeDay = WallpaperStudioEngine.resolveActiveSlot(
            config = config,
            isLightTheme = true,
            legacyCustomPath = "/tmp/legacy.jpg",
            legacyDimPercent = 60
        )
        assertEquals("photo_day_horizon", activeDay.presetId)

        val activeNight = WallpaperStudioEngine.resolveActiveSlot(
            config = config,
            isLightTheme = false,
            legacyCustomPath = "/tmp/legacy.jpg",
            legacyDimPercent = 60
        )
        assertEquals("grad_midnight_cobalt", activeNight.presetId)

        // Legacy fallback when slot is empty
        val fallback = WallpaperStudioEngine.resolveActiveSlot(
            config = WallpaperStudioConfig(),
            isLightTheme = false,
            legacyCustomPath = "/tmp/legacy.jpg",
            legacyDimPercent = 60
        )
        assertEquals(WallpaperSourceKind.CUSTOM_FILE, fallback.kind)
        assertEquals("/tmp/legacy.jpg", fallback.customFilePath)

        // Readability scrim floor for photos and custom files
        val tooBrightPhoto = WallpaperSlotConfig(
            kind = WallpaperSourceKind.BUILTIN_PHOTO,
            presetId = "photo_day_horizon",
            scrimPercent = 0
        )
        assertEquals(
            WallpaperSlotConfig.MIN_READABLE_SCRIM_PHOTO,
            WallpaperStudioEngine.effectiveReadableScrimPercent(tooBrightPhoto)
        )
        val tooBrightCustom = WallpaperSlotConfig(
            kind = WallpaperSourceKind.CUSTOM_FILE,
            customFilePath = "/tmp/a.jpg",
            scrimPercent = 5
        )
        assertEquals(
            WallpaperSlotConfig.MIN_READABLE_SCRIM_PHOTO,
            WallpaperStudioEngine.effectiveReadableScrimPercent(tooBrightCustom)
        )
        val solidZero = WallpaperSlotConfig(
            kind = WallpaperSourceKind.SOLID,
            presetId = "solid_obsidian",
            scrimPercent = 0
        )
        assertEquals(0, WallpaperStudioEngine.effectiveReadableScrimPercent(solidZero))
    }

    @Test
    fun engineScopeMappingCopyRemoveAndRestoreDefaults() {
        val base = WallpaperStudioConfig()
        assertEquals(WallpaperScopeTarget.DASHBOARD, WallpaperStudioEngine.scopeForRoute("dashboard"))
        assertEquals(WallpaperScopeTarget.APP_DRAWER, WallpaperStudioEngine.scopeForRoute("app_drawer"))
        assertEquals(WallpaperScopeTarget.MEDIA, WallpaperStudioEngine.scopeForRoute("usb_music"))
        assertEquals(WallpaperScopeTarget.VEHICLE, WallpaperStudioEngine.scopeForRoute("vehicle_care"))
        assertEquals(WallpaperScopeTarget.SETTINGS, WallpaperStudioEngine.scopeForRoute("wallpaper_studio"))

        val toggled = WallpaperStudioEngine.toggleScope(base, WallpaperScopeTarget.MEDIA)
        assertFalse(WallpaperStudioEngine.isScopeEnabledForRoute(toggled, "usb_music"))
        assertTrue(WallpaperStudioEngine.isScopeEnabledForRoute(toggled, "dashboard"))

        val nightGrad = WallpaperCatalog.findById("grad_midnight_cobalt")!!
        val withNight = WallpaperStudioEngine.selectPreset(toggled, WallpaperSlot.NIGHT, nightGrad)
        val copied = WallpaperStudioEngine.copySlotToOther(withNight, WallpaperSlot.NIGHT)
        assertEquals("grad_midnight_cobalt", copied.daySlot.presetId)

        val removed = WallpaperStudioEngine.removeSlot(copied, WallpaperSlot.DAY)
        assertFalse(removed.daySlot.isConfigured)
        assertTrue(removed.nightSlot.isConfigured)

        val restored = WallpaperStudioEngine.restoreDefaults()
        assertFalse(restored.daySlot.isConfigured)
        assertFalse(restored.nightSlot.isConfigured)
        assertEquals(WallpaperScopeTarget.defaultScopes, restored.enabledScopes)
    }

    @Test
    fun screenAllowsSlotSwitchFilterPresetSelectionScopeToggleAndRestore() {
        var savedResult: WallpaperStudioConfig? = null
        var restoreCalled = false

        composeTestRule.setContent {
            AutoDeckTheme {
                WallpaperStudioScreen(
                    savedConfig = WallpaperStudioConfig(),
                    isCurrentlyLightTheme = false,
                    onSaveConfig = { savedResult = it },
                    onImportImage = { _, _, _ -> },
                    onRestoreDefaults = { restoreCalled = true },
                    onBack = {}
                )
            }
        }

        // Starts on Night slot when dark theme is active
        composeTestRule.onNodeWithTag("wallpaper_studio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Night Preview • 16:9").assertIsDisplayed()

        // Switch to Day slot and select a gradient preset
        composeTestRule.onNodeWithTag("wallpaper_slot_day").performClick()
        composeTestRule.onNodeWithText("Day Preview • 16:9").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallpaper_filter_gradients").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("wallpaper_preset_grad_glacier_day").performScrollTo().performClick()

        // Copy Day preset to Night slot
        composeTestRule.onNodeWithTag("wallpaper_copy_other_button").performScrollTo().performClick()

        // Toggle off Media scope and Save
        composeTestRule.onNodeWithTag("wallpaper_scope_media").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wallpaper_studio_save_button").performClick()

        val saved = savedResult
        assertTrue(saved != null)
        assertEquals("grad_glacier_day", saved!!.daySlot.presetId)
        assertEquals("grad_glacier_day", saved.nightSlot.presetId)
        assertFalse(WallpaperScopeTarget.MEDIA in saved.enabledScopes)

        // Remove Day slot and verify on next Save
        composeTestRule.onNodeWithTag("wallpaper_remove_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("wallpaper_studio_save_button").performClick()
        val afterRemove = savedResult!!
        assertFalse(afterRemove.daySlot.isConfigured)
        assertTrue(afterRemove.nightSlot.isConfigured)

        // Restore Default invokes callback
        composeTestRule.onNodeWithTag("wallpaper_studio_restore_default_button").performClick()
        assertTrue(restoreCalled)
    }
}
