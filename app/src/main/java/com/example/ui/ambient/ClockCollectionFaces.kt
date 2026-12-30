package com.example.ui.ambient

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PlusJakartaSansFamily
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight, high-legibility AutoDeck Clock Collection renderer.
 * Supports 6 flagship faces across both compact thumbnail cards and full-screen screensaver mode.
 */
@Composable
fun AutoDeckClockFace(
    design: AutoDeckClockDesign,
    appearancePalette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    timeFormat: ClockTimeFormat,
    showSeconds: Boolean,
    showDate: Boolean,
    showNumerals: Boolean = true,
    isHero: Boolean = false,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("clock_face_${design.key}"),
        contentAlignment = Alignment.Center
    ) {
        val minDim = min(maxWidth.value, maxHeight.value)
        when (design) {
            AutoDeckClockDesign.CLASSIC_ANALOG -> ClassicAnalogClockFace(
                palette = appearancePalette,
                time = time,
                date = date,
                showSeconds = showSeconds,
                showDate = showDate,
                showNumerals = showNumerals,
                isHero = isHero,
                dialSizeDp = (minDim * if (isHero && showDate) 0.72f else 0.86f).coerceIn(58f, 380f)
            )
            AutoDeckClockDesign.MINIMAL_ANALOG -> MinimalAnalogClockFace(
                palette = appearancePalette,
                time = time,
                date = date,
                timeFormat = timeFormat,
                showSeconds = showSeconds,
                showDate = showDate,
                isHero = isHero,
                dialSizeDp = (minDim * if (isHero && showDate) 0.70f else 0.84f).coerceIn(58f, 370f)
            )
            AutoDeckClockDesign.PREMIUM_ANALOG -> PremiumAnalogClockFace(
                palette = appearancePalette,
                time = time,
                date = date,
                showSeconds = showSeconds,
                showDate = showDate,
                showNumerals = showNumerals,
                isHero = isHero,
                dialSizeDp = (minDim * if (isHero && showDate) 0.74f else 0.88f).coerceIn(60f, 390f)
            )
            AutoDeckClockDesign.DIGITAL -> DigitalCollectionClockFace(
                palette = appearancePalette,
                time = time,
                date = date,
                timeFormat = timeFormat,
                showSeconds = showSeconds,
                showDate = showDate,
                isHero = isHero,
                scaleBasis = minDim
            )
            AutoDeckClockDesign.FLIP_CLOCK -> FlipClockFace(
                palette = appearancePalette,
                time = time,
                date = date,
                timeFormat = timeFormat,
                showSeconds = showSeconds,
                showDate = showDate,
                isHero = isHero,
                widthDp = maxWidth.value,
                heightDp = maxHeight.value
            )
            AutoDeckClockDesign.AUTOMOTIVE_CLOCK -> AutomotiveClockFace(
                palette = appearancePalette,
                time = time,
                date = date,
                timeFormat = timeFormat,
                showSeconds = showSeconds,
                showDate = showDate,
                isHero = isHero,
                dialSizeDp = (minDim * 0.88f).coerceIn(64f, 400f)
            )
        }
    }
}

@Composable
private fun ClassicAnalogClockFace(
    palette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    showSeconds: Boolean,
    showDate: Boolean,
    showNumerals: Boolean,
    isHero: Boolean,
    dialSizeDp: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(dialSizeDp.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            // Brushed dial base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.dialSurfaceTop, palette.dialSurfaceBottom),
                    center = Offset(c.x - r * 0.22f, c.y - r * 0.25f),
                    radius = r * 1.45f
                ),
                radius = r * 0.98f,
                center = c
            )
            // Classic dress bezel
            drawCircle(
                color = palette.dialBorder,
                radius = r * 0.97f,
                center = c,
                style = Stroke(width = (r * 0.042f).coerceAtLeast(1.6f))
            )
            // Railroad inner chapter ring
            drawCircle(
                color = palette.secondaryInk.copy(alpha = 0.28f),
                radius = r * 0.83f,
                center = c,
                style = Stroke(width = (r * 0.012f).coerceAtLeast(0.8f))
            )
            drawCircle(
                color = palette.secondaryInk.copy(alpha = 0.18f),
                radius = r * 0.75f,
                center = c,
                style = Stroke(width = (r * 0.008f).coerceAtLeast(0.6f))
            )

            // 60 minute ticks + 12 baton hour indices
            for (i in 0 until 60) {
                val angle = (i * 6.0 - 90.0) * PI / 180.0
                val isHour = i % 5 == 0
                val isCardinal = i % 15 == 0
                val inner = r * when {
                    isCardinal -> 0.72f
                    isHour -> 0.75f
                    else -> 0.77f
                }
                val outer = r * 0.83f
                drawLine(
                    color = if (isHour) palette.primaryInk else palette.secondaryInk.copy(alpha = 0.55f),
                    start = pointOnCircle(c, inner, angle),
                    end = pointOnCircle(c, outer, angle),
                    strokeWidth = when {
                        isCardinal -> (r * 0.030f).coerceAtLeast(1.6f)
                        isHour -> (r * 0.020f).coerceAtLeast(1.2f)
                        else -> (r * 0.009f).coerceAtLeast(0.6f)
                    },
                    cap = StrokeCap.Butt
                )
            }

            if (showNumerals && dialSizeDp >= 78f) {
                val paint = Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    color = palette.primaryInk.toArgb()
                    textSize = (r * 0.165f).coerceAtLeast(9f)
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                val numR = r * 0.58f
                val labels = if (isHero) {
                    listOf(12, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)
                } else {
                    listOf(12, 3, 6, 9)
                }
                labels.forEach { n ->
                    val deg = n * 30.0 - 90.0
                    val rad = deg * PI / 180.0
                    val tx = c.x + (numR * cos(rad)).toFloat()
                    val ty = c.y + (numR * sin(rad)).toFloat() - (paint.descent() + paint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText(n.toString(), tx, ty, paint)
                }
            }

            // Tapered sword hour hand
            val hourAngle = ((time.hour % 12) + time.minute / 60.0) * 30.0 - 90.0
            drawSwordHand(
                center = c,
                angleDeg = hourAngle,
                length = r * 0.46f,
                tail = r * 0.11f,
                halfWidth = (r * 0.044f).coerceAtLeast(1.8f),
                color = palette.primaryInk
            )

            // Tapered sword minute hand
            val minAngle = (time.minute + time.second / 60.0) * 6.0 - 90.0
            drawSwordHand(
                center = c,
                angleDeg = minAngle,
                length = r * 0.68f,
                tail = r * 0.13f,
                halfWidth = (r * 0.032f).coerceAtLeast(1.4f),
                color = palette.primaryInk.copy(alpha = 0.94f)
            )

            if (showSeconds) {
                val secRad = (time.second * 6.0 - 90.0) * PI / 180.0
                drawLine(
                    color = palette.secondHand,
                    start = pointOnCircle(c, -r * 0.16f, secRad),
                    end = pointOnCircle(c, r * 0.78f, secRad),
                    strokeWidth = (r * 0.012f).coerceAtLeast(0.8f),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = palette.secondHand,
                    radius = (r * 0.025f).coerceAtLeast(1.4f),
                    center = pointOnCircle(c, r * 0.56f, secRad)
                )
            }

            drawCircle(color = palette.accent, radius = (r * 0.045f).coerceAtLeast(2.2f), center = c)
            drawCircle(color = palette.dialSurfaceTop, radius = (r * 0.019f).coerceAtLeast(1f), center = c)
        }

        if (isHero && showDate) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = ClockTimeFormatter.formatDate(date),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp
                ),
                color = palette.secondaryInk,
                modifier = Modifier.testTag("ambient_date_text")
            )
        }
    }
}

@Composable
private fun MinimalAnalogClockFace(
    palette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    timeFormat: ClockTimeFormat,
    showSeconds: Boolean,
    showDate: Boolean,
    isHero: Boolean,
    dialSizeDp: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(dialSizeDp.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = palette.dialSurfaceTop.copy(alpha = 0.70f),
                radius = r * 0.96f,
                center = c
            )
            drawCircle(
                color = palette.secondaryInk.copy(alpha = 0.25f),
                radius = r * 0.96f,
                center = c,
                style = Stroke(width = (r * 0.010f).coerceAtLeast(0.8f))
            )

            // Gallery indices: crisp dots at cardinals, hairlines for remaining hours
            for (i in 0 until 12) {
                val rad = (i * 30.0 - 90.0) * PI / 180.0
                if (i % 3 == 0) {
                    drawCircle(
                        color = palette.accent,
                        radius = (r * 0.022f).coerceAtLeast(1.4f),
                        center = pointOnCircle(c, r * 0.85f, rad)
                    )
                } else {
                    drawLine(
                        color = palette.secondaryInk.copy(alpha = 0.55f),
                        start = pointOnCircle(c, r * 0.80f, rad),
                        end = pointOnCircle(c, r * 0.88f, rad),
                        strokeWidth = (r * 0.012f).coerceAtLeast(0.8f),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Ultra-slender high-contrast hands
            val hourRad = (((time.hour % 12) + time.minute / 60.0) * 30.0 - 90.0) * PI / 180.0
            drawLine(
                color = palette.primaryInk,
                start = pointOnCircle(c, -r * 0.08f, hourRad),
                end = pointOnCircle(c, r * 0.48f, hourRad),
                strokeWidth = (r * 0.028f).coerceAtLeast(1.8f),
                cap = StrokeCap.Round
            )

            val minRad = ((time.minute + time.second / 60.0) * 6.0 - 90.0) * PI / 180.0
            drawLine(
                color = palette.primaryInk.copy(alpha = 0.92f),
                start = pointOnCircle(c, -r * 0.10f, minRad),
                end = pointOnCircle(c, r * 0.72f, minRad),
                strokeWidth = (r * 0.018f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round
            )

            if (showSeconds) {
                val secRad = (time.second * 6.0 - 90.0) * PI / 180.0
                drawLine(
                    color = palette.accent,
                    start = pointOnCircle(c, -r * 0.15f, secRad),
                    end = pointOnCircle(c, r * 0.82f, secRad),
                    strokeWidth = (r * 0.008f).coerceAtLeast(0.7f),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(color = palette.primaryInk, radius = (r * 0.028f).coerceAtLeast(1.8f), center = c)
            drawCircle(color = palette.accent, radius = (r * 0.014f).coerceAtLeast(0.9f), center = c)
        }

        if (isHero && showDate) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "${ClockTimeFormatter.formatDate(date)}  •  ${ClockTimeFormatter.formatTime(time, timeFormat)}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 1.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.secondaryInk,
                modifier = Modifier.testTag("ambient_date_text")
            )
        }
    }
}

@Composable
private fun PremiumAnalogClockFace(
    palette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    showSeconds: Boolean,
    showDate: Boolean,
    showNumerals: Boolean,
    isHero: Boolean,
    dialSizeDp: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(dialSizeDp.dp)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            // Chamfered metallic outer bezel gradient
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        palette.dialBorder,
                        palette.primaryInk.copy(alpha = 0.42f),
                        palette.dialBorder,
                        palette.dialBorder.copy(alpha = 0.65f),
                        palette.dialBorder
                    ),
                    center = c
                ),
                radius = r * 0.99f,
                center = c
            )
            // Main recessed chronometer face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.dialSurfaceTop,
                        palette.dialSurfaceBottom
                    ),
                    center = Offset(c.x - r * 0.18f, c.y - r * 0.22f),
                    radius = r * 1.25f
                ),
                radius = r * 0.93f,
                center = c
            )
            // Fine guilloché concentric rings
            drawCircle(
                color = palette.dialInnerRing,
                radius = r * 0.72f,
                center = c,
                style = Stroke(width = (r * 0.008f).coerceAtLeast(0.6f))
            )
            drawCircle(
                color = palette.secondaryInk.copy(alpha = 0.14f),
                radius = r * 0.50f,
                center = c,
                style = Stroke(width = (r * 0.008f).coerceAtLeast(0.6f))
            )

            // Minute track + applied luxury baton hour markers (double index at 12)
            for (i in 0 until 60) {
                val rad = (i * 6.0 - 90.0) * PI / 180.0
                if (i == 0) {
                    val perpX = -sin(rad).toFloat() * (r * 0.026f)
                    val perpY = cos(rad).toFloat() * (r * 0.026f)
                    val pStart = pointOnCircle(c, r * 0.74f, rad)
                    val pEnd = pointOnCircle(c, r * 0.87f, rad)
                    drawLine(
                        color = palette.accent,
                        start = Offset(pStart.x + perpX, pStart.y + perpY),
                        end = Offset(pEnd.x + perpX, pEnd.y + perpY),
                        strokeWidth = (r * 0.022f).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = palette.accent,
                        start = Offset(pStart.x - perpX, pStart.y - perpY),
                        end = Offset(pEnd.x - perpX, pEnd.y - perpY),
                        strokeWidth = (r * 0.022f).coerceAtLeast(1.2f),
                        cap = StrokeCap.Round
                    )
                } else if (i % 5 == 0) {
                    drawLine(
                        color = palette.primaryInk,
                        start = pointOnCircle(c, r * 0.75f, rad),
                        end = pointOnCircle(c, r * 0.87f, rad),
                        strokeWidth = (r * 0.026f).coerceAtLeast(1.4f),
                        cap = StrokeCap.Round
                    )
                } else {
                    drawLine(
                        color = palette.secondaryInk.copy(alpha = 0.42f),
                        start = pointOnCircle(c, r * 0.83f, rad),
                        end = pointOnCircle(c, r * 0.87f, rad),
                        strokeWidth = (r * 0.008f).coerceAtLeast(0.6f),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Subtle AUTODECK signature on hero dial
            if (isHero && dialSizeDp >= 150f) {
                val brandPaint = Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    color = palette.secondaryInk.copy(alpha = 0.80f).toArgb()
                    textSize = (r * 0.068f).coerceAtLeast(10f)
                    letterSpacing = 0.22f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                drawContext.canvas.nativeCanvas.drawText("AUTODECK", c.x, c.y - r * 0.28f, brandPaint)
            }

            // Crisp optional cardinal numerals (skip 3 if date aperture shown in hero mode)
            if (showNumerals && dialSizeDp >= 84f) {
                val paint = Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    color = palette.primaryInk.toArgb()
                    textSize = (r * 0.145f).coerceAtLeast(9f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val numR = r * 0.60f
                val cardinals = if (isHero && showDate) {
                    listOf(12 to -90.0, 6 to 90.0, 9 to 180.0)
                } else {
                    listOf(12 to -90.0, 3 to 0.0, 6 to 90.0, 9 to 180.0)
                }
                cardinals.forEach { (num, deg) ->
                    val rad = deg * PI / 180.0
                    val tx = c.x + (numR * cos(rad)).toFloat()
                    val ty = c.y + (numR * sin(rad)).toFloat() - (paint.descent() + paint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText(num.toString(), tx, ty, paint)
                }
            }

            // Framed beveled date aperture at 3 o'clock (real local day-of-month)
            if (isHero && showDate && dialSizeDp >= 130f) {
                val boxW = r * 0.21f
                val boxH = r * 0.16f
                val boxLeft = c.x + r * 0.44f
                val boxTop = c.y - boxH / 2f
                drawRoundRect(
                    color = palette.dialSurfaceBottom,
                    topLeft = Offset(boxLeft, boxTop),
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(r * 0.025f, r * 0.025f)
                )
                drawRoundRect(
                    color = palette.accent.copy(alpha = 0.72f),
                    topLeft = Offset(boxLeft, boxTop),
                    size = Size(boxW, boxH),
                    cornerRadius = CornerRadius(r * 0.025f, r * 0.025f),
                    style = Stroke(width = (r * 0.012f).coerceAtLeast(1f))
                )
                val datePaint = Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    color = palette.primaryInk.toArgb()
                    textSize = (r * 0.098f).coerceAtLeast(11f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val dy = c.y - (datePaint.descent() + datePaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(date.dayOfMonth.toString(), boxLeft + boxW / 2f, dy, datePaint)
            }

            // Two-tone faceted Dauphine hour hand
            val hourAngle = ((time.hour % 12) + time.minute / 60.0) * 30.0 - 90.0
            drawDauphineHand(
                center = c,
                angleDeg = hourAngle,
                length = r * 0.49f,
                tail = r * 0.10f,
                halfWidth = (r * 0.056f).coerceAtLeast(2.2f),
                lightColor = palette.primaryInk,
                shadowColor = palette.secondaryInk
            )

            // Two-tone faceted Dauphine minute hand
            val minAngle = (time.minute + time.second / 60.0) * 6.0 - 90.0
            drawDauphineHand(
                center = c,
                angleDeg = minAngle,
                length = r * 0.73f,
                tail = r * 0.12f,
                halfWidth = (r * 0.042f).coerceAtLeast(1.8f),
                lightColor = palette.primaryInk,
                shadowColor = palette.secondaryInk
            )

            // Counterweighted accent chronometer second hand
            if (showSeconds) {
                val secRad = (time.second * 6.0 - 90.0) * PI / 180.0
                drawLine(
                    color = palette.secondHand,
                    start = pointOnCircle(c, -r * 0.20f, secRad),
                    end = pointOnCircle(c, r * 0.82f, secRad),
                    strokeWidth = (r * 0.014f).coerceAtLeast(0.9f),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = palette.secondHand,
                    radius = (r * 0.032f).coerceAtLeast(1.6f),
                    center = pointOnCircle(c, -r * 0.18f, secRad)
                )
            }

            // Machined jewel center pinion
            drawCircle(color = palette.dialBorder, radius = (r * 0.056f).coerceAtLeast(2.6f), center = c)
            drawCircle(color = palette.accent, radius = (r * 0.032f).coerceAtLeast(1.5f), center = c)
            drawCircle(color = palette.dialSurfaceTop, radius = (r * 0.012f).coerceAtLeast(0.7f), center = c)
        }

        if (isHero && showDate) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = ClockTimeFormatter.formatDate(date),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = palette.secondaryInk,
                modifier = Modifier.testTag("ambient_date_text")
            )
        }
    }
}

@Composable
private fun DigitalCollectionClockFace(
    palette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    timeFormat: ClockTimeFormat,
    showSeconds: Boolean,
    showDate: Boolean,
    isHero: Boolean,
    scaleBasis: Float
) {
    val mainSp = if (isHero) (scaleBasis * 0.27f).coerceIn(52f, 128f) else (scaleBasis * 0.24f).coerceIn(18f, 34f)
    val secSp = mainSp * 0.42f
    val amPm = ClockTimeFormatter.formatAmPm(time, timeFormat)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = if (isHero) 24.dp else 8.dp)
    ) {
        if (isHero && showDate) {
            Text(
                text = ClockTimeFormatter.formatDate(date).uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.accent,
                modifier = Modifier.testTag("ambient_date_text")
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = ClockTimeFormatter.formatTime(time, timeFormat),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = mainSp.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.primaryInk,
                maxLines = 1,
                modifier = Modifier.testTag("ambient_clock_text")
            )

            if (showSeconds || amPm != null) {
                Spacer(modifier = Modifier.width(if (isHero) 12.dp else 4.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (isHero) 4.dp else 1.dp),
                    modifier = Modifier.padding(bottom = if (isHero) 16.dp else 2.dp)
                ) {
                    if (amPm != null) {
                        Text(
                            text = amPm,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = (mainSp * 0.18f).coerceIn(8f, 20f).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.secondaryInk
                        )
                    }
                    if (showSeconds) {
                        Text(
                            text = ClockTimeFormatter.formatSecondsPart(time),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = secSp.coerceIn(10f, 44f).sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.accent
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isHero) 12.dp else 4.dp))
        Box(
            modifier = Modifier
                .width(if (isHero) 140.dp else 42.dp)
                .height(if (isHero) 2.5.dp else 1.5.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.72f))
        )
    }
}

@Composable
private fun FlipClockFace(
    palette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    timeFormat: ClockTimeFormat,
    showSeconds: Boolean,
    showDate: Boolean,
    isHero: Boolean,
    widthDp: Float,
    heightDp: Float
) {
    val tileWidth = if (isHero) {
        (widthDp * if (showSeconds) 0.24f else 0.30f).coerceIn(110f, 250f)
    } else {
        (widthDp * if (showSeconds) 0.28f else 0.38f).coerceIn(32f, 68f)
    }
    val tileHeight = (tileWidth * 0.92f).coerceAtMost(heightDp * if (isHero) 0.62f else 0.76f)
    val fontSp = (tileHeight * 0.56f).coerceIn(14f, 120f)
    val amPm = ClockTimeFormatter.formatAmPm(time, timeFormat)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (isHero) 16.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SplitFlapTile(
                value = ClockTimeFormatter.formatHourPart(time, timeFormat),
                badge = amPm,
                palette = palette,
                tileWidth = tileWidth,
                tileHeight = tileHeight,
                fontSp = fontSp,
                isHero = isHero
            )
            SplitFlapTile(
                value = ClockTimeFormatter.formatMinutePart(time),
                badge = null,
                palette = palette,
                tileWidth = tileWidth,
                tileHeight = tileHeight,
                fontSp = fontSp,
                isHero = isHero
            )
            if (showSeconds) {
                SplitFlapTile(
                    value = ClockTimeFormatter.formatSecondsPart(time),
                    badge = null,
                    palette = palette,
                    tileWidth = tileWidth * 0.58f,
                    tileHeight = tileHeight * 0.66f,
                    fontSp = fontSp * 0.58f,
                    isHero = isHero,
                    accentDigits = true
                )
            }
        }

        if (isHero && showDate) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = ClockTimeFormatter.formatDate(date),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                ),
                color = palette.secondaryInk,
                modifier = Modifier.testTag("ambient_date_text")
            )
        }
    }
}

@Composable
private fun SplitFlapTile(
    value: String,
    badge: String?,
    palette: ClockAppearancePalette,
    tileWidth: Float,
    tileHeight: Float,
    fontSp: Float,
    isHero: Boolean,
    accentDigits: Boolean = false
) {
    val radius = if (isHero) 20.dp else 6.dp
    Box(
        modifier = Modifier
            .width(tileWidth.dp)
            .height(tileHeight.dp)
            .clip(RoundedCornerShape(radius))
            .background(
                Brush.verticalGradient(
                    0f to palette.tileTop,
                    0.49f to palette.tileTop,
                    0.51f to palette.tileBottom,
                    1f to palette.tileBottom
                )
            )
            .border(
                width = if (isHero) 1.5.dp else 0.8.dp,
                color = palette.dialBorder.copy(alpha = 0.75f),
                shape = RoundedCornerShape(radius)
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (fadeIn(tween(140)) + slideInVertically(tween(180)) { -it / 5 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically(tween(160)) { it / 5 })
            },
            label = "flip_clock_digit"
        ) { digit ->
            Text(
                text = digit,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = fontSp.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (accentDigits) palette.accent else palette.primaryInk,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        // Split hinge line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isHero) 2.5.dp else 1.dp)
                .background(palette.tileHinge)
                .align(Alignment.Center)
        )

        // Side hinge rivets on hero tiles
        if (isHero) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(6.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(palette.dialBorder.copy(alpha = 0.7f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(6.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                    .background(palette.dialBorder.copy(alpha = 0.7f))
            )
        }

        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = if (isHero) 12.sp else 6.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.accent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = if (isHero) 12.dp else 4.dp, top = if (isHero) 8.dp else 2.dp)
            )
        }
    }
}

@Composable
private fun AutomotiveClockFace(
    palette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    timeFormat: ClockTimeFormat,
    showSeconds: Boolean,
    showDate: Boolean,
    isHero: Boolean,
    dialSizeDp: Float
) {
    val amPm = ClockTimeFormatter.formatAmPm(time, timeFormat)
    val mainSp = if (isHero) (dialSizeDp * 0.24f).coerceIn(30f, 84f) else (dialSizeDp * 0.25f).coerceIn(13f, 22f)

    Box(
        modifier = Modifier.size(dialSizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            val strokeW = (r * 0.055f).coerceAtLeast(2.5f)
            val arcInset = r * 0.12f

            // Instrument cluster recessed dish
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.dialSurfaceTop, palette.dialSurfaceBottom),
                    center = c,
                    radius = r * 0.96f
                ),
                radius = r * 0.94f,
                center = c
            )

            // Base outer gauge track (270° cluster sweep)
            drawArc(
                color = palette.secondaryInk.copy(alpha = 0.20f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = Size(size.width - arcInset * 2f, size.height - arcInset * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active seconds telemetry sweep arc
            val sweepFraction = if (showSeconds) (time.second / 60f) else (time.minute / 60f)
            drawArc(
                color = palette.accent,
                startAngle = 135f,
                sweepAngle = 270f * sweepFraction,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = Size(size.width - arcInset * 2f, size.height - arcInset * 2f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Crisp radial cluster ticks
            val tickCount = 30
            for (i in 0..tickCount) {
                val deg = 135.0 + (270.0 * i / tickCount)
                val rad = deg * PI / 180.0
                val isMajor = i % 5 == 0
                val isActive = i.toFloat() / tickCount <= sweepFraction
                drawLine(
                    color = when {
                        isActive -> palette.accent
                        isMajor -> palette.primaryInk.copy(alpha = 0.72f)
                        else -> palette.secondaryInk.copy(alpha = 0.35f)
                    },
                    start = pointOnCircle(c, r * (if (isMajor) 0.69f else 0.73f), rad),
                    end = pointOnCircle(c, r * 0.79f, rad),
                    strokeWidth = (r * if (isMajor) 0.018f else 0.009f).coerceAtLeast(0.7f),
                    cap = StrokeCap.Round
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isHero) {
                Text(
                    text = "AUTODECK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PlusJakartaSansFamily,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(2.dp))
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = ClockTimeFormatter.formatTime(time, timeFormat),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = mainSp.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.primaryInk,
                    maxLines = 1,
                    modifier = Modifier.testTag("ambient_clock_text")
                )
                if (showSeconds && isHero) {
                    Text(
                        text = ":${ClockTimeFormatter.formatSecondsPart(time)}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaSansFamily,
                            fontSize = (mainSp * 0.42f).coerceIn(14f, 34f).sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.accent,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }

            if (amPm != null && isHero) {
                Text(
                    text = amPm,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = palette.secondaryInk
                )
            }

            if (isHero && showDate) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.dialSurfaceBottom.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.dialBorder.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = ClockTimeFormatter.formatDate(date),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.secondaryInk,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("ambient_date_text")
                    )
                }
            }
        }
    }
}

private fun pointOnCircle(center: Offset, radius: Float, angleRad: Double): Offset =
    Offset(
        x = center.x + (radius * cos(angleRad)).toFloat(),
        y = center.y + (radius * sin(angleRad)).toFloat()
    )

private fun DrawScope.drawSwordHand(
    center: Offset,
    angleDeg: Double,
    length: Float,
    tail: Float,
    halfWidth: Float,
    color: Color
) {
    val rad = angleDeg * PI / 180.0
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val perpX = -sinA
    val perpY = cosA

    val tip = Offset(center.x + length * cosA, center.y + length * sinA)
    val shoulderDist = length * 0.28f
    val shoulderLeft = Offset(center.x + shoulderDist * cosA + perpX * halfWidth, center.y + shoulderDist * sinA + perpY * halfWidth)
    val shoulderRight = Offset(center.x + shoulderDist * cosA - perpX * halfWidth, center.y + shoulderDist * sinA - perpY * halfWidth)
    val tailLeft = Offset(center.x - tail * cosA + perpX * halfWidth * 0.5f, center.y - tail * sinA + perpY * halfWidth * 0.5f)
    val tailRight = Offset(center.x - tail * cosA - perpX * halfWidth * 0.5f, center.y - tail * sinA - perpY * halfWidth * 0.5f)

    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(shoulderLeft.x, shoulderLeft.y)
        lineTo(tailLeft.x, tailLeft.y)
        lineTo(tailRight.x, tailRight.y)
        lineTo(shoulderRight.x, shoulderRight.y)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawDauphineHand(
    center: Offset,
    angleDeg: Double,
    length: Float,
    tail: Float,
    halfWidth: Float,
    lightColor: Color,
    shadowColor: Color
) {
    val rad = angleDeg * PI / 180.0
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val perpX = -sinA
    val perpY = cosA

    val tip = Offset(center.x + length * cosA, center.y + length * sinA)
    val tailPt = Offset(center.x - tail * cosA, center.y - tail * sinA)
    val leftWing = Offset(center.x + perpX * halfWidth, center.y + perpY * halfWidth)
    val rightWing = Offset(center.x - perpX * halfWidth, center.y - perpY * halfWidth)

    val lightFacet = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(leftWing.x, leftWing.y)
        lineTo(tailPt.x, tailPt.y)
        close()
    }
    val shadowFacet = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(rightWing.x, rightWing.y)
        lineTo(tailPt.x, tailPt.y)
        close()
    }
    drawPath(path = lightFacet, color = lightColor)
    drawPath(path = shadowFacet, color = shadowColor.copy(alpha = 0.72f))
}
