package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ambient.AmbientSoundCategory
import com.example.ambient.AmbientSoundStore
import com.example.ambient.AmbientSoundTrack
import com.example.ambient.AmbientStudioCodec
import com.example.ambient.AmbientStudioConfig
import com.example.ambient.AmbientStudioUiState
import com.example.ambient.builtInAmbientTracks
import com.example.ambient.formatRemainingTimer
import com.example.ambient.resolveBuiltInRawResId
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.ambient.AmbientSoundStudioContent
import com.example.ui.theme.AutoDeckTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AmbientSoundStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun builtInTracksContainAllSevenRequestedOfflineSounds() {
        val titles = builtInAmbientTracks.map { it.title }
        assertEquals(7, builtInAmbientTracks.size)
        assertTrue("Rain" in titles)
        assertTrue("Forest" in titles)
        assertTrue("Ocean Waves" in titles)
        assertTrue("Water Stream" in titles)
        assertTrue("Wind" in titles)
        assertTrue("Fireplace" in titles)
        assertTrue("White Noise" in titles)

        val context = ApplicationProvider.getApplicationContext<Context>()
        builtInAmbientTracks.forEach { track ->
            val resId = resolveBuiltInRawResId(track.rawResName)
            assertNotNull("Expected raw resource mapping for ${track.title}", resId)
            val afd = context.resources.openRawResourceFd(resId!!)
            afd.use {
                assertTrue("Expected non-empty WAV for ${track.title}", it.length > 1000L)
            }
        }
    }

    @Test
    fun codecAndStoreRoundTripAndHandleCorruptJson() {
        val imported = AmbientSoundTrack(
            id = "usb_test01",
            title = "Evening Thunder",
            subtitle = "Imported from USB / Local storage",
            category = AmbientSoundCategory.IMPORTED,
            rawResName = null,
            customUri = "content://com.android.externalstorage.documents/document/usb%3Athunder.wav",
            isBuiltIn = false,
            defaultVolume = 0.8f
        )
        val config = AmbientStudioConfig(
            masterVolume = 0.65f,
            trackVolumes = mapOf("rain" to 0.9f, "fireplace" to 0.45f, "usb_test01" to 0.8f),
            importedTracks = listOf(imported),
            lastSleepTimerMinutes = 30
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AmbientSoundStore(context)
        store.save(config)
        val loaded = store.load()

        assertEquals(0.65f, loaded.masterVolume, 0.001f)
        assertEquals(0.9f, loaded.trackVolumes["rain"] ?: 0f, 0.001f)
        assertEquals(0.45f, loaded.trackVolumes["fireplace"] ?: 0f, 0.001f)
        assertEquals(1, loaded.importedTracks.size)
        assertEquals("Evening Thunder", loaded.importedTracks.first().title)
        assertEquals(30, loaded.lastSleepTimerMinutes)

        val fallback = AmbientStudioCodec.decode("{not valid json")
        assertEquals(0.8f, fallback.masterVolume, 0.001f)
        assertTrue(fallback.importedTracks.isEmpty())

        assertEquals("05:09", formatRemainingTimer(309))
        assertEquals("1:02:03", formatRemainingTimer(3723))
    }

    @Test
    fun uiSupportsMixingMultipleSoundsSleepTimerFullScreenAndStopAll() {
        var importClicked = false
        var stopAllClicked = false

        composeRule.setContent {
            var state by remember { mutableStateOf(AmbientStudioUiState()) }
            AutoDeckTheme {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    AmbientSoundStudioContent(
                    uiState = state,
                    onToggleTrack = { id ->
                        val next = if (id in state.playingTrackIds) {
                            state.playingTrackIds - id
                        } else {
                            state.playingTrackIds + id
                        }
                        state = state.copy(playingTrackIds = next, isMasterPaused = false)
                    },
                    onTrackVolumeChange = { id, vol ->
                        state = state.copy(trackVolumes = state.trackVolumes + (id to vol))
                    },
                    onMasterVolumeChange = { vol ->
                        state = state.copy(masterVolume = vol)
                    },
                    onToggleMasterPlayPause = {
                        state = if (state.playingTrackIds.isEmpty()) {
                            state.copy(playingTrackIds = setOf("rain"), isMasterPaused = false)
                        } else {
                            state.copy(isMasterPaused = !state.isMasterPaused)
                        }
                    },
                    onStopAll = {
                        stopAllClicked = true
                        state = state.copy(
                            playingTrackIds = emptySet(),
                            isMasterPaused = false,
                            sleepTimerMinutes = 0,
                            sleepTimerRemainingSec = 0
                        )
                    },
                    onSelectSleepTimer = { mins ->
                        state = state.copy(
                            sleepTimerMinutes = mins,
                            sleepTimerRemainingSec = mins * 60
                        )
                    },
                    onImportUsbAudio = { importClicked = true },
                    onRemoveImportedTrack = { id ->
                        state = state.copy(importedTracks = state.importedTracks.filterNot { it.id == id })
                    },
                    onDismissError = { state = state.copy(errorNotice = null) },
                    onBack = {}
                    )
                }
            }
        }

        // Initial idle state
        composeRule.onNodeWithTag("ambient_status_badge").assertTextContains("Idle")

        // Mix Rain + Fireplace simultaneously
        composeRule.onNodeWithTag("ambient_track_toggle_rain").performClick()
        composeRule.onNodeWithTag("ambient_track_toggle_fireplace").performClick()
        composeRule.onNodeWithTag("ambient_status_badge").assertTextContains("2 Mixing")

        // Select 30-minute sleep timer and verify countdown badge
        composeRule.onNodeWithTag("ambient_timer_chip_30").performClick()
        composeRule.onNodeWithTag("ambient_timer_countdown").assertIsDisplayed()
        composeRule.onNodeWithTag("ambient_timer_countdown").assertTextContains("30:00")

        // Trigger USB import callback
        composeRule.onNodeWithTag("ambient_import_usb_button").performClick()
        assertTrue(importClicked)

        // Enter & exit minimal full-screen player
        composeRule.onNodeWithTag("ambient_fullscreen_button").performClick()
        composeRule.onNodeWithTag("ambient_fullscreen_player").assertIsDisplayed()
        composeRule.onNodeWithTag("ambient_exit_fullscreen_button").performClick()
        composeRule.onNodeWithTag("ambient_sound_studio_screen").assertIsDisplayed()

        // Stop all active sounds
        composeRule.onNodeWithTag("ambient_stop_all_button").performClick()
        assertTrue(stopAllClicked)
        composeRule.onNodeWithTag("ambient_status_badge").assertTextContains("Idle")
    }
}
