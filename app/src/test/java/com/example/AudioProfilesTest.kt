package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.AudioPlaybackSource
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerStorageCodec
import com.example.audio.EqualizerUiState
import com.example.audio.SoundPreset
import com.example.music.UsbMusicPlaybackState
import com.example.system.VolumeUiState
import com.example.ui.equalizer.AudioProfilesManagerDialog
import com.example.ui.music.UsbMusicNowPlayingPane
import com.example.ui.theme.AutoDeckTheme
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
class AudioProfilesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun presetsAndActiveProfileName_resolveCleanly_andCodecRoundTrips() {
        val required = listOf(
            SoundPreset.BALANCED,
            SoundPreset.VOCAL_CLARITY,
            SoundPreset.DEEP_BASS,
            SoundPreset.CLASSICAL,
            SoundPreset.ROCK,
            SoundPreset.CUSTOM
        )
        required.forEach { preset ->
            assertEquals(10, preset.tenBandDb.size)
            assertTrue(preset.tenBandDb.all { it in -8f..8f })
            assertTrue(preset.summary.isNotBlank())
        }

        val custom = CustomEqualizerProfile(
            id = "cust_highway",
            name = "Highway Bass",
            bandLevelsDb = listOf(4f, 3f, 2f, 0f, 0f, 1f, 2f, 2f, 1f, 0f),
            bassBoostEnabled = true,
            bassIntensityPercent = 55
        )
        val encoded = EqualizerStorageCodec.encodeCustomProfiles(listOf(custom))
        val decoded = EqualizerStorageCodec.decodeCustomProfiles(encoded)
        assertEquals(1, decoded.size)
        assertEquals("Highway Bass", decoded.first().name)
        assertEquals(55, decoded.first().bassIntensityPercent)

        val customActive = EqualizerUiState(
            config = EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.CUSTOM,
                activeCustomProfileId = "cust_highway"
            ),
            customProfiles = decoded
        )
        assertTrue(customActive.isCustomProfileActive)
        assertEquals("Highway Bass", customActive.activeProfileDisplayName)

        val presetActive = EqualizerUiState(
            config = EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.BALANCED
            )
        )
        assertFalse(presetActive.isCustomProfileActive)
        assertEquals("Balanced", presetActive.activeProfileDisplayName)
    }

    @Test
    fun managerDialog_displaysHonestStatus_switchesPresets_deletesCustom_andRestoresDefault() {
        var selectedPreset: SoundPreset? = null
        var loadedCustom: CustomEqualizerProfile? = null
        var deletedId: String? = null
        var saveClicked = false
        var restored = false

        val custom = CustomEqualizerProfile(
            id = "p_1",
            name = "Morning Vocal",
            bandLevelsDb = listOf(-1f, 0f, 0f, 1f, 2f, 3f, 3f, 2f, 1f, 0f)
        )

        val uiState = EqualizerUiState(
            config = EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.CUSTOM,
                activeCustomProfileId = "p_1"
            ),
            customProfiles = listOf(custom),
            capabilities = AudioHardwareCapabilities(
                probed = true,
                eqBackend = EqBackendKind.DYNAMICS_PROCESSING_10_BAND,
                supportedBandCount = 10,
                supportsTenBandEq = true
            ),
            isEngineAttached = true,
            activePlaybackSource = AudioPlaybackSource.USB_AUDIO
        )

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AudioProfilesManagerDialog(
                        uiState = uiState,
                        onSelectPreset = { selectedPreset = it },
                        onLoadCustomProfile = { loadedCustom = it },
                        onDeleteCustomProfile = { deletedId = it },
                        onSaveCustomClick = { saveClicked = true },
                        onResetToDefaults = { restored = true },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Active 10-band EQ on USB Audio").assertIsDisplayed()
        composeRule.onNodeWithText("Active: Morning Vocal").assertIsDisplayed()

        composeRule.onNodeWithTag("audio_profiles_save_custom_button").performClick()
        assertTrue(saveClicked)

        composeRule.onNodeWithTag("audio_profile_item_custom_p_1").performClick()
        assertEquals("p_1", loadedCustom?.id)

        composeRule.onNodeWithTag("audio_profile_item_custom_p_1_delete").performClick()
        assertEquals("p_1", deletedId)

        composeRule.onNodeWithTag("audio_profile_item_balanced").performScrollTo().performClick()
        assertEquals(SoundPreset.BALANCED, selectedPreset)

        composeRule.onNodeWithTag("audio_profiles_restore_default_button").performClick()
        assertTrue(restored)
    }

    @Test
    fun musicPlayerNowPlayingPane_displaysCustomProfileName_andQuickSwitcherWorks() {
        var quickSelected: SoundPreset? = null
        val custom = CustomEqualizerProfile(
            id = "p_2",
            name = "Creta Studio",
            bandLevelsDb = listOf(2f, 1f, 0f, 0f, 1f, 2f, 2f, 1f, 1f, 0f)
        )
        val eqState = EqualizerUiState(
            config = EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.CUSTOM,
                activeCustomProfileId = "p_2"
            ),
            customProfiles = listOf(custom),
            capabilities = AudioHardwareCapabilities(
                probed = true,
                eqBackend = EqBackendKind.DYNAMICS_PROCESSING_10_BAND,
                supportedBandCount = 10,
                supportsTenBandEq = true
            ),
            isEngineAttached = true
        )

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(640.dp, 680.dp)) {
                    UsbMusicNowPlayingPane(
                        playback = UsbMusicPlaybackState(),
                        isFavourite = false,
                        volumeState = VolumeUiState(),
                        equalizerState = eqState,
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavourite = {},
                        onVolumePercentChange = {},
                        onToggleVolumeMute = {},
                        onOpenSoundStudio = {},
                        onQuickSelectPreset = { quickSelected = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("usb_music_sound_studio_chip")
            .assertIsDisplayed()
            .assertTextContains("Creta Studio", substring = true)

        composeRule.onNodeWithTag("music_audio_profiles_quick_button").performClick()
        composeRule.onNodeWithTag("music_audio_profile_quick_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_profile_rock").performClick()
        assertEquals(SoundPreset.ROCK, quickSelected)
    }
}
