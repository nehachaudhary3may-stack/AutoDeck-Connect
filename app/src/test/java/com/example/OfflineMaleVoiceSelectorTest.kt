package com.example

import com.example.startup.OfflineMaleVoiceSelector
import com.example.startup.StartupVoiceAnnouncer
import com.example.startup.TtsVoiceDescriptor
import com.example.startup.VoiceGenderHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineMaleVoiceSelectorTest {

    @Test
    fun prefersInstalledOfflineIndianEnglishMaleOverFemaleAndOtherAccents() {
        val voices = listOf(
            TtsVoiceDescriptor("en-in-x-ena-local", "en", "IN", 400, isNetworkRequired = false),
            TtsVoiceDescriptor("en-in-x-enc-local", "en", "IN", 500, isNetworkRequired = false),
            TtsVoiceDescriptor("en-us-x-iom-local", "en", "US", 500, isNetworkRequired = false),
            TtsVoiceDescriptor("en-gb-x-gbb-local", "en", "GB", 500, isNetworkRequired = false),
            TtsVoiceDescriptor("en-in-x-end-network", "en", "IN", 500, isNetworkRequired = true),
            TtsVoiceDescriptor("en-in-x-end-local", "en", "IN", 400, isNetworkRequired = false)
        )

        val selected = OfflineMaleVoiceSelector.selectBestOfflineMaleVoice(voices)
        assertNotNull(selected)
        assertEquals("en-in-x-end-local", selected!!.descriptor.name)
        assertTrue(selected.isIndianEnglish)
        assertEquals(VoiceGenderHint.MALE, selected.gender)
    }

    @Test
    fun fallsBackToAnotherInstalledOfflineMaleVoiceWhenIndianMaleUnavailable() {
        val voices = listOf(
            TtsVoiceDescriptor("en-in-x-ena-local", "en", "IN", 500, isNetworkRequired = false),
            TtsVoiceDescriptor("en-in-x-end-network", "en", "IN", 500, isNetworkRequired = true),
            TtsVoiceDescriptor(
                "en-in-x-ene-local",
                "en",
                "IN",
                400,
                isNetworkRequired = false,
                features = setOf("notInstalled")
            ),
            TtsVoiceDescriptor("en-gb-x-gbb-local", "en", "GB", 400, isNetworkRequired = false),
            TtsVoiceDescriptor("en-us-x-sfg-local", "en", "US", 500, isNetworkRequired = false)
        )

        val selected = OfflineMaleVoiceSelector.selectBestOfflineMaleVoice(voices)
        assertNotNull(selected)
        assertEquals("en-gb-x-gbb-local", selected!!.descriptor.name)
        assertFalse(selected.isIndianEnglish)
        assertEquals(VoiceGenderHint.MALE, selected.gender)
    }

    @Test
    fun rejectsAllNetworkAndNotInstalledVoices() {
        val voices = listOf(
            TtsVoiceDescriptor("en-in-x-end-network", "en", "IN", 500, isNetworkRequired = false),
            TtsVoiceDescriptor("en-us-x-iom-local", "en", "US", 500, isNetworkRequired = true),
            TtsVoiceDescriptor(
                "en-in-x-end-local",
                "en",
                "IN",
                500,
                isNetworkRequired = false,
                features = setOf("notInstalled")
            )
        )

        assertNull(OfflineMaleVoiceSelector.selectBestOfflineMaleVoice(voices))
    }

    @Test
    fun classifiesNamedAndFeatureTaggedVoicesWithoutConfusingFemaleWithMale() {
        val femaleTagged = TtsVoiceDescriptor(
            "oem-en-in-female-voice",
            "en",
            "IN",
            400,
            isNetworkRequired = false,
            features = setOf("gender=female")
        )
        val maleNamed = TtsVoiceDescriptor(
            "en-in-rishi-local",
            "en",
            "IN",
            400,
            isNetworkRequired = false
        )

        assertEquals(VoiceGenderHint.FEMALE, OfflineMaleVoiceSelector.classifyGender(femaleTagged))
        assertEquals(VoiceGenderHint.MALE, OfflineMaleVoiceSelector.classifyGender(maleNamed))

        val selected = OfflineMaleVoiceSelector.selectBestOfflineMaleVoice(listOf(femaleTagged, maleNamed))
        assertNotNull(selected)
        assertEquals("en-in-rishi-local", selected!!.descriptor.name)
    }

    @Test
    fun preservesExistingWelcomeSpeechText() {
        assertEquals(
            "Welcome, Kapil Deol, to the Hyundai Creta. Have a nice drive.",
            StartupVoiceAnnouncer.buildDriverWelcomeSpeech("Kapil Deol")
        )
    }
}
