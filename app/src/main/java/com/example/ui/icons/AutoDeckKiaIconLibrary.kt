package com.example.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Single source of truth mapping semantic AutoDeck icon keys to the original Kia-inspired
 * minimal geometric vector family ([AutoDeckKiaNavGlyphs] and [AutoDeckKiaVehicleMediaGlyphs]).
 */
object AutoDeckKiaIconLibrary {

    val allKeys: List<String> = listOf(
        "maps", "navigation", "phone", "projection", "voice_memo",
        "climate", "valet", "quiet", "radio", "media",
        "vehicle_care", "sound_studio", "parking", "trip", "creta_voice",
        "connectivity", "weather", "clock", "apps", "settings",
        "star", "compass", "video", "tools", "wifi",
        "usb", "document", "home", "widgets", "menu",
        "search", "camera", "battery", "fuel", "speaker",
        "calendar", "person", "location", "layers", "palette",
        "image", "sparkles", "shield", "info", "warning"
    )

    fun resolve(key: String, filled: Boolean = false): ImageVector = when (key) {
        "maps" -> AutoDeckKiaNavGlyphs.map(filled = filled)
        "navigation" -> AutoDeckKiaNavGlyphs.navigation(filled = filled)
        "phone" -> AutoDeckKiaVehicleMediaGlyphs.phone(filled = filled)
        "projection" -> AutoDeckKiaVehicleMediaGlyphs.projection(filled = filled)
        "voice_memo" -> AutoDeckKiaVehicleMediaGlyphs.mic(filled = filled)
        "climate" -> AutoDeckKiaVehicleMediaGlyphs.climate(filled = filled)
        "valet" -> AutoDeckKiaNavGlyphs.lock(filled = filled)
        "quiet" -> AutoDeckKiaVehicleMediaGlyphs.bell(muted = true)
        "radio" -> AutoDeckKiaVehicleMediaGlyphs.radio(filled = filled)
        "media" -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = filled)
        "vehicle_care" -> AutoDeckKiaVehicleMediaGlyphs.car(filled = filled)
        "sound_studio" -> AutoDeckKiaVehicleMediaGlyphs.equalizer()
        "parking" -> AutoDeckKiaNavGlyphs.parking(filled = filled)
        "trip" -> AutoDeckKiaNavGlyphs.trip(filled = filled)
        "creta_voice" -> AutoDeckKiaVehicleMediaGlyphs.voiceWave(filled = filled)
        "connectivity" -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = filled)
        "weather" -> AutoDeckKiaVehicleMediaGlyphs.cloud(filled = filled)
        "clock" -> AutoDeckKiaVehicleMediaGlyphs.clock(filled = filled)
        "apps" -> AutoDeckKiaNavGlyphs.gridApps(filled = filled)
        "settings" -> AutoDeckKiaNavGlyphs.settings(filled = filled)
        "star" -> AutoDeckKiaNavGlyphs.star(filled = filled)
        "compass" -> AutoDeckKiaNavGlyphs.compass(filled = filled)
        "video" -> AutoDeckKiaVehicleMediaGlyphs.video(filled = filled)
        "tools" -> AutoDeckKiaVehicleMediaGlyphs.wrench(filled = filled)
        "wifi" -> AutoDeckKiaVehicleMediaGlyphs.wifi(connected = filled)
        "usb" -> AutoDeckKiaVehicleMediaGlyphs.usb()
        "document" -> AutoDeckKiaVehicleMediaGlyphs.document(filled = filled)
        "home" -> AutoDeckKiaNavGlyphs.home(filled = filled)
        "widgets" -> AutoDeckKiaNavGlyphs.widgets(filled = filled)
        "menu" -> AutoDeckKiaNavGlyphs.menu(filled = filled)
        "search" -> AutoDeckKiaNavGlyphs.search(filled = filled)
        "camera" -> AutoDeckKiaNavGlyphs.camera(filled = filled)
        "battery" -> AutoDeckKiaVehicleMediaGlyphs.battery()
        "fuel" -> AutoDeckKiaVehicleMediaGlyphs.fuel()
        "speaker" -> AutoDeckKiaVehicleMediaGlyphs.speaker(filled = filled)
        "calendar" -> AutoDeckKiaNavGlyphs.calendar(filled = filled)
        "person" -> AutoDeckKiaNavGlyphs.person(filled = filled)
        "location" -> AutoDeckKiaNavGlyphs.locationPin(filled = filled)
        "layers" -> AutoDeckKiaNavGlyphs.layers(filled = filled)
        "palette" -> AutoDeckKiaNavGlyphs.palette(filled = filled)
        "image" -> AutoDeckKiaNavGlyphs.image(filled = filled)
        "sparkles" -> AutoDeckKiaNavGlyphs.sparkles()
        "shield" -> AutoDeckKiaNavGlyphs.shield(filled = filled)
        "info" -> AutoDeckKiaNavGlyphs.info(filled = filled)
        "warning" -> AutoDeckKiaNavGlyphs.warning(filled = filled)
        else -> AutoDeckKiaNavGlyphs.gridApps(filled = filled)
    }
}
