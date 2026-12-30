package com.example.ui.theme

import com.example.ui.motion.AutoDeckMotionMath
import com.example.ui.motion.LocalAutoDeckMotion
import com.example.ui.motion.LocalParallaxOffset

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.wallpaper.WallpaperCatalog
import com.example.wallpaper.WallpaperScaleMode
import com.example.wallpaper.WallpaperSourceKind
import com.example.wallpaper.WallpaperStudioEngine
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tasteful, low-distraction procedural Canvas decorative background layer for Special Edition
 * themes (Diwali, Christmas, Halloween, Spider-Man-inspired original web geometry) plus optional
 * Day/Night Wallpaper Studio background rendered cleanly underneath UI panels.
 *
 * 100% offline, resolution-independent, and zero copyrighted logos or character artwork.
 */
@Composable
fun ThemeDecorativeBackground(
    palette: AutoDeckPalette = LocalAutoDeckTheme.current,
    intensity: Float = 1f,
    modifier: Modifier = Modifier,
    showWallpaper: Boolean = true,
    ambientOverride: AmbientThemeStudioConfig? = null
) {
    val wallpaperConfig = LocalAutoDeckWallpaper.current
    val ambientConfig = ambientOverride ?: LocalAmbientThemeStudio.current

    if (showWallpaper && wallpaperConfig.applyToCurrentScreen) {
        val activeSlot = wallpaperConfig.slotConfig
        val effectiveSlot = if (activeSlot.isConfigured) {
            activeSlot
        } else if (wallpaperConfig.filePath.isNotBlank()) {
            activeSlot.copy(
                kind = WallpaperSourceKind.CUSTOM_FILE,
                customFilePath = wallpaperConfig.filePath,
                scrimPercent = wallpaperConfig.dimPercent
            )
        } else {
            activeSlot
        }

        val scrimAlpha = WallpaperStudioEngine.effectiveReadableScrimPercent(effectiveSlot) / 100f
        val contentScale = if (effectiveSlot.scaleMode == WallpaperScaleMode.FIT) {
            ContentScale.Fit
        } else {
            ContentScale.Crop
        }
        val motionConfig = LocalAutoDeckMotion.current
        val parallaxOffset = LocalParallaxOffset.current
        val parallaxScale = if (motionConfig.effectiveParallax) 1.04f else 1f
        val transformModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = effectiveSlot.zoom * parallaxScale
                scaleY = effectiveSlot.zoom * parallaxScale
                val baseTx = size.width * 0.35f * effectiveSlot.panX * (effectiveSlot.zoom - 1f).coerceAtLeast(0.18f)
                val baseTy = size.height * 0.35f * effectiveSlot.panY * (effectiveSlot.zoom - 1f).coerceAtLeast(0.18f)
                val pTx = AutoDeckMotionMath.computeParallaxShiftPx(parallaxOffset.x, density, 1f, motionConfig)
                val pTy = AutoDeckMotionMath.computeParallaxShiftPx(parallaxOffset.y, density, 0.7f, motionConfig)
                translationX = baseTx + pTx
                translationY = baseTy + pTy
            }

        when (effectiveSlot.kind) {
            WallpaperSourceKind.BUILTIN_PHOTO -> {
                val preset = WallpaperCatalog.findById(effectiveSlot.presetId)
                val resId = preset?.drawableResId
                if (resId != null) {
                    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                    Box(modifier = modifier.fillMaxSize()) {
                        AsyncImage(
                            model = resId,
                            contentDescription = null,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = contentScale,
                            modifier = transformModifier
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.backgroundTop.copy(alpha = scrimAlpha))
                        )
                    }
                }
            }
            WallpaperSourceKind.GRADIENT -> {
                val preset = WallpaperCatalog.findById(effectiveSlot.presetId)
                if (preset != null) {
                    Box(modifier = modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(preset.startColor, preset.endColor)
                                    )
                                )
                        )
                        if (scrimAlpha > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(palette.backgroundTop.copy(alpha = scrimAlpha))
                            )
                        }
                    }
                }
            }
            WallpaperSourceKind.SOLID -> {
                val preset = WallpaperCatalog.findById(effectiveSlot.presetId)
                if (preset != null) {
                    Box(modifier = modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(preset.startColor)
                        )
                        if (scrimAlpha > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(palette.backgroundTop.copy(alpha = scrimAlpha))
                            )
                        }
                    }
                }
            }
            WallpaperSourceKind.CUSTOM_FILE -> {
                val wallpaperBitmap: ImageBitmap? = remember(effectiveSlot.customFilePath) {
                    if (effectiveSlot.customFilePath.isBlank()) {
                        null
                    } else {
                        runCatching {
                            val file = File(effectiveSlot.customFilePath)
                            if (file.exists() && file.canRead() && file.length() > 0L) {
                                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                            } else {
                                null
                            }
                        }.getOrNull()
                    }
                }
                if (wallpaperBitmap != null) {
                    Box(modifier = modifier.fillMaxSize()) {
                        Image(
                            bitmap = wallpaperBitmap,
                            contentDescription = null,
                            contentScale = contentScale,
                            modifier = transformModifier
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.backgroundTop.copy(alpha = scrimAlpha))
                        )
                    }
                }
            }
            WallpaperSourceKind.NONE -> Unit
        }
    }

    AmbientEffectsCanvas(
        palette = palette,
        config = ambientConfig,
        modifier = modifier,
        alphaScale = intensity
    )

    if (palette.decorativeStyle == ThemeDecorativeStyle.NONE) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val alphaScale = intensity.coerceIn(0.35f, 1.2f)
        when (palette.decorativeStyle) {
            ThemeDecorativeStyle.NONE -> Unit
            ThemeDecorativeStyle.DIWALI_LIGHTS -> drawDiwaliDecorations(
                primary = palette.decorativePrimary,
                secondary = palette.decorativeSecondary,
                alphaScale = alphaScale
            )
            ThemeDecorativeStyle.CHRISTMAS_FESTIVE -> drawChristmasDecorations(
                gold = palette.decorativePrimary,
                crimson = palette.decorativeSecondary,
                alphaScale = alphaScale
            )
            ThemeDecorativeStyle.HALLOWEEN_NIGHT -> drawHalloweenDecorations(
                orange = palette.decorativePrimary,
                purple = palette.decorativeSecondary,
                alphaScale = alphaScale
            )
            ThemeDecorativeStyle.SPIDER_WEB -> drawSpiderWebDecorations(
                crimson = palette.decorativePrimary,
                cobalt = palette.decorativeSecondary,
                alphaScale = alphaScale
            )
        }
    }
}

private fun DrawScope.drawDiwaliDecorations(
    primary: Color,
    secondary: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    // Soft warm festive diya glow in upper corners
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.22f * alphaScale), Color.Transparent),
            center = Offset(w * 0.08f, h * 0.08f),
            radius = w * 0.30f
        ),
        radius = w * 0.30f,
        center = Offset(w * 0.08f, h * 0.08f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = 0.18f * alphaScale), Color.Transparent),
            center = Offset(w * 0.92f, h * 0.08f),
            radius = w * 0.28f
        ),
        radius = w * 0.28f,
        center = Offset(w * 0.92f, h * 0.08f)
    )

    // Delicate top festive light garland (toran arcs)
    val segments = 6
    val segW = w / segments
    val baseY = h * 0.015f
    val sagY = (h * 0.065f).coerceAtMost(44f)
    val stringPath = Path()
    for (i in 0 until segments) {
        val x0 = i * segW
        val xMid = x0 + segW * 0.5f
        val x1 = (i + 1) * segW
        if (i == 0) stringPath.moveTo(x0, baseY)
        stringPath.quadraticTo(xMid, baseY + sagY, x1, baseY)
    }
    drawPath(
        path = stringPath,
        color = primary.copy(alpha = 0.26f * alphaScale),
        style = Stroke(width = 1.4f, cap = StrokeCap.Round)
    )

    // Warm glowing festive bulbs along each garland dip
    for (i in 0 until segments) {
        val xMid = (i + 0.5f) * segW
        val yDip = baseY + sagY * 0.54f
        val bulbColor = if (i % 2 == 0) primary else secondary
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bulbColor.copy(alpha = 0.42f * alphaScale), Color.Transparent),
                center = Offset(xMid, yDip),
                radius = 18f
            ),
            radius = 18f,
            center = Offset(xMid, yDip)
        )
        drawCircle(
            color = Color(0xFFFFF1C1).copy(alpha = 0.65f * alphaScale),
            radius = 3.0f,
            center = Offset(xMid, yDip)
        )
    }

    // Subtle geometric lotus-rangoli filigree in bottom-right corner
    val center = Offset(w * 0.96f, h * 0.96f)
    val maxR = size.minDimension * 0.28f
    for (ring in listOf(0.55f, 0.80f, 1.0f)) {
        drawCircle(
            color = primary.copy(alpha = 0.10f * alphaScale),
            radius = maxR * ring,
            center = center,
            style = Stroke(width = 1.2f)
        )
    }
    val petals = 12
    for (p in 0 until petals) {
        val angle = (p * 360.0 / petals) * PI / 180.0
        val end = Offset(
            center.x + (cos(angle) * maxR).toFloat(),
            center.y + (sin(angle) * maxR).toFloat()
        )
        drawLine(
            color = primary.copy(alpha = 0.09f * alphaScale),
            start = center,
            end = end,
            strokeWidth = 1.1f
        )
    }
}

private fun DrawScope.drawChristmasDecorations(
    gold: Color,
    crimson: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    // Subtle warm festive glow in corners
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(crimson.copy(alpha = 0.16f * alphaScale), Color.Transparent),
            center = Offset(w * 0.06f, h * 0.12f),
            radius = w * 0.28f
        ),
        radius = w * 0.28f,
        center = Offset(w * 0.06f, h * 0.12f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(gold.copy(alpha = 0.15f * alphaScale), Color.Transparent),
            center = Offset(w * 0.94f, h * 0.10f),
            radius = w * 0.26f
        ),
        radius = w * 0.26f,
        center = Offset(w * 0.94f, h * 0.10f)
    )

    // Minimal geometric snowflakes positioned around the calm outer frame
    val flakes = listOf(
        Triple(0.08f, 0.22f, 15f),
        Triple(0.92f, 0.24f, 17f),
        Triple(0.16f, 0.88f, 12f),
        Triple(0.84f, 0.86f, 14f),
        Triple(0.50f, 0.06f, 10f),
        Triple(0.32f, 0.08f, 8f),
        Triple(0.68f, 0.08f, 8f)
    )
    flakes.forEachIndexed { idx, (fx, fy, radius) ->
        val c = Offset(w * fx, h * fy)
        val color = if (idx % 3 == 0) gold else Color.White
        drawSnowflake(
            center = c,
            radius = radius,
            color = color.copy(alpha = 0.22f * alphaScale)
        )
    }

    // Tasteful crimson holly berry accents in upper corners
    for (cornerX in listOf(w * 0.03f, w * 0.97f)) {
        val y = h * 0.04f
        drawCircle(crimson.copy(alpha = 0.34f * alphaScale), 4.5f, Offset(cornerX, y))
        drawCircle(gold.copy(alpha = 0.30f * alphaScale), 3.0f, Offset(cornerX + if (cornerX < w / 2) 10f else -10f, y + 6f))
    }
}

private fun DrawScope.drawSnowflake(center: Offset, radius: Float, color: Color) {
    for (i in 0 until 6) {
        val rad = (i * 60.0) * PI / 180.0
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + dx * radius, center.y + dy * radius),
            strokeWidth = 1.3f,
            cap = StrokeCap.Round
        )
        // Small chevron branches
        val mid = Offset(center.x + dx * radius * 0.6f, center.y + dy * radius * 0.6f)
        val leftRad = rad + PI / 4.0
        val rightRad = rad - PI / 4.0
        val branchLen = radius * 0.28f
        drawLine(
            color = color,
            start = mid,
            end = Offset(mid.x + cos(leftRad).toFloat() * branchLen, mid.y + sin(leftRad).toFloat() * branchLen),
            strokeWidth = 1.0f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = mid,
            end = Offset(mid.x + cos(rightRad).toFloat() * branchLen, mid.y + sin(rightRad).toFloat() * branchLen),
            strokeWidth = 1.0f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawHalloweenDecorations(
    orange: Color,
    purple: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    // Subtle twilight amber & violet atmospheric corner glows
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(orange.copy(alpha = 0.16f * alphaScale), Color.Transparent),
            center = Offset(w * 0.92f, h * 0.14f),
            radius = w * 0.28f
        ),
        radius = w * 0.28f,
        center = Offset(w * 0.92f, h * 0.14f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(purple.copy(alpha = 0.18f * alphaScale), Color.Transparent),
            center = Offset(w * 0.08f, h * 0.88f),
            radius = w * 0.30f
        ),
        radius = w * 0.30f,
        center = Offset(w * 0.08f, h * 0.88f)
    )

    // Subtle corner cobweb lines in top-left corner
    drawCornerWeb(
        origin = Offset(0f, 0f),
        startAngleDeg = 0f,
        endAngleDeg = 90f,
        maxRadius = size.minDimension * 0.30f,
        color = purple.copy(alpha = 0.18f * alphaScale),
        rings = 4,
        spokes = 5
    )

    // Tasteful minimalist crescent moon silhouette in upper-right margin
    val moonCenter = Offset(w * 0.93f, h * 0.13f)
    val moonR = (size.minDimension * 0.042f).coerceIn(14f, 26f)
    drawCircle(
        color = orange.copy(alpha = 0.22f * alphaScale),
        radius = moonR,
        center = moonCenter,
        style = Stroke(width = 2.0f)
    )
    drawCircle(
        color = orange.copy(alpha = 0.10f * alphaScale),
        radius = moonR * 1.45f,
        center = moonCenter,
        style = Stroke(width = 1.0f)
    )
}

private fun DrawScope.drawSpiderWebDecorations(
    crimson: Color,
    cobalt: Color,
    alphaScale: Float
) {
    val w = size.width
    val h = size.height

    // Subtle heroic crimson & cobalt corner ambiance
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(crimson.copy(alpha = 0.17f * alphaScale), Color.Transparent),
            center = Offset(0f, 0f),
            radius = w * 0.32f
        ),
        radius = w * 0.32f,
        center = Offset(0f, 0f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(cobalt.copy(alpha = 0.16f * alphaScale), Color.Transparent),
            center = Offset(w, h),
            radius = w * 0.34f
        ),
        radius = w * 0.34f,
        center = Offset(w, h)
    )

    // Original geometric spider-web linework anchored neatly in top-left and bottom-right corners
    drawCornerWeb(
        origin = Offset(0f, 0f),
        startAngleDeg = 0f,
        endAngleDeg = 90f,
        maxRadius = size.minDimension * 0.42f,
        color = Color.White.copy(alpha = 0.13f * alphaScale),
        rings = 5,
        spokes = 6
    )
    drawCornerWeb(
        origin = Offset(w, h),
        startAngleDeg = 180f,
        endAngleDeg = 270f,
        maxRadius = size.minDimension * 0.38f,
        color = crimson.copy(alpha = 0.20f * alphaScale),
        rings = 4,
        spokes = 6
    )
}

private fun DrawScope.drawCornerWeb(
    origin: Offset,
    startAngleDeg: Float,
    endAngleDeg: Float,
    maxRadius: Float,
    color: Color,
    rings: Int,
    spokes: Int
) {
    val spokeAngles = (0..spokes).map { idx ->
        val t = idx.toFloat() / spokes.toFloat()
        (startAngleDeg + (endAngleDeg - startAngleDeg) * t) * PI / 180.0
    }

    // Radial strands
    spokeAngles.forEach { rad ->
        val end = Offset(
            origin.x + (cos(rad) * maxRadius).toFloat(),
            origin.y + (sin(rad) * maxRadius).toFloat()
        )
        drawLine(
            color = color,
            start = origin,
            end = end,
            strokeWidth = 1.15f,
            cap = StrokeCap.Round
        )
    }

    // Concentric slightly scalloped web threads between spokes
    for (r in 1..rings) {
        val radius = maxRadius * (r.toFloat() / rings.toFloat())
        val path = Path()
        for (i in 0 until spokeAngles.size - 1) {
            val a0 = spokeAngles[i]
            val a1 = spokeAngles[i + 1]
            val aMid = (a0 + a1) / 2.0
            val p0 = Offset(origin.x + (cos(a0) * radius).toFloat(), origin.y + (sin(a0) * radius).toFloat())
            val p1 = Offset(origin.x + (cos(a1) * radius).toFloat(), origin.y + (sin(a1) * radius).toFloat())
            val ctrlR = radius * 0.88f
            val ctrl = Offset(origin.x + (cos(aMid) * ctrlR).toFloat(), origin.y + (sin(aMid) * ctrlR).toFloat())
            if (i == 0) path.moveTo(p0.x, p0.y)
            path.quadraticTo(ctrl.x, ctrl.y, p1.x, p1.y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.05f, cap = StrokeCap.Round)
        )
    }
}
