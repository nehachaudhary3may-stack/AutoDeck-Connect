package com.example

import android.media.AudioManager
import androidx.media3.common.C
import androidx.media3.common.util.Util
import com.example.data.LauncherPreferences
import com.example.data.ShortcutSlot
import com.example.data.VideoScaleMode
import com.example.launcher.AppLauncherRepository
import com.example.launcher.InstalledApp
import com.example.startup.DeviceVideoCapabilities
import com.example.startup.StartupVoiceAnnouncer
import com.example.startup.VideoTrackSpec
import com.example.startup.WelcomeVideoCompatibilitySelector
import com.example.system.SystemStatusState
import com.example.system.UiSoundEngine
import com.example.system.VolumeUiState
import com.example.ui.welcome.WelcomeVideoAudioConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun androidAutoKnownPackages_includeMajorHeadUnitBridges() {
        val bridges = AppLauncherRepository.ANDROID_AUTO_PACKAGES
        assertTrue(bridges.contains("com.zjinnova.zlink"))
        assertTrue(bridges.contains("com.zjinnova.zlink5"))
        assertTrue(bridges.contains("com.zjinnova.tlink"))
        assertTrue(bridges.contains("com.carlink.carlink"))
        assertTrue(bridges.contains("cn.manstep.phonemirrorBox"))
        assertTrue(bridges.contains("gb.xxy.hr"))
        assertTrue(bridges.contains("com.google.android.projection.gearhead"))
    }

    @Test
    fun androidAutoKeywords_coverZLinkTLinkAndCarLink() {
        val keywords = AppLauncherRepository.ANDROID_AUTO_KEYWORDS
        assertTrue(keywords.contains("zlink"))
        assertTrue(keywords.contains("tlink"))
        assertTrue(keywords.contains("carlink"))
        assertTrue(keywords.contains("autokit"))
        assertTrue(keywords.contains("headunit"))
    }

    @Test
    fun radioAndPhoneSlots_supportHeadUnitAppsAndCustomOverrides() {
        assertTrue(AppLauncherRepository.RADIO_PACKAGES.contains("com.syu.radio"))
        assertTrue(AppLauncherRepository.RADIO_KEYWORDS.contains("radio"))
        assertTrue(AppLauncherRepository.PHONE_PACKAGES.contains("com.syu.bt"))
        assertTrue(AppLauncherRepository.PHONE_PACKAGES.contains("com.google.android.dialer"))
        assertTrue(AppLauncherRepository.PHONE_KEYWORDS.contains("phone"))

        val prefs = LauncherPreferences(
            radioPackage = "com.syu.radio",
            phonePackage = "com.syu.bt"
        )
        assertEquals("com.syu.radio", prefs.shortcutPackageFor(ShortcutSlot.RADIO))
        assertEquals("com.syu.bt", prefs.shortcutPackageFor(ShortcutSlot.PHONE))
    }

    @Test
    fun connectivityAndVolumeDefaults_startCleanlyWithoutFakeConnectedState() {
        val status = SystemStatusState()
        assertFalse(status.isWifiConnected)
        assertFalse(status.isBluetoothConnected)
        assertFalse(status.isPhoneConnected)

        val volume = VolumeUiState(currentIndex = 6, maxIndex = 15, volumePercent = 40, isMuted = false)
        assertEquals(40, volume.volumePercent)
        assertFalse(volume.isMuted)
    }

    @Test
    fun appDrawerSearchFilter_matchesByNameAndPackageCaseInsensitively() {
        val apps = listOf(
            InstalledApp("com.google.android.apps.maps", "MapsActivity", "Google Maps", null),
            InstalledApp("com.spotify.music", "MainActivity", "Spotify", null),
            InstalledApp("com.syu.radio", "RadioActivity", "FM Radio", null),
            InstalledApp("com.syu.radio", "DabActivity", "DAB Radio", null)
        )

        assertEquals(4, AppLauncherRepository.filterInstalledApps(apps, "   ").size)

        val radioMatches = AppLauncherRepository.filterInstalledApps(apps, "radio")
        assertEquals(2, radioMatches.size)
        assertTrue(radioMatches[0].uniqueKey != radioMatches[1].uniqueKey)

        val spotifyMatches = AppLauncherRepository.filterInstalledApps(apps, "SPOT")
        assertEquals(1, spotifyMatches.size)
        assertEquals("Spotify", spotifyMatches.first().label)

        val none = AppLauncherRepository.filterInstalledApps(apps, "nonexistent_app_xyz")
        assertTrue(none.isEmpty())
    }

    @Test
    fun uiSoundEngine_masterToggleOverridesVolumeAndSynthesizesSubtleBeep() {
        val defaults = LauncherPreferences()
        assertTrue(defaults.uiSoundsEnabled)
        assertEquals(35, defaults.uiSoundVolumePercent)

        // Master OFF strictly silences regardless of volume level
        assertEquals(0f, UiSoundEngine.computeEffectiveGain(enabled = false, volumePercent = 100), 0.0001f)
        assertEquals(0f, UiSoundEngine.computeEffectiveGain(enabled = false, volumePercent = 35), 0.0001f)
        assertEquals(0f, UiSoundEngine.computeEffectiveGain(enabled = true, volumePercent = 0), 0.0001f)

        val lowGain = UiSoundEngine.computeEffectiveGain(enabled = true, volumePercent = 35)
        val highGain = UiSoundEngine.computeEffectiveGain(enabled = true, volumePercent = 100)
        assertTrue(lowGain > 0f)
        assertTrue(highGain > lowGain)

        val pcm = UiSoundEngine.generateOemBeepPcm()
        assertTrue(pcm.isNotEmpty())
        assertEquals(0, pcm.first().toInt())
    }

    @Test
    fun startupSequencePreferencesAndVoiceGreeting_defaultAndFormatCleanly() {
        val defaults = LauncherPreferences()
        assertEquals("Kapil Deol", defaults.driverName)
        assertTrue(defaults.welcomeAnnouncementEnabled)
        assertTrue(defaults.safetyReminderEnabled)
        assertTrue(defaults.safetyReminderVoiceEnabled)

        assertEquals(
            "Welcome, Kapil Deol, to the Hyundai Creta. Have a nice drive.",
            StartupVoiceAnnouncer.buildDriverWelcomeSpeech("  Kapil Deol  ")
        )
        assertEquals(
            "Welcome to the Hyundai Creta. Have a nice drive.",
            StartupVoiceAnnouncer.buildDriverWelcomeSpeech("   ")
        )
    }

    @Test
    fun welcomeVideoCompatibility_selectsBestCompatibleTierWithoutUnnecessaryDownscale() {
        // Default scale mode preserves original 16:9 aspect ratio without cropping/stretching
        assertEquals(VideoScaleMode.FIT, LauncherPreferences().scaleMode)

        // 1. High-end 4K60 device with >2160px display keeps 4K first with 1080p & 720p fallbacks
        val device4k = object : DeviceVideoCapabilities {
            override fun supportsVideo(spec: VideoTrackSpec, requireHardware: Boolean) = true
            override fun supportsAudio(mimeType: String) = true
            override fun maxDisplayLongEdgePx() = 2560
        }
        val tiers4k = WelcomeVideoCompatibilitySelector.selectCompatibleBundledTiers(device4k)
        assertEquals(
            listOf(
                WelcomeVideoCompatibilitySelector.TIER_BUNDLED_4K,
                WelcomeVideoCompatibilitySelector.TIER_BUNDLED_1080P,
                WelcomeVideoCompatibilitySelector.TIER_BUNDLED_720P
            ),
            tiers4k.map { it.tierKey }
        )

        // 2. Typical 1080p car head unit (does not support 4K60 High L5.1) picks 1080p30 Main L4.0
        val headUnit1080p = object : DeviceVideoCapabilities {
            override fun supportsVideo(spec: VideoTrackSpec, requireHardware: Boolean): Boolean =
                spec.width <= 1920 && spec.height <= 1080 && spec.frameRate <= 30.0
            override fun supportsAudio(mimeType: String) = true
            override fun maxDisplayLongEdgePx() = 1280
        }
        val tiers1080p = WelcomeVideoCompatibilitySelector.selectCompatibleBundledTiers(headUnit1080p)
        assertEquals(
            listOf(
                WelcomeVideoCompatibilitySelector.TIER_BUNDLED_1080P,
                WelcomeVideoCompatibilitySelector.TIER_BUNDLED_720P
            ),
            tiers1080p.map { it.tierKey }
        )

        // 3. Entry-level 720p-capped head unit picks 720p30 Constrained Baseline L3.1 directly
        val headUnit720p = object : DeviceVideoCapabilities {
            override fun supportsVideo(spec: VideoTrackSpec, requireHardware: Boolean): Boolean =
                spec.width <= 1280 && spec.height <= 720 && spec.frameRate <= 30.0
            override fun supportsAudio(mimeType: String) = true
            override fun maxDisplayLongEdgePx() = 1024
        }
        val tiers720p = WelcomeVideoCompatibilitySelector.selectCompatibleBundledTiers(headUnit720p)
        assertEquals(
            listOf(WelcomeVideoCompatibilitySelector.TIER_BUNDLED_720P),
            tiers720p.map { it.tierKey }
        )

        // 4. Previously failed 1080p tier is skipped automatically on subsequent startups
        val afterFailure = WelcomeVideoCompatibilitySelector.selectCompatibleBundledTiers(
            capabilities = headUnit1080p,
            failedTierKeys = setOf(WelcomeVideoCompatibilitySelector.TIER_BUNDLED_1080P)
        )
        assertEquals(
            listOf(WelcomeVideoCompatibilitySelector.TIER_BUNDLED_720P),
            afterFailure.map { it.tierKey }
        )
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @Test
    fun welcomeVideoAudioConfig_routesStartupVideoToStreamMusic() {
        val attributes = WelcomeVideoAudioConfig.buildMedia3AudioAttributes()
        assertEquals(C.USAGE_MEDIA, attributes.usage)
        assertEquals(C.AUDIO_CONTENT_TYPE_MOVIE, attributes.contentType)
        assertEquals(C.ALLOW_CAPTURE_BY_ALL, attributes.allowedCapturePolicy)
        assertEquals(AudioManager.STREAM_MUSIC, WelcomeVideoAudioConfig.STREAM_TYPE)
        assertEquals(C.STREAM_TYPE_MUSIC, Util.getStreamTypeForAudioUsage(attributes.usage))
    }
}
