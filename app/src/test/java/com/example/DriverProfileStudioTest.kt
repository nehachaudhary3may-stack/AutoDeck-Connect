package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.audio.SoundPreset
import com.example.backup.BackupCodec
import com.example.backup.BackupSection
import com.example.backup.BackupValidationResult
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEntry
import com.example.dock.SmartAppDockPosition
import com.example.profiles.DriverProfileAccent
import com.example.profiles.DriverProfileCodec
import com.example.profiles.DriverProfileIcon
import com.example.profiles.DriverProfileOps
import com.example.profiles.DriverProfileSnapshot
import com.example.profiles.DriverProfilesStoreState
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.dashboard.HomePage1LayoutConfig
import com.example.ui.dashboard.HomePrimaryWidgetMode
import com.example.ui.profiles.DriverProfileStudioScreen
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-mdpi")
class DriverProfileStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun defaultProfile_existsAndCannotBeDeleted() {
        val state = DriverProfilesStoreState.initial()
        assertEquals(1, state.profiles.size)
        assertTrue(state.activeProfile().isDefault)

        val deleteResult = DriverProfileOps.deleteProfile(state, state.activeProfileId)
        assertTrue(deleteResult.isFailure)
    }

    @Test
    fun createEditSwitchDeleteAndCodecRoundTrip_allSixDomainsPreserved() {
        val base = DriverProfilesStoreState.initial()
        val weekendSnap = DriverProfileSnapshot()
            .withTheme(AutoDeckThemeId.MIDNIGHT_BLUE)
            .withIconStyle(AutoDeckIconStyle.MINIMAL_MONOCHROME)
            .withWallpaperDim(70)
            .withAudioPreset(SoundPreset.CONCERT_3D)
            .withClockStyle(DynamicClockStyle.CHRONO_PRECISION)
            .withClockThemeMode(ScreensaverThemeMode.DARK)
            .withShowSeconds(false)
            .withHomePage1Layout(HomePage1LayoutConfig(primaryWidgetMode = HomePrimaryWidgetMode.MUSIC_ONLY))
            .withSmartAppDock(
                SmartAppDockConfig(
                    isVisible = true,
                    position = SmartAppDockPosition.RIGHT,
                    pinnedApps = listOf(SmartAppDockEntry(packageName = "com.example.maps", fallbackLabel = "Maps"))
                )
            )

        val (afterCreate, created) = DriverProfileOps.createProfile(
            state = base,
            name = "Weekend Drive",
            icon = DriverProfileIcon.COMPASS,
            accent = DriverProfileAccent.EMERALD,
            snapshot = weekendSnap,
            nowEpochMs = 1_000L,
            profileId = "drv_weekend"
        ).getOrThrow()

        assertEquals(2, afterCreate.profiles.size)
        assertEquals("drv_weekend", created.id)

        // Update metadata
        val afterEdit = DriverProfileOps.updateProfileMeta(
            state = afterCreate,
            profileId = created.id,
            name = "Road Trip",
            icon = DriverProfileIcon.SUN,
            accent = DriverProfileAccent.AMBER,
            nowEpochMs = 2_000L
        ).getOrThrow()
        assertEquals("Road Trip", afterEdit.profiles.first { it.id == created.id }.name)
        assertEquals(DriverProfileIcon.SUN, afterEdit.profiles.first { it.id == created.id }.icon)

        // Switch profile with auto-save of outgoing default snapshot
        val modifiedDefaultSnap = DriverProfileSnapshot().withTheme(AutoDeckThemeId.BEIGE)
        val (afterSwitch, activeProfile) = DriverProfileOps.switchActiveProfile(
            state = afterEdit,
            targetProfileId = created.id,
            outgoingSnapshot = modifiedDefaultSnap,
            nowEpochMs = 3_000L
        ).getOrThrow()

        assertEquals(created.id, afterSwitch.activeProfileId)
        assertEquals(AutoDeckThemeId.MIDNIGHT_BLUE, activeProfile.snapshot.resolvedThemeId)
        assertEquals(AutoDeckThemeId.BEIGE, afterSwitch.defaultProfileOrNull()!!.snapshot.resolvedThemeId)

        // Round-trip through JSON codec
        val encoded = DriverProfileCodec.encode(afterSwitch)
        val decoded = DriverProfileCodec.decode(encoded)
        assertEquals(2, decoded.profiles.size)
        assertEquals(created.id, decoded.activeProfileId)
        val decodedTrip = decoded.activeProfile().snapshot
        assertEquals(AutoDeckThemeId.MIDNIGHT_BLUE, decodedTrip.resolvedThemeId)
        assertEquals(AutoDeckIconStyle.MINIMAL_MONOCHROME, decodedTrip.resolvedIconStyle)
        assertEquals(70, decodedTrip.wallpaperDimPercent)
        assertEquals(SoundPreset.CONCERT_3D, decodedTrip.resolvedAudioPreset)
        assertEquals(DynamicClockStyle.CHRONO_PRECISION, decodedTrip.resolvedClockStyle)
        assertEquals(ScreensaverThemeMode.DARK, decodedTrip.resolvedClockThemeMode)
        assertFalse(decodedTrip.screensaverShowSeconds)
        assertEquals(HomePrimaryWidgetMode.MUSIC_ONLY, decodedTrip.decodedHomePage1Layout.primaryWidgetMode)
        assertEquals(SmartAppDockPosition.RIGHT, decodedTrip.decodedSmartAppDock.position)
        assertEquals(1, decodedTrip.decodedSmartAppDock.pinnedApps.size)

        // Delete active non-default profile -> safely falls back to default
        val (afterDelete, wasActive) = DriverProfileOps.deleteProfile(decoded, created.id).getOrThrow()
        assertTrue(wasActive)
        assertEquals(1, afterDelete.profiles.size)
        assertTrue(afterDelete.activeProfile().isDefault)
    }

    @Test
    fun backupCodec_acceptsDriverProfilesAndMergesSafely() {
        val existing = DriverProfilesStoreState.initial()
        val (withDriver, _) = DriverProfileOps.createProfile(
            state = existing,
            name = "Commuter",
            icon = DriverProfileIcon.CLOCK,
            accent = DriverProfileAccent.COBALT,
            snapshot = DriverProfileSnapshot().withAudioPreset(SoundPreset.VOCAL_CLARITY),
            profileId = "drv_commuter"
        ).getOrThrow()

        val payload = JSONObject().apply {
            put(
                BackupSection.DRIVER_PROFILES.key,
                JSONObject().apply {
                    put("driver_profiles_studio_json", DriverProfileCodec.encode(withDriver))
                }
            )
        }
        val envelope = BackupCodec.createEnvelope(
            backupName = "Profiles Backup",
            appVersionName = "2.0",
            deviceModel = "Test Head Unit",
            payload = payload,
            includedSections = listOf(BackupSection.DRIVER_PROFILES),
            createdAtEpochMs = 1_700_000_000_000L
        )
        val encodedBackup = BackupCodec.encodeBackup(envelope)
        val validation = BackupCodec.validateAndDecodeBackup(encodedBackup)
        assertTrue(validation is BackupValidationResult.Valid)

        val validEnv = (validation as BackupValidationResult.Valid).envelope
        val rawProfiles = validEnv.payload
            .getJSONObject(BackupSection.DRIVER_PROFILES.key)
            .getString("driver_profiles_studio_json")
        val imported = DriverProfileCodec.decode(rawProfiles)
        val (withLocalOther, _) = DriverProfileOps.createProfile(
            state = existing,
            name = "Family Member",
            icon = DriverProfileIcon.SHIELD,
            accent = DriverProfileAccent.ROSE,
            snapshot = DriverProfileSnapshot(),
            profileId = "drv_family"
        ).getOrThrow()

        val merged = DriverProfileOps.mergeImportedProfiles(withLocalOther, imported)
        assertEquals(3, merged.profiles.size)
        assertTrue(merged.profiles.any { it.isDefault })
        assertTrue(merged.profiles.any { it.id == "drv_commuter" })
        assertTrue(merged.profiles.any { it.id == "drv_family" })
    }

    @Test
    fun corruptedJson_fallsBackSafelyToDefaultProfile() {
        val decoded = DriverProfileCodec.decode("{not-valid-json")
        assertEquals(1, decoded.profiles.size)
        assertTrue(decoded.activeProfile().isDefault)
    }

    @Test
    fun studioUi_createSwitchDeleteAndHonestyBannerWork() {
        val initial = DriverProfilesStoreState.initial()
        val (withSecond, second) = DriverProfileOps.createProfile(
            state = initial,
            name = "Highway Cruiser",
            icon = DriverProfileIcon.CAR,
            accent = DriverProfileAccent.COBALT,
            snapshot = DriverProfileSnapshot().withTheme(AutoDeckThemeId.OBSIDIAN_COBALT),
            profileId = "drv_highway"
        ).getOrThrow()

        var switchedTo: String? = null
        var createdName: String? = null
        var deletedId: String? = null
        var backupOpened = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                DriverProfileStudioScreen(
                    storeState = withSecond,
                    onCreateProfile = { name, _, _, _ -> createdName = name },
                    onUpdateProfileMeta = { _, _, _, _ -> },
                    onUpdateProfileSnapshot = { _, _ -> },
                    onSaveCurrentSetupToProfile = {},
                    onSwitchProfile = { switchedTo = it },
                    onDeleteProfile = { deletedId = it },
                    onToggleAutoSaveOnSwitch = {},
                    onOpenBackupCentre = { backupOpened = true },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("driver_profile_manual_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driver_profile_card_default_driver").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driver_profile_card_${second.id}").assertIsDisplayed()

        // Switch profile
        composeTestRule.onNodeWithTag("driver_profile_switch_${second.id}").performClick()
        composeTestRule.waitForIdle()
        assertEquals(second.id, switchedTo)

        // Create dialog flow
        composeTestRule.onNodeWithTag("driver_profile_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("driver_profile_name_input").performTextInput("Evening City")
        composeTestRule.onNodeWithTag("driver_profile_icon_moon").performClick()
        composeTestRule.onNodeWithTag("driver_profile_dialog_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Evening City", createdName)

        // Delete confirmation dialog flow
        composeTestRule.onNodeWithTag("driver_profile_delete_${second.id}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("driver_profile_delete_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("driver_profile_delete_confirm_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(second.id, deletedId)
    }
}
