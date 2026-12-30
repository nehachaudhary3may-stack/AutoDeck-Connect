package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.connectivity.ConnectivityTransportSummary
import com.example.data.LauncherPreferencesRepository
import com.example.launcher.InstalledApp
import com.example.menu.InstalledAppMenuCustomization
import com.example.menu.MenuReorderHelper
import com.example.menu.MenuShortcutCustomization
import com.example.menu.QuietModeConfig
import com.example.menu.ValetModeConfig
import com.example.menu.ValetPinHasher
import com.example.menu.VehicleMenuStorageCodec
import com.example.menu.VehicleShortcutCategory
import com.example.menu.VehicleShortcutId
import com.example.notifications.NotificationPriority
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.SmartNotificationItem
import com.example.ui.icons.UniversalIconMode
import com.example.ui.icons.UniversalIconRegistry
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.voicememo.VoiceMemoCodec
import com.example.voicememo.VoiceMemoItem
import com.example.weather.ManualWeatherReading
import com.example.weather.SavedOfflineForecast
import com.example.weather.WeatherCentreCodec
import com.example.weather.WeatherCentreLocalData
import com.example.weather.WeatherCentreStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class PremiumVehicleAndAppsMenuTest {

    @Test
    fun allEighteenDefaultVehicleShortcutsArePresentAndOrdered() {
        assertEquals(18, VehicleShortcutId.entries.size)
        val primary = VehicleShortcutId.entries.filter { it.category == VehicleShortcutCategory.PRIMARY }
        val additional = VehicleShortcutId.entries.filter { it.category == VehicleShortcutCategory.ADDITIONAL }
        assertEquals(10, primary.size)
        assertEquals(8, additional.size)

        val expectedKeys = listOf(
            "autodeck_maps", "navigation", "phone", "phone_projection", "voice_memo",
            "climate", "valet_mode", "quiet_mode", "radio", "media",
            "vehicle_care", "sound_studio", "parking", "trip_computer", "creta_voice",
            "connectivity_centre", "weather_centre", "clock_studio"
        )
        assertEquals(expectedKeys, VehicleShortcutId.defaultOrderKeys)
    }

    @Test
    fun normalizeOrderRestoresMissingShortcutsAndDeduplicates() {
        val normalized = VehicleShortcutId.normalizeOrder(listOf("media", "climate", "media", "unknown_key"))
        assertEquals(18, normalized.size)
        assertEquals(VehicleShortcutId.MEDIA, normalized[0])
        assertEquals(VehicleShortcutId.CLIMATE, normalized[1])
        assertTrue(normalized.contains(VehicleShortcutId.AUTODECK_MAPS))
    }

    @Test
    fun reorderHelperMovesItemsAccurately() {
        val initial = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "a", "c", "d"), MenuReorderHelper.moveKeyByDelta(initial, "b", -1))
        assertEquals(listOf("a", "c", "b", "d"), MenuReorderHelper.moveKeyByDelta(initial, "b", +1))
        assertEquals(initial, MenuReorderHelper.moveKeyByDelta(initial, "a", -1))
        assertEquals(initial, MenuReorderHelper.moveKeyByDelta(initial, "d", +1))
    }

    @Test
    fun whiteModeAndVioletModeHaveProperContrastAndThemeFlags() {
        val white = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.WHITE_MODE)
        val violet = AutoDeckThemeEngine.resolvePalette(AutoDeckThemeId.VIOLET_MODE)

        assertTrue(white.isLightTheme)
        assertFalse(violet.isLightTheme)

        val whiteContrast = AutoDeckThemeEngine.contrastRatio(white.textPrimary, white.panelMid)
        val violetContrast = AutoDeckThemeEngine.contrastRatio(violet.textPrimary, violet.panelMid)
        assertTrue("White mode contrast $whiteContrast should be >= 7.0", whiteContrast >= 7.0f)
        assertTrue("Violet mode contrast $violetContrast should be >= 7.0", violetContrast >= 7.0f)

        assertEquals(AutoDeckIconStyle.OUTLINE_MINIMAL, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.WHITE_MODE))
        assertEquals(AutoDeckIconStyle.FILLED_SOLID, AutoDeckThemeEngine.recommendedIconStyleForTheme(AutoDeckThemeId.VIOLET_MODE))
    }

    @Test
    fun universalIconModesResolveAndHavePairedVectors() {
        assertEquals(UniversalIconMode.OUTLINE, UniversalIconMode.fromIconStyle(AutoDeckIconStyle.OUTLINE_MINIMAL))
        assertEquals(UniversalIconMode.FILLED, UniversalIconMode.fromIconStyle(AutoDeckIconStyle.FILLED_SOLID))
        assertEquals(UniversalIconMode.MONOCHROME, UniversalIconMode.fromIconStyle(AutoDeckIconStyle.MINIMAL_MONOCHROME))
        assertEquals(UniversalIconMode.CUSTOM, UniversalIconMode.fromIconStyle(AutoDeckIconStyle.CUSTOM_UPLOADED))

        UniversalIconRegistry.allKeys.forEach { key ->
            val outline = UniversalIconRegistry.resolve(key, filled = false)
            val filled = UniversalIconRegistry.resolve(key, filled = true)
            assertTrue(outline.name.isNotBlank())
            assertTrue(filled.name.isNotBlank())
        }
    }

    @Test
    fun valetModePinIsSaltedHashedAndRejectsWrongPins() {
        assertTrue(ValetPinHasher.isValidPinFormat("2580"))
        assertFalse(ValetPinHasher.isValidPinFormat("12a4"))
        assertFalse(ValetPinHasher.isValidPinFormat("123"))

        val salt1 = ValetPinHasher.generateSaltHex()
        val salt2 = ValetPinHasher.generateSaltHex()
        assertNotEquals(salt1, salt2)

        val hash = ValetPinHasher.hashPin("2580", salt1)
        assertFalse(hash.contains("2580"))
        assertTrue(ValetPinHasher.verify("2580", hash, salt1))
        assertFalse(ValetPinHasher.verify("9999", hash, salt1))
        assertFalse(ValetPinHasher.verify("2580", hash, salt2))
    }

    @Test
    fun quietModeSilencesClicksAndPreservesEssentialVehicleWarnings() {
        val alerts = listOf(
            SmartNotificationItem(
                key = "doc_1", packageName = "com.example", appName = "Vehicle Care",
                title = "PUC Expiry", text = "PUC expires in 5 days", postTimeMs = 100L,
                isClearable = true, isOngoing = false,
                sourceCategory = NotificationSourceCategory.DOCUMENT,
                priority = NotificationPriority.HIGH
            ),
            SmartNotificationItem(
                key = "maint_high", packageName = "com.example", appName = "Maintenance",
                title = "Overdue Service", text = "Oil change overdue", postTimeMs = 100L,
                isClearable = true, isOngoing = false,
                sourceCategory = NotificationSourceCategory.MAINTENANCE,
                priority = NotificationPriority.HIGH
            ),
            SmartNotificationItem(
                key = "music_1", packageName = "com.example", appName = "Music",
                title = "Now Playing", text = "Song", postTimeMs = 100L,
                isClearable = true, isOngoing = true,
                sourceCategory = NotificationSourceCategory.MUSIC,
                priority = NotificationPriority.LOW
            ),
            SmartNotificationItem(
                key = "app_1", packageName = "com.other", appName = "Chat",
                title = "Message", text = "Hello", postTimeMs = 100L,
                isClearable = true, isOngoing = false,
                sourceCategory = NotificationSourceCategory.APP,
                priority = NotificationPriority.NORMAL
            )
        )

        val quietOff = QuietModeConfig(isEnabled = false)
        assertFalse(quietOff.shouldSilenceClickSounds())
        assertEquals(4, quietOff.filterNotifications(alerts).size)

        val quietOn = QuietModeConfig(isEnabled = true, muteClickSounds = true, suppressNonEssentialNotifications = true)
        assertTrue(quietOn.shouldSilenceClickSounds())
        val kept = quietOn.filterNotifications(alerts)
        assertEquals(2, kept.size)
        assertTrue(kept.any { it.key == "doc_1" })
        assertTrue(kept.any { it.key == "maint_high" })
    }

    @Test
    fun menuCustomizationsValetQuietAndResetPersistAcrossRepositoryReads() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val repo = LauncherPreferencesRepository(context)

        val customMap = mapOf(
            "media" to MenuShortcutCustomization(
                shortcutKey = "media",
                customName = "Audio Hub",
                iconKey = "sound_studio",
                iconModeOverride = UniversalIconMode.FILLED,
                isHidden = false,
                isPinned = true
            )
        )
        val appCustom = mapOf(
            "com.example.nav" to InstalledAppMenuCustomization(
                packageName = "com.example.nav",
                customName = "Road Nav",
                iconKey = "maps",
                iconModeOverride = UniversalIconMode.MONOCHROME
            )
        )
        val reordered = MenuReorderHelper.moveKeyByDelta(VehicleShortcutId.defaultOrderKeys, "media", -3)
        repo.saveVehicleMenuOrder(reordered)
        repo.saveVehicleMenuCustomizations(customMap)
        repo.saveInstalledAppOrder(listOf("com.b", "com.a"))
        repo.saveInstalledAppCustomizations(appCustom)

        val salt = ValetPinHasher.generateSaltHex()
        val valet = ValetModeConfig(
            isEnabled = true,
            pinHashHex = ValetPinHasher.hashPin("4321", salt),
            pinSaltHex = salt,
            hiddenVehicleShortcutKeys = setOf("phone", "voice_memo"),
            hiddenAppPackages = setOf("com.private.app")
        )
        repo.saveValetModeConfig(valet)
        repo.saveQuietModeConfig(QuietModeConfig(isEnabled = true))

        val loaded = repo.currentPreferences()
        assertEquals(reordered, loaded.vehicleMenuOrder)
        assertEquals("Audio Hub", loaded.vehicleMenuCustomizations["media"]?.customName)
        assertEquals(true, loaded.vehicleMenuCustomizations["media"]?.isPinned)
        assertEquals(listOf("com.b", "com.a"), loaded.installedAppOrder)
        assertEquals("Road Nav", loaded.installedAppCustomizations["com.example.nav"]?.customName)
        assertTrue(loaded.valetModeConfig.isEnabled)
        assertTrue(loaded.quietModeConfig.isEnabled)

        // Reset menu must restore defaults without touching Valet or Quiet Mode!
        repo.resetVehicleAndAppsMenuToDefault()
        val afterReset = repo.currentPreferences()
        assertEquals(VehicleShortcutId.defaultOrderKeys, afterReset.vehicleMenuOrder)
        assertTrue(afterReset.vehicleMenuCustomizations.isEmpty())
        assertTrue(afterReset.installedAppOrder.isEmpty())
        assertTrue(afterReset.valetModeConfig.isEnabled)
        assertTrue(afterReset.quietModeConfig.isEnabled)
    }

    @Test
    fun voiceMemoCodecRoundTripsAccurately() {
        val items = listOf(
            VoiceMemoItem("m1", "Service Checklist", "/tmp/m1.m4a", 12_500L, 1700000000000L),
            VoiceMemoItem("m2", "Parking Level", "/tmp/m2.m4a", 4_200L, 1700000050000L)
        )
        val decoded = VoiceMemoCodec.decode(VoiceMemoCodec.encode(items))
        assertEquals(items, decoded)
    }

    @Test
    fun weatherCentrePersistsOfflineManualAndForecastEntriesWithHonestBadges() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = WeatherCentreStore(context)

        val now = 1_760_000_000_000L
        store.saveManualReading(
            ManualWeatherReading(
                locationLabel = "Pune",
                temperatureC = 27.0,
                conditionLabel = "Partly Cloudy",
                humidityPercent = 58,
                recordedAtEpochMs = now
            )
        )
        store.addForecast(
            SavedOfflineForecast(
                id = "fc1",
                dayLabel = "Mon, 21 Dec",
                minTempC = 16.0,
                maxTempC = 29.0,
                condition = "Clear",
                notes = "Highway fog early morning",
                savedAtEpochMs = now
            )
        )

        val loaded = store.load()
        assertEquals("Pune", loaded.manualReading?.locationLabel)
        assertEquals(27.0, loaded.manualReading?.temperatureC)
        assertEquals(1, loaded.savedForecasts.size)

        val manualBadge = WeatherCentreCodec.freshnessLabel(false, true, now, now + 120_000L)
        assertTrue(manualBadge.startsWith("Offline • Manual"))

        val staleBadge = WeatherCentreCodec.freshnessLabel(false, false, now, now + 5 * 3_600_000L)
        assertTrue(staleBadge.startsWith("Stale"))

        val liveBadge = WeatherCentreCodec.freshnessLabel(true, false, now, now + 5 * 60_000L)
        assertTrue(liveBadge.startsWith("Live"))

        store.deleteForecast("fc1")
        assertTrue(store.load().savedForecasts.isEmpty())

        // Codec sanity check for empty payloads
        assertEquals(WeatherCentreLocalData(), WeatherCentreCodec.decode(""))
    }

    @Test
    fun codecHandlesMalformedJsonGracefully() {
        assertTrue(VehicleMenuStorageCodec.decodeVehicleCustomizations("{bad").isEmpty())
        assertTrue(VehicleMenuStorageCodec.decodeAppCustomizations("{bad").isEmpty())
        assertFalse(VehicleMenuStorageCodec.decodeValetConfig("{bad").isEnabled)
        assertFalse(VehicleMenuStorageCodec.decodeQuietConfig("{bad").isEnabled)
        assertTrue(VoiceMemoCodec.decode("{bad").isEmpty())
    }
}
