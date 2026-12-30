package com.example.ui.icons

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.LocalAutoDeckIconStyle
import com.example.ui.theme.LocalAutoDeckTheme
import java.io.File

/**
 * Four-mode universal icon rendering language requested for AutoDeck 2.0:
 * Outline, Filled, Monochrome, and Custom Uploaded Image.
 */
enum class UniversalIconMode(val key: String, val displayName: String) {
    OUTLINE("outline", "Minimal Outline"),
    FILLED("filled", "Filled Icons"),
    MONOCHROME("monochrome", "Monochrome"),
    CUSTOM("custom", "Custom Image");

    companion object {
        fun fromKey(key: String?): UniversalIconMode =
            entries.firstOrNull { it.key == key } ?: OUTLINE

        fun fromIconStyle(style: AutoDeckIconStyle): UniversalIconMode = when (style) {
            AutoDeckIconStyle.OUTLINE_MINIMAL -> OUTLINE
            AutoDeckIconStyle.FILLED_SOLID -> FILLED
            AutoDeckIconStyle.MINIMAL_MONOCHROME -> MONOCHROME
            AutoDeckIconStyle.CUSTOM_UPLOADED -> CUSTOM
            AutoDeckIconStyle.ORIGINAL,
            AutoDeckIconStyle.ROUNDED,
            AutoDeckIconStyle.PREMIUM_GOLD_WHITE,
            AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE,
            AutoDeckIconStyle.BEIGE_PREMIUM,
            AutoDeckIconStyle.FESTIVAL_THEMED,
            AutoDeckIconStyle.SPIDER_MAN -> OUTLINE
        }
    }
}

/**
 * Bounded LRU bitmap cache for user-uploaded shortcut icons so memory stays predictable
 * on budget 10.1" car head units.
 */
object CustomShortcutIconCache {
    private val cache = object : LruCache<String, ImageBitmap>(48) {}

    fun load(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        val key = "${file.absolutePath}:${file.lastModified()}"
        cache.get(key)?.let { return it }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            decoded.asImageBitmap().also { cache.put(key, it) }
        }.getOrNull()
    }

    fun evict(path: String?) {
        if (path.isNullOrBlank()) return
        val snapshot = cache.snapshot()
        snapshot.keys.filter { it.startsWith(path) }.forEach { cache.remove(it) }
    }
}

/**
 * Registry of built-in automotive vector icons with paired Outline & Filled variants.
 */
object UniversalIconRegistry {
    val allKeys: List<String> = listOf(
        "maps", "navigation", "phone", "projection", "voice_memo",
        "climate", "valet", "quiet", "radio", "media",
        "vehicle_care", "sound_studio", "parking", "trip", "creta_voice",
        "connectivity", "weather", "clock", "apps", "settings",
        "star", "compass", "video"
    )

    fun labelFor(key: String): String = when (key) {
        "maps" -> "Maps"
        "navigation" -> "Route"
        "phone" -> "Phone"
        "projection" -> "Projection"
        "voice_memo" -> "Voice Memo"
        "climate" -> "Climate"
        "valet" -> "Valet"
        "quiet" -> "Quiet"
        "radio" -> "Radio"
        "media" -> "Media"
        "vehicle_care" -> "Vehicle"
        "sound_studio" -> "Sound"
        "parking" -> "Parking"
        "trip" -> "Trip"
        "creta_voice" -> "Creta Voice"
        "connectivity" -> "Connect"
        "weather" -> "Weather"
        "clock" -> "Clock"
        "apps" -> "Apps"
        "settings" -> "Settings"
        "star" -> "Favourite"
        "compass" -> "Compass"
        "video" -> "Video"
        else -> "Shortcut"
    }

    fun resolve(key: String, filled: Boolean): ImageVector =
        AutoDeckKiaIconLibrary.resolve(key = key, filled = filled)
}

/**
 * Factory-consistent icon surface used across the Vehicle & Apps Menu, dialogs, and controls.
 * Automatically honors the global [AutoDeckIconStyle] as well as per-shortcut overrides
 * and custom uploaded images.
 */
@Composable
fun UniversalAutoDeckIcon(
    iconKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isActive: Boolean = false,
    customImagePath: String? = null,
    modeOverride: UniversalIconMode? = null,
    palette: AutoDeckPalette = LocalAutoDeckTheme.current,
    globalIconStyle: AutoDeckIconStyle = LocalAutoDeckIconStyle.current
) {
    val effectiveMode = when {
        !customImagePath.isNullOrBlank() && modeOverride == null -> UniversalIconMode.CUSTOM
        modeOverride != null -> modeOverride
        else -> UniversalIconMode.fromIconStyle(globalIconStyle)
    }
    val customBitmap = remember(customImagePath) {
        if (effectiveMode == UniversalIconMode.CUSTOM || !customImagePath.isNullOrBlank()) {
            CustomShortcutIconCache.load(customImagePath)
        } else {
            null
        }
    }

    val tokens = remember(palette) { AutoDeckIconTokens.resolve(palette) }
    val shape = RoundedCornerShape(tokens.cornerRadius)
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.04f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "universal_icon_scale"
    )
    val elevation by animateDpAsState(
        targetValue = when {
            isActive -> tokens.activeElevation
            palette.isLightTheme -> tokens.elevation
            else -> 0.dp
        },
        animationSpec = tween(durationMillis = 180),
        label = "universal_icon_elevation"
    )

    val targetContainer = when {
        isActive -> tokens.activeContainerFill
        effectiveMode == UniversalIconMode.FILLED -> tokens.containerFill
        effectiveMode == UniversalIconMode.MONOCHROME -> palette.panelMid
        else -> tokens.containerFill
    }
    val targetBorder = when {
        isActive -> tokens.activeBorderStroke
        effectiveMode == UniversalIconMode.MONOCHROME -> tokens.borderStroke
        else -> tokens.borderStroke
    }
    val targetTint = when {
        isActive -> tokens.activeInk
        effectiveMode == UniversalIconMode.MONOCHROME -> palette.textPrimary
        effectiveMode == UniversalIconMode.FILLED -> tokens.primaryInk
        else -> tokens.primaryInk
    }

    val containerColor by animateColorAsState(targetContainer, tween(180), label = "icon_bg")
    val borderColor by animateColorAsState(targetBorder, tween(180), label = "icon_border")
    val iconTint by animateColorAsState(targetTint, tween(180), label = "icon_tint")

    val monochromeFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    val innerIconSize = remember(size) { resolveUniversalInnerIconSize(size) }

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = if (isActive) palette.accent else Color.Black.copy(alpha = 0.25f),
                spotColor = if (isActive) palette.accent else Color.Black.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(containerColor)
            .border(width = if (isActive) 1.5.dp else 1.dp, color = borderColor, shape = shape),
        contentAlignment = Alignment.Center
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = if (effectiveMode == UniversalIconMode.MONOCHROME) monochromeFilter else null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            val useFilled = effectiveMode == UniversalIconMode.FILLED || isActive
            val vector = remember(iconKey, useFilled) {
                UniversalIconRegistry.resolve(iconKey, filled = useFilled)
            }
            Icon(
                imageVector = vector,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(innerIconSize)
            )
        }
    }
}

/**
 * Returns crisp integer-dp vector icon sizes aligned to the 24dp vector grid with
 * generous uniform internal padding inside every [UniversalAutoDeckIcon] container.
 */
internal fun resolveUniversalInnerIconSize(containerSize: Dp): Dp = when {
    containerSize >= 42.dp -> 24.dp
    containerSize >= 36.dp -> 20.dp
    containerSize >= 30.dp -> 18.dp
    containerSize >= 24.dp -> 14.dp
    else -> (containerSize * 0.56f).value.toInt().coerceAtLeast(12).dp
}
