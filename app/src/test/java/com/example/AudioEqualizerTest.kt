package com.example

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AndroidAudioEffectEngine
import com.example.audio.AudioConflictDetector
import com.example.audio.AudioConflictReason
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.BassModePreset
import com.example.audio.ConcertSpacePreset
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerDspMath
import com.example.audio.EqualizerStorageCodec
import com.example.audio.EqualizerUiState
import com.example.audio.SoundPreset
import com.example.audio.VisualizerStatus
import com.example.system.SystemStatusState
import com.example.ui.equalizer.EqualizerScreenContent
import com.example.ui.settings.EqualizerSettingsSection
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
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
class AudioEqualizerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSystemStatus = SystemStatusState(
        formattedTime = "14:25",
        formattedDate = "Mon, 07/12",
        isWifiConnected = true,
        isBluetoothConnected = true,
        isPhoneConnected = true
    )

    private val fullCapabilities = AudioHardwareCapabilities(
        probed = true,
        eqBackend = EqBackendKind.DYNAMICS_PROCESSING_10_BAND,
        supportedBandCount = 10,
        supportsTenBandEq = true,
        supportsBalance = true,
        supportsBassBoost = true,
        supportsVirtualizer = true,
        supportsReverb = true,
        supportsLoudnessEnhancer = true,
        supportsVisualizer = true,
        isStereoProcessingOnly = true,
        globalSessionPermitted = true,
        statusDetail = "10-Band Android DSP active (Stereo processing)"
    )

    private val limitedCapabilities = AudioHardwareCapabilities(
        probed = true,
        eqBackend = EqBackendKind.LEGACY_EQUALIZER,
        supportedBandCount = 5,
        bandCenterFrequenciesHz = listOf(60, 230, 910, 3600, 14000),
        supportsTenBandEq = false,
        supportsBalance = false,
        supportsBassBoost = false,
        supportsVirtualizer = false,
        supportsReverb = false,
        supportsLoudnessEnhancer = false,
        supportsVisualizer = false,
        isStereoProcessingOnly = true,
        globalSessionPermitted = true,
        statusDetail = "5-Band Hardware Equalizer detected (Stereo processing)"
    )

    @Test
    fun soundPresets_containAllThirteenRequiredPresetsWithinSafeHeadroom() {
        assertEquals(13, SoundPreset.entries.size)
        val expectedNames = listOf(
            "AutoDeck Original",
            "Normal",
            "3D Concert",
            "Deep Bass",
            "Powerful Bass",
            "Vocal Clarity",
            "Rock",
            "Pop",
            "Classical",
            "Jazz",
            "Electronic",
            "Acoustic",
            "Custom"
        )
        assertEquals(expectedNames, SoundPreset.entries.map { it.displayName })
        assertTrue(
            "Normal preset must be flat 0 dB across all 10 bands",
            SoundPreset.NORMAL.tenBandDb.all { it == 0f }
        )
        SoundPreset.entries.forEach { preset ->
            assertEquals("Preset ${preset.displayName} must have 10 bands", 10, preset.tenBandDb.size)
            preset.tenBandDb.forEach { db ->
                assertTrue(
                    "Band dB $db exceeds safe range",
                    db in EqualizerConfig.MIN_SAFE_BAND_DB..EqualizerConfig.MAX_SAFE_BAND_DB
                )
            }
        }
    }

    @Test
    fun dspMath_enforcesAntiClippingHeadroomSafeCapsAndResampling() {
        val extremeConfig = EqualizerConfig(
            masterEnabled = true,
            bandLevelsDb = List(10) { 12f },
            bassToneDb = 6f,
            midToneDb = 6f,
            trebleToneDb = 6f,
            balance = -0.5f,
            loudnessEnabled = true,
            loudnessPercent = 100,
            concertModeEnabled = true,
            soundstageWidthPercent = 100,
            musicClarityPercent = 100,
            vocalClarityPercent = 100,
            controlledBassPercent = 100,
            bassBoostEnabled = true,
            bassMode = BassModePreset.DEEP_BASS,
            bassIntensityPercent = 100,
            lowFrequencyControlPercent = 100
        )

        val composite = EqualizerDspMath.computeCompositeTenBandDb(extremeConfig)
        assertEquals(10, composite.size)
        composite.forEach { db ->
            assertTrue("Composite band $db must clamp <= +10 dB", db <= EqualizerConfig.MAX_SAFE_BAND_DB)
        }

        val bassStrength = EqualizerDspMath.computeSafeBassBoostStrength(extremeConfig)
        assertEquals(EqualizerConfig.MAX_SAFE_BASS_STRENGTH, bassStrength)

        val loudnessMb = EqualizerDspMath.computeSafeLoudnessGainMb(extremeConfig)
        assertEquals(EqualizerConfig.MAX_SAFE_LOUDNESS_MB, loudnessMb)

        val preGain = EqualizerDspMath.computeAntiClippingPreGainDb(composite, bassStrength)
        assertTrue("Anti-clipping pre-gain must attenuate (<= -3 dB), got $preGain", preGain <= -3.0f)
        assertTrue("Anti-clipping pre-gain must never be below -6 dB, got $preGain", preGain >= -6.0f)

        // Stereo balance attenuates opposite channel only (never boosts above 0 dB)
        val (leftDb, rightDb) = EqualizerDspMath.computeStereoBalanceAttenuationDb(-0.5f)
        assertEquals(0f, leftDb, 0.01f)
        assertTrue("Panning left must attenuate right channel", rightDb < -5.0f)

        // 5-band resampling produces exact 5 bands clamped safely
        val resampled = EqualizerDspMath.resampleToDeviceBands(
            tenBandDb = SoundPreset.DEEP_BASS.tenBandDb,
            deviceFrequenciesHz = listOf(60, 230, 910, 3600, 14000),
            minDb = -10f,
            maxDb = 10f
        )
        assertEquals(5, resampled.size)
        assertTrue("Low band should remain boosted for Deep Bass", resampled[0] > 3.5f)
    }

    @Test
    fun storageCodec_persistsBandsAndCustomProfilesOfflineRoundTrip() {
        val original = listOf(
            CustomEqualizerProfile(
                id = "custom_1",
                name = "Highway Jazz",
                bandLevelsDb = listOf(2.5f, 1.5f, 0.5f, 0f, -0.5f, 0f, 1.5f, 2.5f, 3.0f, 2.0f),
                bassToneDb = 1.5f,
                midToneDb = -0.5f,
                trebleToneDb = 2.0f,
                concertModeEnabled = true,
                concertSpace = ConcertSpacePreset.LIVE_STAGE,
                bassBoostEnabled = true,
                bassMode = BassModePreset.PUNCHY_BASS,
                bassIntensityPercent = 50
            )
        )
        val encoded = EqualizerStorageCodec.encodeCustomProfiles(original)
        val decoded = EqualizerStorageCodec.decodeCustomProfiles(encoded)

        assertEquals(1, decoded.size)
        assertEquals("Highway Jazz", decoded[0].name)
        assertEquals(ConcertSpacePreset.LIVE_STAGE, decoded[0].concertSpace)
        assertEquals(BassModePreset.PUNCHY_BASS, decoded[0].bassMode)
        assertEquals(50, decoded[0].bassIntensityPercent)
        assertEquals(2.5f, decoded[0].bandLevelsDb[0], 0.05f)
    }

    @Test
    fun conflictDetector_protectsCallsAndroidAutoCarPlayAndRadio() {
        assertEquals(
            AudioConflictReason.PHONE_CALL,
            AudioConflictDetector.evaluateConflict(AudioManager.MODE_IN_CALL, "com.spotify.music")
        )
        assertEquals(
            AudioConflictReason.ANDROID_AUTO,
            AudioConflictDetector.evaluateConflict(AudioManager.MODE_NORMAL, "com.google.android.projection.gearhead")
        )
        assertEquals(
            AudioConflictReason.APPLE_CARPLAY,
            AudioConflictDetector.evaluateConflict(AudioManager.MODE_NORMAL, "com.suding.speedplay")
        )
        assertEquals(
            AudioConflictReason.RADIO_TUNER,
            AudioConflictDetector.evaluateConflict(AudioManager.MODE_NORMAL, "com.navimods.navradio")
        )
        assertEquals(
            AudioConflictReason.NONE,
            AudioConflictDetector.evaluateConflict(AudioManager.MODE_NORMAL, "com.spotify.music")
        )
    }

    @Test
    fun androidAudioEffectEngine_probesSafelyWithoutChangingSystemVolume() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val volumeBefore = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        val engine = AndroidAudioEffectEngine(context)
        val caps = engine.probeHardwareCapabilities()
        assertTrue(caps.probed)
        assertTrue(caps.isStereoProcessingOnly)

        engine.updateConfig(
            EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.CONCERT_3D,
                concertModeEnabled = true,
                bassBoostEnabled = true,
                bassIntensityPercent = 70
            ),
            emptyList()
        )
        engine.setEqualizerScreenVisible(true)
        engine.syncEngineState()
        engine.release()

        val volumeAfter = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        assertEquals("Equalizer must never alter system music stream volume", volumeBefore, volumeAfter)
    }

    @Test
    fun equalizerScreen_supportsAllControlsTabsPresetsAndCustomProfileSave() {
        var masterToggledTo: Boolean? = null
        var selectedPreset: SoundPreset? = null
        var selectedConcertSpace: ConcertSpacePreset? = null
        var selectedBassMode: BassModePreset? = null
        var savedProfileName: String? = null
        var resetClicks = 0

        val state = EqualizerUiState(
            config = EqualizerConfig(
                masterEnabled = true,
                selectedPreset = SoundPreset.AUTODECK_ORIGINAL,
                concertModeEnabled = true,
                bassBoostEnabled = true
            ),
            capabilities = fullCapabilities,
            visualizerStatus = VisualizerStatus.WAITING_FOR_PLAYBACK
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    EqualizerScreenContent(
                        systemStatus = sampleSystemStatus,
                        uiState = state,
                        onBack = {},
                        onMasterEnabledChange = { masterToggledTo = it },
                        onSelectPreset = { selectedPreset = it },
                        onBandLevelChange = { _, _ -> },
                        onToneChange = { _, _, _ -> },
                        onBalanceChange = {},
                        onLoudnessChange = { _, _ -> },
                        onConcertModeEnabledChange = {},
                        onSelectConcertSpace = { selectedConcertSpace = it },
                        onConcertParamsChange = { _, _, _, _ -> },
                        onBassBoostEnabledChange = {},
                        onSelectBassMode = { selectedBassMode = it },
                        onBassParamsChange = { _, _ -> },
                        onSaveCustomProfile = { savedProfileName = it },
                        onLoadCustomProfile = {},
                        onDeleteCustomProfile = {},
                        onResetToDefaults = { resetClicks++ },
                        onRequestVisualizerPermission = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Graphic EQ tab: 10 bands + Tone + Balance + Loudness visible
        composeTestRule.onNodeWithTag("eq_visualizer_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_band_slider_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_band_slider_9").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_balance_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_loudness_switch").performScrollTo().assertIsDisplayed()

        // Preset & Master & Reset interactions
        composeTestRule.onNodeWithTag("eq_preset_3d_concert").performClick()
        assertEquals(SoundPreset.CONCERT_3D, selectedPreset)

        composeTestRule.onNodeWithTag("eq_master_switch").performClick()
        assertEquals(false, masterToggledTo)

        composeTestRule.onNodeWithTag("eq_reset_button").performClick()
        assertEquals(1, resetClicks)

        // 3D Concert tab: all 4 acoustic spaces & stereo disclosure
        composeTestRule.onNodeWithTag("eq_tab_concert").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_concert_space_concert_hall").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_concert_space_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_concert_space_cinema").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_concert_space_live_stage").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_concert_space_cinema").performClick()
        assertEquals(ConcertSpacePreset.CINEMA, selectedConcertSpace)

        // Deep Bass tab: all 3 bass modes
        composeTestRule.onNodeWithTag("eq_tab_bass").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_bass_mode_deep_bass").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_bass_mode_punchy_bass").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_bass_mode_balanced_bass").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_bass_mode_punchy_bass").performClick()
        assertEquals(BassModePreset.PUNCHY_BASS, selectedBassMode)

        // Save Custom Profile dialog
        composeTestRule.onNodeWithTag("eq_save_custom_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_save_profile_input").performTextClearance()
        composeTestRule.onNodeWithTag("eq_save_profile_input").performTextInput("Night Cruise")
        composeTestRule.onNodeWithTag("eq_save_profile_confirm").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Night Cruise", savedProfileName)
    }

    @Test
    fun equalizerScreen_honestlyDisplaysUnavailableNoticesWhenHardwareLacksEffects() {
        val limitedState = EqualizerUiState(
            config = EqualizerConfig(masterEnabled = true, concertModeEnabled = true, bassBoostEnabled = true),
            capabilities = limitedCapabilities,
            visualizerStatus = VisualizerStatus.UNSUPPORTED_ON_DEVICE
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.GRAPHITE_BLACK) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    EqualizerScreenContent(
                        systemStatus = sampleSystemStatus,
                        uiState = limitedState,
                        onBack = {},
                        onMasterEnabledChange = {},
                        onSelectPreset = {},
                        onBandLevelChange = { _, _ -> },
                        onToneChange = { _, _, _ -> },
                        onBalanceChange = {},
                        onLoudnessChange = { _, _ -> },
                        onConcertModeEnabledChange = {},
                        onSelectConcertSpace = {},
                        onConcertParamsChange = { _, _, _, _ -> },
                        onBassBoostEnabledChange = {},
                        onSelectBassMode = {},
                        onBassParamsChange = { _, _ -> },
                        onSaveCustomProfile = {},
                        onLoadCustomProfile = {},
                        onDeleteCustomProfile = {},
                        onResetToDefaults = {},
                        onRequestVisualizerPermission = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_balance_unavailable").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_fader_mcu_notice").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_loudness_unavailable").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("5-Band Hardware Equalizer").assertIsDisplayed()

        // Switch to 3D Concert tab and verify Virtualizer unavailable notice
        composeTestRule.onNodeWithTag("eq_tab_concert").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_virtualizer_unavailable").performScrollTo().assertIsDisplayed()

        // Switch to Deep Bass tab and verify BassBoost unavailable notice
        composeTestRule.onNodeWithTag("eq_tab_bass").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_bass_hw_unavailable").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsEqualizerSection_dispatchesAllTogglesPresetOpenAndRestore() {
        var masterVal: Boolean? = null
        var concertVal: Boolean? = null
        var bassVal: Boolean? = null
        var presetVal: SoundPreset? = null
        var openedStudio = 0
        var restored = 0

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.MIDNIGHT_BLUE) {
                Column(
                    modifier = Modifier
                        .size(width = 640.dp, height = 640.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    EqualizerSettingsSection(
                        config = EqualizerConfig(),
                        capabilities = fullCapabilities,
                        onMasterEnabledChange = { masterVal = it },
                        onConcertModeEnabledChange = { concertVal = it },
                        onBassBoostEnabledChange = { bassVal = it },
                        onSelectPreset = { presetVal = it },
                        onOpenEqualizerClick = { openedStudio++ },
                        onRestoreDefaultsClick = { restored++ }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_eq_open_studio_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("settings_eq_preset_rock").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("settings_eq_master_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("settings_eq_concert_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("settings_eq_bass_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("settings_eq_restore_defaults_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(true, masterVal)
        assertEquals(true, concertVal)
        assertEquals(true, bassVal)
        assertEquals(SoundPreset.ROCK, presetVal)
        assertEquals(1, openedStudio)
        assertEquals(1, restored)
    }

    @Test
    fun soundStudio2_fourChannelFaderAndFullCustomProfileRoundTripWorkAccurately() {
        // Rear + Right panning must attenuate Front-Left most, Front-Right moderately, Rear-Left balance only, Rear-Right 0 dB
        val atten = EqualizerDspMath.computeFourChannelAttenuationDb(balance = 0.5f, fader = 0.5f)
        assertEquals(4, atten.size)
        assertEquals(-12.0f, atten[0], 0.05f) // FL: -6 (bal) + -6 (fade)
        assertEquals(-6.0f, atten[1], 0.05f)  // FR:  0 (bal) + -6 (fade)
        assertEquals(-6.0f, atten[2], 0.05f)  // RL: -6 (bal) +  0 (fade)
        assertEquals(0.0f, atten[3], 0.05f)   // RR: unattenuated 0 dB
        assertTrue(atten.all { it <= 0f })

        val fullProfile = CustomEqualizerProfile(
            id = "ss2_1",
            name = "Creta Highway Stage",
            bandLevelsDb = listOf(3f, 2f, 1f, 0f, -0.5f, 0.5f, 1.5f, 2.5f, 3f, 2f),
            bassToneDb = 2.0f,
            midToneDb = 0.5f,
            trebleToneDb = 1.5f,
            concertModeEnabled = true,
            concertSpace = ConcertSpacePreset.CONCERT_HALL,
            bassBoostEnabled = true,
            bassMode = BassModePreset.DEEP_BASS,
            bassIntensityPercent = 65,
            balance = -0.25f,
            fader = -0.35f,
            loudnessEnabled = true,
            loudnessPercent = 45,
            soundstageWidthPercent = 78,
            musicClarityPercent = 62,
            vocalClarityPercent = 54,
            controlledBassPercent = 40,
            lowFrequencyControlPercent = 80
        )

        val decoded = EqualizerStorageCodec.decodeCustomProfiles(
            EqualizerStorageCodec.encodeCustomProfiles(listOf(fullProfile))
        )
        assertEquals(1, decoded.size)
        val restored = decoded.first()
        assertEquals(-0.25f, restored.balance, 0.01f)
        assertEquals(-0.35f, restored.fader, 0.01f)
        assertTrue(restored.loudnessEnabled)
        assertEquals(45, restored.loudnessPercent)
        assertEquals(78, restored.soundstageWidthPercent)
        assertEquals(62, restored.musicClarityPercent)
        assertEquals(54, restored.vocalClarityPercent)
        assertEquals(40, restored.controlledBassPercent)
        assertEquals(80, restored.lowFrequencyControlPercent)
    }

    @Test
    fun soundStudio2_sourceClassifierAndUiDisplayAllFiveSourcesAndFaderWhenSupported() {
        val (activeSource, entries) = com.example.audio.PlaybackSourceClassifier.classifySources(
            activePackage = "com.example",
            selfPackage = "com.example",
            isNativeMusicPlaying = true,
            nativeMusicOrigin = com.example.music.MusicSourceOrigin.USB_DRIVE,
            isBluetoothAudioConnected = true,
            capabilities = fullCapabilities,
            conflictReason = AudioConflictReason.NONE,
            hasExternalSession = false
        )
        assertEquals(com.example.audio.AudioPlaybackSource.USB_AUDIO, activeSource)
        assertEquals(5, entries.size)
        assertEquals(
            com.example.audio.SourceRoutingSupport.PROJECTION_BYPASSED,
            entries.first { it.source == com.example.audio.AudioPlaybackSource.ANDROID_AUTO }.support
        )

        val fourChannelCaps = fullCapabilities.copy(
            isStereoProcessingOnly = false,
            outputChannelCount = 4,
            supportsFader = true
        )
        val state = EqualizerUiState(
            config = EqualizerConfig(masterEnabled = true, fader = -0.25f),
            capabilities = fourChannelCaps,
            activePlaybackSource = activeSource,
            sourceRoutingEntries = entries
        )

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 720.dp)) {
                    EqualizerScreenContent(
                        systemStatus = sampleSystemStatus,
                        uiState = state,
                        onBack = {},
                        onMasterEnabledChange = {},
                        onSelectPreset = {},
                        onBandLevelChange = { _, _ -> },
                        onToneChange = { _, _, _ -> },
                        onBalanceChange = {},
                        onFaderChange = {},
                        onLoudnessChange = { _, _ -> },
                        onConcertModeEnabledChange = {},
                        onSelectConcertSpace = {},
                        onConcertParamsChange = { _, _, _, _ -> },
                        onBassBoostEnabledChange = {},
                        onSelectBassMode = {},
                        onBassParamsChange = { _, _ -> },
                        onSaveCustomProfile = {},
                        onLoadCustomProfile = {},
                        onDeleteCustomProfile = {},
                        onResetToDefaults = {},
                        onRequestVisualizerPermission = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_playback_source_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_source_chip_usb_audio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_source_chip_local_music").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_source_chip_bluetooth_a2dp").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_source_chip_android_auto").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_source_chip_apple_carplay").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("eq_fader_slider").performScrollTo().assertIsDisplayed()

        // Inspect source routing details dialog
        composeTestRule.onNodeWithTag("eq_source_routing_info_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_source_dialog_close").assertIsDisplayed().performClick()
    }

    @Test
    fun settingsEqualizerCard_rendersGraphicCurvePresetsAndCustomToneSliders() {
        var selectedPreset: SoundPreset? = null
        var flattenedTone: Triple<Float, Float, Float>? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(width = 760.dp, height = 1100.dp)) {
                    EqualizerSettingsSection(
                        config = EqualizerConfig(
                            masterEnabled = true,
                            selectedPreset = SoundPreset.ROCK,
                            bandLevelsDb = SoundPreset.ROCK.tenBandDb,
                            bassToneDb = 2.0f,
                            midToneDb = -0.5f,
                            trebleToneDb = 1.5f
                        ),
                        capabilities = fullCapabilities,
                        onMasterEnabledChange = {},
                        onConcertModeEnabledChange = {},
                        onBassBoostEnabledChange = {},
                        onSelectPreset = { selectedPreset = it },
                        onBandLevelChange = { _, _ -> },
                        onToneChange = { b, m, t -> flattenedTone = Triple(b, m, t) },
                        onOpenEqualizerClick = {},
                        onRestoreDefaultsClick = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_equalizer_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_preset_rock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_preset_pop").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_preset_classical").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_preset_custom").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_graphic_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_response_curve").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_band_slider_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_tone_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_bass_tone_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_mid_tone_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_eq_treble_tone_slider").assertIsDisplayed()

        // Selecting Classical updates preset
        composeTestRule.onNodeWithTag("settings_eq_preset_classical").performClick()
        assertEquals(SoundPreset.CLASSICAL, selectedPreset)

        // Flat 0 dB resets preset to Normal and zeroes Bass/Mid/Treble tone
        composeTestRule.onNodeWithTag("settings_eq_flatten_button").performClick()
        assertEquals(SoundPreset.NORMAL, selectedPreset)
        assertEquals(Triple(0f, 0f, 0f), flattenedTone)
    }
}
