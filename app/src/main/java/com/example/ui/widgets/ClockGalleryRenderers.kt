package com.example.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.widgets.WidgetWeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal data class ClockVisualTokens(
    val isLight: Boolean,
    val backgroundBrush: Brush,
    val backgroundSolid: Color,
    val dialFill: Color,
    val dialRim: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val hourHand: Color,
    val minuteHand: Color,
    val accent: Color,
    val cardBorder: Color,
    val surfaceOverlay: Color
)

@Composable
internal fun rememberClockVisualTokens(config: ClockGalleryConfig): ClockVisualTokens {
    val palette = LocalAutoDeckTheme.current
    return remember(config, palette) {
        val isLight = when (config.appearanceMode) {
            ClockAppearanceMode.LIGHT -> true
            ClockAppearanceMode.DARK -> false
            ClockAppearanceMode.FOLLOW_APP -> {
                if (config.backgroundStyle != ClockBackgroundStyle.THEME_SURFACE) {
                    config.backgroundStyle.isLightBackground
                } else if (config.dialColor != ClockDialColor.THEME_DEFAULT) {
                    config.dialColor.isLightSurface
                } else {
                    palette.isLightTheme
                }
            }
        }
        val bgBase = config.backgroundStyle.toColorOrNull() ?: if (isLight) Color(0xFFF3ECE0) else palette.panelBottom
        val bgTop = when (config.backgroundStyle) {
            ClockBackgroundStyle.PURE_BLACK -> Color(0xFF040507)
            ClockBackgroundStyle.CARBON_GRID -> Color(0xFF1D212A)
            ClockBackgroundStyle.DEEP_BLUE -> Color(0xFF122C50)
            ClockBackgroundStyle.WARM_BEIGE -> Color(0xFFF6EFE2)
            ClockBackgroundStyle.VINTAGE_PAPER -> Color(0xFFECE0C6)
            ClockBackgroundStyle.OBSIDIAN_GRADIENT -> Color(0xFF182032)
            ClockBackgroundStyle.THEME_SURFACE -> if (isLight) Color(0xFFF7F2E8) else palette.panelTop
        }
        val dialFill = config.dialColor.toColorOrNull() ?: when {
            config.selectedFaceId == ClockFaceId.MODERN_BLUE_DIAL -> Color(0xFF0E2546)
            config.selectedFaceId == ClockFaceId.VINTAGE_ANALOG -> Color(0xFFE9DCC2)
            isLight -> Color(0xFFFAF6EE)
            else -> Color(0xFF111520)
        }
        val effectiveDialIsLight = config.dialColor.takeIf { it != ClockDialColor.THEME_DEFAULT }?.isLightSurface
            ?: (config.selectedFaceId == ClockFaceId.VINTAGE_ANALOG || isLight)
        val primaryText = if (isLight) Color(0xFF1C1712) else Color(0xFFF5F7FB)
        val secondaryText = if (isLight) Color(0xFF665A48) else Color(0xFF9EA8BC)
        val defaultHand = if (effectiveDialIsLight) Color(0xFF1E1915) else Color(0xFFF4F6FB)
        val handColor = config.handColor.toColorOrNull() ?: defaultHand
        val accent = config.accentColor.toColorOrNull() ?: when (config.selectedFaceId) {
            ClockFaceId.RETRO_DIGITAL -> Color(0xFF42D69A)
            ClockFaceId.AUTOMOTIVE_INSTRUMENT -> Color(0xFFE95656)
            ClockFaceId.MODERN_BLUE_DIAL -> Color(0xFF5FB2FF)
            ClockFaceId.LUXURY_ANALOG, ClockFaceId.CHRONOGRAPH -> Color(0xFFD9AE55)
            else -> palette.accent
        }
        ClockVisualTokens(
            isLight = isLight,
            backgroundBrush = Brush.verticalGradient(listOf(bgTop, bgBase)),
            backgroundSolid = bgBase,
            dialFill = dialFill,
            dialRim = if (effectiveDialIsLight) Color(0xFF8C7A5D).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f),
            primaryText = primaryText,
            secondaryText = secondaryText,
            hourHand = handColor,
            minuteHand = if (config.handColor == ClockHandColor.AUTO_CONTRAST) handColor.copy(alpha = 0.96f) else handColor,
            accent = accent,
            cardBorder = if (isLight) Color(0xFF3E3121).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.12f),
            surfaceOverlay = if (isLight) Color(0xFF3E3121).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f)
        )
    }
}

/**
 * Adaptive low-CPU Android system clock ticker.
 * Uses gentle ~80ms smooth sweep strictly when visible smooth analog hands are active,
 * 1000ms for standard ticking/digital seconds, and 15_000ms when seconds are hidden.
 */
@Composable
internal fun rememberClockEpochMs(
    faceId: ClockFaceId,
    showSecondHand: Boolean,
    enableSmoothSweep: Boolean,
    isPreview: Boolean
): Long {
    val intervalMs = remember(faceId, showSecondHand, enableSmoothSweep, isPreview) {
        when {
            isPreview -> 1000L
            !showSecondHand && faceId.category == ClockGalleryCategory.ANALOG -> 15_000L
            enableSmoothSweep && showSecondHand &&
                (faceId.category == ClockGalleryCategory.ANALOG || faceId == ClockFaceId.HYBRID_ANALOG_DIGITAL) -> 80L
            showSecondHand -> 1000L
            else -> 15_000L
        }
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs) {
        while (isActive) {
            nowMs = System.currentTimeMillis()
            delay(intervalMs)
        }
    }
    return nowMs
}

internal fun formatClockTime(epochMs: Long, use24h: Boolean, showSeconds: Boolean, zone: TimeZone = TimeZone.getDefault()): String {
    val pattern = when {
        use24h && showSeconds -> "HH:mm:ss"
        use24h -> "HH:mm"
        showSeconds -> "h:mm:ss"
        else -> "h:mm"
    }
    return SimpleDateFormat(pattern, Locale.US).apply { timeZone = zone }.format(Date(epochMs))
}

internal fun formatAmPm(epochMs: Long, zone: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat("a", Locale.US).apply { timeZone = zone }.format(Date(epochMs))

internal fun formatClockMeta(epochMs: Long, showDay: Boolean, showDate: Boolean, shortForm: Boolean = false): String {
    val date = Date(epochMs)
    val parts = buildList {
        if (showDay) add(SimpleDateFormat(if (shortForm) "EEE" else "EEEE", Locale.getDefault()).format(date))
        if (showDate) add(SimpleDateFormat(if (shortForm) "d MMM" else "d MMM yyyy", Locale.getDefault()).format(date))
    }
    return parts.joinToString(" • ")
}

/**
 * Single reusable entry point for all 21 live AutoDeck Clock Gallery faces.
 * Scales responsively inside Main Home, Widget Dashboard, Gallery previews, and Clock Screensaver.
 */
@Composable
fun ClockGalleryFace(
    config: ClockGalleryConfig,
    modifier: Modifier = Modifier,
    weatherSnapshot: WidgetWeatherSnapshot = WidgetWeatherSnapshot(),
    heroLayout: Boolean = false,
    compactMode: Boolean = false,
    screensaverMode: Boolean = false,
    isPreview: Boolean = false,
    enableSmoothSweep: Boolean = true,
    overrideDateText: String? = null
) {
    val safeCfg = remember(config) { config.sanitized() }
    val tokens = rememberClockVisualTokens(safeCfg)
    val nowMs = rememberClockEpochMs(
        faceId = safeCfg.selectedFaceId,
        showSecondHand = safeCfg.showSecondHand,
        enableSmoothSweep = enableSmoothSweep && !isPreview,
        isPreview = isPreview
    )
    val showMetaFooter = (safeCfg.showDate || safeCfg.showDay) && !compactMode &&
        safeCfg.selectedFaceId != ClockFaceId.DATE_AND_DAY &&
        safeCfg.selectedFaceId != ClockFaceId.HYBRID_ANALOG_DIGITAL

    val frameModifier = if (screensaverMode) {
        modifier
            .fillMaxSize()
            .testTag("clock_gallery_face_${safeCfg.selectedFaceId.key}")
    } else if (safeCfg.backgroundStyle != ClockBackgroundStyle.THEME_SURFACE) {
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(if (isPreview) 12.dp else 16.dp))
            .background(tokens.backgroundBrush)
            .border(1.dp, tokens.cardBorder, RoundedCornerShape(if (isPreview) 12.dp else 16.dp))
            .testTag("clock_gallery_face_${safeCfg.selectedFaceId.key}")
    } else {
        modifier
            .fillMaxSize()
            .testTag("clock_gallery_face_${safeCfg.selectedFaceId.key}")
    }

    Box(
        modifier = frameModifier.padding(
            horizontal = if (isPreview) 6.dp else if (screensaverMode) 20.dp else 8.dp,
            vertical = if (isPreview) 6.dp else if (screensaverMode) 16.dp else 4.dp
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (safeCfg.selectedFaceId.category) {
                    ClockGalleryCategory.ANALOG -> AnalogGalleryDial(
                        faceId = safeCfg.selectedFaceId,
                        config = safeCfg,
                        tokens = tokens,
                        epochMs = nowMs,
                        heroLayout = heroLayout || screensaverMode,
                        isPreview = isPreview
                    )
                    ClockGalleryCategory.DIGITAL -> DigitalGalleryClock(
                        faceId = safeCfg.selectedFaceId,
                        config = safeCfg,
                        tokens = tokens,
                        epochMs = nowMs,
                        heroLayout = heroLayout || screensaverMode,
                        compactMode = compactMode,
                        isPreview = isPreview
                    )
                    ClockGalleryCategory.ADDITIONAL -> AdditionalGalleryClock(
                        faceId = safeCfg.selectedFaceId,
                        config = safeCfg,
                        tokens = tokens,
                        epochMs = nowMs,
                        weather = weatherSnapshot,
                        heroLayout = heroLayout || screensaverMode,
                        compactMode = compactMode,
                        isPreview = isPreview
                    )
                }
            }

            if (showMetaFooter) {
                val meta = overrideDateText ?: formatClockMeta(
                    epochMs = nowMs,
                    showDay = safeCfg.showDay,
                    showDate = safeCfg.showDate,
                    shortForm = isPreview || compactMode
                )
                if (meta.isNotBlank()) {
                    Spacer(modifier = Modifier.height(if (isPreview) 2.dp else 6.dp))
                    Text(
                        text = meta,
                        style = (if (screensaverMode) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium)
                            .copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = if (isPreview) 10.sp else if (screensaverMode) 18.sp else 12.sp
                            ),
                        color = tokens.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag(if (screensaverMode) "ambient_date_text" else "analog_clock_date_readout")
                    )
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// 1. ANALOG CLOCK ENGINE (All 9 Analog Faces)
// ══════════════════════════════════════════════════════════════════════════════

@Composable
private fun AnalogGalleryDial(
    faceId: ClockFaceId,
    config: ClockGalleryConfig,
    tokens: ClockVisualTokens,
    epochMs: Long,
    heroLayout: Boolean,
    isPreview: Boolean
) {
    val scaleFraction = (config.clockSizePercent / 100f).coerceIn(0.75f, 1.15f)
    val dialLight = config.dialColor.takeIf { it != ClockDialColor.THEME_DEFAULT }?.isLightSurface
        ?: (faceId == ClockFaceId.VINTAGE_ANALOG || tokens.isLight)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val rawMin = minOf(maxWidth.value, maxHeight.value)
        val maxDial = rawMin.coerceAtLeast(16f)
        val minDial = minOf(24f, maxDial)
        val dialSize = (rawMin * (if (heroLayout) 0.90f else 0.92f) * scaleFraction)
            .coerceIn(minDial, maxDial).dp

        val calendar = remember(epochMs) {
            Calendar.getInstance().apply { timeInMillis = epochMs }
        }
        val hours = calendar.get(Calendar.HOUR)
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val minutes = calendar.get(Calendar.MINUTE)
        val seconds = calendar.get(Calendar.SECOND)
        val millis = calendar.get(Calendar.MILLISECOND)
        val smoothSec = seconds + millis / 1000f
        val smoothMin = minutes + smoothSec / 60f
        val smoothHour = hours + smoothMin / 60f

        Canvas(
            modifier = Modifier
                .size(dialSize)
                .aspectRatio(1f)
                .testTag("analog_clock_widget_face")
        ) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer bevel & dial base
            drawCircle(color = tokens.dialRim, radius = radius, center = center)
            val faceFillBrush = when (faceId) {
                ClockFaceId.MODERN_BLUE_DIAL -> Brush.radialGradient(
                    colors = listOf(Color(0xFF1D4B8C), Color(0xFF0A1D38)),
                    center = center,
                    radius = radius
                )
                ClockFaceId.LUXURY_ANALOG -> Brush.radialGradient(
                    colors = listOf(tokens.dialFill.copy(alpha = 0.92f), Color(0xFF050608)),
                    center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
                    radius = radius * 1.15f
                )
                ClockFaceId.VINTAGE_ANALOG -> Brush.radialGradient(
                    colors = listOf(Color(0xFFF3E8D0), Color(0xFFDCC9A3)),
                    center = center,
                    radius = radius
                )
                ClockFaceId.AUTOMOTIVE_INSTRUMENT -> Brush.radialGradient(
                    colors = listOf(Color(0xFF202530), Color(0xFF0B0E14)),
                    center = center,
                    radius = radius
                )
                else -> Brush.radialGradient(
                    colors = listOf(tokens.dialFill, tokens.dialFill.copy(alpha = 0.94f)),
                    center = center,
                    radius = radius
                )
            }
            drawCircle(brush = faceFillBrush, radius = radius * 0.96f, center = center)

            // Face-specific architectural layers
            when (faceId) {
                ClockFaceId.CLASSIC_ANALOG -> {
                    drawCircle(color = tokens.dialRim.copy(alpha = 0.35f), radius = radius * 0.72f, center = center, style = Stroke(width = radius * 0.01f))
                }
                ClockFaceId.LUXURY_ANALOG -> {
                    drawCircle(color = tokens.accent.copy(alpha = 0.55f), radius = radius * 0.93f, center = center, style = Stroke(width = radius * 0.016f))
                    drawCircle(color = tokens.accent.copy(alpha = 0.24f), radius = radius * 0.68f, center = center, style = Stroke(width = radius * 0.01f))
                }
                ClockFaceId.CHRONOGRAPH -> drawChronoSubDials(center, radius, hour24, smoothMin, smoothSec, tokens)
                ClockFaceId.SKELETON_MECHANICAL -> drawSkeletonMechanism(center, radius, smoothSec, tokens)
                ClockFaceId.ROMAN_NUMERAL -> {
                    drawCircle(color = tokens.dialRim.copy(alpha = 0.5f), radius = radius * 0.62f, center = center, style = Stroke(width = radius * 0.012f))
                    drawCircle(color = tokens.dialRim.copy(alpha = 0.3f), radius = radius * 0.59f, center = center, style = Stroke(width = radius * 0.008f))
                }
                ClockFaceId.AUTOMOTIVE_INSTRUMENT -> drawAutomotiveGaugeArc(center, radius, tokens)
                ClockFaceId.VINTAGE_ANALOG -> drawVintageRailroadTrack(center, radius, dialLight)
                ClockFaceId.MODERN_BLUE_DIAL -> {
                    for (i in 0 until 12) {
                        val a = (i * 30.0) * PI / 180.0
                        drawLine(
                            color = Color.White.copy(alpha = 0.06f),
                            start = center,
                            end = Offset(center.x + cos(a).toFloat() * radius * 0.92f, center.y + sin(a).toFloat() * radius * 0.92f),
                            strokeWidth = radius * 0.015f
                        )
                    }
                }
                else -> Unit
            }

            // Markers & numerals
            val markerColor = if (dialLight) Color(0xFF282018) else Color(0xFFEAF0FA)
            drawClockMarkers(
                faceId = faceId,
                center = center,
                radius = radius,
                markerColor = markerColor,
                accent = tokens.accent,
                showNumbers = config.showNumbers && !isPreview
            )

            // Hands
            val hourAngle = smoothHour * 30f
            val minuteAngle = smoothMin * 6f
            val secondAngle = smoothSec * 6f

            drawGalleryHand(
                center = center,
                angleDeg = hourAngle,
                length = radius * (if (faceId == ClockFaceId.AUTOMOTIVE_INSTRUMENT) 0.50f else 0.48f),
                width = radius * (if (faceId == ClockFaceId.MINIMAL_ANALOG) 0.032f else 0.052f),
                color = if (faceId == ClockFaceId.VINTAGE_ANALOG && config.handColor == ClockHandColor.AUTO_CONTRAST) Color(0xFF2D2218) else tokens.hourHand,
                pointed = faceId in setOf(ClockFaceId.LUXURY_ANALOG, ClockFaceId.ROMAN_NUMERAL, ClockFaceId.VINTAGE_ANALOG, ClockFaceId.AUTOMOTIVE_INSTRUMENT)
            )
            drawGalleryHand(
                center = center,
                angleDeg = minuteAngle,
                length = radius * (if (faceId == ClockFaceId.MINIMAL_ANALOG) 0.78f else 0.72f),
                width = radius * (if (faceId == ClockFaceId.MINIMAL_ANALOG) 0.022f else 0.036f),
                color = if (faceId == ClockFaceId.VINTAGE_ANALOG && config.handColor == ClockHandColor.AUTO_CONTRAST) Color(0xFF2D2218) else tokens.minuteHand,
                pointed = faceId in setOf(ClockFaceId.LUXURY_ANALOG, ClockFaceId.ROMAN_NUMERAL, ClockFaceId.VINTAGE_ANALOG, ClockFaceId.AUTOMOTIVE_INSTRUMENT)
            )
            if (config.showSecondHand) {
                rotate(degrees = secondAngle, pivot = center) {
                    drawLine(
                        color = tokens.accent,
                        start = Offset(center.x, center.y + radius * 0.16f),
                        end = Offset(center.x, center.y - radius * 0.80f),
                        strokeWidth = (radius * 0.018f).coerceAtLeast(1.4f),
                        cap = StrokeCap.Round
                    )
                    if (faceId == ClockFaceId.VINTAGE_ANALOG || faceId == ClockFaceId.CHRONOGRAPH) {
                        drawCircle(color = tokens.accent, radius = radius * 0.032f, center = Offset(center.x, center.y - radius * 0.62f))
                    }
                }
            }

            // Center cap
            drawCircle(color = tokens.accent, radius = radius * 0.055f, center = center)
            drawCircle(color = tokens.dialFill, radius = radius * 0.024f, center = center)
        }
    }
}

private fun DrawScope.drawClockMarkers(
    faceId: ClockFaceId,
    center: Offset,
    radius: Float,
    markerColor: Color,
    accent: Color,
    showNumbers: Boolean
) {
    val romanLabels = arrayOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")
    for (i in 0 until 60) {
        val isHour = i % 5 == 0
        val isQuarter = i % 15 == 0
        if (faceId == ClockFaceId.MINIMAL_ANALOG && !isHour) continue

        val rad = (i * 6.0 - 90.0) * PI / 180.0
        val outerR = radius * 0.89f
        val innerR = when {
            isQuarter -> radius * if (faceId == ClockFaceId.MINIMAL_ANALOG) 0.72f else 0.75f
            isHour -> radius * if (faceId == ClockFaceId.MINIMAL_ANALOG) 0.78f else 0.80f
            else -> radius * 0.855f
        }
        val strokeW = when {
            isQuarter -> radius * if (faceId == ClockFaceId.AUTOMOTIVE_INSTRUMENT) 0.032f else 0.022f
            isHour -> radius * 0.016f
            else -> radius * 0.008f
        }
        val tickColor = when {
            faceId == ClockFaceId.AUTOMOTIVE_INSTRUMENT && i in 45..59 -> Color(0xFFE95656)
            isQuarter && (faceId == ClockFaceId.LUXURY_ANALOG || faceId == ClockFaceId.MODERN_BLUE_DIAL) -> accent
            isHour -> markerColor
            else -> markerColor.copy(alpha = 0.42f)
        }
        drawLine(
            color = tickColor,
            start = Offset(center.x + cos(rad).toFloat() * innerR, center.y + sin(rad).toFloat() * innerR),
            end = Offset(center.x + cos(rad).toFloat() * outerR, center.y + sin(rad).toFloat() * outerR),
            strokeWidth = strokeW.coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }

    if (showNumbers && faceId != ClockFaceId.MINIMAL_ANALOG && faceId != ClockFaceId.CHRONOGRAPH) {
        val textPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(
                (markerColor.alpha * 255).toInt(),
                (markerColor.red * 255).toInt(),
                (markerColor.green * 255).toInt(),
                (markerColor.blue * 255).toInt()
            )
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = (radius * (if (faceId == ClockFaceId.ROMAN_NUMERAL) 0.14f else 0.15f)).coerceAtLeast(10f)
            typeface = if (faceId == ClockFaceId.ROMAN_NUMERAL || faceId == ClockFaceId.VINTAGE_ANALOG) {
                android.graphics.Typeface.SERIF
            } else {
                android.graphics.Typeface.DEFAULT_BOLD
            }
        }
        val numR = radius * (if (faceId == ClockFaceId.ROMAN_NUMERAL) 0.67f else 0.66f)
        val hoursToDraw = if (faceId == ClockFaceId.SKELETON_MECHANICAL || faceId == ClockFaceId.LUXURY_ANALOG) {
            listOf(12, 3, 6, 9)
        } else {
            (1..12).toList()
        }
        for (h in hoursToDraw) {
            val angle = (h * 30.0 - 90.0) * PI / 180.0
            val label = if (faceId == ClockFaceId.ROMAN_NUMERAL) romanLabels[h % 12] else h.toString()
            val tx = center.x + cos(angle).toFloat() * numR
            val ty = center.y + sin(angle).toFloat() * numR - (textPaint.descent() + textPaint.ascent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(label, tx, ty, textPaint)
        }
    }
}

private fun DrawScope.drawChronoSubDials(
    center: Offset,
    radius: Float,
    hour24: Int,
    smoothMin: Float,
    smoothSec: Float,
    tokens: ClockVisualTokens
) {
    // Tachymeter ring
    drawCircle(color = tokens.accent.copy(alpha = 0.25f), radius = radius * 0.91f, center = center, style = Stroke(width = radius * 0.03f))
    val subR = radius * 0.22f
    val specs = listOf(
        Triple(Offset(center.x - radius * 0.36f, center.y), smoothSec * 6f, "SEC"),
        Triple(Offset(center.x + radius * 0.36f, center.y), (hour24 % 24) * 15f, "24H"),
        Triple(Offset(center.x, center.y + radius * 0.36f), smoothMin * 6f, "MIN")
    )
    specs.forEach { (pos, angle, _) ->
        drawCircle(color = Color.White.copy(alpha = 0.06f), radius = subR, center = pos)
        drawCircle(color = tokens.dialRim.copy(alpha = 0.55f), radius = subR, center = pos, style = Stroke(width = radius * 0.012f))
        rotate(degrees = angle, pivot = pos) {
            drawLine(
                color = tokens.accent,
                start = pos,
                end = Offset(pos.x, pos.y - subR * 0.78f),
                strokeWidth = (radius * 0.014f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = tokens.accent, radius = radius * 0.02f, center = pos)
    }
}

private fun DrawScope.drawSkeletonMechanism(
    center: Offset,
    radius: Float,
    smoothSec: Float,
    tokens: ClockVisualTokens
) {
    val gearColor = Color(0xFFB5BAC6).copy(alpha = 0.35f)
    val goldGear = tokens.accent.copy(alpha = 0.55f)
    // Crossed bridges
    drawLine(gearColor, Offset(center.x - radius * 0.78f, center.y), Offset(center.x + radius * 0.78f, center.y), strokeWidth = radius * 0.07f)
    drawLine(gearColor, Offset(center.x, center.y - radius * 0.78f), Offset(center.x, center.y + radius * 0.78f), strokeWidth = radius * 0.055f)
    // Rotating gear train + oscillating balance wheel
    drawSkeletonGear(Offset(center.x - radius * 0.30f, center.y - radius * 0.22f), radius * 0.24f, 10, smoothSec * 12f, gearColor)
    drawSkeletonGear(Offset(center.x + radius * 0.30f, center.y - radius * 0.14f), radius * 0.20f, 8, -smoothSec * 18f, gearColor)
    drawSkeletonGear(Offset(center.x, center.y + radius * 0.36f), radius * 0.24f, 12, sin(smoothSec * PI.toFloat() * 2f) * 35f, goldGear)
}

private fun DrawScope.drawSkeletonGear(center: Offset, r: Float, teeth: Int, angleDeg: Float, color: Color) {
    rotate(angleDeg, pivot = center) {
        drawCircle(color = color, radius = r * 0.78f, center = center, style = Stroke(width = r * 0.18f))
        drawCircle(color = color, radius = r * 0.22f, center = center)
        for (i in 0 until teeth) {
            val a = i * (360f / teeth) * PI.toFloat() / 180f
            drawLine(
                color = color,
                start = Offset(center.x + cos(a) * r * 0.72f, center.y + sin(a) * r * 0.72f),
                end = Offset(center.x + cos(a) * r, center.y + sin(a) * r),
                strokeWidth = (r * 0.20f).coerceAtLeast(1.2f),
                cap = StrokeCap.Square
            )
        }
    }
}

private fun DrawScope.drawAutomotiveGaugeArc(center: Offset, radius: Float, tokens: ClockVisualTokens) {
    val arcR = radius * 0.90f
    val tl = Offset(center.x - arcR, center.y - arcR)
    val sz = Size(arcR * 2f, arcR * 2f)
    drawArc(color = tokens.accent.copy(alpha = 0.28f), startAngle = 135f, sweepAngle = 225f, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = radius * 0.045f, cap = StrokeCap.Round))
    drawArc(color = Color(0xFFE95656), startAngle = 270f, sweepAngle = 90f, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = radius * 0.045f, cap = StrokeCap.Round))
}

private fun DrawScope.drawVintageRailroadTrack(center: Offset, radius: Float, dialLight: Boolean) {
    val track = if (dialLight) Color(0xFF4B3A26).copy(alpha = 0.55f) else Color(0xFFDCC9A3).copy(alpha = 0.45f)
    drawCircle(color = track, radius = radius * 0.90f, center = center, style = Stroke(width = radius * 0.012f))
    drawCircle(color = track, radius = radius * 0.83f, center = center, style = Stroke(width = radius * 0.012f))
}

private fun DrawScope.drawGalleryHand(
    center: Offset,
    angleDeg: Float,
    length: Float,
    width: Float,
    color: Color,
    pointed: Boolean
) {
    rotate(degrees = angleDeg, pivot = center) {
        if (pointed) {
            val path = Path().apply {
                moveTo(center.x, center.y - length)
                lineTo(center.x + width * 0.65f, center.y - length * 0.15f)
                lineTo(center.x + width * 0.35f, center.y + length * 0.14f)
                lineTo(center.x - width * 0.35f, center.y + length * 0.14f)
                lineTo(center.x - width * 0.65f, center.y - length * 0.15f)
                close()
            }
            drawPath(path = path, color = color)
        } else {
            drawLine(
                color = color,
                start = Offset(center.x, center.y + length * 0.12f),
                end = Offset(center.x, center.y - length),
                strokeWidth = width.coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// 2. DIGITAL CLOCK ENGINE (All 6 Digital Faces)
// ══════════════════════════════════════════════════════════════════════════════

@Composable
private fun DigitalGalleryClock(
    faceId: ClockFaceId,
    config: ClockGalleryConfig,
    tokens: ClockVisualTokens,
    epochMs: Long,
    heroLayout: Boolean,
    compactMode: Boolean,
    isPreview: Boolean
) {
    val timeNoSec = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false)
    val amPm = if (!config.use24HourFormat) formatAmPm(epochMs) else ""
    val secondsStr = SimpleDateFormat("ss", Locale.US).format(Date(epochMs))
    val cal = remember(epochMs) { Calendar.getInstance().apply { timeInMillis = epochMs } }
    val hh = String.format(
        Locale.US,
        "%02d",
        if (config.use24HourFormat) cal.get(Calendar.HOUR_OF_DAY) else cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    )
    val mm = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))
    val scale = (config.clockSizePercent / 100f).coerceIn(0.75f, 1.15f)

    when (faceId) {
        ClockFaceId.MINIMAL_DIGITAL -> {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Text(
                    text = timeNoSec,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = ((if (heroLayout) 64f else if (isPreview) 28f else 42f) * scale).sp,
                        letterSpacing = 1.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.primaryText,
                    maxLines = 1
                )
                if (config.showSecondHand && !isPreview) {
                    Text(
                        text = ":$secondsStr",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = tokens.accent,
                        modifier = Modifier.padding(bottom = if (heroLayout) 10.dp else 4.dp)
                    )
                }
                if (amPm.isNotBlank()) {
                    Text(
                        text = " $amPm",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.secondaryText,
                        modifier = Modifier.padding(bottom = if (heroLayout) 10.dp else 4.dp)
                    )
                }
            }
        }

        ClockFaceId.LED_DIGITAL -> {
            val digitText = if (config.showSecondHand && !compactMode && !isPreview) "$hh:$mm:$secondsStr" else "$hh:$mm"
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                SevenSegmentDisplay(
                    text = digitText,
                    litColor = tokens.accent,
                    dimColor = tokens.accent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height((if (heroLayout) 108f else if (isPreview) 36f else 62f).dp * scale)
                )
                if (amPm.isNotBlank() && !isPreview) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(amPm, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 2.sp), color = tokens.accent)
                }
            }
        }

        ClockFaceId.FLIP_CLOCK -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isPreview) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlipCardPair(value = hh, tokens = tokens, isPreview = isPreview, heroLayout = heroLayout, scale = scale)
                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.accent
                )
                FlipCardPair(value = mm, tokens = tokens, isPreview = isPreview, heroLayout = heroLayout, scale = scale)
                if (config.showSecondHand && !isPreview && !compactMode) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.surfaceOverlay,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Text(
                            text = secondsStr,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = tokens.accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        ClockFaceId.AUTOMOTIVE_DIGITAL -> {
            val secProgress = cal.get(Calendar.SECOND) / 60f
            BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val frameH = (maxHeight * 0.88f).coerceAtLeast(48.dp)
                val arcSize = minOf(maxWidth.value * 0.9f, maxHeight.value * 0.95f).dp
                Canvas(modifier = Modifier.size(arcSize)) {
                    val r = min(size.width, size.height) * 0.44f
                    val tl = Offset(center.x - r, center.y - r)
                    val sz = Size(r * 2f, r * 2f)
                    drawArc(color = tokens.cardBorder, startAngle = 140f, sweepAngle = 260f, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = if (isPreview) 3.dp.toPx() else 6.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(color = tokens.accent, startAngle = 140f, sweepAngle = 260f * secProgress, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = if (isPreview) 3.dp.toPx() else 6.dp.toPx(), cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = if (isPreview) 0.dp else 4.dp)) {
                    if (!isPreview && frameH > 90.dp) {
                        Text(
                            text = if (config.use24HourFormat) "24H CLUSTER" else "COCKPIT",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold),
                            color = tokens.accent
                        )
                    }
                    Text(
                        text = timeNoSec,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = ((if (heroLayout) 54f else if (isPreview) 22f else 34f) * scale).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = tokens.primaryText,
                        maxLines = 1
                    )
                    if (config.showSecondHand && !isPreview) {
                        Text(
                            text = "$secondsStr SEC${if (amPm.isNotBlank()) " • $amPm" else ""}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp),
                            color = tokens.secondaryText
                        )
                    }
                }
            }
        }

        ClockFaceId.LARGE_TYPOGRAPHY -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    text = hh,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = ((if (heroLayout) 78f else if (isPreview) 24f else 42f) * scale).sp,
                        lineHeight = ((if (heroLayout) 74f else if (isPreview) 23f else 40f) * scale).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.primaryText,
                    maxLines = 1
                )
                Text(
                    text = mm,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = ((if (heroLayout) 78f else if (isPreview) 24f else 42f) * scale).sp,
                        lineHeight = ((if (heroLayout) 74f else if (isPreview) 23f else 40f) * scale).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.accent,
                    maxLines = 1
                )
            }
        }

        ClockFaceId.RETRO_DIGITAL -> {
            val retroColor = if (config.accentColor == ClockAccentChoice.THEME_ACCENT) Color(0xFF42D69A) else tokens.accent
            val showColon = (cal.get(Calendar.SECOND) % 2 == 0) || !config.showSecondHand || isPreview
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF070C0A),
                border = BorderStroke(1.5.dp, retroColor.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = if (isPreview) 10.dp else 20.dp, vertical = if (isPreview) 6.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$hh${if (showColon) ":" else " "}$mm${if (config.showSecondHand && !isPreview) ":$secondsStr" else ""}",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = ((if (heroLayout) 52f else if (isPreview) 20f else 32f) * scale).sp,
                            letterSpacing = 2.sp
                        ),
                        color = retroColor,
                        maxLines = 1
                    )
                    if (!isPreview) {
                        Text(
                            text = if (config.use24HourFormat) "MODE 24H" else "MODE 12H $amPm",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp),
                            color = retroColor.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun FlipCardPair(
    value: String,
    tokens: ClockVisualTokens,
    isPreview: Boolean,
    heroLayout: Boolean,
    scale: Float
) {
    val cardW = (if (heroLayout) 104f else if (isPreview) 40f else 66f).dp * scale
    val cardH = (if (heroLayout) 114f else if (isPreview) 46f else 72f).dp * scale
    val fontSize = ((if (heroLayout) 58f else if (isPreview) 22f else 38f) * scale).sp

    Surface(
        shape = RoundedCornerShape(if (isPreview) 8.dp else 14.dp),
        color = if (tokens.isLight) Color(0xFF28231D) else Color(0xFF1A1F2B),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.size(cardW, cardH)
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically { -it / 4 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically { it / 4 })
                },
                label = "flip_clock_digit"
            ) { shown ->
                Text(
                    text = shown,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = fontSize,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color(0xFFF5F7FB),
                    maxLines = 1
                )
            }
            // Mechanical hinge line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isPreview) 1.dp else 2.dp)
                    .background(Color.Black.copy(alpha = 0.65f))
            )
        }
    }
}

@Composable
private fun SevenSegmentDisplay(
    text: String,
    litColor: Color,
    dimColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = text.length
        if (count == 0) return@Canvas
        val slotW = size.width / count
        val digitW = slotW * 0.68f
        val digitH = size.height * 0.88f
        val thick = (digitW * 0.18f).coerceIn(2f, 12f)
        val topY = (size.height - digitH) / 2f

        text.forEachIndexed { idx, ch ->
            val left = idx * slotW + (slotW - digitW) / 2f
            if (ch == ':') {
                val r = (thick * 0.72f).coerceAtLeast(2f)
                val cx = idx * slotW + slotW / 2f
                drawCircle(litColor, radius = r, center = Offset(cx, topY + digitH * 0.30f))
                drawCircle(litColor, radius = r, center = Offset(cx, topY + digitH * 0.70f))
            } else {
                val mask = SEVEN_SEGMENT_MASKS[ch] ?: 0
                val halfH = digitH / 2f
                val segments = listOf(
                    Triple(0, Offset(left + thick, topY), Size(digitW - thick * 2, thick)),                 // A top
                    Triple(1, Offset(left + digitW - thick, topY + thick), Size(thick, halfH - thick * 1.5f)), // B top-right
                    Triple(2, Offset(left + digitW - thick, topY + halfH + thick * 0.5f), Size(thick, halfH - thick * 1.5f)), // C bottom-right
                    Triple(3, Offset(left + thick, topY + digitH - thick), Size(digitW - thick * 2, thick)), // D bottom
                    Triple(4, Offset(left, topY + halfH + thick * 0.5f), Size(thick, halfH - thick * 1.5f)),  // E bottom-left
                    Triple(5, Offset(left, topY + thick), Size(thick, halfH - thick * 1.5f)),                 // F top-left
                    Triple(6, Offset(left + thick, topY + halfH - thick * 0.5f), Size(digitW - thick * 2, thick)) // G middle
                )
                segments.forEach { (bit, offset, segSize) ->
                    val on = (mask and (1 shl bit)) != 0
                    drawRoundRect(
                        color = if (on) litColor else dimColor,
                        topLeft = offset,
                        size = segSize,
                        cornerRadius = CornerRadius(thick * 0.45f, thick * 0.45f)
                    )
                }
            }
        }
    }
}

private val SEVEN_SEGMENT_MASKS = mapOf(
    '0' to 0b0111111,
    '1' to 0b0000110,
    '2' to 0b1011011,
    '3' to 0b1001111,
    '4' to 0b1100110,
    '5' to 0b1101101,
    '6' to 0b1111101,
    '7' to 0b0000111,
    '8' to 0b1111111,
    '9' to 0b1101111
)

// ══════════════════════════════════════════════════════════════════════════════
// 3. ADDITIONAL / SPECIALTY CLOCK ENGINE (All 6 Specialty Faces)
// ══════════════════════════════════════════════════════════════════════════════

@Composable
private fun AdditionalGalleryClock(
    faceId: ClockFaceId,
    config: ClockGalleryConfig,
    tokens: ClockVisualTokens,
    epochMs: Long,
    weather: WidgetWeatherSnapshot,
    heroLayout: Boolean,
    compactMode: Boolean,
    isPreview: Boolean
) {
    when (faceId) {
        ClockFaceId.WORLD_CLOCK -> {
            val localTime = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false)
            val zones = remember(config.worldClockZoneId, config.secondaryZoneId) {
                val chosen = listOf(config.worldClockZoneId, config.secondaryZoneId, "UTC").distinct()
                chosen.mapNotNull { id -> WORLD_CLOCK_ZONES.firstOrNull { it.zoneId == id } }.take(if (isPreview) 2 else 3)
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = localTime,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = (if (heroLayout) 48f else if (isPreview) 20f else 30f).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.primaryText,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(if (isPreview) 3.dp else 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (isPreview) 4.dp else 8.dp, Alignment.CenterHorizontally)
                ) {
                    zones.forEach { z ->
                        val zTime = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false, zone = resolveSafeTimeZone(z.zoneId))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.surfaceOverlay,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = if (isPreview) 6.dp else 10.dp, vertical = if (isPreview) 3.dp else 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(z.shortLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isPreview) 9.sp else 11.sp), color = tokens.accent)
                                Text(zTime, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = tokens.primaryText)
                            }
                        }
                    }
                }
            }
        }

        ClockFaceId.DUAL_TIME -> {
            val secondaryOption = WORLD_CLOCK_ZONES.firstOrNull { it.zoneId == config.secondaryZoneId }
                ?: WORLD_CLOCK_ZONES.first()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isPreview) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DualTimePane(
                    label = "HOME",
                    timeText = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false),
                    subText = if (config.use24HourFormat) "24H" else formatAmPm(epochMs),
                    tokens = tokens,
                    isPreview = isPreview,
                    heroLayout = heroLayout,
                    modifier = Modifier.weight(1f)
                )
                DualTimePane(
                    label = secondaryOption.shortLabel,
                    timeText = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false, zone = resolveSafeTimeZone(secondaryOption.zoneId)),
                    subText = secondaryOption.cityName,
                    tokens = tokens,
                    isPreview = isPreview,
                    heroLayout = heroLayout,
                    highlight = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        ClockFaceId.HYBRID_ANALOG_DIGITAL -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isPreview) 8.dp else 14.dp, Alignment.CenterHorizontally)
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    AnalogGalleryDial(
                        faceId = ClockFaceId.CLASSIC_ANALOG,
                        config = config.copy(showNumbers = false),
                        tokens = tokens,
                        epochMs = epochMs,
                        heroLayout = heroLayout,
                        isPreview = isPreview
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = (if (heroLayout) 40f else if (isPreview) 18f else 26f).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = tokens.primaryText,
                        maxLines = 1
                    )
                    if (!config.use24HourFormat) {
                        Text(formatAmPm(epochMs), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = tokens.accent)
                    }
                    if ((config.showDate || config.showDay) && !compactMode) {
                        Text(
                            text = formatClockMeta(epochMs, config.showDay, config.showDate, shortForm = true),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        ClockFaceId.WEATHER_CLOCK -> {
            val tempLabel = weather.temperatureC?.let { "${it.toInt()}°C" } ?: "--°C"
            val conditionLabel = when {
                weather.temperatureC != null && weather.conditionLabel.isNotBlank() -> weather.conditionLabel
                !weather.isOnline -> "Offline"
                !weather.hasLocationPermission -> "No location"
                else -> weather.statusDetail.ifBlank { "Weather unavailable" }
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = (if (heroLayout) 56f else if (isPreview) 22f else 36f).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = tokens.primaryText,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(if (isPreview) 2.dp else 6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = tokens.surfaceOverlay,
                    border = BorderStroke(1.dp, tokens.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isPreview) 8.dp else 12.dp, vertical = if (isPreview) 3.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.cloud(),
                            contentDescription = "Weather status",
                            tint = tokens.accent,
                            modifier = Modifier.size(if (isPreview) 13.dp else 16.dp)
                        )
                        Text(
                            text = "$tempLabel • $conditionLabel",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        ClockFaceId.DATE_AND_DAY -> {
            val dayName = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(epochMs))
            val dateNum = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(epochMs))
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = dayName.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp,
                        fontSize = (if (isPreview) 10f else if (heroLayout) 16f else 12f).sp
                    ),
                    color = tokens.accent,
                    maxLines = 1
                )
                Text(
                    text = dateNum,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = (if (heroLayout) 36f else if (isPreview) 15f else 22f).sp
                    ),
                    color = tokens.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("analog_clock_date_readout")
                )
                Spacer(modifier = Modifier.height(if (isPreview) 2.dp else 6.dp))
                Text(
                    text = formatClockTime(epochMs, config.use24HourFormat, showSeconds = false),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    color = tokens.secondaryText,
                    maxLines = 1
                )
            }
        }

        ClockFaceId.TWELVE_TWENTY_FOUR_CLOCK -> {
            val t12 = formatClockTime(epochMs, use24h = false, showSeconds = false)
            val ap = formatAmPm(epochMs)
            val t24 = formatClockTime(epochMs, use24h = true, showSeconds = false)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isPreview) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DualTimePane(
                    label = "12-HOUR",
                    timeText = t12,
                    subText = ap,
                    tokens = tokens,
                    isPreview = isPreview,
                    heroLayout = heroLayout,
                    modifier = Modifier.weight(1f)
                )
                DualTimePane(
                    label = "24-HOUR",
                    timeText = t24,
                    subText = "24H",
                    tokens = tokens,
                    isPreview = isPreview,
                    heroLayout = heroLayout,
                    highlight = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        else -> Unit
    }
}

@Composable
private fun DualTimePane(
    label: String,
    timeText: String,
    subText: String,
    tokens: ClockVisualTokens,
    isPreview: Boolean,
    heroLayout: Boolean,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(if (isPreview) 10.dp else 14.dp),
        color = if (highlight) tokens.accent.copy(alpha = 0.14f) else tokens.surfaceOverlay,
        border = BorderStroke(1.dp, if (highlight) tokens.accent.copy(alpha = 0.55f) else tokens.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (isPreview) 6.dp else 14.dp, vertical = if (isPreview) 6.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    fontSize = if (isPreview) 9.sp else 11.sp
                ),
                color = if (highlight) tokens.accent else tokens.secondaryText,
                maxLines = 1
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (if (heroLayout) 40f else if (isPreview) 16f else 26f).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = tokens.primaryText,
                maxLines = 1
            )
            if (!isPreview) {
                Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
