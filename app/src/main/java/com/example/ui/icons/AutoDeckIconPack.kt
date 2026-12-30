package com.example.ui.icons

import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.ui.theme.AutoDeckIconPackConfig
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.LocalAutoDeckIconPackConfig
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Subtle procedural automotive frame detail rendered strictly offline in Canvas.
 * Uses only original geometric line work and light points.
 */
enum class IconFrameMotif {
    NONE,
    METALLIC_BEVEL,
    DIWALI_SPARKS,
    CHRISTMAS_RIM,
    HALLOWEEN_GLOW,
    SPIDER_WEB
}

/**
 * Complete offline styling recipe computed for an [AutoDeckIconStyle] + [AutoDeckPalette]
 * + optional [IconShapePreset].
 */
data class IconPackFrameSpec(
    val shape: Shape,
    val innerClipShape: Shape,
    val isCircular: Boolean,
    val containerTop: Color,
    val containerBottom: Color,
    val borderStart: Color,
    val borderEnd: Color,
    val borderWidth: Dp,
    val innerPadding: Dp,
    val colorFilter: ColorFilter?,
    val showInnerRing: Boolean = false,
    val innerRingColor: Color = Color.Transparent,
    val motif: IconFrameMotif = IconFrameMotif.NONE,
    val motifColor: Color = Color.Transparent,
    val fallbackTint: Color
) {
    val borderColor: Color get() = borderStart
}

/**
 * Lightweight bounded in-memory bitmap cache so App Drawer scrolling stays fluid on Android 9 head units.
 */
object AutoDeckIconBitmapCache {
    private const val MAX_ENTRIES = 128
    private const val RENDER_PX = 144

    private val cache = LruCache<String, ImageBitmap>(MAX_ENTRIES)

    fun getOrRender(drawable: Drawable?, cacheKey: String? = null): ImageBitmap? {
        if (drawable == null) return null
        val resolvedKey = if (!cacheKey.isNullOrBlank()) {
            "$cacheKey@$RENDER_PX"
        } else {
            "id:${System.identityHashCode(drawable)}@$RENDER_PX"
        }
        synchronized(cache) {
            cache.get(resolvedKey)?.let { return it }
        }
        val rendered = runCatching {
            drawable.toBitmap(width = RENDER_PX, height = RENDER_PX).asImageBitmap()
        }.getOrNull() ?: return null
        synchronized(cache) {
            cache.put(resolvedKey, rendered)
        }
        return rendered
    }

    fun clear() {
        synchronized(cache) {
            cache.evictAll()
        }
    }
}

object AutoDeckIconPackEngine {

    fun resolveFrameSpec(
        iconStyle: AutoDeckIconStyle,
        palette: AutoDeckPalette,
        shapePreset: IconShapePreset = IconShapePreset.THEME_DEFAULT
    ): IconPackFrameSpec {
        val baseSpec = when (iconStyle) {
            AutoDeckIconStyle.ORIGINAL -> IconPackFrameSpec(
                shape = RoundedCornerShape(0.dp),
                innerClipShape = RoundedCornerShape(0.dp),
                isCircular = false,
                containerTop = Color.Transparent,
                containerBottom = Color.Transparent,
                borderStart = Color.Transparent,
                borderEnd = Color.Transparent,
                borderWidth = 0.dp,
                innerPadding = 0.dp,
                colorFilter = null,
                showInnerRing = false,
                motif = IconFrameMotif.NONE,
                fallbackTint = palette.iconSubtle
            )

            AutoDeckIconStyle.MINIMAL_MONOCHROME -> {
                // Crisp white-silver monochrome conversion preserving internal luminance contrast
                val monoWhiteMatrix = ColorMatrix(
                    floatArrayOf(
                        0.34f, 0.64f, 0.14f, 0f, 30f,
                        0.34f, 0.64f, 0.14f, 0f, 30f,
                        0.34f, 0.64f, 0.14f, 0f, 32f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                IconPackFrameSpec(
                    shape = RoundedCornerShape(14.dp),
                    innerClipShape = RoundedCornerShape(10.dp),
                    isCircular = false,
                    containerTop = Color(0xFF212630),
                    containerBottom = Color(0xFF13161D),
                    borderStart = Color(0x62FFFFFF),
                    borderEnd = Color(0x28CBD5E1),
                    borderWidth = 1.2.dp,
                    innerPadding = 6.dp,
                    colorFilter = ColorFilter.colorMatrix(monoWhiteMatrix),
                    showInnerRing = true,
                    innerRingColor = Color(0x22FFFFFF),
                    motif = IconFrameMotif.NONE,
                    fallbackTint = Color(0xFFF5F7FA)
                )
            }

            AutoDeckIconStyle.PREMIUM_GOLD_WHITE -> {
                val champagneMatrix = ColorMatrix(
                    floatArrayOf(
                        1.05f, 0.05f, 0.00f, 0f, 8f,
                        0.03f, 0.99f, 0.00f, 0f, 4f,
                        0.00f, 0.00f, 0.85f, 0f, -2f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                IconPackFrameSpec(
                    shape = RoundedCornerShape(15.dp),
                    innerClipShape = RoundedCornerShape(10.dp),
                    isCircular = false,
                    containerTop = Color(0xFF2B2216),
                    containerBottom = Color(0xFF16100A),
                    borderStart = Color(0xFFF6DFA0),
                    borderEnd = Color(0xFFC5933A),
                    borderWidth = 1.4.dp,
                    innerPadding = 6.dp,
                    colorFilter = ColorFilter.colorMatrix(champagneMatrix),
                    showInnerRing = true,
                    innerRingColor = Color(0x4DFFF0C2),
                    motif = IconFrameMotif.METALLIC_BEVEL,
                    motifColor = Color(0x38FFF1C7),
                    fallbackTint = Color(0xFFF6D98B)
                )
            }

            AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE -> {
                val sapphireMatrix = ColorMatrix(
                    floatArrayOf(
                        0.90f, 0.00f, 0.04f, 0f, 0f,
                        0.00f, 0.97f, 0.05f, 0f, 5f,
                        0.04f, 0.06f, 1.08f, 0f, 14f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                IconPackFrameSpec(
                    shape = RoundedCornerShape(15.dp),
                    innerClipShape = RoundedCornerShape(10.dp),
                    isCircular = false,
                    containerTop = Color(0xFF142E5C),
                    containerBottom = Color(0xFF091732),
                    borderStart = Color(0xFFC4E4FF),
                    borderEnd = Color(0xFF4D98F0),
                    borderWidth = 1.3.dp,
                    innerPadding = 6.dp,
                    colorFilter = ColorFilter.colorMatrix(sapphireMatrix),
                    showInnerRing = true,
                    innerRingColor = Color(0x40FFFFFF),
                    motif = IconFrameMotif.METALLIC_BEVEL,
                    motifColor = Color(0x28D4ECFF),
                    fallbackTint = Color(0xFFEAF4FF)
                )
            }

            AutoDeckIconStyle.BEIGE_PREMIUM -> {
                val warmLeatherMatrix = ColorMatrix(
                    floatArrayOf(
                        0.99f, 0.04f, 0.01f, 0f, 5f,
                        0.02f, 0.95f, 0.01f, 0f, 2f,
                        0.00f, 0.01f, 0.87f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                IconPackFrameSpec(
                    shape = RoundedCornerShape(15.dp),
                    innerClipShape = RoundedCornerShape(10.dp),
                    isCircular = false,
                    containerTop = Color(0xFFFAF3E7),
                    containerBottom = Color(0xFFE5D4BA),
                    borderStart = Color(0xFFB37D4A),
                    borderEnd = Color(0xFF7D4E27),
                    borderWidth = 1.3.dp,
                    innerPadding = 6.dp,
                    colorFilter = ColorFilter.colorMatrix(warmLeatherMatrix),
                    showInnerRing = true,
                    innerRingColor = Color(0x3D6E4826),
                    motif = IconFrameMotif.NONE,
                    fallbackTint = Color(0xFF3E2B1C)
                )
            }

            AutoDeckIconStyle.ROUNDED -> IconPackFrameSpec(
                shape = RoundedCornerShape(16.dp),
                innerClipShape = RoundedCornerShape(11.dp),
                isCircular = false,
                containerTop = palette.panelElevated,
                containerBottom = palette.panelMid,
                borderStart = palette.accentSoft.copy(alpha = 0.50f),
                borderEnd = palette.borderSubtle,
                borderWidth = 1.2.dp,
                innerPadding = 6.dp,
                colorFilter = null,
                showInnerRing = false,
                motif = IconFrameMotif.NONE,
                fallbackTint = palette.iconPrimary
            )

            AutoDeckIconStyle.FESTIVAL_THEMED -> festivalFrameSpec(palette)

            AutoDeckIconStyle.SPIDER_MAN -> IconPackFrameSpec(
                shape = RoundedCornerShape(14.dp),
                innerClipShape = RoundedCornerShape(10.dp),
                isCircular = false,
                containerTop = Color(0xFF172F66),
                containerBottom = Color(0xFF0A1634),
                borderStart = Color(0xFFE63038),
                borderEnd = Color(0xFF4292FF),
                borderWidth = 1.5.dp,
                innerPadding = 6.dp,
                colorFilter = null,
                showInnerRing = true,
                innerRingColor = Color(0x5552A1FF),
                motif = IconFrameMotif.SPIDER_WEB,
                motifColor = Color(0x42D8E8FF),
                fallbackTint = Color(0xFFF6F9FF)
            )

            AutoDeckIconStyle.OUTLINE_MINIMAL -> {
                val minimalFilter = ColorMatrix(
                    if (palette.isLightTheme) {
                        floatArrayOf(
                            0.24f, 0.44f, 0.08f, 0f, 18f,
                            0.25f, 0.46f, 0.09f, 0f, 20f,
                            0.27f, 0.48f, 0.11f, 0f, 24f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    } else {
                        floatArrayOf(
                            0.30f, 0.56f, 0.14f, 0f, 24f,
                            0.28f, 0.52f, 0.16f, 0f, 22f,
                            0.32f, 0.58f, 0.20f, 0f, 34f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    }
                )
                IconPackFrameSpec(
                    shape = RoundedCornerShape(14.dp),
                    innerClipShape = RoundedCornerShape(10.dp),
                    isCircular = false,
                    containerTop = palette.panelTop,
                    containerBottom = palette.panelMid,
                    borderStart = palette.dividerMuted,
                    borderEnd = palette.borderSubtle,
                    borderWidth = 1.25.dp,
                    innerPadding = 6.dp,
                    colorFilter = ColorFilter.colorMatrix(minimalFilter),
                    showInnerRing = false,
                    motif = IconFrameMotif.NONE,
                    fallbackTint = palette.iconPrimary
                )
            }

            AutoDeckIconStyle.FILLED_SOLID -> {
                val harmonizedMatrix = ColorMatrix(
                    if (palette.isLightTheme) {
                        floatArrayOf(
                            0.26f, 0.48f, 0.10f, 0f, 16f,
                            0.27f, 0.49f, 0.12f, 0f, 18f,
                            0.30f, 0.52f, 0.14f, 0f, 26f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    } else {
                        floatArrayOf(
                            0.32f, 0.46f, 0.12f, 0f, 24f,
                            0.26f, 0.44f, 0.16f, 0f, 18f,
                            0.36f, 0.56f, 0.24f, 0f, 44f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    }
                )
                IconPackFrameSpec(
                    shape = RoundedCornerShape(15.dp),
                    innerClipShape = RoundedCornerShape(11.dp),
                    isCircular = false,
                    containerTop = palette.accentContainer,
                    containerBottom = AutoDeckThemeEngine.blendColors(palette.accentContainer, palette.panelMid, 0.35f),
                    borderStart = palette.accent.copy(alpha = 0.55f),
                    borderEnd = palette.borderSubtle,
                    borderWidth = 1.2.dp,
                    innerPadding = 6.dp,
                    colorFilter = ColorFilter.colorMatrix(harmonizedMatrix),
                    showInnerRing = true,
                    innerRingColor = palette.accentSoft.copy(alpha = 0.25f),
                    motif = IconFrameMotif.NONE,
                    fallbackTint = palette.iconPrimary
                )
            }

            AutoDeckIconStyle.CUSTOM_UPLOADED -> IconPackFrameSpec(
                shape = RoundedCornerShape(15.dp),
                innerClipShape = RoundedCornerShape(11.dp),
                isCircular = false,
                containerTop = palette.panelElevated,
                containerBottom = palette.panelMid,
                borderStart = palette.accentSoft.copy(alpha = 0.45f),
                borderEnd = palette.borderSubtle,
                borderWidth = 1.1.dp,
                innerPadding = 4.dp,
                colorFilter = null,
                showInnerRing = false,
                motif = IconFrameMotif.NONE,
                fallbackTint = palette.iconPrimary
            )
        }

        return applyShapePreset(baseSpec, iconStyle, shapePreset)
    }

    private fun applyShapePreset(
        base: IconPackFrameSpec,
        iconStyle: AutoDeckIconStyle,
        shapePreset: IconShapePreset
    ): IconPackFrameSpec {
        // Original icons remain strictly untouched so original app outlines stay authentic.
        if (iconStyle == AutoDeckIconStyle.ORIGINAL || shapePreset == IconShapePreset.THEME_DEFAULT) {
            return base
        }
        return when (shapePreset) {
            IconShapePreset.THEME_DEFAULT -> base
            IconShapePreset.ROUNDED_SQUARE -> base.copy(
                shape = RoundedCornerShape(13.dp),
                innerClipShape = RoundedCornerShape(9.dp),
                isCircular = false
            )
            IconShapePreset.SOFT_ROUNDED -> base.copy(
                shape = RoundedCornerShape(20.dp),
                innerClipShape = RoundedCornerShape(14.dp),
                isCircular = false
            )
            IconShapePreset.CIRCLE -> base.copy(
                shape = CircleShape,
                innerClipShape = CircleShape,
                isCircular = true
            )
        }
    }

    private fun festivalFrameSpec(palette: AutoDeckPalette): IconPackFrameSpec {
        return when (palette.id) {
            AutoDeckThemeId.DIWALI -> IconPackFrameSpec(
                shape = RoundedCornerShape(15.dp),
                innerClipShape = RoundedCornerShape(10.dp),
                isCircular = false,
                containerTop = Color(0xFF3C1A4B),
                containerBottom = Color(0xFF1E0B27),
                borderStart = Color(0xFFFFD86B),
                borderEnd = Color(0xFFE88A2E),
                borderWidth = 1.5.dp,
                innerPadding = 6.dp,
                colorFilter = null,
                showInnerRing = true,
                innerRingColor = Color(0x66FFDA79),
                motif = IconFrameMotif.DIWALI_SPARKS,
                motifColor = Color(0x99FFE082),
                fallbackTint = Color(0xFFFFDA79)
            )
            AutoDeckThemeId.CHRISTMAS -> IconPackFrameSpec(
                shape = RoundedCornerShape(15.dp),
                innerClipShape = RoundedCornerShape(10.dp),
                isCircular = false,
                containerTop = Color(0xFF194232),
                containerBottom = Color(0xFF0C221A),
                borderStart = Color(0xFFEEC862),
                borderEnd = Color(0xFFE04848),
                borderWidth = 1.5.dp,
                innerPadding = 6.dp,
                colorFilter = null,
                showInnerRing = true,
                innerRingColor = Color(0x78E04848),
                motif = IconFrameMotif.CHRISTMAS_RIM,
                motifColor = Color(0x88F6DC8C),
                fallbackTint = Color(0xFFFFF4D2)
            )
            AutoDeckThemeId.HALLOWEEN -> IconPackFrameSpec(
                shape = RoundedCornerShape(14.dp),
                innerClipShape = RoundedCornerShape(10.dp),
                isCircular = false,
                containerTop = Color(0xFF2D1742),
                containerBottom = Color(0xFF14091E),
                borderStart = Color(0xFFFF882E),
                borderEnd = Color(0xFFA975FF),
                borderWidth = 1.5.dp,
                innerPadding = 6.dp,
                colorFilter = null,
                showInnerRing = true,
                innerRingColor = Color(0x55B388FF),
                motif = IconFrameMotif.HALLOWEEN_GLOW,
                motifColor = Color(0x80FF9E4F),
                fallbackTint = Color(0xFFFFAB66)
            )
            else -> IconPackFrameSpec(
                // Festive gold-plum fallback when user selects Festival Icons manually on another theme
                shape = RoundedCornerShape(15.dp),
                innerClipShape = RoundedCornerShape(10.dp),
                isCircular = false,
                containerTop = Color(0xFF331840),
                containerBottom = Color(0xFF1A0C22),
                borderStart = Color(0xFFF6C453),
                borderEnd = Color(0xFFD97C36),
                borderWidth = 1.4.dp,
                innerPadding = 6.dp,
                colorFilter = null,
                showInnerRing = true,
                innerRingColor = Color(0x55FFDA79),
                motif = IconFrameMotif.DIWALI_SPARKS,
                motifColor = Color(0x88FFE082),
                fallbackTint = Color(0xFFFFDA79)
            )
        }
    }
}

/**
 * Renders a real installed Android application [Drawable] styled according to AutoDeck's active
 * [AutoDeckIconPackConfig] & [AutoDeckPalette], preserving full app recognizability and gracefully
 * falling back to the original icon or a crisp vector badge if the drawable is unavailable.
 */
@Composable
fun StyledAppIcon(
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconStyle: AutoDeckIconStyle? = null,
    shapePreset: IconShapePreset? = null,
    palette: AutoDeckPalette = LocalAutoDeckTheme.current,
    cacheKey: String? = null
) {
    val activeConfig = LocalAutoDeckIconPackConfig.current
    val resolvedStyle = iconStyle ?: activeConfig.style
    val resolvedShape = shapePreset ?: activeConfig.shapePreset

    val spec = remember(resolvedStyle, palette, resolvedShape) {
        AutoDeckIconPackEngine.resolveFrameSpec(
            iconStyle = resolvedStyle,
            palette = palette,
            shapePreset = resolvedShape
        )
    }
    val imageBitmap = remember(drawable, cacheKey) {
        AutoDeckIconBitmapCache.getOrRender(drawable = drawable, cacheKey = cacheKey)
    }

    StyledIconFrame(
        spec = spec,
        palette = palette,
        modifier = modifier
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                colorFilter = spec.colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(spec.innerPadding)
                    .clip(spec.innerClipShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(spec.innerPadding)
                    .clip(spec.innerClipShape)
                    .background(palette.panelElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.gridApps(),
                    contentDescription = contentDescription,
                    tint = spec.fallbackTint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Renders a styled fallback vector preview icon using the exact same [IconPackFrameSpec] pipeline.
 * Used only when a preview device has fewer than 4 installed launchable apps.
 */
@Composable
fun StyledPreviewVectorIcon(
    icon: ImageVector,
    contentDescription: String,
    accentTint: Color,
    modifier: Modifier = Modifier,
    iconStyle: AutoDeckIconStyle = LocalAutoDeckIconPackConfig.current.style,
    shapePreset: IconShapePreset = LocalAutoDeckIconPackConfig.current.shapePreset,
    palette: AutoDeckPalette = LocalAutoDeckTheme.current
) {
    val spec = remember(iconStyle, palette, shapePreset) {
        AutoDeckIconPackEngine.resolveFrameSpec(
            iconStyle = iconStyle,
            palette = palette,
            shapePreset = shapePreset
        )
    }
    val iconTint = when (iconStyle) {
        AutoDeckIconStyle.MINIMAL_MONOCHROME -> Color(0xFFF5F7FA)
        AutoDeckIconStyle.PREMIUM_GOLD_WHITE -> Color(0xFFF6D98B)
        AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE -> Color(0xFFEAF4FF)
        AutoDeckIconStyle.BEIGE_PREMIUM -> Color(0xFF4B3422)
        AutoDeckIconStyle.OUTLINE_MINIMAL,
        AutoDeckIconStyle.FILLED_SOLID,
        AutoDeckIconStyle.CUSTOM_UPLOADED -> palette.iconPrimary
        else -> accentTint
    }

    StyledIconFrame(
        spec = spec,
        palette = palette,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(spec.innerPadding)
                .clip(spec.innerClipShape)
                .background(
                    if (iconStyle == AutoDeckIconStyle.ORIGINAL) {
                        accentTint.copy(alpha = 0.22f)
                    } else {
                        Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.fillMaxSize(0.62f)
            )
        }
    }
}

@Composable
private fun StyledIconFrame(
    spec: IconPackFrameSpec,
    palette: AutoDeckPalette,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val borderBrush = remember(spec.borderStart, spec.borderEnd) {
        Brush.linearGradient(listOf(spec.borderStart, spec.borderEnd))
    }
    val containerModifier = if (spec.borderWidth > 0.dp) {
        modifier
            .clip(spec.shape)
            .background(Brush.verticalGradient(listOf(spec.containerTop, spec.containerBottom)))
            .border(BorderStroke(spec.borderWidth, borderBrush), spec.shape)
    } else {
        modifier
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        if (spec.showInnerRing || spec.motif != IconFrameMotif.NONE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawMotifDecoration(spec)
                if (spec.showInnerRing) {
                    val inset = 3.dp.toPx()
                    if (spec.isCircular) {
                        drawCircle(
                            color = spec.innerRingColor,
                            radius = (size.minDimension / 2f - inset).coerceAtLeast(1f),
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    } else {
                        drawRoundRect(
                            color = spec.innerRingColor,
                            topLeft = Offset(inset, inset),
                            size = Size(
                                width = (size.width - inset * 2f).coerceAtLeast(1f),
                                height = (size.height - inset * 2f).coerceAtLeast(1f)
                            ),
                            cornerRadius = CornerRadius(10.dp.toPx()),
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }
                }
            }
        }
        content()
    }
}

private fun DrawScope.drawMotifDecoration(spec: IconPackFrameSpec) {
    when (spec.motif) {
        IconFrameMotif.NONE -> Unit

        IconFrameMotif.METALLIC_BEVEL -> {
            // Subtle top-left brushed metallic highlight sheen
            drawLine(
                color = spec.motifColor,
                start = Offset(size.width * 0.14f, size.height * 0.08f),
                end = Offset(size.width * 0.86f, size.height * 0.08f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        IconFrameMotif.DIWALI_SPARKS -> {
            // Crisp warm festive light points in top-left and bottom-right corners
            val r = (size.minDimension * 0.042f).coerceAtLeast(1.4f)
            drawCircle(
                color = spec.motifColor,
                radius = r,
                center = Offset(size.width * 0.16f, size.height * 0.16f)
            )
            drawCircle(
                color = spec.motifColor.copy(alpha = 0.55f),
                radius = r * 0.65f,
                center = Offset(size.width * 0.84f, size.height * 0.84f)
            )
        }

        IconFrameMotif.CHRISTMAS_RIM -> {
            // Tiny festive gold star-dots at top corners
            val r = (size.minDimension * 0.036f).coerceAtLeast(1.2f)
            drawCircle(
                color = spec.motifColor,
                radius = r,
                center = Offset(size.width * 0.18f, size.height * 0.16f)
            )
            drawCircle(
                color = spec.motifColor,
                radius = r,
                center = Offset(size.width * 0.82f, size.height * 0.16f)
            )
        }

        IconFrameMotif.HALLOWEEN_GLOW -> {
            // Soft amber horizon accent along bottom edge
            drawLine(
                color = spec.motifColor,
                start = Offset(size.width * 0.22f, size.height * 0.90f),
                end = Offset(size.width * 0.78f, size.height * 0.90f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        IconFrameMotif.SPIDER_WEB -> {
            // Subtle original geometric corner web pattern (top-right & bottom-left)
            val strokePx = 0.85.dp.toPx()
            val reach = size.minDimension * 0.44f
            drawCornerWeb(
                origin = Offset(size.width, 0f),
                startDeg = 100.0,
                endDeg = 170.0,
                reach = reach,
                color = spec.motifColor,
                strokeWidth = strokePx
            )
            drawCornerWeb(
                origin = Offset(0f, size.height),
                startDeg = 280.0,
                endDeg = 350.0,
                reach = reach * 0.85f,
                color = spec.motifColor.copy(alpha = spec.motifColor.alpha * 0.8f),
                strokeWidth = strokePx
            )
        }
    }
}

private fun DrawScope.drawCornerWeb(
    origin: Offset,
    startDeg: Double,
    endDeg: Double,
    reach: Float,
    color: Color,
    strokeWidth: Float
) {
    val spokes = 4
    val step = (endDeg - startDeg) / (spokes - 1)
    for (i in 0 until spokes) {
        val rad = Math.toRadians(startDeg + step * i)
        val end = Offset(
            x = origin.x + (cos(rad) * reach).toFloat(),
            y = origin.y + (sin(rad) * reach).toFloat()
        )
        drawLine(color = color, start = origin, end = end, strokeWidth = strokeWidth)
    }

    val ringFractions = floatArrayOf(0.45f, 0.82f)
    for (fraction in ringFractions) {
        val r = reach * fraction
        val webArc = Path()
        for (i in 0 until spokes) {
            val rad = Math.toRadians(startDeg + step * i)
            val px = origin.x + (cos(rad) * r).toFloat()
            val py = origin.y + (sin(rad) * r).toFloat()
            if (i == 0) webArc.moveTo(px, py) else webArc.lineTo(px, py)
        }
        drawPath(path = webArc, color = color, style = Stroke(width = strokeWidth))
    }
}
