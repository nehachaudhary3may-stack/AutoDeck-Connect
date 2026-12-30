package com.example.ui.vehiclecare

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VehicleCameraPreset(
    val key: String,
    val azimuthDeg: Float,
    val pitchDeg: Float,
    val zoomFactor: Float
) {
    SHOWROOM_360(key = "360", azimuthDeg = 38f, pitchDeg = 16f, zoomFactor = 1.0f),
    FRONT(key = "front", azimuthDeg = 0f, pitchDeg = 11f, zoomFactor = 1.04f),
    REAR(key = "rear", azimuthDeg = 180f, pitchDeg = 12f, zoomFactor = 1.04f),
    LEFT(key = "left", azimuthDeg = 90f, pitchDeg = 10f, zoomFactor = 0.96f),
    RIGHT(key = "right", azimuthDeg = 270f, pitchDeg = 10f, zoomFactor = 0.96f)
}

@Immutable
data class VehiclePaintOption(
    val id: String,
    val displayName: String,
    val swatchColor: Color,
    val linearR: Float,
    val linearG: Float,
    val linearB: Float,
    val metallic: Float = 0.22f,
    val roughness: Float = 0.24f
)

object VehiclePaintCatalog {
    val POLAR_WHITE = VehiclePaintOption(
        id = "polar_white",
        displayName = "Polar White",
        swatchColor = Color(0xFFF3F5F7),
        linearR = 0.90f,
        linearG = 0.91f,
        linearB = 0.93f,
        metallic = 0.14f,
        roughness = 0.22f
    )

    val WARM_BEIGE = VehiclePaintOption(
        id = "warm_beige",
        displayName = "Warm Beige",
        swatchColor = Color(0xFFD8C2A3),
        linearR = 0.68f,
        linearG = 0.54f,
        linearB = 0.37f,
        metallic = 0.24f,
        roughness = 0.26f
    )

    val TYPHOON_SILVER = VehiclePaintOption(
        id = "typhoon_silver",
        displayName = "Typhoon Silver",
        swatchColor = Color(0xFFB7C0C9),
        linearR = 0.48f,
        linearG = 0.53f,
        linearB = 0.58f,
        metallic = 0.62f,
        roughness = 0.24f
    )

    val TITAN_GREY = VehiclePaintOption(
        id = "titan_grey",
        displayName = "Titan Grey",
        swatchColor = Color(0xFF5A626B),
        linearR = 0.11f,
        linearG = 0.13f,
        linearB = 0.15f,
        metallic = 0.50f,
        roughness = 0.28f
    )

    val PHANTOM_BLACK = VehiclePaintOption(
        id = "phantom_black",
        displayName = "Phantom Black",
        swatchColor = Color(0xFF1D2127),
        linearR = 0.018f,
        linearG = 0.020f,
        linearB = 0.024f,
        metallic = 0.36f,
        roughness = 0.20f
    )

    val LAVA_ORANGE = VehiclePaintOption(
        id = "lava_orange",
        displayName = "Lava Orange",
        swatchColor = Color(0xFFD44E28),
        linearR = 0.66f,
        linearG = 0.09f,
        linearB = 0.025f,
        metallic = 0.28f,
        roughness = 0.24f
    )

    val GALAXY_BLUE = VehiclePaintOption(
        id = "galaxy_blue",
        displayName = "Galaxy Blue",
        swatchColor = Color(0xFF234D82),
        linearR = 0.022f,
        linearG = 0.085f,
        linearB = 0.24f,
        metallic = 0.40f,
        roughness = 0.23f
    )

    val MULBERRY_RED = VehiclePaintOption(
        id = "mulberry_red",
        displayName = "Mulberry Red",
        swatchColor = Color(0xFF7B1F2E),
        linearR = 0.20f,
        linearG = 0.018f,
        linearB = 0.032f,
        metallic = 0.34f,
        roughness = 0.24f
    )

    val ALL_OPTIONS: List<VehiclePaintOption> = listOf(
        POLAR_WHITE,
        WARM_BEIGE,
        TYPHOON_SILVER,
        TITAN_GREY,
        PHANTOM_BLACK,
        LAVA_ORANGE,
        GALAXY_BLUE,
        MULBERRY_RED
    )

    fun resolveFromName(rawColour: String?): VehiclePaintOption {
        val norm = rawColour?.trim()?.lowercase().orEmpty()
        if (norm.isEmpty()) return POLAR_WHITE
        ALL_OPTIONS.firstOrNull {
            it.displayName.equals(norm, ignoreCase = true) ||
                it.id.equals(norm, ignoreCase = true)
        }?.let { return it }

        return when {
            "white" in norm -> POLAR_WHITE
            "beige" in norm || "cream" in norm || "champagne" in norm -> WARM_BEIGE
            "silver" in norm -> TYPHOON_SILVER
            "grey" in norm || "gray" in norm || "titan" in norm -> TITAN_GREY
            "black" in norm || "phantom" in norm -> PHANTOM_BLACK
            "orange" in norm -> LAVA_ORANGE
            "blue" in norm -> GALAXY_BLUE
            "red" in norm || "mulberry" in norm || "maroon" in norm -> MULBERRY_RED
            else -> POLAR_WHITE
        }
    }
}

object Vehicle3DCameraMath {
    const val MIN_PITCH_DEG = 6f
    const val MAX_PITCH_DEG = 62f
    const val MIN_ZOOM = 0.60f
    const val MAX_ZOOM = 2.20f
    const val BASE_ORBIT_RADIUS = 1.68f
    const val TARGET_CENTER_Y = 0.0f

    fun normalizeAzimuthDeg(deg: Float): Float {
        val wrapped = deg % 360f
        return if (wrapped < 0f) wrapped + 360f else wrapped
    }

    fun shortestAngleDeltaDeg(fromDeg: Float, toDeg: Float): Float {
        val diff = ((toDeg - fromDeg + 540f) % 360f) - 180f
        return diff
    }

    fun clampPitchDeg(pitchDeg: Float): Float =
        pitchDeg.coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)

    fun clampZoom(zoom: Float): Float =
        zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    /**
     * Computes camera world position (eyeX, eyeY, eyeZ) orbiting around target (0, 0, 0)
     * in glTF / Filament coordinates where +Z is vehicle front, -Z is rear, +X is left, -X is right.
     */
    fun computeEyePosition(
        azimuthDeg: Float,
        pitchDeg: Float,
        zoomFactor: Float,
        baseRadius: Float = BASE_ORBIT_RADIUS
    ): Triple<Double, Double, Double> {
        val safeZoom = clampZoom(zoomFactor)
        val radius = baseRadius / safeZoom
        val azRad = azimuthDeg * (PI / 180.0)
        val pitchRad = clampPitchDeg(pitchDeg) * (PI / 180.0)

        val horiz = radius * cos(pitchRad)
        val eyeX = horiz * sin(azRad)
        val eyeY = TARGET_CENTER_Y + radius * sin(pitchRad)
        val eyeZ = horiz * cos(azRad)
        return Triple(eyeX, eyeY, eyeZ)
    }
}
