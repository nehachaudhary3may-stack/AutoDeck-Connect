package com.example.ui.media

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AutoDeckPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Palette extracted directly from the active song's album artwork so the entire atmosphere,
 * glass refraction tint, and active highlights transform with every track.
 */
@Immutable
data class AlbumArtTint(
    val dominant: Color,
    val secondary: Color,
    val accent: Color
)

/**
 * Two-tier pre-blurred wallpaper pair generated once per album artwork off the main thread.
 * - [background]: vivid blurred full-screen album artwork wallpaper.
 * - [frostedGlass]: brighter, ultra-blurred refraction texture sampled inside every glass panel
 *   so genuine translucent blur shows through docks, pills, and controls even on Android 10.1.
 */
@Immutable
data class ProcessedWallpaper(
    val background: ImageBitmap?,
    val frostedGlass: ImageBitmap?,
    val tint: AlbumArtTint
)

@Immutable
data class LiquidGlassWallpaperContext(
    val frostedGlass: ImageBitmap? = null,
    val rootCoordinates: LayoutCoordinates? = null,
    val rootOriginInRoot: Offset = Offset.Zero,
    val rootSize: IntSize = IntSize.Zero,
    val wallpaperZoom: Float = 1f,
    val playEnergy: Float = 1f,
    val hasArtwork: Boolean = false,
    val auroraPhase: Float = 0f,
    val enabled: Boolean = true,
    val isPlaying: Boolean = false
)

val LocalLiquidGlassWallpaper = compositionLocalOf { LiquidGlassWallpaperContext() }

/**
 * Complete Apple CarPlay-inspired Liquid Glass visual token set.
 * Translucent alphas stay balanced so the blurred wallpaper radiates seamlessly through every
 * floating surface as one cohesive glass material while keeping crisp driving legibility.
 */
@Immutable
data class LiquidGlassTokens(
    val isLight: Boolean,
    val baseStart: Color,
    val baseMid: Color,
    val baseEnd: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val glassTintTop: Color,
    val glassTintBottom: Color,
    val glassActiveTop: Color,
    val glassActiveBottom: Color,
    val glassBorderHighlight: Color,
    val glassBorderEdge: Color,
    val innerSheenTop: Color,
    val dockTintTop: Color,
    val dockTintBottom: Color,
    val modalTintTop: Color,
    val modalTintBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val iconPrimary: Color,
    val activeContentInk: Color,
    val accent: Color,
    val onAccent: Color,
    val trackBackground: Color,
    val trackFillStart: Color,
    val trackFillEnd: Color,
    val artAmbientShadow: Color
)

/**
 * Android 10.1-safe album-art color extractor & high-quality multi-pass wallpaper blur engine.
 * Runs off-main-thread on compact aspect-matched bitmaps so 60fps stays effortless on head units.
 */
object AlbumArtColorExtractor {

    fun extract(bitmap: Bitmap?, fallbackAccent: Color, isLightTheme: Boolean): AlbumArtTint {
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return defaultTint(fallbackAccent, isLightTheme)
        }
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            var vibrantColor = fallbackAccent
            var maxSat = -1f
            var secondaryColor = fallbackAccent
            var secondSat = -1f
            val hsv = FloatArray(3)

            for (y in 0 until scaled.height) {
                for (x in 0 until scaled.width) {
                    val px = scaled.getPixel(x, y)
                    if (AndroidColor.alpha(px) < 160) continue
                    val r = AndroidColor.red(px)
                    val g = AndroidColor.green(px)
                    val b = AndroidColor.blue(px)
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                    AndroidColor.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (value in 0.16f..0.96f) {
                        val score = sat * (0.60f + value * 0.40f)
                        if (score > maxSat) {
                            secondSat = maxSat
                            secondaryColor = vibrantColor
                            maxSat = score
                            vibrantColor = Color(r, g, b)
                        } else if (score > secondSat) {
                            secondSat = score
                            secondaryColor = Color(r, g, b)
                        }
                    }
                }
            }
            if (scaled !== bitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (count == 0L) {
                return@runCatching defaultTint(fallbackAccent, isLightTheme)
            }
            val avg = Color(
                red = (rSum / count).toInt().coerceIn(0, 255),
                green = (gSum / count).toInt().coerceIn(0, 255),
                blue = (bSum / count).toInt().coerceIn(0, 255)
            )
            AlbumArtTint(
                dominant = avg,
                secondary = if (secondSat > 0.10f) secondaryColor else blendColor(avg, fallbackAccent, 0.42f),
                accent = if (maxSat > 0.16f) vibrantColor else fallbackAccent
            )
        }.getOrElse { defaultTint(fallbackAccent, isLightTheme) }
    }

    /**
     * Generates a silky, richly saturated blurred wallpaper bitmap sized for widescreen head units.
     * Multiple separable box-blur passes approximate a Gaussian blur cleanly without requiring
     * Android 12 `RenderEffect` or heavy GPU shaders.
     */
    fun createSoftBackdropBitmap(
        source: Bitmap?,
        targetWidth: Int = 112,
        targetHeight: Int = 64,
        radius: Int = 6,
        passes: Int = 3,
        saturationBoost: Float = 1.28f,
        brightnessScale: Float = 0.88f,
        lightLift: Float = 0f
    ): Bitmap? {
        if (source == null || source.isRecycled || source.width <= 0 || source.height <= 0) {
            return null
        }
        return runCatching {
            val w = targetWidth.coerceIn(16, 256)
            val h = targetHeight.coerceIn(16, 256)
            val cropped = centerCropToAspect(source, w.toFloat() / h.toFloat())
            val small = Bitmap.createScaledBitmap(cropped, w, h, true)
            if (cropped !== source && cropped !== small && !cropped.isRecycled) {
                cropped.recycle()
            }

            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            if (small !== source && !small.isRecycled) small.recycle()

            val temp = IntArray(w * h)
            val rSafe = radius.coerceIn(1, 16)
            repeat(passes.coerceIn(1, 4)) {
                // Horizontal sliding-window box blur
                for (y in 0 until h) {
                    val rowOffset = y * w
                    var rAcc = 0
                    var gAcc = 0
                    var bAcc = 0
                    val window = rSafe * 2 + 1
                    for (dx in -rSafe..rSafe) {
                        val px = pixels[rowOffset + dx.coerceIn(0, w - 1)]
                        rAcc += AndroidColor.red(px)
                        gAcc += AndroidColor.green(px)
                        bAcc += AndroidColor.blue(px)
                    }
                    for (x in 0 until w) {
                        temp[rowOffset + x] = AndroidColor.rgb(rAcc / window, gAcc / window, bAcc / window)
                        val removeX = (x - rSafe).coerceIn(0, w - 1)
                        val addX = (x + rSafe + 1).coerceIn(0, w - 1)
                        val pRem = pixels[rowOffset + removeX]
                        val pAdd = pixels[rowOffset + addX]
                        rAcc += AndroidColor.red(pAdd) - AndroidColor.red(pRem)
                        gAcc += AndroidColor.green(pAdd) - AndroidColor.green(pRem)
                        bAcc += AndroidColor.blue(pAdd) - AndroidColor.blue(pRem)
                    }
                }
                // Vertical sliding-window box blur
                for (x in 0 until w) {
                    var rAcc = 0
                    var gAcc = 0
                    var bAcc = 0
                    val window = rSafe * 2 + 1
                    for (dy in -rSafe..rSafe) {
                        val px = temp[dy.coerceIn(0, h - 1) * w + x]
                        rAcc += AndroidColor.red(px)
                        gAcc += AndroidColor.green(px)
                        bAcc += AndroidColor.blue(px)
                    }
                    for (y in 0 until h) {
                        pixels[y * w + x] = AndroidColor.rgb(rAcc / window, gAcc / window, bAcc / window)
                        val removeY = (y - rSafe).coerceIn(0, h - 1)
                        val addY = (y + rSafe + 1).coerceIn(0, h - 1)
                        val pRem = temp[removeY * w + x]
                        val pAdd = temp[addY * w + x]
                        rAcc += AndroidColor.red(pAdd) - AndroidColor.red(pRem)
                        gAcc += AndroidColor.green(pAdd) - AndroidColor.green(pRem)
                        bAcc += AndroidColor.blue(pAdd) - AndroidColor.blue(pRem)
                    }
                }
            }

            // Apply subtle saturation boost & brightness calibration so colors sing under glass
            val hsv = FloatArray(3)
            for (i in pixels.indices) {
                val px = pixels[i]
                var r = AndroidColor.red(px)
                var g = AndroidColor.green(px)
                var b = AndroidColor.blue(px)
                if (saturationBoost != 1f || brightnessScale != 1f) {
                    AndroidColor.RGBToHSV(r, g, b, hsv)
                    hsv[1] = (hsv[1] * saturationBoost).coerceIn(0f, 1f)
                    hsv[2] = (hsv[2] * brightnessScale).coerceIn(0f, 1f)
                    val boosted = AndroidColor.HSVToColor(hsv)
                    r = AndroidColor.red(boosted)
                    g = AndroidColor.green(boosted)
                    b = AndroidColor.blue(boosted)
                }
                if (lightLift > 0f) {
                    r = (r + (255 - r) * lightLift).roundToInt().coerceIn(0, 255)
                    g = (g + (255 - g) * lightLift).roundToInt().coerceIn(0, 255)
                    b = (b + (255 - b) * lightLift).roundToInt().coerceIn(0, 255)
                }
                pixels[i] = AndroidColor.rgb(r, g, b)
            }

            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    /** Backwards-compatible square helper for tests & compact thumbnails. */
    fun createSoftBackdropBitmap(source: Bitmap?): Bitmap? {
        return createSoftBackdropBitmap(
            source = source,
            targetWidth = 28,
            targetHeight = 28,
            radius = 2,
            passes = 2,
            saturationBoost = 1.18f,
            brightnessScale = 0.92f
        )
    }

    private fun centerCropToAspect(source: Bitmap, targetAspect: Float): Bitmap {
        val sw = source.width
        val sh = source.height
        val srcAspect = sw.toFloat() / sh.toFloat()
        if (kotlin.math.abs(srcAspect - targetAspect) < 0.08f) return source
        return if (srcAspect > targetAspect) {
            val newW = (sh * targetAspect).roundToInt().coerceIn(1, sw)
            val x = ((sw - newW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, x, 0, newW, sh)
        } else {
            val newH = (sw / targetAspect).roundToInt().coerceIn(1, sh)
            val y = ((sh - newH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, 0, y, sw, newH)
        }
    }

    /**
     * Generates a soft aurora refraction bitmap matching the fallback aurora orbs so glass panels
     * retain smooth local color variation even when no album artwork is active.
     */
    fun createAuroraFallbackBitmap(isLightTheme: Boolean): Bitmap? {
        return runCatching {
            val w = 64
            val h = 36
            val pixels = IntArray(w * h)
            val baseR = if (isLightTheme) 222f else 18f
            val baseG = if (isLightTheme) 233f else 28f
            val baseB = if (isLightTheme) 246f else 46f
            val orbs = if (isLightTheme) {
                listOf(
                    floatArrayOf(0.28f, 0.30f, 0.58f, 123f, 182f, 245f, 0.45f),
                    floatArrayOf(0.74f, 0.42f, 0.60f, 167f, 155f, 255f, 0.34f),
                    floatArrayOf(0.52f, 0.82f, 0.52f, 107f, 224f, 214f, 0.32f)
                )
            } else {
                listOf(
                    floatArrayOf(0.26f, 0.28f, 0.56f, 43f, 108f, 176f, 0.52f),
                    floatArrayOf(0.76f, 0.42f, 0.58f, 79f, 70f, 229f, 0.42f),
                    floatArrayOf(0.50f, 0.84f, 0.50f, 14f, 116f, 144f, 0.44f),
                    floatArrayOf(0.82f, 0.16f, 0.36f, 124f, 58f, 237f, 0.26f)
                )
            }
            for (y in 0 until h) {
                val ny = y.toFloat() / (h - 1).coerceAtLeast(1)
                for (x in 0 until w) {
                    val nx = x.toFloat() / (w - 1).coerceAtLeast(1)
                    var r = baseR
                    var g = baseG
                    var b = baseB
                    for (orb in orbs) {
                        val dx = nx - orb[0]
                        val dy = ny - orb[1]
                        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                        val t = (1f - dist / orb[2]).coerceIn(0f, 1f)
                        val weight = t * t * orb[6]
                        r = r * (1f - weight) + orb[3] * weight
                        g = g * (1f - weight) + orb[4] * weight
                        b = b * (1f - weight) + orb[5] * weight
                    }
                    pixels[y * w + x] = AndroidColor.rgb(
                        r.roundToInt().coerceIn(0, 255),
                        g.roundToInt().coerceIn(0, 255),
                        b.roundToInt().coerceIn(0, 255)
                    )
                }
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    fun defaultTint(fallbackAccent: Color, isLightTheme: Boolean): AlbumArtTint {
        return if (isLightTheme) {
            AlbumArtTint(
                dominant = blendColor(Color(0xFFCDE0F7), fallbackAccent, 0.22f),
                secondary = blendColor(Color(0xFFE7EFFA), fallbackAccent, 0.14f),
                accent = fallbackAccent
            )
        } else {
            AlbumArtTint(
                dominant = Color(0xFF1F3C66),
                secondary = Color(0xFF16213E),
                accent = blendColor(Color(0xFF6BBFFF), fallbackAccent, 0.35f)
            )
        }
    }
}

internal fun blendColor(a: Color, b: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = a.alpha + (b.alpha - a.alpha) * t
    )
}

@Composable
fun rememberLiquidGlassTokens(
    palette: AutoDeckPalette,
    albumArt: Bitmap?,
    enabled: Boolean = true
): LiquidGlassTokens {
    val isLight = palette.isLightTheme
    val tint by produceState(
        initialValue = AlbumArtColorExtractor.defaultTint(palette.accent, isLight),
        key1 = albumArt,
        key2 = palette.accent,
        key3 = isLight
    ) {
        value = withContext(Dispatchers.Default) {
            if (enabled) {
                AlbumArtColorExtractor.extract(albumArt, palette.accent, isLight)
            } else {
                AlbumArtColorExtractor.defaultTint(palette.accent, isLight)
            }
        }
    }

    val animSpec = tween<Color>(durationMillis = 680)
    val dom by animateColorAsState(tint.dominant, animSpec, label = "lg_dom")
    val sec by animateColorAsState(tint.secondary, animSpec, label = "lg_sec")
    val acc by animateColorAsState(tint.accent, animSpec, label = "lg_acc")

    return remember(isLight, dom, sec, acc, palette) {
        if (isLight) {
            val ink = Color(0xFF0C1624)
            val muted = Color(0xFF2D4259)
            val vividAccent = if (acc.luminance() > 0.56f) blendColor(acc, Color(0xFF0B4E9C), 0.45f) else acc
            LiquidGlassTokens(
                isLight = true,
                baseStart = blendColor(Color(0xFFE7EFFA), dom, 0.35f),
                baseMid = blendColor(Color(0xFFDAE7F5), sec, 0.28f),
                baseEnd = blendColor(Color(0xFFC8DAEE), dom, 0.38f),
                glowPrimary = blendColor(dom, Color.White, 0.15f).copy(alpha = 0.65f),
                glowSecondary = acc.copy(alpha = 0.32f),
                glassTintTop = Color.White.copy(alpha = 0.50f),
                glassTintBottom = Color(0xFFE4EEF9).copy(alpha = 0.22f),
                glassActiveTop = Color.White.copy(alpha = 0.80f),
                glassActiveBottom = blendColor(Color(0xFFD6E6F9), vividAccent, 0.22f).copy(alpha = 0.50f),
                glassBorderHighlight = Color.White.copy(alpha = 0.84f),
                glassBorderEdge = Color(0xFF1A365D).copy(alpha = 0.20f),
                innerSheenTop = Color.White.copy(alpha = 0.52f),
                dockTintTop = Color.White.copy(alpha = 0.36f),
                dockTintBottom = Color(0xFFD6E4F5).copy(alpha = 0.20f),
                modalTintTop = Color(0xFFF6F9FE).copy(alpha = 0.72f),
                modalTintBottom = Color(0xFFE2ECF9).copy(alpha = 0.64f),
                textPrimary = ink,
                textSecondary = muted,
                textTertiary = muted.copy(alpha = 0.76f),
                iconPrimary = ink,
                activeContentInk = ink,
                accent = vividAccent,
                onAccent = Color.White,
                trackBackground = Color(0xFF1A2D42).copy(alpha = 0.22f),
                trackFillStart = vividAccent,
                trackFillEnd = ink,
                artAmbientShadow = blendColor(dom, Color.Black, 0.45f).copy(alpha = 0.34f)
            )
        } else {
            val baseNavy = Color(0xFF101926)
            val richDom = blendColor(baseNavy, dom, 0.62f)
            val richSec = blendColor(Color(0xFF0A101A), sec, 0.54f)
            val luminousAccent = if (acc.luminance() < 0.28f) blendColor(acc, Color(0xFF8EC5FF), 0.52f) else acc
            val onAcc = if (luminousAccent.luminance() > 0.56f) Color(0xFF08121E) else Color.White
            LiquidGlassTokens(
                isLight = false,
                baseStart = richDom,
                baseMid = blendColor(richDom, richSec, 0.50f),
                baseEnd = richSec,
                glowPrimary = blendColor(dom, luminousAccent, 0.28f).copy(alpha = 0.62f),
                glowSecondary = blendColor(sec, Color(0xFF284874), 0.35f).copy(alpha = 0.50f),
                glassTintTop = Color.White.copy(alpha = 0.16f),
                glassTintBottom = Color.White.copy(alpha = 0.05f),
                glassActiveTop = Color.White.copy(alpha = 0.56f),
                glassActiveBottom = blendColor(Color(0xFFD6E4F4), luminousAccent, 0.18f).copy(alpha = 0.34f),
                glassBorderHighlight = Color.White.copy(alpha = 0.35f),
                glassBorderEdge = Color.White.copy(alpha = 0.14f),
                innerSheenTop = Color.White.copy(alpha = 0.28f),
                dockTintTop = Color.White.copy(alpha = 0.13f),
                dockTintBottom = Color(0xFF0A1320).copy(alpha = 0.16f),
                modalTintTop = Color(0xFF152030).copy(alpha = 0.64f),
                modalTintBottom = Color(0xFF0B131F).copy(alpha = 0.72f),
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color.White.copy(alpha = 0.82f),
                textTertiary = Color.White.copy(alpha = 0.62f),
                iconPrimary = Color(0xFFFFFFFF),
                activeContentInk = Color(0xFF0A1424),
                accent = luminousAccent,
                onAccent = onAcc,
                trackBackground = Color.White.copy(alpha = 0.24f),
                trackFillStart = Color.White.copy(alpha = 0.90f),
                trackFillEnd = Color.White,
                artAmbientShadow = blendColor(dom, Color.Black, 0.35f).copy(alpha = 0.56f)
            )
        }
    }
}

/**
 * Full-bleed dynamic blurred album-artwork wallpaper!
 * - When album art is present, smoothly crossfades (`850ms`) a rich, vivid, blurred full-screen
 *   copy of the artwork across the entire display, tinted with a carefully balanced dark scrim
 *   so text stays razor sharp without hiding the album colors.
 * - Exposes a brighter, ultra-blurred frosted glass layer via [LocalLiquidGlassWallpaper] so
 *   every dock, button, pill, and modal renders REAL refracted wallpaper blur inside its glass!
 * - When no artwork is available, renders a silky animated Liquid Glass aurora wallpaper.
 */
private fun DrawScope.drawLiquidGlassAuroraOrbs(
    isLight: Boolean,
    auroraPhase: Float,
    width: Float,
    height: Float,
    alphaScale: Float = 1f
) {
    val sx = cos(auroraPhase)
    val sy = sin(auroraPhase)
    val orbs = if (isLight) {
        listOf(
            Triple(Color(0xFF7BB6F5).copy(alpha = 0.50f * alphaScale), Offset(width * (0.28f + 0.10f * sx), height * (0.30f + 0.08f * sy)), width * 0.58f),
            Triple(Color(0xFFA79BFF).copy(alpha = 0.36f * alphaScale), Offset(width * (0.74f - 0.10f * sy), height * (0.42f + 0.10f * sx)), width * 0.60f),
            Triple(Color(0xFF6BE0D6).copy(alpha = 0.34f * alphaScale), Offset(width * (0.52f + 0.12f * sy), height * (0.82f - 0.08f * sx)), width * 0.52f)
        )
    } else {
        listOf(
            Triple(Color(0xFF2B6CB0).copy(alpha = 0.55f * alphaScale), Offset(width * (0.26f + 0.11f * sx), height * (0.28f + 0.08f * sy)), width * 0.56f),
            Triple(Color(0xFF4F46E5).copy(alpha = 0.44f * alphaScale), Offset(width * (0.76f - 0.09f * sy), height * (0.42f + 0.11f * sx)), width * 0.58f),
            Triple(Color(0xFF0E7490).copy(alpha = 0.46f * alphaScale), Offset(width * (0.50f + 0.12f * sy), height * (0.84f - 0.08f * sx)), width * 0.50f),
            Triple(Color(0xFF7C3AED).copy(alpha = 0.28f * alphaScale), Offset(width * (0.82f + 0.06f * sx), height * (0.16f - 0.05f * sy)), width * 0.36f)
        )
    }
    orbs.forEach { (col, center, radius) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(col, Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

@Composable
fun LiquidGlassBackdrop(
    tokens: LiquidGlassTokens,
    modifier: Modifier = Modifier,
    blurredArtworkSource: Bitmap? = null,
    isPlaying: Boolean = false,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val hasArtworkInput = enabled && blurredArtworkSource != null && !blurredArtworkSource.isRecycled
    val processed by produceState(
        initialValue = ProcessedWallpaper(null, null, AlbumArtColorExtractor.defaultTint(tokens.accent, tokens.isLight)),
        key1 = blurredArtworkSource,
        key2 = enabled,
        key3 = tokens.isLight
    ) {
        value = if (enabled && blurredArtworkSource != null && !blurredArtworkSource.isRecycled) {
            withContext(Dispatchers.Default) {
                val bgBmp = AlbumArtColorExtractor.createSoftBackdropBitmap(
                    source = blurredArtworkSource,
                    targetWidth = 128,
                    targetHeight = 72,
                    radius = 5,
                    passes = 3,
                    saturationBoost = if (tokens.isLight) 1.16f else 1.28f,
                    brightnessScale = if (tokens.isLight) 1.02f else 0.86f,
                    lightLift = if (tokens.isLight) 0.40f else 0f
                )
                // Deeper frosted Gaussian approximation than bgBmp while preserving vivid local
                // color contours so pills, dock, and dialogs refract recognizable hues behind glass.
                val frostBmp = AlbumArtColorExtractor.createSoftBackdropBitmap(
                    source = blurredArtworkSource,
                    targetWidth = 128,
                    targetHeight = 72,
                    radius = 8,
                    passes = 3,
                    saturationBoost = if (tokens.isLight) 1.24f else 1.34f,
                    brightnessScale = if (tokens.isLight) 1.05f else 0.92f,
                    lightLift = if (tokens.isLight) 0.42f else 0.05f
                )
                val tint = AlbumArtColorExtractor.extract(blurredArtworkSource, tokens.accent, tokens.isLight)
                ProcessedWallpaper(
                    background = bgBmp?.asImageBitmap(),
                    frostedGlass = frostBmp?.asImageBitmap(),
                    tint = tint
                )
            }
        } else if (enabled) {
            val auroraBmp = withContext(Dispatchers.Default) {
                AlbumArtColorExtractor.createAuroraFallbackBitmap(tokens.isLight)?.asImageBitmap()
            }
            ProcessedWallpaper(
                background = null,
                frostedGlass = auroraBmp,
                tint = AlbumArtColorExtractor.defaultTint(tokens.accent, tokens.isLight)
            )
        } else {
            ProcessedWallpaper(
                background = null,
                frostedGlass = null,
                tint = AlbumArtColorExtractor.defaultTint(tokens.accent, tokens.isLight)
            )
        }
    }

    // Cache last rendered artwork pair to avoid flashing the aurora fallback while a new track blurs.
    var lastArtworkWallpaper by remember { mutableStateOf<ProcessedWallpaper?>(null) }
    val effectiveWallpaper = when {
        !enabled -> processed
        !hasArtworkInput -> {
            lastArtworkWallpaper = null
            processed
        }
        processed.background != null -> {
            lastArtworkWallpaper = processed
            processed
        }
        lastArtworkWallpaper != null -> lastArtworkWallpaper!!
        else -> processed
    }

    // Subtle energy response: vivid when playing, calmer & slightly dimmed when paused
    val playEnergy by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.78f,
        animationSpec = tween(durationMillis = 650),
        label = "lg_play_energy"
    )
    val hasArtwork = effectiveWallpaper.background != null
    val wallpaperZoom = if (hasArtwork) 1.04f + (1f - playEnergy) * 0.03f else 1f

    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // Animated aurora drift ONLY when no artwork source is active (saves CPU on Android 10.1!)
    val showAurora = !hasArtworkInput && !hasArtwork
    val auroraPhase = if (showAurora && enabled) {
        val transition = rememberInfiniteTransition(label = "lg_aurora")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "lg_aurora_phase"
        ).value
    } else {
        0f
    }

    val wallpaperContext = remember(
        effectiveWallpaper.frostedGlass,
        rootCoords,
        rootOrigin,
        rootSize,
        wallpaperZoom,
        playEnergy,
        hasArtwork,
        auroraPhase,
        enabled,
        isPlaying
    ) {
        LiquidGlassWallpaperContext(
            frostedGlass = effectiveWallpaper.frostedGlass,
            rootCoordinates = rootCoords,
            rootOriginInRoot = rootOrigin,
            rootSize = rootSize,
            wallpaperZoom = wallpaperZoom,
            playEnergy = playEnergy,
            hasArtwork = hasArtwork,
            auroraPhase = auroraPhase,
            enabled = enabled,
            isPlaying = isPlaying
        )
    }

    CompositionLocalProvider(LocalLiquidGlassWallpaper provides wallpaperContext) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    rootCoords = coords
                    rootOrigin = coords.positionInRoot()
                    rootSize = coords.size
                }
                .background(
                    Brush.linearGradient(
                        colors = listOf(tokens.baseStart, tokens.baseMid, tokens.baseEnd),
                        start = Offset.Zero,
                        end = Offset(1400f, 820f)
                    )
                )
        ) {
            // LAYER 1: Full-bleed blurred album artwork wallpaper (OR animated Liquid Glass aurora)
            AnimatedContent(
                targetState = effectiveWallpaper.background,
                transitionSpec = {
                    (fadeIn(tween(850)) togetherWith fadeOut(tween(650))) using SizeTransform(clip = false)
                },
                label = "lg_full_wallpaper",
                modifier = Modifier.fillMaxSize()
            ) { img ->
                if (img != null) {
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // Gentle breathing zoom shared with LiquidGlassPanel refraction
                                scaleX = wallpaperZoom
                                scaleY = wallpaperZoom
                                alpha = if (tokens.isLight) 0.90f else (0.78f + 0.14f * playEnergy)
                            }
                    )
                } else if (!hasArtworkInput) {
                    // Animated Liquid Glass Aurora fallback when no music/artwork is available
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLiquidGlassAuroraOrbs(
                            isLight = tokens.isLight,
                            auroraPhase = auroraPhase,
                            width = size.width,
                            height = size.height
                        )
                    }
                }
            }

            // LAYER 2: Balanced translucent atmospheric scrim — preserves vivid album hues while
            // guaranteeing effortless readability for crisp white CarPlay typography
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.glowPrimary.copy(alpha = tokens.glowPrimary.alpha * (0.35f * playEnergy)),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.72f, h * 0.45f),
                        radius = w.coerceAtLeast(h) * 0.55f
                    ),
                    radius = w.coerceAtLeast(h) * 0.55f,
                    center = Offset(w * 0.72f, h * 0.45f)
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = if (tokens.isLight) {
                            listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.08f),
                                Color(0xFFADC4DF).copy(alpha = 0.20f)
                            )
                        } else {
                            listOf(
                                Color(0xFF060B12).copy(alpha = 0.22f + (1f - playEnergy) * 0.14f),
                                Color(0xFF090F18).copy(alpha = 0.14f + (1f - playEnergy) * 0.12f),
                                Color(0xFF04080E).copy(alpha = 0.44f + (1f - playEnergy) * 0.10f)
                            )
                        }
                    ),
                    size = Size(w, h)
                )
            }

            content()
        }
    }
}

/**
 * Genuine Android 10.1-safe Liquid Glass surface!
 * Samples the EXACT ContentScale.Crop + zoomed subpixel region of the blurred wallpaper
 * directly inside this panel's clipped shape, then layers:
 * 1. Matching atmospheric scrim + cohesive translucent glass tint
 * 2. Smooth full-shape vertical reflection lip
 * 3. Size-aware shape-following specular rim outline & top arc gleam
 * 4. Unclipped ambient contact shadow
 */
@Composable
fun LiquidGlassPanel(
    tokens: LiquidGlassTokens,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    active: Boolean = false,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    sampleBackdrop: Boolean = true,
    centeredWindowSampling: Boolean = false,
    showGlassOptics: Boolean = true,
    fillBrushOverride: Brush? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = null,
    role: Role? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val wallpaper = LocalLiquidGlassWallpaper.current
    var panelCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var panelOrigin by remember { mutableStateOf(Offset.Zero) }
    var panelSize by remember { mutableStateOf(IntSize.Zero) }

    val fillBrush = fillBrushOverride ?: Brush.verticalGradient(
        colors = if (active) {
            listOf(tokens.glassActiveTop, tokens.glassActiveBottom)
        } else {
            listOf(tokens.glassTintTop, tokens.glassTintBottom)
        }
    )

    val clickModifier = if (onClick != null) {
        val resolvedSource = interactionSource ?: remember { MutableInteractionSource() }
        Modifier.clickable(
            enabled = enabled,
            role = role,
            interactionSource = resolvedSource,
            indication = indication ?: ripple(bounded = true, color = tokens.textPrimary),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                panelCoords = coords
                panelOrigin = coords.positionInRoot()
                panelSize = coords.size
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (tokens.isLight) 0.14f else 0.40f),
                spotColor = Color.Black.copy(alpha = if (tokens.isLight) 0.22f else 0.52f),
                clip = false
            )
            .clip(shape)
            .drawBehind {
                val rootW = wallpaper.rootSize.width.toFloat()
                val rootH = wallpaper.rootSize.height.toFloat()
                // Transform-safe backdrop offset (immune to NavHost scaleIn/slide & press scale).
                // Separate-window dialogs sample centered against the parent wallpaper viewport.
                val relOffset = if (centeredWindowSampling && rootW > 0f && rootH > 0f) {
                    Offset(
                        x = (rootW - size.width) * 0.5f,
                        y = (rootH - size.height) * 0.5f
                    )
                } else if (
                    wallpaper.rootCoordinates?.isAttached == true &&
                    panelCoords?.isAttached == true
                ) {
                    runCatching {
                        wallpaper.rootCoordinates.localPositionOf(panelCoords!!, Offset.Zero)
                    }.getOrElse { panelOrigin - wallpaper.rootOriginInRoot }
                } else {
                    panelOrigin - wallpaper.rootOriginInRoot
                }
                val dx = relOffset.x
                val dy = relOffset.y

                // REAL subpixel-aligned frosted backdrop blur sampling behind this glass element
                val frost = wallpaper.frostedGlass
                if (sampleBackdrop && showGlassOptics && wallpaper.enabled &&
                    rootW > 0f && rootH > 0f &&
                    panelSize.width > 0 && panelSize.height > 0
                ) {
                    val energy = wallpaper.playEnergy
                    if (wallpaper.hasArtwork && frost != null) {
                        val fw = frost.width.toFloat().coerceAtLeast(1f)
                        val fh = frost.height.toFloat().coerceAtLeast(1f)
                        val cropScale = maxOf(rootW / fw, rootH / fh)
                        // Subtle 1.04x convex-lens magnification simulates optical refraction through curved glass
                        val lensZoom = wallpaper.wallpaperZoom * if (centeredWindowSampling) 1.02f else 1.04f
                        val drawW = fw * cropScale * lensZoom
                        val drawH = fh * cropScale * lensZoom
                        val drawLeft = (rootW - drawW) * 0.5f
                        val drawTop = (rootH - drawH) * 0.5f

                        translate(left = drawLeft - dx, top = drawTop - dy) {
                            drawImage(
                                image = frost,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(
                                    drawW.roundToInt().coerceAtLeast(1),
                                    drawH.roundToInt().coerceAtLeast(1)
                                ),
                                alpha = if (active) 0.88f else 0.96f,
                                filterQuality = FilterQuality.High
                            )
                        }
                    } else {
                        // Match live animated aurora orbs at the exact panel offset so zero seam/mismatch appears
                        translate(left = -dx, top = -dy) {
                            drawLiquidGlassAuroraOrbs(
                                isLight = tokens.isLight,
                                auroraPhase = wallpaper.auroraPhase,
                                width = rootW,
                                height = rootH,
                                alphaScale = if (active) 0.78f else 0.94f
                            )
                        }
                    }

                    // Mirror backdrop's vertical atmospheric scrim at this panel's true Y position so
                    // top bar, dock, bottom capsules, and modals blend naturally with local lighting.
                    translate(left = -dx, top = -dy) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = if (tokens.isLight) {
                                    listOf(
                                        Color.White.copy(alpha = 0.14f),
                                        Color.White.copy(alpha = 0.04f),
                                        Color(0xFFADC4DF).copy(alpha = 0.12f)
                                    )
                                } else {
                                    listOf(
                                        Color(0xFF060B12).copy(alpha = 0.12f + (1f - energy) * 0.08f),
                                        Color(0xFF090F18).copy(alpha = 0.06f + (1f - energy) * 0.06f),
                                        Color(0xFF04080E).copy(alpha = 0.28f + (1f - energy) * 0.08f)
                                    )
                                }
                            ),
                            size = Size(rootW, rootH)
                        )
                    }
                }

                // Cohesive translucent glass tint
                drawRect(brush = fillBrush, size = size)

                if (showGlassOptics) {
                    // Smooth full-shape vertical reflection lip (fades seamlessly, no hard rect edge)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.innerSheenTop.copy(
                                    alpha = if (active) tokens.innerSheenTop.alpha * 0.92f else tokens.innerSheenTop.alpha
                                ),
                                0.34f to tokens.innerSheenTop.copy(alpha = tokens.innerSheenTop.alpha * 0.20f),
                                0.56f to Color.Transparent,
                                1.0f to Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height
                        ),
                        size = size
                    )
                    // Subtle lower ambient internal bounce light simulating thick curved liquid glass
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color.White.copy(alpha = if (tokens.isLight) 0.28f else 0.10f)
                            ),
                            startY = 0f,
                            endY = size.height
                        ),
                        size = size
                    )
                }
            }
            .then(clickModifier)
            .drawWithContent {
                drawContent()
                if (showGlassOptics && borderWidth.value > 0f && size.width > 2f && size.height > 2f) {
                    val strokePx = borderWidth.toPx()
                    val inset = strokePx * 0.5f
                    val outline = shape.createOutline(
                        size = Size((size.width - strokePx).coerceAtLeast(1f), (size.height - strokePx).coerceAtLeast(1f)),
                        layoutDirection = layoutDirection,
                        density = this
                    )
                    // Soft inner caustic thickness halo behind crisp edge rim
                    val innerBevelBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.28f else 0.12f),
                            0.45f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.0f to tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.18f else 0.07f)
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                    // Size-aware diagonal rim refraction stroke (adapts cleanly to circles, pills, docks, modals)
                    val rimBrush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to tokens.glassBorderHighlight,
                            0.42f to tokens.glassBorderEdge,
                            0.74f to tokens.glassBorderEdge.copy(alpha = tokens.glassBorderEdge.alpha * 0.75f),
                            1.0f to tokens.glassBorderHighlight.copy(alpha = tokens.glassBorderHighlight.alpha * 0.65f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                    // Shape-following top specular meniscus arc + delicate bottom catchlight
                    val topArcBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.90f else 0.54f),
                            0.36f to Color.Transparent,
                            0.84f to Color.Transparent,
                            1.0f to tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.56f else 0.24f)
                        ),
                        startY = 0f,
                        endY = size.height
                    )
                    translate(left = inset, top = inset) {
                        drawOutline(
                            outline = outline,
                            brush = innerBevelBrush,
                            style = Stroke(width = (strokePx * 2.4f).coerceAtLeast(2f))
                        )
                        drawOutline(
                            outline = outline,
                            brush = rimBrush,
                            style = Stroke(width = strokePx)
                        )
                        drawOutline(
                            outline = outline,
                            brush = topArcBrush,
                            style = Stroke(width = (strokePx * 1.1f).coerceAtLeast(1f))
                        )
                    }
                }
            },
        content = content
    )
}

/**
 * Floating circular Liquid Glass control button (strict >= 48.dp touch target for driving safety).
 * Click & clip are applied inside [LiquidGlassPanel] so the elevation shadow is never clipped.
 */
@Composable
fun LiquidGlassCircleButton(
    tokens: LiquidGlassTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 50.dp,
    enabled: Boolean = true,
    active: Boolean = false,
    accentGlow: Boolean = false,
    sampleBackdrop: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lg_circle_scale"
    )
    val safeSize = diameter.coerceAtLeast(48.dp)

    LiquidGlassPanel(
        tokens = tokens,
        shape = CircleShape,
        active = active,
        elevation = if (active || accentGlow) 10.dp else 6.dp,
        borderWidth = if (active) 1.2.dp else 1.dp,
        sampleBackdrop = sampleBackdrop,
        onClick = onClick,
        enabled = enabled,
        role = Role.Button,
        interactionSource = interactionSource,
        indication = ripple(bounded = true, color = if (active) tokens.activeContentInk else tokens.textPrimary),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(safeSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.44f
            },
        content = {
            if (accentGlow && !active) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.accent.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.35f),
                            radius = size.minDimension * 0.65f
                        )
                    )
                }
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
        }
    )
}

/**
 * Floating pill/capsule Liquid Glass button matching the Apple CarPlay reference.
 * Click & clip are applied inside [LiquidGlassPanel] so the elevation shadow is never clipped.
 */
@Composable
fun LiquidGlassPillButton(
    tokens: LiquidGlassTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    accentFilled: Boolean = false,
    sampleBackdrop: Boolean = true,
    minHeight: Dp = 48.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lg_pill_scale"
    )
    val shape = RoundedCornerShape(999.dp)
    val overrideBrush = if (accentFilled) {
        Brush.horizontalGradient(
            listOf(
                tokens.accent,
                blendColor(tokens.accent, Color.White, 0.22f)
            )
        )
    } else {
        null
    }

    LiquidGlassPanel(
        tokens = tokens,
        shape = shape,
        active = active,
        elevation = if (active || accentFilled) 10.dp else 6.dp,
        borderWidth = if (active) 1.2.dp else 1.dp,
        fillBrushOverride = overrideBrush,
        sampleBackdrop = !accentFilled && sampleBackdrop,
        showGlassOptics = !accentFilled,
        onClick = onClick,
        enabled = enabled,
        role = Role.Button,
        interactionSource = interactionSource,
        indication = ripple(bounded = true, color = if (active) tokens.activeContentInk else tokens.textPrimary),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = minHeight.coerceAtLeast(48.dp))
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.44f
            }
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = horizontalArrangement,
            content = content
        )
    }
}

/**
 * Lightweight animated acoustic equalizer bars reacting honestly to Play vs. Pause state.
 */
@Composable
fun LiquidGlassAudioBars(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 5
) {
    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "lg_audio_bars")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "lg_bars_phase"
        ).value
    } else {
        0.6f
    }
    Canvas(modifier = modifier) {
        val gap = size.width / (barCount * 2.2f)
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val wave = ((sin(phase + i * 1.15f) + 1f) * 0.5f)
            val fraction = if (isPlaying) 0.28f + wave * 0.68f else 0.26f + (i % 2) * 0.14f
            val h = size.height * fraction
            drawRoundRect(
                color = tint.copy(alpha = if (isPlaying) 0.94f else 0.55f),
                topLeft = Offset(x = i * (barWidth + gap), y = (size.height - h) * 0.5f),
                size = Size(width = barWidth, height = h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Optional helper that safely reports whether native Android 12+ RenderEffect is available.
 * Our wallpaper refraction engine already works smoothly across API 24–36 (including Android 10.1).
 */
fun supportsHardwareRenderEffect(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
