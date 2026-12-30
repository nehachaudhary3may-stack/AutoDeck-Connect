package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.visualizer.MusicVisualizerStudioContent
import com.example.ui.visualizer.VisualizerTrackInfo
import com.example.visualizer.MusicVisualizerCodec
import com.example.visualizer.MusicVisualizerConfig
import com.example.visualizer.MusicVisualizerFrame
import com.example.visualizer.MusicVisualizerMath
import com.example.visualizer.MusicVisualizerStore
import com.example.visualizer.MusicVisualizerUiState
import com.example.visualizer.VisualizerCaptureState
import com.example.visualizer.VisualizerColorPreset
import com.example.visualizer.VisualizerSensitivity
import com.example.visualizer.VisualizerSourceKind
import com.example.visualizer.VisualizerStyle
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
class MusicVisualizerStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mathEngine_silentFftAndWaveform_reportNoLiveSignal() {
        val silentFft = ByteArray(128) { 0 }
        val fftFrame = MusicVisualizerMath.processFftBytes(
            fft = silentFft,
            prevBins = FloatArray(MusicVisualizerFrame.BIN_COUNT),
            prevPeaks = FloatArray(MusicVisualizerFrame.BIN_COUNT),
            sensitivity = VisualizerSensitivity.HIGH,
            prevWaveform = MusicVisualizerFrame.emptyWaveform,
            nowMs = 1000L
        )
        assertFalse(fftFrame.hasLiveSignal)
        assertEquals(0f, fftFrame.overallEnergy, 0.0001f)
        assertTrue(fftFrame.bins.all { it == 0f })

        val silentWave = ByteArray(128) { 128.toByte() }
        val (samples, hasWaveSignal) = MusicVisualizerMath.processWaveformBytes(
            waveform = silentWave,
            sensitivity = VisualizerSensitivity.MEDIUM
        )
        assertFalse(hasWaveSignal)
        assertTrue(samples.all { it == 0f })
    }

    @Test
    fun mathEngine_activeFft_scalesWithSensitivity_andTracksPeaks() {
        val activeFft = ByteArray(128) { idx ->
            if (idx % 2 == 0 && idx in 4..40) 64.toByte() else 12.toByte()
        }
        val low = MusicVisualizerMath.processFftBytes(
            fft = activeFft,
            prevBins = FloatArray(MusicVisualizerFrame.BIN_COUNT),
            prevPeaks = FloatArray(MusicVisualizerFrame.BIN_COUNT),
            sensitivity = VisualizerSensitivity.LOW,
            prevWaveform = MusicVisualizerFrame.emptyWaveform,
            nowMs = 1000L
        )
        val high = MusicVisualizerMath.processFftBytes(
            fft = activeFft,
            prevBins = FloatArray(MusicVisualizerFrame.BIN_COUNT),
            prevPeaks = FloatArray(MusicVisualizerFrame.BIN_COUNT),
            sensitivity = VisualizerSensitivity.HIGH,
            prevWaveform = MusicVisualizerFrame.emptyWaveform,
            nowMs = 1000L
        )
        assertTrue(low.hasLiveSignal)
        assertTrue(high.hasLiveSignal)
        assertTrue(high.overallEnergy > low.overallEnergy)
        assertTrue(high.peaks.max() >= high.bins.max())
    }

    @Test
    fun storeAndCodec_roundTrip_andCorruptJsonFallback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = MusicVisualizerStore(context)
        val saved = MusicVisualizerConfig(
            style = VisualizerStyle.CIRCULAR_SPECTRUM,
            sensitivity = VisualizerSensitivity.HIGH,
            colorPreset = VisualizerColorPreset.AURORA_CYAN,
            effectsEnabled = false,
            showTrackOverlay = false
        )
        store.saveConfig(saved)
        assertEquals(saved, store.loadConfig())

        val fallback = MusicVisualizerCodec.decode("{invalid json")
        assertEquals(MusicVisualizerConfig(), fallback)
    }

    @Test
    fun studioUi_switchesAllFiveStyles_andTogglesPerformanceAndSettings() {
        val stateHolder = mutableStateOf(
            MusicVisualizerUiState(
                config = MusicVisualizerConfig(style = VisualizerStyle.SPECTRUM_BARS),
                captureState = VisualizerCaptureState.WAITING_FOR_PLAYBACK,
                activeSource = VisualizerSourceKind.USB,
                statusDetail = "Start playback from USB, Local Storage, or Bluetooth."
            )
        )

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    MusicVisualizerStudioContent(
                        state = stateHolder.value,
                        trackInfo = VisualizerTrackInfo(
                            title = "Midnight Highway",
                            artist = "Creta Audio",
                            sourceLabel = "USB Audio",
                            isPlaying = false
                        ),
                        onUpdateConfig = { next ->
                            val nextCapture = if (next.effectsEnabled) {
                                VisualizerCaptureState.WAITING_FOR_PLAYBACK
                            } else {
                                VisualizerCaptureState.DISABLED
                            }
                            stateHolder.value = stateHolder.value.copy(
                                config = next,
                                captureState = nextCapture
                            )
                        },
                        onRequestPermission = {},
                        onRetryCapture = {},
                        onPlayPause = {},
                        onPrevious = {},
                        onNext = {},
                        onOpenSoundStudio = {},
                        onBack = {}
                    )
                }
            }
        }

        VisualizerStyle.entries.forEach { style ->
            composeRule.onNodeWithTag("visualizer_style_${style.key}").performClick()
            assertEquals(style, stateHolder.value.config.style)
            composeRule.onNodeWithTag("visualizer_canvas_${style.key}").assertIsDisplayed()
        }

        // Open settings panel and switch sensitivity + color + disable effects
        composeRule.onNodeWithTag("visualizer_settings_toggle_button").performClick()
        composeRule.onNodeWithTag("visualizer_settings_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("visualizer_sensitivity_high").performClick()
        assertEquals(VisualizerSensitivity.HIGH, stateHolder.value.config.sensitivity)

        composeRule.onNodeWithTag("visualizer_color_sunset_amber").performClick()
        assertEquals(VisualizerColorPreset.SUNSET_AMBER, stateHolder.value.config.colorPreset)

        composeRule.onNodeWithTag("visualizer_effects_switch").performClick()
        assertFalse(stateHolder.value.config.effectsEnabled)
        composeRule.onNodeWithTag("visualizer_status_badge")
            .assertTextContains("EFFECTS OFF")
    }

    @Test
    fun studioUi_permissionRequired_showsHonestAction_andFullScreenToggles() {
        var permissionRequested = false
        var playToggled = false
        val state = MusicVisualizerUiState(
            config = MusicVisualizerConfig(style = VisualizerStyle.WAVEFORM),
            captureState = VisualizerCaptureState.PERMISSION_REQUIRED,
            activeSource = VisualizerSourceKind.BLUETOOTH,
            statusDetail = "Microphone / audio permission is required by Android to read live audio waves."
        )

        composeRule.setContent {
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    MusicVisualizerStudioContent(
                        state = state,
                        trackInfo = VisualizerTrackInfo(
                            title = "Skyline Drive",
                            artist = "BT Stream",
                            sourceLabel = "Bluetooth",
                            isPlaying = true
                        ),
                        onUpdateConfig = {},
                        onRequestPermission = { permissionRequested = true },
                        onRetryCapture = {},
                        onPlayPause = { playToggled = true },
                        onPrevious = {},
                        onNext = {},
                        onOpenSoundStudio = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("visualizer_status_badge")
            .assertTextContains("PERMISSION NEEDED")
        composeRule.onNodeWithTag("visualizer_grant_permission_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(permissionRequested)

        composeRule.onNodeWithTag("visualizer_play_pause_button").performClick()
        assertTrue(playToggled)

        composeRule.onNodeWithTag("visualizer_fullscreen_button").performClick()
        composeRule.onNodeWithTag("visualizer_fullscreen_container").assertIsDisplayed()
        composeRule.onNodeWithTag("visualizer_exit_fullscreen_button").performClick()
        composeRule.onNodeWithTag("visualizer_style_strip").assertIsDisplayed()
    }
}
